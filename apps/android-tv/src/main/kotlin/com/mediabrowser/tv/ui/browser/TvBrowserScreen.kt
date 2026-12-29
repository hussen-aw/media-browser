package com.mediabrowser.tv.ui.browser

import android.annotation.SuppressLint
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import com.mediabrowser.core.browser.AdBlockEngine
import com.mediabrowser.core.browser.MediaWebChromeClient
import com.mediabrowser.core.browser.MediaWebViewClient
import com.mediabrowser.core.browser.SpatialNavBridge
import com.mediabrowser.core.browser.UrlNormalizer
import com.mediabrowser.core.remote.RemoteCommand
import com.mediabrowser.core.remote.protocol.DpadKey
import com.mediabrowser.core.remote.protocol.InputTarget
import com.mediabrowser.core.theme.MediaColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalTvMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TvBrowserScreen(
    url: String,
    isToolbarVisible: Boolean,
    onToolbarVisibleChange: (Boolean) -> Unit,
    useCustomSpatialNav: Boolean,
    onToggleCustomSpatialNav: () -> Unit,
    isBookmarked: (String) -> Boolean,
    onToggleBookmark: (title: String, url: String) -> Unit,
    dpadEvents: SharedFlow<DpadKey>,
    remoteCommands: SharedFlow<RemoteCommand>,
    onExitBrowser: () -> Unit,
    onTvStateUpdated: (url: String, title: String, fullscreen: Boolean, playing: Boolean, inputFocused: Boolean) -> Unit
) {
    val adBlockEngine = remember { AdBlockEngine() }
    var blockedCount by remember { mutableIntStateOf(0) }
    var currentUrl by remember { mutableStateOf(UrlNormalizer.normalize(url)) }
    var addressDraft by remember { mutableStateOf(UrlNormalizer.displayHost(currentUrl)) }
    var addressFocused by remember { mutableStateOf(false) }
    var currentTitle by remember { mutableStateOf("") }
    var isFullscreen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var inputFocused by remember { mutableStateOf(false) }
    var showMenuHint by remember { mutableStateOf(true) }
    var lastErrorBanner by remember { mutableStateOf<String?>(null) }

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

    LaunchedEffect(Unit) {
        delay(4500L)
        showMenuHint = false
    }

    // Sobald die Toolbar geschlossen wird, bekommt die WebView sofort den nativen D-Pad-Fokus zurück
    LaunchedEffect(isToolbarVisible, webViewRef) {
        if (!isToolbarVisible) {
            webViewRef?.requestFocus()
        }
    }

    // Wenn der Nutzer zwischen nativem TV-Modus und Fokus-Hilfe umschaltet
    LaunchedEffect(useCustomSpatialNav, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (useCustomSpatialNav) {
            spatialNavBridge.injectInto(wv)
        } else {
            // Entferne unseren blauen Fokus-Rahmen, falls er aktiv war
            wv.evaluateJavascript(
                "document.querySelectorAll('.__mb-focus').forEach(function(el){ el.classList.remove('__mb-focus'); });",
                null
            )
            wv.requestFocus()
        }
    }

    LaunchedEffect(url) {
        val normalized = UrlNormalizer.normalize(url)
        if (normalized != currentUrl) {
            lastErrorBanner = null
            currentUrl = normalized
            addressDraft = UrlNormalizer.displayHost(normalized)
            webViewRef?.loadUrl(normalized)
        }
    }

    val loadFromAddressBar = {
        if (addressDraft.isNotBlank()) {
            lastErrorBanner = null
            val target = UrlNormalizer.normalize(addressDraft)
            currentUrl = target
            addressDraft = UrlNormalizer.displayHost(target)
            webViewRef?.loadUrl(target)
            onToolbarVisibleChange(false)
        }
    }

    // D-Pad-Events (BACK, Handy-Remote oder optionaler Fokus-Hilfe-Modus)
    LaunchedEffect(useCustomSpatialNav) {
        dpadEvents.collect { key ->
            val wv = webViewRef ?: return@collect
            when {
                key == DpadKey.BACK && isFullscreen -> {
                    customViewCallback?.onCustomViewHidden()
                }
                key == DpadKey.BACK -> {
                    if (wv.canGoBack()) wv.goBack() else onExitBrowser()
                }
                !useCustomSpatialNav -> {
                    // Nativer TV-Modus: Remote-Befehle als echte Android-KeyEvents direkt an die WebView senden
                    val androidKey = key.toAndroidKeyCode()
                    if (androidKey != null) {
                        wv.requestFocus()
                        wv.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, androidKey))
                        wv.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, androidKey))
                    }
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
                    WebView.setWebContentsDebuggingEnabled(true)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    isFocusable = true
                    isFocusableInTouchMode = true
                    setBackgroundColor(android.graphics.Color.BLACK)
                    android.webkit.CookieManager.getInstance().setAcceptCookie(true)
                    android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        allowContentAccess = true
                        mediaPlaybackRequiresUserGesture = false
                        setSupportMultipleWindows(true)
                        javaScriptCanOpenWindowsAutomatically = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        userAgentString = userAgentString
                            .replace("; wv)", ")")
                            .replace("Version/4.0 ", "")
                    }
                    addJavascriptInterface(spatialNavBridge, SpatialNavBridge.JS_INTERFACE_NAME)
                    webViewClient = MediaWebViewClient(
                        adBlockEngine = adBlockEngine,
                        // Im nativen TV-Modus KEIN eigenes blaues Fokus-CSS injizieren
                        spatialNavBridge = if (useCustomSpatialNav) spatialNavBridge else null,
                        onPageUpdated = { loadedUrl, title ->
                            lastErrorBanner = null
                            currentUrl = loadedUrl
                            if (!addressFocused) {
                                addressDraft = UrlNormalizer.displayHost(loadedUrl)
                            }
                            currentTitle = title.orEmpty()
                            if (!isToolbarVisible) {
                                requestFocus()
                            }
                            onTvStateUpdated(currentUrl, currentTitle, isFullscreen, isPlaying, inputFocused)
                        },
                        onBlockedEvent = { count -> blockedCount = count },
                        onLoadError = { code, desc, failingUrl ->
                            lastErrorBanner = "Fehler [$code]: $desc ($failingUrl)"
                        }
                    )
                    webChromeClient = MediaWebChromeClient(
                        onEnterFullscreen = { view, callback ->
                            customView = view
                            customViewCallback = callback
                            isFullscreen = true
                            onToolbarVisibleChange(false)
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
                            requestFocus()
                            onTvStateUpdated(currentUrl, currentTitle, false, isPlaying, inputFocused)
                        },
                        onTitleChanged = { title -> currentTitle = title }
                    )
                    loadUrl(currentUrl)
                    requestFocus()
                    webViewRef = this
                }
            }
        )

        // Nativer Fullscreen-Video-Container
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

        // Einblendbare Browser-Toolbar + Adressleiste (Menü-Taste ☰ auf Fire TV)
        AnimatedVisibility(
            visible = isToolbarVisible && !isFullscreen,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MediaColors.BgOled.copy(alpha = 0.95f))
                    .border(1.dp, MediaColors.BorderSubtle)
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToolbarIconButton(Icons.Default.Home, "Startseite") {
                    onToolbarVisibleChange(false)
                    onExitBrowser()
                }
                ToolbarIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") {
                    if (webViewRef?.canGoBack() == true) webViewRef?.goBack()
                }
                ToolbarIconButton(Icons.AutoMirrored.Filled.ArrowForward, "Vorwärts") {
                    if (webViewRef?.canGoForward() == true) webViewRef?.goForward()
                }
                ToolbarIconButton(Icons.Default.Refresh, "Neu laden") {
                    webViewRef?.reload()
                    onToolbarVisibleChange(false)
                }

                // Adressleiste im Browser mit automatischem https://
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MediaColors.SurfaceElevated)
                        .border(
                            width = if (addressFocused) 2.dp else 1.dp,
                            color = if (addressFocused) MediaColors.FocusRing else MediaColors.BorderSubtle,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "https://",
                        color = MediaColors.FocusRing,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    BasicTextField(
                        value = addressDraft,
                        onValueChange = { addressDraft = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MediaColors.TextPrimary,
                            fontSize = 15.sp
                        ),
                        cursorBrush = SolidColor(MediaColors.FocusRing),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { loadFromAddressBar() }),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { addressFocused = it.isFocused }
                    )
                }

                // Los-Button
                Surface(
                    onClick = loadFromAddressBar,
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = MediaColors.Primary,
                        focusedContainerColor = MediaColors.FocusRing
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(2.dp, Color.White))
                    )
                ) {
                    Text(
                        text = "Los",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }

                // Umschalter: Nativer TV-Modus vs. Fokus-Hilfe für klassische Desktop-Seiten
                Surface(
                    onClick = onToggleCustomSpatialNav,
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (useCustomSpatialNav) MediaColors.Primary else MediaColors.SurfaceElevated,
                        focusedContainerColor = MediaColors.Primary
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(2.dp, MediaColors.FocusRing))
                    )
                ) {
                    Text(
                        text = if (useCustomSpatialNav) "Fokus-Hilfe" else "TV: Nativ",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                // Favoriten-Stern
                val bookmarked = isBookmarked(currentUrl)
                ToolbarIconButton(
                    icon = if (bookmarked) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorit",
                    tint = if (bookmarked) MediaColors.StatusWarning else MediaColors.TextPrimary
                ) {
                    onToggleBookmark(currentTitle, currentUrl)
                }

                // Schließen / Zurück zur Webseite
                ToolbarIconButton(Icons.Default.Close, "Leiste ausblenden") {
                    onToolbarVisibleChange(false)
                }
            }
        }

        // Kompaktes Status-HUD (nur wenn Toolbar & Fullscreen aus sind)
        if (!isFullscreen && !isToolbarVisible) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MediaColors.Surface.copy(alpha = 0.82f))
                    .border(1.dp, MediaColors.BorderSubtle, RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showMenuHint) {
                    Text(
                        text = "☰ Menü-Taste für Adressleiste",
                        color = MediaColors.TextPrimary,
                        fontSize = 12.sp
                    )
                    Text(text = "•", color = MediaColors.TextSecondary, fontSize = 12.sp)
                }
                Text(
                    text = "Geblockt: $blockedCount",
                    color = MediaColors.FocusRing,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Sichtbares Diagnose-Banner bei DNS-, SSL- oder Ladefehlern
        lastErrorBanner?.let { errText ->
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MediaColors.StatusBlocked.copy(alpha = 0.92f))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = errText,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

private fun DpadKey.toAndroidKeyCode(): Int? = when (this) {
    DpadKey.UP -> KeyEvent.KEYCODE_DPAD_UP
    DpadKey.DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
    DpadKey.LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
    DpadKey.RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
    DpadKey.OK -> KeyEvent.KEYCODE_DPAD_CENTER
    DpadKey.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
    DpadKey.REWIND -> KeyEvent.KEYCODE_MEDIA_REWIND
    DpadKey.FAST_FORWARD -> KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
    DpadKey.BACK, DpadKey.HOME -> null
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = MediaColors.TextPrimary,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MediaColors.SurfaceElevated,
            focusedContainerColor = MediaColors.Primary
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(2.dp, MediaColors.FocusRing))
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.padding(10.dp).size(20.dp)
        )
    }
}
