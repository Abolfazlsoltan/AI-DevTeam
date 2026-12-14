# اتصال افزونه‌ها

اتصال سرویس‌ها در خود برنامه از OAuth Device Flow استفاده می‌کند. کاربر فقط روی «اتصال» می‌زند، مجوز را در وب‌سایت رسمی تأیید می‌کند و برنامه توکن را دریافت و در Android Keystore رمزگذاری می‌کند. هیچ‌کس لازم نیست Personal Access Token یا API Key را داخل برنامه کپی کند.

## پیکربندی یک‌باره برای سازنده برنامه

شناسه‌های OAuth محرمانه نیستند، اما باید متعلق به اپلیکیشن AI DevTeam باشند. آن‌ها را در مخزن GitHub از مسیر **Settings → Secrets and variables → Actions → Variables** با این نام‌ها اضافه کنید:

- `HUGGINGFACE_OAUTH_CLIENT_ID`
- `GITHUB_OAUTH_CLIENT_ID`

Workflow این دو مقدار را هنگام ساخت APK به BuildConfig تزریق می‌کند. هیچ Client Secret یا توکن کاربر نباید در APK یا کد منبع قرار بگیرد.

### Hugging Face

1. در [تنظیمات OAuth Hugging Face](https://huggingface.co/settings/applications) یک OAuth App عمومی بسازید.
2. اپ را بدون Client Secret تنظیم کنید.
3. شناسه Client ID را در متغیر `HUGGINGFACE_OAUTH_CLIENT_ID` قرار دهید.
4. برنامه از Device Flow با scopeهای `openid profile inference-api` استفاده می‌کند.

### GitHub

1. در [Developer Settings](https://github.com/settings/developers) یک OAuth App برای AI DevTeam بسازید.
2. Device Flow را در تنظیمات همان اپ فعال کنید.
3. Client ID را در متغیر `GITHUB_OAUTH_CLIENT_ID` قرار دهید.
4. برنامه هنگام اتصال scope `repo` درخواست می‌کند تا بتواند در مخزن انتخاب‌شده شاخه و Pull Request بسازد و وضعیت CI را بخواند.

بعد از ثبت متغیرها، یک commit جدید روی `main` بزنید یا workflow را اجرا کنید تا APK بعدی با شناسه‌های OAuth ساخته شود.

## رفتار برنامه

- توکن‌های دریافتی در فضای خصوصی برنامه و با Android Keystore رمزگذاری می‌شوند.
- Hugging Face فقط برای مدل‌های آنلاین لازم است.
- GitHub فقط زمانی استفاده می‌شود که کاربر انتشار/بررسی مخزن را از فضای کار شروع کند.
- تأیید نصب نسخه جدید همچنان از طریق نصب‌کننده رسمی Android انجام می‌شود.
