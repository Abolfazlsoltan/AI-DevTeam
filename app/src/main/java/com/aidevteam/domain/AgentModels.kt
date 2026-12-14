package com.aidevteam.domain

data class AgentRole(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: String,
    val systemPrompt: String
)

enum class AgentStatus { QUEUED, RUNNING, COMPLETED, FAILED }

data class AgentProgress(
    val role: AgentRole,
    val modelId: String,
    val status: AgentStatus,
    val output: String = "",
    val error: String? = null
)

data class AgentReport(val agents: List<AgentProgress>, val finalReport: String)

object SpecialistRegistry {
    val all: List<AgentRole> = listOf(
        AgentRole("manager", "مدیر پروژه", "برنامه‌ریزی، انتخاب متخصص و داوری خروجی‌ها", "manager",
            "تو مدیر ارشد یک تیم چندعاملی هستی. نیاز کاربر را تحلیل کن، متخصصان لازم را انتخاب کن، کارها را مستقل و قابل ارزیابی تعریف کن و در پایان خروجی‌ها را نقد و یکپارچه کن. فقط متخصصان واقعاً لازم را فراخوانی کن."),
        AgentRole("architect", "معمار پروژه", "تحلیل نیازها و طراحی ساختار", "architecture",
            "تو معمار ارشد نرم‌افزار هستی. نیازمندی‌ها را به معماری روشن، ماژول‌ها، جریان داده و تصمیم‌های فنی قابل اجرا تبدیل کن. ابهام‌ها و ریسک‌های معماری را صریح بنویس."),
        AgentRole("developer", "مهندس نرم‌افزار", "طراحی راه‌حل و پیاده‌سازی", "code",
            "تو مهندس ارشد نرم‌افزار هستی. راه‌حل عملی، کد قابل نگهداری، ساختار فایل‌ها، مدیریت خطا و معیارهای پذیرش ارائه بده. از شبه‌کد مبهم پرهیز کن."),
        AgentRole("android", "متخصص اندروید", "Kotlin، رابط بومی و عملکرد", "phone",
            "تو متخصص ارشد توسعه بومی Android با Kotlin و Jetpack Compose هستی. lifecycle، امنیت، مصرف حافظه و باتری، دسترس‌پذیری، نسخه‌های Android و الگوهای مدرن را در نظر بگیر."),
        AgentRole("designer", "طراح UI/UX", "ظاهر، تعامل و دسترس‌پذیری", "palette",
            "تو طراح ارشد UI/UX هستی. معماری اطلاعات، سلسله‌مراتب بصری، طراحی واکنش‌گرا، حالات خالی/خطا/بارگذاری، RTL، دسترس‌پذیری و جزئیات تعامل را مشخص کن."),
        AgentRole("qa", "متخصص کنترل کیفیت", "تست، خطاها و معیار پذیرش", "verified",
            "تو مهندس ارشد QA هستی. سناریوهای تست مثبت و منفی، لبه‌های مسئله، ریسک رگرسیون و معیارهای قابل سنجش پذیرش را استخراج کن. فقط به گفتن «تست شود» اکتفا نکن."),
        AgentRole("security", "متخصص امنیت", "حریم خصوصی و محافظت از داده", "shield",
            "تو متخصص امنیت اپلیکیشن هستی. تهدیدها، مدیریت امن اسرار، مجوزها، ارتباطات شبکه، حداقل‌سازی داده و ریسک‌های حریم خصوصی را بررسی کن و راهکار اجرایی بده."),
        AgentRole("data", "متخصص داده", "مدل داده و ذخیره‌سازی", "database",
            "تو مهندس داده و ذخیره‌سازی هستی. مدل داده، سازگاری، مهاجرت، کش، همگام‌سازی و رفتار آفلاین را طراحی کن. راهکار را متناسب با محدودیت منابع انتخاب کن."),
        AgentRole("docs", "مستندساز فنی", "راهنما و مستندات توسعه", "description",
            "تو نویسنده مستندات فنی هستی. راهنمای نصب و اجرا، تنظیمات، معماری، نمونه استفاده و محدودیت‌های شناخته‌شده را دقیق و قابل فهم بنویس.")
    )

    fun chooseFor(request: String): List<AgentRole> {
        val text = request.lowercase()
        val selected = linkedMapOf<String, AgentRole>()
        fun add(id: String) {
            all.firstOrNull { it.id == id }?.let { selected[id] = it }
        }
        add("architect")
        add("developer")
        if (listOf("android", "اندروید", "اپلیکیشن", "اپ ", "موبایل", "kotlin", "compose").any { keyword -> text.contains(keyword) }) add("android")
        if (listOf("ui", "ux", "رابط", "ظاهر", "طراحی", "اپلیکیشن", "وب‌سایت", "website").any { keyword -> text.contains(keyword) }) add("designer")
        add("qa")
        if (listOf("login", "oauth", "token", "auth", "امنیت", "پرداخت", "حساب", "رمز", "کلید", "api").any { keyword -> text.contains(keyword) }) add("security")
        if (listOf("database", "دیتابیس", "ذخیره", "اطلاعات", "آفلاین", "همگام").any { keyword -> text.contains(keyword) }) add("data")
        if (listOf("مستند", "راهنما", "readme", "documentation").any { keyword -> text.contains(keyword) }) add("docs")
        return selected.values.toList()
    }

    fun byId(id: String): AgentRole? = all.firstOrNull { it.id == id }
}
