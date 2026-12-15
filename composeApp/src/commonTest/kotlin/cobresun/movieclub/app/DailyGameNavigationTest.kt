package cobresun.movieclub.app

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import cobresun.movieclub.app.app.Route
import cobresun.movieclub.app.app.openDailyGame
import kotlin.test.Test
import kotlin.test.assertEquals

class DailyGameNavigationTest {
    private val today = Route.DailyGame("movie")
    private val pastDay = Route.DailyGame("movie", "2026-11-03")

    private fun stack(vararg routes: NavKey) = NavBackStack(Route.EmptyClubs, *routes)

    @Test
    fun opensOnTopOfOtherScreens() {
        val backStack = stack()
        backStack.openDailyGame(today)
        assertEquals(listOf(Route.EmptyClubs, today), backStack.toList())
    }

    @Test
    fun pastDayGoesOnTopOfToday() {
        val backStack = stack(today)
        backStack.openDailyGame(pastDay)
        assertEquals(listOf(Route.EmptyClubs, today, pastDay), backStack.toList())
    }

    @Test
    fun todayPopsBackToTheGameUnderneath() {
        val backStack = stack(today, pastDay)
        backStack.openDailyGame(today)
        assertEquals(listOf(Route.EmptyClubs, today), backStack.toList())
    }

    @Test
    fun todayLinkLeavesTheArchiveItWasOpenedOver() {
        val archive = Route.DailyGame("movie", archive = true)
        val backStack = stack(archive, pastDay)
        backStack.openDailyGame(today)
        assertEquals(listOf(Route.EmptyClubs, today), backStack.toList())
    }

    @Test
    fun anotherModeReplacesTheGame() {
        val backStack = stack(today)
        val tv = Route.DailyGame("tv")
        backStack.openDailyGame(tv)
        assertEquals(listOf(Route.EmptyClubs, tv), backStack.toList())
    }
}
