package com.mediabrowser.tv.ui.browser

import android.annotation.SuppressLint
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.mediabrowser.core.browser.AdBlockEngine
import com.mediabrowser.core.browser.MediaWebChromeClient
import com.mediabrowser.core.browser.MediaWebViewClient
import com.mediabrowser.core.browser.SpatialNavBridge
import com.mediabrowser.core.remote.RemoteCommand
import com.mediabrowser.core.remote.protocol.DpadKey
import com.mediabrowser.core.remote.protocol.InputTarget
import com.mediabrowser.core.theme.MediaColors
import kotlinx.coroutines.flow.SharedFlow

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TvBrowserScreen(
    url: String,
    dpadEvents: SharedFlow<DpadKey>,
    remoteCommands: SharedFlow<RemoteCommand>,
    onExitBrowser: () -> Unit,
    onTvStateUpdated: (url: String, title: String, fullscreen: Boolean, playing: Boolean, inputFocused: Boolean) -> Unit
) {
    val adBlockEngine = remember { AdBlockEngine() }
    var blockedCount by remember { mutableIntStateOf(0) }
    var currentUrl by remember { mutableStateOf(url) }
    var currentTitle by remember { mutableStateOf("") }
    var isFullscreen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var inputFocused by remember { mutableStateOf(false) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var fullscreenContainer by remember { mutableStateOf<FrameLayout?>(null) }
    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val spatialNavBridge = remember {
        SpatialNavBridge { focusedInput, playing ->
            inputFocused = focusedInput
            isPlaying = playing
            onTvStateUpdated(currentUrl, currentTitle, isFullscreen, playing, focusedInput)
        }
    }

    LaunchedEffect(url) {
        if (url != currentUrl) {
            currentUrl = url
            webViewRef?.loadUrl(url)
        }
    }

    LaunchedEffect(Unit) {
        dpadEvents.collect { key ->
            val wv = webViewRef ?: return@collect
            when {
                key == DpadKey.BACK && isFullscreen -> {
                    customViewCallback?.onCustomViewHidden()
                }
                key == DpadKey.BACK -> {
                    if (wv.canGoBack()) wv.goBack() else onExitBrowser()
                }
                isFullscreen && key == DpadKey.OK -> {
                    spatialNavBridge.dispatchDpad(wv, DpadKey.PLAY_PAUSE)
                }
                isFullscreen && key == DpadKey.LEFT -> {
                    spatialNavBridge.dispatchDpad(wv, DpadKey.REWIND)
                }
                isFullscreen && key == DpadKey.RIGHT -> {
                    spatialNavBridge.dispatchDpad(wv, DpadKey.FAST_FORWARD)
                }
                else -> spatialNavBridge.dispatchDpad(wv, key)
            }
        }
    }

    LaunchedEffect(Unit) {
        remoteCommands.collect { cmd ->
            if (cmd is RemoteCommand.Text && cmd.payload.target == InputTarget.ACTIVE_FIELD) {
                webViewRef?.let { wv ->
                    spatialNavBridge.injectTextIntoFocusedField(
                        webView = wv,
                        text = cmd.payload.text,
                        mode = cmd.payload.mode,
                        submit = cmd.payload.submit
                    )
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MediaColors.BgOled)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        setSupportMultipleWindows(true)
                        javaScriptCanOpenWindowsAutomatically = false
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }
                    addJavascriptInterface(spatialNavBridge, SpatialNavBridge.JS_INTERFACE_NAME)
                    webViewClient = MediaWebViewClient(
                        adBlockEngine = adBlockEngine,
                        spatialNavBridge = spatialNavBridge,
                        onPageUpdated = { loadedUrl, title ->
                            currentUrl = loadedUrl
                            currentTitle = title.orEmpty()
                            onTvStateUpdated(currentUrl, currentTitle, isFullscreen, isPlaying, inputFocused)
                        },
                        onBlockedEvent = { count -> blockedCount = count }
                    )
                    webChromeClient = MediaWebChromeClient(
                        onEnterFullscreen = { view, callback ->
                            customView = view
                            customViewCallback = callback
                            isFullscreen = true
                            fullscreenContainer?.apply {
                                removeAllViews()
                                addView(
                                    view,
                                    ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                                visibility = View.VISIBLE
                            }
                            onTvStateUpdated(currentUrl, currentTitle, true, isPlaying, inputFocused)
                        },
                        onExitFullscreen = {
                            fullscreenContainer?.removeAllViews()
                            fullscreenContainer?.visibility = View.GONE
                            customView = null
                            customViewCallback = null
                            isFullscreen = false
                            onTvStateUpdated(currentUrl, currentTitle, false, isPlaying, inputFocused)
                        },
                        onTitleChanged = { title -> currentTitle = title }
                    )
                    loadUrl(url)
                    webViewRef = this
                }
            }
        )

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    visibility = View.GONE
                    fullscreenContainer = this
                }
            }
        )

        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .background(MediaColors.Surface.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Geblockt: $blockedCount",
                    color = MediaColors.FocusRing,
                    fontSize = 12.sp
                )
            }
        }
    }
}
