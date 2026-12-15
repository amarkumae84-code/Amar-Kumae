package com.example.memory

import android.content.Context
import com.example.R
import com.example.data.entities.MemoryCategory
import com.example.data.entities.MemoryEntity
import com.example.data.entities.MemorySource
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudMemoryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In is required before accessing cloud memory.")
    }

    fun isUserAuthenticated(): Boolean = !auth.currentUser?.uid.isNullOrBlank()

    fun currentUserIdOrNull(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    fun observeCloudMemories(): Flow<List<CloudMemory>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/memories"
        emitAll(
            db.collection("users").document(uid).collection("memories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudMemory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    suspend fun upsertMemory(memory: MemoryEntity): Result<Unit> {
        val sanitizedId = memory.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$sanitizedId"
        return try {
            val uid = requireUserId()
            require(sanitizedId.isNotBlank()) { "Memory ID cannot be blank." }
            val safeTitle = memory.title.trim().take(120)
            val safeContent = memory.content.trim().take(2000)
            require(safeTitle.isNotEmpty() && safeContent.isNotEmpty()) {
                "Memory title and content must not be blank."
            }
            val safeCategory = MemoryCategory.entries.firstOrNull { it.name == memory.category }?.name
                ?: MemoryCategory.CONTEXT.name
            val safeSource = MemorySource.entries.firstOrNull { it.name == memory.source }?.name
                ?: MemorySource.USER.name

            val docRef = db.collection("users").document(uid).collection("memories").document(sanitizedId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "content" to safeContent,
                        "category" to safeCategory,
                        "approved" to memory.approved,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "content" to safeContent,
                        "category" to safeCategory,
                        "source" to safeSource,
                        "approved" to memory.approved,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        val sanitizedId = memoryId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$sanitizedId"
        return try {
            val uid = requireUserId()
            require(sanitizedId.isNotBlank()) { "Memory ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("memories").document(sanitizedId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchAllCloudMemories(): Result<List<CloudMemory>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(
            IllegalStateException("Google Sign-In is required to sync cloud memories.")
        )
        val path = "users/$uid/memories"
        return try {
            val snapshot = db.collection("users").document(uid).collection("memories").get().await()
            val items = snapshot.toObjects(
                CloudMemory::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertConversationSummary(
        conversationId: String,
        title: String,
        summary: String,
        messageCount: Int
    ): Result<Unit> {
        val sanitizedId = conversationId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$sanitizedId"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().ifBlank { "Conversation" }.take(120)
            val safeSummary = summary.trim().take(500)
            val docRef = db.collection("users").document(uid).collection("conversations").document(sanitizedId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "summary" to safeSummary,
                        "messageCount" to messageCount.coerceAtLeast(0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "summary" to safeSummary,
                        "messageCount" to messageCount.coerceAtLeast(0),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
