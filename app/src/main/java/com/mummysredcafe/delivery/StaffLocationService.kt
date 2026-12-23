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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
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
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var gotFix = false
    @Volatile private var uploadOk = false
    private var lastToastAt = 0L

    private fun toast(msg: String, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastToastAt < 60000L) return
        lastToastAt = now
        main.post { try { Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show() } catch (_: Exception) { } }
    }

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
            // V3.33: minDistance 0 -> point har ~10 sec bhejta hai, phone ek jagah rakha ho tab bhi. GPS + Network dono.
            var any = false
            if (fine && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) { manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 10000L, 0f, this); any = true }
            if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) { manager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 10000L, 0f, this); any = true }
            if (!any) toast(tr("Location बंद है। Phone की Location चालू करें।"), true)
            for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
                val last = try { manager.getLastKnownLocation(p) } catch (_: Exception) { null }
                if (last != null && System.currentTimeMillis() - last.time < 5 * 60000L) onLocationChanged(last)
            }
            main.postDelayed({ if (!gotFix) toast(tr("अभी GPS signal नहीं मिला। Location को High accuracy पर रखें और खिड़की के पास या बाहर जाएँ।"), true) }, 45000L)
        } catch (_: Exception) { stopSelf() }
        return START_STICKY
    }

    override fun onLocationChanged(location: Location) {
        gotFix = true
        val userId = prefs.getString("user_id", null) ?: return
        val orderId = intentOrderId ?: return
        worker.execute {
            try {
                // V3.34: token SessionManager se (same lock; app ke saath refresh token race nahi hoga).
                val token = SessionManager.validAccessToken(applicationContext)
                    ?: throw IllegalStateException("Session खत्म: Staff दोबारा Login करें")
                SupabaseApi.addLocation(token, userId, orderId, location.latitude, location.longitude, location.accuracy)
                if (!uploadOk) { uploadOk = true; toast(tr("GPS upload चालू है ✓"), true) }
            } catch (e: Exception) { toast(tr("GPS upload विफल: ") + (e.message ?: "")) }
        }
    }

    override fun onDestroy() {
        try { manager.removeUpdates(this) } catch (_: Exception) {}
        main.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
