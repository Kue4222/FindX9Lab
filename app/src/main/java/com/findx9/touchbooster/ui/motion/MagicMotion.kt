package com.findx9.touchbooster.ui.motion

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * ศูนย์รวมระบบ Spring Physics & Interruptible Motion สำหรับ GPU Lens & iOS Control Center (120–240 FPS)
 */
object MagicMotion {
    // 1. Snappy (ปุ่ม / การ์ดทั่วไป): stiffness = 500f, dampingRatio = 0.66f
    fun <T> snappySpring(): SpringSpec<T> = spring(
        dampingRatio = 0.66f,
        stiffness = 500f
    )

    // 1b. Bouncy Pill (Bottom Nav Pill & Hz Mode Pill): stiffness = 360f, dampingRatio = 0.66f
    fun <T> bouncyPillSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.66f,
        stiffness = 360f
    )

    // 1c. Bouncy Switch Thumb (Keep-Alive / Overlay): stiffness = 500f, dampingRatio = 0.64f
    fun <T> bouncySwitchSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.64f,
        stiffness = 500f
    )

    // 1d. Bouncy Card & Button Press-Release: dampingRatio = 0.66f
    fun <T> bouncyPressSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.66f,
        stiffness = 480f
    )

    // 2. Liquid Card & Sheet: stiffness = 380f, dampingRatio = 0.80f
    fun <T> liquidCardSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.80f,
        stiffness = 380f
    )

    // 3. Control Center Pull-Down Expansion: stiffness = 380f, dampingRatio = 0.82f
    fun <T> controlCenterSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 380f
    )

    // 4. Heavy Depth (Background Scale / Deep Overlay): stiffness = 260f, dampingRatio = 0.90f
    fun <T> heavyDepthSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.90f,
        stiffness = 260f
    )

    fun isReducedMotionEnabled(context: Context): Boolean {
        return try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }

    fun performClockTick(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun performConfirm(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }
}

@Stable
class GlassPressState {
    var isPressed by mutableStateOf(false)
    var touchOffset by mutableStateOf(Offset.Unspecified)
}

@Composable
fun rememberGlassPressState(): GlassPressState = remember { GlassPressState() }

/**
 * Dynamic Glass Press & Specular Highlight (100% Interruptible):
 * - กดลง: scale = 0.95f + Haptic CLOCK_TICK + เลื่อนจุด Specular Glow ตามนิ้ว (x, y)
 * - ปล่อย: ดีดกลับด้วย Snappy Spring (650f / 0.78f) + Haptic CONFIRM เมื่อคลิกสำเร็จ
 */
fun Modifier.liquidGlassPress(
    enabled: Boolean = true,
    pressedScale: Float = 0.95f,
    glowColor: Color = Color.White,
    pressState: GlassPressState? = null,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    val view = LocalView.current
    val state = pressState ?: rememberGlassPressState()

    val scale by animateFloatAsState(
        targetValue = if (state.isPressed && enabled) pressedScale else 1f,
        animationSpec = MagicMotion.bouncyPressSpring(),
        label = "magic_press_scale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (state.isPressed && enabled) 1f else 0f,
        animationSpec = MagicMotion.bouncyPressSpring(),
        label = "magic_press_glow"
    )

    this
        .graphicsLayer {
            clip = false
            scaleX = scale
            scaleY = scale
            compositingStrategy = if (scale != 1f) {
                CompositingStrategy.Offscreen
            } else {
                CompositingStrategy.Auto
            }
        }
        .drawWithContent {
            drawContent()
            if (glowAlpha > 0.01f && state.touchOffset != Offset.Unspecified) {
                val radius = size.maxDimension * 0.62f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = 0.34f * glowAlpha),
                            glowColor.copy(alpha = 0.12f * glowAlpha),
                            Color.Transparent
                        ),
                        center = state.touchOffset,
                        radius = radius
                    ),
                    center = state.touchOffset,
                    radius = radius
                )
            }
        }
        .pointerInput(enabled, onClick) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                state.isPressed = true
                state.touchOffset = down.position
                MagicMotion.performClockTick(view)

                val up = waitForUpOrCancellation()
                state.isPressed = false
                if (up != null) {
                    state.touchOffset = up.position
                    if (onClick != null) {
                        MagicMotion.performConfirm(view)
                        onClick()
                    }
                }
            }
        }
}

/**
 * Staggered Entrance ตอนเปิดแอป (translationY = 48px -> 0, alpha = 0 -> 1 รวมไม่เกิน 450ms)
 */
fun Modifier.staggeredGlassEntrance(
    index: Int,
    stepDelayMs: Long = 34L
): Modifier = composed {
    val context = LocalContext.current
    val reducedMotion = remember { MagicMotion.isReducedMotionEnabled(context) }
    var visible by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(index) {
        if (!reducedMotion) {
            delay((index * stepDelayMs).coerceAtMost(240L))
            visible = true
        }
    }

    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = MagicMotion.liquidCardSpring(),
        label = "stagger_entrance_$index"
    )

    this.graphicsLayer {
        translationY = (1f - progress) * 48f
        alpha = progress.coerceIn(0f, 1f)
    }
}

