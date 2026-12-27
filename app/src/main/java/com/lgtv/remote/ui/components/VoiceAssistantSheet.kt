package com.lgtv.remote.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.lgtv.remote.ui.theme.LgAccent
import com.lgtv.remote.ui.theme.LgAccentSoft
import com.lgtv.remote.ui.theme.StatusGreen
import com.lgtv.remote.ui.theme.StatusRed
import com.lgtv.remote.ui.theme.SurfaceButton
import com.lgtv.remote.ui.theme.SurfaceElevated
import com.lgtv.remote.ui.theme.TextSecondary
import com.lgtv.remote.voice.VoiceUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceAssistantSheet(
    voiceState: VoiceUiState,
    onDismiss: () -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onToggleTts: (Boolean) -> Unit
) {
    var manualCommand by remember { mutableStateOf("") }
    val normalizedRms = ((voiceState.rmsDb.coerceIn(0f, 12f)) / 12f)
    val pulseScale by animateFloatAsState(
        targetValue = if (voiceState.isListening) 1f + normalizedRms * 0.35f else 1f,
        label = "micPulse"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "TV Voice Assistant",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Runs directly on your phone — no server needed",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Voice reply", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(Modifier.width(6.dp))
                    Switch(
                        checked = voiceState.ttsEnabled,
                        onCheckedChange = onToggleTts
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(110.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(if (voiceState.isListening) LgAccentSoft else Color.Transparent)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .background(if (voiceState.isListening) LgAccent else SurfaceButton)
                        .clickable {
                            if (voiceState.isListening) onStopListening() else onStartListening()
                        }
                ) {
                    Icon(
                        imageVector = if (voiceState.isListening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Voice Mic",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = when {
                    voiceState.isListening && voiceState.partialText.isNotBlank() -> "\"${voiceState.partialText}\""
                    voiceState.isListening -> "Listening... speak a TV command"
                    else -> "Tap the mic to speak"
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )

            if (!voiceState.error.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = voiceState.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusRed
                )
            }

            if (voiceState.lastActionSummary.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceButton)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = StatusGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        if (voiceState.lastTranscript.isNotBlank()) {
                            Text(
                                text = "You: \"${voiceState.lastTranscript}\"",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = voiceState.lastActionSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = manualCommand,
                onValueChange = { manualCommand = it },
                placeholder = { Text("Or type a command (e.g. Volume 20, HDMI 1)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (manualCommand.isNotBlank()) {
                            onSubmitTextCommand(manualCommand)
                            manualCommand = ""
                        }
                    }
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (manualCommand.isNotBlank()) {
                                onSubmitTextCommand(manualCommand)
                                manualCommand = ""
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Run command")
                    }
                }
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = "Try saying or tapping:",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(Modifier.height(8.dp))

            val examples = listOf(
                "Volume up",
                "Volume 15",
                "Mute",
                "Pause",
                "Go home",
                "HDMI 1",
                "Channel up",
                "Turn off TV"
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                examples.forEach { sample ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(SurfaceButton)
                            .clickable { onSubmitTextCommand(sample) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(sample, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
