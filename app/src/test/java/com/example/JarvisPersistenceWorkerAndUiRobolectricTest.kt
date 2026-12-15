package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.android.AndroidIntentResolver
import com.example.data.entities.ConversationEntity
import com.example.data.entities.MemoryCategory
import com.example.data.entities.MemoryEntity
import com.example.data.entities.MessageEntity
import com.example.data.entities.TaskEntity
import com.example.data.entities.TaskStatus
import com.example.database.AppDatabase
import com.example.di.AppContainer
import com.example.navigation.AppNavigation
import com.example.settings.SettingsRepository
import com.example.ui.theme.JarvisTheme
import com.example.worker.BackgroundRefreshWorker
import com.example.worker.MemorySyncWorker
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JarvisPersistenceWorkerAndUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `room database persists memories conversations cascade messages and tasks`() = runTest {
        val memory = MemoryEntity(
            id = "mem_1",
            title = "Hindi Tone",
            content = "User prefers sweet Hindi responses",
            category = MemoryCategory.PREFERENCE.name
        )
        db.memoryDao().upsert(memory)
        assertEquals(1, db.memoryDao().observeAllMemories().first().size)

        val conv = ConversationEntity(id = "c1", title = "Morning")
        db.conversationDao().upsert(conv)
        db.messageDao().insert(
            MessageEntity(id = "m1", conversationId = "c1", role = "USER", content = "नमस्ते")
        )
        assertEquals(1, db.messageDao().getMessagesForConversation("c1").size)

        db.conversationDao().deleteById("c1")
        assertEquals(0, db.messageDao().getMessagesForConversation("c1").size)

        val task = TaskEntity(
            id = "t1",
            title = "Open Settings",
            description = "Settings action",
            actionType = "OPEN_SETTINGS",
            status = TaskStatus.PENDING.name
        )
        db.taskDao().upsert(task)
        db.taskDao().upsert(
            task.copy(
                status = TaskStatus.COMPLETED.name,
                resultMessage = "Done",
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        val updated = db.taskDao().getById("t1")
        assertNotNull(updated)
        assertEquals(TaskStatus.COMPLETED.name, updated?.status)
    }

    @Test
    fun `workmanager workers return success when disabled by user preferences`() = runTest {
        val settingsRepo = SettingsRepository(context)
        settingsRepo.setCloudSyncEnabled(false)
        settingsRepo.setBackgroundRefreshEnabled(false)

        val syncWorker = TestListenableWorkerBuilder<MemorySyncWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), syncWorker.doWork())

        val refreshWorker = TestListenableWorkerBuilder<BackgroundRefreshWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), refreshWorker.doWork())
    }

    @Test
    fun `android intent resolver constructs valid system intents`() {
        val resolver = AndroidIntentResolver(context)
        assertEquals(Intent.ACTION_DIAL, resolver.resolveDialerIntent("9876543210").action)
        assertEquals(Intent.ACTION_VIEW, resolver.resolveBrowserIntent("https://example.com").action)
        assertEquals(Intent.ACTION_CHOOSER, resolver.resolveShareIntent("Hello JARVIS").action)
    }

    @Test
    fun `app navigation renders home chat voice and settings tabs`() {
        val container = AppContainer(context)
        composeRule.setContent {
            JarvisTheme(darkTheme = true) {
                AppNavigation(container = container, skipSplashForTest = true)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("power_toggle_button").assertIsDisplayed()

        // Navigate to Chat tab & test local offline date command
        composeRule.onNodeWithTag("tab_chat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("chat_input_field").performTextInput("आज की तारीख बताओ")
        composeRule.onNodeWithTag("chat_send_button").performClick()
        composeRule.waitForIdle()

        // Navigate to Voice & SettingsHub
        composeRule.onNodeWithTag("tab_voice").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_screen").assertIsDisplayed()
        assertTrue(true)
    }
}
