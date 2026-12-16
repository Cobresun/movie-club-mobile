package cobresun.movieclub.app.core.presentation.components

import androidx.compose.foundation.layout.GridConfigurationScope
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.ui.unit.dp

/**
 * Cache window for the long, scrolling poster grids and lists (Reviews, Lists, a shared
 * list, Add search results, nominations): composes the cards half a screen ahead, also
 * while idle, so their posters are already loading before they scroll in, and keeps a
 * quarter screen behind for quick back-and-forth. Pass it as `cacheWindow =` on the
 * `LazyVerticalGrid`/`LazyColumn`. Short or non-poster lists keep Compose's default.
 */
val PosterCacheWindow: LazyLayoutCacheWindow = LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.25f)

/**
 * [count] columns that split the width evenly, like `Modifier.weight(1f)` in a `Row`.
 * Plain `1.fr` would widen a column to fit its content's min width (CSS `1fr`); this is
 * `minmax(0, 1fr)`, which also skips that intrinsic pass.
 */
fun GridConfigurationScope.equalColumns(count: Int) {
    repeat(count) { column(minmax(0.dp, 1.fr)) }
}
