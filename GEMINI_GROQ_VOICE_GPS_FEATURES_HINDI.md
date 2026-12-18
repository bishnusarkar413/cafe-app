# Gemini + Groq AI, Voice Order Updates और Live GPS

## इस source update में
- Settings में AI Assistant chooser: Google Gemini और Groq AI.
- Gemini API key और Groq API key अलग-अलग Android Keystore AES-GCM encrypted storage में सेव होती हैं.
- Gemini 2.5 Flash और Groq `llama-3.3-70b-versatile` chat completion endpoint से Hindi cafe assistant.
- Settings में दोनों AI keys सेट करने के अलग विकल्प.
- Customer order placed और tracking status transitions पर Hindi Text-to-Speech announcements.
- Tracking screen खुली रहने पर Supabase tracking function को हर 10 सेकंड poll करके status और delivery GPS map refresh.
- Delivery Boy का foreground GPS service पहले से मौजूद: assigned order + location permission + Delivery Dashboard से GPS sharing शुरू करने पर GPS Supabase `delivery_locations` में भेजता है.

## इस्तेमाल
1. ऐप Settings खोलें.
2. `SET GEMINI API KEY` में Google AI Studio की key सेव करें.
3. `SET GROQ API KEY` में Groq Console की key सेव करें.
4. `AI ASSISTANT — GEMINI + GROQ` से provider चुनें.
5. Customer order place होने पर app voice announcement करता है.
6. Customer `Track` screen खोले तो status और GPS लगभग हर 10 सेकंड अपडेट होते हैं.
7. Delivery Boy अपने assigned order के लिए Delivery Dashboard में GPS sharing शुरू करे और location permission दे.

## जरूरी सीमाएँ / सुरक्षा
- API keys app के Android Keystore से encrypt की जाती हैं, लेकिन AI provider को सीधे app से call करने के कारण reverse-engineering/rooted device पर key extraction का जोखिम पूरी तरह समाप्त नहीं होता. Production में बेहतर सुरक्षा के लिए Gemini/Groq requests को authenticated server-side proxy से चलाएँ.
- अभी Gemini और Groq दोनों उपलब्ध providers हैं; user Settings से provider चुनता है. Automatic failover अभी implement नहीं है.
- Voice TTS तभी सुनाई देगा जब app process चल रहा हो और Customer tracking screen सक्रिय हो; order placed announcement order confirmation पर app में बोला जाता है. App बंद/force-stop/background में guaranteed voice के लिए FCM push + server-side event trigger और Android notification channel/permission अलग से configure करना होगा.
- GPS sharing foreground service है; Delivery Boy को permission देनी होगी और अपने assigned order पर GPS sharing शुरू करनी होगी. Android location permission/OS battery restrictions के कारण हर device पर निरंतरता अलग हो सकती है.
- Supabase migrations/functions deploy नहीं किए गए और live Supabase credentials उपलब्ध नहीं थे; इसलिए remote integration इस ZIP से प्रमाणित नहीं है.
- APK build/test नहीं किया गया क्योंकि project में Gradle Wrapper नहीं है और इस runtime में Gradle executable उपलब्ध नहीं है.
