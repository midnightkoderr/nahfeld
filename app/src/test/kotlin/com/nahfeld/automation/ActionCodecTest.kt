package com.nahfeld.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionCodecTest {
    private val image = "0b6f3f0e-9d0c-4c7e-8a55-1d2f3a4b5c6d.webp"

    @Test
    fun roundTripKeepsAllActionsInOrder() {
        val actions = listOf(
            Action.OpenApp("com.example"),
            Action.OpenPair("com.a", "com.b"),
            Action.ShowImage(image),
            Action.StartTimer(90),
            Action.SetAlarm(0, 5),
            Action.OpenLink("https://example.com"),
            Action.ToggleTorch,
            Action.SetVolume(0),
        ) + SettingsPage.entries.map(Action::OpenSettings)
        assertEquals(actions, ActionCodec.decode(ActionCodec.encode(actions)))
    }

    @Test
    fun badInputIsRejected() {
        val bad = listOf(
            "",
            "{}",
            "[1]",
            """[{"type":"explode"}]""",
            """[{"type":"app"}]""",
            """[{"type":"timer","seconds":0}]""",
            """[{"type":"settings","page":"x"}]""",
            """[{"type":"link","url":"file:///sdcard/a"}]""",
            """[{"type":"link","url":"https://"}]""",
            """[{"type":"volume","percent":101}]""",
            """[{"type":"image","file":"../../databases/vault.db"}]""",
        )
        bad.forEach { json ->
            assertThrows(json, IllegalArgumentException::class.java) { ActionCodec.decode(json) }
        }
    }

    @Test
    fun imageNamesCannotLeaveTheFolder() {
        assertTrue(Action.isImageName(image))
        assertFalse(Action.isImageName("../$image"))
        assertFalse(Action.isImageName("a.webp"))
    }
}
