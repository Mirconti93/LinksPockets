package it.linkspockets.presentation.link

import it.linkspockets.R

import androidx.lifecycle.ViewModelStore
import it.linkspockets.domain.model.LinkDraft
import it.linkspockets.domain.model.LinkEntry
import it.linkspockets.domain.repository.LinkRepository
import it.linkspockets.domain.usecase.AddLinkUseCase
import it.linkspockets.domain.usecase.DeleteLinkUseCase
import it.linkspockets.domain.usecase.ObserveLinksUseCase
import it.linkspockets.domain.usecase.ValidateLinkUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LinkViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val repository = FakeLinkRepository()
    private val link = LinkEntry(1, "Kotlin", "https://kotlinlang.org", "Web", listOf("Dev"))

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun loadsAndObservesLinks() = runTest(dispatcher) {
        val viewModel = createViewModel()
        assertTrue(viewModel.state.value.isLoading)
        runCurrent()
        assertFalse(viewModel.state.value.isLoading)
        assertTrue(viewModel.state.value.links.isEmpty())
        repository.links.value = listOf(link)
        runCurrent()
        assertEquals(listOf(link), viewModel.state.value.links)
    }

    @Test
    fun loadFailureCanBeRetriedWithoutDuplicateObservers() = runTest(dispatcher) {
        repository.failLoad = true
        val viewModel = createViewModel()
        runCurrent()
        assertTrue(viewModel.state.value.hasLoadError)
        assertFalse(viewModel.state.value.isLoading)
        repository.failLoad = false
        repository.links.value = listOf(link)
        viewModel.onIntent(LinkIntent.RetryLoad)
        viewModel.onIntent(LinkIntent.RetryLoad)
        runCurrent()
        assertFalse(viewModel.state.value.hasLoadError)
        assertEquals(listOf(link), viewModel.state.value.links)
        assertEquals(1, repository.links.subscriptionCount.value)
    }

    @Test
    fun invalidFormShowsErrorWithoutSavingAndEditingClearsError() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.onIntent(LinkIntent.ShowAddForm)
        viewModel.onIntent(LinkIntent.SaveLink)
        assertNotNull(viewModel.state.value.form?.error)
        assertEquals(0, repository.addCalls)
        viewModel.onIntent(LinkIntent.NameChanged("Kotlin"))
        assertNull(viewModel.state.value.form?.error)
        assertEquals("Kotlin", viewModel.state.value.form?.draft?.nome)
    }

    @Test
    fun saveRejectsDuplicateTapsEditsAndDismissalWhileBusy() = runTest(dispatcher) {
        repository.addGate = CompletableDeferred()
        val viewModel = createViewModel()
        fillForm(viewModel)
        viewModel.onIntent(LinkIntent.SaveLink)
        assertTrue(viewModel.state.value.form?.isSaving == true)
        viewModel.onIntent(LinkIntent.SaveLink)
        viewModel.onIntent(LinkIntent.NameChanged("Changed"))
        viewModel.onIntent(LinkIntent.DismissAddForm)
        runCurrent()
        assertEquals(1, repository.addCalls)
        assertEquals(" Kotlin ", viewModel.state.value.form?.draft?.nome)
        repository.addGate!!.complete(Unit)
        runCurrent()
        assertNull(viewModel.state.value.form)
        assertEquals(listOf(LinkDraft("Kotlin", "https://kotlinlang.org", "Web", listOf("Dev"))), repository.added)
        assertEquals("Kotlin", viewModel.state.value.links.single().nome)
    }

    @Test
    fun savesLinkWithoutEnteringChannel() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.onIntent(LinkIntent.ShowAddForm)
        viewModel.onIntent(LinkIntent.NameChanged("Kotlin"))
        viewModel.onIntent(LinkIntent.UrlChanged("https://kotlinlang.org"))
        viewModel.onIntent(LinkIntent.CategoryChanged("Dev"))
        viewModel.onIntent(LinkIntent.SaveLink)
        runCurrent()

        assertNull(viewModel.state.value.form)
        assertEquals(listOf(LinkDraft("Kotlin", "https://kotlinlang.org", "", listOf("Dev"))), repository.added)
        assertEquals("", viewModel.state.value.links.single().canale)
    }

    @Test
    fun savesMultipleCategoriesAndPreservesRawInputOnFailure() = runTest(dispatcher) {
        val viewModel = createViewModel()
        fillForm(viewModel)
        val input = " Dev, UI, Dev, , "
        viewModel.onIntent(LinkIntent.CategoryChanged(input))
        assertEquals(input, viewModel.state.value.form?.categoriesInput)
        repository.failAdd = true
        viewModel.onIntent(LinkIntent.SaveLink)
        assertEquals(input, viewModel.state.value.form?.categoriesInput)
        repository.failAdd = false
        viewModel.onIntent(LinkIntent.SaveLink)
        assertEquals(listOf("Dev", "UI"), repository.added.single().categorie)
        assertEquals(listOf("Dev", "UI"), viewModel.state.value.links.single().categorie)
    }

    @Test
    fun saveFailureKeepsDraftAndAllowsRetry() = runTest(dispatcher) {
        repository.failAdd = true
        val viewModel = createViewModel()
        fillForm(viewModel)
        val draft = viewModel.state.value.form!!.draft
        viewModel.onIntent(LinkIntent.SaveLink)
        runCurrent()
        val form = assertNotNull(viewModel.state.value.form)
        assertEquals(draft, form.draft)
        assertFalse(form.isSaving)
        assertNotNull(form.error)
        repository.failAdd = false
        viewModel.onIntent(LinkIntent.SaveLink)
        runCurrent()
        assertNull(viewModel.state.value.form)
    }

    @Test
    fun deleteRequiresConfirmationAndRejectsDuplicateTapsWhileBusy() = runTest(dispatcher) {
        repository.links.value = listOf(link)
        repository.deleteGate = CompletableDeferred()
        val viewModel = createViewModel()
        viewModel.onIntent(LinkIntent.RequestDeletion(link))
        assertEquals(0, repository.deleteCalls)
        viewModel.onIntent(LinkIntent.ConfirmDeletion)
        viewModel.onIntent(LinkIntent.ConfirmDeletion)
        viewModel.onIntent(LinkIntent.DismissDeletion)
        runCurrent()
        assertTrue(viewModel.state.value.isDeleting)
        assertEquals(link, viewModel.state.value.pendingDeletion)
        assertEquals(1, repository.deleteCalls)
        repository.deleteGate!!.complete(Unit)
        runCurrent()
        assertFalse(viewModel.state.value.isDeleting)
        assertNull(viewModel.state.value.pendingDeletion)
        assertTrue(viewModel.state.value.links.isEmpty())
        assertEquals(listOf(link.id), repository.deleted)
    }

    @Test
    fun deleteFailureKeepsConfirmationAndEmitsSnackbar() = runTest(dispatcher) {
        repository.failDelete = true
        val viewModel = createViewModel()
        viewModel.onIntent(LinkIntent.RequestDeletion(link))
        viewModel.onIntent(LinkIntent.ConfirmDeletion)
        runCurrent()
        assertFalse(viewModel.state.value.isDeleting)
        assertEquals(link, viewModel.state.value.pendingDeletion)
        assertEquals(
            LinkEffect.ShowSnackbar(R.string.error_delete_link),
            viewModel.effect.first(),
        )
    }

    @Test
    fun copyUrlEmitsExactUrlOnceWithoutChangingState() = runTest(dispatcher) {
        val viewModel = createViewModel()
        runCurrent()
        val initialState = viewModel.state.value
        val linkToCopy = link.copy(url = "https://example.com/path?q=Kotlin%20Compose&lang=it#section")

        viewModel.onIntent(LinkIntent.CopyLink(linkToCopy))
        runCurrent()

        assertEquals(LinkEffect.CopyUrl(linkToCopy.url), viewModel.effect.first())
        assertEquals(initialState, viewModel.state.value)
        val nextEffect = backgroundScope.async { viewModel.effect.first() }
        runCurrent()
        assertFalse(nextEffect.isCompleted)
    }

    @Test
    fun openUrlIsOneShotAndFailureEmitsSnackbar() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.onIntent(LinkIntent.OpenLink(link))
        runCurrent()
        assertEquals(LinkEffect.OpenUrl(link.url), viewModel.effect.first())
        val nextEffect = backgroundScope.async { viewModel.effect.first() }
        runCurrent()
        assertFalse(nextEffect.isCompleted)
        viewModel.onIntent(LinkIntent.OpenLinkFailed)
        runCurrent()
        assertEquals(LinkEffect.ShowSnackbar(R.string.error_open_link), nextEffect.await())
    }

    @Test
    fun dismissResetsFormAndCancelsDeletionWithoutDatabaseChanges() = runTest(dispatcher) {
        val viewModel = createViewModel()
        fillForm(viewModel)
        viewModel.onIntent(LinkIntent.DismissAddForm)
        assertNull(viewModel.state.value.form)
        viewModel.onIntent(LinkIntent.ShowAddForm)
        assertEquals(LinkDraft(), viewModel.state.value.form?.draft)
        viewModel.onIntent(LinkIntent.DismissAddForm)
        viewModel.onIntent(LinkIntent.RequestDeletion(link))
        viewModel.onIntent(LinkIntent.DismissDeletion)
        assertNull(viewModel.state.value.pendingDeletion)
        assertEquals(0, repository.addCalls)
        assertEquals(0, repository.deleteCalls)
    }

    @Test
    fun clearingViewModelStopsDatabaseObservation() = runTest(dispatcher) {
        createViewModel()
        runCurrent()
        assertEquals(1, repository.links.subscriptionCount.value)
        store.clear()
        runCurrent()
        assertEquals(0, repository.links.subscriptionCount.value)
    }

    @Test
    fun dispatchProcessesIntentsOnMainAndEffectsCloseWhenCleared() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.dispatch(LinkIntent.ShowAddForm)
        // StandardTestDispatcher queues actions until the virtual UI thread runs.
        assertNull(viewModel.state.value.form)
        runCurrent()
        assertNotNull(viewModel.state.value.form)
        store.clear()
        runCurrent()
        assertTrue(viewModel.effect.toList().isEmpty())
    }

    @Test
    fun channelsComeOnlyFromFlaggedLinksAndFilterIsAppliedExplicitly() = runTest(dispatcher) {
        val vm = createViewModel()
        val channel = link.copy(id = 2, isCanale = true)
        repository.links.value = listOf(link, channel)
        runCurrent()
        assertEquals(listOf(channel), vm.state.value.channels)
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.OnlyChannelsFilterChanged(true))
        assertEquals(2, vm.state.value.visibleLinks.size)
        vm.onIntent(LinkIntent.DismissCategoryFilter)
        assertFalse(vm.state.value.onlyChannels)
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.OnlyChannelsFilterChanged(true))
        vm.onIntent(LinkIntent.ApplyCategoryFilter)
        assertEquals(listOf(channel), vm.state.value.visibleLinks)
        vm.onIntent(LinkIntent.SearchChanged("missing"))
        assertTrue(vm.state.value.visibleLinks.isEmpty())
        vm.onIntent(LinkIntent.SearchChanged(""))
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.ToggleFilterCategory("Dev"))
        vm.onIntent(LinkIntent.ApplyCategoryFilter)
        assertEquals(listOf(channel), vm.state.value.visibleLinks)
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.ClearCategoryFilterDraft)
        vm.onIntent(LinkIntent.ApplyCategoryFilter)
        assertFalse(vm.state.value.onlyChannels)
        vm.onIntent(LinkIntent.ClearSearchAndFilters)
        assertEquals(2, vm.state.value.visibleLinks.size)
    }

    // Keep test scenarios readable while exercising the inherited dispatch API.
    private fun LinkViewModel.onIntent(intent: LinkIntent) {
        dispatch(intent)
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun editPrefillsAndRetriesWithoutInsertingOrChangingId() = runTest(dispatcher) {
        val vm = createViewModel()
        vm.onIntent(LinkIntent.EditLink(link))
        assertEquals(link.id, vm.state.value.form?.editingId)
        assertEquals(link.nome, vm.state.value.form?.draft?.nome)
        assertEquals(link.categorie.joinToString(", "), vm.state.value.form?.categoriesInput)
        vm.onIntent(LinkIntent.NameChanged(" Updated "))
        repository.failAdd = true
        vm.onIntent(LinkIntent.SaveLink)
        assertNotNull(vm.state.value.form?.error)
        assertEquals(" Updated ", vm.state.value.form?.draft?.nome)
        repository.failAdd = false
        repository.addGate = CompletableDeferred()
        vm.onIntent(LinkIntent.SaveLink)
        vm.onIntent(LinkIntent.SaveLink)
        vm.onIntent(LinkIntent.DismissAddForm)
        assertTrue(vm.state.value.form?.isSaving == true)
        repository.addGate?.complete(Unit)
        runCurrent()
        assertNull(vm.state.value.form)
        assertEquals(link.id, repository.updated.single().first)
        assertEquals("Updated", repository.updated.single().second.nome)
        assertTrue(repository.added.isEmpty())
    }

    @Test
    fun searchMatchesAllFieldsIgnoringCaseAndWhitespaceWithoutChangingSourceList() = runTest(dispatcher) {
        val second = LinkEntry(2, "Compose", "https://example.com/ui", "Blog", listOf("Design"))
        repository.links.value = listOf(link, second)
        val vm = createViewModel()
        runCurrent()
        for (query in listOf(" KOTLIN ", "kotlinlang", "web", "dev")) {
            vm.onIntent(LinkIntent.SearchChanged(query))
            assertEquals(listOf(link), vm.state.value.visibleLinks)
        }
        vm.onIntent(LinkIntent.SearchChanged("missing"))
        assertTrue(vm.state.value.visibleLinks.isEmpty())
        assertEquals(listOf(link, second), vm.state.value.links)
        vm.onIntent(LinkIntent.SearchChanged("  "))
        assertEquals(listOf(link, second), vm.state.value.visibleLinks)
    }

    @Test
    fun categoryFilterUsesAnySelectedCategoryAndCombinesWithSearch() = runTest(dispatcher) {
        val second = LinkEntry(2, "Compose", "https://example.com", "Blog", listOf("UI", "Dev"))
        val third = LinkEntry(3, "News", "https://news.example.com", "", listOf("Reading"))
        repository.links.value = listOf(link, second, third)
        val vm = createViewModel()
        runCurrent()
        assertEquals(listOf("Dev", "Reading", "UI"), vm.state.value.availableCategories)
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.ToggleFilterCategory("Dev"))
        vm.onIntent(LinkIntent.ToggleFilterCategory("Reading"))
        // Draft changes do not affect the displayed list before Apply.
        assertTrue(vm.state.value.selectedCategories.isEmpty())
        vm.onIntent(LinkIntent.ApplyCategoryFilter)
        assertEquals(listOf(link, second, third), vm.state.value.visibleLinks)
        vm.onIntent(LinkIntent.SearchChanged("compose"))
        assertEquals(listOf(second), vm.state.value.visibleLinks)
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.ClearCategoryFilterDraft)
        vm.onIntent(LinkIntent.ToggleFilterCategory("Reading"))
        vm.onIntent(LinkIntent.ApplyCategoryFilter)
        assertTrue(vm.state.value.visibleLinks.isEmpty())
        vm.onIntent(LinkIntent.ClearSearchAndFilters)
        assertEquals(listOf(link, second, third), vm.state.value.visibleLinks)
    }

    @Test
    fun cancelRestoresAppliedFilterAndResetIsAppliedOnlyOnConfirmation() = runTest(dispatcher) {
        repository.links.value = listOf(link)
        val vm = createViewModel()
        runCurrent()
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.ToggleFilterCategory("Unknown"))
        assertEquals(emptySet(), vm.state.value.categoryFilterDraft)
        vm.onIntent(LinkIntent.ToggleFilterCategory("Dev"))
        vm.onIntent(LinkIntent.ApplyCategoryFilter)
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        assertEquals(setOf("Dev"), vm.state.value.categoryFilterDraft)
        vm.onIntent(LinkIntent.ClearCategoryFilterDraft)
        vm.onIntent(LinkIntent.DismissCategoryFilter)
        assertEquals(setOf("Dev"), vm.state.value.selectedCategories)
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.ClearCategoryFilterDraft)
        vm.onIntent(LinkIntent.ApplyCategoryFilter)
        assertTrue(vm.state.value.selectedCategories.isEmpty())
    }

    @Test
    fun filtersStayAppliedToLiveUpdatesAndRetryWithoutLosingSearch() = runTest(dispatcher) {
        repository.links.value = listOf(link)
        val vm = createViewModel()
        runCurrent()
        vm.onIntent(LinkIntent.SearchChanged("kotlin"))
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.ToggleFilterCategory("Dev"))
        vm.onIntent(LinkIntent.ApplyCategoryFilter)
        repository.links.value = listOf(link.copy(categorie = listOf("UI")))
        runCurrent()
        assertTrue(vm.state.value.visibleLinks.isEmpty())
        // A category no longer used by a link is still available to unselect.
        assertEquals(listOf("Dev", "UI"), vm.state.value.availableCategories)
        repository.links.value = listOf(link)
        vm.onIntent(LinkIntent.RetryLoad)
        assertEquals("kotlin", vm.state.value.searchQuery)
        assertEquals(setOf("Dev"), vm.state.value.selectedCategories)
        assertEquals(listOf(link), vm.state.value.visibleLinks)
    }

    @Test
    fun filterDialogDoesNotOverlapWithAddEditOrDeleteDialogs() = runTest(dispatcher) {
        val vm = createViewModel()
        runCurrent()
        vm.onIntent(LinkIntent.ShowAddForm)
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        assertNull(vm.state.value.categoryFilterDraft)
        vm.onIntent(LinkIntent.DismissAddForm)
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.ShowAddForm)
        vm.onIntent(LinkIntent.EditLink(link))
        vm.onIntent(LinkIntent.RequestDeletion(link))
        assertNull(vm.state.value.form)
        assertNull(vm.state.value.pendingDeletion)
        vm.onIntent(LinkIntent.DismissCategoryFilter)
        vm.onIntent(LinkIntent.RequestDeletion(link))
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        assertNull(vm.state.value.categoryFilterDraft)
    }

    @Test
    fun categoryCardFilterReplacesPreviousSelectionClearsSearchAndClosesDraft() = runTest(dispatcher) {
        val second = LinkEntry(2, "Compose", "https://example.com", "Blog", listOf("UI"))
        repository.links.value = listOf(link, second)
        val vm = createViewModel()
        runCurrent()
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.ToggleFilterCategory("Dev"))
        vm.onIntent(LinkIntent.ApplyCategoryFilter)
        vm.onIntent(LinkIntent.SearchChanged("kotlin"))
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        vm.onIntent(LinkIntent.FilterByCategory("UI"))
        assertEquals(setOf("UI"), vm.state.value.selectedCategories)
        assertEquals("", vm.state.value.searchQuery)
        assertNull(vm.state.value.categoryFilterDraft)
        assertEquals(listOf(second), vm.state.value.visibleLinks)
        assertEquals(listOf(link, second), vm.state.value.links)
        vm.onIntent(LinkIntent.ShowCategoryFilter)
        assertEquals(setOf("UI"), vm.state.value.categoryFilterDraft)
    }

    @Test
    fun categoryCardWithoutLinksKeepsFilterAndMatchesFutureUpdates() = runTest(dispatcher) {
        val vm = createViewModel()
        runCurrent()
        vm.onIntent(LinkIntent.FilterByCategory("Unused"))
        assertEquals(setOf("Unused"), vm.state.value.selectedCategories)
        assertEquals(listOf("Unused"), vm.state.value.availableCategories)
        assertTrue(vm.state.value.visibleLinks.isEmpty())
        val matching = link.copy(categorie = listOf("Unused"))
        repository.links.value = listOf(link, matching.copy(id = 2))
        runCurrent()
        assertEquals(listOf(2L), vm.state.value.visibleLinks.map { it.id })
        vm.onIntent(LinkIntent.FilterByCategory("Dev"))
        assertEquals(setOf("Dev"), vm.state.value.selectedCategories)
        assertEquals(listOf(link), vm.state.value.visibleLinks)
    }

    @Test
    fun channelFlagSurvivesSaveFailureAndRetry() = runTest(dispatcher) {
        val vm = createViewModel()
        fillForm(vm)
        vm.onIntent(LinkIntent.IsChannelChanged(true))
        repository.failAdd = true
        vm.onIntent(LinkIntent.SaveLink)
        assertEquals(true, vm.state.value.form?.draft?.isCanale)
        repository.failAdd = false
        vm.onIntent(LinkIntent.SaveLink)
        assertNull(vm.state.value.form)
        assertTrue(repository.added.single().isCanale)
        vm.onIntent(LinkIntent.EditLink(link.copy(isCanale = true)))
        assertTrue(vm.state.value.form?.draft?.isCanale == true)
        vm.onIntent(LinkIntent.IsChannelChanged(false))
        assertFalse(vm.state.value.form?.draft?.isCanale == true)
    }

    private fun createViewModel(): LinkViewModel {
        val validate = ValidateLinkUseCase()
        val viewModel = LinkViewModel(
            ObserveLinksUseCase(repository), AddLinkUseCase(repository, validate),
            DeleteLinkUseCase(repository), validate,
            it.linkspockets.domain.usecase.UpdateLinkUseCase(repository, validate),
        )
        store.put("links", viewModel)
        return viewModel
    }

    private fun fillForm(viewModel: LinkViewModel) {
        viewModel.onIntent(LinkIntent.ShowAddForm)
        viewModel.onIntent(LinkIntent.NameChanged(" Kotlin "))
        viewModel.onIntent(LinkIntent.UrlChanged(" https://kotlinlang.org "))
        viewModel.onIntent(LinkIntent.ChannelChanged(" Web "))
        viewModel.onIntent(LinkIntent.CategoryChanged(" Dev "))
    }

    private class FakeLinkRepository : LinkRepository {
        val links = MutableStateFlow<List<LinkEntry>>(emptyList())
        var failLoad = false
        var failAdd = false
        var failDelete = false
        var addCalls = 0
        var deleteCalls = 0
        var addGate: CompletableDeferred<Unit>? = null
        var deleteGate: CompletableDeferred<Unit>? = null
        val added = mutableListOf<LinkDraft>()
        val deleted = mutableListOf<Long>()

        override fun observeLinks(): Flow<List<LinkEntry>> = flow {
            if (failLoad) error("Read failed")
            emitAll(links)
        }

        override suspend fun add(draft: LinkDraft) {
            addCalls++
            addGate?.await()
            if (failAdd) error("Insert failed")
            added += draft
            links.value = listOf(LinkEntry(addCalls.toLong(), draft.nome, draft.url, draft.canale, draft.categorie)) + links.value
        }

        val updated = mutableListOf<Pair<Long, LinkDraft>>()
        override suspend fun update(id: Long, draft: LinkDraft) {
            addGate?.await()
            if (failAdd) error("Update failed")
            updated += id to draft
        }

        override suspend fun delete(id: Long) {
            deleteCalls++
            deleteGate?.await()
            if (failDelete) error("Delete failed")
            deleted += id
            links.value = links.value.filterNot { it.id == id }
        }
    }
}
