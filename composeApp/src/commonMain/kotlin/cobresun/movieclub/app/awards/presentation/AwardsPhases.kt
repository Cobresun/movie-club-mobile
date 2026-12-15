package cobresun.movieclub.app.awards.presentation

import cobresun.movieclub.app.awards.domain.AwardsStep
import cobresun.movieclub.app.awards.domain.NOMINATIONS_PER_MEMBER

/** Copy for each phase of a season (web `AWARDS_PHASES`). */
data class AwardsPhase(
    val label: String,
    /** What members do during the phase, shown under the progress bar. */
    val description: String,
    /** One line on the phase for the "How awards work" overview. */
    val summary: String,
    val next: PhaseTransition? = null,
    /** Reopening the phase before this one. Only phases `AwardsStep.previous` allows have one. */
    val previous: PhaseTransition? = null,
)

/** A move to a neighbouring phase: where it goes, its button, and what it means for the club. */
data class PhaseTransition(val step: AwardsStep, val label: String, val confirm: String)

/**
 * `Completed` is the ceremony after every category has been revealed, so it
 * shares the ceremony's label; revealing the last category is what moves the
 * season there, so no button does.
 */
val AwardsStep.phase: AwardsPhase
    get() = when (this) {
        AwardsStep.CATEGORIES -> AwardsPhase(
            label = "Categories",
            description = "Decide which awards you're handing out. Add your own or pick from the suggestions, then drag them into the order you'll present them. You can come back and change them after nominations open.",
            summary = "Choose the awards you're handing out, like Best Picture or Funniest Movie.",
            next = PhaseTransition(
                AwardsStep.NOMINATIONS,
                "Open nominations",
                "Everyone can start nominating. If you think of another category later, you can come back to this step without losing anyone's nominations.",
            ),
        )
        AwardsStep.NOMINATIONS -> AwardsPhase(
            label = "Nominations",
            description = "Everyone nominates at least one (and up to $NOMINATIONS_PER_MEMBER) of the movies the club reviewed this year in every category. Your picks stay private until voting opens, which happens once everyone is done.",
            summary = "Everyone picks up to $NOMINATIONS_PER_MEMBER of the year's reviewed movies in each category. Picks stay private until voting.",
            next = PhaseTransition(
                AwardsStep.RANKINGS,
                "Start voting",
                "Nominations close and everyone sees the nominees. If someone wants to change a pick, you can reopen nominations.",
            ),
            previous = PhaseTransition(
                AwardsStep.CATEGORIES,
                "Back to categories",
                "Nominating pauses while the club changes the categories. Nominations already made are kept, except in a category you remove.",
            ),
        )
        AwardsStep.RANKINGS -> AwardsPhase(
            label = "Voting",
            description = "Put each category's nominees in order, most deserving first, and save. Once everyone has voted, the ceremony can start; the nominee with the best total rank across everyone's ballots wins.",
            summary = "Everyone ranks each category's nominees. The best total rank wins.",
            next = PhaseTransition(
                AwardsStep.PRESENTATION,
                "Start the ceremony",
                "Voting closes so the winners can be revealed. This is the one step that can't be undone.",
            ),
            previous = PhaseTransition(
                AwardsStep.NOMINATIONS,
                "Reopen nominations",
                "Voting pauses so members can change their picks. Saved ballots are kept, except in a category whose nominees change, which everyone ranks again.",
            ),
        )
        AwardsStep.PRESENTATION -> AwardsPhase(
            label = "Ceremony",
            description = "Get the club together and reveal the winners one category at a time. Once every category is revealed, the awards are complete.",
            summary = "Get together and reveal the winners one category at a time.",
        )
        AwardsStep.COMPLETED -> AwardsPhase(
            label = "Ceremony",
            description = "The winners are in.",
            summary = "The winners are in.",
        )
    }

/** The phases the "How awards work" overview walks through (web `PHASE_STEPS`). */
val guideSteps: List<AwardsStep> = AwardsStep.visible

/** "A", "A and B", "A, B and C" (web `listNames`). */
fun listNames(names: List<String>): String =
    if (names.size > 1) "${names.dropLast(1).joinToString(", ")} and ${names.last()}" else names.firstOrNull().orEmpty()
