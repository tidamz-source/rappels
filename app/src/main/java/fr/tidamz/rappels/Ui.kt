package fr.tidamz.rappels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

val Orange = Color(0xFFFF9500)
val Red = Color(0xFFFF3B30)
val Blue = Color(0xFF007AFF)
val Green = Color(0xFF34C759)
val GrayIcon = Color(0xFF8E8E93)

data class Palette(
    val screen: Color,
    val sheet: Color,
    val card: Color,
    val text: Color,
    val secondary: Color,
    val separator: Color,
    val circle: Color,
)

@Composable
fun palette(): Palette = if (isSystemInDarkTheme()) {
    Palette(
        screen = Color.Black, sheet = Color(0xFF1C1C1E), card = Color(0xFF2C2C2E),
        text = Color.White, secondary = Color(0xFF8E8E93),
        separator = Color(0xFF38383A), circle = Color(0xFF636366),
    )
} else {
    Palette(
        screen = Color.White, sheet = Color(0xFFF2F2F7), card = Color.White,
        text = Color.Black, secondary = Color(0xFF8E8E93),
        separator = Color(0xFFC6C6C8), circle = Color(0xFFC7C7CC),
    )
}

@Composable
fun RappelsTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Orange, onPrimary = Color.White, background = Color.Black, surface = Color(0xFF1C1C1E))
    } else {
        lightColorScheme(primary = Orange, onPrimary = Color.White, background = Color.White, surface = Color.White)
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

// ---------------------------------------------------------------- Liste

@Composable
fun MainScreen(openId: MutableState<Long?>, openNew: MutableState<Boolean>) {
    val ctx = LocalContext.current
    val p = palette()
    val all by Store.items.collectAsState()
    var showDone by rememberSaveable { mutableStateOf(false) }
    val checking = remember { mutableStateListOf<Long>() }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Reminder?>(null) }
    var isNew by remember { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openId.value) {
        val id = openId.value ?: return@LaunchedEffect
        Store.get(id)?.let { editing = it; isNew = false; showSettings = false }
        openId.value = null
    }
    LaunchedEffect(openNew.value) {
        if (openNew.value) {
            editing = Reminder.blank(); isNew = true; showSettings = false
            openNew.value = false
        }
    }

    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false })
        return
    }

    val active = all.filter { !it.done }.sortedBy { it.triggerAt() }
    val done = all.filter { it.done }.sortedByDescending { it.doneAt }

    Scaffold(
        containerColor = p.screen,
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.screen)
                    .navigationBarsPadding()
                    .clickable { editing = Reminder.blank(); isNew = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(26.dp).clip(CircleShape).background(Orange),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("Nouveau rappel", color = Orange, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    ) { pad ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = pad) {
            item { Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = Orange, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Réglages", color = Orange, fontSize = 15.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { showDone = !showDone }) {
                        Text(
                            if (showDone) "Masquer les terminés" else "Afficher les terminés",
                            color = Orange, fontSize = 15.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text("Rappels", color = Orange, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(active.size.toString(), color = Orange, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
            } }

            if (active.isEmpty()) {
                item {
                    Text(
                        "Aucun rappel",
                        color = p.secondary, fontSize = 17.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp)
                    )
                }
            }

            items(active, key = { it.id }) { r ->
                ReminderRow(
                    r = r,
                    checked = r.id in checking,
                    onCheck = {
                        if (r.id !in checking) {
                            checking.add(r.id)
                            scope.launch {
                                delay(650)
                                Actions.complete(ctx, r.id)
                                checking.remove(r.id)
                            }
                        }
                    },
                    onClick = { editing = r; isNew = false }
                )
            }

            if (showDone && done.isNotEmpty()) {
                item {
                    Text(
                        "Terminés",
                        color = p.secondary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 4.dp)
                    )
                }
                items(done, key = { "done-${it.id}" }) { r ->
                    ReminderRow(
                        r = r,
                        checked = true,
                        onCheck = { Actions.uncomplete(ctx, r.id) },
                        onClick = { editing = r; isNew = false }
                    )
                }
            }
        }
    }

    editing?.let { r ->
        EditorSheet(initial = r, isNew = isNew, onDismiss = { editing = null })
    }
}

@Composable
fun ReminderRow(r: Reminder, checked: Boolean, onCheck: () -> Unit, onClick: () -> Unit) {
    val p = palette()
    val dateColor = if (!r.done && r.isOverdue()) Red else p.secondary
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.Top
        ) {
            CheckCircle(checked = checked, onClick = onCheck)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title, color = if (checked) p.secondary else p.text, fontSize = 17.sp)
                if (r.note.isNotBlank()) {
                    Text(r.note, color = p.secondary, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.whenLabel(), color = dateColor, fontSize = 15.sp)
                    if (r.repeat != Repeat.NONE) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.Repeat, contentDescription = "Répété", tint = dateColor, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(start = 52.dp), thickness = 0.5.dp, color = p.separator)
    }
}

