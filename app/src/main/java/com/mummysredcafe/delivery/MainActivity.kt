package com.mummysredcafe.delivery

import android.app.Activity
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.BitmapFactory
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import android.os.Bundle
import android.location.LocationManager
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private val navy = Color.rgb(15, 22, 43)
    private val cardNavy = Color.rgb(17, 26, 49)
    private val gold = Color.rgb(255, 190, 25)
    private val orange = Color.rgb(255, 128, 20)
    private val purple = Color.rgb(157, 67, 245)
    private val muted = Color.rgb(174, 185, 205)
    private var selectedCategory = "COMBO"
    private val orders = mutableListOf<String>()
    private val cart = mutableListOf<Food>()
    private var pendingCustomerLocation: android.location.Location? = null
    private val foods = mutableListOf(
        Food("Chicken cheese burger free Pepsi 250 ml Pepsi", "COMBO", 80, "Delicious chicken burger free Pepsi", "🍔🥤", false),
        Food("Veg cheese butter burger with French fry and 250 ml Pepsi", "COMBO", 100, "Amazing combo", "🍔🍟🥤", true),
        Food("Large coffee & French Fries Combo", "COMBO", 120, "Hot coffee with crispy French fries", "☕🍟", true),
        Food("Special veg pizza combo", "COMBO", 180, "Veg pizza, burger and coffee combo", "🍕🍔☕", true),
        Food("Chicken Pizza", "NON-VEG", 180, "Delicious chicken pizza.", "🍕", false),
        Food("Chicken Burger", "NON-VEG", 60, "Delicious chicken burger.", "🍔", false),
        Food("Butter egg Maggi", "NON-VEG", 50, "Hot Maggi with butter and egg.", "🍜", false),
        Food("Chicken with Cheese butter", "NON-VEG", 100, "Juicy chicken burger with cheese.", "🍔", false),
        Food("Veg with Cheese pizza", "VEG", 130, "Delicious veg with cheese.", "🍕", true),
        Food("Paneer Pizza", "VEG", 160, "Delicious paneer pizza.", "🍕", true),
        Food("Burger without cheese", "VEG", 40, "Delicious veg burger", "🍔", true),
        Food("Veg Burger", "VEG", 50, "Fresh vegetable burger.", "🍔", true)
    ) .apply { addAll(demoDrinks()); addAll(demoColdDrinks()); applyDemoOffers(this) }

    // V3.24: demo Coffee / Ice cream items (drawn images inside the app). Admin can edit prices or delete them.
    private fun demoDrinks() = listOf(
        Food("Hot Coffee", "COFFEE", 30, "Fresh hot coffee.", "☕", true, "res:demo_hot_coffee"),
        Food("Cold Coffee", "COFFEE", 60, "Chilled coffee with ice and cream.", "☕", true, "res:demo_cold_coffee"),
        Food("Cappuccino", "COFFEE", 50, "Creamy cappuccino with latte art.", "☕", true, "res:demo_cappuccino"),
        Food("Vanilla Ice Cream Cone", "ICE CREAM", 30, "Soft vanilla ice cream in a crunchy cone.", "🍦", true, "res:demo_ice_vanilla"),
        Food("Choco Strawberry Cup", "ICE CREAM", 50, "Chocolate and strawberry scoops in a cup.", "🍨", true, "res:demo_ice_choco")
    )

    // V3.26: demo discount (%) and rating per item. Replace with your own values from the Admin panel.
    private fun demoOffers() = mapOf(
        "Large coffee & French Fries Combo" to (10 to 4.6), "Special veg pizza combo" to (15 to 4.7),
        "Veg Burger" to (0 to 4.3), "Paneer Pizza" to (10 to 4.5), "Chicken Burger" to (0 to 4.4), "Chicken Pizza" to (10 to 4.6),
        "Hot Coffee" to (0 to 4.5), "Cold Coffee" to (10 to 4.6), "Cappuccino" to (0 to 4.4),
        "Vanilla Ice Cream Cone" to (0 to 4.5), "Choco Strawberry Cup" to (10 to 4.7),
        "Cola 250 ml" to (0 to 4.2), "Lemon Soda" to (0 to 4.3), "Mango Shake" to (10 to 4.6), "Blue Lagoon Mocktail" to (0 to 4.4)
    )
    private fun applyDemoOffers(list: MutableList<Food>) {
        for (i in list.indices) { val f = list[i]; val o = demoOffers()[f.name]
            if (o != null && f.rating == 0.0 && f.discountPercent == 0) list[i] = f.copy(discountPercent = o.first, rating = o.second) }
    }
    private fun addDemoOffersOnce() {
        if (prefs.getBoolean("demo_offers_v1", false)) return
        applyDemoOffers(foods); prefs.edit().putBoolean("demo_offers_v1", true).apply(); saveFoods()
    }

    // Delivery charge (set by Master in Settings, read from the server). Cached so the cart can show it.
    private var deliveryFee: Int = 0
    private fun loadCachedDeliveryFee() { deliveryFee = prefs.getInt("delivery_fee_cached", 0) }

    // V3.25: demo Cold Drink items.
    private fun demoColdDrinks() = listOf(
        Food("Cola 250 ml", "COLD DRINK", 20, "Chilled cola, 250 ml.", "🥤", true, "res:demo_cd_cola"),
        Food("Lemon Soda", "COLD DRINK", 25, "Fresh lemon soda with mint.", "🍋", true, "res:demo_cd_lemon"),
        Food("Orange Cold Drink", "COLD DRINK", 20, "Chilled orange drink bottle.", "🍊", true, "res:demo_cd_orange"),
        Food("Mango Shake", "COLD DRINK", 50, "Thick mango shake with cream.", "🥭", true, "res:demo_cd_mango"),
        Food("Blue Lagoon Mocktail", "COLD DRINK", 60, "Cool blue mocktail with ice.", "🍹", true, "res:demo_cd_lagoon")
    )

    // Phones that already saved a menu get each demo set added once (only if the name is not already there).
    private fun addDemoDrinksOnce() {
        listOf("demo_drinks_v1" to demoDrinks(), "demo_cold_v1" to demoColdDrinks()).forEach { (flag, list) ->
            if (prefs.getBoolean(flag, false)) return@forEach
            list.forEach { d -> if (foods.none { it.name.equals(d.name, ignoreCase = true) }) foods.add(d) }
            prefs.edit().putBoolean(flag, true).apply()
            saveFoods()
        }
    }

    data class Food(val name: String, val category: String, val price: Int, val description: String, val emoji: String, var available: Boolean = true, val imagePath: String = "", val discountPercent: Int = 0, val rating: Double = 0.0) {
        /** Price after item discount (discountPercent 1..90), rounded to whole rupees. */
        val finalPrice: Int get() = if (discountPercent in 1..90) (price * (100 - discountPercent) + 50) / 100 else price
    }

    private val prefs by lazy { getSharedPreferences("mummys_cafe_data", MODE_PRIVATE) }

    override fun onDestroy() {
        customerTrackingToken = null
        gpsHandler.removeCallbacks(customerTrackingRefresh)
        liveMaps.forEach { it.destroy() }
        liveMaps.clear()
        super.onDestroy()
    }

    // ---- Google Maps lifecycle: every CafeMapView is destroyed when its screen is replaced ----
    private val liveMaps = mutableListOf<CafeMapView>()
    private fun newMap(showFocus: Boolean = true): CafeMapView = CafeMapView(this, showFocus).also { liveMaps.add(it) }
    private fun isInside(root: View, v: View): Boolean {
        var p: android.view.ViewParent? = v.parent
        while (p != null) { if (p === root) return true; p = (p as? View)?.parent }
        return false
    }
    override fun setContentView(view: View) {
        val it = liveMaps.iterator()
        while (it.hasNext()) { val m = it.next(); if (!isInside(view, m)) { m.destroy(); it.remove() } }
        super.setContentView(view)
    }
    override fun onStart() { super.onStart(); liveMaps.forEach { it.onActivityStart() } }
    override fun onResume() { super.onResume(); liveMaps.forEach { it.onActivityResume() } }
    override fun onPause() { liveMaps.forEach { it.onActivityPause() }; super.onPause() }
    override fun onStop() { liveMaps.forEach { it.onActivityStop() }; super.onStop() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Lang.load(this)
        installInsets()
        loadSavedFoods()
        addDemoDrinksOnce()
        addDemoOffersOnce()
        loadCachedDeliveryFee()
        window.statusBarColor = Color.rgb(4, 8, 11)
        window.navigationBarColor = Color.rgb(4, 8, 11)
        window.decorView.systemUiVisibility = 0
        if (savedInstanceState == null && !splashShownThisProcess) {
            // 3D animated लोगो: app खुलते ही चलता है, फिर Customer Home खुलता है.
            window.statusBarColor = Color.rgb(6, 37, 26)
            window.navigationBarColor = Color.rgb(6, 37, 26)
            window.decorView.systemUiVisibility = 0
            val splash = SplashLogoView(this)
            splash.onFinished = {
                splashShownThisProcess = true
                if (!isFinishing && !isDestroyed) {
                    window.statusBarColor = Color.rgb(4, 8, 11)
                    window.navigationBarColor = Color.rgb(4, 8, 11)
                    window.decorView.systemUiVisibility = 0
                    showCustomerHome()
                }
            }
            setContentView(splash)
        } else {
            showCustomerHome()
        }
    }

    /** Status bar / navigation bar / keyboard के पीछे content न दबे (Android 15 edge-to-edge). */
    private fun installInsets() {
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.decorView.setBackgroundColor(Color.rgb(4, 8, 11))
        findViewById<View>(android.R.id.content).setOnApplyWindowInsetsListener { v, w ->
            var top = w.systemWindowInsetTop; var bottom = w.systemWindowInsetBottom
            if (Build.VERSION.SDK_INT >= 30) {
                val b = w.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.ime())
                top = b.top; bottom = b.bottom
            }
            v.setPadding(0, top, 0, bottom)
            w.consumeSystemWindowInsets()
        }
    }

    // Food inventory is saved on this device so stock/add/delete changes survive app restarts.
    // Cross-device website sync still requires a shared backend/database.
    private fun saveFoods() {
        val array = JSONArray()
        foods.forEach { food ->
            array.put(JSONObject().apply {
                put("name", food.name); put("category", food.category); put("price", food.price)
                put("description", food.description); put("emoji", food.emoji); put("available", food.available); put("imagePath", food.imagePath); put("discount", food.discountPercent); put("rating", food.rating)
            })
        }
        prefs.edit().putString("foods_json", array.toString()).apply()
    }

    private fun loadSavedFoods() {
        val raw = prefs.getString("foods_json", null) ?: return
        try {
            val array = JSONArray(raw)
            val loaded = mutableListOf<Food>()
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                loaded.add(Food(
                    item.optString("name", "Food item"), item.optString("category", "COMBO"),
                    item.optInt("price", 0), item.optString("description", ""),
                    item.optString("emoji", "🍽️"), item.optBoolean("available", true), item.optString("imagePath", ""),
                    item.optInt("discount", 0), item.optDouble("rating", 0.0)
                ))
            }
            foods.clear(); foods.addAll(loaded)
        } catch (_: Exception) {
            Toast.makeText(this, tr("Saved menu could not be read; using default menu."), Toast.LENGTH_LONG).show()
        }
    }

    // imagePath may be a complete HTTPS URL or a path inside the configured public Storage bucket.
    private fun resolveFoodImageUrl(imagePath: String): String {
        val value = imagePath.trim()
        if (value.isBlank()) return ""
        if (value.startsWith("https://", ignoreCase = true)) return value
        val base = BuildConfig.SUPABASE_IMAGE_URL.trimEnd('/')
        val bucket = BuildConfig.SUPABASE_IMAGE_BUCKET.trim('/')
        if (base.isBlank() || bucket.isBlank()) return ""
        val safePath = value.trimStart('/').split('/').joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }
        return "$base/storage/v1/object/public/$bucket/$safePath"
    }

    private fun loadFoodPhoto(target: ImageView, imagePath: String) {
        if (imagePath.startsWith("res:")) {
            val id = resources.getIdentifier(imagePath.removePrefix("res:"), "drawable", packageName)
            if (id != 0) { target.setImageResource(id); target.scaleType = ImageView.ScaleType.CENTER_INSIDE }
            return
        }
        val imageUrl = resolveFoodImageUrl(imagePath)
        if (imageUrl.isBlank()) return
        target.tag = imageUrl
        photoExecutor.execute {
            try {
                val connection = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000; readTimeout = 15000
                    if (BuildConfig.SUPABASE_IMAGE_PUBLISHABLE_KEY.isNotBlank()) {
                        setRequestProperty("apikey", BuildConfig.SUPABASE_IMAGE_PUBLISHABLE_KEY)
                    }
                }
                val bitmap = try { connection.inputStream.use { BitmapFactory.decodeStream(it) } } finally { connection.disconnect() }
                if (bitmap != null) runOnUiThread {
                    if (target.tag == imageUrl) {
                        target.setImageBitmap(bitmap)
                        target.scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                }
            } catch (_: Exception) { /* Keep emoji fallback when path/bucket is missing or not public. */ }
        }
    }

    private val photoExecutor = Executors.newFixedThreadPool(3)

    /** Live 3D swaying logo (native, no WebView): rotationY/rotationX animation with camera distance. */
    private fun live3dLogo(): View {
        val id = resources.getIdentifier("logo_circle", "drawable", packageName)
        if (id == 0) throw IllegalStateException("logo_circle missing")
        return ImageView(this).apply {
            setImageResource(id)
            scaleType = ImageView.ScaleType.FIT_CENTER
            cameraDistance = resources.displayMetrics.density * 9000f
            android.animation.ObjectAnimator.ofFloat(this, "rotationY", -28f, 28f).apply {
                duration = 2400; repeatMode = android.animation.ValueAnimator.REVERSE; repeatCount = android.animation.ValueAnimator.INFINITE
                interpolator = android.view.animation.AccelerateDecelerateInterpolator(); start()
            }
            android.animation.ObjectAnimator.ofFloat(this, "rotationX", -6f, 6f).apply {
                duration = 3100; repeatMode = android.animation.ValueAnimator.REVERSE; repeatCount = android.animation.ValueAnimator.INFINITE
                interpolator = android.view.animation.AccelerateDecelerateInterpolator(); start()
            }
        }
    }

    /** Category accent colour: Combo=purple, Coffee=mocha, Ice cream=pink, others=fallback. */
    private fun catColor(key: String, other: Int): Int = when (key) {
        "COMBO" -> purple
        "COFFEE" -> Color.rgb(150, 98, 70)
        "ICE CREAM" -> Color.rgb(214, 98, 140)
        "COLD DRINK" -> Color.rgb(36, 128, 214)
        else -> other
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, stroke: Int = Color.TRANSPARENT, radius: Int = 18): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat(); if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
    }
    private fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = tr(value); textSize = size; setTextColor(color); if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
    }
    private fun button(label: String, color: Int, textColor: Int = Color.WHITE, action: () -> Unit): TextView = TextView(this).apply {
        text = tr(label); textSize = 15f; setTextColor(textColor); gravity = Gravity.CENTER; setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        background = rounded(color, Color.TRANSPARENT, 24); setPadding(dp(12), dp(13), dp(12), dp(13)); setOnClickListener { action() }
        if (android.os.Build.VERSION.SDK_INT >= 26) tooltipText = tr(tipFor(label))
    }
    private fun vertical(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun horizontal(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun weighted(view: View, weight: Float = 1f) { view.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight) }

    private fun chooseLanguage(refresh: () -> Unit) {
        val names = arrayOf("English", "हिन्दी", "বাংলা")
        val codes = arrayOf(Lang.EN, Lang.HI, Lang.BN)
        AlertDialog.Builder(this).setTitle(tr("Choose language")).setItems(names) { d, i ->
            Lang.set(this, codes[i]); d.dismiss(); refresh()
        }.show()
    }
    private fun languageButton(refresh: () -> Unit): TextView =
        button("🌐 Language • भाषा • ভাষা", Color.rgb(48, 86, 140)) { chooseLanguage(refresh) }

    /** V3.37: Menu server se lo (sab devices par same menu). Server khali ho aur is device par items hon to ye device ke items server par bhej do (ek baar seed). */
    private fun syncMenuFromServer(onChanged: () -> Unit) {
        if (demoMode) return
        io.execute {
            try {
                val arr = SupabaseApi.publicMenu()
                val loaded = (0 until arr.length()).map { foodFromJson(arr.getJSONObject(it)) }
                runOnUiThread {
                    if (loaded != foods.toList()) {
                        foods.clear(); foods.addAll(loaded); saveFoods(); onChanged()
                    }
                }
            } catch (_: Exception) { /* offline: is device ka saved menu chalega */ }
        }
    }

    private fun foodFromJson(o: JSONObject): Food = Food(
        o.optString("name", "Food item"), o.optString("category", "COMBO"), o.optInt("price", 0),
        o.optString("description", ""), o.optString("emoji", "🍽️"), o.optBoolean("available", true),
        o.optString("image_path", ""), o.optInt("discount_percent", 0), o.optDouble("rating", 0.0)
    )

    /** V3.37: Admin ke har menu change ko server par bhejta hai. */
    private fun pushMenuItem(food: Food, sortOrder: Int = foods.indexOf(food).coerceAtLeast(0)) {
        val body = JSONObject().put("name", food.name).put("category", food.category).put("price", food.price)
            .put("description", food.description).put("emoji", food.emoji).put("available", food.available)
            .put("image_path", food.imagePath).put("discount_percent", food.discountPercent)
            .put("rating", food.rating).put("sort_order", sortOrder)
        io.execute { try { SupabaseApi.upsertMenuItem(staffToken, body) } catch (e: Exception) {
            runOnUiThread { Toast.makeText(this, tr("Menu server पर save नहीं हुआ: ") + (e.message ?: ""), Toast.LENGTH_LONG).show() }
        } }
    }

    private fun deleteMenuFromServer(name: String, imagePath: String) {
        val marker = "/storage/v1/object/public/menu-images/"
        val shared = foods.any { it.imagePath == imagePath }
        io.execute { try {
            SupabaseApi.deleteMenuItem(staffToken, name)
            if (!shared && imagePath.contains(marker)) {
                try { SupabaseApi.deleteMenuPhoto(staffToken, imagePath.substringAfter(marker)) } catch (_: Exception) {
                    runOnUiThread { Toast.makeText(this, "Item delete hua, photo Storage se nahi hati", Toast.LENGTH_LONG).show() }
                }
            }
        } catch (e: Exception) {
            runOnUiThread { Toast.makeText(this, tr("Menu server से delete नहीं हुआ: ") + (e.message ?: ""), Toast.LENGTH_LONG).show() }
        } }
    }

    private fun showCustomerHome() {
        syncMenuFromServer { if (staffToken.isBlank()) showCustomerHome() }
        if (!updateChecked) { updateChecked = true; checkForAppUpdate() }
        val screen = vertical().apply { setBackgroundColor(Color.rgb(4, 8, 11)) }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = vertical()
        // Brand header
        val header = horizontal().apply { setPadding(dp(16), dp(18), dp(16), dp(18)); setBackgroundColor(navy) }
        // V3.20: live 3D logo (WebView, offline asset). Agar WebView fail ho to purana static logo dikhta hai.
        val logo: View = try { live3dLogo() } catch (_: Exception) {
            ImageView(this).apply {
                try { setImageResource(resources.getIdentifier("mummys_red_cafe_logo", "drawable", packageName)) } catch (_: Exception) {}
                scaleType = ImageView.ScaleType.FIT_CENTER
                background = rounded(Color.WHITE, gold, 50)
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
        }
        header.addView(logo, LinearLayout.LayoutParams(dp(92), dp(92)))
        val brand = vertical().apply { setPadding(dp(10), 0, 0, 0) }
        brand.addView(text("24 MEMORY", 24f, gold, true))
        brand.addView(text("RECORD CAFE", 20f, Color.WHITE, true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(text("☾", 31f, gold, true).apply { gravity = Gravity.CENTER; background = rounded(orange, Color.TRANSPARENT, 40); setPadding(dp(13), dp(5), dp(13), dp(5)) })
        content.addView(header)
        content.addView(View(this).apply { setBackgroundColor(Color.rgb(92, 72, 31)); layoutParams = LinearLayout.LayoutParams(-1, dp(3)) })
        // V3.22: Coffee + Ice cream vibe strip
        val vibe = horizontal().apply {
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.rgb(93, 58, 36), Color.rgb(150, 98, 70), Color.rgb(214, 98, 140))).apply { cornerRadius = dp(18).toFloat() }
        }
        val coffeeE = text("☕", 34f, Color.WHITE, true)
        val iceE = text("🍦", 34f, Color.WHITE, true)
        val vibeMid = vertical().apply { gravity = Gravity.CENTER_HORIZONTAL }
        vibeMid.addView(text("Hot Coffee • Cool Ice Cream", 15f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        vibeMid.addView(text("Good Food • Good Mood • Great Memories", 11f, Color.rgb(255, 240, 225)).apply { gravity = Gravity.CENTER })
        vibe.addView(coffeeE); vibe.addView(vibeMid, LinearLayout.LayoutParams(0, -2, 1f)); vibe.addView(iceE)
        listOf(coffeeE to 1600L, iceE to 1900L).forEach { (v, d) ->
            android.animation.ObjectAnimator.ofFloat(v, "translationY", 0f, -dp(6).toFloat()).apply {
                duration = d; repeatMode = android.animation.ValueAnimator.REVERSE; repeatCount = android.animation.ValueAnimator.INFINITE
                interpolator = android.view.animation.AccelerateDecelerateInterpolator(); start()
            }
        }
        content.addView(vibe, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(12), dp(12), dp(12), 0) })
        val deliveryLine = text("🛵 Delivery charge: " + (if (deliveryFee > 0) "₹$deliveryFee" else "FREE / ₹0"), 13f, Color.rgb(255, 214, 90), true).apply { gravity = Gravity.CENTER; setPadding(dp(12), dp(8), dp(12), 0) }
        content.addView(deliveryLine)
        content.post { if (!openDeepLink()) showTourOnce() }
        // Offer / announcement banner (public settings, loaded in background)
        val offerBanner = vertical().apply { visibility = View.GONE; setPadding(dp(14), dp(12), dp(14), dp(12)); background = rounded(Color.rgb(60, 28, 28), gold, 14) }
        content.addView(offerBanner, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(12), dp(12), dp(12), 0) })
        if (!demoMode) io.execute {
            try {
                val st = SupabaseApi.publicSettings().optJSONObject("settings") ?: JSONObject()
                val offerLine = if (st.optBoolean("offer_enabled", false)) st.optString("offer_title", "").trim() to st.optString("offer_text", "").trim() else "" to ""
                val note = st.optString("announcement", "").trim()
                val fee = st.optDouble("delivery_fee", -1.0)
                if (fee >= 0) { deliveryFee = Math.round(fee).toInt(); prefs.edit().putInt("delivery_fee_cached", deliveryFee).apply()
                    runOnUiThread { deliveryLine.text = tr("🛵 Delivery charge: ") + (if (deliveryFee > 0) "₹$deliveryFee" else "FREE / ₹0") } }
                runOnUiThread {
                    offerBanner.removeAllViews()
                    if (offerLine.first.isNotBlank() || offerLine.second.isNotBlank()) {
                        offerBanner.addView(text("🎁 " + offerLine.first.ifBlank { "Special Offer" }, 17f, gold, true))
                        if (offerLine.second.isNotBlank()) offerBanner.addView(text(offerLine.second, 14f, Color.WHITE))
                    }
                    if (note.isNotBlank()) offerBanner.addView(text("📢 $note", 13f, Color.WHITE))
                    offerBanner.visibility = if (offerBanner.childCount > 0) View.VISIBLE else View.GONE
                }
            } catch (_: Exception) { }
        }

        val search = EditText(this).apply {
            hint = "🔍 Search food..."; setText(searchQuery); setSingleLine()
            setTextColor(Color.BLACK); setHintTextColor(Color.GRAY)
            background = rounded(Color.WHITE, gold, 30); setPadding(dp(18), dp(12), dp(18), dp(12))
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { v, id, _ ->
                if (id == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) { searchQuery = v.text.toString().trim(); showCustomerHome(); true } else false
            }
        }
        content.addView(search, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(12), dp(12), dp(12), dp(8)) })
        if (searchQuery.isNotBlank()) content.addView(button("✖ Clear search", navy) { searchQuery = ""; showCustomerHome() })
        val categories = horizontal().apply { setPadding(dp(12), dp(16), dp(12), dp(16)) }
        val catScroll = android.widget.HorizontalScrollView(this).apply { setBackgroundColor(navy); isHorizontalScrollBarEnabled = false; addView(categories) }
        val categoryDefs = listOf("COMBO" to "🎁 COMBO", "VEG" to "🥦 VEG", "NON-VEG" to "🔴 NON-VEG", "COFFEE" to "☕ COFFEE", "ICE CREAM" to "🍦 ICE CREAM", "COLD DRINK" to "🥤 COLD DRINK")
        var activeChip: View? = null
        categoryDefs.forEach { (key, label) ->
            val active = selectedCategory == key
            val chipColor = catColor(key, gold)
            val b = button(label, if (active) chipColor else navy, if (active && (key == "VEG" || key == "NON-VEG")) Color.BLACK else Color.WHITE) { selectedCategory = key; showCustomerHome() }
            b.textSize = 13f; b.setPadding(dp(16), dp(12), dp(16), dp(12)); b.background = rounded(if (active) chipColor else navy, if (active) Color.TRANSPARENT else Color.rgb(77, 70, 47), 30)
            if (active) activeChip = b
            val lp = LinearLayout.LayoutParams(-2, -2); lp.setMargins(dp(4), 0, dp(4), 0); categories.addView(b, lp)
        }
        content.addView(catScroll)
        catScroll.post { activeChip?.let { catScroll.scrollTo(maxOf(0, it.left - dp(16)), 0) } }
        content.addView(View(this).apply { setBackgroundColor(Color.rgb(105, 82, 31)); layoutParams = LinearLayout.LayoutParams(-1, dp(3)) })

        val grid = GridLayout(this).apply { columnCount = 1; setPadding(dp(10), dp(20), dp(10), dp(90)) }
        val visibleFoods = foods.filter { (if (searchQuery.isBlank()) it.category == selectedCategory else it.name.contains(searchQuery, true)) }
        visibleFoods.forEach { food ->
            val item = vertical().apply { background = rounded(cardNavy, Color.rgb(74, 61, 43), 24); clipToOutline = true }
            val picture = vertical().apply {
                gravity = Gravity.CENTER; setBackgroundColor(when (food.category) { "COMBO" -> Color.rgb(255, 194, 30); "COFFEE" -> Color.rgb(240, 222, 200); "ICE CREAM" -> Color.rgb(255, 228, 238); "COLD DRINK" -> Color.rgb(222, 238, 252); else -> Color.rgb(248, 240, 218) }); setPadding(dp(4), dp(8), dp(4), dp(8))
            }
            val photo = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(-1, dp(260))
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(null)
                contentDescription = food.name
            }
            // Emoji remains as a fallback for menu rows without an image path.
            val fallback = text(food.emoji, 96f, Color.BLACK, true).apply { gravity = Gravity.CENTER }
            picture.addView(fallback)
            if (food.imagePath.isNotBlank()) {
                picture.removeView(fallback)
                picture.addView(photo)
                loadFoodPhoto(photo, food.imagePath)
            }
            picture.addView(text(when (food.category) { "COMBO" -> "SPECIAL COMBO"; "VEG" -> "FRESH VEG"; "COFFEE" -> "FRESH COFFEE"; "ICE CREAM" -> "COOL ICE CREAM"; "COLD DRINK" -> "ICE COLD DRINK"; else -> "NON-VEG" }, 10f, Color.DKGRAY, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
            item.addView(picture, LinearLayout.LayoutParams(-1, dp(300)))
            val details = vertical().apply { setPadding(dp(11), dp(12), dp(11), dp(12)) }
            details.addView(text(food.name, 16f, Color.WHITE, true).apply { maxLines = 4 })
            val tag = text(when (food.category) { "COMBO" -> "🎁 COMBO"; "VEG" -> "🥦 VEG"; "COFFEE" -> "☕ COFFEE"; "ICE CREAM" -> "🍦 ICE CREAM"; "COLD DRINK" -> "🥤 COLD DRINK"; else -> "🔴 NON-VEG" }, 11f, if (food.category in setOf("COMBO", "COFFEE", "ICE CREAM", "COLD DRINK")) Color.WHITE else gold, true).apply {
                background = rounded(catColor(food.category, Color.rgb(43, 42, 39)), Color.TRANSPARENT, 18); setPadding(dp(8), dp(5), dp(8), dp(5)); setTextColor(if (food.category in setOf("COMBO", "COFFEE", "ICE CREAM", "COLD DRINK")) Color.WHITE else gold)
            }
            val tagWrap = horizontal().apply { setPadding(0, dp(8), 0, dp(8)); addView(tag) }
            if (food.rating > 0.0) tagWrap.addView(text("⭐ " + String.format(java.util.Locale.US, "%.1f", food.rating), 12f, Color.rgb(255, 214, 90), true).apply { setPadding(dp(10), 0, 0, 0) })
            details.addView(tagWrap)
            details.addView(text("PRICE = ₹${food.finalPrice}", 15f, gold, true).apply { background = rounded(Color.rgb(45, 43, 43), Color.TRANSPARENT, 16); setPadding(dp(9), dp(8), dp(9), dp(8)) })
            if (food.discountPercent in 1..90) {
                val offerRow = horizontal().apply { setPadding(0, dp(6), 0, 0) }
                offerRow.addView(text("₹${food.price}", 13f, muted).apply { paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG })
                offerRow.addView(text("🏷 ${food.discountPercent}% OFF", 12f, Color.WHITE, true).apply { background = rounded(Color.rgb(30, 135, 82), Color.TRANSPARENT, 14); setPadding(dp(8), dp(3), dp(8), dp(3)) }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(10), 0, 0, 0) })
                details.addView(offerRow)
            }
            details.addView(text(food.description, 12f, muted).apply { setPadding(0, dp(10), 0, dp(12)); minHeight = dp(42) })
            if (!food.available) {
                details.addView(text("OUT OF STOCK", 15f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = rounded(Color.rgb(235, 49, 89), Color.WHITE, 30); setPadding(dp(6), dp(12), dp(6), dp(12)) })
            } else {
                details.addView(button("ORDER NOW", if (food.category == "COMBO") purple else gold, if (food.category == "COMBO") Color.WHITE else Color.BLACK) {
                    cart.add(food)
                    orders.add("${food.name} — ₹${food.finalPrice}")
                    Toast.makeText(this, tr("Added to My Order (${cart.size})"), Toast.LENGTH_SHORT).show()
                    updateCartCount()
                })
            }
            item.addView(details)
            val lp = GridLayout.LayoutParams().apply { width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f); setMargins(dp(5), dp(5), dp(5), dp(12)) }
            grid.addView(item, lp)
        }
        content.addView(grid)
        if (visibleFoods.isEmpty()) content.addView(text(if (searchQuery.isBlank()) "Coming soon — new items will appear here." else "कुछ नहीं मिला", 16f, Color.rgb(200, 190, 170)).apply { gravity = Gravity.CENTER; setPadding(dp(20), dp(10), dp(20), dp(40)) })
        content.addView(privacyFooter())
        scroll.addView(content)
        val frame = android.widget.FrameLayout(this)
        frame.addView(scroll)
        val fab = text("🛒 ${cart.size}", 20f, Color.BLACK, true).apply {
            background = rounded(gold, Color.WHITE, 40); setPadding(dp(18), dp(14), dp(18), dp(14))
            setOnClickListener { showOrders() }
        }
        cartFab = fab
        frame.addView(fab, android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(14), dp(14)) })
        screen.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))
        screen.addView(bottomBar("Home"))
        setContentView(screen)
    }

    private var searchQuery = ""
    private var cartFab: TextView? = null
    private var cartTab: TextView? = null

    private fun updateCartCount() {
        cartFab?.text = "🛒 ${cart.size}"
        cartTab?.text = "Cart (${cart.size})"
    }

    private fun bottomBar(active: String): LinearLayout {
        val now = when (active) { "My Order" -> "Cart"; "Setting", "Track" -> "Account"; else -> active }
        val bar = horizontal().apply { setBackgroundColor(navy); setPadding(dp(7), dp(8), dp(7), dp(8)) }
        listOf("Home" to "🏠", "Categories" to "🔲", "Account" to "👤", "Cart" to "🛒").forEach { (label, emoji) ->
            val on = label == now
            val tile = vertical().apply {
                gravity = Gravity.CENTER; setPadding(dp(3), dp(8), dp(3), dp(8)); background = rounded(if (on) Color.rgb(63, 58, 42) else navy, Color.TRANSPARENT, 18)
                addView(text(emoji, 22f, if (on) gold else muted).apply { gravity = Gravity.CENTER })
                val name = text(if (label == "Cart") "Cart (${cart.size})" else label, 11f, if (on) Color.WHITE else muted, true).apply { gravity = Gravity.CENTER }
                if (label == "Cart") cartTab = name
                addView(name)
                setOnClickListener {
                    customerTrackingToken = null; gpsHandler.removeCallbacks(customerTrackingRefresh)
                    when (label) { "Home" -> showCustomerHome(); "Categories" -> showCategories(); "Account" -> showAccount(); else -> showOrders() }
                }
            }
            weighted(tile)
            bar.addView(tile)
        }
        return bar
    }

    private fun menuScreen(title: String, active: String, items: List<Pair<String, () -> Unit>>) {
        val root = secondaryScreen(title, "", active)
        val content = (root.getChildAt(0) as ScrollView).getChildAt(0) as LinearLayout
        items.forEach { (label, action) ->
            content.addView(button(label, cardNavy) { action() }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(10)) })
        }
        setContentView(root)
    }

    private fun showCategories() {
        val root = secondaryScreen("Categories", "", "Categories")
        val content = (root.getChildAt(0) as ScrollView).getChildAt(0) as LinearLayout
        listOf("COMBO" to "🎁", "VEG" to "🥦", "NON-VEG" to "🍗", "COFFEE" to "☕", "ICE CREAM" to "🍦", "COLD DRINK" to "🥤").forEach { (key, emoji) ->
            val row = horizontal().apply { gravity = Gravity.CENTER_VERTICAL; background = rounded(cardNavy, Color.rgb(74, 61, 43), 18); setPadding(dp(12), dp(10), dp(12), dp(10)) }
            val food = foods.firstOrNull { it.category == key && it.imagePath.isNotBlank() }
            val pic: View = if (food != null) ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; loadFoodPhoto(this, food.imagePath) }
                else text(emoji, 34f, Color.WHITE, true).apply { gravity = Gravity.CENTER }
            row.addView(pic, LinearLayout.LayoutParams(dp(72), dp(72)))
            row.addView(text(key, 18f, Color.WHITE, true).apply { setPadding(dp(16), 0, 0, 0) }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(text("›", 28f, gold, true))
            row.setOnClickListener { selectedCategory = key; searchQuery = ""; showCustomerHome() }
            content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(10)) })
        }
        setContentView(root)
    }

    private fun showAccount() {
        menuScreen("My Account", "Account", listOf<Pair<String, () -> Unit>>(
            "📦 My Orders" to { showMyOrders() },
            "🗺️ Track Order" to { showHelp() },
            "📍 My Address" to { showAddressPicker({ showAccount() }, { showAccount() }) },
            "⚙️ Settings" to { showSettings() },
            "🗑 मेरा डेटा हटाएं" to { confirmDeleteMyData() }
        ))
        // Account background photo
        val root = findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) as LinearLayout
        val scroll = root.getChildAt(0) as ScrollView
        root.removeViewAt(0)
        val frame = android.widget.FrameLayout(this)
        frame.addView(ImageView(this).apply {
            setImageResource(resources.getIdentifier("account_bg", "drawable", packageName))
            scaleType = ImageView.ScaleType.CENTER_CROP
        }, android.widget.FrameLayout.LayoutParams(-1, -1))
        frame.addView(View(this).apply { setBackgroundColor(Color.argb(70, 0, 0, 0)) }, android.widget.FrameLayout.LayoutParams(-1, -1))
        // चेहरा दिखे इसलिए बटन थोड़ा नीचे से शुरू होंगे
        (scroll.getChildAt(0) as LinearLayout).addView(View(this), 3, LinearLayout.LayoutParams(-1, dp(230)))
        frame.addView(scroll, android.widget.FrameLayout.LayoutParams(-1, -1))
        root.addView(frame, 0, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun syncOrderHistory(screen: View) {
        val all = JSONArray(prefs.getString("order_history", "[]"))
        val tokens = (0 until all.length()).map { all.getJSONObject(it).optString("token") }
        if (tokens.isEmpty()) return
        io.execute {
            val gone = HashSet<String>()
            for (t in tokens) {
                try { SupabaseApi.trackCustomerOrder(t) } catch (e: Exception) {
                    if (e.message?.contains("Order not found for this tracking code") == true) gone.add(t)
                }
            }
            if (gone.isEmpty()) return@execute
            runOnUiThread {
                val now = JSONArray(prefs.getString("order_history", "[]"))
                val keep = JSONArray()
                for (i in 0 until now.length()) {
                    val o = now.getJSONObject(i)
                    if (o.optString("token") !in gone) keep.put(o)
                }
                val edit = prefs.edit().putString("order_history", keep.toString())
                val last = prefs.getString("last_customer_tracking_token", null)
                if (last != null && last in gone) edit.remove("last_customer_tracking_token")
                edit.apply()
                if (screen.isAttachedToWindow) showMyOrders()
            }
        }
    }

    private fun showMyOrders() {
        val empty = prefs.getString("order_history", "[]") == "[]"
        val root = secondaryScreen("My Orders", if (empty) "अभी कोई ऑर्डर नहीं है।" else "", "Account")
        addOrderHistory((root.getChildAt(0) as ScrollView).getChildAt(0) as LinearLayout)
        setContentView(root)
        syncOrderHistory(root)
    }

    private fun secondaryScreen(title: String, body: String, active: String): LinearLayout {
        val root = vertical().apply { setBackgroundColor(Color.rgb(4, 8, 11)) }
        val content = vertical().apply { setPadding(dp(20), dp(25), dp(20), dp(25)) }
        content.addView(text("24 MEMORY RECORD CAFE", 14f, gold, true))
        content.addView(text(title, 26f, Color.WHITE, true).apply { setPadding(0, dp(14), 0, dp(18)) })
        content.addView(text(body, 16f, muted).apply { setPadding(0, 0, 0, dp(20)) })
        root.addView(ScrollView(this).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(bottomBar(active))
        return root
    }
    /** Subtotal, discount saved, delivery charge and grand total for the current cart. */
    private fun billSummary(): LinearLayout {
        val mrp = cart.sumOf { it.price }; val sub = cart.sumOf { it.finalPrice }; val saved = mrp - sub
        val box = vertical().apply { background = rounded(cardNavy, Color.rgb(74, 61, 43), 18); setPadding(dp(14), dp(12), dp(14), dp(12)) }
        fun line(a: String, b: String, c: Int, big: Boolean = false) {
            val r = horizontal()
            r.addView(text(a, if (big) 20f else 15f, c, big), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(text(b, if (big) 20f else 15f, c, big)); box.addView(r)
        }
        line(tr("Subtotal"), "₹$mrp", Color.WHITE)
        if (saved > 0) line(tr("You save"), "− ₹$saved", Color.rgb(90, 220, 140))
        line(tr("Delivery charge"), if (deliveryFee > 0) "+ ₹$deliveryFee" else tr("FREE"), Color.WHITE)
        box.addView(View(this).apply { setBackgroundColor(Color.rgb(74, 61, 43)); layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { setMargins(0, dp(8), 0, dp(8)) } })
        line("TOTAL", "₹${sub + deliveryFee}", gold, true)
        return box
    }

    private fun saveOrderHistory(token: String, address: String) {
        val items = JSONArray()
        cart.groupBy { it.name to it.category }.values.forEach { g ->
            val f = g.first()
            items.put(JSONObject().put("name", f.name).put("image", f.imagePath).put("price", f.finalPrice).put("qty", g.size))
        }
        val order = JSONObject().put("token", token).put("address", address).put("time", System.currentTimeMillis())
            .put("fee", deliveryFee).put("total", cart.sumOf { it.finalPrice } + deliveryFee).put("items", items)
        val old = JSONArray(prefs.getString("order_history", "[]"))
        val all = JSONArray().put(order)
        for (i in 0 until minOf(old.length(), 19)) all.put(old.getJSONObject(i))
        prefs.edit().putString("order_history", all.toString()).apply()
    }

    private fun addOrderHistory(content: LinearLayout) {
        val all = JSONArray(prefs.getString("order_history", "[]"))
        if (all.length() == 0) return
        content.addView(text("मेरे पुराने ऑर्डर", 20f, Color.WHITE, true).apply { setPadding(0, dp(18), 0, dp(10)) })
        for (i in 0 until all.length()) {
            val o = all.getJSONObject(i)
            val card = vertical().apply { background = rounded(cardNavy, Color.rgb(74, 61, 43), 18); setPadding(dp(14), dp(12), dp(14), dp(12)) }
            val date = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(o.getLong("time")))
            card.addView(text("✔ Order Placed • $date", 14f, Color.rgb(90, 220, 140), true))
            val items = o.getJSONArray("items")
            for (j in 0 until items.length()) {
                val it = items.getJSONObject(j)
                val row = horizontal().apply { setPadding(0, dp(10), 0, 0) }
                val photo = ImageView(this)
                loadFoodPhoto(photo, it.getString("image"))
                row.addView(photo, LinearLayout.LayoutParams(dp(72), dp(72)))
                row.addView(text("${it.getString("name")}\n₹${it.getInt("price")} × ${it.getInt("qty")}", 15f, Color.WHITE, true).apply { setPadding(dp(12), 0, 0, 0) }, LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(row)
            }
            card.addView(text("Delivery: ₹${o.getInt("fee")}    TOTAL: ₹${o.getInt("total")}", 16f, gold, true).apply { setPadding(0, dp(10), 0, dp(4)) })
            card.addView(text("📍 ${o.getString("address")}", 13f, muted))
            card.addView(button("TRACK ORDER", Color.rgb(31, 105, 150)) { trackCustomerOrder(o.getString("token")) })
            content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(12)) })
        }
    }

    private fun showOrders() {
        val root = secondaryScreen("My Order", if (cart.isEmpty()) "Your cart is empty. Go to Home and tap ORDER NOW." else "", "My Order")
        val content = (root.getChildAt(0) as ScrollView).getChildAt(0) as LinearLayout
        cart.groupBy { it.name to it.category }.values.forEach { group ->
            val f = group.first()
            val qty = group.size
            val line = "${f.name} — ₹${f.finalPrice}"
            val card = vertical().apply { background = rounded(cardNavy, Color.rgb(74, 61, 43), 18); setPadding(dp(14), dp(12), dp(14), dp(12)) }
            if (f.imagePath.isNotBlank()) {
                val cartPhoto = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; contentDescription = f.name }
                card.addView(cartPhoto, LinearLayout.LayoutParams(-1, dp(140)).apply { setMargins(0, 0, 0, dp(8)) })
                loadFoodPhoto(cartPhoto, f.imagePath)
            } else card.addView(text(f.emoji, 43f, Color.WHITE, true))
            card.addView(text(f.name, 17f, Color.WHITE, true))
            card.addView(text("₹${f.finalPrice} × $qty = ₹${f.finalPrice * qty}", 15f, gold, true))
            val row = horizontal()
            row.addView(button("−", Color.rgb(63, 58, 42), Color.WHITE) {
                if (qty > 1) { cart.removeAt(cart.indexOfLast { it.name == f.name && it.category == f.category }); orders.remove(line); showOrders() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(text("$qty", 18f, Color.WHITE, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(button("+", gold, Color.BLACK) { cart.add(f); orders.add(line); showOrders() }, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(row)
            card.addView(button("REMOVE", Color.rgb(170, 48, 55)) {
                cart.removeAll { it.name == f.name && it.category == f.category }; orders.removeAll { it == line }; showOrders()
            })
            content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(12)) })
        }
        if (cart.isNotEmpty()) {
            content.addView(billSummary())
            content.addView(button("REMOVE ALL ITEMS", Color.rgb(170, 48, 55)) { cart.clear(); orders.clear(); showOrders() })
            content.addView(button("PROCEED TO CHECKOUT", purple) { showCustomerCheckout() })
        }
        addOrderHistory(content)
        val savedToken = prefs.getString("last_customer_tracking_token", null)
        if (!savedToken.isNullOrBlank()) content.addView(button("TRACK LAST ORDER", Color.rgb(31, 105, 150)) { trackCustomerOrder(savedToken) })
        content.addView(text("🎧 CUSTOMER CARE", 17f, gold, true).apply { setPadding(0, dp(20), 0, dp(8)) })
        content.addView(button("📞 CALL +91 77977 58404", Color.rgb(31, 105, 150)) {
            try { startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:+917797758404"))) }
            catch (_: Exception) { Toast.makeText(this, "+917797758404", Toast.LENGTH_LONG).show() }
        })
        content.addView(button("💬 WHATSAPP", Color.rgb(30, 135, 82)) {
            try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/917797758404"))) }
            catch (_: Exception) { Toast.makeText(this, "+917797758404", Toast.LENGTH_LONG).show() }
        })
        setContentView(root)
    }

    // ================= Customer checkout + Zomato-style address picker =================
    private val redAccent = Color.rgb(239, 79, 95)
    private val geoHandler = Handler(Looper.getMainLooper())

    private fun nominatim(path: String): String {
        val c = URL("https://nominatim.openstreetmap.org/$path").openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "24MemoryRecordCafe-Android/1.0")
        c.setRequestProperty("Accept-Language", Lang.current)
        c.connectTimeout = 8000; c.readTimeout = 12000
        return try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
    }

    private fun searchPlaces(q: String, onPick: (Double, Double) -> Unit) {
        photoExecutor.execute {
            val arr = try { JSONArray(nominatim("search?format=jsonv2&limit=6&countrycodes=in&q=" + URLEncoder.encode(q, "UTF-8"))) } catch (_: Exception) { JSONArray() }
            runOnUiThread {
                if (arr.length() == 0) { Toast.makeText(this, tr("No results found"), Toast.LENGTH_SHORT).show() }
                else {
                    val labels = Array(arr.length()) { arr.getJSONObject(it).optString("display_name") }
                    AlertDialog.Builder(this).setTitle(tr("Select a location")).setItems(labels) { _, i ->
                        val o = arr.getJSONObject(i); onPick(o.getDouble("lat"), o.getDouble("lon"))
                    }.show()
                }
            }
        }
    }


    /** Play Store "prominent disclosure": system permission se pehle saaf kaaran dikhata hai. */
    private fun askLocationPermission(requestCode: Int, forStaff: Boolean) {
        val msg = if (forStaff)
            tr("डिलीवरी के दौरान आपकी लाइव लोकेशन ग्राहक को ट्रैकिंग दिखाने के लिए ली जाती है। यह सिर्फ तब चलती है जब आप Live GPS शुरू करते हैं, और ऑर्डर पूरा होने पर हट जाती है।")
        else
            tr("आपकी लोकेशन सिर्फ इस ऑर्डर की डिलीवरी का पता तय करने के लिए ली जाती है। ऑर्डर पूरा होने के 24 घंटे बाद यह हटा दी जाती है।")
        android.app.AlertDialog.Builder(this)
            .setTitle(tr("लोकेशन क्यों चाहिए?"))
            .setMessage(msg)
            .setPositiveButton(tr("आगे बढ़ें")) { _, _ ->
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), requestCode)
            }
            .setNegativeButton(tr("अभी नहीं"), null)
            .show()
    }

    private fun openPrivacyPolicy() {
        val url = BuildConfig.PRIVACY_POLICY_URL
        if (url.isBlank()) { Toast.makeText(this, tr("Privacy policy लिंक सेट नहीं है"), Toast.LENGTH_LONG).show(); return }
        try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
        catch (_: Exception) { Toast.makeText(this, tr("Browser नहीं मिला"), Toast.LENGTH_SHORT).show() }
    }

    private fun confirmDeleteMyData() {
        val token = prefs.getString("last_customer_tracking_token", null)
        if (token.isNullOrBlank()) { Toast.makeText(this, tr("हटाने के लिए कोई ऑर्डर नहीं मिला"), Toast.LENGTH_LONG).show(); return }
        android.app.AlertDialog.Builder(this)
            .setTitle(tr("मेरा डेटा हटाएं"))
            .setMessage(tr("आपका नाम, फोन, पता और लोकेशन हट जाएंगे। यह पूरा हो चुके या रद्द ऑर्डर पर ही हो सकता है। आगे बढ़ें?"))
            .setPositiveButton(tr("हाँ, हटाएं")) { _, _ ->
                io.execute { try {
                    SupabaseApi.deleteMyData(token)
                    runOnUiThread {
                        prefs.edit().remove("last_customer_tracking_token").apply()
                        Toast.makeText(this, tr("आपका डेटा हटा दिया गया"), Toast.LENGTH_LONG).show()
                        showCustomerHome()
                    }
                } catch (e: Exception) {
                    runOnUiThread { Toast.makeText(this, (e.message ?: "Error").removePrefix("HTTP 409: "), Toast.LENGTH_LONG).show() }
                } }
            }
            .setNegativeButton(tr("रद्द करें"), null)
            .show()
    }

    private fun privacyFooter(): LinearLayout = vertical().apply {
        setPadding(dp(16), dp(10), dp(16), dp(14))
        addView(button("🔒 PRIVACY POLICY", Color.rgb(40, 52, 64)) { openPrivacyPolicy() })
    }

    /** Live GPS fix: पहले last-known (2 मिनट के अंदर की), नहीं तो नया GPS/Network fix. */
    private fun fetchCurrentLocation(onLoc: (Double, Double) -> Unit) {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            askLocationPermission(713, false)
            Toast.makeText(this, tr("Location permission दें, फिर \"Use current location\" दबाएँ"), Toast.LENGTH_LONG).show(); return
        }
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { try { lm.isProviderEnabled(it) } catch (_: Exception) { false } }
        val recent = providers.mapNotNull { try { lm.getLastKnownLocation(it) } catch (_: Exception) { null } }
            .filter { System.currentTimeMillis() - it.time <= 2 * 60 * 1000L }.maxByOrNull { it.time }
        if (recent != null) { onLoc(recent.latitude, recent.longitude); return }
        if (providers.isEmpty()) { Toast.makeText(this, tr("GPS चालू करें और कुछ देर बाद फिर कोशिश करें"), Toast.LENGTH_LONG).show(); return }
        Toast.makeText(this, tr("Locating…"), Toast.LENGTH_SHORT).show()
        var done = false
        val listener = object : android.location.LocationListener {
            override fun onLocationChanged(l: android.location.Location) {
                if (done) return
                done = true; try { lm.removeUpdates(this) } catch (_: Exception) {}
                onLoc(l.latitude, l.longitude)
            }
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        try { providers.forEach { lm.requestLocationUpdates(it, 0L, 0f, listener, Looper.getMainLooper()) } } catch (_: Exception) { return }
        geoHandler.postDelayed({
            if (!done) { done = true; try { lm.removeUpdates(listener) } catch (_: Exception) {}
                Toast.makeText(this, tr("Current location नहीं मिली। GPS/Location चालू करके फिर कोशिश करें।"), Toast.LENGTH_LONG).show() }
        }, 20000L)
    }

    private fun showAddressPicker(onBack: () -> Unit, onSaved: () -> Unit) {
        val light = Color.rgb(244, 245, 250); val ink = Color.rgb(32, 38, 58); val grey = Color.rgb(102, 110, 128)
        val root = vertical().apply { setBackgroundColor(light) }
        val head = horizontal().apply { setPadding(dp(14), dp(14), dp(14), dp(8)) }
        head.addView(text("←", 28f, ink, true).apply { setPadding(0, 0, dp(16), 0); setOnClickListener { onBack() } })
        head.addView(text("Select delivery location", 20f, ink, true))
        root.addView(head)

        val search = EditText(this).apply {
            hint = tr("Search for area, street name…"); setSingleLine(); textSize = 15f
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setTextColor(ink); setHintTextColor(grey)
            background = rounded(Color.WHITE, Color.rgb(220, 223, 232), 16); setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        root.addView(search, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(14), dp(4), dp(14), dp(10)) })

        val mapFrame = FrameLayout(this)
        val web = newMap(showFocus = false)
        mapFrame.addView(web, FrameLayout.LayoutParams(-1, -1))
        val pinH = dp(54)
        mapFrame.addView(ImageView(this).apply { setImageBitmap(MapIcons.pinBitmap(this@MainActivity, Color.rgb(217, 48, 37), false)) },
            FrameLayout.LayoutParams(dp(40), pinH, Gravity.CENTER).apply { bottomMargin = pinH })
        val tip = text("Move pin to your exact delivery location", 13f, Color.WHITE, true).apply {
            background = rounded(Color.rgb(24, 24, 28), Color.TRANSPARENT, 12); setPadding(dp(14), dp(9), dp(14), dp(9))
        }
        mapFrame.addView(tip, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER).apply { bottomMargin = dp(150) })
        val useCur = text("🎯 Use current location", 15f, redAccent, true).apply {
            background = rounded(Color.WHITE, Color.rgb(230, 232, 238), 26); setPadding(dp(18), dp(10), dp(18), dp(10))
        }
        mapFrame.addView(useCur, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(12) })
        root.addView(mapFrame, LinearLayout.LayoutParams(-1, 0, 1f))

        val panel = vertical().apply { setPadding(dp(16), dp(12), dp(16), dp(8)); background = rounded(Color.WHITE, Color.TRANSPARENT, 24) }
        panel.addView(text("Delivery details", 13f, grey))
        val areaText = text("Locating…", 16f, ink, true).apply { setPadding(0, dp(6), 0, dp(8)); maxLines = 3 }
        panel.addView(areaText)
        fun field(h: String, type: Int): EditText = EditText(this).apply {
            hint = tr(h); inputType = type; textSize = 15f; setTextColor(ink); setHintTextColor(grey)
            background = rounded(Color.WHITE, Color.rgb(205, 209, 220), 14); setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val details = field("Address details* (Floor, House no.)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        val nameEt = field("Receiver name", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        val phoneEt = field("Receiver mobile number", InputType.TYPE_CLASS_PHONE)
        details.setText(prefs.getString("saved_customer_details", "") ?: "")
        nameEt.setText(prefs.getString("saved_customer_name", "") ?: "")
        phoneEt.setText(prefs.getString("saved_customer_phone", "") ?: "")
        // Draft: likhte hi save, wapas aane par waisa hi.
        listOf(details to "saved_customer_details", nameEt to "saved_customer_name", phoneEt to "saved_customer_phone").forEach { (box, key) ->
            box.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun afterTextChanged(e: android.text.Editable?) { prefs.edit().putString(key, e.toString()).apply() }
            })
        }
        fun lp() = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) }
        panel.addView(details, lp())
        panel.addView(text("Receiver details for this address", 13f, grey).apply { setPadding(0, dp(6), 0, 0) })
        panel.addView(nameEt, lp()); panel.addView(phoneEt, lp())

        var lat = prefs.getString("saved_customer_lat", null)?.toDoubleOrNull() ?: 22.5958
        var lon = prefs.getString("saved_customer_lon", null)?.toDoubleOrNull() ?: 88.2636
        var area = prefs.getString("saved_customer_area", "") ?: ""
        var reports = 0
        var pending: Runnable? = null
        val onCenter: (Double, Double) -> Unit = { la, lo ->
            lat = la; lon = lo
            if (++reports > 2) tip.visibility = View.GONE
            areaText.text = tr("Locating…")
            pending?.let { geoHandler.removeCallbacks(it) }
            val r = Runnable {
                photoExecutor.execute {
                    val a = try { JSONObject(nominatim("reverse?format=jsonv2&zoom=18&lat=$la&lon=$lo")).optString("display_name", "") } catch (_: Exception) { "" }
                    runOnUiThread { if (la == lat && lo == lon) { area = a; areaText.text = if (a.isBlank()) "📍 %.5f, %.5f".format(Locale.US, la, lo) else a } }
                }
            }
            pending = r; geoHandler.postDelayed(r, 700L)
        }
        web.onCenterChanged = onCenter

        useCur.setOnClickListener { fetchCurrentLocation { la, lo -> web.setMe(la, lo); web.moveTo(la, lo, 18f, true) } }
        search.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                val q = search.text.toString().trim()
                if (q.isNotBlank()) searchPlaces(q) { la, lo -> web.moveTo(la, lo, 17f, true) }
                true
            } else false
        }
        panel.addView(button("Save address", redAccent) {
            val d = details.text.toString().trim(); val n = nameEt.text.toString().trim(); val ph = phoneEt.text.toString().trim()
            if (!lat.isFinite() || !lon.isFinite()) { Toast.makeText(this, tr("Valid location उपलब्ध नहीं है"), Toast.LENGTH_LONG).show(); return@button }
            if (d.isBlank()) { Toast.makeText(this, tr("Enter address details (floor / house no.)"), Toast.LENGTH_LONG).show(); return@button }
            if (n.isBlank() || ph.filter { it.isDigit() }.length < 10) { Toast.makeText(this, tr("Receiver name and a valid 10-digit mobile number are required"), Toast.LENGTH_LONG).show(); return@button }
            val full = if (area.isBlank()) d else "$d, $area"
            prefs.edit().putString("saved_customer_name", n).putString("saved_customer_phone", ph).putString("saved_customer_details", d)
                .putString("saved_customer_area", area).putString("saved_customer_address", full)
                .putString("saved_customer_lat", lat.toString()).putString("saved_customer_lon", lon.toString()).apply()
            onSaved()
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(10), 0, dp(6)) })
        root.addView(ScrollView(this).apply { addView(panel) }, LinearLayout.LayoutParams(-1, 0, 1.25f))

        web.moveTo(lat, lon, 17f, false)
        setContentView(root)
        // पहली बार (कोई saved address नहीं) तो current GPS पर अपने-आप चला जाए.
        if (prefs.getString("saved_customer_lat", null).isNullOrBlank()) {
            geoHandler.postDelayed({ fetchCurrentLocation { la, lo -> web.setMe(la, lo); web.moveTo(la, lo, 18f, true) } }, 900L)
        }
    }

    private fun showCustomerCheckout() {
        val n = prefs.getString("saved_customer_name", "") ?: ""
        val ph = prefs.getString("saved_customer_phone", "") ?: ""
        val addr = prefs.getString("saved_customer_address", "") ?: ""
        val lat = prefs.getString("saved_customer_lat", null)?.toDoubleOrNull()
        val lon = prefs.getString("saved_customer_lon", null)?.toDoubleOrNull()
        if (lat == null || lon == null || addr.isBlank() || n.isBlank() || ph.filter { it.isDigit() }.length < 10) {
            showAddressPicker({ showOrders() }, { showCustomerCheckout() }); return
        }
        val root = secondaryScreen("Checkout", "", "My Order")
        val content = (root.getChildAt(0) as ScrollView).getChildAt(0) as LinearLayout
        content.addView(text("📍 Delivery address", 16f, gold, true))
        val card = vertical().apply { background = rounded(cardNavy, Color.rgb(74, 61, 43), 18); setPadding(dp(14), dp(12), dp(14), dp(12)) }
        card.addView(text("$n • $ph", 16f, Color.WHITE, true))
        card.addView(text(addr, 14f, muted).apply { setPadding(0, dp(6), 0, dp(6)) })
        card.addView(text("✔ GPS location saved", 13f, Color.rgb(90, 220, 140), true))
        content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(8), 0, dp(12)) })
        content.addView(button("CHANGE ADDRESS", Color.rgb(31, 105, 150)) { showAddressPicker({ showCustomerCheckout() }, { showCustomerCheckout() }) })
        content.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(12)) })
        content.addView(billSummary().apply { setPadding(0, 0, 0, dp(10)) })
        var placing = false
        content.addView(button("PLACE ORDER", purple) {
            if (placing) return@button
            if (cart.isEmpty()) { Toast.makeText(this, tr("नाम, सही फोन, पता और items जरूरी हैं"), Toast.LENGTH_LONG).show(); return@button }
            placing = true
            val items = JSONArray().apply { cart.forEach { put(JSONObject().put("name", it.name).put("category", it.category).put("unit_price", it.finalPrice).put("quantity", 1)) } }
            val payload = JSONObject().put("action", "create").put("customer_name", n).put("customer_phone", ph).put("delivery_address", addr)
                .put("customer_latitude", lat).put("customer_longitude", lon).put("items", items)
            io.execute { try {
                val result = SupabaseApi.customerOrder(payload)
                val tracking = result.getString("tracking_token")
                prefs.edit().putString("last_customer_tracking_token", tracking).apply()
                saveOrderHistory(tracking, addr)
                cart.clear(); orders.clear()
                runOnUiThread {
                    showPayment(tracking)
                }
            } catch (e: Exception) { runOnUiThread { placing = false; Toast.makeText(this, tr(e.message ?: "Order failed"), Toast.LENGTH_LONG).show() } } }
        })
        setContentView(root)
    }

    private var customerTrackingToken: String? = null
    private var customerTrackingStatus: TextView? = null
    private var customerTrackingMap: CafeMapView? = null
    private var trackRiderLat = Double.NaN
    private var trackRiderLon = Double.NaN
    private var trackCustLat = Double.NaN
    private var trackCustLon = Double.NaN
    private val customerTrackingRefresh = object : Runnable {
        override fun run() {
            val token = customerTrackingToken ?: return
            refreshCustomerTracking(token)
            gpsHandler.postDelayed(this, 5000L)
        }
    }

    /** Opens Google Maps turn-by-turn navigation to a destination (used by the delivery boy). */
    private fun startNavigation(lat: Double, lon: Double) {
        if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            Toast.makeText(this, tr("Valid location उपलब्ध नहीं है"), Toast.LENGTH_LONG).show(); return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("google.navigation:q=$lat,$lon&mode=d")).setPackage("com.google.android.apps.maps"))
        } catch (_: Exception) {
            try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lon&travelmode=driving"))) }
            catch (_: Exception) { Toast.makeText(this, tr("Map app नहीं मिला"), Toast.LENGTH_SHORT).show() }
        }
    }

    /** Customer tracking page: shows only the delivery status + live GPS point and live route on the map (refresh every 5 seconds). */
    private fun trackCustomerOrder(token: String) {
        customerTrackingToken = token
        trackRiderLat = Double.NaN; trackRiderLon = Double.NaN; trackCustLat = Double.NaN; trackCustLon = Double.NaN
        gpsHandler.removeCallbacks(customerTrackingRefresh)
        val root = vertical().apply { setBackgroundColor(Color.rgb(4, 8, 11)) }
        val heading = vertical().apply { setPadding(dp(18), dp(18), dp(18), dp(10)) }
        heading.addView(text("24 MEMORY RECORD CAFE", 14f, gold, true))
        customerTrackingStatus = text("ऑर्डर की स्थिति लोड हो रही है…", 20f, Color.WHITE, true).apply { setPadding(0, dp(10), 0, dp(4)) }
        heading.addView(customerTrackingStatus!!)
        root.addView(heading)
        customerTrackingMap = newMap()
        root.addView(customerTrackingMap, LinearLayout.LayoutParams(-1, 0, 1f))
        // Shop (cafe) location -> map shows the shop, the path already covered and whether the rider has left the shop
        io.execute { try {
            val parts = (SupabaseApi.publicSettings().optJSONObject("settings")?.optString("cafe_location", "") ?: "").split(",").map { it.trim().toDoubleOrNull() }
            val sLat = parts.getOrNull(0); val sLon = parts.getOrNull(1)
            if (parts.size >= 2 && sLat != null && sLon != null) runOnUiThread { if (customerTrackingToken == token) customerTrackingMap?.setShop(sLat, sLon) }
        } catch (_: Exception) { } }
        val actions = vertical().apply { setPadding(dp(12), dp(8), dp(12), dp(8)) }
        actions.addView(button("🎯 डिलीवरी बॉय पर फोकस", Color.rgb(31, 105, 150)) { customerTrackingMap?.recenter() })
        actions.addView(button("🧭 GOOGLE MAPS में रूट खोलें", Color.rgb(20, 130, 80)) {
            if (trackRiderLat.isFinite() && trackRiderLon.isFinite() && trackCustLat.isFinite() && trackCustLon.isFinite()) {
                try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/maps/dir/?api=1&origin=$trackRiderLat,$trackRiderLon&destination=$trackCustLat,$trackCustLon&travelmode=driving"))) }
                catch (_: Exception) { Toast.makeText(this, tr("Map app नहीं मिला"), Toast.LENGTH_SHORT).show() }
            } else Toast.makeText(this, tr("डिलीवरी बॉय की लाइव GPS अभी उपलब्ध नहीं है"), Toast.LENGTH_SHORT).show()
        })
        actions.addView(button("🔒 PRIVACY POLICY", Color.rgb(40, 52, 64)) { openPrivacyPolicy() })
        actions.addView(button("🗑 मेरा डेटा हटाएं", Color.rgb(120, 40, 40)) { confirmDeleteMyData() })
        actions.addView(button("💳 PAYMENT", gold, Color.BLACK) { customerTrackingToken = null; gpsHandler.removeCallbacks(customerTrackingRefresh); showPayment(token) })
        actions.addView(button("BACK TO HOME", navy) { customerTrackingToken = null; gpsHandler.removeCallbacks(customerTrackingRefresh); showCustomerHome() })
        root.addView(actions)
        root.addView(bottomBar("Track"))
        setContentView(root)
        refreshCustomerTracking(token)
        gpsHandler.postDelayed(customerTrackingRefresh, 5000L)
    }

    private fun refreshCustomerTracking(token: String) {
        io.execute { try {
            val result = SupabaseApi.trackCustomerOrder(token)
            val loc = result.optJSONObject("location")
            val status = result.optString("status", "unknown")
            val statusText = when (status) {
                "placed" -> "ऑर्डर प्राप्त हुआ"
                "accepted" -> "ऑर्डर स्वीकार हो गया"
                "preparing" -> "📦 आपका ऑर्डर पैक हो रहा है"
                "ready_for_pickup" -> "ऑर्डर पिकअप के लिए तैयार है"
                "picked_up", "out_for_delivery" -> "🛵 डिलीवरी बॉय ऑर्डर लेकर निकल चुका है"
                "delivered" -> "✅ ऑर्डर पहुँच गया"
                "cancelled" -> "❌ यह ऑर्डर रद्द कर दिया गया है"
                else -> "ऑर्डर स्थिति: $status"
            }
            val customerLat = result.optDouble("customer_latitude", Double.NaN)
            val customerLon = result.optDouble("customer_longitude", Double.NaN)
            runOnUiThread {
                if (customerTrackingToken != token) return@runOnUiThread
                val waitGps = (status == "picked_up" || status == "out_for_delivery") && loc == null
                customerTrackingStatus?.text = tr(statusText) + (if (waitGps) tr("\n📡 डिलीवरी बॉय की GPS लोकेशन का इंतज़ार…") else "")
                if (status == "delivered" || status == "cancelled") gpsHandler.removeCallbacks(customerTrackingRefresh)
                if (customerLat.isFinite() && customerLon.isFinite()) {
                    trackCustLat = customerLat; trackCustLon = customerLon
                    customerTrackingMap?.setCustomer(customerLat, customerLon)
                }
                if (loc != null) {
                    val lat = loc.optDouble("latitude", Double.NaN)
                    val lon = loc.optDouble("longitude", Double.NaN)
                    if (lat.isFinite() && lon.isFinite()) {
                        trackRiderLat = lat; trackRiderLon = lon
                        customerTrackingMap?.setRider(lat, lon)
                    }
                }
            }
        } catch (e: Exception) {
            runOnUiThread { if (customerTrackingToken == token) customerTrackingStatus?.text = tr("कनेक्शन उपलब्ध नहीं है, फिर कोशिश हो रही है…") }
        } }
    }

    private fun showHelp() {
        val token = prefs.getString("last_customer_tracking_token", null)
        if (!token.isNullOrBlank()) trackCustomerOrder(token)
        else {
            val root = secondaryScreen("Live Order Tracking", "ऑर्डर देने के बाद यहाँ से डिलीवरी बॉय की लाइव लोकेशन देखें। ऑर्डर अभी नहीं दिया है तो पहले Home से खाना चुनकर ऑर्डर करें।", "Track")
            val content = root.getChildAt(0) as ScrollView
            (content.getChildAt(0) as LinearLayout).addView(button("GO TO MY ORDER", Color.rgb(31, 105, 150)) { showOrders() })
            setContentView(root)
        }
    }
    private fun showSettings() {
        val root = secondaryScreen("Settings", "Customer app settings and admin tools.", "Setting")
        val content = root.getChildAt(0) as ScrollView
        val inside = content.getChildAt(0) as LinearLayout
        inside.addView(languageButton { showSettings() })
        inside.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(12)) })
        inside.addView(button("🔐 ADMIN LOGIN", gold, Color.BLACK) { showAdminLogin() })
        inside.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(12)) })
        inside.addView(button("BACK TO HOME", purple) { showCustomerHome() })
        setContentView(root)
    }
    private fun showAdminLogin() {
        // Master Owner / Business Admin / Delivery Boy — तीनों के लिए एक ही Login; role अपने-आप पहचाना जाता है.
        showStaffLoginForm()
    }

    private val io = Executors.newSingleThreadExecutor()
    private val sessionPrefs by lazy { getSharedPreferences("cafe_staff_session", MODE_PRIVATE) }
    private var staffUserId: String = ""
    private var staffToken: String = ""
    private var cafeAddress: String = ""
    private var cafeLocation: String = ""
    private var proofOrderId: String? = null
    private var proofFile: java.io.File? = null
    private val reqProof = 7311
    private var staffRole: String = ""
    private var staffName: String = ""
    // Temporary local demo mode: no staff password or Supabase staff session.
    private var demoMode: Boolean = false
    private val gpsHandler = Handler(Looper.getMainLooper())
    private val gpsRefreshTask = object : Runnable { override fun run() { if (staffRole == "master" || staffRole == "admin") showLiveLocations() } }

    private var staffRefreshToken: String = ""
    private var ordersRoot: View? = null
    private val orderRefreshTask = object : Runnable {
        override fun run() {
            val r = ordersRoot
            if (r != null && r.isAttachedToWindow && !demoMode && (staffRole == "master" || staffRole == "admin")) showLiveOrders()
        }
    }

    private fun showStaffLoginForm(allowResume: Boolean = true) {
        if (allowResume && resumeStaffSessionIfSaved()) return
        val box = vertical().apply { setPadding(dp(16), dp(8), dp(16), 0) }
        val user = EditText(this).apply { hint = tr("Username / Login ID"); inputType = InputType.TYPE_CLASS_TEXT; setSingleLine() }
        val pass = EditText(this).apply { hint = tr("Password"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD; setSingleLine() }
        box.addView(user); box.addView(pass)
        AlertDialog.Builder(this)
            .setTitle(tr("Admin Login"))
            .setView(box)
            .setPositiveButton(tr("LOGIN"), null)
            .setNegativeButton(tr("CANCEL"), null)
            .setNeutralButton(tr("भूल गए? (Master)"), null)
            .create().also { d ->
                d.setOnShowListener {
                    d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { d.dismiss(); showMasterRecoveryForm() }
                    d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val id = user.text.toString().trim()
                        val pw = pass.text.toString()
                        if (id.isBlank() || pw.isBlank()) { Toast.makeText(this, tr("Username और Password डालें"), Toast.LENGTH_LONG).show(); return@setOnClickListener }
                        Toast.makeText(this, tr("Login हो रहा है…"), Toast.LENGTH_SHORT).show()
                        io.execute {
                            try {
                                // पहले permanent Master जाँचा जाता है, फिर Admin / Delivery का सामान्य Login.
                                val auth = SupabaseApi.masterLogin(id, pw) ?: SupabaseApi.login(id, pw)
                                val token = auth.getString("access_token")
                                val uid = auth.getJSONObject("user").getString("id")
                                val profile = SupabaseApi.profile(uid, token)
                                if (!profile.optBoolean("is_active", true) || profile.optBoolean("is_blocked", false)) throw IllegalStateException("यह Staff account बंद/Block है।")
                                val realRole = profile.optString("staff_role")
                                if (realRole != "master" && realRole != "admin" && realRole != "delivery_boy") throw IllegalStateException("इस account को Staff role नहीं मिला।")
                                runOnUiThread {
                                    demoMode = false
                                    staffUserId = uid
                                    staffToken = token
                                    staffRefreshToken = auth.optString("refresh_token")
                                    staffRole = realRole
                                    staffName = profile.optString("display_name").ifBlank { id }
                                    saveStaffSession(auth.optLong("expires_in", 3600L))
                                    d.dismiss()
                                    when (realRole) { "master" -> showMasterDashboard(); "admin" -> showAdminDashboard(); else -> showDeliveryDashboard() }
                                }
                            } catch (e: Exception) {
                                runOnUiThread { Toast.makeText(this, tr(if (e is java.io.IOException) "Internet connection जाँचें" else "Login fail: Username या Password गलत है"), Toast.LENGTH_LONG).show() }
                            }
                        }
                    }
                }
            }.show()
    }

    /** Master Username/Password bhool gaya: secret Recovery ID+Password se Login karke NAYA Master Username+Password banata hai. */
    private fun showMasterRecoveryForm() {
        val pwType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val box = vertical().apply { setPadding(dp(16), dp(8), dp(16), 0) }
        val recUser = EditText(this).apply { hint = tr("Secret Recovery Username"); inputType = InputType.TYPE_CLASS_TEXT; setSingleLine() }
        val recPass = EditText(this).apply { hint = tr("Secret Recovery Password"); inputType = pwType; setSingleLine() }
        val newUser = EditText(this).apply { hint = tr("नया Master Username"); inputType = InputType.TYPE_CLASS_TEXT; setSingleLine() }
        val newPass = EditText(this).apply { hint = tr("नया Master Password (8+ अक्षर)"); inputType = pwType; setSingleLine() }
        val newPass2 = EditText(this).apply { hint = tr("नया Password दोबारा"); inputType = pwType; setSingleLine() }
        box.addView(recUser); box.addView(recPass); box.addView(newUser); box.addView(newPass); box.addView(newPass2)
        AlertDialog.Builder(this)
            .setTitle(tr("Master Recovery"))
            .setView(box)
            .setPositiveButton(tr("नया Master बनाएँ"), null)
            .setNegativeButton(tr("CANCEL"), null)
            .create().also { d ->
                d.setOnShowListener {
                    d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val nu = newUser.text.toString().trim().lowercase()
                        val np = newPass.text.toString()
                        if (recUser.text.isBlank() || recPass.text.isBlank()) { Toast.makeText(this, tr("Recovery Username और Password डालें"), Toast.LENGTH_LONG).show(); return@setOnClickListener }
                        if (!Regex("^[a-z0-9._-]{3,30}$").matches(nu)) { Toast.makeText(this, tr("नया Username 3-30 अक्षर (a-z, 0-9, . _ -) का रखें"), Toast.LENGTH_LONG).show(); return@setOnClickListener }
                        if (np.length < 8) { Toast.makeText(this, tr("नया Password कम से कम 8 अक्षर का रखें"), Toast.LENGTH_LONG).show(); return@setOnClickListener }
                        if (np != newPass2.text.toString()) { Toast.makeText(this, tr("दोनों नए Password एक जैसे नहीं हैं"), Toast.LENGTH_LONG).show(); return@setOnClickListener }
                        d.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                        Toast.makeText(this, tr("Master बन रहा है…"), Toast.LENGTH_SHORT).show()
                        io.execute {
                            try {
                                val auth = SupabaseApi.recoverMaster(recUser.text.toString(), recPass.text.toString(), nu, np)
                                val token = auth.getString("access_token")
                                val uid = auth.getJSONObject("user").getString("id")
                                val profile = SupabaseApi.profile(uid, token)
                                runOnUiThread {
                                    demoMode = false
                                    staffUserId = uid
                                    staffToken = token
                                    staffRefreshToken = auth.optString("refresh_token")
                                    staffRole = "master"
                                    staffName = profile.optString("display_name").ifBlank { nu }
                                    saveStaffSession(auth.optLong("expires_in", 3600L))
                                    d.dismiss()
                                    Toast.makeText(this, tr("नया Master Username/Password सेव हो गया। अगली बार इसी से Login करें।"), Toast.LENGTH_LONG).show()
                                    showMasterDashboard()
                                }
                            } catch (e: Exception) {
                                runOnUiThread { d.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true; Toast.makeText(this, tr("Recovery fail: ${e.message}"), Toast.LENGTH_LONG).show() }
                            }
                        }
                    }
                }
            }.show()
    }

    /** Session expire (HTTP 401 / JWT expired) hone par refresh token se naya token leta hai. */
    private fun refreshStaffSession(): Boolean {
        // V3.34: SessionManager ek hi jagah refresh karta hai (app + GPS service dono ke liye).
        val t = SessionManager.validAccessToken(this, staffToken) ?: return false
        staffToken = t
        return true
    }

    /** V3.29: GPS service (StaffLocationService) isi prefs se token/user_id padhta hai. Pehle login par ye sirf clear hota tha, isliye rider ki GPS kabhi upload nahi hoti thi. */
    private fun saveStaffSession(expiresInSec: Long) {
        SessionManager.save(this, staffUserId, staffRole, staffName, staffToken, staffRefreshToken, expiresInSec)
        wireTokenRefresh()
    }

    /** Har request par expired token (401) apne-aap refresh ho: Master/Admin/Delivery sab ke liye. */
    private fun wireTokenRefresh() {
        SupabaseApi.tokenRefresher = { stale -> SessionManager.validAccessToken(this, stale) }
    }

    /**
     * V3.34: App band/kill hone ke baad bhi saved session se wapas andar. Staff entry par pehle yahi chalta hai.
     * Session na chale (refresh token mar gaya / account block) to login form dikhta hai.
     */
    private fun resumeStaffSessionIfSaved(): Boolean {
        if (!SessionManager.hasRefreshToken(this)) return false
        val uid = SessionManager.savedUserId(this) ?: return false
        val role = SessionManager.savedRole(this) ?: return false
        val name = SessionManager.savedName(this)
        Toast.makeText(this, tr("पिछला Login जाँचा जा रहा है…"), Toast.LENGTH_SHORT).show()
        io.execute {
            try {
                val token = SessionManager.validAccessToken(this, null) ?: throw IllegalStateException("session expired")
                val profile = SupabaseApi.profile(uid, token)
                if (!profile.optBoolean("is_active", true) || profile.optBoolean("is_blocked", false)) {
                    SessionManager.clear(this)  // block/deactivate ho chuka: saved session hata do
                    throw IllegalStateException("blocked")
                }
                runOnUiThread {
                    demoMode = false
                    staffUserId = uid; staffToken = token; staffRole = role
                    staffName = name.ifBlank { uid }
                    wireTokenRefresh()
                    when (role) { "master" -> showMasterDashboard(); "admin" -> showAdminDashboard(); else -> showDeliveryDashboard() }
                }
            } catch (_: Exception) {
                // Sirf login form dikhao. Network ki wajah se session clear nahi karte (agli baar fir check hoga).
                runOnUiThread {
                    Toast.makeText(this, tr("पिछला Login खत्म हो गया। कृपया दोबारा Login करें।"), Toast.LENGTH_LONG).show()
                    showStaffLoginForm(allowResume = false)
                }
            }
        }
        return true
    }

    private fun staffScreen(title: String, subtitle: String): LinearLayout {
        val root = vertical().apply { setBackgroundColor(Color.rgb(4, 8, 11)) }
        val content = vertical().apply { setPadding(dp(18), dp(22), dp(18), dp(30)) }
        content.addView(text("24 MEMORY RECORD CAFE", 14f, gold, true))
        content.addView(text(title, 26f, Color.WHITE, true).apply { setPadding(0, dp(10), 0, dp(6)) })
        content.addView(text("$staffName • $subtitle", 13f, muted).apply { setPadding(0, 0, 0, dp(18)) })
        root.addView(ScrollView(this).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.tag = content
        return root
    }
    private fun dashboardContent(root: LinearLayout): LinearLayout = root.tag as LinearLayout

    private var updateChecked = false

    @Suppress("DEPRECATION")
    private fun versionOf(info: android.content.pm.PackageInfo): Long =
        if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    private fun say(msg: String) = runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }

    private fun openUrl(path: String) =
        java.net.URL(BuildConfig.SUPABASE_URL.trimEnd('/') + path).openConnection() as java.net.HttpURLConnection

    private fun checkForAppUpdate() {
        io.execute {
            try {
                val c = openUrl("/rest/v1/app_releases?is_active=eq.true&order=version_code.desc&limit=1")
                c.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                val arr = org.json.JSONArray(c.inputStream.bufferedReader().use { it.readText() })
                if (arr.length() == 0) return@execute
                val r = arr.getJSONObject(0)
                if (r.getInt("version_code") <= versionOf(packageManager.getPackageInfo(packageName, 0))) return@execute
                runOnUiThread {
                    if (!isFinishing) AlertDialog.Builder(this)
                        .setTitle("Naya update aaya hai")
                        .setMessage("Version " + r.getString("version_name"))
                        .setPositiveButton("Update karein") { _, _ -> downloadApk(r.getString("file_path")) }
                        .setNegativeButton("Baad mein", null)
                        .show()
                }
            } catch (_: Exception) { }
        }
    }

    private fun downloadApk(path: String) {
        if (android.os.Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            say("Install ki permission dein, phir app band karke dobara kholein")
            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                android.net.Uri.parse("package:$packageName")))
            return
        }
        say("Update download ho raha hai...")
        io.execute {
            try {
                val apk = java.io.File(cacheDir, "update.apk")
                openUrl("/storage/v1/object/public/app-releases/$path").inputStream.use { input ->
                    apk.outputStream().use { input.copyTo(it) }
                }
                runOnUiThread {
                    val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fileprovider", apk)
                    startActivity(Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                }
            } catch (e: Exception) {
                say("Download fail: ${e.message}")
            }
        }
    }

    private fun pickApkForUpload() {
        if (demoMode || staffRole != "master" || staffToken.isBlank()) {
            say("Sirf Master login se upload hoga")
            return
        }
        startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("*/*"), 7432)
    }

    private fun uploadApk(uri: android.net.Uri) {
        val token = staffToken
        say("APK upload ho rahi hai, rukiye...")
        io.execute {
            try {
                val tmp = java.io.File(cacheDir, "upload.apk")
                contentResolver.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                val info = packageManager.getPackageArchiveInfo(tmp.path, 0)
                    ?: throw IllegalStateException("Yeh APK file nahin hai")
                if (info.packageName != packageName) throw IllegalStateException("Yeh kisi aur app ki APK hai")
                val code = versionOf(info)
                if (code <= versionOf(packageManager.getPackageInfo(packageName, 0)))
                    throw IllegalStateException("APK ka version $code naya nahin hai")
                val file = "cafe-$code-${System.currentTimeMillis()}.apk"

                val up = openUrl("/storage/v1/object/app-releases/$file")
                up.requestMethod = "POST"
                up.doOutput = true
                up.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                up.setRequestProperty("Authorization", "Bearer $token")
                up.setRequestProperty("Content-Type", "application/vnd.android.package-archive")
                up.setFixedLengthStreamingMode(tmp.length())
                up.outputStream.use { out -> tmp.inputStream().use { it.copyTo(out) } }
                if (up.responseCode !in 200..299) throw IllegalStateException("Storage error ${up.responseCode}")

                val row = openUrl("/rest/v1/app_releases")
                row.requestMethod = "POST"
                row.doOutput = true
                row.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                row.setRequestProperty("Authorization", "Bearer $token")
                row.setRequestProperty("Content-Type", "application/json")
                val body = JSONObject().put("version_code", code).put("version_name", info.versionName ?: "$code")
                    .put("file_path", file)
                row.outputStream.use { it.write(body.toString().toByteArray()) }
                if (row.responseCode !in 200..299) throw IllegalStateException("Database error ${row.responseCode}")
                say("Upload ho gaya. Customers ko popup dikhega.")
            } catch (e: Exception) {
                say("Upload fail: ${e.message}")
            }
        }
    }

    private fun showMasterDashboard() {
        startOrderAlerts()
        gpsHandler.removeCallbacks(gpsRefreshTask)
        val root = staffScreen("MASTER DASHBOARD", "पूर्ण नियंत्रण")
        val c = dashboardContent(root)
        c.addView(button("👥 STAFF MANAGEMENT", gold, Color.BLACK) { showStaffManagement() })
        c.addView(button("📦 ORDER MANAGEMENT", purple) { showLiveOrders() })
        c.addView(button("☑ BULK ACTIONS", purple) { showBulkActions() })
        c.addView(button("💵 CASH ON DELIVERY सेटिंग", Color.rgb(39, 112, 91)) { showCodSetting() })
        c.addView(button("📍 LIVE DELIVERY GPS", Color.rgb(31, 105, 150)) { showLiveLocations() })
        c.addView(button("🍔 MENU & STOCK", navy) { showAdminPanel() })
        c.addView(button("⚙️ CAFE SETTINGS — AUTO SYNC", Color.rgb(39, 112, 91)) { showCafeSettings() })
        c.addView(languageButton { showMasterDashboard() })
        c.addView(button("APK UPLOAD (New Version)", Color.rgb(37, 100, 145)) { pickApkForUpload() })
        c.addView(button("📊 SALES REPORT", navy) { showSalesReport() })
        c.addView(button("📱 LOGGED-IN DEVICES", navy) { showDevices() })
        c.addView(button("LOG OUT", Color.rgb(170, 48, 55)) { logoutStaff() })
        hideAdvanced(c)
        setContentView(root)
    }

    private fun showCafeSettings() {
        if (demoMode || staffRole != "master" || staffToken.isBlank()) {
            Toast.makeText(this, tr("Cafe settings बदलने के लिए वास्तविक Master Login जरूरी है।"), Toast.LENGTH_LONG).show()
            return
        }
        val root = staffScreen("CAFE SETTINGS", "यहाँ बदलाव सीधे सुरक्षित Supabase backend में सेव होंगे")
        val c = dashboardContent(root)
        c.addView(text("Loading saved settings…", 14f, muted))
        c.addView(button("BACK TO MASTER", navy) { showMasterDashboard() })
        setContentView(root)
        io.execute {
            try {
                val data = SupabaseApi.getCafeSettings(staffToken).optJSONObject("settings") ?: JSONObject()
                runOnUiThread {
                    c.removeAllViews()
                    c.addView(text("ये operational settings Supabase में सेव होती हैं। Project URL, API keys या database security यहाँ expose नहीं होते।", 14f, muted))
                    val accepting = Switch(this).apply { text = "Accepting customer orders"; setTextColor(Color.WHITE); isChecked = data.optBoolean("accepting_orders", true) }
                    val fee = EditText(this).apply { hint = tr("Delivery charge (₹)"); inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL; setTextColor(Color.WHITE); setHintTextColor(muted); setText(data.optString("delivery_fee", "0")) }
                    val phone = EditText(this).apply { hint = tr("Cafe contact phone"); inputType = InputType.TYPE_CLASS_PHONE; setTextColor(Color.WHITE); setHintTextColor(muted); setText(data.optString("contact_phone", "")) }
                    val notice = EditText(this).apply { hint = tr("Customer announcement (optional)"); setTextColor(Color.WHITE); setHintTextColor(muted); setText(data.optString("announcement", "")) }
                    val offerOn = Switch(this).apply { text = tr("🎁 Offer चालू करें (Customer को दिखेगा)"); setTextColor(Color.WHITE); isChecked = data.optBoolean("offer_enabled", false) }
                    val offerTitle = EditText(this).apply { hint = tr("Offer का नाम (जैसे: Weekend Special)"); setTextColor(Color.WHITE); setHintTextColor(muted); setText(data.optString("offer_title", "")) }
                    val offerText = EditText(this).apply { hint = tr("Offer की जानकारी (जैसे: 2 Combo पर ₹50 छूट)"); setTextColor(Color.WHITE); setHintTextColor(muted); setText(data.optString("offer_text", "")) }
                    val cafeAddr = EditText(this).apply { hint = tr("📍 Cafe Pickup Address (Delivery Boy को दिखेगा)"); setTextColor(Color.WHITE); setHintTextColor(muted); setText(data.optString("cafe_address", "")) }
                    val cafeLoc = EditText(this).apply { hint = tr("Cafe location lat,lng (optional, जैसे 26.1445,91.7362)"); setTextColor(Color.WHITE); setHintTextColor(muted); setText(data.optString("cafe_location", "")) }
                    listOf(accepting, fee, phone, notice, offerOn, offerTitle, offerText, cafeAddr, cafeLoc).forEach { field ->
                        field.setPadding(dp(12), dp(12), dp(12), dp(12)); c.addView(field, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
                    }
                    c.addView(button("SAVE & SYNC TO SUPABASE", gold, Color.BLACK) {
                        val amount = fee.text.toString().trim().toDoubleOrNull()
                        if (amount == null || amount < 0 || amount > 10000) { fee.error = tr("0 से 10000 के बीच सही charge डालें"); return@button }
                        val payload = JSONObject().put("accepting_orders", accepting.isChecked).put("delivery_fee", amount)
                            .put("contact_phone", phone.text.toString().trim()).put("announcement", notice.text.toString().trim())
                            .put("offer_enabled", offerOn.isChecked).put("offer_title", offerTitle.text.toString().trim()).put("offer_text", offerText.text.toString().trim())
                            .put("cafe_address", cafeAddr.text.toString().trim()).put("cafe_location", cafeLoc.text.toString().trim())
                        io.execute {
                            try {
                                SupabaseApi.saveCafeSettings(staffToken, payload)
                                runOnUiThread { Toast.makeText(this, tr("Settings Supabase में sync हो गईं।"), Toast.LENGTH_LONG).show() }
                            } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr("Save failed: ${e.message}"), Toast.LENGTH_LONG).show() } }
                        }
                    })
                    c.addView(button("BACK TO MASTER", navy) { showMasterDashboard() })
                }
            } catch (e: Exception) {
                runOnUiThread { c.removeAllViews(); c.addView(text("Settings load नहीं हुईं: ${e.message}\nBackend migration और manage-cafe-settings function deploy होना जरूरी है।", 14f, Color.RED)); c.addView(button("BACK", navy) { showMasterDashboard() }) }
            }
        }
    }

    private fun showDeliveryFeeSetting() {
        if (demoMode || (staffRole != "master" && staffRole != "admin") || staffToken.isBlank()) {
            Toast.makeText(this, tr("Delivery charge बदलने के लिए असली Login जरूरी है।"), Toast.LENGTH_LONG).show()
            return
        }
        val root = staffScreen("DELIVERY CHARGE", "Customer के हर ऑर्डर पर यही charge लगेगा")
        val c = dashboardContent(root)
        c.addView(text("Loading…", 14f, muted))
        val back = { if (staffRole == "master") showMasterDashboard() else showAdminDashboard() }
        setContentView(root)
        io.execute {
            try {
                val current = SupabaseApi.getCafeSettings(staffToken).optJSONObject("settings")?.optInt("delivery_fee", 0) ?: 0
                runOnUiThread {
                    c.removeAllViews()
                    c.addView(text("अभी का charge: ₹$current", 16f, Color.rgb(255, 214, 90)))
                    val fee = EditText(this).apply { hint = tr("Delivery charge (₹) जैसे 10 या 20"); inputType = InputType.TYPE_CLASS_NUMBER; setTextColor(Color.WHITE); setHintTextColor(muted); setText(current.toString()); setPadding(dp(12), dp(12), dp(12), dp(12)) }
                    c.addView(fee, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
                    listOf(0, 10, 20, 30, 50).forEach { v -> c.addView(button("₹$v", navy) { fee.setText(v.toString()) }) }
                    c.addView(button("SAVE & SYNC", gold, Color.BLACK) {
                        val amount = fee.text.toString().trim().toIntOrNull()
                        if (amount == null || amount < 0 || amount > 10000) { fee.error = tr("0 से 10000 के बीच पूरा नंबर डालें"); return@button }
                        io.execute {
                            try {
                                SupabaseApi.setDeliveryFee(staffToken, amount)
                                runOnUiThread { Toast.makeText(this, tr("Delivery charge सेव हो गया।"), Toast.LENGTH_LONG).show(); showDeliveryFeeSetting() }
                            } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr("Save failed: ${e.message}"), Toast.LENGTH_LONG).show() } }
                        }
                    })
                    c.addView(button("BACK", navy) { back() })
                }
            } catch (e: Exception) {
                runOnUiThread { c.removeAllViews(); c.addView(text("Load नहीं हुआ: ${e.message}", 14f, Color.RED)); c.addView(button("BACK", navy) { back() }) }
            }
        }
    }

    private fun showAdminDashboard() {
        startOrderAlerts()
        gpsHandler.removeCallbacks(gpsRefreshTask)
        val root = staffScreen("ADMIN DASHBOARD", "Cafe और Orders प्रबंधन")
        val c = dashboardContent(root)
        c.addView(button("📦 ORDER MANAGEMENT", purple) { showLiveOrders() })
        c.addView(button("☑ BULK ACTIONS", purple) { showBulkActions() })
        c.addView(button("🛵 DELIVERY CHARGE", gold, Color.BLACK) { showDeliveryFeeSetting() })
        c.addView(button("💵 CASH ON DELIVERY सेटिंग", Color.rgb(39, 112, 91)) { showCodSetting() })
        c.addView(button("📍 DELIVERY GPS", Color.rgb(31, 105, 150)) { showLiveLocations() })
        c.addView(button("🍔 MENU & STOCK", gold, Color.BLACK) { showAdminPanel() })
        c.addView(button("🔐 CHANGE PASSWORD (Delivery Boy / मेरा)", purple) { choosePasswordTarget() })
        c.addView(languageButton { showAdminDashboard() })
        c.addView(button("📱 LOGGED-IN DEVICES", navy) { showDevices() })
        c.addView(button("LOG OUT", Color.rgb(170, 48, 55)) { logoutStaff() })
        hideAdvanced(c)
        setContentView(root)
    }

    private fun showDeliveryDashboard() {
        startOrderAlerts()
        val root = staffScreen("DELIVERY DASHBOARD", "आपके Assigned Orders")
        val c = dashboardContent(root)
        c.addView(text("GPS sharing केवल Out for Delivery वाले assigned order के लिए शुरू करें।", 13f, muted))
        c.addView(button("🗺 GOOGLE MAP — मेरी लोकेशन", Color.rgb(31, 105, 150)) { showMyGoogleMap() })
        c.addView(button("■ STOP GPS", Color.rgb(170, 48, 55)) { stopService(Intent(this, StaffLocationService::class.java)); Toast.makeText(this, tr("GPS sharing बंद किया"), Toast.LENGTH_SHORT).show() })
        c.addView(button("REFRESH MY ORDERS", purple) { loadOrdersInto(c, deliveryOnly = true) })
        loadOrdersInto(c, deliveryOnly = true)
        c.addView(languageButton { showDeliveryDashboard() })
        c.addView(button("📱 LOGGED-IN DEVICES", navy) { showDevices() })
        c.addView(button("LOG OUT", navy) { logoutStaff() })
        setContentView(root)
    }

    private fun startDeliveryGps(orderId: String? = null) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            askLocationPermission(712, true)
            return
        }
        if (orderId.isNullOrBlank()) { Toast.makeText(this, tr("पहले assigned order को Out for Delivery करें"), Toast.LENGTH_LONG).show(); return }
        val intent = Intent(this, StaffLocationService::class.java).putExtra("order_id", orderId)
        if (Build.VERSION.SDK_INT >= 26) ContextCompat.startForegroundService(this, intent) else startService(intent)
        Toast.makeText(this, tr("Live GPS sharing शुरू हुआ"), Toast.LENGTH_LONG).show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 712 && grantResults.any { it == PackageManager.PERMISSION_GRANTED }) Toast.makeText(this, tr("अब Assigned Order में Out for Delivery चुनें और GPS शुरू करें"), Toast.LENGTH_LONG).show()
        else if (requestCode == 712) Toast.makeText(this, tr("GPS के लिए Location permission जरूरी है"), Toast.LENGTH_LONG).show()
        if (requestCode == 713 && grantResults.none { it == PackageManager.PERMISSION_GRANTED }) Toast.makeText(this, tr("Order place करने के लिए Location permission जरूरी है"), Toast.LENGTH_LONG).show()
    }

    /** Customer payment screen: QR, UPI app aur UTR jama karna. */
    private fun showPayment(tracking: String) {
        val box = vertical().apply { setPadding(dp(18), dp(24), dp(18), dp(24)); setBackgroundColor(Color.rgb(4, 8, 11)) }
        box.addView(text("24 MEMORY RECORD CAFE", 18f, gold, true))
        box.addView(text("Payment", 28f, Color.WHITE, true))
        val status = text("Payment की जानकारी लोड हो रही है…", 18f, Color.WHITE, true)
        box.addView(status)
        val body = vertical()
        box.addView(body)
        box.addView(button("🔄 REFRESH", Color.rgb(31, 105, 150)) { showPayment(tracking) })
        box.addView(button("TRACK ORDER", navy) { trackCustomerOrder(tracking) })
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.rgb(4, 8, 11)); addView(box) })
        io.execute { try {
            val info = SupabaseApi.paymentInfo(tracking)
            runOnUiThread { renderPayment(tracking, info, status, body) }
        } catch (e: Exception) { runOnUiThread { status.text = "Payment जानकारी नहीं मिली: ${e.message}" } } }
    }

    private fun renderPayment(tracking: String, info: JSONObject, status: TextView, body: LinearLayout) {
        val amount = info.optString("amount")
        val pay = if (info.isNull("payment_status")) "" else info.optString("payment_status")
        if (info.optString("status") == "cancelled") { status.text = "यह ऑर्डर रद्द है। Payment न करें।"; return }
        if (pay == "paid") { status.text = "✅ ₹$amount मिल गया। आपका ऑर्डर confirm है।"; return }
        if (pay.isEmpty()) { status.text = "इस ऑर्डर पर online payment नहीं है।"; return }
        if (pay == "cod") { status.text = "✅ Cash on Delivery चुना गया। Delivery पर ₹$amount दें।"; return }
        status.text = when (pay) {
            "submitted" -> "₹$amount • ⏳ Admin payment जाँच रहा है।\nUTR: ${info.optString("utr")}"
            "rejected" -> "₹$amount • ❌ Payment नहीं मिला। दोबारा Online Pay करें या cafe से बात करें। पैसा कट गया हो तो दोबारा pay न करें।"
            else -> "ऑर्डर की रकम: ₹$amount\nPayment के बाद ही ऑर्डर confirm होगा।"
        }
        fun panel() = vertical().apply { background = rounded(cardNavy, Color.rgb(74, 61, 43), 18); setPadding(dp(14), dp(14), dp(14), dp(14)) }
        fun gap() = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(10), 0, dp(6)) }
        body.removeAllViews()
        val total = panel()
        total.addView(text("Total Amount", 15f, muted))
        total.addView(text("₹$amount", 28f, gold, true))
        body.addView(total, gap())
        if (pay != "submitted" && info.optString("status") == "placed")
            body.addView(button("💳 ₹$amount Online Pay करें", Color.rgb(95, 37, 159)) { payPhonePe(tracking) }.apply { textSize = 22f },
                LinearLayout.LayoutParams(-1, dp(80)).apply { setMargins(0, dp(10), 0, dp(6)) })
        val codBox = panel().apply { visibility = View.GONE }
        codBox.addView(text("Cash on Delivery", 19f, Color.WHITE, true))
        codBox.addView(text("Pay when your order arrives", 14f, muted))
        body.addView(codBox, gap())
        if (pay != "submitted") {
            if (info.optBoolean("cod_enabled") && pay != "submitted" && info.optString("status") == "placed") {
            codBox.visibility = View.VISIBLE
            codBox.addView(button("💵 Cash on Delivery — OK (₹$amount)", gold, Color.BLACK) {
                AlertDialog.Builder(this).setTitle("Cash on Delivery")
                    .setMessage("Delivery पर ₹$amount cash देंगे?")
                    .setPositiveButton("OK") { _, _ ->
                        io.execute { try { SupabaseApi.chooseCod(tracking); runOnUiThread { showPayment(tracking) } }
                            catch (e: Exception) { runOnUiThread { Toast.makeText(this, e.message, Toast.LENGTH_LONG).show() } } }
                    }.setNegativeButton("CANCEL", null).show()
            })
        }
        }
    }

    /** Seedha PhonePe (amount ke saath). Na ho sake to PayU ka page. */
    private fun payPhonePe(tracking: String) {
        io.execute {
            try {
                val r = SupabaseApi.payuIntent(tracking)
                runOnUiThread {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("upi://pay?" + r.getString("intent"))).setPackage("com.phonepe.app"))
                        showPayment(tracking)
                        watchPayment(tracking, r.getString("txnid"), findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0), 60)
                    } catch (_: android.content.ActivityNotFoundException) { startPayu(tracking) }
                }
            } catch (_: Exception) { runOnUiThread { startPayu(tracking) } }
        }
    }

    /** Har 5 second PayU se poochta hai, jab tak customer isi screen par hai. */
    private fun watchPayment(tracking: String, txnid: String, screen: View, left: Int) {
        if (left <= 0) return
        screen.postDelayed({
            if (findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) !== screen) return@postDelayed
            io.execute {
                val paid = try { SupabaseApi.payuCheck(txnid) } catch (_: Exception) { false }
                runOnUiThread { if (paid) showPayment(tracking) else watchPayment(tracking, txnid, screen, left - 1) }
            }
        }, 5000)
    }

    private fun startPayu(tracking: String) {
        io.execute { try {
            val r = SupabaseApi.payuStart(tracking)
            val f = r.getJSONObject("fields")
            val data = f.keys().asSequence().joinToString("&") { "$it=" + java.net.URLEncoder.encode(f.getString(it), "UTF-8") }
            runOnUiThread { showPayuPage(tracking, r.getString("url"), data, f.getString("surl")) }
        } catch (e: Exception) { runOnUiThread { Toast.makeText(this, "Payment शुरू नहीं हुआ: ${e.message}", Toast.LENGTH_LONG).show() } } }
    }

    private fun showPayuPage(tracking: String, url: String, data: String, done: String) {
        val web = android.webkit.WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = true
        web.settings.builtInZoomControls = true
        web.settings.displayZoomControls = false
        web.webViewClient = object : android.webkit.WebViewClient() {
            override fun shouldOverrideUrlLoading(view: android.webkit.WebView, request: android.webkit.WebResourceRequest): Boolean {
                val u = request.url
                if (u.scheme == "http" || u.scheme == "https") return false
                try {
                    val i = if (u.scheme == "intent") Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW, u)
                    i.addCategory(Intent.CATEGORY_BROWSABLE); i.component = null; i.selector = null
                    startActivity(i)
                } catch (_: Exception) { Toast.makeText(this@MainActivity, "UPI app नहीं खुला", Toast.LENGTH_LONG).show() }
                return true
            }
            override fun onPageFinished(view: android.webkit.WebView, page: String) {
                if (page.startsWith(done)) view.postDelayed({ showPayment(tracking) }, 2000)
            }
        }
        val screen = vertical()
        screen.addView(button("✖ वापस Payment screen", navy) { showPayment(tracking) })
        screen.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(screen)
        web.postUrl(url, data.toByteArray())
    }

    private fun showCodSetting() {
        fun run(value: Boolean?) {
            io.execute { try {
                val on = SupabaseApi.codSetting(staffToken, value)
                runOnUiThread {
                    AlertDialog.Builder(this).setTitle("Cash on Delivery")
                        .setMessage(if (on) "अभी: ✅ चालू (ON)" else "अभी: ⛔ बंद (OFF)")
                        .setPositiveButton("ON करें") { _, _ -> run(true) }
                        .setNegativeButton("OFF करें") { _, _ -> run(false) }
                        .setNeutralButton("CLOSE", null).show()
                }
            } catch (e: Exception) { runOnUiThread { Toast.makeText(this, e.message, Toast.LENGTH_LONG).show() } } }
        }
        run(null)
    }

    private fun startOrderAlerts() {
        if (demoMode || staffToken.isBlank()) return
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 714)
        }
        OrderAlertService.start(this)
    }

    private fun showSalesReport() {
        io.execute {
            try {
                val a = SupabaseApi.salesReport(staffToken)
                val report = (0 until a.length()).joinToString("\n") { val r = a.getJSONObject(it); "${localDate(r.optString("day"))}  •  ${r.optInt("orders")} orders  •  ${money(r.optDouble("total"))}" }
                runOnUiThread { AlertDialog.Builder(this).setTitle("पिछले 30 दिन (हर घंटे update)").setMessage(report.ifBlank { "अभी कोई delivered order नहीं" }).setPositiveButton("OK", null).show() }
            } catch (e: Exception) { say("Report नहीं खुली: ${e.message}") }
        }
    }

    private fun money(v: Double): String = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.getDefault())
        .apply { currency = java.util.Currency.getInstance("INR") }.format(v)

    private fun localDate(iso: String): String = try {
        val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(iso)!!
        java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(d)
    } catch (_: Exception) { iso }

    private fun tipFor(label: String): String = when {
        "ORDER NOW" in label -> "यह item cart में डालें"
        "PLACE ORDER" in label -> "Order cafe को भेजें"
        "ORDER MANAGEMENT" in label -> "Orders देखें और आगे बढ़ाएँ"
        "BULK" in label -> "कई orders एक साथ बदलें"
        "MENU" in label -> "Items, दाम और stock बदलें"
        "GPS" in label -> "Delivery की location देखें"
        "REPORT" in label -> "रोज़ की बिक्री"
        "DEVICES" in label -> "Login वाले phone देखें और हटाएँ"
        else -> label
    }

    private fun hideAdvanced(c: LinearLayout) {
        val hidden = (0 until c.childCount).map { c.getChildAt(it) }.filter { v ->
            val t = (v as? TextView)?.text?.toString() ?: ""
            t.startsWith("📱") || t.startsWith("🔐")
        }
        if (hidden.isEmpty()) return
        hidden.forEach { it.visibility = View.GONE }
        c.addView(button("⚙ ADVANCED", navy) {
            hidden.forEach { it.visibility = if (it.visibility == View.GONE) View.VISIBLE else View.GONE }
        }, c.indexOfChild(hidden.first()))
    }

    private fun showTourOnce() {
        if (prefs.getBoolean("tour_done", false)) return
        prefs.edit().putBoolean("tour_done", true).apply()
        val steps = listOf("ORDER NOW दबाकर item चुनें।", "My Order में cart देखें, पता भरें और order भेजें।", "Search food में item का नाम लिखकर खोजें। किसी button को दबाकर रखें तो उसकी जानकारी दिखेगी।")
        fun step(i: Int) {
            AlertDialog.Builder(this).setTitle("${i + 1}/${steps.size}").setMessage(tr(steps[i]))
                .setPositiveButton(if (i < steps.lastIndex) "आगे" else "ठीक है") { _, _ -> if (i < steps.lastIndex) step(i + 1) }
                .setNegativeButton("Skip", null).show()
        }
        step(0)
    }

    private var deepLinkUsed = false
    private fun openDeepLink(): Boolean {
        val u = intent?.data ?: return false
        if (deepLinkUsed || u.scheme != "cafe24") return false
        deepLinkUsed = true
        when (u.lastPathSegment) {
            "categories" -> showCategories()
            "cart" -> showOrders()
            "myorders" -> showMyOrders()
            "account" -> showAccount()
            "help" -> showHelp()
            "search" -> showSearch(u.getQueryParameter("q") ?: "")
            else -> return false
        }
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent); deepLinkUsed = false
        if (staffToken.isBlank()) openDeepLink()
    }

    override fun onKeyShortcut(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_K && event.isCtrlPressed && staffToken.isBlank()) { showSearch(); return true }
        return super.onKeyShortcut(keyCode, event)
    }

    private var searchOpen = false
    /** Search + command palette: items aur screens dono, category aur price filter ke saath. */
    private fun showSearch(start: String = "") {
        if (searchOpen) return
        searchOpen = true
        val box = EditText(this).apply { hint = tr("Item या screen का नाम"); setSingleLine(); setText(start) }
        val cats = listOf("सभी") + foods.map { it.category }.distinct()
        val prices = listOf(0 to "कोई भी दाम", 100 to "₹100 तक", 200 to "₹200 तक", 500 to "₹500 तक")
        var cat = 0; var price = 0
        val results = vertical()
        val wrap = vertical().apply { setPadding(dp(16), dp(8), dp(16), dp(8)); addView(box) }
        var dialog: AlertDialog? = null
        fun row(label: String, action: () -> Unit) = results.addView(button(label, cardNavy) { action() },
            LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(6), 0, 0) })
        fun fill() {
            results.removeAllViews()
            val q = box.text.toString().trim()
            listOf<Pair<String, () -> Unit>>("Categories" to { showCategories() }, "My Order / Cart" to { showOrders() },
                "My Orders" to { showMyOrders() }, "Account" to { showAccount() }, "Help" to { showHelp() })
                .filter { q.isNotEmpty() && it.first.contains(q, true) }.forEach { (name, go) -> row("➜ $name") { dialog?.dismiss(); go() } }
            foods.filter { it.available && it.name.contains(q, true) && (cat == 0 || it.category == cats[cat]) && (price == 0 || it.finalPrice <= prices[price].first) }
                .take(20).forEach { food -> row("＋ ${food.name}  ${money(food.finalPrice.toDouble())}") {
                    cart.add(food); orders.add("${food.name} — ₹${food.finalPrice}"); updateCartCount()
                    Toast.makeText(this, tr("Added to My Order (${cart.size})"), Toast.LENGTH_SHORT).show()
                } }
            if (results.childCount == 0) results.addView(text("कुछ नहीं मिला", 14f, muted))
        }
        lateinit var catButton: TextView
        lateinit var priceButton: TextView
        catButton = button("Category: सभी", navy) { cat = (cat + 1) % cats.size; catButton.text = "Category: ${cats[cat]}"; fill() }
        priceButton = button(prices[0].second, navy) { price = (price + 1) % prices.size; priceButton.text = prices[price].second; fill() }
        wrap.addView(catButton); wrap.addView(priceButton); wrap.addView(results)
        box.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun afterTextChanged(e: android.text.Editable?) { fill() }
        })
        fill()
        dialog = AlertDialog.Builder(this).setView(ScrollView(this).apply { addView(wrap) })
            .setNegativeButton("बंद करें", null)
            .setNeutralButton("🔗 Share", null).create()
        dialog.setOnDismissListener { searchOpen = false }
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            val link = "cafe24://open/search?q=" + android.net.Uri.encode(box.text.toString())
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link), "Share"))
        }
    }

    private fun showBulkActions() {
        if (demoMode) { say("Demo mode में नहीं"); return }
        io.execute {
            try {
                val a = SupabaseApi.orders(staffToken)
                val open = (0 until a.length()).map { a.getJSONObject(it) }.filter { it.optString("status") !in listOf("delivered", "completed", "cancelled") }
                runOnUiThread {
                    if (open.isEmpty()) { say("कोई चालू order नहीं"); return@runOnUiThread }
                    val picked = BooleanArray(open.size)
                    val labels = open.map { it.optString("customer_name") + " • " + money(it.optDouble("total_amount")) + " • " + it.optString("status") }
                    AlertDialog.Builder(this).setTitle("Orders चुनें")
                        .setMultiChoiceItems(labels.toTypedArray(), picked) { _, i, on -> picked[i] = on }
                        .setPositiveButton("आगे") { _, _ ->
                            val ids = open.indices.filter { picked[it] }.map { open[it].getString("id") }
                            if (ids.isNotEmpty()) chooseBulkStatus(ids)
                        }.setNegativeButton("बंद करें", null).show()
                }
            } catch (e: Exception) { say("Orders नहीं खुले: ${e.message}") }
        }
    }

    private fun chooseBulkStatus(ids: List<String>) {
        val statuses = arrayOf("preparing", "ready_for_pickup", "cancelled")
        AlertDialog.Builder(this).setTitle("${ids.size} orders को क्या करें?").setItems(statuses) { _, i ->
            AlertDialog.Builder(this).setMessage("${ids.size} orders → ${statuses[i]}?")
                .setPositiveButton("हाँ") { _, _ ->
                    io.execute {
                        val ok = ids.count { id -> try { SupabaseApi.updateOrder(id, staffToken, JSONObject().put("status", statuses[i])); true } catch (_: Exception) { false } }
                        say("$ok बदले, ${ids.size - ok} नहीं बदले (payment बाकी हो सकता है)")
                    }
                }.setNegativeButton("नहीं", null).show()
        }.show()
    }

    private fun showDevices() {
        io.execute {
            try {
                val a = SupabaseApi.sessions(staffToken)
                val rows = (0 until a.length()).map { a.getJSONObject(it) }
                val labels = rows.map { (if (it.optBoolean("is_current")) "✔ यह phone\n" else "") + it.optString("device").take(70) + "\n" + it.optString("ip") + " • " + localDate(it.optString("since").take(10)) }
                runOnUiThread {
                    AlertDialog.Builder(this).setTitle("Logged-in devices (हटाने के लिए दबाएँ)")
                        .setItems(labels.toTypedArray()) { _, i ->
                            if (rows[i].optBoolean("is_current")) logoutStaff()
                            else io.execute {
                                try { SupabaseApi.revokeSession(staffToken, rows[i].getString("id")); say("Device logout हो गया"); showDevices() }
                                catch (e: Exception) { say("नहीं हुआ: ${e.message}") }
                            }
                        }.setNegativeButton("बंद करें", null).show()
                }
            } catch (e: Exception) { say("Devices नहीं खुले: ${e.message}") }
        }
    }

    private fun logoutStaff() {
        val oldToken = staffToken
        if (oldToken.isNotBlank()) io.execute { try { SupabaseApi.signOut(oldToken) } catch (_: Exception) { } }
        stopService(Intent(this, OrderAlertService::class.java))
        gpsHandler.removeCallbacks(gpsRefreshTask)
        gpsHandler.removeCallbacks(orderRefreshTask)
        staffRefreshToken = ""
        stopService(Intent(this, StaffLocationService::class.java))
        sessionPrefs.edit().clear().apply()
        staffUserId = ""; staffToken = ""; staffRole = ""; staffName = ""; demoMode = false
        showCustomerHome()
    }

    private fun showStaffManagement() {
        if (demoMode) {
            val root = staffScreen("STAFF MANAGEMENT — DEMO", "अभी केवल UI टेस्टिंग")
            val c = dashboardContent(root)
            c.addView(text("Demo mode में Staff Account बनाना, Supabase में Save करना, Password Reset और Block/Unblock बंद हैं। Live Supabase URL/Publishable Key और सुरक्षित Master Login सेट होने के बाद ये सुविधाएँ चालू होंगी।", 15f, Color.WHITE))
            c.addView(button("BACK TO MASTER", navy) { showMasterDashboard() })
            setContentView(root)
            return
        }
        val root = staffScreen("STAFF MANAGEMENT", "केवल Master")
        val c = dashboardContent(root)
        c.addView(button("➕ CREATE ADMIN / DELIVERY BOY", gold, Color.BLACK) { createStaffDialog() })
        c.addView(button("🔐 CHANGE PASSWORD (Master / Admin / Delivery)", purple) { choosePasswordTarget() })
        c.addView(button("🚫 BLOCK / UNBLOCK STAFF", Color.rgb(31, 105, 150)) { chooseStaffForAction("set_active") })
        c.addView(button("REFRESH STAFF LIST", navy) { showStaffManagement() })
        io.execute {
            try {
                val rows = SupabaseApi.staff(staffToken)
                runOnUiThread {
                    for (i in 0 until rows.length()) {
                        val x = rows.getJSONObject(i)
                        val role = x.optString("staff_role")
                        val label = "${x.optString("display_name")} • ${x.optString("login_id")}\n$role • ${if (x.optBoolean("is_active") && !x.optBoolean("is_blocked")) "ACTIVE" else "BLOCKED"}"
                        c.addView(text(label, 14f, Color.WHITE).apply { setPadding(dp(10), dp(12), dp(10), dp(12)); background = rounded(cardNavy, Color.rgb(65, 72, 88), 12) })
                    }
                }
            } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } }
        }
        c.addView(button("BACK TO MASTER", navy) { showMasterDashboard() })
        setContentView(root)
    }

    private fun createStaffDialog() {
        if (demoMode) { Toast.makeText(this, tr("Demo mode: Staff account अभी Supabase में नहीं बनाया जा सकता।"), Toast.LENGTH_LONG).show(); return }
        val box = vertical().apply { setPadding(dp(12), dp(4), dp(12), 0) }
        val name = EditText(this).apply { hint = tr("पूरा नाम") }
        val username = EditText(this).apply { hint = tr("Username (जैसे bishnu113)"); inputType = InputType.TYPE_CLASS_TEXT }
        val password = EditText(this).apply { hint = tr("Password (कम से कम 8 अक्षर)"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val role = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("delivery_boy", "admin")) }
        box.addView(name); box.addView(username); box.addView(password); box.addView(role)
        AlertDialog.Builder(this).setTitle(tr("ऐप में Staff Account बनाएँ")).setView(box).setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("CREATE & SAVE"), null).create().also { d ->
                d.setOnShowListener { d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val user = username.text.toString().trim().lowercase()
                    val pass = password.text.toString()
                    if (name.text.isBlank() || !user.matches(Regex("[a-z0-9._-]{3,30}")) || pass.length < 8) {
                        Toast.makeText(this, tr("नाम भरें, Username 3-30 अक्षर (a-z, 0-9, . _ -) और Password कम से कम 8 अक्षर रखें"), Toast.LENGTH_LONG).show(); return@setOnClickListener
                    }
                    val payload = JSONObject().put("action", "create").put("username", user).put("password", pass).put("display_name", name.text.toString().trim()).put("role", role.selectedItem.toString())
                    d.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                    io.execute { try { SupabaseApi.manageStaff(staffToken, payload); runOnUiThread { d.dismiss(); Toast.makeText(this, tr("Account Supabase में Save हो गया"), Toast.LENGTH_LONG).show(); showStaffManagement() } } catch (e: Exception) { runOnUiThread { d.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true; Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
                } }; d.show()
            }
    }

    private fun chooseStaffForAction(action: String) {
        io.execute { try {
            val rows = SupabaseApi.staff(staffToken)
            val candidates = (0 until rows.length()).map { rows.getJSONObject(it) }.filter { it.optString("staff_role") != "master" }
            runOnUiThread {
                if (candidates.isEmpty()) { Toast.makeText(this, tr("Admin / Delivery account नहीं मिला"), Toast.LENGTH_LONG).show(); return@runOnUiThread }
                val labels = candidates.map { "${it.optString("display_name")} • ${it.optString("login_id")} (${it.optString("staff_role")})" }.toTypedArray()
                AlertDialog.Builder(this).setTitle(tr(if (action == "reset_password") "किसका Password Reset करें?" else "किस Staff को Block / Unblock करें?"))
                    .setItems(labels) { _, which ->
                        val selected = candidates[which]
                        if (action == "reset_password") resetStaffPassword(selected) else toggleStaffActive(selected)
                    }.setNegativeButton(tr("Cancel"), null).show()
            }
        } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
    }

    /** Kaun kiska password badal sakta hai: Master -> khud/Admin/Delivery, Admin -> khud/Delivery. */
    private fun choosePasswordTarget() {
        if (demoMode || staffToken.isBlank()) { Toast.makeText(this, tr("Password बदलने के लिए असली Staff Login जरूरी है"), Toast.LENGTH_LONG).show(); return }
        io.execute { try {
            val rows = SupabaseApi.staff(staffToken)
            val all = (0 until rows.length()).map { rows.getJSONObject(it) }
            val candidates = all.filter { row ->
                val r = row.optString("staff_role")
                val self = row.optString("user_id") == staffUserId
                self || (staffRole == "master" && (r == "admin" || r == "delivery_boy")) || (staffRole == "admin" && r == "delivery_boy")
            }.sortedByDescending { it.optString("user_id") == staffUserId }
            runOnUiThread {
                if (candidates.isEmpty()) { Toast.makeText(this, tr("कोई Account नहीं मिला"), Toast.LENGTH_LONG).show(); return@runOnUiThread }
                val labels = candidates.map {
                    val me = if (it.optString("user_id") == staffUserId) tr("  ← मेरा Account") else ""
                    "${it.optString("display_name")} • ${it.optString("login_id")} (${it.optString("staff_role")})$me"
                }.toTypedArray()
                AlertDialog.Builder(this).setTitle(tr("किसका Password बदलना है?"))
                    .setItems(labels) { _, which -> resetStaffPassword(candidates[which]) }
                    .setNegativeButton(tr("Cancel"), null).show()
            }
        } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
    }

    private fun resetStaffPassword(staff: JSONObject) {
        val isSelf = staff.optString("user_id") == staffUserId
        val box = vertical().apply { setPadding(dp(16), dp(8), dp(16), 0) }
        val pwType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val current = EditText(this).apply { hint = tr("पुराना Password"); inputType = pwType; setSingleLine() }
        val input = EditText(this).apply { hint = tr("नया Password (8+ अक्षर)"); inputType = pwType; setSingleLine() }
        val confirm = EditText(this).apply { hint = tr("नया Password दोबारा"); inputType = pwType; setSingleLine() }
        if (isSelf) box.addView(current)
        box.addView(input); box.addView(confirm)
        AlertDialog.Builder(this).setTitle(tr(if (isSelf) "मेरा Password बदलें" else "Password बदलें: ${staff.optString("display_name")}"))
            .setView(box).setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("SAVE"), null).create().also { d ->
                d.setOnShowListener { d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val pass = input.text.toString()
                    if (pass.length < 8) { Toast.makeText(this, tr("Password कम से कम 8 अक्षर होना चाहिए"), Toast.LENGTH_LONG).show(); return@setOnClickListener }
                    if (pass != confirm.text.toString()) { Toast.makeText(this, tr("दोनों नए Password एक जैसे नहीं हैं"), Toast.LENGTH_LONG).show(); return@setOnClickListener }
                    if (isSelf && current.text.isBlank()) { Toast.makeText(this, tr("पुराना Password डालें"), Toast.LENGTH_LONG).show(); return@setOnClickListener }
                    val payload = JSONObject().put("action", "reset_password").put("user_id", staff.getString("user_id")).put("password", pass)
                    if (isSelf) payload.put("current_password", current.text.toString())
                    d.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                    io.execute {
                        try {
                            try { SupabaseApi.manageStaff(staffToken, payload) }
                            catch (e: Exception) {
                                if (e.message?.contains("401") == true && refreshStaffSession()) SupabaseApi.manageStaff(staffToken, payload) else throw e
                            }
                            runOnUiThread {
                                d.dismiss()
                                Toast.makeText(this, tr(if (isSelf) "आपका Password Supabase में बदल गया। अगली बार नए Password से Login करें।" else "Password Supabase में बदल गया"), Toast.LENGTH_LONG).show()
                            }
                        } catch (e: Exception) {
                            runOnUiThread { d.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true; Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() }
                        }
                    }
                } }
            }.show()
    }

    private fun toggleStaffActive(staff: JSONObject) {
        val activeNow = staff.optBoolean("is_active") && !staff.optBoolean("is_blocked")
        val newActive = !activeNow
        AlertDialog.Builder(this).setTitle(tr(if (newActive) "Unblock Staff?" else "Block Staff?"))
            .setMessage(tr(staff.optString("login_id"))).setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("CONFIRM")) { _, _ -> io.execute { try {
                SupabaseApi.manageStaff(staffToken, JSONObject().put("action", "set_active").put("user_id", staff.getString("user_id")).put("active", newActive))
                runOnUiThread { Toast.makeText(this, tr(if (newActive) "Staff Unblocked" else "Staff Blocked"), Toast.LENGTH_LONG).show(); showStaffManagement() }
            } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } } }.show()
    }

    private fun showLiveOrders() {
        if (demoMode) { showDemoUnavailable("Live Order Management", "Live Orders देखने और बदलने के लिए Supabase configuration और सुरक्षित Staff Login जरूरी है।"); return }
        val root = staffScreen("ORDER MANAGEMENT", "Live order list • Refresh करके नवीनतम डेटा देखें")
        val c = dashboardContent(root)
        c.addView(button("↻ REFRESH ORDERS", purple) { showLiveOrders() })
        loadOrdersInto(c, deliveryOnly = false)
        c.addView(button("BACK", navy) { gpsHandler.removeCallbacks(orderRefreshTask); if (staffRole == "master") showMasterDashboard() else showAdminDashboard() })
        setContentView(root)
        ordersRoot = root
        gpsHandler.removeCallbacks(orderRefreshTask)
        gpsHandler.postDelayed(orderRefreshTask, 20000)
    }

    private fun loadOrdersInto(parent: LinearLayout, deliveryOnly: Boolean) {
        // Ek hi orders-list view reuse hoti hai, taaki Refresh dabane par message/orders dobara-dobara na judein.
        var container = (0 until parent.childCount).map { parent.getChildAt(it) }.firstOrNull { it.tag == "orders_list" } as? LinearLayout
        if (container == null) { container = vertical().apply { tag = "orders_list" }; parent.addView(container) }
        container.removeAllViews()
        val list: LinearLayout = container
        if (demoMode) { list.addView(text("Demo mode में Live Orders उपलब्ध नहीं हैं।", 14f, muted)); return }
        io.execute { try {
            if (deliveryOnly) { try { val st = SupabaseApi.publicSettings().optJSONObject("settings"); if (st != null) { cafeAddress = st.optString("cafe_address", ""); cafeLocation = st.optString("cafe_location", "") } } catch (_: Exception) { } }
            val rows = try { SupabaseApi.orders(staffToken) } catch (e: Exception) {
                val m = e.message ?: ""
                if ((m.contains("401") || m.contains("JWT", true)) && refreshStaffSession()) SupabaseApi.orders(staffToken) else throw e
            }
            runOnUiThread {
                list.removeAllViews()
                var displayed = 0
                if (rows.length() == 0) list.addView(text("अभी कोई Order उपलब्ध नहीं है।\nRefresh करें। यदि ग्राहक को Order ID मिला है लेकिन यहाँ Order नहीं दिख रहा, तो Supabase SQL migration लागू करें।", 15f, muted))
                for (i in 0 until rows.length()) {
                    val order = rows.getJSONObject(i)
                    if (deliveryOnly && order.optString("assigned_delivery_user_id") != staffUserId) continue
                    val id = order.optString("id")
                    val status = order.optString("status", "placed")
                    if (deliveryOnly) { list.addView(buildDeliveryCard(order)); list.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(10)) }); displayed++; continue }
                    val itemsValue = order.opt("items")
                    val itemsText = when (itemsValue) {
                        is JSONArray -> (0 until itemsValue.length()).joinToString("\n") { index ->
                            val item = itemsValue.optJSONObject(index)
                            if (item != null) "• ${item.optString("name", "Item")} × ${item.optInt("quantity", 1)} — ₹${item.optString("unit_price", "0")}" else "• ${itemsValue.opt(index)}"
                        }
                        is String -> itemsValue
                        else -> itemsValue?.toString() ?: "Items data unavailable"
                    }
                    val card = vertical().apply { background = rounded(cardNavy, Color.rgb(70, 75, 92), 14); setPadding(dp(12), dp(12), dp(12), dp(12)) }
                    card.addView(text("Order ID: $id\nTotal: ₹${order.optString("total_amount")}\n${order.optString("customer_name")} • ${order.optString("customer_phone")}\n${order.optString("delivery_address")}\nStatus: $status\nItems:\n$itemsText", 14f, Color.WHITE))
                    displayed++
                    if (deliveryOnly && order.has("customer_latitude") && order.has("customer_longitude")) card.addView(button("🗺 SHOW CUSTOMER ON GOOGLE MAP", Color.rgb(31, 105, 150)) {
                        val lat=order.optDouble("customer_latitude"); val lon=order.optDouble("customer_longitude")
                        showGoogleMap("Customer Delivery Location", lat, lon)
                    })
                    if (deliveryOnly && order.has("customer_latitude") && order.has("customer_longitude")) card.addView(button("🧭 START NAVIGATION", Color.rgb(20, 130, 80)) {
                        startNavigation(order.optDouble("customer_latitude"), order.optDouble("customer_longitude"))
                    })
                    if (status == "delivered" && !order.isNull("delivery_proof_path") && staffRole in listOf("master", "admin")) card.addView(button("📷 DELIVERY PHOTO देखें", Color.rgb(31, 105, 150)) {
                        io.execute { try { val u = SupabaseApi.deliveryProofUrl(staffToken, id).optString("url"); runOnUiThread { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(u))) } } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
                    })
                    val pay = if (order.isNull("payment_status")) "" else order.optString("payment_status")
                    val unpaid = pay.isNotEmpty() && pay != "paid" && pay != "cod"
                    if (pay.isNotEmpty()) {
                        val state = when (pay) { "paid" -> "✅ Payment मिल गया"; "submitted" -> "⏳ जाँच बाकी"; "rejected" -> "❌ Payment नहीं मिला"; "cod" -> "💵 Cash लेना है"; else -> "अभी payment नहीं हुआ" }
                        val utr = if (order.isNull("payment_utr")) "-" else order.optString("payment_utr")
                        card.addView(text("पेमेंट तरीका: ${if (pay == "cod") "Cash on Delivery" else "UPI"}\nऑर्डर की रकम: ₹${order.optString("total_amount")}\nUTR: $utr\nस्थिति: $state", 15f, gold, true))
                    }
                    if (!deliveryOnly && pay == "submitted" && status == "placed" && staffRole in listOf("master", "admin")) {
                        listOf(true to "✅ Payment मिला", false to "❌ नहीं मिला").forEach { (ok, label) ->
                            card.addView(button(label, if (ok) Color.rgb(30, 135, 82) else Color.rgb(170, 48, 55)) {
                                AlertDialog.Builder(this).setTitle(tr(label))
                                    .setMessage("अपने bank/UPI app में ₹${order.optString("total_amount")} और UTR ${order.optString("payment_utr")} मिलाकर पक्का करें।")
                                    .setPositiveButton(tr("OK")) { _, _ ->
                                        io.execute { try { SupabaseApi.confirmPayment(staffToken, id, ok); runOnUiThread { showLiveOrders() } }
                                            catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
                                    }.setNegativeButton(tr("CANCEL"), null).show()
                            })
                        }
                    }
                    if (!deliveryOnly && staffRole in listOf("master", "admin")) card.addView(button("ASSIGN DELIVERY BOY", Color.rgb(31, 105, 150)) { assignOrder(id) })
                    if (!deliveryOnly && staffRole == "master") {
                        if (status != "delivered" && status != "cancelled") card.addView(button("❌ CANCEL ORDER", Color.rgb(200, 110, 30)) { confirmManageOrder("cancel", id) })
                        card.addView(button("🗑 DELETE ORDER (हमेशा के लिए)", Color.rgb(170, 48, 55)) { confirmManageOrder("delete", id) })
                    }
                    val next = when (status) { "placed" -> "accepted"; "accepted" -> "preparing"; "preparing" -> "ready_for_pickup"; "ready_for_pickup" -> "picked_up"; "picked_up" -> "out_for_delivery"; "out_for_delivery" -> "delivered"; else -> "" }
                    if (!unpaid && next.isNotBlank() && (staffRole != "delivery_boy" || order.optString("assigned_delivery_user_id") == staffUserId)) card.addView(button(if (next == "preparing") "📦 PACKING शुरू करें" else "UPDATE → $next", gold, Color.BLACK) {
                        io.execute { try { SupabaseApi.updateOrder(id, staffToken, JSONObject().put("status", next)); runOnUiThread {
                            if (next == "out_for_delivery" && staffRole == "delivery_boy") startDeliveryGps(id)
                            if (next == "delivered" && staffRole == "delivery_boy") stopService(Intent(this, StaffLocationService::class.java))
                            Toast.makeText(this, tr("Order updated"), Toast.LENGTH_SHORT).show(); if (deliveryOnly) showDeliveryDashboard() else showLiveOrders()
                        } } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
                    })
                    if (deliveryOnly && status == "out_for_delivery") card.addView(button("▶ SHARE GPS FOR THIS ORDER", Color.rgb(31, 105, 150)) { startDeliveryGps(id) })
                    list.addView(card)
                    list.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(10)) })
                }
                if (deliveryOnly && displayed == 0 && rows.length() > 0) list.addView(text("आपके नाम कोई Order assign नहीं है।", 15f, muted))
            }
        } catch (e: Exception) { runOnUiThread {
            list.addView(text("Orders load नहीं हुए: ${e.message}\nLogout करके दोबारा Login करें, और Supabase में 202611250001_orders_admin_visibility.sql चलाई गई है यह जाँचें।", 14f, Color.RED))
            Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show()
        } } }
    }

    private fun fmtMoney(d: Double): String = if (d == Math.floor(d)) d.toLong().toString() else String.format(Locale.US, "%.2f", d)

    /**
     * V3.36: Delivery boy ko sirf delivery charge dikhta hai. Items, rate aur order total nahi.
     * Charge: "Delivery charge" row se, ya purane orders me total minus items ka jod.
     */
    private fun deliveryChargeOf(order: JSONObject): Double {
        val v = order.opt("items")
        var foodSum = 0.0
        var feeSum = 0.0
        var hasFeeRow = false
        if (v is JSONArray) {
            for (k in 0 until v.length()) {
                val row = v.optJSONObject(k) ?: continue
                val line = row.optInt("quantity", 1) * row.optDouble("unit_price", 0.0)
                if (row.optString("name").equals("Delivery charge", ignoreCase = true)) { hasFeeRow = true; feeSum += line }
                else foodSum += line
            }
        }
        if (hasFeeRow) return feeSum
        val total = order.optDouble("total_amount", 0.0)
        return (total - foodSum).coerceAtLeast(0.0)
    }

    private fun openCafePickup() {
        val parts = cafeLocation.split(",").map { it.trim().toDoubleOrNull() }
        val lat = parts.getOrNull(0); val lon = parts.getOrNull(1)
        if (parts.size == 2 && lat != null && lon != null) { startNavigation(lat, lon); return }
        if (cafeAddress.isNotBlank()) {
            try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0?q=" + android.net.Uri.encode(cafeAddress)))) }
            catch (e: Exception) { Toast.makeText(this, tr("Map app नहीं खुला: ${e.message}"), Toast.LENGTH_LONG).show() }
        } else Toast.makeText(this, tr("Cafe का पता अभी Master ने सेट नहीं किया"), Toast.LENGTH_LONG).show()
    }

    private fun callCustomer(phone: String) {
        try { startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + android.net.Uri.encode(phone)))) }
        catch (e: Exception) { Toast.makeText(this, tr("Call app नहीं खुला"), Toast.LENGTH_LONG).show() }
    }

    private fun buildDeliveryCard(order: JSONObject): LinearLayout {
        val id = order.optString("id"); val status = order.optString("status", "placed")
        val card = vertical().apply { background = rounded(cardNavy, Color.rgb(70, 75, 92), 14); setPadding(dp(12), dp(12), dp(12), dp(12)) }
        card.addView(text("ORDER #${id.take(8).uppercase()}  •  ${status.replace('_', ' ').uppercase()}", 15f, gold, true))
        if (order.optString("payment_status") == "cod") card.addView(text("💵 CASH लेना है: ₹${order.optString("total_amount")}", 17f, gold, true))
        if (order.optString("payment_status") == "paid") card.addView(text("✅ Payment हो चुका है, cash न लें", 15f, Color.WHITE, true))
        // PICKUP
        card.addView(text("📍 PICKUP — यहाँ से Order उठाना है", 14f, gold, true).apply { setPadding(0, dp(10), 0, 0) })
        card.addView(text("24 MEMORY RECORD CAFE\n" + cafeAddress.ifBlank { "(Master ने Cafe का पता अभी सेट नहीं किया)" }, 14f, Color.WHITE))
        card.addView(button("🧭 CAFE तक NAVIGATE", Color.rgb(20, 130, 80)) { openCafePickup() })
        // DROP
        val phone = order.optString("customer_phone")
        card.addView(text("🏠 DROP — यहाँ Delivery देनी है", 14f, gold, true).apply { setPadding(0, dp(10), 0, 0) })
        card.addView(text("${order.optString("customer_name")}\n📞 $phone\n${order.optString("delivery_address")}", 14f, Color.WHITE))
        if (phone.isNotBlank()) card.addView(button("📞 CUSTOMER को CALL करें", Color.rgb(31, 105, 150)) { callCustomer(phone) })
        if (order.has("customer_latitude") && !order.isNull("customer_latitude") && order.has("customer_longitude") && !order.isNull("customer_longitude")) {
            val lat = order.optDouble("customer_latitude"); val lon = order.optDouble("customer_longitude")
            card.addView(button("🗺 CUSTOMER को MAP पर देखें", Color.rgb(31, 105, 150)) { showGoogleMap("Customer Delivery Location", lat, lon) })
            card.addView(button("🧭 CUSTOMER तक NAVIGATE", Color.rgb(20, 130, 80)) { startNavigation(lat, lon) })
        }
        card.addView(text("🔒 Delivery पूरी होते ही Customer का नंबर और पता इस ऐप से अपने-आप हट जाएगा।", 12f, muted))
        // V3.36: Delivery boy ko sirf delivery charge dikhta hai (items / rate / order total nahi).
        val fee = deliveryChargeOf(order)
        card.addView(text(if (fee > 0.001) "🛵 Delivery charge: ₹${fmtMoney(fee)}" else "🛵 Delivery charge: FREE / ₹0", 16f, gold, true).apply { setPadding(0, dp(10), 0, dp(4)) })
        // ACTIONS
        if (status == "out_for_delivery") {
            card.addView(button("▶ SHARE GPS FOR THIS ORDER", Color.rgb(31, 105, 150)) { startDeliveryGps(id) })
            card.addView(button("📸 DELIVERED — PHOTO खींचकर पूरी करें", gold, Color.BLACK) { startProofCapture(id) })
        } else {
            val next = when (status) { "placed" -> "accepted"; "accepted" -> "preparing"; "preparing" -> "ready_for_pickup"; "ready_for_pickup" -> "picked_up"; "picked_up" -> "out_for_delivery"; else -> "" }
            if (next.isNotBlank()) card.addView(button(if (next == "preparing") "📦 PACKING शुरू करें" else "UPDATE → $next", gold, Color.BLACK) {
                io.execute { try { SupabaseApi.updateOrder(id, staffToken, JSONObject().put("status", next)); runOnUiThread {
                    if (next == "out_for_delivery") startDeliveryGps(id)
                    Toast.makeText(this, tr("Order updated"), Toast.LENGTH_SHORT).show(); showDeliveryDashboard()
                } } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
            })
        }
        return card
    }

    private fun startProofCapture(orderId: String) {
        try {
            val dir = java.io.File(cacheDir, "proofs").apply { mkdirs() }
            val f = java.io.File(dir, "proof_$orderId.jpg")
            proofOrderId = orderId; proofFile = f
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
            val i = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).putExtra(android.provider.MediaStore.EXTRA_OUTPUT, uri)
                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivityForResult(i, reqProof)
        } catch (e: Exception) { Toast.makeText(this, tr("Camera नहीं खुला: ${e.message}"), Toast.LENGTH_LONG).show() }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == 7432) {
            super.onActivityResult(requestCode, resultCode, data)
            val picked = data?.data
            if (resultCode == RESULT_OK && picked != null) uploadApk(picked)
            return
        }
        if (requestCode == 7431) {
            super.onActivityResult(requestCode, resultCode, data)
            val picked = data?.data
            if (resultCode == RESULT_OK && picked != null) uploadFoodPhoto(picked)
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != reqProof) return
        val f = proofFile; val oid = proofOrderId
        if (resultCode != RESULT_OK || f == null || oid == null || !f.exists() || f.length() == 0L) {
            Toast.makeText(this, tr("फोटो नहीं ली गई — Delivery पूरी नहीं मानी गई"), Toast.LENGTH_LONG).show(); return
        }
        uploadProofAndComplete(oid, f)
    }

    private fun uploadProofAndComplete(orderId: String, file: java.io.File) {
        Toast.makeText(this, tr("फोटो upload हो रही है…"), Toast.LENGTH_LONG).show()
        io.execute { try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1; while (opts.outWidth / sample > 1600 || opts.outHeight / sample > 1600) sample *= 2
            var bmp = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample }) ?: throw IllegalStateException("Photo पढ़ी नहीं जा सकी")
            val deg = when (android.media.ExifInterface(file.absolutePath).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90; 3 -> 180; 8 -> 270; else -> 0 }
            if (deg != 0) bmp = android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(deg.toFloat()) }, true)
            val bos = java.io.ByteArrayOutputStream(); bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 70, bos)
            val b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
            try { SupabaseApi.completeDelivery(staffToken, orderId, b64) } catch (e: Exception) {
                val m = e.message ?: ""
                if ((m.contains("401") || m.contains("JWT", true)) && refreshStaffSession()) SupabaseApi.completeDelivery(staffToken, orderId, b64) else throw e
            }
            file.delete()
            runOnUiThread {
                stopService(Intent(this, StaffLocationService::class.java))
                Toast.makeText(this, tr("✅ Delivery पूरी। Customer का नंबर/पता हटा दिया गया।"), Toast.LENGTH_LONG).show()
                showDeliveryDashboard()
            }
        } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr("Upload fail: ${e.message}\nदोबारा फोटो खींचकर try करें।"), Toast.LENGTH_LONG).show() } } }
    }

    private fun confirmManageOrder(action: String, orderId: String) {
        val short = orderId.take(8).uppercase()
        val isDelete = action == "delete"
        AlertDialog.Builder(this)
            .setTitle(tr(if (isDelete) "Order #$short DELETE करें?" else "Order #$short CANCEL करें?"))
            .setMessage(tr(if (isDelete) "यह Order, उसकी Delivery Photo और GPS record हमेशा के लिए हट जाएँगे। वापस नहीं आएँगे।" else "Order रद्द हो जाएगा। Customer को 'ऑर्डर रद्द' दिखेगा और Delivery Boy की list से हट जाएगा।"))
            .setNegativeButton(tr("नहीं"), null)
            .setPositiveButton(tr(if (isDelete) "हाँ, DELETE" else "हाँ, CANCEL")) { _, _ ->
                io.execute { try {
                    val res = try { SupabaseApi.manageOrder(staffToken, action, orderId) } catch (e: Exception) {
                        val m = e.message ?: ""
                        if ((m.contains("401") || m.contains("JWT", true)) && refreshStaffSession()) SupabaseApi.manageOrder(staffToken, action, orderId) else throw e
                    }
                    if (isDelete && !res.isNull("proof_path")) {
                        val pp = res.optString("proof_path")
                        if (pp.isNotBlank()) SupabaseApi.deleteProofFile(staffToken, pp)
                    }
                    runOnUiThread { Toast.makeText(this, tr(if (isDelete) "Order हट गया" else "Order Cancel हो गया"), Toast.LENGTH_LONG).show(); showLiveOrders() }
                } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
            }.show()
    }

    private fun assignOrder(orderId: String) {
        if (demoMode) { Toast.makeText(this, tr("Demo mode में Order assign नहीं किया जा सकता।"), Toast.LENGTH_LONG).show(); return }
        io.execute { try {
            val rows = SupabaseApi.staff(staffToken)
            val delivery = (0 until rows.length()).map { rows.getJSONObject(it) }.filter { it.optString("staff_role") == "delivery_boy" && it.optBoolean("is_active") && !it.optBoolean("is_blocked") }
            runOnUiThread {
                if (delivery.isEmpty()) { Toast.makeText(this, tr("पहले Delivery Boy account बनाएँ"), Toast.LENGTH_LONG).show(); return@runOnUiThread }
                val labels = delivery.map { "${it.optString("display_name")} • ${it.optString("login_id")}" }.toTypedArray()
                AlertDialog.Builder(this).setTitle(tr("Assign Delivery Boy")).setItems(labels) { _, which ->
                    io.execute { try { SupabaseApi.updateOrder(orderId, staffToken, JSONObject().put("assigned_delivery_user_id", delivery[which].getString("user_id"))); runOnUiThread { Toast.makeText(this, tr("Delivery Boy assigned"), Toast.LENGTH_SHORT).show(); showLiveOrders() } } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
                }.show()
            }
        } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
    }

    /** Opens an in-app Google Maps view for the selected delivery coordinate. */
    private fun showGoogleMap(title: String, lat: Double, lon: Double, rider: Boolean = false) {
        if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            Toast.makeText(this, tr("Valid GPS location उपलब्ध नहीं है"), Toast.LENGTH_LONG).show(); return
        }
        val root = staffScreen("GOOGLE MAP", title)
        val content = dashboardContent(root)
        content.addView(text("Map marker: $lat, $lon", 13f, muted))
        val map = newMap().apply {
            if (rider) setRider(lat, lon) else setCustomer(lat, lon, title)
            moveTo(lat, lon, 17f, false)
        }
        content.addView(map, LinearLayout.LayoutParams(-1, 0, 1f))
        content.addView(button("OPEN IN GOOGLE MAPS APP", Color.rgb(31, 105, 150)) {
            val uri = android.net.Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lon")
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        })
        content.addView(button("BACK TO DELIVERY", navy) { showDeliveryDashboard() })
        setContentView(root)
    }

    private fun showMyGoogleMap() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            askLocationPermission(712, true)
            Toast.makeText(this, tr("Location permission दें, फिर Google Map खोलें"), Toast.LENGTH_LONG).show(); return
        }
        val manager = getSystemService(LOCATION_SERVICE) as LocationManager
        val location = try {
            (if (fine) manager.getLastKnownLocation(LocationManager.GPS_PROVIDER) else null)
                ?: manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        } catch (_: SecurityException) { null }
        if (location == null) {
            Toast.makeText(this, tr("GPS चालू करें और कुछ देर बाद फिर कोशिश करें"), Toast.LENGTH_LONG).show(); return
        }
        showGoogleMap("Delivery Boy Current Location", location.latitude, location.longitude, rider = true)
    }

    private fun showDemoUnavailable(title: String, message: String) {
        val root = staffScreen(title, "DEMO MODE")
        val c = dashboardContent(root)
        c.addView(text(message, 15f, Color.WHITE))
        c.addView(button("BACK", navy) { if (staffRole == "master") showMasterDashboard() else if (staffRole == "admin") showAdminDashboard() else showDeliveryDashboard() })
        setContentView(root)
    }

    private fun showLiveLocations() {
        if (demoMode) { showDemoUnavailable("LIVE DELIVERY GPS", "Live GPS records देखने के लिए Supabase configuration और सुरक्षित Staff Login जरूरी है।"); return }
        val root = staffScreen("LIVE DELIVERY GPS", "AUTO UPDATE: हर 15 सेकंड • GPS sender: लगभग हर 12 सेकंड")
        val c = dashboardContent(root)
        c.addView(button("↻ REFRESH GPS", purple) { showLiveLocations() })
        io.execute { try {
            val rows = SupabaseApi.locations(staffToken)
            runOnUiThread {
                if (rows.length() == 0) c.addView(text("अभी GPS point उपलब्ध नहीं है। Delivery Boy को GPS sharing शुरू करनी होगी।", 14f, muted))
                val seen = mutableSetOf<String>()
                for (i in 0 until rows.length()) {
                    val x = rows.getJSONObject(i); val uid = x.optString("delivery_user_id")
                    if (!seen.add(uid)) continue
                    val lat = x.optDouble("latitude"); val lon = x.optDouble("longitude")
                    val point = vertical().apply { background = rounded(cardNavy, Color.rgb(65, 72, 88), 12); setPadding(dp(12), dp(12), dp(12), dp(12)) }
                    point.addView(text("Delivery ID: ${uid.take(8)}\nLatitude: $lat\nLongitude: $lon\nAccuracy: ${x.optString("accuracy_m", "N/A")} m\nLast GPS update: ${x.optString("recorded_at")}", 14f, Color.WHITE))
                    point.addView(button("OPEN LOCATION IN MAP", Color.rgb(31, 105, 150)) { try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:$lat,$lon?q=$lat,$lon"))) } catch (_: Exception) { Toast.makeText(this, tr("Map app नहीं मिला"), Toast.LENGTH_SHORT).show() } })
                    c.addView(point)
                }
            }
        } catch (e: Exception) { runOnUiThread { Toast.makeText(this, tr(e.message), Toast.LENGTH_LONG).show() } } }
        c.addView(button("BACK", navy) { if (staffRole == "master") showMasterDashboard() else showAdminDashboard() })
        setContentView(root)
        gpsHandler.removeCallbacks(gpsRefreshTask)
        gpsHandler.postDelayed(gpsRefreshTask, 15000L)
    }

    private var menuSeedChecked = false

    /** V3.38: Admin/Master ke menu screen se bhi server khali ho to is phone ka menu seed karo (pehle ye sirf customer Home par hota tha, jo staff login me kabhi nahi khulta). */
    private fun seedMenuIfServerEmpty() {
        if (demoMode || menuSeedChecked || foods.isEmpty()) return
        menuSeedChecked = true
        io.execute { try {
            val arr = SupabaseApi.publicMenu()
            if (arr.length() == 0) runOnUiThread { foods.forEachIndexed { i, f -> pushMenuItem(f, i) } }
        } catch (_: Exception) { menuSeedChecked = false } }
    }

    private fun showAdminPanel() {
        val root = staffScreen("MENU & STOCK", "इस डिवाइस का Menu / Stock")
        val content = dashboardContent(root)
        content.addView(button("ADD MENU ITEM", gold, Color.BLACK) { addFoodDialog() })
        content.addView(button("BACK TO DASHBOARD", navy) { if (staffRole == "master") showMasterDashboard() else showAdminDashboard() })
        foods.forEach { food ->
            val box = android.widget.FrameLayout(this)
            val photo = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; alpha = if (food.available) 1f else 0.35f }
            box.addView(photo, android.widget.FrameLayout.LayoutParams(-1, -1))
            if (food.imagePath.isNotBlank()) loadFoodPhoto(photo, food.imagePath)
            box.addView(button(if (food.available) "STOCK OUT" else "वापस STOCK में", if (food.available) Color.rgb(210, 65, 70) else Color.rgb(30, 135, 82)) {
                food.available = !food.available; pushMenuItem(food); saveFoods(); showAdminPanel()
            }, android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(8), dp(8)) })
            content.addView(box, LinearLayout.LayoutParams(-1, dp(180)).apply { setMargins(0, dp(14), 0, dp(6)) })
            content.addView(text("${food.name}\n₹${food.price} • ${if (food.available) "In stock" else "Out of stock"}", 15f, Color.WHITE, true))
            val row = horizontal()
            row.addView(button("PHOTO", Color.rgb(37, 100, 145)) { pickFoodPhoto(food) }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(button("DELETE", Color.rgb(120, 35, 48)) {
                AlertDialog.Builder(this).setTitle(tr("Delete product?")).setMessage(tr(food.name))
                    .setNegativeButton(tr("Cancel"), null).setPositiveButton(tr("Delete")) { _, _ -> foods.remove(food); deleteMenuFromServer(food.name, food.imagePath); saveFoods(); showAdminPanel() }.show()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            content.addView(row)
            content.addView(button("🏷 ${tr("DISCOUNT / RATING")}: ${food.discountPercent}% • ⭐ ${food.rating}", Color.rgb(60, 70, 110)) { editOfferDialog(food) })
        }
        setContentView(root)
        syncMenuFromServer { if (root.isAttachedToWindow) showAdminPanel() }
    }

    private fun editOfferDialog(food: Food) {
        val d = EditText(this).apply { hint = tr("Discount % (0-90)"); inputType = InputType.TYPE_CLASS_NUMBER; setText(food.discountPercent.toString()) }
        val r = EditText(this).apply { hint = tr("Rating 0-5 (e.g. 4.5)"); inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL; setText(food.rating.toString()) }
        val wrap = vertical().apply { setPadding(dp(20), dp(8), dp(20), 0); addView(d); addView(r) }
        AlertDialog.Builder(this).setTitle(tr("Discount / Rating: ${food.name}")).setView(wrap)
            .setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("Save")) { _, _ ->
                val index = foods.indexOf(food)
                if (index >= 0) {
                    foods[index] = food.copy(discountPercent = d.text.toString().toIntOrNull()?.coerceIn(0, 90) ?: 0, rating = r.text.toString().toDoubleOrNull()?.coerceIn(0.0, 5.0) ?: 0.0)
                    pushMenuItem(foods[index], index)
                    saveFoods(); showAdminPanel()
                }
            }.show()
    }

    private var photoFoodName = ""

    private fun pickFoodPhoto(food: Food) {
        if (demoMode || staffRole != "master" || staffToken.isBlank()) {
            editFoodPhotoDialog(food)
            return
        }
        AlertDialog.Builder(this).setTitle(food.name)
            .setPositiveButton("Gallery") { _, _ ->
                photoFoodName = food.name
                startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 7431)
            }
            .setNeutralButton("URL / Path") { _, _ -> editFoodPhotoDialog(food) }
            .show()
    }

    private fun uploadFoodPhoto(uri: android.net.Uri) {
        val name = photoFoodName
        val token = staffToken
        Toast.makeText(this, "Photo upload ho rahi hai...", Toast.LENGTH_SHORT).show()
        io.execute {
            try {
                val type = contentResolver.getType(uri) ?: "image/jpeg"
                val bytes = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                if (bytes.size > 5 * 1024 * 1024) throw IllegalStateException("Photo 5 MB se badi hai")
                val ext = if (type == "image/png") "png" else if (type == "image/webp") "webp" else "jpg"
                val file = "menu/${System.currentTimeMillis()}.$ext"
                val base = BuildConfig.SUPABASE_URL.trimEnd('/')
                val c = java.net.URL("$base/storage/v1/object/menu-images/$file")
                    .openConnection() as java.net.HttpURLConnection
                c.requestMethod = "POST"
                c.doOutput = true
                c.connectTimeout = 20000
                c.readTimeout = 60000
                c.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                c.setRequestProperty("Authorization", "Bearer $token")
                c.setRequestProperty("Content-Type", type)
                c.outputStream.use { it.write(bytes) }
                val code = c.responseCode
                if (code !in 200..299) throw IllegalStateException("Server error $code")
                val url = "$base/storage/v1/object/public/menu-images/$file"
                runOnUiThread {
                    val i = foods.indexOfFirst { it.name == name }
                    if (i >= 0) {
                        foods[i] = foods[i].copy(imagePath = url)
                        pushMenuItem(foods[i])
                        saveFoods()
                        showAdminPanel()
                        Toast.makeText(this, "Photo lag gayi", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "Upload fail: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun editFoodPhotoDialog(food: Food) {
        val input = EditText(this).apply {
            hint = tr("Storage path e.g. menu/pizza.jpg or full HTTPS URL")
            setText(food.imagePath)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        val wrap = vertical().apply { setPadding(dp(20), dp(8), dp(20), 0); addView(input) }
        AlertDialog.Builder(this)
            .setTitle(tr("Food Photo: ${food.name}"))
            .setMessage(tr("पहले Supabase के public Storage bucket में मौजूद फोटो का path डालें।"))
            .setView(wrap)
            .setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("Save Photo")) { _, _ ->
                val index = foods.indexOf(food)
                if (index >= 0) {
                    foods[index] = food.copy(imagePath = input.text.toString().trim()); pushMenuItem(foods[index], index)
                    saveFoods()
                    showAdminPanel()
                }
            }.show()
    }

    private fun addFoodDialog() {
        val box = vertical().apply { setPadding(dp(16), dp(4), dp(16), 0) }
        val name = EditText(this).apply { hint = tr("Food name") }
        val price = EditText(this).apply { hint = tr("Price (₹)"); inputType = InputType.TYPE_CLASS_NUMBER }
        val category = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("COMBO", "VEG", "NON-VEG", "COFFEE", "ICE CREAM", "COLD DRINK")) }
        val description = EditText(this).apply { hint = tr("Short description") }
        val imagePath = EditText(this).apply { hint = tr("Photo URL or Storage path (e.g. pizza/chicken.jpg)"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI }
        val discount = EditText(this).apply { hint = tr("Discount % (0-90, optional)"); inputType = InputType.TYPE_CLASS_NUMBER }
        val rating = EditText(this).apply { hint = tr("Rating 0-5 (e.g. 4.5, optional)"); inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL }
        box.addView(name); box.addView(price); box.addView(category); box.addView(description); box.addView(imagePath); box.addView(discount); box.addView(rating)
        AlertDialog.Builder(this).setTitle(tr("Add Menu Item")).setView(box).setPositiveButton(tr("Add")) { _, _ ->
            val n = name.text.toString().trim(); val p = price.text.toString().toIntOrNull()
            if (n.isNotEmpty() && p != null && p >= 0) { val cat = category.selectedItem.toString(); foods.add(Food(n, cat, p, description.text.toString().ifBlank { "Freshly prepared at our cafe." }, if (cat == "VEG") "🥗" else if (cat == "NON-VEG") "🍗" else if (cat == "COFFEE") "☕" else if (cat == "ICE CREAM") "🍦" else if (cat == "COLD DRINK") "🥤" else "🍽️", true, imagePath.text.toString().trim(), discount.text.toString().toIntOrNull()?.coerceIn(0, 90) ?: 0, rating.text.toString().toDoubleOrNull()?.coerceIn(0.0, 5.0) ?: 0.0)); pushMenuItem(foods.last()); saveFoods(); showAdminPanel() }
            else Toast.makeText(this, tr("Enter food name and a valid price"), Toast.LENGTH_LONG).show()
        }.setNegativeButton(tr("Cancel"), null).show()
    }
}
