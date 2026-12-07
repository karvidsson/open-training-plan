package app.opentraining.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object C {
    val bg = Color(0xFF0E0F11)
    val surface = Color(0xFF17191C)
    val surface2 = Color(0xFF212429)
    val line = Color(0xFF2C3036)
    val text = Color(0xFFF3F4F6)
    val muted = Color(0xFF9AA1AB)
    val accent = Color(0xFFFF5A36)
    val accentSoft = Color(0xFF3A1E17)
    val ok = Color(0xFF4ADE80)
}

@Composable
fun OpenTrainingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.accent, onPrimary = Color.White, background = C.bg, onBackground = C.text,
            surface = C.surface, onSurface = C.text, surfaceVariant = C.surface2, onSurfaceVariant = C.muted,
            outline = C.line, secondary = C.accent, surfaceContainer = C.surface, surfaceContainerHigh = C.surface2,
            surfaceContainerHighest = C.surface2, error = C.accent,
        ),
        content = content,
    )
}

val Title = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = C.text)
val H2 = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = C.text)
val Body = TextStyle(fontSize = 15.sp, color = C.text)
val Small = TextStyle(fontSize = 13.sp, color = C.muted)

@Composable
fun Card(modifier: Modifier = Modifier, color: Color = C.surface, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(color, RoundedCornerShape(18.dp))
            .border(1.dp, C.line.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun PrimaryButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(27.dp),
        colors = ButtonDefaults.buttonColors(containerColor = C.accent, contentColor = Color.White,
            disabledContainerColor = C.surface2, disabledContentColor = C.muted),
    ) { ButtonContent(text, icon) }
}

@Composable
fun SecondaryButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(27.dp),
        colors = ButtonDefaults.buttonColors(containerColor = C.surface2, contentColor = C.text),
    ) { ButtonContent(text, icon) }
}

@Composable
private fun RowScope.ButtonContent(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
fun Pill(text: String, selected: Boolean = false, color: Color = if (selected) C.accent else C.muted, onClick: (() -> Unit)? = null) {
    Box(
        Modifier
            .background(if (selected) C.accentSoft else C.surface2, RoundedCornerShape(50))
            .then(if (selected) Modifier.border(1.dp, C.accent, RoundedCornerShape(50)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, color = if (selected) C.text else color, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
}

@Composable
fun Tag(text: String, color: Color = C.accent, bg: Color = C.accentSoft, onClick: (() -> Unit)? = null) {
    Box(
        Modifier
            .background(bg, RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) { Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun BackBar(title: String? = null, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = C.muted) }
        if (title != null) Text(title, style = H2, modifier = Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
        actions()
    }
}

@Composable
fun Field(label: String, value: String, modifier: Modifier = Modifier, number: Boolean = false, minLines: Int = 1, placeholder: String? = null, onChange: (String) -> Unit) {
    Column(modifier) {
        Text(label, style = Small, modifier = Modifier.padding(bottom = 6.dp))
        OutlinedTextField(
            value = value, onValueChange = onChange, minLines = minLines, singleLine = minLines == 1,
            placeholder = placeholder?.let { { Text(it, color = C.muted.copy(alpha = 0.6f)) } },
            keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = C.surface, unfocusedContainerColor = C.surface,
                focusedBorderColor = C.accent, unfocusedBorderColor = C.line, cursorColor = C.accent,
            ),
        )
    }
}

@Composable
fun SectionLabel(text: String) = Text(text, style = H2, modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))

val gap = Arrangement.spacedBy(12.dp)

// --- intents: the app has no network; links open in other apps -------------------------

fun Context.copy(label: String, text: String) {
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
}

fun Context.shareText(text: String, subject: String? = null) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    if (subject != null) send.putExtra(Intent.EXTRA_SUBJECT, subject)
    startActivity(Intent.createChooser(send, null))
}

fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "No app can open this link", Toast.LENGTH_SHORT).show()
    }
}

fun Context.clipboardText(): String? =
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)?.coerceToText(this)?.toString()
