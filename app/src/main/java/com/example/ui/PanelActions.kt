package com.example.ui

import com.example.audio.Sec
import com.example.audio.Styles
import com.example.viewmodel.ArrangerViewModel
import com.example.viewmodel.Screen
import com.example.viewmodel.UiState

/**
 * The ONE place that connects panel buttons (action names in panel_hotspots.json) to the app.
 * panelLook = which light a button shows for a given state. panelPress = what a touch does.
 */

private fun secOf(action: String): Sec? = when (action) {
    "section.intro1" -> Sec.INTRO_1
    "section.intro2" -> Sec.INTRO_2
    "section.intro3" -> Sec.INTRO_3
    "section.mainA" -> Sec.MAIN_A
    "section.mainB" -> Sec.MAIN_B
    "section.mainC" -> Sec.MAIN_C
    "section.mainD" -> Sec.MAIN_D
    "section.fill1" -> Sec.FILL_A
    "section.fill2" -> Sec.FILL_B
    "section.fill3" -> Sec.FILL_C
    "section.fill4" -> Sec.FILL_D
    "section.end1" -> Sec.END_1
    "section.end2" -> Sec.END_2
    "section.end3" -> Sec.END_3
    "section.break" -> Sec.BREAK
    else -> null
}

private fun tracksOf(action: String): IntArray? = when (action) {
    "track.chord" -> intArrayOf(3, 4)
    "track.bass" -> intArrayOf(2)
    "track.drums" -> intArrayOf(0, 1)
    "track.pad" -> intArrayOf(5)
    else -> null
}

private fun partOf(action: String): Int = when (action) {
    "voice.upper.toggle" -> 0
    "voice.mix1.toggle" -> 1
    "voice.mix2.toggle" -> 2
    "voice.split.toggle" -> 3
    else -> -1
}

private fun screenOf(action: String): Screen? = when (action) {
    "screen.style" -> Screen.STYLE
    "screen.voice" -> Screen.VOICE
    "screen.settings" -> Screen.SETTINGS
    "screen.slider" -> Screen.MIXER
    "screen.registration" -> Screen.REGIST
    "screen.multipad" -> Screen.PADS
    "screen.user" -> Screen.USER
    else -> null
}

private fun idx(action: String): Int = action.substringAfterLast('.').toIntOrNull() ?: 0

private val ON = LedLook(LedMode.ON)
private val OFF = LedLook(LedMode.OFF)

/** State -> light. Nothing is on unless the state says so. */
fun panelLook(h: Hotspot, s: UiState): LedLook {
    val a = h.action
    val sec = secOf(a)
    if (sec != null) {
        val playing = s.running && s.playingSection == sec.ordinal
        val target = sec.isMain && s.targetMain == sec.ordinal
        val armed = s.armedIntro == sec.ordinal
        return when {
            armed -> LedLook(LedMode.BLINK, LedBlue)
            playing -> LedLook(LedMode.ON, LedOrange)
            target -> LedLook(LedMode.ON, LedBlue)
            else -> OFF
        }
    }
    val tr = tracksOf(a)
    if (tr != null) return if (tr.any { !s.trackMute[it] }) ON else OFF
    val part = partOf(a)
    if (part >= 0) return if (s.parts[part].enabled) ON else OFF
    val scr = screenOf(a)
    if (scr != null) return if (s.screen == scr) ON else OFF
    return when {
        a == "start.toggle" -> when {
            s.running -> LedLook(LedMode.ON, LedGreen, 0.65f)
            s.syncStart -> LedLook(LedMode.SLOW_BLINK, LedGreen)
            else -> OFF
        }
        a.startsWith("registration.recall.") -> {
            val i = idx(a)
            when {
                s.memoryArmed -> LedLook(LedMode.PULSE, LedOrange)
                s.activeReg == i -> LedLook(LedMode.ON, LedOrange)
                s.regs.getOrNull(i)?.isNotEmpty() == true -> LedLook(LedMode.ON, LedBlue)
                else -> OFF
            }
        }
        a == "registration.arm" -> if (s.memoryArmed) LedLook(LedMode.PULSE) else OFF
        a == "autofill.toggle" -> if (s.autoFill) ON else OFF
        a == "fade.toggle" -> if (s.fadeActive) LedLook(LedMode.PULSE) else OFF
        a == "syncstart.toggle" -> if (s.syncStart) ON else OFF
        a == "syncstop.toggle" -> if (s.syncStop) ON else OFF
        a == "mastertone.cycle" -> if (s.tone != 0) ON else OFF
        a == "reverb.cycle" -> if (s.reverb > 0.02f) ON else OFF
        a == "sustain.toggle" -> if (s.sustain) ON else OFF
        a == "split.learn" -> if (s.splitLearning) LedLook(LedMode.BLINK) else OFF
        a == "accompaniment.toggle" -> if (s.acmp) ON else OFF
        a == "part.octave.cycle" -> if ((s.parts.getOrNull(s.selectedPart)?.octave ?: 0) != 0) ON else OFF
        a == "transpose.cycle" -> if (s.transpose != 0) ON else OFF
        a.startsWith("ots.apply.") -> if (s.activeOts == idx(a)) ON else OFF
        else -> OFF   // pads, tempo taps and the rest: only the short press flash
    }
}

