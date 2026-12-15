package com.example.ai.local

import android.content.Context
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface LocalRuntimeResult {
    data class Success(val text: String, val latencyMs: Long) : LocalRuntimeResult
    data class Unavailable(val reason: String) : LocalRuntimeResult
}

interface LocalModelRuntime {
    suspend fun isRuntimeSupported(): Boolean
    suspend fun verifyModelFile(filePath: String): Result<String>
    suspend fun runInference(modelPath: String, prompt: String, languageTag: String): LocalRuntimeResult
}

class AndroidLocalModelRuntime(
    private val context: Context,
    private val capabilityDetector: DeviceCapabilityDetector
) : LocalModelRuntime {

    override suspend fun isRuntimeSupported(): Boolean {
        val caps = capabilityDetector.detect()
        return caps.detectedRuntimes.any { it.name != "NONE" }
    }

    override suspend fun verifyModelFile(filePath: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val file = File(filePath)
            if (!file.exists() || !file.isFile) {
                return@withContext Result.failure(IllegalStateException("Model file does not exist on disk."))
            }
            if (file.length() < MIN_MODEL_BYTES) {
                return@withContext Result.failure(
                    IllegalStateException("File is too small (${file.length()} bytes) to be a valid local LLM package.")
                )
            }
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            Result.success(hash)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun runInference(
        modelPath: String,
        prompt: String,
        languageTag: String
    ): LocalRuntimeResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val file = File(modelPath)
        if (!file.exists() || !file.isFile) {
            return@withContext LocalRuntimeResult.Unavailable("Local model file not installed at configured path.")
        }

        // Check if MediaPipe GenAI LlmInference is linked at runtime via reflection
        return@withContext try {
            val optionsBuilderClass = Class.forName(
                "com.google.mediapipe.tasks.genai.llminference.LlmInference\$LlmInferenceOptions"
            )
            val builderMethod = optionsBuilderClass.getMethod("builder")
            val builder = builderMethod.invoke(null)
            builder.javaClass.getMethod("setModelPath", String::class.java).invoke(builder, modelPath)
            val options = builder.javaClass.getMethod("build").invoke(builder)

            val llmClass = Class.forName("com.google.mediapipe.tasks.genai.llminference.LlmInference")
            val createMethod = llmClass.getMethod("createFromOptions", Context::class.java, optionsBuilderClass)
            val instance = createMethod.invoke(null, context.applicationContext, options)
            val response = llmClass.getMethod("generateResponse", String::class.java)
                .invoke(instance, prompt) as? String
            try {
                llmClass.getMethod("close").invoke(instance)
            } catch (_: Exception) {
            }

            if (response.isNullOrBlank()) {
                LocalRuntimeResult.Unavailable("Local runtime returned an empty response.")
            } else {
                LocalRuntimeResult.Success(response, System.currentTimeMillis() - start)
            }
        } catch (_: ClassNotFoundException) {
            LocalRuntimeResult.Unavailable(
                "No native generative inference runtime (MediaPipe Tasks GenAI / llama.cpp) is linked in this build. " +
                    "Model file verification succeeds, but generative execution requires a native runtime dependency or Online AI mode."
            )
        } catch (e: Exception) {
            LocalRuntimeResult.Unavailable(
                "Local runtime execution failed: ${e.cause?.localizedMessage ?: e.localizedMessage ?: "Unknown error"}"
            )
        }
    }

    companion object {
        private const val MIN_MODEL_BYTES = 1024L
    }
}
