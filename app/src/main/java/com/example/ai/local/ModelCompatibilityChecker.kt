package com.example.ai.local

import com.example.ai.DeviceCapabilities
import com.example.ai.LocalModelProfile
import com.example.ai.ModelCompatibilityReport
import com.example.ai.SupportedRuntimeType

class ModelCompatibilityChecker {

    fun check(
        capabilities: DeviceCapabilities,
        profile: LocalModelProfile = LocalModelProfile.BALANCED
    ): ModelCompatibilityReport {
        val blockers = mutableListOf<String>()

        val ramEligible = capabilities.totalRamMb >= profile.minTotalRamMb &&
            capabilities.availableRamMb >= profile.minAvailableRamMb &&
            !capabilities.isLowRamDevice
        if (!ramEligible) {
            blockers.add(
                "RAM constraint: ${capabilities.availableRamMb} MB free / ${capabilities.totalRamMb} MB total " +
                    "(Balanced profile recommends >= ${profile.minTotalRamMb} MB total and >= ${profile.minAvailableRamMb} MB free)."
            )
        }

        val storageEligible = capabilities.freeStorageMb >= profile.minFreeStorageMb
        if (!storageEligible) {
            blockers.add(
                "Storage constraint: ${capabilities.freeStorageMb} MB free (requires >= ${profile.minFreeStorageMb} MB)."
            )
        }

        val abiEligible = capabilities.cpuAbis.any { it.contains("arm64-v8a", ignoreCase = true) || it.contains("x86_64", ignoreCase = true) }
        if (!abiEligible) {
            blockers.add(
                "CPU ABI constraint: ${capabilities.cpuAbis.joinToString()} lacks 64-bit arm64-v8a/x86_64 support."
            )
        }

        val sdkEligible = capabilities.androidSdkInt >= profile.minSdkInt
        if (!sdkEligible) {
            blockers.add(
                "Android version constraint: API ${capabilities.androidSdkInt} (requires API ${profile.minSdkInt}+)."
            )
        }

        val runtimeAvailable = capabilities.detectedRuntimes.any { it != SupportedRuntimeType.NONE }
        if (!runtimeAvailable) {
            blockers.add(
                "No native generative LLM runtime (e.g., MediaPipe Tasks GenAI / llama.cpp JNI) is bundled in this APK."
            )
        }

        val compatible = ramEligible && storageEligible && abiEligible && sdkEligible && runtimeAvailable
        val summary = if (compatible) {
            "Device meets Balanced Local Profile hardware and runtime requirements."
        } else if (ramEligible && storageEligible && abiEligible && sdkEligible) {
            "Hardware meets Balanced Local Profile specs, but no native local LLM runtime is bundled; user must supply a compatible runtime/model or use Online/Offline Limited mode."
        } else {
            "Device has compatibility constraints for Balanced Local Profile."
        }

        return ModelCompatibilityReport(
            profile = profile,
            isCompatible = compatible,
            ramEligible = ramEligible,
            storageEligible = storageEligible,
            abiEligible = abiEligible,
            sdkEligible = sdkEligible,
            runtimeAvailable = runtimeAvailable,
            summary = summary,
            blockers = blockers
        )
    }
}
