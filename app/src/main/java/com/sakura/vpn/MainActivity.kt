package com.sakura.vpn

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private val requestVpnPermission = 4101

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
    }

    inner class SakuraBridge {
        @JavascriptInterface
        fun requestConnection() {
            runOnUiThread {
                val prepare = VpnService.prepare(this@MainActivity)
                if (prepare != null) startActivityForResult(prepare, requestVpnPermission)
                else onVpnPermissionGranted()
            }
        }

        @JavascriptInterface
        fun requestDisconnect() {
            runOnUiThread {
                stopService(Intent(this@MainActivity, SakuraVpnService::class.java))
                notifyWeb("VPN-движок пока не подключён")
            }
        }
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestVpnPermission && resultCode == RESULT_OK) {
            onVpnPermissionGranted()
        } else if (requestCode == requestVpnPermission) {
            notifyWeb("Разрешение VPN не выдано")
        }
    }

    private fun onVpnPermissionGranted() {
        startService(Intent(this, SakuraVpnService::class.java).setAction(SakuraVpnService.ACTION_START))
        notifyWeb("Разрешение Android получено · VPN-движок ещё не установлен")
        Toast.makeText(this, "Разрешение получено. Для подключения нужен VPN-движок.", Toast.LENGTH_LONG).show()
    }

    private fun notifyWeb(message: String) {
        val safe = org.json.JSONObject.quote(message)
        webView.post {
            webView.evaluateJavascript("window.sakuraStatus && window.sakuraStatus($safe)", null)
        }
    }
}