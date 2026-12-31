package com.findx9.touchbooster

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class KeepAliveStatus(
    val isRunning: Boolean = false,
    val activeCommandId: String? = null,
    val activeLabel: String? = null,
    val intervalSec: Int = HbpTuningConfig.DEFAULT_INTERVAL_SEC,
    val isPausedScreenOff: Boolean = false
)

data class OverlayStatus(
    val isRunning: Boolean = false,
    val isDragUnlocked: Boolean = false
)

/**
 * State กลางสำหรับซิงก์สถานะของ TouchBoosterService และ FloatingMonitorService กับหน้า UI แบบเรียลไทม์
 */
object TouchBoosterState {
    private val _status = MutableStateFlow(KeepAliveStatus())
    val status: StateFlow<KeepAliveStatus> = _status.asStateFlow()

    private val _overlayStatus = MutableStateFlow(OverlayStatus())
    val overlayStatus: StateFlow<OverlayStatus> = _overlayStatus.asStateFlow()

    fun setRunning(commandId: String, label: String, intervalSec: Int, pausedScreenOff: Boolean) {
        _status.value = KeepAliveStatus(
            isRunning = true,
            activeCommandId = commandId,
            activeLabel = label,
            intervalSec = intervalSec,
            isPausedScreenOff = pausedScreenOff
        )
    }

    fun setPausedScreenOff(paused: Boolean) {
        _status.update { current ->
            if (current.isRunning) current.copy(isPausedScreenOff = paused) else current
        }
    }

    fun setStopped() {
        _status.value = KeepAliveStatus()
    }

    fun setOverlayState(running: Boolean, dragUnlocked: Boolean) {
        _overlayStatus.value = OverlayStatus(
            isRunning = running,
            isDragUnlocked = if (running) dragUnlocked else false
        )
    }
}
