package io.github.aimindseye.tenseven.conversations

import io.github.aimindseye.tenseven.model.AppProfiles

/** Which profile a notification came from, as far as Hub cares. */
internal enum class HubProfile {
    /** The launcher's own user. */
    Personal,

    /** A work (managed) profile, such as one made by TenSeven Spaces or an employer's MDM. */
    Work,

    /** Private Space, a clone profile or anything else: never shown in Hub. */
    Other,
}

/**
 * Whether a notification reaches Hub, by profile. Personal notifications follow the source filter as before. Work
 * notifications follow it too, and also the "Work profile" switch (on by default); they are labelled Work and kept
 * in their own conversations, so a work Gmail never merges with a personal one. Private Space and clone profiles stay
 * out: Private Space is hidden behind its own lock.
 */
internal object HubProfilePolicy {
    fun profileAllowed(
        profile: HubProfile,
        includeWork: Boolean,
    ): Boolean =
        when (profile) {
            HubProfile.Personal -> true
            HubProfile.Work -> includeWork
            HubProfile.Other -> false
        }

    fun eligible(
        profile: HubProfile,
        ownApp: Boolean,
        sourceEnabled: Boolean,
        includeWork: Boolean,
    ): Boolean = profileAllowed(profile, includeWork) && !ownApp && sourceEnabled

    /** A work conversation never shares an id with a personal one, even for the same contact in the same app. */
    fun conversationId(
        id: String,
        profile: HubProfile,
    ): String = if (profile == HubProfile.Work) "$WORK_PREFIX$id" else id

    /** The app name Hub shows: a work app is marked with the launcher's own Work badge text. */
    fun appName(
        label: String,
        profile: HubProfile,
    ): String = if (profile == HubProfile.Work) "$label · ${AppProfiles.badge(AppProfiles.WORK)}" else label

    private const val WORK_PREFIX = "work:"
}
