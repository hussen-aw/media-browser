package com.mediabrowser.tv

import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.mediabrowser.core.browser.UrlNormalizer
import com.mediabrowser.core.data.BookmarkRepository
import com.mediabrowser.core.remote.LanDiscovery
import com.mediabrowser.core.remote.PairingStore
import com.mediabrowser.core.remote.RemoteCommand
import com.mediabrowser.core.remote.TvWebSocketServer
import com.mediabrowser.core.remote.protocol.DpadKey
import com.mediabrowser.core.remote.protocol.TvStatePayload
import com.mediabrowser.core.theme.MediaBrowserTheme
import com.mediabrowser.core.vpn.StubVpnManager
import com.mediabrowser.core.vpn.VpnState
import com.mediabrowser.tv.ui.browser.TvBrowserScreen
import com.mediabrowser.tv.ui.home.TvHomeScreen
import com.mediabrowser.tv.ui.pairing.TvPairingScreen
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

enum class TvRoute { HOME, BROWSER, PAIRING }

class MainActivity : ComponentActivity() {

    private lateinit var pairingStore: PairingStore
    private lateinit var wsServer: TvWebSocketServer
    private lateinit var lanDiscovery: LanDiscovery
    private lateinit var bookmarkRepository: BookmarkRepository
    private val vpnManager = StubVpnManager()

    private val dpadEvents = MutableSharedFlow<DpadKey>(extraBufferCapacity = 16)
    private var activeRoute by mutableStateOf(TvRoute.HOME)
    private var activeUrl by mutableStateOf("https://www.google.de")
    private var isBrowserToolbarVisible by mutableStateOf(false)

    // Standardmäßig AUS: Webseiten (z. B. TV-optimierte Streaming-Portale) erhalten native D-Pad/Arrow-Events
    // und nutzen ihre eigene Fokus-Hinterlegung ohne unseren blauen Overlay-Rahmen.
    private var useCustomSpatialNav by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val deviceName = "FireTV-${Build.MODEL}".take(24)
        pairingStore = PairingStore(this)
        bookmarkRepository = BookmarkRepository(this)
        wsServer = TvWebSocketServer(
            pairingStore = pairingStore,
            tvDeviceId = "tv-${Build.MODEL.hashCode()}",
            tvName = deviceName
        )
        lanDiscovery = LanDiscovery(this)

        wsServer.start()
        lanDiscovery.registerTvService(deviceName, wsServer.port)

        lifecycleScope.launch {
            wsServer.commands.collect { cmd ->
                when (cmd) {
                    is RemoteCommand.Url -> {
                        activeUrl = UrlNormalizer.normalize(cmd.payload.url)
                        isBrowserToolbarVisible = false
                        activeRoute = TvRoute.BROWSER
                    }
                    is RemoteCommand.Dpad -> {
                        if (cmd.payload.key == DpadKey.HOME) {
                            isBrowserToolbarVisible = false
                            activeRoute = TvRoute.HOME
                        } else if (activeRoute == TvRoute.BROWSER) {
                            dpadEvents.tryEmit(cmd.payload.key)
                        }
                    }
                    is RemoteCommand.Text -> {
                        if (cmd.payload.target.name == "ADDRESS_BAR") {
                            activeUrl = UrlNormalizer.normalize(cmd.payload.text)
                            isBrowserToolbarVisible = false
                            activeRoute = TvRoute.BROWSER
                        }
                    }
                }
            }
        }

