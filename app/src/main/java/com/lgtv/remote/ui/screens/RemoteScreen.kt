package com.lgtv.remote.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lgtv.remote.data.TvStatus
import com.lgtv.remote.ui.theme.LgAccent
import com.lgtv.remote.ui.theme.SurfaceButton
import com.lgtv.remote.ui.theme.SurfaceDark
import com.lgtv.remote.ui.theme.SurfaceElevated
import com.lgtv.remote.ui.theme.TextSecondary

@Composable
fun RemoteScreen(
    tvStatus: TvStatus,
    onButton: (String) -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onSetVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onChannelUp: () -> Unit,
    onChannelDown: UnitAction,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onRewind: () -> Unit,
    onFastForward: () -> Unit
) {
    val view = LocalView.current
    fun haptic() = view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)

    var showNumpad by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Quick action row: Back, Home, Settings, Menu, Numpad
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SmallRoundAction(Icons.AutoMirrored.Filled.ArrowBack, "Back") {
                haptic(); onButton("BACK")
            }
            SmallRoundAction(Icons.Default.Home, "Home") {
                haptic(); onButton("HOME")
            }
            SmallRoundAction(Icons.Default.Settings, "Settings") {
                haptic(); onButton("MENU")
            }
            SmallRoundAction(Icons.Default.Info, "Info") {
                haptic(); onButton("INFO")
            }
            SmallRoundAction(
                icon = Icons.Default.Dialpad,
                label = "123",
                active = showNumpad
            ) {
                haptic(); showNumpad = !showNumpad
            }
        }

        Spacer(Modifier.height(16.dp))

        if (showNumpad) {
            NumberPadGrid(
                onDigit = { digit -> haptic(); onButton(digit) },
                onExit = { haptic(); onButton("EXIT") }
            )
        } else {
            // Circular D-Pad
            DPadCluster(
                onUp = { haptic(); onButton("UP") },
                onDown = { haptic(); onButton("DOWN") },
                onLeft = { haptic(); onButton("LEFT") },
                onRight = { haptic(); onButton("RIGHT") },
                onOk = { haptic(); onButton("ENTER") }
            )
        }

        Spacer(Modifier.height(18.dp))

        // Volume Rocker + Mute + Channel Rocker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RockerPill(
                title = "VOL",
                onTop = { haptic(); onVolumeUp() },
                onBottom = { haptic(); onVolumeDown() }
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(if (tvStatus.muted) LgAccent else SurfaceButton)
                        .clickable { haptic(); onToggleMute() }
                ) {
                    Icon(
                        imageVector = if (tvStatus.muted) {
                            Icons.AutoMirrored.Filled.VolumeOff
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = "Mute",
                        tint = Color.White
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (tvStatus.muted) "Muted" else "Mute",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            RockerPill(
                title = "CH",
                onTop = { haptic(); onChannelUp() },
                onBottom = { haptic(); onChannelDown() }
            )
        }

        Spacer(Modifier.height(14.dp))

        // Direct Volume Slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceDark)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Volume", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Text(
                    text = if (tvStatus.muted) "Muted (${tvStatus.volume})" else "${tvStatus.volume}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Slider(
                value = tvStatus.volume.toFloat(),
                onValueChange = { onSetVolume(it.toInt()) },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = LgAccent,
                    activeTrackColor = LgAccent
                )
            )
        }

        Spacer(Modifier.height(14.dp))

        // Media Playback Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceDark)
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MediaButton(Icons.Default.FastRewind, "Rewind") { haptic(); onRewind() }
            MediaButton(Icons.Default.PlayArrow, "Play") { haptic(); onPlay() }
            MediaButton(Icons.Default.Pause, "Pause") { haptic(); onPause() }
            MediaButton(Icons.Default.Stop, "Stop") { haptic(); onStop() }
            MediaButton(Icons.Default.FastForward, "Forward") { haptic(); onFastForward() }
        }

        Spacer(Modifier.height(12.dp))

        // Color shortcut buttons (Red / Green / Yellow / Blue) used in many LG TV menus
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ColorDotButton(Color(0xFFEF4444), "RED") { haptic(); onButton("RED") }
            ColorDotButton(Color(0xFF22C55E), "GREEN") { haptic(); onButton("GREEN") }
            ColorDotButton(Color(0xFFEAB308), "YELLOW") { haptic(); onButton("YELLOW") }
            ColorDotButton(Color(0xFF3B82F6), "BLUE") { haptic(); onButton("BLUE") }
        }

        Spacer(Modifier.height(76.dp))
    }
}

typealias UnitAction = () -> Unit

@Composable
private fun SmallRoundAction(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(if (active) LgAccent else SurfaceButton)
                .clickable(onClick = onClick)
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun DPadCluster(
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onOk: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(224.dp)
            .clip(CircleShape)
            .background(SurfaceElevated)
    ) {
        // Up
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .size(64.dp)
                .clip(CircleShape)
                .clickable(onClick = onUp)
        ) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Up", modifier = Modifier.size(34.dp))
        }
        // Down
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .size(64.dp)
                .clip(CircleShape)
                .clickable(onClick = onDown)
        ) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Down", modifier = Modifier.size(34.dp))
        }
        // Left
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp)
                .size(64.dp)
                .clip(CircleShape)
                .clickable(onClick = onLeft)
        ) {
            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Left", modifier = Modifier.size(34.dp))
        }
        // Right
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
                .size(64.dp)
                .clip(CircleShape)
                .clickable(onClick = onRight)
        ) {
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Right", modifier = Modifier.size(34.dp))
        }
        // Center OK
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(LgAccent)
                .clickable(onClick = onOk)
        ) {
            Text(
                text = "OK",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun NumberPadGrid(
    onDigit: (String) -> Unit,
    onExit: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("EXIT", "0", "MENU")
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceElevated)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { label ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceButton)
                            .clickable {
                                if (label == "EXIT") onExit() else onDigit(label)
                            }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RockerPill(
    title: String,
    onTop: () -> Unit,
    onBottom: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(42.dp))
            .background(SurfaceElevated),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clickable(onClick = onTop)
        ) {
            Text("+", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Text(title, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clickable(onClick = onBottom)
        ) {
            Text("-", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MediaButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(SurfaceButton)
            .clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White)
    }
}

@Composable
private fun ColorDotButton(color: Color, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(62.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(color.copy(alpha = 0.85f))
            .clickable(onClick = onClick)
    )
}
