package com.lgtv.remote

import com.lgtv.remote.data.TvApp
import com.lgtv.remote.data.TvInput
import com.lgtv.remote.voice.VoiceAction
import com.lgtv.remote.voice.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceCommandParserTest {

    @Test
    fun parsesPowerAndMuteCommands() {
        assertEquals(VoiceAction.PowerOn, VoiceCommandParser.parse("Turn on the TV"))
        assertEquals(VoiceAction.PowerOff, VoiceCommandParser.parse("Power off TV"))
        assertEquals(VoiceAction.Mute, VoiceCommandParser.parse("Mute TV"))
        assertEquals(VoiceAction.Unmute, VoiceCommandParser.parse("Unmute"))
    }

    @Test
    fun parsesVolumeCommands() {
        assertEquals(VoiceAction.VolumeUp(), VoiceCommandParser.parse("Volume up"))
        assertEquals(VoiceAction.VolumeDown(), VoiceCommandParser.parse("Turn volume down"))
        assertEquals(VoiceAction.SetVolume(25), VoiceCommandParser.parse("Set volume to 25"))
        assertEquals(VoiceAction.SetVolume(20), VoiceCommandParser.parse("volume twenty"))
    }

    @Test
    fun parsesChannelsAndInputs() {
        assertEquals(VoiceAction.ChannelUp, VoiceCommandParser.parse("Next channel"))
        assertEquals(VoiceAction.ChannelDown, VoiceCommandParser.parse("Channel down"))
        assertEquals(VoiceAction.SetChannel("105"), VoiceCommandParser.parse("Channel 105"))
        assertEquals(VoiceAction.SwitchInput("HDMI 2"), VoiceCommandParser.parse("Switch to HDMI 2"))
        assertEquals(VoiceAction.SwitchInput("HDMI 1"), VoiceCommandParser.parse("input hdmi one"))
    }

    @Test
    fun parsesNavigationMediaAndSearch() {
        assertEquals(VoiceAction.PressButton("HOME", "Home"), VoiceCommandParser.parse("Go home"))
        assertEquals(VoiceAction.PressButton("BACK", "Back"), VoiceCommandParser.parse("Go back"))
        assertEquals(VoiceAction.PressButton("ENTER", "OK"), VoiceCommandParser.parse("Press OK"))
        assertEquals(VoiceAction.Pause, VoiceCommandParser.parse("Pause"))
        assertEquals(
            VoiceAction.TypeText("space documentaries", submit = true),
            VoiceCommandParser.parse("Search space documentaries")
        )
        assertEquals(
            VoiceAction.TypeText("hello world", submit = false),
            VoiceCommandParser.parse("Type hello world")
        )
    }

    @Test
    fun matchesInstalledAppsAndInputs() {
        val apps = listOf(
            TvApp(id = "app.video.stream", title = "Stream Player"),
            TvApp(id = "com.webos.app.browser", title = "Web Browser")
        )
        assertEquals("com.webos.app.browser", VoiceCommandParser.matchInstalledApp("browser", apps)?.id)
        assertNull(VoiceCommandParser.matchInstalledApp("unknown app", apps))

        val inputs = listOf(
            TvInput(id = "HDMI_1", label = "HDMI 1", connected = true),
            TvInput(id = "HDMI_2", label = "HDMI 2", connected = false)
        )
        assertEquals("HDMI_2", VoiceCommandParser.matchInput("HDMI 2", inputs)?.id)
    }
}
