package com.example.data.repository

import com.example.data.local.LinkedFolderDao
import com.example.data.local.LinkedFolderEntity
import com.example.data.local.VideoInteractionDao
import com.example.data.local.VideoInteractionEntity
import com.example.data.model.LinkedFolder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class VideoLibraryRepository(
    private val folderDao: LinkedFolderDao,
    private val interactionDao: VideoInteractionDao
) {
    val linkedFoldersFlow: Flow<List<LinkedFolder>> = folderDao.observeAll().map { entities ->
        entities.map {
            LinkedFolder(
                treeUri = it.treeUri,
                displayName = it.displayName,
                addedAt = it.addedAt,
                lastVideoCount = it.lastVideoCount
            )
        }
    }

    val interactionsFlow: Flow<Map<String, VideoInteractionEntity>> =
        interactionDao.observeAll().map { list -> list.associateBy { it.videoUri } }

    suspend fun getFoldersOnce(): List<LinkedFolder> = folderDao.getAllOnce().map {
        LinkedFolder(
            treeUri = it.treeUri,
            displayName = it.displayName,
            addedAt = it.addedAt,
            lastVideoCount = it.lastVideoCount
        )
    }

    suspend fun saveFolder(treeUri: String, displayName: String) {
        folderDao.upsert(
            LinkedFolderEntity(
                treeUri = treeUri,
                displayName = displayName,
                addedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateFolderVideoCount(treeUri: String, count: Int) {
        folderDao.updateVideoCount(treeUri, count)
    }

    suspend fun removeFolder(treeUri: String) {
        folderDao.deleteByUri(treeUri)
    }

    suspend fun setLiked(videoUri: String, liked: Boolean) {
        val existing = interactionDao.getByUri(videoUri)
        interactionDao.upsert(
            (existing ?: VideoInteractionEntity(videoUri = videoUri)).copy(
                isLiked = liked,
                likedAt = if (liked) System.currentTimeMillis() else 0L
            )
        )
    }

    suspend fun setFavorite(videoUri: String, favorite: Boolean, collectionName: String? = null) {
        val existing = interactionDao.getByUri(videoUri)
        interactionDao.upsert(
            (existing ?: VideoInteractionEntity(videoUri = videoUri)).copy(
                isFavorite = favorite,
                collectionName = collectionName ?: existing?.collectionName ?: "Favorit"
            )
        )
    }

    suspend fun markPlayed(videoUri: String) {
        val existing = interactionDao.getByUri(videoUri)
        interactionDao.upsert(
            (existing ?: VideoInteractionEntity(videoUri = videoUri)).copy(
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeInteraction(videoUri: String) {
        interactionDao.deleteByUri(videoUri)
    }

    suspend fun clearAllInteractions() {
        interactionDao.clearAll()
    }
}
