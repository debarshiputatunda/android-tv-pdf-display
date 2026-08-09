package com.debarshiputatunda.tvpdfdisplay.ui.orientation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

@Composable
fun RotatedDisplaySurface(
    degrees: Float,
    swapConstraints: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        require(measurables.size == 1) {
            "RotatedDisplaySurface requires exactly one root child"
        }
        val childConstraints = if (swapConstraints) constraints.swapped() else constraints
        val placeable = measurables.single().measure(childConstraints)
        val naturalWidth = if (swapConstraints) placeable.height else placeable.width
        val naturalHeight = if (swapConstraints) placeable.width else placeable.height
        val width = naturalWidth.coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = naturalHeight.coerceIn(constraints.minHeight, constraints.maxHeight)

        layout(width, height) {
            val x = (width - placeable.width) / 2
            val y = (height - placeable.height) / 2
            placeable.placeWithLayer(
                x = x,
                y = y,
                layerBlock = { this.rotationZ = degrees },
            )
        }
    }
}

private fun Constraints.swapped(): Constraints = Constraints(
    minWidth = minHeight,
    maxWidth = maxHeight,
    minHeight = minWidth,
    maxHeight = maxWidth,
)
