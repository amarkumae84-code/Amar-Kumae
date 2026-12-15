package com.example.tasks

import java.util.Locale

sealed interface ParsedCommand {
    data class ActionCommand(
        val actionType: AndroidActionType,
        val targetPayload: String? = null,
        val displayTitle: String,
        val requiresConfirmation: Boolean = actionType.requiresConfirmationByDefault
    ) : ParsedCommand

    data object ConversationalQuery : ParsedCommand
}

object CommandParser {
    fun parse(rawInput: String): ParsedCommand {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.ROOT)

        // Date & Time
        if (containsAny(lower, "tells me today's date", "today's date", "what is the date", "what time is it", "current time") ||
            containsAny(text, "तारीख", "आज की तारीख", "समय क्या", "कितने बजे", "दिन क्या")
        ) {
            return ParsedCommand.ActionCommand(
                actionType = AndroidActionType.DATE_TIME,
                displayTitle = "Read current date and time",
                requiresConfirmation = false
            )
        }

        // Settings
        if (containsAny(lower, "open settings", "android settings", "device settings") ||
            containsAny(text, "सेटिंग्स खोलो", "सेटिंग खोलो", "सेटिंग्स")
        ) {
            return ParsedCommand.ActionCommand(
                actionType = AndroidActionType.OPEN_SETTINGS,
                displayTitle = "Open Android Settings",
                requiresConfirmation = false
            )
        }

        // Camera
        if (containsAny(lower, "open camera", "launch camera", "take a photo") ||
            containsAny(text, "कैमरा खोलो", "कैमरा चालू")
        ) {
            return ParsedCommand.ActionCommand(
                actionType = AndroidActionType.OPEN_CAMERA,
                displayTitle = "Open Camera",
                requiresConfirmation = false
            )
        }

        // Tasks
        if (containsAny(lower, "show my saved tasks", "show tasks", "open tasks", "my tasks") ||
            containsAny(text, "टास्क दिखाओ", "मेरे टास्क", "काम दिखाओ")
        ) {
            return ParsedCommand.ActionCommand(
                actionType = AndroidActionType.SHOW_TASKS,
                displayTitle = "Show saved tasks",
                requiresConfirmation = false
            )
        }

        // Weather
        if (containsAny(lower, "weather", "temperature", "forecast") ||
            containsAny(text, "मौसम", "तापमान")
        ) {
            val city = extractCityHint(text)
            return ParsedCommand.ActionCommand(
                actionType = AndroidActionType.CHECK_WEATHER,
                targetPayload = city,
                displayTitle = if (city != null) "Check weather for $city" else "Check current weather",
                requiresConfirmation = false
            )
        }

        // News
        if (containsAny(lower, "latest news", "headlines", "read news", "news update") ||
            containsAny(text, "खबरें", "समाचार", "ताज़ा खबर")
        ) {
            return ParsedCommand.ActionCommand(
                actionType = AndroidActionType.CHECK_NEWS,
                displayTitle = "Fetch latest news headlines",
                requiresConfirmation = false
            )
        }

        // Dialer
        if (lower.startsWith("call ") || lower.contains("open dialer") ||
            containsAny(text, "डायलर खोलो", "कॉल करो", "फोन लगाओ")
        ) {
            val digits = Regex("[+0-9][0-9\\-\\s]{4,}").find(text)?.value?.trim()
            return ParsedCommand.ActionCommand(
                actionType = AndroidActionType.OPEN_DIALER,
                targetPayload = digits,
                displayTitle = if (digits != null) "Open Dialer for $digits" else "Open Phone Dialer",
                requiresConfirmation = true
            )
        }

        // Browser / Chrome
        if (containsAny(lower, "open chrome", "open browser", "launch browser") ||
            containsAny(text, "क्रोम खोलो", "ब्राउज़र खोलो")
        ) {
            return if (lower.contains("chrome")) {
                ParsedCommand.ActionCommand(
                    actionType = AndroidActionType.OPEN_INSTALLED_APP,
                    targetPayload = "Chrome",
                    displayTitle = "Open Chrome",
                    requiresConfirmation = true
                )
            } else {
                ParsedCommand.ActionCommand(
                    actionType = AndroidActionType.OPEN_BROWSER,
                    targetPayload = "https://www.google.com",
                    displayTitle = "Open Web Browser",
                    requiresConfirmation = true
                )
            }
        }

        // Reminder
        if (lower.startsWith("remind me") || lower.contains("create reminder") ||
            containsAny(text, "रिमाइंडर", "याद दिलाओ", "याद दिलाना")
        ) {
            val cleaned = text
                .replace(Regex("(?i)remind me( to)?"), "")
                .replace("मुझे याद दिलाओ", "")
                .replace("रिमाइंडर सेट करो", "")
                .trim()
                .ifBlank { text }
            return ParsedCommand.ActionCommand(
                actionType = AndroidActionType.CREATE_REMINDER,
                targetPayload = cleaned,
                displayTitle = "Reminder: $cleaned",
                requiresConfirmation = false
            )
        }

        // Share
        if (lower.startsWith("share ") || containsAny(text, "शेयर करो")) {
            val payload = text.replace(Regex("(?i)^share\\s+"), "").replace("शेयर करो", "").trim()
            return ParsedCommand.ActionCommand(
                actionType = AndroidActionType.SHARE_TEXT,
                targetPayload = payload.ifBlank { "Shared from JARVIS AI" },
                displayTitle = "Share text via Android Sharesheet",
                requiresConfirmation = true
            )
        }

        // Generic "open <app>"
        val openMatch = Regex("^(?i)open\\s+([a-zA-Z0-9 ._\\-]{2,40})$").find(text)
        if (openMatch != null) {
            val appQuery = openMatch.groupValues[1].trim()
            return ParsedCommand.ActionCommand(
                actionType = AndroidActionType.OPEN_INSTALLED_APP,
                targetPayload = appQuery,
                displayTitle = "Open $appQuery",
                requiresConfirmation = true
            )
        }

        return ParsedCommand.ConversationalQuery
    }

    private fun containsAny(haystack: String, vararg needles: String): Boolean {
        return needles.any { haystack.contains(it) }
    }

    private fun extractCityHint(text: String): String? {
        val inMatch = Regex("(?i)\\b(?:in|for|at)\\s+([A-Za-z][A-Za-z\\s]{2,28})").find(text)
        return inMatch?.groupValues?.getOrNull(1)?.trim()
    }
}
