package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Channel
import com.example.data.model.Episode
import com.example.data.model.ScheduleProgram
import com.example.data.model.StreamingTitle
import com.example.data.model.TitleType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.i18n.LocalAppStrings
import com.example.ui.components.LiveBadge
import com.example.ui.theme.PrimeBlue
import com.example.ui.theme.PrimeBlueBright
import com.example.ui.theme.PrimeEmerald
import com.example.ui.theme.PrimeGold

@Composable
fun AdminPanelScreen(
    titlesState: UiState<List<StreamingTitle>>,
    channelsState: UiState<List<Channel>>,
    usersState: UiState<List<UserProfile>>,
    uploadEndpoint: String,
    uploadProgress: Float?,
    uploadedMediaUrl: String,
    onSeedStarterCatalog: () -> Unit,
    onSaveTitle: (StreamingTitle, String?) -> Unit,
    onDeleteTitle: (String) -> Unit,
    onSaveEpisode: (Episode, String?) -> Unit,
    onSaveChannel: (Channel, String?) -> Unit,
    onToggleChannelLive: (String, Boolean) -> Unit,
    onDeleteChannel: (String) -> Unit,
    onAddScheduleProgram: (ScheduleProgram) -> Unit,
    onSetUserAdmin: (UserProfile, Boolean) -> Unit,
    onSetUserBanned: (String, Boolean) -> Unit,
    onSetUploadEndpoint: (String) -> Unit,
    onUploadMediaFile: (Context, String, Uri) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    val titles = (titlesState as? UiState.Success)?.data.orEmpty()
    val channels = (channelsState as? UiState.Success)?.data.orEmpty()
    val users = (usersState as? UiState.Success)?.data.orEmpty()

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingTitle by remember { mutableStateOf<StreamingTitle?>(null) }
    var showTitleDialog by remember { mutableStateOf(false) }
    var showEpisodeDialog by remember { mutableStateOf(false) }
    var editingChannel by remember { mutableStateOf<Channel?>(null) }
    var showChannelDialog by remember { mutableStateOf(false) }
    var scheduleChannelId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Admin Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = PrimeBlue)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.adminPanelTitle, style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = PrimeEmerald,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    Text(
                        strings.adminVerifiedBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimeEmerald
                    )
                }
            }
        }

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.adminStatsTab) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.adminContentTab) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.adminEpisodesTab) })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(strings.adminLiveTab) })
            Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text(strings.adminUploadTab) })
            Tab(selected = selectedTab == 5, onClick = { selectedTab = 5 }, text = { Text(strings.adminUsersTab) })
        }

        when (selectedTab) {
            // 1. Statistics
            0 -> {
                val totalViews = titles.sumOf { it.viewCount }
                val totalLikes = titles.sumOf { it.likeCount }
                val liveCount = channels.count { it.liveNow }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatCard("Dizi & Film", "${titles.size}", PrimeBlue, Modifier.weight(1f))
                            StatCard("Canlı Kanal", "$liveCount / ${channels.size}", PrimeEmerald, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatCard("Toplam İzlenme", "$totalViews", PrimeBlueBright, Modifier.weight(1f))
                            StatCard("Toplam Beğeni", "$totalLikes", PrimeGold, Modifier.weight(1f))
                        }
                    }
                    item {
                        StatCard("Kayıtlı Kullanıcılar", "${users.size}", PrimeBlue, Modifier.fillMaxWidth())
                    }
                    item {
                        Button(
                            onClick = onSeedStarterCatalog,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimeBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_seed_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.adminSeedStarterBtn, color = Color.White)
                        }
                    }
                }
            }

            // 2. Content Management (Series, Movies, Trailers, Posters)
            1 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = {
                                editingTitle = null
                                showTitleDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimeBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_add_title_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.adminAddTitleBtn, color = Color.White)
                        }
                    }
                    items(titles, key = { it.id }) { title ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Default.Movie, contentDescription = null, tint = PrimeBlue)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${title.type.uppercase()} • ${title.category} • ${title.viewCount} ${strings.viewsLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    editingTitle = title
                                    showTitleDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = PrimeBlueBright)
                                }
                                IconButton(onClick = { onDeleteTitle(title.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = strings.deleteAction, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Episodes Management
            2 -> {
                val seriesList = titles.filter { it.titleTypeEnum() == TitleType.SERIES }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = { showEpisodeDialog = true },
                            enabled = titles.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimeBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_add_episode_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.adminAddEpisodeBtn, color = Color.White)
                        }
                    }
                    items(seriesList.ifEmpty { titles }, key = { "ep_parent_${it.id}" }) { s ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.title, style = MaterialTheme.typography.titleMedium)
                                    Text(s.category, style = MaterialTheme.typography.labelSmall, color = PrimeBlueBright)
                                }
                                OutlinedButton(onClick = { showEpisodeDialog = true }) {
                                    Text("+ Bölüm")
                                }
                            }
                        }
                    }
                }
            }

            // 4. Live TV Management
            3 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = {
                                editingChannel = null
                                showChannelDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimeBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_add_channel_button")
                        ) {
                            Icon(Icons.Default.LiveTv, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.adminAddChannelBtn, color = Color.White)
                        }
                    }
                    items(channels, key = { it.id }) { ch ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(ch.name, style = MaterialTheme.typography.titleMedium)
                                            if (ch.liveNow) {
                                                Spacer(Modifier.width(8.dp))
                                                LiveBadge(label = strings.liveBadge)
                                            }
                                        }
                                        Text(
                                            ch.currentProgramTitle.ifBlank { ch.liveStreamUrl },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = ch.liveNow,
                                        onCheckedChange = { onToggleChannelLive(ch.id, it) }
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.End,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    TextButton(onClick = { scheduleChannelId = ch.id }) {
                                        Text("+ Yayın Akışı")
                                    }
                                    TextButton(onClick = {
                                        editingChannel = ch
                                        showChannelDialog = true
                                    }) {
                                        Text("Düzenle")
                                    }
                                    TextButton(onClick = { onDeleteChannel(ch.id) }) {
                                        Text(strings.deleteAction, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Real Media Upload Infrastructure (OkHttp Multipart + Photo Picker)
            4 -> {
                var endpointInput by remember(uploadEndpoint) { mutableStateOf(uploadEndpoint) }
                var selectedUri by remember { mutableStateOf<Uri?>(null) }

                val videoPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia(),
                    onResult = { uri -> if (uri != null) selectedUri = uri }
                )
                val imagePicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia(),
                    onResult = { uri -> if (uri != null) selectedUri = uri }
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    Text(strings.adminUploadServerLabel, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = endpointInput,
                        onValueChange = { endpointInput = it },
                        placeholder = { Text("https://cdn.example.com/api/upload") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onSetUploadEndpoint(endpointInput) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.saveAction)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.adminPickVideoBtn)
                        }
                        OutlinedButton(
                            onClick = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.adminPickImageBtn)
                        }
                    }

                    if (selectedUri != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Seçilen dosya: $selectedUri",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (uploadProgress != null) {
                        LinearProgressIndicator(
                            progress = { uploadProgress },
                            color = PrimeBlue,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = {
                            selectedUri?.let { uri ->
                                onUploadMediaFile(context, endpointInput, uri)
                            }
                        },
                        enabled = selectedUri != null && uploadProgress == null,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimeBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.adminUploadStartBtn, color = Color.White)
                    }

                    if (uploadedMediaUrl.isNotBlank()) {
                        Surface(
                            color = PrimeEmerald.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PrimeEmerald),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Yüklenen Medya URL:", style = MaterialTheme.typography.labelLarge, color = PrimeEmerald)
                                Text(uploadedMediaUrl, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            // 6. User Management
            5 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(users, key = { it.userId }) { u ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Default.People, contentDescription = null, tint = PrimeBlue)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${u.email} • ${u.role.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (u.role == "admin") PrimeEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onSetUserAdmin(u, u.role != "admin") }) {
                                    Text(if (u.role == "admin") "Admin Al" else "Admin Yap")
                                }
                                TextButton(onClick = { onSetUserBanned(u.userId, !u.banned) }) {
                                    Text(
                                        if (u.banned) "Aç" else "Engelle",
                                        color = if (u.banned) PrimeEmerald else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTitleDialog) {
        TitleEditorDialog(
            initial = editingTitle,
            channels = channels,
            defaultUrl = uploadedMediaUrl,
            onSave = { title, existingId ->
                onSaveTitle(title, existingId)
                showTitleDialog = false
            },
            onDismiss = { showTitleDialog = false }
        )
    }

    if (showEpisodeDialog) {
        EpisodeEditorDialog(
            titles = titles,
            defaultUrl = uploadedMediaUrl,
            onSave = { ep ->
                onSaveEpisode(ep, null)
                showEpisodeDialog = false
            },
            onDismiss = { showEpisodeDialog = false }
        )
    }

    if (showChannelDialog) {
        ChannelEditorDialog(
            initial = editingChannel,
            onSave = { ch, existingId ->
                onSaveChannel(ch, existingId)
                showChannelDialog = false
            },
            onDismiss = { showChannelDialog = false }
        )
    }

    scheduleChannelId?.let { cid ->
        ScheduleEditorDialog(
            channelId = cid,
            onSave = { prog ->
                onAddScheduleProgram(prog)
                scheduleChannelId = null
            },
            onDismiss = { scheduleChannelId = null }
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineLarge, color = accent, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TitleEditorDialog(
    initial: StreamingTitle?,
    channels: List<Channel>,
    defaultUrl: String,
    onSave: (StreamingTitle, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: TitleType.SERIES.value) }
    var category by remember { mutableStateOf(initial?.category ?: "Dram") }
    var posterUrl by remember { mutableStateOf(initial?.posterUrl ?: "") }
    var bannerUrl by remember { mutableStateOf(initial?.bannerUrl ?: "") }
    var trailerUrl by remember { mutableStateOf(initial?.trailerUrl ?: "") }
    var videoUrl by remember { mutableStateOf(initial?.videoUrl?.ifBlank { defaultUrl } ?: defaultUrl) }
    var videoUrl720 by remember { mutableStateOf(initial?.videoUrl720 ?: "") }
    var videoUrl480 by remember { mutableStateOf(initial?.videoUrl480 ?: "") }
    var videoUrl360 by remember { mutableStateOf(initial?.videoUrl360 ?: "") }
    var subtitleUrl by remember { mutableStateOf(initial?.subtitleUrl ?: "") }
    var castCsv by remember { mutableStateOf(initial?.cast?.joinToString(", ") ?: "") }
    var yearText by remember { mutableStateOf((initial?.releaseYear ?: 2026L).toString()) }
    var durationText by remember { mutableStateOf((initial?.durationMinutes ?: 45L).toString()) }
    var rating by remember { mutableStateOf(initial?.rating ?: "13+") }
    var featured by remember { mutableStateOf(initial?.featured ?: true) }
    var offlineAvailable by remember { mutableStateOf(initial?.offlineAvailable ?: true) }
    val firstChannel = channels.firstOrNull()
    var selectedChannelId by remember { mutableStateOf(initial?.channelId?.ifBlank { firstChannel?.id ?: "" } ?: (firstChannel?.id ?: "")) }
    var selectedChannelName by remember { mutableStateOf(initial?.channelName?.ifBlank { firstChannel?.name ?: "PrimeDizi" } ?: (firstChannel?.name ?: "PrimeDizi")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Yeni İçerik Ekle" else "İçeriği Düzenle") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TitleType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t.value,
                            onClick = { type = t.value },
                            label = { Text(t.value.uppercase()) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimeBlue)
                        )
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Başlık *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Açıklama") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Kategori (Dram, Polisiye...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = posterUrl, onValueChange = { posterUrl = it }, label = { Text("Afiş Görsel URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bannerUrl, onValueChange = { bannerUrl = it }, label = { Text("Kapak Banner URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = trailerUrl, onValueChange = { trailerUrl = it }, label = { Text("Fragman Video URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = videoUrl, onValueChange = { videoUrl = it }, label = { Text("Ana Video / 1080p URL (MP4/HLS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = videoUrl720, onValueChange = { videoUrl720 = it }, label = { Text("720p URL (Opsiyonel)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = videoUrl480, onValueChange = { videoUrl480 = it }, label = { Text("480p URL (Opsiyonel)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = videoUrl360, onValueChange = { videoUrl360 = it }, label = { Text("360p URL (Opsiyonel)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitleUrl, onValueChange = { subtitleUrl = it }, label = { Text("Altyazı URL (.vtt/.srt)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = castCsv, onValueChange = { castCsv = it }, label = { Text("Oyuncular (virgülle ayırın)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = yearText, onValueChange = { yearText = it }, label = { Text("Yıl") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = durationText, onValueChange = { durationText = it }, label = { Text("Süre (dk)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rating, onValueChange = { rating = it }, label = { Text("Yaş") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (channels.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(channels, key = { it.id }) { ch ->
                            FilterChip(
                                selected = selectedChannelId == ch.id,
                                onClick = {
                                    selectedChannelId = ch.id
                                    selectedChannelName = ch.name
                                },
                                label = { Text(ch.name) }
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Öne Çıkan Afiş", modifier = Modifier.weight(1f))
                    Switch(checked = featured, onCheckedChange = { featured = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Çevrimdışı İndirme", modifier = Modifier.weight(1f))
                    Switch(checked = offlineAvailable, onCheckedChange = { offlineAvailable = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            StreamingTitle(
                                title = title,
                                description = description,
                                type = type,
                                category = category,
                                posterUrl = posterUrl,
                                bannerUrl = bannerUrl,
                                trailerUrl = trailerUrl,
                                videoUrl = videoUrl,
                                videoUrl720 = videoUrl720.ifBlank { null },
                                videoUrl480 = videoUrl480.ifBlank { null },
                                videoUrl360 = videoUrl360.ifBlank { null },
                                subtitleUrl = subtitleUrl.ifBlank { null },
                                cast = castCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                releaseYear = yearText.toLongOrNull() ?: 2026L,
                                durationMinutes = durationText.toLongOrNull() ?: 45L,
                                rating = rating,
                                channelId = selectedChannelId,
                                channelName = selectedChannelName,
                                featured = featured,
                                trending = true,
                                offlineAvailable = offlineAvailable
                            ),
                            initial?.id
                        )
                    }
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
private fun EpisodeEditorDialog(
    titles: List<StreamingTitle>,
    defaultUrl: String,
    onSave: (Episode) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTitleId by remember { mutableStateOf(titles.firstOrNull()?.id ?: "") }
    var seasonText by remember { mutableStateOf("1") }
    var episodeText by remember { mutableStateOf("1") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("45") }
    var thumbnailUrl by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf(defaultUrl) }
    var subtitleUrl by remember { mutableStateOf("") }
    var offlineAvailable by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni Bölüm Ekle") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(titles, key = { it.id }) { t ->
                        FilterChip(
                            selected = selectedTitleId == t.id,
                            onClick = { selectedTitleId = t.id },
                            label = { Text(t.title) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = seasonText, onValueChange = { seasonText = it }, label = { Text("Sezon") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = episodeText, onValueChange = { episodeText = it }, label = { Text("Bölüm") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = durationText, onValueChange = { durationText = it }, label = { Text("Dk") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Bölüm Adı *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Özet") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = thumbnailUrl, onValueChange = { thumbnailUrl = it }, label = { Text("Küçük Resim URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = videoUrl, onValueChange = { videoUrl = it }, label = { Text("Video URL (MP4/HLS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitleUrl, onValueChange = { subtitleUrl = it }, label = { Text("Altyazı URL (.vtt/.srt)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Çevrimdışı İndirme", modifier = Modifier.weight(1f))
                    Switch(checked = offlineAvailable, onCheckedChange = { offlineAvailable = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedTitleId.isNotBlank() && title.isNotBlank()) {
                        onSave(
                            Episode(
                                titleId = selectedTitleId,
                                seasonNumber = seasonText.toLongOrNull() ?: 1L,
                                episodeNumber = episodeText.toLongOrNull() ?: 1L,
                                title = title,
                                description = description,
                                durationMinutes = durationText.toLongOrNull() ?: 45L,
                                thumbnailUrl = thumbnailUrl,
                                videoUrl = videoUrl,
                                subtitleUrl = subtitleUrl.ifBlank { null },
                                offlineAvailable = offlineAvailable
                            )
                        )
                    }
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
private fun ChannelEditorDialog(
    initial: Channel?,
    onSave: (Channel, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var avatarUrl by remember { mutableStateOf(initial?.avatarUrl ?: "") }
    var liveStreamUrl by remember { mutableStateOf(initial?.liveStreamUrl ?: "") }
    var currentProgram by remember { mutableStateOf(initial?.currentProgramTitle ?: "") }
    var nextProgram by remember { mutableStateOf(initial?.nextProgramTitle ?: "") }
    var liveNow by remember { mutableStateOf(initial?.liveNow ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Yeni Kanal / Canlı Yayın" else "Kanalı Düzenle") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Kanal Adı *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Açıklama") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = avatarUrl, onValueChange = { avatarUrl = it }, label = { Text("Logo / Avatar URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = liveStreamUrl, onValueChange = { liveStreamUrl = it }, label = { Text("Canlı Yayın HLS (.m3u8) URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = currentProgram, onValueChange = { currentProgram = it }, label = { Text("Şu Anki Program") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nextProgram, onValueChange = { nextProgram = it }, label = { Text("Sonraki Program") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("7/24 Canlı Yayını Başlat", modifier = Modifier.weight(1f))
                    Switch(checked = liveNow, onCheckedChange = { liveNow = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            Channel(
                                name = name,
                                description = description,
                                avatarUrl = avatarUrl,
                                bannerUrl = avatarUrl,
                                liveStreamUrl = liveStreamUrl,
                                liveNow = liveNow,
                                currentProgramTitle = currentProgram,
                                nextProgramTitle = nextProgram,
                                scheduleSummary = "7/24 Canlı Yayın"
                            ),
                            initial?.id
                        )
                    }
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
private fun ScheduleEditorDialog(
    channelId: String,
    onSave: (ScheduleProgram) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("20:00") }
    var endTime by remember { mutableStateOf("22:00") }
    var category by remember { mutableStateOf("Dizi") }
    var liveProgram by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yayın Akışı Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Program Adı *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("Başlangıç") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text("Bitiş") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Kategori") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Şu An Yayında", modifier = Modifier.weight(1f))
                    Switch(checked = liveProgram, onCheckedChange = { liveProgram = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            ScheduleProgram(
                                channelId = channelId,
                                title = title,
                                startTimeLabel = startTime,
                                endTimeLabel = endTime,
                                category = category,
                                sortOrder = System.currentTimeMillis() % 900L,
                                liveProgram = liveProgram
                            )
                        )
                    }
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
