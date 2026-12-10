package it.linkspockets.presentation.link

import it.linkspockets.domain.model.LinkEntry

sealed interface LinkIntent {
    data class SearchChanged(val value: String) : LinkIntent
    data class FilterByCategory(val category: String) : LinkIntent
    data object ShowCategoryFilter : LinkIntent
    data class ToggleFilterCategory(val category: String) : LinkIntent
    data object ApplyCategoryFilter : LinkIntent
    data object DismissCategoryFilter : LinkIntent
    data object ClearCategoryFilterDraft : LinkIntent
    data object ClearSearchAndFilters : LinkIntent
    data object RetryLoad : LinkIntent
    data object ShowAddForm : LinkIntent
    data class EditLink(val link: LinkEntry) : LinkIntent
    data object DismissAddForm : LinkIntent
    data class NameChanged(val value: String) : LinkIntent
    data class UrlChanged(val value: String) : LinkIntent
    data class ChannelChanged(val value: String) : LinkIntent
    data class CategoryChanged(val value: String) : LinkIntent
    data class IsChannelChanged(val value: Boolean) : LinkIntent
    data class OnlyChannelsFilterChanged(val value: Boolean) : LinkIntent
    data object SaveLink : LinkIntent
    data class RequestDeletion(val link: LinkEntry) : LinkIntent
    data object DismissDeletion : LinkIntent
    data object ConfirmDeletion : LinkIntent
    data class CopyLink(val link: LinkEntry) : LinkIntent
    data class OpenLink(val link: LinkEntry) : LinkIntent
    data object OpenLinkFailed : LinkIntent
}
