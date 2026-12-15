package cobresun.movieclub.app.reviews.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.toAsyncResult
import cobresun.movieclub.app.core.domain.onSuccess
import cobresun.movieclub.app.reviews.domain.ReviewFact
import cobresun.movieclub.app.reviews.domain.ReviewFacts
import cobresun.movieclub.app.reviews.domain.ReviewsRepository
import cobresun.movieclub.app.reviews.domain.SharedReview
import cobresun.movieclub.app.reviews.domain.ReviewTree
import cobresun.movieclub.app.reviews.domain.ShowNode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SharedReviewState(
    val review: AsyncResult<SharedReview> = AsyncResult.Loading,
    val fact: ReviewFact? = null,
    /**
     * For a TV show, the show as the club sees it in the app: each member's show score or
     * their average over the episodes they scored, and its seasons (web #652).
     */
    val show: ShowNode? = null,
)

/** A shared review link for a club you're not in: the public page, read-only. */
class SharedReviewViewModel(
    private val clubSlug: String,
    private val workId: String,
    private val reviewsRepository: ReviewsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SharedReviewState())
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(review = AsyncResult.Loading) }
            val result = reviewsRepository.getSharedReview(clubSlug, workId)
            _state.update {
                it.copy(
                    review = result.toAsyncResult()
                )
            }
        }
        // The reviews list is public too, so the page shows the same spotlight fact the club sees.
        viewModelScope.launch {
            reviewsRepository.getReviews(clubSlug).onSuccess { reviews ->
                _state.update {
                    it.copy(
                        fact = ReviewFacts.compute(reviews, workId),
                        show = ReviewTree.buildShows(reviews).firstOrNull { show -> show.workId == workId },
                    )
                }
            }
        }
    }
}
