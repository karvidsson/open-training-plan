package app.opentraining.update

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.opentraining.ui.Body
import app.opentraining.ui.C
import app.opentraining.ui.SecondaryButton
import app.opentraining.ui.SectionLabel
import app.opentraining.ui.Small
import java.text.DateFormat
import java.util.Date

/** Direct (GitHub) build: updates on. */
const val UPDATES_AVAILABLE = true

fun onAppStart(context: Context) = Updater.onAppStart(context)

/** Today: shows only when there is something to do. */
@Composable
fun UpdateCard() {
    val ctx = LocalContext.current
    val s by Updater.state.collectAsState()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { Updater.resume(ctx) }
    val (title, sub) = when (val st = s) {
        is UpdateState.Available -> "Update available: v${Updater.currentVersion} → ${st.release.tag}" to
            ("Tap to download and install" + if (st.release.apkSize > 0) " (%.1f MB)".format(st.release.apkSize / 1e6) else "")
        is UpdateState.Downloading -> "Downloading ${st.release.tag}" to "${st.percent} %"
        is UpdateState.Ready -> "Ready to install ${st.release.tag}" to
            (if (st.needsPermission) "Allow \"Install unknown apps\" for Open Training, then come back" else "Tap to open the installer")
        is UpdateState.Failed -> if (Updater.enabled(ctx)) "Update problem" to st.message else return
        else -> return
    }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 16.dp)
            .background(C.accentSoft, RoundedCornerShape(18.dp))
            .clickable {
                when (s) {
                    is UpdateState.Failed -> Updater.check(ctx)
                    is UpdateState.Ready -> if ((s as UpdateState.Ready).needsPermission && !Updater.canInstall(ctx))
                        ctx.startActivity(Updater.permissionIntent(ctx)) else Updater.downloadAndInstall(ctx)
                    else -> Updater.downloadAndInstall(ctx)
                }
            }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.SystemUpdate, null, tint = C.accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Body.copy(fontWeight = FontWeight.SemiBold))
            Text(sub, style = Small)
        }
    }
}

/** Profile: the switch, the current version, and a manual check. */
@Composable
fun UpdateSettings() {
    val ctx = LocalContext.current
    val s by Updater.state.collectAsState()
    var on by remember { mutableStateOf(Updater.enabled(ctx)) }
    SectionLabel("Updates")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Check GitHub for updates", style = Body)
            Text("Once a day at most. This is the only time the app goes online.", style = Small)
        }
        Switch(
            checked = on, onCheckedChange = { on = it; Updater.setEnabled(ctx, it) },
            colors = SwitchDefaults.colors(checkedTrackColor = C.accent, checkedThumbColor = Color.White,
                uncheckedTrackColor = C.surface2, uncheckedThumbColor = C.muted, uncheckedBorderColor = C.line),
        )
    }
    Spacer(Modifier.height(8.dp))
    val last = Updater.lastCheck(ctx)
    val status = when (val st = s) {
        UpdateState.Checking -> "Checking..."
        is UpdateState.UpToDate -> "Up to date"
        is UpdateState.Available -> "${st.release.tag} is available"
        is UpdateState.Downloading -> "Downloading ${st.release.tag}: ${st.percent} %"
        is UpdateState.Ready -> "${st.release.tag} downloaded and verified"
        is UpdateState.Failed -> st.message
        UpdateState.Idle -> if (last > 0) "Last checked ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(last))}" else "Not checked yet"
    }
    Text("Version ${Updater.currentVersion} · $status", style = Small, modifier = Modifier.padding(bottom = 12.dp))
    SecondaryButton("Check for updates now", Icons.Filled.Refresh) {
        if (s is UpdateState.Available) Updater.downloadAndInstall(ctx) else Updater.check(ctx)
    }
}
