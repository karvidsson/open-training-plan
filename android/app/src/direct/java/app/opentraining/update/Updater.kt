package app.opentraining.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import app.opentraining.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val checkedAt: Long) : UpdateState
    data class Available(val release: UpdateLogic.Release) : UpdateState
    data class Downloading(val release: UpdateLogic.Release, val percent: Int) : UpdateState
    /** Downloaded and verified; waiting for "install unknown apps" or the system installer. */
    data class Ready(val release: UpdateLogic.Release, val file: File, val needsPermission: Boolean) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Updates from GitHub Releases, direct builds only. The only network calls the app makes:
 * the releases/latest JSON, and, when the user taps install, the APK and its SHA256SUMS.
 */
object Updater {
    private const val LATEST = "https://api.github.com/repos/opentraining/open-training-plan/releases/latest"
    private const val DAY = 24L * 3600 * 1000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    private fun prefs(c: Context) = c.getSharedPreferences("updates", Context.MODE_PRIVATE)
    fun enabled(c: Context) = prefs(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, on: Boolean) {
        prefs(c).edit().putBoolean("enabled", on).apply()
        if (!on) _state.value = UpdateState.Idle
    }
    fun lastCheck(c: Context) = prefs(c).getLong("lastCheck", 0)

    /** On app start: check at most once a day, and only if the switch is on. */
    fun onAppStart(c: Context) {
        val ctx = c.applicationContext
        cleanup(ctx)
        if (enabled(ctx) && System.currentTimeMillis() - lastCheck(ctx) >= DAY) check(ctx)
    }

    fun check(c: Context) {
        val ctx = c.applicationContext
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        _state.value = UpdateState.Checking
        scope.launch {
            _state.value = try {
                val body = withContext(Dispatchers.IO) { fetchText(LATEST, "application/vnd.github+json") }
                prefs(ctx).edit().putLong("lastCheck", System.currentTimeMillis()).apply()
                when (val p = UpdateLogic.parseRelease(body)) {
                    is UpdateLogic.Parsed.Problem -> UpdateState.Failed(p.message)
                    is UpdateLogic.Parsed.Ok ->
                        if (UpdateLogic.isNewer(p.release.tag, currentVersion)) UpdateState.Available(p.release)
                        else UpdateState.UpToDate(System.currentTimeMillis())
                }
            } catch (e: IOException) {
                UpdateState.Failed("Could not reach GitHub: ${e.message ?: "no connection"}")
            }
        }
    }

    /** Download, verify against SHA256SUMS, then hand over to the system installer. */
    fun downloadAndInstall(c: Context) {
        val ctx = c.applicationContext
        val release = when (val s = _state.value) {
            is UpdateState.Available -> s.release
            is UpdateState.Ready -> { install(ctx, s); return }
            else -> return
        }
        _state.value = UpdateState.Downloading(release, 0)
        scope.launch {
            _state.value = try {
                val file = withContext(Dispatchers.IO) {
                    val sums = fetchText(release.sumsUrl, "application/octet-stream")
                    val expected = UpdateLogic.expectedHash(sums, release.apkName)
                        ?: throw SecurityException("SHA256SUMS has no line for ${release.apkName}.")
                    val dir = File(ctx.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
                    val f = File(dir, release.apkName)
                    download(release.apkUrl, f, release.apkSize) { pct -> _state.value = UpdateState.Downloading(release, pct) }
                    if (!f.inputStream().use { UpdateLogic.verify(it, expected) }) {
                        f.delete()
                        throw SecurityException("The download does not match its SHA-256 checksum; not installing it.")
                    }
                    f
                }
                UpdateState.Ready(release, file, needsPermission = !canInstall(ctx)).also { install(ctx, it) }
            } catch (e: SecurityException) {
                UpdateState.Failed(e.message ?: "Checksum mismatch.")
            } catch (e: IOException) {
                UpdateState.Failed("Download failed: ${e.message ?: "no connection"}")
            }
        }
    }

    fun canInstall(c: Context) = c.packageManager.canRequestPackageInstalls()

    /** The "install unknown apps" screen for this app. */
    fun permissionIntent(c: Context) =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Called again when the user comes back from settings. */
    fun resume(c: Context) {
        val s = _state.value as? UpdateState.Ready ?: return
        if (s.needsPermission && canInstall(c)) install(c.applicationContext, s.copy(needsPermission = false))
    }

    private fun install(ctx: Context, ready: UpdateState.Ready) {
        if (!canInstall(ctx)) {
            _state.value = ready.copy(needsPermission = true)
            ctx.startActivity(permissionIntent(ctx))
            return
        }
        _state.value = ready.copy(needsPermission = false)
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(ctx.packageName)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, ready.file.length()).use { out ->
                ready.file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallResultReceiver::class.java), flags)
            session.commit(pi.intentSender)
        }
    }

    internal fun installFailed(message: String) {
        _state.value = UpdateState.Failed(message)
    }

    private fun cleanup(ctx: Context) {
        // A previous download is either installed (and stale) or abandoned.
        File(ctx.cacheDir, "updates").deleteRecursively()
    }

    private fun open(url: String, accept: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("Accept", accept)
        c.setRequestProperty("User-Agent", "OpenTraining-Android/$currentVersion")
        if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
        return c
    }

    private fun fetchText(url: String, accept: String): String {
        val c = open(url, accept)
        try { return c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    private fun download(url: String, to: File, size: Long, progress: (Int) -> Unit) {
        val c = open(url, "application/octet-stream")
        try {
            val total = if (c.contentLengthLong > 0) c.contentLengthLong else size
            c.inputStream.use { input ->
                to.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var last = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        val pct = if (total > 0) (done * 100 / total).toInt() else 0
                        if (pct != last) { last = pct; progress(pct) }
                    }
                }
            }
        } finally { c.disconnect() }
    }
}

/** Receives the installer's answer; brings up the system confirmation when it asks for the user. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.installFailed("Update cancelled. Tap to try again.")
            else -> Updater.installFailed(
                "Install failed: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "unknown error"}"
            )
        }
    }
}
