package cobresun.movieclub.app.core.presentation.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Text

/**
 * Text in a narrow column that wraps only between words: a word too wide for a
 * line ends in "…" instead of breaking in the middle ("Kretschm…", not
 * "Kr / etschmann"), and anything past [maxLines] ellipsizes the last line.
 */
@Composable
fun WordWrapText(
    text: String,
    style: TextStyle,
    maxLines: Int,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val lines = remember(text, style, width, maxLines, measurer) {
            wordLines(text, maxLines) { candidate ->
                measurer.measure(candidate, style, softWrap = false, maxLines = 1).size.width <= width
            }
        }
        Column {
            lines.forEach { line ->
                Text(
                    line,
                    style = style,
                    color = color,
                    textAlign = textAlign,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Splits [text] into at most [maxLines] lines at spaces, filling each line with as
 * many words as [fits]; the last line takes whatever is left.
 */
internal fun wordLines(text: String, maxLines: Int, fits: (String) -> Boolean): List<String> {
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val lines = mutableListOf<String>()
    var i = 0
    while (i < words.size && lines.size < maxLines) {
        if (lines.size == maxLines - 1) {
            lines += words.drop(i).joinToString(" ")
            break
        }
        var line = words[i++]
        while (i < words.size && fits("$line ${words[i]}")) line += " " + words[i++]
        lines += line
    }
    return lines
}
