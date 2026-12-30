package com.formcore.feature.anatomy

import com.formcore.core.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AnatomyAtlasParserTest {

    @Test
    fun `real bundled atlas_mapping_json parses 121 regions with valid muscle keys`() {
        val candidates = listOf(
            File("src/main/assets/atlas/atlas_mapping.json"),
            File("feature/anatomy/src/main/assets/atlas/atlas_mapping.json"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("atlas_mapping.json not found in test working directory")

        val mapping = AnatomyAtlasGeometry.parseMappingJson(file.readText())
        assertEquals(1266, mapping.width)
        assertEquals(1243, mapping.height)
        assertEquals(121, mapping.regions.size)
        val assignedCount = mapping.regions.count { !it.assignedMuscle.isNullOrBlank() && it.assignedMuscle != "background" }
        assertEquals(105, assignedCount)
        assertEquals(16, mapping.regions.size - assignedCount)

        mapping.regions.forEach { region ->
            val raw = region.assignedMuscle
            if (!raw.isNullOrBlank() && raw != "background") {
                val resolved = AnatomyAtlasGeometry.resolveMuscleFromRegion(region)
                assertNotNull("Unrecognized muscle key in region #${region.id}: $raw", resolved)
            }
        }

        val leftSideDelt = mapping.regions.firstOrNull { it.id == 120 }
        val rightSideDelt = mapping.regions.firstOrNull { it.id == 121 }
        val leftFrontDelt = mapping.regions.firstOrNull { it.id == 20 }
        val rightFrontDelt = mapping.regions.firstOrNull { it.id == 19 }
        val leftTrapUpper = mapping.regions.firstOrNull { it.id == 5 }
        val rightTrapUpper = mapping.regions.firstOrNull { it.id == 119 }
        val backHead = mapping.regions.firstOrNull { it.id == 2 }

        assertEquals("side_delts", leftSideDelt?.assignedMuscle)
        assertEquals("front", leftSideDelt?.projection)
        assertEquals("side_delts", rightSideDelt?.assignedMuscle)
        assertEquals("front", rightSideDelt?.projection)
        assertEquals("front_delts", leftFrontDelt?.assignedMuscle)
        assertEquals("front_delts", rightFrontDelt?.assignedMuscle)
        assertEquals("traps_upper", leftTrapUpper?.assignedMuscle)
        assertEquals("traps_upper", rightTrapUpper?.assignedMuscle)
        assertEquals("back", rightTrapUpper?.projection)
        assertNull(backHead?.assignedMuscle)
        assertTrue("Back head #2 must stay sealed above neck junction", (backHead?.bbox?.maxY ?: 999) < 175)
    }

    @Test
    fun `upper body callout layout places callout beside head without overlapping target deltoid or trap`() {
        val leftSideLayout = AnatomyAtlasGeometry.computeCalloutLayout(
            anchor = AtlasAnchor(124f, 275f, AtlasProjection.FRONT),
            viewMode = AnatomyAtlasViewMode.DUAL,
            cropX = 0,
            cropY = 0,
            cropWidth = 1266,
            cropHeight = 1243,
            canvasWidth = 1266f,
            canvasHeight = 1243f,
            calloutWidthPx = 210f,
            calloutHeightPx = 54f,
            edgeMarginPx = 16f,
            elbowClearancePx = 16f,
        )
        assertTrue(leftSideLayout.calloutY + 54f < leftSideLayout.anchorCanvasY)

        val rightTrapLayout = AnatomyAtlasGeometry.computeCalloutLayout(
            anchor = AtlasAnchor(1001f, 253f, AtlasProjection.BACK),
            viewMode = AnatomyAtlasViewMode.DUAL,
            cropX = 0,
            cropY = 0,
            cropWidth = 1266,
            cropHeight = 1243,
            canvasWidth = 1266f,
            canvasHeight = 1243f,
            calloutWidthPx = 210f,
            calloutHeightPx = 54f,
            edgeMarginPx = 16f,
            elbowClearancePx = 16f,
        )
        assertTrue(rightTrapLayout.calloutY + 54f < rightTrapLayout.anchorCanvasY)
        assertTrue(rightTrapLayout.calloutX > 964f)
    }

    @Test
    fun `resolveRegionForCoordinates ignores head neck IDs and unassigned background`() {
        val mapping = AtlasMappingData(
            width = 4,
            height = 2,
            regions = listOf(
                AtlasRegion(id = 1, assignedMuscle = "chest_mid", center = AtlasPoint(0, 0), projection = "front"),
                AtlasRegion(id = 2, assignedMuscle = null, center = AtlasPoint(1, 0), projection = "back"),
                AtlasRegion(id = 3, assignedMuscle = "background", center = AtlasPoint(2, 0), projection = "front"),
                AtlasRegion(id = 26, assignedMuscle = "rear_delts", center = AtlasPoint(3, 1), projection = "back"),
            ),
        )
        val maskIds = intArrayOf(
            1, 2, 3, 0,
            0, 0, 0, 26,
        )

        val chestRegion = AnatomyAtlasGeometry.resolveRegionForCoordinates(0, 0, maskIds, 4, 2, mapping)
        assertNotNull(chestRegion)
        assertEquals(MuscleGroup.CHEST_MID, AnatomyAtlasGeometry.resolveMuscleFromRegion(chestRegion))

        // ID 2 is in IGNORED_HEAD_NECK_IDS
        assertNull(AnatomyAtlasGeometry.resolveRegionForCoordinates(1, 0, maskIds, 4, 2, mapping))
        // background
        assertNull(AnatomyAtlasGeometry.resolveRegionForCoordinates(2, 0, maskIds, 4, 2, mapping))
        // empty (id = 0)
        assertNull(AnatomyAtlasGeometry.resolveRegionForCoordinates(3, 0, maskIds, 4, 2, mapping))
        // out of bounds
        assertNull(AnatomyAtlasGeometry.resolveRegionForCoordinates(-1, 0, maskIds, 4, 2, mapping))

        val rearDeltRegion = AnatomyAtlasGeometry.resolveRegionForCoordinates(3, 1, maskIds, 4, 2, mapping)
        assertNotNull(rearDeltRegion)
        assertEquals(MuscleGroup.REAR_DELTS, AnatomyAtlasGeometry.resolveMuscleFromRegion(rearDeltRegion))
    }

    @Test
    fun `resolveAnchorForMuscle determines front vs back projection accurately`() {
        val mapping = AtlasMappingData(
            width = 1266,
            height = 1243,
            regions = listOf(
                AtlasRegion(id = 1, assignedMuscle = "chest_mid", center = AtlasPoint(295, 242), projection = "front"),
                AtlasRegion(id = 26, assignedMuscle = "rear_delts", center = AtlasPoint(835, 212), projection = "back"),
            ),
        )

        val chestAnchor = AnatomyAtlasGeometry.resolveAnchorForMuscle(MuscleGroup.CHEST_MID, mapping)
        assertEquals(AtlasProjection.FRONT, chestAnchor.projection)
        assertTrue(chestAnchor.x < 633f)

        val backAnchor = AnatomyAtlasGeometry.resolveAnchorForMuscle(MuscleGroup.REAR_DELTS, mapping)
        assertEquals(AtlasProjection.BACK, backAnchor.projection)
        assertTrue(backAnchor.x > 633f)
    }

    @Test
    fun `diffTintMaps isolates only changed added and removed muscles`() {
        val emptyDiff = AnatomyAtlasAssetLoader.diffTintMaps(emptyMap(), emptyMap())
        assertTrue(!emptyDiff.hasChanges)
        assertTrue(emptyDiff.unchanged.isEmpty())
        assertTrue(emptyDiff.changedKeys.isEmpty())

        val prev = mapOf(
            "chest_mid" to 0xAA10B981.toInt(),
            "lats" to 0x8810B981.toInt(),
            "calves" to 0x6610B981.toInt(),
        )
        val sameDiff = AnatomyAtlasAssetLoader.diffTintMaps(prev, prev.toMap())
        assertTrue(!sameDiff.hasChanges)
        assertEquals(prev, sameDiff.unchanged)
        assertTrue(sameDiff.changedKeys.isEmpty())

        val next = mapOf(
            "chest_mid" to 0xAA10B981.toInt(), // unchanged
            "lats" to 0xE600FFA3.toInt(),      // changed tint
            "quads_rectus" to 0x990AD38E.toInt(), // added
            // calves removed
        )
        val diff = AnatomyAtlasAssetLoader.diffTintMaps(prev, next)
        assertTrue(diff.hasChanges)
        assertEquals(mapOf("chest_mid" to 0xAA10B981.toInt()), diff.unchanged)
        assertEquals(setOf("lats", "quads_rectus", "calves"), diff.changedKeys)
    }
}
