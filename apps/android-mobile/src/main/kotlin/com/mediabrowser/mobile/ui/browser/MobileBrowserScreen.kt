package com.mediabrowser.mobile.ui.browser

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mediabrowser.core.browser.AdBlockEngine
import com.mediabrowser.core.browser.MediaWebChromeClient
import com.mediabrowser.core.browser.MediaWebViewClient
import com.mediabrowser.core.remote.RemoteConnectionState
import com.mediabrowser.core.theme.MediaColors

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MobileBrowserScreen(
    connectionState: RemoteConnectionState,
    onPushUrlToTv: (url: String, title: String?) -> Unit
) {
    val adBlockEngine = remember { AdBlockEngine() }
    var addressText by remember { mutableStateOf("https://www.ardmediathek.de") }
    var currentTitle by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(MediaColors.BgOled)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MediaColors.Surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = addressText,
                onValueChange = { addressText = it },
                singleLine = true,
                placeholder = { Text("URL oder Suche...") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    val target = normalizeUrl(addressText)
                    addressText = target
                    webViewRef?.loadUrl(target)
                }),
                modifier = Modifier.weight(1f)
            )

            FilledTonalIconButton(
                onClick = { onPushUrlToTv(normalizeUrl(addressText), currentTitle) },
                enabled = connectionState is RemoteConnectionState.Connected
            ) {
                Icon(
                    imageVector = Icons.Default.Cast,
                    contentDescription = "Link an TV senden",
                    tint = if (connectionState is RemoteConnectionState.Connected) {
                        MediaColors.FocusRing
                    } else {
                        MediaColors.TextSecondary
                    }
                )
            }
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.setSupportMultipleWindows(true)
                    webViewClient = MediaWebViewClient(
                        adBlockEngine = adBlockEngine,
                        onPageUpdated = { url, title ->
                            addressText = url
                            currentTitle = title.orEmpty()
                        }
                    )
                    webChromeClient = MediaWebChromeClient(
                        onEnterFullscreen = { _, _ -> },
                        onExitFullscreen = {}
                    )
                    loadUrl(addressText)
                    webViewRef = this
                }
            }
        )
    }
}

private fun normalizeUrl(input: String): String {
    val trimmed = input.trim()
    return when {
        trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
        trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
        else -> "https://duckduckgo.com/?q=${trimmed.replace(" ", "+")}"
    }
}
