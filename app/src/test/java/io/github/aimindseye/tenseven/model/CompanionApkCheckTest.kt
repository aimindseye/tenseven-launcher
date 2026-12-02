package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionApkCheckTest {
    private val key = setOf("9b20")
    private val release = "io.github.aimindseye.tenseven"

    private fun apk(
        name: String = "io.github.aimindseye.tenseven.notes",
        code: Long = 10001,
        signers: Set<String> = key,
    ) = CompanionApk(name, "1.0.1", code, signers)

    private fun reason(verdict: ApkVerdict) = (verdict as ApkVerdict.Reject).reason

    @Test
    fun aCompanionSignedWithTheLaunchersKeyIsInstalled() {
        val verdict = CompanionApkCheck.verdict(apk(), release, key, installedVersionCode = 1)
        assertEquals(ApkVerdict.Install(OptionalApps.MORE[0], apk()), verdict)
        assertTrue(CompanionApkCheck.verdict(apk(), release, key, null) is ApkVerdict.Install)
    }

    @Test
    fun otherFilesAreRefusedWithTheReason() {
        assertEquals("This file is not an Android app.", reason(CompanionApkCheck.verdict(null, release, key, null)))
        assertTrue(reason(CompanionApkCheck.verdict(apk("com.example.game"), release, key, null)).contains("not a TenSeven app"))
        // A debug launcher installs only debug companions.
        assertTrue(CompanionApkCheck.verdict(apk(), "$release.debug.l0", key, null) is ApkVerdict.Reject)
        assertTrue(reason(CompanionApkCheck.verdict(apk(signers = setOf("aaaa")), release, key, null)).contains("not signed"))
        assertTrue(CompanionApkCheck.verdict(apk(), release, emptySet(), null) is ApkVerdict.Reject)
        assertTrue(reason(CompanionApkCheck.verdict(apk(code = 5), release, key, 10001)).contains("older"))
    }
}
