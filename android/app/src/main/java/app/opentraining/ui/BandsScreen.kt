package app.opentraining.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.opentraining.OpenTrainingApp
import app.opentraining.otp.BandLevel
import app.opentraining.training.Bands
import app.opentraining.training.UserBand

/** Settings › My bands: the user's bands, lightest first. Plans name a level; the app maps it onto this list by position. */
@Composable
fun BandsScreen(app: OpenTrainingApp, nav: NavController) {
    val bands by app.repo.bands.collectAsState()
    var editing by remember { mutableStateOf<UserBand?>(null) }
    var adding by remember { mutableStateOf(false) }
    val save = { l: List<UserBand> -> app.repo.saveBands(l) }
    Column(Modifier.fillMaxSize()) {
        BackBar("My bands", "Lightest first", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("Band exercises show a colour instead of kg. Your plan asks for a light, medium, heavy or extra-heavy band; " +
                "the app picks yours by their place in this list, and moves you to the next one when you hit every rep.",
                style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(bottom = 16.dp))
            Card(padding = 0.dp) {
                bands.forEachIndexed { i, b ->
                    if (i > 0) RowDivider()
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { editing = b }.padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        BandDot(b.color, 26.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.name, style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium))
                            val sub = listOfNotNull(b.color.replaceFirstChar { it.uppercase() }.takeIf { !b.label.isNullOrBlank() }, levelText(i, bands.size))
                            if (sub.isNotEmpty()) Text(sub.joinToString(" · "), style = Support)
                        }
                        IconButton(onClick = { save(bands.move(i, i - 1)) }, enabled = i > 0) {
                            Icon(Icons.Filled.KeyboardArrowUp, "Lighter", tint = if (i > 0) C.text else C.line)
                        }
                        IconButton(onClick = { save(bands.move(i, i + 1)) }, enabled = i < bands.lastIndex) {
                            Icon(Icons.Filled.KeyboardArrowDown, "Heavier", tint = if (i < bands.lastIndex) C.text else C.line)
                        }
                        IconButton(onClick = { save(bands.filterIndexed { j, _ -> j != i }) }, enabled = bands.size > 1) {
                            Icon(Icons.Filled.DeleteOutline, "Remove", tint = if (bands.size > 1) C.muted else C.line)
                        }
                    }
                }
            }
            Text("Logged sets keep the band they were done with, so history stays right when you change this list.",
                style = Support, modifier = Modifier.padding(vertical = 12.dp))
            Spacer(Modifier.height(8.dp))
        }
        Dock(divider = false) { Btn("Add a band", Kind.Secondary, Icons.Filled.Add) { adding = true } }
    }

    if (adding) BandSheet(null, onDismiss = { adding = false }) { color, label ->
        save(bands + UserBand(Bands.newId(bands), color, label)); adding = false
    }
    editing?.let { b ->
        BandSheet(b, onDismiss = { editing = null }) { color, label ->
            save(bands.map { if (it.id == b.id) it.copy(color = color, label = label) else it }); editing = null
        }
    }
}

/** Which plan levels land on the band at [i]: "Plan's medium band". Bands in between get none. */
private fun levelText(i: Int, count: Int): String? {
    val names = mapOf("light" to "light", "medium" to "medium", "heavy" to "heavy", "x-heavy" to "extra-heavy")
    val levels = BandLevel.all.filter { BandLevel.position(it, count) == i }.map { names.getValue(it) }
    return if (levels.isEmpty()) null else "Plan's ${levels.joinToString(" and ")} band"
}

private fun <T> List<T>.move(from: Int, to: Int): List<T> {
    if (to !in indices) return this
    val m = toMutableList(); val v = m.removeAt(from); m.add(to, v); return m
}

/** Pick a colour from the palette and give the band an optional label. Adds to the heavy end. */
@Composable
private fun BandSheet(band: UserBand?, onDismiss: () -> Unit, onSave: (String, String?) -> Unit) {
    var color by remember { mutableStateOf(band?.color ?: "purple") }
    var label by remember { mutableStateOf(band?.label ?: "") }
    Sheet(onDismiss) {
        Text(if (band == null) "Add a band" else "Edit band", style = H2.copy(fontSize = 24.sp))
        Text(if (band == null) "New bands go at the heavy end; move them with the arrows." else "Colour and label; its place in the list sets its level.",
            style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
        Text("Colour", style = Support, modifier = Modifier.padding(bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Bands.palette.forEach { c ->
                val on = c == color
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { color = c }.padding(4.dp)) {
                    Box(Modifier.size(48.dp).background(bandColor(c), CircleShape)
                        .border(if (on) 3.dp else 1.dp, if (on) C.accent else C.text.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center) {
                        if (on) Icon(Icons.Filled.Check, null, tint = if (c == "yellow" || c == "grey") C.bg else C.text)
                    }
                    Text(c.replaceFirstChar { it.uppercase() }, style = Support.copy(fontSize = 12.sp), modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Field("Label (optional)", label, placeholder = "e.g. Loop 15 kg") { label = it.take(24) }
        Spacer(Modifier.height(20.dp))
        Btn(if (band == null) "Add band" else "Save band", Kind.Primary) { onSave(color, label.trim().ifEmpty { null }) }
    }
}
