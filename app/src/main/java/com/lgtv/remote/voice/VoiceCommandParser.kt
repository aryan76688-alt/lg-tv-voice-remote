package com.lgtv.remote.voice

import com.lgtv.remote.data.TvApp
import com.lgtv.remote.data.TvInput

sealed class VoiceAction {
    data object PowerOn : VoiceAction()
    data object PowerOff : VoiceAction()
    data class VolumeUp(val steps: Int = 2) : VoiceAction()
    data class VolumeDown(val steps: Int = 2) : VoiceAction()
    data class SetVolume(val level: Int) : VoiceAction()
    data object Mute : VoiceAction()
    data object Unmute : VoiceAction()
    data object ChannelUp : VoiceAction()
    data object ChannelDown : VoiceAction()
    data class SetChannel(val number: String) : VoiceAction()
    data object Play : VoiceAction()
    data object Pause : VoiceAction()
    data object Stop : VoiceAction()
    data object Rewind : VoiceAction()
    data object FastForward : VoiceAction()
    data class PressButton(val buttonName: String, val label: String) : VoiceAction()
    data class SwitchInput(val query: String) : VoiceAction()
    data class LaunchApp(val appQuery: String) : VoiceAction()
    data class TypeText(val text: String, val submit: Boolean = true) : VoiceAction()
    data class Unknown(val transcript: String) : VoiceAction()
}

object VoiceCommandParser {

