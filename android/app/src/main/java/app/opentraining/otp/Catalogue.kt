package app.opentraining.otp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One exercise of spec/catalogue/exercises.json (fields the app uses; the rest is ignored). */
@Serializable
data class CatalogueEntry(
    val id: String,
    val name: String,
    val group: String? = null,
    /** How it is usually loaded: "free", "stack", "bodyweight" or "band"; null for conditioning and mobility. */
    val load: String? = null,
    /** Other ways it can be done, the usual one first. */
    @SerialName("load_options") val loadOptions: List<String> = emptyList(),
    val bodyweight: Boolean? = null,
    val muscles: Muscles? = null,
    val cues: List<String> = emptyList(),
    /** Asset path of the illustration, e.g. "illustrations/squat.back.barbell.svg". */
    val illustration: String? = null,
) {
    val isBodyweight: Boolean get() = bodyweight == true || load == Load.BODYWEIGHT.id
}

@Serializable
data class Muscles(val primary: List<String> = emptyList(), val secondary: List<String> = emptyList())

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

        @Volatile private var installed: Catalogue? = null

        /** The app installs the bundled catalogue at start-up; unit tests find spec/ on the classpath. */
        fun install(c: Catalogue) { installed = c }

        private val fromClasspath: Catalogue by lazy {
            Catalogue::class.java.classLoader?.getResourceAsStream("catalogue/exercises.json")
                ?.bufferedReader()?.use { parse(it.readText()) } ?: Catalogue(emptyList())
        }

        /** The exercise library this app ships with (spec/catalogue/exercises.json). */
        val default: Catalogue get() = installed ?: fromClasspath

        /** The library entry for a plan's exercise_id; null for custom or unknown ids. */
        fun entry(exerciseId: String?): CatalogueEntry? = exerciseId?.let { default.byId(it) }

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
