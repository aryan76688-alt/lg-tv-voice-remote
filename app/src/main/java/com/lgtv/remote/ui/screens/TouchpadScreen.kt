package com.lgtv.remote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.lgtv.remote.ui.theme.LgAccent
import com.lgtv.remote.ui.theme.SurfaceButton
import com.lgtv.remote.ui.theme.SurfaceDark
import com.lgtv.remote.ui.theme.SurfaceElevated
import com.lgtv.remote.ui.theme.TextSecondary

@Composable
fun TouchpadScreen(
    onMoveCursor: (Float, Float) -> Unit,
    onClickCursor: () -> Unit,
    onScrollCursor: (Float, Float) -> Unit,
    onSendText: (String, Boolean) -> Unit,
    onDeleteChar: () -> Unit,
    onEnterKey: () -> Unit
) {
    var keyboardText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 70.dp)
    ) {
        // Magic Remote Cursor Touchpad
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(SurfaceElevated)
                .border(1.dp, SurfaceButton, RoundedCornerShape(24.dp))
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onClickCursor() })
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onMoveCursor(dragAmount.x * 1.35f, dragAmount.y * 1.35f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = "Touchpad",
                    tint = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Magic Cursor Touchpad",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Drag to move pointer • Tap to click",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Scroll & Click bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onScrollCursor(0f, 120f) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Scroll Up")
            }
            Button(
                onClick = onClickCursor,
                colors = ButtonDefaults.buttonColors(containerColor = LgAccent),
                modifier = Modifier.weight(1f)
            ) {
                Text("Click")
            }
            OutlinedButton(
                onClick = { onScrollCursor(0f, -120f) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Scroll Down")
            }
        }

        Spacer(Modifier.height(14.dp))

        // TV Keyboard Input Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceDark)
                .padding(14.dp)
        ) {
            Text(
                text = "TV On-Screen Keyboard",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = keyboardText,
                onValueChange = { keyboardText = it },
                placeholder = { Text("Type text to send to TV search box...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (keyboardText.isNotBlank()) {
                            onSendText(keyboardText, true)
                            keyboardText = ""
                        }
                    }
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (keyboardText.isNotBlank()) {
                                onSendText(keyboardText, true)
                                keyboardText = ""
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send text")
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDeleteChar,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Backspace")
                }
                OutlinedButton(
                    onClick = onEnterKey,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardReturn, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Enter / Search")
                }
            }
        }
    }
}
