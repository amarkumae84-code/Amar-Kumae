package com.example.ai.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.network.ApiClient
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class ImportedModelArtifact(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val sha256: String
)

class ModelDownloadManager(
    private val context: Context,
    private val capabilityDetector: DeviceCapabilityDetector,
    private val client: OkHttpClient = ApiClient.createOkHttpClient()
) {
    private fun modelsDir(): File {
        return File(context.applicationContext.filesDir, "models").apply {
            if (!exists()) mkdirs()
        }
    }

    suspend fun importFromUri(
        uri: Uri,
        onProgress: (Int) -> Unit = {}
    ): Result<ImportedModelArtifact> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.applicationContext.contentResolver
            val fileName = queryFileName(uri) ?: "local_model_${System.currentTimeMillis()}.task"
            val destFile = File(modelsDir(), fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_"))

            val caps = capabilityDetector.detect()
            if (caps.freeStorageMb < 100L) {
                return@withContext Result.failure(
                    IllegalStateException("Insufficient storage (${caps.freeStorageMb} MB free).")
                )
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        totalBytes += read
                        onProgress(50)
                    }
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file URI."))

            if (totalBytes < 1024L) {
                destFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Selected file is too small ($totalBytes bytes) to be a model package.")
                )
            }

            onProgress(100)
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            Result.success(
                ImportedModelArtifact(
                    fileName = fileName,
                    absolutePath = destFile.absolutePath,
                    sizeBytes = totalBytes,
                    sha256 = hash
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadFromUserUrl(
        httpsUrl: String,
        modelFileName: String,
        onProgress: (Int) -> Unit = {}
    ): Result<ImportedModelArtifact> = withContext(Dispatchers.IO) {
        val trimmed = httpsUrl.trim()
        if (!trimmed.startsWith("https://")) {
            return@withContext Result.failure(
                IllegalArgumentException("Model download URL must use HTTPS.")
            )
        }
        val caps = capabilityDetector.detect()
        if (caps.freeStorageMb < 500L) {
            return@withContext Result.failure(
                IllegalStateException("Insufficient free storage (${caps.freeStorageMb} MB available).")
            )
        }

        val safeName = modelFileName.trim().ifBlank { "user_balanced_model.task" }
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
        val destFile = File(modelsDir(), safeName)

        try {
            val request = Request.Builder().url(trimmed).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Download failed with HTTP ${response.code}: ${response.message}")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty download response body."))
                val contentLength = body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")
                var totalBytes = 0L

                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            totalBytes += read
                            if (contentLength > 0) {
                                onProgress(((totalBytes * 100L) / contentLength).toInt().coerceIn(0, 99))
                            }
                        }
                    }
                }

                onProgress(100)
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                Result.success(
                    ImportedModelArtifact(
                        fileName = safeName,
                        absolutePath = destFile.absolutePath,
                        sizeBytes = totalBytes,
                        sha256 = hash
                    )
                )
            }
        } catch (e: Exception) {
            if (destFile.exists()) destFile.delete()
            Result.failure(e)
        }
    }

    fun deleteInstalledModel(path: String?) {
        if (path.isNullOrBlank()) return
        val file = File(path)
        if (file.exists()) {
            file.delete()
        }
    }

    private fun queryFileName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
