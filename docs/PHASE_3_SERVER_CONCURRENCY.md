# همزمانی سرور فاز سوم — مرحله ۵

وضعیت: تکمیل‌شده روی شاخه `codex/phase3-multiplayer`.

## نتیجه

- `AuthoritativeMatchCoordinator` تنها درگاه Mutation و Snapshot وضعیت مشترک مسابقه است.
- تمام Mutationها و Snapshotها از یک مانیتور خصوصی و بلوک `synchronized` مشترک عبور می‌کنند.
- Revision فقط برای نتیجه‌ای که واقعاً وضعیت را تغییر داده باشد، دقیقاً یک واحد افزایش می‌یابد.
- پاسخ خطای یک Command ردشده می‌تواند بدون افزایش Revision ارسال شود.
- لیست پیام‌های خروجی داخل قفل آماده و immutable می‌شود، اما Dispatch کاملاً پس از آزادشدن قفل انجام می‌شود.
- کندی یا شکست شبکه وضعیت Commitشده را Rollback نمی‌کند و در `DispatchReport` ثبت می‌شود.
- `TcpMessageDispatcher` پیام را با `ConnectionId` به اتصال زنده می‌رساند و خرابی هر گیرنده را مستقل گزارش می‌کند.
- Registry اتصال‌ها همچنان `ConcurrentHashMap` است و هر Frame خروجی با Writer همگام‌شده به‌صورت اتمیک نوشته می‌شود.

## مسیر اجرای Command

```text
Client reader thread
        |
        v
AuthoritativeMatchCoordinator.execute
        |
        +-- synchronized(stateMonitor)
        |      validate/read mutable state
        |      apply one mutation
        |      advance revision when changed
        |      prepare immutable outbound messages
        |
        +-- release stateMonitor
        |
        v
PostCommitDispatcher
        |
        v
TcpMessageDispatcher -> synchronized frame writers
```

هیچ Socket، Encode یا Flush داخل مانیتور وضعیت مسابقه انجام نمی‌شود. در نتیجه توقف یک `send` نمی‌تواند End Turn، Snapshot یا اکشن بازیکن دیگر را پشت قفل شبکه نگه دارد.

## قراردادهای اصلی

`MatchOperation` وضعیت و Revision فعلی را زیر قفل دریافت می‌کند و یک `PreparedMatchResult` برمی‌گرداند. نتیجه مشخص می‌کند وضعیت تغییر کرده یا نه، خروجی منطقی Command چیست و کدام پیام‌ها پس از Commit باید ارسال شوند.

`VersionedSnapshot` Projection را زیر همان قفل اجرا می‌کند؛ بنابراین Snapshot نمی‌تواند نیمه اول یک Mutation را ببیند. DTO خروجی Projection باید immutable باشد و نباید مرجع mutable داخلی را بیرون ببرد.

`CommandExecution` شامل Revision نهایی، وضعیت تغییر، نتیجه Command و گزارش Dispatch است. شکست Dispatch از Commit جداست: اگر کلاینت پس از ثبت اکشن قطع شود، وضعیت سرور معتبر باقی می‌ماند و سازوکار Reconnect بعداً Snapshot همان Revision را می‌فرستد.

`DispatchReport` تعداد تلاش‌ها، ارسال‌های موفق و خطاهای مستقل را نگه می‌دارد. گزارش نامعتبر یا Exception پیش‌بینی‌نشده Dispatcher به شکست Dispatch تبدیل می‌شود و به قفل یا Revision آسیب نمی‌زند.

## قواعد استفاده در مراحل بعد

- Operation ابتدا تمام شرط‌های هویت، مالکیت، نوبت، AP و منابع را بررسی می‌کند و سپس Mutation را انجام می‌دهد.
- Operation نباید I/O، Socket، فایل، صدا یا Swing را فراخوانی کند.
- Object mutable دامنه نباید از Result یا Snapshot بیرون داده شود؛ فقط DTO مستقل پروتکل مجاز است.
- ساخت Snapshot فیلترشده هر بازیکن زیر قفل انجام می‌شود، اما JSON Encode و ارسال آن بیرون قفل است.
- یک Command ردشده `stateChanged=false` دارد و می‌تواند ErrorResponse را بدون تغییر Revision آماده کند.
- خطای شبکه هر گیرنده مستقل است و ارسال به گیرندگان بعدی ادامه پیدا می‌کند.

## پوشش آزمون

- دو هزار Mutation همزمان بدون گم‌شدن مقدار یا Revision.
- یکتا بودن Revision تمام Commitهای همزمان.
- مشاهده‌نشدن وضعیت نیمه‌تغییرکرده توسط Snapshotهای موازی.
- آزادبودن مانیتور وضعیت هنگام توقف عمدی Dispatcher.
- باقی‌ماندن Commit پس از Exception در Dispatcher.
- ثابت‌ماندن Revision برای Command ردشده همراه ارسال خطا.
- نوشتن همزمان ۸۰۰ Frame بدون مخلوط‌شدن بایت‌ها.
- ارسال TCP واقعی بر اساس شناسه اتصال و گزارش گیرنده ناموجود.
- تست معماری برای ممنوع‌بودن Socket در `server.concurrent`.

این مرحله هنوز قوانین Lobby، Turn یا GameState چندنفره را اجرا نمی‌کند. Coordinator زیرساخت مشترکی است که این Aggregateها در مراحل خود روی آن قرار می‌گیرند.
