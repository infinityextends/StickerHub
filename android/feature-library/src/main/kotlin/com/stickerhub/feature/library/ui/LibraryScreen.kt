package com.stickerhub.feature.library.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.stickerhub.core.domain.model.LibraryFilter
import com.stickerhub.core.domain.model.StickerWithAsset
import com.stickerhub.feature.library.theme.StickerHubColors
import com.stickerhub.feature.library.theme.StickerHubRadii
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    resolveFile: (StickerWithAsset) -> File,
    onQueryChange: (String) -> Unit,
    onFilterChange: (LibraryFilter) -> Unit,
    onImportClick: () -> Unit,
    onToggleFavourite: (String) -> Unit,
    onDeleteSticker: (String) -> Unit,
    onAddTag: (String, String) -> Unit,
    onAddToCollection: (String, String) -> Unit = { _, _ -> },
    onRemoveFromCollection: (String, String) -> Unit = { _, _ -> },
    onCreateAndAddCollection: (String, String) -> Unit = { _, _ -> },
    loadStickerCollectionIds: suspend (String) -> Set<String> = { emptySet() },
    onEditSticker: (StickerWithAsset) -> Unit = {},
    onShareSticker: (StickerWithAsset) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedSticker by remember { mutableStateOf<StickerWithAsset?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StickerHubColors.SurfaceCanvas)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "StickerHub",
                style = MaterialTheme.typography.headlineSmall
            )
            Button(
                onClick = onImportClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StickerHubColors.AccentPrimaryButton,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(StickerHubRadii.Button),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import")
            }
        }

        Spacer(Modifier.height(12.dp))

        // Search Bar
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    "Search stickers, packs, tags...",
                    color = StickerHubColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = StickerHubColors.TextSecondary)
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(StickerHubRadii.SearchBar),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = StickerHubColors.SurfaceCard,
                unfocusedContainerColor = StickerHubColors.SurfaceCard,
                focusedBorderColor = StickerHubColors.AccentPrimary,
                unfocusedBorderColor = StickerHubColors.BorderHairline
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        // Filter Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryFilter.entries) { filter ->
                val selected = state.filter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(filter) },
                    label = {
                        Text(
                            when (filter) {
                                LibraryFilter.ALL -> "All"
                                LibraryFilter.FAVOURITES -> "Favs"
                                LibraryFilter.ANIMATED -> "Animated"
                                LibraryFilter.COLLECTIONS -> "Collections"
                            }
                        )
                    },
                    shape = RoundedCornerShape(StickerHubRadii.Chip),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StickerHubColors.AccentSoft,
                        selectedLabelColor = StickerHubColors.TextPrimary,
                        containerColor = StickerHubColors.SurfaceSubtle
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        state.activeJob?.let { job ->
            val bg = when (job.status) {
                com.stickerhub.core.domain.model.ImportJobStatus.COMPLETED -> StickerHubColors.AccentSoft
                com.stickerhub.core.domain.model.ImportJobStatus.PARTIAL -> StickerHubColors.AccentSoft
                com.stickerhub.core.domain.model.ImportJobStatus.FAILED -> StickerHubColors.SemanticDanger.copy(alpha = 0.12f)
                else -> StickerHubColors.SurfaceSubtle
            }
            Surface(
                color = bg,
                shape = RoundedCornerShape(StickerHubRadii.Chip),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Text(
                    text = when (job.status) {
                        com.stickerhub.core.domain.model.ImportJobStatus.RUNNING,
                        com.stickerhub.core.domain.model.ImportJobStatus.QUEUED ->
                            "Importing ${job.processedItems}/${job.totalItems} stickers..."
                        com.stickerhub.core.domain.model.ImportJobStatus.COMPLETED ->
                            "Imported ${job.processedItems} sticker(s)"
                        com.stickerhub.core.domain.model.ImportJobStatus.PARTIAL ->
                            "Imported ${job.processedItems}, ${job.failedItems} unsupported/skipped"
                        else -> "Import ${job.status.name.lowercase()} (${job.failedItems} failed)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        when {
            state.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = StickerHubColors.AccentPrimaryButton)
                }
            }

            state.errorMessage != null -> {
                ErrorStateCard(message = state.errorMessage, onRetry = onImportClick)
            }

            state.stickers.isEmpty() -> {
                EmptyLibraryState(
                    isSearch = state.query.isNotBlank(),
                    onImportClick = onImportClick
                )
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 96.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.recents.isNotEmpty() && state.query.isBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column {
                                Text(
                                    text = "RECENT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StickerHubColors.TextSecondary
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.recents, key = { "recent_${it.sticker.id}" }) { recent ->
                                        StickerTile(
                                            item = recent,
                                            file = resolveFile(recent),
                                            onClick = { selectedSticker = recent },
                                            modifier = Modifier.size(72.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "STICKERS (${state.stickers.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StickerHubColors.TextSecondary
                                )
                            }
                        }
                    }

                    items(state.stickers, key = { it.sticker.id }) { item ->
                        StickerTile(
                            item = item,
                            file = resolveFile(item),
                            onClick = { selectedSticker = item },
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                        )
                    }
                }
            }
        }
    }

    selectedSticker?.let { item ->
        var tagInput by remember { mutableStateOf("") }
        var newCollectionName by remember { mutableStateOf("") }
        var addedBanner by remember { mutableStateOf<String?>(null) }
        var memberCollectionIds by remember(item.sticker.id) { mutableStateOf<Set<String>>(emptySet()) }
        LaunchedEffect(item.sticker.id, state.collections) {
            memberCollectionIds = loadStickerCollectionIds(item.sticker.id)
        }
        ModalBottomSheet(
            onDismissRequest = { selectedSticker = null },
            containerColor = StickerHubColors.SurfaceCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = resolveFile(item),
                        contentDescription = item.sticker.displayName,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(StickerHubRadii.Tile))
                            .background(StickerHubColors.SurfaceSubtle),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.sticker.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${item.asset.width}×${item.asset.height} · ${item.asset.mimeType}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        if (item.asset.isAnimated) {
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                color = StickerHubColors.AccentSoft,
                                shape = RoundedCornerShape(StickerHubRadii.Chip)
                            ) {
                                Text(
                                    "Animated · ${item.asset.frameCount} frames",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StickerHubColors.AccentSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { onToggleFavourite(item.sticker.id) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (item.sticker.isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Toggle favourite",
                            tint = StickerHubColors.AccentPrimaryButton
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { tagInput = it },
                        placeholder = { Text("Add search tag...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onAddTag(item.sticker.id, tagInput)
                            tagInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StickerHubColors.AccentPrimaryButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Add")
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Collections (tap to add or remove)", style = MaterialTheme.typography.labelLarge)
                addedBanner?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = StickerHubColors.SemanticSuccess)
                }
                if (state.collections.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.collections, key = { it.id }) { col ->
                            val isMember = col.id in memberCollectionIds
                            FilterChip(
                                selected = isMember,
                                onClick = {
                                    if (isMember) {
                                        onRemoveFromCollection(col.id, item.sticker.id)
                                        memberCollectionIds = memberCollectionIds - col.id
                                        addedBanner = "Removed from ${col.name}"
                                    } else {
                                        onAddToCollection(col.id, item.sticker.id)
                                        memberCollectionIds = memberCollectionIds + col.id
                                        addedBanner = "Added to ${col.name}"
                                    }
                                },
                                label = { Text(if (isMember) "✕ ${col.name}" else "+ ${col.name}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StickerHubColors.AccentSoft,
                                    selectedLabelColor = StickerHubColors.TextPrimary
                                )
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newCollectionName,
                        onValueChange = { newCollectionName = it },
                        placeholder = { Text("New collection name...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (newCollectionName.isNotBlank()) {
                                val colName = newCollectionName.trim()
                                onCreateAndAddCollection(colName, item.sticker.id)
                                addedBanner = "Created & added to $colName"
                                newCollectionName = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StickerHubColors.AccentPrimaryButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Create")
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onEditSticker(item)
                            selectedSticker = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StickerHubColors.AccentPrimaryButton,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(StickerHubRadii.Button),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Edit in Studio")
                    }
                    OutlinedButton(
                        onClick = { onShareSticker(item) },
                        shape = RoundedCornerShape(StickerHubRadii.Button),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Share Sticker", color = StickerHubColors.TextPrimary)
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onDeleteSticker(item.sticker.id)
                        selectedSticker = null
                    },
                    border = BorderStroke(1.dp, StickerHubColors.SemanticDanger),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Move to Trash", color = StickerHubColors.SemanticDanger)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StickerTile(
    item: StickerWithAsset,
    file: File,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .semantics { contentDescription = "Sticker ${item.sticker.displayName}" }
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(StickerHubRadii.Tile),
        colors = CardDefaults.cardColors(containerColor = StickerHubColors.SurfaceCard),
        border = BorderStroke(1.dp, StickerHubColors.BorderHairline)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
            AsyncImage(
                model = file,
                contentDescription = item.sticker.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            if (item.asset.isAnimated) {
                Surface(
                    color = StickerHubColors.AccentSecondary.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Text(
                        "ANIM",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(isSearch: Boolean, onImportClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (isSearch) "No matching stickers" else "Your sticker library is empty",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (isSearch) {
                "Try a different keyword, pack name, or tag."
            } else {
                "Import stickers from Photos, Files, or a ZIP pack. Everything stays offline on your device."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = StickerHubColors.TextSecondary
        )
        if (!isSearch) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onImportClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StickerHubColors.AccentPrimaryButton,
                    contentColor = Color.White
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Import Stickers")
            }
        }
    }
}

@Composable
private fun ErrorStateCard(message: String, onRetry: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StickerHubColors.SurfaceCard),
        border = BorderStroke(1.dp, StickerHubColors.SemanticDanger),
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Something went wrong", style = MaterialTheme.typography.titleMedium, color = StickerHubColors.SemanticDanger)
            Spacer(Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = StickerHubColors.AccentPrimaryButton)
            ) {
                Text("Retry")
            }
        }
    }
}
