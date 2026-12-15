package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.online.configureAppCheck
import com.example.di.AppContainer
import com.example.navigation.AppNavigation
import com.example.settings.JarvisSettings
import com.example.ui.theme.JarvisTheme

class MainActivity : ComponentActivity() {
    private val appContainer: AppContainer by lazy { AppContainer(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val settings by appContainer.settingsRepository.settingsFlow
                .collectAsStateWithLifecycle(initialValue = JarvisSettings())

            JarvisTheme(darkTheme = settings.darkThemeEnabled) {
                AppNavigation(container = appContainer)
            }
        }
    }
}
