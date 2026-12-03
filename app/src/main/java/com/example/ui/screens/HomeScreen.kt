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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.Channel
import com.example.data.model.PlaybackRequest
import com.example.data.model.StreamingTitle
import com.example.data.model.TitleType
import com.example.data.model.UiState
import com.example.data.model.WatchHistoryItem
import com.example.data.model.WatchlistItem
import com.example.i18n.LocalAppStrings
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LiveBadge
import com.example.ui.components.PosterCard
import com.example.ui.components.PrimeAsyncImage
import com.example.ui.components.PrimeDiziLogo
import com.example.ui.components.SectionHeader
import com.example.ui.components.WideMediaCard
import com.example.ui.theme.PrimeBlue
import com.example.ui.theme.PrimeBlueBright
import com.example.ui.theme.PrimeDeepNavy

@Composable
fun HomeScreen(
    titlesState: UiState<List<StreamingTitle>>,
    channelsState: UiState<List<Channel>>,
    historyState: UiState<List<WatchHistoryItem>>,
    watchlistState: UiState<List<WatchlistItem>>,
    notificationsState: UiState<List<AppNotification>>,
    userPhotoUrl: String,
    isAdmin: Boolean,
    onTitleClick: (String) -> Unit,
    onPlayRequest: (PlaybackRequest) -> Unit,
    onToggleWatchLater: (StreamingTitle) -> Unit,
    onChannelClick: (Channel) -> Unit,
    onSearchClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onProfileClick: () -> Unit,
    onSeedCatalogClick: () -> Unit,
    onAdminClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val titles = (titlesState as? UiState.Success)?.data.orEmpty()
    val channels = (channelsState as? UiState.Success)?.data.orEmpty()
    val history = (historyState as? UiState.Success)?.data.orEmpty()
    val watchlist = (watchlistState as? UiState.Success)?.data.orEmpty()
    val unreadCount = (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0

    val featuredTitles = titles.filter { it.featured }.ifEmpty { titles.take(4) }
    val popularSeries = titles.filter { it.titleTypeEnum() == TitleType.SERIES }
    val newMovies = titles.filter { it.titleTypeEnum() == TitleType.MOVIE }
    val trailers = titles.filter { it.trailerUrl.isNotBlank() }
    val mostWatched = titles.sortedByDescending { it.viewCount }.take(10)

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Top Header Bar
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                PrimeDiziLogo(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier.testTag("home_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = strings.searchPlaceholder,
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier.testTag("home_notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadCount > 0) {
                                Badge(containerColor = PrimeBlue) {
                                    Text("$unreadCount", color = Color.White)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = strings.notificationsTitle,
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                PrimeAsyncImage(
                    url = userPhotoUrl,
                    contentDescription = strings.profileSettings,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onProfileClick)
                )
            }
        }

        // Loading / Error state
        if (titlesState is UiState.Loading) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    CircularProgressIndicator(color = PrimeBlue)
                }
            }
        } else if (titlesState is UiState.Error) {
            item {
                EmptyStateView(icon = Icons.Default.Movie, message = titlesState.message)
            }
        }

        // Featured Hero Showcase Carousel
        item {
            if (featuredTitles.isNotEmpty()) {
                val pagerState = rememberPagerState(pageCount = { featuredTitles.size })
                Column {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val hero = featuredTitles[page]
                        val inWatchLater = watchlist.any { it.titleId == hero.id && it.watchLater }
                        HeroBannerCard(
                            title = hero,
                            inWatchLater = inWatchLater,
                            onWatchNow = {
                                if (hero.videoUrl.isNotBlank()) {
                                    onPlayRequest(
                                        PlaybackRequest(
                                            titleId = hero.id,
                                            titleName = hero.title,
                                            subtitleName = "${hero.category} • ${hero.releaseYear}",
                                            videoUrl = hero.videoUrl,
                                            videoUrl720 = hero.videoUrl720,
                                            videoUrl480 = hero.videoUrl480,
                                            videoUrl360 = hero.videoUrl360,
                                            subtitleUrl = hero.subtitleUrl,
                                            posterUrl = hero.posterUrl
                                        )
                                    )
                                } else {
                                    onTitleClick(hero.id)
                                }
                            },
                            onDetailClick = { onTitleClick(hero.id) },
                            onToggleWatchLater = { onToggleWatchLater(hero) }
                        )
                    }
                    if (featuredTitles.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            repeat(featuredTitles.size) { index ->
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 3.dp)
                                        .size(if (pagerState.currentPage == index) 8.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (pagerState.currentPage == index) PrimeBlue
                                            else MaterialTheme.colorScheme.outline
                                        )
                                )
                            }
                        }
                    }
                }
            } else if (titlesState is UiState.Success) {
                // Studio showcase card when catalog is empty
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                        ) {
                            PrimeAsyncImage(
                                url = "",
                                contentDescription = strings.appName,
                                fallbackRes = R.drawable.img_hero_showcase_1796322970488,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, PrimeDeepNavy.copy(alpha = 0.95f))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = strings.tagline,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = strings.emptyCatalogHint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                        }
                        if (isAdmin) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Button(
                                    onClick = onSeedCatalogClick,
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimeBlue),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("home_seed_catalog_button")
                                ) {
                                    Text(strings.adminSeedStarterBtn, color = Color.White)
                                }
                                OutlinedButton(
                                    onClick = onAdminClick,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.adminPanelTitle)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Continue Watching (İzleme Geçmişi / Kaldığın Yerden Devam Et)
        if (history.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = strings.continueWatching)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(history, key = { it.id }) { h ->
                        val frac = if (h.durationMs > 0) (h.positionMs.toFloat() / h.durationMs.toFloat()) else 0.1f
                        WideMediaCard(
                            title = h.titleName,
                            subtitle = h.episodeTitle.ifBlank { strings.watchNow },
                            imageUrl = h.posterUrl,
                            progressFraction = frac,
                            onClick = {
                                if (h.videoUrl.isNotBlank()) {
                                    onPlayRequest(
                                        PlaybackRequest(
                                            titleId = h.titleId,
                                            episodeId = h.episodeId,
                                            titleName = h.titleName,
                                            subtitleName = h.episodeTitle,
                                            videoUrl = h.videoUrl,
                                            posterUrl = h.posterUrl,
                                            startPositionMs = h.positionMs
                                        )
                                    )
                                } else {
                                    onTitleClick(h.titleId)
                                }
                            }
                        )
                    }
                }
            }
        }

        // Live Channels strip
        if (channels.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = strings.liveChannels)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(channels, key = { it.id }) { ch ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (ch.liveNow) PrimeBlue.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .width(230.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onChannelClick(ch) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                PrimeAsyncImage(
                                    url = ch.avatarUrl,
                                    contentDescription = ch.name,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = ch.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (ch.liveNow) {
                                            Spacer(Modifier.width(6.dp))
                                            LiveBadge(label = strings.liveBadge)
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = ch.currentProgramTitle.ifBlank { ch.scheduleSummary },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Popular Series
        if (popularSeries.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = strings.popularSeries)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(popularSeries, key = { "pop_${it.id}" }) { item ->
                        PosterCard(item = item, onClick = { onTitleClick(item.id) })
                    }
                }
            }
        }

        // New Movies
        if (newMovies.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = strings.newMovies)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(newMovies, key = { "mov_${it.id}" }) { item ->
                        PosterCard(item = item, onClick = { onTitleClick(item.id) })
                    }
                }
            }
        }

        // New Episodes / Series Highlights
        if (popularSeries.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = strings.newEpisodes)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(popularSeries, key = { "ep_${it.id}" }) { item ->
                        WideMediaCard(
                            title = item.title,
                            subtitle = "${item.channelName} • ${item.category}",
                            imageUrl = item.bannerUrl.ifBlank { item.posterUrl },
                            badgeText = strings.newEpisodes,
                            onClick = { onTitleClick(item.id) }
                        )
                    }
                }
            }
        }

        // Trailers
        if (trailers.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = strings.trailers)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(trailers, key = { "tr_${it.id}" }) { item ->
                        WideMediaCard(
                            title = item.title,
                            subtitle = strings.watchTrailer,
                            imageUrl = item.bannerUrl.ifBlank { item.posterUrl },
                            badgeText = strings.trailers.uppercase(),
                            onClick = {
                                onPlayRequest(
                                    PlaybackRequest(
                                        titleId = item.id,
                                        titleName = item.title,
                                        subtitleName = strings.watchTrailer,
                                        videoUrl = item.trailerUrl,
                                        posterUrl = item.posterUrl,
                                        isTrailer = true
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }

        // Most Watched
        if (mostWatched.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = strings.mostWatched)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(mostWatched, key = { _, item -> "top_${item.id}" }) { idx, item ->
                        PosterCard(
                            item = item,
                            rankNumber = idx + 1,
                            onClick = { onTitleClick(item.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBannerCard(
    title: StreamingTitle,
    inWatchLater: Boolean,
    onWatchNow: () -> Unit,
    onDetailClick: () -> Unit,
    onToggleWatchLater: () -> Unit
) {
    val strings = LocalAppStrings.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(250.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onDetailClick)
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
                            Color.Black.copy(alpha = 0.15f),
                            PrimeDeepNavy.copy(alpha = 0.94f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp)
        ) {
            Surface(
                color = PrimeBlue,
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "${title.category.uppercase()} • ${title.releaseYear}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title.title,
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title.description,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onWatchNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimeBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("hero_watch_now")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(strings.watchNow, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onToggleWatchLater,
                    border = BorderStroke(1.dp, PrimeBlueBright.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("hero_watch_later")
                ) {
                    Icon(
                        imageVector = if (inWatchLater) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = strings.addToWatchLater
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (inWatchLater) strings.inWatchLater else strings.addToWatchLater)
                }
            }
        }
    }
}
