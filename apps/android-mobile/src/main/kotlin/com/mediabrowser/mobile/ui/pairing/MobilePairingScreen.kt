package com.mediabrowser.mobile.ui.pairing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediabrowser.core.remote.DiscoveredTv
import com.mediabrowser.core.remote.RemoteConnectionState
import com.mediabrowser.core.remote.TvWebSocketServer
import com.mediabrowser.core.remote.protocol.PairingUri
import com.mediabrowser.core.theme.MediaColors

@Composable
fun MobilePairingScreen(
    connectionState: RemoteConnectionState,
    discoveredTvs: List<DiscoveredTv>,
    onConnect: (host: String, port: Int, code: String?, tvName: String) -> Unit,
    onDisconnect: () -> Unit
) {
    var hostIp by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf(TvWebSocketServer.DEFAULT_PORT.toString()) }
    var pairingCode by remember { mutableStateOf("") }
    var qrUriInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MediaColors.BgOled)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Fire TV koppeln",
            color = MediaColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        if (discoveredTvs.isNotEmpty()) {
            Text("Gefundene TVs im LAN:", color = MediaColors.TextSecondary, fontSize = 14.sp)
            LazyColumn(
                modifier = Modifier.heightIn(max = 140.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(discoveredTvs, key = { it.host }) { tv ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MediaColors.SurfaceElevated),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                hostIp = tv.host
                                portText = tv.port.toString()
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(tv.name, color = MediaColors.TextPrimary, fontWeight = FontWeight.Medium)
                            Text("${tv.host}:${tv.port}", color = MediaColors.FocusRing, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = hostIp,
            onValueChange = { hostIp = it },
            label = { Text("TV IP-Adresse") },
            placeholder = { Text("z. B. 192.168.1.42") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = pairingCode,
            onValueChange = { if (it.length <= 6) pairingCode = it.filter(Char::isDigit) },
            label = { Text("6-stelliger Pairing-Code (leer lassen für Re-Connect)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    val port = portText.toIntOrNull() ?: TvWebSocketServer.DEFAULT_PORT
                    onConnect(hostIp.trim(), port, pairingCode.ifBlank { null }, "Fire TV")
                },
                enabled = hostIp.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MediaColors.Primary),
                modifier = Modifier.weight(1f)
            ) {
                Text("Verbinden", color = Color.White)
            }

            if (connectionState is RemoteConnectionState.Connected) {
                OutlinedButton(onClick = onDisconnect) {
                    Text("Trennen")
                }
            }
        }

        OutlinedTextField(
            value = qrUriInput,
            onValueChange = { value ->
                qrUriInput = value
                PairingUri.parse(value)?.let { parsed ->
                    hostIp = parsed.ip
                    portText = parsed.port.toString()
                    pairingCode = parsed.code
                    onConnect(parsed.ip, parsed.port, parsed.code, parsed.name)
                }
            },
            label = { Text("QR-Pairing-URI (mbpair://v1?...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
