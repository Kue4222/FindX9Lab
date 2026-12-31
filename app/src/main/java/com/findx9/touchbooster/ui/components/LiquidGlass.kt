package com.findx9.touchbooster.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.findx9.touchbooster.ui.motion.MagicMotion
import com.findx9.touchbooster.ui.motion.liquidGlassPress
import com.findx9.touchbooster.ui.motion.rememberGlassPressState
import com.findx9.touchbooster.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * สร้าง Grain Noise Bitmap ขนาดเล็ก (64x64) เพียงครั้งเดียวเพื่อลด Gradient Banding (0 allocation ใน onDraw)
 */
private fun createSubtleGrainShaderBrush(isDark: Boolean): ShaderBrush {
    val size = 64
    val pixels = IntArray(size * size)
    var seed = 0x5A17C3E1
    val alpha = if (isDark) 7 else 6 // ~0.024–0.027 alpha
    for (i in pixels.indices) {
        seed = seed * 1664525 + 1013904223
        val luma = (seed ushr 24) and 0xFF
        pixels[i] = (alpha shl 24) or (luma shl 16) or (luma shl 8) or luma
    }
    val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    return ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/**
 * Ambient Mesh / Aurora Background (0 allocation ใน onDraw เพื่อความลื่น 120Hz นิ่งๆ):
 * - Dark Mode: พื้นหลัง #070A12 -> #0C1222 + Soft Radial Orbs (Cyan / Indigo / Violet / Mint) ขยับนุ่มๆ ช้าๆ
 * - Light Mode: พื้นหลัง #EEF3F9 -> #E5EDF7 + Soft Pastel Orbs (Sky / Lavender / Mint)
 * - Texture Grain บางๆ (~0.025 alpha) ลดอาการ Gradient Banding + Fine Grid / วงแหวนจางๆ ให้เลนส์หักเหได้จริง
 */
@Composable
fun LiquidGlassBackdrop(modifier: Modifier = Modifier) {
    val glass = LocalLiquidGlass.current
    val context = LocalContext.current
    val reducedMotion = remember { MagicMotion.isReducedMotionEnabled(context) }
    val grainBrush = remember(glass.isDark) { createSubtleGrainShaderBrush(glass.isDark) }

    val driftPhaseState = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "aurora_mesh_drift")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aurora_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val bgBrush = Brush.verticalGradient(colors = listOf(glass.bgTop, glass.bgBottom))

                // Pre-allocate RadialGradient ที่จุด (0, 0) แล้วใช้ translate() ตอนวาด -> 0 allocation ทุกเฟรมที่ 120Hz!
                data class AuroraOrb(
                    val brush: Brush,
                    val baseX: Float,
                    val baseY: Float,
                    val radius: Float,
                    val driftX: Float,
                    val driftY: Float,
                    val phaseMul: Float
                )

                val orbs = if (glass.isDark) {
                    val rCyan = w * 0.72f
                    val rIndigo = w * 0.68f
                    val rViolet = w * 0.66f
                    val rMint = w * 0.56f
                    listOf(
                        AuroraOrb(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF00E5FF).copy(alpha = 0.24f), Color(0xFF00E5FF).copy(alpha = 0.06f), Color.Transparent),
                                center = Offset.Zero,
                                radius = rCyan
                            ),
                            baseX = w * 0.12f, baseY = h * 0.12f, radius = rCyan,
                            driftX = w * 0.05f, driftY = h * 0.03f, phaseMul = 1.0f
                        ),
                        AuroraOrb(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF6366F1).copy(alpha = 0.24f), Color(0xFF4F46E5).copy(alpha = 0.07f), Color.Transparent),
                                center = Offset.Zero,
                                radius = rIndigo
                            ),
                            baseX = w * 0.90f, baseY = h * 0.36f, radius = rIndigo,
                            driftX = -w * 0.045f, driftY = h * 0.035f, phaseMul = 0.8f
                        ),
                        AuroraOrb(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF8B5CF6).copy(alpha = 0.22f), Color(0xFF7C3AED).copy(alpha = 0.05f), Color.Transparent),
                                center = Offset.Zero,
                                radius = rViolet
                            ),
                            baseX = w * 0.20f, baseY = h * 0.78f, radius = rViolet,
                            driftX = w * 0.055f, driftY = -h * 0.03f, phaseMul = 1.1f
                        ),
                        AuroraOrb(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF00E5A0).copy(alpha = 0.17f), Color.Transparent),
                                center = Offset.Zero,
                                radius = rMint
                            ),
                            baseX = w * 0.82f, baseY = h * 0.90f, radius = rMint,
                            driftX = -w * 0.04f, driftY = -h * 0.025f, phaseMul = 0.9f
                        )
                    )
                } else {
                    val rSky = w * 0.74f
                    val rLavender = w * 0.68f
                    val rMint = w * 0.64f
                    listOf(
                        AuroraOrb(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.26f), Color(0xFF7DD3FC).copy(alpha = 0.08f), Color.Transparent),
                                center = Offset.Zero,
                                radius = rSky
                            ),
                            baseX = w * 0.12f, baseY = h * 0.11f, radius = rSky,
                            driftX = w * 0.05f, driftY = h * 0.03f, phaseMul = 1.0f
                        ),
                        AuroraOrb(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFA78BFA).copy(alpha = 0.24f), Color(0xFFC4B5FD).copy(alpha = 0.07f), Color.Transparent),
                                center = Offset.Zero,
                                radius = rLavender
                            ),
                            baseX = w * 0.92f, baseY = h * 0.40f, radius = rLavender,
                            driftX = -w * 0.045f, driftY = h * 0.035f, phaseMul = 0.85f
                        ),
                        AuroraOrb(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF34D399).copy(alpha = 0.24f), Color(0xFF6EE7B7).copy(alpha = 0.07f), Color.Transparent),
                                center = Offset.Zero,
                                radius = rMint
                            ),
                            baseX = w * 0.22f, baseY = h * 0.88f, radius = rMint,
                            driftX = w * 0.05f, driftY = -h * 0.03f, phaseMul = 1.1f
                        )
                    )
                }

                // Crisp Backdrop Geometry (แคชครั้งเดียว) เพื่อให้เลนส์หักเหเห็นเส้นโค้งสวยงาม
                val gridStepPx = 30.dp.toPx()
                val gridColor = if (glass.isDark) Color.White.copy(alpha = 0.05f) else Color(0xFF0F172A).copy(alpha = 0.045f)
                val ringStrokePx = 1.4.dp.toPx()
                val ringColorPrimary = if (glass.isDark) Color.White.copy(alpha = 0.085f) else Color(0xFF0F172A).copy(alpha = 0.048f)
                val ringColorAccent = if (glass.isDark) Color(0xFF00E5FF).copy(alpha = 0.095f) else Color(0xFF38BDF8).copy(alpha = 0.09f)
                val waveColor = if (glass.isDark) Color.White.copy(alpha = 0.075f) else Color(0xFF0F172A).copy(alpha = 0.042f)

                val hzWavePath = Path().apply {
                    val yBase = h * 0.205f
                    moveTo(0f, yBase)
                    cubicTo(w * 0.25f, yBase - 26.dp.toPx(), w * 0.50f, yBase + 28.dp.toPx(), w * 0.78f, yBase - 14.dp.toPx())
                    cubicTo(w * 0.90f, yBase - 30.dp.toPx(), w * 0.96f, yBase + 10.dp.toPx(), w, yBase - 4.dp.toPx())
                }

                val navWavePath = Path().apply {
                    val yBase = h * 0.91f
                    moveTo(0f, yBase + 12.dp.toPx())
                    cubicTo(w * 0.28f, yBase - 24.dp.toPx(), w * 0.62f, yBase + 22.dp.toPx(), w, yBase - 14.dp.toPx())
                }

                onDrawBehind {
                    val phase = driftPhaseState.value
                    LiquidGlassEnvironment.phaseState.floatValue = phase

                    // 1. Base deep gradient
                    drawRect(brush = bgBrush)

                    // 2. Soft moving Aurora Mesh Orbs (0 allocation via translate!)
                    for (orb in orbs) {
                        val ox = orb.baseX + cos(phase * orb.phaseMul) * orb.driftX
                        val oy = orb.baseY + sin(phase * orb.phaseMul) * orb.driftY
                        translate(left = ox, top = oy) {
                            drawCircle(brush = orb.brush, center = Offset.Zero, radius = orb.radius)
                        }
                    }

                    // 3. Fine Grid 1px (ระยะ 30dp)
                    var gx = gridStepPx
                    while (gx < w) {
                        drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                        gx += gridStepPx
                    }
                    var gy = gridStepPx
                    while (gy < h) {
                        drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                        gy += gridStepPx
                    }

                    // 4. วงแหวน & เส้นโค้งเรขาคณิตจางๆ
                    drawCircle(color = ringColorAccent, radius = w * 0.44f, center = Offset(w * 0.16f, h * 0.19f), style = Stroke(width = ringStrokePx))
                    drawCircle(color = ringColorPrimary, radius = w * 0.52f, center = Offset(w * 0.90f, h * 0.46f), style = Stroke(width = ringStrokePx))
                    drawCircle(color = ringColorAccent, radius = w * 0.46f, center = Offset(w * 0.48f, h * 0.93f), style = Stroke(width = ringStrokePx))
                    drawPath(path = hzWavePath, color = waveColor, style = Stroke(width = ringStrokePx, cap = StrokeCap.Round))
                    drawPath(path = navWavePath, color = waveColor, style = Stroke(width = ringStrokePx, cap = StrokeCap.Round))

                    // 5. Subtle Texture Grain (~0.025 alpha) ลด Gradient Banding
                    drawRect(brush = grainBrush)
                }
            }
    )
}

