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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.opentraining.data.Profile
import app.opentraining.data.Repository

/** Welcome, then two short steps: about you, your goal. Every field can stay empty. */
@Composable
fun OnboardingScreen(repo: Repository, nav: NavController) {
    var step by rememberSaveable { mutableStateOf(0) }
    var p by remember { mutableStateOf(repo.profile.value ?: Profile()) }
    val finish = { target: String ->
        repo.saveProfile(p)
        nav.navigate("today") { popUpTo("onboarding") { inclusive = true } }
        if (target != "today") nav.navigate(target)
    }
    BackHandler(enabled = step > 0) { step-- }
    when (step) {
        0 -> Welcome(onStart = { step = 1 }, onHavePlan = { finish("import") })
        1 -> Column(Modifier.fillMaxSize().imePadding()) {
            BackBar("About you", "Step 1 of 2", onBack = { step = 0 })
            StepBar(1, 2)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                AboutYouForm(p) { p = it }
            }
            Dock(divider = false) { Btn("Next", Kind.Primary) { step = 2 } }
        }
        else -> Column(Modifier.fillMaxSize().imePadding()) {
            BackBar("Your goal", "Step 2 of 2", onBack = { step = 1 })
            StepBar(2, 2)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                GoalForm(p) { p = it }
            }
            Dock(divider = false) { Btn("Continue to my plan", Kind.Primary, Icons.AutoMirrored.Filled.ArrowForward) { finish("today") } }
        }
    }
}

@Composable
private fun Welcome(onStart: () -> Unit, onHavePlan: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(40.dp))
            Box(Modifier.size(72.dp).background(C.accentSoft, RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.FitnessCenter, null, tint = C.accent, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.height(28.dp))
            Text("OPEN TRAINING", style = Label.copy(color = C.accentText, fontSize = 14.sp))
            Text("Your AI writes the plan. This app runs it at the gym.", style = Title.copy(fontSize = 32.sp, lineHeight = 38.sp),
                modifier = Modifier.padding(top = 6.dp, bottom = 24.dp))
            Feature(Icons.Filled.AutoAwesome, "Bring a plan from any AI", "ChatGPT, Claude, Gemini: copy one prompt, share the reply back.")
            Feature(Icons.Filled.TouchApp, "Log a set with one thumb", "Big buttons, prefilled weights, rest timer on the lock screen.")
            Feature(Icons.AutoMirrored.Filled.TrendingUp, "See progress, then adjust", "Injured, travelling, too easy? Your AI revises the plan.")
            Row(Modifier.fillMaxWidth().padding(top = 12.dp).background(C.surface, RoundedCornerShape(16.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, null, tint = C.ok, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(14.dp))
                Text("No account, no server. Your data stays on this phone.", style = Body.copy(fontSize = 15.sp))
            }
            Spacer(Modifier.height(16.dp))
        }
        Dock(divider = false) {
            Btn("Get started", Kind.Primary, Icons.AutoMirrored.Filled.ArrowForward, onClick = onStart)
            Btn("I already have a plan from my AI", Kind.Ghost, onClick = onHavePlan)
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: String, text: String) {
    Row(Modifier.padding(vertical = 10.dp)) {
        Box(Modifier.size(48.dp).background(C.surface2, RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = C.accentText, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, style = Body.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold))
            Text(text, style = Support.copy(fontSize = 15.sp))
        }
    }
}

private val genders = listOf("Female", "Male", "Non-binary", "Prefer not to say")

