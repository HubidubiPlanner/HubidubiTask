package com.hubidubitask.desktop.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hubidubitask.core.i18n.t
import com.hubidubitask.core.i18n.I18n

// The few pieces every screen is built from. Keeping them here is what makes
// five screens look like one app: the same title, the same grouped card, the
// same 48dp row, the same two buttons.

/** A screen's title, serif, with an optional line under it and an action to its right. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val c = HubidubiTaskTheme.colors
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 14.dp)) {
        // The trailing button sits on the title's line, so a subtitle never
        // moves it: the + is in the same place on every tab.
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = c.ink,
                modifier = Modifier.weight(1f))
            trailing?.invoke(this)
        }
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.muted,
                modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
fun Dot(color: Color, size: Int = 8) {
    Box(Modifier.size(size.dp).background(color, CircleShape))
}

/** OVERDUE, NOT IN A PROJECT: the small tracked label above a group, with its count. */
@Composable
fun SectionLabel(
    text: String,
    color: Color = HubidubiTaskTheme.colors.muted,
    count: Int? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color,
            modifier = Modifier.weight(1f))
        count?.let {
            Text(it.toString(), style = MaterialTheme.typography.labelMedium, color = HubidubiTaskTheme.colors.muted)
        }
    }
}

/** A group of rows on a raised card. Borders, not shadows: flat paper stays flat. */
@Composable
fun CardGroup(
    modifier: Modifier = Modifier,
    border: Color = HubidubiTaskTheme.colors.line,
    // From the screen's edge to the card's.
    inset: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = HubidubiTaskTheme.colors
    Column(
        modifier.fillMaxWidth().padding(horizontal = inset)
            .background(c.raised).border(1.dp, border),
        content = content,
    )
}

/**
 * One tappable row inside a [CardGroup]: at least 48dp tall, an optional glyph
 * on the left, a hairline under it unless it is the last.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListRow(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    last: Boolean = false,
    startPadding: Int = 16,
    leading: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val c = HubidubiTaskTheme.colors
    Row(
        modifier.fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = startPadding.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.let { it(); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    .padding(end = 16.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
            if (!last) HorizontalDivider(color = c.line, thickness = 1.dp)
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = HubidubiTaskTheme.colors
    Button(
        onClick = onClick, enabled = enabled, shape = RectangleShape,
        // At least the usual height; taller when the words take two lines.
        modifier = modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.button, contentColor = c.onButton,
            disabledContainerColor = c.line, disabledContentColor = c.muted,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    ) { ButtonContent(text, icon) }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = HubidubiTaskTheme.colors
    OutlinedButton(
        onClick = onClick, enabled = enabled, shape = RectangleShape,
        modifier = modifier.height(48.dp),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, if (enabled) c.frame else c.line),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = c.ink, disabledContentColor = c.muted,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
    ) { ButtonContent(text, icon) }
}

@Composable
private fun ButtonContent(text: String, icon: ImageVector?) {
    icon?.let {
        Icon(it, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
}

/** Field colours shared by every text input: raised fill, clay-sand edge. */
@Composable
fun appFieldColors(): TextFieldColors {
    val c = HubidubiTaskTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = c.raised, unfocusedContainerColor = c.raised,
        disabledContainerColor = c.paper,
        focusedBorderColor = c.accent, unfocusedBorderColor = c.glyph,
        disabledBorderColor = c.line,
        focusedLabelColor = c.accent, unfocusedLabelColor = c.muted,
        cursorColor = c.accent,
    )
}

/**
 * For the field a sheet or dialog is opened to fill: the cursor is in it as
 * soon as it shows, so typing needs no tap first. Put it on that field's
 * `focusRequester`, inside the sheet's own content, where the field exists
 * by the time it asks. A new [key] asks again.
 */
@Composable
fun rememberFocusOnOpen(key: Any? = Unit): FocusRequester {
    val focus = remember { FocusRequester() }
    LaunchedEffect(key) { focus.requestFocus() }
    return focus
}

