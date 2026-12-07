package app.opentraining.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.opentraining.data.Repository
import app.opentraining.data.weightIn
import app.opentraining.otp.ImportResult
import app.opentraining.otp.OtpParser
import app.opentraining.otp.PlanDiff
import app.opentraining.otp.formatWeight
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Text shared into the app, waiting for the import screen. */
object Inbox {
    val text = MutableStateFlow<String?>(null)
}

@Composable
fun ImportScreen(repo: Repository, nav: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val inbox by Inbox.text.collectAsState()
    var text by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<ImportResult?>(null) }
    val active by repo.activePlan.collectAsState(initial = null)
    val states by repo.states.collectAsState(initial = emptyMap())

    LaunchedEffect(inbox) {
        inbox?.let {
            text = it
            result = OtpParser.parse(it)
            Inbox.text.value = null
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        BackBar(onBack = { nav.popBackStack() })
        when (val r = result) {
            null -> {
                Text("Paste the AI's reply", style = Title)
                Text("The whole reply is fine; the app finds the JSON block in it.", style = Small, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
                PrimaryButton("Paste from clipboard", Icons.Filled.ContentPaste) {
                    val clip = ctx.clipboardText()
                    if (clip.isNullOrBlank()) android.widget.Toast.makeText(ctx, "The clipboard is empty", android.widget.Toast.LENGTH_SHORT).show()
                    else { text = clip; result = OtpParser.parse(clip) }
                }
                Spacer(Modifier.height(16.dp))
                Field("Or type / paste here", text, minLines = 6) { text = it }
                Spacer(Modifier.height(12.dp))
                SecondaryButton("Check plan", Icons.Filled.Check) { result = OtpParser.parse(text) }
                Spacer(Modifier.height(24.dp))
                Steps()
            }
            is ImportResult.Invalid -> {
                Text("This plan does not import yet", style = Title)
                Text("No need to edit JSON: copy the fix prompt, paste it into the same AI chat, and share the new reply back.",
                    style = Small, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
                Card {
                    r.errors.take(12).forEach { e ->
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Icon(Icons.Filled.ErrorOutline, null, tint = C.accent, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(e, style = Body)
                        }
                    }
                    if (r.errors.size > 12) Text("... and ${r.errors.size - 12} more", style = Small)
                }
                Spacer(Modifier.height(16.dp))
                PrimaryButton("Copy fix prompt", Icons.Filled.ContentCopy) { ctx.copy("Fix prompt", r.fixPrompt) }
                Spacer(Modifier.height(12.dp))
                SecondaryButton("Share fix prompt", Icons.Filled.Share) { ctx.shareText(r.fixPrompt) }
                Spacer(Modifier.height(12.dp))
                SecondaryButton("Paste a new reply", Icons.Filled.ContentPaste) { result = null; text = "" }
            }
            is ImportResult.Ok -> {
                val plan = r.plan
                val cur = active?.takeIf { it.plan.id == plan.id }
                Text(plan.name, style = Title)
                val perWeek = plan.schedule.count { it != "rest" }
                Text(listOfNotNull(
                    plan.weeks?.let { "$it weeks" },
                    if (perWeek > 0) "$perWeek sessions a week" else null,
                    "version ${plan.version}",
                    plan.createdBy?.let { "from $it" },
                ).joinToString(" · "), style = Small, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))

                if (cur != null) {
                    Card(color = C.accentSoft) {
                        Text(
                            if (plan.version > cur.plan.version) "Revision of your plan: v${cur.plan.version} -> v${plan.version}"
                            else "Same plan, version ${plan.version}; you have version ${cur.plan.version}. Saving makes this one active.",
                            style = Body.copy(fontWeight = FontWeight.SemiBold),
                        )
                        if (plan.changes.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("What the AI changed, and why", style = Small)
                            plan.changes.forEach { c ->
                                Row(Modifier.padding(top = 8.dp)) {
                                    Tag(c.type, color = if (c.type == "added") C.ok else C.accent, bg = C.surface2)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(c.target, style = Body)
                                        Text(c.reason, style = Small)
                                    }
                                }
                            }
                        }
                        val diff = PlanDiff.diff(cur.plan, plan)
                        if (diff.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text("What the app sees changing", style = Small)
                            diff.forEach { d -> Text("${d.type}: ${d.target}${d.detail?.let { " ($it)" } ?: ""}", style = Body, modifier = Modifier.padding(top = 4.dp)) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                r.warnings.forEach { w -> Text(w, style = Small.copy(color = C.accent), modifier = Modifier.padding(bottom = 6.dp)) }

                var sel by remember(plan) { mutableStateOf(plan.sessions.first().key) }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    plan.sessions.forEach { s -> Pill(pillTitle(s.key, s.name), s.key == sel) { sel = s.key } }
                }
                Spacer(Modifier.height(12.dp))
                val session = plan.session(sel)!!
                Card {
                    if (session.warmup.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Warm-up: " + session.warmup.joinToString(", ") { it.name.lowercase() }, style = Body, modifier = Modifier.weight(1f))
                            Text("${warmupMinutes(session)} min", style = Small)
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    session.exercises.forEach { e ->
                        val key = repo.exerciseKey(e)
                        val st = states[key]
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(e.name, style = Body, modifier = Modifier.weight(1f))
                                val t = PlanDiff.prescription(e, plan.units) + if (e.weight == null && e.isWeighted) " · weight?" else ""
                                Text(t, style = Small.copy(color = if (e.weight == null && e.isWeighted) C.accent else C.muted))
                            }
                            if (e.weight == null && e.isWeighted) {
                                val saved = st?.weightIn(plan.units)
                                Flag(when {
                                    saved != null -> "Weight not given; keeps your current ${formatWeight(saved)} ${plan.units}."
                                    st?.weight != null -> "The saved weight has no known unit. Confirm a weight in your first session."
                                    else -> "Weight not given: you set it on the first session."
                                })
                            }
                            if (e.exerciseId == null) {
                                val m = repo.catalogue.match(e.name)
                                Flag(when {
                                    m == null -> "\"${e.name}\" is not in the exercise list; tracked as its own exercise."
                                    m.exact -> null
                                    else -> "\"${e.name}\" looks like ${m.name}; tracked separately unless the AI adds exercise_id."
                                })
                            } else if (!e.exerciseId.startsWith("custom:") && repo.catalogue.byId(e.exerciseId) == null) {
                                Flag("Unknown exercise id \"${e.exerciseId}\"; tracked as its own exercise.")
                            }
                            e.notes?.let { Text(it, style = Small, modifier = Modifier.padding(top = 2.dp)) }
                        }
                    }
                }
                plan.disclaimer?.let { Text(it, style = Small, modifier = Modifier.padding(top = 12.dp)) }
                Spacer(Modifier.height(16.dp))
                PrimaryButton(if (cur != null) "Save version ${plan.version}" else "Save programme", Icons.Filled.Check) {
                    scope.launch {
                        repo.savePlan(r)
                        nav.navigate("today") { popUpTo(0) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SecondaryButton("Discard") { result = null; text = "" }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Flag(text: String?) {
    if (text == null) return
    Text(
        text, style = Small.copy(color = C.text),
        modifier = Modifier.padding(top = 6.dp).fillMaxWidth()
            .background(C.accentSoft, androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}
