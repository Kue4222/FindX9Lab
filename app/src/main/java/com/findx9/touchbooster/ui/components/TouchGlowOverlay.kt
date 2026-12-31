package com.findx9.touchbooster.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.exp
import kotlin.math.hypot

/**
 * ศูนย์กลางพิกัดสัมผัสทั่วทั้งหน้าจอ (Non-consuming 1:1 tracking):
 * - อัปเดตจาก MainActivity.dispatchTouchEvent โดยไม่ consume event ใด ๆ
 * - แชร์พิกัด uTouchPos ให้ AGSL Shader ของการ์ดและปุ่มใกล้เคียงรับแสงสะท้อนเหมือนไฟฉายส่องกระจก
 * - ไม่กระตุ้น Recomposition เพราะอ่านค่าเฉพาะใน draw / graphicsLayer scope
 */
object GlobalTouchGlowState {
    private const val MAX_TRAIL_POINTS = 18
    private const val MAX_RIPPLES = 5
    private const val TRAIL_LIFE_MS = 320f
    private const val RIPPLE_LIFE_MS = 480f
    private const val GLOW_FADE_TAU_MS = 165f // Exponential fade-out ~350–500ms

    data class TrailPoint(val x: Float, val y: Float, val timeMs: Long, val speedNorm: Float)
    data class RippleWave(val x: Float, val y: Float, val startMs: Long)

    var lastTouchRoot by mutableStateOf(Offset.Unspecified)
        private set

    var touchActive by mutableStateOf(false)
        private set

    var releaseTimeMs by mutableFloatStateOf(0f)
        private set

    /**
     * Trigger counter สำหรับแจ้ง View วาดเฟรมใหม่เฉพาะตอนมีการสัมผัสเท่านั้น (0% idle CPU)
     */
    @Volatile
    var lastEventMs: Long = 0L
        private set

    @Volatile
    var lastX: Float = -1000f
        private set

    @Volatile
    var lastY: Float = -1000f
        private set

    @Volatile
    var isDown: Boolean = false
        private set

    @Volatile
    var lastReleaseMs: Long = 0L
        private set

    @Volatile
    private var prevMoveX: Float = 0f
    @Volatile
    private var prevMoveY: Float = 0f
    @Volatile
    private var prevMoveMs: Long = 0L

    private val lock = Any()
    private val trailBuffer = ArrayDeque<TrailPoint>(MAX_TRAIL_POINTS)
    private val rippleBuffer = ArrayDeque<RippleWave>(MAX_RIPPLES)

    @Volatile
    private var activeOverlayView: TouchGlowOverlayView? = null

    internal fun attach(view: TouchGlowOverlayView) {
        activeOverlayView = view
    }

    internal fun detach(view: TouchGlowOverlayView) {
        if (activeOverlayView === view) {
            activeOverlayView = null
        }
    }

    fun onMotionEvent(ev: MotionEvent) {
        val now = SystemClock.uptimeMillis()
        val x = ev.rawX
        val y = ev.rawY

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isDown = true
                lastX = x
                lastY = y
                prevMoveX = x
                prevMoveY = y
                prevMoveMs = now
                lastEventMs = now
                lastTouchRoot = Offset(x, y)
                touchActive = true
                synchronized(lock) {
                    trailBuffer.addLast(TrailPoint(x, y, now, 0f))
                    while (trailBuffer.size > MAX_TRAIL_POINTS) trailBuffer.removeFirst()
                    rippleBuffer.addLast(RippleWave(x, y, now))
                    while (rippleBuffer.size > MAX_RIPPLES) rippleBuffer.removeFirst()
                }
                activeOverlayView?.wakeUp()
            }

            MotionEvent.ACTION_MOVE -> {
                val dt = (now - prevMoveMs).coerceAtLeast(1L).toFloat()
                val dist = hypot(x - prevMoveX, y - prevMoveY)
                val speedNorm = ((dist / dt) / 2.2f).coerceIn(0f, 1f)
                prevMoveX = x
                prevMoveY = y
                prevMoveMs = now
                lastX = x
                lastY = y
                lastEventMs = now
                lastTouchRoot = Offset(x, y)
                if (dist > 3f) {
                    synchronized(lock) {
                        trailBuffer.addLast(TrailPoint(x, y, now, speedNorm))
                        while (trailBuffer.size > MAX_TRAIL_POINTS) trailBuffer.removeFirst()
                    }
                }
                activeOverlayView?.wakeUp()
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDown = false
                lastX = x
                lastY = y
                lastReleaseMs = now
                lastEventMs = now
                touchActive = false
                releaseTimeMs = now.toFloat()
                activeOverlayView?.wakeUp()
            }
        }
    }

    /**
     * ความเข้มแสง 0..1 ณ เวลาปัจจุบัน (ใช้กับ AGSL Specular Rim Lighting บนการ์ดและปุ่ม)
     */
    fun currentLightIntensity(nowMs: Long = SystemClock.uptimeMillis()): Float {
        if (lastEventMs == 0L) return 0f
        if (isDown) return 1f
        val elapsed = (nowMs - lastReleaseMs).coerceAtLeast(0L).toFloat()
        val fade = exp(-elapsed / GLOW_FADE_TAU_MS)
        return if (fade < 0.008f) 0f else fade
    }

    internal fun snapshotTrail(nowMs: Long, out: MutableList<TrailPoint>) {
        out.clear()
        synchronized(lock) {
            while (trailBuffer.isNotEmpty() && nowMs - trailBuffer.first().timeMs > TRAIL_LIFE_MS) {
                trailBuffer.removeFirst()
            }
            out.addAll(trailBuffer)
        }
    }

    internal fun snapshotRipples(nowMs: Long, out: MutableList<RippleWave>) {
        out.clear()
        synchronized(lock) {
            while (rippleBuffer.isNotEmpty() && nowMs - rippleBuffer.first().startMs > RIPPLE_LIFE_MS) {
                rippleBuffer.removeFirst()
            }
            out.addAll(rippleBuffer)
        }
    }

    internal const val TRAIL_LIFE = TRAIL_LIFE_MS
    internal const val RIPPLE_LIFE = RIPPLE_LIFE_MS
}

