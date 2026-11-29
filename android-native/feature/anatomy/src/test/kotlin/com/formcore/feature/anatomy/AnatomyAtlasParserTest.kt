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
    fun `real bundled atlas_mapping_json parses 118 regions with valid muscle keys`() {
        val candidates = listOf(
            File("src/main/assets/atlas/atlas_mapping.json"),
            File("feature/anatomy/src/main/assets/atlas/atlas_mapping.json"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("atlas_mapping.json not found in test working directory")

        val mapping = AnatomyAtlasGeometry.parseMappingJson(file.readText())
        assertEquals(1266, mapping.width)
        assertEquals(1243, mapping.height)
        assertEquals(118, mapping.regions.size)

        mapping.regions.forEach { region ->
            val raw = region.assignedMuscle
            if (!raw.isNullOrBlank() && raw != "background") {
                val resolved = AnatomyAtlasGeometry.resolveMuscleFromRegion(region)
                assertNotNull("Unrecognized muscle key in region #${region.id}: $raw", resolved)
            }
        }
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
}
