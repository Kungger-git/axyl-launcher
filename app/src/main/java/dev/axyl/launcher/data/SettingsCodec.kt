package dev.axyl.launcher.data

import java.util.Base64

/** Encoding helpers for the small structured values stored as DataStore strings. */
object SettingsCodec {
    private val encoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder: Base64.Decoder = Base64.getUrlDecoder()

    /** Rename labels are single-line; tabs/newlines collapse to spaces. */
    fun cleanLabel(raw: String): String = raw
        .replace('\n', ' ')
        .replace('\r', ' ')
        .replace('\t', ' ')
        .trim()

    fun encodeList(values: List<String>): String = values.joinToString("\n")

    fun decodeList(raw: String?): List<String> = raw.orEmpty()
        .split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

    fun encodeMap(values: Map<String, String>): String = values.entries
        .sortedBy { it.key }
        .joinToString("\n") { (key, value) -> encodePart(key) + "=" + encodePart(value) }

    fun decodeMap(raw: String?): Map<String, String> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (line in raw.split('\n')) {
            val separator = line.indexOf('=')
            if (separator <= 0) continue
            val key = decodePart(line.substring(0, separator)) ?: continue
            val value = decodePart(line.substring(separator + 1)) ?: continue
            if (key.isNotEmpty() && value.isNotEmpty()) result[key] = value
        }
        return result
    }

    fun encodeSet(values: Set<String>): String = values
        .filter { it.isNotEmpty() }
        .sorted()
        .joinToString("\n") { encodePart(it) }

    fun decodeSet(raw: String?): Set<String> {
        if (raw.isNullOrEmpty()) return emptySet()
        val result = LinkedHashSet<String>()
        for (line in raw.split('\n')) {
            if (line.isEmpty()) continue
            val decoded = decodePart(line) ?: continue
            if (decoded.isNotEmpty()) result += decoded
        }
        return result
    }

    private fun encodePart(raw: String): String =
        encoder.encodeToString(raw.toByteArray(Charsets.UTF_8))

    private fun decodePart(raw: String): String? = try {
        String(decoder.decode(raw), Charsets.UTF_8)
    } catch (_: IllegalArgumentException) {
        null
    }
}