@Composable
fun CheckCircle(checked: Boolean, onClick: () -> Unit) {
    val p = palette()
    Box(
        modifier = Modifier
            .padding(top = 1.dp)
            .size(24.dp)
            .clip(CircleShape)
            .border(1.5.dp, if (checked) Orange else p.circle, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (checked) Box(Modifier.size(15.dp).clip(CircleShape).background(Orange))
    }
}

// ---------------------------------------------------------------- Édition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorSheet(initial: Reminder, isNew: Boolean, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val p = palette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var title by remember(initial.id) { mutableStateOf(initial.title) }
    var note by remember(initial.id) { mutableStateOf(initial.note) }
    var date by remember(initial.id) { mutableStateOf(initial.date) }
    var timeOn by remember(initial.id) { mutableStateOf(initial.time != null) }
    var time by remember(initial.id) { mutableStateOf(initial.time ?: LocalTime.of(9, 0)) }
    var repeat by remember(initial.id) { mutableStateOf(initial.repeat) }

    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var repeatMenu by remember { mutableStateOf(false) }

    val titleFocus = remember { FocusRequester() }
    if (isNew) {
        LaunchedEffect(Unit) {
            delay(250)
            runCatching { titleFocus.requestFocus() }
        }
    }

    fun current() = initial.copy(
        title = title.trim(),
        note = note.trim(),
        date = date,
        time = if (timeOn) time else null,
        repeat = repeat,
    )

    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    val canSave = title.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.sheet,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { close() }) {
                    Text("Annuler", color = Orange, fontSize = 17.sp)
                }
                Text(
                    if (isNew) "Nouveau rappel" else "Détails",
                    color = p.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
                TextButton(
                    enabled = canSave,
                    onClick = { Actions.save(ctx, current()); close() }
                ) {
                    Text("OK", color = if (canSave) Orange else p.secondary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(12.dp))

            Card(p) {
                SheetField(title, { title = it }, "Titre", single = true, modifier = Modifier.focusRequester(titleFocus))
                Separator(p, 16.dp)
                SheetField(note, { note = it }, "Notes", single = false)
            }

            Spacer(Modifier.height(20.dp))

            Card(p) {
                SettingRow(Icons.Filled.CalendarToday, Red, "Date", onClick = { pickDate = true }) {
                    Text(dayLabel(date, long = true), color = Orange, fontSize = 16.sp)
                }
                Separator(p, 58.dp)
                SettingRow(Icons.Filled.Schedule, Blue, "Heure") {
                    if (timeOn) {
                        Text(
                            time.format(TIME_FMT), color = Orange, fontSize = 16.sp,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { pickTime = true }.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    } else {
                        Text("Toute la journée", color = p.secondary, fontSize = 15.sp, modifier = Modifier.padding(end = 8.dp))
                    }
                    Switch(
                        checked = timeOn,
                        onCheckedChange = { timeOn = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = Green, checkedThumbColor = Color.White, checkedBorderColor = Green)
                    )
                }
                Separator(p, 58.dp)
                Box {
                    SettingRow(Icons.Filled.Repeat, GrayIcon, "Répéter", onClick = { repeatMenu = true }) {
                        Text(repeat.label, color = p.secondary, fontSize = 16.sp)
                    }
                    DropdownMenu(expanded = repeatMenu, onDismissRequest = { repeatMenu = false }) {
                        Repeat.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.label, fontWeight = if (opt == repeat) FontWeight.Bold else FontWeight.Normal) },
                                onClick = { repeat = opt; repeatMenu = false }
                            )
                        }
                    }
                }
            }

            if (!isNew && !initial.done) {
                Spacer(Modifier.height(20.dp))
                Text("REPORTER", color = p.secondary, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SnoozeChip(p, "10 min", Modifier.weight(1f), enabled = canSave) {
                        Actions.save(ctx, current().snoozedMinutes(10)); close()
                    }
                    SnoozeChip(p, "1 h", Modifier.weight(1f), enabled = canSave) {
                        Actions.save(ctx, current().snoozedMinutes(60)); close()
                    }
                    SnoozeChip(p, "Demain", Modifier.weight(1f), enabled = canSave) {
                        Actions.save(ctx, current().snoozedTomorrow()); close()
                    }
                }
                Text(
                    "Pour une autre date, change la date ou l'heure ci-dessus.",
                    color = p.secondary, fontSize = 13.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 6.dp)
                )
            }

            if (!isNew) {
                Spacer(Modifier.height(20.dp))
                Card(p) {
                    Text(
                        "Supprimer le rappel",
                        color = Red, fontSize = 17.sp, textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { Actions.delete(ctx, initial.id); close() }
                            .padding(vertical = 14.dp)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.toEpochDay() * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = LocalDate.ofEpochDay(it / 86_400_000L) }
                    pickDate = false
                }) { Text("OK", color = Orange) }
            },
            dismissButton = {
                TextButton(onClick = { pickDate = false }) { Text("Annuler", color = Orange) }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (pickTime) {
        val state = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = {
                    time = LocalTime.of(state.hour, state.minute)
                    pickTime = false
                }) { Text("OK", color = Orange) }
            },
            dismissButton = {
                TextButton(onClick = { pickTime = false }) { Text("Annuler", color = Orange) }
            },
            text = { TimePicker(state = state) }
        )
    }
}

@Composable
internal fun Card(p: Palette, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.card),
        content = content
    )
}

@Composable
internal fun Separator(p: Palette, start: androidx.compose.ui.unit.Dp) {
    HorizontalDivider(modifier = Modifier.padding(start = start), thickness = 0.5.dp, color = p.separator)
}

@Composable
internal fun SheetField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    single: Boolean,
    modifier: Modifier = Modifier,
) {
    val p = palette()
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
        textStyle = TextStyle(fontSize = 17.sp, color = p.text),
        singleLine = single,
        minLines = if (single) 1 else 3,
        cursorBrush = SolidColor(Orange),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, color = p.secondary, fontSize = 17.sp)
                inner()
            }
        }
    )
}

@Composable
internal fun SettingRow(
    icon: ImageVector,
    iconBg: Color,
    label: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    val p = palette()
    val base = Modifier.fillMaxWidth()
    Row(
        modifier = (if (onClick != null) base.clickable(onClick = onClick) else base)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(7.dp)).background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, color = p.text, fontSize = 17.sp, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
internal fun SnoozeChip(p: Palette, label: String, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.card)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (enabled) Orange else p.secondary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
