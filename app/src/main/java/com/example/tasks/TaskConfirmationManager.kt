package com.example.tasks

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PendingActionConfirmation(
    val id: String,
    val actionType: AndroidActionType,
    val title: String,
    val description: String,
    val payload: String?
)

class TaskConfirmationManager {
    private val _pendingConfirmation = MutableStateFlow<PendingActionConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingActionConfirmation?> = _pendingConfirmation.asStateFlow()

    fun requestConfirmation(confirmation: PendingActionConfirmation) {
        _pendingConfirmation.value = confirmation
    }

    fun dismiss() {
        _pendingConfirmation.value = null
    }
}
