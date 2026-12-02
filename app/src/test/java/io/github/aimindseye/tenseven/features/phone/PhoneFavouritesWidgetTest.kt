package io.github.aimindseye.tenseven.features.phone

import android.Manifest
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import io.github.aimindseye.tenseven.phone.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhoneFavouritesWidgetTest {
    @Test
    fun initialsAndGridFollowTheWidgetsSize() {
        assertEquals("AR", PhoneFavouritesModel.initials("Alex  Rivera"))
        assertEquals("B", PhoneFavouritesModel.initials("bree"))
        assertEquals("#", PhoneFavouritesModel.initials(" "))
        assertEquals(4 to 1, PhoneFavouritesModel.grid(256, 120))
        assertEquals(6 to 2, PhoneFavouritesModel.grid(900, 190))
        val rows = listOf(Favourite(1, "Alex", "1"), Favourite(1, "Alex", "2"), Favourite(2, "Bree", "3"))
        assertEquals(listOf("1", "3"), PhoneFavouritesModel.distinct(rows).map { it.number })
    }

    @Test
    fun drawsStarredContactsAndTheMissedCount() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(Manifest.permission.READ_CONTACTS)
        val options =
            Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 256)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 190)
            }
        val people = (1L..6L).map { Favourite(it, "Person $it", "555-010$it") }
        val view = PhoneFavouritesWidget.views(context, options, people, missed = 2).apply(context, FrameLayout(context))
        val rows = view.findViewById<ViewGroup>(R.id.phone_rows)
        assertEquals(2, rows.childCount)
        assertEquals(4, (rows.getChildAt(1) as ViewGroup).childCount)
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.phone_missed).visibility)
        assertEquals("Missed: 2", view.findViewById<TextView>(R.id.phone_missed).text.toString())
        val none = PhoneFavouritesWidget.views(context, options, emptyList(), missed = 0).apply(context, FrameLayout(context))
        assertEquals(View.GONE, none.findViewById<View>(R.id.phone_missed).visibility)
        assertEquals(context.getString(R.string.phone_widget_empty), none.findViewById<TextView>(R.id.phone_empty).text.toString())
    }
}