@Composable
fun AboutYouForm(p: Profile, onChange: (Profile) -> Unit) {
    Text("This goes into the prompt for your AI, nothing else. Skip anything.", style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(bottom = 16.dp))
    Row(Modifier.fillMaxWidth().background(C.surface2, RoundedCornerShape(50)).padding(4.dp)) {
        listOf("kg" to "kg · cm", "lb" to "lb · ft/in").forEach { (u, label) ->
            val on = p.units == u
            Box(Modifier.weight(1f).heightIn(min = 48.dp).background(if (on) C.accentSoft else C.surface2, RoundedCornerShape(50)).clickable { onChange(p.copy(units = u)) },
                contentAlignment = Alignment.Center) {
                Text(label, color = if (on) C.accentText else C.muted, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = gap) {
        Field("Age", p.age, Modifier.weight(1f), number = true) { onChange(p.copy(age = it)) }
        Column(Modifier.weight(1f)) {
            var open by remember { mutableStateOf(false) }
            Text("Gender", style = Support, modifier = Modifier.padding(bottom = 6.dp))
            Box {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).background(C.surface2, RoundedCornerShape(14.dp)).clickable { open = true }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(p.gender.ifBlank { "Choose" }, color = if (p.gender.isBlank()) C.muted else C.text, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ArrowDropDown, null, tint = C.muted)
                }
                DropdownMenu(open, { open = false }) {
                    genders.forEach { g -> DropdownMenuItem(text = { Text(g) }, onClick = { onChange(p.copy(gender = if (g == "Prefer not to say") "" else g)); open = false }) }
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = gap) {
        Field("Height", p.height, Modifier.weight(1f), number = true, suffix = p.heightUnit) { onChange(p.copy(height = it)) }
        Field("Body weight", p.weight, Modifier.weight(1f), number = true, suffix = p.units) { onChange(p.copy(weight = it)) }
    }
}

private val equipmentChoices = listOf("Full gym", "Home dumbbells", "Bodyweight")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalForm(p: Profile, onChange: (Profile) -> Unit) {
    Field("What do you want from training?", p.goal, minLines = 3, placeholder = "Perform better at golf: more club speed and a stable lower back") {
        onChange(p.copy(goal = it))
    }
    Text("Days per week", style = Support, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (2..6).forEach { n ->
            val on = p.daysPerWeek == "$n"
            Box(Modifier.weight(1f).heightIn(min = 56.dp).background(if (on) C.accentSoft else C.surface2, RoundedCornerShape(14.dp))
                .then(if (on) Modifier.border(1.5.dp, C.accent, RoundedCornerShape(14.dp)) else Modifier)
                .clickable { onChange(p.copy(daysPerWeek = if (on) "" else "$n")) }, contentAlignment = Alignment.Center) {
                Text("$n", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = if (on) C.accentText else C.text)
            }
        }
    }
    Text("Equipment", style = Support, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        equipmentChoices.forEach { e ->
            val on = p.equipment.equals(e, ignoreCase = true)
            Pill(e, on, leading = if (on) Icons.Filled.Check else null) { onChange(p.copy(equipment = if (on) "" else e)) }
        }
    }
    if (p.equipment.isNotBlank() && equipmentChoices.none { it.equals(p.equipment, ignoreCase = true) }) {
        Field(null, p.equipment, Modifier.padding(top = 8.dp)) { onChange(p.copy(equipment = it)) }
    }
    Spacer(Modifier.height(20.dp))
    Field("Injuries or limits", p.injuries, placeholder = "Left shoulder: no overhead pressing") { onChange(p.copy(injuries = it)) }
    Spacer(Modifier.height(16.dp))
}

/** Settings → Profile and goal: the same two forms, saved with one button. */
@Composable
fun ProfileEditScreen(repo: Repository, nav: NavController) {
    val saved = repo.profile.value ?: Profile()
    var p by remember { mutableStateOf(saved) }
    Column(Modifier.fillMaxSize().imePadding()) {
        BackBar("Profile and goal", "Goes into prompts you copy, nothing else", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            AboutYouForm(p) { p = it }
            Spacer(Modifier.height(8.dp))
            GoalForm(p) { p = it }
        }
        Dock {
            Btn(if (p == saved) "Saved" else "Save", Kind.Primary, Icons.Filled.Check, enabled = p != saved) { repo.saveProfile(p); nav.popBackStack() }
        }
    }
}
