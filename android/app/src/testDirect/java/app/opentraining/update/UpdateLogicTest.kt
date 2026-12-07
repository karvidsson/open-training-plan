package app.opentraining.update

import app.opentraining.update.UpdateLogic.Parsed
import app.opentraining.update.UpdateLogic.Version
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicTest {
    @Test fun versionsCompareAsNumbers() {
        assertTrue(UpdateLogic.isNewer("v0.1.1", "0.1.0"))
        assertTrue(UpdateLogic.isNewer("v0.10.0", "0.9.9"))
        assertTrue(UpdateLogic.isNewer("v1.0", "0.99.99"))
        assertFalse(UpdateLogic.isNewer("v0.1.0", "0.1.0"))
        assertFalse(UpdateLogic.isNewer("v0.1.0", "0.1.1"))
        assertFalse(UpdateLogic.isNewer("v0.1", "0.1.0"))
        assertTrue(UpdateLogic.isNewer("v1.0.0", "1.0.0-beta"))
        assertFalse(UpdateLogic.isNewer("v1.0.0-beta", "1.0.0"))
        assertFalse(UpdateLogic.isNewer("nightly", "0.1.0"))
        assertEquals("1.2.3-rc1", Version.parse("V1.2.3-rc1+build7").toString())
        assertNull(Version.parse("1.x.3"))
    }

    private fun release(vararg assets: Pair<String, String>) = """
        {"tag_name": "v0.1.1", "draft": false, "name": "Open Training 0.1.1",
         "assets": [${assets.joinToString(",") { (n, u) -> """{"name": "$n", "size": 1234, "browser_download_url": "$u"}""" }}]}
    """

    @Test fun picksTheApkAndSums() {
        val p = UpdateLogic.parseRelease(release(
            "notes.txt" to "https://x/notes.txt",
            "open-training-0.1.1.apk" to "https://x/open-training-0.1.1.apk",
            "SHA256SUMS" to "https://x/SHA256SUMS",
        ))
        p as Parsed.Ok
        assertEquals("v0.1.1", p.release.tag)
        assertEquals("open-training-0.1.1.apk", p.release.apkName)
        assertEquals("https://x/open-training-0.1.1.apk", p.release.apkUrl)
        assertEquals("https://x/SHA256SUMS", p.release.sumsUrl)
        assertEquals(1234L, p.release.apkSize)
    }

    @Test fun missingApkOrSumsIsRefused() {
        val noApk = UpdateLogic.parseRelease(release("SHA256SUMS" to "https://x/SHA256SUMS"))
        assertTrue((noApk as Parsed.Problem).message.contains("no APK"))
        val noSums = UpdateLogic.parseRelease(release("open-training-0.1.1.apk" to "https://x/a.apk"))
        assertTrue((noSums as Parsed.Problem).message.contains("SHA256SUMS"))
        assertTrue(UpdateLogic.parseRelease("<html>rate limited</html>") is Parsed.Problem)
        assertTrue(UpdateLogic.parseRelease("""{"message": "Not Found"}""") is Parsed.Problem)
    }

    @Test fun readsSha256sumOutput() {
        val a = "a".repeat(64)
        val b = "B".repeat(64)
        val sums = "$a  open-training-0.1.1.apk\n$b *other.apk\n"
        assertEquals(a, UpdateLogic.expectedHash(sums, "open-training-0.1.1.apk"))
        assertEquals("b".repeat(64), UpdateLogic.expectedHash(sums, "other.apk"))
        assertNull(UpdateLogic.expectedHash(sums, "missing.apk"))
        assertNull(UpdateLogic.expectedHash("garbage", "missing.apk"))
    }

    @Test fun verifiesSha256() {
        // sha256("abc"), the FIPS 180-2 test vector.
        val abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertEquals(abc, UpdateLogic.sha256("abc".byteInputStream()))
        assertTrue(UpdateLogic.verify("abc".byteInputStream(), abc.uppercase()))
        assertFalse(UpdateLogic.verify("abd".byteInputStream(), abc))
    }
}

class ReleaseNotesTest {
    @org.junit.Test fun listItems() = org.junit.Assert.assertEquals(listOf("Rest timer on the lock screen", "Bigger buttons"),
        UpdateLogic.notes("## What's new\n- Rest timer on the lock screen\n- Bigger buttons\n"))

    @org.junit.Test fun oneLine() = org.junit.Assert.assertEquals(listOf("New design", "rest timer on the lock screen"),
        UpdateLogic.notes("New design; rest timer on the lock screen."))

    @org.junit.Test fun empty() = org.junit.Assert.assertEquals(emptyList<String>(), UpdateLogic.notes(null))
}
