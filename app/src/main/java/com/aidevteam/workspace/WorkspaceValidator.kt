package com.aidevteam.workspace

import android.util.Xml
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

enum class ValidationSeverity { ERROR, WARNING, INFO }

data class ValidationItem(
    val severity: ValidationSeverity,
    val title: String,
    val detail: String,
    val path: String? = null
)

data class WorkspaceValidationReport(
    val projectName: String,
    val projectType: String,
    val checkedFiles: Int,
    val totalBytes: Long,
    val items: List<ValidationItem>,
    val validatedAt: Long = System.currentTimeMillis()
) {
    val errorCount: Int get() = items.count { it.severity == ValidationSeverity.ERROR }
    val warningCount: Int get() = items.count { it.severity == ValidationSeverity.WARNING }
    val isStructurallyValid: Boolean get() = errorCount == 0
}

/**
 * Offline structural validator. It deliberately does not claim to compile or run
 * project code; real build/test execution requires a configured CI runner.
 */
class WorkspaceValidator {
    fun validate(project: WorkspaceProject, files: List<WorkspaceFile>): WorkspaceValidationReport {
        val items = mutableListOf<ValidationItem>()
        val paths = files.map { it.path }
        val byPath = files.associateBy { it.path }
        val totalBytes = WorkspacePolicy.calculateProjectBytes(files).toLong()

        if (files.isEmpty()) {
            items += ValidationItem(
                ValidationSeverity.ERROR,
                "پروژه خالی است",
                "برای اعتبارسنجی ساختار، حداقل یک فایل باید در فضای کاری وجود داشته باشد."
            )
        }
        if (files.size > WorkspacePolicy.MAX_FILES_PER_PROJECT) {
            items += ValidationItem(
                ValidationSeverity.ERROR,
                "تعداد فایل‌ها بیش از سقف مجاز است",
                "حداکثر ${WorkspacePolicy.MAX_FILES_PER_PROJECT} فایل در هر پروژه پشتیبانی می‌شود."
            )
        }
        if (totalBytes > WorkspacePolicy.MAX_PROJECT_BYTES) {
            items += ValidationItem(
                ValidationSeverity.ERROR,
                "حجم پروژه بیش از سقف مجاز است",
                "حجم فعلی ${LocalFormatting.bytes(totalBytes)} است."
            )
        }

        val duplicates = paths.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        duplicates.forEach { path ->
            items += ValidationItem(ValidationSeverity.ERROR, "مسیر تکراری", "این مسیر بیش از یک بار ثبت شده است.", path)
        }

        files.forEach { file ->
            runCatching { WorkspacePolicy.validatePath(file.path) }
                .onFailure { error ->
                    items += ValidationItem(
                        ValidationSeverity.ERROR,
                        "مسیر فایل نامعتبر",
                        error.message ?: "مسیر فایل معتبر نیست.",
                        file.path
                    )
                }
            val size = file.content.toByteArray(Charsets.UTF_8).size
            if (size > WorkspacePolicy.MAX_FILE_BYTES) {
                items += ValidationItem(
                    ValidationSeverity.ERROR,
                    "فایل بیش از حد بزرگ است",
                    "حداکثر اندازه هر فایل ۲۵۶ کیلوبایت است.",
                    file.path
                )
            }
            if (file.content.contains('\u0000')) {
                items += ValidationItem(
                    ValidationSeverity.ERROR,
                    "محتوای باینری شناسایی شد",
                    "ویرایشگر فعلی فقط فایل‌های متنی را پشتیبانی می‌کند.",
                    file.path
                )
            }
            items += syntaxChecks(file)
        }

        val sensitive = files.filter { WorkspacePolicy.isSensitivePath(it.path) }
        if (sensitive.isNotEmpty()) {
            items += ValidationItem(
                ValidationSeverity.WARNING,
                "فایل‌های حساس در فضای محلی",
                "${sensitive.size} فایل حساس در دستگاه باقی می‌ماند؛ محتوای آن‌ها به مدل ارسال نمی‌شود و در ZIP خروجی قرار نمی‌گیرد."
            )
        }

        val projectType = detectProjectType(byPath.keys)
        items += when (projectType) {
            "Android / Gradle" -> validateAndroid(byPath)
            "Python" -> validatePython(byPath)
            "Node.js" -> validateNode(byPath)
            else -> listOf(
                ValidationItem(
                    ValidationSeverity.INFO,
                    "پروژه عمومی",
                    "نوع پروژه از فایل‌های شاخص تشخیص داده نشد؛ فقط محدودیت‌های پایه فضای کاری بررسی شدند."
                )
            )
        }

        if ("README.md" !in byPath && "README" !in byPath) {
            items += ValidationItem(
                ValidationSeverity.WARNING,
                "مستندات معرفی وجود ندارد",
                "افزودن README برای توضیح نصب، اجرا و ساختار پروژه توصیه می‌شود."
            )
        }

        if (items.isEmpty()) {
            items += ValidationItem(
                ValidationSeverity.INFO,
                "بررسی ساختار موفق بود",
                "هیچ مشکل ساختاری شناخته‌شده‌ای در فایل‌های موجود پیدا نشد."
            )
        }

        items += ValidationItem(
            ValidationSeverity.INFO,
            "محدوده بررسی",
            "این گزارش ایستا است؛ کد کامپایل یا اجرا نشده و تست‌های واقعی هنوز روی runner انجام نشده‌اند."
        )

        return WorkspaceValidationReport(
            projectName = project.name,
            projectType = projectType,
            checkedFiles = files.size,
            totalBytes = totalBytes,
            items = items
        )
    }

