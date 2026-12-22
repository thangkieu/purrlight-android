@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.thangkieu.purrlight.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thangkieu.purrlight.R

/** The big title at the top of a tab, like "Today" or "Library". */
@Composable
fun TopTitle(title: String, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = h2, modifier = Modifier.weight(1f), maxLines = 1)
        trailing()
    }
}

/** "‹ Settings": the way back, in the accent colour. */
@Composable
fun BackLink(label: String, onClick: () -> Unit, chevron: Boolean = true) {
    val p = LocalPalette.current
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (chevron) Icon(painterResource(R.drawable.ic_back), contentDescription = null, tint = p.accent, modifier = Modifier.size(20.dp))
        Text(label, color = p.accent, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

/** A white bar with Cancel on the left, the title and Save on the right, as on the edit screens. */
@Composable
fun EditBar(title: String, onCancel: () -> Unit, onSave: () -> Unit, saveEnabled: Boolean = true, cancelChevron: Boolean = true) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().background(p.card)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { BackLink("Cancel", onCancel, cancelChevron) }
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = p.ink)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                Btn("Save", onSave, enabled = saveEnabled, shape = RoundedCornerShape(22.dp))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
    }
}

/** A white card with a thin line round it. */
@Composable
fun Card(modifier: Modifier = Modifier, radius: Int = 20, padding: PaddingValues = PaddingValues(0.dp), onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(radius.dp)
    val src = remember { MutableInteractionSource() }
    val m = modifier.then(if (onClick != null) Modifier.pressBounce(src, .98f) else Modifier).fillMaxWidth().clip(shape).background(p.card).border(1.dp, p.line, shape)
        .then(if (onClick != null) Modifier.clickable(interactionSource = src, indication = LocalIndication.current, role = Role.Button, onClick = onClick) else Modifier)
        .padding(padding)
    Column(m, content = content)
}

/** A small grey heading over a group, like "Daily set". */
@Composable
fun SectionLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LocalPalette.current.sub)
}

@Composable
fun Small(text: String, modifier: Modifier = Modifier, color: Color = LocalPalette.current.sub, align: TextAlign? = null) =
    Text(text, modifier = modifier, fontSize = 13.sp, lineHeight = 19.sp, color = color, textAlign = align)

@Composable
fun Tiny(text: String, modifier: Modifier = Modifier, color: Color = LocalPalette.current.sub, align: TextAlign? = null) =
    Text(text, modifier = modifier, fontSize = 12.sp, lineHeight = 17.sp, color = color, textAlign = align)

/** One line in a card: a title, a small line under it, and something on the right. Lines between rows. */
@Composable
fun CardRow(title: String, subtitle: String? = null, last: Boolean = false, onClick: (() -> Unit)? = null, role: Role = Role.Button, trailing: @Composable () -> Unit = {}) {
    val p = LocalPalette.current
    Column {
        Row(
            Modifier.fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(role = role, onClick = onClick) else Modifier)
                .heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 16.sp, color = p.ink)
                if (subtitle != null) Tiny(subtitle)
            }
            trailing()
        }
        if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
    }
}

@Composable
fun Chevron() = Icon(painterResource(R.drawable.ic_chev), contentDescription = null, tint = Color(0xFF8A8E95), modifier = Modifier.size(18.dp))

/** The prototype's switch: a 48 by 28 track that fills with the accent colour. */
@Composable
fun PSwitch(on: Boolean) {
    val p = LocalPalette.current
    val track by animateColorAsState(if (on) p.accent else p.line2, label = "track")
    val x by animateDpAsState(if (on) 20.dp else 0.dp, if (motionOff()) androidx.compose.animation.core.snap() else spring(dampingRatio = .55f, stiffness = 600f), label = "thumb")
    Box(Modifier.size(48.dp, 28.dp).clip(RoundedCornerShape(14.dp)).background(track).padding(3.dp)) {
        Box(Modifier.offset(x = x).size(22.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, last: Boolean = false, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    CardRow(title, subtitle, last, onClick = if (enabled) ({ onChange(!checked) }) else null, role = Role.Switch) { PSwitch(checked && enabled) }
}

enum class BtnStyle { FILLED, ALT, PLAIN, DANGER, DANGER_ALT }

/** The prototype's buttons: 44 tall, rounded 14, one line of 15 semibold. */
@Composable
fun Btn(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, style: BtnStyle = BtnStyle.FILLED, enabled: Boolean = true,
    shape: RoundedCornerShape = RoundedCornerShape(14.dp), fontSize: Int = 15, sub: String? = null, icon: Int? = null,
) {
    val src = remember { MutableInteractionSource() }
    val p = LocalPalette.current
    val (bg, fg, border) = when (style) {
        BtnStyle.FILLED -> Triple(p.accent, p.onAccent, p.accent)
        BtnStyle.ALT -> Triple(p.card, p.accent, p.accent)
        BtnStyle.PLAIN -> Triple(p.card, p.ink, p.line2)
        BtnStyle.DANGER -> Triple(p.red, Color.White, p.red)
        BtnStyle.DANGER_ALT -> Triple(p.card, p.red, p.redLine)
    }
    Surface(
        onClick = onClick, enabled = enabled, shape = shape, color = bg, contentColor = fg, border = BorderStroke(1.dp, border),
        interactionSource = src,
        modifier = modifier.pressBounce(src).defaultMinSize(minHeight = 44.dp).alpha(if (enabled) 1f else 0.5f),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) Icon(painterResource(icon), contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                Text(text, fontWeight = FontWeight.SemiBold, fontSize = fontSize.sp, color = fg, textAlign = TextAlign.Center)
            }
            if (sub != null) Tiny(sub, align = TextAlign.Center)
        }
    }
}

/** A rounded pill you pick from, like a filter or a book. */
@Composable
fun Pill(text: String, selected: Boolean, count: Int? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    val bg by animateColorAsState(if (selected) p.accent else p.card, label = "pillBg")
    val fg = if (selected) p.onAccent else p.ink
    Surface(
        onClick = onClick, shape = RoundedCornerShape(18.dp), color = bg, interactionSource = src,
        border = BorderStroke(1.dp, if (selected) p.accent else p.line2), modifier = Modifier.pressBounce(src).heightIn(min = 36.dp),
    ) {
        Row(Modifier.heightIn(min = 36.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
            if (count != null) Text("$count", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = fg.copy(alpha = .7f), maxLines = 1)
        }
    }
}

/** A round 44 button, filled with the accent or white. */
@Composable
fun RoundButton(icon: Int, description: String, onClick: () -> Unit, filled: Boolean = false, tint: Color? = null, iconModifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier.pressBounce(src, .9f).size(44.dp).clip(CircleShape).background(if (filled) p.accent else p.card)
            .border(1.dp, if (filled) p.accent else p.line, CircleShape)
            .clickable(interactionSource = src, indication = LocalIndication.current, onClickLabel = description, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), contentDescription = description, tint = tint ?: if (filled) p.onAccent else p.ink, modifier = iconModifier.size(22.dp)) }
}

