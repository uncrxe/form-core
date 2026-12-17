package com.formcore.feature.anatomy

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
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
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.ShimmerBox
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.rememberIsLifecycleStarted
import com.formcore.core.domain.MuscleStateTone
import com.formcore.core.model.MuscleRecoveryStage
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AnatomyMapCanvas(
    viewMode: AnatomyAtlasViewMode,
    effectiveTintArgbByRawKey: Map<String, Int>,
    selectedMuscleData: AnatomyMuscleItemUi?,
    activeAnchor: AtlasAnchor?,
    isMotionReduced: Boolean,
    onAssetsReady: (AtlasMappingData) -> Unit,
    onRegionTapped: (region: AtlasRegion?, mappingData: AtlasMappingData?, clickX: Int, clickY: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val isLifecycleStarted by rememberIsLifecycleStarted()
    val effectiveReduced = isMotionReduced || animationMode.isOff
    val textMeasurer = rememberTextMeasurer()

    var loadedAssets by remember { mutableStateOf<LoadedAtlasAssets?>(null) }
    var highlightBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var previousHighlightBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    val overlayCrossfade = remember { Animatable(1f) }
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

    LaunchedEffect(loadedAssets, effectiveTintArgbByRawKey) {
        val assets = loadedAssets ?: return@LaunchedEffect
        val nextBitmap = AnatomyAtlasAssetLoader.buildHighlightOverlayBitmap(
            assets = assets,
            effectiveTintArgbByRawKey = effectiveTintArgbByRawKey,
        )
        val current = highlightBitmap
        if (!effectiveReduced && current != null && nextBitmap != null) {
            previousHighlightBitmap = current
            highlightBitmap = nextBitmap
            overlayCrossfade.snapTo(0f)
            overlayCrossfade.animateTo(
                targetValue = 1f,
                animationSpec = FormMotion.enterTween(FormMotion.DURATION_NORMAL_MS),
            )
            previousHighlightBitmap = null
        } else {
            previousHighlightBitmap = null
            highlightBitmap = nextBitmap
            overlayCrossfade.snapTo(1f)
        }
    }

    val overlayAlphaState = animateFloatAsState(
        targetValue = if (highlightBitmap != null) 1f else 0f,
        animationSpec = if (effectiveReduced) {
            FormMotion.enterTween(0)
        } else {
            FormMotion.enterTween(FormMotion.DURATION_NORMAL_MS)
        },
        label = "atlasOverlayAlpha",
    )

    val haloPulseState: State<Float>? = if (
        animationMode.allowsFullMotion &&
        !isMotionReduced &&
        isLifecycleStarted &&
        selectedMuscleData != null &&
        activeAnchor != null
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "anatomyHaloPulse")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "haloPulse",
        )
    } else {
        null
    }

    val calloutProgress = remember { Animatable(if (effectiveReduced) 1f else 0f) }
    LaunchedEffect(selectedMuscleData?.key?.rawKey, activeAnchor, effectiveReduced) {
        if (selectedMuscleData != null && activeAnchor != null) {
            if (effectiveReduced) {
                calloutProgress.snapTo(1f)
            } else {
                calloutProgress.snapTo(0f)
                calloutProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = FormMotion.enterTween(durationMs = FormMotion.DURATION_NORMAL_MS),
                )
            }
        }
    }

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
                .background(colors.surfaceCard),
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
                        .height(280.dp)
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ShimmerBox(
                                modifier = Modifier.size(34.dp),
                                shape = RoundedCornerShape(17.dp),
                            )
                            ShimmerBox(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(104.dp),
                                shape = RoundedCornerShape(22.dp),
                            )
                            ShimmerBox(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(64.dp),
                                shape = RoundedCornerShape(16.dp),
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ShimmerBox(
                                modifier = Modifier.size(34.dp),
                                shape = RoundedCornerShape(17.dp),
                            )
                            ShimmerBox(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(104.dp),
                                shape = RoundedCornerShape(22.dp),
                            )
                            ShimmerBox(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(64.dp),
                                shape = RoundedCornerShape(16.dp),
                            )
                        }
                    }
                    Text(
                        text = "Загрузка анатомического атласа...",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            } else {
                val assets = loadedAssets!!

                AnimatedContent(
                    targetState = viewMode,
                    transitionSpec = { FormMotion.fadeThroughContentTransform(animationMode) },
                    label = "anatomyViewMode",
                ) { currentMode ->
                    val _mode = currentMode
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio),
                    ) {
                        val density = LocalDensity.current
                        val canvasWidthPx = constraints.maxWidth.toFloat()
                        val canvasHeightPx = constraints.maxHeight.toFloat()

                        val dashStrokeStyle = remember(density) {
                            with(density) {
                                Stroke(
                                    width = 1.8.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                                )
                            }
                        }
                        val leaderStrokeStyle = remember(density) {
                            with(density) {
                                Stroke(
                                    width = 1.8.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                )
                            }
                        }
                        val calloutBorderStroke = remember(density) {
                            with(density) { Stroke(width = 1.4.dp.toPx()) }
                        }
                        val leaderPath = remember { Path() }
                        val arrowPath = remember { Path() }

                        val preparedCallout = remember(
                            selectedMuscleData,
                            activeAnchor,
                            viewMode,
                            cropX,
                            cropY,
                            cropWidth,
                            cropHeight,
                            canvasWidthPx,
                            canvasHeightPx,
                            colors.textPrimary,
                            colors.mintPrimary,
                            colors.anatomy,
                            density,
                        ) {
                            val selected = selectedMuscleData ?: return@remember null
                            val anchor = activeAnchor ?: return@remember null
                            val isAnchorVisible = when (viewMode) {
                                AnatomyAtlasViewMode.DUAL -> true
                                AnatomyAtlasViewMode.FRONT -> anchor.projection == AtlasProjection.FRONT
                                AnatomyAtlasViewMode.BACK -> anchor.projection == AtlasProjection.BACK
                            }
                            if (!isAnchorVisible || canvasWidthPx <= 0f || canvasHeightPx <= 0f) {
                                return@remember null
                            }

                            val calloutWidthPx = with(density) {
                                if (viewMode == AnatomyAtlasViewMode.DUAL) {
                                    min(canvasWidthPx * 0.31f, 138.dp.toPx())
                                } else {
                                    min(canvasWidthPx * 0.44f, 175.dp.toPx())
                                }
                            }
                            val calloutHeightPx = with(density) { 42.dp.toPx() }
                            val edgeMargin = with(density) { 6.dp.toPx() }
                            val elbowClearance = with(density) { 10.dp.toPx() }
                            val padH = with(density) { 9.dp.toPx() }
                            val titleOffsetY = with(density) { 6.dp.toPx() }
                            val subOffsetY = with(density) { 24.dp.toPx() }
                            val maxTextWidth = (calloutWidthPx - padH * 2).toInt().coerceAtLeast(10)

                            val layout = AnatomyAtlasGeometry.computeCalloutLayout(
                                anchor = anchor,
                                viewMode = viewMode,
                                cropX = cropX,
                                cropY = cropY,
                                cropWidth = cropWidth,
                                cropHeight = cropHeight,
                                canvasWidth = canvasWidthPx,
                                canvasHeight = canvasHeightPx,
                                calloutWidthPx = calloutWidthPx,
                                calloutHeightPx = calloutHeightPx,
                                edgeMarginPx = edgeMargin,
                                elbowClearancePx = elbowClearance,
                            )

                            val calloutAccentColor = if (selected.stateTone == MuscleStateTone.NEUTRAL) {
                                colors.mintPrimary
                            } else {
                                colors.anatomy.badgeColorsFor(selected.stateTone).textColor
                            }
                            val subText = when (selected.recoveryStage) {
                                MuscleRecoveryStage.FATIGUED,
                                MuscleRecoveryStage.RECOVERING -> "${selected.recoveryTime} • ${selected.displayStatus}"
                                MuscleRecoveryStage.RECOVERED -> "${selected.percent}% • ${selected.displayStatus}"
                                MuscleRecoveryStage.UNTRAINED -> selected.displayStatus
                            }

                            val titleLayout = textMeasurer.measure(
                                text = selected.nameRu,
                                style = TextStyle(
                                    color = colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 1,
                                constraints = Constraints(maxWidth = maxTextWidth),
                            )
                            val subLayout = textMeasurer.measure(
                                text = subText,
                                style = TextStyle(
                                    color = calloutAccentColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 1,
                                constraints = Constraints(maxWidth = maxTextWidth),
                            )

                            PreparedCallout(
                                layout = layout,
                                accentColor = calloutAccentColor,
                                calloutWidthPx = calloutWidthPx,
                                calloutHeightPx = calloutHeightPx,
                                padH = padH,
                                titleOffsetY = titleOffsetY,
                                subOffsetY = subOffsetY,
                                titleLayout = titleLayout,
                                subLayout = subLayout,
                            )
                        }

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
                                filterQuality = FilterQuality.Low,
                            )

                            val crossfade = overlayCrossfade.value.coerceIn(0f, 1f)
                            previousHighlightBitmap?.let { prevOverlay ->
                                val prevAlpha = (1f - crossfade) * overlayAlphaState.value
                                if (prevAlpha > 0.01f) {
                                    drawImage(
                                        image = prevOverlay,
                                        srcOffset = srcOffset,
                                        srcSize = srcSize,
                                        dstOffset = IntOffset.Zero,
                                        dstSize = dstSize,
                                        alpha = prevAlpha,
                                        filterQuality = FilterQuality.Low,
                                    )
                                }
                            }

                            highlightBitmap?.let { overlay ->
                                val overlayAlpha = overlayAlphaState.value * crossfade
                                if (overlayAlpha > 0.01f) {
                                    drawImage(
                                        image = overlay,
                                        srcOffset = srcOffset,
                                        srcSize = srcSize,
                                        dstOffset = IntOffset.Zero,
                                        dstSize = dstSize,
                                        alpha = overlayAlpha,
                                        filterQuality = FilterQuality.Low,
                                    )
                                }
                            }

                            preparedCallout?.let { callout ->
                                val layout = callout.layout
                                val ax = layout.anchorCanvasX
                                val ay = layout.anchorCanvasY
                                val calloutX = layout.calloutX
                                val calloutY = layout.calloutY
                                val lineStartX = layout.lineStartX
                                val lineStartY = layout.lineStartY
                                val elbowX = layout.elbowX
                                val accentColor = callout.accentColor

                                val cProg = calloutProgress.value.coerceIn(0f, 1f)
                                val haloPulseProgress = haloPulseState?.value ?: 0.5f
                                val haloRadius = (14.dp + (haloPulseProgress * 4f).dp).toPx()
                                val haloAlpha = 0.16f + haloPulseProgress * 0.14f
                                drawCircle(
                                    color = accentColor.copy(alpha = haloAlpha),
                                    radius = haloRadius,
                                    center = Offset(ax, ay),
                                )
                                drawCircle(
                                    color = accentColor.copy(alpha = 0.95f),
                                    radius = 9.dp.toPx(),
                                    center = Offset(ax, ay),
                                    style = dashStrokeStyle,
                                )
                                drawCircle(
                                    color = accentColor,
                                    radius = 4.dp.toPx(),
                                    center = Offset(ax, ay),
                                )

                                if (cProg > 0.01f) {
                                    leaderPath.reset()
                                    leaderPath.moveTo(lineStartX, lineStartY)
                                    leaderPath.lineTo(elbowX, lineStartY)
                                    leaderPath.lineTo(ax, ay)
                                    drawPath(
                                        path = leaderPath,
                                        color = accentColor.copy(alpha = cProg),
                                        style = leaderStrokeStyle,
                                    )

                                    val angle = atan2(ay - lineStartY, ax - elbowX)
                                    val arrowLen = 7.dp.toPx()
                                    val arrowSpread = 0.45f
                                    arrowPath.reset()
                                    arrowPath.moveTo(ax, ay)
                                    arrowPath.lineTo(
                                        ax - arrowLen * cos(angle - arrowSpread),
                                        ay - arrowLen * sin(angle - arrowSpread),
                                    )
                                    arrowPath.lineTo(
                                        ax - arrowLen * cos(angle + arrowSpread),
                                        ay - arrowLen * sin(angle + arrowSpread),
                                    )
                                    arrowPath.close()
                                    drawPath(path = arrowPath, color = accentColor.copy(alpha = cProg))

                                    val calloutRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                    drawRoundRect(
                                        color = colors.surfaceElevated.copy(alpha = 0.94f * cProg),
                                        topLeft = Offset(calloutX, calloutY),
                                        size = Size(callout.calloutWidthPx, callout.calloutHeightPx),
                                        cornerRadius = calloutRadius,
                                    )
                                    drawRoundRect(
                                        color = accentColor.copy(alpha = cProg),
                                        topLeft = Offset(calloutX, calloutY),
                                        size = Size(callout.calloutWidthPx, callout.calloutHeightPx),
                                        cornerRadius = calloutRadius,
                                        style = calloutBorderStroke,
                                    )

                                    drawText(
                                        textLayoutResult = callout.titleLayout,
                                        color = colors.textPrimary,
                                        topLeft = Offset(calloutX + callout.padH, calloutY + callout.titleOffsetY),
                                        alpha = cProg,
                                    )
                                    drawText(
                                        textLayoutResult = callout.subLayout,
                                        color = accentColor,
                                        topLeft = Offset(calloutX + callout.padH, calloutY + callout.subOffsetY),
                                        alpha = cProg,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recovery Legend Bar (matches map tint scale: Fatigued -> Recovering -> Ready)
        val fatiguedLabelColor = colors.anatomy.badgeColorsFor(MuscleStateTone.DANGER).textColor
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Утомлена",
                color = fatiguedLabelColor,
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
                            colors = colors.anatomy.legendGradientColors,
                        ),
                    ),
            )
            Text(
                text = "Готова",
                color = colors.anatomy.legendMaxLabelColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private data class PreparedCallout(
    val layout: AnatomyAtlasGeometry.AtlasCalloutLayout,
    val accentColor: androidx.compose.ui.graphics.Color,
    val calloutWidthPx: Float,
    val calloutHeightPx: Float,
    val padH: Float,
    val titleOffsetY: Float,
    val subOffsetY: Float,
    val titleLayout: TextLayoutResult,
    val subLayout: TextLayoutResult,
)
