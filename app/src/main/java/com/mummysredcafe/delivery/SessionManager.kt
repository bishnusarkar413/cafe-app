package com.mummysredcafe.delivery

import android.content.Context
import android.content.SharedPreferences

/**
 * V3.34: Staff session ka ek hi malik.
 * App aur GPS service dono yahi se token lete hain. Refresh token Supabase me "ek baar use" hota hai
 * (rotation). Agar app aur GPS service ek hi refresh token ko do baar chalayein, to Supabase reuse
 * detect karke pura session revoke kar deta hai, aur staff "थोड़ी देर बाद logout" दिखता है.
 * Isliye refresh hamesha ek lock ke andar hota hai, aur prefs se sabse naya token padha jaata hai.
 */
object SessionManager {
    const val PREFS = "cafe_staff_session"
    private val lock = Any()
    /** Token ki expiry se 5 minute pehle hi refresh kar lo, taaki request beech me fail na ho. */
    private const val REFRESH_AHEAD_MS = 5 * 60_000L

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(): javax.crypto.SecretKey {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("cafe_session", null) as? javax.crypto.SecretKey)?.let { return it }
        val spec = android.security.keystore.KeyGenParameterSpec.Builder("cafe_session",
            android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).build()
        return javax.crypto.KeyGenerator.getInstance("AES", "AndroidKeyStore").apply { init(spec) }.generateKey()
    }
    private fun seal(v: String): String {
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding").apply { init(javax.crypto.Cipher.ENCRYPT_MODE, key()) }
        return android.util.Base64.encodeToString(c.iv + c.doFinal(v.toByteArray()), android.util.Base64.NO_WRAP)
    }
    private fun open(p: SharedPreferences, name: String): String? = try {
        p.getString(name, null)?.let {
            val b = android.util.Base64.decode(it, android.util.Base64.NO_WRAP)
            val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            c.init(javax.crypto.Cipher.DECRYPT_MODE, key(), javax.crypto.spec.GCMParameterSpec(128, b, 0, 12))
            String(c.doFinal(b, 12, b.size - 12))
        }
    } catch (_: Exception) { null }

    fun save(ctx: Context, userId: String, role: String, name: String, access: String, refresh: String, expiresInSec: Long) {
        synchronized(lock) {
            prefs(ctx).edit()
                .putString("user_id", userId).putString("role", role).putString("name", name)
                .putString("access_token", seal(access)).putString("refresh_token", seal(refresh))
                .putLong("expires_at", System.currentTimeMillis() + expiresInSec * 1000L)
                .apply()
        }
    }

    fun clear(ctx: Context) {
        synchronized(lock) { prefs(ctx).edit().clear().apply() }
    }

    fun savedUserId(ctx: Context): String? = prefs(ctx).getString("user_id", null)
    fun savedRole(ctx: Context): String? = prefs(ctx).getString("role", null)
    fun savedName(ctx: Context): String = prefs(ctx).getString("name", "") ?: ""
    fun hasRefreshToken(ctx: Context): Boolean = !open(prefs(ctx), "refresh_token").isNullOrBlank()

    /**
     * Ek usable access token lautata hai. Zaroorat ho to refresh karta hai.
     * stale = jo token server ne 401 se reject kiya (use dobara nahi lenge).
     * null = refresh token bhi kaam nahi kar raha: staff ko dobara login karna hoga.
     */
    fun validAccessToken(ctx: Context, stale: String? = null): String? {
        synchronized(lock) {
            val p = prefs(ctx)
            val access = open(p, "access_token")
            val expiry = p.getLong("expires_at", 0L)
            val now = System.currentTimeMillis()
            val usable = !access.isNullOrBlank() && access != stale && expiry > now + REFRESH_AHEAD_MS
            if (usable) return access

            val refresh = open(p, "refresh_token")
            if (refresh.isNullOrBlank()) return null
            val stillValid = !access.isNullOrBlank() && access != stale && expiry > now
            return try {
                val r = SupabaseApi.refresh(refresh)
                val newAccess = r.getString("access_token")
                val newRefresh = r.optString("refresh_token").ifBlank { refresh }
                p.edit()
                    .putString("access_token", seal(newAccess))
                    .putString("refresh_token", seal(newRefresh))
                    .putLong("expires_at", System.currentTimeMillis() + r.optLong("expires_in", 3600L) * 1000L)
                    .apply()
                newAccess
            } catch (e: IllegalStateException) {
                // HTTP 4xx: refresh token galat/use ho chuka/revoke hai -> dobara login.
                // Server 5xx ya network jaisi temporary dikkat me purana token chalne do (logout mat karo).
                if ((e.message ?: "").startsWith("HTTP 4")) null else if (stillValid) access else null
            } catch (_: Exception) {
                // Network band/slow: session ko kharab mat samjho.
                if (stillValid) access else null
            }
        }
    }
}
