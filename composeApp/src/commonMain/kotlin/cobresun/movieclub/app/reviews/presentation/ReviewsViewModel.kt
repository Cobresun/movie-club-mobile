package cobresun.movieclub.app.reviews.presentation

import cobresun.movieclub.app.core.platform.viewerRegion
import cobresun.movieclub.app.filters.domain.ClubFilters
import cobresun.movieclub.app.providers.domain.WatchProvidersRepository
import kotlinx.coroutines.coroutineScope
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cobresun.movieclub.app.club.domain.ClubRepository
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.ClubType
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.reviews.domain.FunFact
import cobresun.movieclub.app.core.domain.NewWork
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.toAsyncResult
import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.WorkDetailsRepository
import cobresun.movieclub.app.core.domain.onError
import cobresun.movieclub.app.core.domain.onSuccess
import cobresun.movieclub.app.core.domain.ShareLinks
import cobresun.movieclub.app.filters.domain.FilterQuery
import kotlinx.datetime.LocalDate
import cobresun.movieclub.app.core.presentation.UiMessage
import cobresun.movieclub.app.core.presentation.toUiMessage
import cobresun.movieclub.app.lists.domain.ListsRepository
import cobresun.movieclub.app.member.domain.MemberRepository
import cobresun.movieclub.app.reviews.domain.MemberScore
import cobresun.movieclub.app.reviews.domain.Review
import cobresun.movieclub.app.reviews.domain.ReviewCommentsRepository
import cobresun.movieclub.app.reviews.domain.ReviewSortState
import cobresun.movieclub.app.reviews.domain.ReviewsRepository
import cobresun.movieclub.app.reviews.domain.ScoreSave
import cobresun.movieclub.app.reviews.domain.ScoreScale
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import cobresun.movieclub.app.core.domain.TvAddress
import cobresun.movieclub.app.core.domain.WorkType
import cobresun.movieclub.app.reviews.domain.ReviewTree
import cobresun.movieclub.app.reviews.domain.TvSeasonRepository
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock



