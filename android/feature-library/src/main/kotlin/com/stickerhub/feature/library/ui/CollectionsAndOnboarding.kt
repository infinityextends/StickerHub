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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.stickerhub.core.domain.model.Collection
import com.stickerhub.core.domain.model.StickerWithAsset
import com.stickerhub.feature.library.theme.StickerHubColors
import com.stickerhub.feature.library.theme.StickerHubRadii
import java.io.File

@Composable
fun CollectionsScreen(
    collections: List<Collection>,
    selectedCollection: Collection? = null,
    selectedCollectionStickers: List<StickerWithAsset> = emptyList(),
    resolveFile: (StickerWithAsset) -> File = { File(it.asset.internalPath) },
    onSelectCollection: (Collection?) -> Unit = {},
    onRemoveFromCollection: (String, String) -> Unit = { _, _ -> },
    onShareCollectionImages: (Collection, List<StickerWithAsset>) -> Unit = { _, _ -> },
    onShareCollectionZip: (Collection, List<StickerWithAsset>) -> Unit = { _, _ -> },
    onCreateCollection: (String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember { mutableStateOf("") }
    var showShareMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StickerHubColors.SurfaceCanvas)
            .padding(16.dp)
    ) {
        if (selectedCollection != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = { onSelectCollection(null) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to collections")
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(selectedCollection.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${selectedCollectionStickers.size} sticker(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = StickerHubColors.TextSecondary
                    )
                }
                if (selectedCollectionStickers.isNotEmpty()) {
                    Box {
                        IconButton(
                            onClick = { showShareMenu = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = "Share collection",
                                tint = StickerHubColors.AccentPrimaryButton
                            )
                        }
                        DropdownMenu(
                            expanded = showShareMenu,
                            onDismissRequest = { showShareMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Share as ZIP Pack") },
                                onClick = {
                                    showShareMenu = false
                                    onShareCollectionZip(selectedCollection, selectedCollectionStickers)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share All Stickers") },
                                onClick = {
                                    showShareMenu = false
                                    onShareCollectionImages(selectedCollection, selectedCollectionStickers)
                                }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (selectedCollectionStickers.isEmpty()) {
                Text(
                    "No stickers in this collection yet. Open any sticker in Library to add it here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StickerHubColors.TextSecondary
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 96.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(selectedCollectionStickers, key = { it.sticker.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(StickerHubRadii.Tile),
                            colors = CardDefaults.cardColors(containerColor = StickerHubColors.SurfaceCard),
                            border = BorderStroke(1.dp, StickerHubColors.BorderHairline),
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                        ) {
                            Box(Modifier.fillMaxSize().padding(6.dp)) {
                                AsyncImage(
                                    model = resolveFile(item),
                                    contentDescription = item.sticker.displayName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = StickerHubColors.SurfaceCard.copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .size(28.dp)
                                        .clickable {
                                            onRemoveFromCollection(selectedCollection.id, item.sticker.id)
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove from ${selectedCollection.name}",
                                        tint = StickerHubColors.SemanticDanger,
                                        modifier = Modifier.padding(4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            return
        }

        Text("Collections", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("New collection name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreateCollection(name, null)
                        name = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StickerHubColors.AccentPrimaryButton,
                    contentColor = Color.White
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Create")
            }
        }

        Spacer(Modifier.height(16.dp))

        if (collections.isEmpty()) {
            Text(
                "Group stickers from different packs into custom collections.",
                style = MaterialTheme.typography.bodyMedium,
                color = StickerHubColors.TextSecondary
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(collections, key = { it.id }) { collection ->
                    Card(
                        shape = RoundedCornerShape(StickerHubRadii.Card),
                        colors = CardDefaults.cardColors(containerColor = StickerHubColors.SurfaceCard),
                        border = BorderStroke(1.dp, StickerHubColors.BorderHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCollection(collection) }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(collection.name, style = MaterialTheme.typography.titleMedium)
                            collection.description?.let {
                                Spacer(Modifier.height(4.dp))
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = StickerHubColors.TextSecondary)
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Tap to open",
                                style = MaterialTheme.typography.labelSmall,
                                color = StickerHubColors.AccentPrimaryButton
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OnboardingScreen(
    onImportPhotos: () -> Unit,
    onImportZip: () -> Unit,
    onContinueToLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StickerHubColors.SurfaceCanvas)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Welcome to StickerHub", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(10.dp))
        Text(
            "Every sticker. One library. Anywhere. Your stickers stay 100% offline on your device—no account, no cloud, and zero keystroke tracking.",
            style = MaterialTheme.typography.bodyMedium,
            color = StickerHubColors.TextSecondary
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onImportPhotos,
            colors = ButtonDefaults.buttonColors(
                containerColor = StickerHubColors.AccentPrimaryButton,
                contentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Import from Photos / Gallery")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onImportZip,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Import ZIP Pack or Files", color = StickerHubColors.TextPrimary)
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = onContinueToLibrary,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Open Library", color = StickerHubColors.AccentSecondary)
        }
    }
}
