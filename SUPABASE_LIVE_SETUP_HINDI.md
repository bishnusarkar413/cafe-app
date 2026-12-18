# 24 MEMORY RECORD CAFE — Supabase Live Setup (Revised)

## इस ZIP में क्या बदला है
- Customer cart से वास्तविक order create करने का flow जोड़ा गया है.
- Checkout पर customer से name, phone, address और current location permission/capture आवश्यक है.
- `customer-orders` Edge Function order बनाता है और 256-bit random tracking token देता है. Database में केवल token का SHA-256 hash रखा जाता है.
- Customer tracking token से status देख सकता है; GPS coordinates केवल `out_for_delivery` status में लौटते हैं.
- Delivery Boy GPS row में उसी assigned order का `order_id` भेजता है. RLS insert policy केवल उसी delivery boy के assigned `out_for_delivery` order के लिए location स्वीकार करती है.
- Android में केवल Supabase URL और Publishable Key रहती है. Service-role key केवल Edge Function secret है.

## 1. Production backup और schema review
Supabase Dashboard → SQL Editor में पहले `supabase/SCHEMA_CHECK_BEFORE_MIGRATION.sql` चलाएँ और backup लें. आपके दिए screenshot के अनुसार मौजूदा tables में orders, staff_profiles और delivery_locations की जरूरी core columns मौजूद हैं.

## 2. नई migration
`supabase/migrations/202611210001_customer_orders_tracking.sql` को SQL Editor में चलाएँ. यह additive columns/indexes जोड़ती है और GPS insert policy को assigned active order तक सीमित करती है. यह orders या staff data delete नहीं करती.

## 3. Edge Function deploy
Project root से:

```bash
supabase functions deploy customer-orders --no-verify-jwt
supabase functions deploy master-manage-staff
```

Edge Function secrets में server-side values configure करें:
- `SUPABASE_URL`
- `SUPABASE_ANON_KEY` (master-manage-staff caller verification के लिए)
- `SUPABASE_SERVICE_ROLE_KEY` (दोनों functions के server-side privileged DB/Auth काम के लिए)

`SUPABASE_SERVICE_ROLE_KEY` कभी Android, `local.properties`, ZIP, Git या chat में न डालें. इसे केवल Supabase Function Secrets में रखें.

## 4. Android config
`local.properties` में:
- `SUPABASE_URL=...`
- `SUPABASE_PUBLISHABLE_KEY=...`

Publishable key client-side है. इस ZIP में पहले से मौजूद project URL/key को जरूरत हो तो अपने सही project के अनुसार बदलें.

## 5. Build
Android Studio में project खोलें और Gradle Sync करें. फिर Build → Build APK(s), या SDK/Gradle वाले कंप्यूटर पर `./gradlew assembleDebug` चलाएँ. APK path `app/build/outputs/apk/debug/app-debug.apk` होगा.

## 6. Test checklist
1. Master login और staff profile verification.
2. Master द्वारा test Admin/Delivery Boy बनाना.
3. Customer cart → checkout → location permission → order creation.
4. Customer tracking token से status देखना.
5. Admin/Master order assignment.
6. Delivery Boy order को `out_for_delivery` करे; उसी order के लिए GPS sharing शुरू हो.
7. Customer tracking में delivery location दिखे; delivered होने पर GPS सेवा बंद हो.
8. Blocked staff, unassigned order और non-out-for-delivery GPS insert अस्वीकार हों.

## सीमाएँ / जरूरी वास्तविक परीक्षण
- इस workspace में Android SDK/Gradle wrapper उपलब्ध नहीं था; APK compile/device test यहाँ नहीं किया गया.
- Customer menu और prices अभी app के local menu से आते हैं; authoritative server-side menu/catalog table और payment integration इस patch में शामिल नहीं हैं. Production payment से पहले server-side pricing जोड़ें.
- GPS Android permission, device location settings, battery optimization और network availability पर निर्भर है.
- Tracking token ग्राहक के पास सुरक्षित रहना चाहिए. App इसे इस device की private preferences में रखता है.
- यह HTTPS backend relay tracking है, literal device-to-device P2P नहीं. Location केवल delivery के दौरान customer tracking endpoint पर दिखाई जाती है.


## 7. दो Supabase projects एक ही Android app में
- Account 2 (`mjiwghudjkblwfozcifj`) is the current core backend for staff/orders/delivery. Its existing URL/key remain `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY`.
- Account 1 (`fbxeohodfpftjbxmsnkc`) is configured as the food-photo source via `SUPABASE_IMAGE_URL` and `SUPABASE_IMAGE_PUBLISHABLE_KEY`.
- Set `SUPABASE_IMAGE_BUCKET` in `local.properties` to the exact Storage bucket name in account 1. The current default `food-images` is only a placeholder and must match the real bucket.
- In Admin → Menu & Stock, press `PHOTO` beside a product and enter the file path inside that bucket (for example `menu/pizza.jpg`) or the complete public HTTPS image URL. New products also accept a photo URL/path.
- The bucket must allow public reads for the public URL approach used by this client. If the bucket is private, do not make it public just to fix images; implement signed URLs through a trusted server instead. Never put a service-role key in the app.
- This patch does not automatically discover existing Storage objects or guess which photo belongs to which product. You must set the real bucket name and assign each existing product's exact file path once.


## Customer Live Map update
नई `customer-orders` Edge Function deploy करें ताकि tracking response में customer destination coordinates भी आएँ. ग्राहक के Track tab में हर 10 सेकंड में नवीनतम delivery GPS fetch होगा. यह polling आधारित live refresh है, guaranteed real-time streaming नहीं; GPS update rate network, Android background limits और device settings पर निर्भर है.
