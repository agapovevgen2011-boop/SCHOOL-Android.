package ru.school.timetable

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun widgetEmoji(name: String): String {
    val n = name.lowercase()
    return when {
        "алгебр" in n || "геометр" in n || "вероятност" in n || "статистик" in n -> "➗"
        "физик" in n -> "⚛️"
        "хими" in n -> "🧪"
        "биолог" in n -> "🧬"
        "истори" in n -> "🏛️"
        "географ" in n -> "🌍"
        "информат" in n -> "💻"
        "безопасност" in n || "обзр" in n -> "🛡️"
        "физическ" in n -> "🏃"
        "литератур" in n -> "📚"
        "русск" in n || "родной" in n -> "✍️"
        "английск" in n || "иностран" in n -> "🌐"
        "обществ" in n -> "⚖️"
        "труд" in n || "технолог" in n -> "🛠️"
        else -> "📖"
    }
}

private data class WidgetLesson(val name: String, val time: String, val room: String)

private object SchoolWidgetData {
    private const val PREFS = "school"
    private const val KEY = "schedule"
    private const val DAY_PREFIX = "widget_day_"

    fun lessons(context: Context): List<List<WidgetLesson>> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return List(7) { emptyList() }
        return try {
            val root = JSONArray(raw)
            List(7) { day ->
                val arr = root.optJSONArray(day) ?: JSONArray()
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    WidgetLesson(o.optString("name"), o.optString("time"), o.optString("room"))
                }
            }
        } catch (_: Exception) { List(7) { emptyList() } }
    }

    fun dayForWidget(context: Context, id: Int): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(DAY_PREFIX + id, weekday())

    fun setDay(context: Context, id: Int, day: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(DAY_PREFIX + id, day.coerceIn(0, 6)).apply()
    }

    fun weekday(): Int = (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7

    fun updateAll(context: Context) {
        AppWidgetManager.getInstance(context).let { manager ->
            manager.getAppWidgetIds(ComponentName(context, DailyScheduleWidget::class.java)).forEach { updateDaily(context, manager, it) }
            manager.getAppWidgetIds(ComponentName(context, NextLessonWidget::class.java)).forEach { updateNext(context, manager, it) }
        }
        scheduleRefresh(context)
    }

    fun updateDaily(context: Context, manager: AppWidgetManager, id: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_daily)
        val days = listOf("ПОНЕДЕЛЬНИК", "ВТОРНИК", "СРЕДА", "ЧЕТВЕРГ", "ПЯТНИЦА", "СУББОТА", "ВОСКРЕСЕНЬЕ")
        val day = dayForWidget(context, id)
        views.setTextViewText(R.id.widget_day_title, days[day])
        val items = lessons(context)[day]
        val body = if (items.isEmpty()) "На этот день уроков пока нет" else items.take(8).mapIndexed { index, l ->
            "%02d   %s %s\n       %s     %s".format(index + 1, widgetEmoji(l.name), l.name, l.time, l.room)
        }.joinToString("\n\n")
        views.setTextViewText(R.id.widget_daily_lessons, body)
        views.setOnClickPendingIntent(R.id.widget_prev, dayIntent(context, id, -1))
        views.setOnClickPendingIntent(R.id.widget_next, dayIntent(context, id, 1))
        views.setOnClickPendingIntent(R.id.widget_daily_open, openApp(context))
        manager.updateAppWidget(id, views)
    }

    fun updateNext(context: Context, manager: AppWidgetManager, id: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_next)
        val all = lessons(context)
        val now = Calendar.getInstance()
        val day = weekday()
        val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val today = if (day in 0..4) all[day] else emptyList()
        val upcoming = today.mapIndexedNotNull { index, l ->
            val start = l.time.substringBefore("–").substringBefore("-").trim()
            val parts = start.split(":")
            if (parts.size != 2) null else Triple(l, (parts[0].toIntOrNull()?.times(60)?.plus(parts[1].toIntOrNull() ?: 0) ?: return@mapIndexedNotNull null), index)
        }.firstOrNull { it.second > currentMinutes }

        if (upcoming != null) {
            val (lesson, start, lessonIndex) = upcoming
            val diff = start - currentMinutes
            views.setTextViewText(R.id.widget_next_name, widgetEmoji(lesson.name) + " " + lesson.name)
            views.setTextViewText(R.id.widget_next_date, SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(now.time).uppercase())
            views.setTextViewText(R.id.widget_next_remaining, "ОСТАЛОСЬ УРОКОВ: " + (today.size - lessonIndex))
            views.setTextViewText(R.id.widget_next_countdown, if (diff <= 0) "Сейчас" else "Через ${diff / 60} ч ${diff % 60} мин")
            views.setTextViewText(R.id.widget_next_time, lesson.time)
            views.setTextViewText(R.id.widget_next_room, "Кабинет ${lesson.room}")
            views.setTextViewText(R.id.widget_next_status, "СЛЕДУЮЩИЙ УРОК")
        } else {
            views.setTextViewText(R.id.widget_next_name, if (day >= 5) "Выходной" else "На сегодня всё!")
            views.setTextViewText(R.id.widget_next_date, SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(now.time).uppercase())
            views.setTextViewText(R.id.widget_next_remaining, "Все уроки закончились")
            views.setTextViewText(R.id.widget_next_countdown, "")
            views.setTextViewText(R.id.widget_next_time, "Уроков больше нет")
            views.setTextViewText(R.id.widget_next_room, "")
            views.setTextViewText(R.id.widget_next_status, "ДАЛЬШЕ")
        }
        views.setOnClickPendingIntent(R.id.widget_next_open, openApp(context))
        manager.updateAppWidget(id, views)
    }

    private fun dayIntent(context: Context, id: Int, delta: Int): PendingIntent {
        val intent = Intent(context, DailyScheduleWidget::class.java).setAction("ru.school.timetable.CHANGE_DAY")
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra("delta", delta)
        return PendingIntent.getBroadcast(context, id * 10 + delta + 5, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun openApp(context: Context): PendingIntent {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun scheduleRefresh(context: Context) {
        val intent = Intent(context, WidgetRefreshReceiver::class.java)
        val pending = PendingIntent.getBroadcast(context, 731, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + 60_000, 60_000, pending)
    }
}

class DailyScheduleWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == "ru.school.timetable.CHANGE_DAY") {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val current = SchoolWidgetData.dayForWidget(context, id)
                SchoolWidgetData.setDay(context, id, (current + intent.getIntExtra("delta", 0) + 7) % 7)
                SchoolWidgetData.updateDaily(context, AppWidgetManager.getInstance(context), id)
            }
        }
    }
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { SchoolWidgetData.updateDaily(context, manager, it) }
    }
}

class NextLessonWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { SchoolWidgetData.updateNext(context, manager, it) }
    }
}

class WidgetRefreshReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) = SchoolWidgetData.updateAll(context)
}

fun refreshSchoolWidgets(context: Context) = SchoolWidgetData.updateAll(context)
