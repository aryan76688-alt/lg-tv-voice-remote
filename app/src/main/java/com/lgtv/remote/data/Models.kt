package com.lgtv.remote.data

data class SavedTv(
    val id: String,
    val name: String,
    val ip: String,
    val mac: String = "",
    val clientKey: String = "",
    val useSsl: Boolean = false,
    val lastConnectedMs: Long = 0L
)

data class DiscoveredTv(
    val ip: String,
    val name: String,
    val modelName: String = "",
    val usn: String = "",
    val mac: String = ""
)

data class TvApp(
    val id: String,
    val title: String
)

data class TvInput(
    val id: String,
    val label: String,
    val connected: Boolean = false
)

sealed class ConnectionState {
    data object Disconnected : ConnectionState()
    data class Connecting(val ip: String) : ConnectionState()
    data class WaitingForPairing(val ip: String) : ConnectionState()
    data class Connected(val tvName: String, val ip: String) : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

data class TvStatus(
    val volume: Int = 0,
    val muted: Boolean = false,
    val currentAppId: String = "",
    val channelName: String = "",
    val channelNumber: String = ""
)
