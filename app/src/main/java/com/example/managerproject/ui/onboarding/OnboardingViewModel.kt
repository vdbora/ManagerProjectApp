package com.example.managerproject.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.managerproject.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.launch

/** Saves in DataStore that the onboarding was seen, so it is not shown on the next launch. */
class OnboardingViewModel(
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    /** Called by "Get started" and "Skip". [onSaved] runs after the flag is written. */
    fun complete(onSaved: () -> Unit) {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
            onSaved()
        }
    }
}
