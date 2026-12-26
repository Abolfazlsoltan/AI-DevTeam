# AI DevTeam

**مرکز فرماندهی اندرویدی برای تیم‌های چندعاملی و توسعه خودکار مخزن‌های GitHub**

AI DevTeam یک اپلیکیشن بومی Android با Kotlin و Jetpack Compose است. اپ برای گفت‌وگو، مدیریت فضای کار، انتخاب مدل، اجرای تحلیل چندمتخصصی و کنترل گردش‌کار توسعه خودکار استفاده می‌شود.

نسخه فعلی دو مسیر مجزا دارد:
- **داخل گوشی:** چت، مدل‌های رایگان OpenRouter، مدل محلی Qwen/LiteRT-LM و Workspace امن.
- **توسعه خودکار مخزن‌ها:** GitHub Actions + OpenHands SDK + Docker sandbox؛ عامل‌ها Issue انتخاب می‌کنند، کد را تغییر می‌دهند، تست می‌گیرند و Pull Request برای بازبینی می‌سازند.

AI DevTeam یک مدل هوش مصنوعی اختصاصی نیست؛ از مدل‌های متصل‌شده برای استدلال و تولید کد استفاده می‌کند.

## وضعیت فعلی

- رابط فارسی و راست‌چین با Jetpack Compose و Material 3.
- اتصال GitHub از OAuth Device Flow، با ذخیره توکن در Android Keystore.
- اتصال OpenRouter با API Key شخصی و ذخیره رمزگذاری‌شده در Android Keystore.
- نمایش مدل‌های OpenRouter با شناسه `:free` و مسیریاب خودکار `openrouter/free`؛ مدل‌های پولی در کتابخانه رایگان نمایش داده نمی‌شوند.
- مدل محلی Qwen3 0.6B INT4 با LiteRT-LM؛ دانلود اختیاری و اجرای آفلاین.
- مدیر پروژه و متخصصان موازی برای معماری، برنامه‌ریزی، توسعه و بررسی.
- Workspace رمزگذاری‌شده با تاریخچه نسخه، پیشنهاد تغییر فایل و کنترل ریسک.
- اتصال GitHub برای ساخت branch و Pull Request و دریافت نتیجه GitHub Actions.
- داشبورد «توسعه خودکار» برای شروع عامل‌ها روی مخزن‌های متصل.
- OpenHands Software Agent SDK و Agent Server در Docker sandbox برای اجرای واقعی ابزارهای توسعه.
- زمان‌بندی GitHub Actions هر ۱۲ ساعت، به‌علاوه اجرای دستی از اپ.
- عامل‌ها Pull Request ایجاد می‌کنند؛ ادغام خودکار و انتشار مستقیم روی شاخه اصلی غیرفعال است.
- گردش CI برای تست و ساخت APK، امضای دائمی Release و به‌روزرسانی درون‌برنامه‌ای.

## فناوری‌ها

- Kotlin، Jetpack Compose و Material 3
- Android Gradle Plugin 9.0، Gradle Wrapper و JDK 17
- OkHttp و Kotlin Coroutines
- OpenRouter OpenAI-compatible Chat Completions API
- LiteRT-LM Android برای مدل محلی
- Android Keystore + AES/GCM برای اعتبارنامه‌های دستگاه
- GitHub REST API و GitHub Actions
- OpenHands SDK، Agent Server و DockerWorkspace در Runnerهای GitHub
- Python 3.12 برای orchestration و انتشار patch

## اتصال OpenRouter

