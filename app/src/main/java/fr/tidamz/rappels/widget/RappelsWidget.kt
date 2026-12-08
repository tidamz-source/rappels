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

val IdKey = ActionParameters.Key<Long>("id")
val NewKey = ActionParameters.Key<Boolean>("new")

class RappelsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = RappelsWidget()
}

class RappelsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Store.init(context)
        provideContent {
            val all by Store.items.collectAsState()
            WidgetContent(all.filter { !it.done }.sortedBy { it.triggerAt() }.take(20))
        }
    }
}

class CompleteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[IdKey] ?: return
        Store.init(context)
        Actions.complete(context, id).join()
    }
}

private val Orange = Color(0xFFFF9500)
private val Red = Color(0xFFFF3B30)
private val Gray = Color(0xFF8E8E93)

@Composable
private fun WidgetContent(items: List<Reminder>) {
    val bg = ColorProvider(day = Color.White, night = Color(0xFF1C1C1E))
    val text = ColorProvider(day = Color.Black, night = Color.White)
    val secondary = ColorProvider(day = Gray, night = Gray)
    val orange = ColorProvider(day = Orange, night = Orange)
    val red = ColorProvider(day = Red, night = Red)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bg)
            .cornerRadius(22.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Rappels",
                style = TextStyle(color = orange, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>())
            )
            Text(
                text = items.size.toString(),
                style = TextStyle(color = text, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.padding(end = 10.dp)
            )
            Image(
                provider = ImageProvider(R.drawable.ic_widget_add),
                contentDescription = "Nouveau rappel",
                modifier = GlanceModifier
                    .size(28.dp)
                    .clickable(actionStartActivity<MainActivity>(actionParametersOf(NewKey to true)))
            )
        }

        if (items.isEmpty()) {
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "Aucun rappel", style = TextStyle(color = secondary, fontSize = 14.sp))
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(items, itemId = { it.id }) { r ->
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_circle),
                            contentDescription = "Marquer comme fait",
                            modifier = GlanceModifier
                                .size(22.dp)
                                .clickable(actionRunCallback<CompleteAction>(actionParametersOf(IdKey to r.id)))
                        )
                        Spacer(modifier = GlanceModifier.width(10.dp))
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .clickable(actionStartActivity<MainActivity>(actionParametersOf(IdKey to r.id)))
                        ) {
                            Text(
                                text = r.title,
                                style = TextStyle(color = text, fontSize = 14.sp),
                                maxLines = 1
                            )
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
