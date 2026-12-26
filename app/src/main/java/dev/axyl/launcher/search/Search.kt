package dev.axyl.launcher.search

import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/** Case/diacritic-insensitive text helpers shared by the search matcher and settings filter. */
object SearchText {
    private val MARKS = Regex("\\p{M}+")
    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(raw: String): String =
        Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(MARKS, "")
            .lowercase(Locale.ROOT)
            .trim()
            .replace(Regex("\\s+"), " ")

    fun words(normalized: String): List<String> =
        normalized.split(NON_WORD).filter { it.isNotEmpty() }

    fun initials(normalized: String): String =
        words(normalized).joinToString("") { it.first().toString() }
}

/** App search ranking: prefix > word-prefix > substring > initials > package. */
object SearchMatcher {
    const val RankPrefix = 0
    const val RankWordPrefix = 1
    const val RankSubstring = 2
    const val RankInitials = 3
    const val RankPackage = 4
    const val NoMatch = -1

    fun rank(label: String, packageName: String, query: String): Int {
        val q = SearchText.normalize(query)
        if (q.isEmpty()) return NoMatch
        val qCompact = q.replace(" ", "")
        val labelNorm = SearchText.normalize(label)
        val labelCompact = labelNorm.replace(" ", "")
        if (labelNorm.startsWith(q) || labelCompact.startsWith(qCompact)) return RankPrefix
        val words = SearchText.words(labelNorm)
        if (words.any { it.startsWith(qCompact) || it.startsWith(q) }) return RankWordPrefix
        if (labelNorm.contains(q) || labelCompact.contains(qCompact)) return RankSubstring
        val initials = words.joinToString("") { it.first().toString() }
        if (initials.isNotEmpty() && (initials.startsWith(qCompact) || initials.contains(qCompact))) return RankInitials
        val pkg = packageName.lowercase(Locale.ROOT)
        if (pkg.contains(q) || pkg.contains(qCompact)) return RankPackage
        return NoMatch
    }

    fun search(
        entries: List<AppEntry>,
        query: String,
        limit: Int = Tuning.SearchMaxAppResults,
    ): List<AppEntry> {
        if (query.isBlank() || limit <= 0) return emptyList()
        return entries.asSequence()
            .mapNotNull { entry ->
                val rank = rank(entry.label, entry.packageName, query)
                if (rank == NoMatch) null else RankedEntry(entry, rank)
            }
            .sortedWith(
                compareBy<RankedEntry> { it.rank }
                    .thenBy { it.entry.sortKey }
                    .thenBy { it.entry.label.lowercase(Locale.ROOT) }
                    .thenBy { it.entry.packageName }
                    .thenBy { it.entry.className }
                    .thenBy { it.entry.userSerial },
            )
            .map { it.entry }
            .take(limit)
            .toList()
    }

    private data class RankedEntry(val entry: AppEntry, val rank: Int)
}

/**
 * Hand-written recursive-descent calculator (no eval, no ScriptEngine). Supports + - * / % ( ) . ^,
 * unary minus and standard precedence with right-associative exponentiation.
 */
object Calculator {
    private val ALLOWED = Regex("[0-9+\\-*/%().^\\s]+")
    private val OPERATOR = Regex("[+\\-*/%^]")

    /** Returns a cleanly formatted result, or null for non-arithmetic/invalid/div-by-zero input. */
    fun evaluate(query: String): String? {
        val raw = query.trim()
        if (raw.isEmpty()) return null
        if (!ALLOWED.matches(raw)) return null
        if (raw.none { it in '0'..'9' }) return null
        if (!OPERATOR.containsMatchIn(withoutExponentSigns(raw))) return null
        val value = try {
            Parser(raw).parse()
        } catch (_: Exception) {
            return null
        }
        if (!value.isFinite()) return null
        return format(value)
    }

