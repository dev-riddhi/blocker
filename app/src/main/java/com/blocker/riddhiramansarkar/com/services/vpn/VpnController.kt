package com.blocker.riddhiramansarkar.com.services.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.core.content.ContextCompat

object VpnController {

    fun isPrepared(context: Context): Boolean {
        return VpnService.prepare(context) == null
    }

    fun getPrepareIntent(context: Context): Intent? {
        return VpnService.prepare(context)
    }

    fun startVpn(context: Context) {
        val intent = Intent(context, LocalVpnService::class.java)
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopVpn(context: Context) {
        val intent = Intent(context, LocalVpnService::class.java).apply {
            action = LocalVpnService.ACTION_STOP_VPN
        }
        context.startService(intent)
    }
}