/**
 * Hardware-accelerated Touch Glow Overlay View (ไม่ขวาง/ไม่ consume touch 100%):
 * - Dark mode: Ambient Radial Glow (#00E5FF + #007AFF + #7C4DFF) ด้วย PorterDuff.Mode.ADD
 * - Light mode: แสงพาสเทลฟ้า-ขาวนุ่มละมุน
 * - Expanding Ripple Wave / Lens Halo + Motion Trail เวลากวาดนิ้วเร็ว
 * - Exponential Fade Out (~350–500ms) และหยุด invalidate เองเมื่อดับสนิท (0% idle GPU)
 */
class TouchGlowOverlayView(context: Context) : View(context) {
    private var isDarkMode: Boolean = false
    private val locOnScreen = IntArray(2)
    private val scratchTrail = ArrayList<GlobalTouchGlowState.TrailPoint>(24)
    private val scratchRipples = ArrayList<GlobalTouchGlowState.RippleWave>(8)
    private val density = context.resources.displayMetrics.density

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val addMode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    private val normalMode: PorterDuffXfermode? = null

    init {
        isClickable = false
        isFocusable = false
        isFocusableInTouchMode = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
        setLayerType(LAYER_TYPE_HARDWARE, null)
        applyBlendMode()
    }

    fun setDarkGlass(dark: Boolean) {
        if (isDarkMode != dark) {
            isDarkMode = dark
            applyBlendMode()
            invalidate()
        }
    }

    private fun applyBlendMode() {
        val mode = if (isDarkMode) addMode else normalMode
        glowPaint.xfermode = mode
        trailPaint.xfermode = mode
        ripplePaint.xfermode = mode
        haloPaint.xfermode = mode
    }

    fun wakeUp() {
        postInvalidateOnAnimation()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        GlobalTouchGlowState.attach(this)
    }

    override fun onDetachedFromWindow() {
        GlobalTouchGlowState.detach(this)
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean = false

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val intensity = GlobalTouchGlowState.currentLightIntensity(now)
        // ล้าง buffer เก่าเพื่อไม่ให้สะสมในหน่วยความจำ
        GlobalTouchGlowState.snapshotTrail(now, scratchTrail)
        GlobalTouchGlowState.snapshotRipples(now, scratchRipples)

        if (intensity <= 0.008f) {
            return
        }

        getLocationOnScreen(locOnScreen)
        val ox = locOnScreen[0].toFloat()
        val oy = locOnScreen[1].toFloat()

        // แสงแตะ/เลื่อนจอแบบจางๆ นุ่มละมุนเท่านั้น (ตัดแสงฟ้า Motion Trail และวง Ripple ออก)
        val gx = GlobalTouchGlowState.lastX - ox
        val gy = GlobalTouchGlowState.lastY - oy
        val radius = (58f + 16f * intensity) * density

        val colors = if (isDarkMode) {
            intArrayOf(
                Color.argb((26f * intensity).toInt().coerceIn(0, 255), 255, 255, 255),
                Color.argb((11f * intensity).toInt().coerceIn(0, 255), 220, 230, 245),
                Color.TRANSPARENT
            )
        } else {
            intArrayOf(
                Color.argb((38f * intensity).toInt().coerceIn(0, 255), 255, 255, 255),
                Color.argb((14f * intensity).toInt().coerceIn(0, 255), 255, 255, 255),
                Color.TRANSPARENT
            )
        }
        val stops = floatArrayOf(0f, 0.45f, 1f)
        glowPaint.shader = RadialGradient(gx, gy, radius, colors, stops, Shader.TileMode.CLAMP)
        canvas.drawCircle(gx, gy, radius, glowPaint)

        // ขอเฟรมถัดไปเฉพาะตอนแสงยังค่อยๆ จางหายอยู่เท่านั้น (0% idle GPU)
        postInvalidateOnAnimation()
    }
}

@Composable
fun TouchGlowOverlay(
    isDarkGlass: Boolean,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            TouchGlowOverlayView(ctx).apply {
                setDarkGlass(isDarkGlass)
            }
        },
        update = { view ->
            view.setDarkGlass(isDarkGlass)
        },
        modifier = modifier
    )
}
