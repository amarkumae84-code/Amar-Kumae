package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.security.ApiCategory
import com.example.security.ConnectionStatus
import com.example.security.SecureCredentialStore
import com.example.security.SensitiveContentFilter
import com.example.security.TextCipher
import com.example.tasks.AndroidActionType
import com.example.tasks.CommandParser
import com.example.tasks.ParsedCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CommandParserAndSecurityTest {

    private class ReversingTestCipher : TextCipher {
        override fun encrypt(plainText: String): String = "ENC:${plainText.reversed()}"
        override fun decrypt(cipherText: String): String = cipherText.removePrefix("ENC:").reversed()
    }

    @Test
    fun `command parser handles Hindi and English system commands accurately`() {
        val dateCmd = CommandParser.parse("आज की तारीख बताओ") as ParsedCommand.ActionCommand
        assertEquals(AndroidActionType.DATE_TIME, dateCmd.actionType)
        assertFalse(dateCmd.requiresConfirmation)

        val settingsCmd = CommandParser.parse("सेटिंग्स खोलो") as ParsedCommand.ActionCommand
        assertEquals(AndroidActionType.OPEN_SETTINGS, settingsCmd.actionType)

        val cameraCmd = CommandParser.parse("Open Camera") as ParsedCommand.ActionCommand
        assertEquals(AndroidActionType.OPEN_CAMERA, cameraCmd.actionType)

        val dialCmd = CommandParser.parse("Call +919876543210") as ParsedCommand.ActionCommand
        assertEquals(AndroidActionType.OPEN_DIALER, dialCmd.actionType)
        assertEquals("+919876543210", dialCmd.targetPayload)
        assertTrue(dialCmd.requiresConfirmation)

        val weatherCmd = CommandParser.parse("What is the weather in Mumbai") as ParsedCommand.ActionCommand
        assertEquals(AndroidActionType.CHECK_WEATHER, weatherCmd.actionType)
        assertEquals("Mumbai", weatherCmd.targetPayload)

        val reminderCmd = CommandParser.parse("Remind me to drink water") as ParsedCommand.ActionCommand
        assertEquals(AndroidActionType.CREATE_REMINDER, reminderCmd.actionType)
        assertEquals("drink water", reminderCmd.targetPayload)

        val chatCmd = CommandParser.parse("भारत की राजधानी क्या है?")
        assertTrue(chatCmd is ParsedCommand.ConversationalQuery)
    }

    @Test
    fun `sensitive content filter blocks passwords OTPs and API tokens`() {
        assertTrue(SensitiveContentFilter.validateForMemory("Pass", "password: mySecret123").isFailure)
        assertTrue(SensitiveContentFilter.validateForMemory("OTP", "My OTP: 482910").isFailure)
        assertTrue(SensitiveContentFilter.validateForMemory("Key", "sk-1234567890abcdefghijklmno").isFailure)
        assertTrue(SensitiveContentFilter.validateForMemory("Bearer", "Bearer abcdefghij123456").isFailure)
        assertTrue(SensitiveContentFilter.validateForMemory("", "valid").isFailure)
        assertTrue(SensitiveContentFilter.validateForMemory("Preference", "Prefers sweet Hindi voice replies").isSuccess)
    }

    @Test
    fun `secure credential store encrypts keys enforces HTTPS and tracks connection state`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SecureCredentialStore(context, ReversingTestCipher())
        store.clearAllSecrets()

        // HTTP endpoint rejected
        val httpAttempt = store.saveConfig(
            category = ApiCategory.WEATHER,
            providerName = "OpenWeather",
            endpoint = "http://api.openweathermap.org/data/2.5/weather",
            modelIdentifier = "metric",
            rawApiKey = "secret_key_123"
        )
        assertTrue(httpAttempt.isFailure)

        // Valid HTTPS config saved encrypted
        val saved = store.saveConfig(
            category = ApiCategory.WEATHER,
            providerName = "OpenWeather",
            endpoint = "https://api.openweathermap.org/data/2.5/weather",
            modelIdentifier = "metric",
            rawApiKey = "secret_key_123"
        )
        assertTrue(saved.isSuccess)
        assertEquals(ConnectionStatus.SAVED_UNTESTED, saved.getOrThrow().status)
        assertEquals("secret_key_123", store.getDecryptedApiKey(ApiCategory.WEATHER))

        // Connection status transitions
        store.updateConnectionResult(ApiCategory.WEATHER, connected = true, errorMessage = null)
        assertEquals(ConnectionStatus.CONNECTED, store.getConfig(ApiCategory.WEATHER).status)

        store.updateConnectionResult(ApiCategory.WEATHER, connected = false, errorMessage = "401 Unauthorized")
        assertEquals(ConnectionStatus.ERROR, store.getConfig(ApiCategory.WEATHER).status)
        assertEquals("401 Unauthorized", store.getConfig(ApiCategory.WEATHER).lastError)

        // Remove clears config
        store.removeConfig(ApiCategory.WEATHER)
        assertEquals(ConnectionStatus.NOT_CONFIGURED, store.getConfig(ApiCategory.WEATHER).status)
        assertNull(store.getDecryptedApiKey(ApiCategory.WEATHER))
    }
}
