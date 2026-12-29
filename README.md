# MediaBrowser Monorepo

Leichtgewichtiger Multi-Plattform Media- & Streaming-Browser mit Fokus auf Fire TV Stick (reine D-Pad-Navigation ohne Mauszeiger), Android Smartphone (Remote-Control & URL-Push) sowie macOS (Phase 3, natives Swift/SwiftUI).

## Struktur
- `shared/android-core`: Gemeinsame Android-Logik (Ad-/Popup-Blocker, Spatial-Nav-Bridge, WebSocket-Remote-Protokoll, LAN-Discovery, `VpnManager`-Interface)
- `apps/android-tv`: Fire TV App (Compose for TV, Kachel-Startseite, Browser mit Fullscreen-Video & QR/Code-Pairing)
- `apps/android-mobile`: Android Smartphone App (Browser mit „An TV senden“, D-Pad-Remote & Pairing)
- `docs/`: Architektur-Blueprint, WebSocket-Pairing-Spec & WireGuard-LAN-Bypass-Spec

## APKs automatisch bauen (GitHub Actions)
Bei jedem Push auf `main`/`master` (oder manuell unter **Actions → Build Android APKs**) erstellt der Workflow automatisch zwei Debug-APKs als Download-Artifacts:
- `media-browser-tv-debug` (für Fire TV Stick)
- `media-browser-mobile-debug` (für Android Smartphone)
