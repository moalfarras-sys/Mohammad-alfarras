package com.mo.moplayer.data.util

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/**
 * Xtream `get_short_epg` / `get_simple_data_table` send programme titles and descriptions
 * base64-encoded; a few panels send plain text. Showing the raw value printed strings such as
 * "RG9jdW1lbnRhcnk6IE9jZWFucw==" in Live TV's Now/Next.
 */
object XtreamEpgText {
    private val BASE64 = Regex("^[A-Za-z0-9+/]+={0,2}$")
    private const val ALLOWED_PUNCTUATION = ".,:;-'!?&()/\"«»،؛|#+"

    /** The decoded text when [value] is padded base64 of readable UTF-8, otherwise null. */
    fun decodeOrNull(value: String?): String? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty() || text.length % 4 != 0 || !BASE64.matches(text)) return null
        val bytes = base64Bytes(text) ?: return null
        val decoded = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: CharacterCodingException) {
            return null
        }
        return decoded.trim().takeIf { isReadable(it) }
    }

    /** Decodes base64 text and leaves plain text as it is; blank becomes null. */
    fun decode(value: String?): String? =
        decodeOrNull(value) ?: value?.trim()?.takeIf { it.isNotEmpty() }

    /** Panels encode all titles or none: treat a response as encoded when most titles decode. */
    fun looksEncoded(values: Collection<String?>): Boolean {
        val present = values.filter { !it.isNullOrBlank() }
        if (present.isEmpty()) return false
        return present.count { decodeOrNull(it) != null } * 2 > present.size
    }

    /**
     * Decoded copies of stored rows that older builds saved still encoded. Rows are judged per
     * channel with the same majority rule as a fresh response, so one plain title that happens
     * to look like base64 ("Kids") is never rewritten. Rows that need no change are dropped.
     */
    fun <T> repairStored(
        rows: List<T>,
        channelOf: (T) -> Any,
        titleOf: (T) -> String,
        descriptionOf: (T) -> String?,
        copy: (T, String, String?) -> T
    ): List<T> = rows.groupBy(channelOf).values.flatMap { group ->
        if (!looksEncoded(group.map(titleOf))) return@flatMap emptyList()
        group.mapNotNull { row ->
            val title = decodeOrNull(titleOf(row)) ?: return@mapNotNull null
            copy(row, title, decode(descriptionOf(row)))
        }
    }

    // java.util.Base64 needs API 26 (Classic supports 24) and android.util.Base64 is not
    // available in JVM tests, so standard base64 is decoded here.
    private fun base64Bytes(text: String): ByteArray? {
        val out = java.io.ByteArrayOutputStream(text.length * 3 / 4)
        var buffer = 0
        var bits = 0
        for (c in text) {
            if (c == '=') break
            val value = when (c) {
                in 'A'..'Z' -> c - 'A'
                in 'a'..'z' -> c - 'a' + 26
                in '0'..'9' -> c - '0' + 52
                '+' -> 62
                '/' -> 63
                else -> return null
            }
            buffer = ((buffer shl 6) or value) and 0xFFFFFF
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    private fun isReadable(text: String): Boolean {
        if (text.isEmpty()) return false
        var letters = 0
        var good = 0
        for (c in text) {
            if (Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t') return false
            if (c == '�') return false
            if (Character.isLetter(c)) letters++
            if (Character.isLetterOrDigit(c) || Character.isWhitespace(c) || c in ALLOWED_PUNCTUATION) good++
        }
        return letters > 0 && good >= text.length * 0.9 && letters >= text.length * 0.5
    }
}
