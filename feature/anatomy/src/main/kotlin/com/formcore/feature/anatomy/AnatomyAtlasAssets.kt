package com.formcore.feature.anatomy

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.formcore.core.domain.MuscleLoadEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.lang.ref.SoftReference

data class LoadedAtlasAssets(
    val masterBitmap: ImageBitmap,
    val mappingData: AtlasMappingData,
    val maskRegionIds: IntArray,
    val regionPixelIndices: Map<Int, IntArray>,
    val width: Int,
    val height: Int,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LoadedAtlasAssets) return false
        return width == other.width &&
            height == other.height &&
            mappingData == other.mappingData &&
            masterBitmap == other.masterBitmap &&
            maskRegionIds.contentEquals(other.maskRegionIds)
    }

    override fun hashCode(): Int {
        var result = masterBitmap.hashCode()
        result = 31 * result + mappingData.hashCode()
        result = 31 * result + maskRegionIds.contentHashCode()
        result = 31 * result + width
        result = 31 * result + height
        return result
    }
}

object AnatomyAtlasAssetLoader {
    private const val PATH_MAPPING = "atlas/atlas_mapping.json"
    private const val PATH_MASTER = "atlas/atlas_master.png"
    private const val PATH_MASK = "atlas/atlas_mask.png"

    private val loadMutex = Mutex()
    @Volatile
    private var cachedAssets: SoftReference<LoadedAtlasAssets>? = null

    suspend fun loadAssets(context: Context): LoadedAtlasAssets = loadMutex.withLock {
        cachedAssets?.get()?.let { return@withLock it }

        withContext(Dispatchers.IO) {
            cachedAssets?.get()?.let { return@withContext it }

            val appContext = context.applicationContext
            val rawMapping = appContext.assets.open(PATH_MAPPING).bufferedReader().use { it.readText() }
            val mappingData = AnatomyAtlasGeometry.parseMappingJson(rawMapping)

            val masterOptions = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val masterAndroidBitmap = appContext.assets.open(PATH_MASTER).use { stream ->
                BitmapFactory.decodeStream(stream, null, masterOptions)
            } ?: error("Failed to decode $PATH_MASTER")

            val maskOptions = BitmapFactory.Options().apply {
                inScaled = false
                inPremultiplied = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val maskAndroidBitmap = appContext.assets.open(PATH_MASK).use { stream ->
                BitmapFactory.decodeStream(stream, null, maskOptions)
            } ?: error("Failed to decode $PATH_MASK")

            val width = maskAndroidBitmap.width
            val height = maskAndroidBitmap.height
            val rawPixels = IntArray(width * height)
            maskAndroidBitmap.getPixels(rawPixels, 0, width, 0, 0, width, height)
            maskAndroidBitmap.recycle()

            val maxId = mappingData.regions.maxOfOrNull { it.id } ?: 0
            val countsById = IntArray(maxId + 1)
            val maskRegionIds = IntArray(rawPixels.size)
            for (i in rawPixels.indices) {
                val argb = rawPixels[i]
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val rid = r + (g shl 8)
                maskRegionIds[i] = rid
                if (rid in 1..maxId) {
                    countsById[rid]++
                }
            }

            val regionPixelArrayById = arrayOfNulls<IntArray>(maxId + 1)
            val cursors = IntArray(maxId + 1)
            for (rid in 1..maxId) {
                val c = countsById[rid]
                if (c > 0) {
                    regionPixelArrayById[rid] = IntArray(c)
                }
            }
            for (i in maskRegionIds.indices) {
                val rid = maskRegionIds[i]
                if (rid in 1..maxId) {
                    val arr = regionPixelArrayById[rid] ?: continue
                    val pos = cursors[rid]++
                    arr[pos] = i
                }
            }
            val regionPixelIndices = buildMap(mappingData.regions.size) {
                for (rid in 1..maxId) {
                    regionPixelArrayById[rid]?.let { put(rid, it) }
                }
            }

            LoadedAtlasAssets(
                masterBitmap = masterAndroidBitmap.asImageBitmap(),
                mappingData = mappingData,
                maskRegionIds = maskRegionIds,
                regionPixelIndices = regionPixelIndices,
                width = width,
                height = height,
            ).also { loaded ->
                cachedAssets = SoftReference(loaded)
            }
        }
    }

    suspend fun buildHighlightOverlayBitmap(
        assets: LoadedAtlasAssets,
        effectivePercentByRawKey: Map<String, Int>,
    ): ImageBitmap? = withContext(Dispatchers.Default) {
        val regionCount = assets.mappingData.regions.size
        if (regionCount == 0) return@withContext null

        val regionPixelArrays = arrayOfNulls<IntArray>(regionCount)
        val regionArgbs = IntArray(regionCount)
        var coloredCount = 0

        for (reg in assets.mappingData.regions) {
            if (reg.id <= 0) continue
            if (reg.id in AnatomyAtlasGeometry.IGNORED_HEAD_NECK_IDS) continue
            val assigned = reg.assignedMuscle
            if (assigned.isNullOrBlank() || assigned == "background") continue
            val pct = effectivePercentByRawKey[assigned] ?: 0
            if (pct <= 0) continue
            val tint = MuscleLoadEngine.getMuscleColorRgbAlpha(pct) ?: continue
            val alphaInt = (tint.alpha * 255f).toInt().coerceIn(0, 255)
            if (alphaInt <= 0) continue
            val indices = assets.regionPixelIndices[reg.id] ?: continue

            val argb = (alphaInt shl 24) or
                ((tint.r and 0xFF) shl 16) or
                ((tint.g and 0xFF) shl 8) or
                (tint.b and 0xFF)
            regionPixelArrays[coloredCount] = indices
            regionArgbs[coloredCount] = argb
            coloredCount++
        }

        if (coloredCount == 0) return@withContext null

        val outPixels = IntArray(assets.width * assets.height)
        for (idx in 0 until coloredCount) {
            val indices = regionPixelArrays[idx] ?: continue
            val argb = regionArgbs[idx]
            for (pixelIndex in indices) {
                outPixels[pixelIndex] = argb
            }
        }

        val bitmap = Bitmap.createBitmap(assets.width, assets.height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(outPixels, 0, assets.width, 0, 0, assets.width, assets.height)
        bitmap.asImageBitmap()
    }
}
