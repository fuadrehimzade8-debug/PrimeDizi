package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.data.model.Comment
import com.example.data.model.Episode
import com.example.data.model.StreamingTitle
import com.example.data.model.UiState
import com.example.data.repository.CatalogRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailViewModel(
    private val catalogRepo: CatalogRepository,
    val titleId: String,
    val currentUserId: String
) : ViewModel() {

    val titleState: StateFlow<UiState<StreamingTitle?>> = catalogRepo.observeTitle(titleId)
        .map<StreamingTitle?, UiState<StreamingTitle?>> { UiState.Success(it) }
        .catch { error ->
            val fe = extractFirestoreException(error)
            if (fe == null && error is CancellationException) throw error
            Log.w("DetailVM", "Error observing title", fe ?: error)
            emit(UiState.Error(unwrapFirestoreMessage(error, "İçerik yüklenemedi")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val episodesState: StateFlow<UiState<List<Episode>>> = catalogRepo.observeEpisodes(titleId)
        .map<List<Episode>, UiState<List<Episode>>> { UiState.Success(it) }
        .catch { error ->
            val fe = extractFirestoreException(error)
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error(unwrapFirestoreMessage(error, "Bölümler yüklenemedi")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val isLiked: StateFlow<Boolean> = catalogRepo.observeIsLiked(titleId)
        .catch { error ->
            if (extractFirestoreException(error) == null && error is CancellationException) throw error
            emit(false)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val commentsState: StateFlow<UiState<List<Comment>>> = catalogRepo.observeComments(titleId)
        .map<List<Comment>, UiState<List<Comment>>> { UiState.Success(it) }
        .catch { error ->
            val fe = extractFirestoreException(error)
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error(unwrapFirestoreMessage(error, "Yorumlar yüklenemedi")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private var viewCountRecorded = false

    fun recordTitleViewOnce() {
        if (viewCountRecorded) return
        viewCountRecorded = true
        viewModelScope.launch {
            catalogRepo.incrementTitleView(titleId)
        }
    }

    fun recordEpisodeView(episodeId: String) {
        viewModelScope.launch {
            catalogRepo.incrementEpisodeView(titleId, episodeId)
        }
    }

    fun toggleLike() {
        val currentlyLiked = isLiked.value
        viewModelScope.launch {
            catalogRepo.toggleLike(titleId, currentlyLiked)
        }
    }

    fun postComment(
        text: String,
        parentCommentId: String,
        authorName: String,
        authorPhotoUrl: String
    ) {
        if (text.isBlank()) return
        viewModelScope.launch {
            catalogRepo.addComment(titleId, parentCommentId, text, authorName, authorPhotoUrl)
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            catalogRepo.deleteComment(titleId, commentId)
        }
    }

    private fun extractFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }
}
