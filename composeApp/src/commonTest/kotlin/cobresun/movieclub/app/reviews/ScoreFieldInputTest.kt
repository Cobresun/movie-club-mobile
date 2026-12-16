package cobresun.movieclub.app.reviews

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.ui.text.TextRange
import cobresun.movieclub.app.reviews.domain.ScoreScale
import cobresun.movieclub.app.reviews.presentation.ScoreFieldEchoes
import cobresun.movieclub.app.reviews.presentation.ScoreInputTransformation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScoreFieldInputTest {

    private val results = mutableListOf<ScoreScale.Sanitized>()
    private val transformation = ScoreInputTransformation { results += it }

    /** Applies [edit] to a field showing [start] the way a user edit would run. */
    private fun type(start: String, cursor: Int = start.length, edit: TextFieldBuffer.() -> Unit): TextFieldState {
        val state = TextFieldState(start, TextRange(cursor))
        state.edit {
            edit()
            with(transformation) { transformInput() }
        }
        return state
    }

    private fun append(start: String, typed: String) = type(start) {
        placeCursorAtEnd()
        insert(length, typed)
    }

    @Test
    fun validInputPassesThrough() {
        assertEquals("8.5", append("8.", "5").text.toString())
        assertEquals(false, results.single().corrected)
    }

    @Test
    fun partialDecimalIsKept() {
        assertEquals("8.", append("8", ".").text.toString())
    }

    @Test
    fun rejectedCharacterRevertsAndKeepsCursor() {
        val state = type("8.5", cursor = 1) {
            insert(1, "a")
        }
        assertEquals("8.5", state.text.toString())
        assertEquals(TextRange(1), state.selection)
        assertTrue(results.single().corrected)
    }

    @Test
    fun secondDotIsDropped() {
        assertEquals("8.5", append("8.5", ".").text.toString())
        assertTrue(results.single().corrected)
    }

    @Test
    fun thirdDecimalIsDropped() {
        assertEquals("8.25", append("8.25", "1").text.toString())
    }

    @Test
    fun overMaxClampsAndSaysSo() {
        assertEquals("10", append("9", "9").text.toString())
        assertEquals(ScoreScale.Bound.MAX, results.single().clampedTo)
    }

    @Test
    fun commaBecomesDotWithoutShaking() {
        assertEquals("7.", append("7", ",").text.toString())
        assertEquals(false, results.single().corrected)
    }

    @Test
    fun pasteIsSanitized() {
        val state = type("") { insert(0, " 07.555 ") }
        assertEquals("7.55", state.text.toString())
    }

    @Test
    fun selectionOnlyChangeIsIgnored() {
        type("8.5") { selection = TextRange(0) }
        assertTrue(results.isEmpty())
    }

    @Test
    fun echoesOfTypingAreNotApplied() {
        val echoes = ScoreFieldEchoes("")
        echoes.sent("8")
        echoes.sent("8.")
        // The model catches up to "8" while the field already shows "8.".
        assertNull(echoes.textToApply("8", field = "8."))
        assertNull(echoes.textToApply("8.", field = "8."))
    }

    @Test
    fun outsideChangesAreApplied() {
        val echoes = ScoreFieldEchoes("8")
        echoes.sent("8")
        assertEquals("9.5", echoes.textToApply("9.5", field = "8"))
        // The field then reports the applied value back, which is not a new change.
        echoes.sent("9.5")
        assertNull(echoes.textToApply("9.5", field = "9.5"))
        assertEquals("", echoes.textToApply("", field = "9.5"))
    }

    @Test
    fun unchangedModelLeavesFieldAlone() {
        val echoes = ScoreFieldEchoes("7")
        assertNull(echoes.textToApply("7", field = "7.2"))
    }

    @Test
    fun modelEqualToFieldNeedsNoEdit() {
        val echoes = ScoreFieldEchoes("7")
        assertNull(echoes.textToApply("6", field = "6"))
    }
}
