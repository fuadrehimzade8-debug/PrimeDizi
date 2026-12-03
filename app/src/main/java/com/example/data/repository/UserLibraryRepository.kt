package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AppNotification
import com.example.data.model.Playlist
import com.example.data.model.StreamingTitle
import com.example.data.model.UserProfile
import com.example.data.model.WatchHistoryItem
import com.example.data.model.WatchlistItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class UserLibraryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "fdbs862@gmail.com"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Boolean> {
        val docRef = db.collection("users").document(user.uid)
        return try {
            val isBootstrapAdmin = user.isEmailVerified && user.email == BOOTSTRAP_ADMIN_EMAIL
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val role = if (isBootstrapAdmin) "admin" else "user"
                val displayName = (user.displayName ?: user.email?.substringBefore("@") ?: "PrimeDizi")
                    .trim().ifBlank { "PrimeDizi" }.take(60)
                val payload = mutableMapOf<String, Any?>(
                    "userId" to user.uid,
                    "displayName" to displayName,
                    "email" to (user.email ?: "").take(120),
                    "photoUrl" to (user.photoUrl?.toString() ?: "").take(1000),
                    "role" to role,
                    "banned" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.set(payload).await()

                if (isBootstrapAdmin) {
                    db.collection("admins").document(user.uid).set(
                        mapOf(
                            "userId" to user.uid,
                            "email" to (user.email ?: BOOTSTRAP_ADMIN_EMAIL),
                            "grantedBy" to user.uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val adminDocExists = try {
                db.collection("admins").document(user.uid).get().await().exists()
            } catch (_: Exception) {
                false
            }
            Result.success(isBootstrapAdmin || adminDocExists)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user profile read refused" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeIsAdmin(userId: String): Flow<Boolean> = flow {
        val uid = requireUserId()
        val user = auth.currentUser
        val bootstrap = user?.isEmailVerified == true && user.email == BOOTSTRAP_ADMIN_EMAIL
        val path = "admins/$userId"
        emitAll(
            db.collection("admins").document(userId)
                .snapshots()
                .map { snapshot -> bootstrap || snapshot.exists() }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeWatchlist(userId: String): Flow<List<WatchlistItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user watchlist read refused" }
        val path = "users/$userId/watchlist"
        emitAll(
            db.collection("users").document(userId)
                .collection("watchlist")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchlistItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeHistory(userId: String): Flow<List<WatchHistoryItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user history read refused" }
        val path = "users/$userId/history"
        emitAll(
            db.collection("users").document(userId)
                .collection("history")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchHistoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePlaylists(userId: String): Flow<List<Playlist>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user playlists read refused" }
        val path = "users/$userId/playlists"
        emitAll(
            db.collection("users").document(userId)
                .collection("playlists")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Playlist::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user notifications read refused" }
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId)
                .collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun updateProfile(displayName: String, photoUrl: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val verifiedUid = requireUserId()
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Display name required" }
            db.collection("users").document(verifiedUid)
                .update(
                    mapOf(
                        "displayName" to cleanName,
                        "photoUrl" to photoUrl.trim().take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWatchlistFlags(
        title: StreamingTitle,
        favorite: Boolean,
        watchLater: Boolean
    ): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/watchlist/${title.id}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("watchlist").document(title.id)
            if (!favorite && !watchLater) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "titleId" to title.id,
                        "titleName" to title.title.take(120),
                        "posterUrl" to title.posterUrl.take(1000),
                        "titleType" to title.type,
                        "favorite" to favorite,
                        "watchLater" to watchLater,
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

    suspend fun saveWatchHistory(item: WatchHistoryItem): Result<Unit> {
        val sanitizedKey = buildString {
            append(item.titleId)
            if (item.episodeId.isNotBlank()) {
                append("_")
                append(item.episodeId)
            }
        }.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/history/$sanitizedKey"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("history").document(sanitizedKey)
                .set(
                    mapOf(
                        "titleId" to item.titleId,
                        "episodeId" to item.episodeId,
                        "titleName" to item.titleName.ifBlank { "PrimeDizi" }.take(120),
                        "episodeTitle" to item.episodeTitle.take(120),
                        "posterUrl" to item.posterUrl.take(1000),
                        "videoUrl" to item.videoUrl.take(1000),
                        "positionMs" to item.positionMs.coerceAtLeast(0L),
                        "durationMs" to item.durationMs.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHistoryItem(historyId: String): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/history/$historyId"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("history").document(historyId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createPlaylist(name: String, description: String, initialTitleId: String? = null): Result<Unit> {
        val cleanName = name.trim().take(80)
        require(cleanName.isNotEmpty()) { "Playlist name required" }
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("playlists").document()
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(300),
                    "titleIds" to if (initialTitleId.isNullOrBlank()) emptyList() else listOf(initialTitleId),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/playlists")
            Result.failure(e)
        }
    }

    suspend fun toggleTitleInPlaylist(playlist: Playlist, titleId: String): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/playlists/${playlist.id}"
        return try {
            val uid = requireUserId()
            val nextIds = if (playlist.titleIds.contains(titleId)) {
                playlist.titleIds.filterNot { it == titleId }
            } else {
                (playlist.titleIds + titleId).distinct().take(50)
            }
            db.collection("users").document(uid)
                .collection("playlists").document(playlist.id)
                .update(
                    mapOf(
                        "titleIds" to nextIds,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/playlists/$playlistId"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("playlists").document(playlistId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushNotification(title: String, body: String, targetTitleId: String = ""): Result<Unit> {
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document()
            docRef.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(400),
                    "targetTitleId" to targetTitleId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/notifications")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications/$notifId"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("notifications").document(notifId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setUserAdminStatus(targetUser: UserProfile, makeAdmin: Boolean): Result<Unit> {
        val userPath = "users/${targetUser.userId}"
        return try {
            val adminUid = requireUserId()
            val userRef = db.collection("users").document(targetUser.userId)
            val adminRef = db.collection("admins").document(targetUser.userId)
            userRef.update(
                mapOf(
                    "role" to if (makeAdmin) "admin" else "user",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (makeAdmin) {
                adminRef.set(
                    mapOf(
                        "userId" to targetUser.userId,
                        "email" to targetUser.email.take(120),
                        "grantedBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                adminRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userPath)
            Result.failure(e)
        }
    }

    suspend fun setUserBanned(targetUserId: String, banned: Boolean): Result<Unit> {
        val userPath = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "banned" to banned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userPath)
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
