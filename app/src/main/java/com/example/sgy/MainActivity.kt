package com.example.sgy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sgy.ui.theme.SGYTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SGYTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    SGYApp(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

// ================= ДАННЫЕ =================

data class Exam(val subject: String, val minScore: Int, val maxScore: Int)

data class Direction(val title: String, val code: String, val exams: List<Exam>)

/** Строка ввода: id нужен, чтобы состояние строк не «съезжало» при удалении */
data class UserExamInput(
    val id: Int,
    val subject: String = "",
    val score: String = ""
)

/** Результат проверки направления */
data class MatchResult(
    val direction: Direction,
    val passed: Boolean,
    val totalScore: Int,
    val problems: List<String>
)

val allDirections = listOf(
    Direction(
        "Архитектура", "07.03.01", listOf(
            Exam("Русский язык", 40, 100),
            Exam("Математика", 40, 100),
            Exam("Рисунок", 40, 100)
        )
    ),
    Direction(
        "Дизайн", "54.03.01", listOf(
            Exam("Русский язык", 40, 100),
            Exam("Литература", 40, 100),
            Exam("Рисунок", 40, 100)
        )
    ),
    Direction(
        "Сервис", "43.03.01", listOf(
            Exam("Русский язык", 40, 100),
            Exam("Обществознание", 44, 100),
            Exam("Математика", 40, 100),
            Exam("История", 36, 100),
            Exam("География", 40, 100),
            Exam("Иностранный язык", 30, 100)
        )
    ),
    Direction(
        "Строительство", "08.03.01", listOf(
            Exam("Русский язык", 40, 100),
            Exam("Математика", 40, 100),
            Exam("Информатика", 44, 100),
            Exam("Физика", 39, 100)
        )
    ),
    Direction(
        "Прикладная информатика", "09.03.03", listOf(
            Exam("Русский язык", 40, 100),
            Exam("Математика", 40, 100),
            Exam("Информатика", 44, 100),
            Exam("Физика", 39, 100)
        )
    )
)

/** Все предметы для выпадающего списка */
val allUniqueSubjects: List<String> = allDirections
    .flatMap { d -> d.exams.map { it.subject } }
    .distinct()
    .sorted()

private val Blue = Color(0xFF3498DB)
private val Red = Color(0xFFE74C3C)
private val Green = Color(0xFF27AE60)

// ================= ЛОГИКА ПОДБОРА =================

fun checkDirections(scores: Map<String, Int>): List<MatchResult> =
    allDirections.map { direction ->
        val problems = mutableListOf<String>()
        var total = 0

        direction.exams.forEach { exam ->
            val userScore = scores[exam.subject]
            when {
                userScore == null -> problems.add("${exam.subject} — не указан")
                userScore < exam.minScore ->
                    problems.add("${exam.subject}: $userScore < ${exam.minScore}")
                else -> total += userScore
            }
        }

        MatchResult(
            direction = direction,
            passed = problems.isEmpty(),
            totalScore = total,
            problems = problems
        )
    }

// ================= НАВИГАЦИЯ =================

sealed class Screen {
    data object Input : Screen()
    data object Results : Screen()
    data class DirectionDetail(val direction: Direction) : Screen()
}

@Composable
fun SGYApp(modifier: Modifier = Modifier) {
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Input) }
    var nextId by remember { mutableIntStateOf(1) }

    var userInputs by remember {
        mutableStateOf(listOf(UserExamInput(id = 0)))
    }
    var results by remember { mutableStateOf<List<MatchResult>>(emptyList()) }
    var scoresMap by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    fun updateInput(index: Int, subject: String, score: String) {
        val list = userInputs.toMutableList()
        if (index !in list.indices) return
        list[index] = list[index].copy(subject = subject, score = score)

        // Последняя строка заполнена полностью -> добавляем новую
        val last = list.last()
        if (last.subject.isNotEmpty() && last.score.isNotEmpty()) {
            list.add(UserExamInput(id = nextId++))
        }
        userInputs = list
    }

    fun removeInput(index: Int) {
        val list = userInputs.toMutableList()
        if (index !in list.indices) return
        list.removeAt(index)

        // Всегда держим одну пустую строку в конце
        val last = list.lastOrNull()
        if (last == null || last.subject.isNotEmpty() || last.score.isNotEmpty()) {
            list.add(UserExamInput(id = nextId++))
        }
        userInputs = list
    }

    when (val screen = currentScreen) {
        is Screen.Input -> ScoreInputScreen(
            modifier = modifier,
            userInputs = userInputs,
            onUpdateInput = ::updateInput,
            onRemoveInput = ::removeInput,
            onClearAll = {
                userInputs = listOf(UserExamInput(id = nextId++))
            },
            onFind = {
                scoresMap = userInputs
                    .filter { it.subject.isNotEmpty() && it.score.isNotEmpty() }
                    .associate { it.subject to (it.score.toIntOrNull() ?: 0) }
                results = checkDirections(scoresMap)
                currentScreen = Screen.Results
            }
        )

        is Screen.Results -> ResultsScreen(
            modifier = modifier,
            results = results,
            onDirectionClick = { currentScreen = Screen.DirectionDetail(it) },
            onBackToInput = { currentScreen = Screen.Input }
        )

        is Screen.DirectionDetail -> DirectionDetailScreen(
            modifier = modifier,
            direction = screen.direction,
            userScores = scoresMap,
            onBack = { currentScreen = Screen.Results }
        )
    }
}

