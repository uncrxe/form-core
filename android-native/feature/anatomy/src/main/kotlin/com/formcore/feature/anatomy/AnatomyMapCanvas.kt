package com.formcore.feature.anatomy

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AnatomyMapCanvas(
    viewMode: AnatomyAtlasViewMode,
    effectivePercentByRawKey: Map<String, Int>,
    selectedMuscleData: AnatomyMuscleItemUi?,
    activeAnchor: AtlasAnchor?,
    isMotionReduced: Boolean,
    onAssetsReady: (AtlasMappingData) -> Unit,
    onRegionTapped: (region: AtlasRegion?, mappingData: AtlasMappingData?, clickX: Int, clickY: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = FormTheme.colors
    val textMeasurer = rememberTextMeasurer()

    var loadedAssets by remember { mutableStateOf<LoadedAtlasAssets?>(null) }
    var highlightBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val loaded = AnatomyAtlasAssetLoader.loadAssets(context)
            loadedAssets = loaded
            onAssetsReady(loaded.mappingData)
        } catch (t: Throwable) {
            loadError = t.message ?: "Не удалось загрузить атлас мышц"
        }
    }

    LaunchedEffect(loadedAssets, effectivePercentByRawKey) {
        val assets = loadedAssets ?: return@LaunchedEffect
        highlightBitmap = AnatomyAtlasAssetLoader.buildHighlightOverlayBitmap(
            assets = assets,
            effectivePercentByRawKey = effectivePercentByRawKey,
        )
    }

    val overlayAlpha by animateFloatAsState(
        targetValue = if (highlightBitmap != null) 1f else 0f,
        animationSpec = if (isMotionReduced) {
            FormMotion.enterTween(0)
        } else {
            FormMotion.enterTween(FormMotion.DURATION_NORMAL_MS)
        },
        label = "atlasOverlayAlpha",
    )

    val cropX: Int
    val cropY = 0
    val cropWidth: Int
    val cropHeight: Int
    val fullW = loadedAssets?.width ?: AnatomyAtlasGeometry.ATLAS_WIDTH
    val fullH = loadedAssets?.height ?: AnatomyAtlasGeometry.ATLAS_HEIGHT
    val splitX = fullW / 2

    when (viewMode) {
        AnatomyAtlasViewMode.DUAL -> {
            cropX = 0
            cropWidth = fullW
            cropHeight = fullH
        }
        AnatomyAtlasViewMode.FRONT -> {
            cropX = 0
            cropWidth = splitX
            cropHeight = fullH
        }
        AnatomyAtlasViewMode.BACK -> {
            cropX = splitX
            cropWidth = fullW - splitX
            cropHeight = fullH
        }
    }

    val aspectRatio = cropWidth.toFloat() / cropHeight.toFloat().coerceAtLeast(1f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0A1012)),
            contentAlignment = Alignment.Center,
        ) {
            if (loadError != null) {
                Text(
                    text = loadError.orEmpty(),
                    color = colors.danger,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(24.dp),
                )
            } else if (loadedAssets == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        color = colors.mintPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = "Загрузка анатомического атласа...",
                        color = colors.mintPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            } else {
                val assets = loadedAssets!!

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(assets, viewMode) {
                                detectTapGestures { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val atlasX = (cropX + (offset.x / w) * cropWidth)
                                        .toInt()
                                        .coerceIn(0, assets.width - 1)
                                    val atlasY = (cropY + (offset.y / h) * cropHeight)
                                        .toInt()
                                        .coerceIn(0, assets.height - 1)
                                    val region = AnatomyAtlasGeometry.resolveRegionForCoordinates(
                                        x = atlasX,
                                        y = atlasY,
                                        maskRegionIds = assets.maskRegionIds,
                                        width = assets.width,
                                        height = assets.height,
                                        mappingData = assets.mappingData,
                                    )
                                    onRegionTapped(region, assets.mappingData, atlasX, atlasY)
                                }
                            },
                    ) {
                        val dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                        val srcOffset = IntOffset(cropX, cropY)
                        val srcSize = IntSize(cropWidth, cropHeight)

                        drawImage(
                            image = assets.masterBitmap,
                            srcOffset = srcOffset,
                            srcSize = srcSize,
                            dstOffset = IntOffset.Zero,
                            dstSize = dstSize,
                            filterQuality = FilterQuality.High,
                        )

                        highlightBitmap?.let { overlay ->
                            drawImage(
                                image = overlay,
                                srcOffset = srcOffset,
                                srcSize = srcSize,
                                dstOffset = IntOffset.Zero,
                                dstSize = dstSize,
                                alpha = overlayAlpha,
                                filterQuality = FilterQuality.High,
                            )
                        }

                        // Render selected muscle pointer, leader line & callout card
                        val selected = selectedMuscleData
                        val anchor = activeAnchor
                        val isAnchorVisible = anchor != null && when (viewMode) {
                            AnatomyAtlasViewMode.DUAL -> true
                            AnatomyAtlasViewMode.FRONT -> anchor.projection == AtlasProjection.FRONT
                            AnatomyAtlasViewMode.BACK -> anchor.projection == AtlasProjection.BACK
                        }

                        if (selected != null && anchor != null && isAnchorVisible) {
                            val scaleX = size.width / cropWidth.toFloat()
                            val scaleY = size.height / cropHeight.toFloat()
                            val ax = (anchor.x - cropX) * scaleX
                            val ay = (anchor.y - cropY) * scaleY
                            val mintColor = Color(0xFF58C995)

                            // Soft halo + dashed outer ring + solid anchor dot
                            drawCircle(
                                color = mintColor.copy(alpha = 0.22f),
                                radius = 16.dp.toPx(),
                                center = Offset(ax, ay),
                            )
                            drawCircle(
                                color = mintColor.copy(alpha = 0.95f),
                                radius = 9.dp.toPx(),
                                center = Offset(ax, ay),
                                style = Stroke(
                                    width = 1.8.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                                ),
                            )
                            drawCircle(
                                color = mintColor,
                                radius = 4.dp.toPx(),
                                center = Offset(ax, ay),
                            )

                            val calloutWidthPx = min(size.width * 0.46f, 185.dp.toPx())
                            val calloutHeightPx = 46.dp.toPx()
                            val edgeMargin = 8.dp.toPx()
                            val calloutY = (ay - calloutHeightPx * 0.5f)
                                .coerceIn(edgeMargin, size.height - calloutHeightPx - edgeMargin)

                            val isLeftSide = if (viewMode == AnatomyAtlasViewMode.DUAL) {
                                anchor.projection == AtlasProjection.FRONT
                            } else {
                                ax > size.width * 0.5f
                            }

                            val calloutX: Float
                            val lineStartX: Float
                            val elbowX: Float
                            val lineStartY = calloutY + calloutHeightPx * 0.5f

                            if (isLeftSide) {
                                calloutX = edgeMargin
                                lineStartX = calloutX + calloutWidthPx
                                elbowX = min(ax - 12.dp.toPx(), max(lineStartX + 10.dp.toPx(), ax * 0.72f))
                            } else {
                                calloutX = size.width - calloutWidthPx - edgeMargin
                                lineStartX = calloutX
                                elbowX = max(ax + 12.dp.toPx(), min(lineStartX - 10.dp.toPx(), ax + (size.width - ax) * 0.28f))
                            }

                            val leaderPath = Path().apply {
                                moveTo(lineStartX, lineStartY)
                                lineTo(elbowX, lineStartY)
                                lineTo(ax, ay)
                            }
                            drawPath(
                                path = leaderPath,
                                color = mintColor,
                                style = Stroke(
                                    width = 1.8.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )

                            // Arrowhead at (ax, ay)
                            val angle = atan2(ay - lineStartY, ax - elbowX)
                            val arrowLen = 7.dp.toPx()
                            val arrowSpread = 0.45f
                            val arrowPath = Path().apply {
                                moveTo(ax, ay)
                                lineTo(
                                    ax - arrowLen * cos(angle - arrowSpread),
                                    ay - arrowLen * sin(angle - arrowSpread),
                                )
                                lineTo(
                                    ax - arrowLen * cos(angle + arrowSpread),
                                    ay - arrowLen * sin(angle + arrowSpread),
                                )
                                close()
                            }
                            drawPath(path = arrowPath, color = mintColor)

                            // Callout box
                            drawRoundRect(
                                color = Color(0xEB0A1814),
                                topLeft = Offset(calloutX, calloutY),
                                size = Size(calloutWidthPx, calloutHeightPx),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                            )
                            drawRoundRect(
                                color = mintColor,
                                topLeft = Offset(calloutX, calloutY),
                                size = Size(calloutWidthPx, calloutHeightPx),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                style = Stroke(width = 1.4.dp.toPx()),
                            )

                            val padH = 9.dp.toPx()
                            val titleLayout = textMeasurer.measure(
                                text = selected.nameRu,
                                style = TextStyle(
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 1,
                                constraints = Constraints(maxWidth = (calloutWidthPx - padH * 2).toInt().coerceAtLeast(10)),
                            )
                            drawText(
                                textLayoutResult = titleLayout,
                                topLeft = Offset(calloutX + padH, calloutY + 6.dp.toPx()),
                            )

                            val subLayout = textMeasurer.measure(
                                text = "${selected.percent}% • ${selected.displayStatus}",
                                style = TextStyle(
                                    color = mintColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 1,
                                constraints = Constraints(maxWidth = (calloutWidthPx - padH * 2).toInt().coerceAtLeast(10)),
                            )
                            drawText(
                                textLayoutResult = subLayout,
                                topLeft = Offset(calloutX + padH, calloutY + 24.dp.toPx()),
                            )
                        }
                    }

                    // Corner orientation labels
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = if (viewMode == AnatomyAtlasViewMode.DUAL) {
                            Arrangement.SpaceBetween
                        } else {
                            Arrangement.Start
                        },
                    ) {
                        if (viewMode == AnatomyAtlasViewMode.DUAL || viewMode == AnatomyAtlasViewMode.FRONT) {
                            ProjectionBadge("СПЕРЕДИ")
                        }
                        if (viewMode == AnatomyAtlasViewMode.DUAL || viewMode == AnatomyAtlasViewMode.BACK) {
                            ProjectionBadge("СЗАДИ")
                        }
                    }
                }
            }
        }

        // Intensity Legend Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "0%",
                color = colors.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF1A2528),
                                Color(0xFF4B7862),
                                Color(0xFF58C995),
                                Color(0xFF2CE89B),
                                Color(0xFF00FFA3),
                            ),
                        ),
                    ),
            )
            Text(
                text = "100%+",
                color = Color(0xFF00FFA3),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ProjectionBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xB3080D0E))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = Color(0xFF9AA3A5),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
        )
    }
}
