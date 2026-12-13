package com.blocker.riddhiramansarkar.com.services.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.blocker.riddhiramansarkar.com.MainActivity
import com.blocker.riddhiramansarkar.com.R
import com.blocker.riddhiramansarkar.com.services.adblock.AdBlockEngineWrapper
import com.blocker.riddhiramansarkar.com.model.database.AppDatabase
import com.blocker.riddhiramansarkar.com.model.repository.BlockedRequestRepository
import com.blocker.riddhiramansarkar.com.model.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class LocalVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var serviceJob: Job? = null
    private val serviceScope = CoroutineScope(Dispatchers.IO)
    private val isRunning = AtomicBoolean(false)

    private lateinit var blockedRepository: BlockedRequestRepository
    private lateinit var settingsRepository: SettingsRepository
    private val adBlockEngine = AdBlockEngineWrapper.getInstance()

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.getInstance(this)
        blockedRepository = BlockedRequestRepository(db.blockedRequestDao())
        settingsRepository = SettingsRepository(db.userSettingsDao())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_VPN) {
            stopVpnService()
            return START_NOT_STICKY
        }

        startForegroundServiceNotification()
        startVpnLoop()
        return START_STICKY
    }

    private fun startForegroundServiceNotification() {
        val channelId = "blocker_vpn_channel"
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Blocker Active Protection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows active status of local ad-blocking VPN protection"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, LocalVpnService::class.java).apply { action = ACTION_STOP_VPN },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Blocker Protection Active")
            .setContentText("Local ad-blocking VPN is filtering trackers and ads.")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(contentIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        startForeground(NOTIFICATION_ID, notification)
    }

    private fun startVpnLoop() {
        if (isRunning.getAndSet(true)) return

        VpnStateHolder.updateStatus(VpnStatus.CONNECTING)

        serviceJob = serviceScope.launch {
            try {
                val settings = settingsRepository.getSettingsDirect()
                val upstreamDnsIp = settings.customDns.ifBlank { "1.1.1.1" }

                val builder = Builder()
                    .setSession("Blocker Local VPN")
                    .addAddress("10.1.10.2", 32)
                    .addDnsServer("10.1.10.1")
                    .addRoute("10.1.10.1", 32)
                    .setMtu(1500)
                    .setBlocking(false)

                val allowedApps = settings.includedApps
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (allowedApps.isEmpty()) {
                    try {
                        builder.addAllowedApplication(packageName)
                    } catch (_: Throwable) {
                    }
                } else {
                    allowedApps.forEach { pkg ->
                        try {
                            builder.addAllowedApplication(pkg)
                        } catch (_: Throwable) {
                        }
                    }
                }

                vpnInterface = builder.establish()
                if (vpnInterface == null) {
                    VpnStateHolder.updateStatus(VpnStatus.ERROR, "Failed to establish TUN interface")
                    return@launch
                }

                VpnStateHolder.updateStatus(VpnStatus.CONNECTED)

                val callback = object {
                    @Suppress("unused")
                    fun protectSocket(fd: Int): Boolean {
                        return protect(fd)
                    }

                    @Suppress("unused")
                    fun onBlocked(domain: String, url: String, requestType: String) {
                        VpnStateHolder.incrementBlockedCount()
                        serviceScope.launch {
                            blockedRepository.logBlockedRequest(
                                domain = domain,
                                url = url,
                                requestType = requestType,
                                filterListName = "EasyList",
                                category = "Ads & Tracking"
                            )
                            com.blocker.riddhiramansarkar.com.widget.BlockerWidgetProvider.updateAllWidgets(
                                this@LocalVpnService
                            )
                        }
                    }
                }

                adBlockEngine.startVpnTunnel(vpnInterface!!.fd, upstreamDnsIp, callback)
            } catch (e: Throwable) {
                if (isRunning.get()) {
                    e.printStackTrace()
                    VpnStateHolder.updateStatus(VpnStatus.ERROR, e.localizedMessage)
                }
            } finally {
                cleanupVpn()
            }
        }
    }

    private fun stopVpnService() {
        isRunning.set(false)
        adBlockEngine.stopVpnTunnel()
        VpnStateHolder.updateStatus(VpnStatus.STOPPING)
        cleanupVpn()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanupVpn() {
        isRunning.set(false)
        try {
            vpnInterface?.close()
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        vpnInterface = null
        VpnStateHolder.updateStatus(VpnStatus.DISCONNECTED)
    }

    override fun onDestroy() {
        isRunning.set(false)
        adBlockEngine.stopVpnTunnel()
        serviceJob?.cancel()
        serviceScope.cancel()
        cleanupVpn()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP_VPN = "com.blocker.riddhiramansarkar.com.STOP_VPN"
        private const val NOTIFICATION_ID = 1001
    }
}
