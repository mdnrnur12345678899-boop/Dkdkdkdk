package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.io.FileOutputStream

data class CustomPpImageItem(
    val uriString: String,
    val displayName: String
)

data class CustomPpFolderSummary(
    val folderUri: String = "",
    val folderName: String = "",
    val isCustomMode: Boolean = false,
    val imageCount: Int = 0,
    val nextIndex: Int = 0,
    val nextPreviewUri: String = ""
)

data class CustomPpPickResult(
    val file: File,
    val displayName: String,
    val chosenIndex: Int,
    val chosenNumber: Int,
    val totalCount: Int,
    val nextIndex: Int,
    val nextPreviewUri: String
)

object CustomPpFolderManager {

    private const val PREF_CUSTOM_PP = "RcCustomPpFolderPrefs_v1"
    private const val KEY_FOLDER_URI = "custom_folder_tree_uri"
    private const val KEY_FOLDER_NAME = "custom_folder_display_name"
    private const val KEY_CUSTOM_MODE = "use_custom_pp_mode"
    private const val KEY_ROTATION_INDEX = "custom_pp_rotation_index"

    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")

    @Volatile
    private var cachedFolderUri: String = ""

    @Volatile
    private var cachedImages: List<CustomPpImageItem> = emptyList()

    fun isCustomModeEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREF_CUSTOM_PP, Context.MODE_PRIVATE)
            .getBoolean(KEY_CUSTOM_MODE, false)
    }

    fun setCustomModeEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_CUSTOM_PP, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CUSTOM_MODE, enabled)
            .commit()
    }

    fun saveSelectedFolder(context: Context, treeUri: Uri): String {
        val folderName = extractFolderDisplayName(context, treeUri)
        context.getSharedPreferences(PREF_CUSTOM_PP, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FOLDER_URI, treeUri.toString())
            .putString(KEY_FOLDER_NAME, folderName)
            .putInt(KEY_ROTATION_INDEX, 0)
            .putBoolean(KEY_CUSTOM_MODE, true)
            .commit()
        return folderName
    }

    fun extractFolderDisplayName(context: Context, treeUri: Uri): String {
        try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)?.trim()
                    if (!name.isNullOrEmpty()) return name
                }
            }
            val cleaned = docId.substringAfter(':').trimEnd('/').substringAfterLast('/')
            if (cleaned.isNotEmpty()) return cleaned
        } catch (_: Exception) {}
        return treeUri.lastPathSegment?.substringAfterLast('/')?.ifEmpty { "Selected Folder" }
            ?: "Selected Folder"
    }

    fun getFolderSummary(context: Context): CustomPpFolderSummary {
        val sp = context.getSharedPreferences(PREF_CUSTOM_PP, Context.MODE_PRIVATE)
        val uriStr = sp.getString(KEY_FOLDER_URI, "") ?: ""
        val name = sp.getString(KEY_FOLDER_NAME, "") ?: ""
        val isCustom = sp.getBoolean(KEY_CUSTOM_MODE, false)
        if (uriStr.isEmpty()) {
            return CustomPpFolderSummary(isCustomMode = isCustom)
        }
        val images = scanFolderImages(context, uriStr)
        val rawIdx = sp.getInt(KEY_ROTATION_INDEX, 0)
        val safeIdx = if (images.isNotEmpty()) rawIdx.mod(images.size) else 0
        val previewUri = images.getOrNull(safeIdx)?.uriString ?: ""
        return CustomPpFolderSummary(
            folderUri = uriStr,
            folderName = name.ifEmpty { "Custom Folder" },
            isCustomMode = isCustom,
            imageCount = images.size,
            nextIndex = safeIdx,
            nextPreviewUri = previewUri
        )
    }

    fun scanFolderImages(context: Context, treeUriString: String): List<CustomPpImageItem> {
        if (treeUriString.isBlank()) return emptyList()
        val treeUri = try {
            Uri.parse(treeUriString)
        } catch (_: Exception) {
            return emptyList()
        }
        val results = mutableListOf<CustomPpImageItem>()
        val queue = ArrayDeque<String>()
        try {
            queue.addLast(DocumentsContract.getTreeDocumentId(treeUri))
        } catch (_: Exception) {
            return emptyList()
        }

        val visitedDirs = HashSet<String>()
        val maxImages = 5000
        val maxDirs = 40

        while (queue.isNotEmpty() && results.size < maxImages && visitedDirs.size < maxDirs) {
            val parentDocId = queue.removeFirst()
            if (!visitedDirs.add(parentDocId)) continue

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            try {
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

                    while (cursor.moveToNext() && results.size < maxImages) {
                        val docId = if (idCol >= 0) cursor.getString(idCol) ?: continue else continue
                        val name = if (nameCol >= 0) cursor.getString(nameCol) ?: docId else docId
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            queue.addLast(docId)
                        } else if (isImageFile(name, mime)) {
                            val itemUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            results.add(CustomPpImageItem(uriString = itemUri.toString(), displayName = name))
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        val sorted = results.sortedBy { it.displayName.lowercase() }
        cachedFolderUri = treeUriString
        cachedImages = sorted
        return sorted
    }

    private fun isImageFile(displayName: String, mimeType: String): Boolean {
        if (mimeType.startsWith("image/", ignoreCase = true)) return true
        val ext = displayName.substringAfterLast('.', "").lowercase()
        return ext in imageExtensions
    }

    @Synchronized
    fun nextRotatedUploadFile(context: Context): CustomPpPickResult? {
        val sp = context.getSharedPreferences(PREF_CUSTOM_PP, Context.MODE_PRIVATE)
        val uriStr = sp.getString(KEY_FOLDER_URI, "") ?: ""
        if (uriStr.isEmpty()) return null

        val images = if (cachedFolderUri == uriStr && cachedImages.isNotEmpty()) {
            cachedImages
        } else {
            scanFolderImages(context, uriStr)
        }
        if (images.isEmpty()) return null

        val total = images.size
        val currentIdx = sp.getInt(KEY_ROTATION_INDEX, 0).mod(total)

        val outDir = File(context.cacheDir, "auto_pp_uploads").apply { mkdirs() }
        outDir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 600_000L) {
                try { old.delete() } catch (_: Exception) {}
            }
        }

        // Try current index and fall forward if any single file fails to decode
        for (offset in 0 until total) {
            val tryIdx = (currentIdx + offset) % total
            val item = images[tryIdx]
            val destFile = File(outDir, "custom_pp_${tryIdx + 1}_${System.currentTimeMillis()}.jpg")
            if (copyAndNormalizeImage(context, Uri.parse(item.uriString), destFile)) {
                val nextIdx = (tryIdx + 1) % total
                sp.edit().putInt(KEY_ROTATION_INDEX, nextIdx).commit()
                val nextPreview = images[nextIdx].uriString
                return CustomPpPickResult(
                    file = destFile,
                    displayName = item.displayName,
                    chosenIndex = tryIdx,
                    chosenNumber = tryIdx + 1,
                    totalCount = total,
                    nextIndex = nextIdx,
                    nextPreviewUri = nextPreview
                )
            }
        }
        return null
    }

    @Synchronized
    fun restoreRotationIndex(context: Context, index: Int) {
        if (index < 0) return
        context.getSharedPreferences(PREF_CUSTOM_PP, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ROTATION_INDEX, index)
            .commit()
    }

    private fun copyAndNormalizeImage(context: Context, srcUri: Uri, destFile: File): Boolean {
        return try {
            val bmp = decodeSampledBitmap(context, srcUri, 512)
            if (bmp != null) {
                FileOutputStream(destFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 80, fos)
                    fos.flush()
                }
                bmp.recycle()
                destFile.exists() && destFile.length() > 0L
            } else {
                context.contentResolver.openInputStream(srcUri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
                destFile.exists() && destFile.length() > 0L
            }
        } catch (_: Exception) {
            false
        }
    }

    fun loadPreviewBitmap(context: Context, uriString: String, maxSize: Int = 180): Bitmap? {
        if (uriString.isBlank()) return null
        return try {
            decodeSampledBitmap(context, Uri.parse(uriString), maxSize)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }
}
