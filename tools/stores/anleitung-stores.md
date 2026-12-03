# نشر NJ Video في المتاجر البديلة

> Google Play لا يقبل تطبيقات تنزيل يوتيوب. هذه المتاجر تقبلها.
> كل النصوص والصور جاهزة في المستودع: `fastlane/metadata/android/` (ar-SA · de-DE · en-US).
> **مهم:** ارفع دائماً نفس ملف APK الموجود في GitHub (نفس التوقيع)، وإلا لن تعمل التحديثات فوق النسخة القديمة.

## الترتيب المقترح

| المتجر | الجهد | المدة حتى الظهور | ملاحظة |
|---|---|---|---|
| 1. **Uptodown** | 20 دقيقة | 1–3 أيام | منتشر جداً عند العرب، واجهة عربية |
| 2. **APKPure** | 20 دقيقة | 1–5 أيام | منتشر جداً، يحتاج تحديثاً يدوياً عند كل نسخة |
| 3. **IzzyOnDroid** | طلب واحد | 1–3 أسابيع | يأخذ التحديثات تلقائياً من GitHub بعد القبول |
| 4. **F-Droid** | طويل | أسابيع إلى أشهر | يبني التطبيق من الكود بنفسه، شروط صارمة |

---

## 1) Uptodown
1. افتح **uptodown.com** ← أسفل الصفحة «Developers» / «Upload your app» وأنشئ حساب مطوّر (بريدك).
2. «Add new app» ← ارفع `NJ-Video-universal.apk` من آخر إصدار على GitHub.
3. الاسم: `NJ Video` · التصنيف: **Video / Multimedia** · اللغة الأساسية: العربية.
4. الوصف القصير والكامل: انسخهما من `fastlane/metadata/android/ar-SA/` (ثم أضف الألماني والإنجليزي إن أتيح).
5. الصور: الأيقونة `docs/assets/icon.png`، ولقطات الشاشة من `fastlane/metadata/android/en-US/images/phoneScreenshots/`.
6. الموقع: `https://nawrasjessri.github.io/NJ-Video/` · الخصوصية: نص قسم «الخصوصية» من README.
7. عند كل نسخة جديدة: «Update» ورفع ملف APK الجديد.

## 2) APKPure
1. افتح **apkpure.com** ← «Submit APK» / «Developer Console» وأنشئ حساباً.
2. ارفع `NJ-Video-universal.apk` واملأ الاسم والوصف والصور كما في Uptodown.
3. اختر التصنيف **Video Players & Editors**.

## 3) IzzyOnDroid (مستودع F-Droid إضافي)
1. أنشئ حساباً مجانياً على **gitlab.com**.
2. افتح مستودع **IzzyOnDroid/repo** ← «Issues» ← «New issue» واختر قالب «Request for inclusion».
3. اكتب: رابط المستودع `https://github.com/NawrasJessri/NJ-Video` · الترخيص GPL-3.0 · مبني على Seal.
   واذكر بصراحة: الإحصاء المجهول **اختياري ومطفأ حتى يوافق المستخدم**.
4. بعد القبول يأخذ IzzyOnDroid كل نسخة جديدة من GitHub Releases تلقائياً، بلا أي عمل منك.
   (حجم ملف APK كبير بسبب FFmpeg و yt-dlp، وقد يطلبون الاكتفاء بملف arm64 – هذا متوفر.)

## 4) F-Droid الرسمي (لاحقاً)
- يُقدَّم عبر Merge Request إلى `fdroid/fdroiddata` على GitLab، ويبني F-Droid التطبيق بنفسه من الكود.
- سيضعون علامات «Anti-Features» مثل **NonFreeNet** (يوتيوب) وربما **Tracking** بسبب الإحصاء، حتى لو كان اختيارياً.
- أنصح به بعد أن يستقر التطبيق ويُقبل في IzzyOnDroid.

---

## نص جاهز للنسخ (عربي)
**العنوان:** NJ Video
**وصف قصير:** حلّك البسيط لتنزيل الفيديو والصوت، مع حفظ حالات واتساب وخزنة وأدوات مفيدة
**الوصف الكامل:** في `fastlane/metadata/android/ar-SA/full_description.txt`
