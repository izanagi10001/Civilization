# ارتباط بلادرنگ UDP فاز سوم — مرحله ۸

وضعیت: تکمیل‌شده روی شاخه `codex/phase3-multiplayer`.

## نتیجه

- `UdpServer` و `UdpClient` با `DatagramSocket` خام و بدون فریم‌ورک شبکه پیاده‌سازی شدند.
- UDP فقط شش Payload غیرحیاتی دارد: Ping، Pong، Heartbeat، Heartbeat Acknowledgement، Cursor Update و Cursor Broadcast.
- رابط sealed به نام `RealtimeMessage` اجازه نمی‌دهد Actionهای حیاتی TCP وارد API ارسال UDP شوند.
- همهٔ Datagramها همان Envelope نسخه‌دار JSON را با شناسه یکتا و زمان UTC استفاده می‌کنند.
- `RealtimeDatagramCodec` فقط UTF-8 معتبر، JSON معتبر، Payload بلادرنگ و بسته‌های حداکثر ۱۲۰۰ بایت را می‌پذیرد.
- سقف پیش‌فرض ۱۲۰۰ بایت احتمال Fragment شدن IP را برای پیام‌های کوچک بلادرنگ کاهش می‌دهد.
- بستهٔ گم‌شده، تکراری، خراب، بیش‌ازحد بزرگ یا دارای نوع نامعتبر هیچ وضعیت حیاتی بازی را تغییر نمی‌دهد.

## مسیر سرور

```text
DatagramSocket
    |
    v
udp-server-listener
    |
    +-- size / UTF-8 / JSON / realtime-type validation
    +-- PING_REQUEST -> correlated PONG_RESPONSE
    +-- HEARTBEAT_SIGNAL -> peer registration + acknowledgement
    +-- CURSOR_UPDATE_SIGNAL -> best-effort relay to active peers
    |
    v
ConcurrentHashMap<InetSocketAddress, UdpPeerInfo>
```

هر Endpoint تنها پس از Heartbeat معتبر به Peer فعال تبدیل می‌شود. شناسهٔ Peer را سرور می‌سازد و کلاینت نمی‌تواند آن را انتخاب کند. Peer بدون Heartbeat پس از Timeout حذف می‌شود. این شناسه فعلاً فقط هویت موقت Transport است؛ اتصال آن به هویت احرازشدهٔ TCP در مرحلهٔ ۹ انجام می‌شود.

## مسیر کلاینت

```text
UI / controller
    |
    +-- ping()
    +-- updateCursor(x, y)
    v
bounded best-effort queue
    |
    v
udp-client-sender ---- periodic heartbeat

udp-client-listener
    |
    +-- heartbeat acknowledgement
    +-- correlated pong and round-trip measurement
    +-- remote cursor broadcast
    v
UdpClientEventListener
```

ارسال و دریافت هر دو خارج از Swing EDT هستند. Cursorهای قدیمیِ منتظر در صف با مقدار تازه جایگزین می‌شوند؛ چون در این قابلیت آخرین مکان مهم است، نه تحویل همهٔ مکان‌های میانی. Queue محدود است و هیچ فراخوانی UI برای خالی‌شدن آن منتظر نمی‌ماند.

## مرز حیاتی TCP و UDP

موارد زیر همچنان منحصراً TCP هستند:

- حرکت یونیت و ساخت‌وساز؛
- نبرد و تاس؛
- پایان نوبت؛
- Trade و Diplomacy؛
- Chat متنی؛
- Ready، Lobby و شروع مسابقه؛
- Snapshot معتبر و نتیجهٔ نهایی هر تغییر.

حتی اگر JSON معتبر یک `ActionRequest` داخل Datagram قرار بگیرد، Codec آن را با `NON_REALTIME_PAYLOAD` رد می‌کند. UDP هیچ نسخه‌ای از `GameState` یا Snapshot نهایی را نگه نمی‌دارد.

## تحمل خطا و چرخهٔ عمر

- Packet خراب فقط گزارش و دور انداخته می‌شود و Listener سرور زنده می‌ماند.
- Cursor پیش از Heartbeat پذیرفته نمی‌شود.
- Pong فقط وقتی معیار Ping تولید می‌کند که Correlation آن با درخواست درحال‌انتظار یکسان باشد.
- بستن کلاینت Socket و هر دو Worker را خاتمه می‌دهد.
- بستن سرور Listener را متوقف، Socket را آزاد و Registry موقت Peerها را پاک می‌کند.
- Failure این مسیر اختیاری نباید اتصال TCP یا منطق مسابقه را متوقف کند.

## پوشش آزمون

- Round-trip پیام‌های بلادرنگ به شکل JSON و UTF-8؛
- رد Action حیاتی در Codec مربوط به UDP؛
- رد UTF-8 خراب و Datagram بزرگ‌تر از حد؛
- Correlation صحیح Ping و Pong؛
- ادامهٔ کار سرور پس از Packet خراب؛
- ثبت دو Peer با Heartbeat و Relay نشانگر فقط برای Peer دیگر؛
- رد Cursor ثبت‌نشده و Action حیاتی؛
- انقضای Peer بدون توقف Listener؛
- Heartbeat خودکار کلاینت، اندازه‌گیری Ping و خاموشی هر دو Worker؛
- موفقیت ۲۹۶ تست Gradle بدون شکست و موفقیت ۶۷ سناریوی رگرسیون مستقل.

مرحلهٔ ۹ هویت UDP را به اتصال احرازشدهٔ TCP متصل می‌کند و مالکیت، نوبت، AP، منابع و مجوز هر درخواست حیاتی را پیش از Mutation در سرور اعتبارسنجی خواهد کرد.
