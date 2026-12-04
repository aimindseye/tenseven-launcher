package io.github.aimindseye.tenseven.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** An updated app must not keep its old cached launcher icon. */
class IconCacheGenerationsTest {
    @Test
    fun invalidatingAPackageChangesOnlyItsGeneration() {
        val updated = "io.example.updated"
        val untouched = "io.example.untouched"
        val before = IconCacheGenerations.of(USER, updated)
        val untouchedBefore = IconCacheGenerations.of(USER, untouched)

        IconCacheGenerations.invalidate(USER, updated)

        assertNotEquals(before, IconCacheGenerations.of(USER, updated))
        assertEquals(untouchedBefore, IconCacheGenerations.of(USER, untouched))
    }

    @Test
    fun invalidationIsScopedToTheUserProfile() {
        val packageName = "io.example.profiled"
        val otherUserBefore = IconCacheGenerations.of(OTHER_USER, packageName)

        IconCacheGenerations.invalidate(USER, packageName)

        assertEquals(otherUserBefore, IconCacheGenerations.of(OTHER_USER, packageName))
    }

    private companion object {
        const val USER = 0
        const val OTHER_USER = 10
    }
}
