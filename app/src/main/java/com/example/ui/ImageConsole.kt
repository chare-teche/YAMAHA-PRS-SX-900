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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.Sec
import com.example.viewmodel.ArrangerViewModel
import com.example.viewmodel.Screen
import com.example.viewmodel.UiState
import kotlin.math.abs

// The picture res/drawable-nodpi/panel_ui.png is 1844 x 447 pixels. All positions below are in those pixels
// (centre x, centre y, width, height), so they scale to any screen automatically.
private const val PW = 1844f
private const val PH = 447f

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
                KeyboardArea(vm, s, Modifier.fillMaxWidth().weight(1f))
            }
        }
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
                .offset(maxWidth * (773f / PW), maxHeight * (66f / PH))
                .size(maxWidth * (365f / PW), maxHeight * (236f / PH))
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF04060A))
        ) {
            if (s.screen == null) MainPageLcd(vm, s, Modifier.fillMaxSize())
            else LcdPages(vm, s, Modifier.fillMaxSize())
        }

        // ---- STYLE CONTROL ----
        Spot(485f, 114f, 66f, 40f) { vm.openScreen(Screen.STYLE) }
        Spot(560f, 114f, 66f, 40f) { vm.openScreen(Screen.STYLE) }
        Spot(634f, 114f, 66f, 40f) { vm.openScreen(Screen.STYLE) }
        Spot(709f, 114f, 66f, 40f, s.screen == Screen.MIXER) { vm.openScreen(Screen.MIXER) }
        Spot(485f, 180f, 66f, 40f, !s.trackMute[3]) { vm.toggleTrackMute(3) }   // Chord
        Spot(560f, 180f, 66f, 40f, !s.trackMute[2]) { vm.toggleTrackMute(2) }   // Bass
        Spot(634f, 180f, 66f, 40f, !s.trackMute[0]) { vm.toggleTrackMute(0) }   // Drum
        Spot(709f, 180f, 66f, 40f, !s.trackMute[5]) { vm.toggleTrackMute(5) }   // Pad

        // ---- Knobs (drag up/down) ----
        KnobSpot(389f, 180f, 80f, s.masterVol) { vm.setMaster(it) }
        KnobSpot(388f, 275f, 72f, s.styleVol) { vm.setStyleVol(it) }
        Spot(515f, 280f, 56f, 56f) { vm.setChordKeys((s.chordKeys + 1) % 4) }   // Chord Assist: cycles Auto/1/2/3 keys
        Spot(617f, 278f, 56f, 56f, s.fadeActive, Pal.gold) { vm.toggleFade() }

        // ---- Top right ----
        Spot(1206f, 82f, 64f, 38f) { vm.openScreen(Screen.SETTINGS) }   // Menu
        Spot(1280f, 82f, 64f, 38f) { vm.openScreen(null) }              // Exit
        Spot(1442f, 82f, 64f, 38f, s.screen == Screen.SETTINGS) { vm.openScreen(Screen.SETTINGS) }   // Setting
        Spot(1518f, 82f, 64f, 38f) { vm.openUserPage() }                // Utility

        // ---- Voice buttons (all open the Voice page) ----
        val vx = listOf(1318f, 1385f, 1452f, 1519f)
        for (x in vx) {
            Spot(x, 167f, 62f, 38f) { vm.openScreen(Screen.VOICE) }
            Spot(x, 231f, 62f, 38f) { vm.openScreen(Screen.VOICE) }
        }

        // ---- Big dial = tempo, Q.T. = tap tempo, Settings ----
        DialSpot(1224f, 181f, 100f) { vm.nudgeTempo(it) }
        Spot(1203f, 270f, 44f, 26f) { vm.tapTempo() }
        Spot(1271f, 270f, 44f, 26f) { vm.openScreen(Screen.SETTINGS) }

        // ---- Section strip ----
        val sy = 387f
        // Intro 1-3; the 4th "intro" button of the picture is used as START / STOP
        SecSpot(vm, s, Sec.INTRO_1, 191f, sy, 54f)
        SecSpot(vm, s, Sec.INTRO_2, 248f, sy, 54f)
        SecSpot(vm, s, Sec.INTRO_3, 304f, sy, 54f)
        Spot(360f, sy, 54f, 44f, s.running, Pal.orange) { vm.startStop() }
        SecSpot(vm, s, Sec.MAIN_A, 448f, sy, 64f)
        SecSpot(vm, s, Sec.MAIN_B, 516f, sy, 64f)
        SecSpot(vm, s, Sec.MAIN_C, 584f, sy, 64f)
        SecSpot(vm, s, Sec.MAIN_D, 652f, sy, 64f)
        SecSpot(vm, s, Sec.BREAK, 752f, sy, 62f)
        SecSpot(vm, s, Sec.FILL_A, 838f, sy, 58f)
        SecSpot(vm, s, Sec.FILL_B, 899f, sy, 58f)
        SecSpot(vm, s, Sec.FILL_C, 960f, sy, 58f)
        SecSpot(vm, s, Sec.FILL_D, 1022f, sy, 58f)
        SecSpot(vm, s, Sec.END_1, 1107f, sy, 58f)
        SecSpot(vm, s, Sec.END_2, 1164f, sy, 58f)
        SecSpot(vm, s, Sec.END_3, 1221f, sy, 58f)
        val rx = listOf(1313f, 1380f, 1446f, 1514f)
        for (i in 0..3) Spot(rx[i], sy, 62f, 44f, s.activeReg == i, Pal.gold) { vm.recallReg(i) }
        val px = listOf(1605f, 1663f, 1720f, 1777f)
        val pads = listOf(82, 36, 38, 54)
        for (i in 0..3) Spot(px[i], sy, 54f, 44f) { vm.padHit(pads[i]) }
    }
}

@Composable
private fun BoxWithConstraintsScope.SecSpot(vm: ArrangerViewModel, s: UiState, sec: Sec, cx: Float, cy: Float, w: Float) {
    val playing = s.running && s.playingSection == sec.ordinal
    val target = sec.isMain && s.targetMain == sec.ordinal
    val armed = s.armedIntro == sec.ordinal
    Spot(cx, cy, w, 44f, playing || target || armed, if (playing) Pal.orange else Color(0xFF3DA0FF)) { vm.pressSection(sec) }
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
