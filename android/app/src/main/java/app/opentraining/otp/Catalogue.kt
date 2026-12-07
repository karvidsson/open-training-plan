package app.opentraining.otp

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CatalogueEntry(val id: String, val name: String, val group: String? = null)

@Serializable
private data class CatalogueFile(val catalogue: String, val note: String? = null, val exercises: List<CatalogueEntry>)

/** How an imported exercise was tied to the exercise list. */
data class Match(val id: String, val name: String, val exact: Boolean)

/** The open exercise list (spec/catalogue/exercises.json) and name matching against it. */
class Catalogue(val entries: List<CatalogueEntry>) {
    private val byId = entries.associateBy { it.id }
    private val byNorm = entries.associateBy { normalize(it.name) }

    fun byId(id: String): CatalogueEntry? = byId[id]

    /** Match a free-text name to a catalogue entry: exact after normalising, else best token overlap. */
    fun match(name: String): Match? {
        val n = normalize(name)
        byNorm[n]?.let { return Match(it.id, it.name, exact = true) }
        val tokens = n.split(' ').filter { it.isNotBlank() }.toSet()
        if (tokens.isEmpty()) return null
        var best: CatalogueEntry? = null
        var bestScore = 0.0
        for (e in entries) {
            val et = normalize(e.name).split(' ').toSet()
            val score = (tokens intersect et).size.toDouble() / (tokens union et).size
            if (score > bestScore) { best = e; bestScore = score }
        }
        return if (best != null && bestScore >= 0.6) Match(best.id, best.name, exact = false) else null
    }

    /** The key progress is tracked under: catalogue id when known, else a slug of the name. */
    fun keyFor(exerciseId: String?, name: String): String =
        exerciseId ?: match(name)?.takeIf { it.exact }?.id ?: "custom:" + slug(name)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): Catalogue = Catalogue(json.decodeFromString(CatalogueFile.serializer(), text).exercises)

        private val abbreviations = mapOf(
            "db" to "dumbbell", "bb" to "barbell", "kb" to "kettlebell", "ohp" to "overhead press",
            "rdl" to "romanian deadlift", "dl" to "deadlift", "bw" to "bodyweight",
        )

        fun normalize(s: String): String = s.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .split(Regex("\\s+")).filter { it.isNotBlank() }
            .map { abbreviations[it] ?: singular(it) }
            .joinToString(" ")

        // Both sides are normalised the same way, so a crude singular is enough.
        private fun singular(w: String) = if (w.length > 3 && w.endsWith("s") && !w.endsWith("ss")) w.dropLast(1) else w

        fun slug(s: String): String = s.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "exercise" }
    }
}