/**
 * การ์ดกระจกใสที่จับภาพ Backdrop จริงเข้า AGSL Ultimate Optical Lens Shader
 * - Light Glass (App Store / Settings): ขาวบางโปร่งแสง (alpha ~0.10) + เงาฟุ้งนุ่ม + ขอบแก้วคม
 * - Dark Glass (iOS Clock): กระจกใสโปร่งแสง (alpha ~0.06) + ขอบแสงทแยงคมชัด
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    fillColor: Color? = null,
    accentBorderColor: Color? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlass.current
    val backdropNodes = LocalBackdropNodes.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val accent = accentBorderColor ?: glass.accentBlue
    val pressState = rememberGlassPressState()

    val pressGlow by animateFloatAsState(
        targetValue = if (pressState.isPressed && enabled) 1f else 0f,
        animationSpec = MagicMotion.snappySpring(),
        label = "card_optical_glow"
    )

    val interactiveModifier = if (onClick != null) {
        Modifier.liquidGlassPress(
            enabled = enabled,
            pressedScale = 0.97f,
            glowColor = if (accentBorderColor != null) accent else Color.White,
            pressState = pressState,
            onClick = onClick
        )
    } else {
        Modifier
    }

    // Inner Specular Rim / Bevel Border 1dp (ซ้ายบนสว่างกว่า ขวาล่างจางกว่า)
    val bevelBorderModifier = Modifier.border(
        width = 1.dp,
        brush = Brush.linearGradient(
            colors = if (accentBorderColor != null) {
                listOf(
                    Color.White.copy(alpha = if (glass.isDark) 0.52f else 0.92f),
                    accentBorderColor.copy(alpha = if (glass.isDark) 0.48f else 0.55f),
                    Color.White.copy(alpha = if (glass.isDark) 0.14f else 0.34f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = if (glass.isDark) 0.38f else 0.90f),
                    Color.White.copy(alpha = if (glass.isDark) 0.14f else 0.42f),
                    Color.White.copy(alpha = if (glass.isDark) 0.06f else 0.18f)
                )
            }
        ),
        shape = shape
    )

    // คอนทราสต์พื้นผิวกระจกที่อ่านตัวอักษรชัดเจนทั้งโหมดสว่างและมืด (ไม่ขาวฟุ้งและไม่มืดทึบ)
    val surfaceVeil = fillColor ?: if (glass.isDark) Color(0x460B1120) else Color(0x6EFFFFFF)

    Box(
        modifier = modifier
            .zIndex(if (pressGlow > 0.02f) 16f else 0f)
            .then(interactiveModifier)
            .alpha(if (enabled) 1f else 0.56f)
            .graphicsLayer { clip = false }
    ) {
        // แยกชั้นพื้นหลังที่ clip ขอบโค้งออกจากการ์ด เพื่อให้ลูก (เช่น LiquidGlassSwitch) พองล้นขอบการ์ดได้โดยไม่โดนตัด!
        Box(
            modifier = Modifier
                .matchParentSize()
                .shadow(
                    elevation = if (glass.isDark) 10.dp else 14.dp,
                    shape = shape,
                    ambientColor = glass.glassShadow,
                    spotColor = glass.glassShadow
                )
                .clip(shape)
                .realBackdropGpuLensSurface(
                    sourceNode = backdropNodes?.envBackdropNode,
                    cornerRadius = cornerRadius,
                    pressProgress = pressGlow,
                    tintAlpha = if (glass.isDark) 0.032f else 0.048f,
                    touchOffset = pressState.touchOffset,
                    applyLensShader = true,
                    staticBlurPx = 14f // True Backdrop Blur (API 31+, static cached) ให้แสง Aurora เบลอทะลุการ์ดจริง!
                )
                .background(surfaceVeil)
                .then(bevelBorderModifier)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { clip = false },
            content = content
        )
    }
}

/**
 * State กลางสำหรับเชื่อม LiquidGlassSwitch เข้ากับทั้งใบการ์ด (Keep-Alive / Overlay Tile):
 * ทำให้ AGSL GPU Lens ของตัว thumb จับภาพ Backdrop จริงของทั้งการ์ด (ขอบรางสีเขียว/เทา,
 * สัญลักษณ์ I / O, ชื่อหัวข้อ, ขอบการ์ด และข้อความคำอธิบายด้านล่าง) มาบิดโค้งและซูม 1.32x
 * ใน GPU Pass เดียวโดยไม่มี RenderNode Cycle 100%!
 */
@Stable
class SwitchLensHostState {
    var hostRootOffset by mutableStateOf(Offset.Zero)
    var lensRectInHost by mutableStateOf(Rect.Zero)
    var lensRadiusPx by mutableFloatStateOf(0f)
    var pressProgress by mutableFloatStateOf(0f)
    var velocity by mutableFloatStateOf(0f)
    var touchOffsetInHost by mutableStateOf(Offset.Unspecified)
    var isActive by mutableStateOf(false)
}

@Composable
fun Modifier.switchLensBackdropHost(state: SwitchLensHostState): Modifier {
    val glass = LocalLiquidGlass.current
    val useCardHostLens = (state.isActive || state.pressProgress > 0.01f) &&
        state.lensRectInHost.width > 1f && state.lensRectInHost.height > 1f
    val hostEffectModifier = if (useCardHostLens) {
        Modifier.gpuLensBackdropEffect(
            lensRect = state.lensRectInHost,
            lensRadiusPx = state.lensRadiusPx,
            pressProgress = state.pressProgress,
            velocity = state.velocity,
            bevelWidth = 0.26f + 0.17f * state.pressProgress, // 0.26 -> 0.43 ของครึ่งความสูง thumb
            chromaPx = 2.2f + 2.8f * state.pressProgress + 0.8f * state.velocity, // 2.2px -> 5.8px prism rim
            magRest = 1.14f,
            magPress = 1.28f,
            tintAlpha = if (glass.isDark) 0.032f else 0.048f,
            clipOutside = false,
            touchOffset = state.touchOffsetInHost
        )
    } else {
        // ตอนยังไม่กด: ไม่ใส่ RenderEffect ระดับการ์ดเด็ดขาด -> ป้องกันตัวหนังสือหัวข้อการ์ดโดนดัดเพี้ยน 100%!
        Modifier
    }
    return this
        .zIndex(if (useCardHostLens) 60f else 1f)
        .graphicsLayer { clip = false }
        .onGloballyPositioned { coords ->
            state.hostRootOffset = coords.positionInRoot()
        }
        .then(hostEffectModifier)
}

