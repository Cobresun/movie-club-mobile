package cobresun.movieclub.app.reviews.domain

/** One AI-generated fact about a work (web `FunFact`, #712). */
data class FunFact(val kind: Kind, val text: String) {
    enum class Kind {
        /** How it was made or received. */
        TRIVIA,

        /** Something its makers disclosed about the story or characters: may spoil it. */
        REVEALED,
    }
}
