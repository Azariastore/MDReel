package com.example.data.repository

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.example.data.model.LinkedFolder
import com.example.data.model.LocalVideoItem
import com.example.data.model.VideoMetadataDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val VIDEO_EXTENSIONS = setOf(
    "mp4", "mkv", "mov", "webm", "avi", "3gp", "m4v", "ts", "flv", "wmv"
)

class VideoFileRepository(private val context: Context) {

    fun requiredMediaPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun hasMediaReadPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            requiredMediaPermission()
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun buildAllFilesAccessIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    private fun resolveRealFilePath(video: LocalVideoItem): String? {
        runCatching {
            val proj = arrayOf(MediaStore.Video.Media.DATA)
            context.contentResolver.query(video.uri, proj, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        val path = cursor.getString(idx)
                        if (!path.isNullOrBlank()) return path
                    }
                }
            }
        }
        if (video.relativePath.isNotBlank()) {
            val root = Environment.getExternalStorageDirectory().absolutePath
            val candidate = "$root/${video.relativePath.trim('/')}/${video.fileName}"
            if (File(candidate).exists()) return candidate
        }
        return null
    }

    suspend fun scanMediaStoreVideos(): List<LocalVideoItem> = withContext(Dispatchers.IO) {
        if (!hasMediaReadPermission()) return@withContext emptyList()
        val results = mutableListOf<LocalVideoItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                add(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"

        runCatching {
            context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                } else -1
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else -1
                val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val mime = cursor.getString(mimeCol) ?: guessMimeType(name)
                    val size = if (cursor.isNull(sizeCol)) 0L else cursor.getLong(sizeCol)
                    val modSeconds = if (cursor.isNull(modCol)) 0L else cursor.getLong(modCol)
                    val duration = if (durCol >= 0 && !cursor.isNull(durCol)) cursor.getLong(durCol) else 0L
                    val width = if (widthCol >= 0 && !cursor.isNull(widthCol)) cursor.getInt(widthCol) else 0
                    val height = if (heightCol >= 0 && !cursor.isNull(heightCol)) cursor.getInt(heightCol) else 0

                    val relPath = when {
                        relPathCol >= 0 && !cursor.isNull(relPathCol) -> cursor.getString(relPathCol).orEmpty()
                        dataCol >= 0 && !cursor.isNull(dataCol) -> {
                            cursor.getString(dataCol)?.let { File(it).parent.orEmpty() }.orEmpty()
                        }
                        else -> ""
                    }

                    val bucketName = when {
                        bucketCol >= 0 && !cursor.isNull(bucketCol) -> cursor.getString(bucketCol).orEmpty()
                        relPath.isNotBlank() -> relPath.trimEnd('/').substringAfterLast('/')
                        else -> "Video"
                    }.ifBlank { "Video" }

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    results.add(
                        LocalVideoItem(
                            uriString = contentUri.toString(),
                            documentId = id.toString(),
                            folderTreeUri = "",
                            folderName = bucketName,
                            fileName = name,
                            mimeType = mime.ifBlank { guessMimeType(name) },
                            sizeBytes = size,
                            lastModified = modSeconds * 1000L,
                            durationMs = duration,
                            width = width,
                            height = height,
                            isFromMediaStore = true,
                            relativePath = relPath
                        )
                    )
                }
            }
        }
        results
    }

    fun persistFolderPermission(treeUri: Uri): Boolean {
        return runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
            true
        }.getOrElse {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                true
            }.getOrDefault(false)
        }
    }

    fun releaseFolderPermission(treeUri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.releasePersistableUriPermission(treeUri, flags)
        }
    }

    fun resolveFolderDisplayName(treeUri: Uri): String {
        val docFile = DocumentFile.fromTreeUri(context, treeUri)
        val raw = docFile?.name?.takeIf { it.isNotBlank() }
        if (raw != null) return raw
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        return docId
            ?.substringAfter(':', docId)
            ?.substringAfterLast('/')
            ?.ifBlank { "Folder" }
            ?: "Folder"
    }

    suspend fun scanFolder(folder: LinkedFolder): List<LocalVideoItem> = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(folder.treeUri)
        val results = mutableListOf<LocalVideoItem>()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext emptyList()

        // Walk up to depth 2 to discover videos in direct subfolders cleanly without freezing
        scanDirectoryRecursive(
            treeUri = treeUri,
            parentDocId = rootDocId,
            rootFolderUri = folder.treeUri,
            folderDisplayName = folder.displayName,
            depth = 0,
            maxDepth = 2,
            out = results
        )
        results
    }

    private fun scanDirectoryRecursive(
        treeUri: Uri,
        parentDocId: String,
        rootFolderUri: String,
        folderDisplayName: String,
        depth: Int,
        maxDepth: Int,
        out: MutableList<LocalVideoItem>
    ) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        val subfolders = mutableListOf<Pair<String, String>>()

        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idCol) ?: continue
                    val name = cursor.getString(nameCol) ?: continue
                    val mime = cursor.getString(mimeCol) ?: ""
                    val size = if (cursor.isNull(sizeCol)) 0L else cursor.getLong(sizeCol)
                    val modified = if (cursor.isNull(modCol)) 0L else cursor.getLong(modCol)

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth < maxDepth && !name.startsWith(".")) {
                            subfolders.add(docId to name)
                        }
                    } else if (isVideoFile(name, mime)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        out.add(
                            LocalVideoItem(
                                uriString = docUri.toString(),
                                documentId = docId,
                                folderTreeUri = rootFolderUri,
                                folderName = folderDisplayName,
                                fileName = name,
                                mimeType = mime.ifBlank { guessMimeType(name) },
                                sizeBytes = size,
                                lastModified = modified
                            )
                        )
                    }
                }
            }
        }

        subfolders.forEach { (subDocId, subName) ->
            val display = if (depth == 0) subName else folderDisplayName
            scanDirectoryRecursive(
                treeUri = treeUri,
                parentDocId = subDocId,
                rootFolderUri = rootFolderUri,
                folderDisplayName = display,
                depth = depth + 1,
                maxDepth = maxDepth,
                out = out
            )
        }
    }

    suspend fun loadQuickDurationAndSize(videoUri: Uri): Triple<Long, Int, Int> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) Triple(duration, h, w) else Triple(duration, w, h)
        } catch (_: Exception) {
            Triple(0L, 0, 0)
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun loadMetadataDetail(video: LocalVideoItem): VideoMetadataDetail = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var duration = video.durationMs
        var width = video.width
        var height = video.height
        var rotation = 0
        var bitrate = 0L
        var frameRate: Float? = null
        var mime = video.mimeType

        try {
            retriever.setDataSource(context, video.uri)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: duration
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: width
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: height
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull() ?: 0L
            val detectedMime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            if (!detectedMime.isNullOrBlank()) mime = detectedMime

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val frameCount = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                    ?.toFloatOrNull()
                if (frameCount != null && duration > 0L) {
                    val fps = frameCount / (duration / 1000f)
                    if (fps in 1f..240f) frameRate = fps
                }
            }
        } catch (_: Exception) {
            // Keep basic DocumentFile metadata if MediaMetadataRetriever fails on uncommon codec
        } finally {
            runCatching { retriever.release() }
        }

        val readableLocation = if (video.isFromMediaStore) {
            val base = video.relativePath.trimEnd('/').ifBlank { video.folderName }
            "Penyimpanan/$base/${video.fileName}"
        } else {
            runCatching {
                val docId = DocumentsContract.getDocumentId(video.uri)
                val cleaned = docId.substringAfter(':', docId)
                "Penyimpanan/$cleaned"
            }.getOrDefault("${video.folderName}/${video.fileName}")
        }

        VideoMetadataDetail(
            fileName = video.fileName,
            folderName = video.folderName,
            mimeType = mime,
            sizeBytes = video.sizeBytes,
            durationMs = duration,
            width = width,
            height = height,
            rotationDegrees = rotation,
            bitrateBps = bitrate,
            frameRate = frameRate,
            lastModified = video.lastModified,
            readableLocation = readableLocation
        )
    }

    suspend fun copyVideoToFolder(
        video: LocalVideoItem,
        targetFolderTreeUri: Uri
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val targetDir = DocumentFile.fromTreeUri(context, targetFolderTreeUri)
                ?: error("Folder tujuan tidak dapat diakses")
            if (!targetDir.canWrite()) {
                error("Izin tulis ke folder tujuan belum tersedia")
            }
            val uniqueName = buildUniqueFileName(targetDir, video.fileName)
            val newDoc = targetDir.createFile(video.mimeType, uniqueName)
                ?: error("Gagal membuat file di folder tujuan")

            val input = context.contentResolver.openInputStream(video.uri)
                ?: error("Tidak dapat membaca file sumber")
            val output = context.contentResolver.openOutputStream(newDoc.uri)
                ?: error("Tidak dapat menulis ke file tujuan")

            input.use { inStream ->
                output.use { outStream ->
                    inStream.copyTo(outStream, bufferSize = 64 * 1024)
                    outStream.flush()
                }
            }
            newDoc.uri
        }
    }

    suspend fun moveVideoToFolder(
        video: LocalVideoItem,
        targetFolderTreeUri: Uri
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val copied = copyVideoToFolder(video, targetFolderTreeUri)
        copied.fold(
            onSuccess = { newUri ->
                val deleted = deleteVideo(video)
                if (deleted.isSuccess) {
                    Result.success(newUri)
                } else {
                    Result.failure(IllegalStateException("Video tersalin, namun file sumber tidak dapat dihapus"))
                }
            },
            onFailure = { Result.failure(it) }
        )
    }

    sealed class DeleteOutcome {
        data object Deleted : DeleteOutcome()
        data class RequiresSystemConfirmation(val intentSender: IntentSender) : DeleteOutcome()
        data class Failed(val message: String) : DeleteOutcome()
    }

    suspend fun deleteVideoWithConfirmation(video: LocalVideoItem): DeleteOutcome = withContext(Dispatchers.IO) {
        if (video.isFromMediaStore) {
            // Instant direct delete when All Files Access is granted (zero per-file system popup)
            if (hasAllFilesAccess()) {
                val realPath = resolveRealFilePath(video)
                if (realPath != null) {
                    val file = File(realPath)
                    if (!file.exists() || file.delete()) {
                        runCatching { context.contentResolver.delete(video.uri, null, null) }
                        runCatching { MediaScannerConnection.scanFile(context, arrayOf(realPath), null, null) }
                        return@withContext DeleteOutcome.Deleted
                    }
                }
            }

            try {
                val rows = context.contentResolver.delete(video.uri, null, null)
                if (rows > 0) return@withContext DeleteOutcome.Deleted
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(video.uri))
                    return@withContext DeleteOutcome.RequiresSystemConfirmation(pi.intentSender)
                }
                return@withContext DeleteOutcome.Failed("Video tidak dapat dihapus dari perangkat")
            } catch (sec: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(video.uri))
                    return@withContext DeleteOutcome.RequiresSystemConfirmation(pi.intentSender)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                    return@withContext DeleteOutcome.RequiresSystemConfirmation(
                        sec.userAction.actionIntent.intentSender
                    )
                }
                return@withContext DeleteOutcome.Failed("Izin hapus ditolak oleh sistem")
            } catch (e: Exception) {
                return@withContext DeleteOutcome.Failed(e.message ?: "Gagal menghapus video")
            }
        } else {
            val result = deleteVideo(video)
            result.fold(
                onSuccess = { DeleteOutcome.Deleted },
                onFailure = { DeleteOutcome.Failed(it.message ?: "Gagal menghapus video") }
            )
        }
    }

    suspend fun deleteVideo(video: LocalVideoItem): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (video.isFromMediaStore) {
                val rows = context.contentResolver.delete(video.uri, null, null)
                if (rows > 0) return@runCatching
                error("Memerlukan konfirmasi sistem untuk menghapus file media")
            }
            val deletedViaContract = runCatching {
                DocumentsContract.deleteDocument(context.contentResolver, video.uri)
            }.getOrDefault(false)
            if (deletedViaContract) return@runCatching

            val doc = DocumentFile.fromSingleUri(context, video.uri)
            if (doc != null && doc.delete()) return@runCatching

            error("Gagal menghapus file. Pastikan folder memiliki izin tulis.")
        }
    }

    suspend fun captureFrameToGallery(
        video: LocalVideoItem,
        positionMs: Long
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            val bitmap: Bitmap = try {
                retriever.setDataSource(context, video.uri)
                val timeUs = (positionMs.coerceAtLeast(0L)) * 1000L
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(timeUs)
                    ?: error("Tidak dapat mengambil frame dari video ini")
            } finally {
                runCatching { retriever.release() }
            }

            val baseName = video.displayTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36)
            val fileName = "MonoReel_${baseName}_${System.currentTimeMillis()}.jpg"

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/MonoReel"
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val imageUri = context.contentResolver.insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        values
                    ) ?: error("Gagal menyimpan gambar ke Galeri")

                    context.contentResolver.openOutputStream(imageUri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    } ?: error("Tidak dapat menulis gambar frame")

                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    context.contentResolver.update(imageUri, values, null, null)
                    "Pictures/MonoReel/$fileName"
                } else {
                    val dir = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                        "MonoReel"
                    ).apply { mkdirs() }
                    val outFile = File(dir, fileName)
                    FileOutputStream(outFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    }
                    outFile.absolutePath
                }
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    fun shareVideo(video: LocalVideoItem, targetPackage: String? = null): Boolean {
        return runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = video.mimeType.ifBlank { "video/*" }
                putExtra(Intent.EXTRA_STREAM, video.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (!targetPackage.isNullOrBlank()) {
                    setPackage(targetPackage)
                }
            }
            val finalIntent = if (!targetPackage.isNullOrBlank()) {
                sendIntent
            } else {
                Intent.createChooser(sendIntent, "Bagikan video")
            }
            finalIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(finalIntent)
            true
        }.getOrDefault(false)
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun buildUniqueFileName(targetDir: DocumentFile, originalName: String): String {
        if (targetDir.findFile(originalName) == null) return originalName
        val base = originalName.substringBeforeLast('.')
        val ext = originalName.substringAfterLast('.', "")
        val suffix = if (ext.isNotEmpty()) ".$ext" else ""
        var index = 1
        while (index < 1000) {
            val candidate = "${base}_($index)$suffix"
            if (targetDir.findFile(candidate) == null) return candidate
            index++
        }
        return "${base}_${System.currentTimeMillis()}$suffix"
    }

    private fun isVideoFile(name: String, mimeType: String): Boolean {
        if (mimeType.startsWith("video/", ignoreCase = true)) return true
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in VIDEO_EXTENSIONS
    }

    private fun guessMimeType(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "3gp" -> "video/3gpp"
            else -> "video/*"
        }
    }
}
