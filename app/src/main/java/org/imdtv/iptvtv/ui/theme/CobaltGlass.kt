package org.imdtv.iptvtv.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/** How strong Cobalt Glass's tint is: a programme is 1. */
internal const val COBALT_CHANNEL = 1.6f
internal const val COBALT_CHANNEL_ON_ROW = 2.5f
internal const val COBALT_PAST = .5f
internal const val COBALT_EMPTY = .6f

/** Cobalt Glass's highlight: the theme's focus colour, darker to the right. */
internal fun ThemeColors.cobaltHighlight() = Brush.horizontalGradient(listOf(focus, lerp(focus, Color.Black, .32f)))

/**
 * Cobalt Glass's frosted tile: see-through, tinted, barely lit from the top, with a thin edge; filled with the highlight when [selected].
 * No real blur (too dear on a TV box) and no clipping, so a grid full of tiles needs no extra layers.
 */
internal fun Modifier.cobaltGlass(colors: ThemeColors, shape: Shape, selected: Boolean = false, strength: Float = 1f): Modifier {
    if (selected) return background(colors.cobaltHighlight(), shape).border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .55f), Color.White.copy(alpha = .03f))), shape)
    fun tint(alpha: Float) = colors.cellDim.copy(alpha = alpha * strength)
    return background(Brush.verticalGradient(listOf(tint(.15f), tint(.11f))), shape).border(1.dp, Brush.verticalGradient(listOf(tint(.22f), tint(.10f))), shape)
}
