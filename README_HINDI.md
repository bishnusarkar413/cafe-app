# 24 MEMORY RECORD CAFE — Android + Supabase

यह प्रोजेक्ट Mummy's Red Cafe customer menu को बनाए रखता है और Supabase staff login, Master/Admin/Delivery dashboards, staff account management, order operations और foreground delivery GPS integration जोड़ता है.

## Android source
- `app/src/main/java/com/mummysredcafe/delivery/MainActivity.kt`
- `app/src/main/java/com/mummysredcafe/delivery/SupabaseApi.kt`
- `app/src/main/java/com/mummysredcafe/delivery/StaffLocationService.kt`

## Supabase backend
- `supabase/migrations/202611160001_core_roles_orders_tracking.sql`
- `supabase/functions/master-manage-staff/index.ts`
- Setup steps: `SUPABASE_LIVE_SETUP_HINDI.md`

## ध्यान दें
यह source integration pack है, आपके Supabase project पर स्वतः deployed production release नहीं. SQL migration और Edge Function deploy करना, वास्तविक Android devices पर permissions/network/session test करना और APK build करना बाकी है. Customer-side order checkout अभी demo/local है; ग्राहक के ORDER NOW से backend order बनाना अगला चरण है.

## Customer Live Map UI update
- Track, Address picker और Delivery map अब मुफ़्त MapLibre + OpenFreeMap मैप से चलते हैं (बिना key): Normal/Satellite, 3D, नया rider/customer मार्कर और सड़क का नीला रूट. देखें `FREE_MAP_HINDI.md`.
- Customer का saved GPS point उपलब्ध होने पर customer marker दिखता है.
- Delivery partner का GPS point Supabase tracking response में आने पर marker और दोनों points के बीच cyan connector दिखता है; स्क्रीन 10 सेकंड पर tracking refresh करती है.
- यह connector सीधी रेखा है, सड़क का turn-by-turn route या ETA नहीं. उसके लिए routing provider/API integration अलग से चाहिए.
- Map tiles और Leaflet CDN के लिए internet जरूरी है.


## Master in-app Cafe Settings (new source patch)
- Master Dashboard में Cafe Settings स्क्रीन जोड़ी गई है: accepting orders, delivery fee, contact phone और customer announcement.
- Save & Sync सीधे `manage-cafe-settings` Edge Function के माध्यम से Supabase में सुरक्षित रूप से लिखता है.
- यह सामान्य Cafe operational settings हैं; Supabase project-level settings या arbitrary SQL editor नहीं.
- एक बार backend bootstrap आवश्यक है: migration `202611240001_cafe_settings.sql` और function `manage-cafe-settings` deploy करें. Service-role key केवल Edge Function secrets में रहे.

## Gemini + Groq AI, Voice और GPS
विवरण और सीमाएँ `GEMINI_GROQ_VOICE_GPS_FEATURES_HINDI.md` में देखें। ऐप Settings में Gemini/Groq API keys अलग-अलग सेव करके AI Assistant में provider चुन सकते हैं। Customer tracking screen खुली रहने पर Hindi voice status updates और live GPS polling उपलब्ध है।