    private fun syntaxChecks(file: WorkspaceFile): List<ValidationItem> {
        val items = mutableListOf<ValidationItem>()
        val lower = file.path.lowercase()
        if (lower.endsWith(".json")) {
            try {
                JSONObject(file.content)
            } catch (_: Exception) {
                try {
                    org.json.JSONArray(file.content)
                } catch (error: Exception) {
                    items += ValidationItem(
                        ValidationSeverity.ERROR,
                        "JSON نامعتبر",
                        error.message ?: "ساختار JSON قابل‌خواندن نیست.",
                        file.path
                    )
                }
            }
        }
        val braced = lower.endsWith(".kt") || lower.endsWith(".kts") ||
            lower.endsWith(".java") || lower.endsWith(".js") || lower.endsWith(".ts") ||
            lower.endsWith(".tsx") || lower.endsWith(".jsx") || lower.endsWith(".py")
        if (braced) {
            val balance = braceBalance(file.content)
            if (balance != 0) {
                items += ValidationItem(
                    ValidationSeverity.WARNING,
                    "پرانتز یا آکولاد نامتوازن",
                    "شمارش ساده آکولادها برابر صفر نشد (اختلاف: $balance). این جایگزین کامپایلر نیست.",
                    file.path
                )
            }
        }
        return items
    }

    private fun braceBalance(content: String): Int {
        var depth = 0
        var inString = false
        var escape = false
        var i = 0
        while (i < content.length) {
            val ch = content[i]
            if (inString) {
                when {
                    escape -> escape = false
                    ch == '\\' -> escape = true
                    ch == '"' -> inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth += 1
                    '}' -> depth -= 1
                }
            }
            i += 1
        }
        return depth
    }

    private fun detectProjectType(paths: Set<String>): String = when {
        "settings.gradle.kts" in paths || "settings.gradle" in paths ||
            paths.any { it.endsWith(".gradle.kts") || it.endsWith(".gradle") } -> "Android / Gradle"
        "pyproject.toml" in paths || "requirements.txt" in paths || "setup.py" in paths -> "Python"
        "package.json" in paths -> "Node.js"
        else -> "General"
    }

