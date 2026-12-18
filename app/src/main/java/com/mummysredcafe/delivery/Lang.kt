package com.mummysredcafe.delivery

import android.content.Context

/**
 * तीन भाषाएँ: English (default, नया ऐप खुलने पर), हिन्दी, বাংলা.
 * भाषा Settings से बदलती है और फोन में सेव रहती है (Customer / Admin / Master / Delivery सब के लिए).
 * हर entry: "स्रोत टेक्स्ट" to arrayOf(English, Hindi, Bengali)
 */
object Lang {
    const val EN = "en"; const val HI = "hi"; const val BN = "bn"
    var current: String = EN

    fun load(ctx: Context) {
        current = ctx.getSharedPreferences("app_lang", Context.MODE_PRIVATE).getString("lang", EN) ?: EN
    }

    fun set(ctx: Context, code: String) {
        current = code
        ctx.getSharedPreferences("app_lang", Context.MODE_PRIVATE).edit().putString("lang", code).apply()
    }

    private fun idx() = when (current) { HI -> 1; BN -> 2; else -> 0 }

    fun tr(s: String): String {
        if (s.isEmpty()) return s
        val i = idx()
        D[s]?.let { return it[i] }
        for ((p, v) in P) if (s.startsWith(p)) return v[i] + s.substring(p.length)
        for ((q, v) in S) if (s.endsWith(q)) return s.substring(0, s.length - q.length) + v[i]
        return s
    }

    // शुरुआत (prefix) वाले dynamic text
    private val P = listOf(
        "Added to My Order (" to arrayOf("Added to My Order (", "मेरे ऑर्डर में जोड़ा गया (", "আমার অর্ডারে যোগ হয়েছে ("),
        "PRICE = ₹" to arrayOf("PRICE = ₹", "मूल्य = ₹", "দাম = ₹"),
        "TOTAL: ₹" to arrayOf("TOTAL: ₹", "कुल: ₹", "মোট: ₹"),
        "Order total: ₹" to arrayOf("Order total: ₹", "ऑर्डर कुल: ₹", "অর্ডারের মোট: ₹"),
        "Login fail: " to arrayOf("Login failed: ", "लॉगिन विफल: ", "লগইন ব্যর্থ: "),
        "Save failed: " to arrayOf("Save failed: ", "सेव विफल: ", "সেভ ব্যর্থ: "),
        "UPDATE → " to arrayOf("UPDATE → ", "अपडेट → ", "আপডেট → "),
        "Food Photo: " to arrayOf("Food Photo: ", "फ़ूड फोटो: ", "খাবারের ছবি: ")
    )

    // अंत (suffix) वाले dynamic text
    private val S = listOf(
        " Login" to arrayOf(" Login", " लॉगिन", " লগইন"),
        " • In stock" to arrayOf(" • In stock", " • स्टॉक में", " • স্টকে আছে"),
        " • Out of stock" to arrayOf(" • Out of stock", " • स्टॉक खत्म", " • স্টক শেষ")
    )

