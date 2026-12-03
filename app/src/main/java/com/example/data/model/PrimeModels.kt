package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TitleType(val value: String) {
    SERIES("series"),
    MOVIE("movie"),
    VIDEO("video");

    companion object {
        fun fromValue(raw: String?): TitleType =
            entries.firstOrNull { it.value == raw } ?: SERIES
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val role: String = "user",
    val banned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StreamingTitle(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val type: String = TitleType.SERIES.value,
    val category: String = "",
    val posterUrl: String = "",
    val bannerUrl: String = "",
    val trailerUrl: String = "",
    val videoUrl: String = "",
    val videoUrl720: String? = null,
    val videoUrl480: String? = null,
    val videoUrl360: String? = null,
    val subtitleUrl: String? = null,
    val cast: List<String> = emptyList(),
    val releaseYear: Long = 2026L,
    val durationMinutes: Long = 0L,
    val rating: String = "13+",
    val channelId: String = "",
    val channelName: String = "",
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val featured: Boolean = false,
    val trending: Boolean = false,
    val offlineAvailable: Boolean = false,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun titleTypeEnum(): TitleType = TitleType.fromValue(type)

    fun resolveVideoUrlForQuality(quality: String): String {
        val candidate = when (quality) {
            "720p" -> videoUrl720
            "480p" -> videoUrl480
            "360p" -> videoUrl360
            else -> videoUrl
        }
        return if (!candidate.isNullOrBlank()) candidate else videoUrl
    }
}

@Keep
@IgnoreExtraProperties
data class Episode(
    @DocumentId val id: String = "",
    val titleId: String = "",
    val seasonNumber: Long = 1L,
    val episodeNumber: Long = 1L,
    val title: String = "",
    val description: String = "",
    val durationMinutes: Long = 45L,
    val thumbnailUrl: String = "",
    val videoUrl: String = "",
    val videoUrl720: String? = null,
    val videoUrl480: String? = null,
    val videoUrl360: String? = null,
    val subtitleUrl: String? = null,
    val viewCount: Long = 0L,
    val offlineAvailable: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolveVideoUrlForQuality(quality: String): String {
        val candidate = when (quality) {
            "720p" -> videoUrl720
            "480p" -> videoUrl480
            "360p" -> videoUrl360
            else -> videoUrl
        }
        return if (!candidate.isNullOrBlank()) candidate else videoUrl
    }
}

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val titleId: String = "",
    val parentCommentId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val text: String = "",
    val likeCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val avatarUrl: String = "",
    val bannerUrl: String = "",
    val subscriberCount: Long = 0L,
    val liveStreamUrl: String = "",
    val liveNow: Boolean = false,
    val currentProgramTitle: String = "",
    val nextProgramTitle: String = "",
    val scheduleSummary: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScheduleProgram(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val title: String = "",
    val description: String = "",
    val startTimeLabel: String = "",
    val endTimeLabel: String = "",
    val category: String = "",
    val sortOrder: Long = 0L,
    val liveProgram: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveChatMessage(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchlistItem(
    @DocumentId val id: String = "",
    val titleId: String = "",
    val titleName: String = "",
    val posterUrl: String = "",
    val titleType: String = TitleType.SERIES.value,
    val favorite: Boolean = false,
    val watchLater: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryItem(
    @DocumentId val id: String = "",
    val titleId: String = "",
    val episodeId: String = "",
    val titleName: String = "",
    val episodeTitle: String = "",
    val posterUrl: String = "",
    val videoUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Playlist(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val titleIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChannelSubscription(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val avatarUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val targetTitleId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class PlaybackRequest(
    val titleId: String,
    val episodeId: String = "",
    val titleName: String,
    val subtitleName: String = "",
    val videoUrl: String,
    val videoUrl720: String? = null,
    val videoUrl480: String? = null,
    val videoUrl360: String? = null,
    val subtitleUrl: String? = null,
    val posterUrl: String = "",
    val isTrailer: Boolean = false,
    val isLive: Boolean = false,
    val startPositionMs: Long = 0L
)
