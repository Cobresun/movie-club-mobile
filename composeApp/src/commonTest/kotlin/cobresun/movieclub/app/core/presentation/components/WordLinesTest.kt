package cobresun.movieclub.app.core.presentation.components

import kotlin.test.Test
import kotlin.test.assertEquals

class WordLinesTest {
    /** A line fits when it has at most [chars] characters. */
    private fun fitsIn(chars: Int): (String) -> Boolean = { it.length <= chars }

    @Test
    fun breaksOnlyBetweenWords() {
        assertEquals(listOf("Thomas", "Kretschmann"), wordLines("Thomas Kretschmann", 2, fitsIn(8)))
    }

    @Test
    fun keepsWordsTogetherWhileTheyFit() {
        assertEquals(listOf("Liz Cooper"), wordLines("Liz Cooper", 2, fitsIn(12)))
        assertEquals(listOf("Cris", "Johnson / Frank Cadillac"), wordLines("Cris Johnson / Frank Cadillac", 2, fitsIn(10)))
    }

    @Test
    fun singleLineTakesEverything() {
        assertEquals(listOf("Jim Beaver"), wordLines("  Jim   Beaver ", 1, fitsIn(3)))
    }

    @Test
    fun blankGivesNoLines() {
        assertEquals(emptyList(), wordLines("   ", 2, fitsIn(10)))
    }
}
