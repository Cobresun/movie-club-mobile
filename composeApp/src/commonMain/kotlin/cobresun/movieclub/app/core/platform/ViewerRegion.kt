package cobresun.movieclub.app.core.platform

private val COUNTRY_CODE = Regex("^[A-Z]{2}$")

/** The device locale's country subtag, as the platform reports it (may be empty). */
internal expect fun deviceRegion(): String?

/**
 * The viewer's country (ISO 3166-1 alpha-2) from the device locale, which drives
 * where-to-watch and the streaming filter (web `viewerRegion`). There is no
 * fallback to another country: its services would be wrong for the viewer, so a
 * locale without one (or naming a wider region, `es-419`) shows no availability.
 */
fun viewerRegion(): String? = deviceRegion()?.takeIf { COUNTRY_CODE.matches(it) }
