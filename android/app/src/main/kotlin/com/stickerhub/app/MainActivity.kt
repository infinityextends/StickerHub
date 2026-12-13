package com.stickerhub.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.stickerhub.feature.library.theme.StickerHubColors
import com.stickerhub.feature.library.theme.StickerHubTheme
import com.stickerhub.feature.library.ui.CollectionsScreen
import com.stickerhub.feature.library.ui.LibraryScreen
import com.stickerhub.feature.library.ui.LibraryViewModel
import com.stickerhub.feature.settings.SettingsScreen
import com.stickerhub.feature.settings.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        val sharedUris = extractSharedUris(intent)
        setContent {
            StickerHubTheme {
                StickerHubRoot(initialSharedUris = sharedUris)
            }
        }
    }

    private fun extractSharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                }
            }
            else -> emptyList()
        }
    }
}

private enum class TopTab(val label: String) {
    LIBRARY("Library"),
    COLLECTIONS("Collections"),
    SETTINGS("Settings")
}

@Composable
private fun StickerHubRoot(initialSharedUris: List<Uri>) {
    var currentTab by remember { mutableStateOf(TopTab.LIBRARY) }
    val libraryVm: LibraryViewModel = hiltViewModel()
    val settingsVm: SettingsViewModel = hiltViewModel()

    val libraryState by libraryVm.uiState.collectAsState()
    val settingsState by settingsVm.uiState.collectAsState()

    LaunchedEffect(initialSharedUris) {
        if (initialSharedUris.isNotEmpty()) {
            libraryVm.enqueueImport(initialSharedUris, "share", "Shared Stickers")
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            libraryVm.enqueueImport(uris, "gallery", "Gallery Import")
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        uri?.let { settingsVm.exportBackup(it) }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { settingsVm.previewRestore(it) }
    }

    Scaffold(
        containerColor = StickerHubColors.SurfaceCanvas,
        bottomBar = {
            val navColors = NavigationBarItemDefaults.colors(
                selectedIconColor = StickerHubColors.AccentPrimaryButton,
                selectedTextColor = StickerHubColors.TextPrimary,
                indicatorColor = StickerHubColors.AccentSoft,
                unselectedIconColor = StickerHubColors.TextSecondary,
                unselectedTextColor = StickerHubColors.TextSecondary
            )
            NavigationBar(containerColor = StickerHubColors.SurfaceCard) {
                NavigationBarItem(
                    selected = currentTab == TopTab.LIBRARY,
                    onClick = { currentTab = TopTab.LIBRARY },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Library") },
                    label = { Text("Library") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = currentTab == TopTab.COLLECTIONS,
                    onClick = { currentTab = TopTab.COLLECTIONS },
                    icon = { Icon(Icons.Default.Collections, contentDescription = "Collections") },
                    label = { Text("Collections") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = currentTab == TopTab.SETTINGS,
                    onClick = { currentTab = TopTab.SETTINGS },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") },
                    colors = navColors
                )
            }
        }
    ) { innerPadding ->
        when (currentTab) {
            TopTab.LIBRARY -> LibraryScreen(
                state = libraryState,
                resolveFile = libraryVm::resolveDisplayImageFile,
                onQueryChange = libraryVm::onQueryChange,
                onFilterChange = libraryVm::onFilterChange,
                onImportClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onToggleFavourite = libraryVm::toggleFavourite,
                onDeleteSticker = libraryVm::softDeleteSticker,
                onAddTag = libraryVm::addTag,
                modifier = Modifier.padding(innerPadding)
            )
            TopTab.COLLECTIONS -> CollectionsScreen(
                collections = libraryState.collections,
                onCreateCollection = libraryVm::createCollection,
                modifier = Modifier.padding(innerPadding)
            )
            TopTab.SETTINGS -> SettingsScreen(
                state = settingsState,
                onExportBackupClick = { backupExportLauncher.launch("stickerhub-backup.zip") },
                onImportBackupClick = { backupImportLauncher.launch(arrayOf("application/zip")) },
                onClearCachesClick = settingsVm::clearCaches,
                onEmptyTrashClick = settingsVm::emptyTrash,
                onOpenKeyboardSettingsClick = settingsVm::openAndroidKeyboardSettings,
                onConfirmRestore = settingsVm::confirmRestore,
                onCancelRestore = settingsVm::cancelRestorePreview,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
