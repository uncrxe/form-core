package com.formcore.feature.anatomy

import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.MuscleGroup
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class AtlasProjection {
    FRONT,
    BACK,
}

@Serializable
data class AtlasPoint(
    val x: Int,
    val y: Int,
)

@Serializable
data class AtlasBBox(
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int,
)

@Serializable
data class AtlasRegion(
    val id: Int,
    val area: Int = 0,
    val bbox: AtlasBBox? = null,
    val center: AtlasPoint? = null,
    val projection: String = "front",
    val assignedMuscle: String? = null,
    val status: String? = null,
)

@Serializable
data class AtlasMappingData(
    val version: String = "2.0.0",
    val masterImage: String = "",
    val width: Int = 1266,
    val height: Int = 1243,
    val totalRegions: Int = 0,
    val regions: List<AtlasRegion> = emptyList(),
)

data class AtlasAnchor(
    val x: Float,
    val y: Float,
    val projection: AtlasProjection,
)

object AnatomyAtlasGeometry {
    const val ATLAS_WIDTH = 1266
    const val ATLAS_HEIGHT = 1243
    const val FRONT_BACK_SPLIT_X = 633

    val IGNORED_HEAD_NECK_IDS: Set<Int> = setOf(2, 4, 106, 109, 110, 111)

    val MUSCLE_DEFAULT_ANCHORS: Map<MuscleGroup, AtlasAnchor> = mapOf(
        MuscleGroup.CHEST to AtlasAnchor(307f, 270f, AtlasProjection.FRONT),
        MuscleGroup.CHEST_UPPER to AtlasAnchor(307f, 232f, AtlasProjection.FRONT),
        MuscleGroup.CHEST_MID to AtlasAnchor(295f, 242f, AtlasProjection.FRONT),
        MuscleGroup.CHEST_LOWER to AtlasAnchor(250f, 326f, AtlasProjection.FRONT),
        MuscleGroup.FRONT_DELTS to AtlasAnchor(170f, 238f, AtlasProjection.FRONT),
        MuscleGroup.SIDE_DELTS to AtlasAnchor(160f, 250f, AtlasProjection.FRONT),
        MuscleGroup.REAR_DELTS to AtlasAnchor(835f, 212f, AtlasProjection.BACK),
        MuscleGroup.REAR_DELTS_CAMEL to AtlasAnchor(835f, 212f, AtlasProjection.BACK),
        MuscleGroup.SHOULDERS to AtlasAnchor(170f, 238f, AtlasProjection.FRONT),
        MuscleGroup.BICEPS to AtlasAnchor(155f, 310f, AtlasProjection.FRONT),
        MuscleGroup.BRACHIALIS to AtlasAnchor(142f, 330f, AtlasProjection.FRONT),
        MuscleGroup.TRICEPS to AtlasAnchor(808f, 305f, AtlasProjection.BACK),
        MuscleGroup.FOREARMS to AtlasAnchor(132f, 415f, AtlasProjection.FRONT),
        MuscleGroup.TRAPS to AtlasAnchor(960f, 210f, AtlasProjection.BACK),
        MuscleGroup.TRAPS_UPPER to AtlasAnchor(937f, 162f, AtlasProjection.BACK),
        MuscleGroup.TRAPS_MID to AtlasAnchor(960f, 235f, AtlasProjection.BACK),
        MuscleGroup.TRAPS_LOWER to AtlasAnchor(960f, 295f, AtlasProjection.BACK),
        MuscleGroup.RHOMBOIDS to AtlasAnchor(960f, 260f, AtlasProjection.BACK),
        MuscleGroup.LATS to AtlasAnchor(895f, 335f, AtlasProjection.BACK),
        MuscleGroup.LOWERBACK to AtlasAnchor(960f, 425f, AtlasProjection.BACK),
        MuscleGroup.ABS to AtlasAnchor(307f, 410f, AtlasProjection.FRONT),
        MuscleGroup.OBLIQUES to AtlasAnchor(240f, 420f, AtlasProjection.FRONT),
        MuscleGroup.GLUTES to AtlasAnchor(905f, 575f, AtlasProjection.BACK),
        MuscleGroup.QUADS to AtlasAnchor(250f, 760f, AtlasProjection.FRONT),
        MuscleGroup.QUADS_RECTUS to AtlasAnchor(245f, 755f, AtlasProjection.FRONT),
        MuscleGroup.QUADS_LATERALIS to AtlasAnchor(212f, 765f, AtlasProjection.FRONT),
        MuscleGroup.QUADS_MEDIALIS to AtlasAnchor(268f, 825f, AtlasProjection.FRONT),
        MuscleGroup.HAMSTRINGS to AtlasAnchor(895f, 760f, AtlasProjection.BACK),
        MuscleGroup.CALVES to AtlasAnchor(900f, 965f, AtlasProjection.BACK),
        MuscleGroup.TIBIALIS to AtlasAnchor(245f, 975f, AtlasProjection.FRONT),
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun parseMappingJson(rawJson: String): AtlasMappingData =
        json.decodeFromString<AtlasMappingData>(rawJson)

    fun resolveRegionForCoordinates(
        x: Int,
        y: Int,
        maskRegionIds: IntArray,
        width: Int,
        height: Int,
        mappingData: AtlasMappingData,
    ): AtlasRegion? {
        if (x !in 0 until width || y !in 0 until height) return null
        val index = y * width + x
        if (index !in maskRegionIds.indices) return null
        val regionId = maskRegionIds[index]
        if (regionId == 0 || regionId in IGNORED_HEAD_NECK_IDS) return null
        val region = mappingData.regions.firstOrNull { it.id == regionId } ?: return null
        val assigned = region.assignedMuscle
        if (assigned.isNullOrBlank() || assigned == "background") return null
        return region
    }

    fun resolveMuscleFromRegion(region: AtlasRegion?): MuscleGroup? {
        val raw = region?.assignedMuscle ?: return null
        if (raw == "background") return null
        return MuscleGroup.fromRaw(raw) ?: MuscleNormalizer.normalizeMuscleKeyPure(raw)
    }

    fun resolveAnchorForMuscle(
        muscle: MuscleGroup,
        mappingData: AtlasMappingData?,
        tappedCenterX: Int? = null,
        tappedCenterY: Int? = null,
    ): AtlasAnchor {
        if (tappedCenterX != null && tappedCenterY != null) {
            val splitX = (mappingData?.width ?: ATLAS_WIDTH) / 2
            return AtlasAnchor(
                x = tappedCenterX.toFloat(),
                y = tappedCenterY.toFloat(),
                projection = if (tappedCenterX <= splitX) AtlasProjection.FRONT else AtlasProjection.BACK,
            )
        }

        val matchingRegion = mappingData?.regions?.firstOrNull { reg ->
            reg.center != null && resolveMuscleFromRegion(reg) == muscle
        }
        val center = matchingRegion?.center
        if (center != null) {
            val splitX = (mappingData.width) / 2
            return AtlasAnchor(
                x = center.x.toFloat(),
                y = center.y.toFloat(),
                projection = if (center.x <= splitX) AtlasProjection.FRONT else AtlasProjection.BACK,
            )
        }

        return MUSCLE_DEFAULT_ANCHORS[muscle]
            ?: AtlasAnchor(x = 307f, y = 410f, projection = AtlasProjection.FRONT)
    }
}
