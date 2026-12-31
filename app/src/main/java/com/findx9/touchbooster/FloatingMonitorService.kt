package com.findx9.touchbooster

import android.annotation.SuppressLint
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
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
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
import kotlinx.coroutines.withContext

/**
 * บริการแสดงแคปซูลจิ๋ว (Floating Monitor) ลอยบนหน้าจอเกมเพื่ออ่านค่า HBP5 จริงทุก 2 วินาที
 * - ค่าเริ่มต้น: โหมดนิ้วทะลุได้ 100% (FLAG_NOT_TOUCHABLE) ไม่รบกวนการสัมผัสในเกม
 * - สลับโหมด "ลากย้ายตำแหน่ง" ได้จากหน้าแอปและจำตำแหน่งล่าสุดไว้ให้อัตโนมัติ
 * - พักการอ่านค่าอัตโนมัติเมื่อปิดหน้าจอเพื่อประหยัดแบตเตอรี่
 */
class FloatingMonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "touch_booster_overlay_channel"
        const val NOTIF_ID = 1002
        const val ACTION_START = "com.findx9.touchbooster.OVERLAY_START"
        const val ACTION_STOP = "com.findx9.touchbooster.OVERLAY_STOP"
        const val ACTION_SET_DRAG_MODE = "com.findx9.touchbooster.OVERLAY_DRAG_MODE"
        const val EXTRA_DRAG_UNLOCKED = "drag_unlocked"
        private const val POLL_INTERVAL_MS = 2000L

        fun start(context: Context, dragUnlocked: Boolean = false) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingMonitorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DRAG_UNLOCKED, dragUnlocked)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun setDragUnlocked(context: Context, unlocked: Boolean) {
            if (!TouchBoosterState.overlayStatus.value.isRunning) return
            val intent = Intent(context, FloatingMonitorService::class.java).apply {
                action = ACTION_SET_DRAG_MODE
                putExtra(EXTRA_DRAG_UNLOCKED, unlocked)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingMonitorService::class.java))
            TouchBoosterState.setOverlayState(running = false, dragUnlocked = false)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null
    private var isScreenInteractive: Boolean = true
    private var isDragUnlocked: Boolean = false

    private var windowManager: WindowManager? = null
    private var overlayRoot: LinearLayout? = null
    private var statusDotView: View? = null
    private var labelTextView: TextView? = null
    private var pillBackground: GradientDrawable? = null
    private var dotBackground: GradientDrawable? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    pollingJob?.cancel()
                    pollingJob = null
                }
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                    startPolling()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        windowManager = getSystemService(WindowManager::class.java)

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
            stopOverlayAndSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopOverlayAndSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_SET_DRAG_MODE) {
            val unlocked = intent.getBooleanExtra(EXTRA_DRAG_UNLOCKED, false)
            applyDragMode(unlocked)
            return START_STICKY
        }

        val unlocked = intent?.getBooleanExtra(EXTRA_DRAG_UNLOCKED, false) ?: false
        isDragUnlocked = unlocked

        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            buildNotification(),
            foregroundType
        )

        ensureOverlayAttached()
        applyDragMode(isDragUnlocked)
        TouchBoosterState.setOverlayState(running = true, dragUnlocked = isDragUnlocked)

        if (isScreenInteractive) {
            startPolling()
        }

        return START_STICKY
    }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureOverlayAttached() {
        if (overlayRoot != null) return

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(999f).toFloat()
            setColor(Color.parseColor("#CC0D1117"))
            setStroke(dp(1f), Color.parseColor("#6600E5A0"))
        }
        pillBackground = bg

        val dotBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#FFB020"))
        }
        dotBackground = dotBg

        val dot = View(this).apply {
            background = dotBg
            layoutParams = LinearLayout.LayoutParams(dp(7f), dp(7f)).apply {
                marginEnd = dp(6f)
            }
        }
        statusDotView = dot

        val textView = TextView(this).apply {
            text = "HBP5..."
            setTextColor(Color.parseColor("#F0F6FC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            includeFontPadding = false
        }
        labelTextView = textView

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(dp(9f), dp(5f), dp(10f), dp(5f))
            addView(dot)
            addView(textView)
        }

        val (savedX, savedY) = TouchBoosterPrefs.getOverlayPosition(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            buildWindowFlags(isDragUnlocked),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f

        container.setOnTouchListener { _, event ->
            if (!isDragUnlocked) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchStartX).toInt()
                    params.y = initialY + (event.rawY - touchStartY).toInt()
                    runCatching { windowManager?.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    TouchBoosterPrefs.saveOverlayPosition(this, params.x, params.y)
                    true
                }
                else -> false
            }
        }

        layoutParams = params
        overlayRoot = container
        runCatching { windowManager?.addView(container, params) }
    }

    private fun buildWindowFlags(dragUnlocked: Boolean): Int {
        val base = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        return if (dragUnlocked) {
            base
        } else {
            base or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
    }

    private fun applyDragMode(unlocked: Boolean) {
        isDragUnlocked = unlocked
        TouchBoosterState.setOverlayState(running = true, dragUnlocked = unlocked)

        val params = layoutParams ?: return
        val view = overlayRoot ?: return
        params.flags = buildWindowFlags(unlocked)

        pillBackground?.setStroke(
            dp(if (unlocked) 1.5f else 1f),
            Color.parseColor(if (unlocked) "#FFB020" else "#6600E5A0")
        )
        runCatching { windowManager?.updateViewLayout(view, params) }
    }

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = serviceScope.launch {
            while (isActive && isScreenInteractive) {
                val (text, dotColor) = readCurrentOverlaySnapshot()
                withContext(Dispatchers.Main) {
                    val prefix = if (isDragUnlocked) "✥ " else ""
                    labelTextView?.text = "$prefix$text"
                    dotBackground?.setColor(dotColor)
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun readCurrentOverlaySnapshot(): Pair<String, Int> {
        if (!HbpShell.isRootAvailable()) {
            return "No Root" to Color.parseColor("#FF5C5C")
        }
        val raw = HbpShell.dumpFeatures()
        val parsed = HbpFeaturesParser.parse(raw)
        return if (parsed != null) {
            val color = if (parsed.isBoosted) {
                Color.parseColor("#00E5A0")
            } else {
                Color.parseColor("#FFB020")
            }
            parsed.toPillText() to color
        } else {
            "HBP5: N/A" to Color.parseColor("#FF5C5C")
        }
    }

    private fun stopOverlayAndSelf() {
        pollingJob?.cancel()
        pollingJob = null
        removeOverlayView()
        TouchBoosterState.setOverlayState(running = false, dragUnlocked = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun removeOverlayView() {
        overlayRoot?.let { view ->
            runCatching { windowManager?.removeViewImmediate(view) }
        }
        overlayRoot = null
        statusDotView = null
        labelTextView = null
        layoutParams = null
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        serviceScope.cancel()
        runCatching { unregisterReceiver(screenReceiver) }
        removeOverlayView()
        TouchBoosterState.setOverlayState(running = false, dragUnlocked = false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, FloatingMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Floating HBP5 Monitor")
            .setContentText("กำลังแสดงสถานะ Touch Controller ลอยบนหน้าจอ (กดทะลุได้)")
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "ปิด Monitor", stopIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Floating HBP5 Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "แสดงแถบแคปซูลสถานะ HBP5 ลอยบนหน้าจอระหว่างเล่นเกม"
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }
}
