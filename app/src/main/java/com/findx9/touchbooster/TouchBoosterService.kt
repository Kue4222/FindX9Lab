package com.findx9.touchbooster

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TouchBoosterService : Service() {

    companion object {
        const val CHANNEL_ID = "touch_booster_channel"
        const val NOTIF_ID = 1001
        const val ACTION_START = "com.findx9.touchbooster.START"
        const val ACTION_UPDATE_TUNING = "com.findx9.touchbooster.UPDATE_TUNING"
        const val ACTION_STOP = "com.findx9.touchbooster.STOP"
        const val EXTRA_COMMAND_ID = "command_id"
        const val EXTRA_SKIP_INITIAL_APPLY = "skip_initial_apply"
        const val EXTRA_INITIAL_DELAY_MS = "initial_delay_ms"

        fun start(
            context: Context,
            command: RootCommand,
            skipInitialApply: Boolean = true,
            initialDelayMs: Long = 0L
        ) {
            val intent = Intent(context, TouchBoosterService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_COMMAND_ID, command.id)
                putExtra(EXTRA_SKIP_INITIAL_APPLY, skipInitialApply)
                putExtra(EXTRA_INITIAL_DELAY_MS, initialDelayMs)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun notifyTuningUpdated(context: Context) {
            if (!TouchBoosterState.status.value.isRunning) return
            val intent = Intent(context, TouchBoosterService::class.java).apply {
                action = ACTION_UPDATE_TUNING
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TouchBoosterService::class.java))
            TouchBoosterState.setStopped()
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null
    private var activeCommand: RootCommand? = null
    private var isScreenInteractive: Boolean = true

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    pausePolling()
                }
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                    resumePolling(applyImmediately = true, initialDelayMs = 0L)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        val pm = getSystemService(PowerManager::class.java)
        isScreenInteractive = pm?.isInteractive ?: true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopServiceAndCleanup()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_UPDATE_TUNING) {
            val current = activeCommand
            if (current != null) {
                val tuning = TouchBoosterPrefs.loadTuning(this)
                val label = current.hzLabel ?: current.title
                val paused = !isScreenInteractive
                TouchBoosterState.setRunning(
                    commandId = current.id,
                    label = label,
                    intervalSec = tuning.keepAliveIntervalSec,
                    pausedScreenOff = paused
                )
                if (isScreenInteractive) {
                    resumePolling(applyImmediately = true, initialDelayMs = 0L)
                } else {
                    updateNotification(label, tuning, pausedScreenOff = true)
                }
            }
            return START_STICKY
        }

        val commandId = intent?.getStringExtra(EXTRA_COMMAND_ID)
            ?: TouchBoosterPrefs.getLastActiveCommandId(this)
        val command = commandId?.let { RootCommands.findById(it) }
            ?: RootCommands.items.firstOrNull { it.hzLabel != null }

        if (command == null) {
            stopServiceAndCleanup()
            return START_NOT_STICKY
        }

        val skipInitial = intent?.getBooleanExtra(EXTRA_SKIP_INITIAL_APPLY, false) ?: false
        val initialDelayMs = intent?.getLongExtra(EXTRA_INITIAL_DELAY_MS, 0L) ?: 0L
        activeCommand = command

        val tuning = TouchBoosterPrefs.loadTuning(this)
        val label = command.hzLabel ?: command.title
        val paused = !isScreenInteractive
        TouchBoosterState.setRunning(
            commandId = command.id,
            label = label,
            intervalSec = tuning.keepAliveIntervalSec,
            pausedScreenOff = paused
        )

        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            buildNotification(label = label, tuning = tuning, pausedScreenOff = paused),
            foregroundType
        )

        if (isScreenInteractive || initialDelayMs > 0L) {
            resumePolling(applyImmediately = !skipInitial, initialDelayMs = initialDelayMs)
        } else {
            pausePolling()
        }

        return START_STICKY
    }

    private fun resumePolling(applyImmediately: Boolean, initialDelayMs: Long) {
        val command = activeCommand ?: return
        pollingJob?.cancel()

        val tuning = TouchBoosterPrefs.loadTuning(this)
        val label = command.hzLabel ?: command.title
        TouchBoosterState.setRunning(
            commandId = command.id,
            label = label,
            intervalSec = tuning.keepAliveIntervalSec,
            pausedScreenOff = false
        )
        updateNotification(label = label, tuning = tuning, pausedScreenOff = false)

        pollingJob = serviceScope.launch {
            if (initialDelayMs > 0L) {
                delay(initialDelayMs)
                if (!isActive) return@launch
                // ยิงคำสั่งครั้งแรกหลังบูตเพื่อให้ระบบล็อกค่าตามโปรไฟล์ล่าสุด
                val bootTuning = TouchBoosterPrefs.loadTuning(this@TouchBoosterService)
                HbpShell.execCommand(command.resolveCommand(bootTuning))
                if (!isScreenInteractive) {
                    TouchBoosterState.setPausedScreenOff(true)
                    updateNotification(label = label, tuning = bootTuning, pausedScreenOff = true)
                    return@launch
                }
                delay(bootTuning.keepAliveIntervalSec * 1000L)
            } else if (!applyImmediately) {
                delay(tuning.keepAliveIntervalSec * 1000L)
            }

            while (isActive && isScreenInteractive) {
                val currentTuning = TouchBoosterPrefs.loadTuning(this@TouchBoosterService)
                HbpShell.execCommand(command.resolveCommand(currentTuning))
                delay(currentTuning.keepAliveIntervalSec * 1000L)
            }
        }
    }

    private fun pausePolling() {
        pollingJob?.cancel()
        pollingJob = null

        val command = activeCommand ?: return
        val tuning = TouchBoosterPrefs.loadTuning(this)
        val label = command.hzLabel ?: command.title
        TouchBoosterState.setPausedScreenOff(true)
        updateNotification(label = label, tuning = tuning, pausedScreenOff = true)
    }

    private fun stopServiceAndCleanup() {
        pollingJob?.cancel()
        pollingJob = null
        activeCommand = null
        TouchBoosterState.setStopped()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        serviceScope.cancel()
        runCatching { unregisterReceiver(screenReceiver) }
        TouchBoosterState.setStopped()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateNotification(label: String, tuning: HbpTuningConfig, pausedScreenOff: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIF_ID, buildNotification(label, tuning, pausedScreenOff))
    }

    private fun buildNotification(
        label: String,
        tuning: HbpTuningConfig,
        pausedScreenOff: Boolean
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TouchBoosterService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val contentText = if (pausedScreenOff) {
            "พักชั่วคราวขณะปิดหน้าจอ (จะล็อกใหม่อัตโนมัติเมื่อเปิดจอ)"
        } else {
            "ล็อกทุก ${tuning.keepAliveIntervalSec} วิ • smooth=${tuning.smooth}, sensitive=${tuning.sensitive}"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("FindX9Lab • $label")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "หยุด", stopIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "FindX9Lab Keep-Alive",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "แสดงสถานะการล็อกค่า Touch Sampling Rate แบบต่อเนื่อง"
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }
}
