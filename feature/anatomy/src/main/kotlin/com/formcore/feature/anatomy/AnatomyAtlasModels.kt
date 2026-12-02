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
        MuscleGroup.FRONT_DELTS to AtlasAnchor(159f, 267f, AtlasProjection.FRONT),
        MuscleGroup.SIDE_DELTS to AtlasAnchor(124f, 275f, AtlasProjection.FRONT),
        MuscleGroup.REAR_DELTS to AtlasAnchor(826f, 244f, AtlasProjection.BACK),
        MuscleGroup.REAR_DELTS_CAMEL to AtlasAnchor(826f, 244f, AtlasProjection.BACK),
        MuscleGroup.SHOULDERS to AtlasAnchor(124f, 275f, AtlasProjection.FRONT),
        MuscleGroup.BICEPS to AtlasAnchor(155f, 310f, AtlasProjection.FRONT),
        MuscleGroup.BRACHIALIS to AtlasAnchor(142f, 330f, AtlasProjection.FRONT),
        MuscleGroup.TRICEPS to AtlasAnchor(808f, 305f, AtlasProjection.BACK),
        MuscleGroup.FOREARMS to AtlasAnchor(132f, 415f, AtlasProjection.FRONT),
        MuscleGroup.TRAPS to AtlasAnchor(960f, 210f, AtlasProjection.BACK),
        MuscleGroup.TRAPS_UPPER to AtlasAnchor(1001f, 253f, AtlasProjection.BACK),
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

    data class AtlasCalloutLayout(
        val anchorCanvasX: Float,
        val anchorCanvasY: Float,
        val calloutX: Float,
        val calloutY: Float,
        val lineStartX: Float,
        val lineStartY: Float,
        val elbowX: Float,
    )

    fun computeCalloutLayout(
        anchor: AtlasAnchor,
        viewMode: AnatomyAtlasViewMode,
        cropX: Int,
        cropY: Int,
        cropWidth: Int,
        cropHeight: Int,
        canvasWidth: Float,
        canvasHeight: Float,
        calloutWidthPx: Float,
        calloutHeightPx: Float,
        edgeMarginPx: Float,
        elbowClearancePx: Float,
    ): AtlasCalloutLayout {
        val safeCropW = cropWidth.toFloat().coerceAtLeast(1f)
        val safeCropH = cropHeight.toFloat().coerceAtLeast(1f)
        val scaleX = canvasWidth / safeCropW
        val scaleY = canvasHeight / safeCropH
        val ax = (anchor.x - cropX) * scaleX
        val ay = (anchor.y - cropY) * scaleY

        // Upper body targets (delts, upper traps, upper chest): place callout in the open upper margin
        // beside the head so shoulder/trapezius masks stay completely visible.
        if (anchor.y < 390f) {
            val topY = (86f - cropY) * scaleY
            val calloutY = topY.coerceIn(edgeMarginPx, (canvasHeight - calloutHeightPx - edgeMarginPx).coerceAtLeast(edgeMarginPx))
            val lineStartY = calloutY + calloutHeightPx * 0.5f

            val calloutX: Float
            val lineStartX: Float
            when (viewMode) {
                AnatomyAtlasViewMode.DUAL -> {
                    val splitX = FRONT_BACK_SPLIT_X.toFloat()
                    if (anchor.x <= splitX) {
                        if (anchor.x <= 308f) {
                            calloutX = edgeMarginPx
                            lineStartX = calloutX + calloutWidthPx
                        } else {
                            val frontEdge = splitX * scaleX
                            calloutX = (frontEdge - calloutWidthPx - edgeMarginPx).coerceAtLeast(376f * scaleX)
                            lineStartX = calloutX
                        }
                    } else {
                        if (anchor.x <= 964f) {
                            calloutX = splitX * scaleX + edgeMarginPx
                            lineStartX = calloutX + calloutWidthPx
                        } else {
                            calloutX = (canvasWidth - calloutWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                            lineStartX = calloutX
                        }
                    }
                }
                AnatomyAtlasViewMode.FRONT, AnatomyAtlasViewMode.BACK -> {
                    if (ax <= canvasWidth * 0.5f) {
                        calloutX = (canvasWidth - calloutWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                        lineStartX = calloutX
                    } else {
                        calloutX = edgeMarginPx
                        lineStartX = calloutX + calloutWidthPx
                    }
                }
            }

            val elbowX = if (lineStartX < ax) {
                minOf(ax - elbowClearancePx, (lineStartX + ax) * 0.5f)
            } else {
                maxOf(ax + elbowClearancePx, (lineStartX + ax) * 0.5f)
            }

            return AtlasCalloutLayout(
                anchorCanvasX = ax,
                anchorCanvasY = ay,
                calloutX = calloutX,
                calloutY = calloutY,
                lineStartX = lineStartX,
                lineStartY = lineStartY,
                elbowX = elbowX,
            )
        }

        val calloutY = (ay - calloutHeightPx * 0.5f)
            .coerceIn(edgeMarginPx, (canvasHeight - calloutHeightPx - edgeMarginPx).coerceAtLeast(edgeMarginPx))
        val isLeftSide = if (viewMode == AnatomyAtlasViewMode.DUAL) {
            anchor.projection == AtlasProjection.FRONT
        } else {
            ax > canvasWidth * 0.5f
        }

        val calloutX: Float
        val lineStartX: Float
        val elbowX: Float
        val lineStartY = calloutY + calloutHeightPx * 0.5f

        if (isLeftSide) {
            calloutX = edgeMarginPx
            lineStartX = calloutX + calloutWidthPx
            elbowX = minOf(ax - elbowClearancePx, maxOf(lineStartX + elbowClearancePx, ax * 0.72f))
        } else {
            calloutX = (canvasWidth - calloutWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
            lineStartX = calloutX
            elbowX = maxOf(ax + elbowClearancePx, minOf(lineStartX - elbowClearancePx, ax + (canvasWidth - ax) * 0.28f))
        }

        return AtlasCalloutLayout(
            anchorCanvasX = ax,
            anchorCanvasY = ay,
            calloutX = calloutX,
            calloutY = calloutY,
            lineStartX = lineStartX,
            lineStartY = lineStartY,
            elbowX = elbowX,
        )
    }
}