        setContent {
            MediaBrowserTheme {
                val bookmarks by bookmarkRepository.bookmarks.collectAsState()
                val history by bookmarkRepository.history.collectAsState()
                val vpnState by vpnManager.state.collectAsState()
                val connectedRemotes by wsServer.connectedClients.collectAsState()

                when (activeRoute) {
                    TvRoute.HOME -> TvHomeScreen(
                        bookmarks = bookmarks,
                        history = history,
                        vpnConnected = vpnState is VpnState.Connected,
                        connectedRemotes = connectedRemotes,
                        onOpenUrl = { rawUrl ->
                            activeUrl = UrlNormalizer.normalize(rawUrl)
                            isBrowserToolbarVisible = false
                            activeRoute = TvRoute.BROWSER
                        },
                        onAddBookmark = { rawUrl ->
                            bookmarkRepository.addBookmark("", rawUrl)
                        },
                        onOpenPairing = { activeRoute = TvRoute.PAIRING }
                    )

                    TvRoute.BROWSER -> TvBrowserScreen(
                        url = activeUrl,
                        isToolbarVisible = isBrowserToolbarVisible,
                        onToolbarVisibleChange = { isBrowserToolbarVisible = it },
                        useCustomSpatialNav = useCustomSpatialNav,
                        onToggleCustomSpatialNav = { useCustomSpatialNav = !useCustomSpatialNav },
                        isBookmarked = { checkUrl ->
                            val normalized = UrlNormalizer.normalize(checkUrl)
                            bookmarks.any { it.url.equals(normalized, ignoreCase = true) }
                        },
                        onToggleBookmark = { title, url ->
                            bookmarkRepository.toggleBookmark(title, url)
                        },
                        dpadEvents = dpadEvents,
                        remoteCommands = wsServer.commands,
                        onExitBrowser = {
                            isBrowserToolbarVisible = false
                            activeRoute = TvRoute.HOME
                        },
                        onTvStateUpdated = { url, title, fullscreen, playing, inputFocused ->
                            lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                bookmarkRepository.recordVisit(url, title)
                                wsServer.broadcastTvState(
                                    TvStatePayload(
                                        currentUrl = url,
                                        pageTitle = title,
                                        isFullscreenVideo = fullscreen,
                                        isPlaying = playing,
                                        focusedInputActive = inputFocused,
                                        vpnConnected = vpnState is VpnState.Connected
                                    )
                                )
                            }
                        }
                    )

                    TvRoute.PAIRING -> TvPairingScreen(
                        pairingStore = pairingStore,
                        tvName = deviceName,
                        port = wsServer.port,
                        connectedRemotes = connectedRemotes,
                        onBack = { activeRoute = TvRoute.HOME }
                    )
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (activeRoute == TvRoute.BROWSER) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                // Menü-Taste (☰) oder Such-Taste öffnet/schließt die Browser-Adressleiste
                if (event.keyCode == KeyEvent.KEYCODE_MENU || event.keyCode == KeyEvent.KEYCODE_SEARCH) {
                    isBrowserToolbarVisible = !isBrowserToolbarVisible
                    return true
                }

                // Wenn die Toolbar offen ist, steuert Compose die Toolbar; BACK schließt sie
                if (isBrowserToolbarVisible) {
                    if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                        isBrowserToolbarVisible = false
                        return true
                    }
                    return super.dispatchKeyEvent(event)
                }

                // BACK wird immer sauber behandelt (Fullscreen schließen -> WebView zurück -> Home)
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    dpadEvents.tryEmit(DpadKey.BACK)
                    return true
                }

                // Im optionalen Fokus-Hilfe-Modus übernimmt unsere SpatialNavBridge das D-Pad
                if (useCustomSpatialNav) {
                    val mapped = when (event.keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP -> DpadKey.UP
                        KeyEvent.KEYCODE_DPAD_DOWN -> DpadKey.DOWN
                        KeyEvent.KEYCODE_DPAD_LEFT -> DpadKey.LEFT
                        KeyEvent.KEYCODE_DPAD_RIGHT -> DpadKey.RIGHT
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> DpadKey.OK
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> DpadKey.PLAY_PAUSE
                        KeyEvent.KEYCODE_MEDIA_REWIND -> DpadKey.REWIND
                        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> DpadKey.FAST_FORWARD
                        else -> null
                    }
                    if (mapped != null) {
                        dpadEvents.tryEmit(mapped)
                        return true
                    }
                }
            }
        }
        // Im Standard-TV-Modus (useCustomSpatialNav == false) gehen D-Pad & Enter 1:1 nativ an die WebView!
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        lanDiscovery.unregisterTvService()
        wsServer.stop()
        super.onDestroy()
    }
}
