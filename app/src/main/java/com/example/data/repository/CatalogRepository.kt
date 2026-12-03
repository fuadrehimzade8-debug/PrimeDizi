package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Comment
import com.example.data.model.Episode
import com.example.data.model.StreamingTitle
import com.example.data.model.TitleType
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

class CatalogRepository(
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

    fun observeTitles(): Flow<List<StreamingTitle>> = flow {
        val uid = requireUserId()
        val path = "titles"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StreamingTitle::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeTitle(titleId: String): Flow<StreamingTitle?> = flow {
        val uid = requireUserId()
        val path = "titles/$titleId"
        emitAll(
            db.collection("titles").document(titleId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        StreamingTitle::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeEpisodes(titleId: String): Flow<List<Episode>> = flow {
        val uid = requireUserId()
        val path = "titles/$titleId/episodes"
        emitAll(
            db.collection("titles").document(titleId)
                .collection("episodes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Episode::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeIsLiked(titleId: String): Flow<Boolean> = flow {
        val uid = requireUserId()
        val path = "titles/$titleId/likes/$uid"
        emitAll(
            db.collection("titles").document(titleId)
                .collection("likes").document(uid)
                .snapshots()
                .map { it.exists() }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeComments(titleId: String): Flow<List<Comment>> = flow {
        val uid = requireUserId()
        val path = "titles/$titleId/comments"
        emitAll(
            db.collection("titles").document(titleId)
                .collection("comments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Comment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun incrementTitleView(titleId: String): Result<Unit> {
        val path = "titles/$titleId"
        return try {
            requireUserId()
            db.collection("titles").document(titleId)
                .update("viewCount", FieldValue.increment(1))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementEpisodeView(titleId: String, episodeId: String): Result<Unit> {
        val path = "titles/$titleId/episodes/$episodeId"
        return try {
            requireUserId()
            db.collection("titles").document(titleId)
                .collection("episodes").document(episodeId)
                .update("viewCount", FieldValue.increment(1))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(titleId: String, currentlyLiked: Boolean): Result<Unit> {
        val path = "titles/$titleId/likes"
        return try {
            val uid = requireUserId()
            val titleRef = db.collection("titles").document(titleId)
            val likeRef = titleRef.collection("likes").document(uid)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                batch.update(titleRef, "likeCount", FieldValue.increment(-1))
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(titleRef, "likeCount", FieldValue.increment(1))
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

    suspend fun addComment(
        titleId: String,
        parentCommentId: String,
        text: String,
        authorName: String,
        authorPhotoUrl: String
    ): Result<Unit> {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= 1000) { "Comment text invalid length" }
        val docRef = db.collection("titles").document(titleId).collection("comments").document()
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "titleId" to titleId,
                "parentCommentId" to parentCommentId,
                "userId" to uid,
                "authorName" to authorName.ifBlank { "PrimeDizi Kullanıcısı" }.take(60),
                "authorPhotoUrl" to authorPhotoUrl.take(1000),
                "text" to trimmed,
                "likeCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(titleId: String, commentId: String): Result<Unit> {
        val docRef = db.collection("titles").document(titleId).collection("comments").document(commentId)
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

    suspend fun saveTitle(title: StreamingTitle, existingId: String? = null): Result<String> {
        val col = db.collection("titles")
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            val uid = requireUserId()
            val cleanTitle = title.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty" }

            val baseFields = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "description" to title.description.trim().take(3000),
                "type" to title.type.ifBlank { TitleType.SERIES.value },
                "category" to title.category.trim().ifBlank { "Dram" }.take(50),
                "posterUrl" to title.posterUrl.trim().take(1000),
                "bannerUrl" to title.bannerUrl.trim().take(1000),
                "trailerUrl" to title.trailerUrl.trim().take(1000),
                "videoUrl" to title.videoUrl.trim().take(1000),
                "videoUrl720" to title.videoUrl720?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "videoUrl480" to title.videoUrl480?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "videoUrl360" to title.videoUrl360?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "subtitleUrl" to title.subtitleUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "cast" to title.cast.map { it.trim() }.filter { it.isNotEmpty() }.take(25),
                "releaseYear" to title.releaseYear.coerceIn(1900L, 2100L),
                "durationMinutes" to title.durationMinutes.coerceIn(0L, 1000L),
                "rating" to title.rating.trim().ifBlank { "13+" }.take(20),
                "channelId" to title.channelId.trim().take(128),
                "channelName" to title.channelName.trim().take(100),
                "featured" to title.featured,
                "trending" to title.trending,
                "offlineAvailable" to title.offlineAvailable,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (existingId.isNullOrBlank()) {
                baseFields["viewCount"] = 0L
                baseFields["likeCount"] = 0L
                baseFields["createdBy"] = uid
                baseFields["createdAt"] = FieldValue.serverTimestamp()
                val filtered = baseFields.filterValues { it != null }.mapValues { it.value!! }
                docRef.set(filtered).await()
            } else {
                val filtered = baseFields.filterValues { it != null }.mapValues { it.value!! }
                docRef.update(filtered).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteTitle(titleId: String): Result<Unit> {
        val docRef = db.collection("titles").document(titleId)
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

    suspend fun saveEpisode(episode: Episode, existingId: String? = null): Result<String> {
        require(episode.titleId.isNotBlank()) { "Parent titleId required" }
        val col = db.collection("titles").document(episode.titleId).collection("episodes")
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            requireUserId()
            val cleanTitle = episode.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Episode title cannot be empty" }

            val fields = mutableMapOf<String, Any?>(
                "titleId" to episode.titleId,
                "seasonNumber" to episode.seasonNumber.coerceIn(1L, 100L),
                "episodeNumber" to episode.episodeNumber.coerceIn(1L, 500L),
                "title" to cleanTitle,
                "description" to episode.description.trim().take(2000),
                "durationMinutes" to episode.durationMinutes.coerceIn(0L, 500L),
                "thumbnailUrl" to episode.thumbnailUrl.trim().take(1000),
                "videoUrl" to episode.videoUrl.trim().take(1000),
                "videoUrl720" to episode.videoUrl720?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "videoUrl480" to episode.videoUrl480?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "videoUrl360" to episode.videoUrl360?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "subtitleUrl" to episode.subtitleUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "offlineAvailable" to episode.offlineAvailable,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank()) {
                fields["viewCount"] = 0L
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields.filterValues { it != null }.mapValues { it.value!! }).await()
            } else {
                docRef.update(fields.filterValues { it != null }.mapValues { it.value!! }).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteEpisode(titleId: String, episodeId: String): Result<Unit> {
        val docRef = db.collection("titles").document(titleId)
            .collection("episodes").document(episodeId)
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

    suspend fun seedStarterCatalog(): Result<Unit> {
        return try {
            val uid = requireUserId()

            val channelPrimeRef = db.collection("channels").document("primedizi_orijinal")
            val channelCinemaRef = db.collection("channels").document("primedizi_sinema")
            channelPrimeRef.set(
                mapOf(
                    "name" to "PrimeDizi Orijinal TV",
                    "description" to "7/24 Özel Diziler, Yerli Yapımlar ve Canlı Yayınlar",
                    "avatarUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg",
                    "bannerUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/TearsOfSteel.jpg",
                    "subscriberCount" to 1240L,
                    "liveStreamUrl" to "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    "liveNow" to true,
                    "currentProgramTitle" to "Boğazın Gölgesinde — 1. Bölüm Özel",
                    "nextProgramTitle" to "Gece Sineması: Çelik Gözyaşları",
                    "scheduleSummary" to "7/24 Kesintisiz HD Yayın",
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            channelCinemaRef.set(
                mapOf(
                    "name" to "PrimeDizi Sinema HD",
                    "description" to "Günün 24 saati seçkin filmler ve fragman kuşağı",
                    "avatarUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/Sintel.jpg",
                    "bannerUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/SubaruOutbackOnStreetAndDirt.jpg",
                    "subscriberCount" to 890L,
                    "liveStreamUrl" to "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
                    "liveNow" to true,
                    "currentProgramTitle" to "Sintel — Yönetmenin Kurgusu",
                    "nextProgramTitle" to "Belgesel Kuşağı",
                    "scheduleSummary" to "Her Akşam 20:00 Prime Kuşak",
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // EPG Schedule items
            val epgItems = listOf(
                Triple("epg_1", "18:00", "19:30") to Pair("Akşam Bülteni ve Dizi Özetleri", false),
                Triple("epg_2", "19:30", "21:30") to Pair("Boğazın Gölgesinde — Canlı Özel", true),
                Triple("epg_3", "21:30", "23:45") to Pair("Gece Sineması: Çelik Gözyaşları", false)
            )
            epgItems.forEachIndexed { idx, (timeTriple, titlePair) ->
                channelPrimeRef.collection("schedule").document(timeTriple.first).set(
                    mapOf(
                        "channelId" to "primedizi_orijinal",
                        "title" to titlePair.first,
                        "description" to "PrimeDizi HD yayın kuşağı",
                        "startTimeLabel" to timeTriple.second,
                        "endTimeLabel" to timeTriple.third,
                        "category" to "Dizi & Sinema",
                        "sortOrder" to (idx + 1).toLong(),
                        "liveProgram" to titlePair.second,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Starter Series 1
            val series1Ref = db.collection("titles").document("bogazin_golgesinde")
            series1Ref.set(
                mapOf(
                    "title" to "Boğazın Gölgesinde",
                    "description" to "İstanbul'un karanlık sokaklarında gizemli bir kayıp dosyasını araştıran komiser Kemal ve ekibinin nefes kesen mücadelesi.",
                    "type" to TitleType.SERIES.value,
                    "category" to "Polisiye",
                    "posterUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/TearsOfSteel.jpg",
                    "bannerUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/TearsOfSteel.jpg",
                    "trailerUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                    "videoUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                    "videoUrl720" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                    "videoUrl480" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                    "videoUrl360" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                    "cast" to listOf("Mert Yılmaz", "Zeynep Arslan", "Emre Karahan", "Selin Demir"),
                    "releaseYear" to 2026L,
                    "durationMinutes" to 48L,
                    "rating" to "16+",
                    "channelId" to "primedizi_orijinal",
                    "channelName" to "PrimeDizi Orijinal TV",
                    "viewCount" to 18420L,
                    "likeCount" to 1420L,
                    "featured" to true,
                    "trending" to true,
                    "offlineAvailable" to true,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            series1Ref.collection("episodes").document("s1_e1").set(
                mapOf(
                    "titleId" to "bogazin_golgesinde",
                    "seasonNumber" to 1L,
                    "episodeNumber" to 1L,
                    "title" to "1. Bölüm: Fırtına Öncesi",
                    "description" to "Boğaz kıyısında bulunan gizemli ipucu tüm dengeleri değiştirir.",
                    "durationMinutes" to 48L,
                    "thumbnailUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/TearsOfSteel.jpg",
                    "videoUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                    "videoUrl720" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                    "videoUrl480" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                    "videoUrl360" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                    "viewCount" to 9200L,
                    "offlineAvailable" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            series1Ref.collection("episodes").document("s1_e2").set(
                mapOf(
                    "titleId" to "bogazin_golgesinde",
                    "seasonNumber" to 1L,
                    "episodeNumber" to 2L,
                    "title" to "2. Bölüm: İkinci İz",
                    "description" to "Soruşturma derinleştikçe beklenmedik isimler ortaya çıkar.",
                    "durationMinutes" to 51L,
                    "thumbnailUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerBlazes.jpg",
                    "videoUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                    "viewCount" to 6400L,
                    "offlineAvailable" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Starter Movie 1
            db.collection("titles").document("sintel_destani").set(
                mapOf(
                    "title" to "Sintel: Ejderha Yolu",
                    "description" to "Genç bir gezginin kayıp yavru ejderhasını bulmak için çıktığı destansı ve duygusal macera.",
                    "type" to TitleType.MOVIE.value,
                    "category" to "Fantastik",
                    "posterUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/Sintel.jpg",
                    "bannerUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/Sintel.jpg",
                    "trailerUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
                    "videoUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                    "cast" to listOf("Halina Reijn", "Thom Hoffman"),
                    "releaseYear" to 2025L,
                    "durationMinutes" to 95L,
                    "rating" to "13+",
                    "channelId" to "primedizi_sinema",
                    "channelName" to "PrimeDizi Sinema HD",
                    "viewCount" to 24500L,
                    "likeCount" to 2190L,
                    "featured" to true,
                    "trending" to true,
                    "offlineAvailable" to true,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Starter Series 2
            val series2Ref = db.collection("titles").document("kuzey_yildizi_serisi")
            series2Ref.set(
                mapOf(
                    "title" to "Kuzey Işıkları",
                    "description" to "Bakü'den İstanbul'a uzanan iki ailenin sıradışı kesişen hikayesi.",
                    "type" to TitleType.SERIES.value,
                    "category" to "Dram",
                    "posterUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ElephantsDream.jpg",
                    "bannerUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg",
                    "trailerUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoy.mp4",
                    "videoUrl" to "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    "cast" to listOf("Kamran Əliyev", "Aysel Məmmədova", "Deniz Aksoy"),
                    "releaseYear" to 2026L,
                    "durationMinutes" to 44L,
                    "rating" to "Genel",
                    "channelId" to "primedizi_orijinal",
                    "channelName" to "PrimeDizi Orijinal TV",
                    "viewCount" to 12100L,
                    "likeCount" to 940L,
                    "featured" to false,
                    "trending" to true,
                    "offlineAvailable" to false,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            series2Ref.collection("episodes").document("s1_e1").set(
                mapOf(
                    "titleId" to "kuzey_yildizi_serisi",
                    "seasonNumber" to 1L,
                    "episodeNumber" to 1L,
                    "title" to "1. Bölüm: İlk Karşılaşma",
                    "description" to "Havaalanındaki tesadüf iki hayatı sonsuza dek değiştirir.",
                    "durationMinutes" to 44L,
                    "thumbnailUrl" to "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg",
                    "videoUrl" to "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    "viewCount" to 7200L,
                    "offlineAvailable" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "titles/seed")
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
