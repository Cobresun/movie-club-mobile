package cobresun.movieclub.app.core.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage

// The app's image loader registers the animated decoders (ImageLoading.android.kt).
@Composable
actual fun AnimatedImage(url: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale) {
    AsyncImage(model = url, contentDescription = contentDescription, modifier = modifier, contentScale = contentScale)
}
