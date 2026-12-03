package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Channel
import com.example.data.model.ChannelSubscription
import com.example.data.model.Comment
import com.example.data.model.Episode
import com.example.data.model.PlaybackRequest
import com.example.data.model.Playlist
import com.example.data.model.StreamingTitle
import com.example.data.model.UiState
import com.example.data.model.WatchHistoryItem
import com.example.data.model.WatchlistItem
import com.example.i18n.LocalAppStrings
import com.example.player.OfflineDownloadEntry
import com.example.player.PrimeDownloadTracker
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PrimeAsyncImage
import com.example.ui.components.SectionHeader
import com.example.ui.theme.PrimeBlue
import com.example.ui.theme.PrimeBlueBright
import com.example.ui.theme.PrimeDeepNavy
import com.example.ui.theme.PrimeEmerald
import com.example.viewmodel.DetailViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TitleDetailScreen(
    detailViewModel: DetailViewModel,
    watchlistState: UiState<List<WatchlistItem>>,
    historyState: UiState<List<WatchHistoryItem>>,
    playlistsState: UiState<List<Playlist>>,
    channelsState: UiState<List<Channel>>,
    subscriptionsState: UiState<List<ChannelSubscription>>,
    currentUserName: String,
    currentUserPhoto: String,
    isAdmin: Boolean,
    onBackClick: () -> Unit,
    onPlayRequest: (PlaybackRequest) -> Unit,
    onToggleFavorite: (StreamingTitle) -> Unit,
    onToggleWatchLater: (StreamingTitle) -> Unit,
    onToggleChannelSubscription: (Channel) -> Unit,
    onTogglePlaylistTitle: (Playlist, String) -> Unit,
    onCreatePlaylist: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    val titleState by detailViewModel.titleState.collectAsStateWithLifecycle()
    val episodesState by detailViewModel.episodesState.collectAsStateWithLifecycle()
    val isLiked by detailViewModel.isLiked.collectAsStateWithLifecycle()
    val commentsState by detailViewModel.commentsState.collectAsStateWithLifecycle()
    val downloads by PrimeDownloadTracker.downloads.collectAsStateWithLifecycle()

    LaunchedEffect(detailViewModel.titleId) {
        detailViewModel.recordTitleViewOnce()
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )

    var showPlaylistDialog by remember { mutableStateOf(false) }
    var commentText by remember { mutableStateOf("") }
    var replyingToComment by remember { mutableStateOf<Comment?>(null) }

    when (val state = titleState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PrimeBlue)
            }
            return
        }
        is UiState.Error -> {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                EmptyStateView(icon = Icons.Default.Movie, message = state.message)
            }
            return
        }
        is UiState.Success -> {
            val title = state.data
            if (title == null) {
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    EmptyStateView(icon = Icons.Default.Movie, message = strings.emptyCatalogHint)
                }
                return
            }

            val episodes = (episodesState as? UiState.Success)?.data.orEmpty()
            val seasons = remember(episodes) {
                episodes.map { it.seasonNumber }.distinct().sorted().ifEmpty { listOf(1L) }
            }
            var selectedSeason by remember(seasons) { mutableLongStateOf(seasons.first()) }
            val seasonEpisodes = remember(episodes, selectedSeason) {
                episodes.filter { it.seasonNumber == selectedSeason }
            }

            val watchlistItem = (watchlistState as? UiState.Success)?.data?.firstOrNull { it.titleId == title.id }
            val isFavorite = watchlistItem?.favorite == true
            val isWatchLater = watchlistItem?.watchLater == true
            val historyList = (historyState as? UiState.Success)?.data.orEmpty()
            val titleHistory = historyList.firstOrNull { it.titleId == title.id }

            val channel = (channelsState as? UiState.Success)?.data?.firstOrNull { it.id == title.channelId }
            val isSubscribed = (subscriptionsState as? UiState.Success)?.data?.any { it.channelId == title.channelId } == true

            val comments = (commentsState as? UiState.Success)?.data.orEmpty()
            val topComments = remember(comments) { comments.filter { it.parentCommentId.isBlank() } }
            val repliesByParent = remember(comments) {
                comments.filter { it.parentCommentId.isNotBlank() }.groupBy { it.parentCommentId }
            }

            val downloadEntry = downloads[title.id]

            LazyColumn(
                contentPadding = PaddingValues(bottom = 32.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Hero Artwork Header
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                    ) {
                        PrimeAsyncImage(
                            url = title.bannerUrl.ifBlank { title.posterUrl },
                            contentDescription = title.title,
                            fallbackRes = R.drawable.img_hero_showcase_1796322970488,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.55f),
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.background
                                        )
                                    )
                                )
                        )
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            IconButton(
                                onClick = onBackClick,
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                    .testTag("detail_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, title.title)
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "PrimeDizi'de izle: ${title.title}\n${title.description}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, strings.share))
                                },
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                    .testTag("detail_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = strings.share,
                                    tint = Color.White
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = title.title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${title.category} • ${title.releaseYear} • ${title.durationMinutes} dk • ${title.rating} • ${title.viewCount} ${strings.viewsLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Play & Trailer Buttons
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        val firstEp = episodes.firstOrNull()
                        val playUrl = firstEp?.videoUrl?.ifBlank { title.videoUrl } ?: title.videoUrl
                        Button(
                            onClick = {
                                if (playUrl.isNotBlank()) {
                                    val ep = episodes.firstOrNull { it.id == titleHistory?.episodeId } ?: firstEp
                                    if (ep != null) detailViewModel.recordEpisodeView(ep.id)
                                    onPlayRequest(
                                        PlaybackRequest(
                                            titleId = title.id,
                                            episodeId = ep?.id ?: "",
                                            titleName = title.title,
                                            subtitleName = ep?.title ?: title.category,
                                            videoUrl = ep?.videoUrl?.ifBlank { title.videoUrl } ?: title.videoUrl,
                                            videoUrl720 = ep?.videoUrl720 ?: title.videoUrl720,
                                            videoUrl480 = ep?.videoUrl480 ?: title.videoUrl480,
                                            videoUrl360 = ep?.videoUrl360 ?: title.videoUrl360,
                                            subtitleUrl = ep?.subtitleUrl ?: title.subtitleUrl,
                                            posterUrl = title.posterUrl,
                                            startPositionMs = titleHistory?.positionMs ?: 0L
                                        )
                                    )
                                }
                            },
                            enabled = playUrl.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimeBlue,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("detail_play_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (titleHistory != null && titleHistory.positionMs > 5000L) {
                                    "${strings.continueWatching} • ${strings.watchNow}"
                                } else {
                                    strings.watchNow
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (title.trailerUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    onPlayRequest(
                                        PlaybackRequest(
                                            titleId = title.id,
                                            titleName = title.title,
                                            subtitleName = strings.watchTrailer,
                                            videoUrl = title.trailerUrl,
                                            posterUrl = title.posterUrl,
                                            isTrailer = true
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("detail_trailer_button")
                            ) {
                                Text(strings.watchTrailer)
                            }
                        }
                    }
                }

                // YouTube-style Action Pills (Like, Favorite, Watch Later, Playlist, Offline Download)
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            ActionPill(
                                icon = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                label = "${title.likeCount}",
                                active = isLiked,
                                onClick = { detailViewModel.toggleLike() },
                                modifier = Modifier.testTag("detail_like_button")
                            )
                        }
                        item {
                            ActionPill(
                                icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                label = if (isFavorite) strings.favorited else strings.favorite,
                                active = isFavorite,
                                onClick = { onToggleFavorite(title) },
                                modifier = Modifier.testTag("detail_favorite_button")
                            )
                        }
                        item {
                            ActionPill(
                                icon = if (isWatchLater) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                label = if (isWatchLater) strings.inWatchLater else strings.addToWatchLater,
                                active = isWatchLater,
                                onClick = { onToggleWatchLater(title) },
                                modifier = Modifier.testTag("detail_watchlater_button")
                            )
                        }
                        item {
                            ActionPill(
                                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                                label = strings.addToPlaylist,
                                active = false,
                                onClick = { showPlaylistDialog = true },
                                modifier = Modifier.testTag("detail_playlist_button")
                            )
                        }
                        item {
                            val dlIcon = when {
                                downloadEntry?.isCompleted == true -> Icons.Default.DownloadDone
                                else -> Icons.Default.Download
                            }
                            val dlLabel = when {
                                !title.offlineAvailable -> strings.offlineNotAvailable
                                downloadEntry?.isCompleted == true -> strings.downloaded
                                downloadEntry?.isDownloading == true -> "${downloadEntry.percentDownloaded.toInt()}%"
                                else -> strings.downloadOffline
                            }
                            ActionPill(
                                icon = dlIcon,
                                label = dlLabel,
                                active = downloadEntry?.isCompleted == true,
                                onClick = {
                                    if (title.offlineAvailable && title.videoUrl.isNotBlank()) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        if (downloadEntry?.isCompleted == true) {
                                            PrimeDownloadTracker.removeDownload(context, title.id)
                                        } else {
                                            PrimeDownloadTracker.startDownload(
                                                context,
                                                title.id,
                                                title.title,
                                                title.videoUrl
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("detail_download_button")
                            )
                        }
                    }
                }

                // Channel Subscribe Card
                if (channel != null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                PrimeAsyncImage(
                                    url = channel.avatarUrl,
                                    contentDescription = channel.name,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(channel.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${channel.subscriberCount} ${strings.subscribersLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onToggleChannelSubscription(channel) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSubscribed) MaterialTheme.colorScheme.surfaceContainerHighest else PrimeBlue
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("detail_subscribe_button")
                                ) {
                                    Text(
                                        text = if (isSubscribed) strings.subscribed else strings.subscribe,
                                        color = if (isSubscribed) MaterialTheme.colorScheme.onSurface else Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Synopsis & Cast
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(strings.synopsis, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = title.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (title.cast.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text(strings.castAndCrew, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                title.cast.forEach { actor ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(20.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Text(
                                            text = actor,
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Seasons & Episodes
                if (episodes.isNotEmpty()) {
                    item {
                        SectionHeader(title = strings.seasonsAndEpisodes)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(seasons) { s ->
                                FilterChip(
                                    selected = selectedSeason == s,
                                    onClick = { selectedSeason = s },
                                    label = { Text("${strings.seasonLabel} $s") },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimeBlue)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    items(seasonEpisodes, key = { it.id }) { ep ->
                        val epHistory = historyList.firstOrNull { it.titleId == title.id && it.episodeId == ep.id }
                        val epDownload = downloads[ep.id]
                        EpisodeCard(
                            episode = ep,
                            history = epHistory,
                            download = epDownload,
                            onPlay = {
                                detailViewModel.recordEpisodeView(ep.id)
                                onPlayRequest(
                                    PlaybackRequest(
                                        titleId = title.id,
                                        episodeId = ep.id,
                                        titleName = title.title,
                                        subtitleName = "S${ep.seasonNumber}:B${ep.episodeNumber} • ${ep.title}",
                                        videoUrl = ep.videoUrl,
                                        videoUrl720 = ep.videoUrl720,
                                        videoUrl480 = ep.videoUrl480,
                                        videoUrl360 = ep.videoUrl360,
                                        subtitleUrl = ep.subtitleUrl,
                                        posterUrl = ep.thumbnailUrl.ifBlank { title.posterUrl },
                                        startPositionMs = epHistory?.positionMs ?: 0L
                                    )
                                )
                            },
                            onDownloadClick = {
                                if (ep.offlineAvailable && ep.videoUrl.isNotBlank()) {
                                    if (epDownload?.isCompleted == true) {
                                        PrimeDownloadTracker.removeDownload(context, ep.id)
                                    } else {
                                        PrimeDownloadTracker.startDownload(
                                            context,
                                            ep.id,
                                            "${title.title} - ${ep.title}",
                                            ep.videoUrl
                                        )
                                    }
                                }
                            }
                        )
                    }
                }

                // YouTube-style Comments & Replies
                item {
                    Spacer(Modifier.height(10.dp))
                    SectionHeader(title = "${strings.commentsTitle} (${comments.size})")
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        if (replyingToComment != null) {
                            Surface(
                                color = PrimeBlue.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "${strings.replyAction}: ${replyingToComment!!.authorName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PrimeBlueBright,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { replyingToComment = null }) {
                                        Text(strings.cancelAction)
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = commentText,
                                onValueChange = { commentText = it },
                                placeholder = {
                                    Text(
                                        if (replyingToComment != null) strings.replyHint
                                        else strings.writeCommentHint
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("detail_comment_input")
                            )
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    if (commentText.isNotBlank()) {
                                        detailViewModel.postComment(
                                            text = commentText,
                                            parentCommentId = replyingToComment?.id.orEmpty(),
                                            authorName = currentUserName,
                                            authorPhotoUrl = currentUserPhoto
                                        )
                                        commentText = ""
                                        replyingToComment = null
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(PrimeBlue, RoundedCornerShape(12.dp))
                                    .testTag("detail_comment_send")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings.sendAction,
                                    tint = Color.White
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                items(topComments, key = { it.id }) { comment ->
                    val replies = repliesByParent[comment.id].orEmpty().sortedBy { it.createdAt?.seconds ?: 0L }
                    CommentThreadCard(
                        comment = comment,
                        replies = replies,
                        canDelete = { c -> c.userId == detailViewModel.currentUserId || isAdmin },
                        onReplyClick = { replyingToComment = comment },
                        onDeleteClick = { commentId -> detailViewModel.deleteComment(commentId) }
                    )
                }
            }

            if (showPlaylistDialog) {
                val playlists = (playlistsState as? UiState.Success)?.data.orEmpty()
                PlaylistPickerDialog(
                    titleId = title.id,
                    playlists = playlists,
                    onToggle = { pl -> onTogglePlaylistTitle(pl, title.id) },
                    onCreate = { name, desc -> onCreatePlaylist(name, desc, title.id) },
                    onDismiss = { showPlaylistDialog = false }
                )
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (active) PrimeBlue.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            1.dp,
            if (active) PrimeBlue else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) PrimeBlueBright else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) PrimeBlueBright else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun EpisodeCard(
    episode: Episode,
    history: WatchHistoryItem?,
    download: OfflineDownloadEntry?,
    onPlay: () -> Unit,
    onDownloadClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .height(72.dp)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                PrimeAsyncImage(
                    url = episode.thumbnailUrl,
                    contentDescription = episode.title,
                    fallbackRes = R.drawable.img_hero_showcase_1796322970488,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(PrimeBlue.copy(alpha = 0.88f))
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                }
                if (history != null && history.durationMs > 0L) {
                    LinearProgressIndicator(
                        progress = { (history.positionMs.toFloat() / history.durationMs.toFloat()).coerceIn(0f, 1f) },
                        color = PrimeBlue,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${episode.episodeNumber}. ${episode.title}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${episode.durationMinutes} dk • ${episode.viewCount} ${strings.viewsLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrimeBlueBright
                )
                if (episode.description.isNotBlank()) {
                    Text(
                        text = episode.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (episode.offlineAvailable) {
                IconButton(onClick = onDownloadClick) {
                    Icon(
                        imageVector = if (download?.isCompleted == true) Icons.Default.DownloadDone else Icons.Default.Download,
                        contentDescription = strings.downloadOffline,
                        tint = if (download?.isCompleted == true) PrimeEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentThreadCard(
    comment: Comment,
    replies: List<Comment>,
    canDelete: (Comment) -> Boolean,
    onReplyClick: () -> Unit,
    onDeleteClick: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PrimeAsyncImage(
                    url = comment.authorPhotoUrl,
                    contentDescription = comment.authorName,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = comment.authorName,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onReplyClick, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = strings.replyAction,
                        tint = PrimeBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (canDelete(comment)) {
                    IconButton(onClick = { onDeleteClick(comment.id) }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = strings.deleteAction,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(comment.text, style = MaterialTheme.typography.bodyMedium)

            if (replies.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp)
                ) {
                    replies.forEach { rep ->
                        Row(verticalAlignment = Alignment.Top) {
                            PrimeAsyncImage(
                                url = rep.authorPhotoUrl,
                                contentDescription = rep.authorName,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rep.authorName, style = MaterialTheme.typography.labelSmall, color = PrimeBlueBright)
                                Text(rep.text, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (canDelete(rep)) {
                                IconButton(
                                    onClick = { onDeleteClick(rep.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = strings.deleteAction,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistPickerDialog(
    titleId: String,
    playlists: List<Playlist>,
    onToggle: (Playlist) -> Unit,
    onCreate: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var newName by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.playlistsTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                playlists.forEach { pl ->
                    val checked = pl.titleIds.contains(titleId)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(pl) }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { onToggle(pl) })
                        Spacer(Modifier.width(6.dp))
                        Text(pl.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                HorizontalDivider()
                Text(strings.createPlaylist, style = MaterialTheme.typography.labelLarge, color = PrimeBlue)
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(strings.playlistNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newDesc,
                    onValueChange = { newDesc = it },
                    label = { Text(strings.playlistDescHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newName.isNotBlank()) {
                        onCreate(newName, newDesc)
                        newName = ""
                        newDesc = ""
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(if (newName.isNotBlank()) strings.createPlaylist else strings.saveAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelAction) }
        }
    )
}
