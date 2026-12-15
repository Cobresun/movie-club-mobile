package cobresun.movieclub.app.lists

import cobresun.movieclub.app.core.domain.ApiError
import cobresun.movieclub.app.club.domain.ClubFeatures
import cobresun.movieclub.app.club.domain.ClubRepository
import cobresun.movieclub.app.club.domain.InviteInfo
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.Club
import cobresun.movieclub.app.core.domain.ClubType
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.NewWork
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.WorkType
import cobresun.movieclub.app.lists.domain.ListedWork
import cobresun.movieclub.app.lists.domain.CollapsedListsStore
import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.core.domain.WorkDetailsRepository
import cobresun.movieclub.app.reviews.domain.ReviewComment
import cobresun.movieclub.app.reviews.domain.ReviewCommentsRepository
import cobresun.movieclub.app.lists.domain.ListsRepository
import cobresun.movieclub.app.lists.domain.UpNext
import cobresun.movieclub.app.lists.domain.WorkList
import cobresun.movieclub.app.lists.presentation.ListsAction
import cobresun.movieclub.app.lists.presentation.ListsEvent
import cobresun.movieclub.app.lists.presentation.ListsViewModel
import cobresun.movieclub.app.lists.presentation.isPending
import cobresun.movieclub.app.member.domain.Member
import cobresun.movieclub.app.member.domain.MemberRepository
import cobresun.movieclub.app.providers.domain.WatchAvailability
import cobresun.movieclub.app.providers.domain.WatchProvidersRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred

