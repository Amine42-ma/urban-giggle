<div dir="rtl">

# بصيرة (Basira)

تطبيق أندرويد للمكفوفين، بالعربية أو الفرنسية حسب اختيارك، **بدون أي مفتاح API وبدون حساب**:
- مساعد صوتي يفتح تطبيقات الهاتف (قل: «افتح واتساب»، «ouvre WhatsApp»…).
- وصف صوتي لما تراه الكاميرا: يعمل **داخل الهاتف** (Google ML Kit) فيعمل حتى بدون إنترنت. يذكر الأشياء وموقعها (أمامك، يمينك، يسارك) وقربها، ويقرأ النص اللاتيني المكتوب (فرنسي/إنجليزي).
- نموذج ثانٍ أكبر (Open Images، 601 شيئاً مع مواقعها) يُبنى تلقائياً أثناء بناء الـAPK ويعمل داخل الهاتف عبر ONNX Runtime. إن فشلت هذه الخطوة يبقى التطبيق يعمل بالنماذج الأصغر. يزيد حجم التطبيق نحو 60 ميغابايت ويُبطئ التحليل قليلاً.
- البحث بالصوت: «ابحث عن …» / «cherche …» فيجيب من ويكيبيديا بلغتك (يحتاج إنترنت).
- وضع المشي: تنبيه للعوائق القريبة كل بضع ثوانٍ. رفع الصوت = أين أنا، وخفض الصوت = إيقاف مؤقت.
- «أين أنا»: الشارع والحي والأماكن القريبة (OpenStreetMap). «خذني إلى …»: إرشاد مشياً عبر خرائط الهاتف.
- تغيير اللغة: الزر الرابع في الشاشة الرئيسية، أو قل «اللغة» / «langue».

## الحصول على ملف APK بدون Android Studio

