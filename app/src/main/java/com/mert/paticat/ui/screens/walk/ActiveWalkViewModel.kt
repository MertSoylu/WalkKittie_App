package com.mert.paticat.ui.screens.walk

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.StepCounterManager
import com.mert.paticat.StepCounterService
import com.mert.paticat.WalkSessionManager
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.utils.SoundEffect
import com.mert.paticat.utils.SoundManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Drives the walk screen. The walk itself lives in [WalkSessionManager], so it keeps running
 * when this screen is left; only the finished-walk summary is held here.
 */
@HiltViewModel
class ActiveWalkViewModel @Inject constructor(
    private val walkSessionManager: WalkSessionManager,
    private val stepCounterManager: StepCounterManager,
    private val catRepository: CatRepository,
    private val soundManager: SoundManager
) : ViewModel() {

    val session: StateFlow<WalkSessionState> = walkSessionManager.state

    val hasStepSensor: Boolean = stepCounterManager.hasStepSensor()

    private val _hasStepPermission = MutableStateFlow(stepCounterManager.hasPermission())
    val hasStepPermission: StateFlow<Boolean> = _hasStepPermission.asStateFlow()

    val equippedHatId: StateFlow<String?> = catRepository.getCat()
        .map { it.equippedHatId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val catName: StateFlow<String> = catRepository.getCat()
        .map { it.name }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "Mochi")

    private val _summary = MutableStateFlow<WalkSummary?>(null)
    val summary: StateFlow<WalkSummary?> = _summary.asStateFlow()

    fun refreshPermission() {
        val granted = stepCounterManager.hasPermission()
        _hasStepPermission.value = granted
        if (granted && !StepCounterService.isRunning) {
            stepCounterManager.startServiceIfEnabled()
        }
    }

    fun requiredPermissions(): List<String> = stepCounterManager.getRequiredPermissions()

    /** Starts a walk of [targetMin] minutes, or a free walk when null, only if sensor & permission allow. */
    fun start(targetMin: Int?) {
        refreshPermission()
        if (!hasStepSensor || !_hasStepPermission.value) return
        soundManager.play(SoundEffect.POP)
        viewModelScope.launch { walkSessionManager.start(targetMin) }
    }

    fun pause() {
        viewModelScope.launch { walkSessionManager.pause() }
    }

    fun resume() {
        viewModelScope.launch { walkSessionManager.resume() }
    }

    /** Ends the walk and shows its summary (or cleanly cancels if 0 steps & < 10s). */
    fun finish(onCancelledEmpty: () -> Unit = {}) {
        viewModelScope.launch {
            val current = session.value
            if (current.steps == 0 && current.elapsedSec < 10) {
                walkSessionManager.cancel()
                onCancelledEmpty()
                return@launch
            }
            val result = walkSessionManager.finish()
            if (result != null) {
                if (result.steps >= 50 || result.coinsEarned > 0) {
                    soundManager.play(SoundEffect.CELEBRATE)
                }
                _summary.value = result
            }
        }
    }

    fun cancel(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            walkSessionManager.cancel()
            onDone()
        }
    }

    fun playTargetReachedChime() {
        soundManager.play(SoundEffect.CELEBRATE)
    }

    fun dismissSummary() {
        _summary.value = null
    }
}
