package com.lgtv.remote

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lgtv.remote.data.ConnectionState
import com.lgtv.remote.data.DiscoveredTv
import com.lgtv.remote.data.LgTvDiscovery
import com.lgtv.remote.data.LgWebOsClient
import com.lgtv.remote.data.SavedTv
import com.lgtv.remote.data.TvApp
import com.lgtv.remote.data.TvInput
import com.lgtv.remote.data.TvPreferencesStore
import com.lgtv.remote.data.TvStatus
import com.lgtv.remote.data.WolSender
import com.lgtv.remote.voice.VoiceAction
import com.lgtv.remote.voice.VoiceAssistantManager
import com.lgtv.remote.voice.VoiceCommandParser
import com.lgtv.remote.voice.VoiceUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RemoteViewModel(application: Application) : AndroidViewModel(application) {

    private val store = TvPreferencesStore(application)

    private val webOsClient = LgWebOsClient { ip, clientKey, useSsl ->
        val existing = store.getSavedTvs().firstOrNull { it.ip == ip }
        val discoveredMac = existing?.mac?.ifBlank { LgTvDiscovery.lookupMacInArp(ip) }
            ?: LgTvDiscovery.lookupMacInArp(ip)
        val updated = SavedTv(
            id = existing?.id ?: ip,
            name = existing?.name ?: "LG Smart TV",
            ip = ip,
            mac = discoveredMac,
            clientKey = clientKey,
            useSsl = useSsl,
            lastConnectedMs = System.currentTimeMillis()
        )
        store.upsertTv(updated)
        _savedTvs.value = store.getSavedTvs()
        _activeTv.value = updated
    }

    val voiceManager = VoiceAssistantManager(application) { transcript ->
        executeVoiceTranscript(transcript)
    }

    val connectionState: StateFlow<ConnectionState> = webOsClient.connectionState
    val tvStatus: StateFlow<TvStatus> = webOsClient.tvStatus
    val apps: StateFlow<List<TvApp>> = webOsClient.apps
    val inputs: StateFlow<List<TvInput>> = webOsClient.inputs
    val voiceState: StateFlow<VoiceUiState> = voiceManager.uiState

    private val _savedTvs = MutableStateFlow<List<SavedTv>>(emptyList())
    val savedTvs: StateFlow<List<SavedTv>> = _savedTvs.asStateFlow()

    private val _discoveredTvs = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val discoveredTvs: StateFlow<List<DiscoveredTv>> = _discoveredTvs.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _activeTv = MutableStateFlow<SavedTv?>(null)
    val activeTv: StateFlow<SavedTv?> = _activeTv.asStateFlow()

    private val _snackMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackMessages: SharedFlow<String> = _snackMessages.asSharedFlow()

    init {
        viewModelScope.launch {
            webOsClient.events.collect { msg ->
                _snackMessages.tryEmit(msg)
            }
        }
        val saved = store.getSavedTvs()
        _savedTvs.value = saved
        val activeIp = store.getActiveTvIp()
        val initialTv = saved.firstOrNull { it.ip == activeIp } ?: saved.firstOrNull()
        _activeTv.value = initialTv
        if (initialTv != null) {
            connectToSavedTv(initialTv)
        } else {
            scanForTvs()
        }
    }

    fun scanForTvs() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val found = LgTvDiscovery.discoverTvs(getApplication())
            _discoveredTvs.value = found
            _isScanning.value = false
        }
    }

    fun connectToDiscoveredTv(tv: DiscoveredTv) {
        val existing = store.getSavedTvs().firstOrNull { it.ip == tv.ip }
        val entry = SavedTv(
            id = tv.usn.ifBlank { tv.ip },
            name = tv.name,
            ip = tv.ip,
            mac = tv.mac.ifBlank { existing?.mac.orEmpty() },
            clientKey = existing?.clientKey.orEmpty(),
            useSsl = existing?.useSsl ?: false,
            lastConnectedMs = System.currentTimeMillis()
        )
        store.upsertTv(entry)
        _savedTvs.value = store.getSavedTvs()
        _activeTv.value = entry
        webOsClient.connect(entry.ip, entry.name, entry.clientKey, entry.useSsl)
    }

    fun connectToManualIp(ip: String, name: String = "LG Smart TV", mac: String = "") {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank()) {
            _snackMessages.tryEmit("Please enter a valid TV IP address")
            return
        }
        val normalizedMac = if (mac.isBlank()) "" else (WolSender.normalizeMac(mac) ?: mac.trim())
        val existing = store.getSavedTvs().firstOrNull { it.ip == cleanIp }
        val entry = SavedTv(
            id = existing?.id ?: cleanIp,
            name = name.trim().ifBlank { existing?.name ?: "LG Smart TV" },
            ip = cleanIp,
            mac = normalizedMac.ifBlank { existing?.mac.orEmpty() },
            clientKey = existing?.clientKey.orEmpty(),
            useSsl = existing?.useSsl ?: false,
            lastConnectedMs = System.currentTimeMillis()
        )
        store.upsertTv(entry)
        _savedTvs.value = store.getSavedTvs()
        _activeTv.value = entry
        webOsClient.connect(entry.ip, entry.name, entry.clientKey, entry.useSsl)
    }

    fun connectToSavedTv(tv: SavedTv) {
        store.setActiveTvIp(tv.ip)
        _activeTv.value = tv
        webOsClient.connect(tv.ip, tv.name, tv.clientKey, tv.useSsl)
    }

    fun updateSavedTvMac(ip: String, mac: String) {
        val normalized = WolSender.normalizeMac(mac)
        if (normalized == null) {
            _snackMessages.tryEmit("Invalid MAC format (use AA:BB:CC:DD:EE:FF)")
            return
        }
        val existing = store.getSavedTvs().firstOrNull { it.ip == ip } ?: return
        val updated = existing.copy(mac = normalized)
        store.upsertTv(updated)
        _savedTvs.value = store.getSavedTvs()
        if (_activeTv.value?.ip == ip) {
            _activeTv.value = updated
        }
        _snackMessages.tryEmit("Saved MAC $normalized for Wake-on-LAN")
    }

    fun removeSavedTv(ip: String) {
        if (_activeTv.value?.ip == ip) {
            webOsClient.disconnect()
        }
        store.removeTv(ip)
        val remaining = store.getSavedTvs()
        _savedTvs.value = remaining
        _activeTv.value = remaining.firstOrNull()
    }

    fun disconnect() {
        webOsClient.disconnect()
    }

    fun togglePower() {
        if (connectionState.value is ConnectionState.Connected) {
            webOsClient.powerOff()
        } else {
            wakeTv()
        }
    }

    fun wakeTv() {
        val tv = _activeTv.value
        val mac = tv?.mac?.ifBlank { LgTvDiscovery.lookupMacInArp(tv.ip) }.orEmpty()
        if (tv == null) {
            _snackMessages.tryEmit("Select or add an LG TV first")
            return
        }
        if (mac.isBlank()) {
            _snackMessages.tryEmit("Add TV MAC address in Devices tab to enable Wake-on-LAN power on")
            return
        }
        viewModelScope.launch {
            val result = WolSender.sendWakeOnLan(mac, tv.ip)
            if (result.isSuccess) {
                _snackMessages.tryEmit("Sent Wake-on-LAN packet to ${tv.name}")
                delay(4500)
                if (connectionState.value !is ConnectionState.Connected) {
                    connectToSavedTv(tv)
                }
            } else {
                _snackMessages.tryEmit("Wake-on-LAN failed: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun sendButton(buttonName: String) = webOsClient.sendButton(buttonName)
    fun moveCursor(dx: Float, dy: Float) = webOsClient.moveCursor(dx, dy)
    fun clickCursor() = webOsClient.clickCursor()
    fun scrollCursor(dx: Float, dy: Float) = webOsClient.scrollCursor(dx, dy)

    fun volumeUp() = webOsClient.volumeUp()
    fun volumeDown() = webOsClient.volumeDown()
    fun setVolume(level: Int) = webOsClient.setVolume(level)
    fun toggleMute() = webOsClient.toggleMute()

    fun channelUp() = webOsClient.channelUp()
    fun channelDown() = webOsClient.channelDown()
    fun openChannel(number: String) = webOsClient.openChannelNumber(number)

    fun play() = webOsClient.play()
    fun pause() = webOsClient.pause()
    fun stop() = webOsClient.stop()
    fun rewind() = webOsClient.rewind()
    fun fastForward() = webOsClient.fastForward()

    fun launchApp(appId: String) = webOsClient.launchApp(appId)
    fun switchInput(inputId: String) = webOsClient.switchInput(inputId)

    fun insertText(text: String, submit: Boolean = false) {
        if (text.isBlank()) return
        webOsClient.insertText(text)
        if (submit) {
            webOsClient.sendEnterKey()
        }
    }

    fun sendEnterKey() = webOsClient.sendEnterKey()
    fun deleteText() = webOsClient.deleteCharacters(1)
    fun refreshTvMetadata() {
        webOsClient.fetchApps()
        webOsClient.fetchInputs()
        webOsClient.fetchVolume()
    }

    fun isSpeechAvailable(): Boolean = voiceManager.isSpeechRecognitionAvailable()
    fun createSpeechFallbackIntent(): Intent = voiceManager.createFallbackIntent()
    fun startVoiceListening(): Boolean = voiceManager.startListening()
    fun stopVoiceListening() = voiceManager.stopListening()
    fun setVoiceTtsEnabled(enabled: Boolean) = voiceManager.setTtsEnabled(enabled)
    fun clearVoiceError() = voiceManager.clearError()

    fun executeVoiceTranscript(transcript: String) {
        val action = VoiceCommandParser.parse(transcript, apps.value)
        val connected = connectionState.value is ConnectionState.Connected

        if (!connected && action !is VoiceAction.PowerOn && action !is VoiceAction.Unknown) {
            val msg = "Connect to your LG TV first"
            voiceManager.recordResult(transcript, msg)
            _snackMessages.tryEmit(msg)
            return
        }

        val summary = when (action) {
            is VoiceAction.PowerOn -> {
                wakeTv()
                "Waking up TV"
            }
            is VoiceAction.PowerOff -> {
                webOsClient.powerOff()
                "Turning off TV"
            }
            is VoiceAction.VolumeUp -> {
                viewModelScope.launch {
                    repeat(action.steps) {
                        webOsClient.volumeUp()
                        delay(120)
                    }
                }
                "Volume up"
            }
            is VoiceAction.VolumeDown -> {
                viewModelScope.launch {
                    repeat(action.steps) {
                        webOsClient.volumeDown()
                        delay(120)
                    }
                }
                "Volume down"
            }
            is VoiceAction.SetVolume -> {
                webOsClient.setVolume(action.level)
                "Volume set to ${action.level}"
            }
            is VoiceAction.Mute -> {
                webOsClient.setMute(true)
                "TV muted"
            }
            is VoiceAction.Unmute -> {
                webOsClient.setMute(false)
                "TV unmuted"
            }
            is VoiceAction.ChannelUp -> {
                webOsClient.channelUp()
                "Channel up"
            }
            is VoiceAction.ChannelDown -> {
                webOsClient.channelDown()
                "Channel down"
            }
            is VoiceAction.SetChannel -> {
                webOsClient.openChannelNumber(action.number)
                "Switching to channel ${action.number}"
            }
            is VoiceAction.Play -> {
                webOsClient.play()
                "Playing"
            }
            is VoiceAction.Pause -> {
                webOsClient.pause()
                "Paused"
            }
            is VoiceAction.Stop -> {
                webOsClient.stop()
                "Stopped"
            }
            is VoiceAction.Rewind -> {
                webOsClient.rewind()
                "Rewinding"
            }
            is VoiceAction.FastForward -> {
                webOsClient.fastForward()
                "Fast forwarding"
            }
            is VoiceAction.PressButton -> {
                webOsClient.sendButton(action.buttonName)
                "Pressed ${action.label}"
            }
            is VoiceAction.SwitchInput -> {
                val matched = VoiceCommandParser.matchInput(action.query, inputs.value)
                if (matched != null) {
                    webOsClient.switchInput(matched.id)
                    "Switched to ${matched.label}"
                } else {
                    "Input ${action.query} not found"
                }
            }
            is VoiceAction.LaunchApp -> {
                val matched = VoiceCommandParser.matchInstalledApp(action.appQuery, apps.value)
                if (matched != null) {
                    webOsClient.launchApp(matched.id)
                    "Opening ${matched.title}"
                } else {
                    "App '${action.appQuery}' not found on TV"
                }
            }
            is VoiceAction.TypeText -> {
                webOsClient.insertText(action.text)
                if (action.submit) {
                    webOsClient.sendEnterKey()
                    "Typed '${action.text}' and pressed Enter"
                } else {
                    "Typed '${action.text}'"
                }
            }
            is VoiceAction.Unknown -> {
                "Didn't recognize: '${action.transcript}'"
            }
        }

        voiceManager.recordResult(transcript, summary)
        if (connected && action !is VoiceAction.PowerOff && action !is VoiceAction.Unknown) {
            webOsClient.showToast(summary)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
        webOsClient.disconnect()
    }
}
