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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** Colour tokens from the v2 design system. */
object C {
    val bg = Color(0xFF0E0F11)
    val surface = Color(0xFF17191C)
    val surface2 = Color(0xFF212429)
    val surface3 = Color(0xFF2A2E34)
    val line = Color(0xFF2C3036)
    val text = Color(0xFFF3F4F6)
    val muted = Color(0xFF9AA1AB)
    val accent = Color(0xFFFF5A36)
    /** Text on orange: near-black, 6.3:1. White on this orange is only 3.1:1. */
    val onAccent = Color(0xFF1A0A05)
    val accentSoft = Color(0xFF3A1E17)
    /** Accent-coloured text on dark backgrounds. */
    val accentText = Color(0xFFFF7A5C)
    val ok = Color(0xFF4ADE80)
    val okSoft = Color(0xFF16351F)
    val warn = Color(0xFFFBBF24)
    val warnSoft = Color(0xFF3A2E10)
    val danger = Color(0xFFF87171)
    val dangerSoft = Color(0xFF3B1517)
}

@Composable
fun OpenTrainingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.accent, onPrimary = C.onAccent, background = C.bg, onBackground = C.text,
            surface = C.surface, onSurface = C.text, surfaceVariant = C.surface2, onSurfaceVariant = C.muted,
            outline = C.line, secondary = C.accent, surfaceContainer = C.surface, surfaceContainerHigh = C.surface2,
            surfaceContainerHighest = C.surface2, surfaceContainerLow = C.surface, error = C.danger,
        ),
        content = content,
    )
}

val Title = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = C.text, lineHeight = 36.sp)
val Headline = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = C.text, lineHeight = 32.sp)
val H2 = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = C.text, lineHeight = 26.sp)
val Body = TextStyle(fontSize = 16.sp, color = C.text, lineHeight = 22.sp)
val Support = TextStyle(fontSize = 14.sp, color = C.muted, lineHeight = 20.sp)
val Small = Support
val Label = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = C.muted, letterSpacing = 0.8.sp)

val gap = Arrangement.spacedBy(12.dp)

@Composable
fun Card(modifier: Modifier = Modifier, color: Color = C.surface, border: Color? = null, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(color, RoundedCornerShape(20.dp))
            .then(if (border != null) Modifier.border(1.5.dp, border, RoundedCornerShape(20.dp)) else Modifier)
            .padding(padding),
        content = content,
    )
}

enum class Kind { Primary, Secondary, Tonal, Ghost, Danger, Outline }

/** Full-pill button. 56dp by default; the workout's Log button passes 64dp. */
@Composable
fun Btn(text: String, kind: Kind = Kind.Primary, icon: ImageVector? = null, modifier: Modifier = Modifier, height: Dp = 56.dp,
        enabled: Boolean = true, onClick: () -> Unit) {
    val (bg, fg) = when (kind) {
        Kind.Primary -> C.accent to C.onAccent
        Kind.Secondary -> C.surface2 to C.text
        Kind.Tonal -> C.accentSoft to C.accentText
        Kind.Ghost -> Color.Transparent to C.text
        Kind.Danger -> C.dangerSoft to C.danger
        Kind.Outline -> Color.Transparent to C.text
    }
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = height)
            .then(if (kind == Kind.Outline) Modifier.border(1.dp, C.line, RoundedCornerShape(50)) else Modifier),
        shape = RoundedCornerShape(50),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg,
            disabledContainerColor = C.surface2, disabledContentColor = C.muted),
    ) { ButtonContent(text, icon, if (height > 56.dp) 19.sp else 18.sp) }
}

@Composable
fun PrimaryButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Btn(text, Kind.Primary, icon, modifier, enabled = enabled, onClick = onClick)

@Composable
fun SecondaryButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Btn(text, Kind.Secondary, icon, modifier, onClick = onClick)

@Composable
private fun RowScope.ButtonContent(text: String, icon: ImageVector?, size: androidx.compose.ui.unit.TextUnit) {
    if (icon != null) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
    }
    Text(text, fontSize = size, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
}

