package cobresun.movieclub.app.core.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

/**
 * A network image that plays when animated (GIF, animated WebP), such as a comment's
 * GIF. Android decodes with Coil's animated decoders; iOS, where Coil only decodes a
 * still frame, steps through Skia's codec. Sized like `Image`: with one side fixed, the
 * other follows the image's aspect ratio once it loads.
 */
@Composable
expect fun AnimatedImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
)
