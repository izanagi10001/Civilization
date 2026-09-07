# مرحله ۱۰: مدل و سرویس Lobby سمت سرور

## هدف

فضای انتظار چندنفره مطابق سند فاز سوم به‌صورت Server-Authoritative پیاده‌سازی شد. عضویت، Host، آمادگی، انتخاب مپ و اجازه شروع فقط در سرور تعیین می‌شوند و کلاینت صرفاً درخواست می‌فرستد و Snapshot تغییرناپذیر Lobby را رندر می‌کند.

## مدل Lobby

- هر Lobby دارای `LobbyId` یکتا، `createdAt` پایدار، Revision صعودی و وضعیت `WAITING` یا `STARTED` است.
- اولین بازیکنی که Lobby را ایجاد می‌کند Host می‌شود.
- هر عضو با `OwnerId` احرازشده، نام کاربری، زمان ورود و وضعیت Ready نگه‌داری می‌شود.
- نام‌های کاربری در یک Lobby بدون حساسیت به بزرگی و کوچکی حروف یکتا هستند.
- یک پلیر نمی‌تواند هم‌زمان عضو دو Lobby باشد.
- ظرفیت حداقل و حداکثر و فهرست مپ‌های مجاز در `LobbyConfiguration` قرار دارند؛ چون سند عدد ثابتی برای ظرفیت تعیین نکرده، این مقادیر قابل تنظیم‌اند.
- خروج Host پیش از شروع، Host را به قدیمی‌ترین عضو باقی‌مانده منتقل می‌کند. خروج آخرین عضو Lobby را از Directory حذف می‌کند.

## قواعد Ready، Map و Start

- هر عضو فقط Ready خودش را تغییر می‌دهد.
- فقط Host می‌تواند یک مپ موجود در Catalog تنظیم‌شده را انتخاب کند.
- تغییر مپ، Ready همه اعضا را پاک می‌کند تا شروع بازی بر اساس تأیید مپ قبلی ممکن نباشد.
- فقط Host می‌تواند Start بزند.
- Start به مپ انتخاب‌شده، حداقل تعداد پلیر و Ready بودن تمام اعضای متصل نیاز دارد.
- Start معتبر وضعیت Lobby را یک‌بار به `STARTED` تغییر می‌دهد؛ پس از آن Join، Leave، Ready و تغییر مپ از مسیر Lobby رد می‌شوند.

بارگذاری مپ، تعیین Spawn، ساخت Town Hall و یونیت‌های آغازین و Snapshot دارای Fog of War عمداً در این مرحله انجام نشده‌اند. الگوهای سه مپ در مرحله ۱۲ و ساخت Match مرجع در مراحل ۱۴ و ۱۵ روی خروجی `STARTED` متصل می‌شوند.

## هم‌زمانی و یکپارچگی

`LobbyDirectory` از `ConcurrentHashMap` برای Lobbyها و عضویت‌ها استفاده می‌کند. ایجاد، Join، Leave و Disconnect که هر دو Index را تغییر می‌دهند زیر قفل عضویت اجرا می‌شوند. خود Aggregate هر Lobby نیز Mutationهای Ready، Map، Start و عضویت را در بلوک synchronized انجام می‌دهد.

این طراحی تضمین می‌کند که:

- دو Join هم‌زمان ظرفیت Lobby را رد نمی‌کنند؛
- یک پلیر با درخواست‌های هم‌زمان وارد دو Lobby نمی‌شود؛
- Start هم‌زمان با Join یا Disconnect وضعیت نیمه‌کاره تولید نمی‌کند؛
- هر تغییر معتبر دقیقاً یک Revision جدید ایجاد می‌کند؛
- عملیات idempotent مانند تنظیم Ready روی مقدار فعلی Revision را بی‌دلیل افزایش نمی‌دهد.

Dispatch شبکه پس از خروج از قفل Lobby انجام می‌شود. کندی یا قطع یک Socket نمی‌تواند قفل Aggregate را نگه دارد یا Mutation معتبر را Rollback کند.

## قرارداد JSON و TCP

پیام‌های اختصاصی زیر به پروتکل نسخه‌دار اضافه شدند:

- `LobbyCreateRequest`
- `LobbyJoinRequest`
- `LobbyLeaveRequest`
- `LobbyReadyRequest`
- `LobbyMapSelectionRequest`
- `LobbyStartRequest`
- `LobbyCommandResponse`
- `LobbyStateBroadcast`

`LobbyServerMessageHandler` فقط Requestهای Lobby را قبول می‌کند. `ServerMessageRouter` هر `MessageType` را به Handler مربوط می‌سپارد تا Actionهای بازی و فرمان‌های Lobby بتوانند روی یک اتصال TCP و بدون زنجیره شرطی مشترک توسعه پیدا کنند.

هر فرمان موفق ابتدا یک پاسخ هم‌بسته برای درخواست‌کننده تولید می‌کند و در صورت تغییر وضعیت، Snapshot جدید را برای همه اعضای متصل Broadcast می‌کند. خطاها با `ErrorResponse` هم‌بسته و کد دقیق مانند `HOST_ONLY`، `LOBBY_FULL`، `PLAYERS_NOT_READY` یا `MAP_NOT_SELECTED` برمی‌گردند.

DTOهای پروتکل فقط String، عدد، زمان UTC و Viewهای تغییرناپذیر حمل می‌کنند و هیچ `OwnerId` یا Aggregate سرور وارد JSON نمی‌شود.

## قطع اتصال

`LobbyConnectionLifecycleListener` پیش از پاک شدن هویت اتصال، عضو قطع‌شده را از Lobby در حال انتظار حذف و Snapshot تازه را برای اعضای باقی‌مانده ارسال می‌کند. سپس `IdentityLifecycleListener` هویت Connection را در بلوک `finally` باطل می‌کند.

اگر Lobby قبلاً `STARTED` شده باشد، عضویت هنگام قطع فوری حذف نمی‌شود؛ مهلت بازگشت، پایان خودکار نوبت و شکست اتصال مطابق نقشه راه در مرحله ۱۶ تصمیم‌گیری و پیاده‌سازی می‌شوند.

## نتیجه آزمون

- ۳۱۷ تست JUnit موفق.
- ۶۷ سناریوی `BaselineRegressionHarness` موفق.
- تست‌ها ایجاد و Join، ظرفیت هم‌زمان، نام تکراری، عضویت یکتا، انتقال Host، Ready، تغییر مپ، تمام شروط Start، خطاهای مجوز، Disconnect، JSON و TCP واقعی را پوشش می‌دهند.
- تست معماری وابستگی DTOهای Lobby به مدل دامنه و وابستگی Aggregate Lobby به Socket را ممنوع می‌کند.
