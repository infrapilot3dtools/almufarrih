# المفرّغ (Transcriber)

تطبيق أندرويد يحوّل الرسائل الصوتية إلى نص، بالعربي أولاً. يشتغل بدون إنترنت (خصوصية كاملة) أو أونلاين عبر Google للسرعة والدقة الأعلى.

## المميزات

- استقبال المقاطع الصوتية مباشرة من واتساب أو أي تطبيق عبر زر المشاركة
- اختيار ملف صوتي من داخل التطبيق (رسائل واتساب الصوتية تظهر أولاً وبوضوح)
- تفريغ على الجهاز نفسه عبر whisper.cpp بموديل عربي مضبوط على اللهجات (مصري، خليجي، شامي وغيرها) مبني على whisper-large-v3-turbo — لا يغادر الصوت هاتفك أبداً
- وضع أونلاين أسرع وأدق عبر Google Speech (يدعم مصري وسعودي وغيرها)
- واجهة عربية كاملة مع خيار إنجليزية
- تشغيل المقطع مع متابعة متزامنة للنص، وطوابع زمنية لكل جملة
- استئناف تحميل الموديل عند انقطاع الشبكة

## التحميل

حمّل آخر APK من صفحة [Releases](../../releases). التطبيق غير متوفر على Google Play حالياً.

## البناء من المصدر

المتطلبات: Linux، JDK 17، Python 3 مع Pillow، git، curl، cmake، unzip.

```bash
./build.sh
```

السكربت يحمّل Android SDK و whisper.cpp تلقائياً ويبني `voice2text.apk`. لا حاجة لـ Android Studio أو Gradle.
لإعادة استخدام SDK موجود: `V2T_SDK=/path/to/sdk V2T_WHISPER=/path/to/whisper.cpp ./build.sh`

الملفات:

- `MainActivity.java` — واجهة التطبيق كاملة (نشاط واحد، بدون مكتبات خارجية)
- `WhisperJni.java` / `whisper_jni.cpp` — جسر JNI إلى whisper.cpp
- `AndroidManifest.xml` — manifest التطبيق (هدف المشاركة، الأذونات)
- `strings.ar.xml` / `strings.en.xml` — اسم التطبيق بالعربي والإنجليزي
- `gen_icons.py` — يولّد أيقونات التطبيق في `res/` (لا ملفات ثنائية في المستودع)
- `build.sh` — البناء الكامل

## Transcriber (English)

An Android app that transcribes voice notes to text, Arabic-first. Works fully offline via whisper.cpp with a dialect-tuned Arabic model (Egyptian, Gulf, Levantine...) based on whisper-large-v3-turbo q5_0, privacy kept on-device or online through Google Speech for speed. Share a voice note from WhatsApp or pick one inside the app, get a timestamped transcript with synced playback. Build with `./build.sh` (no Android Studio needed). App name is المفرّغ in Arabic locales and Transcriber in English.

## الرخصة

MIT — انظر [LICENSE](LICENSE)
