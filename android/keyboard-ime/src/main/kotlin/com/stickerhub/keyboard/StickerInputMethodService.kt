package com.stickerhub.keyboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.inputmethod.EditorInfo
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import coil3.compose.AsyncImage
import com.stickerhub.core.data.storage.FileStore
import com.stickerhub.core.domain.model.StickerWithAsset
import com.stickerhub.core.domain.repository.StickerRepository
import com.stickerhub.feature.library.theme.StickerHubColors
import com.stickerhub.feature.library.theme.StickerHubRadii
import com.stickerhub.feature.library.theme.StickerHubTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/**
 * StickerHub Rich-Content Android IME (`InputMethodService`).
 * - Reads `EditorInfoCompat.getContentMimeTypes`
 * - Inserts via `InputConnectionCompat.commitContent` using a scoped `FileProvider` over `renditions/`
 * - Falls back to inline Share Sheet if editor rejects MIME
 * - Zero keystroke logging, zero network permission.
 */
@AndroidEntryPoint
class StickerInputMethodService : InputMethodService(), LifecycleOwner, SavedStateRegistryOwner {

    @Inject lateinit var stickerRepository: StickerRepository
    @Inject lateinit var fileStore: FileStore

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var currentEditorInfo: EditorInfo? = null
    private var acceptedMimes: Array<String> = emptyArray()

    enum class KbFilter { ALL, RECENTS, FAVS, ANIMATED }

    private val stickersFlow = MutableStateFlow<List<StickerWithAsset>>(emptyList())
    private var searchQuery by mutableStateOf("")
    private var kbFilter by mutableStateOf(KbFilter.ALL)
    private var feedbackText by mutableStateOf<String?>(null)
    private var fallbackSticker by mutableStateOf<StickerWithAsset?>(null)

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        refreshStickers()
    }

    override fun onCreateInputView(): View {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@StickerInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@StickerInputMethodService)
            setContent {
                val items by stickersFlow.collectAsState()
                StickerHubTheme {
                    KeyboardPanel(
                        stickers = items,
                        query = searchQuery,
                        activeFilter = kbFilter,
                        feedbackText = feedbackText,
                        showShareFallback = fallbackSticker != null,
                        onQueryChange = {
                            searchQuery = it
                            refreshStickers()
                        },
                        onFilterChange = {
                            kbFilter = it
                            refreshStickers()
                        },
                        onSwitchIme = { switchToPreviousOrNextIme() },
                        onStickerTap = { deliverSticker(it) },
                        onShareFallbackTap = { fallbackSticker?.let { launchShareFallback(it) } },
                        resolvePreviewFile = { resolvePreviewFile(it) }
                    )
                }
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        currentEditorInfo = info
        acceptedMimes = if (info != null) EditorInfoCompat.getContentMimeTypes(info) else emptyArray()
        feedbackText = null
        fallbackSticker = null
        refreshStickers()
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        scope.cancel()
        super.onDestroy()
    }

    private fun refreshStickers() {
        scope.launch {
            stickersFlow.value = when {
                searchQuery.isNotBlank() -> stickerRepository.searchStickers(
                    query = searchQuery,
                    animatedOnly = kbFilter == KbFilter.ANIMATED,
                    limit = 60
                )
                kbFilter == KbFilter.RECENTS -> stickerRepository.observeRecents(40).first()
                kbFilter == KbFilter.FAVS -> stickerRepository.observeLibrary(
                    com.stickerhub.core.domain.model.LibraryFilter.FAVOURITES,
                    ""
                ).first()
                else -> stickerRepository.searchStickers(
                    query = "",
                    animatedOnly = kbFilter == KbFilter.ANIMATED,
                    limit = 60
                )
            }
        }
    }

    private fun deliverSticker(sticker: StickerWithAsset) {
        val editor = currentEditorInfo
        val ic = currentInputConnection
        val selectedMime = MimeNegotiator.selectAcceptedMimeType(sticker, acceptedMimes)

        val renditionFile = resolveRenditionForDelivery(sticker)
        if (editor == null || ic == null || selectedMime == null || !renditionFile.exists()) {
            fallbackSticker = sticker
            feedbackText = "This app doesn't accept direct stickers"
            return
        }

        val authority = "${packageName}.fileprovider"
        val contentUri: Uri = FileProvider.getUriForFile(this, authority, renditionFile)

        val description = ClipDescription(sticker.sticker.displayName, arrayOf(selectedMime))
        val contentInfo = InputContentInfoCompat(contentUri, description, null)
        val flags = InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION

        val committed = InputConnectionCompat.commitContent(ic, editor, contentInfo, flags, null)
        if (committed) {
            fallbackSticker = null
            feedbackText = "Inserted"
            scope.launch { stickerRepository.recordUsage(sticker.sticker.id) }
        } else {
            fallbackSticker = sticker
            feedbackText = "This app doesn't accept direct stickers"
        }
    }

    private fun launchShareFallback(sticker: StickerWithAsset) {
        val file = resolveRenditionForDelivery(sticker)
        if (!file.exists()) return
        val authority = "${packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(this, authority, file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = sticker.asset.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(sticker.sticker.displayName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(Intent.createChooser(shareIntent, "Share Sticker").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        scope.launch { stickerRepository.recordUsage(sticker.sticker.id) }
    }

    private fun resolvePreviewFile(sticker: StickerWithAsset): File {
        sticker.thumbnailPath?.let { rel ->
            val f = fileStore.thumbnailFile(rel)
            if (f.exists()) return f
        }
        return resolveRenditionForDelivery(sticker)
    }

    private fun resolveRenditionForDelivery(sticker: StickerWithAsset): File {
        sticker.keyboardPreviewPath?.let { rel ->
            val f = fileStore.renditionFile(rel)
            if (f.exists()) return f
        }
        return File(fileStore.renditionsDir, "${sticker.asset.sha256.take(2)}/${sticker.asset.sha256}_kb.png")
    }

    private fun switchToPreviousOrNextIme() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            switchToNextInputMethod(false)
        }
    }
}

