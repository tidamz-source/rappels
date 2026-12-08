package fr.tidamz.rappels

import android.content.Context
import androidx.glance.appwidget.updateAll
import fr.tidamz.rappels.widget.AllWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Stockage local des rappels (un fichier JSON dans l'appli). */
object Store {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var file: File? = null
    private lateinit var app: Context
    private val _items = MutableStateFlow<List<Reminder>>(emptyList())
    val items: StateFlow<List<Reminder>> = _items.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        app = context.applicationContext
        Settings.init(app)
        val f = File(app.filesDir, "rappels.json")
        file = f
        _items.value = runCatching { Reminder.listFromJson(f.readText()) }.getOrDefault(emptyList())
    }

    fun get(id: Long): Reminder? = _items.value.firstOrNull { it.id == id }

    fun upsert(r: Reminder): Job = update { list ->
        if (list.any { it.id == r.id }) list.map { if (it.id == r.id) r else it } else list + r
    }

    fun remove(id: Long): Job = update { list -> list.filterNot { it.id == id } }

    @Synchronized
    private fun update(transform: (List<Reminder>) -> List<Reminder>): Job {
        val next = transform(_items.value)
        _items.value = next
        val f = file ?: return refreshWidget()
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(Reminder.listToJson(next))
        tmp.renameTo(f)
        return refreshWidget()
    }

    fun refreshWidget(): Job = scope.launch {
        AllWidgets.forEach { w -> runCatching { w.updateAll(app) } }
    }
}
