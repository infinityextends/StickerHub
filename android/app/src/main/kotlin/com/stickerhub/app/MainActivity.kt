package com.stickerhub.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stickerhub.feature.library.theme.StickerHubColors
import com.stickerhub.feature.library.theme.StickerHubTheme
import com.stickerhub.feature.library.ui.CollectionsScreen
import com.stickerhub.feature.library.ui.LibraryScreen
import com.stickerhub.feature.library.ui.LibraryViewModel
import com.stickerhub.feature.library.ui.StickerEditorSheet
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StickerHubRoot(initialSharedUris: List<Uri>) {
    var currentTab by remember { mutableStateOf(TopTab.LIBRARY) }
    var showImportSheet by remember { mutableStateOf(false) }
    var whatsappOnlyToday by remember { mutableStateOf(false) }
    var editorPhotoUri by remember { mutableStateOf<Uri?>(null) }
    val libraryVm: LibraryViewModel = hiltViewModel()
    val settingsVm: SettingsViewModel = hiltViewModel()
    val context = androidx.compose.ui.platform.LocalContext.current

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

    val studioPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            editorPhotoUri = uri
        }
    }

    val filesOrZipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val isZip = uris.any { it.toString().lowercase().endsWith(".zip") }
            libraryVm.enqueueImport(uris, if (isZip) "zip" else "files", if (isZip) "ZIP Pack" else "Imported Files")
        }
    }

    val whatsappFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            libraryVm.enqueueFolderImport(
                treeUri = treeUri,
                sourceType = "whatsapp",
                packName = if (whatsappOnlyToday) "WhatsApp Personal (Today)" else "WhatsApp Stickers",
                onlyToday = whatsappOnlyToday
            )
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
                onImportClick = { showImportSheet = true },
                onToggleFavourite = libraryVm::toggleFavourite,
                onDeleteSticker = libraryVm::softDeleteSticker,
                onAddTag = libraryVm::addTag,
                onAddToCollection = libraryVm::addStickerToCollection,
                onRemoveFromCollection = libraryVm::removeStickerFromCollection,
                onCreateAndAddCollection = libraryVm::createCollectionAndAddSticker,
                loadStickerCollectionIds = libraryVm::getCollectionIdsForSticker,
                onEditSticker = { item ->
                    editorPhotoUri = Uri.fromFile(libraryVm.resolveOriginalFile(item))
                },
                onShareSticker = libraryVm::shareSingleSticker,
                modifier = Modifier.padding(innerPadding)
            )
            TopTab.COLLECTIONS -> CollectionsScreen(
                collections = libraryState.collections,
                selectedCollection = libraryState.selectedCollection,
                selectedCollectionStickers = libraryState.selectedCollectionStickers,
                resolveFile = libraryVm::resolveDisplayImageFile,
                onSelectCollection = libraryVm::selectCollection,
                onRemoveFromCollection = libraryVm::removeStickerFromCollection,
                onShareCollectionImages = libraryVm::shareCollectionStickers,
                onShareCollectionZip = libraryVm::shareCollectionAsZip,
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
                onDeleteAllDataConfirmed = settingsVm::deleteAllAppData,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }

    if (showImportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showImportSheet = false },
            containerColor = StickerHubColors.SurfaceCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Import Stickers", style = MaterialTheme.typography.titleMedium)
                ImportSourceOption(
                    title = "Create Sticker from Photo (Editor)",
                    subtitle = "Crop, scale, add text & white border to turn any photo into a sticker",
                    onClick = {
                        showImportSheet = false
                        studioPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
                ImportSourceOption(
                    title = "Photos & Gallery",
                    subtitle = "Pick PNG, WebP, GIF, or JPEG images from your device",
                    onClick = {
                        showImportSheet = false
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
                ImportSourceOption(
                    title = "Files & ZIP Packs",
                    subtitle = "Import sticker files or .zip packs",
                    onClick = {
                        showImportSheet = false
                        filesOrZipPicker.launch(arrayOf("image/*", "application/zip", "application/octet-stream"))
                    }
                )
                ImportSourceOption(
                    title = "WhatsApp Personal (Today Only)",
                    subtitle = "Send your Starred stickers to 'You' in WhatsApp first, then tap here to import only today's",
                    onClick = {
                        showImportSheet = false
                        whatsappOnlyToday = true
                        val hintUri = DocumentsContract.buildDocumentUri(
                            "com.android.externalstorage.documents",
                            "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers"
                        )
                        whatsappFolderPicker.launch(hintUri)
                    }
                )
                ImportSourceOption(
                    title = "WhatsApp Stickers Folder (All)",
                    subtitle = "Import every sticker cached in WhatsApp Stickers",
                    onClick = {
                        showImportSheet = false
                        whatsappOnlyToday = false
                        val hintUri = DocumentsContract.buildDocumentUri(
                            "com.android.externalstorage.documents",
                            "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers"
                        )
                        whatsappFolderPicker.launch(hintUri)
                    }
                )
                ImportSourceOption(
                    title = "Telegram / Other Apps",
                    subtitle = "Open Telegram or any app, tap Share -> StickerHub",
                    onClick = {
                        showImportSheet = false
                        val tg = context.packageManager.getLaunchIntentForPackage("org.telegram.messenger")
                        if (tg != null) context.startActivity(tg)
                    }
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    editorPhotoUri?.let { uri ->
        StickerEditorSheet(
            photoUri = uri,
            onDismiss = { editorPhotoUri = null },
            onSaveSticker = { renderedFile, name ->
                libraryVm.importCreatedSticker(renderedFile, name)
                editorPhotoUri = null
            }
        )
    }
}

@Composable
private fun ImportSourceOption(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = StickerHubColors.SurfaceCanvas),
        border = BorderStroke(1.dp, StickerHubColors.BorderHairline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.labelLarge, color = StickerHubColors.TextSecondary)
        }
    }
}
