package com.findx9.touchbooster

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Build
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * แผ่นวัดค่า Touch Sampling Rate ความแม่นยำสูงระดับนาโนวินาที
 * รองรับทั้งธีม Light Liquid Glass และ Dark Liquid Glass
 */
class TouchTestView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onHzUpdated: ((currentHz: Double, peakHz: Double) -> Unit)? = null

    private var darkMode: Boolean = false

    private val bgPaint = Paint().apply {
        color = Color.parseColor("#E6ECF6")
        style = Paint.Style.FILL
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        style = Paint.Style.STROKE
        strokeWidth = 1.4f
    }

    private val trailGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#440A84FF")
        style = Paint.Style.STROKE
        strokeWidth = 16f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0A84FF")
        style = Paint.Style.STROKE
        strokeWidth = 5.5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0A84FF")
        style = Paint.Style.FILL
    }

    private val dotHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private val path = Path()
    private var lastEventNanos = 0L
    private var currentX = -1f
    private var currentY = -1f
    private var peakHz = 0.0
    private val samples = ArrayDeque<Double>()

    fun setDarkTheme(isDark: Boolean) {
        if (darkMode == isDark) return
        darkMode = isDark
        if (isDark) {
            bgPaint.color = Color.parseColor("#0B101B")
            gridPaint.color = Color.parseColor("#1D2738")
            trailGlowPaint.color = Color.parseColor("#4400E5A0")
            trailPaint.color = Color.parseColor("#00E5A0")
            dotPaint.color = Color.WHITE
            dotHaloPaint.color = Color.parseColor("#00E5A0")
        } else {
            bgPaint.color = Color.parseColor("#E6ECF6")
            gridPaint.color = Color.parseColor("#CBD5E1")
            trailGlowPaint.color = Color.parseColor("#440A84FF")
            trailPaint.color = Color.parseColor("#0A84FF")
            dotPaint.color = Color.parseColor("#0A84FF")
            dotHaloPaint.color = Color.WHITE
        }
        invalidate()
    }

    private fun eventTimestampNanos(event: MotionEvent): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            event.eventTimeNanos
        } else {
            event.eventTime * 1_000_000L
        }
    }

    private fun historicalTimestampNanos(event: MotionEvent, pos: Int): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            event.getHistoricalEventTimeNanos(pos)
        } else {
            event.getHistoricalEventTime(pos) * 1_000_000L
        }
    }

    private fun recordTimestamp(timeNanos: Long) {
        if (lastEventNanos > 0L) {
            val dt = timeNanos - lastEventNanos
            if (dt in 500_000L..50_000_000L) {
                val hz = 1_000_000_000.0 / dt.toDouble()
                samples.addLast(hz)
                if (samples.size > 20) samples.removeFirst()
                val avg = samples.average()
                if (avg > peakHz) peakHz = avg
                onHzUpdated?.invoke(avg, peakHz)
            }
        }
        lastEventNanos = timeNanos
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                path.reset()
                path.moveTo(event.x, event.y)
                currentX = event.x
                currentY = event.y
                lastEventNanos = eventTimestampNanos(event)
                samples.clear()
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val historySize = event.historySize
                for (i in 0 until historySize) {
                    val hx = event.getHistoricalX(i)
                    val hy = event.getHistoricalY(i)
                    path.lineTo(hx, hy)
                    recordTimestamp(historicalTimestampNanos(event, i))
                }
                path.lineTo(event.x, event.y)
                currentX = event.x
                currentY = event.y
                recordTimestamp(eventTimestampNanos(event))
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                lastEventNanos = 0L
                currentX = -1f
                currentY = -1f
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val step = 64f
        var x = step
        while (x < width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
            x += step
        }
        var y = step
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
            y += step
        }

        canvas.drawPath(path, trailGlowPaint)
        canvas.drawPath(path, trailPaint)
        if (currentX >= 0f && currentY >= 0f) {
            canvas.drawCircle(currentX, currentY, 11f, dotPaint)
            canvas.drawCircle(currentX, currentY, 11f, dotHaloPaint)
        }
    }

    fun resetPeak() {
        peakHz = 0.0
        samples.clear()
        path.reset()
        currentX = -1f
        currentY = -1f
        invalidate()
    }
}
