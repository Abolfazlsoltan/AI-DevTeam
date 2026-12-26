# راهنمای اتصال سرویس‌ها

AI DevTeam برای حساب GitHub از OAuth Device Flow استفاده می‌کند. اتصال مدل به OpenRouter با کلید API اختصاصی انجام می‌شود؛ کلید فقط در فضای امن دستگاه رمزگذاری می‌شود یا به‌عنوان Secret در GitHub Actions قرار می‌گیرد.

## پیکربندی GitHub OAuth برای APK

1. در [Developer Settings](https://github.com/settings/developers) یک OAuth App برای AI DevTeam بساز.
2. Device Flow را در تنظیمات همان اپ فعال کن.
3. مقدار Client ID را در مخزن از مسیر **Settings → Secrets and variables → Actions → Variables** با نام `GH_OAUTH_CLIENT_ID` ثبت کن.
4. Workflow اندروید این مقدار را هنگام ساخت APK به BuildConfig تزریق می‌کند؛ Client Secret و توکن کاربر هرگز داخل APK یا مخزن قرار نمی‌گیرند.
5. برنامه scope `repo` را درخواست می‌کند. طبق مستندات GitHub همین scope برای اجرای Workflow با OAuth App کافی است؛ scope اضافی `workflow` درخواست نمی‌شود.

پس از ارتقای برنامه، اتصال قبلی GitHub را قطع و دوباره برقرار کن تا مجوز `workflow` هم صادر شود.

## OpenRouter در اپلیکیشن

1. در [صفحه کلیدهای OpenRouter](https://openrouter.ai/keys) یک API Key بساز.
2. در برنامه به «افزونه‌ها و تنظیمات» برو و کلید را در بخش OpenRouter ثبت کن.
3. کلید با AES-GCM و Android Keystore فقط روی دستگاه رمزگذاری و ذخیره می‌شود.
4. کتابخانه مدل‌ها فقط مدل‌های رایگان `:free` و مسیریاب خودکار `openrouter/free` را نمایش می‌دهد. سهمیه و توانایی ابزارخوانی مدل‌ها تضمین دائمی ندارد.

## OpenRouter برای عامل‌های خودکار GitHub

در مخزن AI-DevTeam از مسیر **Settings → Secrets and variables → Actions** این موارد را تنظیم کن:

- Secret به نام `OPENROUTER_API_KEY`: کلید اجرای مدل در Workflow.
- Secret به نام `AI_DEVTEAM_GITHUB_TOKEN`: Fine-grained token با دسترسی محدود به مخزن‌های مقصد و مجوز Contents، Issues و Pull requests.
- Variable به نام `OPENHANDS_MODEL`: شناسه مدل ابزارپذیر با قالب `openrouter/provider/model-id`.

این سه مورد برای GitHub Actions هستند و داخل برنامه اندروید قرار نمی‌گیرند.

## امنیت

- توکن GitHub در Android Keystore رمزگذاری می‌شود.
- کلید OpenRouter در Android Keystore رمزگذاری می‌شود.
- کلیدهای Actions فقط در GitHub Secrets می‌مانند.
- فایل‌های محرمانه پروژه به مدل یا sandbox ارسال نمی‌شوند مگر آنکه خود پروژه آن‌ها را به‌عنوان ورودی غیرمحرمانه و صریحاً انتخاب کرده باشد.
