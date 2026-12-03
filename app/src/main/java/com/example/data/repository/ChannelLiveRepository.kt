package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Channel
import com.example.data.model.ChannelSubscription
import com.example.data.model.LiveChatMessage
import com.example.data.model.ScheduleProgram
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChannelLiveRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeChannels(): Flow<List<Channel>> = flow {
        val uid = requireUserId()
        val path = "channels"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Channel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.liveNow }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeSchedule(channelId: String): Flow<List<ScheduleProgram>> = flow {
        val uid = requireUserId()
        val path = "channels/$channelId/schedule"
        emitAll(
            db.collection("channels").document(channelId)
                .collection("schedule")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduleProgram::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.sortOrder }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeLiveChat(channelId: String): Flow<List<LiveChatMessage>> = flow {
        val uid = requireUserId()
        val path = "channels/$channelId/chat"
        emitAll(
            db.collection("channels").document(channelId)
                .collection("chat")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiveChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeSubscriptions(userId: String): Flow<List<ChannelSubscription>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user subscription read refused" }
        val path = "users/$userId/subscriptions"
        emitAll(
            db.collection("users").document(userId)
                .collection("subscriptions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChannelSubscription::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun toggleSubscription(channel: Channel, currentlySubscribed: Boolean): Result<Unit> {
        val path = "channels/${channel.id}"
        return try {
            val uid = requireUserId()
            val channelRef = db.collection("channels").document(channel.id)
            val subRef = db.collection("users").document(uid)
                .collection("subscriptions").document(channel.id)
            val batch = db.batch()
            if (currentlySubscribed) {
                batch.delete(subRef)
                batch.update(channelRef, "subscriberCount", FieldValue.increment(-1))
            } else {
                batch.set(
                    subRef,
                    mapOf(
                        "channelId" to channel.id,
                        "channelName" to channel.name.take(80),
                        "avatarUrl" to channel.avatarUrl.take(1000),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(channelRef, "subscriberCount", FieldValue.increment(1))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendLiveChatMessage(
        channelId: String,
        message: String,
        authorName: String,
        authorPhotoUrl: String
    ): Result<Unit> {
        val trimmed = message.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= 500) { "Chat message invalid" }
        val docRef = db.collection("channels").document(channelId).collection("chat").document()
        return try {
            val uid = requireUserId()
            docRef.set(
                mapOf(
                    "channelId" to channelId,
                    "userId" to uid,
                    "authorName" to authorName.ifBlank { "İzleyici" }.take(60),
                    "authorPhotoUrl" to authorPhotoUrl.take(1000),
                    "message" to trimmed,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteChatMessage(channelId: String, messageId: String): Result<Unit> {
        val docRef = db.collection("channels").document(channelId)
            .collection("chat").document(messageId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveChannel(channel: Channel, existingId: String? = null): Result<String> {
        val col = db.collection("channels")
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            val uid = requireUserId()
            val cleanName = channel.name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Channel name required" }
            val fields = mutableMapOf<String, Any>(
                "name" to cleanName,
                "description" to channel.description.trim().take(1000),
                "avatarUrl" to channel.avatarUrl.trim().take(1000),
                "bannerUrl" to channel.bannerUrl.trim().take(1000),
                "liveStreamUrl" to channel.liveStreamUrl.trim().take(1000),
                "liveNow" to channel.liveNow,
                "currentProgramTitle" to channel.currentProgramTitle.trim().take(120),
                "nextProgramTitle" to channel.nextProgramTitle.trim().take(120),
                "scheduleSummary" to channel.scheduleSummary.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank()) {
                fields["subscriberCount"] = 0L
                fields["createdBy"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleChannelLive(channelId: String, liveNow: Boolean): Result<Unit> {
        val docRef = db.collection("channels").document(channelId)
        return try {
            requireUserId()
            docRef.update(
                mapOf(
                    "liveNow" to liveNow,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteChannel(channelId: String): Result<Unit> {
        val docRef = db.collection("channels").document(channelId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addScheduleProgram(program: ScheduleProgram): Result<Unit> {
        require(program.channelId.isNotBlank()) { "Channel ID required" }
        val docRef = db.collection("channels").document(program.channelId)
            .collection("schedule").document()
        return try {
            requireUserId()
            docRef.set(
                mapOf(
                    "channelId" to program.channelId,
                    "title" to program.title.trim().take(120),
                    "description" to program.description.trim().take(500),
                    "startTimeLabel" to program.startTimeLabel.trim().take(20),
                    "endTimeLabel" to program.endTimeLabel.trim().take(20),
                    "category" to program.category.trim().ifBlank { "Genel" }.take(40),
                    "sortOrder" to program.sortOrder.coerceIn(0L, 1000L),
                    "liveProgram" to program.liveProgram,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