/**
 * Control Center Backdrop Depth & Static Blur Layer:
 * เมื่อเปิดหน้าต่างตั้งค่า HBP5 หรือ Panel Overlay แบบ Control Center:
 * - พื้นหลัง Zoom-Out นุ่มนวล (scale = 0.94f) + Dim ลง
 * - ใช้ Static Cached Blur RenderEffect (ค่าคงที่ 42px สร้างครั้งเดียว ห้ามเปลี่ยน blurRadius รายเฟรมเด็ดขาด!)
 *   ทำให้ได้ฟีล iOS Control Center ลึกมีมิติโดยเฟรมไม่ตกบน 120–240Hz
 */
fun Modifier.backgroundDepthLayer(isSheetOpen: Boolean): Modifier = composed {
    val context = LocalContext.current
    val reducedMotion = remember { MagicMotion.isReducedMotionEnabled(context) }

    val scale by animateFloatAsState(
        targetValue = if (isSheetOpen) 0.94f else 1f,
        animationSpec = MagicMotion.controlCenterSpring(),
        label = "cc_bg_scale"
    )
    val dimAlpha by animateFloatAsState(
        targetValue = if (isSheetOpen) 0.72f else 1f,
        animationSpec = MagicMotion.controlCenterSpring(),
        label = "cc_bg_alpha"
    )

    // สร้าง Static Blur RenderEffect เพียงครั้งเดียว (API 31+) — ไม่สร้างใหม่รายเฟรม!
    val staticDeepBlur = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffect.createBlurEffect(42f, 42f, Shader.TileMode.CLAMP).asComposeRenderEffect()
        } else {
            null
        }
    }

    val keepBlurred = isSheetOpen || scale < 0.995f

    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = dimAlpha
        renderEffect = if (keepBlurred && !reducedMotion) staticDeepBlur else null
    }
}

/**
 * ตัวเลขวิ่งแนวตั้งแบบ Rolling Number / Vertical Counter (clip + crossfade สะอาด ไม่ซ้อนตัวเลขเก่าค้าง)
 */
@Composable
fun RollingNumberText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    fontFamily: FontFamily = FontFamily.Default,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.clipToBounds()) {
        text.forEachIndexed { idx, ch ->
            AnimatedContent(
                targetState = ch,
                modifier = Modifier.clipToBounds(),
                transitionSpec = {
                    val goingUp = targetState >= initialState
                    val enter = slideInVertically(animationSpec = MagicMotion.snappySpring()) { h ->
                        if (goingUp) h else -h
                    } + fadeIn(animationSpec = tween(durationMillis = 120))
                    val exit = slideOutVertically(animationSpec = tween(durationMillis = 110)) { h ->
                        if (goingUp) -h else h
                    } + fadeOut(animationSpec = tween(durationMillis = 90))
                    (enter togetherWith exit).using(SizeTransform(clip = true))
                },
                label = "rolling_char_$idx"
            ) { digit ->
                Text(
                    text = digit.toString(),
                    color = color,
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Staggered Reveal สำหรับคอนเทนต์ภายใน Control Center Sheet (ห่างกัน 25–40ms)
 */
@Composable
fun StaggeredSheetItem(
    order: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = remember { MagicMotion.isReducedMotionEnabled(context) }
    var shown by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            delay((order * 30L).coerceAtMost(180L))
            shown = true
        }
    }

    val p by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = MagicMotion.controlCenterSpring(),
        label = "sheet_stagger_$order"
    )

    Box(
        modifier = modifier.graphicsLayer {
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * -18f
            val s = 0.94f + 0.06f * p
            scaleX = s
            scaleY = s
        }
    ) {
        content()
    }
}

/**
 * Predictive Back Wrapper สำหรับ Control Center Panel
 */
@Composable
fun PredictiveBackGlassContainer(
    enabled: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (backProgress: Float) -> Unit
) {
    var rawProgress by remember { mutableFloatStateOf(0f) }
    var swipeDirection by remember { mutableFloatStateOf(1f) }

    PredictiveBackHandler(enabled = enabled) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                rawProgress = backEvent.progress.coerceIn(0f, 1f)
                swipeDirection = if (backEvent.swipeEdge == 0) 1f else -1f
            }
            rawProgress = 0f
            onDismiss()
        } catch (_: CancellationException) {
            rawProgress = 0f
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = MagicMotion.snappySpring(),
        label = "predictive_back_progress"
    )

    Box(
        modifier = modifier.graphicsLayer {
            val scale = 1f - animatedProgress * 0.12f
            scaleX = scale
            scaleY = scale
            translationX = animatedProgress * swipeDirection * 52f
            translationY = -animatedProgress * 32f
            alpha = 1f - animatedProgress * 0.28f
        }
    ) {
        content(animatedProgress)
    }
}
