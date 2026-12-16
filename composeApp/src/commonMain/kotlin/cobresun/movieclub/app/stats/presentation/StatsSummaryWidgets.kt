package cobresun.movieclub.app.stats.presentation

import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.fillMaxSize
import cobresun.movieclub.app.core.domain.groupThousands
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.core.domain.ClubType
import cobresun.movieclub.app.core.presentation.components.ShrinkThenWrap
import cobresun.movieclub.app.core.presentation.components.Poster
import cobresun.movieclub.app.core.presentation.components.equalColumns
import cobresun.movieclub.app.stats.domain.SecondaryTotal
import cobresun.movieclub.app.core.domain.config
import androidx.compose.material.icons.outlined.LiveTv
import cobresun.movieclub.app.stats.domain.StatTotals
import cobresun.movieclub.app.stats.domain.TotalsRow
import cobresun.movieclub.app.stats.domain.comparisonText
import cobresun.movieclub.app.stats.domain.secondaryTotal
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import cobresun.movieclub.app.stats.domain.WorkStat
import cobresun.movieclub.app.stats.domain.toFixed1
import kotlin.math.round

/* Headline numbers and club records at the top of the statistics page. */

// --- Totals ------------------------------------------------------------------

/**
 * How much the club got through (web `StatsWidget`): the picked year's totals
 * above the all-time ones, so both stay in view. Opens on the latest year, the
 * question the page is most often opened to answer.
 */
@Composable
internal fun StatTotalsSection(totals: StatTotals, clubType: ClubType, modifier: Modifier = Modifier) {
    val (reveal, animateIn) = rememberReveal()
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    val year = picked?.takeIf { it in totals.byYear } ?: totals.years.firstOrNull()
    CompositionLocalProvider(LocalAnimateIn provides animateIn) {
        Column(modifier.fillMaxWidth().then(reveal), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (totals.years.size > 1) {
                SegmentedToggle(
                    options = totals.years.map { it to "$it" },
                    selected = year,
                    onSelect = { picked = it },
                    scrollable = totals.years.size > 4,
                    modifier = if (totals.years.size > 4) Modifier else Modifier.fillMaxWidth(),
                )
            }
            year?.let { totals.byYear[it] }?.let { row ->
                TotalsTiles(row, clubType)
                row.comparisonText()?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TotalsTiles(totals.allTime, clubType)
        }
    }
}

@Composable
private fun TotalsTiles(row: TotalsRow, clubType: ClubType) {
    val period = row.year?.let { "in $it" } ?: "all time"
    val summary = row.summary
    val secondary = clubType.secondaryTotal
    val showSecondary = when (secondary) {
        SecondaryTotal.WATCH_TIME -> true
        SecondaryTotal.PAGES_READ -> !secondary.hideWhenZero || summary.pageCount > 0
        null -> false
    }
    val tileCount = 1 + (if (showSecondary) 1 else 0) + (if (summary.clubAverage != null) 1 else 0)
    // Equal-width tiles that share the row's height, so the one with a "you rated" line
    // doesn't stand taller than its neighbours.
    Grid(config = { equalColumns(tileCount); columnGap(10.dp) }, modifier = Modifier.fillMaxWidth()) {
        val works = rememberCountUp(summary.workCount)
        SummaryTile(
            icon = clubType.countIcon(),
            value = groupThousands(works.toLong()),
            label = "${clubType.countLabel()} $period",
            detail = row.yourCount?.let { "you rated $it" },
            modifier = Modifier.fillMaxSize(),
        )
        if (showSecondary) when (secondary) {
            SecondaryTotal.WATCH_TIME -> {
                val minutes = rememberCountUp(summary.runtimeMinutes)
                val totalHours = summary.runtimeMinutes / 60
                val days = if (totalHours > 24) (totalHours / 24.0).let { round(it).toInt() } else 0
                SummaryTile(
                    icon = Icons.Outlined.Schedule,
                    value = "${minutes / 60}h ${minutes % 60}m",
                    label = (if (days > 0) "watch time (${plural(days, "day")})" else "watch time") + " $period",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            SecondaryTotal.PAGES_READ -> {
                val pages = rememberCountUp(summary.pageCount)
                SummaryTile(Icons.Outlined.Description, groupThousands(pages.toLong()), "pages read $period", Modifier.fillMaxSize())
            }
            null -> Unit
        }
        summary.clubAverage?.let {
            SummaryTile(Icons.Outlined.StarOutline, fmt(it), "avg score $period", Modifier.fillMaxSize(), accent = scoreColor())
        }
    }
}

private fun ClubType.countIcon(): ImageVector = when (this) {
    ClubType.MOVIE -> Icons.Outlined.Movie
    ClubType.BOOK -> Icons.AutoMirrored.Outlined.MenuBook
    ClubType.TV -> Icons.Outlined.LiveTv
}

/** Web `clubTypeStats(type).countLabel`. */
private fun ClubType.countLabel(): String = config.stats.countLabel

@Composable
private fun SummaryTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    detail: String? = null,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
        // Long totals ("1,204h 30m") shrink to fit a narrow tile; at large text sizes,
        // where even the smallest size is too wide, the minutes wrap under the hours.
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            autoSize = ShrinkThenWrap(minFontSize = 14.sp, maxFontSize = MaterialTheme.typography.headlineSmall.fontSize),
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// --- Records -----------------------------------------------------------------

@Composable
internal fun ClubRecordsCard(model: StatsModel) {
    val records = model.records ?: return
    StatCard("Club Records") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RecordTile("Highest Rated", records.highest, records.highest.value.toFixed1(), goodColor(), Modifier.weight(1f))
            RecordTile("Lowest Rated", records.lowest, records.lowest.value.toFixed1(), badColor(), Modifier.weight(1f))
            records.mostDivisive?.let {
                RecordTile("Most Divisive", it, "±${it.value.toFixed1()} spread", scoreColor(), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RecordTile(label: String, stat: WorkStat, value: String, color: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Poster(stat.work.imageUrl, stat.work.title, Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
        Text(stat.work.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        ValuePill(value, color)
    }
}


/** Shown above the widgets while there's too little data for most of them to say much. */
@Composable
fun FewReviewsHint(count: Int, clubType: ClubType) {
    val noun = clubType.config.noun
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.StarOutline, null, tint = MaterialTheme.colorScheme.secondary)
        Text(
            "Just getting started: ${plural(count, "scored $noun")} so far. Records, taste matches and trends fill in as the club scores more.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}
