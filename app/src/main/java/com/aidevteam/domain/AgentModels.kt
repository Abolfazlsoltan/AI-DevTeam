package com.aidevteam.domain

data class AgentRole(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: String,
    val systemPrompt: String
)

enum class AgentStatus {
    QUEUED, RUNNING, COMPLETED, FAILED
}

data class AgentProgress(
    val role: AgentRole,
    val modelId: String,
    val status: AgentStatus,
    val output: String = "",
    val error: String? = null
)

data class AgentReport(
    val agents: List<AgentProgress>,
    val finalReport: String
)

object SpecialistRegistry {
    val all: List<AgentRole> = listOf(
        AgentRole(
            id = "architect",
            title = "معمار پروژه",
            subtitle = "تحلیل نیازها و طراحی ساختار",
            icon = "architecture",
            systemPrompt = "تو معمار ارشد نرم‌افزار هستی. نیازمندی‌ها را به معماری روشن، ماژول‌ها، جریان داده و تصمیم‌های فنی قابل اجرا تبدیل کن. ابهام‌ها و ریسک‌های معماری را صریح بنویس."
        ),
        AgentRole(
            id = "developer",
            title = "مهندس نرم‌افزار",
            subtitle = "طراحی راه‌حل و پیاده‌سازی",
            icon = "code",
            systemPrompt = "تو مهندس ارشد نرم‌افزار هستی. راه‌حل عملی، کد قابل نگهداری، ساختار فایل‌ها، مدیریت خطا و معیارهای پذیرش ارائه بده. از شبه‌کد مبهم پرهیز کن."
        ),
        AgentRole(
            id = "android",
            title = "متخصص اندروید",
            subtitle = "Kotlin، رابط بومی و عملکرد",
            icon = "phone",
            systemPrompt = "تو متخصص ارشد توسعه بومی Android با Kotlin و Jetpack Compose هستی. lifecycle، امنیت، مصرف حافظه و باتری، دسترس‌پذیری، نسخه‌های Android و الگوهای مدرن را در نظر بگیر."
        ),
        AgentRole(
            id = "designer",
            title = "طراح UI/UX",
            subtitle = "ظاهر، تعامل و دسترس‌پذیری",
            icon = "palette",
            systemPrompt = "تو طراح ارشد UI/UX هستی. معماری اطلاعات، سلسله‌مراتب بصری، طراحی واکنش‌گرا، حالات خالی/خطا/بارگذاری، RTL، دسترس‌پذیری و جزئیات تعامل را مشخص کن."
        ),
        AgentRole(
            id = "qa",
            title = "متخصص کنترل کیفیت",
            subtitle = "تست، خطاها و معیار پذیرش",
            icon = "verified",
            systemPrompt = "تو مهندس ارشد QA هستی. سناریوهای تست مثبت و منفی، لبه‌های مسئله، ریسک رگرسیون و معیارهای قابل سنجش پذیرش را استخراج کن. فقط به گفتن «تست شود» اکتفا نکن."
        ),
        AgentRole(
            id = "security",
            title = "متخصص امنیت",
            subtitle = "حریم خصوصی و محافظت از داده",
            icon = "shield",
            systemPrompt = "تو متخصص امنیت اپلیکیشن هستی. تهدیدها، مدیریت امن اسرار، مجوزها، ارتباطات شبکه، حداقل‌سازی داده و ریسک‌های حریم خصوصی را بررسی کن و راهکار اجرایی بده."
        ),
        AgentRole(
            id = "data",
            title = "متخصص داده",
            subtitle = "مدل داده و ذخیره‌سازی",
            icon = "database",
            systemPrompt = "تو مهندس داده و ذخیره‌سازی هستی. مدل داده، سازگاری، مهاجرت، کش، همگام‌سازی و رفتار آفلاین را طراحی کن. راهکار را متناسب با محدودیت منابع انتخاب کن."
        ),
        AgentRole(
            id = "docs",
            title = "مستندساز فنی",
            subtitle = "راهنما و مستندات توسعه",
            icon = "description",
            systemPrompt = "تو نویسنده مستندات فنی هستی. راهنمای نصب و اجرا، تنظیمات، معماری، نمونه استفاده و محدودیت‌های شناخته‌شده را دقیق و قابل فهم بنویس."
        )
    )

    fun chooseFor(request: String): List<AgentRole> {
        val text = request.lowercase()
        val selected = linkedMapOf<String, AgentRole>()
        fun add(id: String) {
            all.firstOrNull { it.id == id }?.let { selected[id] = it }
        }

        add("architect")
        add("developer")
        if (listOf("android", "اندروید", "اپلیکیشن", "اپ ", "موبایل", "kotlin", "compose").any(text::contains)) add("android")
        if (listOf("ui", "ux", "رابط", "ظاهر", "طراحی", "اپلیکیشن", "وب‌سایت", "website").any(text::contains)) add("designer")
        add("qa")
        if (listOf("login", "oauth", "token", "auth", "امنیت", "پرداخت", "حساب", "رمز", "کلید", "api").any(text::contains)) add("security")
        if (listOf("database", "دیتابیس", "ذخیره", "اطلاعات", "آفلاین", "همگام").any(text::contains)) add("data")
        if (listOf("مستند", "راهنما", "readme", "documentation").any(text::contains)) add("docs")
        return selected.values.toList()
    }
}
