package ru.school.timetable

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

private data class Lesson(val name: String, val time: String, val room: String)
private val dayNames = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")
private val dayShort = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ")
private val sampleThursday = listOf(
    Lesson("Русский язык", "08:00–08:40", "301"),
    Lesson("Химия", "08:50–09:30", "301"),
    Lesson("История", "09:40–10:20", "207"),
    Lesson("Английский язык", "10:30–11:10", "Спортзал 2"),
    Lesson("Алгебра", "11:30–12:10", "207"),
    Lesson("География", "12:20–13:00", "303")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SchoolApp(this) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SchoolApp(context: Context) {
    var selectedDay by remember { mutableIntStateOf(3) }
    val schedules = remember {
        mutableStateListOf<MutableList<Lesson>>().apply {
            val raw = context.getSharedPreferences("school", Context.MODE_PRIVATE).getString("schedule", null)
            var restored = false
            if (raw != null) {
                try {
                    val root = JSONArray(raw)
                    if (root.length() == 6) {
                        for (i in 0 until 6) {
                            val arr = root.getJSONArray(i)
                            add((0 until arr.length()).map { j ->
                                val o = arr.getJSONObject(j)
                                Lesson(o.optString("name"), o.optString("time"), o.optString("room"))
                            }.toMutableList())
                        }
                        restored = true
                    }
                } catch (_: Exception) { clear() }
            }
            if (!restored) repeat(6) { add((if (it == 3) sampleThursday else emptyList()).toMutableList()) }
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
            lessons.forEach { l -> arr.put(JSONObject().put("name", l.name).put("time", l.time).put("room", l.room)) }
            root.put(arr)
        }
        context.getSharedPreferences("school", Context.MODE_PRIVATE).edit().putString("schedule", root.toString()).apply()
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFFB7C7FF),
        secondary = Color(0xFFB9C9E8),
        background = Color(0xFF101116),
        surface = Color(0xFF20232B)
    )) {
        Scaffold(
            containerColor = Color(0xFF101116),
            topBar = {
                TopAppBar(
                    title = { Text("SCHOOL", fontWeight = FontWeight.Bold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF101116))
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { showAdd = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Добавить урок")
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
                Text("Расписание", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayShort.forEachIndexed { index, label ->
                        FilterChip(
                            selected = selectedDay == index,
                            onClick = { selectedDay = index },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(dayNames[selectedDay], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                if (schedules[selectedDay].isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("На этот день уроков пока нет", color = Color.LightGray)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 90.dp)
                    ) {
                        itemsIndexed(schedules[selectedDay]) { index, lesson ->
                            Card(
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF20232B))
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(lesson.time, color = Color(0xFFB7C7FF), style = MaterialTheme.typography.labelLarge)
                                        Spacer(Modifier.height(5.dp))
                                        Text(lesson.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text("Кабинет: ${lesson.room.ifBlank { "не указан" }}", color = Color.LightGray)
                                    }
                                    IconButton(onClick = {
                                        schedules[selectedDay].removeAt(index)
                                        saveSchedule()
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = Color.LightGray)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showAdd) {
            AlertDialog(
                onDismissRequest = { showAdd = false },
                title = { Text("Новый урок") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(name, { name = it }, label = { Text("Предмет") }, singleLine = true)
                        OutlinedTextField(time, { time = it }, label = { Text("Время") }, singleLine = true)
                        OutlinedTextField(room, { room = it }, label = { Text("Кабинет") }, singleLine = true)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (name.isNotBlank()) {
                            schedules[selectedDay].add(Lesson(name.trim(), time.trim(), room.trim()))
                            saveSchedule()
                            name = ""; time = ""; room = ""
                            showAdd = false
                        }
                    }) { Text("Добавить") }
                },
                dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Отмена") } }
            )
        }
    }
}
