package com.torbox.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.EmptyState
import com.torbox.manager.ui.Chip
import com.torbox.manager.ui.PosterCard
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.SectionHeader
import com.torbox.manager.ui.UiState
import com.torbox.manager.ui.theme.TorboxColors

@Composable
fun SearchScreen(
    state: UiState,
    viewModel: AppViewModel,
    onOpenItem: (DownloadItem) -> Unit
) {
    val strings = LocalStrings.current
    var query by remember { mutableStateOf("") }
    val localMatches = remember(query, state.items) {
        if (query.isBlank()) emptyList()
        else state.items.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }
    val results = state.searchResults

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(14.dp))
        Text(
            strings.search,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black
        )
        Text(
            strings.searchHint,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                if (it.isBlank()) viewModel.clearSearch()
            },
            label = { Text(strings.searchLibrary) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searching) {
                    CircularProgressIndicator(color = TorboxColors.Primary)
                } else if (query.isNotEmpty()) {
                    IconButton(onClick = {
                        query = ""
                        viewModel.clearSearch()
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.search(query) }),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TorboxColors.Primary,
                focusedLabelColor = TorboxColors.Primary,
                unfocusedBorderColor = Color(0xFF1B2921),
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        Spacer(Modifier.height(10.dp))
        var discovery by remember { mutableStateOf("all") }
        val discoveryChips = listOf(
            "all" to strings.all,
            "movies" to strings.movies,
            "tv" to strings.tvShows,
            "airlock" to strings.airlock
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(discoveryChips) { (key, label) ->
                Chip(label, discovery == key) { discovery = key }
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
                    Modifier
                        .width(3.dp)
                        .height(20.dp)
                        .clip(RoundedCornerShape(50))
                        .background(TorboxColors.Primary)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    if (query.isBlank()) strings.recentlyAdded
                    else if (strings.search == "بحث") "نتائج مطابقة لـ «$query»"
                    else "Matches for “$query”",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        fun discoveryFilter(list: List<DownloadItem>) = when (discovery) {
            "movies" -> list.filter { !com.torbox.manager.util.isTvShow(it.name) }
            "tv" -> list.filter { com.torbox.manager.util.isTvShow(it.name) }
            "airlock" -> list.filter { it.airlocked }
            else -> list
        }

        when {
            query.isBlank() -> {
                SectionHeader(strings.recentlyAdded)
                val recent = discoveryFilter(state.items).take(12)
                if (recent.isEmpty()) {
                    EmptyState(
                        Icons.Filled.Search,
                        strings.searchLibrary,
                        strings.searchHint
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(recent.chunked(3)) { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                rowItems.forEach { item ->
                                    PosterCard(
                                        item,
                                        onClick = { onOpenItem(item) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        item { Spacer(Modifier.height(110.dp)) }
                    }
                }
            }
            results != null -> {
                SectionHeader("${results.size} · TorBox")
                if (results.isEmpty()) {
                    EmptyState(
                        Icons.Filled.SearchOff,
                        strings.noResults,
                        "“$query”"
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(discoveryFilter(results).chunked(3)) { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                rowItems.forEach { item ->
                                    PosterCard(
                                        item,
                                        onClick = { onOpenItem(item) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        item { Spacer(Modifier.height(110.dp)) }
                    }
                }
            }
            else -> {
                SectionHeader(strings.library)
                if (localMatches.isEmpty()) {
                    EmptyState(
                        Icons.Filled.SearchOff,
                        strings.noResults,
                        strings.searchHint
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(discoveryFilter(localMatches).chunked(3)) { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                rowItems.forEach { item ->
                                    PosterCard(
                                        item,
                                        onClick = { onOpenItem(item) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        item { Spacer(Modifier.height(110.dp)) }
                    }
                }
            }
        }
    }
}
