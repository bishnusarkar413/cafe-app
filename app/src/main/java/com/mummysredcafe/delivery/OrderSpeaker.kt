package com.mummysredcafe.delivery

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class OrderSpeaker(ctx: Context) {
    private val pending = mutableListOf<String>()
    private var ready = false
    private lateinit var tts: TextToSpeech

    init {
        tts = TextToSpeech(ctx.applicationContext) { result ->
            synchronized(pending) {
                if (result == TextToSpeech.SUCCESS) {
                    tts.language = Locale("hi", "IN")
                    tts.setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    ready = true
                    pending.forEach { say(it) }
                    pending.clear()
                }
            }
        }
    }

    fun speak(o: JSONObject) {
        fun value(key: String) = if (o.isNull(key)) "" else o.optString(key)
        val arr = o.optJSONArray("items") ?: try { JSONArray(value("items")) } catch (_: Exception) { JSONArray() }
        val items = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            .filter { !it.optString("name").equals("Delivery charge", true) }
            .joinToString(", ") { "${it.optInt("quantity", 1)} ${it.optString("name")}" }
        val msg = "नया ऑर्डर। ग्राहक ${value("customer_name")}। सामान: $items। " +
            "कुल ${value("total_amount")} रुपये। पता: ${value("delivery_address")}।"
        synchronized(pending) { if (ready) say(msg) else pending.add(msg) }
    }

    fun paid(o: JSONObject) {
        val name = if (o.isNull("customer_name")) "" else o.optString("customer_name")
        val msg = "ग्राहक $name ने ${o.optString("total_amount")} रुपये pay कर दिया है। ऑर्डर ready करो।"
        synchronized(pending) { if (ready) say(msg) else pending.add(msg) }
    }

    fun cod(o: JSONObject) {
        val name = if (o.isNull("customer_name")) "" else o.optString("customer_name")
        val msg = "ग्राहक $name ने ${o.optString("total_amount")} रुपये का Cash on Delivery ऑर्डर किया है। पैसा delivery पर लेना है।"
        synchronized(pending) { if (ready) say(msg) else pending.add(msg) }
    }

    private fun say(msg: String) {
        tts.playSilentUtterance(1500, TextToSpeech.QUEUE_ADD, null)
        tts.speak(msg, TextToSpeech.QUEUE_ADD, null, msg.hashCode().toString())
    }

    fun shutdown() { tts.shutdown() }
}
