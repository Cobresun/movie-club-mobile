package cobresun.movieclub.app.stats.domain

import cobresun.movieclub.app.core.domain.groupThousands
import cobresun.movieclub.app.member.domain.Member
import cobresun.movieclub.app.reviews.domain.Review
import cobresun.movieclub.app.reviews.domain.ScoreScale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Club Wrapped trivia: a question asked just before the card that answers it,
 * ported from the web's `features/wrapped/trivia.ts`. The option order comes
 * from the same seeded generator as the web's, so a year's questions read the
 * same on every visit and every device.
 */

data class TriviaOption(
    val id: String,
    val label: String,
    val imageUrl: String? = null,
    val people: List<Member> = emptyList(),
)

data class Trivia(
    val question: String,
    val options: List<TriviaOption>,
    val answerId: String,
    /** What actually happened, shown once the member has answered. */
    val reveal: String,
)

private const val MAX_OPTIONS = 4
private const val MIN_OPTIONS = 2

/**
 * Averages and gaps are unrounded floats, so two equal-looking results reached
 * by different sums can differ in the last bit. Closer than this is a tie.
 */
private const val TIE_EPSILON = 1e-9

/** "1 hour", "1,240 pages". */
fun countLabel(count: Int, singular: String, plural: String = "${singular}s"): String =
    "${groupThousands(count.toLong())} ${if (count == 1) singular else plural}"

/**
 * A string hash (FNV-1a) feeding a small PRNG (mulberry32), bit for bit the
 * web's, so the options come out in the same order there and here, yet the
 * answer is not always first.
 */
internal fun seededRandom(seed: String): () -> Double {
    var state = -2128831035 // 2166136261 as a signed 32-bit int
    for (char in seed) state = (state xor char.code) * 16777619
    return {
        state += 0x6d2b79f5
        var t = (state xor (state ushr 15)) * (1 or state)
        t = t xor (t + (t xor (t ushr 7)) * (61 or t))
        ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296.0
    }
}

internal fun <T> List<T>.seededShuffle(random: () -> Double): List<T> {
    val shuffled = toMutableList()
    for (index in shuffled.lastIndex downTo 1) {
        val swap = floor(random() * (index + 1)).toInt()
        shuffled[index] = shuffled[swap].also { shuffled[swap] = shuffled[index] }
    }
    return shuffled
}

/** The answer plus up to three distractors, in a seeded order. */
private fun multipleChoice(
    seed: String,
    answer: TriviaOption,
    distractors: List<TriviaOption>,
    question: String,
    reveal: String,
): Trivia? {
    val random = seededRandom(seed)
    val picked = distractors.seededShuffle(random).take(MAX_OPTIONS - 1)
    if (picked.size + 1 < MIN_OPTIONS) return null
    return Trivia(question, (listOf(answer) + picked).seededShuffle(random), answer.id, reveal)
}

/**
 * Wrong answers scaled from the right one. Which set is used varies by seed so
 * the answer is not always the smallest or largest of the sorted options.
 */
private val NUMBER_SPREADS = listOf(
    listOf(1.4, 1.8, 2.4),
    listOf(0.6, 1.4, 1.9),
    listOf(0.5, 0.75, 1.5),
    listOf(0.35, 0.55, 0.75),
)

/** "How many?" with the answer among four distinct counts, smallest first. [unit] is singular. */
fun numberTrivia(seed: String, value: Int, unit: String, question: String, reveal: String): Trivia? {
    if (value <= 0) return null
    val random = seededRandom(seed)
    val spread = NUMBER_SPREADS[floor(random() * NUMBER_SPREADS.size).toInt()]
    val used = linkedSetOf(value)
    for (factor in spread) {
        // Small values round onto each other; step away from the answer until free.
        var candidate = max(1, (value * factor).roundToInt())
        var step = if (factor < 1) -1 else 1
        while (candidate in used) {
            // Stepping down from a tiny total runs out of counts above zero, so turn
            // around and look above the answer instead.
            if (candidate + step <= 0) step = 1
            candidate += step
        }
        used += candidate
    }
    return Trivia(
        question = question,
        options = used.sorted().map { TriviaOption(id = it.toString(), label = countLabel(it, unit)) },
        answerId = value.toString(),
        reveal = reveal,
    )
}

/** "Which did the club rate highest?" */
fun topPickTrivia(seed: String, reviews: List<Review>, noun: String): Trivia? {
    val best = computePicks(reviews).top.firstOrNull() ?: return null
    val bestAverage = best.average ?: 0.0
    fun option(review: Review) = TriviaOption(review.work.id, review.work.title, imageUrl = review.work.imageUrl)
    return multipleChoice(
        seed,
        option(best),
        // A work tied with the best would be a right answer marked wrong.
        reviews.filter { bestAverage - (it.average ?: 0.0) > TIE_EPSILON }.map(::option),
        "Which $noun did the club rate highest?",
        "${best.work.title}, averaging ${bestAverage.toFixed1()}.",
    )
}

private fun memberOption(member: Member) = TriviaOption(member.id, member.firstName, people = listOf(member))

/** "Who had the club's hottest take?" */
fun hotTakeTrivia(seed: String, reviews: List<Review>, members: List<Member>): Trivia? {
    val takes = computeHotTakes(reviews, members)
    val hottest = takes.firstOrNull() ?: return null
    val tied = takes.drop(1)
        .filter { abs(abs(it.gap) - abs(hottest.gap)) < TIE_EPSILON }
        .map { it.member.id }
        .toSet()
    val scorers = members.filter { member -> reviews.any { it.scores.containsKey(member.id) } }
    val verb = if (hottest.gap > 0) "loved" else "panned"
    return multipleChoice(
        seed,
        memberOption(hottest.member),
        scorers.filter { it.id != hottest.member.id && it.id !in tied }.map(::memberOption),
        "Who had the club's hottest take?",
        "${hottest.member.firstName} $verb ${hottest.review.work.title}, giving it " +
            "${ScoreScale.format(hottest.memberScore)} against everyone else's ${hottest.othersAverage.toFixed1()}.",
    )
}

/** "Which two members scored most alike?" */
fun tasteTwinsTrivia(seed: String, reviews: List<Review>, members: List<Member>): Trivia? {
    val pairs = computeMemberPairSimilarities(reviews, members)
    // The first of any tied best, as the web's reduce keeps it.
    val twins = pairs.fold<PairSimilarity, PairSimilarity?>(null) { best, pair ->
        if (best == null || pair.similarityPercent > best.similarityPercent) pair else best
    } ?: return null
    fun option(pair: PairSimilarity) = TriviaOption(
        id = "${pair.memberA.id}:${pair.memberB.id}",
        label = "${pair.memberA.firstName} & ${pair.memberB.firstName}",
        people = listOf(pair.memberA, pair.memberB),
    )
    // Pairs that tie the twins can't be wrong answers.
    val others = pairs.filter { it.similarityPercent < twins.similarityPercent }.map(::option)
    return multipleChoice(
        seed,
        option(twins),
        others,
        "Which two members scored most alike?",
        "${option(twins).label}, ${twins.similarityPercent.roundToInt()}% in sync.",
    )
}

private val Member.firstName: String get() = name.trim().substringBefore(' ').ifBlank { name }
