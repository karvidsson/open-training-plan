package app.opentraining.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.opentraining.otp.Exercise
import app.opentraining.otp.Load
import app.opentraining.training.Bands
import app.opentraining.training.UserBand

/** The colours a band can have, as drawn. Black and grey get a light ring so they show on the dark theme. */
fun bandColor(color: String): Color = when (color) {
    "yellow" -> Color(0xFFFACC15)
    "red" -> Color(0xFFEF4444)
    "green" -> Color(0xFF22C55E)
    "blue" -> Color(0xFF3B82F6)
    "black" -> Color(0xFF0A0A0A)
    "purple" -> Color(0xFFA855F7)
    "orange" -> Color(0xFFF97316)
    "grey", "gray" -> Color(0xFF8B929C)
    else -> C.muted
}

/** A band's colour dot. */
@Composable
fun BandDot(color: String, size: Dp = 12.dp) {
    Box(Modifier.size(size).background(bandColor(color), CircleShape).border(1.dp, C.text.copy(alpha = 0.35f), CircleShape))
}

/** Colour dot and name, e.g. "● Red", in place of a weight. [suffix] follows the name ("× 12"). */
@Composable
fun BandChip(band: UserBand?, suffix: String? = null, style: TextStyle = Support, dot: Dp = 12.dp, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (band != null) { BandDot(band.color, dot); Spacer(Modifier.width(6.dp)) }
        Text((band?.name ?: "No band") + (suffix?.let { " $it" } ?: ""), style = style, maxLines = 1)
    }
}

/** What the user calls a way of loading an exercise, for the switch: "Cable", "Machine", "Band"... */
fun loadLabel(load: Load, e: Exercise?): String = when (load) {
    Load.FREE -> "Weights"
    Load.STACK -> if (e != null && Regex("machine|leg press|pull[ -]?down|pec deck|leg extension|leg curl", RegexOption.IGNORE_CASE).containsMatchIn(e.name)) "Machine" else "Cable"
    Load.BODYWEIGHT -> "Bodyweight"
    Load.BAND -> "Band"
}

/** The small "Cable · Band" switch for exercises that can be done more than one way. */
@Composable
fun LoadSwitch(options: List<Load>, selected: Load, e: Exercise?, enabled: Boolean = true, modifier: Modifier = Modifier, onPick: (Load) -> Unit) {
    Row(modifier.background(C.surface2, RoundedCornerShape(50)).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.heightIn(min = 36.dp)
                    .background(if (on) C.accentSoft else Color.Transparent, RoundedCornerShape(50))
                    .then(if (enabled && !on) Modifier.clickable { onPick(o) } else Modifier)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(loadLabel(o, e), color = if (on) C.accentText else if (enabled) C.text else C.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** The user's bands and load choices, for screens that list exercises. Provided at the app root. */
class Loads(
    val bands: List<UserBand>,
    private val choices: Map<String, String>,
    private val keyOf: (Exercise) -> String,
    private val choose: (String, Load) -> Unit,
) {
    /** The exercise done the way the user picked. */
    fun resolve(e: Exercise): Exercise = e.using(choices[keyOf(e)])
    fun choose(e: Exercise, load: Load) = choose(keyOf(e), load)
    fun byId(id: String?): UserBand? = Bands.byId(bands, id)
}

val LocalLoads = staticCompositionLocalOf { Loads(Bands.defaults, emptyMap(), { it.exerciseId ?: it.name }, { _, _ -> }) }
