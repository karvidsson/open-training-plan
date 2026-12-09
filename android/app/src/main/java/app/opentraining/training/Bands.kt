package app.opentraining.training

import app.opentraining.otp.BandLevel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One of the user's resistance bands. Colour from [Bands.palette]; the label is optional ("Loop 2"). */
@Serializable
data class UserBand(val id: String, val color: String, val label: String? = null) {
    /** "Red", or the label when there is one. */
    val name: String get() = label?.trim()?.takeIf { it.isNotEmpty() } ?: color.replaceFirstChar { it.uppercase() }
}

/** The user's bands, lightest first, and how plan levels and logged sets map onto them. */
object Bands {
    val palette = listOf("yellow", "red", "green", "blue", "black", "purple", "orange", "grey")

    /** A common light-to-heavy set; the user edits it in Settings › My bands. */
    val defaults = listOf("yellow", "red", "green", "blue", "black").mapIndexed { i, c -> UserBand("b${i + 1}", c) }

    private val json = Json { ignoreUnknownKeys = true }

    /** The band for a plan level ("medium"): by position in the user's list. Null only when there are no bands. */
    fun forLevel(bands: List<UserBand>, level: String?): UserBand? =
        bands.getOrNull(BandLevel.position(level, bands.size))

    /** The level a band stands for in the user's list, for prompts and export. */
    fun levelOf(bands: List<UserBand>, id: String?): String? {
        val i = bands.indexOfFirst { it.id == id }
        return if (i < 0) null else BandLevel.of(i, bands.size)
    }

    fun byId(bands: List<UserBand>, id: String?): UserBand? = bands.firstOrNull { it.id == id }

    /** The next target band: what the state says, else the plan's level on the user's list. */
    fun target(bands: List<UserBand>, stateBand: String?, level: String?): UserBand? =
        byId(bands, stateBand) ?: forLevel(bands, level)

    /** A fresh id that is not in use. */
    fun newId(bands: List<UserBand>): String =
        "b" + ((bands.mapNotNull { it.id.removePrefix("b").toIntOrNull() }.maxOrNull() ?: 0) + 1)

    /** What a logged set stores: the band as it was, so history keeps its colour if the list changes later. */
    fun snapshot(b: UserBand): String = json.encodeToString(UserBand.serializer(), b)

    fun fromSnapshot(s: String?): UserBand? = s?.let { runCatching { json.decodeFromString(UserBand.serializer(), it) }.getOrNull() }

    /**
     * Where a logged band sits light to heavy, for "heaviest band" and the progress chart:
     * its place in the user's list now, else its colour's place in the palette.
     */
    fun rank(bands: List<UserBand>, b: UserBand): Double {
        val i = bands.indexOfFirst { it.id == b.id && it.color == b.color }.takeIf { it >= 0 }
            ?: bands.indexOfFirst { it.color == b.color }.takeIf { it >= 0 }
        return i?.toDouble() ?: (bands.size + palette.indexOf(b.color).coerceAtLeast(0)).toDouble()
    }
}