1. أنشئ حساباً مجانياً على [github.com](https://github.com) ثم مستودعاً جديداً (**New repository**). اختر **Public** إن أردت رابط تحميل مفتوحاً بدون تسجيل دخول، أو **Private** ليبقى لك وحدك (انظر «ملاحظة عن مفتاح التوقيع» أدناه).
2. فُكَّ ضغط ملف المشروع على جهازك، فيظهر مجلد اسمه `Basira`. **ادخل إلى المجلد وارفع ما بداخله، لا المجلد نفسه.** الفرق مهم: يجب أن يظهر `app` و`.github` و`README.md` مباشرة في الصفحة الرئيسية للمستودع.
3. في المستودع اضغط **Add file ← Upload files**، ثم حدِّد كل ما بداخل المجلد (Ctrl+A في ويندوز، Cmd+A في ماك) واسحبه إلى الصفحة، ثم اضغط **Commit changes**.
   - المجلد `.github` مخفي في ماك: اضغط Cmd+Shift+. في Finder لإظهاره. في ويندوز يظهر عادة.
   - الملف `app/basira.jks` يجب أن يُرفع أيضاً، فهو مفتاح التوقيع.
4. انتظر نحو 5 دقائق. تابع التقدم من تبويب **Actions** حتى تظهر علامة ✓ خضراء.
5. افتح الصفحة الرئيسية للمستودع ثم **Releases** (على اليمين). اضغط على أحدث إصدار وحمّل الملف **Basira.apk** مباشرة.
6. افتح الملف على الهاتف وثبّته (اسمح بالتثبيت من هذا المصدر عند الطلب).

رابط التحميل الثابت لأحدث نسخة (للمستودع العام):

`https://github.com/اسم_المستخدم/اسم_المستودع/releases/latest/download/Basira.apk`

كل مرة ترفع فيها تعديلاً يُبنى إصدار جديد تلقائياً، ويُثبَّت فوق السابق دون حذفه (التوقيع ثابت).
إن كان على هاتفك نسخة قديمة بُنيت قبل هذا الإصدار، احذفها مرة واحدة فقط قبل تثبيت الجديدة.

## إن لم يعمل البناء

| العَرَض | السبب المحتمل والحل |
|---|---|
| لا يظهر أي شيء في تبويب Actions | غالباً لم يُرفع المجلد `.github`. تأكد أن المسار `.github/workflows/build-apk.yml` موجود في المستودع. بديل: **Add file ← Create new file**، اكتب في خانة الاسم `.github/workflows/build-apk.yml` والصق فيها محتوى الملف. |
| علامة ✗ حمراء في Actions | افتح التشغيل الفاشل وانسخ نص الخطأ، وأرسله إلى الذكاء الاصطناعي ليصلحه. |
| تبويب Releases فارغ | البناء لم يكتمل بعد. انتظر العلامة الخضراء ✓ في Actions. |
| الملف الرئيسي داخل مجلد فرعي `Basira/` | رُفع المجلد نفسه بدل محتواه. احذف المستودع وأعد الرفع كما في الخطوة 2. |

## التحديث من نسخة قديمة
ارفع الملفات الجديدة إلى جذر المستودع واستبدل القديمة (**Commit changes**). إن أمكن احذف الملف القديم `app__src__main__java__com__basira__assistant__ClaudeVision.kt` (لم يعد مستعملاً؛ سكربت البناء يتجاهله على أي حال). التثبيت يتم فوق النسخة السابقة لأن التوقيع ثابت، وتختفي خانة مفتاح Claude لأنها لم تعد لازمة.

## الإعداد الأول
عند أول تشغيل يسأل التطبيق صوتياً عن اللغة: **الزر العلوي = العربية، الزر السفلي = الفرنسية**. لا شيء آخر مطلوب، ولا مفتاح ولا حساب.

مهم: صوت القراءة يأتي من محرك الهاتف. إن لم تسمع العربية أو الفرنسية، ثبّت الصوت من: إعدادات الهاتف ← إدارة عامة/النظام ← اللغة ← تحويل النص إلى كلام ← Google ← تثبيت بيانات الصوت. كذلك التعرف على الكلام بالعربية يحتاج غالباً إنترنت.

## الاستخدام
- المساعد الصوتي: اضغط الزر العلوي، تحدث بعد الصوت. اضغط أي مكان لإعادة التحدث.
- أوامر بالعربية: «افتح …» ، «ابحث عن …» ، «أين أنا» ، «خذني إلى …» ، «صف لي ما أمامي» ، «وضع المشي» ، «اللغة» ، «كرر» ، «مساعدة» ، «رجوع».
- أوامر بالفرنسية: «ouvre …» ، «cherche …» ، «où suis-je» ، «emmène-moi à …» ، «décris ce qui est devant moi» ، «mode marche» ، «langue» ، «répète» ، «aide» ، «retour».
- وصف الكاميرا: وجّه الهاتف ثم اضغط زر الالتقاط أو أي زر صوت.

## ملاحظة عن مفتاح التوقيع
الملف `app/basira.jks` وكلمة مروره (في `app/build.gradle.kts`) مرفقان عمداً حتى يُبنى كل إصدار بنفس التوقيع فيُثبَّت فوق السابق. هذا مناسب للتثبيت الشخصي فقط. إن جعلت المستودع **Public** فالمفتاح معلن لكل الناس، ولا تستعمله للنشر على Google Play. للنشر هناك أنشئ مفتاحاً خاصاً جديداً.

## تنبيه سلامة
التعرف على الصور يتم داخل الهاتف بنماذج صغيرة، فهو أبسط من الخدمات السحابية: يسمّي الأشياء الشائعة ويقدّر موقعها وقربها تقريباً، وقد يخطئ أو يفوته عائق. لا يقرأ النص العربي المكتوب (القارئ يدعم الحروف اللاتينية فقط). وضع المشي مساعد فقط ولا يغني أبداً عن العصا أو الكلب المرشد.

</div>

---

<div dir="ltr">

## English summary

**Basira** is an Android app (Kotlin, minSdk 26, targetSdk 34) for blind and low-vision users, in **Arabic or French** (chosen in the app). It needs **no API key and no account**: a voice assistant that launches phone apps, on-device scene description and text reading (Google ML Kit, bundled models, works offline), voice search through the Wikipedia API, a walking mode with obstacle alerts, and location awareness through OpenStreetMap (Nominatim and Overpass; "where am I", walking directions through the phone's maps app).

### Project layout

```
Basira/
├── .github/workflows/build-apk.yml   CI: builds a signed release APK and publishes it to Releases
├── .gitattributes
├── .gitignore
├── README.md
├── build.gradle.kts                  root build file (AGP 8.5.2, Kotlin 1.9.24)
├── settings.gradle.kts
├── gradle.properties
└── app/
    ├── basira.jks                    signing key (personal sideloading only)
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/basira/assistant/   Kotlin sources (activities, speech, vision, location)
        └── res/                         layouts, drawables, strings (English default, Arabic, French)
```

### Build

- **No local setup:** push to `main`; GitHub Actions builds `Basira.apk` and attaches it to a new release (needs JDK 17 and Gradle 8.9, both installed by the workflow).
- **Locally:** open the folder in Android Studio, or run `gradle assembleRelease` (JDK 17). The APK appears in `app/build/outputs/apk/release/`.

The Gradle wrapper is intentionally not included; the workflow installs Gradle itself.

</div>
