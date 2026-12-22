package com.sakura.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.util.Log
import io.nekohasekai.libbox.CommandServer
import io.nekohasekai.libbox.CommandServerHandler
import io.nekohasekai.libbox.OverrideOptions
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import io.nekohasekai.libbox.newCommandServer
import io.nekohasekai.libbox.setup
import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.Proxy
import java.net.URI
import java.net.URLDecoder

class SakuraVpnService : VpnService() {
    private var server: CommandServer? = null
    private var tun: android.os.ParcelFileDescriptor? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("sakura_vpn", "SAKURA VPN", NotificationManager.IMPORTANCE_LOW)
            )
        }
        startForeground(74, notification("Запуск sing-box…"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> Thread {
                try {
                    startEngine()
                } catch (e: Throwable) {
                    Log.e("SAKURA", "Engine startup failed", e)
                    stopEngine()
                    status("Ошибка: ${e.message ?: "не удалось запустить VPN"}")
                    stopSelf()
                }
            }.start()
            ACTION_STOP -> {
                stopEngine()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startEngine() {
        if (server != null) return
        val raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_PROFILE, null)
            ?: error("Сначала импортируй VLESS-профиль")
        val config = compileVless(raw)
        val work = getExternalFilesDir(null) ?: filesDir
        setup(SetupOptions(
            basePath = filesDir.absolutePath,
            workingPath = work.absolutePath,
            tempPath = cacheDir.absolutePath,
            fixAndroidStack = false,
            commandServerListenPort = 0,
            commandServerSecret = "",
            logMaxLines = 1000,
            debug = BuildConfig.DEBUG,
            crashReportSource = "SAKURA",
            appVersion = BuildConfig.VERSION_CODE.toString(),
            appMarketingVersion = BuildConfig.VERSION_NAME,
            oomKillerEnabled = false,
            oomKillerDisabled = true,
            oomMemoryLimit = 0,
            powerReportEnabled = false,
            platformMetadata = JSONObject().put("os", "Android")
                .put("sdk", Build.VERSION.SDK_INT).put("app", "SAKURA").toString()
        ))
        val platform = platformInterface()
        val handler = commandHandler()
        val commandServer = checkNotNull(newCommandServer(handler, platform))
        try {
            commandServer.start()
            commandServer.startOrReloadService(config, OverrideOptions(false, emptyList(), emptyList()))
            server = commandServer
            status("SAKURA подключена · sing-box работает")
            getSystemService(NotificationManager::class.java).notify(74, notification("VPN подключён"))
        } catch (e: Throwable) {
            runCatching { commandServer.goClose() }
            throw e
        }
    }

    private fun platformInterface(): PlatformInterface =
        Proxy.newProxyInstance(PlatformInterface::class.java.classLoader,
            arrayOf(PlatformInterface::class.java)) { _, method, args ->
            when (method.name) {
                "openTun" -> openTun(args!![0] as TunOptions)
                "autoDetectInterfaceControl" -> {
                    (args?.getOrNull(0) as? Number)?.toInt()?.let { protect(it) }
                    null
                }
                "usePlatformAutoDetectInterfaceControl" -> true
                "readWIFIState" -> WIFIState("", "")
                "localDNSTransport" -> null
                "startDefaultInterfaceMonitor", "closeDefaultInterfaceMonitor",
                "startNeighborMonitor", "clearDNSCache" -> null
                "usePlatformShell", "usePlatformBridge", "usePlatformAutoRedirect",
                "underNetworkExtension", "underAppStore", "includeAllNetworks" -> false
                "toString" -> "SAKURA PlatformInterface"
                "hashCode" -> System.identityHashCode(this)
                "equals" -> false
                else -> primitiveDefault(method.returnType)
            }
        } as PlatformInterface

    private fun commandHandler(): CommandServerHandler =
        Proxy.newProxyInstance(CommandServerHandler::class.java.classLoader,
            arrayOf(CommandServerHandler::class.java)) { _, method, _ ->
            when (method.name) {
                "serviceStop" -> { status("VPN остановлен"); stopEngine(); stopSelf(); null }
                "serviceReload" -> null
                "getSystemProxyStatus" -> Class.forName("io.nekohasekai.libbox.SystemProxyStatus")
                    .constructors.first().newInstance(false, false)
                "setSystemProxyEnabled" -> null
                "toString" -> "SAKURA CommandServerHandler"
                "hashCode" -> System.identityHashCode(this)
                "equals" -> false
                else -> primitiveDefault(method.returnType)
            }
        } as CommandServerHandler

    private fun openTun(options: TunOptions): Int {
        check(VpnService.prepare(this) == null) { "Не выдано разрешение Android VPN" }
        val builder = Builder().setSession("SAKURA VPN").setMtu(options.mtu.coerceIn(1280, 9000))
        if (Build.VERSION.SDK_INT >= 29) builder.setMetered(false)
        val inet4Address = options.inet4Address
        val inet6Address = options.inet6Address
        for (address in inet4Address) builder.addAddress(address.address, address.prefix)
        for (address in inet6Address) builder.addAddress(address.address, address.prefix)
        for (dnsServer in options.dnsServerAddress) builder.addDnsServer(dnsServer)
        if (options.autoRoute) {
            val inet4Routes = options.inet4RouteRange
            val inet6Routes = options.inet6RouteRange
            for (route in inet4Routes) builder.addRoute(route.address, route.prefix)
            for (route in inet6Routes) builder.addRoute(route.address, route.prefix)
            if (inet4Routes.isEmpty() && inet4Address.isNotEmpty()) builder.addRoute("0.0.0.0", 0)
            if (inet6Routes.isEmpty() && inet6Address.isNotEmpty()) builder.addRoute("::", 0)
        }
        val fd = builder.establish() ?: error("Android не создал TUN-интерфейс")
        tun?.close()
        tun = fd
        return fd.fd
    }

    private fun compileVless(raw: String): String {
        val uri = URI(raw.trim())
        require(uri.scheme.equals("vless", true)) { "Поддерживается VLESS-ссылка" }
        val uuid = uri.rawUserInfo?.substringBefore(':') ?: error("В ссылке нет UUID")
        require(uuid.matches(Regex("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"))) { "Некорректный UUID" }
        require(!uri.host.isNullOrBlank() && uri.port in 1..65535) { "В ссылке отсутствует сервер или порт" }
        val q = uri.rawQuery.orEmpty().split("&").filter { it.isNotBlank() }.associate {
            val p = it.split("=", limit = 2)
            URLDecoder.decode(p[0], "UTF-8") to URLDecoder.decode(p.getOrElse(1) { "" }, "UTF-8")
        }
        val security = q["security"].orEmpty().lowercase()
        val type = q["type"].orEmpty().lowercase().ifBlank { "tcp" }
        val outbound = JSONObject().put("type", "vless").put("tag", "proxy")
            .put("server", uri.host).put("server_port", uri.port).put("uuid", uuid)
        q["flow"]?.takeIf { it.isNotBlank() }?.let { outbound.put("flow", it) }
        if (security == "tls" || security == "reality") {
            val tls = JSONObject().put("enabled", true).put("server_name", q["sni"] ?: uri.host)
            q["fp"]?.takeIf { it.isNotBlank() }?.let { tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", it)) }
            if (security == "reality") {
                tls.put("reality", JSONObject().put("enabled", true)
                    .put("public_key", q["pbk"] ?: error("В Reality-ссылке отсутствует pbk"))
                    .put("short_id", q["sid"].orEmpty()))
            }
            outbound.put("tls", tls)
        }
        when (type) {
            "tcp" -> Unit
            "ws" -> outbound.put("transport", JSONObject().put("type", "ws")
                .put("path", q["path"].orEmpty()).put("headers", JSONObject().apply {
                    q["host"]?.takeIf { it.isNotBlank() }?.let { put("Host", it) }
                }))
            "grpc" -> outbound.put("transport", JSONObject().put("type", "grpc")
                .put("service_name", q["serviceName"] ?: q["service_name"].orEmpty()))
            "httpupgrade" -> outbound.put("transport", JSONObject().put("type", "httpupgrade")
                .put("path", q["path"].orEmpty()).put("host", q["host"].orEmpty()))
            else -> error("Транспорт $type пока не поддерживается")
        }
        val tunIn = JSONObject().put("type", "tun").put("tag", "tun-in")
            .put("address", JSONArray().put("172.19.0.1/30").put("fdfe:dcba:9876::1/126"))
            .put("mtu", 1400).put("auto_route", true).put("strict_route", true).put("stack", "system")
        val dns = JSONObject().put("servers", JSONArray().put(JSONObject()
            .put("tag", "dns-remote").put("address", "1.1.1.1"))).put("final", "dns-remote")
        return JSONObject().put("log", JSONObject().put("level", "info").put("timestamp", true))
            .put("dns", dns).put("inbounds", JSONArray().put(tunIn))
            .put("outbounds", JSONArray().put(outbound)
                .put(JSONObject().put("type", "direct").put("tag", "direct"))
                .put(JSONObject().put("type", "block").put("tag", "block")))
            .put("route", JSONObject().put("auto_detect_interface", true).put("final", "proxy"))
            .toString()
    }

    private fun primitiveDefault(type: Class<*>): Any? = when (type) {
        java.lang.Boolean.TYPE -> false
        java.lang.Integer.TYPE -> 0
        java.lang.Long.TYPE -> 0L
        java.lang.Float.TYPE -> 0f
        java.lang.Double.TYPE -> 0.0
        java.lang.Short.TYPE -> 0.toShort()
        java.lang.Byte.TYPE -> 0.toByte()
        java.lang.Character.TYPE -> 0.toChar()
        else -> null
    }

    private fun stopEngine() {
        runCatching { server?.closeService() }
        runCatching { server?.goClose() }
        server = null
        runCatching { tun?.close() }
        tun = null
    }

    override fun onRevoke() { stopEngine(); status("Разрешение VPN отозвано"); stopSelf(); super.onRevoke() }
    override fun onDestroy() { stopEngine(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = super.onBind(intent)

    private fun notification(message: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "sakura_vpn")
            else @Suppress("DEPRECATION") Notification.Builder(this)
        return builder.setContentTitle("SAKURA VPN").setContentText(message)
            .setSmallIcon(android.R.drawable.stat_sys_warning).setOngoing(true).build()
    }

    private fun status(message: String) {
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName).putExtra(EXTRA_STATUS, message))
    }

    companion object {
        const val ACTION_START = "com.sakura.vpn.START"
        const val ACTION_STOP = "com.sakura.vpn.STOP"
        const val ACTION_STATUS = "com.sakura.vpn.STATUS"
        const val EXTRA_STATUS = "status"
        const val PREFS = "sakura_vpn"
        const val KEY_PROFILE = "vless_profile"
    }
}
