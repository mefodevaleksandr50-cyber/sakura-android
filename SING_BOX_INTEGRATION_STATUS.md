# SAKURA VPN — sing-box core preview

This branch adds the official prebuilt sing-box Android libbox dependency (v1.14.10) through JitPack.

## Current state
- WebView interface is included.
- Android VpnService permission flow is included.
- The native sing-box library is declared as a Gradle dependency.
- The app does NOT yet start libbox or pass packets through a tunnel.

## Remaining native integration
A complete implementation still needs a foreground VPN service, libbox platform callbacks/TUN descriptor bridge, lifecycle/error handling, validated profile import, and end-to-end testing on a physical Android device.

Do not insert subscription URLs, access tokens, or private server credentials into source code or Git history.

## Compatibility and licensing
libbox-android 1.14.10 documents Android minSdk 24 and ABIs arm64-v8a, armeabi-v7a, x86_64, x86. The library is GPL-3.0; distributing an app that bundles it requires meeting the applicable source and license obligations.
