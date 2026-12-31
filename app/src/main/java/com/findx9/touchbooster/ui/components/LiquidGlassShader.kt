package com.findx9.touchbooster.ui.components

import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.findx9.touchbooster.ui.theme.LocalLiquidGlass
import kotlin.math.roundToInt

/**
 * เฟสเวลาสำหรับแอนิเมชันพื้นหลัง (0 Recomposition)
 */
internal object LiquidGlassEnvironment {
    val phaseState = mutableFloatStateOf(0f)
}

/**
 * Hardware RenderNodes แบบ Acyclic 100% (ไม่มีทางเกิด Cycle crash ใน Android HWUI):
 * - envBackdropNode: พื้นหลัง Geometric/Bokeh (Leaf node — ใช้สำหรับ Card, Hz Mode Pill, Switch Thumb)
 * - fullSceneNode: ทั้งหน้าจอ (ขอบการ์ด, ชื่อฟีเจอร์, คำอธิบาย, ไอคอน, กราฟ — ใช้เฉพาะ Bottom Nav Pill ที่ลอยอยู่นอกฉาก)
 */
class BackdropRenderNodes {
    val envBackdropNode: RenderNode? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) RenderNode("LiquidGlassEnvBackdrop") else null
    val fullSceneNode: RenderNode? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) RenderNode("LiquidGlassFullScene") else null
}

val LocalBackdropNodes = compositionLocalOf<BackdropRenderNodes?> { null }

/**
 * บันทึกคอนเทนต์จริงของ Composable ลงใน Hardware RenderNode แบบ 0-copy บน GPU แล้ววาดออกหน้าจอทันที
 */
fun Modifier.recordIntoRenderNode(node: RenderNode?): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || node == null) return this
    return this.drawWithContent {
        val w = size.width.roundToInt().coerceAtLeast(1)
        val h = size.height.roundToInt().coerceAtLeast(1)
        node.setPosition(0, 0, w, h)
        val recordingCanvas = node.beginRecording()
        try {
            val composeCanvas = Canvas(recordingCanvas)
            draw(this, layoutDirection, composeCanvas, size) {
                this@drawWithContent.drawContent()
            }
        } finally {
            node.endRecording()
        }
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRenderNode(node)
        }
    }
}

/**
 * AGSL Final Ultimate Optical Lens Shader (API 33+, ครบ 5 ชั้นแสงจริง + Light Interaction จากนิ้ว):
 * 1. Analytical SDF Rounded Capsule + C1-Smooth Surface Normal (n)
 * 2. Extreme Bevel Refraction:
 *    - Wide Bevel Zone: ปกติ uBevelWidth = 0.26 ของครึ่งความสูง -> ตอนกด/ลากบานออกเป็น 0.38–0.44 ของครึ่งความสูง!
 *    - เส้นโค้งไม่เชิงเส้น pow(1.0 - edgeFrac, 2.0) ดัดพิกัด UV เข้าหาทิศ -n แรงขึ้นตอน uPressProgress = 1.0
 * 3. Optical Magnification: โซนกลางเลนส์ใสคม ขยาย ~1.14x ปกติ -> ~1.24x–1.30x ตอนกดค้าง
 * 4. Vivid Chromatic Dispersion: แยก R / G / B ตามแนว normal เฉพาะในขอบ bevel
 *    - ตอนนิ่ง: ~2.2 px | ตอนกด/ลาก: ~4.2–5.8 px + Iridescent Rainbow Rim Tint
 * 5. Dual Specular Rim (~1.4 px ซ้ายบน–ขวาล่าง) + Inner Edge Catch + Flashlight Rim Reaction จาก uGlobalTouchPos
 *    (Dark tint <= 0.04 / Light tint <= 0.06)
 */
