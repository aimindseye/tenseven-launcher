package io.github.aimindseye.tenseven.features.phone

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast
import io.github.aimindseye.tenseven.features.AndroidViewFixtures as Views

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhoneSpeedDialBehaviorTest {
    @Test
    fun aSlotTakesAContactCanBeChangedAndCleared() {
        PhoneFixtureRecords.contacts()
        Views.permission(Manifest.permission.READ_CONTACTS, true)
        Robolectric.buildActivity(TenSevenPhoneActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.screen = TenSevenPhoneActivity.Screen.SPEED_DIAL
            activity.draw()
            assertNull(PhoneSpeedDial.get(activity, 'A'))
            Views.described(activity.window.decorView, "Speed dial A").performClick()
            Views.text(ShadowDialog.getLatestDialog().window!!.decorView, "Alex Fixture").performClick()
            assertEquals("Alex Fixture", PhoneSpeedDial.get(activity, 'A')?.name)
            assertEquals(PhoneFixtureRecords.FIRST_NUMBER, PhoneSpeedDial.get(activity, 'A')?.number)
            assertNull(PhoneSpeedDial.get(activity, 'B'))

            Views.described(activity.window.decorView, "Speed dial A").performClick()
            Views.text(ShadowDialog.getLatestDialog().window!!.decorView, "Change").performClick()
            Views.text(ShadowDialog.getLatestDialog().window!!.decorView, "Blair Fixture").performClick()
            assertEquals(PhoneFixtureRecords.SECOND_NUMBER, PhoneSpeedDial.get(activity, 'A')?.number)

            Views.described(activity.window.decorView, "Speed dial A").performClick()
            Views.text(ShadowDialog.getLatestDialog().window!!.decorView, "Clear").performClick()
            assertNull(PhoneSpeedDial.get(activity, 'A'))
        }
    }

    @Test
    fun withoutContactsAnEmptySlotSaysSo() {
        Views.permission(Manifest.permission.READ_CONTACTS, false)
        Robolectric.buildActivity(TenSevenPhoneActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.screen = TenSevenPhoneActivity.Screen.SPEED_DIAL
            activity.draw()
            Views.described(activity.window.decorView, "Speed dial C").performClick()
            assertEquals("No contacts to choose from", ShadowToast.getTextOfLatestToast())
        }
    }

    @Test
    fun spaceAnswersStartsOnAndTheMenuTogglesIt() {
        Robolectric.buildActivity(TenSevenPhoneActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            assertTrue(PhoneSpeedDial.spaceAnswers(activity))
            Views.described(activity.window.decorView, "Phone options").performClick()
            Views.text(ShadowDialog.getLatestDialog().window!!.decorView, "Space answers calls: on").performClick()
            assertFalse(PhoneSpeedDial.spaceAnswers(activity))
            Views.described(activity.window.decorView, "Phone options").performClick()
            assertNotNull(Views.text(ShadowDialog.getLatestDialog().window!!.decorView, "Space answers calls: off"))
        }
    }

    @Test
    fun theMenuOpensSpeedDialAndBlockedNumbers() {
        Robolectric.buildActivity(TenSevenPhoneActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            Views.described(activity.window.decorView, "Phone options").performClick()
            Views.text(ShadowDialog.getLatestDialog().window!!.decorView, "Speed dial").performClick()
            assertEquals(TenSevenPhoneActivity.Screen.SPEED_DIAL, activity.screen)
            Views.described(activity.window.decorView, "Phone options").performClick()
            Views.text(ShadowDialog.getLatestDialog().window!!.decorView, "Blocked numbers").performClick()
            assertEquals(TenSevenPhoneActivity.Screen.BLOCKLIST, activity.screen)
        }
    }
}
