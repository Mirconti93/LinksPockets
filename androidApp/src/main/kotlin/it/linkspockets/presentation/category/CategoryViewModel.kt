package it.linkspockets.presentation.category

import androidx.annotation.StringRes
import it.linkspockets.R
import androidx.lifecycle.viewModelScope
import it.linkspockets.domain.model.CategoryColor
import it.linkspockets.domain.model.CategoryEntry
import it.linkspockets.domain.usecase.SetCategoryColorUseCase
import it.linkspockets.domain.usecase.AddCategoryUseCase
import it.linkspockets.domain.usecase.CategoryAlreadyExistsException
import it.linkspockets.domain.usecase.ObserveCategoriesUseCase
import it.linkspockets.presentation.BaseViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class CategoryState(
    val categories: List<CategoryEntry> = emptyList(),
    val isLoading: Boolean = true,
    val hasLoadError: Boolean = false,
    val form: CategoryFormState? = null,
)

data class CategoryFormState(
    val name: String = "",
    val color: CategoryColor = CategoryColor.GRAY,
    val isEditing: Boolean = false,
    val isSaving: Boolean = false,
    @param:StringRes val error: Int? = null,
)

sealed interface CategoryIntent {
    data object RetryLoad : CategoryIntent
    data object ShowForm : CategoryIntent
    data object DismissForm : CategoryIntent
    data class NameChanged(val value: String) : CategoryIntent
    data class EditColor(val category: CategoryEntry) : CategoryIntent
    data class ColorChanged(val color: CategoryColor) : CategoryIntent
    data object Save : CategoryIntent
}

class CategoryViewModel(
    private val observeCategories: ObserveCategoriesUseCase,
    private val addCategory: AddCategoryUseCase,
    private val setCategoryColor: SetCategoryColorUseCase,
) : BaseViewModel<CategoryIntent, CategoryState>(CategoryState()) {
    private var observationJob: Job? = null

    init { load() }

    private fun load() {
        observationJob?.cancel()
        updateState { it.copy(isLoading = true, hasLoadError = false) }
        observationJob = viewModelScope.launch {
            try {
                observeCategories().collect { categories ->
                    updateState { it.copy(categories = categories, isLoading = false, hasLoadError = false) }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                updateState { it.copy(isLoading = false, hasLoadError = true) }
            }
        }
    }

    override suspend fun onAction(intent: CategoryIntent) {
        when (intent) {
            CategoryIntent.RetryLoad -> load()
            CategoryIntent.ShowForm -> updateState {
                if (it.form != null) it else it.copy(form = CategoryFormState())
            }
            CategoryIntent.DismissForm -> updateState {
                if (it.form?.isSaving == true) it else it.copy(form = null)
            }
            is CategoryIntent.NameChanged -> updateState {
                val form = it.form
                if (form == null || form.isSaving || form.isEditing) it
                else it.copy(form = form.copy(name = intent.value, error = null))
            }
            is CategoryIntent.EditColor -> updateState {
                if (it.form != null) it else it.copy(form = CategoryFormState(
                    name = intent.category.name, color = intent.category.color, isEditing = true,
                ))
            }
            is CategoryIntent.ColorChanged -> updateState {
                val form = it.form
                if (form == null || form.isSaving) it
                else it.copy(form = form.copy(color = intent.color, error = null))
            }
            CategoryIntent.Save -> save()
        }
    }

    private fun save() {
        val form = state.value.form ?: return
        if (form.isSaving) return
        updateState { it.copy(form = form.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            try {
                if (form.isEditing) setCategoryColor(form.name, form.color)
                else addCategory(form.name, form.color)
                updateState { it.copy(form = null) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                val message = when (error) {
                    is CategoryAlreadyExistsException -> R.string.error_duplicate_category
                    is IllegalArgumentException -> R.string.error_empty_name
                    else -> R.string.error_save_category
                }
                updateState { it.copy(form = form.copy(isSaving = false, error = message)) }
            }
        }
    }
}