private const val FINAL_OPTICAL_LENS_AGSL = """
uniform shader backdrop;
uniform float2 uCenter;          // ศูนย์กลางเลนส์ (px)
uniform float2 uSize;            // ขนาดเลนส์ width, height (px)
uniform float uRadius;           // รัศมีมุมโค้ง (px)
uniform float2 uTouchPos;        // พิกัดนิ้วที่กำลังกด/ลากภายในเลนส์ (px)
uniform float2 uGlobalTouchPos;  // พิกัดนิ้วทั่วหน้าจอ (local coords, px) สำหรับ Specular Rim Reaction
uniform float uGlobalTouchAlpha; // ความเข้มแสงไฟฉายจากนิ้ว (0.0 .. 1.0)
uniform float uPressProgress;    // 0.0 ปกติ .. 1.0 กดค้าง/ลาก
uniform float uVelocity;         // ความเร็วการลาก (0.0 .. 1.0)
uniform float uBevelWidth;       // 0.26 ปกติ .. 0.44 กด/ลาก (สัดส่วนของครึ่งความสูงเลนส์)
uniform float uChromaPx;         // 2.2 px นิ่ง .. 4.2–5.8 px กด/ลาก
uniform float uMagRest;          // กำลังขยายตอนปกติ (~1.14x)
uniform float uMagPress;         // กำลังขยายตอนกด/ลาก (~1.28x)
uniform float uTintAlpha;        // Dark <= 0.04, Light <= 0.06
uniform float uIsDark;           // 0.0 Light Glass, 1.0 Dark Glass
uniform float uClipOutside;      // 0.0 = คงพื้นหลังนอกเลนส์ (Switch), 1.0 = ตัดขอบนอกโปร่งใส (Dual-Layer Lens & Card)

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r, r);
    return length(max(q, float2(0.0, 0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = max(uSize * 0.5, float2(1.0, 1.0));
    float2 p = fragCoord - uCenter;
    float r = min(uRadius, min(halfSize.x, halfSize.y));
    float d = sdRoundedBox(p, halfSize, r);

    // นอกขอบแคปซูลเลนส์
    if (d > 0.75) {
        if (uClipOutside > 0.5) {
            // เงาฟุ้งลอยนุ่มใต้เลนส์ที่ยกตัวสูงขึ้นตอนกด (translationZ / elevation illusion)
            float dropY = 2.5 + 6.5 * uPressProgress;
            float dSh = sdRoundedBox(p - float2(0.0, dropY), halfSize, r);
            float sh = exp(-max(dSh, 0.0) * 0.14) * (0.14 + 0.16 * uPressProgress);
            return half4(0.0, 0.0, 0.0, sh * (1.0 - smoothstep(14.0, 28.0, dSh)));
        }
        half4 bg = backdrop.eval(fragCoord);
        float dropY = 2.0 + 5.5 * uPressProgress;
        float dShadow = sdRoundedBox(p - float2(0.0, dropY), halfSize, r);
        float shadow = exp(-max(dShadow, 0.0) * 0.16) * (0.12 + 0.14 * uPressProgress);
        return half4(bg.rgb * (1.0 - shadow), bg.a);
    }

    float edgeDist = max(-d, 0.0);
    float halfMinDim = min(halfSize.x, halfSize.y);
    // Wide Bevel Zone: ปกติ 0.24 ของครึ่งความสูง -> ตอนกด/ลากบานหนาเป็น 0.36–0.44 ของครึ่งความสูง!
    float bevelW = clamp(halfMinDim * clamp(uBevelWidth, 0.20, 0.48), 7.0, 56.0);
    float edgeFrac = clamp(edgeDist / bevelW, 0.0, 1.0);

    // 1. Analytical Surface Normal (n) เรียบเนียน C1 รอบมุมโค้งทั้งหมด
    float rSmooth = min(max(r, bevelW * 0.94), halfMinDim);
    float2 qS = abs(p) - halfSize + float2(rSmooth, rSmooth);
    float2 outV = max(qS, float2(0.0, 0.0));
    float outL = length(outV);
    float2 n = (outL > 1e-3)
        ? (sign(p) * (outV / outL))
        : normalize(p + float2(1e-4, 1e-4));

    // 2. Balanced Bevel Refraction: pow(1.0 - edgeFrac, 2.0) ขอบวงรีบิดโค้งชัดแต่ไม่เบี้ยวเกินไป
    float rimCurve = pow(max(1.0 - edgeFrac, 0.0), 2.0);
    float refractStrength = 1.12 + 0.58 * uPressProgress + 0.22 * uVelocity;

    // 3. Optical Magnification: ขยาย uMagRest (~1.12x) -> uMagPress (~1.24x) ตอนกดค้าง (กลางเลนส์ใสคม!)
    float mag = mix(clamp(uMagRest, 1.05, 1.24), clamp(uMagPress, 1.15, 1.34), clamp(uPressProgress, 0.0, 1.0));
    float2 magnifiedUv = uCenter + p / mag;
    float2 sampleUv = magnifiedUv - n * (rimCurve * bevelW * refractStrength);

    // 4. Vivid Chromatic Dispersion (1.8–2.5 px ตอนนิ่ง -> 4.0–6.0 px ตอนกด/ลาก)
    float dispWeight = pow(max(1.0 - edgeFrac, 0.0), 1.32);
    float chroma = clamp(uChromaPx, 1.8, 6.2) * dispWeight;

    half4 sR = backdrop.eval(sampleUv + n * chroma);
    half4 sG = backdrop.eval(sampleUv);
    half4 sB = backdrop.eval(sampleUv - n * chroma);
    float3 glassRgb = float3(float(sR.r), float(sG.g), float(sB.b));

    // Ultra-clear glass tint (กฎเหล็ก: Dark <= 0.04, Light <= 0.06)
    float maxTint = mix(0.06, 0.04, uIsDark);
    float safeTint = clamp(uTintAlpha, 0.0, maxTint);
    float3 tintCol = mix(float3(1.0, 1.0, 1.0), float3(0.92, 0.96, 1.0), uIsDark);
    glassRgb = mix(glassRgb, tintCol, safeTint);

    // Iridescent Rainbow Rim Tint เฉพาะขอบ bevel ตัดกับขอบการ์ด/คำอธิบายด้านล่างชัดเจนทั้ง Dark & Light
    float prismAngle = atan(n.y, n.x) * 2.0 + uVelocity * 1.2 + uPressProgress * 0.55;
    float3 rainbowSpectrum = 0.5 + 0.5 * cos(prismAngle + float3(0.0, 2.094, 4.188));
    float iridBevelMask = pow(max(1.0 - edgeFrac, 0.0), 1.95) * (1.0 - smoothstep(-0.3, 0.65, d));
    float iridGain = (0.16 + 0.26 * uPressProgress + 0.14 * uVelocity) * mix(0.84, 1.12, uIsDark);
    glassRgb = clamp(glassRgb + (rainbowSpectrum - float3(0.15, 0.15, 0.15)) * iridBevelMask * iridGain, 0.0, 1.0);

    // 5. Dual Specular Rim (~1.2–1.6 px ซ้ายบน–ขวาล่าง) + Inner Edge Catch (ความหนา 3 มิติ) + Touch Glow
    float fresnel = 0.04 + 0.96 * pow(max(1.0 - edgeFrac, 0.0), 3.0);
    float2 lightDiag = normalize(float2(-0.72, -0.69));
    float diagDot = dot(n, lightDiag);
    float specTL = pow(max(diagDot, 0.0), 2.0);
    float specBR = pow(max(-diagDot, 0.0), 2.2) * 0.90;

    // Inner Edge Catch: ขอบสะท้อนชั้นในที่ระยะ ~62% ของ bevelW ขับความหนาเลนส์ 3 มิติชัดเจน (ใช้คูณแทน pow เพื่อกัน NaN)
    float innerCatchCenter = bevelW * 0.62;
    float catchNorm = (edgeDist - innerCatchCenter) / max(bevelW * 0.22, 1.5);
    float innerEdgeCatch = exp(-(catchNorm * catchNorm))
        * (0.10 + 0.18 * uPressProgress) * (0.45 + 0.55 * (specTL + specBR));

    float innerRefl = exp(-edgeDist * 0.13) * (0.09 + 0.20 * specTL + 0.16 * specBR);
    float touchDist = length(fragCoord - uTouchPos) / max(max(uSize.x, uSize.y) * 0.55, 1.0);
    float touchGlow = exp(-touchDist * touchDist * 2.4) * (0.10 + 0.18 * uPressProgress);

    // Soft Specular Rim Reaction จางๆ ตามตำแหน่งนิ้ว (ไม่มีสีฟ้าเข้มรบกวนตอนเลื่อนจอ)
    float gDist = length(fragCoord - uGlobalTouchPos);
    float gFalloff = exp(-(gDist * gDist) / (300.0 * 300.0)) * uGlobalTouchAlpha;
    float2 gDir = normalize(uGlobalTouchPos - fragCoord + float2(1e-3, 1e-3));
    float gRimAlign = max(dot(n, gDir), 0.0);
    float flashlightRim = gFalloff * (0.25 + 0.75 * gRimAlign) * (1.0 - smoothstep(0.0, 2.0, edgeDist));
    float flashlightHalo = gFalloff * 0.045 * pow(max(1.0 - edgeFrac, 0.0), 2.0);

    float rimBrightness = mix(0.98, 0.90, uIsDark);
    glassRgb += float3(1.0, 1.0, 1.0) * (fresnel * 0.16 + innerRefl + innerEdgeCatch + touchGlow) * rimBrightness;
    float3 flashlightTint = float3(0.96, 0.97, 1.0);
    glassRgb += flashlightTint * (flashlightHalo + flashlightRim * 0.24);

    // เส้นขอบแสงขาวคม ~1.4 px ตามมุมทแยง + Inner Glass Highlight บางๆ รอบขอบเลนส์
    float rimStroke = (1.0 - smoothstep(0.15, 1.55, edgeDist)) * (1.0 - smoothstep(-0.25, 0.65, d));
    float innerGlassHighlight = smoothstep(0.9, 1.8, edgeDist) * (1.0 - smoothstep(2.0, 3.6, edgeDist))
        * (0.28 + 0.42 * specTL + 0.26 * specBR + 0.16 * uPressProgress);
    float dirRim = 0.30 + 0.96 * specTL + 0.86 * specBR + 0.24 * uPressProgress + flashlightRim * 0.22;
    float3 prismEdge = mix(
        float3(1.0, 1.0, 1.0),
        0.74 + 0.26 * rainbowSpectrum,
        0.40 + 0.28 * uPressProgress
    );
    glassRgb = mix(
        glassRgb,
        prismEdge,
        clamp(rimStroke * dirRim * rimBrightness, 0.0, 0.96)
    );
    glassRgb = clamp(glassRgb + float3(1.0, 1.0, 1.0) * innerGlassHighlight * mix(0.65, 0.45, uIsDark), 0.0, 1.0);

    float aa = 1.0 - smoothstep(-0.55, 0.65, d);
    if (uClipOutside > 0.5) {
        return half4(clamp(glassRgb, 0.0, 1.0) * aa, aa);
    }
    half4 rawBg = backdrop.eval(fragCoord);
    float3 outRgb = mix(float3(rawBg.r, rawBg.g, rawBg.b), clamp(glassRgb, 0.0, 1.0), aa);
    float outA = max(float(rawBg.a), aa);
    return half4(outRgb, outA);
}
"""