@OptIn(ExperimentalCoroutinesApi::class)
class ListItemRetryTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun work(id: String, addedBy: String? = null) = Work(id, WorkType.MOVIE, "Title $id", "", null, null, null, addedBy, null)

    private class FakeLists(val items: MutableMap<String, MutableList<Work>>) : ListsRepository {
        var fail = true
        val removeCalls = mutableListOf<Pair<String, String>>()
        val moveCalls = mutableListOf<Triple<String, String, String>>()
        private fun <T> ok(v: T): Result<T, DataError.Remote> = Result.Success(v)
        override suspend fun getLists(clubSlug: String) = ok(items.keys.map { WorkList(it, "List $it", items.getValue(it).size) })
        override suspend fun getItems(clubSlug: String, listId: String) = ok(items.getValue(listId).toList())
        override suspend fun createList(clubSlug: String, title: String) = ok(WorkList("n", title, 0))
        override suspend fun renameList(clubSlug: String, listId: String, title: String) = ok(Unit)
        override suspend fun deleteList(clubSlug: String, listId: String) = ok(Unit)
        override suspend fun reorderLists(clubSlug: String, listIds: List<String>) = ok(Unit)
        override suspend fun getAllItems(clubSlug: String, refresh: Boolean) = ok(emptyList<ListedWork>())
        override suspend fun addItem(clubSlug: String, listId: String, work: NewWork): Result<Unit, DataError.Remote> {
            items.getValue(listId) += Work("w-${work.externalId}", work.type, work.title, "", null, null, work.externalId, null, null)
            return ok(Unit)
        }
        override suspend fun removeItem(clubSlug: String, listId: String, workId: String): Result<Unit, DataError.Remote> {
            removeCalls += listId to workId
            if (fail) return Result.Error(DataError.Remote.NO_INTERNET)
            items.getValue(listId).removeAll { it.id == workId }
            return ok(Unit)
        }
        val reorderCalls = mutableListOf<Pair<String, List<String>>>()
        override suspend fun reorderItems(clubSlug: String, listId: String, workIds: List<String>): Result<Unit, DataError.Remote> {
            reorderCalls += listId to workIds
            return ok(Unit)
        }
        override suspend fun moveItem(clubSlug: String, listId: String, workId: String, destinationListId: String): Result<Unit, DataError.Remote> {
            moveCalls += Triple(listId, workId, destinationListId)
            return if (fail) Result.Error(DataError.Remote.NO_INTERNET) else ok(Unit)
        }
        var failAddedBy = false
        val addedByCalls = mutableListOf<Triple<String, String, String?>>()
        override suspend fun setAddedBy(clubSlug: String, listId: String, workId: String, userId: String?): Result<Unit, DataError.Remote> {
            addedByCalls += Triple(listId, workId, userId)
            return if (failAddedBy) Result.Error(DataError.Remote.NO_INTERNET) else ok(Unit)
        }
        override suspend fun getReviewsListId(clubSlug: String) = ok("reviews")
        override suspend fun getUpNext(clubSlug: String, refresh: Boolean) = ok(UpNext(workId = null))
        override suspend fun setUpNext(clubSlug: String, workId: String?) = ok(Unit)
    }

    private object Members : MemberRepository {
        override suspend fun getMember(refresh: Boolean): Result<Member, DataError.Remote> = Result.Error(DataError.Remote.UNKNOWN)
        override suspend fun getClubs(refresh: Boolean): Result<List<Club>, DataError.Remote> = Result.Success(emptyList())
        override suspend fun createClub(name: String, memberEmail: String, type: ClubType): Result<String, DataError.Remote> =
            Result.Error(DataError.Remote.UNKNOWN)
    }

    private object Clubs : ClubRepository {
        private val no = Result.Error(DataError.Remote.UNKNOWN)
        override suspend fun getMembers(clubSlug: String, refresh: Boolean): Result<List<Member>, DataError.Remote> = Result.Success(emptyList())
        override suspend fun getClubPreview(clubSlug: String): Result<Club, DataError.Remote> = no
        override suspend fun generateInviteToken(clubSlug: String): Result<String, DataError.Remote> = no
        override suspend fun leaveClub(clubSlug: String): Result<Unit, DataError.Remote> = no
        override suspend fun removeMember(clubSlug: String, memberId: String): Result<Unit, DataError.Remote> = no
        override suspend fun updateName(clubSlug: String, name: String): Result<Unit, ApiError> = throw NotImplementedError()
        override suspend fun updateSlug(clubSlug: String, newSlug: String): Result<String, ApiError> = throw NotImplementedError()
        override suspend fun getFeatures(clubSlug: String, refresh: Boolean): Result<ClubFeatures, DataError.Remote> = no
        override suspend fun updateFeatures(clubSlug: String, awards: Boolean?, discussionQuestions: Boolean?): Result<ClubFeatures, DataError.Remote> = no
        override suspend fun getInviteInfo(token: String): Result<InviteInfo, ApiError> = throw NotImplementedError()
        override suspend fun joinClub(token: String): Result<Unit, ApiError> = throw NotImplementedError()
    }

    private object NoDetails : WorkDetailsRepository {
        override suspend fun getWorkDetails(clubSlug: String, workId: String): Result<WorkDetails?, DataError.Remote> = Result.Success(null)
    }

    private object NoComments : ReviewCommentsRepository {
        private val ok = Result.Success(Unit)
        override suspend fun getComments(clubSlug: String, workId: String): Result<List<ReviewComment>, DataError.Remote> = Result.Success(emptyList())
        override suspend fun addComment(clubSlug: String, workId: String, content: String, spoiler: Boolean, gifId: String?) = ok
        override suspend fun editComment(clubSlug: String, workId: String, commentId: String, content: String, spoiler: Boolean, gifId: String?) = ok
        override suspend fun deleteComment(clubSlug: String, workId: String, commentId: String) = ok
    }

    private object NoProviders : WatchProvidersRepository {
        override suspend fun getProviders(tmdbId: String, region: String): Result<WatchAvailability?, DataError.Remote> = Result.Success(null)
    }

    private object NoCollapsed : CollapsedListsStore {
        override suspend fun get(clubSlug: String) = emptySet<String>()
        override suspend fun set(clubSlug: String, listIds: Set<String>) = Unit
    }

    private fun TestScope.setUpViewModel(repo: FakeLists): ListsViewModel {
        val vm = ListsViewModel("club", repo, Members, Clubs, NoCollapsed, NoDetails, NoComments, NoProviders)
        advanceUntilIdle()
        return vm
    }

    private fun ListsViewModel.items(listId: String) =
        (state.value.itemsByList[listId] as? AsyncResult.Success)?.data?.map { it.id }

    @Test
    fun failedRemoveRollsBackAndRetryTargetsTheOriginalList() = runTest(dispatcher) {
        val repo = FakeLists(mutableMapOf("a" to mutableListOf(work("1"), work("2")), "b" to mutableListOf(work("3"))))
        val vm = setUpViewModel(repo)
        val event = async { vm.events.first { it is ListsEvent.Message } as ListsEvent.Message }

        vm.onAction(ListsAction.RemoveWork(work("1"), "a"))
        advanceUntilIdle()
        assertEquals(listOf("1", "2"), vm.items("a"), "optimistic removal is rolled back")
        val retry = assertNotNull(event.await().message.onAction, "failure offers Retry")

        repo.fail = false
        retry()
        advanceUntilIdle()

        assertEquals(listOf("a" to "1", "a" to "1"), repo.removeCalls, "retry replays the remove on list a")
        assertEquals(listOf("2"), vm.items("a"))
        assertEquals(listOf("3"), vm.items("b"))
    }

    @Test
    fun failedMoveRetryReplaysSourceAndDestination() = runTest(dispatcher) {
        val repo = FakeLists(mutableMapOf("a" to mutableListOf(work("1")), "b" to mutableListOf(), "c" to mutableListOf()))
        val vm = setUpViewModel(repo)
        val event = async { vm.events.first { it is ListsEvent.Message } as ListsEvent.Message }

        vm.onAction(ListsAction.MoveWork(work("1"), "a", "b"))
        advanceUntilIdle()
        assertEquals(listOf("1"), vm.items("a"))
        val retry = assertNotNull(event.await().message.onAction)

        repo.fail = false
        retry()
        advanceUntilIdle()

        assertTrue(repo.moveCalls.all { it == Triple("a", "1", "b") } && repo.moveCalls.size == 2)
    }

    @Test
    fun settingUpNextMovesTheWorkToTheFrontOfItsList() = runTest(dispatcher) {
        val repo = FakeLists(mutableMapOf("a" to mutableListOf(work("1"), work("2"), work("3")), "b" to mutableListOf(work("4"))))
        repo.fail = false
        val vm = setUpViewModel(repo)

        vm.onAction(ListsAction.SetUpNext(work("3")))
        advanceUntilIdle()

        assertEquals(listOf("3", "1", "2"), vm.items("a"))
        assertEquals(listOf("a" to listOf("3", "1", "2")), repo.reorderCalls)
        assertEquals("3", vm.state.value.upNextWorkId)
    }

    @Test
    fun droppingAFilteredCardKeepsHiddenItemsInPlace() = runTest(dispatcher) {
        val repo = FakeLists(mutableMapOf("a" to mutableListOf(work("1"), work("2"), work("3"), work("4"))))
        val vm = setUpViewModel(repo)

        vm.onAction(ListsAction.Reorder("a", listOf("4", "2"), droppedId = "4"))
        advanceUntilIdle()

        assertEquals(listOf("1", "4", "3", "2"), vm.items("a"))
        assertEquals(listOf("a" to listOf("4", "2")), repo.reorderCalls)
    }

    @Test
    fun addedWorkShowsAsPendingUntilTheListReloads() = runTest(dispatcher) {
        val repo = FakeLists(mutableMapOf("a" to mutableListOf(work("1"))))
        val vm = setUpViewModel(repo)

        vm.onAction(ListsAction.AddWork(NewWork(WorkType.MOVIE, "Alien", "348", null), "a"))
        val pending = vm.state.value.itemsOrEmpty("a")
        assertEquals(2, pending.size)
        assertTrue(pending.last().isPending)

        advanceUntilIdle()
        assertEquals(listOf("1", "w-348"), vm.items("a"))
    }

    @Test
    fun changingWhoAddedShowsAtOnceAndCanClear() = runTest(dispatcher) {
        val repo = FakeLists(mutableMapOf("a" to mutableListOf(work("1", addedBy = "u1"))))
        val vm = setUpViewModel(repo)

        vm.onAction(ListsAction.ChangeAddedBy(work("1", addedBy = "u1"), "a", "u2"))
        assertEquals("u2", vm.state.value.itemsOrEmpty("a").single().addedByUserId, "optimistic")
        advanceUntilIdle()
        vm.onAction(ListsAction.ChangeAddedBy(work("1", addedBy = "u2"), "a", null))
        advanceUntilIdle()

        assertEquals(null, vm.state.value.itemsOrEmpty("a").single().addedByUserId)
        assertEquals(listOf(Triple("a", "1", "u2"), Triple("a", "1", null)), repo.addedByCalls)
    }

    @Test
    fun failedAddedByChangeRollsBack() = runTest(dispatcher) {
        val repo = FakeLists(mutableMapOf("a" to mutableListOf(work("1", addedBy = "u1"))))
        repo.failAddedBy = true
        val vm = setUpViewModel(repo)
        val event = async { vm.events.first { it is ListsEvent.Message } as ListsEvent.Message }

        vm.onAction(ListsAction.ChangeAddedBy(work("1", addedBy = "u1"), "a", "u2"))
        advanceUntilIdle()

        assertEquals("u1", vm.state.value.itemsOrEmpty("a").single().addedByUserId)
        assertNotNull(event.await().message.onAction, "failure offers Retry")
    }

    @Test
    fun choosingTheCurrentAdderSendsNothing() = runTest(dispatcher) {
        val repo = FakeLists(mutableMapOf("a" to mutableListOf(work("1", addedBy = "u1"))))
        val vm = setUpViewModel(repo)

        vm.onAction(ListsAction.ChangeAddedBy(work("1", addedBy = "u1"), "a", "u1"))
        advanceUntilIdle()

        assertTrue(repo.addedByCalls.isEmpty())
    }

    private fun <T> TestScope.async(block: suspend () -> T) =
        CompletableDeferred<T>().also { d -> launch { d.complete(block()) } }
}
