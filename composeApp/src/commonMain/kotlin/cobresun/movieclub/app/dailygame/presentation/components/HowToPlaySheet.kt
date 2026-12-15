package cobresun.movieclub.app.dailygame.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.core.presentation.components.AppBottomSheet
import cobresun.movieclub.app.core.presentation.components.ShimmerBox
import cobresun.movieclub.app.core.presentation.components.rememberAppSheetState
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import kotlinx.coroutines.launch

/** "How to play" (web rules modal), as a sheet. */
@Composable
fun HowToPlaySheet(mode: DailyGameMode, poolSize: Int, onDismiss: () -> Unit) {
    val sheetState = rememberAppSheetState()
    val scope = rememberCoroutineScope()
    val noun = mode.noun
    val rules = listOf(
        "There is one mystery $noun a day, drawn from $poolSize well-known ${noun}s. You can guess any of them.",
        "Each guess gets a rank: #1 is the answer, #2 the next most similar $noun, and so on down to #$poolSize.",
        "${mode.similarityRule} Nothing you can't see counts.",
        "Each guess's year chip points to when the answer came out, later or earlier, and whether it's from the " +
            "same decade. Only a shared decade counts towards the rank.",
        "Stuck? A hint reveals a $noun halfway between your best guess and the answer. Your progress is saved on " +
            "this device, so you can come back to it.",
    )
    AppBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "How to play",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            rules.forEach { rule ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                    Text(rule, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Button(
                onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } },
                modifier = Modifier.align(Alignment.End),
            ) { Text("Got it") }
        }
    }
}

/**
 * The board before a first guess, as placeholders (web `DailyGameSkeleton`): the title,
 * the blurb, the buttons, then the guess field and its Hint button, so nothing shifts
 * when the puzzle lands.
 */
@Composable
fun DailyGameSkeleton(name: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading $name" },
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShimmerBox(Modifier.fillMaxWidth(0.6f).height(36.dp))
            ShimmerBox(Modifier.fillMaxWidth().height(16.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.7f).height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerBox(Modifier.width(140.dp).height(44.dp), shape = MaterialTheme.shapes.extraLarge)
                ShimmerBox(Modifier.width(110.dp).height(44.dp), shape = MaterialTheme.shapes.extraLarge)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShimmerBox(Modifier.weight(1f).height(56.dp))
            ShimmerBox(Modifier.width(96.dp).height(56.dp))
        }
    }
}