1. در [صفحه کلیدهای OpenRouter](https://openrouter.ai/keys) یک API Key بساز.
2. در برنامه به «افزونه‌ها و تنظیمات» برو.
3. کلید را در بخش OpenRouter وارد و ذخیره کن.
4. در «کتابخانه مدل‌ها» مدل‌های رایگان را انتخاب کن؛ گزینه انتخاب خودکار `openrouter/free` نیز وجود دارد.

برنامه فقط شناسه‌های دارای پسوند `:free` و مسیریاب خودکار `openrouter/free` را می‌پذیرد. برخی مدل‌های با قیمت صفر ممکن است همچنان به اعتبار حساب یا شرایط خاص ارائه‌دهنده نیاز داشته باشند. سهمیه و فهرست مدل‌های رایگان ثابت نیست و ممکن است تغییر کند. برنامه fallback پولی یا خرید اعتبار خودکار ندارد.

کلید OpenRouter در APK یا مخزن قرار نمی‌گیرد و با AES/GCM و Android Keystore روی دستگاه ذخیره می‌شود.

## مدل‌ها و هزینه اجرا

کتابخانه مدل‌های آنلاین از `https://openrouter.ai/api/v1/models` فهرست مدل‌ها را دریافت می‌کند و درخواست‌ها به `/chat/completions` ارسال می‌شوند.

مدل‌های قابل استفاده:
- **OpenRouter Free:** مدل‌های رایگان انتخاب‌شده توسط کاربر؛ محدودیت نرخ و سهمیه وابسته به سرویس‌دهنده است.
- **Qwen محلی:** فقط پس از دانلود و نصب مدل روی دستگاه فعال می‌شود.
- **OpenHands:** در اجرای خودکار GitHub از مدل انتخاب‌شده در متغیر `OPENHANDS_MODEL` استفاده می‌کند. مدل باید Tool/Function Calling را پشتیبانی کند.

رایگان‌بودن کد یا وزن مدل به معنی رایگان‌بودن اجرای ابری آن نیست. برای عامل‌های خودکار، OpenHands و GitHub Actions خودِ چارچوب‌های اجرا هستند؛ هزینه/سهمیه مدل و Runner همچنان تابع ارائه‌دهنده و حساب GitHub است.

## اجرای پروژه اندروید

پروژه را در Android Studio باز کن و Gradle Sync را انجام بده.

نیازمندی‌ها:
- JDK 17
- Android SDK 37
- حداقل Android 8.0 (API 26)

ساخت و تست:

```bash
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

در ویندوز از `gradlew.bat` استفاده کن.

خروجی آزمایشی:

```
app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions با هر push به `main` و هر Pull Request، تست‌ها و APK آزمایشی را می‌سازد. انتشار Release امضاشده به تنظیم کلید امضای دائمی در GitHub Secrets وابسته است. راهنما در [docs/ANDROID_RELEASES.md](docs/ANDROID_RELEASES.md) قرار دارد.

## مسیرهای اجرایی فعلی مدل

- چت از یک مدل OpenRouter انتخاب‌شده استفاده می‌کند.
- تحلیل چندمتخصصی Workspace از AgentOrchestrator استفاده می‌کند؛ مدیر وظایف را تقسیم می‌کند، متخصصان منتخب موازی کار می‌کنند و گزارش نهایی تلفیق می‌شود.
- مسیریاب داخلی فقط OpenRouter و موتور محلی نصب‌شده را می‌شناسد.
- هیچ اتصال Inference Provider یا OAuth مربوط به Hugging Face در اپ وجود ندارد.
- فایل مدل آفلاین Qwen از یک مخزن عمومی وزن مدل دانلود می‌شود؛ این صرفاً دریافت فایل وزن است و به معنی استفاده از سرویس Inference یا نیاز به حساب Hugging Face نیست.

## فضای کاری و توسعه فایل‌ها

- فضای کاری مستقل برای هر پروژه در حافظه خصوصی برنامه.
- پایگاه محلی با AtomicFile و رمزگذاری AES-256/GCM با کلید مستقل در Android Keystore.
- ساخت، ویرایش و خواندن فایل‌های متنی.
- تاریخچه نسخه و امکان بازیابی نسخه قبلی هر فایل.
- تبدیل خروجی متخصص برنامه‌نویس به بسته تغییرات واقعی (create/update/delete).
- اعمال تغییرات کم‌ریسک و صف تأیید برای تغییرات مهم.
- رد مسیرهای خارج از ریشه، فایل‌های محرمانه و پیشنهادهای منسوخ.
- واردکردن و خروجی گرفتن ZIP از طریق Android Storage Access Framework، با کنترل ZIP Slip، حجم و تعداد فایل.
- اعتبارسنجی ایستا برای پروژه‌های Android/Gradle، Python و Node.js؛ این اعتبارسنجی جایگزین build واقعی نیست.

## مدل آفلاین

- دانلود اختیاری Qwen3 0.6B INT4 با LiteRT-LM Android.
- دانلود جریانی و قابل لغو؛ فایل ناقص به‌عنوان مدل نصب‌شده ثبت نمی‌شود.
- نگهداری مدل در فضای خصوصی برنامه، خارج از APK.
- موتور مشترک با executor تک‌نخی؛ GPU ابتدا امتحان می‌شود و در صورت شکست راه‌اندازی، CPU بررسی می‌شود.
- مدل محلی در ارکستراسیون متخصصان قابل انتخاب است.
- اندازه فایل مدل، RAM لازم برای inference نیست؛ اجرای محلی به RAM آزاد، GPU و وضعیت حرارتی گوشی وابسته است.

## GitHub و چرخه CI داخل اپ

اتصال GitHub اختیاری است. برنامه با OAuth Device Flow وارد می‌شود و توکن را با Android Keystore رمزگذاری می‌کند.

مجوزهای پیشنهادی برای اتصال درون‌برنامه‌ای:
- **Contents:** Read and write
- **Pull requests:** Read and write
- **Actions:** دسترسی لازم برای بررسی وضعیت CI؛ OAuth Device Flow از scope موجود `repo` برای dispatch استفاده می‌کند و scope اضافی درخواست نمی‌شود.
- **Metadata:** Read-only

پس از اتصال، اپ می‌تواند فایل‌های غیرمحرمانه Workspace را روی شاخه جدید منتشر کند، Pull Request بسازد و وضعیت GitHub Actions را بررسی کند. برنامه Pull Request را خودکار merge نمی‌کند.

## سازمان توسعه خودکار OpenHands

AI DevTeam یک مسیر جداگانه برای اجرای عامل‌های برنامه‌نویس دارد. اپ اندروید مرکز کنترل است؛ GitHub Actions زمان‌بندی و توزیع کار را انجام می‌دهد؛ OpenHands عامل را در Docker sandbox موقت اجرا می‌کند.

مخزن‌های اولیه در `automation/repositories.json` ثبت شده‌اند:

- `Abolfazlsoltan/polyforge`
- `Abolfazlsoltan/MarketPilot-Lab` (خصوصی)
- `Abolfazlsoltan/AI` (NavaAI)

هر مخزن workspace و Issueهای خودش را دارد. NavaAI و AI DevTeam به یک اپلیکیشن واحد تبدیل نمی‌شوند؛ فقط از همان سازمان توسعه خودکار استفاده می‌کنند. قواعد اختصاصی هر مخزن در فایل تنظیمات ثبت شده‌اند.

### آنچه عامل‌ها در اختیار دارند

- مرور و جست‌وجوی کد، README، CONTRIBUTING، AGENTS و Issues
- Terminal و File Editor در Docker sandbox
- BrowserToolSet برای مرور مستندات عمومی
- TaskToolSet برای واگذاری کار به متخصصان
- اجرای تست، build و lintهای مخزن
- ساخت patch، Branch و Pull Request

### تنظیم یک‌باره GitHub Actions

در مخزن **AI-DevTeam** به **Settings → Secrets and variables → Actions** برو.

دو Secret ایجاد کن:

1. `OPENROUTER_API_KEY`: کلید اجرای مدل در OpenRouter.
2. `AI_DEVTEAM_GITHUB_TOKEN`: Fine-grained Personal Access Token با دسترسی فقط به سه مخزن فعال و مجوزهای:
   - Metadata: Read-only
   - Contents: Read and write
   - Issues: Read and write
   - Pull requests: Read and write

به‌صورت پیش‌فرض از مسیریاب رایگان `openrouter/openrouter/free` استفاده می‌شود که مدل‌های دارای قابلیت‌های لازم مانند Tool Calling را فیلتر می‌کند. در صورت تمایل می‌توانی یک Variable اختیاری به نام `OPENHANDS_MODEL` با شناسه مدل سازگار با قالب `openrouter/provider/model-id` تنظیم کنی.

توکن GitHub در Runner میزبان برای خواندن آرشیو خصوصی، مدیریت Issue و انتشار Pull Request استفاده می‌شود؛ به محیط Terminal یا Browser عامل منتقل نمی‌شود. پیش از انتقال آرشیو، مسیرهای محرمانه و فایل‌های دارای الگوهای شناخته‌شدهٔ کلید/توکن حذف می‌شوند. مخزن خصوصی MarketPilot-Lab هم از همین مسیر با انتقال آرشیو پاک‌سازی‌شده به Docker sandbox پشتیبانی می‌شود.

### شروع کار

- زمان‌بندی خودکار: هر ۱۲ ساعت.
- اجرای دستی: اپ → «توسعه خودکار» یا GitHub Actions → **Autonomous Multi-Agent Development**.
- خالی گذاشتن نام مخزن یعنی بررسی تمام مخزن‌های فعال.
- واردکردن نام یک مخزن یعنی اجرای فقط همان مخزن.
- واردکردن دستور ویژه باعث ثبت آن به‌عنوان Issue و سپس اجرای عامل می‌شود.
- عامل در هر اجرا روی یک Issue کار می‌کند و Pull Request برای بررسی ایجاد می‌کند.
- وضعیت Issueها با برچسب‌های `ai-devteam-in-progress`، `ai-devteam-pr-open` و `ai-devteam-needs-human` ثبت می‌شود تا عامل‌ها روی کار تکراری گیر نکنند.
- پس از ساخت PR، Issue تا زمان ادغام از صف انتخاب خارج می‌شود؛ عبارت `Closes #...` آن را پس از ادغام می‌بندد و اجرای بعدی به Issue بعدی می‌رود.
- اگر عامل بدون تغییر تمام شود یا اجرا شکست بخورد، Issue برای بررسی انسانی علامت‌گذاری می‌شود. برای تلاش مجدد، پس از رفع مانع برچسب `ai-devteam-needs-human` را از Issue بردار.

این سامانه ۲۴ساعته و نامحدود نیست: GitHub Actions از سهمیه Runner حساب استفاده می‌کند، مدل‌های رایگان OpenRouter سقف و محدودیت دارند و زمان‌بندی GitHub ممکن است با تأخیر آغاز شود. اگر مدل ابزارخوانی را پشتیبانی نکند، اجرای عامل با خطا متوقف می‌شود و به مدل پولی سوئیچ نمی‌کند.

جزئیات کامل در [docs/AI_DEVTEAM_AUTOMATION.md](docs/AI_DEVTEAM_AUTOMATION.md) است.

## انتشار و به‌روزرسانی درون‌برنامه‌ای

برنامه نسخه منتشرشده را بررسی می‌کند. APK با manifest دارای SHA-256 و گواهی امضای نسخه اعتبارسنجی می‌شود و نصب‌کننده رسمی Android برای جایگزینی درجا باز می‌شود؛ تأیید نهایی نصب با کاربر است. کلید امضای Release باید ثابت بماند تا نسخه جدید روی نسخه قبلی نصب شود.

## تست و محدودیت‌های فعلی

- CI تست‌های JVM و APK آزمایشی را می‌سازد.
- تست روی دستگاه فیزیکی، بررسی عملکرد مدل محلی، و تست End-to-End OAuth/GitHub همچنان لازم است.
- اجرای پروژه کاربر به workflow متناسب با همان مخزن وابسته است.
- عامل‌های OpenHands در sandbox موقت و جداگانه اجرا می‌شوند؛ حافظه بلندمدت بین اجراها از Issues، README، فایل‌های راهنما و گزارش‌های Pull Request بازیابی می‌شود.
- هر تغییر خودکار نیازمند بررسی Pull Request است؛ ادغام و انتشار نهایی خودکار نیست.

## امنیت

- هیچ API Key، توکن GitHub یا کلید امضای خصوصی نباید در سورس کد commit شود.
- کلید OpenRouter و توکن GitHub داخل Android با Android Keystore و AES/GCM ذخیره می‌شوند.
- Secretهای Actions در GitHub نگهداری می‌شوند و به کد برنامه یا محیط ترمینال عامل تزریق نمی‌شوند.
- فایل‌های حساس، کلیدهای خصوصی، keystoreها و فایل‌های پیکربندی محرمانه نباید به مدل، آرشیو عمومی یا Pull Request منتقل شوند.
- عامل هیچ‌گاه مجاز به merge کردن Pull Request یا نوشتن مستقیم روی شاخه اصلی نیست.
