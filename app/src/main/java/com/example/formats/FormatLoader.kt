package com.example.formats

import com.example.audio.Style

/** A format-specific loader can identify its input, parse it, and describe the parsed result for preview. */
interface FormatLoader<T> {
    fun canLoad(name: String, bytes: ByteArray): Boolean
    fun parse(name: String, bytes: ByteArray): T
    fun preview(parsed: T): String
}

object MusicStudioRhythmLoader : FormatLoader<Style> {
    override fun canLoad(name: String, bytes: ByteArray): Boolean = MusicStudioStyle.isStyle(bytes)

    override fun parse(name: String, bytes: ByteArray): Style = MusicStudioStyle.fromBytes(bytes, name)

    override fun preview(parsed: Style): String =
        "${parsed.name} - ${parsed.tempo} BPM - ${parsed.timeSig}"
}

object YamahaSffStyleLoader : FormatLoader<Style> {
    override fun canLoad(name: String, bytes: ByteArray): Boolean = StyParser.isStyle(bytes)

    override fun parse(name: String, bytes: ByteArray): Style = StyleConverter.fromBytes(bytes, name)

    override fun preview(parsed: Style): String =
        "${parsed.name} - ${parsed.tempo} BPM - ${parsed.timeSig}"
}

object StyleLoaderRegistry {
    private val loaders: List<FormatLoader<Style>> =
        listOf(MusicStudioRhythmLoader, YamahaSffStyleLoader)

    fun find(name: String, bytes: ByteArray): FormatLoader<Style>? =
        loaders.firstOrNull { it.canLoad(name, bytes) }
}
