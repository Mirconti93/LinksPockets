package it.linkspockets.presentation.link

import androidx.annotation.StringRes
import it.linkspockets.domain.model.LinkDraft
import it.linkspockets.domain.model.LinkEntry

data class LinkState(
    val links: List<LinkEntry> = emptyList(),
    val isLoading: Boolean = true,
    val hasLoadError: Boolean = false,
    val form: LinkFormState? = null,
    val pendingDeletion: LinkEntry? = null,
    val isDeleting: Boolean = false,
    val searchQuery: String = "",
    val selectedCategories: Set<String> = emptySet(),
    val categoryFilterDraft: Set<String>? = null,
    val onlyChannels: Boolean = false,
    val onlyChannelsFilterDraft: Boolean = false,
) {
    val channels: List<LinkEntry> get() = links.filter { it.isCanale }.sortedBy { it.nome }

    val visibleLinks: List<LinkEntry>
        get() {
            val query = searchQuery.trim()
            return links.filter { link ->
                val matchesQuery = query.isEmpty() ||
                    link.nome.contains(query, ignoreCase = true) ||
                    link.url.contains(query, ignoreCase = true) ||
                    link.canale.contains(query, ignoreCase = true) ||
                    link.categorie.any { it.contains(query, ignoreCase = true) }
                val matchesCategories = selectedCategories.isEmpty() ||
                    link.categorie.any { it in selectedCategories }
                matchesQuery && matchesCategories && (!onlyChannels || link.isCanale)
            }
        }

    val availableCategories: List<String>
        get() = (links.flatMap { it.categorie } + selectedCategories + categoryFilterDraft.orEmpty())
            .distinct().sorted()
}

data class LinkFormState(
    val editingId: Long? = null,
    val draft: LinkDraft = LinkDraft(),
    val categoriesInput: String = "",
    val isSaving: Boolean = false,
    @param:StringRes val error: Int? = null,
)
