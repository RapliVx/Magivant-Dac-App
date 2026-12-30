package com.rapli.magivant.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

object DesktopMotion {
    fun <T> defaultSpatialSpec(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 380f)
    fun <T> fastSpatialSpec(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 800f)
    fun <T> slowSpatialSpec(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 200f)
    fun <T> defaultEffectsSpec(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 1600f)
    fun <T> fastEffectsSpec(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 3800f)
    fun <T> slowEffectsSpec(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 800f)
}

object DesktopConnectedShapes {
    val largeCorner = 20.dp
    val smallCorner = 4.dp
    val buttonInnerCorner = 6.dp
    val buttonSelectedCorner = 24.dp

    val singleShape = RoundedCornerShape(largeCorner)
    val topShape = RoundedCornerShape(
        topStart = largeCorner,
        topEnd = largeCorner,
        bottomStart = smallCorner,
        bottomEnd = smallCorner
    )
    val middleShape = RoundedCornerShape(smallCorner)
    val bottomShape = RoundedCornerShape(
        topStart = smallCorner,
        topEnd = smallCorner,
        bottomStart = largeCorner,
        bottomEnd = largeCorner
    )

    fun verticalItemShape(index: Int, count: Int): RoundedCornerShape = when {
        count <= 1 -> singleShape
        index == 0 -> topShape
        index == count - 1 -> bottomShape
        else -> middleShape
    }

    fun horizontalLeadingShape(selected: Boolean = false): RoundedCornerShape =
        if (selected) RoundedCornerShape(buttonSelectedCorner)
        else RoundedCornerShape(
            topStart = largeCorner,
            topEnd = buttonInnerCorner,
            bottomStart = largeCorner,
            bottomEnd = buttonInnerCorner
        )

    fun horizontalMiddleShape(selected: Boolean = false): RoundedCornerShape =
        if (selected) RoundedCornerShape(buttonSelectedCorner)
        else RoundedCornerShape(buttonInnerCorner)

    fun horizontalTrailingShape(selected: Boolean = false): RoundedCornerShape =
        if (selected) RoundedCornerShape(buttonSelectedCorner)
        else RoundedCornerShape(
            topStart = buttonInnerCorner,
            topEnd = largeCorner,
            bottomStart = buttonInnerCorner,
            bottomEnd = largeCorner
        )

    fun horizontalButtonShape(index: Int, count: Int, selected: Boolean = false): RoundedCornerShape = when {
        selected -> RoundedCornerShape(buttonSelectedCorner)
        count <= 1 -> singleShape
        index == 0 -> horizontalLeadingShape()
        index == count - 1 -> horizontalTrailingShape()
        else -> horizontalMiddleShape()
    }
}

@Composable
fun rememberAnimatedHorizontalButtonShape(
    index: Int,
    count: Int,
    selected: Boolean
): RoundedCornerShape {
    val large = DesktopConnectedShapes.largeCorner
    val inner = DesktopConnectedShapes.buttonInnerCorner
    val pill = DesktopConnectedShapes.buttonSelectedCorner
    val targetTopStart = when {
        selected -> pill
        count <= 1 || index == 0 -> large
        else -> inner
    }
    val targetTopEnd = when {
        selected -> pill
        count <= 1 || index == count - 1 -> large
        else -> inner
    }
    val targetBottomStart = targetTopStart
    val targetBottomEnd = targetTopEnd

    val spec = DesktopMotion.fastSpatialSpec<androidx.compose.ui.unit.Dp>()
    val topStart by animateDpAsState(targetTopStart, spec, label = "btnTopStart")
    val topEnd by animateDpAsState(targetTopEnd, spec, label = "btnTopEnd")
    val bottomStart by animateDpAsState(targetBottomStart, spec, label = "btnBottomStart")
    val bottomEnd by animateDpAsState(targetBottomEnd, spec, label = "btnBottomEnd")

    return RoundedCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomStart = bottomStart,
        bottomEnd = bottomEnd
    )
}

