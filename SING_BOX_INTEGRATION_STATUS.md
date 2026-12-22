# SAKURA VPN — sing-box integration

## Implemented in this revision
- Native sing-box libbox Android 1.14.10 dependency.
- Android foreground VpnService with TUN descriptor creation.
- libbox SetupOptions and CommandServer lifecycle.
- Local VLESS URI import, stored in private app preferences.
- VLESS TLS/REALITY and TCP, WebSocket, gRPC, HTTPUpgrade config generation.
- TUN DNS and automatic route configuration.
- Existing pink SAKURA WebView retained and connected to the native bridge.

## Important implementation scope
This is an initial SAKURA-specific libbox host adapter, not a full source-level port of every feature in the official sing-box Android client. The PlatformInterface adapter currently covers the TUN lifecycle and basic callbacks. Advanced interface monitoring, per-app routing, full notification callbacks, local DNS transport and several optional platform callbacks are not implemented. Supported VLESS URI variants depend on the parameters handled by the parser.

## Validation
GitHub Actions compilation is the next check. A successful APK build does not prove a real tunnel works. The tunnel must be tested on a physical Android device using a valid profile; report the device model, Android version and the displayed error/status, but never share the full VLESS link or UUID.

## Licensing
SAKURA is distributed under GPL-3.0-or-later. See LICENSE and THIRD_PARTY_NOTICES.md. The libbox Android artifact is provided by its upstream project through JitPack.
