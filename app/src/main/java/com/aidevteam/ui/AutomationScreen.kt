package com.aidevteam.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AutomationScreen(
    gitHubConnected: Boolean,
    targetRepository: String,
    onTargetRepositoryChange: (String) -> Unit,
    task: String,
    onTaskChange: (String) -> Unit,
    busy: Boolean,
    message: String,
    error: Boolean,
    onRun: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenActions: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.padding(12.dp).size(28.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("سازمان توسعه خودکار", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                            Text(
                                "OpenHands · چندعامل · GitHub",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(30.dp),
                            color = if (gitHubConnected) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                if (gitHubConnected) "GitHub متصل" else "نیازمند اتصال",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        "مدیر تیم یک وظیفه مشخص می‌کند یا خودش از روی Issues و نقشه راه کار بعدی را انتخاب می‌کند. متخصصان مستقل بررسی می‌کنند، عامل برنامه‌نویس در محیط ایزوله کد را تغییر می‌دهد و پس از آزمایش، Pull Request می‌سازد.",
                        fontSize = 13.sp,
                        lineHeight = 21.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { Metric("۳", "مخزن اولیه") }
                        Box(Modifier.weight(1f)) { Metric("۳", "بازبین تخصصی") }
                        Box(Modifier.weight(1f)) { Metric("۱۲ ساعت", "چرخه بررسی") }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("اجرای جدید", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(
                        "نام مخزن را خالی بگذار تا همه مخزن‌های فعال بررسی شوند.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = targetRepository.isBlank(),
                        onClick = { onTargetRepositoryChange("") },
                        label = { Text("همه پروژه‌ها") }
                    )
                    FilterChip(
                        selected = targetRepository == "Abolfazlsoltan/polyforge",
                        onClick = { onTargetRepositoryChange("Abolfazlsoltan/polyforge") },
                        label = { Text("PolyForge") }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = targetRepository == "Abolfazlsoltan/MarketPilot-Lab",
                        onClick = { onTargetRepositoryChange("Abolfazlsoltan/MarketPilot-Lab") },
                        label = { Text("MarketPilot") }
                    )
                    FilterChip(
                        selected = targetRepository == "Abolfazlsoltan/AI",
                        onClick = { onTargetRepositoryChange("Abolfazlsoltan/AI") },
                        label = { Text("NavaAI") }
                    )
                }
                OutlinedTextField(
                    value = targetRepository,
                    onValueChange = onTargetRepositoryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("مخزن هدف (اختیاری)") },
                    placeholder = { Text("Abolfazlsoltan/polyforge") },
                    leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) }
                )
                OutlinedTextField(
                    value = task,
                    onValueChange = onTaskChange,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    label = { Text("اولویت یا دستور ویژه (اختیاری)") },
                    placeholder = { Text("خالی بگذار تا مدیر تیم خودش یک Issue مناسب پیدا کند...") }
                )
                Button(
                    onClick = onRun,
                    enabled = gitHubConnected && !busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(15.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(if (busy) "در حال ارسال فرمان..." else "شروع کار عامل‌ها")
                }
                if (!gitHubConnected) {
                    OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                        Text("اتصال حساب GitHub")
                    }
                }
                if (message.isNotBlank()) {
                    Text(
                        message,
                        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        fontSize = 12.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("ابزارهای تیم", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    "ابزارهایی که در اجرای خودکار در اختیار عامل‌ها قرار می‌گیرند.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ToolRow(Icons.Default.Search, "جست‌وجوی مخزن و Issues", "بررسی فایل‌ها، نقشه راه، راهنمای مشارکت و وظایف باز")
                ToolRow(Icons.Default.Code, "ویرایشگر و ترمینال", "خواندن و تغییر کد در Docker sandbox مستقل")
                ToolRow(Icons.Default.BugReport, "آزمایش و رفع خطا", "اجرای تست‌ها، build و تحلیل خروجی شکست")
                ToolRow(Icons.Default.Tune, "واگذاری به متخصصان", "معماری، امنیت و کیفیت کد با زمینه‌های جداگانه")
                ToolRow(Icons.Default.FolderOpen, "مدیریت تغییرات", "ساخت branch و آماده‌سازی تغییرات قابل بازبینی")
                ToolRow(Icons.Default.Security, "بازبینی و ایمنی", "رد مسیرهای محرمانه و جلوگیری از ادغام خودکار")
                ToolRow(Icons.Default.Terminal, "محیط اجرای ایزوله", "اجرای فرمان‌ها داخل کانتینر Docker، نه روی گوشی")
                OutlinedButton(
                    onClick = onOpenActions,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Terminal, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("مشاهده اجراها و گزارش‌ها در GitHub")
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("چرخه خودکار", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Workflow زمان‌بندی‌شده هر ۱۲ ساعت اجرا می‌شود. عامل‌ها فقط Pull Request باز می‌کنند؛ ادغام نهایی با توست.",
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "برای فعال‌سازی، Secretهای OPENROUTER_API_KEY و AI_DEVTEAM_GITHUB_TOKEN را در GitHub تنظیم کن؛ مدل پیش‌فرض از مسیریاب رایگان OpenRouter انتخاب می‌شود.",
                        fontSize = 11.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun Metric(value: String, label: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ToolRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Text(description, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
            }
        }
    }
}
