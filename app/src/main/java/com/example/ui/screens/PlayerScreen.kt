package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Episode
import com.example.data.model.PlaybackRequest
import com.example.data.model.UiState
import com.example.i18n.LocalAppStrings
import com.example.player.PrimePlayerView
import com.example.ui.theme.PrimeBlue
import com.example.viewmodel.DetailViewModel

@Composable
fun PlayerScreen(
    initialRequest: PlaybackRequest,
    detailViewModel: DetailViewModel?,
    initialQuality: String,
    initialSubtitlesEnabled: Boolean,
    onQualityChanged: (String) -> Unit,
    onSubtitlesChanged: (Boolean) -> Unit,
    onProgressUpdate: (PlaybackRequest, Long, Long) -> Unit,
    onBackClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    var currentRequest by remember(initialRequest) { mutableStateOf(initialRequest) }
    var isFullscreen by remember { mutableStateOf(false) }

    val episodesState = detailViewModel?.episodesState?.collectAsStateWithLifecycle()?.value
    val episodes = (episodesState as? UiState.Success)?.data.orEmpty()

    val nextEpisode: Episode? = remember(episodes, currentRequest.episodeId) {
        if (currentRequest.episodeId.isBlank() || episodes.isEmpty()) null
        else {
            val idx = episodes.indexOfFirst { it.id == currentRequest.episodeId }
            if (idx >= 0 && idx + 1 < episodes.size) episodes[idx + 1] else null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (!isFullscreen) Modifier.statusBarsPadding() else Modifier)
    ) {
        PrimePlayerView(
            request = currentRequest,
            initialQuality = initialQuality,
            initialSubtitlesEnabled = initialSubtitlesEnabled,
            hasNextEpisode = nextEpisode != null,
            isFullscreen = isFullscreen,
            onToggleFullscreen = { isFullscreen = !isFullscreen },
            onBackClick = onBackClick,
            onNextEpisodeClick = {
                nextEpisode?.let { ep ->
                    detailViewModel?.recordEpisodeView(ep.id)
                    currentRequest = currentRequest.copy(
                        episodeId = ep.id,
                        subtitleName = "S${ep.seasonNumber}:B${ep.episodeNumber} • ${ep.title}",
                        videoUrl = ep.videoUrl,
                        videoUrl720 = ep.videoUrl720,
                        videoUrl480 = ep.videoUrl480,
                        videoUrl360 = ep.videoUrl360,
                        subtitleUrl = ep.subtitleUrl,
                        startPositionMs = 0L
                    )
                }
            },
            onQualityChanged = onQualityChanged,
            onSubtitlesChanged = onSubtitlesChanged,
            onProgressUpdate = { pos, dur ->
                onProgressUpdate(currentRequest, pos, dur)
            }
        )

        if (!isFullscreen) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Text(currentRequest.titleName, style = MaterialTheme.typography.headlineMedium)
                    if (currentRequest.subtitleName.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            currentRequest.subtitleName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrimeBlue
                        )
                    }
                }
                if (episodes.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(strings.seasonsAndEpisodes, style = MaterialTheme.typography.titleMedium)
                    }
                    items(episodes, key = { it.id }) { ep ->
                        val active = ep.id == currentRequest.episodeId
                        Surface(
                            color = if (active) PrimeBlue.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    detailViewModel?.recordEpisodeView(ep.id)
                                    currentRequest = currentRequest.copy(
                                        episodeId = ep.id,
                                        subtitleName = "S${ep.seasonNumber}:B${ep.episodeNumber} • ${ep.title}",
                                        videoUrl = ep.videoUrl,
                                        videoUrl720 = ep.videoUrl720,
                                        videoUrl480 = ep.videoUrl480,
                                        videoUrl360 = ep.videoUrl360,
                                        subtitleUrl = ep.subtitleUrl,
                                        startPositionMs = 0L
                                    )
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = if (active) PrimeBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "S${ep.seasonNumber} B${ep.episodeNumber} • ${ep.title}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        "${ep.durationMinutes} dk",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
