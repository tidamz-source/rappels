package fr.tidamz.rappels

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Heure à laquelle sonne un rappel « toute la journée ». */
val ALL_DAY_TIME: LocalTime = LocalTime.of(8, 0)

enum class Repeat(val label: String) {
    NONE("Jamais"),
    DAILY("Tous les jours"),
    WEEKLY("Toutes les semaines"),
    MONTHLY("Tous les mois"),
    YEARLY("Tous les ans"),
}

data class Reminder(
    val id: Long,
    val title: String,
    val note: String = "",
    val date: LocalDate,
    /** null = toute la journée */
    val time: LocalTime? = null,
    val repeat: Repeat = Repeat.NONE,
    val done: Boolean = false,
    val doneAt: Long = 0L,
) {
    val allDay: Boolean get() = time == null

    fun triggerAt(): LocalDateTime = LocalDateTime.of(date, time ?: ALL_DAY_TIME)

    fun isOverdue(): Boolean =
        if (time == null) date.isBefore(LocalDate.now())
        else triggerAt().isBefore(LocalDateTime.now())

    private fun advanced(): Reminder = copy(
        date = when (repeat) {
            Repeat.NONE -> date
            Repeat.DAILY -> date.plusDays(1)
            Repeat.WEEKLY -> date.plusWeeks(1)
            Repeat.MONTHLY -> date.plusMonths(1)
            Repeat.YEARLY -> date.plusYears(1)
        }
    )

    /** Prochaine occurrence située dans le futur (rappels récurrents uniquement). */
    fun nextOccurrence(): Reminder {
        var next = advanced()
        val today = LocalDate.now()
        val now = LocalDateTime.now()
        var guard = 0
        while (guard++ < 5000 &&
            (if (next.allDay) !next.date.isAfter(today) else !next.triggerAt().isAfter(now))
        ) {
            next = next.advanced()
        }
        return next
    }

    fun snoozedMinutes(minutes: Long): Reminder {
        val t = LocalDateTime.now().plusMinutes(minutes).withSecond(0).withNano(0)
        return copy(date = t.toLocalDate(), time = t.toLocalTime(), done = false)
    }

    fun snoozedTomorrow(): Reminder = copy(date = LocalDate.now().plusDays(1), done = false)

    fun whenLabel(): String =
        dayLabel(date) + (time?.let { " · " + it.format(TIME_FMT) } ?: "")

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("note", note)
        .put("date", date.toEpochDay())
        .put("time", time?.toSecondOfDay() ?: -1)
        .put("repeat", repeat.name)
        .put("done", done)
        .put("doneAt", doneAt)

    companion object {
        fun blank(): Reminder {
            val now = LocalTime.now()
            val next = now.plusHours(1).withMinute(0).withSecond(0).withNano(0)
            val day = if (next.isBefore(now)) LocalDate.now().plusDays(1) else LocalDate.now()
            return Reminder(id = System.currentTimeMillis(), title = "", date = day, time = next)
        }

        fun fromJson(o: JSONObject): Reminder = Reminder(
            id = o.getLong("id"),
            title = o.optString("title"),
            note = o.optString("note"),
            date = LocalDate.ofEpochDay(o.getLong("date")),
            time = o.optInt("time", -1).takeIf { it >= 0 }?.let { LocalTime.ofSecondOfDay(it.toLong()) },
            repeat = runCatching { Repeat.valueOf(o.optString("repeat")) }.getOrDefault(Repeat.NONE),
            done = o.optBoolean("done"),
            doneAt = o.optLong("doneAt"),
        )

        fun listToJson(list: List<Reminder>): String =
            JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(s: String): List<Reminder> {
            val a = JSONArray(s)
            return (0 until a.length()).map { fromJson(a.getJSONObject(it)) }
        }
    }
}

private val FR = Locale.FRENCH
private val SHORT_FMT = DateTimeFormatter.ofPattern("EEE d MMM", FR)
private val LONG_FMT = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", FR)
val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun dayLabel(d: LocalDate, long: Boolean = false): String {
    val today = LocalDate.now()
    return when (d) {
        today -> "Aujourd'hui"
        today.plusDays(1) -> "Demain"
        today.minusDays(1) -> "Hier"
        else -> d.format(if (long) LONG_FMT else SHORT_FMT).replaceFirstChar { it.uppercase() }
    }
}
