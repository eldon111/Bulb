package com.emathias.bulb.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.emathias.bulb.MainActivity
import com.emathias.bulb.db.dao.TodoItemDao
import com.emathias.bulb.db.entities.TodoItem
import com.emathias.bulb.ui.todoitem.dueLabel
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TodoWidgetEntryPoint {
    fun todoItemDao(): TodoItemDao
}

private fun Context.todoItemDao(): TodoItemDao =
    EntryPoints.get(applicationContext, TodoWidgetEntryPoint::class.java).todoItemDao()

/** Home-screen widget listing every open to-do, with a button to add a new one. */
class TodoWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = context.todoItemDao()
        val initial = dao.getOpen().first()
        TodoWidgetDate.refresh()
        provideContent {
            // Collect inside the composition: Glance reuses a live session on update(),
            // so a one-shot read in provideGlance would go stale. The same goes for the date.
            val items by dao.getOpen().collectAsState(initial)
            val today by TodoWidgetDate.today.collectAsState()
            GlanceTheme {
                WidgetContent(context, items, today)
            }
        }
    }
}

@Composable
private fun WidgetContent(context: Context, items: List<TodoItem>, today: LocalDate) {
    val openApp = actionStartActivity(
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_TODOS, true)
    )
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(8.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(start = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "To-Do",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = GlanceModifier.defaultWeight().clickable(openApp),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = GlanceModifier
                    .cornerRadius(16.dp)
                    .background(GlanceTheme.colors.primary)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clickable(actionStartActivity(Intent(context, AddTodoActivity::class.java))),
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
        if (items.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = GlanceModifier.fillMaxSize().clickable(openApp),
            ) {
                Text(
                    text = "Nothing to do",
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant),
                )
            }
        } else {
            LazyColumn {
                items(items, itemId = { it.id }) { todo ->
                    TodoRow(todo, today, openApp)
                }
            }
        }
    }
}

@Composable
private fun TodoRow(
    todo: TodoItem,
    today: LocalDate,
    openApp: androidx.glance.action.Action,
) {
    val overdue = todo.dueDate.isBefore(today)
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckBox(
            checked = false,
            onCheckedChange = actionRunCallback<CompleteTodoAction>(
                actionParametersOf(CompleteTodoAction.TodoIdKey to todo.id)
            ),
        )
        Column(modifier = GlanceModifier.defaultWeight().clickable(openApp)) {
            Text(
                text = todo.title,
                maxLines = 2,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp),
            )
            Text(
                text = dueLabel(todo, today),
                style = TextStyle(
                    color = if (overdue) GlanceTheme.colors.error
                    else GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp,
                ),
            )
        }
    }
}

class CompleteTodoAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val id = parameters[TodoIdKey] ?: return
        context.todoItemDao().complete(id, Instant.now())
        TodoWidget().update(context, glanceId)
    }

    companion object {
        val TodoIdKey = ActionParameters.Key<Long>("todoId")
    }
}
