package com.example.quiz

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

// ---------- Настройки ----------
const val ADS_ENABLED = false      // включите, когда подключите рекламный SDK
const val QUESTIONS_PER_ROUND = 10
const val APP_NAME = "Эрудит"

// ---------- Вопросы ----------
data class Raw(val text: String, val answer: String, val wrong: List<String>)
data class Question(val text: String, val options: List<String>, val correct: Int)

private fun q(text: String, answer: String, vararg wrong: String) = Raw(text, answer, wrong.toList())

private fun Raw.toQuestion(): Question {
    val opts = (listOf(answer) + wrong).shuffled()
    return Question(text, opts, opts.indexOf(answer))
}

enum class Category(val title: String, val questions: List<Raw>) {
    GEO("География", listOf(
        q("Столица Австралии?", "Канберра", "Сидней", "Мельбурн", "Перт"),
        q("Самое глубокое озеро в мире?", "Байкал", "Ладожское", "Виктория", "Онтарио"),
        q("Самая большая страна по площади?", "Россия", "Канада", "Китай", "США"),
        q("На каком материке находится Египет?", "Африка", "Азия", "Европа", "Южная Америка"),
        q("Столица Канады?", "Оттава", "Торонто", "Монреаль", "Ванкувер"),
        q("Какой океан самый большой?", "Тихий", "Атлантический", "Индийский", "Северный Ледовитый"),
        q("Какой город стоит на Неве?", "Санкт-Петербург", "Москва", "Казань", "Нижний Новгород"),
        q("Самая высокая гора мира?", "Эверест", "Эльбрус", "Монблан", "Килиманджаро"),
        q("Столица Турции?", "Анкара", "Стамбул", "Измир", "Анталья"),
        q("Крупнейшая жаркая пустыня мира?", "Сахара", "Гоби", "Калахари", "Атакама")
    )),
    HISTORY("История", listOf(
        q("В каком году началась Великая Отечественная война?", "1941", "1939", "1937", "1945"),
        q("Кто стал первым космонавтом?", "Юрий Гагарин", "Герман Титов", "Алексей Леонов", "Валентина Терешкова"),
        q("В каком году Гагарин полетел в космос?", "1961", "1957", "1965", "1969"),
        q("Кто основал Санкт-Петербург?", "Пётр I", "Екатерина II", "Иван Грозный", "Александр I"),
        q("В каком году было Крещение Руси?", "988", "862", "1147", "1240"),
        q("Какая династия правила Россией до 1917 года?", "Романовы", "Рюриковичи", "Годуновы", "Шуйские"),
        q("В каком году пала Берлинская стена?", "1989", "1961", "1975", "1991"),
        q("В каком году произошла Куликовская битва?", "1380", "1242", "1480", "1612"),
        q("Кто был первым президентом США?", "Джордж Вашингтон", "Авраам Линкольн", "Томас Джефферсон", "Бенджамин Франклин"),
        q("Какой город был столицей Российской империи до Москвы в 1918 году?", "Санкт-Петербург", "Киев", "Новгород", "Владимир")
    )),
    SCIENCE("Наука", listOf(
        q("Химический символ золота?", "Au", "Ag", "Fe", "Go"),
        q("Сколько планет в Солнечной системе?", "8", "7", "9", "10"),
        q("Какая планета ближе всех к Солнцу?", "Меркурий", "Венера", "Марс", "Земля"),
        q("Каким газом мы дышим, чтобы жить?", "Кислородом", "Азотом", "Водородом", "Гелием"),
        q("Химическая формула воды?", "H2O", "CO2", "O2", "NaCl"),
        q("Сколько костей у взрослого человека?", "206", "150", "300", "412"),
        q("Какое животное самое большое на Земле?", "Синий кит", "Слон", "Акула", "Жираф"),
        q("Какую планету называют Красной?", "Марс", "Юпитер", "Сатурн", "Меркурий"),
        q("Какой газ преобладает в атмосфере Земли?", "Азот", "Кислород", "Углекислый газ", "Аргон"),
        q("Скорость света примерно равна?", "300 000 км/с", "30 000 км/с", "3 000 км/с", "3 000 000 км/с")
    )),
    CULTURE("Культура", listOf(
        q("Кто написал «Войну и мир»?", "Лев Толстой", "Фёдор Достоевский", "Антон Чехов", "Иван Тургенев"),
        q("Кто автор «Евгения Онегина»?", "Александр Пушкин", "Михаил Лермонтов", "Николай Гоголь", "Сергей Есенин"),
        q("Кто написал картину «Мона Лиза»?", "Леонардо да Винчи", "Рафаэль", "Микеланджело", "Ван Гог"),
        q("Сколько струн у классической гитары?", "6", "4", "7", "12"),
        q("Кто автор романа «Мастер и Маргарита»?", "Михаил Булгаков", "Борис Пастернак", "Максим Горький", "Иван Бунин"),
        q("Кто композитор балета «Лебединое озеро»?", "Пётр Чайковский", "Сергей Рахманинов", "Николай Римский-Корсаков", "Игорь Стравинский"),
        q("В каком городе находится музей Эрмитаж?", "Санкт-Петербург", "Москва", "Казань", "Екатеринбург"),
        q("Сколько клавиш у стандартного фортепиано?", "88", "76", "64", "100"),
        q("Кто написал «Преступление и наказание»?", "Фёдор Достоевский", "Лев Толстой", "Николай Некрасов", "Александр Островский"),
        q("Как называется главная книга Николая Гоголя о Чичикове?", "Мёртвые души", "Ревизор", "Нос", "Шинель")
    ))
}