/** The title a bottom sheet opens with, plus the muted line above it. */
@Composable
fun SheetTitle(title: String, overline: String? = null) {
    val c = HubidubiTaskTheme.colors
    overline?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = c.muted)
    }
    Text(title, style = MaterialTheme.typography.headlineMedium, color = c.ink,
        modifier = Modifier.padding(top = if (overline != null) 4.dp else 0.dp, bottom = 12.dp))
}

/**
 * A sheet from the bottom edge: the one surface every item action, detail and
 * question opens in, so they all appear in the same place under the thumb.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = HubidubiTaskTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.paper,
        contentColor = c.ink,
        shape = RectangleShape,
        tonalElevation = 0.dp,
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 18.dp)
                .size(width = 36.dp, height = 4.dp)
                .background(c.glyph, RoundedCornerShape(2.dp)))
        },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                .navigationBarsPadding(),
            content = content,
        )
    }
}

/** One choice in a sheet: icon, label, optional value on the right. */
@Composable
fun ActionRow(
    icon: ImageVector,
    label: String,
    meta: String? = null,
    color: Color = HubidubiTaskTheme.colors.ink,
    enabled: Boolean = true,
    last: Boolean = false,
    onClick: () -> Unit,
) {
    val c = HubidubiTaskTheme.colors
    val tint = if (enabled) color else c.muted
    Column(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = tint,
                modifier = Modifier.weight(1f))
            meta?.let {
                Text(it, style = MaterialTheme.typography.bodySmall,
                    color = c.muted)
            }
        }
        if (!last) HorizontalDivider(color = c.line, thickness = 1.dp)
    }
}

// Dates are stored as ISO days in UTC (the picker hands back UTC midnight), so
// they are read back in UTC too, or a date would slide by one near midnight.
/** Today here, "yyyy-MM-dd": the local day, which due dates are, not UTC's (a day behind after midnight in Europe). */
fun todayIso(): String = java.time.LocalDate.now().toString()

/** "Friday, 25 September", in the chosen language: the line under the Incoming title. */
fun todayLong(): String = I18n.dayLong(java.time.LocalDate.now())

/** "2026-09-22" → "Tue 22 Sep", in the chosen language. Anything unparseable is shown as stored. */
fun shortDate(iso: String): String = runCatching {
    I18n.dayShort(java.time.LocalDate.parse(iso.take(10)))
}.getOrDefault(iso)

/** Two or three mutually exclusive choices side by side: protocol, range. */
@Composable
fun <T> Segmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = HubidubiTaskTheme.colors
    Row(modifier.fillMaxWidth().border(1.dp, c.glyph)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier.weight(1f).height(44.dp)
                    .background(if (on) c.button else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (on) c.onButton else c.ink)
            }
        }
    }
}

/** One entry of a [Dropdown]: what it says, and what choosing it does. */
data class DropdownItem(
    val label: String,
    val selected: Boolean = false,
    val danger: Boolean = false,
    /** Shown on the right of the entry, quieter: when a device last synced. */
    val detail: String? = null,
    /** A tick in the "done" colour: a device that has synced. */
    val done: Boolean = false,
    /** A button at the entry's right end that removes it (unpairs a device), named [removeLabel]. */
    val onRemove: (() -> Unit)? = null,
    val removeLabel: String = "",
    val onClick: () -> Unit,
)

/**
 * A setting's current value with an arrow, in a box; a tap opens its choices
 * right under it, the current one ticked. The AI Agent's choice is one.
 */
@Composable
fun Dropdown(value: String, items: List<DropdownItem>, modifier: Modifier = Modifier) {
    val c = HubidubiTaskTheme.colors
    var open by remember { mutableStateOf(false) }
    var width by remember { mutableStateOf(0) }
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)
                .onSizeChanged { width = it.width }
                .background(c.raised).border(1.dp, c.glyph)
                .clickable(role = Role.DropdownList) { open = true }
                .padding(start = 16.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = c.ink, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = c.accent,
                modifier = Modifier.size(26.dp))
        }
        ChoicesMenu(open, { open = false }, items, width)
    }
}

