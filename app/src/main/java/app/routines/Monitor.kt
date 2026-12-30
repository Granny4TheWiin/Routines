package app.routines

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import kotlin.concurrent.thread

/**
 * Keeps Routines in the foreground while any routine is enabled. Android ignores
 * volume and sound mode changes from background apps, and only reports Wi-Fi
 * connects and disconnects to apps that keep running.
 */
class Monitor : Service() {
    private var callback: ConnectivityManager.NetworkCallback? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Routines service", NotificationManager.IMPORTANCE_MIN),
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Routines is ready")
            .setContentText("Lets routines change sound and volume. You can hide this in notification settings.")
            .build()
        startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        running = true

        if (callback == null) {
            val cm = getSystemService(ConnectivityManager::class.java)
            val cb = object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    val ssid = (caps.transportInfo as? WifiInfo)?.ssid?.trim('"')
                        ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
                    if (ssid != lastSsid) {
                        lastSsid = ssid
                        changed()
                    }
                }

                override fun onLost(network: Network) {
                    lastSsid = null
                    changed()
                }
            }
            cm.registerNetworkCallback(
                NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), cb,
            )
            callback = cb
        }
        return START_STICKY
    }

    private fun changed() {
        val app = applicationContext
        thread { Engine.evaluate(app) }
    }

    override fun onDestroy() {
        callback?.let { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it) }
        callback = null
        lastSsid = null
        running = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "service"

        @Volatile var lastSsid: String? = null
        @Volatile private var running = false

        /** Starts the service if any routine is enabled, stops it otherwise. */
        fun sync(context: Context) {
            val needed = Store.get(context).routines.any { it.enabled }
            val intent = Intent(context, Monitor::class.java)
            if (needed && !running) {
                running = runCatching { context.startForegroundService(intent) }.isSuccess
            } else if (!needed && running) {
                context.stopService(intent)
                running = false
            }
        }
    }
}