@Composable
fun DesktopSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPending: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isDragged by interactionSource.collectIsDraggedAsState()
    var visualValue by remember(valueRange) {
        mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive))
    }
    val spatialSpec = DesktopMotion.fastSpatialSpec<Float>()

    LaunchedEffect(value, isDragged, isPending, enabled, valueRange) {
        val target = value.coerceIn(valueRange.start, valueRange.endInclusive)
        if (!enabled) {
            visualValue = target
            return@LaunchedEffect
        }
        if (isDragged || isPending) return@LaunchedEffect
        if (abs(visualValue - target) < 0.001f) {
            visualValue = target
            return@LaunchedEffect
        }
        animate(visualValue, target, animationSpec = spatialSpec) { position, _ ->
            visualValue = position.coerceIn(valueRange.start, valueRange.endInclusive)
        }
        visualValue = target
    }

    Slider(
        value = visualValue.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = { next ->
            visualValue = next.coerceIn(valueRange.start, valueRange.endInclusive)
            onValueChange(visualValue)
        },
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
    )
}

@Composable
fun DesktopExpressiveList(
    modifier: Modifier = Modifier,
    title: String = "",
    containerColor: Color = if (LocalDesktopThemeMeta.current.isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    },
    fillItemHeight: Boolean = false,
    content: List<@Composable () -> Unit>
) {
    if (content.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        if (title.isNotEmpty()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
            )
        }
        Column(
            modifier = Modifier
                .then(if (fillItemHeight) Modifier.weight(1f) else Modifier)
                .clip(
                    if (content.size == 1) DesktopConnectedShapes.singleShape
                    else RoundedCornerShape(DesktopConnectedShapes.largeCorner)
                ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            content.forEachIndexed { index, itemContent ->
                val shape = DesktopConnectedShapes.verticalItemShape(index, content.size)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillItemHeight && content.size == 1) Modifier.fillMaxHeight() else Modifier)
                        .background(containerColor, shape)
                ) {
                    itemContent()
                }
            }
        }
    }
}

private data class LoadedDesktopBanner(
    val path: String?,
    val frames: List<DesktopBannerFrame>
)

@Composable
fun DesktopBannerCard(
    customBannerPath: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val initialBanner = remember(customBannerPath) {
        LoadedDesktopBanner(customBannerPath, peekCachedBannerFrames(customBannerPath).orEmpty())
    }
    val loadedBanner by produceState(initialValue = initialBanner, key1 = customBannerPath) {
        val cached = peekCachedBannerFrames(customBannerPath)
        if (!cached.isNullOrEmpty()) {
            value = LoadedDesktopBanner(customBannerPath, cached)
        } else {
            val loaded = loadBannerFrames(customBannerPath)
            value = LoadedDesktopBanner(customBannerPath, loaded)
        }
    }
    var frameIndex by remember(loadedBanner.path, loadedBanner.frames.size) { mutableIntStateOf(0) }

    LaunchedEffect(loadedBanner.frames) {
        val activeFrames = loadedBanner.frames
        if (activeFrames.size <= 1) return@LaunchedEffect
        while (true) {
            val currentDelay = activeFrames[frameIndex % activeFrames.size].delayMs.coerceAtLeast(20L)
            delay(currentDelay)
            frameIndex = (frameIndex + 1) % activeFrames.size
        }
    }

    val surfaceModifier = modifier.then(
        if (onClick != null) {
            Modifier.clickable(onClick = onClick).pointerHoverIcon(PointerIcon.Hand)
        } else {
            Modifier
        }
    )

    Surface(
        modifier = surfaceModifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        AnimatedContent(
            targetState = loadedBanner,
            transitionSpec = {
                fadeIn(DesktopMotion.slowEffectsSpec()) togetherWith fadeOut(DesktopMotion.fastEffectsSpec())
            },
            label = "desktopBannerTransition"
        ) { banner ->
            if (banner.frames.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Magivant DAC",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val activeFrame = banner.frames[frameIndex % banner.frames.size]
                Image(
                    bitmap = activeFrame.bitmap,
                    contentDescription = "Leteciel Magivant Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
