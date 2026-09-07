# ارسال غیرهمزمان کلاینت فاز سوم — مرحله ۶

وضعیت: تکمیل‌شده روی شاخه `codex/phase3-multiplayer`.

## نتیجه

- `TcpClient.start` فقط Worker را ایجاد می‌کند؛ Connect و Socket I/O روی Caller انجام نمی‌شوند.
- `TcpClient.send` فقط یک `offer` غیرمسدودکننده روی صف bounded انجام می‌دهد.
- JSON Encode و نوشتن Frame منحصراً روی Thread با نام `tcp-client-outbound` اجرا می‌شوند.
- پرشدن صف، Startنشدن، Close یا Failure با `SendStatus` دقیق به Controller برمی‌گردند.
- `RemoteActionController` فقط `ActionRequest` می‌سازد و به قرارداد `ClientMessageSender` تحویل می‌دهد؛ Socket و Gson را نمی‌شناسد.
- Listener زیرساخت شبکه به Swing وابسته نیست و Exception آن Worker را خراب نمی‌کند.
- اجرای آفلاین، `Main` و مسیر Save هیچ تغییری نکرده‌اند.

## مسیر ارسال

```text
Swing EDT / UI action
        |
        v
RemoteActionController
        |
        v
ClientMessageSender.send
        |
        +-- ArrayBlockingQueue.offer
        +-- immediate SendReceipt

tcp-client-outbound thread
        |
        +-- take queued envelope
        +-- Gson encode
        +-- length-prefixed UTF-8 frame
        +-- Socket write + flush
```

هیچ بخش از مسیر `submit -> send -> SendReceipt` منتظر Connect، Encode، Flush یا پاسخ سرور نمی‌ماند. قفل lifecycle فقط برای خواندن state و `offer` کوتاه نگه داشته می‌شود و هیچ I/O زیر آن اجرا نمی‌شود.

## State machine

```text
NEW -> CONNECTING -> CONNECTED -> CLOSING -> CLOSED
          |             |
          +-------------+-----> FAILED
```

هر نمونه فقط یک‌بار Start می‌شود. `close` چندباره امن است، صف ارسال‌نشده را پاک می‌کند، Socket را می‌بندد و Worker را Interrupt می‌کند. `awaitConnected` و `awaitTermination` فقط برای Bootstrap، تست و خاموشی کنترل‌شده هستند و نباید روی Swing EDT فراخوانی شوند.

خرابی Connect با `CONNECT_FAILED`، خرابی Encode/Write با `WRITE_FAILED` و خرابی داخلی Worker با `WORKER_FAILED` منتشر می‌شود. پس از Failure درخواست تازه Queue نمی‌شود و `SendStatus.FAILED` برمی‌گردد.

## Backpressure

صف پیش‌فرض ۲۵۶ پیام ظرفیت دارد و قابل تنظیم است. وقتی Producer سریع‌تر از شبکه باشد، پیام جدید با `QUEUE_FULL` رد می‌شود؛ Caller متوقف نمی‌شود و UI می‌تواند دلیل را نمایش دهد. این رفتار از رشد نامحدود حافظه هنگام قطع یا کندی شبکه جلوگیری می‌کند.

## مرز معماری

- `client.controller` فقط به Interface ارسال و DTOهای پروتکل وابسته است.
- Gson فقط در `protocol.json` باقی مانده است.
- Socket فقط در `client.network` استفاده می‌شود.
- هیچ کلاس `client.network` به Swing، مدل بازی، Save آفلاین یا سرور وابسته نیست.
- Callbackهای شبکه مستقیماً UI را تغییر نمی‌دهند؛ Adapter مربوط به EDT در مرحله ۷ اضافه می‌شود.

## پوشش آزمون

- ارسال دو Action از Swing EDT و دریافت ترتیبی آن‌ها روی سرور loopback.
- اثبات اجرای Encode/Write و Callback ارسال روی `tcp-client-outbound` و نه EDT.
- وضعیت دقیق ارسال پیش از Start و پس از Close.
- پرشدن قطعی صف تک‌ظرفیتی بدون Blockشدن Caller.
- Failure اتصال به Port بسته و رد درخواست‌های بعدی.
- ساخت Envelope توسط Controller بدون شناخت Socket.
- تست معماری ممنوعیت Swing در شبکه و Socket در Controller.

مرحله ۶ عمداً پاسخ‌های سرور را نمی‌خواند. مرحله ۷ Reader Thread، Decode ورودی، Event stream و تحویل امن State موقت به Swing EDT را روی همین lifecycle اضافه می‌کند.