/**
 * iOS Liquid Glass Switch (Keep-Alive & Overlay):
 * - รางขนาดใหญ่สมส่วนแบบ iOS: 76dp x 40dp, ตัว thumb ปกติ 42dp x 36dp
 * - ตอนยังไม่กด: จำกัด UV distortion ให้อยู่เฉพาะในวงรี thumb ภายในกล่องสวิตช์ ไม่ยุ่งกับหัวข้อการ์ด 100%
 * - ตอนกดค้างหรือลาก 1:1: หยดแก้วใสพองล้นขอบราง scaleX = 1.30f, scaleY = 1.44f (bevelWidth = 0.26 -> 0.43)
 * - ซูม 1.14x ปกติ -> 1.28x ตอนกด/ลาก + ขอบรุ้ง 4.2–5.8 px + หักเหขอบราง, I/O และขอบการ์ด/ข้อความด้านล่างจริง
 * - ฟิสิกส์เด้งนุ่ม (stiffness = 500f, dampingRatio = 0.64f) + Liquid Stretch ตาม velocityX
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color? = null,
    lensHostState: SwitchLensHostState? = null
) {
    val glass = LocalLiquidGlass.current
    val view = LocalView.current
    val density = LocalDensity.current

    val onTrack = activeColor ?: Color(0xFF34C759)
    val offTrack = if (glass.isDark) Color(0x70526075) else Color(0x5294A3B8)

    val outerWidth = 92.dp
    val outerHeight = 56.dp
    val trackWidth = 76.dp
    val trackHeight = 40.dp
    val restThumbW = 42.dp
    val restThumbH = 36.dp
    // ตอนกด/ลาก: scaleX = 1.30f (~54.6dp), scaleY = 1.44f (~51.8dp) พองล้นขอบราง 40dp บน-ล่างและซ้าย-ขวาชัดเจน
    val activeThumbW = 42.dp * 1.30f
    val activeThumbH = 36.dp * 1.44f

    val outerWPx = with(density) { outerWidth.toPx() }
    val outerHPx = with(density) { outerHeight.toPx() }
    val trackWPx = with(density) { trackWidth.toPx() }
    val trackHPx = with(density) { trackHeight.toPx() }
    val trackLeftPx = (outerWPx - trackWPx) / 2f
    val trackTopPx = (outerHPx - trackHPx) / 2f
    val restThumbWPx = with(density) { restThumbW.toPx() }
    val restThumbHPx = with(density) { restThumbH.toPx() }
    val activeThumbWPx = with(density) { activeThumbW.toPx() }
    val activeThumbHPx = with(density) { activeThumbH.toPx() }
    val innerMarginPx = with(density) { 2.dp.toPx() }
    val travelPx = (trackWPx - restThumbWPx - innerMarginPx * 2f).coerceAtLeast(1f)

    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var rawDragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    var dragVelocityNorm by remember { mutableFloatStateOf(0f) }
    var touchPos by remember { mutableStateOf(Offset.Unspecified) }
    var lastHalfState by remember(checked) { mutableStateOf(checked) }
    var switchRootOffset by remember { mutableStateOf(Offset.Zero) }

    val scope = rememberCoroutineScope()
    val deformX = remember { Animatable(1f) }
    val deformY = remember { Animatable(1f) }

    val targetFraction = if (isDragging) rawDragFraction else if (checked) 1f else 0f
    val visualFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = MagicMotion.bouncySwitchSpring(),
        label = "ios_switch_frac"
    )
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed || isDragging) 1f else 0f,
        animationSpec = MagicMotion.bouncySwitchSpring(),
        label = "ios_switch_press"
    )

    val isVisuallyOn = visualFraction >= 0.5f
    val trackColor by animateColorAsState(
        targetValue = if (isVisuallyOn) onTrack else offTrack,
        animationSpec = MagicMotion.bouncySwitchSpring(),
        label = "ios_switch_track"
    )

    val baseW = restThumbWPx + (activeThumbWPx - restThumbWPx) * pressProgress
    val baseH = restThumbHPx + (activeThumbHPx - restThumbHPx) * pressProgress
    val curW = baseW * deformX.value
    val curH = baseH * deformY.value
    val centerStart = trackLeftPx + innerMarginPx + restThumbWPx / 2f
    val centerX = centerStart + travelPx * visualFraction
    val centerY = outerHPx / 2f
    val dropletRect = Rect(
        left = centerX - curW / 2f,
        top = centerY - curH / 2f,
        right = centerX + curW / 2f,
        bottom = centerY + curH / 2f
    )

    // ซิงก์พิกัดหยดแก้วเข้า Host Tile (เพื่อจับภาพทั้งการ์ด + ขอบราง + I/O + คำอธิบายด้านล่างเข้า AGSL เดียวกัน!)
    if (lensHostState != null) {
        SideEffect {
            val delta = switchRootOffset - lensHostState.hostRootOffset
            lensHostState.lensRectInHost = dropletRect.translate(delta)
            lensHostState.lensRadiusPx = curH / 2f
            lensHostState.pressProgress = pressProgress
            lensHostState.velocity = dragVelocityNorm
            lensHostState.isActive = isPressed || isDragging
            lensHostState.touchOffsetInHost = if (touchPos == Offset.Unspecified) {
                Offset.Unspecified
            } else {
                touchPos + delta
            }
        }
    }

    val useCardHostNow = lensHostState != null && (isPressed || isDragging || pressProgress > 0.01f)
    val standaloneLensModifier = if (!useCardHostNow) {
        // ตอนปกติ: จำกัดเลนส์ให้อยู่เฉพาะในวงรี thumb ภายในกรอบ Switch เท่านั้น (ไม่ยุ่งกับหัวข้อการ์ด)
        Modifier.gpuLensBackdropEffect(
            lensRect = dropletRect,
            lensRadiusPx = curH / 2f,
            pressProgress = pressProgress,
            velocity = dragVelocityNorm,
            bevelWidth = 0.26f + 0.17f * pressProgress, // 0.26 -> 0.43
            chromaPx = 2.2f + 2.8f * pressProgress + 0.8f * dragVelocityNorm, // 2.2px -> 5.8px
            magRest = 1.14f,
            magPress = 1.28f,
            tintAlpha = if (glass.isDark) 0.032f else 0.048f,
            clipOutside = false,
            touchOffset = touchPos
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .zIndex(if (isPressed || isDragging || pressProgress > 0.02f) 60f else 1f)
            .size(width = outerWidth, height = outerHeight)
            .graphicsLayer { clip = false }
            .onGloballyPositioned { coords ->
                switchRootOffset = coords.positionInRoot()
            }
            .alpha(if (enabled) 1f else 0.5f)
            .pointerInput(enabled, checked) {
                if (!enabled) return@pointerInput
                val velocityTracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    isPressed = true
                    touchPos = down.position
                    MagicMotion.performClockTick(view)

                    var moved = false
                    val startX = down.position.x
                    val startFrac = if (checked) 1f else 0f
                    rawDragFraction = startFrac
                    lastHalfState = checked

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        touchPos = change.position
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val dx = change.position.x - startX
                        if (!moved && abs(dx) > 4.5f) {
                            moved = true
                            isDragging = true
                        }
                        if (moved) {
                            change.consume()
                            val vx = abs(velocityTracker.calculateVelocity().x)
                            val velNorm = (vx / 1400f).coerceIn(0f, 1f)
                            dragVelocityNorm = velNorm
                            val linear = startFrac + dx / travelPx
                            val hittingEdge = linear < -0.02f || linear > 1.02f
                            val elastic = when {
                                linear < 0f -> linear * 0.22f
                                linear > 1f -> 1f + (linear - 1f) * 0.22f
                                else -> linear
                            }
                            rawDragFraction = elastic.coerceIn(-0.14f, 1.14f)

                            if (hittingEdge) {
                                // กระแทกขอบราง -> หดสั้นลงเล็กน้อย (Squash)
                                val edgeDepth = (if (linear < 0f) -linear else linear - 1f).coerceIn(0f, 0.4f)
                                scope.launch {
                                    deformX.snapTo((1f - edgeDepth * 0.22f).coerceIn(0.90f, 1f))
                                    deformY.snapTo((1f + edgeDepth * 0.16f).coerceIn(1f, 1.08f))
                                }
                            } else {
                                // ลากเร็ว -> ยืดตามแกนเคลื่อนที่ (scaleX สูงสุด +1.14f, scaleY ลดเหลือ ~0.92f)
                                val stretchX = 1f + velNorm * 0.14f
                                val compressY = 1f - velNorm * 0.08f
                                scope.launch {
                                    deformX.snapTo(stretchX)
                                    deformY.snapTo(compressY)
                                }
                            }

                            val crossedOn = rawDragFraction >= 0.5f
                            if (crossedOn != lastHalfState) {
                                lastHalfState = crossedOn
                                MagicMotion.performClockTick(view)
                            }
                        }
                    }

                    val releaseVel = (abs(velocityTracker.calculateVelocity().x) / 1500f).coerceIn(0f, 1f)
                    val nextChecked = if (moved) rawDragFraction >= 0.5f else !checked
                    isPressed = false
                    isDragging = false
                    dragVelocityNorm = 0f

                    // จังหวะปล่อยนิ้ว -> หดสั้นลงชั่วขณะ (Squash) แล้วดีดกลับด้วย Bouncy Switch Spring (580f / 0.65f)
                    val squashX = (0.93f - releaseVel * 0.04f).coerceIn(0.89f, 0.94f)
                    val bulgeY = (1.05f + releaseVel * 0.03f).coerceIn(1.04f, 1.08f)
                    scope.launch {
                        deformX.snapTo(squashX)
                        deformX.animateTo(1f, MagicMotion.bouncySwitchSpring())
                    }
                    scope.launch {
                        deformY.snapTo(bulgeY)
                        deformY.animateTo(1f, MagicMotion.bouncySwitchSpring())
                    }

                    if (nextChecked != checked) {
                        MagicMotion.performConfirm(view)
                        onCheckedChange(nextChecked)
                    }
                }
            }
            .then(standaloneLensModifier),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackCr = CornerRadius(trackHPx / 2f, trackHPx / 2f)
            val trackTopLeft = Offset(trackLeftPx, trackTopPx)
            val trackSz = Size(trackWPx, trackHPx)

            drawRoundRect(color = trackColor, topLeft = trackTopLeft, size = trackSz, cornerRadius = trackCr)

            val onLineX = trackLeftPx + trackWPx * 0.24f
            drawLine(
                color = Color.White.copy(alpha = if (isVisuallyOn) 0.78f else 0.22f),
                start = Offset(onLineX, centerY - trackHPx * 0.20f),
                end = Offset(onLineX, centerY + trackHPx * 0.20f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White.copy(alpha = if (!isVisuallyOn) 0.78f else 0.22f),
                radius = trackHPx * 0.16f,
                center = Offset(trackLeftPx + trackWPx * 0.76f, centerY),
                style = Stroke(width = 1.8.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.68f), Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.52f)),
                    start = trackTopLeft,
                    end = Offset(trackLeftPx + trackWPx, trackTopPx + trackHPx)
                ),
                topLeft = trackTopLeft,
                size = trackSz,
                cornerRadius = trackCr,
                style = Stroke(width = 1.1.dp.toPx())
            )

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                val cr = CornerRadius(curH / 2f, curH / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = if (glass.isDark) 0.06f else 0.12f),
                    topLeft = dropletRect.topLeft,
                    size = dropletRect.size,
                    cornerRadius = cr
                )
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.85f))),
                    topLeft = dropletRect.topLeft,
                    size = dropletRect.size,
                    cornerRadius = cr,
                    style = Stroke(width = 1.3.dp.toPx())
                )
            }
        }
    }
}

/**
 * Hz Mode Pill (360Hz | 288Hz | 240Hz | Reset) แบบ Dual-Layer Selective Tinting + Oversized Fluid Lift:
 * - ชั้นล่าง (Outside Lens): ข้อความสีปกติ (ขาวในโหมดมืด / ดำในโหมดสว่าง) บนรางแก้วโปร่งแสง
 * - ชั้นบน (Inside Lens): ข้อความสี Accent (เขียว/ส้ม/ฟ้า/แดง) ถูก Clip & Warp ด้วย AGSL Ultimate Optical Lens ตัวเดียวกันเป๊ะ!
 *   เมื่อลาก Pill ผ่านครึ่งตัวอักษร ครึ่งที่อยู่ในเลนส์จะเปลี่ยนเป็นสี Accent ขยาย 1.16x และบิดโค้งขอบรุ้งทันที!
 * - Oversized Fluid Lift: ตอนกดค้าง/ลาก ตัวเลนส์พองล้นขอบรางบน–ล่าง (scaleY ~1.26x) โดยไม่โดนตัด!
 */
