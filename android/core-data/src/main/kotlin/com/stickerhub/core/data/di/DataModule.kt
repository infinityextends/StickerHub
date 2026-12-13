package com.stickerhub.core.data.di

import android.content.Context
import com.stickerhub.core.data.db.StickerHubDatabase
import com.stickerhub.core.data.repository.ImportRepositoryImpl
import com.stickerhub.core.data.repository.StickerRepositoryImpl
import com.stickerhub.core.data.repository.StorageCleanupRepositoryImpl
import com.stickerhub.core.data.storage.FileStore
import com.stickerhub.core.domain.repository.ImportRepository
import com.stickerhub.core.domain.repository.StickerRepository
import com.stickerhub.core.domain.repository.StorageCleanupRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindsModule {
    @Binds
    abstract fun bindStickerRepository(impl: StickerRepositoryImpl): StickerRepository

    @Binds
    abstract fun bindImportRepository(impl: ImportRepositoryImpl): ImportRepository

    @Binds
    abstract fun bindStorageCleanupRepository(impl: StorageCleanupRepositoryImpl): StorageCleanupRepository
}

@Module
@InstallIn(SingletonComponent::class)
object DataProvidesModule {
    @Provides
    @Singleton
    fun provideFileStore(@ApplicationContext context: Context): FileStore {
        val root = File(context.filesDir, "stickerhub")
        return FileStore(root).apply { ensureLayout() }
    }

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        fileStore: FileStore
    ): StickerHubDatabase = StickerHubDatabase.create(context, fileStore)
}
