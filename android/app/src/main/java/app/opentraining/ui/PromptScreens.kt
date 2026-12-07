package app.opentraining.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.MoodBad
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import app.opentraining.data.Profile
import app.opentraining.data.Repository
import app.opentraining.otp.OtpParser
import app.opentraining.otp.Prompts
import kotlinx.coroutines.delay

/** The prompt the user last copied, for step 2's "Other AI app" and the "copied" notice. */
object LastPrompt {
    var text: String = ""
    var copiedAt: Long = 0
}

private fun Profile.aboutLine() = listOfNotNull(
    age.takeIf { it.isNotBlank() }, gender.takeIf { it.isNotBlank() }?.lowercase(),
    height.takeIf { it.isNotBlank() }?.let { "$it $heightUnit" }, weight.takeIf { it.isNotBlank() }?.let { "$it $units" },
).joinToString(" · ")

/** Get a plan, step 1: what goes into the prompt, then copy or share it. */
@Composable
fun GetPlanScreen(repo: Repository, nav: NavController) {
    val ctx = LocalContext.current
    val p = repo.profile.collectAsState().value ?: Profile()
    var known by remember { mutableStateOf("none yet") }
    LaunchedEffect(Unit) { known = repo.knownWeights(p.units) }
    val on = remember { mutableStateMapOf<String, Boolean>() }
    var video by rememberSaveable { mutableStateOf("") }
    var editVideo by remember { mutableStateOf(false) }
    var showPrompt by remember { mutableStateOf(false) }
    fun inc(id: String) = on[id] ?: (id != "lifts" || known != "none yet")

    val prompt = Prompts.fill(repo.promptTemplate("build"), mapOf(
        "age" to p.age.takeIf { inc("about") },
        "gender" to p.gender.takeIf { inc("about") },
        "height" to p.height.takeIf { inc("about") && it.isNotBlank() }?.let { "$it ${p.heightUnit}" },
        "weight" to p.weight.takeIf { inc("about") },
        "units" to p.units,
        "goal" to p.goal.takeIf { inc("goal") },
        "days_per_week" to p.daysPerWeek.takeIf { inc("training") },
        "equipment" to p.equipment.takeIf { inc("training") },
        "injuries" to (if (inc("limits")) p.injuries.ifBlank { "none" } else null),
        "known_weights" to known.takeIf { inc("lifts") },
        "video_url" to video.trim().ifBlank { "none" },
    ))
    val rows = listOf(
        Triple("goal", "Goal", p.goal.ifBlank { "Not given" }),
        Triple("about", "About you", p.aboutLine().ifBlank { "Not given" }),
        Triple("training", "Training", listOfNotNull(p.daysPerWeek.takeIf { it.isNotBlank() }?.let { "$it days a week" },
            p.equipment.takeIf { it.isNotBlank() }?.lowercase()).joinToString(" · ").ifBlank { "Not given" }),
        Triple("limits", "Limits", p.injuries.ifBlank { "None given" }),
        Triple("lifts", "Recent lifts", if (known == "none yet") "None yet" else known),
    )

    Column(Modifier.fillMaxSize()) {
        BackBar("Get a plan", "Step 1 of 3 · Copy the prompt", onBack = { nav.popBackStack() })
        StepBar(1, 3)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("The prompt teaches your AI the plan format and tells it about you. Untick anything you'd rather not share.",
                style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(bottom = 16.dp))
            Card(padding = 4.dp) {
                rows.forEachIndexed { i, (id, label, value) ->
                    if (i > 0) RowDivider()
                    ListRow(label, value, chevron = false, onClick = { on[id] = !inc(id) }, trailing = { Toggle(inc(id)) { on[id] = it } })
                }
            }
            Spacer(Modifier.height(12.dp))
            ListRow("Build it from a YouTube video", video.ifBlank { "Optional. Works best with Gemini." }, Icons.Filled.PlayCircleOutline, onClick = { editVideo = true })
            ListRow("See the full prompt", "%,d characters".format(prompt.length), Icons.Filled.Visibility, onClick = { showPrompt = true })
            Spacer(Modifier.height(16.dp))
        }
        Dock {
            Btn("Copy prompt", Kind.Primary, Icons.Filled.ContentCopy) {
                ctx.copy("Open Training prompt", prompt, toast = false); LastPrompt.text = prompt; LastPrompt.copiedAt = System.currentTimeMillis()
                nav.navigate("ask/plan/2")
            }
            Btn("Share to my AI app", Kind.Secondary, Icons.Filled.Share) {
                LastPrompt.text = prompt; ctx.shareText(prompt); nav.navigate("ask/plan/2")
            }
        }
    }
    if (editVideo) {
        var v by remember { mutableStateOf(video) }
        Dialog(onDismissRequest = { editVideo = false }) {
            Column(Modifier.fillMaxWidth().background(C.surface2, RoundedCornerShape(28.dp)).padding(24.dp), verticalArrangement = gap) {
                Text("Build from a YouTube video", style = H2)
                Text("Paste a link to a workout video. Your AI turns it into a plan; Gemini can watch YouTube itself.", style = Support)
                Field(null, v, placeholder = "https://youtu.be/...") { v = it }
                Btn("Use this video", Kind.Primary) { video = v.trim(); editVideo = false }
                if (video.isNotBlank()) Btn("Remove video", Kind.Ghost) { video = ""; editVideo = false }
            }
        }
    }
    if (showPrompt) PromptDialog(prompt) { showPrompt = false }
}

