package com.mediabrowser.mobile.ui.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediabrowser.core.remote.RemoteConnectionState
import com.mediabrowser.core.remote.protocol.DpadKey
import com.mediabrowser.core.remote.protocol.InputTarget
import com.mediabrowser.core.remote.protocol.TvStatePayload
import com.mediabrowser.core.theme.MediaColors

@Composable
fun MobileRemoteScreen(
    connectionState: RemoteConnectionState,
    tvState: TvStatePayload?,
    onDpad: (DpadKey) -> Unit,
    onSendText: (text: String, target: InputTarget) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var sendToAddressBar by remember { mutableStateOf(true) }
    val isConnected = connectionState is RemoteConnectionState.Connected

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MediaColors.BgOled)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MediaColors.SurfaceElevated),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = when (connectionState) {
                        is RemoteConnectionState.Connected -> "Verbunden mit ${connectionState.tvName}"
                        is RemoteConnectionState.Connecting -> "Verbinde..."
                        is RemoteConnectionState.Error -> "Fehler: ${connectionState.message}"
                        RemoteConnectionState.Disconnected -> "Nicht mit Fire TV gekoppelt"
                    },
                    color = if (isConnected) MediaColors.StatusConnected else MediaColors.TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                if (tvState != null && tvState.currentUrl.isNotBlank()) {
                    Text(
                        text = tvState.pageTitle.ifBlank { tvState.currentUrl },
                        color = MediaColors.TextPrimary,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = sendToAddressBar,
                    onClick = { sendToAddressBar = true },
                    label = { Text("TV-Adressleiste") }
                )
                FilterChip(
                    selected = !sendToAddressBar,
                    onClick = { sendToAddressBar = false },
                    label = { Text("Web-Suchfeld") }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(if (sendToAddressBar) "URL an TV senden..." else "Suchbegriff tippen...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    enabled = isConnected && inputText.isNotBlank(),
                    onClick = {
                        onSendText(
                            inputText,
                            if (sendToAddressBar) InputTarget.ADDRESS_BAR else InputTarget.ACTIVE_FIELD
                        )
                        inputText = ""
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Senden", tint = MediaColors.FocusRing)
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DpadButton(enabled = isConnected, onClick = { onDpad(DpadKey.UP) }) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Hoch")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                DpadButton(enabled = isConnected, onClick = { onDpad(DpadKey.LEFT) }) {
                    Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Links")
                }
                Button(
                    enabled = isConnected,
                    onClick = { onDpad(DpadKey.OK) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MediaColors.Primary),
                    modifier = Modifier.size(76.dp)
                ) {
                    Text("OK", color = Color.White, fontWeight = FontWeight.Bold)
                }
                DpadButton(enabled = isConnected, onClick = { onDpad(DpadKey.RIGHT) }) {
                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Rechts")
                }
            }
            DpadButton(enabled = isConnected, onClick = { onDpad(DpadKey.DOWN) }) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Runter")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(enabled = isConnected, onClick = { onDpad(DpadKey.BACK) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
            }
            IconButton(enabled = isConnected, onClick = { onDpad(DpadKey.HOME) }) {
                Icon(Icons.Default.Home, contentDescription = "Home")
            }
            IconButton(enabled = isConnected, onClick = { onDpad(DpadKey.REWIND) }) {
                Icon(Icons.Default.FastRewind, contentDescription = "-10s")
            }
            IconButton(enabled = isConnected, onClick = { onDpad(DpadKey.PLAY_PAUSE) }) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Play/Pause")
            }
            IconButton(enabled = isConnected, onClick = { onDpad(DpadKey.FAST_FORWARD) }) {
                Icon(Icons.Default.FastForward, contentDescription = "+10s")
            }
        }
    }
}

@Composable
private fun DpadButton(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    FilledTonalIconButton(
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier.size(64.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MediaColors.SurfaceElevated,
            contentColor = MediaColors.TextPrimary
        ),
        content = content
    )
}