/**
 * ใช้ AGSL Final Optical Lens RenderEffect (API 33+, input = "backdrop"):
 * - uBevelWidth: ปกติ 0.24 -> กด/ลากบานออกเป็น 0.36–0.44 ของครึ่งความสูง
 * - uChromaPx: นิ่ง 1.8–2.5 px -> กด/ลาก 3.8–5.5 px
 * - uTintAlpha: Dark <= 0.04 / Light <= 0.06
 */
@Composable
fun Modifier.gpuLensBackdropEffect(
    lensRect: Rect,
    lensRadiusPx: Float,
    pressProgress: Float = 0f,
    velocity: Float = 0f,
    bevelWidth: Float = 0.26f + 0.17f * pressProgress, // 0.26 -> 0.43 ของครึ่งความสูง!
    chromaPx: Float = 2.2f + 2.8f * pressProgress + 0.8f * velocity, // 2.2px -> 5.8px!
    magRest: Float = 1.14f,
    magPress: Float = 1.28f,
    tintAlpha: Float? = null,
    clipOutside: Boolean = false,
    touchOffset: Offset = Offset.Unspecified
): Modifier {
    val glass = LocalLiquidGlass.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    if (lensRect.width <= 1f || lensRect.height <= 1f) return this

    val shader = remember { RuntimeShader(FINAL_OPTICAL_LENS_AGSL) }
    val resolvedTint = tintAlpha ?: if (glass.isDark) 0.032f else 0.048f
    var rootOffset by remember { mutableStateOf(Offset.Zero) }

    return this
        .onGloballyPositioned { coords ->
            rootOffset = coords.positionInRoot()
        }
        .graphicsLayer {
            clip = false
            shader.setFloatUniform("uCenter", lensRect.center.x, lensRect.center.y)
            shader.setFloatUniform("uSize", lensRect.width, lensRect.height)
            shader.setFloatUniform("uRadius", lensRadiusPx)
            val tx = if (touchOffset == Offset.Unspecified) lensRect.center.x else touchOffset.x
            val ty = if (touchOffset == Offset.Unspecified) lensRect.center.y else touchOffset.y
            shader.setFloatUniform("uTouchPos", tx, ty)

            val gTouch = GlobalTouchGlowState.lastTouchRoot
            val _gActive = GlobalTouchGlowState.touchActive
            val _gRel = GlobalTouchGlowState.releaseTimeMs
            val gAlpha = GlobalTouchGlowState.currentLightIntensity()
            if (gTouch != Offset.Unspecified && gAlpha > 0.01f) {
                shader.setFloatUniform("uGlobalTouchPos", gTouch.x - rootOffset.x, gTouch.y - rootOffset.y)
                shader.setFloatUniform("uGlobalTouchAlpha", gAlpha)
            } else {
                shader.setFloatUniform("uGlobalTouchPos", -9999f, -9999f)
                shader.setFloatUniform("uGlobalTouchAlpha", 0f)
            }

            shader.setFloatUniform("uPressProgress", pressProgress.coerceIn(0f, 1f))
            shader.setFloatUniform("uVelocity", velocity.coerceIn(0f, 1f))
            shader.setFloatUniform("uBevelWidth", bevelWidth.coerceIn(0.22f, 0.46f))
            shader.setFloatUniform("uChromaPx", chromaPx.coerceIn(1.8f, 6.0f))
            shader.setFloatUniform("uMagRest", magRest.coerceIn(1.06f, 1.24f))
            shader.setFloatUniform("uMagPress", magPress.coerceIn(1.16f, 1.36f))
            shader.setFloatUniform("uTintAlpha", resolvedTint.coerceIn(0f, if (glass.isDark) 0.04f else 0.06f))
            shader.setFloatUniform("uIsDark", if (glass.isDark) 1f else 0f)
            shader.setFloatUniform("uClipOutside", if (clipOutside) 1f else 0f)

            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "backdrop")
                .asComposeRenderEffect()
        }
}

