package ru.school.timetable

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(9, 11, 20)
        window.navigationBarColor = android.graphics.Color.rgb(9, 11, 20)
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

    var showAdd by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }

    fun saveSchedule() {
        val root = JSONArray()
        schedules.forEach { lessons ->
            val arr = JSONArray()
            lessons.forEach { l ->
                arr.put(JSONObject().put("id", l.id).put("name", l.name).put("time", l.time).put("room", l.room))
            }
            root.put(arr)
        }
        context.getSharedPreferences("school", Context.MODE_PRIVATE).edit().putString("schedule", root.toString()).apply()
        refreshSchoolWidgets(context)
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = purple, secondary = Color(0xFF72D7B5), background = bg, surface = panel, onBackground = white, onSurface = white)) {
        Scaffold(
            containerColor = bg,
            floatingActionButton = {
                FloatingActionButton(onClick = { showAdd = true }, containerColor = purple, contentColor = bg, shape = CircleShape) {
                    Icon(Icons.Default.Add, contentDescription = "Добавить урок")
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF101426), bg, bg)))
                    .padding(padding).padding(horizontal = 22.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("◇", color = purple, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(9.dp))
                    Text("SCHOOL", color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Spacer(Modifier.weight(1f))
                    Text("86", color = purple, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("РАСПИСАНИЕ НА ДЕНЬ", color = muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(days[selectedDay].uppercase(), color = purple, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                    Text("${schedules[selectedDay].size} УРОКОВ", color = muted, fontSize = 11.sp, letterSpacing = 0.8.sp)
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    shortDays.forEachIndexed { index, day ->
                        val selected = selectedDay == index
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                                .background(if (selected) purple.copy(alpha = 0.18f) else panel)
                                .border(1.dp, if (selected) purple.copy(alpha = 0.65f) else line, RoundedCornerShape(11.dp))
                                .clickable { selectedDay = index }.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(day, color = if (selected) purple else muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                if (schedules[selectedDay].isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("◇", color = purple, fontSize = 34.sp)
                            Spacer(Modifier.height(10.dp))
                            Text(if (selectedDay >= 5) "Выходной" else "На этот день уроков пока нет", color = muted, fontSize = 14.sp)
                            if (selectedDay < 5) Text("Нажми +, чтобы добавить урок", color = muted.copy(alpha = 0.65f), fontSize = 12.sp)
                        }
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 100.dp)) {
                        items(schedules[selectedDay], key = { it.id }) { lesson ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text((schedules[selectedDay].indexOf(lesson) + 1).toString().padStart(2, '0'), color = purple.copy(alpha = 0.8f), fontSize = 13.sp, modifier = Modifier.width(34.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(lesson.name, color = white, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(4.dp))
                                    Text(lesson.time, color = muted, fontSize = 12.sp, letterSpacing = 0.3.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(lesson.room.ifBlank { "—" }, color = white.copy(alpha = 0.9f), fontSize = 13.sp)
                                    IconButton(onClick = {
                                        schedules[selectedDay].remove(lesson)
                                        saveSchedule()
                                    }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Удалить урок", tint = muted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            HorizontalDivider(color = line, thickness = 1.dp)
                        }
                    }
                }
            }
        }

        if (showAdd) {
            AlertDialog(
                onDismissRequest = { showAdd = false },
                containerColor = Color(0xFF151A2A),
                titleContentColor = white,
                textContentColor = muted,
                title = { Text("НОВЫЙ УРОК", fontSize = 15.sp, letterSpacing = 1.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        OutlinedTextField(name, { name = it }, label = { Text("Предмет") }, singleLine = true)
                        OutlinedTextField(time, { time = it }, label = { Text("Время, например 08:00–08:40") }, singleLine = true)
                        OutlinedTextField(room, { room = it }, label = { Text("Кабинет") }, singleLine = true)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (name.isNotBlank()) {
                            schedules[selectedDay].add(Lesson(System.nanoTime(), name.trim(), time.trim(), room.trim()))
                            saveSchedule()
                            name = ""; time = ""; room = ""; showAdd = false
                        }
                    }) { Text("ДОБАВИТЬ", color = purple, fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { showAdd = false }) { Text("ОТМЕНА", color = muted) } }
            )
        }
    }
}
