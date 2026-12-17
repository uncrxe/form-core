package com.formcore.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileAvatarCropMathTest {

    @Test
    fun `computeCenterSquareCrop centers horizontal landscape image`() {
        val crop = ProfileAvatarCropMath.computeCenterSquareCrop(width = 1600, height = 900)
        assertEquals(AvatarCropRect(left = 350, top = 0, side = 900), crop)
    }

    @Test
    fun `computeCenterSquareCrop centers vertical portrait image`() {
        val crop = ProfileAvatarCropMath.computeCenterSquareCrop(width = 1080, height = 1920)
        assertEquals(AvatarCropRect(left = 0, top = 420, side = 1080), crop)
    }

    @Test
    fun `computeTargetSquareSide and scaleFactor clamp large image to 512 without upscaling small images`() {
        assertEquals(512, ProfileAvatarCropMath.computeTargetSquareSide(1024))
        assertEquals(0.5f, ProfileAvatarCropMath.computeScaleFactor(1024), 0.0001f)

        assertEquals(300, ProfileAvatarCropMath.computeTargetSquareSide(300))
        assertEquals(1.0f, ProfileAvatarCropMath.computeScaleFactor(300), 0.0001f)
    }

    @Test
    fun `computeInSampleSize returns power of two downsampling for large photos`() {
        assertEquals(4, ProfileAvatarCropMath.computeInSampleSize(width = 4000, height = 3000, minTargetSidePx = 512))
        assertEquals(1, ProfileAvatarCropMath.computeInSampleSize(width = 800, height = 600, minTargetSidePx = 512))
    }

    @Test
    fun `resolveExifTransform maps rotation and mirror orientations accurately`() {
        assertEquals(
            AvatarExifTransform(rotationDegrees = 90, flipHorizontal = false, flipVertical = false),
            ProfileAvatarCropMath.resolveExifTransform(ProfileAvatarCropMath.EXIF_ORIENTATION_ROTATE_90),
        )
        assertEquals(
            AvatarExifTransform(rotationDegrees = 180),
            ProfileAvatarCropMath.resolveExifTransform(ProfileAvatarCropMath.EXIF_ORIENTATION_ROTATE_180),
        )
        assertEquals(
            AvatarExifTransform(rotationDegrees = 270, flipHorizontal = true),
            ProfileAvatarCropMath.resolveExifTransform(ProfileAvatarCropMath.EXIF_ORIENTATION_TRANSVERSE),
        )
        assertEquals(
            AvatarExifTransform(),
            ProfileAvatarCropMath.resolveExifTransform(ProfileAvatarCropMath.EXIF_ORIENTATION_NORMAL),
        )
    }
}
