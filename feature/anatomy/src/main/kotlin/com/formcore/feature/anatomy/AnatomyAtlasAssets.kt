package com.formcore.feature.anatomy

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.lang.ref.SoftReference
import java.lang.ref.WeakReference

data class AtlasTintDiff(
    val unchanged: Map<String, Int>,
    val changedKeys: Set<String>,
) {
    val hasChanges: Boolean get() = changedKeys.isNotEmpty()
}

data class MuscleMaskSprite(
    val bitmap: ImageBitmap,
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

class AtlasOverlayBitmapBuffer {
    private val lock = Any()
    private var bitmap: Bitmap? = null
    private var disposed: Boolean = false

    fun writePixels(width: Int, height: Int, pixels: IntArray): ImageBitmap? {
        synchronized(lock) {
            if (disposed) return null
            val existing = bitmap
            if (existing != null && !existing.isRecycled && (existing.width != width || existing.height != height)) {
                existing.recycle()
                bitmap = null
            }
            val current = bitmap
            val target = if (current != null && !current.isRecycled) {
                current
            } else {
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    bitmap = it
                }
            }
            target.setPixels(pixels, 0, width, 0, 0, width, height)
            return target.asImageBitmap()
        }
    }

    fun recycle() {
        synchronized(lock) {
            disposed = true
            val existing = bitmap
            bitmap = null
            if (existing != null && !existing.isRecycled) {
                existing.recycle()
            }
        }
    }
}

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
    private val highlightBufferMutex = Mutex()
    private val maskCacheMutex = Mutex()
    private var scratchHighlightPixels: IntArray = IntArray(0)
    private var maskCacheOwner: WeakReference<LoadedAtlasAssets>? = null
    private val cachedMaskSprites: MutableMap<String, SoftReference<MuscleMaskSprite>> = HashMap()
    @Volatile
    private var cachedAssets: SoftReference<LoadedAtlasAssets>? = null

    /**
     * Pure diff separating unchanged muscle tints (baked once into static overlay)
     * from changed muscles (animated individually via tight mask sprites).
     */
    fun diffTintMaps(
        previous: Map<String, Int>,
        next: Map<String, Int>,
    ): AtlasTintDiff {
        if (previous.isEmpty() && next.isEmpty()) {
            return AtlasTintDiff(unchanged = emptyMap(), changedKeys = emptySet())
        }
        val unchanged = LinkedHashMap<String, Int>(next.size)
        val changed = LinkedHashSet<String>()

        for ((key, nextArgb) in next) {
            val prevArgb = previous[key]
            if (prevArgb == nextArgb) {
                unchanged[key] = nextArgb
            } else {
                changed.add(key)
            }
        }
        for (key in previous.keys) {
            if (!next.containsKey(key)) {
                changed.add(key)
            }
        }
        return AtlasTintDiff(unchanged = unchanged, changedKeys = changed)
    }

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
        effectiveTintArgbByRawKey: Map<String, Int>,
        bitmapBuffer: AtlasOverlayBitmapBuffer? = null,
    ): ImageBitmap? = withContext(Dispatchers.Default) {
        if (effectiveTintArgbByRawKey.isEmpty()) return@withContext null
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
            val argb = effectiveTintArgbByRawKey[assigned] ?: continue
            val alphaInt = (argb ushr 24) and 0xFF
            if (alphaInt <= 0) continue
            val indices = assets.regionPixelIndices[reg.id] ?: continue

            regionPixelArrays[coloredCount] = indices
            regionArgbs[coloredCount] = argb
            coloredCount++
        }

        if (coloredCount == 0) return@withContext null

        val totalPixels = assets.width * assets.height
        highlightBufferMutex.withLock {
            val outPixels = if (scratchHighlightPixels.size == totalPixels) {
                scratchHighlightPixels.fill(0)
                scratchHighlightPixels
            } else {
                IntArray(totalPixels).also { scratchHighlightPixels = it }
            }
            for (idx in 0 until coloredCount) {
                val indices = regionPixelArrays[idx] ?: continue
                val argb = regionArgbs[idx]
                for (pixelIndex in indices) {
                    outPixels[pixelIndex] = argb
                }
            }
            if (bitmapBuffer != null) {
                bitmapBuffer.writePixels(assets.width, assets.height, outPixels)
            } else {
                Bitmap.createBitmap(assets.width, assets.height, Bitmap.Config.ARGB_8888).also { bmp ->
                    bmp.setPixels(outPixels, 0, assets.width, 0, 0, assets.width, assets.height)
                }.asImageBitmap()
            }
        }
    }

    /**
     * Builds (or retrieves from cache) a tight-bounding-box white mask for a single muscle key.
     * Drawing it with ColorFilter.tint(color, BlendMode.SrcIn) animates only changed muscles on
     * the GPU without reallocating or redrawing the full atlas bitmap each frame.
     */
    suspend fun buildMuscleMaskSprite(
        assets: LoadedAtlasAssets,
        muscleKey: String,
    ): MuscleMaskSprite? {
        if (muscleKey.isBlank() || muscleKey == "background") return null
        maskCacheMutex.withLock {
            if (maskCacheOwner?.get() !== assets) {
                cachedMaskSprites.clear()
                maskCacheOwner = WeakReference(assets)
            }
            cachedMaskSprites[muscleKey]?.get()?.let { return it }
        }

        val built = withContext(Dispatchers.Default) {
            val matchingArrays = ArrayList<IntArray>(4)
            var minX = assets.width
            var minY = assets.height
            var maxX = -1
            var maxY = -1

            for (reg in assets.mappingData.regions) {
                if (reg.id <= 0) continue
                if (reg.id in AnatomyAtlasGeometry.IGNORED_HEAD_NECK_IDS) continue
                if (reg.assignedMuscle != muscleKey) continue
                val indices: IntArray = assets.regionPixelIndices[reg.id] ?: continue
                if (indices.size == 0) continue
                matchingArrays.add(indices)
                for (pixelIndex in indices) {
                    val x = pixelIndex % assets.width
                    val y = pixelIndex / assets.width
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }

            if (matchingArrays.isEmpty() || maxX < minX || maxY < minY) {
                return@withContext null
            }

            val spriteW = maxX - minX + 1
            val spriteH = maxY - minY + 1
            val pixels = IntArray(spriteW * spriteH)
            val whiteOpaque = 0xFFFFFFFF.toInt()
            for (indices in matchingArrays) {
                for (pixelIndex in indices) {
                    val x = (pixelIndex % assets.width) - minX
                    val y = (pixelIndex / assets.width) - minY
                    pixels[y * spriteW + x] = whiteOpaque
                }
            }
            val bitmap = Bitmap.createBitmap(spriteW, spriteH, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, spriteW, 0, 0, spriteW, spriteH)
            }
            MuscleMaskSprite(
                bitmap = bitmap.asImageBitmap(),
                left = minX,
                top = minY,
                width = spriteW,
                height = spriteH,
            )
        } ?: return null

        maskCacheMutex.withLock {
            if (maskCacheOwner?.get() === assets) {
                cachedMaskSprites[muscleKey] = SoftReference(built)
            }
        }
        return built
    }
}
