package com.mo.moplayer.data.util

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.util.Base64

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
        val bytes = runCatching { Base64.getDecoder().decode(text) }.getOrNull() ?: return null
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
