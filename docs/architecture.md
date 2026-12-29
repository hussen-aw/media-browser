# Architektur-Blueprint: Media- & Streaming-Browser

## Zielplattformen & Stack-Entscheidung
- **Android TV (Fire TV Stick) & Android Mobile (`/apps/android-tv`, `/apps/android-mobile`)**: Kotlin + Jetpack Compose / Compose for TV. Gemeinsame Logik in `/shared/android-core`.
- **macOS (`/apps/macos`, Phase 3)**: **Natives Swift + SwiftUI** mit `WKWebView` und `WKContentRuleListStore` (Bytecode-Ad-/Popup-Blocker).
  - **VPN-Entscheidung für macOS**: Da VPN unter macOS systemweit (OS-übergreifend) läuft, verzichtet der macOS-Client bewusst auf eine eigene `NetworkExtension`/`NEPacketTunnelProvider`-Implementierung. Swift/SwiftUI bleibt dennoch die optimale Wahl aufgrund des minimalen RAM-Footprints, nativer WebKit-Integration, Bonjour/mDNS-Discovery und identischer Design-Tokens (`shared/design-tokens.json`).

## Android-Kernmodule (`shared/android-core`)
1. `browser`: `AdBlockEngine` (In-Memory Domain-Suffix-Set + Redirect-Guard), `MediaWebViewClient` / `MediaWebChromeClient` (Popup-Sperre, HTML5-Fullscreen), `SpatialNavBridge` (D-Pad-Spatial-Navigation ohne Mauszeiger).
2. `remote`: `TvWebSocketServer` (Ktor CIO, Port 8765), `MobileRemoteClient`, `PairingStore` (6-stelliger Einmal-Code + 256-Bit Auth-Token), `LanDiscovery` (Android NSD/mDNS).
3. `vpn`: `VpnManager`-Interface (Phase 1 Stub, Phase 2 WireGuard `GoBackend` + CIDR-LAN-Bypass).
4. `data`: `BookmarkRepository` für Kachel-Startseite und Verlauf.
