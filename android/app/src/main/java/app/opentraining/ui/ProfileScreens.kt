package app.opentraining.ui

import androidx.compose.material.icons.filled.DeleteForever
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.opentraining.data.Profile
import app.opentraining.data.Repository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OnboardingScreen(repo: Repository, done: () -> Unit) {
    var p by remember { mutableStateOf(repo.profile.value ?: Profile()) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Welcome to Open Training", style = Small.copy(color = C.accent))
        Text("About you", style = Title)
        Text("Stays on this phone. It only leaves inside a prompt you copy yourself.", style = Small, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        ProfileForm(p) { p = it }
        Spacer(Modifier.height(20.dp))
        PrimaryButton("Continue", Icons.AutoMirrored.Filled.ArrowForward) { repo.saveProfile(p); done() }
        Spacer(Modifier.height(8.dp))
        Text("Every field can be left empty.", style = Small)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileForm(p: Profile, onChange: (Profile) -> Unit) {
    var showDays by rememberSaveable { mutableStateOf(p.daysPerWeek.isNotBlank()) }
    var showEquip by rememberSaveable { mutableStateOf(p.equipment.isNotBlank()) }
    var showInj by rememberSaveable { mutableStateOf(p.injuries.isNotBlank()) }
    Column(verticalArrangement = gap) {
        Row(horizontalArrangement = gap) {
            Field("Age", p.age, Modifier.weight(1f), number = true) { onChange(p.copy(age = it)) }
            Field("Gender", p.gender, Modifier.weight(1f)) { onChange(p.copy(gender = it)) }
        }
        Row(horizontalArrangement = gap) {
            Field("Height (${p.heightUnit})", p.height, Modifier.weight(1f), number = true) { onChange(p.copy(height = it)) }
            Field("Weight (${p.units})", p.weight, Modifier.weight(1f), number = true) { onChange(p.copy(weight = it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Units", style = Small, modifier = Modifier.padding(top = 8.dp, end = 4.dp))
            Pill("kg / cm", p.units == "kg") { onChange(p.copy(units = "kg")) }
            Pill("lb / in", p.units == "lb") { onChange(p.copy(units = "lb")) }
        }
        Field("What do you want from training?", p.goal, minLines = 3, placeholder = "Perform better at golf: more club speed and a stable lower back") { onChange(p.copy(goal = it)) }
        Text("Optional, but your programme gets much better", style = Small)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(if (p.daysPerWeek.isNotBlank()) "${p.daysPerWeek} days a week" else "+ Days per week", showDays) { showDays = !showDays }
            Pill(p.equipment.ifBlank { "+ Equipment" }.take(24), showEquip) { showEquip = !showEquip }
            Pill(if (p.injuries.isNotBlank()) "Injuries noted" else "+ Injuries", showInj) { showInj = !showInj }
        }
        if (showDays) Field("Days per week", p.daysPerWeek, number = true) { onChange(p.copy(daysPerWeek = it)) }
        if (showEquip) Field("Equipment", p.equipment, placeholder = "Full gym, home dumbbells, bodyweight only...") { onChange(p.copy(equipment = it)) }
        if (showInj) Field("Injuries or limits", p.injuries, minLines = 2) { onChange(p.copy(injuries = it)) }
    }
}

@Composable
fun ProfileScreen(repo: Repository, onReset: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by repo.profile.collectAsState()
    var p by remember(saved) { mutableStateOf(saved ?: Profile()) }
    var confirmRestore by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val text = repo.backup()
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            Toast.makeText(ctx, "Backup saved", Toast.LENGTH_SHORT).show()
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmRestore = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Profile", style = Title, modifier = Modifier.padding(bottom = 16.dp))
        ProfileForm(p) { p = it }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Save profile", enabled = p != saved) { repo.saveProfile(p); Toast.makeText(ctx, "Saved", Toast.LENGTH_SHORT).show() }

        SectionLabel("Your data")
        Text(if (app.opentraining.update.UPDATES_AVAILABLE) "Everything lives on this phone. The app goes online only to check GitHub for updates, and the switch below turns that off."
            else "Everything lives on this phone. The app has no internet permission.", style = Small, modifier = Modifier.padding(bottom = 12.dp))
        Column(verticalArrangement = gap) {
            SecondaryButton("Copy recent training for your AI", Icons.Filled.ContentCopy) {
                scope.launch {
                    val log = repo.logSummary()
                    ctx.copy("Training log", "Here is my recent training log (date, session, exercise, weight x reps per set). Review my progress and suggest what to change.\n\n$log")
                }
            }
            SecondaryButton("Export backup file", Icons.Filled.Download) {
                createBackup.launch("open-training-backup-${SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())}.json")
            }
            SecondaryButton("Restore from backup", Icons.Filled.Upload) { openBackup.launch(arrayOf("application/json", "text/plain", "*/*")) }
            SecondaryButton("Reset app", Icons.Filled.DeleteForever) { confirmReset = true }
        }

        app.opentraining.update.UpdateSettings()

        SectionLabel("About")
        Text("Open Training reads and writes Open Training Plan (OTP) 1.0, an open format any AI can write.", style = Small)
        TextButton(onClick = { ctx.openUrl("https://github.com/karvidsson/open-training-plan") }) { Text("github.com/karvidsson/open-training-plan", color = C.accent) }
        Text("Health Connect export is not in this version.", style = Small)
        Spacer(Modifier.height(24.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset the app?") },
            text = { Text("This deletes every programme, all logged sessions and progress, and your profile. Export a backup first if you might want it back.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    scope.launch { repo.resetAll(); onReset() }
                }) { Text("Delete everything", color = C.accent) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel", color = C.muted) } },
        )
    }

    confirmRestore?.let { text ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text("Replace everything?") },
            text = { Text("Restoring replaces all plans, history and your profile on this phone with the backup.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = null
                    scope.launch {
                        val msg = runCatching { repo.restore(text) }.fold({ "Backup restored" }, { it.message ?: "Restore failed" })
                        Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                    }
                }) { Text("Restore", color = C.accent) }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text("Cancel", color = C.muted) } },
        )
    }
}