// ---------- Activity ----------
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("quiz", Context.MODE_PRIVATE)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { QuizApp(prefs) }
            }
        }
    }
}

enum class Screen { MENU, GAME, RESULT }

@Composable
fun QuizApp(prefs: SharedPreferences) {
    var screen by remember { mutableStateOf(Screen.MENU) }
    var category by remember { mutableStateOf<Category?>(null) }
    var round by remember { mutableStateOf(listOf<Question>()) }
    var lastScore by remember { mutableIntStateOf(0) }
    var best by remember { mutableIntStateOf(prefs.getInt("best", 0)) }
    var newRecord by remember { mutableStateOf(false) }

    fun start(cat: Category?) {
        category = cat
        val pool = cat?.questions ?: Category.values().flatMap { it.questions }
        round = pool.shuffled().take(QUESTIONS_PER_ROUND).map { it.toQuestion() }
        screen = Screen.GAME
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (screen) {
                Screen.MENU -> MenuScreen(best, onStart = ::start)
                Screen.GAME -> GameScreen(round) { score ->
                    lastScore = score
                    newRecord = score > best
                    if (newRecord) {
                        best = score
                        prefs.edit().putInt("best", score).apply()
                    }
                    screen = Screen.RESULT
                }
                Screen.RESULT -> ResultScreen(
                    score = lastScore, total = round.size, best = best, newRecord = newRecord,
                    onAgain = { start(category) }, onMenu = { screen = Screen.MENU }
                )
            }
        }
        AdBanner()
    }
}

@Composable
fun MenuScreen(best: Int, onStart: (Category?) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Text(APP_NAME, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text("Рекорд: $best из $QUESTIONS_PER_ROUND", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Button(onClick = { onStart(null) }, Modifier.fillMaxWidth().height(56.dp)) { Text("Случайные вопросы") }
        Category.values().forEach { cat ->
            OutlinedButton(onClick = { onStart(cat) }, Modifier.fillMaxWidth().height(52.dp)) { Text(cat.title) }
        }
    }
}

@Composable
fun GameScreen(questions: List<Question>, onFinish: (Int) -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    val q = questions[index]
    val last = index == questions.lastIndex

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Вопрос ${index + 1} из ${questions.size}", style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(progress = { (index + 1f) / questions.size }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Text(q.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))

        q.options.forEachIndexed { i, option ->
            val answered = selected != null
            val container = when {
                !answered -> MaterialTheme.colorScheme.secondaryContainer
                i == q.correct -> Color(0xFF2E7D32)
                i == selected -> Color(0xFFC62828)
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val content = when {
                answered && (i == q.correct || i == selected) -> Color.White
                else -> MaterialTheme.colorScheme.onSecondaryContainer
            }
            Button(
                onClick = {
                    if (selected == null) {
                        selected = i
                        if (i == q.correct) score++
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content,
                    disabledContainerColor = container, disabledContentColor = content)
            ) { Text(option) }
        }

        if (selected != null) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (last) onFinish(score) else { index++; selected = null }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(if (last) "Узнать результат" else "Дальше") }
        }
    }
}

@Composable
fun ResultScreen(
    score: Int, total: Int, best: Int, newRecord: Boolean,
    onAgain: () -> Unit, onMenu: () -> Unit
) {
    val context = LocalContext.current
    val comment = when {
        score == total -> "Идеально! Вы настоящий эрудит!"
        score >= total * 0.7 -> "Отличный результат!"
        score >= total * 0.4 -> "Неплохо, но можно лучше"
        else -> "Попробуйте ещё раз, получится!"
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Text("$score из $total", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
        Text(comment, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (newRecord) Text("Новый рекорд!", color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold)
        else Text("Рекорд: $best", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        Button(onClick = onAgain, Modifier.fillMaxWidth().height(52.dp)) { Text("Ещё раз") }
        OutlinedButton(
            onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Я набрал $score из $total в викторине «$APP_NAME»! Сможешь лучше?")
                }
                context.startActivity(Intent.createChooser(send, "Поделиться результатом"))
            },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("Поделиться результатом") }
        TextButton(onClick = onMenu) { Text("В меню") }
    }
}

/** Место под рекламу. Пока ADS_ENABLED = false, ничего не показывает.
 *  Когда подключите рекламный SDK (например, Яндекс Реклама или VK Реклама),
 *  вставьте сюда его баннер по документации выбранной сети. */
@Composable
fun AdBanner() {
    if (!ADS_ENABLED) return
    Box(
        Modifier.fillMaxWidth().height(56.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("Здесь будет реклама", style = MaterialTheme.typography.labelSmall)
    }
}
