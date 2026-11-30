package io.github.aimindseye.tenseven.platform

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import androidx.core.content.edit
import io.github.aimindseye.tenseven.model.WidgetBinding
import io.github.aimindseye.tenseven.model.WidgetSizing

/** Device-local host transactions and sizes; excluded from backup with all launcher data. */
internal class WidgetHostStore(
    context: Context,
) {
    private val preferences = context.getSharedPreferences("widget_host_state", Context.MODE_PRIVATE)
    private val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    fun pending(): WidgetBinding? =
        runCatching {
            val id = preferences.getInt("pending_id", -1)
            if (id <= 0) return null
            val savedBoot = preferences.getInt("pending_boot", -1)
            if (boot >= 0 && savedBoot != boot) {
                save(null)
                return null
            }
            WidgetBinding(
                id,
                preferences.getString("pending_provider", null) ?: return null,
                preferences.getLong("pending_profile", -1),
                preferences.getString("pending_target", null) ?: return null,
                WidgetBinding.Stage.valueOf(preferences.getString("pending_stage", null) ?: return null),
                preferences.getInt("pending_home_page", 0),
            )
        }.getOrNull()

    /** KTX edit returns Unit; the bind flow requires commit's Boolean to detect a failed journal write. */
    @SuppressLint("UseKtx")
    fun save(value: WidgetBinding?): Boolean {
        val editor = preferences.edit()
        if (value == null) {
            editor
                .remove("pending_id")
                .remove("pending_provider")
                .remove("pending_profile")
                .remove("pending_target")
                .remove("pending_stage")
                .remove("pending_home_page")
                .remove("pending_boot")
        } else {
            editor
                .putInt("pending_id", value.id)
                .putInt("pending_boot", boot)
                .putString("pending_provider", value.provider)
                .putLong("pending_profile", value.profileSerial)
                .putString("pending_target", value.target)
                .putString("pending_stage", value.stage.name)
                .putInt("pending_home_page", value.homePage)
        }
        return editor.commit()
    }

    fun height(
        id: Int,
        fallback: Int,
    ): Int = preferences.getInt("height_$id", fallback)

    fun resize(
        id: Int,
        suggested: Int,
        delta: Int,
        bounds: IntRange = WidgetSizing.MIN_DP..WidgetSizing.MAX_DP,
    ): Int {
        val height = WidgetSizing.resize(height(id, suggested), delta, bounds)
        preferences.edit { putInt("height_$id", height) }
        return height
    }

    fun page(id: Int): Int = preferences.getInt("home_page_$id", 0)

    fun savePage(
        id: Int,
        page: Int,
    ) {
        preferences.edit { putInt("home_page_$id", page) }
    }

    fun forget(id: Int) {
        preferences.edit {
            remove("height_$id")
            remove("home_page_$id")
        }
    }
}
