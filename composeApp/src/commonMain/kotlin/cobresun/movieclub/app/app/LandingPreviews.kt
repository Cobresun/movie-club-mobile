package cobresun.movieclub.app.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.awards.domain.AwardsStep
import cobresun.movieclub.app.awards.presentation.components.StepIndicator
import cobresun.movieclub.app.core.presentation.components.MemberAvatar
import cobresun.movieclub.app.theme.WrappedColors
import movieclub.composeapp.generated.resources.Res
import movieclub.composeapp.generated.resources.landing_dune_part_two
import movieclub.composeapp.generated.resources.landing_past_lives
import movieclub.composeapp.generated.resources.landing_perfect_days
import movieclub.composeapp.generated.resources.landing_the_holdovers
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/* The landing pages' previews of the real app (web `components/landing/`). */

/** A rounded card the previews sit in. */
@Composable
internal fun PreviewCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun LandingPoster(poster: DrawableResource, modifier: Modifier = Modifier, landscape: Boolean = false, corner: Dp = 6.dp) {
    Image(
        painterResource(poster),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.aspectRatio(if (landscape) 16f / 9f else 2f / 3f).clip(RoundedCornerShape(corner)),
    )
}

/**
 * A sample club's reviews: everyone's scores side by side, with the ones you
 * haven't earned blurred (web `LandingClubPreview`). The toggle switches between
 * a movie, book and TV club.
 */