/** Minus, the value, plus. */
@Composable
fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit, less: String, more: String) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StepButton("−", less, onMinus)
        Text(value, modifier = Modifier.widthIn(min = 52.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink)
        StepButton("+", more, onPlus)
    }
}

@Composable
private fun StepButton(label: String, description: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(p.bg).border(1.dp, p.line, RoundedCornerShape(12.dp))
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 18.sp, color = p.ink) }
}

/** A labelled text box, like the prototype's: label over a white box with a thin line. */
@Composable
fun Field(
    label: String?, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String? = null,
    minLines: Int = 1, serif: Boolean = false, fontSize: Int = 16, singleLine: Boolean = false, hint: String? = null, labelSmall: Boolean = false,
) {
    val p = LocalPalette.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) Text(label, fontSize = if (labelSmall) 12.sp else 13.sp, fontWeight = if (labelSmall) FontWeight.Normal else FontWeight.SemiBold, color = if (labelSmall) p.sub else p.ink)
        OutlinedTextField(
            value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(), minLines = minLines, singleLine = singleLine,
            placeholder = if (placeholder != null) { { Text(placeholder, fontSize = fontSize.sp, fontFamily = if (serif) QuoteFont else Inter, color = p.sub) } } else null,
            textStyle = TextStyle(fontSize = fontSize.sp, lineHeight = (fontSize * 1.45).sp, fontFamily = if (serif) QuoteFont else Inter, color = p.ink),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = p.line2, focusedBorderColor = p.accent, unfocusedContainerColor = p.card, focusedContainerColor = p.card,
                cursorColor = p.accent,
            ),
        )
        if (hint != null) Tiny(hint)
    }
}

/** A small rounded label, like "New" or "Due today". */
@Composable
fun Chip(text: String) {
    val p = LocalPalette.current
    Text(
        text,
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(p.accentSoft).padding(horizontal = 10.dp, vertical = 4.dp),
        color = p.accentDark, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
    )
}

/** The prototype's bottom sheet: a title, a line of text, and two buttons. */
@Composable
fun Sheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.card, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** Asks before something that can't be undone. */
@Composable
fun Confirm(title: String, text: String, yes: String, danger: Boolean = false, no: String = "Keep it", onYes: () -> Unit, onDismiss: () -> Unit) {
    Sheet(onDismiss) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(text, fontSize = 15.sp, color = LocalPalette.current.sub)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(no, onDismiss, Modifier.weight(1f), BtnStyle.PLAIN)
            Btn(yes, { onDismiss(); onYes() }, Modifier.weight(1f), if (danger) BtnStyle.DANGER else BtnStyle.FILLED)
        }
    }
}

/** Asks for the backup passphrase, twice when you're setting a new one. */
@Composable
fun PassphraseDialog(title: String, text: String, twice: Boolean, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    val problem = when {
        a.isNotEmpty() && a.length < 6 -> "Use at least 6 characters."
        twice && b.isNotEmpty() && a != b -> "The two don’t match yet."
        else -> ""
    }
    val ok = a.length >= 6 && (!twice || a == b)
    Sheet(onDismiss) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Small(text)
        PassField("Passphrase", a) { a = it }
        if (twice) PassField("Type it again", b) { b = it }
        Tiny(problem, color = p.red)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Cancel", onDismiss, Modifier.weight(1f), BtnStyle.PLAIN)
            Btn("OK", { onDismiss(); onDone(a) }, Modifier.weight(1f), enabled = ok)
        }
    }
}

@Composable
private fun PassField(label: String, value: String, onChange: (String) -> Unit) {
    val p = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = value, onValueChange = onChange, singleLine = true, modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = p.line2, focusedBorderColor = p.accent, cursorColor = p.accent),
        )
    }
}

/** The dark message at the bottom, like the prototype's toast. */
@Composable
fun Toast(text: String) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).clip(RoundedCornerShape(12.dp)).background(p.ink).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(text, color = p.bg, fontSize = 14.sp)
    }
}

/** The hours as 8 AM, 9 PM. */
fun hourLabel(h: Int): String = "${if (h % 12 == 0) 12 else h % 12} ${if (h < 12) "AM" else "PM"}"

/** "1 highlight", "3 highlights". */
fun count(n: Int, word: String) = "$n ${if (n == 1) word else word + "s"}"
