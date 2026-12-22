package com.sakura.vpn

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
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
        @android.webkit.JavascriptInterface
        fun requestConnection() {
            runOnUiThread {
                val prepare = VpnService.prepare(this@MainActivity)
                if (prepare != null) startActivityForResult(prepare, requestVpnPermission)
                else startVpnService()
            }
        }

        @android.webkit.JavascriptInterface
        fun requestDisconnect() {
            runOnUiThread {
                stopService(Intent(this@MainActivity, SakuraVpnService::class.java))
                Toast.makeText(this@MainActivity, "Служба остановлена", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestVpnPermission && resultCode == RESULT_OK) startVpnService()
        else if (requestCode == requestVpnPermission) Toast.makeText(this, "Разрешение VPN не выдано", Toast.LENGTH_SHORT).show()
    }

    private fun startVpnService() {
        startService(Intent(this, SakuraVpnService::class.java).setAction(SakuraVpnService.ACTION_START))
        Toast.makeText(this, "Разрешение получено. VPN-движок ещё не подключён.", Toast.LENGTH_LONG).show()
    }
}