    private fun validateAndroid(files: Map<String, WorkspaceFile>): List<ValidationItem> {
        val items = mutableListOf<ValidationItem>()
        val paths = files.keys
        val hasSettings = "settings.gradle.kts" in paths || "settings.gradle" in paths
        val hasBuild = "build.gradle.kts" in paths || "build.gradle" in paths ||
            "app/build.gradle.kts" in paths || "app/build.gradle" in paths
        val manifest = files["app/src/main/AndroidManifest.xml"]
            ?: files["src/main/AndroidManifest.xml"]

        if (!hasSettings) {
            items += ValidationItem(
                ValidationSeverity.ERROR,
                "فایل تنظیمات Gradle پیدا نشد",
                "یکی از settings.gradle یا settings.gradle.kts باید در ریشه پروژه باشد."
            )
        }
        if (!hasBuild) {
            items += ValidationItem(
                ValidationSeverity.ERROR,
                "فایل build.gradle پیدا نشد",
                "فایل ساخت ریشه یا ماژول app باید وجود داشته باشد."
            )
        }
        if (manifest == null) {
            items += ValidationItem(
                ValidationSeverity.WARNING,
                "AndroidManifest.xml پیدا نشد",
                "برای اپ Android معمولاً app/src/main/AndroidManifest.xml لازم است."
            )
        } else {
            val xmlError = validateXml(manifest.content)
            if (xmlError != null) {
                items += ValidationItem(ValidationSeverity.ERROR, "Manifest XML نامعتبر است", xmlError, manifest.path)
            } else {
                items += ValidationItem(ValidationSeverity.INFO, "Manifest XML قابل‌خواندن است", "ساختار XML اولیه بدون خطا parse شد.", manifest.path)
            }
        }

        val wrapperParts = listOf(
            "gradlew",
            "gradlew.bat",
            "gradle/wrapper/gradle-wrapper.jar",
            "gradle/wrapper/gradle-wrapper.properties"
        )
        val missingWrapper = wrapperParts.filterNot { it in paths }
        if (missingWrapper.isNotEmpty()) {
            items += ValidationItem(
                ValidationSeverity.WARNING,
                "Gradle Wrapper ناقص است",
                "برای اجرای آسان‌تر روی دستگاه توسعه، این فایل‌ها کم هستند: ${missingWrapper.joinToString()}"
            )
        }

        if (!paths.any { it.startsWith("app/src/test/") || it.startsWith("src/test/") }) {
            items += ValidationItem(
                ValidationSeverity.WARNING,
                "تست واحد پیدا نشد",
                "برای پروژه Android بهتر است تست‌های JVM در src/test اضافه شوند."
            )
        }
        return items
    }

    private fun validatePython(files: Map<String, WorkspaceFile>): List<ValidationItem> {
        val items = mutableListOf<ValidationItem>()
        if ("pyproject.toml" !in files && "requirements.txt" !in files) {
            items += ValidationItem(
                ValidationSeverity.WARNING,
                "تعریف وابستگی‌ها ناقص است",
                "pyproject.toml یا requirements.txt برای نصب وابستگی‌ها توصیه می‌شود."
            )
        }
        if (files.keys.none { it.startsWith("tests/") || it.startsWith("test_") }) {
            items += ValidationItem(
                ValidationSeverity.WARNING,
                "تست Python پیدا نشد",
                "پوشه tests یا فایل‌های test_*.py اضافه کن."
            )
        }
        return items
    }

    private fun validateNode(files: Map<String, WorkspaceFile>): List<ValidationItem> {
        val items = mutableListOf<ValidationItem>()
        val packageFile = files["package.json"]
        if (packageFile == null) {
            items += ValidationItem(ValidationSeverity.ERROR, "package.json پیدا نشد", "پروژه Node به package.json نیاز دارد.")
            return items
        }
        try {
            val json = JSONObject(packageFile.content)
            if (!json.has("scripts")) {
                items += ValidationItem(
                    ValidationSeverity.WARNING,
                    "اسکریپت‌های پروژه تعریف نشده‌اند",
                    "بخش scripts را برای build، lint و test مشخص کن.",
                    "package.json"
                )
            } else {
                val scripts = json.optJSONObject("scripts") ?: JSONObject()
                if (!scripts.has("test")) {
                    items += ValidationItem(
                        ValidationSeverity.WARNING,
                        "اسکریپت test وجود ندارد",
                        "برای اجرای آزمون‌ها script با نام test اضافه کن.",
                        "package.json"
                    )
                }
            }
        } catch (error: Exception) {
            items += ValidationItem(
                ValidationSeverity.ERROR,
                "package.json نامعتبر است",
                error.message ?: "ساختار JSON قابل‌خواندن نیست.",
                "package.json"
            )
        }
        return items
    }

    private fun validateXml(content: String): String? = try {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(content))
        while (parser.next() != XmlPullParser.END_DOCUMENT) Unit
        null
    } catch (error: Exception) {
        error.message ?: "ساختار XML نامعتبر است."
    }
}

private object LocalFormatting {
    fun bytes(value: Long): String {
        val mb = value / (1024.0 * 1024.0)
        return "%.1f MB".format(mb)
    }
}
