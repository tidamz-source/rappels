package fr.tidamz.rappels

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalTime

enum class Vibration(val label: String, val pattern: LongArray) {
    STANDARD("Standard", longArrayOf(0, 600, 250, 600, 250, 900)),
    COURT("Court", longArrayOf(0, 300)),
    LONG("Long", longArrayOf(0, 1400)),
    PULSATIONS("Pulsations", longArrayOf(0, 180, 120, 180, 120, 180, 120, 180, 120, 180)),
    BATTEMENT("Battement de cœur", longArrayOf(0, 120, 110, 200, 700, 120, 110, 200)),
    CRESCENDO("Crescendo", longArrayOf(0, 150, 200, 300, 200, 500, 200, 800)),
    INSISTANT("Insistant", longArrayOf(0, 900, 300, 900, 300, 900, 300, 900)),
}

data class NotifSettings(
    val vibration: Vibration = Vibration.STANDARD,
    /** null = silencieux, "default" = sonnerie d'alarme par défaut, sinon URI de la sonnerie */
    val sound: String? = DEFAULT_SOUND,
    val allDayTime: LocalTime = LocalTime.of(8, 0),
    val hideOnLock: Boolean = false,
) {
    fun soundUri(): Uri? = when (sound) {
        null -> null
        DEFAULT_SOUND -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        else -> Uri.parse(sound)
    }

    /** Android fige son et vibration d'un canal : un réglage différent = un nouveau canal. */
    fun channelId(): String =
        "rappels_" + Integer.toHexString((vibration.name + "|" + (sound ?: "silence")).hashCode())

    companion object {
        const val DEFAULT_SOUND = "default"
    }
}

object Settings {
    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(NotifSettings())
    val state: StateFlow<NotifSettings> = _state.asStateFlow()
    val value: NotifSettings get() = _state.value

    @Synchronized
    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("reglages", Context.MODE_PRIVATE)
        prefs = p
        _state.value = NotifSettings(
            vibration = runCatching { Vibration.valueOf(p.getString("vibration", null)!!) }
                .getOrDefault(Vibration.STANDARD),
            sound = if (p.contains("sound")) p.getString("sound", null) else NotifSettings.DEFAULT_SOUND,
            allDayTime = LocalTime.ofSecondOfDay(p.getInt("allDay", 8 * 3600).toLong()),
            hideOnLock = p.getBoolean("hideOnLock", false),
        )
    }

    fun update(ctx: Context, transform: (NotifSettings) -> NotifSettings) {
        val old = _state.value
        val new = transform(old)
        _state.value = new
        prefs?.edit()
            ?.putString("vibration", new.vibration.name)
            ?.putString("sound", new.sound)
            ?.putInt("allDay", new.allDayTime.toSecondOfDay())
            ?.putBoolean("hideOnLock", new.hideOnLock)
            ?.apply()
        if (new.channelId() != old.channelId()) Notifs.createChannel(ctx)
        if (new != old) {
            // Reprogramme (nouvelle heure « toute la journée ») et ré-affiche les notifs en cours.
            Actions.rescheduleAll(ctx)
            Store.refreshWidget()
        }
    }
}

fun vibrate(ctx: Context, v: Vibration) {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        ctx.getSystemService(Vibrator::class.java)
    }
    vibrator?.vibrate(VibrationEffect.createWaveform(v.pattern, -1))
}

fun soundName(ctx: Context, s: NotifSettings): String = when (s.sound) {
    null -> "Silencieux"
    NotifSettings.DEFAULT_SOUND -> "Alarme par défaut"
    else -> runCatching { RingtoneManager.getRingtone(ctx, Uri.parse(s.sound))?.getTitle(ctx) }
        .getOrNull() ?: "Sonnerie personnalisée"
}

