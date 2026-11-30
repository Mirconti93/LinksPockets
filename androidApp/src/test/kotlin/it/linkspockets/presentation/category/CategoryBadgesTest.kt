package it.linkspockets.presentation.category

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import it.linkspockets.domain.model.CategoryColor
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CategoryBadgesTest {
    @Test
    fun textUsesWhiteOnDarkAndBlackOnLightBackgrounds() {
        assertEquals(Color.White, categoryBadgeTextColor(Color.Black))
        assertEquals(Color.Black, categoryBadgeTextColor(Color.White))
        assertEquals(Color.Black, categoryBadgeTextColor(Color.Yellow))
        assertEquals(Color.White, categoryBadgeTextColor(Color.Blue))
    }

    @Test
    fun textMaintainsAccessibleContrastAcrossLuminanceRange() {
        for (shade in 0..255) {
            val background = Color(shade, shade, shade)
            val foreground = categoryBadgeTextColor(background)
            val high = max(background.luminance(), foreground.luminance())
            val low = min(background.luminance(), foreground.luminance())
            assertTrue((high + 0.05f) / (low + 0.05f) >= 4.5f, "Insufficient contrast at shade $shade")
        }
    }

    @Test
    fun everyPredefinedColorHasItsOwnColorAndLabelResources() {
        val palette = CategoryColor.entries
        assertEquals(palette.size, palette.map { it.colorResource }.toSet().size)
        assertEquals(palette.size, palette.map { it.labelResource }.toSet().size)
    }
}
