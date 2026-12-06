package com.example.managerproject.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.managerproject.ManagerApplication
import com.example.managerproject.data.photos.PhotoStorage

/**
 * Weekly background job (WorkManager) that keeps storage small:
 * 1. deletes archived cards older than 30 days (and their photos);
 * 2. deletes photo files that no card uses any more (e.g. left after a crash).
 */
class CleanupWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repository = (applicationContext as ManagerApplication).container.taskRepository
        val now = System.currentTimeMillis()

        val deletedCards = repository.deleteArchivedBefore(now - ARCHIVE_AGE_MS)

        // A photo is "unused" if no card points to it. Only files older than one day are removed,
        // so a photo that is being taken / waiting for Undo right now is never touched.
        val used = repository.getAllPhotoPaths().toSet()
        val unused = PhotoStorage.allPhotoFiles(applicationContext)
            .filter { it.absolutePath !in used && now - it.lastModified() > MIN_PHOTO_AGE_MS }
        unused.forEach { it.delete() }

        return Result.success(
            workDataOf(KEY_DELETED_CARDS to deletedCards, KEY_DELETED_PHOTOS to unused.size),
        )
    }

    companion object {
        const val KEY_DELETED_CARDS = "deleted_cards"
        const val KEY_DELETED_PHOTOS = "deleted_photos"
        const val ARCHIVE_AGE_MS = 30L * 24 * 60 * 60 * 1000
        const val MIN_PHOTO_AGE_MS = 24L * 60 * 60 * 1000
    }
}
