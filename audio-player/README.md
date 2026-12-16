# Disha Media Player 2.0.0

**DISHA LABS** · *Real tools. Zero distractions.*

مشغّل صوت وفيديو محلي خفيف ومجاني بالعربية والإنجليزية، بدون إعلانات أو تتبع أو صلاحية إنترنت. يدعم اتجاه اليمين إلى اليسار (RTL) ويتبع لغة النظام.

- **معرّف الحزمة (Application ID):** `com.disha.audioplayer` بنفس شهادة الإصدار التجريبي المنشور على GitHub 1.1.0. لا تتوافق النسخ الموقعة بمفاتيح مختلفة.
- **الإصدار:** `2.0.0` (`versionCode = 4`)
- **الحد الأدنى والهدف:** Android 8.0 (`minSdk = 26`) حتى Android 16 (`targetSdk = 36`)
- **الجهاز المستهدف:** Oppo A94 (`CPH2203`) بنظام Android 13 (`ColorOS 13`)

---

## المميزات الجديدة في Disha Media Player 2.0.0

1. **تشغيل الفيديو الفعلي عبر Media3 ExoPlayer:**
   - تفعيل مسار الفيديو بالكامل داخل محرك `Media3 ExoPlayer 1.9.2` مع الحفاظ على خدمة التشغيل الخلفي الموحدة (`MediaSessionService`).
   - عرض الفيديو عبر `SurfaceView` مسرّع بالعتاد للحفاظ على سلاسة الإطارات وتوفير البطارية على معالجات الهواتف المتوسطة مثل Oppo A94.
2. **تبويبات منفصلة للصوتيات والفيديو:**
   - شريط تبويبات علوي للتبديل الفوري بين مكتبة **الصوتيات (`Audio`)** ومكتبة **الفيديو (`Video`)** مع عدّاد العناصر لكل قسم.
   - استخراج إطارات معاينة مصغّرة محليًا لملفات الفيديو عبر `MediaMetadataRetriever` وتخزينها مؤقتًا في الذاكرة.
   - دعم التصفح بالمجلدات أو عرض كل الفيديوهات في قائمة واحدة (`All videos`).
3. **اكتشاف الوسائط عبر MediaStore وSAF:**
   - فهرسة تلقائية من `MediaStore.Audio` و`MediaStore.Video` بالإضافة إلى المجلدات المختارة يدويًا عبر نظام `Storage Access Framework (SAF)`.
   - دعم الفتح المباشر من مدير الملفات (`Open with` / `ACTION_VIEW`) لملفات الصوت (`audio/*`) والفيديو (`video/*`).
   - **الصيغ المدعومة:**
     - **الصوت:** `MP3`, `M4A`, `AAC`, `WAV`, `FLAC`, `OGG`, `Opus`
     - **الفيديو:** `MP4`, `MKV`, `WebM`, `3GP`, `MOV`, `AVI`, `M4V`, `TS`
4. **صلاحيات Android 13 الدقيقة (`READ_MEDIA_VIDEO` + `READ_MEDIA_AUDIO`):**
   - طلب صلاحية `READ_MEDIA_VIDEO` بجانب `READ_MEDIA_AUDIO` على Android 13+، مع التراجع التلقائي إلى `READ_EXTERNAL_STORAGE` على Android 8–12.
   - إمكانية رفض الصلاحيات العامة والاعتماد كليًا على مجلدات SAF المحلية.