// ---------------------------------------------------------------- Écran Réglages

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = palette()
    val s by Settings.state.collectAsState()
    var vibMenu by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            val defaultAlarm = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            Settings.update(ctx) {
                it.copy(
                    sound = when {
                        uri == null -> null
                        uri == defaultAlarm -> NotifSettings.DEFAULT_SOUND
                        else -> uri.toString()
                    }
                )
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(p.sheet)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            Modifier
                .clickable(onClick = onBack)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBackIos, contentDescription = null, tint = Orange, modifier = Modifier.size(18.dp))
            Text("Rappels", color = Orange, fontSize = 17.sp)
        }
        Text(
            "Réglages", color = p.text, fontSize = 34.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Column(Modifier.padding(16.dp)) {
            SectionTitle(p, "NOTIFICATIONS")
            Card(p) {
                SettingRow(Icons.Filled.MusicNote, Red, "Sonnerie", onClick = {
                    val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_RINGTONE)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Sonnerie des rappels")
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, s.soundUri())
                    runCatching { ringtonePicker.launch(i) }
                }) {
                    Text(soundName(ctx, s), color = p.secondary, fontSize = 16.sp, maxLines = 1)
                }
                Separator(p, 58.dp)
                Box {
                    SettingRow(Icons.Filled.Vibration, Blue, "Vibration", onClick = { vibMenu = true }) {
                        Text(s.vibration.label, color = p.secondary, fontSize = 16.sp)
                    }
                    DropdownMenu(expanded = vibMenu, onDismissRequest = { vibMenu = false }) {
                        Vibration.entries.forEach { v ->
                            DropdownMenuItem(
                                text = { Text(v.label, fontWeight = if (v == s.vibration) FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    vibrate(ctx, v)
                                    Settings.update(ctx) { it.copy(vibration = v) }
                                    vibMenu = false
                                }
                            )
                        }
                    }
                }
                Separator(p, 58.dp)
                Text(
                    "Tester la vibration",
                    color = Orange, fontSize = 17.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vibrate(ctx, s.vibration) }
                        .padding(horizontal = 58.dp, vertical = 13.dp)
                )
            }
            Footer(p, "Choisir un motif le fait vibrer pour que tu puisses le sentir.")

            Spacer(Modifier.height(24.dp))
            SectionTitle(p, "RAPPELS « TOUTE LA JOURNÉE »")
            Card(p) {
                SettingRow(Icons.Filled.Schedule, Orange, "Heure de la notification", onClick = { pickTime = true }) {
                    Text(s.allDayTime.format(TIME_FMT), color = Orange, fontSize = 16.sp)
                }
            }
            Footer(p, "La notification reste ensuite affichée jusqu'à ce que tu coches le rappel.")

            Spacer(Modifier.height(24.dp))
            SectionTitle(p, "ÉCRAN DE VERROUILLAGE")
            Card(p) {
                SettingRow(Icons.Filled.Lock, GrayIcon, "Masquer le contenu") {
                    Switch(
                        checked = s.hideOnLock,
                        onCheckedChange = { v -> Settings.update(ctx) { it.copy(hideOnLock = v) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = Green, checkedThumbColor = Color.White, checkedBorderColor = Green)
                    )
                }
            }
            Footer(
                p,
                if (s.hideOnLock) "Téléphone verrouillé, la notification affiche seulement « Rappel »."
                else "Le titre et la note du rappel sont visibles sur l'écran verrouillé."
            )

            Spacer(Modifier.height(24.dp))
            Card(p) {
                SettingRow(Icons.Filled.Tune, GrayIcon, "Réglages Android des notifications", onClick = {
                    val i = Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, s.channelId())
                    runCatching { ctx.startActivity(i) }
                }) {}
            }
            Footer(p, "Pour le volume, le mode Ne pas déranger ou les pastilles.")
        }
    }

    if (pickTime) {
        val state = rememberTimePickerState(initialHour = s.allDayTime.hour, initialMinute = s.allDayTime.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = {
                    val t = LocalTime.of(state.hour, state.minute)
                    Settings.update(ctx) { it.copy(allDayTime = t) }
                    pickTime = false
                }) { Text("OK", color = Orange) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Annuler", color = Orange) } },
            text = { TimePicker(state = state) }
        )
    }
}

@Composable
private fun SectionTitle(p: Palette, text: String) {
    Text(text, color = p.secondary, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, bottom = 6.dp))
}

@Composable
private fun Footer(p: Palette, text: String) {
    Text(text, color = p.secondary, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp))
}
