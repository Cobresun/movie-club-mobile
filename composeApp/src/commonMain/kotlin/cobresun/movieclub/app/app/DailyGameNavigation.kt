package cobresun.movieclub.app.app

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.presentation.DailyGameScreenRoot
import kotlinx.datetime.LocalDate

/**
 * Opens Reelated at [route]. From inside the game, a past day goes on top of today's
 * puzzle (so back returns to it), while another past day or mode replaces the game on
 * top, and today's pops back to the one underneath (taking the link's archive flag): back always leaves the game for
 * wherever it was opened from.
 */
fun NavBackStack<NavKey>.openDailyGame(route: Route.DailyGame) {
    val top = lastOrNull() as? Route.DailyGame ?: return push(route)
    val below = getOrNull(lastIndex - 1) as? Route.DailyGame
    when {
        route.date == null && below?.mode == route.mode && below.date == null -> {
            pop()
            // A link to the archive (or away from it) still gets its own entry.
            if (below != route) set(lastIndex, route)
        }
        top.date == null && route.date != null && top.mode == route.mode -> add(route)
        else -> set(lastIndex, route)
    }
}

/**
 * The Reelated entry for a nav host: the signed-in club stack or, signed out, the
 * top-level one. [onStartClub] is the finished game's call to start a club (signed out).
 */
fun EntryProviderScope<NavKey>.dailyGameEntry(
    backStack: NavBackStack<NavKey>,
    signedIn: Boolean,
    onStartClub: () -> Unit = {},
) {
    entry<Route.DailyGame> { route ->
        DailyGameScreenRoot(
            mode = DailyGameMode.fromClubType(route.mode),
            date = route.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            signedIn = signedIn,
            openArchive = route.archive,
            onBack = { backStack.pop() },
            onOpen = { mode, date -> backStack.openDailyGame(Route.DailyGame(mode.clubType, date?.toString())) },
            onStartClub = onStartClub,
        )
    }
}

/** The route a Reelated link opens. */
fun DeepLink.DailyGame.toRoute(): Route.DailyGame = Route.DailyGame(mode, date, archive)