5. **أدوات عرض وتحكم متكاملة للفيديو والصوت:**
   - **وضع ملء الشاشة (Fullscreen):** إخفاء أشرطة النظام والواجهة مع شريط تحكم شفاف يظهر عند اللمس ويختفي تلقائيًا أثناء التشغيل.
   - **الوضع الأفقي (Landscape):** زر تدوير سريع للتبديل بين الوضع الأفقي والوضع التلقائي دون إعادة تحميل النشاط أو تقطيع الفيديو.
   - **التبديل بين الاحتواء والملء (`Fit / Fill`):** الحفاظ على نسبة العرض الأصلية أو ملء الشاشة.
   - **الإيماءات السريعة:** السحب الأفقي للتقديم/التأخير، السحب الرأسي يمينًا للصوت ويسارًا للسرعة (`0.50×` – `2.00×`)، النقر المزدوج للتخطي (`5 / 10 / 15 / 30` ثانية)، وقفل اللمس.
   - **الحفاظ الكامل على مميزات الصوت:** التشغيل في الخلفية، إشعار الوسائط، المفضلة (`♥`)، قوائم التشغيل المحلية، سجل «شُغّل مؤخرًا» (آخر 50 عنصرًا)، استكمال موضع التوقف، تكرار `A–B`، مؤقت النوم، ولوحة المعادل الصوتي `EQ`.
6. **الخصوصية والأمان:**
   - تطبيق محلي 100% بلا اتصال بالشبكة (`INTERNET` و`ACCESS_NETWORK_STATE` و`MANAGE_EXTERNAL_STORAGE` محظورة صراحةً).
   - بلا إعلانات، بلا تحليلات، بلا تتبع، وبلا نسخ احتياطي سحابي (`allowBackup="false"`).

---

## حالة البناء والاختبار الحالية

راجع [تقرير البناء والاختبار](BUILD_REPORT.md) لنتائج الإصدار. يتوقف دعم الترميز الفعلي على الجهاز وMedia3، ولا يضمن امتداد الملف إمكانية فك ترميزه.

---

## البناء والتدقيق (Ubuntu x86_64 / Codex Cloud / GitHub Actions)

من داخل مجلد `audio-player` على نظام Ubuntu x86_64 مع تثبيت `JDK 21` و`Android SDK` (`platforms;android-36` و`build-tools;35.0.0`):

```bash
cd audio-player
bash scripts/verify_ubuntu.sh
```

يقوم السكربت تلقائيًا بما يلي:
1. التحقق من خلو `AndroidManifest.xml` والـ APK المدمج من صلاحيات `INTERNET` و`ACCESS_NETWORK_STATE` و`MANAGE_EXTERNAL_STORAGE` و`WRITE_*`.
2. التأكد من وجود `READ_MEDIA_AUDIO` و`READ_MEDIA_VIDEO` وعدم وجود تعطيل لمسار الفيديو.
3. تشغيل اختبارات الوحدة `:core:testDebugUnitTest` وفحص `lintDebug` وبناء `assembleDebug`.
4. التحقق من التوقيع عبر `apksigner` وفحص الاعتماديات عبر `dependencies`.

لبناء نسخة الإصدار المصغّرة وتوقيعها:

```bash
./gradlew assembleRelease
tools="$ANDROID_HOME/build-tools/35.0.0"
"$tools/apksigner" sign --ks "$HOME/disha-release.jks" --ks-key-alias disha --out Disha-Media-Player-2.0.0.apk app/build/outputs/apk/release/app-release-unsigned.apk
"$tools/apksigner" verify --verbose Disha-Media-Player-2.0.0.apk
```

---

## خطوات اختبار التشغيل اليدوي لعيّنة MP4 (H.264 / AAC) على Oppo A94

لإنشاء ملف اختبار قياسي والتحقق من الصورة والصوت على الهاتف:

```bash
ffmpeg -f lavfi -i testsrc=duration=15:size=1280x720:rate=30        -f lavfi -i sine=frequency=440:duration=15        -c:v libx264 -profile:v high -level:v 4.1 -pix_fmt yuv420p        -c:a aac -b:a 128k -ar 44100 sample_h264_aac.mp4
```

