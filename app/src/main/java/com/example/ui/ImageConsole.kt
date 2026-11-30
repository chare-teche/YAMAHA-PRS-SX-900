package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.Sec
import com.example.viewmodel.ArrangerViewModel
import com.example.viewmodel.Screen
import com.example.viewmodel.UiState
import kotlin.math.abs

// The picture res/drawable-nodpi/panel_ui.png is 1780 x 421 pixels. All positions below are in those pixels
// (centre x, centre y, width, height), so they scale to any screen automatically.
private const val PW = 1780f
private const val PH = 421f

/** Whole screen: your picture as the control panel on top, the real playable keyboard below. */
@Composable
fun ImageConsoleApp(vm: ArrangerViewModel) {
    val s by vm.ui.collectAsState()
    SideEffect { Pal.apply(s.skin) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val scale = (maxHeight.value / 360f).coerceIn(0.8f, 1.6f)
        CompositionLocalProvider(LocalScale provides scale) {
            Column(Modifier.fillMaxSize()) {
                PanelImage(vm, s, Modifier.fillMaxWidth().aspectRatio(PW / PH))
                ScreenshotKeyboard(vm, s, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

/** Full-width glossy keyboard (white keys + glossy black keys) with a thin red line on top. */
@Composable
private fun ScreenshotKeyboard(vm: ArrangerViewModel, s: UiState, modifier: Modifier) {
    val l = s.keyLayout
    Column(modifier.background(Color.Black)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFFE0102A)))
        PianoKeyboard(
            lo = l.lo,
            hi = l.hi,
            startIdx = s.startIdx,
            visible = s.visibleWhites,
            blackWidth = s.blackWidth,
            blackHeight = s.blackHeight,
            showLabels = s.showLabels,
            split = s.splitNote,
            pressed = s.pressed,
            onDown = { n, y -> vm.noteDown(n, y) },
            onUp = { n -> vm.noteUp(n) },
            modifier = Modifier.fillMaxWidth().weight(1f),
            realistic = true
        )
    }
}

@Composable
private fun PanelImage(vm: ArrangerViewModel, s: UiState, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        Image(
            painter = painterResource(R.drawable.panel_ui),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )

        // ---- Real LCD placed over the LCD of the picture ----
        Box(
            Modifier
                .offset(maxWidth * (736f / PW), maxHeight * (57f / PH))
                .size(maxWidth * (320f / PW), maxHeight * (181f / PH))
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF04060A))
        ) {
            // The LCD gets its own text scale taken from the LCD box itself (not from the whole screen) and ignores the
            // phone's system font size, so names and values always stay small and inside the display like the real SX900.
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val lcdScale = (maxHeight.value / 82f).coerceIn(0.55f, 1.5f)
                val d = LocalDensity.current
                CompositionLocalProvider(
                    LocalScale provides lcdScale,
                    LocalDensity provides Density(d.density, 1f)
                ) {
                    if (s.screen == null) MainPageLcd(vm, s, Modifier.fillMaxSize())
                    else LcdPages(vm, s, Modifier.fillMaxSize())
                }
            }
        }

        // ---- PLAYER row ----
        Spot(466f, 78f, 50f, 26f) { vm.openScreen(Screen.STYLE) }
        Spot(520f, 78f, 50f, 26f) { vm.openScreen(Screen.STYLE) }
        Spot(574f, 78f, 50f, 26f) { vm.openScreen(Screen.STYLE) }
        Spot(630f, 78f, 50f, 26f, s.running, Pal.orange) { vm.startStop() }
        Spot(685f, 78f, 46f, 26f) { vm.openScreen(Screen.STYLE) }          // Select

        // ---- CH-ME .. CH-SU row: track mutes + mixer ----
        Spot(464f, 125f, 46f, 26f, !s.trackMute[3]) { vm.toggleTrackMute(3) }   // Chord
        Spot(518f, 125f, 46f, 26f, !s.trackMute[2]) { vm.toggleTrackMute(2) }   // Bass
        Spot(574f, 125f, 46f, 26f, !s.trackMute[0]) { vm.toggleTrackMute(0) }   // Drum
        Spot(629f, 125f, 46f, 26f, !s.trackMute[5]) { vm.toggleTrackMute(5) }   // Pad
        Spot(685f, 125f, 46f, 26f, s.screen == Screen.MIXER) { vm.openScreen(Screen.MIXER) }

        // ---- TEMPO / OCTAVE / TRAN / - / + ----
        Spot(464f, 175f, 46f, 26f) { vm.openScreen(Screen.SETTINGS) }
        Spot(518f, 175f, 46f, 26f) { vm.openScreen(Screen.VOICE) }
        Spot(574f, 175f, 46f, 26f) { vm.openScreen(Screen.VOICE) }
        Spot(629f, 175f, 46f, 26f) { vm.nudgeTempo(-1) }
        Spot(685f, 175f, 46f, 26f) { vm.nudgeTempo(1) }
        Spot(685f, 227f, 46f, 26f) { vm.tapTempo() }                            // Reset TE

        // ---- Knobs (drag up/down) ----
        KnobSpot(383f, 172f, 80f, s.masterVol) { vm.setMaster(it) }
        KnobSpot(384f, 269f, 46f, s.styleVol) { vm.setStyleVol(it) }
        Spot(483f, 269f, 46f, 46f) { vm.setChordKeys((s.chordKeys + 1) % 4) }   // Chord Drum knob: cycles Auto/1/2/3 keys
        Spot(575f, 275f, 46f, 26f, s.fadeActive, Pal.gold) { vm.toggleFade() }

        // ---- Top right ----
        Spot(1106f, 78f, 46f, 26f) { vm.openScreen(Screen.SETTINGS) }   // Menu
        Spot(1161f, 78f, 46f, 26f) { vm.openScreen(null) }              // Exit
        Spot(1289f, 78f, 46f, 26f, s.screen == Screen.SETTINGS) { vm.openScreen(Screen.SETTINGS) }   // Setting
        Spot(1343f, 78f, 46f, 26f) { vm.openUserPage() }                // My Set

        // ---- Voice-style buttons (all open the Voice page) ----
        val vx = listOf(1236f, 1289f, 1343f, 1397f)
        for (x in vx) {
            Spot(x, 124f, 46f, 26f) { vm.openScreen(Screen.VOICE) }
            Spot(x, 212f, 46f, 26f) { vm.openScreen(Screen.VOICE) }
        }
        Spot(1343f, 168f, 46f, 26f) { vm.openScreen(Screen.VOICE) }
        Spot(1397f, 168f, 46f, 26f) { vm.openScreen(Screen.VOICE) }

        // ---- Big dial = tempo, < > = tempo -/+, Q.T. = tap tempo, STKS = settings ----
        DialSpot(1131f, 151f, 90f) { vm.nudgeTempo(it) }
        Spot(1099f, 225f, 30f, 26f) { vm.nudgeTempo(-1) }
        Spot(1158f, 225f, 30f, 26f) { vm.nudgeTempo(1) }
        Spot(1102f, 274f, 44f, 26f) { vm.tapTempo() }
        Spot(1158f, 274f, 34f, 34f) { vm.openScreen(Screen.SETTINGS) }

        // ---- Keyboard Set 1-5 (registrations 1-5) ----
        val kx = listOf(779f, 836f, 894f, 951f, 1008f)
        for (i in 0..4) Spot(kx[i], 275f, 44f, 26f, s.activeReg == i, Pal.gold) { vm.recallReg(i) }

        // ---- Section strip ----
        val sy = 366f
        SecSpot(vm, s, Sec.INTRO_1, 245f, sy, 44f)
        SecSpot(vm, s, Sec.INTRO_2, 294f, sy, 44f)
        SecSpot(vm, s, Sec.INTRO_3, 343f, sy, 44f)
        SecSpot(vm, s, Sec.MAIN_A, 398f, sy, 44f)
        SecSpot(vm, s, Sec.MAIN_B, 446f, sy, 44f)
        SecSpot(vm, s, Sec.MAIN_C, 494f, sy, 44f)
        SecSpot(vm, s, Sec.MAIN_D, 543f, sy, 44f)
        SecSpot(vm, s, Sec.BREAK, 597f, sy, 44f)
        Spot(657f, sy, 52f, 56f, s.running, Pal.orange) { vm.startStop() }      // START / STOP
        SecSpot(vm, s, Sec.FILL_A, 717f, sy, 44f)
        SecSpot(vm, s, Sec.FILL_B, 764f, sy, 44f)
        SecSpot(vm, s, Sec.FILL_C, 812f, sy, 44f)
        SecSpot(vm, s, Sec.FILL_D, 860f, sy, 44f)
        SecSpot(vm, s, Sec.END_1, 913f, sy, 44f)
        SecSpot(vm, s, Sec.END_2, 962f, sy, 44f)
        SecSpot(vm, s, Sec.END_3, 1011f, sy, 44f)
        // Registration memory: 8 buttons
        val rx = listOf(1079f, 1127f, 1177f, 1230f, 1279f, 1329f, 1382f, 1430f)
        for (i in 0..7) Spot(rx[i], sy, 44f, 56f, s.activeReg == i, Pal.gold) { vm.recallReg(i) }
        // Pads 1-4
        val px = listOf(1497f, 1545f, 1593f, 1641f)
        val pads = listOf(82, 36, 38, 54)
        for (i in 0..3) Spot(px[i], sy, 44f, 56f) { vm.padHit(pads[i]) }
    }
}

