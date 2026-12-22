package com.sakura.vpn

import android.net.VpnService
import android.content.Intent
import android.os.IBinder
import android.util.Log

/** Integration shell only. This service does NOT create a working tunnel yet. */
class SakuraVpnService : VpnService() {
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> Log.i(TAG, "VPN permission granted; waiting for a compatible, authorized tunnel engine")
            ACTION_STOP -> stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = super.onBind(intent)

    companion object {
        const val ACTION_START = "com.sakura.vpn.START"
        const val ACTION_STOP = "com.sakura.vpn.STOP"
        private const val TAG = "SakuraVpnService"
    }
}