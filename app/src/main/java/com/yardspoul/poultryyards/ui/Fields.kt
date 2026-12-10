package com.yardspoul.poultryyards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yardspoul.poultryyards.data.Dates
import com.yardspoul.poultryyards.ui.theme.Palette
import com.yardspoul.poultryyards.ui.theme.Txt
import java.math.BigDecimal

private val InputShape = RoundedCornerShape(11.dp)
private val InputText = TextStyle(fontSize = 16.sp, color = Palette.Ink, lineHeight = 22.sp)

/** Label above a control with an optional hint below, like the web `.field`. */
@Composable
fun Field(title: String, modifier: Modifier = Modifier, hint: String = "", control: @Composable () -> Unit) {
    Column(modifier.padding(bottom = 15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, style = Txt.Label)
        control()
        if (hint.isNotEmpty()) Text(hint, style = Txt.Small)
    }
}

/** Two fields side by side (the web `.form-grid`). */
@Composable
fun FormGrid(left: @Composable (Modifier) -> Unit, right: @Composable (Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        left(Modifier.weight(1f))
        right(Modifier.weight(1f))
    }
}

private fun Modifier.inputBox(focused: Boolean, enabled: Boolean = true) = this
    .fillMaxWidth()
    .clip(InputShape)
    .background(if (enabled) Palette.InputBg else Color(0xFFF4EDE1))
    .border(if (focused) 2.dp else 1.dp, if (focused) Palette.Orange else Palette.InputBorder, InputShape)
    .defaultMinSize(minHeight = 48.dp)

@Composable
fun TextInput(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxLength: Int = 120,
    keyboard: KeyboardType = KeyboardType.Text,
    minLines: Int = 1,
    placeholder: String = "",
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val multiline = minLines > 1
    BasicTextField(
        value = value,
        onValueChange = { onChange(it.take(maxLength)) },
        modifier = modifier.fillMaxWidth(),
        textStyle = InputText,
        singleLine = !multiline,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(
            capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
            keyboardType = keyboard,
            imeAction = if (multiline) ImeAction.Default else ImeAction.Next,
        ),
        interactionSource = interaction,
        cursorBrush = SolidColor(Palette.Orange),
        decorationBox = { inner ->
            Box(
                Modifier.inputBox(focused).padding(horizontal = 11.dp, vertical = 12.dp),
                contentAlignment = if (multiline) Alignment.TopStart else Alignment.CenterStart,
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(placeholder, style = InputText, color = Palette.Mute.copy(alpha = 0.6f))
                }
                inner()
            }
        },
    )
}

@Composable
fun NumberInput(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, decimal: Boolean = false) {
    TextInput(
        value = value,
        onChange = { text -> onChange(text.filter { it.isDigit() || (decimal && (it == '.' || it == ',')) }) },
        modifier = modifier,
        maxLength = 16,
        keyboard = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
    )
}

@Composable
fun NotesField(value: String, onChange: (String) -> Unit) {
    Field("Notes") { TextInput(value, onChange, maxLength = 1500, minLines = 2) }
}

/** A select box: shows the chosen label and opens a menu of [options] (value to label). */
@Composable
fun SelectField(
    value: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    var width by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val label = options.find { it.first == value }?.second ?: placeholder
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .inputBox(open, enabled)
                .onSizeChanged { width = it.width }
                .alpha(if (enabled) 1f else 0.6f)
                .clickable(enabled = enabled, role = Role.DropdownList) { open = true }
                .padding(start = 11.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = InputText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(LineIcons.ChevronDown, null, Modifier.size(20.dp), tint = Palette.Mute)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.width(with(density) { width.toDp() }),
        ) {
            if (placeholder.isNotEmpty()) {
                DropdownMenuItem(
                    text = { Text(placeholder, color = Palette.Mute) },
                    onClick = { open = false; onSelect("") },
                )
            }
            for ((id, text) in options) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text,
                            fontWeight = if (id == value) FontWeight.Bold else FontWeight.Normal,
                            color = if (id == value) Palette.Orange else Palette.Ink,
                        )
                    },
                    onClick = { open = false; onSelect(id) },
                )
            }
        }
    }
}

