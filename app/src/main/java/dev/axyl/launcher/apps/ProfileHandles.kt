package dev.axyl.launcher.apps

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import dev.axyl.launcher.Tuning

/** User-handle resolution helpers for owner and secondary (work/Secure Folder) profiles. */
object ProfileHandles {
    fun resolve(context: Context, launcherApps: LauncherApps, userSerial: Long): UserHandle? {
        if (userSerial == 0L) return Process.myUserHandle()
        val userManager = context.getSystemService(UserManager::class.java)
        if (userManager != null) {
            try {
                userManager.getUserForSerialNumber(userSerial)?.let { return it }
            } catch (_: Exception) {
                // Fall through to the LauncherApps profile list.
            }
            try {
                return launcherApps.profiles.firstOrNull { user ->
                    try {
                        userManager.getSerialNumberForUser(user) == userSerial
                    } catch (_: Exception) {
                        false
                    }
                }
            } catch (_: Exception) {
                return null
            }
        }
        return null
    }

    fun serialOf(context: Context, user: UserHandle): Long? {
        if (user == Process.myUserHandle()) return 0L
        val userManager = context.getSystemService(UserManager::class.java) ?: return null
        return try {
            userManager.getSerialNumberForUser(user)
        } catch (_: Exception) {
            null
        }
    }

    fun labelFor(userSerial: Long): String? =
        if (userSerial == 0L) null else Tuning.ProfileDefaultLabel
}
