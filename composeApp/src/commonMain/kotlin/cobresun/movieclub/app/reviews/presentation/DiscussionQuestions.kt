package cobresun.movieclub.app.reviews.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Web `DiscussionQuestions`: numbered AI questions, always offered (web #625). */
@Composable
internal fun DiscussionQuestions(state: AiGenerated<String>, noun: String, onGenerate: () -> Unit) {
    AiGeneratedList(
        state = state,
        title = "Discussion questions",
        what = "discussion questions",
        noun = "questions",
        mediaNoun = noun,
        onGenerate = onGenerate,
    ) { i, question ->
        AiItemCard {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                Text(question, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
