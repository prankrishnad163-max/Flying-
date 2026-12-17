package com.example.services

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.audio.FocusAudioEngine
import com.example.data.repository.RegainLocalRepository
import com.example.domain.TimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FocusTileService : TileService() {
    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        val repo = RegainLocalRepository(this)
        tileScope.launch {
            val snap = repo.prefs.getActiveTimerOnce()
            val tile = qsTile ?: return@launch
            tile.state = if (snap.isRunning && !snap.isPaused) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = when {
                snap.isRunning && snap.isPaused -> "Resume Focus"
                snap.isRunning -> "Focusing"
                else -> "Start Focus"
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (snap.isRunning) {
                    if (snap.isStrict) "Strict Lock" else "Tap to pause"
                } else {
                    "25m Deep Block"
                }
            }
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val repo = RegainLocalRepository(this)
        tileScope.launch {
            val snap = repo.prefs.getActiveTimerOnce()
            if (!snap.isRunning) {
                val now = System.currentTimeMillis()
                repo.prefs.saveActiveTimer(
                    snap.copy(
                        activeSessionId = "tile_$now",
                        isRunning = true,
                        isPaused = false,
                        startEpochMs = now,
                        pauseStartedEpochMs = 0L,
                        accumulatedPauseMs = 0L,
                        mode = TimerMode.COUNTDOWN,
                        targetDurationMs = 25 * 60_000L
                    )
                )
                FocusTimerService.start(this@FocusTileService)
            } else if (!snap.isStrict) {
                if (snap.isPaused) {
                    FocusTimerService.sendAction(this@FocusTileService, FocusTimerService.ACTION_RESUME)
                } else {
                    FocusTimerService.sendAction(this@FocusTileService, FocusTimerService.ACTION_PAUSE)
                    FocusAudioEngine.stop()
                }
            }
            onStartListening()
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }
}