@Composable
fun LiquidGlassSlidingPill(
    labels: List<String>,
    selectedIndex: Int,
    runningIndex: Int?,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    lastItemIsDanger: Boolean = true
) {
    val glass = LocalLiquidGlass.current
    val backdropNodes = LocalBackdropNodes.current
    val view = LocalView.current
    val density = LocalDensity.current

    val count = labels.size.coerceAtLeast(1)
    val safeSelected = selectedIndex.coerceIn(0, count - 1)
    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragIndexFloat by remember { mutableFloatStateOf(safeSelected.toFloat()) }
    var dragVelocityNorm by remember { mutableFloatStateOf(0f) }
    var touchPos by remember { mutableStateOf(Offset.Unspecified) }

    val scope = rememberCoroutineScope()
    val deformX = remember { Animatable(1f) }
    val deformY = remember { Animatable(1f) }

    val targetIndex = if (isDragging) dragIndexFloat else safeSelected.toFloat()
    val animatedIndex by animateFloatAsState(
        targetValue = targetIndex,
        animationSpec = MagicMotion.bouncyPillSpring(),
        label = "hz_pill_index"
    )
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed || isDragging) 1f else 0f,
        animationSpec = MagicMotion.bouncyPillSpring(),
        label = "hz_pill_press"
    )
    val travelDelta = abs(animatedIndex - targetIndex).coerceIn(0f, 1f)

    // Outer container สูง 82dp (ไม่ clip!) + zIndex 60f ตอนกด เพื่อให้เลนส์ขยาย scaleX=1.20f, scaleY=1.38f ล้นทับคำอธิบายด้านล่างได้จริง!
    val outerHeight = 82.dp
    val trackHeight = 48.dp
    val trackShape = CircleShape

    // สีรางสไตล์ iOS Clock (Dark) / App Store (Light)
    val trackOverlayTint = if (glass.isDark) Color(0x78151B26) else Color(0x78FFFFFF)

    BoxWithConstraints(
        modifier = modifier
            .zIndex(if (isPressed || isDragging || pressProgress > 0.02f) 60f else 1f)
            .fillMaxWidth()
            .height(outerHeight)
            .graphicsLayer { clip = false }
            .alpha(if (enabled) 1f else 0.65f),
        contentAlignment = Alignment.Center
    ) {
        val totalWPx = with(density) { maxWidth.toPx() }
        val totalHPx = with(density) { maxHeight.toPx() }
        val trackHPx = with(density) { trackHeight.toPx() }
        val padPx = with(density) { 4.dp.toPx() }
        val innerWidthPx = (totalWPx - padPx * 2f).coerceAtLeast(1f)
        val slotWidthPx = innerWidthPx / count

        val restPillH = trackHPx - padPx * 2f
        // Press Expansion: scaleX = 1.20f (1.16–1.22f), scaleY = 1.38f (1.32–1.42f)
        val activePillWScale = 1.20f
        val activePillHScale = 1.38f
        val flightStretchX = 1f + (travelDelta * 0.10f).coerceIn(0f, 0.12f)
        val flightSquashY = 1f - (travelDelta * 0.05f).coerceIn(0f, 0.06f)
        val basePillW = slotWidthPx * (1f + (activePillWScale - 1f) * pressProgress)
        val basePillH = restPillH * (1f + (activePillHScale - 1f) * pressProgress)
        val pillW = (basePillW * deformX.value * flightStretchX).coerceAtMost(totalWPx * 1.04f)
        val pillH = basePillH * deformY.value * flightSquashY
        val lensCenterX = padPx + slotWidthPx * (animatedIndex + 0.5f)
        val lensCenterY = totalHPx / 2f
        val leftClamped = (lensCenterX - pillW / 2f).coerceIn(-12f, (totalWPx - pillW + 12f).coerceAtLeast(-12f))
        val lensRect = Rect(
            left = leftClamped,
            top = lensCenterY - pillH / 2f,
            right = leftClamped + pillW,
            bottom = lensCenterY + pillH / 2f
        )

        // LAYER 1 (Outside Lens): รางแก้วโปร่งแสง + ข้อความสีปกติ (ขาวใน Dark / ดำใน Light)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .shadow(
                    elevation = if (glass.isDark) 8.dp else 14.dp,
                    shape = trackShape,
                    ambientColor = glass.glassShadow,
                    spotColor = glass.glassShadow
                )
                .clip(trackShape)
                .realBackdropGpuLensSurface(
                    sourceNode = backdropNodes?.envBackdropNode,
                    cornerRadius = 24.dp,
                    pressProgress = 0f,
                    tintAlpha = if (glass.isDark) 0.032f else 0.048f,
                    applyLensShader = false,
                    staticBlurPx = 3.5f
                )
                .background(trackOverlayTint)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(listOf(glass.glassBorderTop, glass.glassBorderMid, glass.glassBorderBottom)),
                    shape = trackShape
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                labels.forEachIndexed { idx, label ->
                    val isRunning = runningIndex == idx
                    val isItemDanger = lastItemIsDanger && idx == labels.lastIndex
                    val outsideColor = when {
                        isItemDanger -> glass.danger.copy(alpha = 0.75f)
                        glass.isDark -> Color(0xFFE2E8F0)
                        else -> Color(0xFF0F172A)
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.2.dp, color = outsideColor)
                        } else {
                            Text(text = label, color = outsideColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // LAYER 2 (Inside Lens — Dual-Layer Selective Tinting!):
        // วาดข้อความสี Accent ทับตำแหน่งเดิมเป๊ะ แล้วส่งผ่าน AGSL Ultimate Optical Lens (uClipOutside = 1.0)
        // ทำให้เฉพาะส่วนที่อยู่ใต้เลนส์เปลี่ยนเป็นสี Accent, ขยาย 1.08x->1.16x, บิดโค้งขอบ 27% และมีขอบรุ้งปริซึม!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { clip = false }
                .gpuLensBackdropEffect(
                    lensRect = lensRect,
                    lensRadiusPx = pillH / 2f,
                    pressProgress = pressProgress.coerceAtLeast(travelDelta * 0.55f),
                    velocity = dragVelocityNorm,
                    bevelWidth = 0.26f + 0.17f * pressProgress, // 0.26 -> 0.43 ของครึ่งความสูง!
                    chromaPx = 2.2f + 2.8f * pressProgress + 0.8f * dragVelocityNorm, // 2.2px -> 5.8px prism rim
                    magRest = 1.14f,
                    magPress = 1.28f,
                    tintAlpha = if (glass.isDark) 0.032f else 0.048f,
                    clipOutside = true,
                    touchOffset = touchPos
                ),
            contentAlignment = Alignment.Center
        ) {
            // ดึง Backdrop จริงทั้งหน้าจอ (รวมขอบการ์ดและคำอธิบายด้านล่าง!) + ข้อความสี Accent เข้า AGSL Lens
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .realBackdropGpuLensSurface(
                        sourceNode = backdropNodes?.envBackdropNode,
                        cornerRadius = 28.dp,
                        applyLensShader = false,
                        staticBlurPx = 1.5f
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(trackHeight)
                        .clip(trackShape)
                        .background(trackOverlayTint.copy(alpha = if (glass.isDark) 0.24f else 0.30f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        labels.forEachIndexed { idx, label ->
                            val isRunning = runningIndex == idx
                            val isItemDanger = lastItemIsDanger && idx == labels.lastIndex
                            val accentColor = when {
                                isItemDanger -> glass.danger
                                glass.isDark -> Color(0xFFFF9F0A) // iOS Clock warm amber/orange accent in Dark mode
                                else -> glass.accentBlue
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                if (isRunning) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.2.dp, color = accentColor)
                                } else {
                                    Text(text = label, color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fallback API < 33: ขอบแก้วใส Hairline
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cr = CornerRadius(pillH / 2f, pillH / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = if (glass.isDark) 0.06f else 0.12f),
                    topLeft = lensRect.topLeft,
                    size = lensRect.size,
                    cornerRadius = cr
                )
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.94f), Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.85f))),
                    topLeft = lensRect.topLeft,
                    size = lensRect.size,
                    cornerRadius = cr,
                    style = Stroke(width = 1.3.dp.toPx())
                )
            }
        }

        // LAYER 3: 1:1 Gesture & Tap Hit Layer (รองรับทั้งกดค้าง ลาก 1:1 และแตะเลือกทันที)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(enabled, count, safeSelected) {
                    if (!enabled) return@pointerInput
                    val velocityTracker = VelocityTracker()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        velocityTracker.resetTracking()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        isPressed = true
                        touchPos = down.position
                        val downIdx = ((down.position.x - padPx) / slotWidthPx).toInt().coerceIn(0, count - 1)
                        var moved = false
                        var lastCrossed = safeSelected
                        dragIndexFloat = safeSelected.toFloat()
                        MagicMotion.performClockTick(view)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            touchPos = change.position
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val dx = change.position.x - down.position.x
                            if (!moved && abs(dx) > 6f) {
                                moved = true
                                isDragging = true
                            }
                            if (moved) {
                                change.consume()
                                val rawF = ((change.position.x - padPx) / slotWidthPx) - 0.5f
                                val f = rawF.coerceIn(-0.12f, (count - 1) + 0.12f)
                                val vx = abs(velocityTracker.calculateVelocity().x)
                                val velNorm = (vx / 1800f).coerceIn(0f, 1f)
                                dragVelocityNorm = velNorm
                                dragIndexFloat = f

                                val hittingEdge = rawF < -0.02f || rawF > (count - 1) + 0.02f
                                if (hittingEdge) {
                                    // กระแทกขอบราง -> หดสั้นลงเล็กน้อย (Squash)
                                    val edgeDepth = (if (rawF < 0f) -rawF else rawF - (count - 1)).coerceIn(0f, 0.35f)
                                    scope.launch {
                                        deformX.snapTo((1f - edgeDepth * 0.24f).coerceIn(0.90f, 1f))
                                        deformY.snapTo((1f + edgeDepth * 0.18f).coerceIn(1f, 1.07f))
                                    }
                                } else {
                                    // ลากเร็ว -> ยืดตามแกนเคลื่อนที่ (scaleX +สูงสุด 1.14f, scaleY หดตามสัดส่วน ~0.92f)
                                    val stretchX = 1f + velNorm * 0.14f
                                    val compressY = 1f - velNorm * 0.08f
                                    scope.launch {
                                        deformX.snapTo(stretchX)
                                        deformY.snapTo(compressY)
                                    }
                                }

                                val nearest = f.roundToInt().coerceIn(0, count - 1)
                                if (nearest != lastCrossed) {
                                    lastCrossed = nearest
                                    MagicMotion.performClockTick(view)
                                }
                            }
                        }

                        val vxRelease = velocityTracker.calculateVelocity().x
                        val releaseNorm = (abs(vxRelease) / 1800f).coerceIn(0f, 1f)
                        val target = if (moved) {
                            when {
                                vxRelease > 360f -> (dragIndexFloat.roundToInt() + 1).coerceAtMost(count - 1)
                                vxRelease < -360f -> (dragIndexFloat.roundToInt() - 1).coerceAtLeast(0)
                                else -> dragIndexFloat.roundToInt().coerceIn(0, count - 1)
                            }
                        } else {
                            downIdx
                        }

                        isPressed = false
                        isDragging = false
                        dragVelocityNorm = 0f

                        // ปล่อยนิ้ว -> หดสั้นชั่วขณะ (Squash) แล้วเด้งคืนรูปด้วย Bouncy Pill Spring (380f / 0.68f)
                        val squashX = (0.93f - releaseNorm * 0.04f).coerceIn(0.89f, 0.94f)
                        val bulgeY = (1.05f + releaseNorm * 0.03f).coerceIn(1.04f, 1.08f)
                        scope.launch {
                            deformX.snapTo(squashX)
                            deformX.animateTo(1f, MagicMotion.bouncyPillSpring())
                        }
                        scope.launch {
                            deformY.snapTo(bulgeY)
                            deformY.animateTo(1f, MagicMotion.bouncyPillSpring())
                        }

                        MagicMotion.performConfirm(view)
                        onSelect(target)
                    }
                }
        )
    }
}

