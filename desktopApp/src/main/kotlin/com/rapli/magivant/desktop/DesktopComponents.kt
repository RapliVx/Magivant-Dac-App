package com.rapli.magivant.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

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
