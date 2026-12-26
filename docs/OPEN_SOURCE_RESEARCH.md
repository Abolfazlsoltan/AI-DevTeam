# بررسی پروژه‌های متن‌باز و تصمیم‌های معماری AI DevTeam

تاریخ بررسی: ۱۵ دسامبر ۲۰۲۶

این سند نتیجه بررسی مخازن عمومی GitHub و مستندات رسمی مرتبط است. هدف، برداشتن الگوهای قابل استفاده برای یک اپلیکیشن بومی Android است؛ نه انتقال یک پروژه دسکتاپ یا سرور کامل به گوشی.

## جمع‌بندی معماری

الگوی مشترک پروژه‌های موفق این است که رابط کاربری مستقیماً به پیاده‌سازی یک ارائه‌دهنده وابسته نیست. برنامه یک قرارداد مشترک برای «فهرست مدل‌ها» و «تولید پاسخ» دارد و هر ارائه‌دهنده آن قرارداد را اجرا می‌کند. این جداسازی باعث می‌شود اضافه کردن یک سرویس جدید، تغییر کل رابط یا ارکستراتور را لازم نداشته باشد.

برای AI DevTeam این معماری به شکل زیر اجرا شده است:

- Hugging Face Inference Provider و OAuth آن از اپ حذف شده‌اند؛ فایل مدل محلی Qwen همچنان از مخزن عمومی وزن مدل قابل دریافت است و هیچ حساب Inference لازم ندارد.
- OpenRouter از API سازگار با OpenAI استفاده می‌کند.
- فهرست مدل‌های OpenRouter فقط شناسه‌های دارای پسوند `:free` و مدل مسیریاب `openrouter/free` را نشان می‌دهد.
- OpenRouter و موتور محلی به یک درگاه داخلی مدل متصل‌اند؛ در صورت شکست یک گزینه، گزینه‌های منتخب بعدی بررسی می‌شوند.
- خطاهای احراز هویت، اعتبار، محدودیت نرخ و خطاهای سرور از هم جدا می‌شوند و برای خطاهای موقت وقفه کوتاه در نظر گرفته می‌شود.
- کلید OpenRouter در Android Keystore و رمزنگاری AES/GCM ذخیره می‌شود؛ کلید در APK یا مخزن قرار نمی‌گیرد.
- موتور محلی Qwen/LiteRT-LM به‌عنوان مسیر مستقل باقی می‌ماند.

این ساختار یک gateway کوچک و درون‌دستگاهی است؛ LiteLLM کامل یا سرور شخصی برای چت اندروید لازم نیست. توسعه خودکار مخزن‌ها از OpenHands SDK و DockerWorkspace در Runnerهای GitHub Actions استفاده می‌کند.

## مخازن بررسی‌شده