@Composable
private fun BoxWithConstraintsScope.SecSpot(vm: ArrangerViewModel, s: UiState, sec: Sec, cx: Float, cy: Float, w: Float) {
    val playing = s.running && s.playingSection == sec.ordinal
    val target = sec.isMain && s.targetMain == sec.ordinal
    val armed = s.armedIntro == sec.ordinal
    Spot(cx, cy, w, 56f, playing || target || armed, if (playing) Pal.orange else Color(0xFF3DA0FF)) { vm.pressSection(sec) }
}

/** An invisible touch area on top of a button of the picture. It glows while pressed, or when [lit] is true. */
@Composable
private fun BoxWithConstraintsScope.Spot(
    cx: Float, cy: Float, w: Float, h: Float,
    lit: Boolean = false,
    glow: Color = Color(0xFF3DA0FF),
    onTap: () -> Unit
) {
    val cb by rememberUpdatedState(onTap)
    var down by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(5.dp)
    val base = Modifier
        .offset(maxWidth * ((cx - w / 2f) / PW), maxHeight * ((cy - h / 2f) / PH))
        .size(maxWidth * (w / PW), maxHeight * (h / PH))
    Box(
        base
            .clip(shape)
            .then(if (lit || down) Modifier.background(glow.copy(alpha = if (down) 0.45f else 0.30f)).border(1.dp, glow.copy(alpha = 0.9f), shape) else Modifier)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { down = true; tryAwaitRelease(); down = false },
                    onTap = { cb() }
                )
            }
    )
}

