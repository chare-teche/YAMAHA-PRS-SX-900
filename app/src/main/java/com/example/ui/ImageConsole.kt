package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.viewmodel.ArrangerViewModel
import com.example.viewmodel.UiState
import kotlin.math.abs

/** Switch for the debug overlay (cyan = touch boxes, magenta = LED slots). Long-press the STKS button to flip it. */
object PanelDebug { var on by mutableStateOf(false) }

private const val LCD_W = 340f   // virtual LCD size: the pages are drawn in 340 x 191 dp and scaled into the LCD
private const val LCD_ASPECT = 16f / 9f

/** Whole screen: panel_ui.png with live lights and touch areas on top, the real playable keyboard below. */
@Composable
fun ImageConsoleApp(vm: ArrangerViewModel) {
    val s by vm.ui.collectAsState()
    SideEffect { Pal.apply(s.skin) }
    var zoom by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val scale = (maxHeight.value / 360f).coerceIn(0.8f, 1.6f)
            CompositionLocalProvider(LocalScale provides scale) {
                Column(Modifier.fillMaxSize()) {
                    PanelImage(vm, s, zoom, { zoom = !zoom }, Modifier.fillMaxWidth().aspectRatio(1780f / 421f))
                    KeyboardArea(vm, s, Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
        if (zoom) {
            // Big copy of the LCD: tap the YAMAHA logo above the LCD (or the dark area around) to close.
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable { zoom = false },
                contentAlignment = Alignment.Center
            ) {
                LcdContent(vm, s, Modifier.fillMaxWidth(0.72f).aspectRatio(LCD_ASPECT))
            }
        }
    }
}

/** The LCD pages, drawn on a fixed virtual screen and scaled to the size of [modifier]: nothing can overflow. */
@Composable
private fun LcdContent(vm: ArrangerViewModel, s: UiState, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(3.dp)).background(Color(0xFF04060A))) {
        val sc = maxWidth.value / LCD_W
        Box(
            Modifier
                .requiredSize(LCD_W.dp, (LCD_W / LCD_ASPECT).dp)
                .graphicsLayer { scaleX = sc; scaleY = sc; transformOrigin = TransformOrigin(0f, 0f) }
        ) {
            CompositionLocalProvider(LocalScale provides 1f) {
                if (s.screen == null) MainPageLcd(vm, s, Modifier.fillMaxSize())
                else LcdPages(vm, s, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun PanelImage(vm: ArrangerViewModel, s: UiState, zoom: Boolean, onZoom: () -> Unit, modifier: Modifier) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val spec = remember { PanelSpecLoader.load(ctx) }
    val image: ImageBitmap = ImageBitmap.imageResource(R.drawable.panel_ui)
    val sNow by rememberUpdatedState(s)
    val flashUntil = remember { java.util.concurrent.ConcurrentHashMap<String, Long>() }
    val looks = remember(s, spec) { spec.hotspots.associate { it.id to panelLook(it, s) } }
    val beatMs = 60000L / s.tempo.coerceAtLeast(40)

    // START light: one bright pulse on beat 1 of every bar while the style runs.
    LaunchedEffect(s.measure, s.beat, s.running) {
        if (s.running && s.beat == 1) flashUntil["50"] = System.nanoTime() / 1_000_000L + 160L
    }

    BoxWithConstraints(modifier) {
        Image(
            bitmap = image, contentDescription = null,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds
        )
        LedLayer(image, spec, looks, flashUntil, beatMs, Modifier.fillMaxSize())

        for (h in spec.hotspots) {
            when (h.kind) {
                "button", "roundbutton" -> Touch(spec, h, h.cx, h.cy, h.w, h.h,
                    onDown = {
                        view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                        if (h.led != null) {
                            val len = if (h.action.startsWith("pad.hit.")) 300L else 120L
                            flashUntil[h.id] = System.nanoTime() / 1_000_000L + len
                        }
                        if (h.id != "44") panelPress(h, vm, sNow)       // STKS acts on release (long press = debug)
                    },
                    onUp = { ms ->
                        if (h.id == "44") {
                            if (ms >= 700L) {
                                PanelDebug.on = !PanelDebug.on
                            } else {
                                panelPress(h, vm, sNow)
                            }
                        }
                    })
                "knob" -> KnobTouch(spec, h, if (h.action == "master.volume") s.masterVol else if (h.action == "style.volume") s.styleVol else 0f,
                    onTap = { if (h.action == "userchord.cycle") panelPress(h, vm, sNow) },
                    onChange = { v -> if (h.action == "master.volume") vm.setMaster(v) else if (h.action == "style.volume") vm.setStyleVol(v) })
                "dial" -> DialTouch(spec, h) { vm.nudgeTempo(it) }
            }
        }

        // Tap the YAMAHA logo above the LCD: big LCD on / off.
        Touch(spec, null, 896f, 36f, 130f, 26f, onDown = { onZoom() }, onUp = { })

        // The LCD itself, inside the LCD of the picture.
        val lcd = spec.hotspots.firstOrNull { it.kind == "lcd" }
        if (lcd != null && !zoom) {
            LcdContent(
                vm, s,
                Modifier
                    .offset(maxWidth * ((lcd.cx - lcd.w / 2f) / spec.width), maxHeight * ((lcd.cy - lcd.h / 2f) / spec.height))
                    .size(maxWidth * (lcd.w / spec.width), maxHeight * (lcd.h / spec.height))
            )
        }

        if (PanelDebug.on) {
            Canvas(Modifier.fillMaxSize()) {
                val k = size.width / spec.width
                val paint = android.graphics.Paint().apply { color = android.graphics.Color.YELLOW; textSize = 9f * k * 1.6f }
                for (h in spec.hotspots) {
                    drawRect(Color.Cyan, Offset((h.cx - h.w / 2f) * k, (h.cy - h.h / 2f) * k), Size(h.w * k, h.h * k), style = Stroke(1.5f))
                    h.led?.let { l ->
                        drawRect(Color.Magenta, Offset((l.cx - l.w / 2f) * k, (l.cy - l.h / 2f) * k), Size(l.w * k, l.h * k), style = Stroke(1.5f))
                    }
                    drawIntoCanvas { it.nativeCanvas.drawText(h.id, (h.cx - h.w / 2f) * k + 2f, (h.cy - h.h / 2f) * k + paint.textSize, paint) }
                }
            }
        }
    }
}

/** Touch area of a button. [onDown] runs at once when the finger lands, [onUp] gets the press time in ms. Many fingers at once are fine. */
@Composable
private fun BoxWithConstraintsScope.Touch(
    spec: PanelSpec, h: Hotspot?, cx: Float, cy: Float, w: Float, hh: Float,
    onDown: () -> Unit, onUp: (Long) -> Unit
) {
    val down by rememberUpdatedState(onDown)
    val up by rememberUpdatedState(onUp)
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier
            .offset(maxWidth * ((cx - w / 2f) / spec.width), maxHeight * ((cy - hh / 2f) / spec.height))
            .size(maxWidth * (w / spec.width), maxHeight * (hh / spec.height))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val t0 = System.nanoTime()
                    pressed = true
                    down()
                    waitForUpOrCancellation()
                    pressed = false
                    up((System.nanoTime() - t0) / 1_000_000L)
                }
            }
    ) {
        if (pressed && h != null) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(3.dp)).background(Color.Black.copy(alpha = 0.22f)))
    }
}

