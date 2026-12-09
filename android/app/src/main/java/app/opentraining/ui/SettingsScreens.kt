package app.opentraining.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.opentraining.BuildConfig
import app.opentraining.OpenTrainingApp
import app.opentraining.update.UPDATES_AVAILABLE
import app.opentraining.update.updateStatus
import app.opentraining.data.Backup
import app.opentraining.otp.Stack
import app.opentraining.otp.YouTube
import app.opentraining.otp.formatWeight
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A picked file's name. The picker's URI ends in a document id ("11"), not the name, so ask the provider. */
private fun android.content.Context.displayName(uri: android.net.Uri): String? = runCatching {
    contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
}.getOrNull()

private fun backupName() = "open-training-${SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())}.json"

/** Launches "save a backup" with the system file picker, then records it. */
@Composable
private fun rememberBackupSaver(app: OpenTrainingApp, onSaved: () -> Unit = {}): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val text = app.repo.backup()
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            val name = ctx.displayName(uri) ?: backupName()
            app.repo.settings.lastBackup = "${System.currentTimeMillis()}|$name|${text.length}"
            Toast.makeText(ctx, "Backup saved", Toast.LENGTH_SHORT).show()
            onSaved()
        }
    }
    return { launcher.launch(backupName()) }
}

@Composable
fun SettingsScreen(app: OpenTrainingApp, nav: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = app.repo.profile.collectAsState().value
    val s = app.repo.settings
    var vibrate by remember { mutableStateOf(s.vibrate) }
    var screenOn by remember { mutableStateOf(s.keepScreenOn) }
    var rest by remember { mutableStateOf(s.defaultRestS) }
    var pickRest by remember { mutableStateOf(false) }
    val units = app.repo.activePlan.collectAsState(initial = null).value?.plan?.units ?: p?.units ?: "kg"
    var stackStep by remember(units) { mutableStateOf(s.stackStep(units)) }
    var pickStep by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var counts by remember { mutableStateOf(0 to 0) }
    val save = rememberBackupSaver(app)
    LaunchedEffect(confirmReset) { counts = app.repo.counts() }

    Column(Modifier.fillMaxSize()) {
        BackBar("Settings", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            SectionLabel("You", Modifier.padding(top = 0.dp))
            Card(padding = 0.dp) {
                ListRow("Profile and goal", p?.let { listOfNotNull(it.age.ifBlank { null }, it.height.ifBlank { null }?.let { h -> "$h ${it.heightUnit}" },
                    it.weight.ifBlank { null }?.let { w -> "$w ${it.units}" }, it.goal.ifBlank { null }).joinToString(" · ").ifBlank { "Not filled in" } },
                    Icons.Filled.PersonOutline, onClick = { nav.navigate("profile") })
            }
            SectionLabel("Workout")
            Card(padding = 0.dp) {
                ListRow("Vibrate when rest ends", icon = Icons.Filled.Vibration, chevron = false, onClick = { vibrate = !vibrate; s.vibrate = vibrate }, trailing = {
                    Toggle(vibrate) { vibrate = it; s.vibrate = it }
                })
                RowDivider()
                ListRow("Keep screen on during workouts", icon = Icons.Filled.LightMode, chevron = false, onClick = { screenOn = !screenOn; s.keepScreenOn = screenOn }, trailing = {
                    Toggle(screenOn) { screenOn = it; s.keepScreenOn = it }
                })
                RowDivider()
                ListRow("Default rest", "From the plan, else ${YouTube.clock(rest)}", Icons.Filled.Timer, onClick = { pickRest = true })
                RowDivider()
                ListRow("Cable & machine steps", "${formatWeight(stackStep)} $units, unless set on the exercise", Icons.Filled.Tune, onClick = { pickStep = true })
                RowDivider()
                val bands by app.repo.bands.collectAsState()
                ListRow("My bands", bands.joinToString(" · ") { it.name }.ifEmpty { "None yet" }, Icons.Filled.Palette, onClick = { nav.navigate("bands") })
            }
            SectionLabel("Your data")
            Card(padding = 0.dp) {
                ListRow("Copy recent training for your AI", icon = Icons.Filled.ContentCopy, onClick = {
                    scope.launch {
                        ctx.copy("Training log", "Here is my recent training log (date, session, how it felt, exercise, weight x reps per set). Review my progress and suggest what to change.\n\n${app.repo.logSummary()}")
                    }
                })
                RowDivider()
                ListRow("Backup and restore", lastBackupText(s.lastBackup), Icons.Filled.Save, onClick = { nav.navigate("backup") })
            }
            SectionLabel("App")
            Card(padding = 0.dp) {
                if (UPDATES_AVAILABLE) {
                    ListRow("Updates", "v${BuildConfig.VERSION_NAME} · ${updateStatus()}", Icons.Filled.Download, onClick = { nav.navigate("updates") })
                    RowDivider()
                }
                ListRow("About Open Training Plan (OTP)", icon = Icons.Filled.Info, onClick = { ctx.openUrl("https://github.com/opentraining/open-training-plan") })
            }
            Spacer(Modifier.height(12.dp))
            Card(padding = 0.dp) {
                ListRow("Reset app", "Deletes plans, history and profile", Icons.Filled.DeleteForever, titleColor = C.danger, chevron = false, onClick = { confirmReset = true })
            }
            Text(if (UPDATES_AVAILABLE) "Everything lives on this phone. The app goes online only to check GitHub for updates, and you can turn that off."
                else "Everything lives on this phone. This version has no internet permission.", style = Support, modifier = Modifier.padding(vertical = 16.dp))
        }
    }

    if (pickRest) Sheet({ pickRest = false }) {
        Text("Default rest", style = H2.copy(fontSize = 24.sp))
        Text("Used when the plan gives no rest for an exercise.", style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
        listOf(60, 90, 120, 150, 180, 240).forEach { v ->
            ListRow(YouTube.clock(v), chevron = false, onClick = { rest = v; s.defaultRestS = v; pickRest = false }, trailing = {
                if (v == rest) Text("✓", color = C.accentText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            })
        }
    }

    if (pickStep) Sheet({ pickStep = false }) {
        Text("Cable & machine steps", style = H2.copy(fontSize = 24.sp))
        Text("How much one plate on the stack weighs. Cable and machine exercises move in these steps, so the app only suggests weights the stack can make. Change it per exercise in the set sheet.",
            style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
        Stack.choices(units).forEach { v ->
            ListRow("${formatWeight(v)} $units", chevron = false, onClick = { stackStep = v; s.setStackStep(units, v); pickStep = false }, trailing = {
                if (v == stackStep) Text("✓", color = C.accentText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            })
        }
    }

    if (confirmReset) {
        val (plans, workouts) = counts
        ConfirmDialog("Reset Open Training?",
            "This deletes $plans plan version${if (plans == 1) "" else "s"}, $workouts workout${if (workouts == 1) "" else "s"}, all progress and your profile from this phone. It cannot be undone.",
            onDismiss = { confirmReset = false }) {
            Btn("Save a backup first", Kind.Outline, Icons.Filled.Download) { save() }
            Btn("Delete everything", Kind.Danger) {
                confirmReset = false
                scope.launch {
                    app.workout.discard()
                    app.repo.resetAll()
                    nav.navigate("onboarding") { popUpTo(0) { inclusive = true } }
                }
            }
            Btn("Cancel", Kind.Ghost) { confirmReset = false }
        }
    }
}

private fun lastBackupText(v: String?): String {
    val at = v?.substringBefore('|')?.toLongOrNull() ?: return "No backup yet"
    return "Last backup ${SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(at))}"
}

@Composable
fun BackupScreen(app: OpenTrainingApp, nav: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var last by remember { mutableStateOf(app.repo.settings.lastBackup) }
    var counts by remember { mutableStateOf(0 to 0) }
    var pending by remember { mutableStateOf<Pair<String, String>?>(null) }
    val save = rememberBackupSaver(app) { last = app.repo.settings.lastBackup }
    LaunchedEffect(last) { counts = app.repo.counts() }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (text != null) pending = (ctx.displayName(uri) ?: "This backup") to text
        }
    }
    Column(Modifier.fillMaxSize()) {
        BackBar("Backup and restore", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Card {
                Row {
                    Icon(Icons.Filled.Save, null, tint = C.accentText, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        val parts = last?.split('|')
                        val at = parts?.getOrNull(0)?.toLongOrNull()
                        Text(if (at != null) "Last backup: ${SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(at))}" else "No backup yet", style = H2)
                        if (parts != null && parts.size >= 3) Text("${parts[1]} · ${(parts[2].toLongOrNull() ?: 0) / 1000} kB", style = Support)
                    }
                }
                Text("Holds every plan version, all ${counts.second} workouts, targets and your profile. Nothing is uploaded; you choose where the file goes.",
                    style = Support.copy(fontSize = 15.sp), modifier = Modifier.padding(top = 10.dp, bottom = 14.dp))
                Btn("Save a backup now", Kind.Primary, Icons.Filled.Download) { save() }
            }
            Spacer(Modifier.height(12.dp))
            Card {
                Text("Restore from a file", style = H2)
                Text("Replaces everything on this phone with the backup.", style = Support.copy(fontSize = 15.sp), modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
                Btn("Choose backup file", Kind.Outline, Icons.Filled.UploadFile) { open.launch(arrayOf("application/json", "text/plain", "*/*")) }
            }
            Text("Android also backs up app data to your Google account if device backup is on.", style = Support, modifier = Modifier.padding(vertical = 16.dp))
        }
    }
    pending?.let { (name, text) ->
        val b = remember(text) { runCatching { app.repo.json.decodeFromString(Backup.serializer(), text) }.getOrNull()?.takeIf { it.app == "open-training" } }
        if (b == null) {
            ConfirmDialog("Not a backup file", "$name is not an Open Training backup. Nothing was changed.", { pending = null }) { Btn("OK", Kind.Ghost) { pending = null } }
            return@let
        }
        val newest = remember { mutableStateOf<String?>(null) }
        LaunchedEffect(b) {
            val local = app.repo.db.workouts().allWorkouts()
            val missing = local.filter { lw -> b.workouts.none { it.startedAt == lw.startedAt } }.maxByOrNull { it.finishedAt }
            newest.value = missing?.let { "; the newest (${SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(it.finishedAt))}) is not in the backup" }
        }
        ConfirmDialog("Replace everything with this backup?",
            "$name has ${b.plans.size} plan version${if (b.plans.size == 1) "" else "s"} and ${b.workouts.size} workout${if (b.workouts.size == 1) "" else "s"}. Your phone has ${counts.second} workout${if (counts.second == 1) "" else "s"}${newest.value ?: ""}.",
            onDismiss = { pending = null }) {
            Btn("Back up this phone first", Kind.Outline, Icons.Filled.Download) { save() }
            Btn("Replace and restore", Kind.Danger) {
                pending = null
                scope.launch {
                    app.workout.discard()
                    val msg = runCatching { app.repo.restore(text) }.fold({ "Backup restored" }, { it.message ?: "Restore failed" })
                    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                    counts = app.repo.counts()
                }
            }
            Btn("Cancel", Kind.Ghost) { pending = null }
        }
    }
}