/** What a touch does. Called on finger DOWN (fast, like keys), except where noted in ImageConsole. */
fun panelPress(h: Hotspot, vm: ArrangerViewModel, s: UiState) {
    val a = h.action
    val sec = secOf(a)
    if (sec != null) { vm.pressSection(sec); return }
    val tr = tracksOf(a)
    if (tr != null) {
        val anyOn = tr.any { !s.trackMute[it] }
        for (i in tr) if (s.trackMute[i] != anyOn) vm.toggleTrackMute(i)
        return
    }
    val part = partOf(a)
    if (part >= 0) { vm.togglePart(part); return }
    val scr = screenOf(a)
    if (scr != null) {
        if (scr == Screen.USER) vm.openUserPage() else vm.openScreen(scr)
        return
    }
    when {
        a == "screen.close" -> vm.openScreen(null)
        a == "start.toggle" -> vm.startStop()
        a == "style.prev" -> { val n = Styles.all.size; if (n > 0) vm.selectStyle((s.styleIdx - 1 + n) % n) }
        a == "style.next" -> { val n = Styles.all.size; if (n > 0) vm.selectStyle((s.styleIdx + 1) % n) }
        a == "tempo.tap" -> vm.tapTempo()
        a == "tempo.minus" -> vm.nudgeTempo(-1)
        a == "tempo.plus" -> vm.nudgeTempo(1)
        a == "tempo.reset" -> vm.resetTempo()
        a == "part.octave.cycle" -> {
            val o = s.parts[s.selectedPart].octave
            vm.setPartOctave(s.selectedPart, if (o >= 2) -2 else o + 1)
        }
        a == "transpose.cycle" -> if (s.transpose >= 6) vm.transpose(-s.transpose) else vm.transpose(1)
        a == "autofill.toggle" -> vm.toggleAutoFill()
        a == "fade.toggle" -> vm.toggleFade()
        a == "syncstart.toggle" -> vm.toggleSyncStart()
        a == "syncstop.toggle" -> vm.toggleSyncStop()
        a == "accompaniment.toggle" -> vm.toggleAcmp()
        a == "sustain.toggle" -> vm.setSustain(!s.sustain)
        a == "split.learn" -> vm.toggleSplitLearn()
        a == "mastertone.cycle" -> vm.setTone((s.tone + 1) % 3)
        a == "reverb.cycle" -> {
            val lv = floatArrayOf(0f, 0.18f, 0.4f, 0.7f)
            vm.setReverb(lv.firstOrNull { it > s.reverb + 0.01f } ?: lv[0])
        }
        a == "userchord.cycle" -> vm.setChordKeys((s.chordKeys + 1) % 4)
        a == "registration.arm" -> vm.toggleMemoryArm()
        a.startsWith("registration.recall.") -> vm.recallReg(idx(a))
        a.startsWith("ots.apply.") -> vm.applyOts(idx(a))
        a.startsWith("pad.hit.") -> vm.padHit(intArrayOf(82, 36, 38, 54)[idx(a).coerceIn(0, 3)])
        else -> { }
    }
}
