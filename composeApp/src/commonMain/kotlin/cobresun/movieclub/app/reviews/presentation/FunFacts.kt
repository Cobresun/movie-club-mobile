package cobresun.movieclub.app.reviews.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.reviews.domain.FunFact

/**
 * Web `FunFacts` (#712, experimental): AI trivia about how the work was made and facts its
 * makers revealed, each under its kind. Shown when the club turns fun facts on.
 */
@Composable
internal fun FunFacts(state: AiGenerated<FunFact>, noun: String, onGenerate: () -> Unit) {
    AiGeneratedList(
        state = state,
        title = "Fun facts & trivia",
        what = "fun facts",
        noun = "facts",
        mediaNoun = noun,
        onGenerate = onGenerate,
        collapsible = true,
    ) { _, fact ->
        AiItemCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    if (fact.kind == FunFact.Kind.TRIVIA) Icons.Outlined.Lightbulb else Icons.Outlined.Visibility,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    if (fact.kind == FunFact.Kind.TRIVIA) "TRIVIA" else "REVEALED",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Text(fact.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
