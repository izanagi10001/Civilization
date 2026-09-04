# مرحله ۹: احراز هویت و اعتبارسنجی اکشن‌های سرور

## هدف

در این مرحله مرز امنیتی اکشن‌های آنلاین ساخته شد. سرور دیگر هویت ادعاشده در Payload را مبنای اجرای اکشن قرار نمی‌دهد؛ هویت پلیر از اتصال TCP احرازشده استخراج می‌شود و تمام بررسی‌ها پیش از Mutation و زیر همان قفل وضعیت معتبر انجام می‌شوند.

## هویت اتصال

- `ConnectionIdentityRegistry` نگاشت یک‌به‌یک `ConnectionId` و `OwnerId` را در `ConcurrentHashMap` نگه می‌دارد.
- ثبت تکراری همان اتصال و پلیر idempotent است، اما اتصال یک پلیر به دو Connection یا تغییر پلیر یک Connection رد می‌شود.
- `IdentityLifecycleListener` یک Decorator شبکه است و هنگام قطع TCP هر دو سمت نگاشت هویت را پاک می‌کند.
- احراز هویت فقط از مسیر مورد اعتماد سرور انجام می‌شود. اکشن‌های قبل از احراز هویت با `AUTHENTICATION_REQUIRED` رد می‌شوند.
- کلیدهایی مانند `playerId`، `owner_id`، `connection-id` و `authenticatedPlayerId` در آرگومان اکشن جعل هویت محسوب می‌شوند.

## زنجیره اعتبارسنجی

هر اکشن در `ServerActionRegistry` با یک `ServerActionDefinition` ثبت می‌شود. Definition شامل نام پروتکلی، Ruleهای لازم و تنها Mutation مجاز آن اکشن است. Ruleهای قابل ترکیب این مرحله عبارت‌اند از:

- `ActiveTurnRule`: پلیر اتصال باید پلیر فعال باشد.
- `OwnedEntityRule`: موجودیت باید وجود داشته و متعلق به همان پلیر باشد.
- `ActionPointRule`: AP موجودیت از وضعیت سرور خوانده می‌شود و باید برای هزینه ثابت کافی باشد.
- `ResourceAvailabilityRule`: هزینه از Definition سمت سرور می‌آید و مقدار ارسالی کلاینت نمی‌تواند آن را کاهش دهد.
- `PermissionRule`: قواعد زمینه‌ای مانند قابل ساخت بودن هکس، رابطه دیپلماتیک یا محدودیت فناوری را از State معتبر بررسی می‌کند.

هر Rule یک `ActionRejection` تغییرناپذیر با کد، پیام دقیق و جزئیات قابل نمایش تولید می‌کند. افزودن اکشن یا Rule جدید به تغییر `ServerActionService` نیاز ندارد و اصل Open/Closed حفظ می‌شود.

## اجرای اتمیک

`ServerActionService` هویت، Definition، Ruleها و Mutation را در یک اجرای `AuthoritativeMatchCoordinator` قرار می‌دهد. بنابراین بین بررسی AP یا منابع و خرج شدن آن‌ها پنجره رقابتی وجود ندارد. در آزمون هم‌زمانی، دو درخواست روی آخرین AP فقط یک Mutation و یک افزایش Revision ایجاد کردند.

Dispatch پیام‌ها پس از خروج از قفل انجام می‌شود. درخواست ردشده Revision را تغییر نمی‌دهد و یک `ErrorResponse` با `correlationId` درخواست اصلی برمی‌گرداند. درخواست پذیرفته‌شده یک `ActionResponse` هم‌بسته دریافت می‌کند و اعلان‌های تکمیلی Mutation نیز از همان مسیر Dispatch عبور می‌کنند.

## اتصال به TCP

`ServerActionMessageHandler` فقط `ACTION_REQUEST` را روی Endpoint اکشن می‌پذیرد و `ConnectionId` واقعی `ClientConnection` را به Service می‌دهد. تست یکپارچه با Socket واقعی تأیید می‌کند که:

- جعل `playerId` پیش از هر تغییر رد می‌شود؛
- رد شدن اکشن Revision را افزایش نمی‌دهد؛
- اکشن معتبر با هویت اتصال اجرا می‌شود؛
- پاسخ موفق و خطا هر دو به شناسه درخواست درست متصل‌اند.

## کدهای رد

کدهای فعلی شامل `AUTHENTICATION_REQUIRED`، `FORGED_IDENTITY`، `UNKNOWN_ACTION`، `NOT_ACTIVE_PLAYER`، `ENTITY_NOT_FOUND`، `NOT_OWNER`، `INSUFFICIENT_ACTION_POINTS`، `INSUFFICIENT_RESOURCES` و `ACTION_NOT_PERMITTED` هستند. این کدها برای نمایش بدون تغییر معنا در UI آنلاین طراحی شده‌اند.

## محدوده مرحله

این مرحله زیرساخت عمومی و تست‌شده اعتبارسنجی را فراهم می‌کند. ورود کاربر، Lobby و اتصال حساب به `OwnerId` در مرحله ۱۰ تکمیل می‌شود. ثبت اکشن‌های واقعی مدل بازی و انتقال کامل منطق Match معتبر به سرور مطابق نقشه راه در مراحل ۱۳ و ۱۴ انجام خواهد شد؛ تا آن زمان این لایه عمداً به Save و Session آفلاین وابسته نیست.

## نتیجه آزمون

- ۳۰۵ تست JUnit موفق؛ شامل تست‌های جعل هویت، مالکیت، نوبت، AP، منابع، مجوز، رقابت هم‌زمان و TCP واقعی.
- ۶۷ سناریوی `BaselineRegressionHarness` موفق.
- تست معماری وابستگی مستقیم پروتکل به `OwnerId` و وابستگی Validation به کلاینت شبکه را ممنوع نگه می‌دارد.
