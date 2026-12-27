package com.lgtv.remote

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lgtv.remote.data.ConnectionState
import com.lgtv.remote.ui.components.VoiceAssistantSheet
import com.lgtv.remote.ui.screens.AppsInputsScreen
import com.lgtv.remote.ui.screens.DevicesScreen
import com.lgtv.remote.ui.screens.RemoteScreen
import com.lgtv.remote.ui.screens.TouchpadScreen
import com.lgtv.remote.ui.theme.BgDark
import com.lgtv.remote.ui.theme.LgAccent
import com.lgtv.remote.ui.theme.LgRemoteTheme
import com.lgtv.remote.ui.theme.StatusAmber
import com.lgtv.remote.ui.theme.StatusGreen
import com.lgtv.remote.ui.theme.StatusRed
import com.lgtv.remote.ui.theme.SurfaceButton
import com.lgtv.remote.ui.theme.SurfaceDark
import com.lgtv.remote.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {

    private val viewModel: RemoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LgRemoteTheme {
                LgTvRemoteApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun LgTvRemoteApp(viewModel: RemoteViewModel) {
    val context = LocalContext.current
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val tvStatus by viewModel.tvStatus.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val inputs by viewModel.inputs.collectAsStateWithLifecycle()
    val savedTvs by viewModel.savedTvs.collectAsStateWithLifecycle()
    val discoveredTvs by viewModel.discoveredTvs.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val activeTv by viewModel.activeTv.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val speechFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                viewModel.executeVoiceTranscript(spoken)
            }
        }
    }

    fun triggerVoiceCapture() {
        if (viewModel.isSpeechAvailable()) {
            viewModel.startVoiceListening()
        } else {
            runCatching {
                speechFallbackLauncher.launch(viewModel.createSpeechFallbackIntent())
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        showVoiceSheet = true
        if (granted) {
            triggerVoiceCapture()
        }
    }

    fun openVoiceAssistantAndListen() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showVoiceSheet = true
            triggerVoiceCapture()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        containerColor = BgDark,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopTvHeader(
                tvName = activeTv?.name ?: "No LG TV selected",
                connectionState = connectionState,
                volume = tvStatus.volume,
                muted = tvStatus.muted,
                onPowerClick = { viewModel.togglePower() }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { openVoiceAssistantAndListen() },
                containerColor = LgAccent,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.Mic, contentDescription = "Voice Assistant") },
                text = { Text(if (voiceState.isListening) "Listening..." else "Voice") }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = SurfaceDark) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.SettingsRemote, contentDescription = "Remote") },
                    label = { Text("Remote") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.TouchApp, contentDescription = "Touchpad") },
                    label = { Text("Touchpad") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Apps, contentDescription = "Apps") },
                    label = { Text("Apps") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Devices, contentDescription = "Devices") },
                    label = { Text("Devices") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> RemoteScreen(
                    tvStatus = tvStatus,
                    onButton = viewModel::sendButton,
                    onVolumeUp = viewModel::volumeUp,
                    onVolumeDown = viewModel::volumeDown,
                    onSetVolume = viewModel::setVolume,
                    onToggleMute = viewModel::toggleMute,
                    onChannelUp = viewModel::channelUp,
                    onChannelDown = viewModel::channelDown,
                    onPlay = viewModel::play,
                    onPause = viewModel::pause,
                    onStop = viewModel::stop,
                    onRewind = viewModel::rewind,
                    onFastForward = viewModel::fastForward
                )
                1 -> TouchpadScreen(
                    onMoveCursor = viewModel::moveCursor,
                    onClickCursor = viewModel::clickCursor,
                    onScrollCursor = viewModel::scrollCursor,
                    onSendText = viewModel::insertText,
                    onDeleteChar = viewModel::deleteText,
                    onEnterKey = viewModel::sendEnterKey
                )
                2 -> AppsInputsScreen(
                    apps = apps,
                    inputs = inputs,
                    currentAppId = tvStatus.currentAppId,
                    isConnected = connectionState is ConnectionState.Connected,
                    onLaunchApp = viewModel::launchApp,
                    onSwitchInput = viewModel::switchInput,
                    onRefresh = viewModel::refreshTvMetadata
                )
                3 -> DevicesScreen(
                    connectionState = connectionState,
                    savedTvs = savedTvs,
                    discoveredTvs = discoveredTvs,
                    isScanning = isScanning,
                    onScan = viewModel::scanForTvs,
                    onConnectDiscovered = viewModel::connectToDiscoveredTv,
                    onConnectSaved = viewModel::connectToSavedTv,
                    onConnectManual = viewModel::connectToManualIp,
                    onWakeTv = viewModel::wakeTv,
                    onUpdateMac = viewModel::updateSavedTvMac,
                    onRemoveSaved = viewModel::removeSavedTv
                )
            }
        }
    }

    if (showVoiceSheet) {
        VoiceAssistantSheet(
            voiceState = voiceState,
            onDismiss = {
                viewModel.stopVoiceListening()
                viewModel.clearVoiceError()
                showVoiceSheet = false
            },
            onStartListening = { triggerVoiceCapture() },
            onStopListening = { viewModel.stopVoiceListening() },
            onSubmitTextCommand = { cmd -> viewModel.executeVoiceTranscript(cmd) },
            onToggleTts = { enabled -> viewModel.setVoiceTtsEnabled(enabled) }
        )
    }
}

@Composable
private fun TopTvHeader(
    tvName: String,
    connectionState: ConnectionState,
    volume: Int,
    muted: Boolean,
    onPowerClick: () -> Unit
) {
    val (dotColor, statusText) = when (connectionState) {
        is ConnectionState.Connected -> StatusGreen to "Connected • ${connectionState.ip}"
        is ConnectionState.Connecting -> StatusAmber to "Connecting to ${connectionState.ip}..."
        is ConnectionState.WaitingForPairing -> StatusAmber to "Accept pairing prompt on TV"
        is ConnectionState.Error -> StatusRed to connectionState.message
        ConnectionState.Disconnected -> TextSecondary to "Offline (tap Power to Wake TV)"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceDark)
            .padding(start = 16.dp, end = 12.dp, top = 38.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tvName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = dotColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (connectionState is ConnectionState.Connected) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceButton)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (muted) "Muted" else "Vol $volume",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Spacer(Modifier.width(6.dp))
        }
        IconButton(onClick = onPowerClick) {
            Icon(
                imageVector = Icons.Default.PowerSettingsNew,
                contentDescription = "Power TV",
                tint = if (connectionState is ConnectionState.Connected) LgAccent else StatusGreen
            )
        }
    }
}
