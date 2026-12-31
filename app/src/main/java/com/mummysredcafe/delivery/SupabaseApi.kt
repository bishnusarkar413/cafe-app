package com.mummysredcafe.delivery

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Supabase REST/Auth client. Only the publishable key is embedded; service-role keys never belong here. */
object SupabaseApi {
    private val base: String get() = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val apiKey: String get() = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    /** V3.34: 401 par ye (fail hua token) de kar naya usable token mangta hai. SessionManager lock ke andar refresh karta hai. */
    @Volatile var tokenRefresher: ((String?) -> String?)? = null

    private fun call(method: String, path: String, token: String? = null, body: JSONObject? = null, prefer: String? = null): String {
        try { return callOnce(method, path, token, body, prefer) }
        catch (e: IllegalStateException) {
            val m = e.message ?: ""
            val expired = token != null && (m.startsWith("HTTP 401") || m.contains("JWT expired", true))
            if (!expired) throw e
            val fresh = tokenRefresher?.invoke(token)
            if (fresh.isNullOrBlank()) throw e
            return callOnce(method, path, fresh, body, prefer)
        }
    }

    private fun callOnce(method: String, path: String, token: String? = null, body: JSONObject? = null, prefer: String? = null): String {
        require(base.isNotBlank() && apiKey.isNotBlank()) { "Supabase URL / publishable key missing. Check local.properties." }
        val conn = (URL("$base$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("apikey", apiKey)
            setRequestProperty("Accept", "application/json")
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            if (prefer != null) setRequestProperty("Prefer", prefer)
        }
        try {
            if (body != null) conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val response = stream?.use { s -> BufferedReader(InputStreamReader(s)).readText() } ?: ""
            if (code !in 200..299) {
                val message = try { val j = JSONObject(response); j.optString("message").ifBlank { j.optString("error_description") }.ifBlank { j.optString("error") } } catch (_: Exception) { response }
                throw IllegalStateException("HTTP $code: ${message.ifBlank { "Supabase request failed" }}")
            }
            return response
        } finally { conn.disconnect() }
    }

    private fun authEmail(loginId: String): String {
        val id = loginId.trim()
        return if (id.contains("@")) id else "${id.lowercase()}@staff.mummysredcafe.app"
    }
    fun login(loginId: String, password: String): JSONObject = JSONObject(call("POST", "/auth/v1/token?grant_type=password", body = JSONObject().put("email", authEmail(loginId)).put("password", password)))
    /** Permanent master login, verified on the server (Edge Function master-login). Returns null when these are not the permanent master credentials (or the function is not deployed). */
    fun masterLogin(loginId: String, password: String): JSONObject? {
        val conn = (URL("$base/functions/v1/master-login").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15000; readTimeout = 25000; doOutput = true
            setRequestProperty("apikey", apiKey); setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json"); setRequestProperty("Accept", "application/json")
        }
        return try {
            conn.outputStream.use { it.write(JSONObject().put("username", loginId.trim()).put("password", password).toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val response = stream?.use { BufferedReader(InputStreamReader(it)).readText() } ?: ""
            if (code in 200..299) JSONObject(response) else null
        } catch (_: Exception) { null } finally { conn.disconnect() }
    }
    /** Secret recovery: verified on the server (Edge Function master-recovery). Sets a NEW master username+password and returns a session. */
    fun recoverMaster(recUser: String, recPass: String, newUser: String, newPass: String): JSONObject {
        val conn = (URL("$base/functions/v1/master-recovery").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15000; readTimeout = 30000; doOutput = true
            setRequestProperty("apikey", apiKey); setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json"); setRequestProperty("Accept", "application/json")
        }
        try {
            val payload = JSONObject().put("recovery_username", recUser.trim()).put("recovery_password", recPass)
                .put("new_username", newUser.trim()).put("new_password", newPass)
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val response = stream?.use { BufferedReader(InputStreamReader(it)).readText() } ?: "{}"
            if (code !in 200..299) throw IllegalStateException(try { JSONObject(response).optString("error").ifBlank { "HTTP $code" } } catch (_: Exception) { "HTTP $code" })
            return JSONObject(response)
        } finally { conn.disconnect() }
    }
    fun salesReport(token: String): JSONArray = JSONArray(call("POST", "/rest/v1/rpc/sales_report", token, JSONObject()))
    fun sessions(token: String): JSONArray = JSONArray(call("POST", "/rest/v1/rpc/my_sessions", token, JSONObject()))
    fun revokeSession(token: String, id: String) { call("POST", "/rest/v1/rpc/revoke_session", token, JSONObject().put("p_id", id)) }
    fun signOut(token: String) { call("POST", "/auth/v1/logout?scope=local", token) }
    fun refresh(refreshToken: String): JSONObject = JSONObject(call("POST", "/auth/v1/token?grant_type=refresh_token", body = JSONObject().put("refresh_token", refreshToken)))
    fun profile(userId: String, token: String): JSONObject {
        val rows = JSONArray(call("GET", "/rest/v1/staff_profiles?user_id=eq.$userId&select=user_id,staff_role,login_id,display_name,is_active,is_blocked", token))
        if (rows.length() == 0) throw IllegalStateException("इस Login का staff profile नहीं मिला।")
        return rows.getJSONObject(0)
    }
    fun staff(token: String): JSONArray = JSONArray(call("GET", "/rest/v1/staff_profiles?select=user_id,staff_role,login_id,display_name,is_active,is_blocked&order=created_at.desc", token))
    fun orders(token: String): JSONArray = JSONArray(call("GET", "/rest/v1/orders?select=*&order=created_at.desc&limit=60", token))
    fun locations(token: String): JSONArray = JSONArray(call("GET", "/rest/v1/delivery_locations?select=*&order=recorded_at.desc&limit=60", token))
    /** V3.28: return=representation + row check. Pehle RLS/permission block hone par bhi 204 aata tha aur app "assigned/updated" dikha deta tha. */
    fun updateOrder(orderId: String, token: String, patch: JSONObject) {
        val res = call("PATCH", "/rest/v1/orders?id=eq.$orderId", token, patch, "return=representation")
        val rows = try { JSONArray(res) } catch (_: Exception) { JSONArray() }
        if (rows.length() == 0) throw IllegalStateException("Update नहीं हुआ: permission/RLS ने रोका या order नहीं मिला। Supabase में 202612190001_fix_order_assign.sql चलाएँ और दोबारा Login करें।")
    }
    fun payuStart(tracking: String): JSONObject =
        JSONObject(call("POST", "/functions/v1/payu", null, JSONObject().put("action", "start").put("tracking_token", tracking)))
    fun payuIntent(tracking: String): JSONObject =
        JSONObject(call("POST", "/functions/v1/payu", null, JSONObject().put("action", "intent").put("tracking_token", tracking)))
    fun payuCheck(txnid: String): Boolean =
        JSONObject(call("POST", "/functions/v1/payu", null, JSONObject().put("action", "check").put("txnid", txnid))).optBoolean("paid")
    fun paymentInfo(tracking: String): JSONObject =
        JSONObject(call("POST", "/rest/v1/rpc/customer_payment_info", null, JSONObject().put("p_token", tracking)))
    fun submitUtr(tracking: String, utr: String): JSONObject =
        JSONObject(call("POST", "/rest/v1/rpc/submit_payment_utr", null, JSONObject().put("p_token", tracking).put("p_utr", utr)))
    fun confirmPayment(token: String, orderId: String, received: Boolean) {
        call("POST", "/rest/v1/rpc/confirm_payment", token, JSONObject().put("p_order_id", orderId).put("p_received", received))
    }
    fun chooseCod(tracking: String): JSONObject =
        JSONObject(call("POST", "/rest/v1/rpc/choose_cod", null, JSONObject().put("p_token", tracking)))
    fun codSetting(token: String, enabled: Boolean?): Boolean {
        val body = JSONObject()
        if (enabled != null) body.put("p_enabled", enabled)
        return JSONObject(call("POST", "/rest/v1/rpc/cod_setting", token, body)).getBoolean("enabled")
    }
    fun manageStaff(token: String, payload: JSONObject): JSONObject = JSONObject(call("POST", "/functions/v1/master-manage-staff", token, payload))
    fun getCafeSettings(token: String): JSONObject = JSONObject(call("POST", "/functions/v1/manage-cafe-settings", token, JSONObject().put("action", "get")))
    fun saveCafeSettings(token: String, settings: JSONObject): JSONObject = JSONObject(call("POST", "/functions/v1/manage-cafe-settings", token, JSONObject().put("action", "save").put("settings", settings)))
    fun setDeliveryFee(token: String, fee: Int): JSONObject = JSONObject(call("POST", "/functions/v1/manage-cafe-settings", token, JSONObject().put("action", "set_delivery_fee").put("delivery_fee", fee)))
    fun addLocation(token: String, userId: String, orderId: String, lat: Double, lon: Double, accuracy: Float?) {
        val row = JSONObject().put("delivery_user_id", userId).put("order_id", orderId).put("latitude", lat).put("longitude", lon)
        if (accuracy != null) row.put("accuracy_m", accuracy.toDouble())
        call("POST", "/rest/v1/delivery_locations", token, row, "return=minimal")
    }

    private fun customerFunction(payload: JSONObject): JSONObject {
        val conn = (URL("$base/functions/v1/customer-orders").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15000; readTimeout = 20000; doOutput = true
            setRequestProperty("apikey", apiKey); setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json"); setRequestProperty("Accept", "application/json")
        }
        try {
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code=conn.responseCode; val stream=if (code in 200..299) conn.inputStream else conn.errorStream
            val response=stream?.use { BufferedReader(InputStreamReader(it)).readText() } ?: "{}"
            if (code !in 200..299) throw IllegalStateException("HTTP $code: ${try { JSONObject(response).optString("error") } catch (_: Exception) { response }}")
            return JSONObject(response)
        } finally { conn.disconnect() }
    }
    fun customerOrder(payload: JSONObject): JSONObject = customerFunction(payload)
    /** Master-only Cancel/Delete through the database function master_manage_order (no Edge Function needed). */
    fun manageOrder(token: String, action: String, orderId: String): JSONObject =
        try {
            JSONObject(call("POST", "/rest/v1/rpc/master_manage_order", token, JSONObject().put("p_action", action).put("p_order_id", orderId)))
        } catch (e: Exception) {
            // V3.19 fallback: agar database function na mile (ya fail ho), to purani Edge Function manage-order try karo.
            val m = e.message ?: ""
            if (m.contains("401") || m.contains("JWT", true) || m.contains("Master permission", true)) throw e
            try {
                JSONObject(call("POST", "/functions/v1/manage-order", token, JSONObject().put("action", action).put("order_id", orderId)))
            } catch (e2: Exception) { throw IllegalStateException("Delete/Cancel fail: " + (e.message ?: "") + " | " + (e2.message ?: "")) }
        }
    /** Best effort: removes the delivery photo file of a deleted order. */
    fun deleteProofFile(token: String, path: String) {
        try {
            val enc = path.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
            call("DELETE", "/storage/v1/object/delivery-proofs/$enc", token)
        } catch (_: Exception) { }
    }
    fun completeDelivery(token: String, orderId: String, photoBase64: String): JSONObject =
        JSONObject(call("POST", "/functions/v1/complete-delivery", token, JSONObject().put("action", "complete").put("order_id", orderId).put("photo_base64", photoBase64)))
    fun deliveryProofUrl(token: String, orderId: String): JSONObject =
        JSONObject(call("POST", "/functions/v1/complete-delivery", token, JSONObject().put("action", "proof_url").put("order_id", orderId)))
    /** V3.37: Menu server se (public read, login zaroori nahi). */
    fun publicMenu(): JSONArray = JSONArray(call("GET", "/rest/v1/menu_items?select=*&order=sort_order.asc,name.asc", null))
    /** V3.37: Menu item add/update (name par upsert). Sirf master/admin (RLS). */
    fun upsertMenuItem(token: String, body: JSONObject) {
        call("POST", "/rest/v1/menu_items?on_conflict=name", token, body, "resolution=merge-duplicates,return=minimal")
    }
    fun deleteMenuPhoto(token: String, path: String) {
        call("DELETE", "/storage/v1/object/menu-images/" + path, token)
    }
    fun deleteMenuItem(token: String, name: String) {
        call("DELETE", "/rest/v1/menu_items?name=eq." + URLEncoder.encode(name, "UTF-8").replace("+", "%20"), token)
    }
    fun publicSettings(): JSONObject = customerFunction(JSONObject().put("action", "public_settings"))
    fun trackCustomerOrder(token: String): JSONObject = customerFunction(JSONObject().put("action", "track").put("tracking_token", token))
    fun deleteMyData(token: String): JSONObject = customerFunction(JSONObject().put("action", "delete_my_data").put("tracking_token", token))
}
