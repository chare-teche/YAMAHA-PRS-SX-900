package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** How a light behaves. The app state decides the mode, the LED engine animates it. */
enum class LedMode { OFF, ON, BLINK, SLOW_BLINK, PULSE }

/** [color] null = use the colour written in panel_hotspots.json. [level] 0..1 = brightness when fully on. */
data class LedLook(val mode: LedMode, val color: Color? = null, val level: Float = 1f)

val LedBlue = Color(0xFF3DA0FF)
val LedOrange = Color(0xFFFF8C24)
val LedGreen = Color(0xFF36D982)

/** Wanted brightness (0..1) of a mode at time [tMs]. BLINK follows the tempo: one on/off cycle per beat. */
fun ledTarget(mode: LedMode, tMs: Long, beatMs: Long): Float = when (mode) {
    LedMode.OFF -> 0f
    LedMode.ON -> 1f
    LedMode.BLINK -> {
        val half = (beatMs / 2L).coerceAtLeast(120L)
        if ((tMs / half) % 2L == 0L) 1f else 0f
    }
    LedMode.SLOW_BLINK -> if ((tMs / 500L) % 2L == 0L) 1f else 0f
    LedMode.PULSE -> (0.55 + 0.45 * sin(tMs / 1000.0 * 2.0 * PI * 1.2)).toFloat()
}

/**
 * Live lights on top of panel_ui.png.
 * 1) every light that is painted ON inside the picture is covered by an "unlit" patch copied from the same picture,
 * 2) every LED is then drawn with a glow, only when its brightness is above zero.
 * Brightness rises in 40 ms and falls in 220 ms, so lights fade like real LEDs.
 * [flashUntil] = time (System.nanoTime()/1e6) until which a button is forced bright (button press flash).
 */
@Composable
fun LedLayer(
    image: ImageBitmap,
    spec: PanelSpec,
    looks: Map<String, LedLook>,
    flashUntil: Map<String, Long>,
    beatMs: Long,
    modifier: Modifier = Modifier
) {
    var frame by remember { mutableLongStateOf(0L) }
    val cur = remember { HashMap<String, Float>() }
    val last = remember { longArrayOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { frame = it }
    }
    Canvas(modifier) {
        val tick = frame
        if (tick == Long.MIN_VALUE) return@Canvas
        val k = size.width / spec.width
        val nowNs = System.nanoTime()
        val nowMs = nowNs / 1_000_000L
        val dt = if (last[0] == 0L) 0.016f else ((nowNs - last[0]) / 1e9f).coerceIn(0.001f, 0.05f)
        last[0] = nowNs

        for (h in spec.hotspots) if (h.led?.baked == true) drawCover(image, h, k)

        for (h in spec.hotspots) {
            val led = h.led ?: continue
            val look = looks[h.id]
            var target = if (look == null) 0f else ledTarget(look.mode, nowMs, beatMs) * look.level
            val fu = flashUntil[h.id]
            if (fu != null && nowMs < fu) target = 1f
            val c = cur[h.id] ?: 0f
            val rate = (if (target > c) dt / 0.04f else dt / 0.22f).coerceAtMost(1f)
            val n = c + (target - c) * rate
            cur[h.id] = n
            if (n > 0.02f) drawLed(led, look?.color ?: led.color, n, k)
        }
    }
}

/** Covers a light that is painted on inside panel_ui.png with an unlit patch copied from the same picture. */
private fun DrawScope.drawCover(image: ImageBitmap, h: Hotspot, k: Float) {
    if (h.id == "50") {
        // START has no unlit sample: paint its face grey and an unlit notch.
        val x0 = (h.cx - 16f) * k
        val y0 = 333f * k
        val hh = 12f * k
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF7E8A90), Color(0xFF727A83)), startY = y0, endY = y0 + hh),
            topLeft = Offset(x0, y0), size = Size(32f * k, hh), cornerRadius = CornerRadius(2f * k)
        )
        drawRoundRect(
            color = Color(0xFF9AA2AB),
            topLeft = Offset((h.cx - 9f) * k, 336f * k), size = Size(18f * k, 4f * k), cornerRadius = CornerRadius(2f * k)
        )
        return
    }
    val strip = h.isStrip
    val srcX = if (strip) 1261 else 667          // Registration 5 (strip) or CH-SU (panel) = never lit in the picture
    val srcY = if (strip) 326 else 108
    val sw = 36
    val sh = if (h.id == "45#1") 15 else if (strip) 26 else 27   // keyboard set 1: keep the digit "1"
    val dx = h.cx - 18f
    val dy = if (strip) 326f else h.cy - 17f
    drawImage(
        image = image,
        srcOffset = IntOffset(srcX, srcY), srcSize = IntSize(sw, sh),
        dstOffset = IntOffset((dx * k).roundToInt(), (dy * k).roundToInt()),
        dstSize = IntSize((sw * k).roundToInt(), (sh * k).roundToInt())
    )
}

/** Soft glow + coloured pill + bright core. */
private fun DrawScope.drawLed(led: LedSpec, color: Color, b: Float, k: Float) {
    val cx = led.cx * k
    val cy = led.cy * k
    val w = led.w * k
    val h = led.h * k
    val r = h * 3.2f + w * 0.35f
    drawCircle(
        brush = Brush.radialGradient(listOf(color.copy(alpha = 0.55f * b), Color.Transparent), center = Offset(cx, cy), radius = r),
        radius = r, center = Offset(cx, cy), blendMode = BlendMode.Plus
    )
    drawRoundRect(
        color = color.copy(alpha = 0.35f + 0.65f * b),
        topLeft = Offset(cx - w / 2f, cy - h / 2f), size = Size(w, h), cornerRadius = CornerRadius(h / 2f)
    )
    drawRoundRect(
        color = lerp(color, Color.White, 0.85f).copy(alpha = b),
        topLeft = Offset(cx - w * 0.3f, cy - h * 0.25f), size = Size(w * 0.6f, h * 0.5f), cornerRadius = CornerRadius(h * 0.25f)
    )
}
