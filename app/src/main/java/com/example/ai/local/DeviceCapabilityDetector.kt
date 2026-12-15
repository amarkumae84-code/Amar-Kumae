package com.example.ai.local

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.example.ai.DeviceCapabilities
import com.example.ai.SupportedRuntimeType

class DeviceCapabilityDetector(private val context: Context) {

    fun detect(): DeviceCapabilities {
        val am = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)

        val statFs = StatFs(context.filesDir.absolutePath)
        val freeStorageMb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024L * 1024L)

        val runtimes = detectBundledRuntimes()

        return DeviceCapabilities(
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            freeStorageMb = freeStorageMb,
            cpuAbis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            androidSdkInt = Build.VERSION.SDK_INT,
            androidRelease = Build.VERSION.RELEASE ?: "Unknown",
            isLowRamDevice = am.isLowRamDevice,
            detectedRuntimes = runtimes.ifEmpty { listOf(SupportedRuntimeType.NONE) }
        )
    }

    private fun detectBundledRuntimes(): List<SupportedRuntimeType> {
        val found = mutableListOf<SupportedRuntimeType>()
        if (classExists("com.google.mediapipe.tasks.genai.llminference.LlmInference")) {
            found.add(SupportedRuntimeType.MEDIAPIPE_GENAI)
        }
        if (classExists("org.tensorflow.lite.Interpreter")) {
            found.add(SupportedRuntimeType.TFLITE)
        }
        if (classExists("ai.onnxruntime.OrtEnvironment")) {
            found.add(SupportedRuntimeType.ONNX_RUNTIME)
        }
        return found
    }

    private fun classExists(name: String): Boolean {
        return try {
            Class.forName(name)
            true
        } catch (_: ClassNotFoundException) {
            false
        } catch (_: Throwable) {
            false
        }
    }
}
