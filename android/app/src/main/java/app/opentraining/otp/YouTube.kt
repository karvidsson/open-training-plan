package app.opentraining.otp

import java.net.URLEncoder

/** YouTube link handling: the app never fetches anything; it only builds URLs for ACTION_VIEW. */
object YouTube {
    private val idPatterns = listOf(
        Regex("youtu\\.be/([A-Za-z0-9_-]{6,})"),
        Regex("[?&]v=([A-Za-z0-9_-]{6,})"),
        Regex("/(?:shorts|embed|live)/([A-Za-z0-9_-]{6,})"),
    )

    fun videoId(url: String): String? = idPatterns.firstNotNullOfOrNull { it.find(url)?.groupValues?.get(1) }

    /** Start time carried by a link: t=90, t=90s, t=1m30s, t=1h2m3s, start=90. */
    fun startSeconds(url: String): Int? {
        val raw = Regex("[?&#](?:t|start)=([0-9hms]+)").find(url)?.groupValues?.get(1) ?: return null
        raw.toIntOrNull()?.let { return it }
        val m = Regex("^(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s?)?$").find(raw) ?: return null
        val (h, mi, s) = m.destructured
        return (h.toIntOrNull() ?: 0) * 3600 + (mi.toIntOrNull() ?: 0) * 60 + (s.toIntOrNull() ?: 0)
    }

    /** A fresh watch URL at a second; falls back to the original link when it is not YouTube. */
    fun watchUrl(url: String, atS: Int?): String {
        val id = videoId(url) ?: return url
        return if (atS != null && atS > 0) "https://www.youtube.com/watch?v=$id&t=${atS}s" else "https://www.youtube.com/watch?v=$id"
    }

    fun searchUrl(exerciseName: String): String =
        "https://www.youtube.com/results?search_query=" + URLEncoder.encode("$exerciseName form", "UTF-8")

    fun clock(s: Int): String = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)

    /** Parse "1:30", "90" or "1:02:03" into seconds. */
    fun parseClock(text: String): Int? {
        val parts = text.trim().split(':')
        if (parts.any { it.toIntOrNull() == null }) return null
        return parts.fold(0) { acc, p -> acc * 60 + p.toInt() }
    }
}
