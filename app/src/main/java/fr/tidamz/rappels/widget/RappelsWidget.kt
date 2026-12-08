package fr.tidamz.rappels.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import fr.tidamz.rappels.Actions
import fr.tidamz.rappels.MainActivity
import fr.tidamz.rappels.R
import fr.tidamz.rappels.Reminder
import fr.tidamz.rappels.Store
import java.time.LocalDate

val IdKey = ActionParameters.Key<Long>("id")
val NewKey = ActionParameters.Key<Boolean>("new")

/** Tous les widgets, mis à jour ensemble à chaque changement. */
val AllWidgets: List<GlanceAppWidget>
    get() = listOf(RappelsWidget(), TodayWidget(), NextWidget(), CountWidget(), AddWidget())

// ---------------------------------------------------------------- Données

private fun upcoming(all: List<Reminder>) = all.filter { !it.done }.sortedBy { it.triggerAt() }

private fun today(all: List<Reminder>): List<Reminder> {
    val d = LocalDate.now()
    return upcoming(all).filter { !it.date.isAfter(d) }
}

/** Base commune : lit les rappels et recompose à chaque changement. */
abstract class BaseWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Store.init(context)
        provideContent {
            val all by Store.items.collectAsState()
            Content(all)
        }
    }

    @Composable
    abstract fun Content(all: List<Reminder>)
}

class RappelsWidget : BaseWidget() {
    @Composable
    override fun Content(all: List<Reminder>) =
        ListContent("Rappels", upcoming(all).take(20), "Aucun rappel")
}

class TodayWidget : BaseWidget() {
    @Composable
    override fun Content(all: List<Reminder>) =
        ListContent("Aujourd'hui", today(all), "Rien pour aujourd'hui")
}

class NextWidget : BaseWidget() {
    @Composable
    override fun Content(all: List<Reminder>) = NextContent(upcoming(all).firstOrNull())
}

class CountWidget : BaseWidget() {
    @Composable
    override fun Content(all: List<Reminder>) {
        val t = today(all)
        CountContent(count = t.size, overdue = t.count { it.isOverdue() })
    }
}

class AddWidget : BaseWidget() {
    @Composable
    override fun Content(all: List<Reminder>) = AddContent()
}

class RappelsWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = RappelsWidget() }
class TodayWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodayWidget() }
class NextWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = NextWidget() }
class CountWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = CountWidget() }
class AddWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = AddWidget() }

class CompleteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[IdKey] ?: return
        Store.init(context)
        Actions.complete(context, id).join()
    }
}

// ---------------------------------------------------------------- Apparence

private val Orange = Color(0xFFFF9500)
private val Red = Color(0xFFFF3B30)
private val Gray = Color(0xFF8E8E93)

private val bg = ColorProvider(day = Color.White, night = Color(0xFF1C1C1E))
private val textColor = ColorProvider(day = Color.Black, night = Color.White)
private val secondary = ColorProvider(day = Gray, night = Gray)
private val orange = ColorProvider(day = Orange, night = Orange)
private val red = ColorProvider(day = Red, night = Red)

private fun openApp() = actionStartActivity<MainActivity>()
private fun openNew() = actionStartActivity<MainActivity>(actionParametersOf(NewKey to true))
private fun openReminder(id: Long) = actionStartActivity<MainActivity>(actionParametersOf(IdKey to id))
private fun complete(id: Long) = actionRunCallback<CompleteAction>(actionParametersOf(IdKey to id))

private fun card() = GlanceModifier.fillMaxSize().background(bg).cornerRadius(22.dp)

@Composable
private fun AddButton(size: Int = 28) {
    Image(
        provider = ImageProvider(R.drawable.ic_widget_add),
        contentDescription = "Nouveau rappel",
        modifier = GlanceModifier.size(size.dp).clickable(openNew())
    )
}

@Composable
private fun Circle(id: Long) {
    Image(
        provider = ImageProvider(R.drawable.ic_widget_circle),
        contentDescription = "Marquer comme fait",
        modifier = GlanceModifier.size(22.dp).clickable(complete(id))
    )
}

@Composable
private fun ListContent(title: String, items: List<Reminder>, empty: String) {
    Column(modifier = card().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = TextStyle(color = orange, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight().clickable(openApp())
            )
            Text(
                text = items.size.toString(),
                style = TextStyle(color = textColor, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.padding(end = 10.dp)
            )
            AddButton()
        }

        if (items.isEmpty()) {
            Box(modifier = GlanceModifier.fillMaxSize().clickable(openApp()), contentAlignment = Alignment.Center) {
                Text(text = empty, style = TextStyle(color = secondary, fontSize = 14.sp))
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(items, itemId = { it.id }) { r ->
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Circle(r.id)
                        Spacer(modifier = GlanceModifier.width(10.dp))
                        Column(modifier = GlanceModifier.defaultWeight().clickable(openReminder(r.id))) {
                            Text(text = r.title, style = TextStyle(color = textColor, fontSize = 14.sp), maxLines = 1)
                            Text(
                                text = r.whenLabel(),
                                style = TextStyle(color = if (r.isOverdue()) red else secondary, fontSize = 12.sp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NextContent(r: Reminder?) {
    Row(
        modifier = card().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (r == null) {
            Text(
                text = "Aucun rappel",
                style = TextStyle(color = secondary, fontSize = 14.sp),
                modifier = GlanceModifier.defaultWeight().clickable(openApp())
            )
            AddButton(24)
        } else {
            Circle(r.id)
            Spacer(modifier = GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.defaultWeight().clickable(openReminder(r.id))) {
                Text(
                    text = r.title,
                    style = TextStyle(color = textColor, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1
                )
                Text(
                    text = r.whenLabel(),
                    style = TextStyle(color = if (r.isOverdue()) red else orange, fontSize = 12.sp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CountContent(count: Int, overdue: Int) {
    Column(modifier = card().padding(14.dp).clickable(openApp())) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Aujourd'hui",
                style = TextStyle(color = orange, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight()
            )
            AddButton(26)
        }
        Spacer(modifier = GlanceModifier.defaultWeight())
        Text(
            text = count.toString(),
            style = TextStyle(color = textColor, fontSize = 46.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = when {
                overdue > 0 -> "$overdue en retard"
                count == 0 -> "Rien à faire"
                count == 1 -> "rappel"
                else -> "rappels"
            },
            style = TextStyle(color = if (overdue > 0) red else secondary, fontSize = 13.sp),
            maxLines = 1
        )
    }
}

@Composable
private fun AddContent() {
    Box(
        modifier = GlanceModifier.fillMaxSize().clickable(openNew()),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_add),
            contentDescription = "Nouveau rappel",
            modifier = GlanceModifier.size(52.dp)
        )
    }
}
