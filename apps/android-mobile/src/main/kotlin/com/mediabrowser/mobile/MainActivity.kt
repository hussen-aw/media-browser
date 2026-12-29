package com.mediabrowser.mobile

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.mediabrowser.core.remote.LanDiscovery
import com.mediabrowser.core.remote.MobileRemoteClient
import com.mediabrowser.core.remote.PairingStore
import com.mediabrowser.core.theme.MediaBrowserTheme
import com.mediabrowser.core.theme.MediaColors
import com.mediabrowser.mobile.ui.browser.MobileBrowserScreen
import com.mediabrowser.mobile.ui.pairing.MobilePairingScreen
import com.mediabrowser.mobile.ui.remote.MobileRemoteScreen

private enum class MobileTab(val label: String) {
    BROWSER("Browser"),
    REMOTE("TV-Remote"),
    PAIRING("Koppeln")
}

class MainActivity : ComponentActivity() {

    private lateinit var pairingStore: PairingStore
    private lateinit var remoteClient: MobileRemoteClient
    private lateinit var lanDiscovery: LanDiscovery

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        pairingStore = PairingStore(this)
        remoteClient = MobileRemoteClient(
            pairingStore = pairingStore,
            deviceId = "mobile-${Build.MODEL.hashCode()}",
            deviceName = Build.MODEL ?: "Android Phone"
        )
        lanDiscovery = LanDiscovery(this)
        lanDiscovery.startDiscovery()

        setContent {
            MediaBrowserTheme {
                var selectedTab by remember { mutableStateOf(MobileTab.BROWSER) }
                val connState by remoteClient.connectionState.collectAsState()
                val tvState by remoteClient.tvState.collectAsState()
                val discoveredTvs by lanDiscovery.discoveredTvs.collectAsState()

                Scaffold(
                    containerColor = MediaColors.BgOled,
                    bottomBar = {
                        NavigationBar(containerColor = MediaColors.Surface) {
                            NavigationBarItem(
                                selected = selectedTab == MobileTab.BROWSER,
                                onClick = { selectedTab = MobileTab.BROWSER },
                                icon = { Icon(Icons.Default.Public, contentDescription = null) },
                                label = { Text(MobileTab.BROWSER.label) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == MobileTab.REMOTE,
                                onClick = { selectedTab = MobileTab.REMOTE },
                                icon = { Icon(Icons.Default.Gamepad, contentDescription = null) },
                                label = { Text(MobileTab.REMOTE.label) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == MobileTab.PAIRING,
                                onClick = { selectedTab = MobileTab.PAIRING },
                                icon = { Icon(Icons.Default.CastConnected, contentDescription = null) },
                                label = { Text(MobileTab.PAIRING.label) }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (selectedTab) {
                            MobileTab.BROWSER -> MobileBrowserScreen(
                                connectionState = connState,
                                onPushUrlToTv = { url, title ->
                                    remoteClient.pushUrl(url, title)
                                }
                            )
                            MobileTab.REMOTE -> MobileRemoteScreen(
                                connectionState = connState,
                                tvState = tvState,
                                onDpad = { remoteClient.sendDpad(it) },
                                onSendText = { text, target -> remoteClient.sendText(text, target, submit = true) }
                            )
                            MobileTab.PAIRING -> MobilePairingScreen(
                                connectionState = connState,
                                discoveredTvs = discoveredTvs,
                                onConnect = { host, port, code, name ->
                                    remoteClient.connectAndPair(host, port, code, name)
                                },
                                onDisconnect = { remoteClient.disconnect() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        lanDiscovery.stopDiscovery()
        remoteClient.disconnect()
        super.onDestroy()
    }
}
