# دریافت غیرهمزمان کلاینت فاز سوم — مرحله ۷

وضعیت: تکمیل‌شده روی شاخه `codex/phase3-multiplayer`.

## نتیجه

- `tcp-client-inbound` قاب‌های TCP را مستقل از Writer و Swing EDT دریافت می‌کند.
- هر قاب ابتدا از نظر طول و UTF-8 بررسی و سپس با قرارداد نسخه‌دار JSON Decode می‌شود.
- کلاینت فقط `RESPONSE`، `ERROR` و `BROADCAST` را از سرور می‌پذیرد؛ دریافت `REQUEST` خطای پروتکل است.
- `ClientInboundEventBus` رویداد ورودی را بدون وابستگی به Swing میان Subscriberها منتشر می‌کند.
- خطای یک Subscriber مانع دریافت Subscriberهای دیگر یا ادامه Reader نمی‌شود.
- `ClientStateStore` فقط کپی immutable از `visibleState` فیلترشده سرور را نگه می‌دارد.
- Snapshot تکراری یا قدیمی با Revision کمتر یا مساوی اعمال نمی‌شود.
- `SwingInboundMessageDispatcher` تمام تغییرات state و پاسخ‌ها را با `invokeLater` به EDT تحویل می‌دهد.
- اجرای آفلاین، مدل دامنه و Save آفلاین هیچ وابستگی به این مسیر ندارند.

## مسیر دریافت

```text
TCP socket
    |
    v
tcp-client-inbound
    |
    +-- frame length / UTF-8 validation
    +-- versioned JSON decode
    +-- inbound kind validation
    |
    v
ClientInboundEventBus
    |
    v
SwingInboundMessageDispatcher
    |
    +-- SwingUtilities.invokeLater
    +-- monotonic ClientStateStore update
    +-- MultiplayerMessageListener callback
```

هیچ Read، Decode یا انتظار شبکه‌ای روی EDT انجام نمی‌شود. View نیز به `GameState`، `Hex`، نشست آفلاین یا Socket دسترسی ندارد و فقط `ClientState` موقت را می‌بیند.

## چرخهٔ عمر اتصال

پس از Connect موفق، دو Worker فعال‌اند:

- `tcp-client-outbound` برای صف و ارسال پیام‌ها؛
- `tcp-client-inbound` برای دریافت و انتشار پیام‌ها.

قطع یا Failure یکی از دو سمت، Socket را می‌بندد و Worker دیگر را متوقف می‌کند. `awaitTermination` فقط زمانی موفق می‌شود که هر دو Worker پایان یافته باشند. Close عادی به `CLOSED` می‌رسد و خطای اتصال یا پروتکل حالت `FAILED` را حفظ می‌کند.

## دسته‌بندی خطاها

- `READ_FAILED`: خطای I/O هنگام دریافت؛
- `FRAME_FAILED`: طول، Header، Payload یا UTF-8 نامعتبر؛
- `DECODE_FAILED`: JSON یا Envelope ناسازگار؛
- `REMOTE_CLOSED`: بسته‌شدن پیش‌بینی‌نشده سمت سرور؛
- `UNEXPECTED_MESSAGE`: ارسال Request از سرور به کلاینت؛
- `WORKER_FAILED`: خرابی داخلی غیرمنتظره Reader یا Worker.

پس از هر خطای fatal، صف خروجی پاک می‌شود، درخواست جدید رد می‌شود و اتصال نیمه‌باز باقی نمی‌ماند.

## پوشش آزمون

- دریافت ترتیبی Response، StateUpdate و Error از سرور loopback؛
- اثبات اجرای Callback ورودی روی `tcp-client-inbound`؛
- رد JSON خراب با `DECODE_FAILED`؛
- رد Request نامعتبر سرور با `UNEXPECTED_MESSAGE`؛
- تشخیص EOF سرور با `REMOTE_CLOSED` و پایان هر دو Worker؛
- جداسازی خطای Subscriber و لغو Subscription چندباره؛
- تحویل State، Response و Error فقط روی Swing EDT؛
- رد Revision قدیمی و حفظ Map غیرقابل‌تغییر؛
- موفقیت ۲۸۷ تست JUnit و ۶۷ سناریوی رگرسیون پایه.

مرحلهٔ ۸ ارتباط UDP را برای Ping، Heartbeat و نشانگر زنده اضافه می‌کند. هیچ اکشن حیاتی، مبارزه، ساخت، ترید یا End Turn روی UDP منتقل نخواهد شد.
