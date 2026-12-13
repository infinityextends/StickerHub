package com.stickerhub.feature.library.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.stickerhub.core.domain.model.Collection
import com.stickerhub.feature.library.theme.StickerHubColors
import com.stickerhub.feature.library.theme.StickerHubRadii

@Composable
fun CollectionsScreen(
    collections: List<Collection>,
    onCreateCollection: (String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StickerHubColors.SurfaceCanvas)
            .padding(16.dp)
    ) {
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
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(collection.name, style = MaterialTheme.typography.titleMedium)
                            collection.description?.let {
                                Spacer(Modifier.height(4.dp))
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = StickerHubColors.TextSecondary)
                            }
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
