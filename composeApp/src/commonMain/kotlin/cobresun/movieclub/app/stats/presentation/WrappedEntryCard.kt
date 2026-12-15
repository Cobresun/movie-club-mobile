package cobresun.movieclub.app.stats.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.theme.WrappedColors

/**
 * The way into Club Wrapped from the statistics page (web WrappedEntryCard.vue):
 * one chip per released year. Hidden until a year is out. In Wrapped season
 * ([newYear] set) it leads the page in the story gradient and announces the new
 * year; the rest of the year it sits quietly at the end of the page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WrappedEntryCard(years: List<Int>, newYear: Int?, onOpen: (year: Int) -> Unit, modifier: Modifier = Modifier) {
    if (years.isEmpty()) return
    val promoted = newYear != null
    val ink = if (promoted) WrappedColors.Ink else MaterialTheme.colorScheme.onSurface
    val muted = if (promoted) WrappedColors.Ink.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
    val chip = if (promoted) WrappedColors.Ink.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainerHigh
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (promoted) Modifier.background(Brush.linearGradient(WrappedColors.Violet))
                else Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)
            )
            .clickable(onClickLabel = "Open ${years.first()} Wrapped") { onOpen(years.first()) }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                Icons.Outlined.AutoAwesome,
                null,
                tint = if (promoted) ink else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(if (promoted) 28.dp else 22.dp),
            )
            Column {
                Text(
                    "Club Wrapped",
                    style = if (promoted) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                )
                Text(
                    if (newYear != null) "Your $newYear Wrapped is out: relive the club's year as shareable story cards."
                    else "Each year's highlights as shareable story cards.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            years.forEach { year ->
                Text(
                    "$year",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(chip)
                        .semantics { contentDescription = "$year Wrapped" }
                        .clickable { onOpen(year) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/**
 * Last year's Wrapped, announced above the reviews for the first two weeks of
 * January (web WrappedSeasonBanner.vue). Composed by the club screen, which
 * passes the year only in season.
 */
@Composable
fun WrappedSeasonBanner(newYear: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val ink = WrappedColors.Ink
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(WrappedColors.Violet))
            .clickable(onClickLabel = "Open $newYear Wrapped", onClick = onOpen)
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.AutoAwesome, null, tint = ink, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text("Your $newYear Wrapped is here", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink)
            Text(
                "Relive the club's year as shareable story cards.",
                style = MaterialTheme.typography.bodyMedium,
                color = ink.copy(alpha = 0.8f),
            )
        }
        Text(
            "Open",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = ink,
            modifier = Modifier
                .clip(CircleShape)
                .background(ink.copy(alpha = 0.15f))
                .clickable(onClickLabel = "Open $newYear Wrapped", onClick = onOpen)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
