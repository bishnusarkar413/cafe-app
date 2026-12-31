package com.mummysredcafe.delivery

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Staff order alerts. Master/Admin: naya order. Delivery boy: naya assigned order.
 * Har 15 second me server check hota hai (Firebase ki zaroorat nahi).
 */
class OrderAlertService : Service() {
    private val worker = Executors.newSingleThreadScheduledExecutor()
    private var wakeLock: PowerManager.WakeLock? = null
    private var started = false
    private var speaker: OrderSpeaker? = null

    override fun onCreate() {
        super.onCreate()
        speaker = OrderSpeaker(this)
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(WATCH, "Order watch", NotificationManager.IMPORTANCE_LOW))
            val alerts = NotificationChannel(ALERTS, "New order alerts", NotificationManager.IMPORTANCE_HIGH)
            alerts.enableVibration(true)
            alerts.vibrationPattern = longArrayOf(0, 600, 300, 600)
            nm.createNotificationChannel(alerts)
        }
        val ongoing = NotificationCompat.Builder(this, WATCH)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Order alerts चालू हैं")
            .setContentIntent(openApp())
            .setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(2402, ongoing, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(2402, ongoing)
        // Screen band hone par bhi check chalta rahe.
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cafe:orderalerts")
            .apply { setReferenceCounted(false); acquire() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!started) {
            started = true
            worker.scheduleWithFixedDelay({ check() }, 0L, 15L, TimeUnit.SECONDS)
        }
        return START_STICKY
    }

    private fun check() {
        try {
            val uid = SessionManager.savedUserId(this)
            val role = SessionManager.savedRole(this)
            if (uid == null || role == null || !SessionManager.hasRefreshToken(this)) { stopSelf(); return }
            val token = SessionManager.validAccessToken(this) ?: return
            val rows = SupabaseApi.orders(token)
            val rider = role == "delivery_boy"
            val prefs = getSharedPreferences("cafe_order_alerts", Context.MODE_PRIVATE)
            val key = "seen_$uid"
            val old = prefs.getStringSet(key, null)
            val now = HashSet<String>()
            for (i in 0 until rows.length()) {
                val o = rows.getJSONObject(i)
                val id = o.optString("id")
                val status = o.optString("status")
                val relevant = if (rider) o.optString("assigned_delivery_user_id") == uid else true
                if (id.isBlank() || !relevant) continue
                now.add(id)
                if (!rider && status == "placed" && o.optString("payment_status") == "cod") {
                    now.add("$id:cod")
                    if (old != null && "$id:cod" !in old) { alert(id, "💵 Cash on Delivery order confirm"); speaker?.cod(o) }
                }
                if (!rider && status == "placed" && o.optString("payment_status") == "submitted") {
                    now.add("$id:pay")
                    if (old != null && "$id:pay" !in old) alert(id, "💰 Payment जाँचें")
                }
                if (!rider && o.optString("payment_status") == "paid" && o.optString("payment_utr").startsWith("PAYU-")) {
                    now.add("$id:paid")
                    if (old != null && "$id:paid" !in old) { alert(id, "✅ Customer ने pay कर दिया, order ready करें"); speaker?.paid(o) }
                }
                val open = if (rider) status !in setOf("delivered", "completed", "cancelled") else status == "placed"
                // Pehli baar (old == null) purane orders par alert nahi.
                if (old != null && id !in old && open) {
                    alert(id, if (rider) "🛵 आपको नया Delivery Order मिला है" else "🔔 नया Order आया है!")
                    if (!rider) speaker?.speak(o)
                }
            }
            prefs.edit().putStringSet(key, now).apply()
        } catch (_: Exception) {
            // Network band ho to agli baar phir check hoga.
        }
    }

    private fun alert(orderId: String, title: String) {
        val n: Notification = NotificationCompat.Builder(this, ALERTS)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText("Order #" + orderId.take(8) + " • देखने के लिए दबाएँ")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(openApp())
            .setAutoCancel(true).build()
        getSystemService(NotificationManager::class.java).notify(orderId.hashCode(), n)
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    override fun onDestroy() {
        speaker?.shutdown()
        worker.shutdownNow()
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val WATCH = "cafe_order_watch"
        private const val ALERTS = "cafe_order_alerts"
        fun start(ctx: Context) {
            try { ContextCompat.startForegroundService(ctx, Intent(ctx, OrderAlertService::class.java)) } catch (_: Exception) { }
        }
    }
}
