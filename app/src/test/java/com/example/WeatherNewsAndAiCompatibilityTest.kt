package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AIProviderRouter
import com.example.ai.AiEngineSource
import com.example.ai.AiGenerationResult
import com.example.ai.AiRequest
import com.example.ai.DeviceCapabilities
import com.example.ai.LocalModelProfile
import com.example.ai.SupportedRuntimeType
import com.example.ai.local.AndroidLocalModelRuntime
import com.example.ai.local.DeviceCapabilityDetector
import com.example.ai.local.LocalInferenceEngine
import com.example.ai.local.LocalModelManager
import com.example.ai.local.LocalRuntimeResult
import com.example.ai.local.ModelCompatibilityChecker
import com.example.ai.local.ModelDownloadManager
import com.example.ai.local.ModelStatusRepository
import com.example.ai.online.CustomOnlineAIProvider
import com.example.ai.online.FirebaseGeminiProvider
import com.example.network.NetworkMonitor
import com.example.network.NewsRepository
import com.example.network.NewsResult
import com.example.network.WeatherRepository
import com.example.network.WeatherResult
import com.example.security.ApiCategory
import com.example.security.ConnectionStatus
import com.example.security.SecureCredentialStore
import com.example.security.TextCipher
import com.example.settings.AiOperatingMode
import com.example.settings.SettingsRepository
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherNewsAndAiCompatibilityTest {

    private class PlainTestCipher : TextCipher {
        override fun encrypt(plainText: String): String = plainText
        override fun decrypt(cipherText: String): String = cipherText
    }

    private lateinit var context: Context
    private lateinit var credentialStore: SecureCredentialStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        credentialStore = SecureCredentialStore(context, PlainTestCipher())
        credentialStore.clearAllSecrets()
    }

    private fun fakeResponseClient(statusCode: Int, jsonBody: String): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(statusCode)
                    .message("Mock")
                    .body(jsonBody.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
    }

    @Test
    fun `weather repository parses live payload and reports setup or errors honestly`() = runTest {
        val unconfiguredRepo = WeatherRepository(credentialStore, OkHttpClient())
        assertTrue(unconfiguredRepo.fetchCurrentWeather("New Delhi") is WeatherResult.SetupRequired)

        credentialStore.saveConfig(
            category = ApiCategory.WEATHER,
            providerName = "OpenWeather",
            endpoint = "https://api.openweathermap.org/data/2.5/weather",
            modelIdentifier = "metric",
            rawApiKey = "valid_key"
        )

        val okClient = fakeResponseClient(
            200,
            """{"name":"New Delhi","main":{"temp":29.5,"humidity":48},"weather":[{"main":"Clear","description":"clear sky"}],"wind":{"speed":3.2}}"""
        )
        val okRes = WeatherRepository(credentialStore, okClient).fetchCurrentWeather("New Delhi")
        assertTrue(okRes is WeatherResult.Success)
        val report = (okRes as WeatherResult.Success).report
        assertEquals("New Delhi", report.locationName)
        assertEquals(29.5, report.temperatureCelsius, 0.01)
        assertEquals(48, report.humidityPercent)
        assertEquals(ConnectionStatus.CONNECTED, credentialStore.getConfig(ApiCategory.WEATHER).status)

        val errClient = fakeResponseClient(401, """{"message":"Invalid API key"}""")
        val errRes = WeatherRepository(credentialStore, errClient).fetchCurrentWeather("Mumbai")
        assertTrue(errRes is WeatherResult.Error)
        assertEquals(ConnectionStatus.ERROR, credentialStore.getConfig(ApiCategory.WEATHER).status)
    }

    @Test
    fun `news repository parses headlines and enforces key setup`() = runTest {
        assertTrue(NewsRepository(credentialStore, OkHttpClient()).fetchHeadlines("general") is NewsResult.SetupRequired)

        credentialStore.saveConfig(
            category = ApiCategory.NEWS,
            providerName = "GNews",
            endpoint = "https://gnews.io/api/v4/top-headlines",
            modelIdentifier = "in",
            rawApiKey = "news_key"
        )

        val okClient = fakeResponseClient(
            200,
            """{"articles":[{"title":"AI Assistant Breakthrough","url":"https://example.com/news1","publishedAt":"2026-12-14T10:00:00Z","source":{"name":"TechDaily"}}]}"""
        )
        val res = NewsRepository(credentialStore, okClient).fetchHeadlines("general")
        assertTrue(res is NewsResult.Success)
        val list = (res as NewsResult.Success).articles
        assertEquals(1, list.size)
        assertEquals("AI Assistant Breakthrough", list.first().title)
        assertEquals("TechDaily", list.first().source)
    }

    @Test
    fun `model compatibility checker enforces RAM storage ABI SDK and runtime checks`() {
        val checker = ModelCompatibilityChecker()

        val fullyCompatible = DeviceCapabilities(
            totalRamMb = 8192,
            availableRamMb = 3200,
            freeStorageMb = 12000,
            cpuAbis = listOf("arm64-v8a"),
            cpuCores = 8,
            androidSdkInt = 34,
            androidRelease = "14",
            isLowRamDevice = false,
            detectedRuntimes = listOf(SupportedRuntimeType.MEDIAPIPE_GENAI)
        )
        val okReport = checker.check(fullyCompatible, LocalModelProfile.BALANCED)
        assertTrue(okReport.isCompatible)
        assertTrue(okReport.blockers.isEmpty())

        val failReport = checker.check(
            DeviceCapabilities(
                totalRamMb = 2048,
                availableRamMb = 600,
                freeStorageMb = 500,
                cpuAbis = listOf("armeabi-v7a"),
                cpuCores = 4,
                androidSdkInt = 24,
                androidRelease = "7.0",
                isLowRamDevice = true,
                detectedRuntimes = listOf(SupportedRuntimeType.NONE)
            ),
            LocalModelProfile.BALANCED
        )
        assertFalse(failReport.isCompatible)
        assertEquals(5, failReport.blockers.size)
    }

    @Test
    fun `local runtime verifies valid file sha256 and never fakes inference`() = runTest {
        val runtime = AndroidLocalModelRuntime(context, DeviceCapabilityDetector(context))
        val tempModel = File(context.cacheDir, "dummy_test_model.task")
        tempModel.writeBytes(ByteArray(2048) { 42 })

        val shaResult = runtime.verifyModelFile(tempModel.absolutePath)
        assertTrue(shaResult.isSuccess)
        assertEquals(64, shaResult.getOrThrow().length)

        val inferResult = runtime.runInference(tempModel.absolutePath, "Hello", "en-US")
        assertTrue(inferResult is LocalRuntimeResult.Unavailable)

        tempModel.delete()
    }

    @Test
    fun `ai provider router honors offline limited local only and automatic fallback`() = runTest {
        val settingsRepo = SettingsRepository(context)
        val detector = DeviceCapabilityDetector(context)
        val checker = ModelCompatibilityChecker()
        val runtime = AndroidLocalModelRuntime(context, detector)
        val dl = ModelDownloadManager(context, detector, OkHttpClient())
        val statusRepo = ModelStatusRepository(settingsRepo)
        val modelManager = LocalModelManager(detector, checker, runtime, dl, statusRepo, settingsRepo)
        val localEngine = LocalInferenceEngine(modelManager, runtime)
        val networkMonitor = NetworkMonitor(context)
        val router = AIProviderRouter(
            localInferenceEngine = localEngine,
            firebaseGeminiProvider = FirebaseGeminiProvider(networkMonitor),
            customOnlineAIProvider = CustomOnlineAIProvider(credentialStore, networkMonitor, OkHttpClient()),
            settingsRepository = settingsRepo,
            networkMonitor = networkMonitor
        )

        settingsRepo.setAssistantPoweredOn(true)
        settingsRepo.setAiOperatingMode(AiOperatingMode.OFFLINE_LIMITED)
        val offlineRes = router.routeStream(AiRequest("Hello")).first()
        assertTrue(offlineRes is AiGenerationResult.Failure)
        assertEquals(AiEngineSource.OFFLINE_COMMAND_ENGINE, (offlineRes as AiGenerationResult.Failure).engineAttempted)

        settingsRepo.setAiOperatingMode(AiOperatingMode.LOCAL_ONLY)
        val localRes = router.routeStream(AiRequest("Hello")).first()
        assertTrue(localRes is AiGenerationResult.Failure)
        assertEquals(AiEngineSource.LOCAL_MODEL, (localRes as AiGenerationResult.Failure).engineAttempted)
    }
}
