# WebSocket-Pairing- & Remote-Protokoll (v1)

## Transport & Discovery
- **WebSocket-Endpoint (TV)**: `ws://<tv-lan-ip>:8765/ws`
- **mDNS/NSD-Service**: `_mediabrowser._tcp.`
- **QR-Code-URI**: `mbpair://v1?ip=<ip>&port=<port>&code=<6-digit-code>&name=<url-encoded-name>`

## Message-Typen (Envelope: `type`, `id`, `ts`, `payload`)
- `PAIR_REQUEST` -> `PAIR_SUCCESS` / `PAIR_ERROR`
- `AUTH` -> `AUTH_OK` / `AUTH_ERROR`
- `DPAD_EVENT` (`UP`, `DOWN`, `LEFT`, `RIGHT`, `OK`, `BACK`, `HOME`, `PLAY_PAUSE`, `REWIND`, `FAST_FORWARD`)
- `TEXT_INPUT` (`ADDRESS_BAR` | `ACTIVE_FIELD`, `REPLACE` | `APPEND`, `submit`)
- `URL_PUSH` (`url`, `title`, `openMode`)
- `TV_STATE` (TV -> Mobile Sync: URL, Titel, Fullscreen, Playback, aktives Eingabefeld, VPN-Status)
- `PING` / `PONG`
