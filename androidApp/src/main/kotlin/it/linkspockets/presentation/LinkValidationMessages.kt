package it.linkspockets.presentation

import androidx.annotation.StringRes
import it.linkspockets.R
import it.linkspockets.domain.model.LinkValidationError

@StringRes
internal fun LinkValidationError.toMessage(): Int = when (this) {
    LinkValidationError.EMPTY_NAME -> R.string.error_empty_name
    LinkValidationError.INVALID_URL -> R.string.error_invalid_url
    LinkValidationError.EMPTY_CATEGORY -> R.string.error_empty_category
}
