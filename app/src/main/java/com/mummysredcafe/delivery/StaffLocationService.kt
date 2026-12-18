package com.mummysredcafe.delivery

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.util.concurrent.Executors

/** User-started foreground GPS sharing for the signed-in delivery account. */
class StaffLocationService : Service(), LocationListener {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var manager: LocationManager
    private val prefs by lazy { getSharedPreferences("cafe_staff_session", Context.MODE_PRIVATE) }
    private var intentOrderId: String? = null

    override fun onCreate() {
        super.onCreate()
        val channelId = "cafe_delivery_location"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "Delivery location sharing", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Cafe delivery location is sharing")
            .setContentText("GPS is shared with authorized cafe staff while this service is on.")
            .setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(2401, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        else startForeground(2401, notification)
        manager = getSystemService(LOCATION_SERVICE) as LocationManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intentOrderId = intent?.getStringExtra("order_id") ?: intentOrderId
        if (intentOrderId.isNullOrBlank()) { stopSelf(); return START_NOT_STICKY }
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) { stopSelf(); return START_NOT_STICKY }
        try {
            if (fine) manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 12000L, 10f, this)
            else manager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 15000L, 20f, this)
            val last = manager.getLastKnownLocation(if (fine) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER)
            if (last != null) onLocationChanged(last)
        } catch (_: Exception) { stopSelf() }
        return START_STICKY
    }

    override fun onLocationChanged(location: Location) {
        val userId = prefs.getString("user_id", null) ?: return
        val orderId = intentOrderId ?: return
        worker.execute {
            try {
                var token = prefs.getString("access_token", null) ?: return@execute
                val expiry = prefs.getLong("expires_at", 0L)
                if (expiry > 0 && expiry < System.currentTimeMillis() + 120000L) {
                    val refresh = prefs.getString("refresh_token", null) ?: return@execute
                    val fresh = SupabaseApi.refresh(refresh)
                    token = fresh.getString("access_token")
                    prefs.edit().putString("access_token", token).putString("refresh_token", fresh.optString("refresh_token", refresh))
                        .putLong("expires_at", System.currentTimeMillis() + fresh.optLong("expires_in", 3600) * 1000L).apply()
                }
                SupabaseApi.addLocation(token, userId, orderId, location.latitude, location.longitude, location.accuracy)
            } catch (_: Exception) { /* Keep service alive; the dashboard can show the last successful GPS point. */ }
        }
    }

    override fun onDestroy() {
        try { manager.removeUpdates(this) } catch (_: Exception) {}
        worker.shutdownNow()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
