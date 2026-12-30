package com.nahfeld.automation

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings

/**
 * The activities to open for an action, in order.
 *
 * @param title the label of timers and alarms
 * @return null if an app is missing
 */
fun Action.intents(context: Context, title: String): List<Intent>? {
    val intents = when (this) {
        is Action.OpenApp -> listOf(context.launchIntent(packageName))
        is Action.OpenPair -> listOf(
            context.launchIntent(first),
            context.launchIntent(second)?.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT),
        )
        is Action.ShowImage -> listOf(ImageActivity.intent(context, image))
        is Action.StartTimer -> listOf(
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(AlarmClock.EXTRA_MESSAGE, title)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
        )
        is Action.SetAlarm -> listOf(
            Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_MESSAGE, title)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
        )
        is Action.OpenSettings -> listOf(
            Intent(
                when (page) {
                    SettingsPage.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
                    SettingsPage.WIFI -> Settings.Panel.ACTION_WIFI
                    SettingsPage.SOUND -> Settings.ACTION_SOUND_SETTINGS
                    SettingsPage.DO_NOT_DISTURB -> Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS
                    // The hotspot page has no public intent. This one is next to it.
                    SettingsPage.HOTSPOT -> Settings.ACTION_WIRELESS_SETTINGS
                },
            ),
        )
        is Action.OpenLink -> listOf(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        Action.ToggleTorch, is Action.SetVolume -> emptyList()
    }
    if (null in intents) return null
    return intents.filterNotNull().onEach { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
}

private fun Context.launchIntent(packageName: String): Intent? = packageManager.getLaunchIntentForPackage(packageName)