/**
 * แถบเลื่อนสไตล์ iOS Control Center Glass Capsule + Oversized GPU Lens Thumb
 */
@Composable
fun LiquidGlassSlider(
    value: Int,
    valueRange: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    gradientColors: List<Color>? = null
) {
    val glass = LocalLiquidGlass.current
    val view = LocalView.current
    val activeColors = gradientColors ?: listOf(glass.accentBlue, glass.accentCyan, glass.accentGreen)
    var isDragging by remember { mutableStateOf(false) }
    var dragVelocityNorm by remember { mutableFloatStateOf(0f) }
    var touchPos by remember { mutableStateOf(Offset.Unspecified) }

    val minVal = valueRange.first
    val maxVal = valueRange.last
    val span = (maxVal - minVal).coerceAtLeast(1)
    val fraction = ((value - minVal).toFloat() / span.toFloat()).coerceIn(0f, 1f)

    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = MagicMotion.snappySpring(),
        label = "cc_slider_fraction"
    )
    val pressProgress by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = MagicMotion.snappySpring(),
        label = "cc_slider_press"
    )

    val restThumbW = 38.dp
    val restThumbH = 28.dp
    val activeThumbW = 48.dp
    val activeThumbH = 38.dp
    val trackHeight = 20.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .graphicsLayer { clip = false },
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val totalWPx = with(density) { maxWidth.toPx() }
        val totalHPx = with(density) { maxHeight.toPx() }
        val restWPx = with(density) { restThumbW.toPx() }
        val restHPx = with(density) { restThumbH.toPx() }
        val actWPx = with(density) { activeThumbW.toPx() }
        val actHPx = with(density) { activeThumbH.toPx() }
        val trackHPx = with(density) { trackHeight.toPx() }
        val usablePx = (totalWPx - restWPx).coerceAtLeast(1f)

        val curW = restWPx + (actWPx - restWPx) * pressProgress
        val curH = restHPx + (actHPx - restHPx) * pressProgress
        val centerX = restWPx / 2f + usablePx * animatedFraction
        val centerY = totalHPx / 2f
        val leftClamped = (centerX - curW / 2f).coerceIn(0f, (totalWPx - curW).coerceAtLeast(0f))
        val thumbRect = Rect(
            left = leftClamped,
            top = centerY - curH / 2f,
            right = leftClamped + curW,
            bottom = centerY + curH / 2f
        )

        fun updateFromX(xPx: Float) {
            val f = ((xPx - restWPx / 2f) / usablePx).coerceIn(0f, 1f)
            val mapped = (minVal + (f * span).roundToInt()).coerceIn(minVal, maxVal)
            if (mapped != value) {
                MagicMotion.performClockTick(view)
                onValueChange(mapped)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(minVal, maxVal, value) {
                    detectTapGestures { offset ->
                        touchPos = offset
                        updateFromX(offset.x)
                    }
                }
                .pointerInput(minVal, maxVal, value) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            touchPos = offset
                            updateFromX(offset.x)
                        },
                        onDragEnd = {
                            isDragging = false
                            dragVelocityNorm = 0f
                        },
                        onDragCancel = {
                            isDragging = false
                            dragVelocityNorm = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            touchPos = change.position
                            dragVelocityNorm = (abs(dragAmount) / 22f).coerceIn(0f, 1f)
                            updateFromX(change.position.x)
                        }
                    )
                }
                .gpuLensBackdropEffect(
                    lensRect = thumbRect,
                    lensRadiusPx = curH / 2f,
                    pressProgress = pressProgress,
                    velocity = dragVelocityNorm,
                    bevelWidth = 0.26f + 0.17f * pressProgress,
                    chromaPx = 2.2f + 2.8f * pressProgress + 0.8f * dragVelocityNorm,
                    magRest = 1.14f,
                    magPress = 1.28f,
                    tintAlpha = if (glass.isDark) 0.032f else 0.048f,
                    clipOutside = false,
                    touchOffset = touchPos
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackTop = (totalHPx - trackHPx) / 2f
                val r = trackHPx / 2f
                val cr = CornerRadius(r, r)

                drawRoundRect(
                    color = if (glass.isDark) Color(0x55334155) else Color(0x4294A3B8),
                    topLeft = Offset(0f, trackTop),
                    size = Size(totalWPx, trackHPx),
                    cornerRadius = cr
                )
                val fillW = (restWPx / 2f + usablePx * animatedFraction).coerceIn(trackHPx, totalWPx)
                drawRoundRect(
                    brush = Brush.horizontalGradient(colors = activeColors),
                    topLeft = Offset(0f, trackTop),
                    size = Size(fillW, trackHPx),
                    cornerRadius = cr
                )

                val ticks = span.coerceIn(4, 19)
                for (i in 1 until ticks) {
                    val tx = restWPx / 2f + usablePx * (i.toFloat() / ticks.toFloat())
                    drawCircle(
                        color = Color.White.copy(alpha = 0.52f),
                        radius = 1.6.dp.toPx(),
                        center = Offset(tx, centerY)
                    )
                }

                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.78f), Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.62f)),
                        start = Offset(0f, trackTop),
                        end = Offset(totalWPx, trackTop + trackHPx)
                    ),
                    topLeft = Offset(0f, trackTop),
                    size = Size(totalWPx, trackHPx),
                    cornerRadius = cr,
                    style = Stroke(width = 1.15.dp.toPx())
                )

                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    val tcr = CornerRadius(curH / 2f, curH / 2f)
                    drawRoundRect(color = Color.White.copy(alpha = 0.08f), topLeft = thumbRect.topLeft, size = thumbRect.size, cornerRadius = tcr)
                    drawRoundRect(color = Color.White.copy(alpha = 0.9f), topLeft = thumbRect.topLeft, size = thumbRect.size, cornerRadius = tcr, style = Stroke(width = 1.3.dp.toPx()))
                }
            }
        }
    }
}