1. انقل `sample_h264_aac.mp4` وملف `APK` إلى هاتف **Oppo A94 (Android 13)** وثبّت التطبيق.
2. افتح التطبيق وامنح صلاحية **الصوت والفيديو** (أو اختر المجلد يدويًا عبر `Library +`).
3. انتقل إلى تبويب **Video** وتأكد من ظهور العيّنة مع صورة المعاينة المصغّرة، ثم اضغط لتشغيلها.
4. تحقق من:
   - ظهور **صورة الفيديو** (720p H.264) بوضوح وتزامن **الصوت** (AAC 44.1kHz).
   - عمل أزرار **ملء الشاشة (Fullscreen)** و**الوضع الأفقي (Landscape)** ونسبة العرض (`Fit / Fill`).
   - عمل إيماءات السحب للتقديم/التأخير، الصوت، السرعة (`0.50×` – `2.00×`)، والنقر المزدوج، والقفل.
   - عمل تبويب **Audio** والتشغيل في الخلفية وإشعار النظام دون أي تراجع.

## اختبار التشغيل على محاكي مخصص

للتسجيل عبر واجهة المحاكي الرسمية شغّل محاكيًا محليًا معزولًا بمنفذ gRPC رقم 8554 ومرّر USE_EMULATOR_AUDIO=1. يستخدم هذا الوضع grpcio-tools في البيئة الافتراضية لأداة الفحص فقط. لا تدخل تلك المكتبة في التطبيق. إن حدّدت PREVIOUS_APK فسيُثبّت الاختبار النسخة السابقة أولًا ثم يجرب الترقية.

يتطلب `scripts/emulator_smoke.sh` محاكي Android 13 مؤقتًا متصلًا عبر adb وبيئة Ubuntu بها FFmpeg وPython 3 مع venv وPulseAudio ومخرج صوت افتراضي باسم disha. شغّل السكربت في مجلد تجريبي معزول. ينشئ عينات اختبار وينقلها للمحاكي ويفحص لقطات الشاشة والصوت بعد فتح الملفات من مدير الوسائط. لا تستخدمه مع جهاز شخصي لأن الاختبار يغير إعدادات الشاشة والصوت ويسجل ناتجها.

```bash
bash scripts/emulator_smoke.sh Disha-Media-Player-2.0.0.apk
```

## Termux على أندرويد

لتجهيز أدوات إدارة المصدر داخل Termux وحده استخدم الأمر التالي.

```bash
pkg install git unzip
```

نزّل نتيجة البناء من قسم Actions ثم Disha Audio Player ثم Artifacts وفك الضغط. لم تُختبر سلسلة بناء محلية داخل Termux.

## الإصدارات والتوقيع

توجد الاعتماديات المباشرة في app وcore وشجرة التشغيل في [DEPENDENCIES.txt](DEPENDENCIES.txt). راجع [تقرير البناء](BUILD_REPORT.md). ينتج المسار الآلي APK تجريبيًا بتوقيع مؤقت. قد يختلف المفتاح بين التشغيلات، فلا تعتمد عليه لترقية نسخة دائمة. إلغاء التثبيت يمحو الفهرس والإعدادات.

للتوزيع أنشئ المفتاح مرة واحدة خارج المستودع واحتفظ بنسخة احتياطية مشفرة. استخدم نفس المفتاح واسم الحزمة وزد versionCode لكل تحديث. أدخل كلمات المرور تفاعليًا. على Ubuntu نفّذ أول أمر مرة واحدة فقط ثم ابنِ ووقّع كل إصدار.

```bash
keytool -genkeypair -keystore "$HOME/disha-release.jks" -alias disha -keyalg RSA -keysize 3072 -validity 10000
./gradlew assembleRelease
tools="$ANDROID_HOME/build-tools/35.0.0"
"$tools/apksigner" sign --ks "$HOME/disha-release.jks" --ks-key-alias disha --out Disha.apk app/build/outputs/apk/release/app-release-unsigned.apk
"$tools/apksigner" verify --verbose Disha.apk
```

لا ترفع المفتاح أو كلمات المرور إلى Git. لا يمكن ترقية نسخة التجربة مباشرة بمفتاح إصدار مختلف.
