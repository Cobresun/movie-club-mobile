package cobresun.movieclub.app.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.core.presentation.rememberReducedMotion
import cobresun.movieclub.app.dailygame.domain.DAILY_GAME_NAME
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.presentation.DailyGameLandingPreview
import cobresun.movieclub.app.theme.AppTheme
import kotlinx.coroutines.launch
import movieclub.composeapp.generated.resources.Res
import movieclub.composeapp.generated.resources.logo
import org.jetbrains.compose.resources.painterResource

/**
 * The signed-out welcome (web `HomeView`, redesigned around previews of the real
 * app): a swipeable set of pages, each showing one part of the app with a made-up
 * club, and a "Start your club" button that stays put underneath.
 */
private enum class LandingPage { WELCOME, SCORES, STATISTICS, AWARDS, WRAPPED, EXTRAS, REELATED, GET_STARTED }

@Composable
fun LandingPageScreen(
    onAuthClick: () -> Unit,
    /** Reelated, playable without an account (web landing "Play today's Reelated"). */
    onPlayDailyGame: (DailyGameMode) -> Unit = {},
) {
    val pages = LandingPage.entries
    val pager = rememberPagerState { pages.size }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(painterResource(Res.drawable.logo), contentDescription = null, modifier = Modifier.size(32.dp))
            Text("Movie Club", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onAuthClick) { Text("Sign in") }
        }

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            key = { pages[it].name },
        ) { index ->
            // Each page scrolls on its own when the preview runs taller than the screen.
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (pages[index]) {
                    LandingPage.WELCOME -> WelcomePage(onPlayDailyGame = { onPlayDailyGame(DailyGameMode.MOVIE) })
                    LandingPage.SCORES -> {
                        Showcase(
                            eyebrow = "Scores",
                            title = "Everyone’s ratings, side by side.",
                            body = "Score what your club watches or reads, then see how everyone else scored it.",
                        )
                        LandingClubPreview()
                    }
                    LandingPage.STATISTICS -> {
                        Showcase(
                            eyebrow = "Statistics",
                            title = "Find your taste twin. Expose the toughest critic.",
                            body = "Every score feeds your club’s stats. See who agrees with whom, which picks split the room, the genres you keep coming back to, and how your club stacks up against the critics.",
                        )
                        LandingStatsPreview()
                    }
                    LandingPage.AWARDS -> {
                        Showcase(
                            eyebrow = "Club awards",
                            title = "Run your own awards season.",
                            body = "At the end of the year, invent your categories, nominate from everything you watched, and vote. Movie Club tallies the ballots and hands out the trophies at your ceremony.",
                        )
                        LandingAwardsPreview()
                    }
                    LandingPage.WRAPPED -> {
                        Showcase(
                            eyebrow = "Wrapped",
                            title = "Your club’s year, told in stories.",
                            body = "Each year gets a tap-through recap: what you watched, who agreed, the hottest takes, the most divisive pick and a trivia round to close it out.",
                        )
                        LandingWrappedPreview()
                    }
                    LandingPage.EXTRAS -> {
                        PageTitle("The little things that make club night easier")
                        LandingExtras()
                    }
                    LandingPage.REELATED -> DailyGameLandingPreview(onPlay = onPlayDailyGame)
                    LandingPage.GET_STARTED -> GetStartedPage()
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PageDots(pager)
            Button(
                onClick = onAuthClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp).heightIn(min = 52.dp),
            ) {
                Text(
                    if (pages[pager.currentPage] == LandingPage.GET_STARTED) "Start your club" else "Start your club — it’s free",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.WelcomePage(onPlayDailyGame: () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics { contentDescription = "Club types: ${LANDING_CLUBS.joinToString { it.pluralLabel }}" },
    ) {
        LANDING_CLUBS.forEach { club ->
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clearAndSetSemantics { },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(club.icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                Text(club.pluralLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Text(
        "The book club for movies. Every opinion on the record.",
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.semantics { heading() },
    )
    Text(
        "Score what your club watches, see everyone’s ratings side by side, find out who shares your taste, and crown the year’s best at your own awards night.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // Web puts this beside "Start your club"; here that button stays pinned below the pages.
    OutlinedButton(
        onClick = onPlayDailyGame,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Icon(Icons.Outlined.SportsEsports, contentDescription = null, modifier = Modifier.size(20.dp))
        Text("Play today’s $DAILY_GAME_NAME", modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
    }
    Spacer(Modifier.height(8.dp))
    LandingPosterFan()
}

@Composable
private fun GetStartedPage() {
    PageTitle("Up and running before the trailers end")
    LANDING_STEPS.forEachIndexed { index, step ->
        Row(
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "${index + 1}",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 28.dp).clearAndSetSemantics { },
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(step.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(step.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Text(
        "Your next club night deserves a scoreboard.",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().semantics { heading() },
    )
    Text(
        "Free for your whole club.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** A page's small all-caps label, headline and blurb (web `LandingShowcase`). */
@Composable
private fun Showcase(eyebrow: String, title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            eyebrow.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.secondary,
        )
        PageTitle(title)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PageTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { heading() },
    )
}

/** Where you are in the pages; tapping a dot jumps there. */
@Composable
private fun PageDots(pager: PagerState) {
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()
    Row(
        Modifier.semantics { contentDescription = "Page ${pager.currentPage + 1} of ${pager.pageCount}" },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pager.pageCount) { index ->
            val selected = index == pager.currentPage
            val width by animateDpAsState(if (selected) 20.dp else 8.dp)
            val color by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            )
            // A 24dp touch target around each dot; the row as a whole is the swipe target.
            Box(
                Modifier
                    .size(width = width + 8.dp, height = 24.dp)
                    .clip(CircleShape)
                    .clearAndSetSemantics { }
                    .clickable(interactionSource = null, indication = null) {
                        scope.launch { if (reduced) pager.scrollToPage(index) else pager.animateScrollToPage(index) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(width).height(8.dp).clip(CircleShape).background(color))
            }
        }
    }
}

@Preview
@Composable
fun LandingPageScreenPreview() {
    AppTheme {
        LandingPageScreen(onAuthClick = {})
    }
}