@Composable
private fun PromptDialog(prompt: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).background(C.surface2, RoundedCornerShape(28.dp)).padding(20.dp)) {
            Text("Exactly what is copied", style = H2, modifier = Modifier.padding(bottom = 12.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Text(prompt, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp, color = C.muted)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Close", color = C.text) }
        }
    }
}

/** Steps 2 and 3, shared by Get a plan and Adjust with AI. */
@Composable
fun AskStepsScreen(nav: NavController, kind: String, step: Int) {
    val ctx = LocalContext.current
    val title = if (kind == "adjust") "Adjust with AI" else "Get a plan"
    if (step == 2) {
        var notice by remember { mutableStateOf(System.currentTimeMillis() - LastPrompt.copiedAt < 5000) }
        LaunchedEffect(Unit) { delay(4000); notice = false }
        Column(Modifier.fillMaxSize()) {
            BackBar(title, "Step 2 of 3 · Ask your AI", onBack = { nav.popBackStack() })
            StepBar(2, 3)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Text("Paste it into your AI", style = Headline)
                Text("Open a new chat, paste, and answer its questions. It usually asks two or three.", style = Support.copy(fontSize = 16.sp),
                    modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
                listOf(Triple("C", "Open ChatGPT", "https://chatgpt.com/"), Triple("C", "Open Claude", "https://claude.ai/new"),
                    Triple("G", "Open Gemini", "https://gemini.google.com/app")).forEach { (l, t, url) ->
                    AiRow(l, t) { ctx.openUrl(url) }
                }
                AiRow("…", "Other AI app") { ctx.shareText(LastPrompt.text) }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).background(C.accentSoft, RoundedCornerShape(18.dp)).padding(18.dp)) {
                    Icon(Icons.Filled.IosShare, null, tint = C.accentText, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(14.dp))
                    Text("When the plan arrives, tap Share under the reply and pick Open Training. Copying the whole reply works too.", style = Body.copy(fontSize = 16.sp))
                }
                if (notice) Row(Modifier.fillMaxWidth().padding(top = 20.dp).background(C.text, RoundedCornerShape(14.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircleOutline, null, tint = androidx.compose.ui.graphics.Color(0xFF15803D), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Prompt copied (%,d characters)".format(LastPrompt.text.length), color = C.bg, fontSize = 16.sp)
                }
            }
            Dock { Btn("I have the reply", Kind.Primary, Icons.AutoMirrored.Filled.ArrowForward) { nav.navigate("ask/$kind/3") } }
        }
    } else {
        var clip by remember { mutableStateOf<String?>(null) }
        // The clipboard is readable only while the app has focus; read it once the screen is up.
        LaunchedEffect(Unit) { delay(300); clip = ctx.clipboardText()?.takeIf { it.isNotBlank() && it != LastPrompt.text } }
        Column(Modifier.fillMaxSize()) {
            BackBar(title, "Step 3 of 3 · Bring the reply back", onBack = { nav.popBackStack() })
            StepBar(3, 3)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Text("Bring the reply back", style = Headline)
                Text("Share it from your AI app, or copy the whole reply and paste here.", style = Support.copy(fontSize = 16.sp),
                    modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
                val c = clip
                if (c != null) {
                    val hasPlan = OtpParser.extractJson(c) != null
                    Card(border = C.accent, color = C.surface) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.ContentPaste, null, tint = C.accentText, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("On your clipboard", color = C.accentText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(c.take(240), fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 18.sp, color = C.muted, maxLines = 5,
                            modifier = Modifier.padding(vertical = 8.dp))
                        Text("%.1f kB · ".format(c.length / 1000.0) + if (hasPlan) "contains a plan" else "no plan found yet",
                            color = if (hasPlan) C.ok else C.warn, fontSize = 15.sp)
                    }
                    Row(Modifier.padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).height(1.dp).background(C.line))
                        Text("or", style = Support, modifier = Modifier.padding(horizontal = 16.dp))
                        Box(Modifier.weight(1f).height(1.dp).background(C.line))
                    }
                }
                Card {
                    Text("From the AI app", style = Body.copy(fontWeight = FontWeight.SemiBold))
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(56.dp).background(C.surface3, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Filled.IosShare, null, tint = C.text) }
                            Text("Share", style = Support, modifier = Modifier.padding(top = 6.dp))
                        }
                        Icon(Icons.Filled.ArrowForward, null, tint = C.muted, modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).size(18.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(56.dp).background(C.accent, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Filled.FitnessCenter, null, tint = C.onAccent) }
                            Text("Open Training", style = Support, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
            Dock {
                Btn("Paste and check", Kind.Primary, Icons.Filled.ContentPaste) {
                    val t = ctx.clipboardText()
                    if (t.isNullOrBlank()) android.widget.Toast.makeText(ctx, "The clipboard is empty", android.widget.Toast.LENGTH_SHORT).show()
                    else Inbox.text.value = t
                }
            }
        }
    }
}

