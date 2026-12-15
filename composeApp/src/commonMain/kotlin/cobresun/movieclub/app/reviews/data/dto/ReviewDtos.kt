package cobresun.movieclub.app.reviews.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** A work on the reviews list with a score map keyed by user id plus a synthetic `"average"`. */
@Serializable
data class ReviewItemDto(
    val id: String,
    val type: String = "movie",
    val title: String,
    val createdDate: String,
    val imageUrl: String? = null,
    val externalId: String? = null,
    /** Who put the work up for review (web #619); null when nobody in particular did. */
    val addedBy: String? = null,
    /**
     * The work this is a child of: a TV episode's show (web #542). A child is on the
     * reviews list only through its parent; its `createdDate` is its first score's.
     */
    val parentId: String? = null,
    val scores: Map<String, ScoreDto> = emptyMap(),
    val externalData: JsonElement? = null,
)

@Serializable
data class ScoreDto(
    val id: String,
    val score: Double,
    @SerialName("created_date") val createdDate: String? = null,
)

/**
 * With [childExternalId] (a TV address, `"95396:1:4"`) the score is for that episode of
 * show [workId], which the server creates as a work on its first score (web #542).
 */
@Serializable
data class ScoreCreateDto(val score: Double, val workId: String, val childExternalId: String? = null)

@Serializable
data class ScoreUpdateDto(val score: Double)

@Serializable
data class ListInsertBodyDto(
    val type: String,
    val title: String,
    val externalId: String,
    val imageUrl: String? = null,
)

@Serializable
data class CommentDto(
    val id: String,
    val workId: String,
    val userId: String,
    val userName: String = "",
    val userImage: String? = null,
    /** Empty when the comment is only a GIF. */
    val content: String = "",
    /** A GIPHY id (web #692); see `ReviewComment.gifUrl`. */
    val gifId: String? = null,
    val createdDate: String,
    val spoiler: Boolean = false,
)

/**
 * Add and edit bodies. An edit replaces text and GIF together: leaving [gifId] out
 * removes the comment's GIF, so edits pass the GIF they keep. The server needs text or a GIF.
 */
@Serializable
data class CommentBodyDto(val content: String, val spoiler: Boolean, val gifId: String? = null)

@Serializable
data class DiscussionQuestionsDto(val questions: List<String> = emptyList())

/** `POST reviews/:workId/fun-facts` (web #712). */
@Serializable
data class FunFactsDto(val facts: List<FunFactDto> = emptyList())

/** `kind` is "trivia" (making-of, reception) or "revealed" (disclosed story facts). */
@Serializable
data class FunFactDto(val kind: String = "", val text: String = "")

@Serializable
data class AddedDateBodyDto(val addedDate: String)

/** One work the signed-in member has scored, in any of their clubs (`GET /api/member/scores`). */
@Serializable
data class MemberScoredWorkDto(
    val workId: String,
    val clubId: String,
    val clubName: String = "",
    val clubSlug: String = "",
    val type: String = "movie",
    val title: String,
    val imageUrl: String? = null,
    val externalId: String? = null,
    val externalData: JsonElement? = null,
    val score: Double,
    val scoredDate: String = "",
)

/** `GET /api/club/:slug/reviews/:workId/shared` (public). */
@Serializable
data class SharedReviewDto(
    /** Review rows left-joined on the work: `user_id`/`score` are null when nobody scored. */
    val reviews: List<SharedReviewRowDto> = emptyList(),
    val members: List<SharedMemberDto> = emptyList(),
    val comments: List<CommentDto> = emptyList(),
    val work: SharedWorkDto,
    val clubName: String = "Movie Club",
)

@Serializable
data class SharedReviewRowDto(
    @SerialName("user_id") val userId: String? = null,
    /** Numeric, but tolerated as a string in case the driver serialises it that way. */
    val score: JsonElement? = null,
    @SerialName("created_date") val createdDate: String? = null,
)

@Serializable
data class SharedMemberDto(val id: String, val name: String = "", val image: String? = null)

@Serializable
data class SharedWorkDto(
    val id: String,
    val title: String,
    val type: String = "movie",
    val imageUrl: String? = null,
    val externalId: String? = null,
    val externalData: JsonElement? = null,
)
