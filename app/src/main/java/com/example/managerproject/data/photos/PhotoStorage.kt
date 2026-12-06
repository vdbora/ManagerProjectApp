package com.example.managerproject.data.photos

import android.content.Context
import java.io.File

/**
 * Where card photos are saved: the app's private folder (files/photos).
 * No storage permission is needed, other apps cannot see the files, and they
 * are removed automatically when the app is uninstalled.
 * The database stores only the file path, not the image itself.
 */
object PhotoStorage {

    private const val FOLDER = "photos"

    /** A new, empty file for the next photo, e.g. files/photos/card_1733140000000.jpg */
    fun newPhotoFile(context: Context): File {
        val dir = File(context.filesDir, FOLDER).apply { mkdirs() }
        return File(dir, "card_${System.currentTimeMillis()}.jpg")
    }

    /** Deletes a photo file; does nothing if the path is null or the file is already gone. */
    fun delete(path: String?) {
        if (path == null) return
        runCatching { File(path).delete() }
    }

    /** All photo files in the folder (used by the cleanup worker to find unused ones). */
    fun allPhotoFiles(context: Context): List<File> =
        File(context.filesDir, FOLDER).listFiles()?.filter { it.isFile }.orEmpty()
}
