package app.opentraining.ui

import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.opentraining.OpenTrainingApp
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun PlanScreen(app: OpenTrainingApp, nav: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val active by app.repo.activePlan.collectAsState(initial = null)
    val states by app.repo.states.collectAsState(initial = emptyMap())
    var confirmDelete by remember { mutableStateOf(false) }
    val versions by remember(active?.plan?.id) { active?.plan?.id?.let { app.repo.versions(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        val a = active
        Text(a?.plan?.name ?: "Workouts", style = Title)
        if (a != null) {
            val perWeek = a.plan.schedule.count { it != "rest" }
            Text(listOfNotNull(
                a.plan.weeks?.let { "$it weeks" }, if (perWeek > 0) "$perWeek sessions a week" else null,
                "v${a.plan.version}", a.plan.createdBy?.let { "from $it" },
            ).joinToString(" · "), style = Small, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            a.plan.goal?.let { Text("Goal: $it", style = Body, modifier = Modifier.padding(bottom = 12.dp)) }

            var sel by remember(a.row.rowId) { mutableStateOf(a.plan.sessions.first().key) }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                a.plan.sessions.forEach { s -> Pill(pillTitle(s.key, s.name), s.key == sel) { sel = s.key } }
            }
            Spacer(Modifier.height(12.dp))
            val s = a.plan.session(sel) ?: a.plan.sessions.first()
            Card {
                if (s.warmup.isNotEmpty()) {
                    Text("Warm-up", style = Small)
                    s.warmup.forEach { ItemRow(it.name, itemText(it)) }
                    Spacer(Modifier.height(10.dp))
                }
                Text("Exercises", style = Small)
                s.exercises.forEach { e ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(e.name, style = Body, modifier = Modifier.weight(1f))
                        Text(targetText(e, states[app.repo.exerciseKey(e)], a.plan.units), style = Small)
                        VideoButton(e.name, e.video)
                    }
                }
                if (s.cooldown.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Cool-down", style = Small)
                    s.cooldown.forEach { ItemRow(it.name, itemText(it)) }
                }
                s.notes?.let { Text(it, style = Small, modifier = Modifier.padding(top = 8.dp)) }
            }
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = gap) {
                PrimaryButton("Adjust with AI", Icons.Filled.Tune) { nav.navigate("followup") }
                SecondaryButton("Paste a revised plan", Icons.Filled.ContentPaste) { nav.navigate("import") }
                SecondaryButton("Share plan JSON", Icons.Filled.Share) {
                    scope.launch { app.repo.exportPlan()?.let { ctx.shareText(it, "${a.plan.name}.json") } }
                }
                SecondaryButton("Delete programme", Icons.Filled.Delete) { confirmDelete = true }
            }
            if (versions.size > 1) {
                SectionLabel("Versions")
                versions.forEach { v ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Version ${v.version}", style = Body)
                            Text("Imported ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(v.importedAt))}", style = Small)
                        }
                        if (v.active) Tag("active", C.ok, C.surface2)
                        else TextButton(onClick = { scope.launch { app.repo.activate(v.rowId) } }) { Text("Use this", color = C.accent) }
                    }
                }
                Text("History stays as it was; only future sessions follow the version you pick.", style = Small)
            }
            SectionLabel("New plan")
        } else {
            Text("No plan yet.", style = Small, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        }
        Column(verticalArrangement = gap) {
            SecondaryButton("Build a new plan with AI", Icons.Filled.AutoAwesome) { nav.navigate("build") }
            SecondaryButton("Try the example plan", Icons.Filled.Science) { Inbox.text.value = app.repo.exampleText("golf-power") }
            if (a?.plan?.id == "example-golf-power") {
                SecondaryButton("Try the example injury revision", Icons.Filled.Science) { Inbox.text.value = app.repo.exampleText("golf-power-v2-injury") }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    val a = active
    if (confirmDelete && a != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${a.plan.name}?") },
            text = { Text("All versions of this programme are removed. Your logged sessions and progress stay.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    if (app.workout.draft.value != null) app.workout.discard()
                    scope.launch { app.repo.deletePlan(a.plan.id) }
                }) { Text("Delete", color = C.accent) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = C.muted) } },
        )
    }
}

@Composable
private fun ItemRow(name: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(name, style = Body, modifier = Modifier.weight(1f))
        Text(detail, style = Small)
    }
}