@Composable
internal fun LandingClubPreview(modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().semantics { contentDescription = "Preview a club type" }) {
            LANDING_CLUBS.forEachIndexed { index, club ->
                SegmentedButton(
                    selected = index == selected,
                    onClick = { selected = index },
                    shape = SegmentedButtonDefaults.itemShape(index, LANDING_CLUBS.size),
                    icon = {},
                ) { Text(club.pluralLabel, maxLines = 1) }
            }
        }
        AnimatedContent(
            targetState = LANDING_CLUBS[selected],
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "landing-club",
        ) { club -> SampleClub(club) }
        Text(
            "Haven’t scored it yet? Everyone else’s scores stay blurred, so nobody sways your take.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SampleClub(club: LandingClub) {
    PreviewCard(contentPadding = 0.dp) {
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(36.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(club.icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(club.clubName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(club.metaLine, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AvatarStack(LANDING_MEMBERS, 26.dp)
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            club.works.forEach { SampleWorkRow(it, club.landscape) }
        }
    }
}

@Composable
private fun AvatarStack(names: List<String>, size: Dp) {
    val ring = MaterialTheme.colorScheme.surfaceContainerLow
    Row(
        horizontalArrangement = Arrangement.spacedBy(-(size / 3)),
        modifier = Modifier.semantics { contentDescription = "Members: ${names.joinToString()}" },
    ) {
        names.forEach { MemberAvatar(it, null, size = size, modifier = Modifier.border(2.dp, ring, CircleShape).padding(1.dp)) }
    }
}

@Composable
private fun SampleWorkRow(work: LandingWork, landscape: Boolean) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            LandingPoster(work.poster, Modifier.width(if (landscape) 72.dp else 40.dp), landscape)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(work.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(work.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LANDING_MEMBERS.forEach { member ->
                        work.scores[member]?.let { ScoreChip(member, it, hidden = !work.revealed && member != LANDING_YOU) }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Club avg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    work.average.oneDecimal(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .then(if (work.revealed) Modifier else Modifier.blur(5.dp))
                        .semantics { if (!work.revealed) contentDescription = "hidden until you score it" },
                )
            }
        }
    }
}

@Composable
private fun ScoreChip(member: String, score: Double, hidden: Boolean) {
    val you = member == LANDING_YOU
    Row(
        Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (you) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), CircleShape) else Modifier)
            .padding(start = 2.dp, end = 8.dp, top = 2.dp, bottom = 2.dp)
            .clearAndSetSemantics { contentDescription = if (hidden) "$member: hidden" else "$member: ${score.oneDecimal()}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MemberAvatar(member, null, size = 18.dp)
        Text(
            score.oneDecimal(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = if (hidden) Modifier.blur(4.dp) else Modifier,
        )
    }
}

/** Taste similarity, top genres and the toughest critic (web `LandingStatsPreview`). */
@Composable
internal fun LandingStatsPreview(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PreviewCard {
            PreviewHeading("Taste similarity")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                NamedAvatar("Maya")
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("91%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.secondary)
                    Text("similar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                NamedAvatar("Priya")
            }
            Text(
                "Within 0.6 points across 34 shared reviews",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)).padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Text("TOP AGREEMENTS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf("Past Lives" to "9 · 9.5", "Perfect Days" to "8 · 8").forEach { (title, scores) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(scores, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        PreviewCard {
            PreviewHeading("Top genres")
            LANDING_GENRES.forEach { (name, share, fraction) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(56.dp))
                    Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape).background(MaterialTheme.colorScheme.secondary))
                    }
                    Text(share, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(32.dp))
                }
            }
        }
        PreviewCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MemberAvatar("Sam", null, size = 40.dp)
                Column(Modifier.weight(1f)) {
                    Text("TOUGHEST CRITIC", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Sam averages 6.4", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Club average is 7.6", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("−1.2", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@Composable
private fun PreviewHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun NamedAvatar(name: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MemberAvatar(name, null, size = 44.dp)
        Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A category revealed at the ceremony (web `LandingAwardsPreview`). */
@Composable
internal fun LandingAwardsPreview(modifier: Modifier = Modifier) {
    PreviewCard(modifier) {
        StepIndicator(AwardsStep.PRESENTATION)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Best Picture", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).semantics { heading() })
            Text("2026 club awards · 4 ballots", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp),
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LandingPoster(Res.drawable.landing_past_lives, Modifier.width(52.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.EmojiEvents, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WINNER", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.tertiary)
                    }
                    Text("Past Lives", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Ranked first on 3 of 4 ballots", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Points(14, MaterialTheme.colorScheme.tertiary, large = true)
            }
        }
        listOf(Triple("Perfect Days", Res.drawable.landing_perfect_days, 11), Triple("The Holdovers", Res.drawable.landing_the_holdovers, 9))
            .forEachIndexed { index, (title, poster, points) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("${index + 2}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(16.dp))
                    LandingPoster(poster, Modifier.width(24.dp), corner = 3.dp)
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Points(points, MaterialTheme.colorScheme.onSurface, large = false)
                }
            }
    }
}

@Composable
private fun Points(points: Int, color: Color, large: Boolean) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            "$points",
            style = if (large) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = color,
        )
        Spacer(Modifier.width(3.dp))
        Text("pts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Three story cards fanned out (web `LandingWrappedPreview`). Story cards keep
 * their fixed Wrapped colours in either theme, like the real ones.
 */
@Composable
internal fun LandingWrappedPreview(modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(300.dp).semantics { contentDescription = "Sample Wrapped cards" },
        contentAlignment = Alignment.Center,
    ) {
        StoryCard(WrappedColors.Emerald, seen = 3, Modifier.offset(x = 84.dp).rotate(6f)) {
            Spacer(Modifier.weight(1f))
            StoryText("Most divisive", small = true)
            Text("Dune: Part Two", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = WrappedColors.Ink)
            StoryText("Scores ranged from", small = true)
            Text("5.5–8", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = WrappedColors.Ink)
            Spacer(Modifier.weight(1f))
            StoryText("Up next: club trivia", small = true)
        }
        StoryCard(WrappedColors.Rose, seen = 2, Modifier.offset(x = (-84).dp).rotate(-6f)) {
            StoryText("Hot takes", small = false)
            HotTake("Sam", "loved", "The Holdovers", "Gave it 9 · others 7.5")
            HotTake("Priya", "panned", "Dune: Part Two", "Gave it 5.5 · others 7.3")
            Spacer(Modifier.weight(1f))
            StoryText("Tap to continue", small = true)
        }
        StoryCard(WrappedColors.Blue, seen = 1, Modifier) {
            Spacer(Modifier.weight(1f))
            StoryText("In 2026 your club watched", small = false)
            Text("48", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold, color = WrappedColors.Ink)
            Text("movies", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = WrappedColors.Ink)
            Spacer(Modifier.weight(1f))
            StoryText("That’s 91 hours together.", small = true)
        }
    }
}

@Composable
private fun StoryCard(colors: List<Color>, seen: Int, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .width(156.dp)
            .height(260.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(colors))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(4) { index ->
                Box(
                    Modifier.weight(1f).height(2.dp).clip(CircleShape)
                        .background(WrappedColors.Ink.copy(alpha = if (index < seen) 1f else 0.35f)),
                )
            }
        }
        content()
    }
}

@Composable
private fun StoryText(text: String, small: Boolean) {
    Text(
        text,
        style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
        color = WrappedColors.Ink.copy(alpha = 0.85f),
    )
}

@Composable
private fun HotTake(name: String, verb: String, title: String, detail: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(WrappedColors.Backdrop.copy(alpha = 0.3f)).padding(6.dp),
    ) {
        Text("$name $verb", style = MaterialTheme.typography.labelSmall, color = WrappedColors.Ink.copy(alpha = 0.85f))
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = WrappedColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(detail, style = MaterialTheme.typography.labelSmall, color = WrappedColors.Ink.copy(alpha = 0.85f))
    }
}

