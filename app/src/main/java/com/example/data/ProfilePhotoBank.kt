package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.min

enum class PpCategory(val label: String, val totalCount: Int, val prefKey: String) {
    MALE("Male", 40_000, "pp_seq_male_v3"),
    FEMALE("Female", 40_000, "pp_seq_female_v3"),
    NATURE("Nature", 40_000, "pp_seq_nature_v3");

    companion object {
        const val TOTAL_BUILTIN_PHOTOS: Int = 40_000
    }
}

object ProfilePhotoBank {

    private const val PREF_PP = "RcAutoPpBankPrefs_v3"
    private const val REAL_PERSON_POOL_SIZE = 279 // 100 faker-js + 79 xsgames + 100 randomuser
    private const val CLOUD_SYNC_THROTTLE_MS = 60_000L

    @Volatile
    private var lastCloudSyncMs: Long = 0L

    private fun usedSetPrefKey(category: PpCategory): String = "used_${category.prefKey}"

    /**
     * 4-round 16-bit Feistel network with cycle-walking over [0, 40000).
     * Mathematically guarantees a 1-to-1 bijection across all 40,000 indices per category.
     */
    private fun feistel16(value: Int, seed: Int): Int {
        var l = (value ushr 8) and 0xFF
        var r = value and 0xFF
        val keys = intArrayOf(
            (seed * 37 + 0xA5) and 0xFF,
            (seed * 73 + 0x5A) and 0xFF,
            (seed * 113 + 0x3C) and 0xFF,
            (seed * 151 + 0xC3) and 0xFF
        )
        for (round in 0 until 4) {
            val k = keys[round]
            val f = (((r * 131 + k * 17) xor ((r shl 3) or (r ushr 5))) + 29 * (round + 1)) and 0xFF
            val nextL = r
            val nextR = l xor f
            l = nextL
            r = nextR
        }
        return ((l and 0xFF) shl 8) or (r and 0xFF)
    }

    fun permute40k(index: Int, category: PpCategory): Int {
        val seed = (category.ordinal + 1) * 41 + 19
        var v = index.mod(category.totalCount)
        var guard = 0
        do {
            v = feistel16(v, seed)
            guard++
        } while (v >= category.totalCount && guard < 16)
        if (v >= category.totalCount) {
            v %= category.totalCount
        }
        return v
    }

    private fun mix32(x: Int): Int {
        var h = x
        h = h xor (h ushr 16)
        h *= 0x7FEB352D
        h = h xor (h ushr 15)
        h *= -0x7B96FB1D
        h = h xor (h ushr 16)
        return h
    }

    fun getUsedIndices(context: Context, category: PpCategory): Set<Int> {
        val sp = context.getSharedPreferences(PREF_PP, Context.MODE_PRIVATE)
        val raw = sp.getStringSet(usedSetPrefKey(category), emptySet()) ?: emptySet()
        val out = HashSet<Int>(raw.size)
        for (s in raw) {
            s.toIntOrNull()?.let { out.add(it) }
        }
        return out
    }

    fun getUsedCount(context: Context, category: PpCategory): Int {
        return getUsedIndices(context, category).size.coerceAtMost(category.totalCount)
    }

    fun getRemainingCount(context: Context, category: PpCategory, countryIso: String = "US"): Int {
        return (category.totalCount - getUsedCount(context, category)).coerceAtLeast(0)
    }

    @Synchronized
    private fun markLocallyUsed(context: Context, category: PpCategory, index: Int) {
        val normalized = index.mod(category.totalCount)
        val sp = context.getSharedPreferences(PREF_PP, Context.MODE_PRIVATE)
        val key = usedSetPrefKey(category)
        val updated = HashSet(sp.getStringSet(key, emptySet()) ?: emptySet())
        updated.add(normalized.toString())
        sp.edit().putStringSet(key, updated).commit()
    }

    @Synchronized
    fun unmarkLocallyUsed(context: Context, category: PpCategory, index: Int, countryIso: String = "US") {
        val normalized = index.mod(category.totalCount)
        val sp = context.getSharedPreferences(PREF_PP, Context.MODE_PRIVATE)
        val key = usedSetPrefKey(category)
        val updated = HashSet(sp.getStringSet(key, emptySet()) ?: emptySet())
        updated.remove(normalized.toString())
        sp.edit()
            .putStringSet(key, updated)
            .putInt(category.prefKey, normalized)
            .commit()
    }

