package com.example.tasks

enum class AndroidActionType(
    val title: String,
    val description: String,
    val requiresConfirmationByDefault: Boolean,
    val requiredPermission: String? = null
) {
    OPEN_SETTINGS("Open Android Settings", "Opens system Settings app via supported Android intent.", false),
    OPEN_CAMERA("Open Camera", "Launches device Camera capture intent.", false),
    OPEN_BROWSER("Open Browser", "Opens web browser or URL via ACTION_VIEW.", true),
    OPEN_DIALER("Open Phone Dialer", "Opens Dialer with number pre-filled; user taps Call.", true),
    OPEN_INSTALLED_APP("Launch Installed App", "Launches a visible launcher app via PackageManager.", true),
    OPEN_DOCUMENT("Open Document Picker", "Opens Android Storage Access Framework document picker.", false),
    CREATE_REMINDER("Create Reminder Notification", "Posts a local notification reminder via JARVIS channel.", false, android.Manifest.permission.POST_NOTIFICATIONS),
    SHARE_TEXT("Share Text via Sharesheet", "Opens Android Sharesheet to share text with chosen app.", true),
    MEDIA_PLAY_PAUSE("Media Play / Pause", "Dispatches standard media toggle key event.", false),
    CHECK_WEATHER("Check Weather", "Queries configured Weather API endpoint.", false),
    CHECK_NEWS("Check Latest News", "Queries configured News API endpoint.", false),
    SHOW_TASKS("Show Saved Tasks", "Navigates to Task Center.", false),
    DATE_TIME("Read Date & Time", "Reads current device date and time.", false)
}

data class CapabilityEntry(
    val actionType: AndroidActionType,
    val exampleHindiCommand: String,
    val exampleEnglishCommand: String,
    val scopeNote: String
)

object CapabilityRegistry {
    val capabilities: List<CapabilityEntry> = listOf(
        CapabilityEntry(
            AndroidActionType.OPEN_SETTINGS,
            "सेटिंग्स खोलो",
            "Open Settings",
            "Supported via Settings.ACTION_SETTINGS"
        ),
        CapabilityEntry(
            AndroidActionType.OPEN_CAMERA,
            "कैमरा खोलो",
            "Open Camera",
            "Supported via MediaStore.ACTION_IMAGE_CAPTURE"
        ),
        CapabilityEntry(
            AndroidActionType.OPEN_BROWSER,
            "ब्राउज़र खोलो",
            "Open Browser",
            "Supported via ACTION_VIEW https:// intent"
        ),
        CapabilityEntry(
            AndroidActionType.OPEN_INSTALLED_APP,
            "Chrome खोलो",
            "Open Chrome",
            "Limited to apps exposing a LAUNCHER intent"
        ),
        CapabilityEntry(
            AndroidActionType.OPEN_DIALER,
            "डायलर खोलो",
            "Open Dialer",
            "Pre-fills number only; never places silent calls"
        ),
        CapabilityEntry(
            AndroidActionType.OPEN_DOCUMENT,
            "डॉक्यूमेंट चुनो",
            "Select a document",
            "Zero-permission Storage Access Framework picker"
        ),
        CapabilityEntry(
            AndroidActionType.CREATE_REMINDER,
            "रिमाइंडर सेट करो",
            "Remind me to drink water",
            "Uses POST_NOTIFICATIONS when granted"
        ),
        CapabilityEntry(
            AndroidActionType.SHARE_TEXT,
            "टेक्स्ट शेयर करो",
            "Share this note",
            "Requires confirmation before opening Android Sharesheet"
        ),
        CapabilityEntry(
            AndroidActionType.CHECK_WEATHER,
            "आज का मौसम कैसा है?",
            "What is the weather?",
            "Uses user-configured Weather API"
        ),
        CapabilityEntry(
            AndroidActionType.CHECK_NEWS,
            "ताज़ा खबरें सुनाओ",
            "Read latest news",
            "Uses user-configured News API"
        ),
        CapabilityEntry(
            AndroidActionType.DATE_TIME,
            "आज की तारीख बताओ",
            "Tell me today's date",
            "Works 100% offline using system clock"
        ),
        CapabilityEntry(
            AndroidActionType.SHOW_TASKS,
            "मेरे टास्क दिखाओ",
            "Show my saved tasks",
            "Opens Task Center from Room database"
        )
    )
}
