package cobresun.movieclub.app.reviews.presentation

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import cobresun.movieclub.app.reviews.domain.ScoreScale

/**
 * Keeps typed score text valid with [ScoreScale.sanitize]: strips stray
 * characters, extra dots and decimals, and clamps to the scale. An edit that
 * sanitizes back to the text already shown is undone (cursor untouched);
 * otherwise the field shows the corrected text. [onResult] hears about every
 * text edit so the dial can shake or explain a clamp.
 */
internal class ScoreInputTransformation(
    private val onResult: (ScoreScale.Sanitized) -> Unit,
) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (changes.changeCount == 0) return // selection only
        val typed = asCharSequence().toString()
        val result = ScoreScale.sanitize(typed)
        when (result.value) {
            typed -> Unit
            originalText.toString() -> revertAllChanges()
            else -> replace(0, length, result.value)
        }
        onResult(result)
    }
}

/**
 * Tells the score field which model updates to copy into it. The view model
 * owns the score and catches up with typing a frame or more later, so a model
 * value the field itself [sent] is an echo and must not overwrite newer typing.
 * Anything else (a dial drag, a Score Assist pick, a reset after saving) is
 * applied.
 */
internal class ScoreFieldEchoes(initialModel: String) {
    private var lastModel = initialModel
    private val pending = ArrayDeque<String>()

    fun sent(value: String) {
        pending.addLast(value)
        if (pending.size > MAX_PENDING) pending.removeFirst()
    }

    /** The text to put in the field for [model], or null to leave it alone. */
    fun textToApply(model: String, field: String): String? {
        if (model == lastModel) return null
        lastModel = model
        val echo = pending.indexOf(model)
        if (echo >= 0) {
            repeat(echo + 1) { pending.removeFirst() }
            return null
        }
        pending.clear()
        return model.takeIf { it != field }
    }

    private companion object {
        const val MAX_PENDING = 16
    }
}
