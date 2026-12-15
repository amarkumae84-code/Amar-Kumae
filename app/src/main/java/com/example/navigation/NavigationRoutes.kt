package com.example.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable data object Splash : AppRoute
    @Serializable data object Home : AppRoute
    @Serializable data object Character : AppRoute
    @Serializable data object Chat : AppRoute
    @Serializable data object Voice : AppRoute
    @Serializable data object ModelCenter : AppRoute
    @Serializable data object MemoryCenter : AppRoute
    @Serializable data object TaskCenter : AppRoute
    @Serializable data object AndroidControl : AppRoute
    @Serializable data object SettingsHub : AppRoute
    @Serializable data object ApiSettings : AppRoute
    @Serializable data object CharacterSettings : AppRoute
    @Serializable data object PrivacySettings : AppRoute
    @Serializable data object NotificationSettings : AppRoute
    @Serializable data object Diagnostics : AppRoute
    @Serializable data object About : AppRoute
}
