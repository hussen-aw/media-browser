# WireGuard-Routing & LAN-Bypass (Phase 2 Spec)

Damit die lokale WebSocket-Remote-Verbindung zwischen Smartphone und Fire TV bei aktivem WireGuard-VPN nicht abreißt, werden folgende Netze zwingend vom Tunnel ausgeschlossen:
- `127.0.0.0/8` (Loopback)
- `10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16` (RFC-1918 LAN)
- `169.254.0.0/16` (Link-Local)
- `224.0.0.0/4` (Multicast / mDNS)
- `fc00::/7`, `fe80::/10` (IPv6 ULA / Link-Local)

**Fire-OS-Kompatibilität (API 28+):** Da `VpnService.Builder.excludeRoute()` erst ab Android 13 (API 33) verfügbar ist, berechnet der `WireGuardConfigParser` bei `AllowedIPs = 0.0.0.0/0` automatisch die exakten komplementären öffentlichen CIDR-Blöcke per CIDR-Subtraktion.