    private val WORD_NUMBERS = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4,
        "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9,
        "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13,
        "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17,
        "eighteen" to 18, "nineteen" to 19, "twenty" to 20, "thirty" to 30,
        "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70,
        "eighty" to 80, "ninety" to 90, "hundred" to 100
    )

    fun parse(rawTranscript: String, installedApps: List<TvApp> = emptyList()): VoiceAction {
        val cleaned = rawTranscript.trim().lowercase()
            .replace(Regex("[^a-z0-9\\s.-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleaned.isBlank()) return VoiceAction.Unknown(rawTranscript)

        // 1. Typing / search commands
        val searchMatch = Regex("^(?:search|search for|find|type|enter text|write)\\s+(.+)$").find(cleaned)
        if (searchMatch != null) {
            val query = searchMatch.groupValues[1].trim()
            if (query.isNotBlank()) {
                val submit = cleaned.startsWith("search") || cleaned.startsWith("find")
                return VoiceAction.TypeText(text = query, submit = submit)
            }
        }

        // 2. Power commands
        if (cleaned.containsAny("turn on", "power on", "switch on", "wake up", "wake tv")) {
            return VoiceAction.PowerOn
        }
        if (cleaned.containsAny("turn off", "power off", "switch off", "shut down", "tv off", "sleep tv")) {
            return VoiceAction.PowerOff
        }

        // 3. Mute / Unmute
        if (cleaned.containsAny("unmute", "un mute", "sound on", "audio on")) {
            return VoiceAction.Unmute
        }
        if (cleaned == "mute" || cleaned.containsAny("mute tv", "mute the tv", "mute volume", "silence")) {
            return VoiceAction.Mute
        }

        // 4. Volume control
        if (cleaned.contains("volume") || cleaned.contains("sound") || cleaned.containsAny("louder", "quieter", "softer")) {
            val num = extractNumber(cleaned)
            if (num != null && !cleaned.containsAny("up", "down", "increase", "decrease", "raise", "lower")) {
                return VoiceAction.SetVolume(num.coerceIn(0, 100))
            }
            if (cleaned.containsAny("up", "increase", "raise", "higher", "louder", "boost")) {
                return VoiceAction.VolumeUp()
            }
            if (cleaned.containsAny("down", "decrease", "lower", "quieter", "softer", "reduce")) {
                return VoiceAction.VolumeDown()
            }
        }
        if (cleaned == "louder" || cleaned == "vol up") return VoiceAction.VolumeUp()
        if (cleaned == "quieter" || cleaned == "vol down") return VoiceAction.VolumeDown()

        // 5. HDMI / Input switching
        val hdmiMatch = Regex("(?:hdmi|input|source)\\s*(\\d+|one|two|three|four)").find(cleaned)
        if (hdmiMatch != null) {
            val rawNum = hdmiMatch.groupValues[1]
            val num = rawNum.toIntOrNull() ?: WORD_NUMBERS[rawNum] ?: 1
            return VoiceAction.SwitchInput("HDMI $num")
        }
        if (cleaned.containsAny("live tv", "switch to tv", "antenna", "cable input")) {
            return VoiceAction.SwitchInput("Live TV")
        }

        // 6. Channel commands
        if (cleaned.contains("channel")) {
            if (cleaned.containsAny("up", "next")) return VoiceAction.ChannelUp
            if (cleaned.containsAny("down", "previous", "prev", "back")) return VoiceAction.ChannelDown
            val chNum = extractNumber(cleaned)
            if (chNum != null) return VoiceAction.SetChannel(chNum.toString())
        }
        if (cleaned == "next channel") return VoiceAction.ChannelUp
        if (cleaned == "previous channel") return VoiceAction.ChannelDown

        // 7. Launch App commands
        val appMatch = Regex("^(?:open|launch|start|run)\\s+(.+)$").find(cleaned)
        if (appMatch != null) {
            val candidate = appMatch.groupValues[1]
                .removeSuffix(" app")
                .removePrefix("the ")
                .trim()
            if (candidate !in setOf("home", "back", "menu", "settings", "up", "down", "left", "right")) {
                return VoiceAction.LaunchApp(candidate)
            }
        }
        if (installedApps.any { it.title.equals(cleaned, ignoreCase = true) }) {
            return VoiceAction.LaunchApp(cleaned)
        }

        // 8. Media playback
        if (cleaned in setOf("play", "resume", "play video", "play movie", "resume video")) return VoiceAction.Play
        if (cleaned in setOf("pause", "pause video", "pause movie", "hold")) return VoiceAction.Pause
        if (cleaned in setOf("stop", "stop video", "stop playing")) return VoiceAction.Stop
        if (cleaned.containsAny("rewind", "skip back", "backward")) return VoiceAction.Rewind
        if (cleaned.containsAny("fast forward", "forward", "skip ahead")) return VoiceAction.FastForward

        // 9. Navigation & D-Pad buttons
        when {
            cleaned.containsAny("go home", "home screen", "main menu") || cleaned == "home" ->
                return VoiceAction.PressButton("HOME", "Home")
            cleaned.containsAny("go back", "previous screen") || cleaned == "back" ->
                return VoiceAction.PressButton("BACK", "Back")
            cleaned.containsAny("settings", "tv settings", "quick settings") ->
                return VoiceAction.PressButton("MENU", "Settings")
            cleaned == "menu" ->
                return VoiceAction.PressButton("MENU", "Menu")
            cleaned == "exit" || cleaned == "close menu" ->
                return VoiceAction.PressButton("EXIT", "Exit")
            cleaned in setOf("ok", "okay", "select", "enter", "click", "confirm", "press ok", "press enter") ->
                return VoiceAction.PressButton("ENTER", "OK")
            cleaned in setOf("up", "go up", "move up", "press up") ->
                return VoiceAction.PressButton("UP", "Up")
            cleaned in setOf("down", "go down", "move down", "press down") ->
                return VoiceAction.PressButton("DOWN", "Down")
            cleaned in setOf("left", "go left", "move left", "press left") ->
                return VoiceAction.PressButton("LEFT", "Left")
            cleaned in setOf("right", "go right", "move right", "press right") ->
                return VoiceAction.PressButton("RIGHT", "Right")
            cleaned == "info" || cleaned == "program info" ->
                return VoiceAction.PressButton("INFO", "Info")
        }

        return VoiceAction.Unknown(rawTranscript)
    }

    fun matchInstalledApp(query: String, apps: List<TvApp>): TvApp? {
        val q = query.trim().lowercase()
        if (q.isBlank()) return null

        apps.firstOrNull { it.title.equals(q, ignoreCase = true) }?.let { return it }
        apps.firstOrNull { it.title.lowercase().contains(q) }?.let { return it }
        val normalizedQ = q.replace(" ", "")
        apps.firstOrNull {
            it.title.lowercase().replace(" ", "").contains(normalizedQ) ||
                it.id.lowercase().contains(normalizedQ)
        }?.let { return it }

        return null
    }

    fun matchInput(query: String, inputs: List<TvInput>): TvInput? {
        val q = query.trim().lowercase().replace(" ", "")
        return inputs.firstOrNull { input ->
            val labelNorm = input.label.lowercase().replace(" ", "")
            val idNorm = input.id.lowercase().replace("_", "").replace("-", "")
            labelNorm.contains(q) || idNorm.contains(q)
        }
    }

    private fun extractNumber(text: String): Int? {
        Regex("\\b(\\d{1,4})\\b").find(text)?.let {
            return it.groupValues[1].toIntOrNull()
        }
        text.split(" ").forEach { token ->
            WORD_NUMBERS[token]?.let { return it }
        }
        return null
    }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { this.contains(it) }
}
