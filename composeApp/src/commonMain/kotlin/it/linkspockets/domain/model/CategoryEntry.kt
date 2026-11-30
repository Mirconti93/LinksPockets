package it.linkspockets.domain.model

/** Stable keys persisted in SQLite; presentation owns their visual representation. */
enum class CategoryColor {
    GRAY, RED, ORANGE, YELLOW, GREEN, TEAL, BLUE, PURPLE;

    companion object {
        fun fromStorage(value: String?): CategoryColor = entries.firstOrNull { it.name == value } ?: GRAY
    }
}

data class CategoryEntry(val name: String, val color: CategoryColor = CategoryColor.GRAY)
