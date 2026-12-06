package com.mert.paticat.ui.screens.walk

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.WalkSessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Drives the walk screen. The walk itself lives in [WalkSessionManager], so it keeps running
 * when this screen is left; only the finished-walk summary is held here.
 */
@HiltViewModel
class ActiveWalkViewModel @Inject constructor(
    private val walkSessionManager: WalkSessionManager
) : ViewModel() {

    val session: StateFlow<WalkSessionState> = walkSessionManager.state

    private val _summary = MutableStateFlow<WalkSummary?>(null)
    val summary: StateFlow<WalkSummary?> = _summary.asStateFlow()

    /** Starts a walk of [targetMin] minutes, or a free walk when null. */
    fun start(targetMin: Int?) {
        viewModelScope.launch { walkSessionManager.start(targetMin) }
    }

    fun pause() {
        viewModelScope.launch { walkSessionManager.pause() }
    }

    fun resume() {
        viewModelScope.launch { walkSessionManager.resume() }
    }

    /** Ends the walk and shows its summary. */
    fun finish() {
        viewModelScope.launch {
            val result = walkSessionManager.finish()
            if (result != null) _summary.value = result
        }
    }

    /** Abandons the walk without a summary. */
    fun cancel() {
        viewModelScope.launch { walkSessionManager.cancel() }
    }

    fun dismissSummary() {
        _summary.value = null
    }
}
