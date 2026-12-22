package com.sakura.vpn

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private val requestVpnPermission = 4101
    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            notifyWeb(intent.getStringExtra(SakuraVpnService.EXTRA_STATUS) ?: "Статус изменён")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(SakuraBridge(), "Sakura")
        setContentView(webView)
        webView.loadUrl("file:///android_asset/www/index.html")
        val filter = IntentFilter(SakuraVpnService.ACTION_STATUS)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(statusReceiver, filter, RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(statusReceiver, filter)
    }

    inner class SakuraBridge {
        @JavascriptInterface
        fun importProfile(profile: String): String {
            return try {
                require(profile.trim().startsWith("vless://", true)) { "Нужна VLESS-ссылка" }
                getSharedPreferences(SakuraVpnService.PREFS, MODE_PRIVATE)
                    .edit().putString(SakuraVpnService.KEY_PROFILE, profile.trim()).apply()
                "Профиль сохранён только на этом устройстве"
            } catch (e: Exception) { "Ошибка импорта: ${e.message}" }
        }

        @JavascriptInterface
        fun requestConnection() {
            runOnUiThread {
                if (!getSharedPreferences(SakuraVpnService.PREFS, MODE_PRIVATE).contains(SakuraVpnService.KEY_PROFILE)) {
                    notifyWeb("Сначала импортируй VLESS-профиль")
                    return@runOnUiThread
                }
                val permission = VpnService.prepare(this@MainActivity)
                if (permission != null) startActivityForResult(permission, requestVpnPermission)
                else startVpn()
            }
        }

        @JavascriptInterface
        fun requestDisconnect() {
            runOnUiThread {
                startService(Intent(this@MainActivity, SakuraVpnService::class.java).setAction(SakuraVpnService.ACTION_STOP))
                notifyWeb("Отключение…")
            }
        }
    }

    @Deprecated("Kept for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestVpnPermission && resultCode == RESULT_OK) startVpn()
        else if (requestCode == requestVpnPermission) notifyWeb("Разрешение VPN не выдано")
    }

    private fun startVpn() {
        val intent = Intent(this, SakuraVpnService::class.java).setAction(SakuraVpnService.ACTION_START)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        notifyWeb("Запуск sing-box…")
    }

    private fun notifyWeb(message: String) {
        if (!::webView.isInitialized) return
        val safe = org.json.JSONObject.quote(message)
        webView.post { webView.evaluateJavascript("window.sakuraStatus && window.sakuraStatus($safe)", null) }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(statusReceiver) }
        super.onDestroy()
    }
}
