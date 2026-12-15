package cobresun.movieclub.app.core.domain

enum class WorkType(val value: String) {
    MOVIE("movie"),
    BOOK("book"),

    /** A TV show or one of its episodes (web #542); seasons are never works. */
    TV("tv");

    companion object {
        /** A type this app doesn't know yet reads as a movie rather than dropping the work. */
        fun from(value: String?): WorkType = entries.firstOrNull { it.value == value } ?: MOVIE
    }
}

/** A club's works are always of the type matching the club (1:1). */
val ClubType.workType: WorkType
    get() = when (this) {
        ClubType.MOVIE -> WorkType.MOVIE
        ClubType.BOOK -> WorkType.BOOK
        ClubType.TV -> WorkType.TV
    }

/** The club type whose works are of this type. */
val WorkType.clubType: ClubType
    get() = when (this) {
        WorkType.MOVIE -> ClubType.MOVIE
        WorkType.BOOK -> ClubType.BOOK
        WorkType.TV -> ClubType.TV
    }
