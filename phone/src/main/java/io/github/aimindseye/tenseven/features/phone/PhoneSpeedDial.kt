package io.github.aimindseye.tenseven.features.phone

import android.content.Context
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.content.edit
import io.github.aimindseye.tenseven.D5BbDialogs

private const val SPEED_DIAL_ROW_HEIGHT_DP = 52

/** Letter slots A to H that call a saved number, and the Space-answers-calls switch, kept on the device. */
internal object PhoneSpeedDial {
    private const val PREFS = "tenseven_phone_speed_dial"
    private const val SPACE_ANSWERS = "space_answers"

    val slots = listOf('A', 'B', 'C', 'D', 'E', 'F', 'G', 'H')

    data class Entry(
        val name: String,
        val number: String,
    )

    fun get(
        context: Context,
        slot: Char,
    ): Entry? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val number = prefs.getString("number_$slot", null)?.takeIf { it.isNotBlank() } ?: return null
        return Entry(prefs.getString("name_$slot", null).orEmpty().ifBlank { number }, number)
    }

    fun set(
        context: Context,
        slot: Char,
        entry: Entry?,
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            if (entry == null) {
                remove("number_$slot")
                remove("name_$slot")
            } else {
                putString("number_$slot", entry.number)
                putString("name_$slot", entry.name)
            }
        }
    }

    fun spaceAnswers(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SPACE_ANSWERS, true)

    fun setSpaceAnswers(
        context: Context,
        enabled: Boolean,
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(SPACE_ANSWERS, enabled) }
    }
}

/** The Speed dial screen: eight lettered slots, each Not set or a contact. */
internal class PhoneSpeedDialContent(
    private val activity: TenSevenPhoneActivity,
) {
    fun speedDial(frame: FrameLayout) {
        val scroll = ScrollView(activity)
        frame.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        val body =
            activity.views.column().apply {
                setPadding(
                    activity.views.px(PHONE_LIST_CONTENT_INSET_DP),
                    activity.views.px(PHONE_SECTION_INSET_DP),
                    activity.views.px(PHONE_LIST_CONTENT_INSET_DP),
                    activity.views.px(PHONE_CALLOUT_CONTENT_INSET_DP),
                )
            }
        scroll.addView(body)
        activity.views.notice(body, "Hold a letter key on the Phone screen to call its number.")
        PhoneSpeedDial.slots.forEach { slot ->
            val entry = PhoneSpeedDial.get(activity, slot)
            body.addView(
                activity.views.clickLabel(
                    "$slot  ·  ${entry?.name ?: "Not set"}",
                    "Speed dial $slot",
                ) { edit(slot, entry) },
                LinearLayout.LayoutParams(-1, activity.views.px(SPEED_DIAL_ROW_HEIGHT_DP)),
            )
            activity.views.rule(body)
        }
    }

    private fun edit(
        slot: Char,
        entry: PhoneSpeedDial.Entry?,
    ) {
        if (entry == null) {
            pick(slot)
            return
        }
        D5BbDialogs.choices(activity, "$slot  ·  ${entry.name}", listOf("Call", "Change", "Clear")) { index ->
            when (index) {
                0 -> activity.placeCall(entry.number)
                1 -> pick(slot)
                else -> {
                    PhoneSpeedDial.set(activity, slot, null)
                    activity.draw()
                }
            }
        }
    }

    private fun pick(slot: Char) {
        val people = activity.data.people().distinctBy { it.id }.sortedBy { it.name.lowercase() }
        if (people.isEmpty()) {
            activity.toast("No contacts to choose from")
            return
        }
        D5BbDialogs.choices(activity, "Speed dial $slot", people.map { it.name }) { index ->
            val person = people[index]
            PhoneSpeedDial.set(activity, slot, PhoneSpeedDial.Entry(person.name, person.number))
            activity.draw()
        }
    }
}
