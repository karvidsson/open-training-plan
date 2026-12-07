package app.opentraining.update

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.opentraining.ui.BackBar
import app.opentraining.ui.Body
import app.opentraining.ui.Btn
import app.opentraining.ui.C
import app.opentraining.ui.H2
import app.opentraining.ui.Kind
import app.opentraining.ui.Support
import app.opentraining.ui.Title
import app.opentraining.ui.Toggle
import java.text.DateFormat
import java.util.Date

/** Direct (GitHub) build: updates on. */
const val UPDATES_AVAILABLE = true

fun onAppStart(context: Context) = Updater.onAppStart(context)

/** One line for the Settings row. */
fun updateStatus(): String = when (val s = Updater.state.value) {
    is UpdateState.Available -> "${s.release.tag.removePrefix("v")} available"
    is UpdateState.Downloading -> "downloading ${s.percent} %"
    is UpdateState.Ready -> "${s.release.tag.removePrefix("v")} ready to install"
    is UpdateState.Failed -> "update problem"
    UpdateState.Checking -> "checking…"
    else -> "up to date"
}

private fun dismissedKey(c: Context) = c.getSharedPreferences("updates", Context.MODE_PRIVATE)

/** Today: a dismissible card while there is an update to act on. */
@Composable
fun UpdateCard() {
    val ctx = LocalContext.current
    val s by Updater.state.collectAsState()
    var sheet by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { Updater.resume(ctx) }
    val release = when (val st = s) {
        is UpdateState.Available -> st.release
        is UpdateState.Downloading -> st.release
        is UpdateState.Ready -> st.release
        else -> null
    }
    var dismissed by remember { mutableStateOf(dismissedKey(ctx).getString("dismissed", null)) }
    if (s is UpdateState.Failed && Updater.enabled(ctx)) {
        CardRow("Update problem", (s as UpdateState.Failed).message, "Retry", onClick = { Updater.check(ctx) }, onClose = null)
    } else if (release != null && (dismissed != release.tag || s !is UpdateState.Available)) {
        val (title, sub) = when (val st = s) {
            is UpdateState.Downloading -> "Downloading ${release.tag.removePrefix("v")}" to "${st.percent} %"
            is UpdateState.Ready -> "Version ${release.tag.removePrefix("v")} is downloaded" to
                (if (st.needsPermission) "Allow \"Install unknown apps\" for Open Training, then come back" else "Tap to open the installer")
            else -> "Version ${release.tag.removePrefix("v")} is ready" to (release.notes.take(2).joinToString(", ").ifBlank { "Tap to see what's new" })
        }
        CardRow(title, sub, "View", onClick = { sheet = true }, onClose = if (s is UpdateState.Available) ({
            dismissedKey(ctx).edit().putString("dismissed", release.tag).apply(); dismissed = release.tag
        }) else null)
    }
    if (sheet && release != null) app.opentraining.ui.Sheet({ sheet = false }) { UpdateBody() }
}

@Composable
private fun CardRow(title: String, sub: String, action: String, onClick: () -> Unit, onClose: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 16.dp).background(C.surface2, RoundedCornerShape(18.dp)).clickable(onClick = onClick)
            .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Download, null, tint = C.accentText, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Body.copy(fontWeight = FontWeight.SemiBold))
            Text(sub, style = Support, maxLines = 2)
        }
        Text(action, color = C.accentText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp))
        if (onClose != null) IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Dismiss", tint = C.muted) }
    }
}

/** What's new, download and install, and the automatic-check switch. */
@Composable
private fun UpdateBody() {
    val ctx = LocalContext.current
    val s by Updater.state.collectAsState()
    var on by remember { mutableStateOf(Updater.enabled(ctx)) }
    val release = when (val st = s) {
        is UpdateState.Available -> st.release
        is UpdateState.Downloading -> st.release
        is UpdateState.Ready -> st.release
        else -> null
    }
    if (release != null) {
        Text("Version ${release.tag.removePrefix("v")}", style = Title.copy(fontSize = 28.sp))
        Text("You have ${Updater.currentVersion}${if (release.apkSize > 0) " · %.1f MB".format(release.apkSize / 1e6) else ""} · from GitHub", style = Support.copy(fontSize = 16.sp),
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        release.notes.forEach { n ->
            Row(Modifier.padding(vertical = 5.dp)) {
                Icon(Icons.Filled.Check, null, tint = C.ok, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                Spacer(Modifier.width(14.dp))
                Text(n, style = Body.copy(fontSize = 17.sp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).background(C.surface2, RoundedCornerShape(14.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, null, tint = C.ok, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(12.dp))
            Text("Your plans, history and profile stay as they are.", style = Body.copy(fontSize = 15.sp))
        }
        when (val st = s) {
            is UpdateState.Downloading -> Btn("Downloading… ${st.percent} %", Kind.Secondary, enabled = false) {}
            is UpdateState.Ready -> Btn(if (st.needsPermission && !Updater.canInstall(ctx)) "Allow installing, then come back" else "Install", Kind.Primary, Icons.Filled.Download) {
                if (st.needsPermission && !Updater.canInstall(ctx)) ctx.startActivity(Updater.permissionIntent(ctx)) else Updater.downloadAndInstall(ctx)
            }
            else -> Btn("Download and install", Kind.Primary, Icons.Filled.Download) { Updater.downloadAndInstall(ctx) }
        }
    } else {
        Text("Version ${Updater.currentVersion}", style = Title.copy(fontSize = 28.sp))
        val last = Updater.lastCheck(ctx)
        Text(when (val st = s) {
            UpdateState.Checking -> "Checking…"
            is UpdateState.UpToDate -> "Up to date"
            is UpdateState.Failed -> st.message
            else -> if (last > 0) "Last checked ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(last))}" else "Not checked yet"
        }, style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        Btn("Check for updates now", Kind.Secondary, Icons.Filled.Refresh) { Updater.check(ctx) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Check for updates automatically", style = Body.copy(fontSize = 17.sp))
            Text("Only contacts GitHub, nothing else. Once a day at most.", style = Support)
        }
        Toggle(on) { on = it; Updater.setEnabled(ctx, it) }
    }
}

/** Settings → Updates. */
@Composable
fun UpdatesScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { Updater.resume(ctx) }
    Column(Modifier.fillMaxSize()) {
        BackBar("Updates", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            UpdateBody()
            Spacer(Modifier.height(16.dp))
        }
    }
}