/** "The little things that make club night easier" (web `LandingExtras`). */
@Composable
internal fun LandingExtras(modifier: Modifier = Modifier) {
    var pick by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExtraCard(
            "Can’t pick a number? Compare.",
            "Score Assist asks which of two films you liked more, then suggests a score that fits everything else you’ve rated.",
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Which did you like more?", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LandingPoster(
                        Res.drawable.landing_perfect_days,
                        Modifier.width(64.dp).border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                            .semantics { contentDescription = "Perfect Days" },
                    )
                    LandingPoster(Res.drawable.landing_dune_part_two, Modifier.width(64.dp).semantics { contentDescription = "Dune: Part Two" })
                }
                Text("Suggested score: 8.4", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ExtraCard(
            "No more “what should we watch?”",
            "Keep a shared watchlist, spin it when nobody can decide, and see where tonight’s movie is streaming.",
        ) {
            val (title, addedBy) = LANDING_PICKS[pick % LANDING_PICKS.size]
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondaryContainer).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Default.Casino, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f).semantics { liveRegionPolite() }) {
                    Text("TONIGHT’S PICK", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("Added by $addedBy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                FilledTonalButton(onClick = { pick += 1 }) { Text("Spin again") }
            }
            Text(
                "${LANDING_PICKS.size - 1} more on the club watchlist",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ExtraCard(
            "Questions ready before the credits roll",
            "Generate discussion questions for any pick, so the conversation goes past “yeah, it was good.”",
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.ChatBubbleOutline, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text("Past Lives", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LANDING_QUESTIONS.forEachIndexed { index, question ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${index + 1}.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.widthIn(min = 14.dp))
                    Text(question, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        ExtraCard(
            "One link in, one link out",
            "Invite members with a single link. Share a review, a list or your stats page with anyone. They don’t need an account to look.",
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Default.Link, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text("Join Thursday Night Film Society", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LandingPoster(Res.drawable.landing_the_holdovers, Modifier.width(32.dp), corner = 3.dp)
                Column(Modifier.weight(1f)) {
                    Text("The Holdovers", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text("Shared from Thursday Night Film Society", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("7.9", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun SemanticsPropertyReceiver.liveRegionPolite() {
    liveRegion = LiveRegionMode.Polite
}

@Composable
private fun ExtraCard(title: String, description: String, figure: @Composable ColumnScope.() -> Unit) {
    PreviewCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = figure,
        )
    }
}

/** Three posters fanned out under the welcome page's headline. */
@Composable
internal fun LandingPosterFan(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(220.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        LandingPoster(Res.drawable.landing_dune_part_two, Modifier.width(118.dp).offset(x = (-78).dp, y = 14.dp).rotate(-9f), corner = 10.dp)
        LandingPoster(Res.drawable.landing_perfect_days, Modifier.width(118.dp).offset(x = 78.dp, y = 14.dp).rotate(9f), corner = 10.dp)
        LandingPoster(Res.drawable.landing_past_lives, Modifier.width(132.dp), corner = 10.dp)
    }
}