/** Fixed bottom area for the screen's one primary action (P5). */
@Composable
fun Dock(modifier: Modifier = Modifier, divider: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(C.bg)
            .then(if (divider) Modifier.border(0.5.dp, C.line.copy(alpha = 0.6f)) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
fun Pill(text: String, selected: Boolean = false, color: Color = C.text, leading: ImageVector? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .background(if (selected) C.accentSoft else C.surface2, RoundedCornerShape(50))
            .then(if (selected) Modifier.border(1.5.dp, C.accent, RoundedCornerShape(50)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { Icon(leading, null, tint = if (selected) C.accentText else color, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = if (selected) C.accentText else color, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Tag(text: String, color: Color = C.accentText, bg: Color = C.accentSoft, onClick: (() -> Unit)? = null) {
    Box(
        Modifier
            .background(bg, RoundedCornerShape(6.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) { Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp) }
}

/** Back arrow, title and optional subtitle ("Step 1 of 3 · ..."). */
@Composable
fun BackBar(title: String? = null, subtitle: String? = null, close: Boolean = false, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 4.dp)) {
            Icon(if (close) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack, if (close) "Close" else "Back", tint = C.text)
        }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            if (title != null) Text(title, style = H2.copy(fontSize = 22.sp))
            if (subtitle != null) Text(subtitle, style = Support)
        }
        actions()
    }
}

/** The page title on a tab ("Today", "Plan", "Progress"). */
@Composable
fun TabTitle(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Title)
            if (subtitle != null) Text(subtitle, style = Support)
        }
        actions()
    }
}

/** Segmented step indicator under a wizard's top bar. */
@Composable
fun StepBar(step: Int, of: Int) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(of) { i -> Box(Modifier.weight(1f).height(4.dp).background(if (i < step) C.accent else C.line, RoundedCornerShape(2.dp))) }
    }
}

@Composable
fun Field(label: String?, value: String, modifier: Modifier = Modifier, number: Boolean = false, minLines: Int = 1, placeholder: String? = null,
          suffix: String? = null, onChange: (String) -> Unit) {
    Column(modifier) {
        if (label != null) Text(label, style = Support, modifier = Modifier.padding(bottom = 6.dp))
        OutlinedTextField(
            value = value, onValueChange = onChange, minLines = minLines, singleLine = minLines == 1,
            placeholder = placeholder?.let { { Text(it, color = C.muted.copy(alpha = 0.7f), fontSize = 17.sp) } },
            suffix = suffix?.let { { Text(it, color = C.muted) } },
            textStyle = TextStyle(fontSize = 18.sp, color = C.text, lineHeight = 24.sp),
            keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = C.surface2, unfocusedContainerColor = C.surface2,
                focusedBorderColor = C.accent, unfocusedBorderColor = Color.Transparent, cursorColor = C.accent,
            ),
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) =
    Text(text.uppercase(), style = Label, modifier = modifier.padding(top = 20.dp, bottom = 8.dp))

@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit) = Switch(
    checked = checked, onCheckedChange = onChange,
    colors = SwitchDefaults.colors(checkedTrackColor = C.accent, checkedThumbColor = C.onAccent,
        uncheckedTrackColor = C.surface2, uncheckedThumbColor = C.muted, uncheckedBorderColor = C.line),
)

/** A tappable settings/list row: icon, title, subtitle, and a trailing chevron or control. */
@Composable
fun ListRow(title: String, subtitle: String? = null, icon: ImageVector? = null, titleColor: Color = C.text, chevron: Boolean = true,
            trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = if (titleColor == C.text) C.muted else titleColor, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = Body.copy(fontSize = 17.sp, color = titleColor))
            if (subtitle != null) Text(subtitle, style = Support, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        when {
            trailing != null -> trailing()
            chevron && onClick != null -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted)
        }
    }
}

@Composable
fun RowDivider() = Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(C.line.copy(alpha = 0.7f)))

/** A circled number, as in the plan lists. */
@Composable
fun NumberDot(n: String, color: Color = C.surface2, fg: Color = C.muted, size: Dp = 32.dp) {
    Box(Modifier.size(size).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Text(n, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = C.surface, contentColor = C.text,
        dragHandle = { Box(Modifier.padding(top = 12.dp, bottom = 8.dp).size(36.dp, 4.dp).background(C.muted.copy(alpha = 0.5f), RoundedCornerShape(2.dp))) },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp), content = content)
    }
}

/** A confirmation dialog: title, what happens, then stacked full-width buttons (danger, if any, is red). */
@Composable
fun ConfirmDialog(title: String, body: String, onDismiss: () -> Unit, buttons: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().background(C.surface2, RoundedCornerShape(28.dp)).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = H2.copy(fontSize = 24.sp, lineHeight = 30.sp))
            Text(body, style = Support.copy(fontSize = 16.sp, lineHeight = 23.sp), modifier = Modifier.padding(bottom = 8.dp))
            buttons()
        }
    }
}

// --- intents: links open in other apps ----------------------------------------------------

fun Context.copy(label: String, text: String, toast: Boolean = true) {
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
    if (toast) Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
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
