package com.nahfeld.automation

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One step of an automation. The defaults are an unfinished step in the editor. */
sealed interface Action {
    /** False while the input is incomplete. */
    val valid: Boolean

    data class OpenApp(val packageName: String = "") : Action {
        override val valid get() = packageName.isNotEmpty()
    }

    /** Two apps in split screen, if the system plays along. */
    data class OpenPair(val first: String = "", val second: String = "") : Action {
        override val valid get() = first.isNotEmpty() && second.isNotEmpty() && first != second
    }

    /** @property image a file name in the ImageStore */
    data class ShowImage(val image: String = "") : Action {
        override val valid get() = isImageName(image)
    }

    data class StartTimer(val seconds: Int = 0) : Action {
        override val valid get() = seconds in 1..MAX_TIMER_SECONDS
    }

    data class SetAlarm(val hour: Int = 7, val minute: Int = 0) : Action {
        override val valid get() = hour in 0..23 && minute in 0..59
    }

    data class OpenSettings(val page: SettingsPage = SettingsPage.BLUETOOTH) : Action {
        override val valid get() = true
    }

    data class OpenLink(val url: String = "") : Action {
        override val valid get() = isOpenableLink(url)
    }

    data object ToggleTorch : Action {
        override val valid get() = true
    }

    /** @property percent of the highest media volume */
    data class SetVolume(val percent: Int = 50) : Action {
        override val valid get() = percent in 0..100
    }

    /** Done by the app itself, without opening anything. */
    val direct: Boolean get() = this is ToggleTorch || this is SetVolume

    companion object {
        /** Links come from backup files too, so none that reaches into files or starts other components. */
        fun isOpenableLink(url: String): Boolean {
            if (!url.matches(Regex("[A-Za-z][A-Za-z0-9+.-]*:\\S+")) || url.endsWith("://")) return false
            return url.substringBefore(':').lowercase() !in listOf("file", "content", "intent", "android-app", "javascript")
        }

        /** The limit of Android's timer intent. */
        const val MAX_TIMER_SECONDS = 24 * 60 * 60

        /** Names come from backup files too, so they must not be able to leave the image folder. */
        fun isImageName(name: String): Boolean = name.matches(Regex("[0-9a-f-]{36}\\.webp"))
    }
}

/** [id] is stored and must not change. */
enum class SettingsPage(val id: String) {
    BLUETOOTH("bluetooth"),
    WIFI("wifi"),
    SOUND("sound"),
    DO_NOT_DISTURB("dnd"),
    HOTSPOT("hotspot"),
}

/** Actions as a JSON array, for the database and for backups. */
object ActionCodec {
    fun encode(actions: List<Action>): String = JSONArray(actions.map(::toJson)).toString()

    /** @throws IllegalArgumentException if [json] is damaged or has an unknown or incomplete action */
    fun decode(json: String): List<Action> = try {
        val array = JSONArray(json)
        List(array.length()) { index ->
            fromJson(array.getJSONObject(index)).also { require(it.valid) { "Incomplete action" } }
        }
    } catch (e: JSONException) {
        throw IllegalArgumentException("Damaged actions", e)
    }

    private fun toJson(action: Action): JSONObject = when (action) {
        is Action.OpenApp -> typed("app").put("package", action.packageName)
        is Action.OpenPair -> typed("pair").put("first", action.first).put("second", action.second)
        is Action.ShowImage -> typed("image").put("file", action.image)
        is Action.StartTimer -> typed("timer").put("seconds", action.seconds)
        is Action.SetAlarm -> typed("alarm").put("hour", action.hour).put("minute", action.minute)
        is Action.OpenSettings -> typed("settings").put("page", action.page.id)
        is Action.OpenLink -> typed("link").put("url", action.url)
        Action.ToggleTorch -> typed("torch")
        is Action.SetVolume -> typed("volume").put("percent", action.percent)
    }

    private fun typed(type: String) = JSONObject().put("type", type)

    private fun fromJson(json: JSONObject): Action = when (val type = json.getString("type")) {
        "app" -> Action.OpenApp(json.getString("package"))
        "pair" -> Action.OpenPair(json.getString("first"), json.getString("second"))
        "image" -> Action.ShowImage(json.getString("file"))
        "timer" -> Action.StartTimer(json.getInt("seconds"))
        "alarm" -> Action.SetAlarm(json.getInt("hour"), json.getInt("minute"))
        "settings" -> {
            val id = json.getString("page")
            Action.OpenSettings(requireNotNull(SettingsPage.entries.find { it.id == id }) { "Unknown page $id" })
        }
        "link" -> Action.OpenLink(json.getString("url"))
        "torch" -> Action.ToggleTorch
        "volume" -> Action.SetVolume(json.getInt("percent"))
        else -> throw IllegalArgumentException("Unknown action $type")
    }
}
