package cobresun.movieclub.app.core.presentation.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import cobresun.movieclub.app.core.domain.WorkType

const val POSTER_ASPECT = 2f / 3f

/** A TV episode's still (TMDB's 16:9). */
const val STILL_ASPECT = 16f / 9f

/**
 * The type of work the posters below show, so a missing cover shows the right
 * icon. Provided per club; a club's works all share its type.
 */
val LocalWorkType = compositionLocalOf { WorkType.MOVIE }

/** Web's per-type icon from the clubType registry (`clubTypeIcon`). */
fun WorkType.icon(): ImageVector = when (this) {
    WorkType.MOVIE -> Icons.Outlined.Movie
    WorkType.BOOK -> Icons.AutoMirrored.Outlined.MenuBook
    WorkType.TV -> Icons.Outlined.Tv
}

/**
 * A 2:3 poster/cover with rounded corners. Shows a shimmer while loading and a
 * titled placeholder when there is no image or it fails to load.
 */
@Composable
fun Poster(
    imageUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    highlighted: Boolean = false,
    workType: WorkType = LocalWorkType.current,
    /** Width over height: 2:3 for posters, [STILL_ASPECT] for an episode's still. */
    aspect: Float = POSTER_ASPECT,
) {
    val highlightColor = MaterialTheme.colorScheme.secondary
    Box(
        modifier = modifier
            .aspectRatio(aspect)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (imageUrl.isNullOrBlank()) {
            PosterPlaceholder(title, workType)
        } else {
            // AsyncImage, not SubcomposeAsyncImage: a subcomposition per grid cell is
            // costly while scrolling. The shimmer/placeholder sit beside it by state.
            var state by remember(imageUrl) { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }
            when (state) {
                is AsyncImagePainter.State.Error -> PosterPlaceholder(title, workType)
                is AsyncImagePainter.State.Success -> Unit
                else -> ShimmerBox(Modifier.fillMaxSize())
            }
            AsyncImage(
                model = imageUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onState = { state = it },
            )
        }
        if (highlighted) {
            Box(
                Modifier
                    .fillMaxSize()
                    .border(2.dp, highlightColor, shape)
            )
        }
    }
}

@Composable
private fun PosterPlaceholder(title: String, workType: WorkType) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.surfaceContainerLow,
                    )
                )
            )
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = workType.icon(),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
            modifier = Modifier.size(40.dp).align(Alignment.TopCenter).padding(top = 8.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A softly pulsing placeholder block used for loading skeletons. */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.small) {
    val transition = rememberInfiniteTransition()
    val alpha = transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
    )
    // outlineVariant: the same gray as surfaceVariant in dark, but a step deeper in light,
    // where surfaceVariant's pulse barely showed against the background.
    val color = MaterialTheme.colorScheme.outlineVariant
    // The pulse is read in the draw phase only, so it redraws without recomposing.
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind { drawRect(color, alpha = alpha.value) }
    )
}

/** Circular member avatar with an initial fallback. */
@Composable
fun Avatar(
    name: String,
    imageUrl: String?,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().firstOrNull()?.uppercase() ?: "?",
            style = if (size < 28.dp) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Vertical scrim for text over imagery. */
fun bottomScrim(color: Color, startFraction: Float = 0.35f): Brush =
    Brush.verticalGradient(
        0f to Color.Transparent,
        startFraction to Color.Transparent,
        1f to color,
    )
