package cobresun.movieclub.app.awards

import cobresun.movieclub.app.awards.domain.AwardsRepository
import cobresun.movieclub.app.awards.domain.AwardsSeason
import cobresun.movieclub.app.awards.domain.AwardsStep
import cobresun.movieclub.app.awards.presentation.AwardsViewModel
import cobresun.movieclub.app.club.domain.ClubFeatures
import cobresun.movieclub.app.club.domain.ClubRepository
import cobresun.movieclub.app.club.domain.InviteInfo
import cobresun.movieclub.app.core.domain.ApiError
import cobresun.movieclub.app.core.domain.Club
import cobresun.movieclub.app.core.domain.ClubType
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.NewWork
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.member.domain.Member
import cobresun.movieclub.app.member.domain.MemberRepository
import cobresun.movieclub.app.reviews.domain.FunFact
import cobresun.movieclub.app.reviews.domain.Review
import cobresun.movieclub.app.reviews.domain.ReviewsRepository
import cobresun.movieclub.app.reviews.domain.ScoreSave
import cobresun.movieclub.app.reviews.domain.ScoredWork
import cobresun.movieclub.app.reviews.domain.SharedReview
import cobresun.movieclub.app.reviews.domain.WorkScores
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whether a club shows the Awards tab: at once from what the device knows, then the server's answer. */
@OptIn(ExperimentalCoroutinesApi::class)
class AwardsAvailabilityTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private val movieClub = Club(id = "1", slug = "club", name = "Club", type = ClubType.MOVIE)

    @Test
    fun savedClubShowsAwardsBeforeTheServerAnswers() = runTest(dispatcher) {
        val server = CompletableDeferred<Result<List<Club>, DataError.Remote>>()
        val vm = viewModel(
            members = Members(saved = listOf(movieClub), clubs = { server.await() }),
            clubs = Clubs(saved = ClubFeatures(awards = true, funFacts = false)),
        )
        advanceUntilIdle()
        assertTrue(vm.state.value.availabilityKnown)
        assertTrue(vm.state.value.isAvailable)
        assertFalse(vm.state.value.availabilityConfirmed)

        server.complete(Result.Success(listOf(movieClub)))
        advanceUntilIdle()
        assertTrue(vm.state.value.availabilityConfirmed)
        assertTrue(vm.state.value.isAvailable)
    }

    @Test
    fun withNothingSavedTheTabsShowWithoutAwardsUntilTheServerSaysSo() = runTest(dispatcher) {
        val server = CompletableDeferred<Result<List<Club>, DataError.Remote>>()
        val vm = viewModel(
            members = Members(saved = null, clubs = { server.await() }),
            clubs = Clubs(saved = null),
        )
        advanceUntilIdle()
        assertTrue(vm.state.value.availabilityKnown)
        assertFalse(vm.state.value.isAvailable)

        server.complete(Result.Success(listOf(movieClub)))
        advanceUntilIdle()
        assertTrue(vm.state.value.isAvailable)
        assertTrue(vm.state.value.availabilityConfirmed)
    }

    @Test
    fun theServerOverridesAStaleSavedAnswer() = runTest(dispatcher) {
        val vm = viewModel(
            members = Members(saved = listOf(movieClub), clubs = { Result.Success(listOf(movieClub)) }),
            clubs = Clubs(saved = ClubFeatures(awards = true, funFacts = false), fresh = ClubFeatures(awards = false, funFacts = false)),
        )
        advanceUntilIdle()
        assertFalse(vm.state.value.isAvailable)
        assertTrue(vm.state.value.availabilityConfirmed)
    }

    @Test
    fun bookClubsNeverShowAwards() = runTest(dispatcher) {
        val bookClub = movieClub.copy(type = ClubType.BOOK)
        val vm = viewModel(
            members = Members(saved = listOf(bookClub), clubs = { Result.Success(listOf(bookClub)) }),
            clubs = Clubs(saved = ClubFeatures(awards = true, funFacts = false)),
        )
        advanceUntilIdle()
        assertTrue(vm.state.value.availabilityKnown)
        assertFalse(vm.state.value.isAvailable)
    }

    private fun viewModel(members: Members, clubs: Clubs) =
        AwardsViewModel("club", NoAwards, NoReviews, clubs, members)

    private class Members(
        private val saved: List<Club>?,
        private val clubs: suspend () -> Result<List<Club>, DataError.Remote>,
    ) : MemberRepository {
        override suspend fun savedClubs() = saved
        override suspend fun getClubs(refresh: Boolean) = clubs()
        override suspend fun getMember(refresh: Boolean): Result<Member, DataError.Remote> = Result.Error(DataError.Remote.UNKNOWN)
        override suspend fun createClub(name: String, memberEmail: String, type: ClubType) = unused()
    }

    private class Clubs(
        private val saved: ClubFeatures?,
        private val fresh: ClubFeatures = ClubFeatures(awards = true, funFacts = false),
    ) : ClubRepository {
        override suspend fun savedFeatures(clubSlug: String) = saved
        override suspend fun getFeatures(clubSlug: String, refresh: Boolean): Result<ClubFeatures, DataError.Remote> = Result.Success(fresh)
        override suspend fun getMembers(clubSlug: String, refresh: Boolean): Result<List<Member>, DataError.Remote> = Result.Error(DataError.Remote.UNKNOWN)
        override suspend fun getClubPreview(clubSlug: String): Result<Club, DataError.Remote> = unused()
        override suspend fun generateInviteToken(clubSlug: String): Result<String, DataError.Remote> = unused()
        override suspend fun leaveClub(clubSlug: String): Result<Unit, DataError.Remote> = unused()
        override suspend fun removeMember(clubSlug: String, memberId: String): Result<Unit, DataError.Remote> = unused()
        override suspend fun updateName(clubSlug: String, name: String): Result<Unit, ApiError> = unused()
        override suspend fun updateSlug(clubSlug: String, newSlug: String): Result<String, ApiError> = unused()
        override suspend fun updateFeatures(clubSlug: String, awards: Boolean?, funFacts: Boolean?): Result<ClubFeatures, DataError.Remote> = unused()
        override suspend fun getInviteInfo(token: String): Result<InviteInfo, ApiError> = unused()
        override suspend fun joinClub(token: String): Result<Unit, ApiError> = unused()
    }

    private object NoAwards : AwardsRepository {
        override suspend fun getYears(clubSlug: String): Result<List<Int>, DataError.Remote> = Result.Success(emptyList())
        override suspend fun getAvailableYears(clubSlug: String): Result<List<Int>, DataError.Remote> = unused()
        override suspend fun createYear(clubSlug: String, year: Int, categories: List<String>): Result<Unit, ApiError> = unused()
        override suspend fun deleteYear(clubSlug: String, year: Int): Result<Unit, ApiError> = unused()
        override suspend fun getSeason(clubSlug: String, year: Int): Result<AwardsSeason, DataError.Remote> = unused()
        override suspend fun setStep(clubSlug: String, year: Int, step: AwardsStep): Result<Unit, ApiError> = unused()
        override suspend fun addCategory(clubSlug: String, year: Int, title: String): Result<Unit, ApiError> = unused()
        override suspend fun reorderCategories(clubSlug: String, year: Int, titles: List<String>): Result<Unit, ApiError> = unused()
        override suspend fun renameCategory(clubSlug: String, year: Int, order: List<String>, from: String, to: String): Result<Unit, ApiError> = unused()
        override suspend fun deleteCategory(clubSlug: String, year: Int, title: String): Result<Unit, ApiError> = unused()
        override suspend fun nominate(clubSlug: String, year: Int, category: String, movieId: Int, userId: String): Result<Unit, ApiError> = unused()
        override suspend fun withdrawNomination(clubSlug: String, year: Int, category: String, movieId: Int, userId: String): Result<Unit, ApiError> = unused()
        override suspend fun submitRanking(clubSlug: String, year: Int, category: String, movieIds: List<Int>, userId: String): Result<Unit, ApiError> = unused()
    }

    private object NoReviews : ReviewsRepository {
        override suspend fun getReviews(clubSlug: String, refresh: Boolean): Result<List<Review>, DataError.Remote> = Result.Success(emptyList())
        override suspend fun addReview(clubSlug: String, work: NewWork): Result<Unit, DataError.Remote> = unused()
        override suspend fun removeReview(clubSlug: String, workId: String): Result<Unit, DataError.Remote> = unused()
        override suspend fun updateReviewedDate(clubSlug: String, workId: String, date: LocalDate): Result<Unit, DataError.Remote> = unused()
        override suspend fun saveScore(clubSlug: String, workId: String, userId: String, existingScoreId: String?, score: Double): Result<ScoreSave, DataError.Remote> = unused()
        override suspend fun saveEpisodeScore(clubSlug: String, showWorkId: String, episodeAddress: String, userId: String, score: Double): Result<ScoreSave, DataError.Remote> = unused()
        override suspend fun getSharedReview(clubSlug: String, workId: String): Result<SharedReview, DataError.Remote> = unused()
        override suspend fun getWorkScores(clubSlug: String, workId: String): Result<WorkScores, DataError.Remote> = unused()
        override suspend fun deleteScore(clubSlug: String, scoreId: String): Result<Unit, DataError.Remote> = unused()
        override suspend fun getMyScoredWorks(): Result<List<ScoredWork>, DataError.Remote> = unused()
        override suspend fun generateDiscussionQuestions(clubSlug: String, workId: String): Result<List<String>, DataError.Remote> = unused()
        override suspend fun generateFunFacts(clubSlug: String, workId: String): Result<List<FunFact>, DataError.Remote> = unused()
    }
}

private fun unused(): Nothing = error("not used by the Awards availability check")