    private val D: Map<String, Array<String>> = mapOf(
        // ---- Address picker / checkout
        "Select delivery location" to arrayOf("Select delivery location", "डिलीवरी लोकेशन चुनें", "ডেলিভারি লোকেশন বেছে নিন"),
        "Select a location" to arrayOf("Select a location", "लोकेशन चुनें", "লোকেশন বেছে নিন"),
        "Search for area, street name…" to arrayOf("Search for area, street name…", "इलाका या सड़क का नाम खोजें…", "এলাকা বা রাস্তার নাম খুঁজুন…"),
        "Move pin to your exact delivery location" to arrayOf("Move pin to your exact delivery location", "पिन को अपनी सही डिलीवरी जगह पर ले जाएँ", "পিনটি আপনার ঠিক ডেলিভারি জায়গায় সরান"),
        "🎯 Use current location" to arrayOf("🎯 Use current location", "🎯 मेरी मौजूदा लोकेशन", "🎯 আমার বর্তমান লোকেশন"),
        "Delivery details" to arrayOf("Delivery details", "डिलीवरी विवरण", "ডেলিভারির বিবরণ"),
        "Locating…" to arrayOf("Locating…", "लोकेशन खोज रहे हैं…", "লোকেশন খোঁজা হচ্ছে…"),
        "Address details* (Floor, House no.)" to arrayOf("Address details* (Floor, House no.)", "पते का विवरण* (मंज़िल, मकान नं.)", "ঠিকানার বিবরণ* (তলা, বাড়ি নং)"),
        "Receiver details for this address" to arrayOf("Receiver details for this address", "इस पते पर पाने वाले का विवरण", "এই ঠিকানায় প্রাপকের বিবরণ"),
        "Receiver name" to arrayOf("Receiver name", "पाने वाले का नाम", "প্রাপকের নাম"),
        "Receiver mobile number" to arrayOf("Receiver mobile number", "पाने वाले का मोबाइल नंबर", "প্রাপকের মোবাইল নম্বর"),
        "Save address" to arrayOf("Save address", "पता सेव करें", "ঠিকানা সেভ করুন"),
        "No results found" to arrayOf("No results found", "कोई नतीजा नहीं मिला", "কোনো ফলাফল পাওয়া যায়নি"),
        "Enter address details (floor / house no.)" to arrayOf("Enter address details (floor / house no.)", "पते का विवरण डालें (मंज़िल / मकान नं.)", "ঠিকানার বিবরণ দিন (তলা / বাড়ি নং)"),
        "Receiver name and a valid 10-digit mobile number are required" to arrayOf("Receiver name and a valid 10-digit mobile number are required", "पाने वाले का नाम और सही 10 अंकों का मोबाइल नंबर जरूरी है", "প্রাপকের নাম ও সঠিক ১০ সংখ্যার মোবাইল নম্বর দিতে হবে"),
        "Location permission दें, फिर \"Use current location\" दबाएँ" to arrayOf("Allow location permission, then tap \"Use current location\"", "Location permission दें, फिर \"मेरी मौजूदा लोकेशन\" दबाएँ", "লোকেশন অনুমতি দিন, তারপর \"আমার বর্তমান লোকেশন\" চাপুন"),
        "GPS चालू करें और कुछ देर बाद फिर कोशिश करें" to arrayOf("Turn on GPS and try again in a moment", "GPS चालू करें और कुछ देर बाद फिर कोशिश करें", "GPS চালু করুন এবং একটু পরে আবার চেষ্টা করুন"),
        "Current location नहीं मिली। GPS/Location चालू करके फिर कोशिश करें।" to arrayOf("Current location not found. Turn on GPS/Location and try again.", "Current location नहीं मिली। GPS/Location चालू करके फिर कोशिश करें।", "বর্তমান লোকেশন পাওয়া যায়নি। GPS/লোকেশন চালু করে আবার চেষ্টা করুন।"),
        "Valid location उपलब्ध नहीं है" to arrayOf("Valid location is not available", "Valid location उपलब्ध नहीं है", "সঠিক লোকেশন পাওয়া যাচ্ছে না"),
        "Checkout" to arrayOf("Checkout", "चेकआउट", "চেকআউট"),
        "📍 Delivery address" to arrayOf("📍 Delivery address", "📍 डिलीवरी का पता", "📍 ডেলিভারির ঠিকানা"),
        "✔ GPS location saved" to arrayOf("✔ GPS location saved", "✔ GPS लोकेशन सेव है", "✔ GPS লোকেশন সেভ আছে"),
        "CHANGE ADDRESS" to arrayOf("CHANGE ADDRESS", "पता बदलें", "ঠিকানা বদলান"),
        "TRACK ORDER" to arrayOf("TRACK ORDER", "ऑर्डर ट्रैक करें", "অর্ডার ট্র্যাক করুন"),
        // ---- Single login
        "Admin Login" to arrayOf("Admin Login", "एडमिन लॉगिन", "অ্যাডমিন লগইন"),
        "👑 Master Owner\n🛠 Business Admin\n🛵 Delivery Boy" to arrayOf("👑 Master Owner\n🛠 Business Admin\n🛵 Delivery Boy", "👑 मास्टर ओनर\n🛠 बिज़नेस एडमिन\n🛵 डिलीवरी बॉय", "👑 মাস্টার ওনার\n🛠 বিজনেস অ্যাডমিন\n🛵 ডেলিভারি বয়"),
        "अपना Username और Password डालें — आपका role अपने-आप पहचाना जाएगा।" to arrayOf("Enter your username and password — your role is detected automatically.", "अपना Username और Password डालें — आपका role अपने-आप पहचाना जाएगा।", "আপনার ইউজারনেম ও পাসওয়ার্ড দিন — আপনার ভূমিকা নিজে থেকেই চেনা যাবে।"),
        "भूल गए? (Master)" to arrayOf("Forgot? (Master)", "भूल गए? (Master)", "ভুলে গেছেন? (Master)"),
        "यह Staff account बंद/Block है।" to arrayOf("This staff account is disabled/blocked.", "यह Staff account बंद/Block है।", "এই স্টাফ অ্যাকাউন্ট বন্ধ/ব্লক করা আছে।"),
        "इस account को Staff role नहीं मिला।" to arrayOf("This account has no staff role.", "इस account को Staff role नहीं मिला।", "এই অ্যাকাউন্টে স্টাফ ভূমিকা নেই।"),
        "Master Owner" to arrayOf("Master Owner", "मास्टर ओनर", "মাস্টার ওনার"),
        "Business Admin" to arrayOf("Business Admin", "बिज़नेस एडमिन", "বিজনেস অ্যাডমিন"),
        "Delivery Boy" to arrayOf("Delivery Boy", "डिलीवरी बॉय", "ডেলিভারি বয়"),
        // ---- Splash
        "Touch to rotate • Tap to continue" to arrayOf("Touch to rotate • Tap to continue", "छूकर घुमाओ • आगे बढ़ने के लिए टैप करो", "ছুঁয়ে ঘোরান • এগোতে ট্যাপ করুন"),
        // ---- Customer home
        "🎁 COMBO" to arrayOf("🎁 COMBO", "🎁 कॉम्बो", "🎁 কম্বো"),
        "🥦 VEG" to arrayOf("🥦 VEG", "🥦 शाकाहारी", "🥦 নিরামিষ"),
        "🔴 NON-VEG" to arrayOf("🔴 NON-VEG", "🔴 मांसाहारी", "🔴 আমিষ"),
        "☕ COFFEE" to arrayOf("☕ COFFEE", "☕ कॉफ़ी", "☕ কফি"),
        "🍦 ICE CREAM" to arrayOf("🍦 ICE CREAM", "🍦 आइसक्रीम", "🍦 আইসক্রিম"),
        "Subtotal" to arrayOf("Subtotal", "कुल (छूट से पहले)", "মোট (ছাড়ের আগে)"),
        "You save" to arrayOf("You save", "आपकी बचत", "আপনার সাশ্রয়"),
        "Delivery charge" to arrayOf("Delivery charge", "डिलीवरी चार्ज", "ডেলিভারি চার্জ"),
        "🛵 Delivery charge: " to arrayOf("🛵 Delivery charge: ", "🛵 डिलीवरी चार्ज: ", "🛵 ডেলিভারি চার্জ: "),
        "FREE" to arrayOf("FREE", "फ्री", "ফ্রি"),
        "DISCOUNT / RATING" to arrayOf("DISCOUNT / RATING", "डिस्काउंट / रेटिंग", "ডিসকাউন্ট / রেটিং"),
        "🥤 COLD DRINK" to arrayOf("🥤 COLD DRINK", "🥤 कोल्ड ड्रिंक", "🥤 কোল্ড ড্রিংক"),
        "ICE COLD DRINK" to arrayOf("ICE COLD DRINK", "ठंडा कोल्ड ड्रिंक", "ঠান্ডা কোল্ড ড্রিংক"),
        "FRESH COFFEE" to arrayOf("FRESH COFFEE", "ताज़ा कॉफ़ी", "তাজা কফি"),
        "COOL ICE CREAM" to arrayOf("COOL ICE CREAM", "ठंडी आइसक्रीम", "ঠান্ডা আইসক্রিম"),
        "Coming soon — new items will appear here." to arrayOf("Coming soon — new items will appear here.", "जल्द आ रहा है — नए आइटम यहाँ दिखेंगे।", "শীঘ্রই আসছে — নতুন আইটেম এখানে দেখা যাবে।"),
        "SPECIAL COMBO" to arrayOf("SPECIAL COMBO", "स्पेशल कॉम्बो", "স্পেশাল কম্বো"),
        "FRESH VEG" to arrayOf("FRESH VEG", "ताज़ा शाकाहारी", "তাজা নিরামিষ"),
        "NON-VEG" to arrayOf("NON-VEG", "मांसाहारी", "আমিষ"),
        "OUT OF STOCK" to arrayOf("OUT OF STOCK", "स्टॉक खत्म", "স্টক শেষ"),
        "ORDER NOW" to arrayOf("ORDER NOW", "अभी ऑर्डर करें", "এখনই অর্ডার করুন"),
        "Freshly prepared at our cafe." to arrayOf("Freshly prepared at our cafe.", "हमारे कैफ़े में ताज़ा बना।", "আমাদের ক্যাফেতে তাজা তৈরি।"),
        // ---- Bottom bar
        "Home" to arrayOf("Home", "होम", "হোম"),
        "Track" to arrayOf("Track", "ट्रैक", "ট্র্যাক"),
        "Setting" to arrayOf("Setting", "सेटिंग", "সেটিং"),
        "My Order" to arrayOf("My Order", "मेरा ऑर्डर", "আমার অর্ডার"),
        // ---- Settings
        "Settings" to arrayOf("Settings", "सेटिंग्स", "সেটিংস"),
        "Customer app settings and admin tools." to arrayOf("Customer app settings and admin tools.", "ग्राहक ऐप सेटिंग और एडमिन टूल्स।", "গ্রাহক অ্যাপ সেটিংস ও অ্যাডমিন টুল।"),
        "ADMIN PANEL" to arrayOf("ADMIN PANEL", "एडमिन पैनल", "অ্যাডমিন প্যানেল"),
        "BACK TO HOME" to arrayOf("BACK TO HOME", "होम पर वापस", "হোমে ফিরুন"),
        "Choose language" to arrayOf("Choose language", "भाषा चुनें", "ভাষা বেছে নিন"),
        // ---- My order / checkout
        "Your cart is empty. Go to Home and tap ORDER NOW." to arrayOf("Your cart is empty. Go to Home and tap ORDER NOW.", "आपका कार्ट खाली है। होम पर जाएँ और \"अभी ऑर्डर करें\" दबाएँ।", "আপনার কার্ট খালি। হোমে গিয়ে \"এখনই অর্ডার করুন\" চাপুন।"),
        "PROCEED TO CHECKOUT" to arrayOf("PROCEED TO CHECKOUT", "चेकआउट करें", "চেকআউট করুন"),
        "REMOVE ALL ITEMS" to arrayOf("REMOVE ALL ITEMS", "सभी आइटम हटाएँ", "সব আইটেম মুছুন"),
        "TRACK LAST ORDER" to arrayOf("TRACK LAST ORDER", "पिछला ऑर्डर ट्रैक करें", "শেষ অর্ডার ট্র্যাক করুন"),
        "REFRESH MY ORDERS" to arrayOf("REFRESH MY ORDERS", "मेरे ऑर्डर रिफ्रेश करें", "আমার অর্ডার রিফ্রেশ করুন"),
        "Customer name" to arrayOf("Customer name", "ग्राहक का नाम", "গ্রাহকের নাম"),
        "Mobile number" to arrayOf("Mobile number", "मोबाइल नंबर", "মোবাইল নম্বর"),
        "Full delivery address" to arrayOf("Full delivery address", "पूरा डिलीवरी पता", "সম্পূর্ণ ডেলিভারি ঠিকানা"),
        "Delivery Details" to arrayOf("Delivery Details", "डिलीवरी विवरण", "ডেলিভারির বিবরণ"),
        "Order place करते समय location permission देकर current delivery location capture होगी।" to arrayOf("Allow location permission when placing the order so your current delivery location can be captured.", "ऑर्डर करते समय location permission दें, ताकि आपकी मौजूदा डिलीवरी लोकेशन ली जा सके।", "অর্ডার দেওয়ার সময় লোকেশন অনুমতি দিন, যাতে আপনার বর্তমান ডেলিভারি লোকেশন নেওয়া যায়।"),
        "PLACE ORDER" to arrayOf("PLACE ORDER", "ऑर्डर करें", "অর্ডার দিন"),
        "CANCEL" to arrayOf("CANCEL", "रद्द करें", "বাতিল"),
        "Cancel" to arrayOf("Cancel", "रद्द करें", "বাতিল"),
        "OK" to arrayOf("OK", "ठीक है", "ঠিক আছে"),
        "BACK" to arrayOf("BACK", "वापस", "ফিরে যান"),
        "Order placed successfully" to arrayOf("Order placed successfully", "ऑर्डर सफल रहा", "অর্ডার সফল হয়েছে"),
        "Order failed" to arrayOf("Order failed", "ऑर्डर विफल", "অর্ডার ব্যর্থ"),
        "नाम, सही फोन, पता और items जरूरी हैं" to arrayOf("Name, valid phone, address and items are required", "नाम, सही फोन, पता और items जरूरी हैं", "নাম, সঠিক ফোন, ঠিকানা ও আইটেম দিতে হবে"),
        "Permission देने के बाद Checkout दोबारा खोलें" to arrayOf("After granting permission, open Checkout again", "Permission देने के बाद Checkout दोबारा खोलें", "অনুমতি দেওয়ার পর আবার চেকআউট খুলুন"),
        "Order place करने के लिए Location permission जरूरी है" to arrayOf("Location permission is required to place an order", "ऑर्डर करने के लिए Location permission जरूरी है", "অর্ডার দিতে লোকেশন অনুমতি দরকার"),
        // ---- Tracking
        "Live Order Tracking" to arrayOf("Live Order Tracking", "लाइव ऑर्डर ट्रैकिंग", "লাইভ অর্ডার ট্র্যাকিং"),
        "ऑर्डर देने के बाद यहाँ से डिलीवरी बॉय की लाइव लोकेशन देखें। ऑर्डर अभी नहीं दिया है तो पहले Home से खाना चुनकर ऑर्डर करें।" to arrayOf("After placing an order, see the delivery boy's live location here. If you haven't ordered yet, choose food from Home first.", "ऑर्डर देने के बाद यहाँ से डिलीवरी बॉय की लाइव लोकेशन देखें। ऑर्डर अभी नहीं दिया है तो पहले Home से खाना चुनकर ऑर्डर करें।", "অর্ডার দেওয়ার পর এখানে ডেলিভারি বয়ের লাইভ লোকেশন দেখুন। এখনো অর্ডার না দিলে আগে হোম থেকে খাবার বেছে অর্ডার করুন।"),
        "GO TO MY ORDER" to arrayOf("GO TO MY ORDER", "मेरे ऑर्डर पर जाएँ", "আমার অর্ডারে যান"),
        // ---- Staff login
        "Staff Login" to arrayOf("Staff Login", "स्टाफ लॉगिन", "স্টাফ লগইন"),
        "LOGIN" to arrayOf("LOGIN", "लॉगिन", "লগইন"),
        "LOG OUT" to arrayOf("LOG OUT", "लॉग आउट", "লগ আউট"),
        "Username / Login ID" to arrayOf("Username / Login ID", "यूज़रनेम / लॉगिन आईडी", "ইউজারনেম / লগইন আইডি"),
        "Password" to arrayOf("Password", "पासवर्ड", "পাসওয়ার্ড"),
        "Login हो रहा है…" to arrayOf("Logging in…", "लॉगिन हो रहा है…", "লগইন হচ্ছে…"),
        "Username और Password डालें" to arrayOf("Enter username and password", "Username और Password डालें", "ইউজারনেম ও পাসওয়ার্ড দিন"),
        // ---- Dashboards
        "MASTER DASHBOARD" to arrayOf("MASTER DASHBOARD", "मास्टर डैशबोर्ड", "মাস্টার ড্যাশবোর্ড"),
        "ADMIN DASHBOARD" to arrayOf("ADMIN DASHBOARD", "एडमिन डैशबोर्ड", "অ্যাডমিন ড্যাশবোর্ড"),
        "DELIVERY DASHBOARD" to arrayOf("DELIVERY DASHBOARD", "डिलीवरी डैशबोर्ड", "ডেলিভারি ড্যাশবোর্ড"),
        "पूर्ण नियंत्रण" to arrayOf("Full control", "पूर्ण नियंत्रण", "পূর্ণ নিয়ন্ত্রণ"),
        "Cafe और Orders प्रबंधन" to arrayOf("Cafe & Orders management", "कैफ़े और ऑर्डर प्रबंधन", "ক্যাফে ও অর্ডার ব্যবস্থাপনা"),
        "आपके Assigned Orders" to arrayOf("Your assigned orders", "आपके Assigned Orders", "আপনার অ্যাসাইন করা অর্ডার"),
        "👥 STAFF MANAGEMENT" to arrayOf("👥 STAFF MANAGEMENT", "👥 स्टाफ प्रबंधन", "👥 স্টাফ ব্যবস্থাপনা"),
        "📦 ORDER MANAGEMENT" to arrayOf("📦 ORDER MANAGEMENT", "📦 ऑर्डर प्रबंधन", "📦 অর্ডার ব্যবস্থাপনা"),
        "📍 LIVE DELIVERY GPS" to arrayOf("📍 LIVE DELIVERY GPS", "📍 लाइव डिलीवरी GPS", "📍 লাইভ ডেলিভারি GPS"),
        "📍 DELIVERY GPS" to arrayOf("📍 DELIVERY GPS", "📍 डिलीवरी GPS", "📍 ডেলিভারি GPS"),
        "🍔 MENU & STOCK" to arrayOf("🍔 MENU & STOCK", "🍔 मेनू और स्टॉक", "🍔 মেনু ও স্টক"),
        "⚙️ CAFE SETTINGS — AUTO SYNC" to arrayOf("⚙️ CAFE SETTINGS — AUTO SYNC", "⚙️ कैफ़े सेटिंग — ऑटो सिंक", "⚙️ ক্যাফে সেটিংস — অটো সিংক"),
        "🔐 CHANGE PASSWORD (Delivery Boy / मेरा)" to arrayOf("🔐 CHANGE PASSWORD (Delivery Boy / Mine)", "🔐 पासवर्ड बदलें (डिलीवरी बॉय / मेरा)", "🔐 পাসওয়ার্ড বদলান (ডেলিভারি বয় / আমার)"),
        "🔐 CHANGE PASSWORD (Master / Admin / Delivery)" to arrayOf("🔐 CHANGE PASSWORD (Master / Admin / Delivery)", "🔐 पासवर्ड बदलें (मास्टर / एडमिन / डिलीवरी)", "🔐 পাসওয়ার্ড বদলান (মাস্টার / অ্যাডমিন / ডেলিভারি)"),
        "GPS sharing केवल Out for Delivery वाले assigned order के लिए शुरू करें।" to arrayOf("Start GPS sharing only for an assigned order that is Out for Delivery.", "GPS sharing केवल Out for Delivery वाले assigned order के लिए शुरू करें।", "শুধু Out for Delivery অর্ডারের জন্য GPS শেয়ারিং শুরু করুন।"),
        "🗺 GOOGLE MAP — मेरी लोकेशन" to arrayOf("🗺 GOOGLE MAP — MY LOCATION", "🗺 गूगल मैप — मेरी लोकेशन", "🗺 গুগল ম্যাপ — আমার লোকেশন"),
        "■ STOP GPS" to arrayOf("■ STOP GPS", "■ GPS बंद करें", "■ GPS বন্ধ করুন"),
        "GPS sharing बंद किया" to arrayOf("GPS sharing stopped", "GPS sharing बंद किया", "GPS শেয়ারিং বন্ধ হয়েছে"),
        "↻ REFRESH ORDERS" to arrayOf("↻ REFRESH ORDERS", "↻ ऑर्डर रिफ्रेश करें", "↻ অর্ডার রিফ্রেশ করুন"),
        "↻ REFRESH GPS" to arrayOf("↻ REFRESH GPS", "↻ GPS रिफ्रेश करें", "↻ GPS রিফ্রেশ করুন"),
        "▶ SHARE GPS FOR THIS ORDER" to arrayOf("▶ SHARE GPS FOR THIS ORDER", "▶ इस ऑर्डर के लिए GPS शेयर करें", "▶ এই অর্ডারের জন্য GPS শেয়ার করুন"),
        "📞 CUSTOMER को CALL करें" to arrayOf("📞 CALL CUSTOMER", "📞 ग्राहक को कॉल करें", "📞 গ্রাহককে কল করুন"),
        "🗺 CUSTOMER को MAP पर देखें" to arrayOf("🗺 SHOW CUSTOMER ON MAP", "🗺 ग्राहक को मैप पर देखें", "🗺 ম্যাপে গ্রাহককে দেখুন"),
        "🧭 CUSTOMER तक NAVIGATE" to arrayOf("🧭 NAVIGATE TO CUSTOMER", "🧭 ग्राहक तक नेविगेट करें", "🧭 গ্রাহক পর্যন্ত নেভিগেট করুন"),
        "🧭 CAFE तक NAVIGATE" to arrayOf("🧭 NAVIGATE TO CAFE", "🧭 कैफ़े तक नेविगेट करें", "🧭 ক্যাফে পর্যন্ত নেভিগেট করুন"),
        "📸 DELIVERED — PHOTO खींचकर पूरी करें" to arrayOf("📸 DELIVERED — TAKE PHOTO TO COMPLETE", "📸 डिलीवर हुआ — फोटो खींचकर पूरा करें", "📸 ডেলিভার্ড — ছবি তুলে সম্পন্ন করুন"),
        "❌ CANCEL ORDER" to arrayOf("❌ CANCEL ORDER", "❌ ऑर्डर रद्द करें", "❌ অর্ডার বাতিল করুন"),
        "ASSIGN DELIVERY BOY" to arrayOf("ASSIGN DELIVERY BOY", "डिलीवरी बॉय असाइन करें", "ডেলিভারি বয় নির্ধারণ করুন"),
        "अभी कोई Order उपलब्ध नहीं है।" to arrayOf("No orders available right now.", "अभी कोई Order उपलब्ध नहीं है।", "এখন কোনো অর্ডার নেই।"),
        // ---- Menu & stock
        "MENU & STOCK" to arrayOf("MENU & STOCK", "मेनू और स्टॉक", "মেনু ও স্টক"),
        "इस डिवाइस का Menu / Stock" to arrayOf("This device's Menu / Stock", "इस डिवाइस का Menu / Stock", "এই ডিভাইসের মেনু / স্টক"),
        "ADD MENU ITEM" to arrayOf("ADD MENU ITEM", "मेनू आइटम जोड़ें", "মেনু আইটেম যোগ করুন"),
        "BACK TO DASHBOARD" to arrayOf("BACK TO DASHBOARD", "डैशबोर्ड पर वापस", "ড্যাশবোর্ডে ফিরুন"),
        "PHOTO" to arrayOf("PHOTO", "फोटो", "ছবি"),
        "OUT" to arrayOf("OUT", "खत्म", "শেষ"),
        "IN" to arrayOf("IN", "उपलब्ध", "আছে"),
        "DELETE" to arrayOf("DELETE", "हटाएँ", "মুছুন"),
        "Delete" to arrayOf("Delete", "हटाएँ", "মুছুন"),
        "Delete product?" to arrayOf("Delete product?", "प्रोडक्ट हटाएँ?", "প্রোডাক্ট মুছবেন?"),
        "Save Photo" to arrayOf("Save Photo", "फोटो सेव करें", "ছবি সেভ করুন"),
        "SAVE" to arrayOf("SAVE", "सेव करें", "সেভ করুন"),
        "Add" to arrayOf("Add", "जोड़ें", "যোগ করুন"),
        "Add Menu Item" to arrayOf("Add Menu Item", "मेनू आइटम जोड़ें", "মেনু আইটেম যোগ করুন"),
        "Food name" to arrayOf("Food name", "खाने का नाम", "খাবারের নাম"),
        "Price (₹)" to arrayOf("Price (₹)", "मूल्य (₹)", "দাম (₹)"),
        "Short description" to arrayOf("Short description", "संक्षिप्त विवरण", "সংক্ষিপ্ত বিবরণ"),
        // ---- Food names & descriptions
        "Chicken cheese burger free Pepsi 250 ml Pepsi" to arrayOf("Chicken cheese burger free Pepsi 250 ml Pepsi", "चिकन चीज़ बर्गर के साथ फ्री पेप्सी 250 ml", "চিকেন চিজ বার্গারের সাথে ফ্রি পেপসি ২৫০ ml"),
        "Veg cheese butter burger with French fry and 250 ml Pepsi" to arrayOf("Veg cheese butter burger with French fry and 250 ml Pepsi", "वेज चीज़ बटर बर्गर, फ्रेंच फ्राई और 250 ml पेप्सी", "ভেজ চিজ বাটার বার্গার, ফ্রেঞ্চ ফ্রাই ও ২৫০ ml পেপসি"),
        "Large coffee & French Fries Combo" to arrayOf("Large coffee & French Fries Combo", "लार्ज कॉफ़ी और फ्रेंच फ्राई कॉम्बो", "লার্জ কফি ও ফ্রেঞ্চ ফ্রাই কম্বো"),
        "Special veg pizza combo" to arrayOf("Special veg pizza combo", "स्पेशल वेज पिज़्ज़ा कॉम्बो", "স্পেশাল ভেজ পিৎজা কম্বো"),
        "Chicken Pizza" to arrayOf("Chicken Pizza", "चिकन पिज़्ज़ा", "চিকেন পিৎজা"),
        "Chicken Burger" to arrayOf("Chicken Burger", "चिकन बर्गर", "চিকেন বার্গার"),
        "Butter egg Maggi" to arrayOf("Butter egg Maggi", "बटर एग मैगी", "বাটার এগ ম্যাগি"),
        "Chicken with Cheese butter" to arrayOf("Chicken with Cheese butter", "चिकन विद चीज़ बटर", "চিকেন উইথ চিজ বাটার"),
        "Veg with Cheese pizza" to arrayOf("Veg with Cheese pizza", "वेज विद चीज़ पिज़्ज़ा", "ভেজ উইথ চিজ পিৎজা"),
        "Paneer Pizza" to arrayOf("Paneer Pizza", "पनीर पिज़्ज़ा", "পনির পিৎজা"),
        "Burger without cheese" to arrayOf("Burger without cheese", "बिना चीज़ वाला बर्गर", "চিজ ছাড়া বার্গার"),
        "Veg Burger" to arrayOf("Veg Burger", "वेज बर्गर", "ভেজ বার্গার"),
        "Delicious chicken burger free Pepsi" to arrayOf("Delicious chicken burger free Pepsi", "स्वादिष्ट चिकन बर्गर के साथ फ्री पेप्सी", "সুস্বাদু চিকেন বার্গারের সাথে ফ্রি পেপসি"),
        "Amazing combo" to arrayOf("Amazing combo", "शानदार कॉम्बो", "দারুণ কম্বো"),
        "Hot coffee with crispy French fries" to arrayOf("Hot coffee with crispy French fries", "गरम कॉफ़ी के साथ कुरकुरे फ्रेंच फ्राई", "গরম কফির সাথে মুচমুচে ফ্রেঞ্চ ফ্রাই"),
        "Veg pizza, burger and coffee combo" to arrayOf("Veg pizza, burger and coffee combo", "वेज पिज़्ज़ा, बर्गर और कॉफ़ी कॉम्बो", "ভেজ পিৎজা, বার্গার ও কফি কম্বো"),
        "Delicious chicken pizza." to arrayOf("Delicious chicken pizza.", "स्वादिष्ट चिकन पिज़्ज़ा।", "সুস্বাদু চিকেন পিৎজা।"),
        "Delicious chicken burger." to arrayOf("Delicious chicken burger.", "स्वादिष्ट चिकन बर्गर।", "সুস্বাদু চিকেন বার্গার।"),
        "Hot Maggi with butter and egg." to arrayOf("Hot Maggi with butter and egg.", "बटर और अंडे वाली गरम मैगी।", "বাটার ও ডিমের গরম ম্যাগি।"),
        "Juicy chicken burger with cheese." to arrayOf("Juicy chicken burger with cheese.", "चीज़ के साथ रसीला चिकन बर्गर।", "চিজসহ রসালো চিকেন বার্গার।"),
        "Delicious veg with cheese." to arrayOf("Delicious veg with cheese.", "चीज़ के साथ स्वादिष्ट वेज।", "চিজসহ সুস্বাদু ভেজ।"),
        "Delicious paneer pizza." to arrayOf("Delicious paneer pizza.", "स्वादिष्ट पनीर पिज़्ज़ा।", "সুস্বাদু পনির পিৎজা।"),
        "Delicious veg burger" to arrayOf("Delicious veg burger", "स्वादिष्ट वेज बर्गर", "সুস্বাদু ভেজ বার্গার"),
        "Fresh vegetable burger." to arrayOf("Fresh vegetable burger.", "ताज़ी सब्ज़ियों वाला बर्गर।", "তাজা সবজির বার্গার।")
    )
}

/** UI टेक्स्ट को चुनी हुई भाषा में बदलता है (null-safe). */
fun tr(s: CharSequence?): String = Lang.tr(s?.toString() ?: "")
