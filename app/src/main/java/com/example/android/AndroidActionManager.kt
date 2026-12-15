package com.example.android

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.view.KeyEvent
import com.example.tasks.AndroidActionType

sealed interface ActionExecutionResult {
    data class Success(val message: String) : ActionExecutionResult
    data class Unavailable(val message: String) : ActionExecutionResult
    data class RequiresUiPicker(val pickerType: String) : ActionExecutionResult
}

class AndroidActionManager(
    private val context: Context,
    private val intentResolver: AndroidIntentResolver,
    private val notificationHelper: NotificationHelper
) {
    private val appContext = context.applicationContext

    fun getInstalledApps(): List<LaunchableAppInfo> = intentResolver.queryLaunchableApps()

    fun executeAction(actionType: AndroidActionType, payload: String? = null): ActionExecutionResult {
        return when (actionType) {
            AndroidActionType.OPEN_SETTINGS -> launchIntent(
                intentResolver.resolveSettingsIntent(),
                "Opened Android Settings.",
                "Android Settings intent is unavailable on this device."
            )
            AndroidActionType.OPEN_CAMERA -> launchIntent(
                intentResolver.resolveCameraIntent(),
                "Opened Camera.",
                "No Camera app is available to handle capture intent."
            )
            AndroidActionType.OPEN_BROWSER -> launchIntent(
                intentResolver.resolveBrowserIntent(payload ?: "https://www.google.com"),
                "Opened Browser.",
                "No web browser app is available."
            )
            AndroidActionType.OPEN_DIALER -> launchIntent(
                intentResolver.resolveDialerIntent(payload),
                "Opened Phone Dialer.",
                "No dialer app is available on this device."
            )
            AndroidActionType.OPEN_INSTALLED_APP -> {
                val target = payload?.trim().orEmpty()
                if (target.isBlank()) {
                    ActionExecutionResult.Unavailable("No target application specified.")
                } else {
                    val intent = intentResolver.resolveAppLaunchIntent(target)
                    if (intent == null) {
                        ActionExecutionResult.Unavailable(
                            "Could not find an installed launchable app matching \"$target\"."
                        )
                    } else {
                        launchIntent(
                            intent,
                            "Launched $target.",
                            "App \"$target\" cannot be launched from this device."
                        )
                    }
                }
            }
            AndroidActionType.OPEN_DOCUMENT -> ActionExecutionResult.RequiresUiPicker("DOCUMENT_SAF")
            AndroidActionType.CREATE_REMINDER -> {
                val reminderText = payload?.takeIf { it.isNotBlank() } ?: "JARVIS Reminder"
                val notifRes = notificationHelper.showNotification("JARVIS AI Reminder", reminderText)
                notifRes.fold(
                    onSuccess = { ActionExecutionResult.Success("Reminder notification posted: $reminderText") },
                    onFailure = { ActionExecutionResult.Unavailable(it.localizedMessage ?: "Notification unavailable") }
                )
            }
            AndroidActionType.SHARE_TEXT -> launchIntent(
                intentResolver.resolveShareIntent(payload ?: "Shared from JARVIS AI"),
                "Opened Android Sharesheet.",
                "Sharesheet is unavailable."
            )
            AndroidActionType.MEDIA_PLAY_PAUSE -> dispatchMediaPlayPause()
            else -> ActionExecutionResult.Unavailable("Action ${actionType.title} is handled in assistant flow.")
        }
    }

    private fun launchIntent(
        intent: Intent,
        successMsg: String,
        unavailableMsg: String
    ): ActionExecutionResult {
        return try {
            if (!intentResolver.canResolve(intent) && intent.action != Intent.ACTION_CHOOSER) {
                return ActionExecutionResult.Unavailable(unavailableMsg)
            }
            appContext.startActivity(intent)
            ActionExecutionResult.Success(successMsg)
        } catch (e: Exception) {
            ActionExecutionResult.Unavailable(e.localizedMessage ?: unavailableMsg)
        }
    }

    private fun dispatchMediaPlayPause(): ActionExecutionResult {
        return try {
            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            ActionExecutionResult.Success("Dispatched media play/pause signal.")
        } catch (e: Exception) {
            ActionExecutionResult.Unavailable("Media control failed: ${e.localizedMessage ?: "Unsupported"}")
        }
    }
}