@Composable
private fun AiRow(letter: String, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).background(C.surface, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).background(C.surface3, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Text(letter, color = C.muted, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(16.dp))
        Text(title, style = Body.copy(fontSize = 18.sp), modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = C.muted, modifier = Modifier.size(20.dp))
    }
}

private data class Reason(val kind: String, val title: String, val icon: ImageVector)

private val reasons = listOf(
    Reason("injury", "I got injured", Icons.Filled.Healing),
    Reason("new-goal", "New goal", Icons.Filled.Flag),
    Reason("too-easy", "Too easy", Icons.Filled.SentimentSatisfied),
    Reason("too-hard", "Too hard", Icons.Filled.MoodBad),
    Reason("fewer-days", "Fewer days", Icons.Filled.EventBusy),
    Reason("travel", "Travelling", Icons.Filled.Luggage),
    Reason("review", "Review my last weeks", Icons.AutoMirrored.Filled.ShowChart),
)

/** Adjust with AI, step 1: what changed, then the details for it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdjustScreen(repo: Repository, nav: NavController) {
    val ctx = LocalContext.current
    val active by repo.activePlan.collectAsState(initial = null)
    val p = repo.profile.collectAsState().value ?: Profile()
    var kind by rememberSaveable { mutableStateOf("injury") }
    var details by rememberSaveable { mutableStateOf(false) }
    val v = remember { mutableStateMapOf<String, String>() }
    var planJson by remember { mutableStateOf("") }
    var log by remember { mutableStateOf("") }
    LaunchedEffect(active) { planJson = repo.exportPlan() ?: ""; log = repo.logSummary() }
    BackHandler(enabled = details) { details = false }
    val reason = reasons.first { it.kind == kind }

    if (!details) {
        Column(Modifier.fillMaxSize()) {
            BackBar("Adjust with AI", "Step 1 of 3 · What changed?", onBack = { nav.popBackStack() })
            StepBar(1, 3)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Text("Your AI gets the current plan, your recent sessions and your profile, plus what you pick here.",
                    style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(bottom = 16.dp))
                if (active == null) Text("Import a plan first.", style = Body)
                reasons.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = gap, modifier = Modifier.padding(bottom = 12.dp)) {
                        pair.forEach { r ->
                            val on = r.kind == kind
                            Column(
                                Modifier.weight(1f).heightIn(min = 112.dp)
                                    .background(if (on) C.accentSoft else C.surface, RoundedCornerShape(20.dp))
                                    .then(if (on) Modifier.border(2.dp, C.accent, RoundedCornerShape(20.dp)) else Modifier)
                                    .clickable { kind = r.kind }.padding(18.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Icon(r.icon, null, tint = if (on) C.accentText else C.muted)
                                Text(r.title, style = Body.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium), modifier = Modifier.padding(top = 16.dp))
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Dock { Btn("Next", Kind.Primary, enabled = active != null) { details = true } }
        }
        return
    }

    val description = when (kind) {
        "injury" -> listOfNotNull(
            listOfNotNull(v["side"]?.takeIf { it != "Both" }, v["where"]).joinToString(" ").ifBlank { null }?.let { it + (if (v["side"] == "Both") ", both sides" else "") },
            v["hurts"]?.takeIf { it.isNotBlank() },
            v["fine"]?.takeIf { it.isNotBlank() }?.let { "Still fine: $it" },
        ).joinToString(". ")
        else -> ""
    }
    val values = mapOf(
        "injury_description" to description,
        "new_goal" to v["new_goal"],
        "details" to v["details"],
        "days_per_week" to (v["days_per_week"] ?: p.daysPerWeek),
        "duration" to v["duration"],
        "equipment" to v["equipment"],
        "log_summary" to log,
        "current_plan_json" to planJson,
    )
    var prompt = Prompts.fill(repo.promptTemplate(kind), values)
    // Every adjustment sees recent sessions and how they felt; the review prompt has them built in.
    if (kind != "review" && log != "no sessions logged yet") prompt += "\n\nMy recent sessions (how each felt, weight x reps per set):\n$log"

    Column(Modifier.fillMaxSize().imePadding()) {
        BackBar("Adjust with AI", "Step 1 of 3 · ${reason.title}", onBack = { details = false })
        StepBar(1, 3)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when (kind) {
                "injury" -> {
                    Text("Where?", style = Support)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                        listOf("Shoulder", "Elbow", "Wrist", "Lower back", "Hip", "Knee", "Ankle", "Neck").forEach { w -> Pill(w, v["where"] == w) { v["where"] = w } }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                        listOf("Left", "Right", "Both").forEach { s -> Pill(s, v["side"] == s) { v["side"] = if (v["side"] == s) "" else s } }
                    }
                    Field("What hurts?", v["hurts"] ?: "", minLines = 2, placeholder = "Front of the shoulder when pressing, about 4/10") { v["hurts"] = it }
                    Spacer(Modifier.height(12.dp))
                    Field("What still feels fine?", v["fine"] ?: "", placeholder = "Pulling, deadlifts, rotation work, lunges") { v["fine"] = it }
                    Row(Modifier.fillMaxWidth().padding(top = 16.dp).background(C.warnSoft, RoundedCornerShape(16.dp)).padding(16.dp)) {
                        Icon(Icons.Filled.HealthAndSafety, null, tint = C.warn, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Sharp, worsening or lasting pain needs a physio or doctor, not a plan change. The prompt tells your AI this too.", style = Body.copy(fontSize = 15.sp))
                    }
                }
                "new-goal" -> Field("Your new goal", v["new_goal"] ?: "", minLines = 3, placeholder = "Run a half marathon in May without losing strength") { v["new_goal"] = it }
                "too-easy", "too-hard" -> Field(if (kind == "too-easy") "What feels too easy?" else "What feels too hard?", v["details"] ?: "", minLines = 3,
                    placeholder = if (kind == "too-easy") "Deadlifts and rows; I finish every set with reps to spare" else "Day 2 takes 70 minutes and leaves my legs wrecked") { v["details"] = it }
                "fewer-days" -> {
                    Text("Days per week from now on", style = Support)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { n -> Pill("$n", (v["days_per_week"] ?: p.daysPerWeek) == "$n") { v["days_per_week"] = "$n" } }
                    }
                }
                "travel" -> {
                    Field("How long?", v["duration"] ?: "", placeholder = "Two weeks") { v["duration"] = it }
                    Spacer(Modifier.height(12.dp))
                    Field("What equipment will you have?", v["equipment"] ?: "", placeholder = "Hotel gym with dumbbells up to 25 kg") { v["equipment"] = it }
                }
                else -> Text("Your recent training log, with how each workout felt, goes to your AI with the plan. It reviews your progress and adjusts weights, volume or exercises.",
                    style = Body)
            }
            Spacer(Modifier.height(16.dp))
        }
        Dock {
            Btn("Copy prompt", Kind.Primary, Icons.Filled.ContentCopy) {
                ctx.copy("Open Training prompt", prompt, toast = false); LastPrompt.text = prompt; LastPrompt.copiedAt = System.currentTimeMillis()
                nav.navigate("ask/adjust/2")
            }
            Btn("Share to my AI app", Kind.Secondary, Icons.Filled.Share) { LastPrompt.text = prompt; ctx.shareText(prompt); nav.navigate("ask/adjust/2") }
        }
    }
}
