package com.example.formats

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream

/** What a file in a user folder is, judged by name and (for styles) content. */
enum class Kind(val label: String, val supported: Boolean) {
    YAMAHA_STY("STY", true),
    ORG_STYLE("STYLE", true),
    MIDI("MID", false),
    PAD("PAD", false),
    REGIST("RGT", false),
    SET("SET", false),
    INSTRUMENT("VOICE", false),
    FOLDER("DIR", true),
    OTHER("", false)
}

class LibEntry(val name: String, val docId: String, val isDir: Boolean, val kind: Kind)

object Library {
    fun kindOf(name: String): Kind {
        val n = name.lowercase()
        val ext = n.substringAfterLast('.', "")
        return when (ext) {
            "sty", "prs", "bcs" -> Kind.YAMAHA_STY
            "style", "template", "org", "music" -> Kind.ORG_STYLE
            "mid", "midi", "kar" -> Kind.MIDI
            "pad" -> Kind.PAD
            "rgt" -> Kind.REGIST
            "set" -> Kind.SET
            "instrument" -> Kind.INSTRUMENT
            else -> Kind.OTHER
        }
    }

    /** Lists a folder of a document tree. Folders first, then known file types, both sorted by name. Unknown files are hidden. */
    fun list(cr: ContentResolver, tree: Uri, parentDocId: String): List<LibEntry> {
        val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDocId)
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val out = ArrayList<LibEntry>()
        val c = cr.query(childUri, cols, null, null, null) ?: return out
        c.use {
            while (it.moveToNext()) {
                val id = it.getString(0) ?: continue
                val name = it.getString(1) ?: continue
                val mime = it.getString(2) ?: ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) out.add(LibEntry(name, id, true, Kind.FOLDER))
                else {
                    val k = kindOf(name)
                    if (k != Kind.OTHER) out.add(LibEntry(name, id, false, k))
                }
            }
        }
        out.sortWith(compareBy<LibEntry>({ !it.isDir }, { it.name.lowercase() }))
        return out
    }

    fun docUri(tree: Uri, docId: String): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, docId)

    fun displayName(cr: ContentResolver, uri: Uri): String {
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) return it.getString(0) ?: "file"
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    }

    /** Biggest file this phone can safely keep in memory (about 30% of the app heap, never above the 2 GB array limit). */
    fun memoryLimit(): Long = minOf(Int.MAX_VALUE.toLong() - 64L, (Runtime.getRuntime().maxMemory() * 3L) / 10L)

    /** A single chunk bigger than this (embedded audio, samples, ...) is streamed past without being loaded. */
    private const val SKIP_CHUNK_ABOVE = 24L * 1024L * 1024L

    private fun u32(b: ByteArray, i: Int): Long =
        ((b[i].toLong() and 0xFF) shl 24) or ((b[i + 1].toLong() and 0xFF) shl 16) or
            ((b[i + 2].toLong() and 0xFF) shl 8) or (b[i + 3].toLong() and 0xFF)

    /** Reads up to [len] bytes into [buf]; returns how many were read (less only at the end of the file). */
    private fun readUpTo(ins: java.io.InputStream, buf: ByteArray, len: Int): Int {
        var got = 0
        while (got < len) {
            val n = ins.read(buf, got, len - got)
            if (n < 0) break
            got += n
        }
        return got
    }

    /** Skips [count] bytes of any size (Long), even when the stream skips in small steps. */
    private fun skipFully(ins: java.io.InputStream, count: Long) {
        var left = count
        val tmp = ByteArray(64 * 1024)
        while (left > 0) {
            var n = ins.skip(left)
            if (n <= 0L) {
                n = ins.read(tmp, 0, minOf(left, tmp.size.toLong()).toInt()).toLong()
                if (n < 0L) break
            }
            left -= n
        }
    }

    private fun tooBig(): FormatException =
        FormatException("Too big for this phone's memory (limit " + (memoryLimit() / (1024 * 1024)) + " MB)")

    /** Copies [count] bytes (Long) from the stream into [out]; stops early at the end of the file. */
    private fun copyBytes(ins: java.io.InputStream, out: ByteArrayOutputStream, count: Long, limit: Long) {
        val buf = ByteArray(256 * 1024)
        var left = count
        while (left > 0) {
            val n = ins.read(buf, 0, minOf(left, buf.size.toLong()).toInt())
            if (n < 0) break
            if (out.size().toLong() + n > limit) throw tooBig()
            out.write(buf, 0, n)
            left -= n
        }
    }

    /**
     * Reads a file into memory, with no fixed size limit. A Yamaha style / MIDI file (chunk list) is streamed chunk by chunk
     * and giant chunks are skipped, so a package of 2 GB or more can be imported with a small amount of memory. Other files
     * are read whole as long as they fit in memory; otherwise a clear message is shown.
     */
    fun readBytes(cr: ContentResolver, uri: Uri): ByteArray {
        val input = cr.openInputStream(uri) ?: throw FormatException("Cannot open the file")
        val limit = memoryLimit()
        return input.buffered(1024 * 1024).use { ins ->
            val bos = ByteArrayOutputStream()
            val head = ByteArray(8)
            val got = readUpTo(ins, head, 8)
            // Music Studio files can be huge (embedded samples). Stream them to a temp file, then keep only what the app plays.
            if (got == 8 && String(head, 0, 8, Charsets.US_ASCII) == "Music St") {
                val tmp = java.io.File.createTempFile("msr", ".tmp")
                try {
                    tmp.outputStream().buffered(1024 * 1024).use { os ->
                        os.write(head, 0, got)
                        ins.copyTo(os, 256 * 1024)
                    }
                    val isRhythm = tmp.inputStream().use { i ->
                        val b = ByteArray(19)
                        i.read(b) == 19 && String(b, Charsets.US_ASCII) == "Music Studio Rhythm"
                    }
                    if (isRhythm) return@use MusicStudioStyle.slimFile(tmp, limit)
                    if (tmp.length() > limit) throw tooBig()
                    return@use tmp.readBytes()
                } finally {
                    tmp.delete()
                }
            }
            val isMidi = got == 8 && head[0] == 'M'.code.toByte() && head[1] == 'T'.code.toByte() &&
                head[2] == 'h'.code.toByte() && head[3] == 'd'.code.toByte()
            bos.write(head, 0, got)
            if (isMidi) {
                copyBytes(ins, bos, u32(head, 4), limit)               // MThd body
                while (true) {
                    val ch = ByteArray(8)
                    val g = readUpTo(ins, ch, 8)
                    if (g < 8) { bos.write(ch, 0, g); break }
                    val len = u32(ch, 4)
                    if (len > SKIP_CHUNK_ABOVE) { skipFully(ins, len); continue }   // huge chunk: not needed, never loaded
                    if (bos.size().toLong() + 8 + len > limit) throw tooBig()
                    bos.write(ch, 0, 8)
                    copyBytes(ins, bos, len, limit)
                }
            } else {
                copyBytes(ins, bos, Long.MAX_VALUE, limit)
            }
            bos.toByteArray()
        }
    }
}
