package com.example.memory

import com.example.data.entities.ConversationEntity
import com.example.data.entities.MemoryCategory
import com.example.data.entities.MemoryEntity
import com.example.data.entities.MemorySource
import com.example.data.entities.MessageEntity
import com.example.data.entities.SyncState
import com.example.database.ConversationDao
import com.example.database.MemoryDao
import com.example.database.MessageDao
import com.example.security.SensitiveContentFilter
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class MemoryRepository(
    private val memoryDao: MemoryDao,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao
) {
    fun observeAllMemories(): Flow<List<MemoryEntity>> = memoryDao.observeAllMemories()

    fun searchMemories(query: String): Flow<List<MemoryEntity>> =
        if (query.isBlank()) memoryDao.observeAllMemories() else memoryDao.searchMemories(query.trim())

    fun observeConversations(): Flow<List<ConversationEntity>> = conversationDao.observeConversations()

    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> =
        messageDao.observeMessagesForConversation(conversationId)

    suspend fun getMessages(conversationId: String): List<MessageEntity> =
        messageDao.getMessagesForConversation(conversationId)

    suspend fun saveMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        source: MemorySource = MemorySource.USER,
        approved: Boolean = true,
        cloudSyncEnabled: Boolean = false
    ): Result<MemoryEntity> {
        val validation = SensitiveContentFilter.validateForMemory(title, content)
        if (validation.isFailure) {
            return Result.failure(validation.exceptionOrNull()!!)
        }
        val now = System.currentTimeMillis()
        val entity = MemoryEntity(
            id = "mem_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            title = title.trim().take(120),
            content = content.trim().take(2000),
            category = category.name,
            source = source.name,
            approved = approved,
            syncState = if (cloudSyncEnabled) SyncState.PENDING_SYNC.name else SyncState.LOCAL_ONLY.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        memoryDao.upsert(entity)
        return Result.success(entity)
    }

    suspend fun updateMemory(
        memoryId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        cloudSyncEnabled: Boolean
    ): Result<MemoryEntity> {
        val validation = SensitiveContentFilter.validateForMemory(title, content)
        if (validation.isFailure) {
            return Result.failure(validation.exceptionOrNull()!!)
        }
        val existing = memoryDao.getById(memoryId)
            ?: return Result.failure(IllegalArgumentException("Memory not found."))
        val updated = existing.copy(
            title = title.trim().take(120),
            content = content.trim().take(2000),
            category = category.name,
            syncState = if (cloudSyncEnabled) SyncState.PENDING_SYNC.name else SyncState.LOCAL_ONLY.name,
            lastSyncError = null,
            updatedAtMillis = System.currentTimeMillis()
        )
        memoryDao.upsert(updated)
        return Result.success(updated)
    }

    suspend fun deleteLocalMemory(memoryId: String) {
        memoryDao.deleteById(memoryId)
    }

    suspend fun markSyncResult(memoryId: String, synced: Boolean, error: String?) {
        val existing = memoryDao.getById(memoryId) ?: return
        memoryDao.upsert(
            existing.copy(
                syncState = if (synced) SyncState.SYNCED.name else SyncState.SYNC_FAILED.name,
                lastSyncError = if (synced) null else error
            )
        )
    }

    suspend fun getPendingSyncMemories(): List<MemoryEntity> = memoryDao.getPendingSyncMemories()

    suspend fun upsertFromCloud(cloud: CloudMemory) {
        val local = memoryDao.getById(cloud.id)
        val cloudUpdated = cloud.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        val cloudCreated = cloud.createdAt?.toDate()?.time ?: cloudUpdated
        // Conflict resolution: keep newest timestamp when local also has pending changes
        if (local != null && local.syncState == SyncState.PENDING_SYNC.name && local.updatedAtMillis > cloudUpdated) {
            return
        }
        memoryDao.upsert(
            MemoryEntity(
                id = cloud.id,
                title = cloud.title,
                content = cloud.content,
                category = cloud.category,
                source = cloud.source,
                approved = cloud.approved,
                syncState = SyncState.SYNCED.name,
                lastSyncError = null,
                createdAtMillis = local?.createdAtMillis ?: cloudCreated,
                updatedAtMillis = maxOf(local?.updatedAtMillis ?: 0L, cloudUpdated)
            )
        )
    }

    suspend fun ensureConversation(conversationId: String, title: String = "Current Session"): ConversationEntity {
        val existing = conversationDao.getById(conversationId)
        if (existing != null) return existing
        val now = System.currentTimeMillis()
        val created = ConversationEntity(
            id = conversationId,
            title = title,
            summary = "",
            cloudSynced = false,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        conversationDao.upsert(created)
        return created
    }

    suspend fun appendMessage(
        conversationId: String,
        role: String,
        content: String,
        engineUsed: String
    ): MessageEntity {
        val now = System.currentTimeMillis()
        val conv = ensureConversation(conversationId)
        val updatedTitle = if (conv.title == "Current Session" && role == "USER") {
            content.trim().take(48).ifBlank { conv.title }
        } else {
            conv.title
        }
        conversationDao.upsert(
            conv.copy(
                title = updatedTitle,
                summary = content.trim().take(240),
                updatedAtMillis = now
            )
        )
        val message = MessageEntity(
            id = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            conversationId = conversationId,
            role = role,
            content = content,
            engineUsed = engineUsed,
            timestampMillis = now
        )
        messageDao.insert(message)
        return message
    }

    suspend fun clearConversation(conversationId: String) {
        messageDao.deleteByConversation(conversationId)
        conversationDao.deleteById(conversationId)
    }

    suspend fun clearAllLocalMemoryAndChats() {
        memoryDao.clearAll()
        conversationDao.clearAll()
    }
}
