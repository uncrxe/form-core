package com.formcore.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.formcore.core.domain.ProfileAvatarCropMath
import com.formcore.core.domain.ProfileAvatarStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

internal object NoOpProfileAvatarStorage : ProfileAvatarStorage {
    override suspend fun saveProcessedAvatarFromUri(sourceUri: String): Result<String> =
        Result.failure(UnsupportedOperationException("Хранилище аватаров недоступно."))

    override suspend fun deleteAvatarFile(path: String?) = Unit
    override suspend fun clearAllAvatars() = Unit
    override fun isReadableAvatarFile(path: String?): Boolean =
        !path.isNullOrBlank() && File(path).let { it.isFile && it.length() > 0L }
}

@Singleton
class LocalProfileAvatarStorage internal constructor(
    private val context: Context,
    private val avatarsDir: File,
    private val ioDispatcher: CoroutineDispatcher,
) : ProfileAvatarStorage {

    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : this(
        context = context,
        avatarsDir = File(context.filesDir, AVATARS_DIR_NAME),
        ioDispatcher = Dispatchers.IO,
    )

    override suspend fun saveProcessedAvatarFromUri(sourceUri: String): Result<String> =
        withContext(ioDispatcher) {
            try {
                if (sourceUri.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Не выбрано изображение."))
                }
                val uri = Uri.parse(sourceUri)
                val orientation = readExifOrientation(uri)
                val bounds = readImageBounds(uri)
                val (rawW, rawH) = bounds
                if (rawW <= 0 || rawH <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Не удалось распознать выбранное изображение."))
                }

                val sampleSize = ProfileAvatarCropMath.computeInSampleSize(
                    width = rawW,
                    height = rawH,
                    minTargetSidePx = ProfileAvatarCropMath.MAX_AVATAR_SIDE_PX,
                )
                val sampledBitmap = decodeSampledBitmap(uri, sampleSize)
                    ?: return@withContext Result.failure(IllegalStateException("Не удалось декодировать выбранное изображение."))

                var uprightBitmap: Bitmap? = null
                var finalBitmap: Bitmap? = null
                try {
                    uprightBitmap = applyExifOrientation(sampledBitmap, orientation)
                    val crop = ProfileAvatarCropMath.computeCenterSquareCrop(
                        width = uprightBitmap.width,
                        height = uprightBitmap.height,
                    )
                    val scale = ProfileAvatarCropMath.computeScaleFactor(
                        cropSidePx = crop.side,
                        maxSidePx = ProfileAvatarCropMath.MAX_AVATAR_SIDE_PX,
                    )
                    val matrix = Matrix().apply {
                        if (scale != 1f) {
                            postScale(scale, scale)
                        }
                    }
                    finalBitmap = Bitmap.createBitmap(
                        uprightBitmap,
                        crop.left,
                        crop.top,
                        crop.side,
                        crop.side,
                        matrix,
                        true,
                    )

                    val savedPath = writeBitmapAtomically(finalBitmap)
                    Result.success(savedPath)
                } finally {
                    if (finalBitmap != null && finalBitmap !== uprightBitmap && finalBitmap !== sampledBitmap && !finalBitmap.isRecycled) {
                        finalBitmap.recycle()
                    }
                    if (uprightBitmap != null && uprightBitmap !== sampledBitmap && !uprightBitmap.isRecycled) {
                        uprightBitmap.recycle()
                    }
                    if (!sampledBitmap.isRecycled) {
                        sampledBitmap.recycle()
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(
                    IllegalStateException(
                        t.message?.takeIf { it.isNotBlank() } ?: "Не удалось обработать выбранное изображение.",
                        t,
                    ),
                )
            }
        }

    override suspend fun deleteAvatarFile(path: String?) {
        if (path.isNullOrBlank()) return
        withContext(ioDispatcher) {
            runCatching {
                val target = File(path).canonicalFile
                val root = avatarsDir.canonicalFile
                if (target.path.startsWith(root.path + File.separator) && target.exists()) {
                    target.delete()
                }
            }
        }
    }

    override suspend fun clearAllAvatars() {
        withContext(ioDispatcher) {
            runCatching {
                if (avatarsDir.exists()) {
                    avatarsDir.listFiles()?.forEach { file ->
                        if (file.isFile) {
                            file.delete()
                        }
                    }
                }
            }
        }
    }

    override fun isReadableAvatarFile(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return runCatching {
            val target = File(path).canonicalFile
            val root = avatarsDir.canonicalFile
            target.path.startsWith(root.path + File.separator) &&
                target.isFile &&
                target.canRead() &&
                target.length() > 0L
        }.getOrDefault(false)
    }

    private fun readExifOrientation(uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun readImageBounds(uri: Uri): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Не удалось открыть выбранное изображение.")
        stream.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        }
        return options.outWidth to options.outHeight
    }

    private fun decodeSampledBitmap(uri: Uri, sampleSize: Int): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize.coerceAtLeast(1)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Не удалось открыть выбранное изображение.")
        return stream.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        }
    }

    private fun applyExifOrientation(source: Bitmap, exifOrientation: Int): Bitmap {
        val transform = ProfileAvatarCropMath.resolveExifTransform(exifOrientation)
        if (transform.rotationDegrees == 0 && !transform.flipHorizontal && !transform.flipVertical) {
            return source
        }
        val matrix = Matrix()
        if (transform.rotationDegrees != 0) {
            matrix.postRotate(transform.rotationDegrees.toFloat())
        }
        if (transform.flipHorizontal || transform.flipVertical) {
            matrix.postScale(
                if (transform.flipHorizontal) -1f else 1f,
                if (transform.flipVertical) -1f else 1f,
            )
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun writeBitmapAtomically(bitmap: Bitmap): String {
        if (!avatarsDir.exists() && !avatarsDir.mkdirs()) {
            throw IOException("Не удалось подготовить локальное хранилище для фото профиля.")
        }
        val fileName = "avatar_${UUID.randomUUID()}.jpg"
        val tempFile = File(avatarsDir, "$fileName.tmp")
        val targetFile = File(avatarsDir, fileName)
        try {
            FileOutputStream(tempFile).use { fos ->
                val compressed = bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                if (!compressed) {
                    throw IOException("Не удалось сохранить изображение.")
                }
                fos.flush()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            if (!targetFile.isFile || targetFile.length() <= 0L) {
                throw IOException("Сохранённый файл аватара пуст.")
            }
            return targetFile.absolutePath
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            runCatching { targetFile.delete() }
            throw t
        }
    }

    companion object {
        private const val AVATARS_DIR_NAME = "avatars"
        private const val JPEG_QUALITY = 90
    }
}
