# 24 MEMORY RECORD CAFE — Revised Implementation Status

## Android source changes
- Customer cart now proceeds to checkout and submits a real order through `customer-orders` Edge Function.
- Checkout requires name, phone, delivery address and a recent device location (location permission required).
- Tracking token is saved in app-private preferences and can retrieve order status/latest delivery point.
- Delivery Boy GPS is associated with a specific order ID; service sends only when started for an order.
- GPS sharing can be started when an assigned order moves to `out_for_delivery`; it stops when marked delivered.
- Existing Master/Admin/Delivery role login, staff management, orders dashboard and menu UI are retained.

## Backend files added
- `supabase/migrations/202611210001_customer_orders_tracking.sql`
- `supabase/functions/customer-orders/index.ts`
- `supabase/config.toml`

## Not performed
- No migration was run against the user's live Supabase project.
- No Edge Function was deployed and no server secrets were set.
- No APK was compiled or installed. Android SDK/Gradle are not available in this workspace.
- No real device GPS or account test has been performed.

## Security notes
- Never place service-role key in Android.
- Customer order creation and tracking run through Edge Function; raw tracking token is never stored in DB, only SHA-256 hash.
- Delivery GPS insert RLS is restricted to the authenticated delivery account assigned to an order whose status is `out_for_delivery`.
- Edge Function uses service-role key only from Supabase Function Secrets.

## Known remaining production work
- Create a server-side menu/pricing catalog before enabling payments; current prices originate from local app menu data.
- Add rate limiting / CAPTCHA or another anti-abuse mechanism to the public customer order function.
- Verify schema, migration, function deployment, real authentication, and Android permissions on the production project/device.


## Dual-project food photo integration (source patch)
- Account 2 remains the core Supabase REST/Auth/Edge Function target.
- Account 1 is configured as a separate read-only food photo Storage source.
- Food model now stores `imagePath`; customer cards load HTTPS images asynchronously and fall back to emoji if the image cannot load.
- Admin can attach a photo path/URL to existing items with PHOTO and enter a path/URL when adding new items.
- Must still set the exact existing Storage bucket name and exact image paths; these were not present in the uploaded ZIP and cannot be safely inferred.
- APK compile and live Supabase/Storage access are not verified in this workspace.

## Google Maps page added (2026-11-24)
- Delivery Dashboard now has an in-app Google Maps page for the delivery boy's last known device GPS location.
- Assigned orders with customer coordinates have a Google Maps button to show the delivery destination.
- The map page also offers opening the same coordinate in the Google Maps app.
- Location permission and device GPS must be enabled; current-position display uses the device's last known GPS/network location.
- This source patch does not add a Google Maps SDK/API key; it displays Google's embedded map webpage in a WebView.
- APK build and live-device GPS/map behavior remain unverified because Gradle/Android SDK are not installed in this workspace.

## नया अपडेट: ऐप से Username द्वारा Staff Account बनाना
- Master Dashboard → Staff Management → CREATE ADMIN / DELIVERY BOY में अब पूरा नाम, Username, Password और Role भरें।
- CREATE & SAVE दबाने पर ऐप `master-manage-staff` Edge Function के जरिए Supabase Auth और `staff_profiles` में अकाउंट बनाता है।
- Login स्क्रीन में Username या Email स्वीकार होता है। Username के लिए ऐप आंतरिक रूप से `@staff.mummysredcafe.app` Auth alias बनाता है; उपयोगकर्ता को ईमेल लिखने की जरूरत नहीं।
- Password की न्यूनतम लंबाई 8 अक्षर है।
- यह सुविधा चलाने से पहले नई `master-manage-staff` Edge Function को Supabase में deploy करना और `SUPABASE_SERVICE_ROLE_KEY` सहित Edge Function secrets सेट करना जरूरी है। Android APK में service-role key कभी न डालें।

Deploy command (Supabase CLI project link करने के बाद):
`supabase functions deploy master-manage-staff`

## अस्थायी बिना पासवर्ड Demo Mode (2026-11-24)
- Staff Login में अब Master Owner / Business Admin / Delivery Boy चुनकर बिना Username/Password के स्थानीय Demo Dashboard खोला जा सकता है।
- यह Demo Login Supabase Auth में लॉगिन नहीं करता और कोई नया Supabase Staff Account नहीं बनाता।
- Demo Mode में Live Orders, Live GPS, Staff Management, Account Create/Reset/Block तथा server-side order updates बंद हैं; स्क्रीन पर इसकी सूचना दिखाई जाती है।
- Supabase Auth में पहले से मौजूद यूज़र्स/पासवर्ड इस Android source patch से delete या change नहीं होते।
- ऐप को production में देने से पहले सुरक्षित Staff Login दोबारा चालू करना अनिवार्य है।
- यह source patch है; इस workspace में Android SDK/Gradle उपलब्ध नहीं होने के कारण APK compile/test नहीं किया गया।


## Customer Live Tracking UI update (2026-11-24)
- Bottom navigation में Help की जगह Track / Live Order Tracking tab किया गया है.
- Customer के saved tracking token से order status और latest delivery GPS map screen पर दिखती है.
- Tracking screen हर 10 सेकंड में backend से नई GPS location मांगती है; available होने पर Google Maps embed में delivery point और customer destination के बीच route दिखता है.
- Customer destination coordinates tracking response में शामिल किए गए हैं.
- वास्तविक live tracking तभी चलेगी जब production Supabase migration/function deploy हो, delivery account authenticated हो, assigned order `out_for_delivery` हो और Delivery Boy GPS foreground service चालू हो. Demo Mode में live backend/GPS उपलब्ध नहीं है.
- यह source change है; APK/device test अभी नहीं किया गया.
