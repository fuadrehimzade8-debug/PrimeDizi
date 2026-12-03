package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.StreamingTitle
import com.example.data.model.TitleType
import com.example.data.model.UiState
import com.example.i18n.LocalAppStrings
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PosterCard
import com.example.ui.theme.PrimeBlue

@Composable
fun CatalogExploreScreen(
    titlesState: UiState<List<StreamingTitle>>,
    onTitleClick: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val allTitles = (titlesState as? UiState.Success)?.data.orEmpty()

    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<TitleType?>(null) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val categories = remember(allTitles) {
        allTitles.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filtered = remember(allTitles, query, selectedType, selectedCategory) {
        allTitles.filter { item ->
            val matchesType = selectedType == null || item.titleTypeEnum() == selectedType
            val matchesCat = selectedCategory == null || item.category.equals(selectedCategory, ignoreCase = true)
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.category.contains(q, ignoreCase = true) ||
                item.channelName.contains(q, ignoreCase = true) ||
                item.cast.any { it.contains(q, ignoreCase = true) }
            matchesType && matchesCat && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchPlaceholder) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("explore_search_input")
        )

        // Type Filter Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedType == null,
                    onClick = { selectedType = null },
                    label = { Text(strings.allCategories) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimeBlue)
                )
            }
            item {
                FilterChip(
                    selected = selectedType == TitleType.SERIES,
                    onClick = { selectedType = TitleType.SERIES },
                    label = { Text(strings.seriesLabel) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimeBlue)
                )
            }
            item {
                FilterChip(
                    selected = selectedType == TitleType.MOVIE,
                    onClick = { selectedType = TitleType.MOVIE },
                    label = { Text(strings.moviesLabel) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimeBlue)
                )
            }
            item {
                FilterChip(
                    selected = selectedType == TitleType.VIDEO,
                    onClick = { selectedType = TitleType.VIDEO },
                    label = { Text(strings.videosLabel) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimeBlue)
                )
            }
        }

        if (categories.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text(strings.allCategories) }
                    )
                }
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = if (selectedCategory == cat) null else cat
                        },
                        label = { Text(cat) }
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateView(icon = Icons.Default.Search, message = strings.emptySearchHint)
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 140.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { item ->
                    PosterCard(
                        item = item,
                        onClick = { onTitleClick(item.id) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