@Composable
private fun KeyboardPanel(
    stickers: List<StickerWithAsset>,
    query: String,
    activeFilter: StickerInputMethodService.KbFilter,
    feedbackText: String?,
    showShareFallback: Boolean,
    onQueryChange: (String) -> Unit,
    onFilterChange: (StickerInputMethodService.KbFilter) -> Unit,
    onSwitchIme: () -> Unit,
    onStickerTap: (StickerWithAsset) -> Unit,
    onShareFallbackTap: () -> Unit,
    resolvePreviewFile: (StickerWithAsset) -> File
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(310.dp)
            .background(StickerHubColors.SurfaceSubtle)
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onSwitchIme, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Language, contentDescription = "Switch keyboard", tint = StickerHubColors.TextPrimary)
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search stickers...", style = MaterialTheme.typography.labelLarge) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                StickerInputMethodService.KbFilter.ALL to "All",
                StickerInputMethodService.KbFilter.RECENTS to "Recent",
                StickerInputMethodService.KbFilter.FAVS to "Favs",
                StickerInputMethodService.KbFilter.ANIMATED to "Anim"
            ).forEach { (filter, label) ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text(label) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(stickers, key = { it.sticker.id }) { item ->
                Card(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clickable { onStickerTap(item) },
                    shape = RoundedCornerShape(StickerHubRadii.Tile),
                    colors = CardDefaults.cardColors(containerColor = StickerHubColors.SurfaceCard),
                    border = BorderStroke(1.dp, StickerHubColors.BorderHairline)
                ) {
                    Box(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
                        AsyncImage(
                            model = resolvePreviewFile(item),
                            contentDescription = item.sticker.displayName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        if (feedbackText != null) {
            Surface(
                color = if (showShareFallback) StickerHubColors.AccentSoft else StickerHubColors.SurfaceCard,
                shape = RoundedCornerShape(StickerHubRadii.Chip),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = feedbackText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (showShareFallback) StickerHubColors.TextPrimary else StickerHubColors.SemanticSuccess
                    )
                    if (showShareFallback) {
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onShareFallbackTap,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StickerHubColors.AccentPrimaryButton,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text("Share Sticker")
                        }
                    }
                }
            }
        }
    }
}
