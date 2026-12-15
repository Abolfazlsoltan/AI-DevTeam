package com.aidevteam.offline

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

/**
 * Application-scoped local LLM engine.
 *
 * A single executor owns Engine and Conversation. Model initialization, inference,
 * conversation close and engine release all run on the same thread.
 */
class LocalModelRuntime(context: Context) {
    private val appContext = context.applicationContext
    private val dispatcher: CoroutineDispatcher =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "ai-devteam-local-llm").apply { isDaemon = true }
        }.asCoroutineDispatcher()

    private var engine: Engine? = null
    private var loadedPath: String? = null
    private var backendLabel: String? = null

    suspend fun complete(
        systemPrompt: String,
        userPrompt: String,
        modelFile: File = LocalModelCatalog.modelFile(appContext),
        onToken: (String) -> Unit = {}
    ): String = withContext(dispatcher) {
        require(systemPrompt.isNotBlank()) { "پرامپت سیستم مدل آفلاین خالی است." }
        require(userPrompt.isNotBlank()) { "درخواست مدل آفلاین خالی است." }
        if (!modelFile.isFile || modelFile.length() < LocalModelCatalog.qwen3Small.minimumBytes) {
            throw IOException("فایل مدل آفلاین نصب نیست یا ناقص است.")
        }

        ensureEngine(modelFile)
        val currentEngine = engine ?: throw IllegalStateException("موتور محلی آماده نشد.")
        val conversationConfig = ConversationConfig(
            systemInstruction = Contents.of(systemPrompt),
            samplerConfig = SamplerConfig(topK = 20, topP = 0.95, temperature = 0.6)
        )
        val conversation: Conversation = currentEngine.createConversation(conversationConfig)
        try {
            val answer = StringBuilder()
            conversation.sendMessageAsync(userPrompt).collect { message ->
                val token = message.toString()
                answer.append(token)
                if (token.isNotEmpty()) onToken(token)
            }
            answer.toString().trim().ifBlank {
                throw IOException("مدل آفلاین پاسخ متنی تولید نکرد.")
            }
        } finally {
            // Conversation.close() is called exactly once for each created conversation.
            conversation.close()
        }
    }

    suspend fun warmUp(modelFile: File = LocalModelCatalog.modelFile(appContext)): String =
        withContext(dispatcher) {
            require(modelFile.isFile) { "فایل مدل آفلاین پیدا نشد." }
            ensureEngine(modelFile)
            backendLabel ?: "نامشخص"
        }

    suspend fun releaseFromMemory() = withContext(dispatcher) {
        val current = engine
        engine = null
        loadedPath = null
        backendLabel = null
        // The engine is stored only after initialize() succeeds.
        current?.close()
    }

    suspend fun activeBackend(): String? = withContext(dispatcher) { backendLabel }

    private fun ensureEngine(modelFile: File) {
        val absolutePath = modelFile.absolutePath
        // Reuse the already loaded engine before checking free RAM: the engine
        // itself consumes memory, but it is precisely the instance we need to reuse.
        if (engine != null && loadedPath == absolutePath) return

        // Do not hard-block inference based on a free-RAM snapshot. Android's available
        // memory fluctuates and the model may still initialize successfully. GPU/CPU
        // initialization errors are surfaced to the user if the device truly cannot run it.
        engine?.let { old ->
            engine = null
            loadedPath = null
            backendLabel = null
            old.close()
        }

        var gpuFailure: Exception? = null
        try {
            val gpuEngine = Engine(
                EngineConfig(
                    modelPath = absolutePath,
                    backend = Backend.GPU(),
                    cacheDir = appContext.cacheDir.absolutePath
                )
            )
            gpuEngine.initialize()
            engine = gpuEngine
            loadedPath = absolutePath
            backendLabel = "GPU"
            return
        } catch (error: Exception) {
            // Per LiteRT-LM lifecycle guidance, do not call close() on an Engine
            // whose initialize() failed. The CPU backend gets a fresh Engine.
            gpuFailure = error
        }

        try {
            val cpuEngine = Engine(
                EngineConfig(
                    modelPath = absolutePath,
                    backend = Backend.CPU(),
                    cacheDir = appContext.cacheDir.absolutePath
                )
            )
            cpuEngine.initialize()
            engine = cpuEngine
            loadedPath = absolutePath
            backendLabel = "CPU"
        } catch (cpuError: Exception) {
            val detail = buildString {
                append("بارگذاری مدل با GPU و CPU ناموفق بود.")
                gpuFailure?.message?.let { append("\nGPU: ").append(it) }
                cpuError.message?.let { append("\nCPU: ").append(it) }
            }
            throw IOException(detail, cpuError)
        }
    }
}

/**
 * One shared runtime per app process; configuration changes do not reload the model.
 * Android releases its native resources when the app process is terminated.
 */
object LocalModelRuntimeHolder {
    @Volatile
    private var instance: LocalModelRuntime? = null

    fun get(context: Context): LocalModelRuntime =
        instance ?: synchronized(this) {
            instance ?: LocalModelRuntime(context.applicationContext).also { instance = it }
        }
}
