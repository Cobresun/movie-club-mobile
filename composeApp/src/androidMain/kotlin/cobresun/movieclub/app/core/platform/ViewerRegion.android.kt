package cobresun.movieclub.app.core.platform

import java.util.Locale

internal actual fun deviceRegion(): String? = Locale.getDefault().country
