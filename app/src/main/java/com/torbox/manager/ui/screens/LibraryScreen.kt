package com.torbox.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material.icons.filled.Tune
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.Chip
import com.torbox.manager.ui.PosterCard
import com.torbox.manager.ui.EmptyState
import com.torbox.manager.ui.ItemCard
import com.torbox.manager.ui.PremiumCard
import com.torbox.manager.ui.StatusPill
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.UiState
import com.torbox.manager.ui.theme.TorboxColors
import com.torbox.manager.util.cleanTitle
import com.torbox.manager.util.displayTitle
import com.torbox.manager.util.extractQuality
import com.torbox.manager.util.extractYear
import com.torbox.manager.util.formatBytes
import com.torbox.manager.util.isTvShow

private enum class LibraryFilter { ALL, MOVIES, TV, FAVORITES, AIRLOCK }

private enum class LibrarySort { RECENT, NAME, SIZE, OLDEST }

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
    var showOptions by remember { mutableStateOf(false) }

    val strings = LocalStrings.current
    val favorites by viewModel.favorites.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val itemCategories by viewModel.itemCategories.collectAsState()
    val favoriteKeys = favorites.map { "${it.type}:${it.itemId}" }.toSet()

    var visibleCount by remember(filter, sort, categoryId) { mutableStateOf(48) }
    val filtered = remember(state.items, filter, sort, favoriteKeys, categoryId, itemCategories) {
        var list = state.items
        list = when (filter) {
            LibraryFilter.ALL -> list
            LibraryFilter.MOVIES -> list.filter { !isTvShow(it.name) }
            LibraryFilter.TV -> list.filter { isTvShow(it.name) }
            LibraryFilter.FAVORITES -> list.filter { it.key in favoriteKeys }
            LibraryFilter.AIRLOCK -> list.filter { it.airlocked }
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
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        strings.library,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "${filtered.size} / ${state.items.size} · ${strings.favorites} · ${strings.localCategories}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(
                    onClick = { showOptions = true },
                    modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Icon(
                        Icons.Filled.Add, contentDescription = "Add category",
                        tint = TorboxColors.Primary
                    )
                }
                IconButton(
                    onClick = { grid = !grid },
                    modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Icon(
                        if (grid) Icons.Filled.ViewList else Icons.Filled.GridView,
                        contentDescription = if (grid) "List view" else "Grid view",
                        tint = TorboxColors.Primary
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.width(3.dp).height(20.dp)
                            .clip(RoundedCornerShape(50))
                            .background(TorboxColors.Primary)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (strings.library == "المكتبة") "عرض ${filtered.size} عنصرًا"
                        else "Showing ${filtered.size} items",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (grid) {
                            if (strings.library == "المكتبة") "شبكة" else "GRID"
                        } else {
                            if (strings.library == "المكتبة") "قائمة" else "LIST"
                        },
                        color = TorboxColors.Primary.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(LibraryFilter.entries) { entry ->
                        val count = when (entry) {
                            LibraryFilter.ALL -> state.items.size
                            LibraryFilter.MOVIES -> state.items.count { !isTvShow(it.name) }
                            LibraryFilter.TV -> state.items.count { isTvShow(it.name) }
                            LibraryFilter.FAVORITES ->
                                state.items.count { it.key in favoriteKeys }
                            LibraryFilter.AIRLOCK -> state.items.count { it.airlocked }
                        }
                        val label = when (entry) {
                            LibraryFilter.ALL -> strings.all
                            LibraryFilter.MOVIES -> strings.movies
                            LibraryFilter.TV -> strings.tvShows
                            LibraryFilter.FAVORITES -> strings.favorites
                            LibraryFilter.AIRLOCK -> strings.airlock
                        }
                        Chip(label, filter == entry, count) { filter = entry }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (categoryId != null || sort != LibrarySort.RECENT)
                                Color(0xFF0C3B2A)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { showOptions = true }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Tune,
                            contentDescription = "Sort and categories",
                            tint = if (categoryId != null || sort != LibrarySort.RECENT)
                                Color(0xFFA7D8C2)
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (strings.library == "المكتبة") "ترتيب" else "Sort",
                            color = if (categoryId != null || sort != LibrarySort.RECENT)
                                Color(0xFFA7D8C2)
                            else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            if (filtered.isEmpty()) {
                EmptyState(
                    Icons.Filled.Movie,
                    strings.noItems,
                    strings.searchHint
                )
            } else if (grid) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 100.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    gridItems(filtered.take(visibleCount), key = { it.key }) { item ->
                        PosterCard(
                            item = item,
                            onClick = { onOpenItem(item) },
                            favorite = item.key in favoriteKeys,
                            onFavorite = { viewModel.toggleFavorite(item) }
                        )
                    }
                    if (filtered.size > visibleCount) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                            com.torbox.manager.ui.GhostButton(
                                if (strings.library == "المكتبة") "عرض المزيد (${filtered.size - visibleCount})" else "Show more (${filtered.size - visibleCount})",
                                onClick = { visibleCount += 48 },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    item { Spacer(Modifier.height(100.dp)) }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered.take(visibleCount), key = { it.key }) { item ->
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
                    if (filtered.size > visibleCount) {
                        item {
                            com.torbox.manager.ui.GhostButton(
                                if (strings.library == "المكتبة") "عرض المزيد (${filtered.size - visibleCount})" else "Show more (${filtered.size - visibleCount})",
                                onClick = { visibleCount += 48 },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    item { Spacer(Modifier.height(100.dp)) }
                }
            }
        }
    }
    if (showOptions) {
        ModalBottomSheet(
            onDismissRequest = { showOptions = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text(
                    if (strings.library == "المكتبة") "الترتيب والتصنيفات"
                    else "Sort & categories",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    if (strings.library == "المكتبة") "ترتيب حسب" else "Sort by",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LibrarySort.entries) { entry ->
                        val label = when (entry) {
                            LibrarySort.RECENT -> strings.recent
                            LibrarySort.NAME -> strings.nameAZ
                            LibrarySort.SIZE -> strings.largest
                            LibrarySort.OLDEST -> strings.oldest
                        }
                        Chip(label, sort == entry) { sort = entry }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    strings.localCategories,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Chip(strings.allCategories, categoryId == null) { categoryId = null }
                    }
                    items(categories, key = { it.id }) { category ->
                        Chip(category.name, categoryId == category.id) {
                            categoryId =
                                if (categoryId == category.id) null else category.id
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = { Text(strings.newCategory) },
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
                    }) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = "Add category",
                            tint = TorboxColors.Primary
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

}
