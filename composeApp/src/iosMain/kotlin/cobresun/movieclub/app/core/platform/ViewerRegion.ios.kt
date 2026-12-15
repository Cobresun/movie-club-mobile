package cobresun.movieclub.app.core.platform

import platform.Foundation.NSLocale
import platform.Foundation.countryCode
import platform.Foundation.currentLocale

internal actual fun deviceRegion(): String? = NSLocale.currentLocale.countryCode
