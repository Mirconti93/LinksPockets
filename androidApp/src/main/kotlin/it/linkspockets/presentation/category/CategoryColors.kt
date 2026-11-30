package it.linkspockets.presentation.category

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import it.linkspockets.R
import it.linkspockets.domain.model.CategoryColor

@Composable
internal fun ColorSwatch(color: CategoryColor) {
    Box(Modifier.size(20.dp).background(colorResource(color.colorResource), CircleShape))
}

@get:ColorRes
internal val CategoryColor.colorResource: Int
    get() = when (this) {
        CategoryColor.GRAY -> R.color.category_gray
        CategoryColor.RED -> R.color.category_red
        CategoryColor.ORANGE -> R.color.category_orange
        CategoryColor.YELLOW -> R.color.category_yellow
        CategoryColor.GREEN -> R.color.category_green
        CategoryColor.TEAL -> R.color.category_teal
        CategoryColor.BLUE -> R.color.category_blue
        CategoryColor.PURPLE -> R.color.category_purple
    }

@get:StringRes
internal val CategoryColor.labelResource: Int
    get() = when (this) {
        CategoryColor.GRAY -> R.string.category_color_gray
        CategoryColor.RED -> R.string.category_color_red
        CategoryColor.ORANGE -> R.string.category_color_orange
        CategoryColor.YELLOW -> R.string.category_color_yellow
        CategoryColor.GREEN -> R.string.category_color_green
        CategoryColor.TEAL -> R.string.category_color_teal
        CategoryColor.BLUE -> R.string.category_color_blue
        CategoryColor.PURPLE -> R.string.category_color_purple
    }
