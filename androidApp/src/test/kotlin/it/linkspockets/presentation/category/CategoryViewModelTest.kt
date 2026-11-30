package it.linkspockets.presentation.category

import it.linkspockets.R
import androidx.lifecycle.ViewModelStore
import it.linkspockets.domain.model.CategoryColor
import it.linkspockets.domain.model.CategoryEntry
import it.linkspockets.domain.repository.CategoryRepository
import it.linkspockets.domain.usecase.AddCategoryUseCase
import it.linkspockets.domain.usecase.ObserveCategoriesUseCase
import it.linkspockets.domain.usecase.SetCategoryColorUseCase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val repository = FakeRepository()

    @BeforeTest fun setup() = Dispatchers.setMain(dispatcher)
    @AfterTest fun teardown() { store.clear(); Dispatchers.resetMain() }

    private fun create() = CategoryViewModel(
        ObserveCategoriesUseCase(repository), AddCategoryUseCase(repository), SetCategoryColorUseCase(repository),
    ).also {
        store.put("categories", it)
        dispatcher.scheduler.runCurrent()
    }

    private fun CategoryViewModel.act(intent: CategoryIntent) {
        dispatch(intent)
        dispatcher.scheduler.runCurrent()
    }

    @Test fun observesAndRetriesWithoutLosingDraft() = runTest(dispatcher) {
        repository.failLoad = true
        val vm = create()
        assertTrue(vm.state.value.hasLoadError)
        assertFalse(vm.state.value.isLoading)
        vm.act(CategoryIntent.ShowForm)
        vm.act(CategoryIntent.NameChanged("Draft"))
        vm.act(CategoryIntent.ColorChanged(CategoryColor.BLUE))
        repository.failLoad = false
        vm.act(CategoryIntent.RetryLoad)
        repository.categories.value = listOf(CategoryEntry("Dev"))
        runCurrent()
        assertEquals(listOf(CategoryEntry("Dev")), vm.state.value.categories)
        assertFalse(vm.state.value.hasLoadError)
        assertEquals("Draft", vm.state.value.form?.name)
        assertEquals(CategoryColor.BLUE, vm.state.value.form?.color)
    }

    @Test fun validatesNormalizesSavesColorAndShowsDuplicateError() = runTest(dispatcher) {
        val vm = create()
        vm.act(CategoryIntent.ShowForm)
        assertEquals(CategoryColor.GRAY, vm.state.value.form?.color)
        vm.act(CategoryIntent.Save)
        assertEquals(R.string.error_empty_name, vm.state.value.form?.error)
        assertEquals(0, repository.calls)
        vm.act(CategoryIntent.NameChanged(" Dev "))
        vm.act(CategoryIntent.ColorChanged(CategoryColor.GREEN))
        assertNull(vm.state.value.form?.error)
        vm.act(CategoryIntent.Save)
        assertNull(vm.state.value.form)
        assertEquals(listOf(CategoryEntry("Dev", CategoryColor.GREEN)), vm.state.value.categories)
        vm.act(CategoryIntent.ShowForm)
        vm.act(CategoryIntent.NameChanged("Dev"))
        vm.act(CategoryIntent.Save)
        assertEquals(R.string.error_duplicate_category, vm.state.value.form?.error)
    }

    @Test fun blocksDuplicateTapsAndRetainsInputsAndColorOnFailure() = runTest(dispatcher) {
        repository.gate = CompletableDeferred()
        repository.failSave = true
        val vm = create()
        vm.act(CategoryIntent.ShowForm)
        vm.act(CategoryIntent.NameChanged(" Dev "))
        vm.act(CategoryIntent.ColorChanged(CategoryColor.RED))
        vm.act(CategoryIntent.Save)
        vm.act(CategoryIntent.Save)
        vm.act(CategoryIntent.DismissForm)
        vm.act(CategoryIntent.NameChanged("Other"))
        vm.act(CategoryIntent.ColorChanged(CategoryColor.YELLOW))
        assertEquals(1, repository.calls)
        assertEquals(" Dev ", vm.state.value.form?.name)
        assertEquals(CategoryColor.RED, vm.state.value.form?.color)
        assertTrue(vm.state.value.form?.isSaving == true)
        repository.gate?.complete(Unit)
        runCurrent()
        assertFalse(assertNotNull(vm.state.value.form).isSaving)
        assertNotNull(vm.state.value.form?.error)
        repository.failSave = false
        vm.act(CategoryIntent.Save)
        assertNull(vm.state.value.form)
        assertEquals(listOf(CategoryEntry("Dev", CategoryColor.RED)), vm.state.value.categories)
    }

    @Test fun editsExistingColorWithoutRenamingAndRetries() = runTest(dispatcher) {
        val category = CategoryEntry("Dev", CategoryColor.BLUE)
        repository.categories.value = listOf(category)
        val vm = create()
        vm.act(CategoryIntent.EditColor(category))
        assertTrue(vm.state.value.form?.isEditing == true)
        assertEquals(CategoryColor.BLUE, vm.state.value.form?.color)
        vm.act(CategoryIntent.NameChanged("Other"))
        assertEquals("Dev", vm.state.value.form?.name)
        vm.act(CategoryIntent.ColorChanged(CategoryColor.PURPLE))
        repository.failSave = true
        vm.act(CategoryIntent.Save)
        assertNotNull(vm.state.value.form?.error)
        assertEquals(CategoryColor.PURPLE, vm.state.value.form?.color)
        repository.failSave = false
        vm.act(CategoryIntent.Save)
        assertNull(vm.state.value.form)
        assertEquals(listOf(CategoryEntry("Dev", CategoryColor.PURPLE)), vm.state.value.categories)
    }

    @Test fun dismissingColorEditDoesNotPersistChanges() = runTest(dispatcher) {
        val category = CategoryEntry("Dev", CategoryColor.BLUE)
        repository.categories.value = listOf(category)
        val vm = create()
        vm.act(CategoryIntent.EditColor(category))
        vm.act(CategoryIntent.ColorChanged(CategoryColor.ORANGE))
        vm.act(CategoryIntent.DismissForm)
        assertEquals(listOf(category), repository.categories.value)
        assertEquals(0, repository.calls)
        vm.act(CategoryIntent.ShowForm)
        assertEquals(CategoryColor.GRAY, vm.state.value.form?.color)
    }

    @Test fun cancellationDoesNotReportFailureOrSave() = runTest(dispatcher) {
        repository.gate = CompletableDeferred()
        val vm = create()
        vm.act(CategoryIntent.ShowForm)
        vm.act(CategoryIntent.NameChanged("Dev"))
        vm.act(CategoryIntent.Save)
        store.clear()
        runCurrent()
        assertNull(vm.state.value.form?.error)
        assertTrue(repository.categories.value.isEmpty())
    }

    private class FakeRepository : CategoryRepository {
        val categories = MutableStateFlow<List<CategoryEntry>>(emptyList())
        var failLoad = false
        var failSave = false
        var calls = 0
        var gate: CompletableDeferred<Unit>? = null
        override fun observeCategories(): Flow<List<CategoryEntry>> = flow {
            if (failLoad) error("load")
            emitAll(categories)
        }
        private suspend fun beforeSave() {
            calls++
            gate?.await()
            if (failSave) error("save")
        }
        override suspend fun add(name: String, color: CategoryColor): Boolean {
            beforeSave()
            if (categories.value.any { it.name == name }) return false
            categories.value += CategoryEntry(name, color)
            return true
        }
        override suspend fun setColor(name: String, color: CategoryColor) {
            beforeSave()
            categories.value = categories.value.map { if (it.name == name) it.copy(color = color) else it }
        }
    }
}
