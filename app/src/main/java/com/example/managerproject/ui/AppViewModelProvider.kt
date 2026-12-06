package com.example.managerproject.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.managerproject.ManagerApplication
import com.example.managerproject.ui.board.BoardViewModel
import com.example.managerproject.ui.boards.BoardsViewModel
import com.example.managerproject.ui.carddetail.CardDetailViewModel
import com.example.managerproject.ui.cardedit.CardEditViewModel
import com.example.managerproject.ui.onboarding.OnboardingViewModel
import com.example.managerproject.ui.settings.SettingsViewModel

/**
 * Factory that creates every ViewModel of the app with its dependencies
 * (taken from the AppContainer in ManagerApplication).
 *
 * Usage in a screen: viewModel(factory = AppViewModelProvider.Factory)
 */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer {
            BoardsViewModel(managerApplication().container.taskRepository)
        }
        initializer {
            // createSavedStateHandle() gives the ViewModel the navigation arguments (boardId)
            val container = managerApplication().container
            BoardViewModel(createSavedStateHandle(), container.taskRepository, container.undoDeleteManager)
        }
        initializer {
            CardEditViewModel(createSavedStateHandle(), managerApplication().container.taskRepository)
        }
        initializer {
            val container = managerApplication().container
            CardDetailViewModel(createSavedStateHandle(), container.taskRepository, container.undoDeleteManager)
        }
        initializer {
            val container = managerApplication().container
            SettingsViewModel(container.userPreferencesRepository, container.workScheduler)
        }
        initializer {
            OnboardingViewModel(managerApplication().container.userPreferencesRepository)
        }
    }
}

/** Gets the ManagerApplication from the ViewModel creation extras. */
fun CreationExtras.managerApplication(): ManagerApplication =
    this[APPLICATION_KEY] as ManagerApplication
