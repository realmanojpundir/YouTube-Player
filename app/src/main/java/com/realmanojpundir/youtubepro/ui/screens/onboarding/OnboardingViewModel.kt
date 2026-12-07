/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.realmanojpundir.youtubepro.data.local.PreferencesManager
import com.realmanojpundir.youtubepro.domain.usecase.UpdateUserInterestsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val preferencesManager: PreferencesManager,
    private val updateUserInterestsUseCase: UpdateUserInterestsUseCase
) : ViewModel() {

    private val _onboardingEvents = MutableSharedFlow<OnboardingEvent>()
    val onboardingEvents: SharedFlow<OnboardingEvent> = _onboardingEvents.asSharedFlow()

    fun saveInterests(selectedInterests: List<String>) {
        viewModelScope.launch {
            selectedInterests.forEach { interest ->
                updateUserInterestsUseCase(interest, 10.0f) // High initial weight for onboarding
            }
            preferencesManager.setOnboardingCompleted(true)
            _onboardingEvents.emit(OnboardingEvent.NavigateToHome)
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            preferencesManager.setOnboardingCompleted(true)
            _onboardingEvents.emit(OnboardingEvent.NavigateToHome)
        }
    }

    sealed interface OnboardingEvent {
        object NavigateToHome : OnboardingEvent
    }
}