/**
 * วาด Backdrop จริงจาก Hardware RenderNode (พิกัด root-aligned):
 * - applyLensShader = true: ส่งผ่าน AGSL Final Optical Lens (สำหรับ Card)
 * - staticBlurPx > 0f: ใช้ Static Cached Blur RenderEffect คงที่ (ห้ามอนิเมต blurRadius รายเฟรมเด็ดขาด!)
 */
@Composable
fun Modifier.realBackdropGpuLensSurface(
    sourceNode: RenderNode?,
    cornerRadius: Dp,
    pressProgress: Float = 0f,
    tintAlpha: Float? = null,
    touchOffset: Offset = Offset.Unspecified,
    applyLensShader: Boolean = true,
    staticBlurPx: Float = 0f
): Modifier {
    val glass = LocalLiquidGlass.current
    val resolvedTint = tintAlpha ?: if (glass.isDark) 0.035f else 0.055f
    var rootOffset by remember { mutableStateOf(Offset.Zero) }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && sourceNode != null) {
        val shader = remember {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(FINAL_OPTICAL_LENS_AGSL) else null
        }
        val localNode = remember { RenderNode("LocalBackdropLens") }
        val cachedBlur = remember(staticBlurPx) {
            if (staticBlurPx > 0.5f) {
                RenderEffect.createBlurEffect(staticBlurPx, staticBlurPx, Shader.TileMode.CLAMP)
            } else {
                null
            }
        }

        return this
            .onGloballyPositioned { coords ->
                rootOffset = coords.positionInRoot()
            }
            .drawBehind {
                val _syncPhase = LiquidGlassEnvironment.phaseState.floatValue
                val w = size.width.roundToInt().coerceAtLeast(1)
                val h = size.height.roundToInt().coerceAtLeast(1)
                val radiusPx = cornerRadius.toPx()

                localNode.setPosition(0, 0, w, h)
                val rec = localNode.beginRecording()
                try {
                    if (sourceNode.hasDisplayList()) {
                        rec.translate(-rootOffset.x, -rootOffset.y)
                        rec.drawRenderNode(sourceNode)
                    }
                } finally {
                    localNode.endRecording()
                }

                if (applyLensShader && shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    shader.setFloatUniform("uCenter", size.width * 0.5f, size.height * 0.5f)
                    shader.setFloatUniform("uSize", size.width, size.height)
                    shader.setFloatUniform("uRadius", radiusPx)
                    val tx = if (touchOffset == Offset.Unspecified) size.width * 0.25f else touchOffset.x
                    val ty = if (touchOffset == Offset.Unspecified) size.height * 0.22f else touchOffset.y
                    shader.setFloatUniform("uTouchPos", tx, ty)

                    val gTouch = GlobalTouchGlowState.lastTouchRoot
                    val _gActive = GlobalTouchGlowState.touchActive
                    val _gRel = GlobalTouchGlowState.releaseTimeMs
                    val gAlpha = GlobalTouchGlowState.currentLightIntensity()
                    if (gTouch != Offset.Unspecified && gAlpha > 0.01f) {
                        shader.setFloatUniform("uGlobalTouchPos", gTouch.x - rootOffset.x, gTouch.y - rootOffset.y)
                        shader.setFloatUniform("uGlobalTouchAlpha", gAlpha)
                    } else {
                        shader.setFloatUniform("uGlobalTouchPos", -9999f, -9999f)
                        shader.setFloatUniform("uGlobalTouchAlpha", 0f)
                    }

                    shader.setFloatUniform("uPressProgress", pressProgress.coerceIn(0f, 1f))
                    shader.setFloatUniform("uVelocity", 0f)
                    shader.setFloatUniform("uBevelWidth", 0.24f + 0.12f * pressProgress)
                    shader.setFloatUniform("uChromaPx", 2.0f + 2.0f * pressProgress)
                    shader.setFloatUniform("uMagRest", 1.04f)
                    shader.setFloatUniform("uMagPress", 1.10f)
                    shader.setFloatUniform("uTintAlpha", resolvedTint.coerceIn(0f, if (glass.isDark) 0.04f else 0.06f))
                    shader.setFloatUniform("uIsDark", if (glass.isDark) 1f else 0f)
                    shader.setFloatUniform("uClipOutside", 1f)
                    val lensEffect = RenderEffect.createRuntimeShaderEffect(shader, "backdrop")
                    localNode.setRenderEffect(
                        if (cachedBlur != null) RenderEffect.createChainEffect(lensEffect, cachedBlur) else lensEffect
                    )
                } else {
                    localNode.setRenderEffect(cachedBlur)
                }

                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRenderNode(localNode)
                }
            }
    }

    // Fallback API < 33: transparent hairline glass
    return this.drawBehind {
        val radiusPx = cornerRadius.toPx()
        val cr = CornerRadius(radiusPx, radiusPx)
        drawRoundRect(
            color = if (glass.isDark) Color.White.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.06f),
            cornerRadius = cr
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (glass.isDark) 0.65f else 0.94f),
                    Color.White.copy(alpha = 0.16f),
                    Color.White.copy(alpha = if (glass.isDark) 0.50f else 0.84f)
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            ),
            cornerRadius = cr,
            style = Stroke(width = 1.3.dp.toPx())
        )
    }
}
