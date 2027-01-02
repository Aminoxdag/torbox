package com.torbox.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.EmptyState
import com.torbox.manager.ui.GhostButton
import com.torbox.manager.ui.ItemCard
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.PosterCard
import com.torbox.manager.ui.UiState
import com.torbox.manager.ui.theme.TorboxColors
import com.torbox.manager.util.cleanTitle
import com.torbox.manager.util.displayTitle
import com.torbox.manager.util.isTvShow

private enum class LibraryFilter { ALL, MOVIES, TV, FAVORITES, AIRLOCK }

private enum class LibrarySort { RECENT, NAME, SIZE, OLDEST }

/**
 * Compact library: title row with small sort / view-toggle icon buttons,
 * one tidy search field, ONE horizontally scrollable row of small filter
 * chips, then a 3-column poster grid (or list). Sort + local categories
 * live in the bottom sheet behind the tune icon. No hearts anywhere —
 * saving happens from the detail screen (bookmark in list rows only).
 */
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
    var query by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var newCategory by remember { mutableStateOf("") }
    var showOptions by remember { mutableStateOf(false) }

    val strings = LocalStrings.current
    val arabic = strings.library == "المكتبة"
    val favorites by viewModel.favorites.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val itemCategories by viewModel.itemCategories.collectAsState()
    val favoriteKeys = favorites.map { "${it.type}:${it.itemId}" }.toSet()

    var visibleCount by remember(filter, sort, categoryId, query) { mutableStateOf(48) }
    val filtered = remember(
        state.items, filter, sort, favoriteKeys, categoryId, itemCategories, query
    ) {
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
        val needle = query.trim().lowercase()
        if (needle.isNotEmpty()) {
            list = list.filter {
                displayTitle(it).lowercase().contains(needle) ||
                    cleanTitle(it.name).lowercase().contains(needle) ||
                    it.name.lowercase().contains(needle)
            }
        }
        when (sort) {
            LibrarySort.RECENT -> list.sortedByDescending { it.createdAt ?: "" }
            LibrarySort.OLDEST -> list.sortedBy { it.createdAt ?: "" }
            LibrarySort.NAME -> list.sortedBy { cleanTitle(it.name).lowercase() }
            LibrarySort.SIZE -> list.sortedByDescending { it.size }
        }
    }

    val optionsActive = categoryId != null || sort != LibrarySort.RECENT

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.refreshAll() },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        strings.library,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        if (filtered.size == state.items.size) {
                            "${state.items.size} ${strings.items}"
                        } else {
                            "${filtered.size} / ${state.items.size} ${strings.items}"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                SmallIconButton(
                    icon = Icons.Filled.Tune,
                    description = if (arabic) "الترتيب والتصنيفات" else "Sort & categories",
                    active = optionsActive
                ) { showOptions = true }
                Spacer(Modifier.width(8.dp))
                SmallIconButton(
                    icon = if (grid) Icons.Filled.ViewList else Icons.Filled.GridView,
                    description = if (grid) "List view" else "Grid view",
                    active = false
                ) { grid = !grid }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchLibrary) },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                Icons.Filled.Close, contentDescription = strings.clear,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TorboxColors.Primary.copy(alpha = 0.7f),
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    LibraryChip(label, filter == entry, count) { filter = entry }
                }
            }
            val activeCategory = categories.firstOrNull { it.id == categoryId }
            if (activeCategory != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LibraryChip(activeCategory.name, selected = true) { categoryId = null }
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = { categoryId = null },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Filled.Close, contentDescription = strings.clear,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                EmptyState(
                    Icons.Filled.Movie,
                    strings.noItems,
                    strings.searchHint
                )
            } else if (grid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    gridItems(filtered.take(visibleCount), key = { it.key }) { item ->
                        PosterCard(
                            item = item,
                            onClick = { onOpenItem(item) }
                        )
                    }
                    if (filtered.size > visibleCount) {
                        item(span = { GridItemSpan(3) }) {
                            GhostButton(
                                if (arabic) {
                                    "عرض المزيد (${filtered.size - visibleCount})"
                                } else {
                                    "Show more (${filtered.size - visibleCount})"
                                },
                                onClick = { visibleCount += 48 },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    item(span = { GridItemSpan(3) }) { Spacer(Modifier.height(100.dp)) }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered.take(visibleCount), key = { it.key }) { item ->
                        val saved = item.key in favoriteKeys
                        ItemCard(item, onClick = { onOpenItem(item) }) {
                            IconButton(onClick = { viewModel.toggleFavorite(item) }) {
                                Icon(
                                    if (saved) Icons.Filled.Bookmark
                                    else Icons.Filled.BookmarkBorder,
                                    contentDescription = if (arabic) {
                                        if (saved) "محفوظ" else "حفظ"
                                    } else {
                                        if (saved) "Saved" else "Save"
                                    },
                                    tint = if (saved) TorboxColors.Primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (filtered.size > visibleCount) {
                        item {
                            GhostButton(
                                if (arabic) {
                                    "عرض المزيد (${filtered.size - visibleCount})"
                                } else {
                                    "Show more (${filtered.size - visibleCount})"
                                },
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
                    if (arabic) "الترتيب والتصنيفات" else "Sort & categories",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    if (arabic) "ترتيب حسب" else "Sort by",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LibrarySort.entries) { entry ->
                        val label = when (entry) {
                            LibrarySort.RECENT -> strings.recent
                            LibrarySort.NAME -> strings.nameAZ
                            LibrarySort.SIZE -> strings.largest
                            LibrarySort.OLDEST -> strings.oldest
                        }
                        LibraryChip(label, sort == entry) { sort = entry }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    strings.localCategories,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        LibraryChip(strings.allCategories, categoryId == null) {
                            categoryId = null
                        }
                    }
                    items(categories, key = { it.id }) { category ->
                        LibraryChip(category.name, categoryId == category.id) {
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
                        shape = RoundedCornerShape(14.dp),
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

/** Small, quiet filter chip: label + muted count, never a huge pill. */
@Composable
private fun LibraryChip(
    text: String,
    selected: Boolean,
    count: Int? = null,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color(0xFF0C3B2A) else scheme.surfaceVariant)
            .border(
                1.dp,
                if (selected) TorboxColors.Primary.copy(alpha = 0.55f) else scheme.outline,
                RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            color = if (selected) Color(0xFFA7D8C2) else scheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
        if (count != null) {
            Spacer(Modifier.width(5.dp))
            Text(
                count.toString(),
                color = if (selected) {
                    Color(0xFFA7D8C2).copy(alpha = 0.65f)
                } else {
                    scheme.onSurfaceVariant.copy(alpha = 0.55f)
                },
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SmallIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(
                if (active) Color(0xFF0C3B2A)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                1.dp,
                if (active) TorboxColors.Primary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outline,
                CircleShape
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (active) Color(0xFFA7D8C2) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp)
        )
    }
}