/**
 * ปุ่มแคปซูลกระจกใสสไตล์ App Store / Settings + Haptic
 */
@Composable
fun LiquidGlassPillButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    enabled: Boolean = true
) {
    val glass = LocalLiquidGlass.current
    val accent = accentColor ?: glass.accentBlue

    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = if (glass.isDark) 0.07f else 0.55f),
        animationSpec = MagicMotion.snappySpring(),
        label = "pill_bg"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) accent else glass.textPrimary.copy(alpha = 0.88f),
        animationSpec = MagicMotion.snappySpring(),
        label = "pill_text"
    )

    Box(
        modifier = modifier
            .liquidGlassPress(
                enabled = enabled,
                pressedScale = 0.97f,
                glowColor = accent,
                onClick = onClick
            )
            .alpha(if (enabled) 1f else 0.5f)
            .shadow(
                elevation = if (glass.isDark) 4.dp else 8.dp,
                shape = CircleShape,
                ambientColor = glass.glassShadow,
                spotColor = glass.glassShadow
            )
            .clip(CircleShape)
            .background(bgColor)
            .border(
                width = 1.15.dp,
                brush = Brush.linearGradient(
                    colors = if (selected) {
                        listOf(Color.White.copy(alpha = 0.92f), accent.copy(alpha = 0.78f), Color.White.copy(alpha = 0.82f))
                    } else {
                        listOf(glass.glassBorderTop, glass.glassBorderMid, glass.glassBorderBottom)
                    }
                ),
                shape = CircleShape
            )
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = labelColor,
            fontSize = 12.sp,
            maxLines = 1,
            softWrap = false,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

/**
 * Bottom Nav Pill (Touch & Hz | Pro Tweaks (7)) แบบ Dual-Layer Selective Tinting + Oversized Fluid Lift:
 * - จับภาพ Backdrop จริงทั้งฉาก (fullSceneNode) ผ่าน Static Blur คงที่ 12px บนรางสไตล์ App Store (Light) / iOS Clock (Dark)
 * - Dual-Layer Selective Tinting:
 *   * ชั้นล่าง (Outside Lens): ข้อความสีปกติ (ขาวในโหมดมืด / ดำในโหมดสว่าง)
 *   * ชั้นบน (Inside Lens): ข้อความสี Accent (ส้ม/ฟ้า) ถูก Clip และดัดพิกัดผ่าน AGSL Ultimate Optical Lens เดียวกันเป๊ะ!
 * - Oversized Fluid Lift: ตอนกดค้างหรือลาก 1:1 ตัวเลนส์ขยายพองล้นขอบรางบน–ล่าง (scaleY ~1.28x, clip = false ไม่โดนตัด!)
 * - ปล่อยแล้วดีดเข้าแท็บด้วย Spring (stiffness = 400f, dampingRatio = 0.80f) + Haptic CLOCK_TICK
 */
@Composable
fun LiquidGlassFloatingTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tabIcons: List<ImageVector?> = emptyList(),
    tabBadges: List<String?> = emptyList(),
    tabBadgeColors: List<Color?> = emptyList()
) {
    val glass = LocalLiquidGlass.current
    val backdropNodes = LocalBackdropNodes.current
    val view = LocalView.current
    val density = LocalDensity.current
    val count = tabs.size.coerceAtLeast(1)

    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragIndexFloat by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var touchPos by remember { mutableStateOf(Offset.Unspecified) }
    var dragVelocityNorm by remember { mutableFloatStateOf(0f) }

    val scope = rememberCoroutineScope()
    val deformX = remember { Animatable(1f) }
    val deformY = remember { Animatable(1f) }

    val targetIndex = if (isDragging) dragIndexFloat else selectedIndex.toFloat()
    val animatedIndex by animateFloatAsState(
        targetValue = targetIndex,
        animationSpec = MagicMotion.bouncyPillSpring(),
        label = "gpu_tab_bar_index"
    )
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed || isDragging) 1f else 0f,
        animationSpec = MagicMotion.bouncyPillSpring(),
        label = "gpu_tab_bar_press"
    )
    val travelDelta = abs(animatedIndex - targetIndex).coerceIn(0f, 1f)

    // แถบ Floating Capsule สไตล์ iOS Liquid Glass (62dp สูงกำลังดีสำหรับ Icon + Label, outer 96dp ไม่ clip ตอนเลนส์พอง)
    val outerHeight = 96.dp
    val trackHeight = 62.dp
    val trackShape = CircleShape

    // Frosted Glass translucent capsule + Inner Rim / Specular Border
    val trackBaseTint = if (glass.isDark) Color(0x8A121824) else Color(0xA6FFFFFF)
    // ชั้นล่าง (Inactive): สีเทา/ดำ | ชั้นบน (Active ใต้เลนส์): สีฟ้า Accent iOS
    val inactiveContentColor = if (glass.isDark) Color(0xFF94A3B8) else Color(0xFF1E293B)
    val activeAccentBlue = if (glass.isDark) Color(0xFF38BDF8) else Color(0xFF0A84FF)

    BoxWithConstraints(
        modifier = modifier
            .zIndex(if (isPressed || isDragging || pressProgress > 0.02f) 80f else 20f)
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 2.dp)
            .height(outerHeight)
            .graphicsLayer { clip = false },
        contentAlignment = Alignment.Center
    ) {
        val totalWPx = with(density) { maxWidth.toPx() }
        val totalHPx = with(density) { maxHeight.toPx() }
        val trackHPx = with(density) { trackHeight.toPx() }
        val padPx = with(density) { 4.dp.toPx() }
        val innerWPx = (totalWPx - padPx * 2f).coerceAtLeast(1f)
        val slotWPx = innerWPx / count

        val restPillH = trackHPx - padPx * 2f
        val activePillWScale = 1.16f
        val activePillHScale = 1.30f
        val flightStretchX = 1f + (travelDelta * 0.10f).coerceIn(0f, 0.12f)
        val flightSquashY = 1f - (travelDelta * 0.05f).coerceIn(0f, 0.06f)
        val basePillW = slotWPx * (1f + (activePillWScale - 1f) * pressProgress)
        val basePillH = restPillH * (1f + (activePillHScale - 1f) * pressProgress)
        val pillW = (basePillW * deformX.value * flightStretchX).coerceAtMost(totalWPx * 1.04f)
        val pillH = basePillH * deformY.value * flightSquashY
        val lensCenterX = padPx + slotWPx * (animatedIndex + 0.5f)
        val lensCenterY = totalHPx / 2f
        val lensLeft = (lensCenterX - pillW / 2f).coerceIn(-12f, (totalWPx - pillW + 12f).coerceAtLeast(-12f))
        val lensRect = Rect(
            left = lensLeft,
            top = lensCenterY - pillH / 2f,
            right = lensLeft + pillW,
            bottom = lensCenterY + pillH / 2f
        )

        @Composable
        fun TabItemsRow(contentColor: Color, isActiveLayer: Boolean) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, title ->
                    val icon = tabIcons.getOrNull(idx)
                    val badge = tabBadges.getOrNull(idx)
                    val badgeColor = tabBadgeColors.getOrNull(idx) ?: glass.accentAmber
                    Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (icon != null || !badge.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (icon != null) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = title,
                                            tint = contentColor,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    if (!badge.isNullOrBlank()) {
                                        if (icon != null) Spacer(modifier = Modifier.width(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(badgeColor.copy(alpha = if (isActiveLayer) 0.28f else 0.20f))
                                                .border(
                                                    width = 1.dp,
                                                    color = badgeColor.copy(alpha = if (isActiveLayer) 0.88f else 0.65f),
                                                    shape = CircleShape
                                                )
                                                .padding(horizontal = 5.dp, vertical = 0.5.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = badge,
                                                color = badgeColor,
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                            Text(
                                text = title,
                                color = contentColor,
                                fontSize = if (icon != null) 11.5.sp else 13.5.sp,
                                fontWeight = if (isActiveLayer) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // LAYER 1 (Outside Lens — Inactive): Frosted Glass Floating Capsule + Inner Rim + ไอคอน/ข้อความสีเทา-ดำ
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .shadow(
                    elevation = if (glass.isDark) 16.dp else 20.dp,
                    shape = trackShape,
                    ambientColor = glass.glassShadow,
                    spotColor = glass.glassShadow
                )
                .clip(trackShape)
                .realBackdropGpuLensSurface(
                    sourceNode = backdropNodes?.fullSceneNode,
                    cornerRadius = 31.dp,
                    pressProgress = 0f,
                    tintAlpha = if (glass.isDark) 0.032f else 0.048f,
                    applyLensShader = false,
                    staticBlurPx = 14f // Static Frosted Glass blur คงที่ (ไม่เปลี่ยนค่าตอนลาก)
                )
                .background(trackBaseTint)
                .border(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(glass.glassBorderTop, glass.glassBorderMid, glass.glassBorderBottom)
                    ),
                    shape = trackShape
                )
                .padding(1.dp)
                .border(
                    width = 0.75.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (glass.isDark) 0.24f else 0.72f),
                            Color.Transparent,
                            Color.White.copy(alpha = if (glass.isDark) 0.10f else 0.35f)
                        )
                    ),
                    shape = trackShape
                )
        ) {
            TabItemsRow(contentColor = inactiveContentColor, isActiveLayer = false)
        }

        // LAYER 2 (Inside Lens — Active Accent Blue Clipped to Sliding Refractive Oval!):
        // API 33+: AGSL RuntimeShader หักเหแสง + ขยายตรงกลาง + บิดโค้งขอบ + ตัดขอบนอกเลนส์ (uClipOutside = 1.0)
        // API < 33: Fallback เป็น Clipped Translucent Pill + Soft Scale ให้เห็นเอฟเฟกต์ครึ่งฟ้าครึ่งดำเหมือนกันเป๊ะ!
        val fallbackLensShape = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            GenericShape { _, _ ->
                addRoundRect(
                    RoundRect(
                        rect = lensRect,
                        cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                    )
                )
            }
        } else {
            null
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { clip = false }
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Modifier.gpuLensBackdropEffect(
                            lensRect = lensRect,
                            lensRadiusPx = pillH / 2f,
                            pressProgress = pressProgress.coerceAtLeast(travelDelta * 0.55f),
                            velocity = dragVelocityNorm,
                            bevelWidth = 0.24f + 0.14f * pressProgress, // 0.24 -> 0.38 บิดโค้งคมชัดแต่ไม่เบี้ยวเกินไป
                            chromaPx = 2.0f + 2.4f * pressProgress + 0.6f * dragVelocityNorm, // 2.0px -> 5.0px
                            magRest = 1.12f,
                            magPress = 1.24f,
                            tintAlpha = if (glass.isDark) 0.03f else 0.045f,
                            clipOutside = true,
                            touchOffset = touchPos
                        )
                    } else {
                        Modifier.clip(fallbackLensShape ?: trackShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .realBackdropGpuLensSurface(
                        sourceNode = backdropNodes?.fullSceneNode,
                        cornerRadius = 36.dp,
                        applyLensShader = false,
                        staticBlurPx = 1.5f
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(trackHeight)
                        .clip(trackShape)
                        .background(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                trackBaseTint.copy(alpha = if (glass.isDark) 0.24f else 0.30f)
                            } else {
                                if (glass.isDark) Color(0x44FFFFFF) else Color(0x88FFFFFF)
                            }
                        )
                ) {
                    TabItemsRow(contentColor = activeAccentBlue, isActiveLayer = true)
                }
            }
        }

        // Fallback API < 33: ขอบแก้วใส Hairline + Specular Rim บนตัว Translucent Pill
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cr = CornerRadius(pillH / 2f, pillH / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = if (glass.isDark) 0.08f else 0.18f),
                    topLeft = lensRect.topLeft,
                    size = lensRect.size,
                    cornerRadius = cr
                )
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.94f), Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.85f))),
                    topLeft = lensRect.topLeft,
                    size = lensRect.size,
                    cornerRadius = cr,
                    style = Stroke(width = 1.3.dp.toPx())
                )
            }
        }

        // LAYER 3: 1:1 Gesture & Tap Hit Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(count, selectedIndex) {
                    val velocityTracker = VelocityTracker()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        velocityTracker.resetTracking()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        isPressed = true
                        touchPos = down.position
                        val downIdx = ((down.position.x - padPx) / slotWPx).toInt().coerceIn(0, count - 1)
                        var moved = false
                        var lastCrossed = selectedIndex
                        dragIndexFloat = selectedIndex.toFloat()
                        MagicMotion.performClockTick(view)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            touchPos = change.position
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val dx = change.position.x - down.position.x
                            if (!moved && abs(dx) > 6f) {
                                moved = true
                                isDragging = true
                            }
                            if (moved) {
                                change.consume()
                                val rawF = ((change.position.x - padPx) / slotWPx) - 0.5f
                                val f = rawF.coerceIn(-0.10f, (count - 1) + 0.10f)
                                val vx = abs(velocityTracker.calculateVelocity().x)
                                val velNorm = (vx / 1800f).coerceIn(0f, 1f)
                                dragVelocityNorm = velNorm
                                dragIndexFloat = f

                                val hittingEdge = rawF < -0.02f || rawF > (count - 1) + 0.02f
                                if (hittingEdge) {
                                    // กระแทกขอบราง -> หดสั้นลงเล็กน้อย (Squash)
                                    val edgeDepth = (if (rawF < 0f) -rawF else rawF - (count - 1)).coerceIn(0f, 0.35f)
                                    scope.launch {
                                        deformX.snapTo((1f - edgeDepth * 0.24f).coerceIn(0.90f, 1f))
                                        deformY.snapTo((1f + edgeDepth * 0.18f).coerceIn(1f, 1.07f))
                                    }
                                } else {
                                    // ลากเร็ว -> ยืดตามแกนเคลื่อนที่ (scaleX +สูงสุด 1.14f, scaleY หดตามสัดส่วน ~0.92f)
                                    val stretchX = 1f + velNorm * 0.14f
                                    val compressY = 1f - velNorm * 0.08f
                                    scope.launch {
                                        deformX.snapTo(stretchX)
                                        deformY.snapTo(compressY)
                                    }
                                }

                                val nearest = f.roundToInt().coerceIn(0, count - 1)
                                if (nearest != lastCrossed) {
                                    lastCrossed = nearest
                                    MagicMotion.performClockTick(view)
                                }
                            }
                        }

                        val vxRelease = velocityTracker.calculateVelocity().x
                        val releaseNorm = (abs(vxRelease) / 1800f).coerceIn(0f, 1f)
                        val resolved = if (moved) {
                            when {
                                vxRelease > 300f -> (selectedIndex + 1).coerceAtMost(count - 1)
                                vxRelease < -300f -> (selectedIndex - 1).coerceAtLeast(0)
                                else -> dragIndexFloat.roundToInt().coerceIn(0, count - 1)
                            }
                        } else {
                            downIdx
                        }

                        isPressed = false
                        isDragging = false
                        dragVelocityNorm = 0f

                        // ปล่อยนิ้ว -> หดสั้นชั่วขณะ (Squash) แล้วเด้งคืนรูปด้วย Bouncy Pill Spring (380f / 0.68f)
                        val squashX = (0.93f - releaseNorm * 0.04f).coerceIn(0.89f, 0.94f)
                        val bulgeY = (1.05f + releaseNorm * 0.03f).coerceIn(1.04f, 1.08f)
                        scope.launch {
                            deformX.snapTo(squashX)
                            deformX.animateTo(1f, MagicMotion.bouncyPillSpring())
                        }
                        scope.launch {
                            deformY.snapTo(bulgeY)
                            deformY.animateTo(1f, MagicMotion.bouncyPillSpring())
                        }

                        if (resolved != selectedIndex) {
                            MagicMotion.performConfirm(view)
                            onSelect(resolved)
                        }
                    }
                }
        )
    }
}