/** When a device last synced, short and in this device's time: "Fri 16 Oct 22:54". */
fun syncedAt(iso: String?): String = iso?.let {
    runCatching {
        val local = java.time.Instant.parse(it).atZone(java.time.ZoneId.systemDefault())
        shortDate(local.toLocalDate().toString()) + " " + "%02d:%02d".format(local.hour, local.minute)
    }.getOrNull()
} ?: t("not synced yet")

/**
 * A setting's choices, opened under it at its width. An entry's extras sit on
 * its right in columns that line up from entry to entry: a quiet detail (when
 * a device last synced), a tick (the current choice, or synced), and a button
 * that removes it (unpairs a device).
 */
@Composable
private fun ChoicesMenu(open: Boolean, onDismiss: () -> Unit, items: List<DropdownItem>, width: Int) {
    val c = HubidubiTaskTheme.colors
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val detailStyle = MaterialTheme.typography.bodySmall
    val detailWidth = items.mapNotNull { it.detail }.maxOfOrNull { measurer.measure(it, detailStyle).size.width }
        ?.let { with(density) { it.toDp() } + 2.dp }
    val ticks = items.any { it.selected || it.done }
    val removes = items.any { it.onRemove != null }
    DropdownMenu(
        expanded = open, onDismissRequest = onDismiss,
        modifier = Modifier.width(with(density) { width.toDp() }),
        shape = RectangleShape, containerColor = c.raised,
        border = androidx.compose.foundation.BorderStroke(1.dp, c.glyph),
    ) {
        items.forEach { item ->
            val extras = item.detail != null || item.selected || item.done || item.onRemove != null
            DropdownMenuItem(
                text = {
                    Text(item.label, style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (item.danger) c.danger else c.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                trailingIcon = if (extras) ({
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (detailWidth != null)
                            Text(item.detail.orEmpty(), style = detailStyle, color = c.muted, maxLines = 1,
                                textAlign = TextAlign.End, modifier = Modifier.width(detailWidth))
                        if (ticks)
                            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                                if (item.selected || item.done)
                                    Icon(Icons.Filled.Check, contentDescription = if (item.done) t("Synced") else null,
                                        tint = if (item.done) c.ok else c.accent, modifier = Modifier.size(20.dp))
                            }
                        if (removes) {
                            val remove = item.onRemove
                            if (remove != null)
                                IconButton({ onDismiss(); remove() }, Modifier.size(40.dp)) {
                                    Icon(Icons.Outlined.LinkOff, contentDescription = item.removeLabel,
                                        tint = c.danger, modifier = Modifier.size(20.dp))
                                }
                            else Spacer(Modifier.size(40.dp))
                        }
                    }
                }) else null,
                onClick = { onDismiss(); item.onClick() },
            )
        }
    }
}

/**
 * One row of Settings' table, no frames: what the setting is on the left, at
 * [labelWidth], what it is set to on the right with a chevron. The whole row
 * opens its choices; a thin line under it, except under the last.
 */
@Composable
fun SettingRow(label: String, value: String, items: List<DropdownItem>, labelWidth: Dp, last: Boolean = false) {
    val c = HubidubiTaskTheme.colors
    var open by remember { mutableStateOf(false) }
    var width by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxWidth().onSizeChanged { width = it.width }) {
        Column {
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 54.dp)
                    .clickable(role = Role.DropdownList) { open = true }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                    color = c.ink, modifier = Modifier.width(labelWidth))
                Text(value, style = MaterialTheme.typography.bodyMedium, color = c.muted, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = c.accent,
                    modifier = Modifier.size(22.dp))
            }
            if (!last) HorizontalDivider(color = c.line, thickness = 1.dp)
        }
        ChoicesMenu(open, { open = false }, items, width)
    }
}

/**
 * The table's first column: as wide as the widest of [labels] in a row's
 * type, so every value starts at one line, and at most [max].
 */
@Composable
fun labelColumnWidth(labels: List<String>, max: Dp): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
    val px = labels.maxOfOrNull { measurer.measure(it, style).size.width } ?: 0
    // A little air after the longest name, so it doesn't run into its value.
    return (with(LocalDensity.current) { px.toDp() } + 16.dp).coerceAtMost(max)
}
