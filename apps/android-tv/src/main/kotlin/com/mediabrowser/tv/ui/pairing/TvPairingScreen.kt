package com.mediabrowser.tv.ui.pairing

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.mediabrowser.core.remote.LanDiscovery
import com.mediabrowser.core.remote.PairingStore
import com.mediabrowser.core.remote.protocol.PairingUri
import com.mediabrowser.core.theme.MediaColors
import kotlinx.coroutines.delay

@Composable
fun TvPairingScreen(
    pairingStore: PairingStore,
    tvName: String,
    port: Int,
    connectedRemotes: Int,
    onBack: () -> Unit
) {
    val localIp = remember { LanDiscovery.getLocalIpv4Address() }
    var activeCode by remember { mutableStateOf(pairingStore.generateNewPairingCode()) }
    var remainingSeconds by remember { mutableIntStateOf(180) }

    LaunchedEffect(activeCode) {
        while (true) {
            val left = ((activeCode.expiresAtMillis - System.currentTimeMillis()) / 1000L).toInt()
            if (left <= 0) {
                activeCode = pairingStore.generateNewPairingCode()
            } else {
                remainingSeconds = left
            }
            delay(1000L)
        }
    }

    val qrUri = remember(localIp, port, activeCode.code) {
        PairingUri(ip = localIp, port = port, code = activeCode.code, name = tvName).toUriString()
    }
    val qrBitmap = remember(qrUri) { generateQrBitmap(qrUri, 360) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MediaColors.BgOled)
            .padding(56.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .background(Color.White, RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "Pairing QR-Code",
                modifier = Modifier.size(260.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Smartphone koppeln",
                color = MediaColors.TextPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Scanne den QR-Code in der Mobile-App oder gib diesen 6-stelligen Code ein:",
                color = MediaColors.TextSecondary,
                fontSize = 16.sp
            )

            Text(
                text = activeCode.code.chunked(3).joinToString(" "),
                color = MediaColors.FocusRing,
                fontSize = 52.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )

            Text(
                text = "LAN: $localIp:$port  •  Gültig noch ${remainingSeconds}s",
                color = MediaColors.TextSecondary,
                fontSize = 14.sp
            )

            if (connectedRemotes > 0) {
                Text(
                    text = "Verbunden ($connectedRemotes Remote aktiv)",
                    color = MediaColors.StatusConnected,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = MediaColors.Primary)
            ) {
                Text("Zurück zur Startseite", color = Color.White)
            }
        }
    }
}

private fun generateQrBitmap(content: String, sizePx: Int): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
    for (x in 0 until sizePx) {
        for (y in 0 until sizePx) {
            bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
    return bitmap
}
