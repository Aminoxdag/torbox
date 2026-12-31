package com.torbox.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.ui.AppViewModel
import com.torbox.manager.ui.EmptyState
import com.torbox.manager.ui.ItemCard
import com.torbox.manager.ui.SectionHeader
import com.torbox.manager.ui.UiState
import com.torbox.manager.ui.theme.TorboxColors

@Composable
fun SearchScreen(
    state: UiState,
    viewModel: AppViewModel,
    onOpenItem: (DownloadItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val localMatches = remember(query, state.items) {
        if (query.isBlank()) emptyList()
        else state.items.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }
    val results = state.searchResults

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(18.dp))
        Text(
            "Search",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black
        )
        Text(
            "Searches your whole TorBox account by name and file name.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                if (it.isBlank()) viewModel.clearSearch()
            },
            label = { Text("Search your TorBox library") },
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
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TorboxColors.Primary,
                focusedLabelColor = TorboxColors.Primary,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )

        when {
            query.isBlank() -> EmptyState(
                Icons.Filled.Search,
                "Find anything",
                "Type a movie or show name, then press Search on the keyboard."
            )
            results != null -> {
                SectionHeader("${results.size} results on TorBox")
                if (results.isEmpty()) {
                    EmptyState(
                        Icons.Filled.SearchOff,
                        "No matches",
                        "Nothing in your account matches “$query”."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(results, key = { it.key }) { item ->
                            ItemCard(item, onClick = { onOpenItem(item) })
                        }
                        item { Spacer(Modifier.height(110.dp)) }
                    }
                }
            }
            else -> {
                SectionHeader("In your loaded library")
                if (localMatches.isEmpty()) {
                    EmptyState(
                        Icons.Filled.SearchOff,
                        "No local matches",
                        "Press Search to query your full TorBox account."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(localMatches, key = { it.key }) { item ->
                            ItemCard(item, onClick = { onOpenItem(item) })
                        }
                        item { Spacer(Modifier.height(110.dp)) }
                    }
                }
            }
        }
    }
}