    /** Approximate check used only to detect a binary operator (a sign after ^ is still unary). */
    private fun withoutExponentSigns(raw: String): String =
        raw.replace(Regex("\\^\\s*[+\\-]"), "^")

    fun format(value: Double): String? {
        if (!value.isFinite()) return null
        val zeroed = if (value == -0.0) 0.0 else value
        val abs = abs(zeroed)
        if (abs != 0.0 && (abs >= 1e12 || abs < 1e-9)) return scientific(zeroed)
        val rounded = BigDecimal.valueOf(zeroed)
            .setScale(10, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        if (rounded.compareTo(BigDecimal.ZERO) == 0) return "0"
        return rounded.toPlainString()
    }

    private fun scientific(value: Double): String {
        val rounded = BigDecimal.valueOf(value)
            .round(MathContext(8, RoundingMode.HALF_UP))
            .stripTrailingZeros()
        val raw = rounded.toString()
        // BigDecimal may return plain or scientific; normalize to compact scientific notation.
        val unscaled = rounded.unscaledValue().toString().trimStart('-')
        val sign = if (rounded.signum() < 0) "-" else ""
        val exponent = unscaled.length - 1 - rounded.scale()
        val digits = unscaled.trimEnd('0').ifEmpty { "0" }
        val mantissa = if (digits.length == 1) digits else "${digits[0]}.${digits.substring(1)}"
        return if (exponent == 0) "$sign$mantissa" else "$sign${mantissa}E$exponent"
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun parse(): Double {
            val value = expression()
            skipSpaces()
            if (pos != input.length) throw IllegalArgumentException("trailing input")
            return value
        }

        private fun expression(): Double {
            var value = term()
            while (true) {
                skipSpaces()
                val op = peek() ?: return value
                if (op == '+') { pos++; value += term() }
                else if (op == '-') { pos++; value -= term() }
                else return value
            }
        }

        private fun term(): Double {
            var value = unary()
            while (true) {
                skipSpaces()
                val op = peek() ?: return value
                when (op) {
                    '*' -> { pos++; value *= unary() }
                    '/' -> {
                        pos++
                        val divisor = unary()
                        if (divisor == 0.0) throw ArithmeticException("division by zero")
                        value /= divisor
                    }
                    '%' -> {
                        pos++
                        val divisor = unary()
                        if (divisor == 0.0) throw ArithmeticException("modulo by zero")
                        value %= divisor
                    }
                    else -> return value
                }
                if (!value.isFinite()) throw ArithmeticException("non finite")
            }
        }

        private fun unary(): Double {
            skipSpaces()
            val ch = peek()
            if (ch == '+') { pos++; return unary() }
            if (ch == '-') { pos++; return -unary() }
            return power()
        }

        private fun power(): Double {
            val base = primary()
            skipSpaces()
            if (peek() == '^') {
                pos++
                val exponent = unary()
                val result = Math.pow(base, exponent)
                if (!result.isFinite()) throw ArithmeticException("non finite")
                return result
            }
            return base
        }

        private fun primary(): Double {
            skipSpaces()
            val ch = peek() ?: throw IllegalArgumentException("unexpected end")
            if (ch == '(') {
                pos++
                val value = expression()
                skipSpaces()
                if (peek() != ')') throw IllegalArgumentException("missing )")
                pos++
                return value
            }
            return number()
        }

        private fun number(): Double {
            skipSpaces()
            val start = pos
            var seenDigit = false
            var seenDot = false
            while (pos < input.length) {
                val ch = input[pos]
                if (ch in '0'..'9') {
                    seenDigit = true
                    pos++
                } else if (ch == '.' && !seenDot) {
                    seenDot = true
                    pos++
                } else break
            }
            if (!seenDigit) throw IllegalArgumentException("expected number")
            val text = input.substring(start, pos)
            if (text == ".") throw IllegalArgumentException("bad number")
            return text.toDouble()
        }

        private fun skipSpaces() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? = if (pos < input.length) input[pos] else null
    }
}

data class SettingsShortcut(
    val id: String,
    val label: String,
    val keywords: List<String>,
    val action: String,
)

/** Curated, permission-free Settings shortcuts launched with implicit ACTION_* intents. */
object SettingsShortcuts {
    val all: List<SettingsShortcut> = listOf(
        SettingsShortcut("wifi", "Wi-Fi", listOf("wifi", "wireless", "network", "internet"), "android.settings.WIFI_SETTINGS"),
        SettingsShortcut("bluetooth", "Bluetooth", listOf("bluetooth", "devices", "pair"), "android.settings.BLUETOOTH_SETTINGS"),
        SettingsShortcut("battery", "Battery", listOf("battery", "power", "saver"), "android.settings.BATTERY_SAVER_SETTINGS"),
        SettingsShortcut("display", "Display", listOf("display", "screen", "brightness", "dark mode"), "android.settings.DISPLAY_SETTINGS"),
        SettingsShortcut("sound", "Sound", listOf("sound", "volume", "ringtone", "vibration", "mute"), "android.settings.SOUND_SETTINGS"),
        SettingsShortcut("apps", "Apps", listOf("apps", "applications", "installed", "permissions"), "android.settings.APPLICATION_SETTINGS"),
        SettingsShortcut("location", "Location", listOf("location", "gps", "privacy"), "android.settings.LOCATION_SOURCE_SETTINGS"),
        SettingsShortcut("hotspot", "Hotspot", listOf("hotspot", "tethering", "wireless", "mobile data"), "android.settings.WIRELESS_SETTINGS"),
        SettingsShortcut("lock_screen", "Lock screen", listOf("lock screen", "lock", "security", "fingerprint", "face"), "android.settings.SECURITY_SETTINGS"),
        SettingsShortcut("accessibility", "Accessibility", listOf("accessibility", "hearing", "vision", "motor"), "android.settings.ACCESSIBILITY_SETTINGS"),
        SettingsShortcut("about_phone", "About phone", listOf("about", "phone", "device", "software", "system", "status"), "android.settings.DEVICE_INFO_SETTINGS"),
    )

