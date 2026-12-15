package com.example.android

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings

data class LaunchableAppInfo(
    val label: String,
    val packageName: String
)

class AndroidIntentResolver(private val context: Context) {
    private val appContext = context.applicationContext

    fun queryLaunchableApps(): List<LaunchableAppInfo> {
        val pm = appContext.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == appContext.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                LaunchableAppInfo(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun resolveSettingsIntent(): Intent =
        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun resolveCameraIntent(): Intent =
        Intent(MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun resolveBrowserIntent(url: String): Intent {
        val safeUrl = if (url.startsWith("https://") || url.startsWith("http://")) url else "https://www.google.com"
        return Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun resolveDialerIntent(phoneNumber: String?): Intent {
        val uri = if (!phoneNumber.isNullOrBlank()) {
            Uri.parse("tel:${Uri.encode(phoneNumber.trim())}")
        } else {
            Uri.parse("tel:")
        }
        return Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun resolveAppLaunchIntent(appQueryOrPackage: String): Intent? {
        val pm = appContext.packageManager
        val direct = pm.getLaunchIntentForPackage(appQueryOrPackage.trim())
        if (direct != null) {
            return direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val match = queryLaunchableApps().firstOrNull {
            it.label.contains(appQueryOrPackage.trim(), ignoreCase = true) ||
                it.packageName.contains(appQueryOrPackage.trim(), ignoreCase = true)
        } ?: return null
        return pm.getLaunchIntentForPackage(match.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun resolveShareIntent(text: String): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return Intent.createChooser(sendIntent, "Share via JARVIS AI")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun canResolve(intent: Intent): Boolean {
        val pm = appContext.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())) != null
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
        }
    }
}
