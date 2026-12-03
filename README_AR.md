# ERINOV SMART HOME — Android

هذا مشروع مصدر لتطبيق Android أولي للتواصل مع Arduino UNO عبر HC-05 (Bluetooth Classic / SPP).

## الوظائف الموجودة
- اختيار جهاز Bluetooth مقترن والاتصال به.
- لوحة تعرض TEMP وHUM وAIR وLIGHT وRAIN وDOOR وSECURITY وMOTION.
- إرسال رسائل إلى LCD بصيغة `LCD:النص`.
- محرر رسم 8×8 وإرسال ثمانية أعداد عشرية بصيغة `MATRIX:24,60,...`.
- أوامر التحكم: `SEC:ON`, `SEC:OFF`, `DOOR:OPEN`, `DOOR:CLOSE`, `STATUS`.
- أوامر رموز جاهزة: `ICON:SMILE`, `ICON:HEART`, `MATRIX:CLEAR`.

## متطلبات البناء
- Android Studio حديث.
- Android SDK 35.
- هاتف Android مع Bluetooth Classic.
- HC-05 مقترن مسبقًا من إعدادات الهاتف (غالبًا PIN: 1234 أو 0000 حسب إعداد الوحدة).

## فتح المشروع
1. فك ضغط الملف.
2. افتح مجلد `NABTAKIR_SmartHome_Android` في Android Studio.
3. انتظر Gradle Sync.
4. صِل هاتف Android وفعّل USB debugging.
5. شغّل التطبيق.
6. امنح التطبيق صلاحية Bluetooth عند الطلب.
7. اقترن مع HC-05 من إعدادات الهاتف أولًا، ثم اختره من التطبيق.

## توصيل HC-05
- HC-05 TXD -> Arduino D2
- HC-05 RXD <- Arduino D4 عبر مقسم جهد
- VCC -> حسب لوحة HC-05 المستخدمة
- GND -> GND مشترك

## بروتوكول الاتصال
كل أمر ينتهي بسطر جديد `\n`.
الهاتف يرسل:
- `LCD:<message>`
- `MATRIX:<row0>,<row1>,...,<row7>` (كل صف من 0 إلى 255)
- `ICON:SMILE`
- `ICON:HEART`
- `MATRIX:CLEAR`
- `SEC:ON` / `SEC:OFF`
- `DOOR:OPEN` / `DOOR:CLOSE`
- `STATUS`

Arduino يرسل أسطرًا مثل:
- `TEMP:26.5`
- `HUM:55`
- `AIR:GOOD`
- `LIGHT:NIGHT`
- `RAIN:NO`
- `DOOR:CLOSED`
- `SECURITY:ON`
- `MOTION:NO`

## ملاحظة مهمة
هذا إصدار أولي لمصدر التطبيق، وليس APK مثبتًا جاهزًا. كما أن كود Arduino الحالي يحتاج إلى إضافة محلل أوامر Bluetooth لهذا البروتوكول وإرسال بيانات الحالة بالصيغة أعلاه. يجب دمج هذه الإضافات مع البرنامج المدمج الحالي مع المحافظة على جدولة الحساسات وأولويات LCD وDot Matrix والجرس.


## بناء APK باسم ERINOV SMART HOME
تم تغيير اسم التطبيق الظاهر إلى ERINOV SMART HOME.

### عبر Android Studio
1. افتح المشروع.
2. نفّذ Gradle Sync.
3. اختر Build > Build Bundle(s) / APK(s) > Build APK(s).
4. بعد نجاح البناء ستجد الملف في:
   `app/build/outputs/apk/debug/app-debug.apk`

### بناء تلقائي عبر GitHub Actions
يوجد ملف workflow في `.github/workflows/android-build.yml`.
ارفع المشروع إلى مستودع GitHub، ثم افتح Actions وشغّل:
`Build ERINOV SMART HOME APK`
بعد نجاح المهمة نزّل artifact باسم `ERINOV-SMART-HOME-debug`.

ملاحظة: بيئة العمل الحالية لا تحتوي Android SDK أو Gradle، لذلك لم يتم إنتاج ملف APK فعلي داخل هذه الجلسة.