    fun filter(query: String, shortcuts: List<SettingsShortcut> = all): List<SettingsShortcut> {
        val q = SearchText.normalize(query)
        if (q.isEmpty()) return emptyList()
        val qCompact = q.replace(" ", "")
        return shortcuts.asSequence()
            .mapNotNull { shortcut ->
                val label = SearchText.normalize(shortcut.label)
                val rank = when {
                    label.startsWith(q) || label.replace(" ", "").startsWith(qCompact) -> 0
                    SearchText.words(label).any { it.startsWith(qCompact) } -> 1
                    label.contains(q) || label.replace(" ", "").contains(qCompact) -> 2
                    shortcut.keywords.any { kw ->
                        val k = SearchText.normalize(kw)
                        k.startsWith(q) || k.contains(q) || k.replace(" ", "").startsWith(qCompact)
                    } -> 3
                    else -> -1
                }
                if (rank < 0) null else shortcut to rank
            }
            .sortedWith(compareBy<Pair<SettingsShortcut, Int>> { it.second }.thenBy { shortcuts.indexOf(it.first) })
            .map { it.first }
            .toList()
    }
}

data class SearchResults(
    val apps: List<AppEntry>,
    val calculator: String?,
    val settings: List<SettingsShortcut>,
    val webQuery: String?,
)

/** Pure result assembly in the required visual order: apps, calculator, settings, web fallback. */
object SearchEngine {
    fun build(query: String, visibleApps: List<AppEntry>): SearchResults {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SearchResults(emptyList(), null, emptyList(), null)
        return SearchResults(
            apps = SearchMatcher.search(visibleApps, trimmed, Tuning.SearchMaxAppResults),
            calculator = Calculator.evaluate(trimmed),
            settings = SettingsShortcuts.filter(trimmed),
            webQuery = trimmed,
        )
    }
}
