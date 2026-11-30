package io.github.aimindseye.tenseven.onboarding

internal enum class Setup2Stage(
    val title: String,
) {
    WELCOME("Set your Home app"),
    HOME("Your Home screen"),
    PERMISSIONS("Permissions"),
    REVIEW("Review setup"),
}

internal object Setup2Plan {
    val permissions = listOf(SetupStep.NOTIFICATIONS, SetupStep.CONTACTS, SetupStep.PHOTOS, SetupStep.USAGE)
}
