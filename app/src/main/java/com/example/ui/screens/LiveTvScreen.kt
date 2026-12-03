package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Channel
import com.example.data.model.ChannelSubscription
import com.example.data.model.LiveChatMessage
import com.example.data.model.PlaybackRequest
import com.example.data.model.ScheduleProgram
import com.example.data.model.UiState
import com.example.i18n.LocalAppStrings
import com.example.player.PrimePlayerView
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LiveBadge
import com.example.ui.components.PrimeAsyncImage
import com.example.ui.theme.PrimeBlue
import com.example.ui.theme.PrimeBlueBright

@Composable
fun LiveTvScreen(
    channelsState: UiState<List<Channel>>,
    selectedChannelId: String?,
    schedule: List<ScheduleProgram>,
    chatMessages: List<LiveChatMessage>,
    subscriptionsState: UiState<List<ChannelSubscription>>,
    preferredQuality: String,
    subtitlesEnabled: Boolean,
    currentUserId: String,
    isAdmin: Boolean,
    onSelectChannel: (String) -> Unit,
    onToggleSubscribe: (Channel) -> Unit,
    onSendChat: (String, String) -> Unit,
    onDeleteChat: (String, String) -> Unit,
    onQualityChanged: (String) -> Unit,
    onSubtitlesChanged: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val channels = (channelsState as? UiState.Success)?.data.orEmpty()
    val subscriptions = (subscriptionsState as? UiState.Success)?.data.orEmpty()

    val activeChannel = channels.firstOrNull { it.id == selectedChannelId } ?: channels.firstOrNull()

    LaunchedEffect(activeChannel?.id) {
        if (activeChannel != null && activeChannel.id != selectedChannelId) {
            onSelectChannel(activeChannel.id)
        }
    }

    var isFullscreen by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var chatInput by remember { mutableStateOf("") }

    if (channels.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            Text(strings.navLive, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            EmptyStateView(icon = Icons.Default.LiveTv, message = strings.noLiveChannels)
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!isFullscreen) Modifier.statusBarsPadding() else Modifier)
    ) {
        if (activeChannel != null && activeChannel.liveStreamUrl.isNotBlank()) {
            PrimePlayerView(
                request = PlaybackRequest(
                    titleId = activeChannel.id,
                    titleName = activeChannel.name,
                    subtitleName = activeChannel.currentProgramTitle.ifBlank { strings.liveBadge },
                    videoUrl = activeChannel.liveStreamUrl,
                    isLive = true
                ),
                initialQuality = preferredQuality,
                initialSubtitlesEnabled = subtitlesEnabled,
                hasNextEpisode = false,
                isFullscreen = isFullscreen,
                onToggleFullscreen = { isFullscreen = !isFullscreen },
                onBackClick = { },
                onNextEpisodeClick = { },
                onQualityChanged = onQualityChanged,
                onSubtitlesChanged = onSubtitlesChanged,
                onProgressUpdate = { _, _ -> }
            )
        }

        if (!isFullscreen && activeChannel != null) {
            // Channel Info + Subscribe Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                PrimeAsyncImage(
                    url = activeChannel.avatarUrl,
                    contentDescription = activeChannel.name,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(activeChannel.name, style = MaterialTheme.typography.titleMedium)
                        if (activeChannel.liveNow) {
                            Spacer(Modifier.width(8.dp))
                            LiveBadge(label = strings.liveBadge)
                        }
                    }
                    Text(
                        text = activeChannel.currentProgramTitle.ifBlank { activeChannel.scheduleSummary },
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimeBlueBright
                    )
                }
                val isSub = subscriptions.any { it.channelId == activeChannel.id }
                Button(
                    onClick = { onToggleSubscribe(activeChannel) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSub) MaterialTheme.colorScheme.surfaceVariant else PrimeBlue
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("live_subscribe_button")
                ) {
                    Text(
                        text = if (isSub) strings.subscribed else strings.subscribe,
                        color = if (isSub) MaterialTheme.colorScheme.onSurface else Color.White
                    )
                }
            }

            // Channel Switcher Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(channels, key = { it.id }) { ch ->
                    val selected = ch.id == activeChannel.id
                    Surface(
                        color = if (selected) PrimeBlue.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) PrimeBlue else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectChannel(ch.id) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = ch.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) PrimeBlueBright else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Tabs: EPG Schedule vs Live Chat
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(strings.liveBroadcastGuide) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${strings.liveChatTitle} (${chatMessages.size})") }
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (schedule.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = activeChannel.currentProgramTitle.ifBlank { activeChannel.name },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = activeChannel.nextProgramTitle.ifBlank { activeChannel.scheduleSummary },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(schedule, key = { it.id }) { prog ->
                            Surface(
                                color = if (prog.liveProgram) PrimeBlue.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                border = if (prog.liveProgram) BorderStroke(1.dp, PrimeBlue) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Column(modifier = Modifier.width(72.dp)) {
                                        Text(
                                            text = prog.startTimeLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = PrimeBlueBright
                                        )
                                        Text(
                                            text = prog.endTimeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = prog.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (prog.liveProgram) {
                                                Spacer(Modifier.width(8.dp))
                                                LiveBadge(label = strings.liveBadge)
                                            }
                                        }
                                        if (prog.description.isNotBlank()) {
                                            Text(
                                                text = prog.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Real-time Live Chat
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(chatMessages, key = { it.id }) { msg ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                PrimeAsyncImage(
                                    url = msg.authorPhotoUrl,
                                    contentDescription = msg.authorName,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = msg.authorName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrimeBlueBright
                                    )
                                    Text(
                                        text = msg.message,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (msg.userId == currentUserId || isAdmin) {
                                    IconButton(
                                        onClick = { onDeleteChat(activeChannel.id, msg.id) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = strings.deleteAction,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            placeholder = { Text(strings.liveChatHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_chat_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (chatInput.isNotBlank()) {
                                    onSendChat(activeChannel.id, chatInput)
                                    chatInput = ""
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(PrimeBlue, RoundedCornerShape(12.dp))
                                .testTag("live_chat_send")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = strings.sendAction,
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
