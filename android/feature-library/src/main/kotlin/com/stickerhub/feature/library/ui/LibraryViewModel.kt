package com.stickerhub.feature.library.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.stickerhub.core.data.storage.FileStore
import com.stickerhub.core.domain.model.Collection
import com.stickerhub.core.domain.model.ImportJob
import com.stickerhub.core.domain.model.ImportJobItem
import com.stickerhub.core.domain.model.LibraryFilter
import com.stickerhub.core.domain.model.StickerPack
import com.stickerhub.core.domain.model.StickerWithAsset
import com.stickerhub.core.domain.repository.ImportRepository
import com.stickerhub.core.domain.repository.StickerRepository
import com.stickerhub.core.importer.ImportPipeline
import com.stickerhub.core.importer.ImportWorker
import com.stickerhub.core.importer.StagedImportInput
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class LibraryUiState(
    val query: String = "",
    val filter: LibraryFilter = LibraryFilter.ALL,
    val stickers: List<StickerWithAsset> = emptyList(),
    val recents: List<StickerWithAsset> = emptyList(),
    val packs: List<StickerPack> = emptyList(),
    val collections: List<Collection> = emptyList(),
    val selectedCollection: Collection? = null,
    val selectedCollectionStickers: List<StickerWithAsset> = emptyList(),
    val activeJob: ImportJob? = null,
    val activeJobItems: List<ImportJobItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val stickerRepository: StickerRepository,
    private val importRepository: ImportRepository,
    private val importPipeline: ImportPipeline,
    private val fileStore: FileStore
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(LibraryFilter.ALL)
    private val selectedCollectionFlow = MutableStateFlow<Collection?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val selectedCollectionStickersFlow = selectedCollectionFlow.flatMapLatest { col ->
        if (col == null) kotlinx.coroutines.flow.flowOf(emptyList())
        else stickerRepository.observeCollectionStickers(col.id)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val stickersFlow = combine(filterFlow, queryFlow) { filter, query ->
        filter to query
    }.flatMapLatest { (filter, query) ->
        stickerRepository.observeLibrary(filter, query)
    }

    private val activeJobFlow = importRepository.observeRecentJobs()
        .flatMapLatest { jobs ->
            val latest = jobs.firstOrNull()
            if (latest == null) kotlinx.coroutines.flow.flowOf(null) else importRepository.observeJob(latest.id)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeJobItemsFlow = importRepository.observeRecentJobs()
        .flatMapLatest { jobs ->
            val latest = jobs.firstOrNull()
            if (latest == null) kotlinx.coroutines.flow.flowOf(emptyList()) else importRepository.observeJobItems(latest.id)
        }

    val uiState: StateFlow<LibraryUiState> = combine(
        queryFlow,
        filterFlow,
        stickersFlow,
        stickerRepository.observeRecents(12),
        stickerRepository.observePacks(),
        stickerRepository.observeCollections(),
        selectedCollectionFlow,
        selectedCollectionStickersFlow,
        activeJobFlow,
        activeJobItemsFlow,
        errorFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LibraryUiState(
            query = values[0] as String,
            filter = values[1] as LibraryFilter,
            stickers = values[2] as List<StickerWithAsset>,
            recents = values[3] as List<StickerWithAsset>,
            packs = values[4] as List<StickerPack>,
            collections = values[5] as List<Collection>,
            selectedCollection = values[6] as Collection?,
            selectedCollectionStickers = values[7] as List<StickerWithAsset>,
            activeJob = values[8] as ImportJob?,
            activeJobItems = values[9] as List<ImportJobItem>,
            isLoading = false,
            errorMessage = values[10] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState(isLoading = true))

    fun onQueryChange(newQuery: String) {
        queryFlow.value = newQuery
    }

    fun onFilterChange(filter: LibraryFilter) {
        filterFlow.value = filter
    }

    fun toggleFavourite(stickerId: String) {
        viewModelScope.launch {
            stickerRepository.toggleFavourite(stickerId)
        }
    }

    fun softDeleteSticker(stickerId: String) {
        viewModelScope.launch {
            stickerRepository.softDeleteSticker(stickerId)
        }
    }

    fun addTag(stickerId: String, tag: String) {
        viewModelScope.launch {
            stickerRepository.addTag(stickerId, tag)
        }
    }

    fun createCollection(name: String, description: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            stickerRepository.createCollection(name, description)
        }
    }

    fun selectCollection(collection: Collection?) {
        selectedCollectionFlow.value = collection
    }

    suspend fun getCollectionIdsForSticker(stickerId: String): Set<String> =
        stickerRepository.getCollectionIdsForSticker(stickerId).toSet()

    fun addStickerToCollection(collectionId: String, stickerId: String) {
        viewModelScope.launch {
            stickerRepository.addStickerToCollection(collectionId, stickerId)
        }
    }

    fun removeStickerFromCollection(collectionId: String, stickerId: String) {
        viewModelScope.launch {
            stickerRepository.removeStickerFromCollection(collectionId, stickerId)
        }
    }

    fun createCollectionAndAddSticker(name: String, stickerId: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val col = stickerRepository.createCollection(name, null)
            stickerRepository.addStickerToCollection(col.id, stickerId)
        }
    }

    fun importCreatedSticker(renderedPng: File, displayName: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                importPipeline.runImportJob(
                    sourceType = "studio",
                    packName = "Created Stickers",
                    inputs = listOf(
                        StagedImportInput("$displayName.png") { renderedPng.inputStream() }
                    )
                )
            } finally {
                renderedPng.delete()
            }
        }
    }

    fun enqueueImport(uris: List<Uri>, sourceType: String, packName: String) {
        if (uris.isEmpty()) return
        val request = ImportWorker.buildRequest(uris, sourceType, packName)
        WorkManager.getInstance(context).enqueue(request)
    }

    fun enqueueFolderImport(treeUri: Uri, sourceType: String, packName: String, onlyToday: Boolean = false) {
        val request = ImportWorker.buildTreeRequest(treeUri, sourceType, packName, onlyToday)
        WorkManager.getInstance(context).enqueue(request)
    }

    fun resolveOriginalFile(item: StickerWithAsset): File =
        fileStore.originalFile(item.asset.internalPath)

    fun resolveDisplayImageFile(item: StickerWithAsset): File {
        item.thumbnailPath?.let { rel ->
            val f = fileStore.thumbnailFile(rel)
            if (f.exists()) return f
        }
        return fileStore.originalFile(item.asset.internalPath)
    }

    fun dismissError() {
        errorFlow.value = null
    }
}