/** Round knob: drag up = more, drag down = less (0..1). A short tap calls [onTap] (CHORD DRUM). */
@Composable
private fun BoxWithConstraintsScope.KnobTouch(
    spec: PanelSpec, h: Hotspot, value: Float, onTap: () -> Unit, onChange: (Float) -> Unit
) {
    val cur by rememberUpdatedState(value)
    val cb by rememberUpdatedState(onChange)
    val tap by rememberUpdatedState(onTap)
    Box(
        Modifier
            .offset(maxWidth * ((h.cx - h.w / 2f) / spec.width), maxHeight * ((h.cy - h.h / 2f) / spec.height))
            .size(maxWidth * (h.w / spec.width), maxHeight * (h.h / spec.height))
            .pointerInput(Unit) { detectTapGestures { tap() } }
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    cb((cur - drag.y / 350f).coerceIn(0f, 1f))
                }
            }
    )
}

/** Big round dial: turn by dragging; every [Hotspot.stepPx] pixels changes the tempo by 1. */
@Composable
private fun BoxWithConstraintsScope.DialTouch(spec: PanelSpec, h: Hotspot, onDelta: (Int) -> Unit) {
    val cb by rememberUpdatedState(onDelta)
    val step = h.stepPx
    Box(
        Modifier
            .offset(maxWidth * ((h.cx - h.w / 2f) / spec.width), maxHeight * ((h.cy - h.h / 2f) / spec.height))
            .size(maxWidth * (h.w / spec.width), maxHeight * (h.h / spec.height))
            .pointerInput(Unit) {
                var acc = 0f
                detectDragGestures(onDragStart = { acc = 0f }) { change, drag ->
                    change.consume()
                    acc += drag.x - drag.y
                    while (abs(acc) >= step) {
                        if (acc > 0) { cb(1); acc -= step } else { cb(-1); acc += step }
                    }
                }
            }
    )
}
