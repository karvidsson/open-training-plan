package app.opentraining.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.opentraining.data.Profile
import app.opentraining.data.Repository
import app.opentraining.otp.Prompts

private data class Toggle(val id: String, val label: String, val value: String)

@Composable
fun BuildPromptScreen(repo: Repository, nav: NavController) {
    val ctx = LocalContext.current
    val p = repo.profile.collectAsState().value ?: Profile()
    var known by remember { mutableStateOf("none yet") }
    LaunchedEffect(Unit) { known = repo.knownWeights(p.units) }
    val on = remember { mutableStateMapOf<String, Boolean>() }
    var video by rememberSaveable { mutableStateOf("") }

    val toggles = listOf(
        Toggle("goal", "Goal", p.goal.ifBlank { "not given" }),
        Toggle("ag", "Age · Gender", "${p.age.ifBlank { "-" }} · ${p.gender.ifBlank { "-" }}"),
        Toggle("hw", "Height · Weight", "${p.height.ifBlank { "-" }} ${p.heightUnit} · ${p.weight.ifBlank { "-" }} ${p.units}"),
        Toggle("de", "Days · Equipment", "${if (p.daysPerWeek.isBlank()) "days not given" else "${p.daysPerWeek} days"} · ${p.equipment.ifBlank { "equipment not given" }}"),
        Toggle("inj", "Injuries", p.injuries.ifBlank { "none given" }),
        Toggle("lifts", "Recent lifts", known),
    )
    fun inc(id: String) = on[id] ?: true
    val prompt = Prompts.fill(repo.promptTemplate("build"), mapOf(
        "age" to p.age.takeIf { inc("ag") },
        "gender" to p.gender.takeIf { inc("ag") },
        "height" to p.height.takeIf { inc("hw") && it.isNotBlank() }?.let { "$it ${p.heightUnit}" },
        "weight" to p.weight.takeIf { inc("hw") },
        "units" to p.units,
        "goal" to p.goal.takeIf { inc("goal") },
        "days_per_week" to p.daysPerWeek.takeIf { inc("de") },
        "equipment" to p.equipment.takeIf { inc("de") },
        "injuries" to (if (inc("inj")) p.injuries.ifBlank { "none" } else null),
        "known_weights" to known.takeIf { inc("lifts") },
        "video_url" to video.trim().ifBlank { "none" },
    ))

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        BackBar(onBack = { nav.popBackStack() })
        Text("Build my programme", style = Title)
        Text("Your AI builds it. The app checks it before anything is saved.", style = Small, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        Card {
            Text("In the prompt", style = Small, modifier = Modifier.padding(bottom = 4.dp))
            toggles.forEach { t ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.label, style = Small)
                        Text(t.value, style = Body, maxLines = 2)
                    }
                    Switch(
                        checked = inc(t.id), onCheckedChange = { on[t.id] = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = C.accent, checkedThumbColor = Color.White,
                            uncheckedTrackColor = C.surface2, uncheckedThumbColor = C.muted, uncheckedBorderColor = C.line),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Field("Build from a YouTube video (optional, works best with Gemini)", video, placeholder = "https://youtu.be/...") { video = it }
        Spacer(Modifier.height(16.dp))
        Steps()
        Spacer(Modifier.height(16.dp))
        PromptActions(prompt, nav)
        Spacer(Modifier.height(16.dp))
        PromptPreview(prompt)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FollowUpScreen(repo: Repository, nav: NavController) {
    val active by repo.activePlan.collectAsState(initial = null)
    val p = repo.profile.collectAsState().value ?: Profile()
    var kind by rememberSaveable { mutableStateOf(Prompts.followUps.first().first) }
    val values = remember { mutableStateMapOf<String, String>() }
    var planJson by remember { mutableStateOf("") }
    var log by remember { mutableStateOf("") }
    LaunchedEffect(active) {
        planJson = repo.exportPlan() ?: ""
        log = repo.logSummary()
    }
    val template = remember(kind) { repo.promptTemplate(kind) }
    val fields = Prompts.placeholders(template).filter { it != "current_plan_json" && it != "log_summary" }
    val defaults = mapOf("days_per_week" to p.daysPerWeek, "equipment" to "", "log_summary" to log)
    val prompt = Prompts.fill(template, defaults + values.filterValues { it.isNotBlank() } + ("current_plan_json" to planJson) + ("log_summary" to log))

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        BackBar(onBack = { nav.popBackStack() })
        Text("Adjust my plan", style = Title)
        if (active == null) {
            Text("Import a plan first.", style = Small, modifier = Modifier.padding(top = 8.dp))
            return@Column
        }
        Text("Your AI gets the current plan (with today's weights) plus one new fact, and answers with a revised version you can review before saving.",
            style = Small, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Prompts.followUps.forEach { (k, title) -> Pill(title, k == kind) { kind = k } }
        }
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = gap) {
            fields.forEach { f ->
                Field(Prompts.fieldLabels[f] ?: f.replace('_', ' '), values[f] ?: defaults[f] ?: "", minLines = if (f == "days_per_week") 1 else 2,
                    number = f == "days_per_week") { values[f] = it }
            }
        }
        if (kind == "review") Text("Your recent training log is included.", style = Small, modifier = Modifier.padding(top = 4.dp))
        if (kind == "injury") Text("Pain that is more than minor needs a professional, not a plan change.", style = Small.copy(color = C.accent), modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(16.dp))
        PromptActions(prompt, nav)
        Spacer(Modifier.height(16.dp))
        PromptPreview(prompt)
    }
}

@Composable
private fun PromptActions(prompt: String, nav: NavController) {
    val ctx = LocalContext.current
    Column(verticalArrangement = gap) {
        PrimaryButton("Copy prompt", Icons.Filled.ContentCopy) { ctx.copy("Open Training prompt", prompt) }
        Row(horizontalArrangement = gap) {
            SecondaryButton("Share", Icons.Filled.Share, Modifier.weight(1f)) { ctx.shareText(prompt) }
            SecondaryButton("Paste reply", Icons.Filled.ContentPaste, Modifier.weight(1f)) { nav.navigate("import") }
        }
    }
}

@Composable
private fun PromptPreview(prompt: String) {
    Text("Exactly what is copied", style = Small, modifier = Modifier.padding(bottom = 6.dp))
    Card(color = C.surface) {
        Text(prompt.let { if (it.length > 4000) it.take(4000) + "\n..." else it }, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp, color = C.muted,
            modifier = Modifier.heightIn(max = 2000.dp))
    }
    Spacer(Modifier.height(24.dp))
}
