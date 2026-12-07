package app.opentraining.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.InputStream
import java.security.MessageDigest

/** Pure update logic, unit-tested: versions, the GitHub release JSON, SHA256SUMS. */
object UpdateLogic {

    /** "v1.2.3", "1.2.3" or "1.2.3-beta" as numbers plus an optional pre-release tag. Null if unreadable. */
    data class Version(val parts: List<Int>, val pre: String?) : Comparable<Version> {
        override fun compareTo(other: Version): Int {
            for (i in 0 until maxOf(parts.size, other.parts.size)) {
                val c = parts.getOrElse(i) { 0 }.compareTo(other.parts.getOrElse(i) { 0 })
                if (c != 0) return c
            }
            return when {
                pre == other.pre -> 0
                pre == null -> 1 // 1.0.0 is newer than 1.0.0-beta
                other.pre == null -> -1
                else -> pre.compareTo(other.pre)
            }
        }

        override fun toString() = parts.joinToString(".") + (pre?.let { "-$it" } ?: "")

        companion object {
            fun parse(s: String): Version? {
                val t = s.trim().removePrefix("v").removePrefix("V")
                val main = t.substringBefore('-').substringBefore('+')
                val nums = main.split('.').map { it.toIntOrNull() ?: return null }
                if (nums.isEmpty() || nums.size > 4) return null
                val pre = t.substringAfter('-', "").substringBefore('+').ifEmpty { null }
                return Version(nums, pre)
            }
        }
    }

    fun isNewer(tag: String, current: String): Boolean {
        val a = Version.parse(tag) ?: return false
        val b = Version.parse(current) ?: return false
        return a > b
    }

    data class Release(val tag: String, val apkName: String, val apkUrl: String, val apkSize: Long, val sumsUrl: String, val notes: List<String> = emptyList())

    sealed interface Parsed {
        data class Ok(val release: Release) : Parsed
        data class Problem(val message: String) : Parsed
    }

    private val json = Json { ignoreUnknownKeys = true }

    /** Read GitHub's releases/latest JSON: the tag, the one .apk asset and the SHA256SUMS asset. */
    fun parseRelease(body: String): Parsed {
        val o = runCatching { json.parseToJsonElement(body) as JsonObject }.getOrNull()
            ?: return Parsed.Problem("The update server sent something unreadable.")
        val tag = (o["tag_name"] as? JsonPrimitive)?.content ?: return Parsed.Problem("The release has no version tag.")
        if ((o["draft"] as? JsonPrimitive)?.content == "true") return Parsed.Problem("The latest release is a draft.")
        val assets = (o["assets"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        fun str(a: JsonObject, k: String) = (a[k] as? JsonPrimitive)?.content
        val apk = assets.firstOrNull { str(it, "name")?.endsWith(".apk", ignoreCase = true) == true }
            ?: return Parsed.Problem("Release $tag has no APK.")
        val sums = assets.firstOrNull { str(it, "name") == "SHA256SUMS" }
            ?: return Parsed.Problem("Release $tag has no SHA256SUMS, so the download cannot be checked.")
        val apkUrl = str(apk, "browser_download_url") ?: return Parsed.Problem("Release $tag has no APK link.")
        val sumsUrl = str(sums, "browser_download_url") ?: return Parsed.Problem("Release $tag has no SHA256SUMS link.")
        return Parsed.Ok(Release(tag, str(apk, "name")!!, apkUrl, str(apk, "size")?.toLongOrNull() ?: -1, sumsUrl, notes(str(o, "body"))))
    }

    /** The release notes as short lines: list items, or sentences of a one-line note. */
    fun notes(body: String?): List<String> {
        if (body.isNullOrBlank()) return emptyList()
        val lines = body.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        val items = lines.filter { it.startsWith("- ") || it.startsWith("* ") }.map { it.drop(2).trim() }
        if (items.isNotEmpty()) return items.take(6)
        return lines.joinToString(" ").split(Regex("(?<=[.;])\\s+")).map { it.trim().trimEnd('.', ';') }.filter { it.isNotEmpty() }.take(6)
    }

    /** The hash for one file in `sha256sum` output ("<hex>  name" or "<hex> *name"). */
    fun expectedHash(sums: String, fileName: String): String? = sums.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { line ->
            val m = Regex("^([0-9a-fA-F]{64})\\s+\\*?(.+)$").find(line) ?: return@mapNotNull null
            m.groupValues[1].lowercase() to m.groupValues[2].trim()
        }
        .firstOrNull { it.second == fileName }?.first

    fun sha256(input: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun verify(input: InputStream, expected: String): Boolean = sha256(input).equals(expected.trim(), ignoreCase = true)
}
