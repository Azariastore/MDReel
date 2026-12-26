package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "linked_folders")
data class LinkedFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val addedAt: Long = System.currentTimeMillis(),
    val lastVideoCount: Int = 0
)

@Entity(tableName = "video_interactions")
data class VideoInteractionEntity(
    @PrimaryKey val videoUri: String,
    val isLiked: Boolean = false,
    val isFavorite: Boolean = false,
    val collectionName: String = "Favorit",
    val likedAt: Long = 0L,
    val lastPlayedAt: Long = 0L
)

@Dao
interface LinkedFolderDao {
    @Query("SELECT * FROM linked_folders ORDER BY displayName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<LinkedFolderEntity>>

    @Query("SELECT * FROM linked_folders ORDER BY displayName COLLATE NOCASE ASC")
    suspend fun getAllOnce(): List<LinkedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: LinkedFolderEntity)

    @Query("UPDATE linked_folders SET lastVideoCount = :count WHERE treeUri = :treeUri")
    suspend fun updateVideoCount(treeUri: String, count: Int)

    @Query("DELETE FROM linked_folders WHERE treeUri = :treeUri")
    suspend fun deleteByUri(treeUri: String)
}

@Dao
interface VideoInteractionDao {
    @Query("SELECT * FROM video_interactions")
    fun observeAll(): Flow<List<VideoInteractionEntity>>

    @Query("SELECT * FROM video_interactions WHERE videoUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): VideoInteractionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(interaction: VideoInteractionEntity)

    @Query("DELETE FROM video_interactions WHERE videoUri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("DELETE FROM video_interactions")
    suspend fun clearAll()
}

@Database(
    entities = [LinkedFolderEntity::class, VideoInteractionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun linkedFolderDao(): LinkedFolderDao
    abstract fun videoInteractionDao(): VideoInteractionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "monoreel.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
