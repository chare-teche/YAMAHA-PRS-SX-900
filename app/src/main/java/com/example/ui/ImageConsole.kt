package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import com.example.audio.Chords
import androidx.compose.foundation.layout.width
import com.example.audio.Sec
import com.example.viewmodel.ArrangerViewModel
import com.example.viewmodel.Screen
import com.example.viewmodel.UiState
import kotlin.math.abs

// The picture res/drawable-nodpi/panel_ui.png is 1780 x 421 pixels. Legacy anchors link existing actions
// to entries in assets/ui/panel-map.json; the JSON percentages define the actual hit-area bounds.
private const val PW = 1780f
private const val PH = 421f
private const val LCD_VW = 270f   // virtual LCD size in dp, scaled down to the LCD of the picture
private const val LCD_VH = 152f

/** Whole screen: your picture as the control panel on top, the real playable keyboard below. */
@Composable
fun ImageConsoleApp(vm: ArrangerViewModel) {
    val s by vm.ui.collectAsState()
    val context = LocalContext.current
    val panelMap = remember(context) { PanelMapState.load(context) }
    SideEffect { Pal.apply(s.skin) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val scale = (maxHeight.value / 360f).coerceIn(0.8f, 1.6f)
        CompositionLocalProvider(LocalScale provides scale, LocalPanelMap provides panelMap) {
            Column(Modifier.fillMaxSize()) {
                PanelImage(vm, s, Modifier.fillMaxWidth().aspectRatio(PW / PH))
                ScreenshotKeyboard(vm, s, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

/**
 * ORG-style keyboard area: a tool strip (KEYS 7-32, OCTAVE, SPLIT, USER CHORD, SUSTAIN, LOCK),
 * vertical PITCH / MOD sliders on the left and the glossy keyboard with a thin red line on top.
 */
@Composable
private fun ScreenshotKeyboard(vm: ArrangerViewModel, s: UiState, modifier: Modifier) {
    val l = s.keyLayout
    val oct = s.startIdx / 7 + 1
    val splitName = Chords.NOTE_NAMES[s.splitNote % 12] + (s.splitNote / 12 - 1)
    Column(modifier.background(Color.Black)) {
        Row(Modifier.fillMaxWidth().height(30.dp * LocalScale.current).background(Color(0xFF0E1220))) {
            PanelButton("KEYS –", Modifier.weight(1f).fillMaxHeight(), false, Pal.blue, fontSize = 8f) { vm.setVisibleWhites(s.visibleWhites - 1) }
            PanelButton("" + s.visibleWhites, Modifier.weight(0.7f).fillMaxHeight(), true, Pal.gold, fontSize = 9f) { }
            PanelButton("KEYS +", Modifier.weight(1f).fillMaxHeight(), false, Pal.blue, fontSize = 8f) { vm.setVisibleWhites(s.visibleWhites + 1) }
            PanelButton("OCT –", Modifier.weight(1f).fillMaxHeight(), false, Pal.blue, fontSize = 8f) { vm.setStartIdx(s.startIdx - 7) }
            PanelButton("C" + oct, Modifier.weight(0.7f).fillMaxHeight(), true, Pal.gold, fontSize = 9f) { }
            PanelButton("OCT +", Modifier.weight(1f).fillMaxHeight(), false, Pal.blue, fontSize = 8f) { vm.setStartIdx(s.startIdx + 7) }
            PanelButton("SPLIT " + splitName, Modifier.weight(1.5f).fillMaxHeight(), s.splitSetMode, Pal.orange, fontSize = 8f) { vm.toggleSplitSet() }
            val cn = listOf("AUTO", "1 KEY", "2 KEYS", "3 KEYS")
            for (i in 0..3) {
                PanelButton(cn[i], Modifier.weight(1f).fillMaxHeight(), s.chordKeys == i, Pal.green, fontSize = 8f) { vm.setChordKeys(i) }
            }
            PanelButton("SUSTAIN", Modifier.weight(1.2f).fillMaxHeight(), s.sustain, Pal.gold, fontSize = 8f) { vm.setSustain(!s.sustain) }
            PanelButton("LOCK", Modifier.weight(0.9f).fillMaxHeight(), s.panelLock, Pal.red, fontSize = 8f) { vm.toggleLock() }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFFE0102A)))
        Row(Modifier.fillMaxWidth().weight(1f)) {
            Row(
                Modifier.width(64.dp).fillMaxHeight().background(Pal.navyDeep).padding(2.dp)
            ) {
                VerticalWheel("PITCH", s.pitchBend, true, { vm.setPitchBend(it) }, Modifier.weight(1f).fillMaxHeight())
                VerticalWheel("MOD", s.modulation, false, { vm.setModulation(it) }, Modifier.weight(1f).fillMaxHeight())
            }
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
                modifier = Modifier.weight(1f).fillMaxHeight(),
                realistic = true
            )
        }
    }
}

@Composable
private fun PanelImage(vm: ArrangerViewModel, s: UiState, modifier: Modifier) {
    val panelMap = LocalPanelMap.current
    BoxWithConstraints(modifier) {
        Image(
            painter = painterResource(
                if (s.screen == Screen.MIXER) R.drawable.panel_slider_mode else R.drawable.panel_ui
            ),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            alignment = Alignment.TopCenter,
            contentScale = if (s.screen == Screen.MIXER) ContentScale.Crop else ContentScale.FillBounds
        )

        // ---- Real LCD placed over the LCD of the picture ----
        // The LCD content is laid out on a fixed virtual screen (LCD_VW x LCD_VH dp, system font size ignored)
        // and scaled to fit the LCD of the picture, so names and texts keep the same small proportions on every phone.
        val lcdW = maxWidth * (320f / PW)
        Box(
            Modifier
                .offset(maxWidth * (736f / PW), maxHeight * (57f / PH))
                .size(lcdW, maxHeight * (181f / PH))
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF04060A))
        ) {
            val k = lcdW.value / LCD_VW
            val d = LocalDensity.current
            CompositionLocalProvider(
                LocalScale provides 1f,
                LocalDensity provides Density(d.density, 1f)
            ) {
                Box(
                    Modifier
                        .wrapContentSize(Alignment.TopStart, unbounded = true)
                        .size(LCD_VW.dp, LCD_VH.dp)
                        .graphicsLayer {
                            scaleX = k; scaleY = k
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                ) {
                    if (s.screen == null) MainPageLcd(vm, s, Modifier.fillMaxSize())
                    else LcdPages(vm, s, Modifier.fillMaxSize())
                }
            }
        }

        Box(
            Modifier
                .offset(maxWidth * (840f / PW), maxHeight * (18f / PH))
                .size(maxWidth * (100f / PW), maxHeight * (38f / PH))
                .pointerInput(panelMap.isCalibrating) {
                    detectTapGestures(onLongPress = { panelMap.toggleCalibration() })
                }
        )

        val sel = s.selectedPart
        val nStyles = com.example.audio.Styles.all.size

        // ---- PLAYER row: previous / next style, back to Main A, start-stop, style browser ----
        Spot(466f, 78f, 50f, 26f) { vm.selectStyle((s.styleIdx - 1 + nStyles) % nStyles) }
        Spot(520f, 78f, 50f, 26f) { vm.selectStyle((s.styleIdx + 1) % nStyles) }
        Spot(574f, 78f, 50f, 26f) { vm.pressSection(Sec.MAIN_A) }
        Spot(630f, 78f, 50f, 26f, s.running, Pal.orange) { vm.startStop() }
        Spot(685f, 78f, 46f, 26f, s.screen == Screen.STYLE) { vm.openScreen(Screen.STYLE) }   // Select

        // ---- CH-ME .. CH-SU: track mutes + mixer ----
        Spot(464f, 125f, 46f, 26f, !s.trackMute[3]) { vm.toggleTrackMute(3) }   // Chord
        Spot(518f, 125f, 46f, 26f, !s.trackMute[2]) { vm.toggleTrackMute(2) }   // Bass
        Spot(574f, 125f, 46f, 26f, !s.trackMute[0]) { vm.toggleTrackMute(0) }   // Drum
        Spot(629f, 125f, 46f, 26f, !s.trackMute[5]) { vm.toggleTrackMute(5) }   // Pad
        Spot(685f, 125f, 46f, 26f, s.screen == Screen.MIXER) { vm.openScreen(Screen.MIXER) }

        // ---- TEMPO / OCTAVE / TRAN / - / + ----
        Spot(464f, 175f, 46f, 26f) { vm.tapTempo() }                                         // Tempo (tap)
        Spot(518f, 175f, 46f, 26f, s.parts[sel].octave != 0) {                              // Octave of the selected part
            vm.setPartOctave(sel, if (s.parts[sel].octave >= 2) -2 else s.parts[sel].octave + 1)
        }
        Spot(574f, 175f, 46f, 26f, s.transpose != 0) {                                      // Transpose +1 ... +6, then back to 0
            vm.transpose(if (s.transpose >= 6) -s.transpose else 1)
        }
        Spot(629f, 175f, 46f, 26f) { vm.nudgeTempo(-1) }
        Spot(685f, 175f, 46f, 26f) { vm.nudgeTempo(1) }
        Spot(630f, 227f, 46f, 26f, s.autoFill) { vm.toggleAutoFill() }                      // Auto Fill
        Spot(685f, 227f, 46f, 26f) { vm.resetTempo() }                                      // Reset Tempo

        // ---- Knobs ----
        KnobSpot(383f, 172f, 80f, s.masterVol) { vm.setMaster(it) }
        KnobSpot(384f, 269f, 46f, s.styleVol) { vm.setStyleVol(it) }
        Spot(483f, 269f, 46f, 46f) { vm.setChordKeys((s.chordKeys + 1) % 4) }   // Chord Drum knob: Auto / 1 / 2 / 3 keys
        Spot(575f, 275f, 46f, 26f, s.fadeActive, Pal.gold) { vm.toggleFade() }
        Spot(630f, 275f, 46f, 26f, s.syncStart) { vm.toggleSyncStart() }        // Syn Start
        Spot(685f, 275f, 46f, 26f, s.syncStop) { vm.toggleSyncStop() }          // Syn Stop

        // ---- Top right ----
        Spot(1106f, 78f, 46f, 26f, s.screen == Screen.SETTINGS) { vm.openScreen(Screen.SETTINGS) }   // Menu
        Spot(1161f, 78f, 46f, 26f) { vm.openScreen(null) }                                           // Exit
        Spot(1235f, 78f, 46f, 26f, s.memoryArmed, Pal.gold) { vm.toggleMemoryArm() }                 // Record: arm, then press a Registration button to store
        Spot(1289f, 78f, 46f, 26f) { vm.openScreen(Screen.SETTINGS) }                                // Setting
        Spot(1343f, 78f, 46f, 26f) { vm.openUserPage() }                                             // My Set
        Spot(1397f, 78f, 46f, 26f) {                                                                 // FX/Set: reverb 0 / low / mid / high
            val lv = listOf(0f, 0.18f, 0.35f, 0.55f)
            val i = lv.indexOfFirst { abs(it - s.reverb) < 0.02f }
            vm.setReverb(lv[(i + 1).mod(lv.size)])
        }

        Spot(1236f, 124f, 46f, 26f) { vm.setTone((s.tone + 1) % 3) }                                 // Mode: master tone Flat / Clear / Warm
        Spot(1289f, 124f, 46f, 26f, s.screen == Screen.MIXER) { vm.openScreen(Screen.MIXER) }        // Set
        Spot(1343f, 124f, 46f, 26f, s.screen == Screen.REGIST) { vm.openScreen(Screen.REGIST) }      // MIDI
        Spot(1397f, 124f, 46f, 26f, s.screen == Screen.PADS) { vm.openScreen(Screen.PADS) }          // Metro
        Spot(1343f, 168f, 46f, 26f, s.sustain) { vm.setSustain(!s.sustain) }                         // Pedal = sustain
        Spot(1397f, 168f, 46f, 26f, s.splitSetMode, Pal.orange) { vm.toggleSplitSet() }              // Split: press, then touch a key to set the split point

        // Voice parts on / off: Right 1 / Right 2 / Right 3 / Left
        val partX = listOf(1236f, 1290f, 1343f, 1397f)
        for (i in 0..3) Spot(partX[i], 212f, 46f, 26f, s.parts[i].enabled) { vm.togglePart(i); vm.selectPart(i) }

        // ---- Big dial = tempo, < > = tempo -/+, Q.T. = accompaniment on/off, STKS = next skin ----
        DialSpot(1131f, 151f, 90f) { vm.nudgeTempo(it) }
        Spot(1099f, 225f, 30f, 26f) { vm.nudgeTempo(-1) }
        Spot(1158f, 225f, 30f, 26f) { vm.nudgeTempo(1) }
        Spot(1102f, 274f, 44f, 26f, s.acmp) { vm.toggleAcmp() }
        Spot(1158f, 274f, 34f, 34f) { vm.setSkin((s.skin + 1) % Skins.ALL.size) }

        // ---- Keyboard Set 1-4 = One Touch Settings, 5 = open Voice page ----
        val kx = listOf(779f, 836f, 894f, 951f)
        for (i in 0..3) Spot(kx[i], 275f, 44f, 26f, s.activeOts == i, Pal.gold) { vm.applyOts(i) }
        Spot(1008f, 275f, 44f, 26f, s.screen == Screen.VOICE) { vm.openScreen(Screen.VOICE) }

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

        if (panelMap.isCalibrating) {
            PanelCalibrationArea(panelMap.area("lcd_screen"), panelMap)
            PanelCalibrationToolbar(
                panelMap,
                Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

@Composable
private fun BoxWithConstraintsScope.SecSpot(vm: ArrangerViewModel, s: UiState, sec: Sec, cx: Float, cy: Float, w: Float) {
    val playing = s.running && s.playingSection == sec.ordinal
    val target = sec.isMain && s.targetMain == sec.ordinal
    val armed = s.armedIntro == sec.ordinal
    Spot(cx, cy, w, 56f, playing || target || armed, if (playing) Pal.orange else Color(0xFF3DA0FF)) { vm.pressSection(sec) }
}

/** A map-backed touch area on top of a button of the picture. */
@Composable
private fun BoxWithConstraintsScope.Spot(
    cx: Float, cy: Float, w: Float, h: Float,
    lit: Boolean = false,
    glow: Color = Color(0xFF3DA0FF),
    onTap: () -> Unit
) {
    val panelMap = LocalPanelMap.current
    val anchor = panelMap.areaAtAnchor(cx.toInt(), cy.toInt())
    val area = panelMap.areas[anchor.id] ?: anchor
    val cb by rememberUpdatedState(onTap)
    var down by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val vibrator = remember(context) { context.getSystemService(Vibrator::class.java) }
    val pulseAlpha = if (lit && !panelMap.isCalibrating) {
        rememberInfiniteTransition(label = "led-${area.id}")
            .animateFloat(
                initialValue = 0.18f,
                targetValue = 0.46f,
                animationSpec = infiniteRepeatable(tween(720), RepeatMode.Reverse),
                label = "led-alpha-${area.id}"
            ).value
    } else {
        0f
    }
    val shape = RoundedCornerShape(5.dp)
    val base = Modifier
        .offset(
            maxWidth * ((area.centerXPercent - area.widthPercent / 2f) / 100f),
            maxHeight * ((area.centerYPercent - area.heightPercent / 2f) / 100f)
        )
        .size(maxWidth * (area.widthPercent / 100f), maxHeight * (area.heightPercent / 100f))
    Box(
        base
            .graphicsLayer { translationY = if (down) 2.dp.toPx() else 0f }
            .shadow(if (down) 1.dp else if (lit) 2.dp else 0.dp, shape)
            .clip(shape)
            .then(
                if (lit || down) {
                    Modifier
                        .background(glow.copy(alpha = if (down) 0.55f else pulseAlpha))
                        .border(1.dp, glow.copy(alpha = if (down) 1f else 0.9f), shape)
                } else {
                    Modifier
                }
            )
            .then(if (panelMap.isCalibrating) Modifier else Modifier.pointerInput(area.id) {
                detectTapGestures(
                    onPress = {
                        down = true
                        if (vibrator?.hasVibrator() == true) {
                            vibrator.vibrate(VibrationEffect.createOneShot(8L, VibrationEffect.DEFAULT_AMPLITUDE))
                        }
                        try {
                            tryAwaitRelease()
                        } finally {
                            down = false
                        }
                    },
                    onTap = { cb() }
                )
            })
    )
    if (panelMap.isCalibrating) PanelCalibrationArea(area, panelMap)
}

/** Round knob area: drag up = more, drag down = less (0..1). */
@Composable
private fun BoxWithConstraintsScope.KnobSpot(cx: Float, cy: Float, size: Float, value: Float, onChange: (Float) -> Unit) {
    val panelMap = LocalPanelMap.current
    val anchor = panelMap.areaAtAnchor(cx.toInt(), cy.toInt())
    val area = panelMap.areas[anchor.id] ?: anchor
    val cur by rememberUpdatedState(value)
    val cb by rememberUpdatedState(onChange)
    Box(
        Modifier
            .offset(
                maxWidth * ((area.centerXPercent - area.widthPercent / 2f) / 100f),
                maxHeight * ((area.centerYPercent - area.heightPercent / 2f) / 100f)
            )
            .size(maxWidth * (area.widthPercent / 100f), maxHeight * (area.heightPercent / 100f))
            .pointerInput(area.id, panelMap.isCalibrating) {
                if (panelMap.isCalibrating) return@pointerInput
                detectDragGestures { change, drag ->
                    change.consume()
                    cb((cur - drag.y / 350f).coerceIn(0f, 1f))
                }
            }
    )
    if (panelMap.isCalibrating) PanelCalibrationArea(area, panelMap)
}

/** Big round dial: turn by dragging; every ~14 pixels changes the tempo by 1. */
@Composable
private fun BoxWithConstraintsScope.DialSpot(cx: Float, cy: Float, size: Float, onDelta: (Int) -> Unit) {
    val panelMap = LocalPanelMap.current
    val anchor = panelMap.areaAtAnchor(cx.toInt(), cy.toInt())
    val area = panelMap.areas[anchor.id] ?: anchor
    val cb by rememberUpdatedState(onDelta)
    Box(
        Modifier
            .offset(
                maxWidth * ((area.centerXPercent - area.widthPercent / 2f) / 100f),
                maxHeight * ((area.centerYPercent - area.heightPercent / 2f) / 100f)
            )
            .size(maxWidth * (area.widthPercent / 100f), maxHeight * (area.heightPercent / 100f))
            .pointerInput(area.id, panelMap.isCalibrating) {
                if (panelMap.isCalibrating) return@pointerInput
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
    if (panelMap.isCalibrating) PanelCalibrationArea(area, panelMap)
}

@Composable
private fun BoxWithConstraintsScope.PanelCalibrationArea(area: PanelHitArea, panelMap: PanelMapState) {
    val current = panelMap.areas[area.id] ?: area
    val panelWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
    val panelHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
    Box(
        Modifier
            .offset(
                maxWidth * ((current.centerXPercent - current.widthPercent / 2f) / 100f),
                maxHeight * ((current.centerYPercent - current.heightPercent / 2f) / 100f)
            )
            .size(maxWidth * (current.widthPercent / 100f), maxHeight * (current.heightPercent / 100f))
            .background(Color(0x2239B7FF), RoundedCornerShape(3.dp))
            .border(1.dp, Color(0xFFFFC857), RoundedCornerShape(3.dp))
            .pointerInput(current.id) {
                var resize = false
                detectDragGestures(
                    onDragStart = { point ->
                        val handle = 18.dp.toPx()
                        resize = point.x >= size.width - handle && point.y >= size.height - handle
                    }
                ) { change, drag ->
                    change.consume()
                    panelMap.moveOrResize(
                        current.id,
                        drag.x / panelWidthPx * 100f,
                        drag.y / panelHeightPx * 100f,
                        resize
                    )
                }
            }
    ) {
        Text(
            "${current.number} ${current.id}",
            color = Color.White,
            fontSize = 5.sp,
            maxLines = 1
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .size(8.dp)
                .background(Color(0xFFFFC857), RoundedCornerShape(2.dp))
        )
    }
}

@Composable
private fun BoxWithConstraintsScope.PanelCalibrationToolbar(panelMap: PanelMapState, modifier: Modifier) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    Box(
        modifier
            .padding(6.dp)
            .background(Color(0xEE101620), RoundedCornerShape(6.dp))
            .border(1.dp, Color(0xFFFFC857), RoundedCornerShape(6.dp))
            .clickable {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("panel-map.json", panelMap.toJson()))
                copied = true
            }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            if (copied) "JSON COPIED - LONG-PRESS LOGO TO EXIT" else "CALIBRATION: DRAG BOX / CORNER - TAP TO EXPORT JSON",
            color = Color.White,
            fontSize = 8.sp
        )
    }
}
