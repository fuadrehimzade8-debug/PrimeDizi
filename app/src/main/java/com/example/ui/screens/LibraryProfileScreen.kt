package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChannelSubscription
import com.example.data.model.PlaybackRequest
import com.example.data.model.Playlist
import com.example.data.model.StreamingTitle
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WatchHistoryItem
import com.example.data.model.WatchlistItem
import com.example.data.preferences.UserSettings
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.player.PrimeDownloadTracker
import com.example.player.QUALITY_OPTIONS
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PrimeAsyncImage
import com.example.ui.theme.NightModeStyle
import com.example.ui.theme.PrimeBlue
import com.example.ui.theme.PrimeBlueBright
import com.example.ui.theme.PrimeEmerald

@Composable
fun LibraryProfileScreen(
    userProfile: UserProfile?,
    fallbackEmail: String,
    fallbackName: String,
    fallbackPhoto: String,
    settings: UserSettings,
    watchlistState: UiState<List<WatchlistItem>>,
    historyState: UiState<List<WatchHistoryItem>>,
    playlistsState: UiState<List<Playlist>>,
    subscriptionsState: UiState<List<ChannelSubscription>>,
    allTitles: List<StreamingTitle>,
    onTitleClick: (String) -> Unit,
    onPlayRequest: (PlaybackRequest) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onCreatePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetNightMode: (NightModeStyle) -> Unit,
    onSetQuality: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val downloads by PrimeDownloadTracker.downloads.collectAsStateWithLifecycle()

    val watchlist = (watchlistState as? UiState.Success)?.data.orEmpty()
    val favorites = remember(watchlist) { watchlist.filter { it.favorite } }
    val watchLater = remember(watchlist) { watchlist.filter { it.watchLater } }
    val history = (historyState as? UiState.Success)?.data.orEmpty()
    val playlists = (playlistsState as? UiState.Success)?.data.orEmpty()
    val subscriptions = (subscriptionsState as? UiState.Success)?.data.orEmpty()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }

    val displayName = userProfile?.displayName?.ifBlank { fallbackName } ?: fallbackName
    val email = userProfile?.email?.ifBlank { fallbackEmail } ?: fallbackEmail
    val photoUrl = userProfile?.photoUrl?.ifBlank { fallbackPhoto } ?: fallbackPhoto

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Profile Header Card
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(14.dp)
            ) {
                PrimeAsyncImage(
                    url = photoUrl,
                    contentDescription = displayName,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(displayName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showEditProfile = true },
                    modifier = Modifier.testTag("profile_edit_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = strings.editProfile, tint = PrimeBlue)
                }
            }
        }

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.watchHistory) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.favoritesTitle) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.watchLaterTitle) })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(strings.playlistsTitle) })
            Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text(strings.offlineDownloadsTitle) })
            Tab(selected = selectedTab == 5, onClick = { selectedTab = 5 }, text = { Text(strings.subscriptionsTitle) })
            Tab(selected = selectedTab == 6, onClick = { selectedTab = 6 }, text = { Text(strings.profileSettings) })
        }

        when (selectedTab) {
            0 -> {
                if (history.isEmpty()) {
                    EmptyStateView(icon = Icons.Default.History, message = strings.emptyCatalogHint)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(history, key = { it.id }) { item ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (item.videoUrl.isNotBlank()) {
                                            onPlayRequest(
                                                PlaybackRequest(
                                                    titleId = item.titleId,
                                                    episodeId = item.episodeId,
                                                    titleName = item.titleName,
                                                    subtitleName = item.episodeTitle,
                                                    videoUrl = item.videoUrl,
                                                    posterUrl = item.posterUrl,
                                                    startPositionMs = item.positionMs
                                                )
                                            )
                                        } else {
                                            onTitleClick(item.titleId)
                                        }
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    PrimeAsyncImage(
                                        url = item.posterUrl,
                                        contentDescription = item.titleName,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.titleName, style = MaterialTheme.typography.titleMedium)
                                        if (item.episodeTitle.isNotBlank()) {
                                            Text(
                                                item.episodeTitle,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (item.durationMs > 0) {
                                            Spacer(Modifier.height(6.dp))
                                            LinearProgressIndicator(
                                                progress = { (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f) },
                                                color = PrimeBlue,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDeleteHistory(item.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = strings.deleteAction)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> WatchlistListContent(favorites, onTitleClick)
            2 -> WatchlistListContent(watchLater, onTitleClick)

            3 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = { showCreatePlaylist = true },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimeBlue),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.createPlaylist, color = Color.White)
                        }
                    }
                    if (playlists.isEmpty()) {
                        item { EmptyStateView(icon = Icons.AutoMirrored.Filled.PlaylistPlay, message = strings.emptyCatalogHint) }
                    } else {
                        items(playlists, key = { it.id }) { pl ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${pl.titleIds.size} içerik • ${pl.description}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = strings.deleteAction)
                                        }
                                    }
                                    val resolved = allTitles.filter { pl.titleIds.contains(it.id) }
                                    if (resolved.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(resolved, key = { "${pl.id}_${it.id}" }) { t ->
                                                FilterChip(
                                                    selected = false,
                                                    onClick = { onTitleClick(t.id) },
                                                    label = { Text(t.title) }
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

            4 -> {
                val dlList = downloads.values.toList()
                if (dlList.isEmpty()) {
                    EmptyStateView(icon = Icons.Default.DownloadDone, message = strings.emptyCatalogHint)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(dlList, key = { it.id }) { dl ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DownloadDone,
                                        contentDescription = null,
                                        tint = if (dl.isCompleted) PrimeEmerald else PrimeBlue
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dl.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            if (dl.isCompleted) strings.downloaded else "${strings.downloading} ${dl.percentDownloaded.toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (dl.isCompleted) {
                                        IconButton(onClick = {
                                            onPlayRequest(
                                                PlaybackRequest(
                                                    titleId = dl.id,
                                                    titleName = dl.title,
                                                    subtitleName = strings.downloaded,
                                                    videoUrl = dl.uri
                                                )
                                            )
                                        }) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = strings.watchNow, tint = PrimeBlue)
                                        }
                                    }
                                    IconButton(onClick = { PrimeDownloadTracker.removeDownload(context, dl.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = strings.removeDownload)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            5 -> {
                if (subscriptions.isEmpty()) {
                    EmptyStateView(icon = Icons.AutoMirrored.Filled.PlaylistPlay, message = strings.emptyCatalogHint)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(subscriptions, key = { it.id }) { sub ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    PrimeAsyncImage(
                                        url = sub.avatarUrl,
                                        contentDescription = sub.channelName,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(sub.channelName, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }
            }

            6 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = settings.language == lang,
                                    onClick = { onSetLanguage(lang) },
                                    label = { Text(lang.label) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimeBlue)
                                )
                            }
                        }
                    }

                    item {
                        Text(strings.nightModeLabel, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(NightModeStyle.entries) { mode ->
                                val label = when (mode) {
                                    NightModeStyle.NAVY_CINEMA -> strings.modeNavyCinema
                                    NightModeStyle.AMOLED_BLACK -> strings.modeAmoledBlack
                                    NightModeStyle.LIGHT -> strings.modeLight
                                }
                                FilterChip(
                                    selected = settings.nightMode == mode,
                                    onClick = { onSetNightMode(mode) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimeBlue)
                                )
                            }
                        }
                    }

                    item {
                        Text(strings.qualityLabel, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(QUALITY_OPTIONS) { q ->
                                FilterChip(
                                    selected = settings.preferredQuality == q,
                                    onClick = { onSetQuality(q) },
                                    label = { Text(q) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimeBlue)
                                )
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onSignOut,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.signOut)
                        }
                    }
                }
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(
            initialName = displayName,
            initialPhoto = photoUrl,
            onSave = { name, photo ->
                onUpdateProfile(name, photo)
                showEditProfile = false
            },
            onDismiss = { showEditProfile = false }
        )
    }

    if (showCreatePlaylist) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text(strings.createPlaylist) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(strings.playlistNameHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(strings.playlistDescHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreatePlaylist(name, desc)
                            showCreatePlaylist = false
                        }
                    }
                ) { Text(strings.saveAction) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text(strings.cancelAction) }
            }
        )
    }
}

@Composable
private fun WatchlistListContent(
    items: List<WatchlistItem>,
    onTitleClick: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    if (items.isEmpty()) {
        EmptyStateView(icon = Icons.AutoMirrored.Filled.PlaylistPlay, message = strings.emptyCatalogHint)
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { it.id }) { item ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onTitleClick(item.titleId) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        PrimeAsyncImage(
                            url = item.posterUrl,
                            contentDescription = item.titleName,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.titleName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                item.titleType.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimeBlueBright
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialPhoto: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initialName) }
    var photo by remember { mutableStateOf(initialPhoto) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                photo = uri.toString()
            }
        }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editProfile) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.displayNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = photo,
                    onValueChange = { photo = it },
                    label = { Text("Profil Fotoğrafı URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.changePhoto)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) onSave(name, photo)
                }
            ) { Text(strings.saveAction) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelAction) }
        }
    )
}
