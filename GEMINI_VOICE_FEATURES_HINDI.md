# Google Gemini AI और Customer Voice Updates

## इस patch में
- Settings में Google Gemini AI entry.
- Gemini API key को Android Keystore AES-GCM encryption से फोन पर सेव करना.
- Gemini 2.5 Flash से Hindi Cafe Assistant prompt/response.
- Customer order place होने पर Hindi voice announcement.
- Tracking screen खुली रहने पर Supabase order status बदलने पर एक बार Hindi voice announcement:
  - placed / accepted / preparing
  - ready_for_pickup / picked_up
  - out_for_delivery
  - delivered
- Voice announcements का ON/OFF control.

## जरूरी सीमाएँ
- Gemini इस्तेमाल करने के लिए Google AI Studio से अपनी Gemini API key एक बार ऐप के Settings में डालनी होगी; key को APK में hard-code नहीं किया गया है.
- Gemini API की usage/quota/billing Google account की policy के अनुसार हो सकती है; ₹0 की गारंटी नहीं है.
- Customer voice status announcements के लिए Customer app में Tracking screen खुली होनी चाहिए और इंटरनेट/Supabase tracking endpoint काम कर रहा होना चाहिए. App बंद/force-stop होने पर इस patch से TTS नहीं बोलेगा. Background push + notification voice के लिए अलग FCM push setup और server-side event trigger चाहिए.
- Delivery Boy GPS तभी अपडेट होगा जब Delivery Boy account में order assign हो, location permission दी गई हो, और delivery user GPS sharing foreground service चालू करे.
- Supabase schema/functions को इस patch ने modify या deploy नहीं किया है.
- APK build/test नहीं किया गया: इस environment में Gradle/Gradle Wrapper मौजूद नहीं है.
