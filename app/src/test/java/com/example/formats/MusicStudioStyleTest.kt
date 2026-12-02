package com.example.formats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream

class MusicStudioStyleTest {
    private fun load(): ByteArray =
        javaClass.getResourceAsStream("/styles/tegri_notes_only.Style")!!.readBytes()

    private fun style149Fixture(): ByteArray {
        fun putU32(out: ByteArrayOutputStream, value: Int) {
            repeat(4) { out.write(value ushr (it * 8) and 255) }
        }
        val out = ByteArrayOutputStream()
        out.write("Music Studio Rhythm\r1.4.9".toByteArray(Charsets.US_ASCII))
        repeat(0x20 - out.size()) { out.write(0) }
        putU32(out, 2)

        val records = ByteArray(2 * 0x94)
        fun record(index: Int, id: Int, name: String) {
            val offset = index * 0x94
            repeat(4) { records[offset + it] = (id ushr (it * 8)).toByte() }
            val text = name.toByteArray(Charsets.US_ASCII)
            text.copyInto(records, offset + 9)
            records[offset + 0x30] = 0xD0.toByte()
            records[offset + 0x31] = 0x07
            records[offset + 0x3e] = 110
        }
        record(0, 1, "Variation 1")
        record(1, 2, "Intro 1")
        out.write(records)
        putU32(out, 0)

        val trackName = "Bass\r1.4.9".toByteArray(Charsets.US_ASCII)
        putU32(out, trackName.size)
        out.write(trackName)
        putU32(out, 1)
        repeat(0x20f) { out.write(0) }
        putU32(out, 1)
        listOf(2, 1, 36, 100, 0, 500).forEach { putU32(out, it) }
        return out.toByteArray()
    }

    @Test fun recognisesTheFormat() {
        assertTrue(MusicStudioStyle.isStyle(load()))
        assertFalse(MusicStudioStyle.isStyle(ByteArray(200)))
        assertFalse(MusicStudioStyle.isStyle("MThd".toByteArray()))
    }

    @Test fun readsSectionsTempoAndNotes() {
        val d = MusicStudioStyle.parse(load())
        assertEquals("TEGRI.S916", d.title)
        assertEquals(144, d.tempoBpm)
        val names = d.sections.map { it.name }
        assertTrue(names.containsAll(listOf("Main A", "Main B", "Fill In CC")))
        val a = d.sections.first { it.name == "Main A" }
        assertEquals(52, a.notes.size)
        assertEquals(2000L, a.endTick - a.startTick)
        assertTrue(a.notes.all { it.tick in 0..2000 && it.note in 0..127 && it.vel in 1..127 })
    }

    @Test fun readsVersion149RecordsAndKeepsFirstSection() {
        val d = MusicStudioStyle.parse(style149Fixture())
        assertEquals(110, d.tempoBpm)
        assertEquals(1, d.sections.size)
        assertEquals("Main A", d.sections.single().name)
        assertEquals(1, d.sections.single().notes.size)
        assertEquals(36, d.sections.single().notes.single().note)
    }

    @Test fun convertsToAPlayableStyle() {
        val st = MusicStudioStyle.fromBytes(load(), "TEGRI.S916.Style")
        assertEquals(144, st.tempo)
        val mainA = com.example.audio.Sec.MAIN_A.ordinal
        assertEquals(1, st.sectionBars(mainA, 1))
        assertTrue(st.bar(mainA, 0).any { it.isNotEmpty() })
    }

    @Test fun loaderContractRecognisesParsesAndPreviews() {
        val bytes = load()
        val loader = StyleLoaderRegistry.find("TEGRI.S916.Style", bytes)
        assertTrue(loader === MusicStudioRhythmLoader)
        val parsed = loader!!.parse("TEGRI.S916.Style", bytes)
        assertTrue(loader.preview(parsed).contains("144 BPM"))
    }

    @Test fun rejectsGarbageWithAClearMessage() {
        try { MusicStudioStyle.parse(ByteArray(300)); fail() } catch (e: FormatException) { assertTrue(e.message!!.isNotEmpty()) }
    }

    @Test fun truncatedFileDoesNotCrash() {
        val b = load()
        try { MusicStudioStyle.parse(b.copyOf(b.size / 2)) } catch (e: FormatException) { /* fine */ }
    }
}
