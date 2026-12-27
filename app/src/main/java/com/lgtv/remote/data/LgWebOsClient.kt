package com.lgtv.remote.data

import android.annotation.SuppressLint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class LgWebOsClient(
    private val onClientKeyReceived: (ip: String, clientKey: String, useSsl: Boolean) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val plainHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val sslHttpClient: OkHttpClient = createTrustAllClient()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _tvStatus = MutableStateFlow(TvStatus())
    val tvStatus: StateFlow<TvStatus> = _tvStatus.asStateFlow()

    private val _apps = MutableStateFlow<List<TvApp>>(emptyList())
    val apps: StateFlow<List<TvApp>> = _apps.asStateFlow()

    private val _inputs = MutableStateFlow<List<TvInput>>(emptyList())
    val inputs: StateFlow<List<TvInput>> = _inputs.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var mainSocket: WebSocket? = null
    private var pointerSocket: WebSocket? = null
    private val pointerConnecting = AtomicBoolean(false)

    private val requestIdCounter = AtomicInteger(1)
    private val pendingCallbacks = ConcurrentHashMap<String, (JSONObject) -> Unit>()

    private var currentIp: String = ""
    private var currentName: String = "LG Smart TV"
    private var currentClientKey: String = ""
    private var currentUseSsl: Boolean = false
    private var hasTriedFallback: Boolean = false
    private var isRegistered: Boolean = false

    fun connect(ip: String, name: String = "LG Smart TV", clientKey: String = "", preferSsl: Boolean = false) {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank()) {
            _connectionState.value = ConnectionState.Error("Enter the TV's IP address")
            return
        }

        disconnectInternal(emitDisconnected = false)

        currentIp = cleanIp
        currentName = name.ifBlank { "LG Smart TV" }
        currentClientKey = clientKey
        currentUseSsl = preferSsl
        hasTriedFallback = false
        isRegistered = false

        openMainSocket(cleanIp, preferSsl)
    }

    fun disconnect() {
        disconnectInternal(emitDisconnected = true)
    }

    private fun disconnectInternal(emitDisconnected: Boolean) {
        pendingCallbacks.clear()
        runCatching { pointerSocket?.close(1000, "Client closed") }
        pointerSocket = null
        pointerConnecting.set(false)
        runCatching { mainSocket?.close(1000, "Client closed") }
        mainSocket = null
        isRegistered = false
        if (emitDisconnected) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    private fun openMainSocket(ip: String, useSsl: Boolean) {
        currentUseSsl = useSsl
        _connectionState.value = ConnectionState.Connecting(ip)

        val scheme = if (useSsl) "wss" else "ws"
        val port = if (useSsl) 3001 else 3000
        val url = "$scheme://$ip:$port"
        val client = if (useSsl) sslHttpClient else plainHttpClient

        val request = Request.Builder().url(url).build()
        mainSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                sendRegistration(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMainMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket === mainSocket) {
                    isRegistered = false
                    pointerSocket = null
                    _connectionState.value = ConnectionState.Disconnected
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== mainSocket) return

                if (!isRegistered && !hasTriedFallback) {
                    hasTriedFallback = true
                    openMainSocket(ip, !useSsl)
                    return
                }

                isRegistered = false
                pointerSocket = null
                val reason = t.message ?: "Unable to reach LG TV at $ip"
                _connectionState.value = ConnectionState.Error(
                    "Connection failed ($ip): $reason. Make sure TV is ON and on the same Wi-Fi, with 'LG Connect Apps' enabled."
                )
            }
        })
    }

    private fun sendRegistration(webSocket: WebSocket) {
        val manifest = JSONObject().apply {
            put("manifestVersion", 1)
            put("appId", "com.lgtv.remote")
            put("vendorId", "com.lgtv.remote")
            put("localizedAppNames", JSONObject().apply {
                put("", "LG Voice Remote")
            })
            put("localizedVendorNames", JSONObject().apply {
                put("", "LG Voice Remote")
            })
            put("permissions", JSONArray(PERMISSIONS))
            put("signatures", JSONArray().apply {
                put(JSONObject().apply {
                    put("signatureVersion", 1)
                    put("signature", SIGNATURE)
                })
            })
        }

        val payload = JSONObject().apply {
            put("forcePairing", false)
            put("pairingType", "PROMPT")
            put("manifest", manifest)
            if (currentClientKey.isNotBlank()) {
                put("client-key", currentClientKey)
            }
        }

        val msg = JSONObject().apply {
            put("type", "register")
            put("id", "register_0")
            put("payload", payload)
        }
        webSocket.send(msg.toString())
    }

    private fun handleMainMessage(raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val id = json.optString("id")
        val type = json.optString("type")
        val payload = json.optJSONObject("payload")

        if (id == "register_0") {
            when (type) {
                "response" -> {
                    val pairingType = payload?.optString("pairingType")
                    if (pairingType == "PROMPT") {
                        _connectionState.value = ConnectionState.WaitingForPairing(currentIp)
                    }
                }
                "registered" -> {
                    val key = payload?.optString("client-key").orEmpty()
                    if (key.isNotBlank()) {
                        currentClientKey = key
                        onClientKeyReceived(currentIp, key, currentUseSsl)
                    }
                    isRegistered = true
                    _connectionState.value = ConnectionState.Connected(currentName, currentIp)
                    scope.launch {
                        refreshInitialState()
                    }
                }
                "error" -> {
                    val errMsg = json.optString("error", "Pairing rejected by TV")
                    _connectionState.value = ConnectionState.Error(errMsg)
                }
            }
            return
        }

        pendingCallbacks.remove(id)?.invoke(json)
    }

    private fun refreshInitialState() {
        ensurePointerSocket()
        fetchVolume()
        fetchApps()
        fetchInputs()
        fetchCurrentChannel()
        fetchForegroundApp()
    }

    fun sendRequest(
        uri: String,
        payload: JSONObject? = null,
        onResponse: ((JSONObject) -> Unit)? = null
    ) {
        val socket = mainSocket
        if (socket == null || !isRegistered) {
            _events.tryEmit("Not connected to TV")
            return
        }
        val reqId = "req_${requestIdCounter.getAndIncrement()}"
        if (onResponse != null) {
            pendingCallbacks[reqId] = onResponse
        }
        val msg = JSONObject().apply {
            put("id", reqId)
            put("type", "request")
            put("uri", uri)
            if (payload != null) {
                put("payload", payload)
            }
        }
        socket.send(msg.toString())
    }

    private fun ensurePointerSocket() {
        if (pointerSocket != null || !isRegistered) return
        if (!pointerConnecting.compareAndSet(false, true)) return

        sendRequest("ssap://com.webos.service.networkinput/getPointerInputSocket") { json ->
            val socketPath = json.optJSONObject("payload")?.optString("socketPath").orEmpty()
            if (socketPath.isBlank()) {
                pointerConnecting.set(false)
                return@sendRequest
            }
            val client = if (socketPath.startsWith("wss://")) sslHttpClient else plainHttpClient
            val req = Request.Builder().url(socketPath).build()
            client.newWebSocket(req, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    pointerSocket = webSocket
                    pointerConnecting.set(false)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (pointerSocket === webSocket) pointerSocket = null
                    pointerConnecting.set(false)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (pointerSocket === webSocket) pointerSocket = null
                    pointerConnecting.set(false)
                }
            })
        }
    }

    fun sendButton(buttonName: String) {
        val socket = pointerSocket
        if (socket == null) {
            ensurePointerSocket()
            // Fallback for common keys that also have SSAP endpoints
            when (buttonName.uppercase()) {
                "VOLUMEUP" -> volumeUp()
                "VOLUMEDOWN" -> volumeDown()
                "MUTE" -> toggleMute()
                "CHANNELUP" -> channelUp()
                "CHANNELDOWN" -> channelDown()
                "PLAY" -> play()
                "PAUSE" -> pause()
                "STOP" -> stop()
                "REWIND" -> rewind()
                "FASTFORWARD" -> fastForward()
                else -> _events.tryEmit("Initializing TV input channel, try again...")
            }
            return
        }
        socket.send("type:button\nname:${buttonName.uppercase()}\n\n")
    }

    fun moveCursor(dx: Float, dy: Float, drag: Boolean = false) {
        val socket = pointerSocket ?: run {
            ensurePointerSocket()
            return
        }
        val downFlag = if (drag) 1 else 0
        socket.send("type:move\ndx:${dx.toInt()}\ndy:${dy.toInt()}\ndown:$downFlag\n\n")
    }

    fun clickCursor() {
        val socket = pointerSocket ?: run {
            ensurePointerSocket()
            return
        }
        socket.send("type:click\n\n")
    }

    fun scrollCursor(dx: Float, dy: Float) {
        val socket = pointerSocket ?: run {
            ensurePointerSocket()
            return
        }
        socket.send("type:scroll\ndx:${dx.toInt()}\ndy:${dy.toInt()}\n\n")
    }

    fun volumeUp() {
        sendRequest("ssap://audio/volumeUp") { fetchVolume() }
    }

    fun volumeDown() {
        sendRequest("ssap://audio/volumeDown") { fetchVolume() }
    }

    fun setVolume(volume: Int) {
        val clamped = volume.coerceIn(0, 100)
        sendRequest("ssap://audio/setVolume", JSONObject().put("volume", clamped)) {
            _tvStatus.value = _tvStatus.value.copy(volume = clamped)
        }
    }

    fun setMute(mute: Boolean) {
        sendRequest("ssap://audio/setMute", JSONObject().put("mute", mute)) {
            _tvStatus.value = _tvStatus.value.copy(muted = mute)
        }
    }

    fun toggleMute() {
        setMute(!_tvStatus.value.muted)
    }

    fun fetchVolume() {
        sendRequest("ssap://audio/getVolume") { json ->
            val payload = json.optJSONObject("payload") ?: return@sendRequest
            val volume = payload.optInt("volume", _tvStatus.value.volume)
            val muted = payload.optBoolean("muted", _tvStatus.value.muted)
            _tvStatus.value = _tvStatus.value.copy(volume = volume, muted = muted)
        }
    }

    fun channelUp() {
        sendRequest("ssap://tv/channelUp") { fetchCurrentChannel() }
    }

    fun channelDown() {
        sendRequest("ssap://tv/channelDown") { fetchCurrentChannel() }
    }

    fun openChannelNumber(channelNumber: String) {
        val clean = channelNumber.trim()
        if (clean.isBlank()) return
        sendRequest("ssap://tv/getChannelList") { json ->
            val channels = json.optJSONObject("payload")?.optJSONArray("channelList")
            var matchedId: String? = null
            if (channels != null) {
                for (i in 0 until channels.length()) {
                    val ch = channels.getJSONObject(i)
                    if (ch.optString("channelNumber") == clean) {
                        matchedId = ch.optString("channelId")
                        break
                    }
                }
            }
            if (!matchedId.isNullOrBlank()) {
                sendRequest("ssap://tv/openChannel", JSONObject().put("channelId", matchedId)) {
                    fetchCurrentChannel()
                }
            } else {
                // Fallback: type digits on pointer socket
                clean.forEach { ch ->
                    if (ch.isDigit()) sendButton(ch.toString())
                }
            }
        }
    }

    fun fetchCurrentChannel() {
        sendRequest("ssap://tv/getCurrentChannel") { json ->
            val payload = json.optJSONObject("payload") ?: return@sendRequest
            _tvStatus.value = _tvStatus.value.copy(
                channelName = payload.optString("channelName", ""),
                channelNumber = payload.optString("channelNumber", "")
            )
        }
    }

    fun play() = sendRequest("ssap://media.controls/play")
    fun pause() = sendRequest("ssap://media.controls/pause")
    fun stop() = sendRequest("ssap://media.controls/stop")
    fun rewind() = sendRequest("ssap://media.controls/rewind")
    fun fastForward() = sendRequest("ssap://media.controls/fastForward")

    fun powerOff() {
        sendRequest("ssap://system/turnOff")
    }

    fun fetchApps() {
        sendRequest("ssap://com.webos.applicationManager/listLaunchPoints") { json ->
            val array = json.optJSONObject("payload")?.optJSONArray("launchPoints") ?: return@sendRequest
            val parsed = buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val id = item.optString("id")
                    val title = item.optString("title")
                    if (id.isNotBlank() && title.isNotBlank()) {
                        add(TvApp(id = id, title = title))
                    }
                }
            }.sortedBy { it.title.lowercase() }
            _apps.value = parsed
        }
    }

    fun launchApp(appId: String) {
        sendRequest("ssap://system.launcher/launch", JSONObject().put("id", appId)) {
            fetchForegroundApp()
        }
    }

    fun fetchForegroundApp() {
        sendRequest("ssap://com.webos.applicationManager/getForegroundAppInfo") { json ->
            val appId = json.optJSONObject("payload")?.optString("appId").orEmpty()
            _tvStatus.value = _tvStatus.value.copy(currentAppId = appId)
        }
    }

    fun fetchInputs() {
        sendRequest("ssap://tv/getExternalInputList") { json ->
            val array = json.optJSONObject("payload")?.optJSONArray("devices") ?: return@sendRequest
            val parsed = buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val id = item.optString("id")
                    val label = item.optString("label").ifBlank { id }
                    val connected = item.optBoolean("connected", false)
                    if (id.isNotBlank()) {
                        add(TvInput(id = id, label = label, connected = connected))
                    }
                }
            }
            _inputs.value = parsed
        }
    }

    fun switchInput(inputId: String) {
        sendRequest("ssap://tv/switchInput", JSONObject().put("inputId", inputId))
    }

    fun insertText(text: String, replace: Boolean = false) {
        val payload = JSONObject().apply {
            put("text", text)
            put("replace", if (replace) 1 else 0)
        }
        sendRequest("ssap://com.webos.service.ime/insertText", payload)
    }

    fun sendEnterKey() {
        sendRequest("ssap://com.webos.service.ime/sendEnterKey")
    }

    fun deleteCharacters(count: Int = 1) {
        sendRequest("ssap://com.webos.service.ime/deleteCharacters", JSONObject().put("count", count))
    }

    fun showToast(message: String) {
        sendRequest("ssap://system.notifications/createToast", JSONObject().put("message", message))
    }

    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    private fun createTrustAllClient(): OkHttpClient {
        val trustAllCerts = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
                override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            }
        )
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, trustAllCerts, SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    companion object {
        private val PERMISSIONS = listOf(
            "LAUNCH",
            "LAUNCH_WEBAPP",
            "APP_TO_APP",
            "CLOSE",
            "TEST_OPEN",
            "TEST_PROTECTED",
            "CONTROL_AUDIO",
            "CONTROL_DISPLAY",
            "CONTROL_INPUT_JOYSTICK",
            "CONTROL_INPUT_MEDIA_RECORDING",
            "CONTROL_INPUT_MEDIA_PLAYBACK",
            "CONTROL_INPUT_TV",
            "CONTROL_POWER",
            "READ_APP_STATUS",
            "READ_CURRENT_CHANNEL",
            "READ_INPUT_DEVICE_LIST",
            "READ_NETWORK_STATE",
            "READ_RUNNING_APPS",
            "READ_TV_CHANNEL_LIST",
            "WRITE_NOTIFICATION_TOAST",
            "READ_POWER_STATE",
            "READ_COUNTRY_INFO",
            "CONTROL_MOUSE_AND_KEYBOARD",
            "READ_INSTALLED_APPS"
        )

        private const val SIGNATURE =
            "eyJhbGdvcml0aG0iOiJSU0EtU0hBMjU2Iiwia2V5SWQiOiJ0ZXN0LXNpZ25pbmctY2VydCJ9"
    }
}
