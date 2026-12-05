package io.github.aimindseye.tenseven.features.calendar

import android.Manifest
import android.app.AppOpsManager
import android.content.pm.CrossProfileApps
import android.net.Uri
import android.os.UserHandle
import android.widget.LinearLayout
import android.widget.TextView
import io.github.aimindseye.tenseven.design.agenda.AgendaWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import io.github.aimindseye.tenseven.features.AndroidViewFixtures as Views

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CalendarWorkAgendaBehaviorTest {
    private val actions = CalendarContentActions({}, {}, {}, {}, {}, {})

    @Test
    fun noWorkCopyShowsNoWorkCalendarRow() {
        Robolectric.buildActivity(TenSevenCalendarActivity::class.java).create().use { controller ->
            val root = LinearLayout(controller.get())
            CalendarOptionsContent(controller.get(), actions).renderSettings(root)
            assertTrue(workRows(root).isEmpty())
        }
    }

    @Test
    fun workCopyOffersConnectThenShowsConnected() {
        Robolectric.buildActivity(TenSevenCalendarActivity::class.java).create().use { controller ->
            val activity = controller.get()
            val crossProfile = shadowOf(activity.getSystemService(CrossProfileApps::class.java))
            crossProfile.addTargetUserProfile(UserHandle.getUserHandleForUid(WORK_UID))
            crossProfile.setHasRequestedInteractAcrossProfiles(true)
            // Robolectric grants manifest permissions; on a phone this one is an app-op the owner allows.
            val info = shadowOf(activity.packageManager).getInternalMutablePackageInfo(activity.packageName)
            val index = info.requestedPermissions!!.indexOf(Manifest.permission.INTERACT_ACROSS_PROFILES)
            info.requestedPermissions!![index] = "not.granted"
            crossProfile.setInteractAcrossProfilesAppOp(AppOpsManager.MODE_ERRORED)
            val root = LinearLayout(activity)
            CalendarOptionsContent(activity, actions).renderSettings(root)
            val row = workRows(root).single()
            assertTrue(row.text.endsWith("Connect   ›"))
            row.performClick()
            assertTrue(shadowOf(activity).nextStartedActivity != null)

            crossProfile.setInteractAcrossProfilesAppOp(AppOpsManager.MODE_ALLOWED)
            val connected = LinearLayout(activity)
            CalendarOptionsContent(activity, actions).renderSettings(connected)
            assertTrue(workRows(connected).single().text.endsWith("Connected"))
        }
    }

    @Test
    fun providerServesOnlyItsPathAndSensibleWindows() {
        val provider = Robolectric.setupContentProvider(CalendarAgendaProvider::class.java, AUTHORITY)
        val events = Uri.parse("content://$AUTHORITY/events?from=0&to=$HOUR")
        provider.query(events, null, null, null, null).use { cursor ->
            assertEquals(listOf("title", "begin", "end", "all_day", "space"), cursor!!.columnNames.toList())
            assertEquals(0, cursor.count)
        }
        assertNull(provider.query(Uri.parse("content://$AUTHORITY/events?from=$HOUR&to=0"), null, null, null, null))
        assertNull(provider.query(Uri.parse("content://$AUTHORITY/other?from=0&to=$HOUR"), null, null, null, null))
    }

    @Test
    fun workServiceAnswersFromThisCopysCalendars() {
        val service = Robolectric.buildService(CalendarWorkAgendaService::class.java).create().get()
        Views.permission(Manifest.permission.READ_CALENDAR, false)
        assertTrue(service.rows(AgendaWindow(0, HOUR)).isEmpty())
    }

    private fun workRows(root: LinearLayout): List<TextView> =
        Views.descendants(root).filterIsInstance<TextView>().filter { it.text.startsWith("Work calendar") }

    private companion object {
        const val WORK_UID = 1_010_000
        const val HOUR = 3_600_000L
        const val AUTHORITY = "io.github.aimindseye.tenseven.calendar.agenda"
    }
}
