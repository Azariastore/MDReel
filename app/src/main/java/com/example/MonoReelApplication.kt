package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.GitHubUpdateRepository
import com.example.data.repository.VideoFileRepository
import com.example.data.repository.VideoLibraryRepository

class AppContainer(application: Application) {
    private val database = AppDatabase.getInstance(application)
    val fileRepository = VideoFileRepository(application)
    val libraryRepository = VideoLibraryRepository(
        folderDao = database.linkedFolderDao(),
        interactionDao = database.videoInteractionDao()
    )
    val preferencesRepository = PreferencesRepository(application)
    val updateRepository = GitHubUpdateRepository(application)
}

class MonoReelApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_video_thumbs"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