| پروژه | تمرکز و الگوی فنی | چیزی که برای AI DevTeam مفید بود |
|---|---|---|
| [Maid](https://github.com/Mobile-Artificial-Intelligence/maid) | کلاینت موبایل Android با اجرای محلی llama.cpp و چند ارائه‌دهنده ابری؛ کد با مجوز MIT | رجیستری ارائه‌دهنده‌ها، قرارداد مشترک کلاینت، تنظیمات مستقل هر سرویس و امکان استفاده از API سازگار با OpenAI |
| [LiteLLM](https://github.com/BerriAI/litellm) | درگاه/روتر چندارائه‌دهنده با انتخاب مدل، محدودیت هم‌زمانی، تلاش مجدد، fallback و cooldown | دسته‌بندی خطا بر اساس HTTP status و Retry-After، کنار گذاشتن موقت ارائه‌دهنده ناسالم و fallback فقط میان مدل‌های انتخاب‌شدهٔ OpenRouter رایگان و مدل محلی |
| [Open WebUI](https://github.com/open-webui/open-webui) | رابط یکپارچه برای مدل‌های محلی و سرویس‌های سازگار با OpenAI | جداسازی آدرس endpoint، کلید API و فهرست مدل از رابط چت؛ کشف مدل از endpoint |
| [LibreChat](https://github.com/LibreChat-AI/LibreChat) | رابط چندارائه‌دهنده با endpointهای سفارشی | پیکربندی endpointهای سازگار با OpenAI برای OpenRouter و سایر سرویس‌ها |
| [Jan](https://github.com/janhq/jan) | برنامه محلی و آفلاین، مدیریت مدل و افزونه‌ها؛ مجوز Apache-2.0 | جداسازی مدل از موتور اجرا و ثبت مرکزی مدل‌ها |
| [llama.cpp](https://github.com/ggml-org/llama.cpp) | موتور native برای اجرای مدل‌های GGUF روی CPU/GPU؛ مجوز MIT | اصل اجرای محلی و امکان استفاده از مدل‌های کم‌حجم و quantized؛ برای این نسخه LiteRT-LM فعلی حفظ شده تا NDK و موتور دوم به APK تحمیل نشود |
| [Hugging Face smolagents](https://github.com/huggingface/smolagents) | چارچوب عامل‌ها با مدیر و متخصصان؛ مجوز Apache-2.0 | تفکیک نقش‌ها، واگذاری کارهای مستقل و امکان انتخاب مدل‌های متفاوت برای عامل‌ها |
| [OpenHands](https://github.com/All-Hands-AI/OpenHands) | عامل توسعه نرم‌افزار با backendهای مختلف و مرزهای اجرای ابزار | جداسازی backend عامل از جریان کار و محدود کردن دسترسی نوشتن؛ در AI DevTeam، تغییر فایل همچنان از مسیر WorkspaceStore و سیاست تأیید عبور می‌کند |

### نکته مجوز

- Maid و llama.cpp تحت MIT معرفی شده‌اند؛ Jan و smolagents از Apache-2.0 استفاده می‌کنند.
- مجوز فعلی Open WebUI مجوز اختصاصی خود پروژه است و شرط‌هایی درباره برندینگ دارد؛ به همین دلیل از آن فقط به‌عنوان مرجع معماری استفاده شده و کد/برند آن وارد برنامه نشده است.
- LiteLLM و OpenHands مخازن بزرگی با اجزای متعدد و وابستگی‌های سروری‌اند؛ انتقال مستقیم آن‌ها به Android مناسب نیست.
- این پیاده‌سازی یک بازنویسی Kotlin بر اساس الگوهای معماری مستندشده است، نه کپی‌کردن فایل‌های پروژه‌های دیگر. برای هر انتقال آینده باید فایل، مجوز و noticeهای همان وابستگی جداگانه بررسی شوند.

## چرا OpenRouter برای اولین اتصال جدید انتخاب شد؟

OpenRouter یک endpoint سازگار با OpenAI دارد و چند مدل را از طریق یک کلید و API واحد قابل فراخوانی می‌کند. بخش رایگان آن، با این حال، «نامحدود» نیست.

قواعد محافظتی پیاده‌سازی‌شده:

1. شناسه‌های مدل باید دقیقاً `:free` داشته باشند یا مدل ویژه `openrouter/free` باشند.
2. مدل‌های بدون پسوند `:free` حتی اگر در فهرست قیمت‌گذاری صفر نمایش داده شوند، از این کلاینت انتخاب نمی‌شوند؛ برخی از آن‌ها ممکن است به حساب دارای اعتبار نیاز داشته باشند.
3. در fallback گروهی، فقط مدل‌های رایگان مجاز به درخواست اضافه می‌شوند.
4. شناسه مدل برگشتی سرویس نیز بررسی می‌شود؛ اگر خارج از قاعده رایگان باشد، برنامه آن را به‌عنوان پاسخ معتبر قبول نمی‌کند.
5. محدودیت درخواست و سهمیه می‌تواند تغییر کند و فهرست مدل‌های رایگان ثابت نیست؛ برنامه صرفاً مدل‌های فعلی endpoint را کشف می‌کند و رایگان‌بودن دائمی یا دسترس‌پذیری همیشگی را تضمین نمی‌کند.

سهمیه، محدودیت نرخ و توانایی tool calling مدل‌های رایگان به مدل و حساب ارائه‌دهنده وابسته است و ممکن است تغییر کند. پروژه هیچ fallback پولی یا خرید اعتباری خودکاری انجام نمی‌دهد.

## رفتار پایداری و بازیابی

درگاه داخلی از چند اصل روتر LiteLLM الهام گرفته است:

- تلاش مجدد کور و چندباره روی همان سرویس انجام نمی‌شود.
- خطاهای 401/402/403 به‌عنوان مشکل دسترسی/اعتبار تلقی می‌شوند و همان ارائه‌دهنده برای درخواست جاری کنار گذاشته می‌شود.
- خطاهای 408/425/429 و 5xx وقفه کوتاه ایجاد می‌کنند؛ در صورت وجود Retry-After، مقدار آن با سقف محافظه‌کارانه اعمال می‌شود.
- سپس سایر ارائه‌دهنده‌ها یا مدل‌های منتخب بررسی می‌شوند.
- لغو درخواست coroutine نباید به‌عنوان خطای عادی گرفته و پنهان شود.
- حداکثر دو درخواست هم‌زمان به OpenRouter ارسال می‌شود تا burst ناخواسته کمتر شود.

این fallback بین سرویس‌ها فقط وقتی کار می‌کند که کاربر آن سرویس را در خود برنامه متصل کرده باشد. مخفی کردن کلید عمومی در APK امن نیست و برنامه هیچ کلید مشترکِ توسعه‌دهنده‌ای را داخل سورس قرار نمی‌دهد.

## مواردی که عمداً انجام نشده‌اند

- میزبانی LiteLLM، vLLM یا Open WebUI در Colab رایگان به‌عنوان backend دائمی: اجرای رایگان ناپایدار و وابسته به نشست است و نیاز کاربر به سرور را برطرف نمی‌کند.
- دانلود چند مدل بزرگ به حافظه گوشی: اندازه فایل برابر RAM مورد نیاز inference نیست و برای دستگاه‌های کم‌حافظه می‌تواند باعث crash یا کندی شود.
- حذف Hugging Face یا موتور محلی فعلی: سرویس‌های جایگزین باید افزوده شوند، نه اینکه مسیرهای موجود بی‌دلیل حذف شوند.
- fallback به مدل پولی: در این پیاده‌سازی هیچ شناسه پولی یا مسیر خرید اعتبار به درخواست OpenRouter اضافه نمی‌شود.

## منابع اولیه

- [Maid source and README](https://github.com/Mobile-Artificial-Intelligence/maid)
- [LiteLLM router reliability](https://docs.litellm.ai/docs/router/learn/reliability)
- [LiteLLM router concepts](https://docs.litellm.ai/docs/router/learn/concepts)
- [Open WebUI provider connection guide](https://docs.openwebui.com/getting-started/quick-start/connect-a-provider/starting-with-openai/)
- [LibreChat custom endpoints](https://www.librechat.ai/docs/quick_start/custom_endpoints)
- [Jan source](https://github.com/janhq/jan)
- [llama.cpp source](https://github.com/ggml-org/llama.cpp)
- [smolagents multi-agent guide](https://huggingface.co/docs/smolagents/examples/multiagents)
- [smolagents model integrations](https://huggingface.co/docs/smolagents/examples/using_different_models)
- [OpenHands source](https://github.com/All-Hands-AI/OpenHands)
- [OpenRouter free models](https://openrouter.ai/collections/free-models)
- [OpenRouter rate limits](https://openrouter.ai/docs/api/reference/limits)
- [OpenRouter API keys](https://openrouter.ai/keys)


## توسعه خودکار چندمخزنی با OpenHands

OpenHands Software Agent SDK و Agent Server در DockerWorkspace به‌عنوان runtime توسعه خودکار به کار می‌روند. GitHub Actions اجرای زمان‌بندی‌شده و دستی را مدیریت می‌کند؛ هر مخزن یک sandbox مستقل می‌گیرد. Issue triage و انتشار PR در اسکریپت‌های host-side انجام می‌شوند.

برای پشتیبانی از مخزن خصوصی، runner آرشیو را با توکن محدودشده از GitHub دریافت و از API فایل OpenHands به sandbox انتقال می‌دهد. توکن GitHub به sandbox یا ابزار Terminal عامل ارسال نمی‌شود. پس از اجرای عامل، publisher جداگانه patch را بررسی و در صورت نبود مسیر حساس/کلید افشاشده، یک branch و Pull Request ایجاد می‌کند. ادغام خودکار غیرفعال است.

ابزارهای فعال:
- Terminal و File Editor در محیط ایزوله
- BrowserToolSet برای جست‌وجو و بررسی مستندات عمومی
- TaskToolSet برای واگذاری کار به متخصصان داخلی
- GitHub Issues و repository guidance برای انتخاب کار بعدی
- تست‌ها، buildها و lintهای مختص همان مخزن

مراجع رسمی:
- OpenHands SDK: https://github.com/OpenHands/software-agent-sdk
- Docker sandbox: https://docs.openhands.dev/sdk/guides/agent-server/docker-sandbox
- Browser tools: https://docs.openhands.dev/sdk/guides/agent-browser-use
- OpenRouter: https://docs.openhands.dev/openhands/usage/llms/openrouter
