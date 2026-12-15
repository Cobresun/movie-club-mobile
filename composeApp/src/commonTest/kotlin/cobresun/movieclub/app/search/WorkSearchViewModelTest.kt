package cobresun.movieclub.app.search

import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.WorkType
import cobresun.movieclub.app.search.domain.BrowsePage
import cobresun.movieclub.app.search.domain.WorkRecommendation
import cobresun.movieclub.app.search.domain.WorkSearchRepository
import cobresun.movieclub.app.search.domain.WorkSearchResult
import cobresun.movieclub.app.search.presentation.WorkSearchViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Web #688: the add sheet waits for a pause in typing and keeps its last results meanwhile. */
@OptIn(ExperimentalCoroutinesApi::class)
class WorkSearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private class FakeSearch : WorkSearchRepository {
        val queries = mutableListOf<String>()
        val pending = mutableMapOf<String, CompletableDeferred<Unit>>()
        override suspend fun search(type: WorkType, query: String): Result<List<WorkSearchResult>, DataError.Remote> {
            queries += query
            pending[query]?.await()
            return Result.Success(listOf(WorkSearchResult(type, query, query, null, null)))
        }
        override suspend fun browse(type: WorkType, tabKey: String, page: Int): Result<BrowsePage, DataError.Remote> =
            Result.Success(BrowsePage(emptyList(), null))
        override suspend fun recommendations(clubSlug: String): Result<List<WorkRecommendation>, DataError.Remote> =
            Result.Success(emptyList())
    }

    private fun titles(vm: WorkSearchViewModel) =
        (vm.state.value.results as? AsyncResult.Success)?.data?.map { it.title }

    @Test
    fun searchesOnceTypingPauses() = runTest(dispatcher) {
        val repo = FakeSearch()
        val vm = WorkSearchViewModel(repo)
        vm.start(WorkType.MOVIE, browsing = false)
        advanceUntilIdle()

        "alien".indices.forEach { i ->
            vm.onQueryChange("alien".take(i + 1))
            advanceTimeBy(100)
        }
        assertTrue(vm.state.value.isSearching("alien"), "typed but not searched yet")
        advanceUntilIdle()

        assertEquals(listOf("alien"), repo.queries)
        assertEquals(listOf("alien"), titles(vm))
        assertFalse(vm.state.value.isSearching("alien"))
    }

    @Test
    fun keepsTheLastResultsUntilTheNextAnswerLands() = runTest(dispatcher) {
        val repo = FakeSearch()
        val vm = WorkSearchViewModel(repo)
        vm.start(WorkType.MOVIE, browsing = false)
        advanceUntilIdle()
        vm.onQueryChange("alien")
        advanceUntilIdle()

        val gate = CompletableDeferred<Unit>().also { repo.pending["aliens"] = it }
        vm.onQueryChange("aliens")
        advanceTimeBy(400)
        runCurrent()
        assertEquals(listOf("alien"), titles(vm), "previous results stay on screen")
        assertTrue(vm.state.value.isSearching("aliens"))

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("aliens"), titles(vm))
    }

    @Test
    fun clearingIsInstantAndRetypingSearchesAgain() = runTest(dispatcher) {
        val repo = FakeSearch()
        val vm = WorkSearchViewModel(repo)
        vm.start(WorkType.MOVIE, browsing = false)
        advanceUntilIdle()
        vm.onQueryChange("alien")
        advanceUntilIdle()

        vm.onQueryChange("")
        assertNull(vm.state.value.results)
        vm.onQueryChange("alien")
        advanceUntilIdle()

        assertEquals(listOf("alien", "alien"), repo.queries)
        assertEquals(listOf("alien"), titles(vm))
    }
}
