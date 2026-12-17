package com.formcore.core.domain

import kotlin.math.min
import kotlin.math.roundToInt

data class AvatarCropRect(
    val left: Int,
    val top: Int,
    val side: Int,
)

data class AvatarExifTransform(
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
)

object ProfileAvatarCropMath {
    const val MAX_AVATAR_SIDE_PX = 512

    // Android EXIF orientation constants (mirrored cleanly in pure JVM domain module)
    const val EXIF_ORIENTATION_NORMAL = 1
    const val EXIF_ORIENTATION_FLIP_HORIZONTAL = 2
    const val EXIF_ORIENTATION_ROTATE_180 = 3
    const val EXIF_ORIENTATION_FLIP_VERTICAL = 4
    const val EXIF_ORIENTATION_TRANSPOSE = 5
    const val EXIF_ORIENTATION_ROTATE_90 = 6
    const val EXIF_ORIENTATION_TRANSVERSE = 7
    const val EXIF_ORIENTATION_ROTATE_270 = 8

    fun computeInSampleSize(
        width: Int,
        height: Int,
        minTargetSidePx: Int = MAX_AVATAR_SIDE_PX,
    ): Int {
        if (width <= 0 || height <= 0 || minTargetSidePx <= 0) return 1
        var inSampleSize = 1
        val shortSide = min(width, height)
        if (shortSide > minTargetSidePx) {
            val halfShort = shortSide / 2
            while (halfShort / inSampleSize >= minTargetSidePx) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    fun computeCenterSquareCrop(width: Int, height: Int): AvatarCropRect {
        require(width > 0 && height > 0) { "Некорректные размеры изображения." }
        val side = min(width, height)
        val left = (width - side) / 2
        val top = (height - side) / 2
        return AvatarCropRect(left = left, top = top, side = side)
    }

    fun computeTargetSquareSide(
        cropSidePx: Int,
        maxSidePx: Int = MAX_AVATAR_SIDE_PX,
    ): Int {
        require(cropSidePx > 0 && maxSidePx > 0) { "Некорректный размер стороны." }
        return min(cropSidePx, maxSidePx)
    }

    fun computeScaleFactor(
        cropSidePx: Int,
        maxSidePx: Int = MAX_AVATAR_SIDE_PX,
    ): Float {
        val targetSide = computeTargetSquareSide(cropSidePx, maxSidePx)
        return if (cropSidePx <= targetSide) {
            1f
        } else {
            targetSide.toFloat() / cropSidePx.toFloat()
        }
    }

    fun resolveExifTransform(exifOrientation: Int): AvatarExifTransform = when (exifOrientation) {
        EXIF_ORIENTATION_FLIP_HORIZONTAL -> AvatarExifTransform(flipHorizontal = true)
        EXIF_ORIENTATION_ROTATE_180 -> AvatarExifTransform(rotationDegrees = 180)
        EXIF_ORIENTATION_FLIP_VERTICAL -> AvatarExifTransform(flipVertical = true)
        EXIF_ORIENTATION_TRANSPOSE -> AvatarExifTransform(rotationDegrees = 90, flipHorizontal = true)
        EXIF_ORIENTATION_ROTATE_90 -> AvatarExifTransform(rotationDegrees = 90)
        EXIF_ORIENTATION_TRANSVERSE -> AvatarExifTransform(rotationDegrees = 270, flipHorizontal = true)
        EXIF_ORIENTATION_ROTATE_270 -> AvatarExifTransform(rotationDegrees = 270)
        else -> AvatarExifTransform()
    }

    fun computePreviewInSampleSize(
        width: Int,
        height: Int,
        maxDimensionPx: Int = MAX_AVATAR_SIDE_PX,
    ): Int {
        if (width <= 0 || height <= 0 || maxDimensionPx <= 0) return 1
        var sample = 1
        while ((width / sample) > maxDimensionPx * 2 || (height / sample) > maxDimensionPx * 2) {
            sample *= 2
        }
        return sample
    }

    fun clampScaledDimension(value: Int, scale: Float): Int =
        (value * scale).roundToInt().coerceAtLeast(1)
}

interface ProfileAvatarStorage {
    suspend fun saveProcessedAvatarFromUri(sourceUri: String): Result<String>
    suspend fun deleteAvatarFile(path: String?)
    suspend fun clearAllAvatars()
    fun isReadableAvatarFile(path: String?): Boolean
}