// ================= ЭКРАН 1: ДИНАМИЧЕСКИЙ ВВОД =================

@Composable
fun ScoreInputScreen(
    modifier: Modifier = Modifier,
    userInputs: List<UserExamInput>,
    onUpdateInput: (Int, String, String) -> Unit,
    onRemoveInput: (Int) -> Unit,
    onClearAll: () -> Unit,
    onFind: () -> Unit
) {
    val selectedSubjects = userInputs.map { it.subject }.filter { it.isNotEmpty() }.toSet()
    val hasData = userInputs.any { it.subject.isNotEmpty() && it.score.isNotEmpty() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = "Логотип",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(96.dp)
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Введите ваши баллы",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Выберите предмет и укажите балл — новая строка появится автоматически",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        // Заголовки колонок
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "ПРЕДМЕТ",
                Modifier.weight(1.6f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "БАЛЛ",
                Modifier.weight(0.9f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(40.dp))
        }

        Spacer(Modifier.height(4.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(userInputs, key = { _, item -> item.id }) { index, input ->
                DynamicInputRow(
                    input = input,
                    index = index,
                    isLast = index == userInputs.lastIndex,
                    // нельзя выбрать предмет дважды
                    availableSubjects = allUniqueSubjects.filter {
                        it !in selectedSubjects || it == input.subject
                    },
                    onUpdate = onUpdateInput,
                    onRemove = onRemoveInput
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = onFind,
            enabled = hasData,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Blue)
        ) {
            Text("Подобрать направление", fontSize = 18.sp, color = Color.White)
        }

        TextButton(onClick = onClearAll, enabled = hasData) {
            Text("Очистить всё")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicInputRow(
    input: UserExamInput,
    index: Int,
    isLast: Boolean,
    availableSubjects: List<String>,
    onUpdate: (Int, String, String) -> Unit,
    onRemove: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // КОЛОНКА 1: выбор предмета
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.weight(1.6f)
        ) {
            OutlinedTextField(
                value = input.subject,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                placeholder = { Text("Выберите…", fontSize = 14.sp) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                textStyle = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                if (availableSubjects.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("Все предметы выбраны") },
                        enabled = false,
                        onClick = {}
                    )
                } else {
                    availableSubjects.forEach { subject ->
                        DropdownMenuItem(
                            text = { Text(subject) },
                            onClick = {
                                onUpdate(index, subject, input.score)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }

        // КОЛОНКА 2: балл
        OutlinedTextField(
            value = input.score,
            onValueChange = { new ->
                val clean = new.filter { it.isDigit() }.take(3)
                val value = clean.toIntOrNull()
                if (clean.isEmpty() || (value != null && value in 0..100)) {
                    onUpdate(index, input.subject, clean)
                }
            },
            placeholder = { Text("0–100", fontSize = 14.sp) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center),
            modifier = Modifier.weight(0.9f)
        )

        // Удаление строки
        if (input.subject.isNotEmpty() || input.score.isNotEmpty() || !isLast) {
            IconButton(
                onClick = { onRemove(index) },
                modifier = Modifier.size(40.dp)
            ) {
                Text("✕", color = MaterialTheme.colorScheme.error, fontSize = 18.sp)
            }
        } else {
            Spacer(Modifier.size(40.dp))
        }
    }
}

// ================= ЭКРАН 2: РЕЗУЛЬТАТЫ =================

@Composable
fun ResultsScreen(
    modifier: Modifier = Modifier,
    results: List<MatchResult>,
    onDirectionClick: (Direction) -> Unit,
    onBackToInput: () -> Unit
) {
    val passed = results.filter { it.passed }.sortedByDescending { it.totalScore }
    val failed = results.filter { !it.passed }
    var showFailed by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = if (passed.isEmpty()) "Подходящих направлений нет"
            else "Вам подходит: ${passed.size} ${plural(passed.size)}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (passed.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            "По введённым баллам ни одно направление не подходит. " +
                                    "Проверьте баллы или добавьте недостающие предметы.",
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            items(passed, key = { it.direction.code }) { result ->
                DirectionCard(result = result, onClick = { onDirectionClick(result.direction) })
            }

            if (failed.isNotEmpty()) {
                item {
                    TextButton(onClick = { showFailed = !showFailed }) {
                        Text(
                            if (showFailed) "Скрыть неподходящие (${failed.size})"
                            else "Показать неподходящие (${failed.size})"
                        )
                    }
                }
                if (showFailed) {
                    items(failed, key = { it.direction.code }) { result ->
                        FailedDirectionCard(result)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedButton(
            onClick = onBackToInput,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text("Изменить баллы", fontSize = 16.sp)
        }
    }
}

@Composable
fun DirectionCard(result: MatchResult, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        result.direction.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Blue
                    )
                    Text(
                        "Код: ${result.direction.code}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${result.totalScore}",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Green
                    )
                    Text("сумма баллов", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Предметы: ${result.direction.exams.joinToString { it.subject }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FailedDirectionCard(result: MatchResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                result.direction.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            result.problems.forEach { problem ->
                Text("• $problem", fontSize = 13.sp, color = Red)
            }
        }
    }
}

// ================= ЭКРАН 3: ДЕТАЛИ НАПРАВЛЕНИЯ =================

@Composable
fun DirectionDetailScreen(
    direction: Direction,
    userScores: Map<String, Int>,
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Text("←", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Column {
                Text(direction.title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Код: ${direction.code}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("ПРЕДМЕТ", Modifier.weight(2f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("МИН.", Modifier.weight(0.8f), fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center)
            Text("МАКС.", Modifier.weight(0.8f), fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center)
            Text("ВАШ", Modifier.weight(0.8f), fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        HorizontalDivider()

        direction.exams.forEach { exam ->
            val userScore = userScores[exam.subject]
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(exam.subject, Modifier.weight(2f), fontSize = 14.sp)
                Text(
                    "${exam.minScore}",
                    Modifier.weight(0.8f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    color = Red
                )
                Text(
                    "${exam.maxScore}",
                    Modifier.weight(0.8f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = userScore?.toString() ?: "—",
                    modifier = Modifier.weight(0.8f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        userScore == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        userScore >= exam.minScore -> Green
                        else -> Red
                    }
                )
            }
            HorizontalDivider()
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Blue)
        ) {
            Text("К результатам", color = Color.White)
        }
    }
}

// ================= ВСПОМОГАТЕЛЬНОЕ =================

private fun plural(count: Int): String {
    val r10 = count % 10
    val r100 = count % 100
    return when {
        r100 in 11..19 -> "направлений"
        r10 == 1 -> "направление"
        r10 in 2..4 -> "направления"
        else -> "направлений"
    }
}

// ================= ПРЕВЬЮ =================

@Preview(showBackground = true)
@Composable
private fun ScoreInputScreenPreview() {
    SGYTheme {
        ScoreInputScreen(
            userInputs = listOf(
                UserExamInput(0, "Русский язык", "78"),
                UserExamInput(1)
            ),
            onUpdateInput = { _, _, _ -> },
            onRemoveInput = {},
            onClearAll = {},
            onFind = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ResultsScreenPreview() {
    SGYTheme {
        ResultsScreen(
            results = checkDirections(
                mapOf("Русский язык" to 80, "Математика" to 70, "Информатика" to 75, "Физика" to 60)
            ),
            onDirectionClick = {},
            onBackToInput = {}
        )
    }
}