# IPVIO Remote Pro (`com.ipvio.remote.pro`)

> ### ⚠️ Usage & Copyright Notice | تنويه حقوق الملكية والاستخدام
> - **AR:** هذا المشروع والكود المصدري جميع حقوقه محفوظة بالكامل للمطور **En. Youssef Reda**. يُمنع التعديل أو إعادة النشر أو استخدام الكود المصدري أو التطبيق بأي شكل بدون إذن كتابي مسبق. للاستخدام أو التعاون يُرجى التواصل مباشرة عبر واتساب `01019584594` أو البريد `yousefzaky25@outlook.com`.
> - **EN:** *All Rights Reserved — Copyright (c) 2026 **En. Youssef Reda**. Modifying, redistributing, re-uploading, or using this source code or application without prior written permission is strictly prohibited. Contact WhatsApp `+201019584594` or `yousefzaky25@outlook.com` for permission.*

تطبيق ريموت كنترول أصلي وسريع لتلفزيون **IPVIO Stream TV** مبني بالكامل بـ **Kotlin + Jetpack Compose + Material 3** للعمل محلياً عبر الـ Wi-Fi بدون أي خدمات سحابية.

> **إخلاء مسؤولية (Local Companion Only):** التطبيق يعمل كـ ريموت تحكم محلي عبر شبكة الـ Wi-Fi فقط، ولا يستضيف أو يوفّر أو يبيع أي محتوى إعلامي أو قنوات أو قوائم تشغيل.

## أبرز المميزات (v1.2.0 Pro & Play-Store Ready)

- **اتصال ذكي مرتبط بشريحة الـ Wi-Fi (`WifiNetworkMonitor`)**:
  - مراقبة `ConnectivityManager.registerNetworkCallback` وإعادة استخدام اتصالات HTTP عبر `ConnectionPool`.
  - اكتشاف تلقائي هجين عبر `mDNS/NSD` (بشكل تسلسلي يمنع `FAILURE_ALREADY_ACTIVE`) وفحص متدرج لطيف على الراوتر عبر المنافذ `8765–8775`.
  - **ماسح QR مدمج بالكاميرا (`CameraX 1.4.0 + ZXing`)** مع بطاقة توضيحية قبل طلب الصلاحية + دعم الروابط العميقة و`ACTION_SEND` Share Target.
- **ريموت احترافي متكامل**:
  - ضبط اتجاه `LTR` صريح للـ **D-Pad** وأعمدة **`VOL / CH`** وشريط التقديم/التأخير (`-30s / -10s / Play / +10s / +30s`) مع تجميع الضغطات السريعة (Skip Coalescing).
  - أزرار **`HOME | MENU | INFO`** + **وضع لوحة اللمس (`Swipe Touchpad`)** + التحكم بالصوت من أزرار الهاتف.
  - **مؤقت النوم (`Sleep Timer`)** عبر `AlarmManager.setAndAllowWhileIdle` (بدون صلاحيات محظورة) مع خيار **"عند نهاية الفيلم / الحلقة الحالية"**.
  - **بلاطة الإعدادات السريعة (`Quick Settings Tile`)** و**ويدجت الشاشة الرئيسية** (`MUTE | PLAY | CH- | CH+`).
- **الأمان والتوافق مع Google Play**:
  - توقيع آمن عبر **GitHub Secrets** (لا كلمات مرور ثابتة في الكود)، وتفعيل **R8 Minification & Resource Shrinking** وإرفاق `app-release.aab` و`mapping.txt`.
  - تعطيل تقسيم اللغة (`enableSplit = false`) لضمان عمل التبديل الفوري بين العربية والإنجليزية.
  - استبعاد رموز الاقتران من النسخ الاحتياطي السحابي (`backup_rules.xml` & `data_extraction_rules.xml`) وإخفاء `PIN ••••` في بطاقة الأجهزة المحفوظة.
  - راجع قائمة التحقق الكاملة للنشر في [docs/PLAY_STORE_CHECKLIST.md](docs/PLAY_STORE_CHECKLIST.md).
- **بحث صوتي ثنائي اللغة + مدير التصنيفات + النسخ الاحتياطي `JSON (SAF)`**:
  - بحث صوتي بالـ `ar-EG` / `en-US`، مدير تصنيفات كامل (`live` / `movie` / `series`)، تصدير واستيراد الإعدادات بصيغة `JSON` بدون صلاحيات تخزين.

---

### Developer & Voluntary Support | المطور والدعم التطوعي
- **Developer:** En. Youssef Reda
- **Phone / WhatsApp:** `+201019584594`
- **Email:** `yousefzaky25@outlook.com`
- **Donate For Support Me 🙏 (100% Voluntary Tip Only):** Vodafone Cash `01019584594` *(لا يفتح أي مزايا مدفوعة — كل مزايا التطبيق مجانية بالكامل).*
