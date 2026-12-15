# JARVIS AI — Native Android Personal Assistant

JARVIS AI is a native Android personal assistant built with **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM + Repository pattern**, **Room**, **DataStore**, **WorkManager**, **Android Keystore encryption**, **Firebase AI Logic (Gemini)**, and **Cloud Firestore**.

## Core Capabilities

- **Balanced Local AI + Online Fallback (`AIProviderRouter`)**:
  - Four honest operating modes: `Automatic Mode`, `Local Mode`, `Online Mode`, `Offline Limited Mode`.
  - Hardware capability inspection (`DeviceCapabilityDetector`), compatibility gating (`ModelCompatibilityChecker`), SAF file import / HTTPS download (`ModelDownloadManager`), SHA-256 verification, and real inference self-test (`LocalModelManager`, `LocalInferenceEngine`).
  - Never fabricates local model availability or fake AI replies.
- **Online Intelligence**:
  - Primary built-in online intelligence via **Firebase AI Logic** (`gemini-4-hydrogen` with automatic `gemini-3.5-flash-lite` failover) protected by **Firebase App Check**.
  - Optional user-configured OpenAI-compatible HTTPS endpoint encrypted in Android Keystore (`CustomOnlineAIProvider`, `AIConnectionTester`).
- **Hindi Voice Assistant (`hi-IN`)**:
  - Real Android `SpeechRecognizer` and `TextToSpeech` with Sweet Hindi Female voice preference detection, speed & volume sliders, stop/replay/interruption support, and honest offline voice pack status.
- **Original 2D Anime Companion (`Aria-J`)**:
  - Custom Compose `Canvas` assistant with 8 expressive states (`Idle`, `Listening`, `Thinking`, `Speaking`, `Happy`, `Waiting`, `Error`, `Offline`), automatic blink, breathing sway, voice-synced lip-sync, and an extensible `CharacterRendererAdapter` / `Live2DAssetAdapter` contract.
- **Memory & Authenticated Cloud Sync**:
  - Local Room SQLite storage (`MemoryEntity`, `ConversationEntity`, `MessageEntity`, `TaskEntity`) paired with Google Sign-In (`CredentialManager`) and private Cloud Firestore synchronization (`users/{uid}/memories`, `users/{uid}/conversations`).
  - `SensitiveContentFilter` blocks saving passwords, OTPs, private keys, or API tokens into assistant memory.
- **Android System Control & Guardrails**:
  - Intent-based actions (`CapabilityRegistry`, `CommandParser`, `AndroidIntentResolver`, `AndroidActionManager`) gated by `TaskConfirmationManager` and `PermissionManager`, plus live Weather and News API integrations.
- **Background Execution**:
  - `WorkManager` workers (`MemorySyncWorker`, `BackgroundRefreshWorker`) scheduled according to user preferences.

## Project Configuration

- **Package / Application ID**: `com.aistudio.jarvisai.qxmvkp` (`namespace = "com.example"`)
- **Gradle / AGP / Kotlin**: Gradle `9.3.1`, AGP `9.1.1`, Kotlin `2.4.21`
- **SDKs**: `minSdk 24`, `compileSdk 36.1`, `targetSdk 36`
- **Key Dependencies**: Jetpack Compose BOM `2024.09.00`, Navigation Compose `2.8.9`, Room `2.7.0`, DataStore `1.1.7`, WorkManager `2.10.0`, Firebase BoM `35.1.0` (`firebase-ai`, `firebase-firestore`, `firebase-auth`, `firebase-appcheck-*`), Retrofit `2.12.0`, OkHttp `4.10.0`, Coil `2.7.0`.

## Building & Testing

### 1. Run Unit & Robolectric Tests
```bash
./gradlew :app:testDebugUnitTest
```
Includes unit & Robolectric tests for Hindi/English `CommandParser`, `SensitiveContentFilter`, `SecureCredentialStore`, `WeatherRepository`, `NewsRepository`, `ModelCompatibilityChecker`, `AIProviderRouter`, Room persistence + cascade delete, `WorkManager` workers, `AndroidIntentResolver`, and Compose navigation smoke tests.

### 2. Build Debug APK
```bash
./gradlew :app:assembleDebug
```
Output APK path: `app/build/outputs/apk/debug/app-debug.apk` (signed with `debug.keystore`).

### 3. Build Release APK / AAB
Configure release signing environment variables (never commit keystores or passwords):
```bash
export KEYSTORE_PATH=/path/to/your-release-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password
./gradlew :app:assembleRelease
# or Android App Bundle:
./gradlew :app:bundleRelease
```

### 4. API Keys & Configuration
- **Built-in Gemini AI & Cloud Memory**: Provisioned via Firebase (`app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`) using Firebase App Check and Google Sign-In (`CredentialManager`). No manual `GEMINI_API_KEY` is required.
- **Weather, News, and Custom AI APIs**: Configure securely at runtime inside **Settings → API & Keystore Settings**. Keys are encrypted with AES-256-GCM via Android Keystore and never written to plain text preferences or logs.

## Troubleshooting

- **Online AI or Cloud Sync returns App Check / Auth error**: Sign in with Google inside the app (`Home`, `Memory Center`, or `Privacy & Security`) and verify Firebase SHA-1/App Check configuration for your build variant.
- **Local Balanced Model reports `Runtime Unavailable`**: Local generative execution requires a native runtime (such as MediaPipe Tasks GenAI / llama.cpp JNI) bundled in the APK plus a verified model file imported via **AI Model Center**. Until verified, use `Automatic Mode` or `Online Mode`.
- **Hindi Voice Offline Unavailable**: Android TTS/SpeechRecognizer offline Hindi availability depends on whether the device's speech service has downloaded the `hi-IN` offline voice/language pack.
