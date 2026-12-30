package com.nahfeld.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.nahfeld.R

/** The launcher icons. Each one is an activity-alias in the manifest, and only one is enabled. */
enum class AppIcon(val alias: String, @DrawableRes val foreground: Int, @StringRes val label: Int) {
    FIELD_LINES("com.nahfeld.IconFieldLines", R.drawable.ic_launcher_field_lines, R.string.icon_field_lines),
    FOLDED_N("com.nahfeld.IconFoldedN", R.drawable.ic_launcher_folded_n, R.string.icon_folded_n),
    ANTENNA("com.nahfeld.IconAntenna", R.drawable.ic_launcher_antenna, R.string.icon_antenna),
    TWO_FIELDS("com.nahfeld.IconTwoFields", R.drawable.ic_launcher_two_fields, R.string.icon_two_fields);

    companion object {
        /** Enabled in the manifest, so it is active until the user picks another icon. */
        val DEFAULT = FIELD_LINES

        fun current(context: Context): AppIcon = entries.firstOrNull {
            context.packageManager.getComponentEnabledSetting(it.component(context)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: DEFAULT

        /** Enables the new entry before disabling the others, so the launcher always has one. */
        fun select(context: Context, icon: AppIcon) {
            setEnabled(context, icon, true)
            entries.filter { it != icon }.forEach { setEnabled(context, it, false) }
        }

        private fun setEnabled(context: Context, icon: AppIcon, enabled: Boolean) {
            context.packageManager.setComponentEnabledSetting(
                icon.component(context),
                if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }

        private fun AppIcon.component(context: Context) = ComponentName(context.packageName, alias)
    }
}
