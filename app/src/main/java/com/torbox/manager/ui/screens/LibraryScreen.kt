package com.torbox.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.Chip
import com.torbox.manager.ui.CoverArt
import com.torbox.manager.ui.EmptyState
import com.torbox.manager.ui.ItemCard
import com.torbox.manager.ui.PremiumCard
import com.torbox.manager.ui.StatusPill
import com.torbox.manager.ui.UiState
import com.torbox.manager.ui.theme.TorboxColors
import com.torbox.manager.util.cleanTitle
import com.torbox.manager.util.extractQuality
import com.torbox.manager.util.extractYear
import com.torbox.manager.util.formatBytes
import com.torbox.manager.util.isTvShow

private enum class LibraryFilter(val label: String) {
    ALL("All"), MOVIES("Movies"), TV("TV Shows"), FAVORITES("Favorites"),
    COMPLETED("Completed"), DOWNLOADING("Downloading")
}

private enum class LibrarySort(val label: String) {
    RECENT("Recently added"), NAME("Name A–Z"), SIZE("Largest first"), OLDEST("Oldest first")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: UiState,
    viewModel: AppViewModel,
    onOpenItem: (DownloadItem) -> Unit
) {
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    var sort by remember { mutableStateOf(LibrarySort.RECENT) }
    var grid by remember { mutableStateOf(true) }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var newCategory by remember { mutableStateOf("") }
    var showAddCategory by remember { mutableStateOf(false) }

    val favorites by viewModel.favorites.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val itemCategories by viewModel.itemCategories.collectAsState()
    val favoriteKeys = favorites.map { "${it.type}:${it.itemId}" }.toSet()

    val filtered = remember(state.items, filter, sort, favoriteKeys, categoryId, itemCategories) {
        var list = state.items
        list = when (filter) {
            LibraryFilter.ALL -> list
            LibraryFilter.MOVIES -> list.filter { !isTvShow(it.name) }
            LibraryFilter.TV -> list.filter { isTvShow(it.name) }
            LibraryFilter.FAVORITES -> list.filter { it.key in favoriteKeys }
            LibraryFilter.COMPLETED -> list.filter { it.isCompleted }
            LibraryFilter.DOWNLOADING -> list.filter { it.isDownloading }
        }
        categoryId?.let { id ->
            val keys = itemCategories.filter { it.categoryId == id }
                .map { "${it.type}:${it.itemId}" }.toSet()
            list = list.filter { it.key in keys }
        }
        when (sort) {
            LibrarySort.RECENT -> list.sortedByDescending { it.createdAt ?: "" }
            LibrarySort.OLDEST -> list.sortedBy { it.createdAt ?: "" }
            LibrarySort.NAME -> list.sortedBy { cleanTitle(it.name).lowercase() }
            LibrarySort.SIZE -> list.sortedByDescending { it.size }
        }
    }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.refreshAll() },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Library",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "${filtered.size} of ${state.items.size} items · favorites & categories are stored locally",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = { grid = !grid }) {
                    Icon(
                        if (grid) Icons.Filled.ViewList else Icons.Filled.GridView,
                        contentDescription = if (grid) "List view" else "Grid view",
                        tint = TorboxColors.Primary
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LibraryFilter.entries) { entry ->
                    Chip(entry.label, filter == entry) { filter = entry }
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LibrarySort.entries) { entry ->
                    Chip(entry.label, sort == entry) { sort = entry }
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Chip("All categories", categoryId == null) { categoryId = null }
                }
                items(categories, key = { it.id }) { category ->
                    Chip(category.name, categoryId == category.id) {
                        categoryId = if (categoryId == category.id) null else category.id
                    }
                }
                item {
                    Chip("+ Category", false) { showAddCategory = !showAddCategory }
                }
            }
            if (showAddCategory) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = { Text("New local category") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TorboxColors.Primary
                        )
                    )
                    IconButton(onClick = {
                        viewModel.addCategory(newCategory)
                        newCategory = ""
                        showAddCategory = false
                    }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add category", tint = TorboxColors.Primary)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            if (filtered.isEmpty()) {
                EmptyState(
                    Icons.Filled.Movie,
                    "No items match",
                    "Try another filter, or add a download from the Downloads tab."
                )
            } else if (grid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    gridItems(filtered, key = { it.key }) { item ->
                        GridCard(
                            item = item,
                            favorite = item.key in favoriteKeys,
                            onFavorite = { viewModel.toggleFavorite(item) },
                            onClick = { onOpenItem(item) }
                        )
                    }
                    item { Spacer(Modifier.height(100.dp)) }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.key }) { item ->
                        ItemCard(item, onClick = { onOpenItem(item) }) {
                            IconButton(onClick = { viewModel.toggleFavorite(item) }) {
                                Icon(
                                    if (item.key in favoriteKeys) Icons.Filled.Favorite
                                    else Icons.Filled.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (item.key in favoriteKeys) TorboxColors.Danger
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(100.dp)) }
                }
            }
        }
    }
}

@Composable
private fun GridCard(
    item: DownloadItem,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onClick: () -> Unit
) {
    PremiumCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(12.dp)) {
            CoverArt(item, Modifier.fillMaxWidth().height(128.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                cleanTitle(item.name),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                listOfNotNull(
                    extractYear(item.name),
                    extractQuality(item.name)?.uppercase(),
                    formatBytes(item.size)
                ).joinToString("  ·  "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1
            )
            Spacer(Modifier.height(9.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(item)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onFavorite, modifier = Modifier.clip(RoundedCornerShape(10.dp))) {
                    Icon(
                        if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (favorite) TorboxColors.Danger
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
