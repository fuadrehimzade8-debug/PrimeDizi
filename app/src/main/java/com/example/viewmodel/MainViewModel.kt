package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.data.model.AppNotification
import com.example.data.model.Channel
import com.example.data.model.ChannelSubscription
import com.example.data.model.Episode
import com.example.data.model.LiveChatMessage
import com.example.data.model.Playlist
import com.example.data.model.ScheduleProgram
import com.example.data.model.StreamingTitle
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WatchHistoryItem
import com.example.data.model.WatchlistItem
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserSettings
import com.example.data.repository.CatalogRepository
import com.example.data.repository.ChannelLiveRepository
import com.example.data.repository.MediaUploadRepository
import com.example.data.repository.UploadResult
import com.example.data.repository.UserLibraryRepository
import com.example.i18n.AppLanguage
import com.example.ui.theme.NightModeStyle
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val catalogRepo: CatalogRepository,
    private val channelRepo: ChannelLiveRepository,
    private val userRepo: UserLibraryRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val uploadRepo: MediaUploadRepository,
    val currentUserId: String
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage = _toastMessage.asSharedFlow()

    val settings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    val userProfile: StateFlow<UserProfile?> = userRepo.observeUserProfile(currentUserId)
        .catch { error -> unwrapOrThrow(error, "userProfile") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val isAdmin: StateFlow<Boolean> = userRepo.observeIsAdmin(currentUserId)
        .catch { error ->
            if (isPureCancellation(error)) throw error
            emit(false)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val titlesState: StateFlow<UiState<List<StreamingTitle>>> = catalogRepo.observeTitles()
        .toUiStateFlow("observeTitles")

    val channelsState: StateFlow<UiState<List<Channel>>> = channelRepo.observeChannels()
        .toUiStateFlow("observeChannels")

    val watchlistState: StateFlow<UiState<List<WatchlistItem>>> = userRepo.observeWatchlist(currentUserId)
        .toUiStateFlow("observeWatchlist")

    val historyState: StateFlow<UiState<List<WatchHistoryItem>>> = userRepo.observeHistory(currentUserId)
        .toUiStateFlow("observeHistory")

    val playlistsState: StateFlow<UiState<List<Playlist>>> = userRepo.observePlaylists(currentUserId)
        .toUiStateFlow("observePlaylists")

    val subscriptionsState: StateFlow<UiState<List<ChannelSubscription>>> = channelRepo.observeSubscriptions(currentUserId)
        .toUiStateFlow("observeSubscriptions")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> = userRepo.observeNotifications(currentUserId)
        .toUiStateFlow("observeNotifications")

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) {
                userRepo.observeAllUsersAdmin().map<List<UserProfile>, UiState<List<UserProfile>>> {
                    UiState.Success(it)
                }.catch { err ->
                    val fe = extractFirestoreException(err)
                    if (fe == null && err is CancellationException) throw err
                    emit(UiState.Error(unwrapFirestoreMessage(err, "Kullanıcılar yüklenemedi")))
                }
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _selectedLiveChannelId = MutableStateFlow<String?>(null)
    val selectedLiveChannelId: StateFlow<String?> = _selectedLiveChannelId.asStateFlow()

    val selectedChannelSchedule: StateFlow<List<ScheduleProgram>> = _selectedLiveChannelId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) flowOf(emptyList())
            else channelRepo.observeSchedule(cid).catch { err ->
                if (isPureCancellation(err)) throw err
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val selectedChannelChat: StateFlow<List<LiveChatMessage>> = _selectedLiveChannelId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) flowOf(emptyList())
            else channelRepo.observeLiveChat(cid).catch { err ->
                if (isPureCancellation(err)) throw err
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _uploadedMediaUrl = MutableStateFlow("")
    val uploadedMediaUrl: StateFlow<String> = _uploadedMediaUrl.asStateFlow()

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                userRepo.ensureUserProfile(user)
            }
        }
    }

    fun selectLiveChannel(channelId: String) {
        _selectedLiveChannelId.value = channelId
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(language) }
    }

    fun setNightMode(mode: NightModeStyle) {
        viewModelScope.launch { prefsRepo.setNightMode(mode) }
    }

    fun setPreferredQuality(quality: String) {
        viewModelScope.launch { prefsRepo.setPreferredQuality(quality) }
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSubtitlesEnabled(enabled) }
    }

    fun setAdminUploadEndpoint(endpoint: String) {
        viewModelScope.launch { prefsRepo.setAdminUploadEndpoint(endpoint) }
    }

    fun updateProfile(displayName: String, photoUrl: String) {
        viewModelScope.launch {
            userRepo.updateProfile(displayName, photoUrl)
                .onSuccess { _toastMessage.tryEmit("Profil güncellendi") }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Profil güncellenemedi")) }
        }
    }

    fun toggleFavorite(title: StreamingTitle) {
        viewModelScope.launch {
            val current = (watchlistState.value as? UiState.Success)?.data
                ?.firstOrNull { it.titleId == title.id }
            val nextFav = !(current?.favorite ?: false)
            val watchLater = current?.watchLater ?: false
            userRepo.updateWatchlistFlags(title, favorite = nextFav, watchLater = watchLater)
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Favori güncellenemedi")) }
        }
    }

    fun toggleWatchLater(title: StreamingTitle) {
        viewModelScope.launch {
            val current = (watchlistState.value as? UiState.Success)?.data
                ?.firstOrNull { it.titleId == title.id }
            val fav = current?.favorite ?: false
            val nextWatchLater = !(current?.watchLater ?: false)
            userRepo.updateWatchlistFlags(title, favorite = fav, watchLater = nextWatchLater)
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Liste güncellenemedi")) }
        }
    }

    fun saveWatchProgress(
        titleId: String,
        episodeId: String,
        titleName: String,
        episodeTitle: String,
        posterUrl: String,
        videoUrl: String,
        positionMs: Long,
        durationMs: Long
    ) {
        if (titleId.isBlank() || positionMs <= 0L) return
        viewModelScope.launch {
            userRepo.saveWatchHistory(
                WatchHistoryItem(
                    titleId = titleId,
                    episodeId = episodeId,
                    titleName = titleName,
                    episodeTitle = episodeTitle,
                    posterUrl = posterUrl,
                    videoUrl = videoUrl,
                    positionMs = positionMs,
                    durationMs = durationMs
                )
            )
        }
    }

    fun deleteHistoryItem(historyId: String) {
        viewModelScope.launch {
            userRepo.deleteHistoryItem(historyId)
        }
    }

    fun createPlaylist(name: String, description: String, initialTitleId: String? = null) {
        viewModelScope.launch {
            userRepo.createPlaylist(name, description, initialTitleId)
                .onSuccess { _toastMessage.tryEmit("Oynatma listesi oluşturuldu") }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Liste oluşturulamadı")) }
        }
    }

    fun toggleTitleInPlaylist(playlist: Playlist, titleId: String) {
        viewModelScope.launch {
            userRepo.toggleTitleInPlaylist(playlist, titleId)
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch { userRepo.deletePlaylist(playlistId) }
    }

    fun toggleChannelSubscription(channel: Channel) {
        viewModelScope.launch {
            val subscribed = (subscriptionsState.value as? UiState.Success)?.data
                ?.any { it.channelId == channel.id } == true
            channelRepo.toggleSubscription(channel, subscribed)
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Abonelik güncellenemedi")) }
        }
    }

    fun sendLiveChat(channelId: String, message: String) {
        val profile = userProfile.value
        val authUser = Firebase.auth.currentUser
        val authorName = profile?.displayName ?: authUser?.displayName ?: "İzleyici"
        val authorPhoto = profile?.photoUrl ?: authUser?.photoUrl?.toString().orEmpty()
        viewModelScope.launch {
            channelRepo.sendLiveChatMessage(channelId, message, authorName, authorPhoto)
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Mesaj gönderilemedi")) }
        }
    }

    fun deleteLiveChatMessage(channelId: String, messageId: String) {
        viewModelScope.launch {
            channelRepo.deleteChatMessage(channelId, messageId)
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch { userRepo.markNotificationRead(notifId) }
    }

    fun pushNotification(title: String, body: String, targetTitleId: String = "") {
        viewModelScope.launch { userRepo.pushNotification(title, body, targetTitleId) }
    }

    // Admin actions
    fun seedStarterCatalog() {
        viewModelScope.launch {
            catalogRepo.seedStarterCatalog()
                .onSuccess {
                    userRepo.pushNotification(
                        title = "PrimeDizi Kataloğu Hazır",
                        body = "Örnek diziler, filmler ve 7/24 canlı yayın kanalları yayınlandı."
                    )
                    _toastMessage.tryEmit("Örnek içerikler ve kanallar yayınlandı")
                }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Yükleme başarısız")) }
        }
    }

    fun saveTitle(title: StreamingTitle, existingId: String? = null) {
        viewModelScope.launch {
            catalogRepo.saveTitle(title, existingId)
                .onSuccess { savedId ->
                    if (existingId == null) {
                        userRepo.pushNotification(
                            title = "Yeni Yayın: ${title.title}",
                            body = "${title.category} kategorisinde yeni içerik eklendi.",
                            targetTitleId = savedId
                        )
                    }
                    _toastMessage.tryEmit("İçerik kaydedildi")
                }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "İçerik kaydedilemedi")) }
        }
    }

    fun deleteTitle(titleId: String) {
        viewModelScope.launch {
            catalogRepo.deleteTitle(titleId)
                .onSuccess { _toastMessage.tryEmit("İçerik silindi") }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Silme başarısız")) }
        }
    }

    fun saveEpisode(episode: Episode, existingId: String? = null) {
        viewModelScope.launch {
            catalogRepo.saveEpisode(episode, existingId)
                .onSuccess { _toastMessage.tryEmit("Bölüm kaydedildi") }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Bölüm kaydedilemedi")) }
        }
    }

    fun deleteEpisode(titleId: String, episodeId: String) {
        viewModelScope.launch {
            catalogRepo.deleteEpisode(titleId, episodeId)
                .onSuccess { _toastMessage.tryEmit("Bölüm silindi") }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Bölüm silinemedi")) }
        }
    }

    fun saveChannel(channel: Channel, existingId: String? = null) {
        viewModelScope.launch {
            channelRepo.saveChannel(channel, existingId)
                .onSuccess { _toastMessage.tryEmit("Kanal kaydedildi") }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Kanal kaydedilemedi")) }
        }
    }

    fun toggleChannelLive(channelId: String, liveNow: Boolean) {
        viewModelScope.launch {
            channelRepo.toggleChannelLive(channelId, liveNow)
                .onSuccess { _toastMessage.tryEmit(if (liveNow) "Canlı yayın başlatıldı" else "Canlı yayın durduruldu") }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Durum değiştirilemedi")) }
        }
    }

    fun deleteChannel(channelId: String) {
        viewModelScope.launch {
            channelRepo.deleteChannel(channelId)
                .onSuccess { _toastMessage.tryEmit("Kanal silindi") }
        }
    }

    fun addScheduleProgram(program: ScheduleProgram) {
        viewModelScope.launch {
            channelRepo.addScheduleProgram(program)
                .onSuccess { _toastMessage.tryEmit("Yayın akışı eklendi") }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Akış eklenemedi")) }
        }
    }

    fun setUserAdmin(target: UserProfile, makeAdmin: Boolean) {
        viewModelScope.launch {
            userRepo.setUserAdminStatus(target, makeAdmin)
                .onSuccess { _toastMessage.tryEmit("Yetki güncellendi") }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "Yetki değiştirilemedi")) }
        }
    }

    fun setUserBanned(userId: String, banned: Boolean) {
        viewModelScope.launch {
            userRepo.setUserBanned(userId, banned)
                .onSuccess { _toastMessage.tryEmit("Kullanıcı durumu güncellendi") }
                .onFailure { _toastMessage.tryEmit(unwrapFirestoreMessage(it, "İşlem başarısız")) }
        }
    }

    fun uploadMediaFile(context: Context, endpoint: String, uri: Uri) {
        viewModelScope.launch {
            _uploadProgress.value = 0.05f
            when (val result = uploadRepo.uploadMediaUri(context, endpoint, uri) { progress ->
                _uploadProgress.value = progress
            }) {
                is UploadResult.Success -> {
                    _uploadedMediaUrl.value = result.mediaUrl
                    _uploadProgress.value = null
                    _toastMessage.tryEmit("Medya yüklendi")
                }
                is UploadResult.Failure -> {
                    _uploadProgress.value = null
                    _toastMessage.tryEmit(result.reason)
                }
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> {
        return this
            .map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = extractFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w("MainVM", "Error in $tag", root)
                emit(UiState.Error(root.localizedMessage ?: "Veri yüklenemedi"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )
    }

    private fun extractFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    private fun isPureCancellation(error: Throwable): Boolean {
        return extractFirestoreException(error) == null && error is CancellationException
    }

    private fun unwrapOrThrow(error: Throwable, tag: String) {
        if (isPureCancellation(error)) throw error
        Log.w("MainVM", "Error in $tag", error)
    }
}