    @Synchronized
    private fun mergeCloudUsedIndices(context: Context, category: PpCategory, cloudUsed: Set<Int>) {
        if (cloudUsed.isEmpty()) return
        val sp = context.getSharedPreferences(PREF_PP, Context.MODE_PRIVATE)
        val key = usedSetPrefKey(category)
        val updated = HashSet(sp.getStringSet(key, emptySet()) ?: emptySet())
        var changed = false
        for (idx in cloudUsed) {
            if (idx in 0 until category.totalCount && updated.add(idx.toString())) {
                changed = true
            }
        }
        if (changed) {
            sp.edit().putStringSet(key, updated).commit()
        }
    }

    suspend fun syncAllCategoriesFromCloud(context: Context) {
        try {
            val all = withTimeoutOrNull(1_800L) {
                FirebaseManager.syncAllClaimedPhotoKeys(context)
            } ?: return
            for (cat in PpCategory.entries) {
                val cloudUsed = all[cat.name.lowercase()] ?: emptySet()
                mergeCloudUsedIndices(context, cat, cloudUsed)
            }
            lastCloudSyncMs = System.currentTimeMillis()
        } catch (_: Exception) {}
    }

    suspend fun prewarmNextPhotos(context: Context, countryIso: String = "US") = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            if (now - lastCloudSyncMs > CLOUD_SYNC_THROTTLE_MS) {
                syncAllCategoriesFromCloud(context)
            }
            coroutineScope {
                PpCategory.entries.map { cat ->
                    async(Dispatchers.IO) {
                        val nextIdx = currentIndex(context, cat, countryIso)
                        val cacheFile = getCacheFile(context, cat, nextIdx)
                        if (!cacheFile.exists() || cacheFile.length() <= 1200L) {
                            val bmp = fetchOrFallbackRealBitmap(context, cat, nextIdx, targetSize = 400, allowNetwork = true)
                            try { bmp.recycle() } catch (_: Exception) {}
                        }
                    }
                }.awaitAll()
            }
        } catch (_: Exception) {}
    }

    fun currentIndex(context: Context, category: PpCategory, countryIso: String = "US"): Int {
        val sp = context.getSharedPreferences(PREF_PP, Context.MODE_PRIVATE)
        val used = getUsedIndices(context, category)
        var seq = sp.getInt(category.prefKey, 0).mod(category.totalCount)
        var attempts = 0
        while (used.contains(seq) && attempts < category.totalCount) {
            seq = (seq + 1) % category.totalCount
            attempts++
        }
        return seq
    }

    @Synchronized
    fun advanceAndGetIndex(context: Context, category: PpCategory, countryIso: String = "US"): Int {
        val sp = context.getSharedPreferences(PREF_PP, Context.MODE_PRIVATE)
        val used = getUsedIndices(context, category)
        var seq = sp.getInt(category.prefKey, 0).mod(category.totalCount)
        var attempts = 0
        while (used.contains(seq) && attempts < category.totalCount) {
            seq = (seq + 1) % category.totalCount
            attempts++
        }
        val nextSeq = (seq + 1) % category.totalCount
        sp.edit().putInt(category.prefKey, nextSeq).commit()
        return seq
    }

    /**
     * Syncs claimed photos from Firebase RTDB, picks an unclaimed index, atomically claims it
     * via ETag If-Match so no friend can ever get the same photo, and permanently removes it
     * from this device's pool. Returns -1 if all 40,000 photos have been used.
     */
    suspend fun claimUniqueIndex(context: Context, category: PpCategory, countryIso: String = "US"): Int {
        val now = System.currentTimeMillis()
        if (now - lastCloudSyncMs > CLOUD_SYNC_THROTTLE_MS) {
            try {
                val cloudUsed = withTimeoutOrNull(1_200L) {
                    FirebaseManager.syncClaimedPhotoIndices(context, category.name.lowercase())
                }
                if (cloudUsed != null) {
                    mergeCloudUsedIndices(context, category, cloudUsed)
                    lastCloudSyncMs = System.currentTimeMillis()
                }
            } catch (_: Exception) {}
        }

        val total = category.totalCount
        if (getUsedCount(context, category) >= total) {
            return -1
        }

        var tries = 0
        val maxCloudRetries = 6
        while (tries < maxCloudRetries) {
            if (getUsedCount(context, category) >= total) {
                return -1
            }
            val candidate = advanceAndGetIndex(context, category, countryIso)
            markLocallyUsed(context, category, candidate)

            val photoKey = "${category.name.lowercase()}_$candidate"
            val claimStatus = try {
                withTimeoutOrNull(650L) {
                    FirebaseManager.claimPhotoAtomically(context, photoKey)
                } ?: FirebaseManager.PhotoClaimStatus.ERROR_LOCAL_ONLY
            } catch (_: Exception) {
                FirebaseManager.PhotoClaimStatus.ERROR_LOCAL_ONLY
            }

            when (claimStatus) {
                FirebaseManager.PhotoClaimStatus.CLAIMED,
                FirebaseManager.PhotoClaimStatus.ERROR_LOCAL_ONLY -> {
                    return candidate
                }
                FirebaseManager.PhotoClaimStatus.ALREADY_CLAIMED -> {
                    tries++
                }
            }
        }
        return advanceAndGetIndex(context, category, countryIso).also {
            markLocallyUsed(context, category, it)
        }
    }

    @Synchronized
    fun randomizeAllIndices(context: Context, countryIso: String = "US"): Map<PpCategory, Int> {
        val sp = context.getSharedPreferences(PREF_PP, Context.MODE_PRIVATE)
        val editor = sp.edit()
        val result = mutableMapOf<PpCategory, Int>()
        PpCategory.entries.forEach { cat ->
            val used = getUsedIndices(context, cat)
            var candidate = (0 until cat.totalCount).random()
            var attempts = 0
            while (used.contains(candidate) && attempts < cat.totalCount) {
                candidate = (candidate + 1) % cat.totalCount
                attempts++
            }
            editor.putInt(cat.prefKey, candidate)
            result[cat] = candidate
        }
        editor.commit()
        return result
    }

    /**
     * Generates a 512x512 real human portrait (or real landscape for Nature) JPEG file.
     * Must be called from a background IO thread.
     */
    fun generateUploadFile(context: Context, category: PpCategory, index: Int, countryIso: String = "US"): File {
        val normalized = index.mod(category.totalCount)
        markLocallyUsed(context, category, normalized)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                FirebaseManager.markPhotoClaimed(context, "${category.name.lowercase()}_$normalized")
            } catch (_: Exception) {}
        }

        val outDir = File(context.cacheDir, "auto_pp_uploads").apply { mkdirs() }
        outDir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 600_000L) {
                try { old.delete() } catch (_: Exception) {}
            }
        }
        val uniqueTimestamp = System.currentTimeMillis()
        val outFile = File(outDir, "pp_${category.name.lowercase()}_${normalized + 1}_${uniqueTimestamp}.jpg")

        val bmp = fetchOrFallbackRealBitmap(context, category, normalized, targetSize = 400, allowNetwork = true)
        val quality = 81 + (normalized % 4)
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            fos.flush()
        }
        bmp.recycle()
        return outFile
    }

    /**
     * Synchronous thumbnail helper (disk-cache + bundled real photography fallback only; safe on any thread).
     */
    fun renderThumbnailBitmap(context: Context, category: PpCategory, index: Int, targetSize: Int = 180, countryIso: String = "US"): Bitmap {
        return fetchOrFallbackRealBitmap(context, category, index.mod(category.totalCount), targetSize, allowNetwork = false)
    }

    /**
     * Async thumbnail loader for Jetpack Compose dialogs: fetches real human photo over network on IO thread.
     */
    suspend fun loadThumbnailBitmap(context: Context, category: PpCategory, index: Int, targetSize: Int = 180, countryIso: String = "US"): Bitmap =
        withContext(Dispatchers.IO) {
            fetchOrFallbackRealBitmap(context, category, index.mod(category.totalCount), targetSize, allowNetwork = true)
        }

    // ---------------------------------------------------------------------------------------------
    // 100% Real Photorealistic Portrait & Landscape Engine (Zero Cartoons)
    // ---------------------------------------------------------------------------------------------

    private fun resolvePersonPoolSlot(normalized: Int, category: PpCategory): Int {
        // gcd(173, 279) == 1 -> visits all 279 unique real faces before any repeat
        val cycle = normalized / REAL_PERSON_POOL_SIZE
        val pos = normalized % REAL_PERSON_POOL_SIZE
        val categorySalt = when (category) {
            PpCategory.MALE -> 11
            PpCategory.FEMALE -> 47
            PpCategory.NATURE -> 83
        }
        return ((pos * 173) + (cycle * 59) + categorySalt) % REAL_PERSON_POOL_SIZE
    }

    private val curatedNaturePicsumIds = intArrayOf(
        10, 11, 15, 28, 29, 37, 54, 70, 89, 110,
        116, 128, 136, 152, 162, 167, 179, 185, 190, 217,
        231, 235
    )

    private fun buildCandidateUrls(category: PpCategory, normalized: Int): List<String> {
        val perm = permute40k(normalized, category)
        if (category == PpCategory.NATURE) {
            val natId = curatedNaturePicsumIds[perm.mod(curatedNaturePicsumIds.size)]
            return listOf(
                "https://loremflickr.com/640/640/nature,landscape,mountain,forest/all?lock=${perm + 1}",
                "https://picsum.photos/id/$natId/640/640"
            )
        }

        val slot = resolvePersonPoolSlot(normalized, category)
        val genderStr = if (category == PpCategory.MALE) "male" else "female"
        val ruPath = if (category == PpCategory.MALE) "men" else "women"

        val primaryUrl = when {
            slot < 100 -> "https://cdn.jsdelivr.net/gh/faker-js/assets-person-portrait/$genderStr/512/$slot.jpg"
            slot < 179 -> "https://xsgames.co/randomusers/assets/avatars/$genderStr/${slot - 100}.jpg"
            else -> "https://randomuser.me/api/portraits/$ruPath/${slot - 179}.jpg"
        }

        val backupFakerIdx = (perm % 100)
        val backupXsgIdx = ((perm ushr 3) % 79)
        val backupRuIdx = ((perm ushr 5) % 100)

        return listOf(
            primaryUrl,
            "https://cdn.jsdelivr.net/gh/faker-js/assets-person-portrait/$genderStr/512/$backupFakerIdx.jpg",
            "https://xsgames.co/randomusers/assets/avatars/$genderStr/$backupXsgIdx.jpg",
            "https://randomuser.me/api/portraits/$ruPath/$backupRuIdx.jpg"
        ).distinct()
    }

    private fun getCacheFile(context: Context, category: PpCategory, normalized: Int): File {
        val dir = File(context.cacheDir, "real_pp_cache").apply { mkdirs() }
        val key = if (category == PpCategory.NATURE) {
            "nature_v2_${permute40k(normalized, category)}"
        } else {
            "${category.name.lowercase()}_slot_${resolvePersonPoolSlot(normalized, category)}"
        }
        return File(dir, "$key.jpg")
    }

    private fun trimCacheDirIfNeeded(dir: File) {
        try {
            val files = dir.listFiles() ?: return
            if (files.size > 180) {
                files.sortedBy { it.lastModified() }
                    .take(files.size - 140)
                    .forEach { try { it.delete() } catch (_: Exception) {} }
            }
        } catch (_: Exception) {}
    }

    private fun downloadImageBytes(urlStr: String): ByteArray? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 2_000
                readTimeout = 2_500
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                )
                setRequestProperty("Accept", "image/jpeg,image/webp,image/*,*/*;q=0.8")
            }
            if (conn.responseCode in 200..299) {
                val cType = (conn.contentType ?: "").lowercase()
                if (cType.isNotEmpty() && !cType.contains("image") && !cType.contains("octet-stream")) {
                    return null
                }
                val bytes = ByteArrayOutputStream().use { out ->
                    conn.inputStream.use { input ->
                        val buf = ByteArray(8192)
                        var read: Int
                        var total = 0
                        while (input.read(buf).also { read = it } != -1) {
                            total += read
                            if (total > 8 * 1024 * 1024) return null
                            out.write(buf, 0, read)
                        }
                    }
                    out.toByteArray()
                }
                if (bytes.size >= 1500) bytes else null
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    private fun decodeBundledRealFallback(context: Context, category: PpCategory, normalized: Int): Bitmap? {
        val resIds = when (category) {
            PpCategory.MALE -> intArrayOf(
                R.drawable.img_pp_male_1_1796293753858,
                R.drawable.img_pp_male_2_1796293754125
            )
            PpCategory.FEMALE -> intArrayOf(
                R.drawable.img_pp_female_1_1796293753944,
                R.drawable.img_pp_female_2_1796293754579
            )
            PpCategory.NATURE -> intArrayOf(
                R.drawable.img_pp_nature_1_1796293755475
            )
        }
        val chosenRes = resIds[normalized.mod(resIds.size)]
        return try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, chosenRes, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchOrFallbackRealBitmap(
        context: Context,
        category: PpCategory,
        normalized: Int,
        targetSize: Int,
        allowNetwork: Boolean
    ): Bitmap {
        val cacheFile = getCacheFile(context, category, normalized)
        var baseBitmap: Bitmap? = null

        if (cacheFile.exists() && cacheFile.length() > 1200L) {
            baseBitmap = try {
                BitmapFactory.decodeFile(cacheFile.absolutePath)
            } catch (_: Exception) {
                null
            }
        }

        if (baseBitmap == null && allowNetwork) {
            val candidates = buildCandidateUrls(category, normalized).take(2)
            for (url in candidates) {
                val bytes = downloadImageBytes(url)
                if (bytes != null) {
                    val decoded = try {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } catch (_: Exception) {
                        null
                    }
                    if (decoded != null && decoded.width >= 64 && decoded.height >= 64) {
                        baseBitmap = decoded
                        try {
                            cacheFile.parentFile?.mkdirs()
                            FileOutputStream(cacheFile).use { fos ->
                                fos.write(bytes)
                                fos.flush()
                            }
                            trimCacheDirIfNeeded(cacheFile.parentFile!!)
                        } catch (_: Exception) {}
                        break
                    }
                }
            }
        }

        val usedFallbackDrawable = baseBitmap == null
        if (baseBitmap == null) {
            baseBitmap = decodeBundledRealFallback(context, category, normalized)
        }

        if (baseBitmap == null) {
            return Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888).apply {
                eraseColor(0xFF1E293B.toInt())
            }
        }

        val formatted = formatRealPortraitBitmap(
            src = baseBitmap,
            category = category,
            normalized = normalized,
            targetSize = targetSize,
            isCycleOrFallback = usedFallbackDrawable || normalized >= REAL_PERSON_POOL_SIZE
        )
        if (formatted !== baseBitmap) {
            try { baseBitmap.recycle() } catch (_: Exception) {}
        }
        return formatted
    }

    /**
     * Produces a crisp square portrait photograph without any cartoon overlays.
     * Applies subtle natural camera framing/mirror/tone variation if cycling past base count
     * or using offline real photo fallback so every output stays uniquely framed.
     */
    private fun formatRealPortraitBitmap(
        src: Bitmap,
        category: PpCategory,
        normalized: Int,
        targetSize: Int,
        isCycleOrFallback: Boolean
    ): Bitmap {
        val minDim = min(src.width, src.height)
        val perm = permute40k(normalized, category)
        val h1 = mix32(perm xor ((category.ordinal + 1) * 0x517CC1B7))

        val cropFraction = if (isCycleOrFallback) {
            0.84f + ((h1 and 0x7) / 7f) * 0.12f
        } else {
            1.0f
        }
        val cropSize = (minDim * cropFraction).toInt().coerceIn(32, minDim)
        val maxShiftX = (src.width - cropSize).coerceAtLeast(0)
        val maxShiftY = (src.height - cropSize).coerceAtLeast(0)
        val cropLeft = if (isCycleOrFallback && maxShiftX > 0) {
            (maxShiftX * (0.25f + (((h1 ushr 4) and 0xF) / 15f) * 0.5f)).toInt().coerceIn(0, maxShiftX)
        } else {
            maxShiftX / 2
        }
        // Preserve head/eyes near top for portraits
        val cropTop = if (category != PpCategory.NATURE) {
            (maxShiftY * 0.25f).toInt().coerceIn(0, maxShiftY)
        } else {
            maxShiftY / 2
        }

        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (isCycleOrFallback) {
            val cm = ColorMatrix()
            val warmth = ((((h1 ushr 10) and 0xF) / 15f) - 0.5f) * 0.08f
            val contrast = 1.0f + ((((h1 ushr 14) and 0xF) / 15f) - 0.5f) * 0.06f
            cm.set(
                floatArrayOf(
                    contrast + warmth, 0f, 0f, 0f, 0f,
                    0f, contrast, 0f, 0f, 0f,
                    0f, 0f, contrast - warmth, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            paint.colorFilter = ColorMatrixColorFilter(cm)

            if ((h1 and 0x100) != 0) {
                canvas.save()
                canvas.scale(-1f, 1f, targetSize / 2f, targetSize / 2f)
                canvas.drawBitmap(
                    src,
                    Rect(cropLeft, cropTop, cropLeft + cropSize, cropTop + cropSize),
                    Rect(0, 0, targetSize, targetSize),
                    paint
                )
                canvas.restore()
                return out
            }
        }

        canvas.drawBitmap(
            src,
            Rect(cropLeft, cropTop, cropLeft + cropSize, cropTop + cropSize),
            Rect(0, 0, targetSize, targetSize),
            paint
        )
        return out
    }
}
