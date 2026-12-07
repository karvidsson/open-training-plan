package app.opentraining.otp

/** The copy-paste prompts from spec/prompts, filled in by the app. */
object Prompts {
    /** Follow-up kinds, in the order the app offers them; file name in spec/prompts and a title. */
    val followUps = listOf(
        "injury" to "I got injured",
        "new-goal" to "New goal",
        "too-easy" to "Too easy",
        "too-hard" to "Too hard",
        "fewer-days" to "Fewer days",
        "travel" to "Travelling",
        "review" to "Review my last weeks",
    )

    /** Labels for the blanks a person fills in. */
    val fieldLabels = mapOf(
        "injury_description" to "What hurts, and what still feels fine",
        "new_goal" to "Your new goal",
        "details" to "What feels off, and where",
        "days_per_week" to "Days per week",
        "duration" to "How long",
        "equipment" to "Equipment available",
        "log_summary" to "Recent training log",
    )

    private val placeholder = Regex("\\{([a-z_]+)\\}")

    /** The prompt text inside the first ``` block of a spec/prompts markdown file. */
    fun template(markdown: String): String {
        val start = markdown.indexOf("```")
        require(start >= 0) { "prompt file has no code block" }
        val bodyStart = markdown.indexOf('\n', start) + 1
        val end = markdown.indexOf("```", bodyStart)
        return markdown.substring(bodyStart, if (end < 0) markdown.length else end).trimEnd()
    }

    fun placeholders(template: String): List<String> = placeholder.findAll(template).map { it.groupValues[1] }.distinct().toList()

    /** Replace every {name}; anything without a value becomes "not given". */
    fun fill(template: String, values: Map<String, String?>): String =
        placeholder.replace(template) { m -> values[m.groupValues[1]]?.takeIf { it.isNotBlank() } ?: "not given" }
}
