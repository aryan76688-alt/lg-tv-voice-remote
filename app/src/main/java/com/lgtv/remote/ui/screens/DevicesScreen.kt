package com.lgtv.remote.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lgtv.remote.data.ConnectionState
import com.lgtv.remote.data.DiscoveredTv
import com.lgtv.remote.data.SavedTv
import com.lgtv.remote.ui.theme.LgAccent
import com.lgtv.remote.ui.theme.StatusGreen
import com.lgtv.remote.ui.theme.SurfaceButton
import com.lgtv.remote.ui.theme.SurfaceDark
import com.lgtv.remote.ui.theme.SurfaceElevated
import com.lgtv.remote.ui.theme.TextSecondary

@Composable
fun DevicesScreen(
    connectionState: ConnectionState,
    savedTvs: List<SavedTv>,
    discoveredTvs: List<DiscoveredTv>,
    isScanning: Boolean,
    onScan: () -> Unit,
    onConnectDiscovered: (DiscoveredTv) -> Unit,
    onConnectSaved: (SavedTv) -> Unit,
    onConnectManual: (ip: String, name: String, mac: String) -> Unit,
    onWakeTv: () -> Unit,
    onUpdateMac: (ip: String, mac: String) -> Unit,
    onRemoveSaved: (ip: String) -> Unit
) {
    var manualIp by remember { mutableStateOf("") }
    var manualName by remember { mutableStateOf("") }
    var manualMac by remember { mutableStateOf("") }
    var editingMacForTv by remember { mutableStateOf<SavedTv?>(null) }
    var macInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Connect LG Smart TV",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Direct Wi-Fi connection (no server required)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Button(
                    onClick = onScan,
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = LgAccent)
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Scanning")
                    } else {
                        Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Wi-Fi")
                    }
                }
            }
        }

        if (discoveredTvs.isNotEmpty()) {
            item {
                Text(
                    text = "Found on Wi-Fi",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
            }
            items(discoveredTvs, key = { it.ip }) { tv ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceElevated)
                        .clickable { onConnectDiscovered(tv) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Tv, contentDescription = null, tint = LgAccent)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tv.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = buildString {
                                append(tv.ip)
                                if (tv.modelName.isNotBlank()) append(" • ${tv.modelName}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Text("Pair", color = LgAccent, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (savedTvs.isNotEmpty()) {
            item {
                Text(
                    text = "Saved TVs",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
            }
            items(savedTvs, key = { it.ip }) { tv ->
                val isCurrentConnected =
                    connectionState is ConnectionState.Connected && connectionState.ip == tv.ip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isCurrentConnected) SurfaceButton else SurfaceDark)
                        .clickable { onConnectSaved(tv) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = null,
                        tint = if (isCurrentConnected) StatusGreen else TextSecondary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tv.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = buildString {
                                append(tv.ip)
                                if (tv.mac.isNotBlank()) append(" • MAC ${tv.mac}")
                                if (isCurrentConnected) append(" • Connected")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isCurrentConnected) StatusGreen else TextSecondary
                        )
                    }
                    IconButton(onClick = {
                        editingMacForTv = tv
                        macInput = tv.mac
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = "Set Wake-on-LAN MAC")
                    }
                    IconButton(onClick = { onRemoveSaved(tv.ip) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove TV")
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceDark)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Connect by IP Address",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = manualIp,
                    onValueChange = { manualIp = it },
                    label = { Text("TV IP Address (e.g. 192.168.1.45)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = manualName,
                    onValueChange = { manualName = it },
                    label = { Text("TV Name (optional, e.g. Living Room LG)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = manualMac,
                    onValueChange = { manualMac = it },
                    label = { Text("MAC Address for Power-On (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onConnectManual(manualIp, manualName, manualMac) },
                        colors = ButtonDefaults.buttonColors(containerColor = LgAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Connect")
                    }
                    OutlinedButton(
                        onClick = onWakeTv,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Wake TV")
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceElevated)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "First-Time LG TV Setup Checklist",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "1. Keep your phone and LG TV on the same Wi-Fi network.\n" +
                        "2. On the LG TV, enable: Settings -> General -> Devices -> External Devices -> LG Connect Apps.\n" +
                        "3. For Wake-on-LAN Power On, enable: Mobile TV On (Turn On via Wi-Fi) in TV Network settings.\n" +
                        "4. Tap Connect and accept the prompt on your TV screen once.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        item {
            Spacer(Modifier.height(74.dp))
        }
    }

    editingMacForTv?.let { tv ->
        AlertDialog(
            onDismissRequest = { editingMacForTv = null },
            title = { Text("Wake-on-LAN MAC Address") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your LG TV's Wi-Fi/LAN MAC address (found in TV Network Settings) so Power On & 'Turn on TV' voice command work.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = macInput,
                        onValueChange = { macInput = it },
                        label = { Text("AA:BB:CC:DD:EE:FF") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateMac(tv.ip, macInput)
                    editingMacForTv = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMacForTv = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