/**
 * A date box that opens the Material date picker. Values are "YYYY-MM-DD" strings;
 * [optional] fields can be cleared, [max] limits the latest selectable day.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    optional: Boolean = false,
    max: String? = null,
) {
    var picking by remember { mutableStateOf(false) }
    Row(
        modifier
            .inputBox(picking)
            .clickable(role = Role.Button) { picking = true }
            .padding(start = 11.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (value.isEmpty()) "Not set" else Dates.short(value),
            style = InputText,
            color = if (value.isEmpty()) Palette.Mute.copy(alpha = 0.7f) else Palette.Ink,
            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (optional && value.isNotEmpty()) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { onChange("") }
                    .semantics { contentDescription = "Clear date" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(LineIcons.Close, null, Modifier.size(18.dp), tint = Palette.Mute)
            }
        } else {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(LineIcons.Calendar, null, Modifier.size(20.dp), tint = Palette.Mute)
            }
        }
    }
    if (picking) {
        val limits = remember(max) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val day = Dates.fromUtcMillis(utcTimeMillis)
                    return day >= "1900-01-01" && (max == null || day <= max)
                }

                override fun isSelectableYear(year: Int): Boolean =
                    year >= 1900 && (max == null || year <= Dates.year(max).toInt())
            }
        }
        val initial = value.takeIf { Dates.isValid(it) } ?: max ?: Dates.today()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = if (value.isEmpty()) null else Dates.toUtcMillis(initial),
            initialDisplayedMonthMillis = Dates.toUtcMillis(initial),
            yearRange = 1900..(max?.let { Dates.year(it).toInt() } ?: 2100),
            selectableDates = limits,
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onChange(Dates.fromUtcMillis(it)) }
                        picking = false
                    },
                    enabled = state.selectedDateMillis != null,
                ) { Text("OK", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state, modifier = Modifier.verticalScroll(rememberScrollState()))
        }
    }
}

/** A bordered group of fields with a legend (the web `fieldset`). */
@Composable
fun FieldSet(legend: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .padding(bottom = 15.dp)
            .fillMaxWidth()
            .border(1.dp, Palette.Line, RoundedCornerShape(13.dp))
            .padding(start = 11.dp, end = 11.dp, top = 10.dp),
    ) {
        Text(legend, style = Txt.Label, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
        content()
    }
}

@Composable
fun FormError(message: String) {
    if (message.isNotEmpty()) {
        Text(
            message,
            color = Palette.Error,
            fontWeight = FontWeight(690),
            fontSize = 13.9.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
}

/** Delete on the left (when present), Save on the right. */
@Composable
fun FormActions(onSave: () -> Unit, onDelete: (() -> Unit)? = null, saveLabel: String = "Save") {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onDelete != null) FarmButton("Delete", onDelete, style = BtnStyle.Danger, icon = null)
        Spacer(Modifier.weight(1f))
        FarmButton(saveLabel, onSave, icon = LineIcons.Check)
    }
}

// ---------- Parsing typed numbers ----------

/** Whole number in [min]..[max], or null. */
fun parseWhole(text: String, min: Long, max: Long): Long? {
    val value = text.trim().toBigDecimalOrNull() ?: return null
    if (value.signum() != 0 && value.stripTrailingZeros().scale() > 0) return null
    val long = runCatching { value.longValueExact() }.getOrNull() ?: return null
    return long.takeIf { it in min..max }
}

/** Kilograms with up to three decimals, converted to grams; null when invalid. */
fun parseKg(text: String, minGrams: Long, maxKg: Long = 999_999): Long? {
    val value = text.trim().replace(',', '.').toBigDecimalOrNull() ?: return null
    if (value.signum() != 0 && value.stripTrailingZeros().scale() > 3) return null
    if (value > BigDecimal.valueOf(maxKg)) return null
    val grams = value.movePointRight(3).toLong()
    return grams.takeIf { it >= minGrams }
}
