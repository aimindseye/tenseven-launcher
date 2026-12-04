package io.github.aimindseye.tenseven.platform

import android.content.pm.LauncherApps
import android.os.Build
import android.os.UserHandle
import android.os.UserManager
import io.github.aimindseye.tenseven.model.AppProfiles

/** Android's app cloning profile (UserManager.USER_TYPE_PROFILE_CLONE, a system API string). */
private const val USER_TYPE_PROFILE_CLONE = "android.os.usertype.profile.CLONE"

/**
 * The [AppProfiles] label of [user], another profile of the launcher's user: work, private, dual or other. Android 15+
 * names the profile type; before that only a work profile can be told apart.
 */
internal fun profileLabel(
    launcherApps: LauncherApps,
    userManager: UserManager,
    user: UserHandle,
): String {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        val type = runCatching { launcherApps.getLauncherUserInfo(user)?.userType }.getOrNull()
        return when (type) {
            UserManager.USER_TYPE_PROFILE_MANAGED -> AppProfiles.WORK

            UserManager.USER_TYPE_PROFILE_PRIVATE -> AppProfiles.PRIVATE

            // Android's app cloning profile: Sable calls it Dual apps.
            USER_TYPE_PROFILE_CLONE -> AppProfiles.DUAL

            else -> AppProfiles.OTHER
        }
    }
    return if (runCatching { userManager.isManagedProfile(user) }.getOrDefault(false)) {
        AppProfiles.WORK
    } else {
        AppProfiles.OTHER
    }
}