class ReviewsViewModel(
    private val clubSlug: String,
    private val savedStateHandle: SavedStateHandle,
    private val reviewsRepository: ReviewsRepository,
    private val commentsRepository: ReviewCommentsRepository,
    private val memberRepository: MemberRepository,
    private val clubRepository: ClubRepository,
    private val listsRepository: ListsRepository,
    private val workDetailsRepository: WorkDetailsRepository,
    private val watchProvidersRepository: WatchProvidersRepository,
    private val tvSeasonRepository: TvSeasonRepository,
) : ViewModel() {

    // The search text and open details sheet survive process death like the selected tab does.
    private val _state = MutableStateFlow(
        ReviewsState(
            clubSlug = clubSlug,
            filterQuery = FilterQuery(text = savedStateHandle.get<String>(KEY_QUERY).orEmpty()),
            detail = savedStateHandle.get<String>(KEY_DETAIL)?.let { ReviewDetailState(it) },
            tv = TvListState(today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()),
        )
    )
    val state = _state.asStateFlow()

    private val scorePolls = mutableMapOf<String, Job>()

    /** AI answers by work id, kept for this visit (web caches them per work too). */
    private val generatedQuestions = mutableMapOf<String, List<String>>()
    private val generatedFunFacts = mutableMapOf<String, List<FunFact>>()

    private val _events = MutableSharedFlow<ReviewsEvent>(extraBufferCapacity = 8)

    private val comments = CommentThread(
        scope = viewModelScope,
        repository = commentsRepository,
        clubSlug = clubSlug,
        open = { _state.value.detail?.let { it.workId to it.thread } },
        me = { _state.value.members.firstOrNull { it.id == _state.value.currentUserId } },
        update = { workId, transform -> updateDetail(workId) { it.copy(thread = transform(it.thread)) } },
        onError = { error, action -> emitError(error, action) },
    )
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            clubRepository.observeFeatures(clubSlug)
                .collect { features -> _state.update { it.copy(funFactsEnabled = features.funFacts) } }
        }
        loadContext()
        loadReviews(initial = true)
        _state.value.detail?.let { loadDetail(it.workId) }
    }

    fun onAction(action: ReviewsAction) {
        when (action) {
            ReviewsAction.Shown -> loadUpNext()
            ReviewsAction.StartUpNextReview -> startUpNextReview()
            ReviewsAction.Refresh -> {
                if (_state.value.clubName.isBlank()) loadContext()
                loadReviews(initial = false)
                loadUpNext(refresh = true)
                _state.value.detail?.let { loadDetail(it.workId) }
            }

            is ReviewsAction.Filter -> {
                savedStateHandle[KEY_QUERY] = action.query.text
                _state.update { it.copy(filterQuery = action.query) }
            }
            is ReviewsAction.Sort -> _state.update { it.copy(sortState = ReviewSortState(action.option, descending = true)) }

            ReviewsAction.ToggleSortDirection -> _state.update {
                it.copy(sortState = it.sortState.copy(descending = !it.sortState.descending))
            }

            is ReviewsAction.AddReview -> addReview(action.work)
            is ReviewsAction.ShowPending -> showPending(action.work)
            is ReviewsAction.RemoveReview -> removeReview(action.work)
            is ReviewsAction.Share -> share(action.work)
            ReviewsAction.RetryComments -> comments.retry()

            is ReviewsAction.OpenDetail -> {
                savedStateHandle[KEY_DETAIL] = action.workId
                _state.update { s ->
                    // Opening a TV show's details (Up Next, a fresh add) opens its row too.
                    val show = s.review(action.workId)?.let(s::showOf)
                    s.copy(
                        detail = detailState(action.workId),
                        tv = if (show == null) s.tv else s.tv.copy(openShowIds = s.openShowIds + show.showId),
                    )
                }
                loadDetail(action.workId)
            }

            ReviewsAction.CloseDetail -> {
                savedStateHandle.remove<String>(KEY_DETAIL)
                _state.update { it.copy(detail = null) }
            }
            is ReviewsAction.SaveScore -> saveScore(action.workId, action.score)
            is ReviewsAction.SaveEpisodeScore -> saveEpisodeScore(action.showWorkId, action.address, action.score)
            is ReviewsAction.ToggleShow -> _state.update { s ->
                val open = s.openShowIds
                s.copy(tv = s.tv.copy(openShowIds = if (action.showId in open) open - action.showId else open + action.showId))
            }
            is ReviewsAction.SelectSeason -> {
                _state.update { s -> s.copy(tv = s.tv.copy(selectedSeasons = s.tv.selectedSeasons + (action.showId to action.seasonNumber))) }
                loadSeason(action.showId, action.seasonNumber)
            }
            is ReviewsAction.LoadSeason -> loadSeason(action.showId, action.seasonNumber)
            is ReviewsAction.JustAddedSeen -> _state.update { s ->
                s.copy(tv = s.tv.copy(justAddedShowIds = s.tv.justAddedShowIds - action.showId))
            }
            is ReviewsAction.SetReviewedDate -> setReviewedDate(action.workId, action.date)
            is ReviewsAction.ChangeAddedBy -> changeAddedBy(action.workId, action.userId)
            is ReviewsAction.DeleteScore -> deleteScore(action.workId)
            is ReviewsAction.RevealScores -> _state.update { it.copy(revealedWorkIds = it.revealedWorkIds + action.workId) }
            is ReviewsAction.AddComment -> comments.add(action.content, action.spoiler, action.gifId)
            is ReviewsAction.EditComment -> comments.edit(action.commentId, action.content, action.spoiler, action.gifId)
            is ReviewsAction.DeleteComment -> comments.delete(action.commentId)
            ReviewsAction.GenerateQuestions -> generateQuestions()
            ReviewsAction.GenerateFunFacts -> generateFunFacts()
        }
    }

    /** The connection is back: reload what's on screen without a refresh spinner. */
    fun reloadQuietly() {
        if (_state.value.clubName.isBlank()) loadContext()
        viewModelScope.launch { fetchReviews() }
        loadUpNext()
        _state.value.detail?.let { loadDetail(it.workId) }
    }

    /** Called when a work arrives from the lists tab. */
    fun refreshQuietly() {
        loadReviews(initial = false)
        loadUpNext(refresh = true)
    }

    /**
     * Up Next, work included (web #657: no `all-items` download to find it). On each show
     * this is the shared copy unless it's over a minute old or a list write since renewed
     * it, so tab switches are free.
     */
    private fun loadUpNext(refresh: Boolean = false) {
        viewModelScope.launch {
            listsRepository.getUpNext(clubSlug, refresh).onSuccess { up -> _state.update { it.copy(upNextWork = up.work) } }
        }
    }

    /**
     * Web UpNextCard "Review": moves the pinned work from its list into reviews
     * (so it leaves the list rather than being duplicated), then opens its detail
     * sheet, where score entry lives.
     */
    private fun startUpNextReview() {
        val item = _state.value.upNext ?: return
        if (_state.value.startingUpNext != null) return
        _state.update { it.copy(startingUpNext = item) }
        showPending(item.work)
        viewModelScope.launch {
            val moved = when (val listId = listsRepository.getReviewsListId(clubSlug)) {
                is Result.Success -> listsRepository.moveItem(clubSlug, item.listId, item.work.id, listId.data)
                is Result.Error -> listId
            }
            when (moved) {
                is Result.Success -> {
                    _state.update { s -> s.copy(upNextWork = s.upNextWork?.takeUnless { it.work.id == item.work.id }) }
                    _events.tryEmit(ReviewsEvent.ListsChanged)
                    fetchReviews()
                    if (_state.value.review(item.work.id) != null) onAction(ReviewsAction.OpenDetail(item.work.id))
                }
                is Result.Error -> {
                    clearPending("$PENDING_WORK_PREFIX${item.work.externalId ?: item.work.title}")
                    message("Failed to add \"${item.work.title}\" to reviews. Please try again.")
                }
            }
            _state.update { it.copy(startingUpNext = null) }
        }
    }

    private fun loadContext() {
        viewModelScope.launch {
            memberRepository.getClubs().onSuccess { clubs ->
                clubs.firstOrNull { it.slug == clubSlug }?.let { club -> _state.update { it.copy(clubType = club.type, clubName = club.name) } }
            }
        }
        viewModelScope.launch {
            memberRepository.getMember().onSuccess { me -> _state.update { it.copy(currentUserId = me.id) } }
        }
        viewModelScope.launch {
            clubRepository.getMembers(clubSlug).onSuccess { members -> _state.update { it.copy(members = members) } }
        }
        // Lands in observeFeatures (init), which also follows Club settings' toggles.
        viewModelScope.launch { val _ = clubRepository.getFeatures(clubSlug) }
    }

    private fun loadMyScoredWorks() {
        viewModelScope.launch {
            reviewsRepository.getMyScoredWorks().onSuccess { works -> _state.update { it.copy(myScoredWorks = works) } }
        }
    }

    private fun loadReviews(initial: Boolean) {
        viewModelScope.launch {
            if (initial) {
                // Paint the reviews kept from last time at once, then revalidate below.
                val saved = reviewsRepository.savedReviews(clubSlug)
                _state.update { it.copy(reviews = if (saved != null) AsyncResult.Success(saved) else AsyncResult.Loading) }
            } else {
                _state.update { it.copy(isRefreshing = true) }
            }
            // The first load shares the copy the club's other tabs are fetching.
            fetchReviews(refresh = !initial)
            _state.update { it.copy(isRefreshing = false) }
            // Only score entry reads the member's scores (Score Assist, copying a score from
            // another club), so they load once the reviews have painted (web #657).
            if (initial || _state.value.myScoredWorks.isEmpty()) loadMyScoredWorks()
            loadFilterIndexes(refresh = !initial)
        }
    }

    /**
     * The cast and streaming filters' indexes load after the reviews, never ahead of
     * first paint (web #663, #686), and the services' logos after those.
     */
    private suspend fun loadFilterIndexes(refresh: Boolean) = coroutineScope {
        val type = _state.value.clubType
        if (type == ClubType.MOVIE) {
            launch {
                workDetailsRepository.getCastNames(clubSlug, refresh).onSuccess { names -> _state.update { it.copy(castNames = names) } }
            }
        }
        val region = viewerRegion()
        if (region != null && ClubFilters.hasStreaming(type)) {
            launch {
                workDetailsRepository.getStreamingServices(clubSlug, region, refresh).onSuccess { services ->
                    _state.update { it.copy(streamingServices = services) }
                    if (services.isNotEmpty() && _state.value.streamingLogos.isEmpty()) {
                        watchProvidersRepository.getServiceLogos(region)
                            .onSuccess { logos -> _state.update { it.copy(streamingLogos = logos) } }
                    }
                }
            }
        }
    }

    private suspend fun fetchReviews(refresh: Boolean = true) {
        when (val result = reviewsRepository.getReviews(clubSlug, refresh)) {
            is Result.Success -> {
                _state.update { s ->
                    val landed = result.data.mapNotNull { it.work.externalId }.toSet()
                    // A show that was pending opens, glowing, the moment it lands, ready to score.
                    val landedShows = s.pendingWorks
                        .filter { it.type == WorkType.TV && it.externalId in landed }
                        .mapNotNull { it.externalId }
                    s.copy(
                        reviews = AsyncResult.Success(result.data),
                        pendingWorks = s.pendingWorks.filter { it.externalId !in landed },
                        tv = if (landedShows.isEmpty()) s.tv else s.tv.copy(
                            openShowIds = s.openShowIds + landedShows,
                            justAddedShowIds = s.tv.justAddedShowIds + landedShows,
                        ),
                    )
                }
                promotePreviewDetail()
                pollLoadingShows()
            }
            is Result.Error -> if (_state.value.reviews is AsyncResult.Success) {
                emitError(result.error, "refresh reviews") { loadReviews(initial = false) }
            } else {
                _state.update { it.copy(reviews = AsyncResult.Error(dataError = result.error)) }
            }
        }
    }

    /**
     * An episode's details opened as a preview switch to the real work in place once a
     * score has listed it, so its comments and the rest become available.
     */
    private fun promotePreviewDetail() {
        val key = _state.value.detail?.workId ?: return
        val address = ReviewTree.previewAddress(key) ?: return
        val listed = (_state.value.reviews as? AsyncResult.Success)?.data
            ?.firstOrNull { it.work.type == WorkType.TV && it.work.externalId == address.format() } ?: return
        savedStateHandle[KEY_DETAIL] = listed.work.id
        _state.update { it.copy(detail = it.detail?.copy(workId = listed.work.id, details = AsyncResult.Loading)) }
        loadDetail(listed.work.id)
    }

    private var loadingShowsPoll: Job? = null

    /**
     * A show the server has but whose TMDB seasons haven't cached yet has nothing to open;
     * look again shortly, a few times, so it fills in without a pull to refresh.
     */
    private fun pollLoadingShows() {
        if (_state.value.loadingShows.isEmpty() || loadingShowsPoll?.isActive == true) return
        loadingShowsPoll = viewModelScope.launch {
            repeat(LOADING_SHOW_POLLS) {
                delay(LOADING_SHOW_POLL_MS)
                val result = reviewsRepository.getReviews(clubSlug, refresh = true)
                if (result is Result.Success) {
                    _state.update { it.copy(reviews = AsyncResult.Success(result.data)) }
                    if (_state.value.loadingShows.isEmpty()) return@launch
                }
            }
        }
    }

    private fun loadSeason(showId: String, seasonNumber: Int) {
        val key = TvListState.seasonKey(showId, seasonNumber)
        val current = _state.value.tv.seasonEpisodes[key]
        if (current is AsyncResult.Success || current is AsyncResult.Loading) return
        _state.update { s -> s.copy(tv = s.tv.copy(seasonEpisodes = s.tv.seasonEpisodes + (key to AsyncResult.Loading))) }
        viewModelScope.launch {
            val result = tvSeasonRepository.getEpisodes(showId, seasonNumber).toAsyncResult()
            _state.update { s -> s.copy(tv = s.tv.copy(seasonEpisodes = s.tv.seasonEpisodes + (key to result))) }
        }
    }

    private fun loadDetail(workId: String) {
        // An episode nobody has scored has no work yet: nothing to fetch or comment on.
        if (ReviewTree.previewAddress(workId) != null) {
            updateDetail(workId) { it.copy(details = AsyncResult.Success(null)) }
            return
        }
        viewModelScope.launch {
            val result = workDetailsRepository.getWorkDetails(clubSlug, workId)
            updateDetail(workId) {
                it.copy(
                    details = result.toAsyncResult()
                )
            }
        }
        comments.load(workId)
    }

    private fun updateDetail(workId: String, transform: (ReviewDetailState) -> ReviewDetailState) {
        _state.update { s -> if (s.detail?.workId == workId) s.copy(detail = transform(s.detail)) else s }
    }

    private fun updateReview(workId: String, transform: (Review) -> Review) {
        _state.update { s ->
            val list = (s.reviews as? AsyncResult.Success)?.data ?: return@update s
            var changed = false
            val next = list.map { review ->
                if (review.work.id != workId) review else transform(review).also { if (it != review) changed = true }
            }
            // An unchanged review (e.g. a score poll tick with nothing new) emits nothing,
            // so the grid, filters and open sheet aren't recomputed for it.
            if (changed) s.copy(reviews = AsyncResult.Success(next)) else s
        }
    }

    /**
     * Puts [work] at the top of the grid as a pending card until it shows up in
     * a refetch (web `addPendingReview`). Expires on its own in case the write
     * that adds it fails somewhere we don't hear about.
     */
    private fun showPending(work: Work) {
        val pending = work.copy(id = "$PENDING_WORK_PREFIX${work.externalId ?: work.title}")
        _state.update { s -> s.copy(pendingWorks = listOf(pending) + s.pendingWorks.filter { it.id != pending.id }) }
        viewModelScope.launch {
            delay(PENDING_EXPIRY_MS)
            clearPending(pending.id)
        }
    }

    private fun clearPending(id: String) {
        _state.update { s -> s.copy(pendingWorks = s.pendingWorks.filter { it.id != id }) }
    }

    private fun addReview(work: NewWork) {
        val pendingId = "$PENDING_WORK_PREFIX${work.externalId}"
        showPending(
            Work(
                id = "", type = work.type, title = work.title, addedAt = "", addedDate = null,
                imageUrl = work.imageUrl, externalId = work.externalId, addedByUserId = null, details = null,
            )
        )
        viewModelScope.launch {
            reviewsRepository.addReview(clubSlug, work)
                .onSuccess {
                    message("Added ${work.title} to reviews")
                    loadReviews(initial = false)
                }
                .onError { error ->
                    clearPending(pendingId)
                    if (error == DataError.Remote.UNKNOWN) message("Couldn't add ${work.title}. It may already be reviewed.")
                    else emitError(error, "add ${work.title}") { addReview(work) }
                }
        }
    }

    private fun removeReview(work: Work) {
        val before = _state.value.reviews
        _state.update { s ->
            s.copy(
                reviews = (s.reviews as? AsyncResult.Success)?.let { r -> AsyncResult.Success(r.data.filter { it.work.id != work.id }) } ?: s.reviews,
                detail = if (s.detail?.workId == work.id) null else s.detail,
            )
        }
        viewModelScope.launch {
            reviewsRepository.removeReview(clubSlug, work.id)
                .onSuccess { message("Removed ${work.title} from reviews") }
                .onError { error ->
                    _state.update { it.copy(reviews = before) }
                    emitError(error, "remove ${work.title}")
                }
        }
    }

    private fun share(work: Work) {
        _events.tryEmit(ReviewsEvent.Share(ShareLinks.review(clubSlug, work.id), work.title))
    }

    private fun saveScore(workId: String, score: Double) {
        val userId = _state.value.currentUserId ?: run {
            message("Still loading your profile. Try again in a moment.")
            return
        }
        if (!ScoreScale.isValid(score)) {
            message("Scores go from 0 to 10.")
            return
        }
        val review = _state.value.review(workId) ?: return
        val existing = review.scoreOf(userId)
        updateReview(workId) { it.withScore(userId, MemberScore(existing?.id ?: MemberScore.PENDING_ID, userId, score)) }
        updateDetail(workId) { it.copy(isSavingScore = true) }
        viewModelScope.launch {
            reviewsRepository.saveScore(clubSlug, workId, userId, existing?.id, score)
                .onSuccess { saved ->
                    if (saved == ScoreSave.QUEUED) {
                        message("You're offline. Your ${ScoreScale.format(score)} will be saved when you reconnect.")
                        return@onSuccess
                    }
                    message("Score saved: ${ScoreScale.format(score)}")
                    loadMyScoredWorks()
                    // The poll's first tick brings back the server's score id and average,
                    // so there's no need to refetch (and re-map) every review.
                    startScorePoll(workId)
                }
                .onError { error ->
                    updateReview(workId) { review }
                    emitError(error, "save your score") { saveScore(workId, score) }
                    fetchReviews()
                }
            updateDetail(workId) { it.copy(isSavingScore = false) }
        }
    }

    /**
     * Scores an episode nobody has scored yet, through its show (web `scoreThroughShow`).
     * It shows as pending on its row until the refetch lists it as a work.
     */
    private fun saveEpisodeScore(showWorkId: String, address: TvAddress, score: Double) {
        val userId = _state.value.currentUserId ?: run {
            message("Still loading your profile. Try again in a moment.")
            return
        }
        if (!ScoreScale.isValid(score)) {
            message("Scores go from 0 to 10.")
            return
        }
        val key = address.format()
        _state.update { s -> s.copy(tv = s.tv.copy(pendingEpisodeScores = s.tv.pendingEpisodeScores + (key to score))) }
        fun settle() {
            // A later save on the same episode owns the entry now; leave it be.
            _state.update { s ->
                if (s.tv.pendingEpisodeScores[key] != score) s
                else s.copy(tv = s.tv.copy(pendingEpisodeScores = s.tv.pendingEpisodeScores - key))
            }
        }
        viewModelScope.launch {
            reviewsRepository.saveEpisodeScore(clubSlug, showWorkId, key, userId, score)
                .onSuccess { saved ->
                    if (saved == ScoreSave.QUEUED) {
                        message("You're offline. Your ${ScoreScale.format(score)} will be saved when you reconnect.")
                        return@onSuccess
                    }
                    message("Score saved: ${ScoreScale.format(score)}")
                    loadMyScoredWorks()
                    fetchReviews()
                    settle()
                    // Everyone else's scores on it stream in, as after any save.
                    _state.value.detailReview(ReviewTree.previewKey(address))
                        ?.takeIf { ReviewTree.previewAddress(it.work.id) == null }
                        ?.let { startScorePoll(it.work.id) }
                }
                .onError { error ->
                    settle()
                    emitError(error, "save your score") { saveEpisodeScore(showWorkId, address, score) }
                }
        }
    }

    /**
     * After you score, briefly poll the work's scores so everyone else's (scored
     * around the same time in a synchronized session) stream in without a manual
     * refresh. Mirrors web `startScorePoll`: up to 10 tries 500ms apart, stopping
     * early once every member has scored; a new save on the work restarts it.
     */
    private fun startScorePoll(workId: String) {
        scorePolls.remove(workId)?.cancel()
        scorePolls[workId] = viewModelScope.launch {
            repeat(SCORE_POLL_ATTEMPTS) {
                delay(SCORE_POLL_INTERVAL_MS)
                val result = reviewsRepository.getWorkScores(clubSlug, workId)
                if (result is Result.Success) {
                    updateReview(workId) { it.withScores(result.data) }
                    val members = _state.value.members
                    if (members.isNotEmpty() && members.all { it.id in result.data.scores }) return@launch
                }
                // A failed tick is transient; a later one may succeed.
            }
        }.also { job -> job.invokeOnCompletion { if (scorePolls[workId] === job) scorePolls.remove(workId) } }
    }

    private fun setReviewedDate(workId: String, date: LocalDate) {
        val review = _state.value.review(workId) ?: return
        if (review.work.addedDate == date) return
        updateReview(workId) { it.copy(work = it.work.copy(addedDate = date)) }
        viewModelScope.launch {
            reviewsRepository.updateReviewedDate(clubSlug, workId, date)
                .onSuccess { message("Reviewed date updated") }
                .onError { error ->
                    updateReview(workId) { review }
                    emitError(error, "change the date")
                }
            // Quietly (no refresh spinner): the server's timestamp re-sorts the grid.
            fetchReviews()
        }
    }

    /**
     * Web `useUpdateReviewAddedBy`: the sheet shows the new adder at once and goes back if
     * the server says no; the reviews refetch either way.
     */
    private fun changeAddedBy(workId: String, userId: String?) {
        val review = _state.value.review(workId) ?: return
        val previous = review.work.addedByUserId
        if (previous == userId) return
        updateReview(workId) { it.copy(work = it.work.copy(addedByUserId = userId)) }
        viewModelScope.launch {
            val result = when (val listId = listsRepository.getReviewsListId(clubSlug)) {
                is Result.Success -> listsRepository.setAddedBy(clubSlug, listId.data, workId, userId)
                is Result.Error -> listId
            }
            result.onError { error ->
                // Only undo our own change: a reload since may have brought a newer one.
                if (_state.value.review(workId)?.work?.addedByUserId == userId) {
                    updateReview(workId) { it.copy(work = it.work.copy(addedByUserId = previous)) }
                }
                emitError(error, "change who added ${review.work.title}") { changeAddedBy(workId, userId) }
            }
            fetchReviews()
        }
    }

    private fun deleteScore(workId: String) {
        val userId = _state.value.currentUserId ?: return
        val review = _state.value.review(workId) ?: return
        val existing = review.scoreOf(userId) ?: return
        if (existing.id == MemberScore.PENDING_ID) {
            if (_state.value.detail?.takeIf { it.workId == workId }?.isSavingScore == true) {
                // Optimistic score from a save still in flight; there's no server id to delete yet.
                message("Still saving your score. Try again in a moment.")
                return
            }
            // A score queued offline that never reached the server: just forget it.
            updateReview(workId) { it.withScore(userId, null) }
            viewModelScope.launch {
                reviewsRepository.discardQueuedScore(clubSlug, workId)
                message("Your score was removed")
            }
            return
        }
        // A poll left over from an earlier save would write server snapshots over the removal.
        scorePolls.remove(workId)?.cancel()
        updateReview(workId) { it.withScore(userId, null) }
        viewModelScope.launch {
            reviewsRepository.deleteScore(clubSlug, existing.id)
                // The optimistic removal already recomputed the average.
                .onSuccess { message("Your score was removed") }
                .onError { error ->
                    updateReview(workId) { review }
                    emitError(error, "remove your score")
                    fetchReviews()
                }
        }
    }

    private fun generateQuestions() = generate(
        cache = generatedQuestions,
        get = { it.questions },
        set = { detail, questions -> detail.copy(questions = questions) },
    ) { workId -> reviewsRepository.generateDiscussionQuestions(clubSlug, workId) }

    private fun generateFunFacts() = generate(
        cache = generatedFunFacts,
        get = { it.funFacts },
        set = { detail, facts -> detail.copy(funFacts = facts) },
    ) { workId -> reviewsRepository.generateFunFacts(clubSlug, workId) }

    /**
     * One model request for the open sheet's work, never retried (each is a model call).
     * The answer is kept for this visit, so reopening the sheet shows it again, like web.
     */
    private fun <T> generate(
        cache: MutableMap<String, List<T>>,
        get: (ReviewDetailState) -> AiGenerated<T>,
        set: (ReviewDetailState, AiGenerated<T>) -> ReviewDetailState,
        request: suspend (workId: String) -> Result<List<T>, DataError.Remote>,
    ) {
        val detail = _state.value.detail ?: return
        if (get(detail).isLoading) return
        val workId = detail.workId
        updateDetail(workId) { set(it, get(it).copy(isLoading = true)) }
        viewModelScope.launch {
            when (val result = request(workId)) {
                is Result.Success -> {
                    cache[workId] = result.data
                    updateDetail(workId) { set(it, AiGenerated(items = result.data)) }
                }
                is Result.Error -> updateDetail(workId) { set(it, get(it).copy(isLoading = false, failed = true)) }
            }
        }
    }

    /** Opens [workId]'s sheet with whatever the AI already generated for it this visit. */
    private fun detailState(workId: String) = ReviewDetailState(
        workId,
        questions = AiGenerated(items = generatedQuestions[workId]),
        funFacts = AiGenerated(items = generatedFunFacts[workId]),
    )

    private fun message(text: String) {
        _events.tryEmit(ReviewsEvent.Message(UiMessage(text)))
    }

    private fun emitError(error: DataError.Remote, action: String, retry: (() -> Unit)? = null) {
        _events.tryEmit(ReviewsEvent.Message(error.toUiMessage(action, retry)))
    }
}

private const val PENDING_WORK_PREFIX = "pending-work:"
private const val PENDING_EXPIRY_MS = 15_000L
private const val SCORE_POLL_ATTEMPTS = 10
private const val LOADING_SHOW_POLLS = 5
private const val LOADING_SHOW_POLL_MS = 3_000L
private const val SCORE_POLL_INTERVAL_MS = 500L

private const val KEY_QUERY = "reviews_query"
private const val KEY_DETAIL = "reviews_detail_work_id"
