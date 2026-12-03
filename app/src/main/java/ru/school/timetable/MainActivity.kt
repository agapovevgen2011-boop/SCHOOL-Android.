package ru.school.timetable

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private data class Lesson(val id: Long, val name: String, val time: String, val room: String)
private val days = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")
private val shortDays = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")
private val bg = Color(0xFF090B14)
private val panel = Color(0xFF111522)
private val purple = Color(0xFF9B83FF)
private val muted = Color(0xFF858BA3)
private val white = Color(0xFFE9EAF2)
private val line = Color(0xFF242A3B)

private fun subjectEmoji(name: String): String = "◈"\n/*\nprivate fun subjectEmojiLegacy(name: String): String {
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
        "физическ" in n || "спорт" in n -> "🏃"
        "литератур" in n -> "📚"
        "русск" in n || "родной" in n -> "✍️"
        "английск" in n || "иностран" in n -> "🌐"
        "обществ" in n -> "⚖️"
        "труд" in n || "технолог" in n -> "🛠️"
        else -> "📖"
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(9, 11, 20)
        window.navigationBarColor = android.graphics.Color.rgb(9, 11, 20)
        // Ask Android for the display's highest supported refresh rate.
        val modes = window.windowManager.defaultDisplay.supportedModes
        val preferredMode = modes.maxByOrNull { it.refreshRate }
        if (preferredMode != null) {
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = preferredMode.modeId
                preferredRefreshRate = preferredMode.refreshRate
            }
        }
        setContent { SchoolApp(this) }
        refreshSchoolWidgets(this)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SchoolApp(context: Context) {
    var selectedDay by remember { mutableIntStateOf(0) }
    val schedules = remember {
        mutableStateListOf<SnapshotStateList<Lesson>>().apply {
            val prefs = context.getSharedPreferences("school", Context.MODE_PRIVATE)
            val version = prefs.getInt("schedule_version", 0)
            var restored = false
            if (version >= 2) {
                val raw = prefs.getString("schedule", null)
                if (raw != null) try {
                    val root = JSONArray(raw)
                    if (root.length() == 7) {
                        for (i in 0 until 7) {
                            val arr = root.getJSONArray(i)
                            add(mutableStateListOf<Lesson>().apply {
                                for (j in 0 until arr.length()) {
                                    val o = arr.getJSONObject(j)
                                    add(Lesson(o.optLong("id", System.nanoTime() + j), o.optString("name"), o.optString("time"), o.optString("room")))
                                }
                            })
                        }
                        restored = true
                    }
                } catch (_: Exception) { clear() }
            }
            if (!restored) {
                val rawDays = JSONArray("[\"9Г|08:00–08:40|414А\\nАлгебра|08:45–09:25|414А\\nОсновы безопасности и защиты Родины|09:45–10:25|305Б\\nХимия|10:45–11:25|409А\\nФизика|11:30–12:10|404Б\\nГеометрия|12:15–12:55|414А\\nФизическая культура|13:10–13:50|109А\\nВероятность и статистика|14:00–14:40|414А\",\"Физика|08:00–08:40|404Б\\nАлгебра|08:45–09:25|414А\\nБиология|09:45–10:25|402Б\\nФизическая культура|10:45–11:25|109А\\nГеометрия|11:30–12:10|414А\\nЛитература|12:15–12:55|109А\\nРодная (русская) литература|13:10–13:50|109А\",\"Обществознание|08:00–08:40|210Б\\nФизика|08:45–09:25|404Б\\nИстория|09:45–10:25|210Б\\nИнформатика|10:45–11:25|305Б\\nХимия|11:30–12:10|409А\\nГеография|12:15–12:55|109А\\nИностранный (английский) язык|13:10–13:50|109А\\nРусский язык|14:00–14:40|109А\",\"9Г|07:00–07:30|414А\\nРодной (русский) язык|08:00–08:40|109А\\nАлгебра|08:45–09:25|414А\\nГеография|09:45–10:25|109А\\nРусский язык|10:45–11:25|109А\\nГосударственный (башкирский) язык Республики Башкортостан|11:30–12:10|302Б\\nРусский язык|12:15–12:55|109А\\nИностранный (английский) язык|13:10–13:50|109А\",\"Литература|08:00–08:40|109А\\nИстория|08:45–09:25|210Б\\nТруд (технология)|10:45–11:25|109А\\nБиология|11:30–12:10|402Б\\nЛитература|12:15–12:55|109А\\nИностранный (английский) язык|13:10–13:50|109А\",\"\",\"\"]")
                val root = JSONArray()
                for (i in 0 until 7) {
                    val list = mutableStateListOf<Lesson>()
                    val dayText = rawDays.getString(i)
                    if (dayText.isNotBlank()) dayText.lines().forEachIndexed { index, row ->
                        val p = row.split("|")
                        if (p.size == 3) list.add(Lesson((i + 1) * 1000L + index + 1, p[0], p[1], p[2]))
                    }
                    add(list)
                    val arr = JSONArray()
                    list.forEach { l -> arr.put(JSONObject().put("id", l.id).put("name", l.name).put("time", l.time).put("room", l.room)) }
                    root.put(arr)
                }
                prefs.edit().putString("schedule", root.toString()).putInt("schedule_version", 2).apply()
            }
        }
    }

    var dialogOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var name by remember { mutableStateOf("") }
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }

    fun openEditor(lesson: Lesson? = null) {
        editingId = lesson?.id
        name = lesson?.name ?: ""
        val parts = lesson?.time?.split("–", "-") ?: emptyList()
        start = parts.getOrNull(0)?.trim() ?: ""
        end = parts.getOrNull(1)?.trim() ?: ""
        room = lesson?.room ?: ""
        dialogOpen = true
    }
    fun saveSchedule() {
        val root = JSONArray()
        schedules.forEach { lessons ->
            val arr = JSONArray()
            lessons.forEach { l -> arr.put(JSONObject().put("id", l.id).put("name", l.name).put("time", l.time).put("room", l.room)) }
            root.put(arr)
        }
        context.getSharedPreferences("school", Context.MODE_PRIVATE).edit().putString("schedule", root.toString()).apply()
        refreshSchoolWidgets(context)
    }
    fun saveLesson() {
        if (name.isBlank()) return
        val time = if (start.isNotBlank() && end.isNotBlank()) "$start–$end" else start.ifBlank { end }
        val index = schedules[selectedDay].indexOfFirst { it.id == editingId }
        val lesson = Lesson(editingId ?: System.nanoTime(), name.trim(), time.trim(), room.trim())
        if (index >= 0) schedules[selectedDay][index] = lesson else schedules[selectedDay].add(lesson)
        schedules[selectedDay].sortBy { it.time.substringBefore("–").replace(":", "").toIntOrNull() ?: 9999 }
        saveSchedule()
        dialogOpen = false
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = purple, secondary = Color(0xFF72D7B5), background = bg, surface = panel, onBackground = white, onSurface = white)) {
        Scaffold(
            containerColor = bg,
            floatingActionButton = {
                FloatingActionButton(onClick = { openEditor() }, containerColor = purple, contentColor = bg, shape = CircleShape) {
                    Icon(Icons.Default.Add, contentDescription = "Добавить урок")
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF101426), bg, bg))).padding(padding).padding(horizontal = 22.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("◇", color = purple, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(9.dp))
                    Text("SCHOOL", color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("РАСПИСАНИЕ НА ДЕНЬ", color = muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
                        Spacer(Modifier.height(6.dp))
                        AnimatedContent(targetState = selectedDay, label = "day-title") { day ->
                            Text(days[day].uppercase(), color = purple, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }
                    Text("${schedules[selectedDay].size} УРОКОВ", color = muted, fontSize = 11.sp, letterSpacing = 0.8.sp)
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    shortDays.forEachIndexed { index, day ->
                        val selected = selectedDay == index
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                            .background(if (selected) purple.copy(alpha = 0.18f) else panel)
                            .border(1.dp, if (selected) purple.copy(alpha = 0.65f) else line, RoundedCornerShape(11.dp))
                            .clickable { selectedDay = index }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Text(day, color = if (selected) purple else muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                AnimatedContent(targetState = selectedDay, label = "schedule-day", transitionSpec = {
                    (fadeIn() + slideInVertically { it / 8 }) togetherWith (fadeOut() + slideOutVertically { -it / 8 })
                }) { day ->
                    if (schedules[day].isEmpty()) {
                        Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("◇", color = purple, fontSize = 34.sp)
                                Spacer(Modifier.height(10.dp))
                                Text(if (day >= 5) "Выходной" else "На этот день уроков пока нет", color = muted, fontSize = 14.sp)
                            }
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 100.dp)) {
                            items(schedules[day], key = { it.id }) { lesson ->
                                AnimatedVisibility(true, enter = fadeIn() + slideInVertically { it / 5 }, exit = fadeOut()) {
                                    Row(Modifier.fillMaxWidth().animateContentSize().clickable { selectedDay = day; openEditor(lesson) }.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(subjectEmoji(lesson.name), fontSize = 21.sp, modifier = Modifier.width(34.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(lesson.name, color = white, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            Spacer(Modifier.height(4.dp))
                                            Text(lesson.time, color = muted, fontSize = 12.sp, letterSpacing = 0.3.sp)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(lesson.room.ifBlank { "—" }, color = white.copy(alpha = 0.9f), fontSize = 13.sp)
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(onClick = { selectedDay = day; openEditor(lesson) }, modifier = Modifier.size(30.dp)) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Изменить урок", tint = purple, modifier = Modifier.size(16.dp))
                                                }
                                                IconButton(onClick = { schedules[day].remove(lesson); saveSchedule() }, modifier = Modifier.size(30.dp)) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Удалить урок", tint = muted, modifier = Modifier.size(17.dp))
                                                }
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = line, thickness = 1.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (dialogOpen) {
            AlertDialog(
                onDismissRequest = { dialogOpen = false },
                containerColor = Color(0xFF151A2A), titleContentColor = white, textContentColor = muted,
                title = { Text(if (editingId == null) "НОВЫЙ УРОК" else "РЕДАКТИРОВАТЬ УРОК", fontSize = 15.sp, letterSpacing = 1.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(name, { name = it }, label = { Text("Предмет") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(start, { start = it }, modifier = Modifier.weight(1f), label = { Text("Начало") }, placeholder = { Text("08:00") }, singleLine = true)
                            OutlinedTextField(end, { end = it }, modifier = Modifier.weight(1f), label = { Text("Конец") }, placeholder = { Text("08:40") }, singleLine = true)
                        }
                        OutlinedTextField(room, { room = it }, label = { Text("Кабинет") }, singleLine = true)
                        Text("Длительность рассчитывается по времени начала и конца.", color = muted, fontSize = 11.sp)
                    }
                },
                confirmButton = { TextButton(onClick = { saveLesson() }) { Text(if (editingId == null) "ДОБАВИТЬ" else "СОХРАНИТЬ", color = purple, fontWeight = FontWeight.Bold) } },
                dismissButton = { TextButton(onClick = { dialogOpen = false }) { Text("ОТМЕНА", color = muted) } }
            )
        }
    }
}
