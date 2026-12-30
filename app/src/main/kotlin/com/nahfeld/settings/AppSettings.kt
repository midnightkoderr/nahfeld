package com.nahfeld.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** Stored settings. Composables that read them recompose on a change. */
class AppSettings(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var dynamicColor by BooleanSetting(preferences, "dynamic_color", true)

    /** The system sound for each tag that Android discovers. */
    var platformSounds by BooleanSetting(preferences, "platform_sounds", false)

    /** After a tag was read or written. */
    var vibration by BooleanSetting(preferences, "vibration", true)

    /** The tone that tells whether a tag was written. */
    var writeSounds by BooleanSetting(preferences, "write_sounds", true)
}

private class BooleanSetting(
    private val preferences: SharedPreferences,
    private val key: String,
    default: Boolean,
) : ReadWriteProperty<Any?, Boolean> {
    private var current by mutableStateOf(preferences.getBoolean(key, default))

    override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean = current

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
        current = value
        preferences.edit { putBoolean(key, value) }
    }
}
