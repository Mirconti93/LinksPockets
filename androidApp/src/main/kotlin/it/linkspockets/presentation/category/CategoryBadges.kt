package it.linkspockets.presentation.category

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import it.linkspockets.domain.model.CategoryColor

/** Non-clickable badges: taps remain handled by the surrounding card. */
@Composable
fun CategoryBadges(names: List<String>, colors: Map<String, CategoryColor>) {
    if (names.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        names.forEach { name ->
            val background = colorResource((colors[name] ?: CategoryColor.GRAY).colorResource)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = background,
                contentColor = categoryBadgeTextColor(background),
            ) {
                Text(
                    text = name,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/** Choose the higher WCAG contrast ratio of black and white (at least 4.5:1). */
internal fun categoryBadgeTextColor(background: Color): Color {
    val luminance = background.luminance()
    val blackContrast = (luminance + 0.05f) / 0.05f
    val whiteContrast = 1.05f / (luminance + 0.05f)
    return if (blackContrast >= whiteContrast) Color.Black else Color.White
}