/** Round knob area: drag up = more, drag down = less (0..1). */
@Composable
private fun BoxWithConstraintsScope.KnobSpot(cx: Float, cy: Float, size: Float, value: Float, onChange: (Float) -> Unit) {
    val cur by rememberUpdatedState(value)
    val cb by rememberUpdatedState(onChange)
    Box(
        Modifier
            .offset(maxWidth * ((cx - size / 2f) / PW), maxHeight * ((cy - size / 2f) / PH))
            .size(maxWidth * (size / PW), maxHeight * (size / PH))
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    cb((cur - drag.y / 350f).coerceIn(0f, 1f))
                }
            }
    )
}

/** Big round dial: turn by dragging; every ~14 pixels changes the tempo by 1. */
@Composable
private fun BoxWithConstraintsScope.DialSpot(cx: Float, cy: Float, size: Float, onDelta: (Int) -> Unit) {
    val cb by rememberUpdatedState(onDelta)
    Box(
        Modifier
            .offset(maxWidth * ((cx - size / 2f) / PW), maxHeight * ((cy - size / 2f) / PH))
            .size(maxWidth * (size / PW), maxHeight * (size / PH))
            .pointerInput(Unit) {
                var acc = 0f
                detectDragGestures(onDragStart = { acc = 0f }) { change, drag ->
                    change.consume()
                    acc += drag.x - drag.y
                    while (abs(acc) >= 14f) {
                        if (acc > 0) { cb(1); acc -= 14f } else { cb(-1); acc += 14f }
                    }
                }
            }
    )
}
