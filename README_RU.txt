SAKURA VPN — Android VPN client powered by sing-box libbox.

В проекте:
- сохранён розовый интерфейс SAKURA;
- подключена библиотека sing-box libbox Android 1.14.10;
- добавлен Android VpnService с TUN-интерфейсом;
- добавлен CommandServer и локальный импорт VLESS-ссылки;
- генерируется конфигурация VLESS TLS/REALITY, TCP/WS/gRPC/HTTPUpgrade, DNS и маршрутов.

Сборка: Java 17 + Android SDK, команда gradle assembleDebug.
APK: app/build/outputs/apk/debug/app-debug.apk

ВАЖНО: это первая интеграция. Сборка APK не подтверждает, что VPN-туннель работает на реальном телефоне. Нужен отдельный тест на устройстве с корректным профилем. Не публикуй VLESS-ссылку, UUID или ключи в GitHub, чатах и логах.

Лицензия: GPL-3.0-or-later. См. LICENSE и THIRD_PARTY_NOTICES.md.
