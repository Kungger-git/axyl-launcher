package dev.axyl.launcher.apps

/**
 * Stable encoding for app keys across users/profiles. The owner profile (serial 0) keeps the
 * exact historical `package/className` format so existing favorites, hidden lists, renames and
 * icon-pack overrides remain valid. Secondary profiles append a stable user-serial suffix.
 */
object AppKeys {
    private const val USER_MARKER = "#u="

    fun encode(packageName: String, className: String, userSerial: Long): String =
        if (userSerial == 0L) "$packageName/$className"
        else "$packageName/$className$USER_MARKER$userSerial"

    fun decode(key: String): DecodedAppKey? {
        if (key.isEmpty()) return null
        var base = key
        var userSerial = 0L
        val marker = key.lastIndexOf(USER_MARKER)
        if (marker > 0) {
            val serial = key.substring(marker + USER_MARKER.length).toLongOrNull() ?: return null
            if (serial <= 0L) return null
            base = key.substring(0, marker)
            userSerial = serial
        }
        val slash = base.indexOf('/')
        if (slash <= 0 || slash == base.lastIndex) return null
        val pkg = base.substring(0, slash)
        val cls = base.substring(slash + 1)
        if (pkg.isEmpty() || cls.isEmpty()) return null
        return DecodedAppKey(pkg, cls, userSerial)
    }

    fun userSerial(key: String): Long = decode(key)?.userSerial ?: 0L
}

data class DecodedAppKey(
    val packageName: String,
    val className: String,
    val userSerial: Long,
)
