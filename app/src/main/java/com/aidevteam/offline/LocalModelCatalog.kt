package com.aidevteam.offline

import android.content.Context
import android.os.StatFs
import java.io.File

data class LocalModelDescriptor(
    val id: String,
    val name: String,
    val provider: String,
    val artifactName: String,
    val downloadUrl: String,
    val expectedBytes: Long,
    val minimumBytes: Long,
    val contextTokens: Int,
    val license: String
)

object LocalModelCatalog {
    const val MODEL_ID = "local:qwen3-0.6b"
    private const val MODEL_DIR = "models"

    val qwen3Small = LocalModelDescriptor(
        id = MODEL_ID,
        name = "Qwen3 0.6B INT4",
        provider = "LiteRT Community",
        artifactName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm?download=true",
        expectedBytes = 328L * 1024L * 1024L,
        minimumBytes = 300L * 1024L * 1024L,
        contextTokens = 4096,
        license = "Apache-2.0"
    )

    fun modelDirectory(context: Context): File =
        File(context.applicationContext.filesDir, MODEL_DIR).apply { mkdirs() }

    fun modelFile(context: Context, model: LocalModelDescriptor = qwen3Small): File =
        File(modelDirectory(context), model.artifactName)

    fun metadataFile(context: Context, model: LocalModelDescriptor = qwen3Small): File =
        File(modelDirectory(context), model.artifactName + ".json")

    fun isInstalled(context: Context, model: LocalModelDescriptor = qwen3Small): Boolean {
        val file = modelFile(context, model)
        return file.isFile && file.length() >= model.minimumBytes
    }

    fun availableBytes(context: Context): Long =
        StatFs(context.applicationContext.filesDir.absolutePath).availableBytes

    fun requireSpace(context: Context, model: LocalModelDescriptor = qwen3Small) {
        val required = model.expectedBytes + 160L * 1024L * 1024L
        val available = availableBytes(context)
        require(available >= required) {
            "فضای خالی کافی نیست. حداقل ${formatBytes(required)} لازم است؛ فضای خالی فعلی ${formatBytes(available)} است."
        }
    }

    fun formatBytes(bytes: Long): String {
        val mib = bytes / (1024.0 * 1024.0)
        return if (mib >= 1024) "%.1f GB".format(mib / 1024.0) else "%.0f MB".format(mib)
    }
}
