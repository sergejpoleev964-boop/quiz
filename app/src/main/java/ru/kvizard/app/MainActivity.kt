package ru.kvizard.app

import kotlinx.coroutines.delay

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// ---------- Настройки ----------
const val ADS_ENABLED = false      // включите, когда подключите рекламный SDK
const val QUESTIONS_PER_ROUND = 25
const val APP_NAME = "Квизард"

// ---------- Палитра ----------
private val Gold = Color(0xFFFFC857)
private val Cyan = Color(0xFF4DE1FF)
private val Pink = Color(0xFFFF5CA8)
private val Mint = Color(0xFF3DDC97)
private val Coral = Color(0xFFFF5D6C)
private val Night = Color(0xFF140A2E)
private val Violet = Color(0xFF2A1260)
private val Deep = Color(0xFF0B1F4D)
private val TextMain = Color(0xFFF4F0FF)
private val TextDim = Color(0xFFB9AEE0)

// ---------- Звания ----------
data class Rank(val title: String, val from: Int)

private val RANKS = listOf(
    Rank("Ученик", 0),
    Rank("Подмастерье", 100),
    Rank("Маг", 300),
    Rank("Волшебник", 700),
    Rank("Архимаг", 1500)
)

private fun rankOf(xp: Int) = RANKS.last { xp >= it.from }
private fun nextRank(xp: Int) = RANKS.firstOrNull { it.from > xp }

data class AnswerReview(
    val question: String,
    val selectedAnswer: String?,
    val correctAnswer: String,
    val wasCorrect: Boolean
)
data class RoundResult(
    val correct: Int,
    val gained: Int,
    val oldXp: Int,
    val newXp: Int,
    val newRecord: Boolean,
    val answers: List<AnswerReview>,
    val challenge: Boolean
)

enum class Screen { MENU, GAME, RESULT }
enum class OptState { IDLE, CORRECT, WRONG, DIM }

// ---------- Activity ----------
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("kvizard", Context.MODE_PRIVATE)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { App(prefs) }
        }
    }
}

@Composable
fun App(prefs: SharedPreferences) {
    var screen by remember { mutableStateOf(Screen.MENU) }
    var category by remember { mutableStateOf<Category?>(null) }
    var round by remember { mutableStateOf(listOf<Question>()) }
    var xp by remember { mutableIntStateOf(prefs.getInt("xp", 0)) }
    var best by remember { mutableIntStateOf(prefs.getInt("best", 0)) }
    var result by remember { mutableStateOf(RoundResult(0, 0, 0, 0, false, emptyList(), false)) }
    var challengeMode by remember { mutableStateOf(false) }

    fun start(cat: Category?, challenge: Boolean = false) {
        category = cat
        challengeMode = challenge
        val all = Category.values().flatMap { it.questions }.distinct()

        fun choose(level: Difficulty, count: Int): List<Raw> {
            val preferred = if (cat == null || cat == Category.MIXED) {
                emptyList()
            } else {
                cat.questions.filter { it.difficulty == level }.shuffled()
            }
            val rest = all.filter { it.difficulty == level && it !in preferred }.shuffled()
            return (preferred + rest).take(count)
        }

        val selected = if (challenge) {
            all.filter { it.difficulty == Difficulty.HARD }.shuffled().take(QUESTIONS_PER_ROUND)
        } else {
            choose(Difficulty.EASY, 8) +
                choose(Difficulty.MEDIUM, 9) +
                choose(Difficulty.HARD, 8)
        }
        round = selected.map { it.toQuestion() }
        screen = Screen.GAME
    }

    BackHandler(enabled = screen != Screen.MENU) { screen = Screen.MENU }

    MagicBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (screen) {
                    Screen.MENU -> MenuScreen(xp, best, onStart = { c -> start(c) }, onChallenge = { start(null, true) })
                    Screen.GAME -> GameScreen(
                        questions = round,
                        category = category,
                        onExit = { screen = Screen.MENU },
                        challenge = challengeMode,
                        onFinish = { correct, gained, answers, isChallenge ->
                            val oldXp = xp
                            val newXp = oldXp + gained
                            val record = correct > best
                            xp = newXp
                            if (record) best = correct
                            prefs.edit().putInt("xp", newXp).putInt("best", best).apply()
                            result = RoundResult(correct, gained, oldXp, newXp, record, answers, isChallenge)
                            screen = Screen.RESULT
                        }
                    )
                    Screen.RESULT -> ResultScreen(
                        r = result,
                        total = round.size,
                        onAgain = { start(category, challengeMode) },
                        onMenu = { screen = Screen.MENU }
                    )
                }
            }
            AdBanner()
        }
    }
}

// ---------- Фон с мерцающими звёздами ----------
data class Star(val x: Float, val y: Float, val r: Float, val phase: Float)

@Composable
fun MagicBackground(content: @Composable BoxScope.() -> Unit) {
    val stars = remember {
        val rnd = Random(7)
        List(48) { Star(rnd.nextFloat(), rnd.nextFloat(), 0.8f + rnd.nextFloat() * 2.2f, rnd.nextFloat()) }
    }
    val t by rememberInfiniteTransition(label = "stars").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        label = "twinkle"
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Night, Violet, Deep)))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            stars.forEach { s ->
                val a = 0.25f + 0.75f * abs(sin((t + s.phase) * 2f * PI.toFloat()))
                drawCircle(
                    color = Color.White.copy(alpha = a),
                    radius = s.r.dp.toPx(),
                    center = Offset(s.x * size.width, s.y * size.height)
                )
            }
        }
        content()
    }
}

// ---------- Общие элементы ----------
fun Modifier.glass(
    accent: Color = Color.White,
    shape: Shape = RoundedCornerShape(22.dp),
    fill: Float = 0.08f
): Modifier = this
    .clip(shape)
    .background(Color.White.copy(alpha = fill))
    .border(
        1.dp,
        Brush.linearGradient(listOf(accent.copy(alpha = 0.9f), Color.White.copy(alpha = 0.08f))),
        shape
    )

@Composable
fun MagicButton(
    text: String,
    modifier: Modifier = Modifier,
    colors: List<Color> = listOf(Gold, Pink),
    onClick: () -> Unit
) {
    Box(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.horizontalGradient(colors))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Night, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(52.dp)
            .glass(Cyan, RoundedCornerShape(26.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
fun ManaBar(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600), label = "mana")
    Box(
        modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(p)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(Cyan, Pink, Gold)))
        )
    }
}

// ---------- Меню ----------
@Composable
fun MenuScreen(xp: Int, best: Int, onStart: (Category?) -> Unit, onChallenge: () -> Unit) {
    val rank = rankOf(xp)
    val next = nextRank(xp)
    val progress = if (next == null) 1f else (xp - rank.from).toFloat() / (next.from - rank.from)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))
        Text("✨", fontSize = 40.sp)
        Text(
            APP_NAME,
            style = TextStyle(
                brush = Brush.horizontalGradient(listOf(Gold, Pink, Cyan)),
                fontSize = 52.sp,
                fontWeight = FontWeight.ExtraBold
            )
        )
        Text("Прокачай мозг. Стань архимагом.", color = TextDim, fontSize = 14.sp)
        Spacer(Modifier.height(22.dp))

        Column(Modifier.fillMaxWidth().glass(Gold).padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Звание: ${rank.title}", color = TextMain, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("$xp XP", color = Gold, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            ManaBar(progress)
            Spacer(Modifier.height(8.dp))
            Text(
                if (next == null) "Вы достигли вершины мастерства!" else "До звания «${next.title}»: ${next.from - xp} XP",
                color = TextDim, fontSize = 12.sp
            )
            Text("Рекорд раунда: $best из $QUESTIONS_PER_ROUND", color = TextDim, fontSize = 12.sp)
        }

        Spacer(Modifier.height(22.dp))
        MagicButton("🎲  Случайный раунд", Modifier.fillMaxWidth()) { onStart(null) }
        Spacer(Modifier.height(10.dp))
        MagicButton(
            "🧙  Испытание Архимага",
            Modifier.fillMaxWidth(),
            colors = listOf(Coral, Gold)
        ) { onChallenge() }
        Spacer(Modifier.height(18.dp))
        Text("Или выберите путь", color = TextDim, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))

        Category.values().toList().chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { cat -> CategoryTile(cat, Modifier.weight(1f)) { onStart(cat) } }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun CategoryTile(cat: Category, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .glass(Color(cat.accent))
            .clickable(onClick = onClick)
            .padding(vertical = 18.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(cat.emoji, fontSize = 34.sp)
        Spacer(Modifier.height(6.dp))
        Text(cat.title, color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

// ---------- Игра ----------
@Composable
fun GameScreen(
    questions: List<Question>,
    category: Category?,
    challenge: Boolean,
    onExit: () -> Unit,
    onFinish: (correct: Int, gained: Int, answers: List<AnswerReview>, challenge: Boolean) -> Unit
) {
    var index by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var secondsLeft by remember { mutableIntStateOf(20) }
    var timedOut by remember { mutableStateOf(false) }
    var correctCount by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var gained by remember { mutableIntStateOf(0) }
    var answers by remember { mutableStateOf(listOf<AnswerReview>()) }
    val shake = remember { Animatable(0f) }

    LaunchedEffect(index, selected, timedOut) {
        if (selected == null && !timedOut) {
            secondsLeft = 20
            while (secondsLeft > 0 && selected == null && !timedOut) {
                delay(1000)
                if (selected == null && !timedOut) secondsLeft--
            }
            if (secondsLeft == 0 && selected == null && !timedOut) {
                timedOut = true
                streak = 0
                val current = questions[index]
                answers = answers + AnswerReview(
                    current.text, null, current.options[current.correct], false
                )
            }
        }
    }
    val q = questions[index]
    val accent = category?.let { Color(it.accent) } ?: Gold
    val last = index == questions.lastIndex
    val answered = selected != null || timedOut
    val wasRight = selected == q.correct

    LaunchedEffect(index, selected) {
        val s = selected
        if (s != null && s != q.correct) {
            for (dx in listOf(-16f, 16f, -11f, 11f, -6f, 6f, 0f)) shake.animateTo(dx, tween(45))
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                if (challenge) "🧙 Испытание Архимага" else "${category?.emoji ?: "🎲"} ${category?.title ?: "Микс"}",
                color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 16.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (streak >= 2) Text("🔥 x$streak", color = Gold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(12.dp))
                Text(
                    "✕", color = TextDim, fontSize = 22.sp,
                    modifier = Modifier.clickable(onClick = onExit).padding(4.dp)
                )
            }
        }

        ManaBar((index + (if (answered) 1 else 0)).toFloat() / questions.size)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Вопрос ${index + 1} из ${questions.size}", color = TextDim, fontSize = 12.sp)
            Text("⏱ $secondsLeft сек.", color = if (secondsLeft <= 5) Coral else Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }

        Box(
            Modifier
                .fillMaxWidth()
                .glass(accent, RoundedCornerShape(26.dp), 0.1f)
                .padding(22.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                q.text, color = TextMain, fontSize = 22.sp, lineHeight = 30.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
            )
        }

        q.options.forEachIndexed { i, option ->
            val state = when {
                !answered -> OptState.IDLE
                i == q.correct -> OptState.CORRECT
                i == selected -> OptState.WRONG
                else -> OptState.DIM
            }
            OptionTile(
                letter = "АБВГ"[i].toString(),
                text = option,
                state = state,
                accent = accent,
                shakeX = if (i == selected) shake.value else 0f
            ) {
                if (selected == null && !timedOut) {
                    selected = i
                    answers = answers + AnswerReview(
                        q.text, q.options[i], q.options[q.correct], i == q.correct
                    )
                    if (i == q.correct) {
                        correctCount++
                        streak++
                        val baseXp = 10 + minOf(streak, 5) * 2
                        gained += baseXp * if (challenge) 2 else 1
                    } else {
                        streak = 0
                    }
                }
            }
        }

        if (answered) {
            Text(
                if (timedOut) "Время вышло! Верный ответ подсвечен."
                else if (wasRight) "Верно! +${(10 + minOf(streak, 5) * 2) * if (challenge) 2 else 1} XP ✨"
                else "Мимо! Верный ответ подсвечен.",
                color = if (wasRight) Mint else Coral,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
            MagicButton(
                if (last) "Узнать итог" else "Дальше  →",
                Modifier.fillMaxWidth()
            ) {
                if (last) {
                    onFinish(correctCount, gained, answers, challenge)
                } else {
                    index++
                    selected = null
                    timedOut = false
                    secondsLeft = 20
                }
            }
        }
    }
}

@Composable
fun OptionTile(
    letter: String,
    text: String,
    state: OptState,
    accent: Color,
    shakeX: Float,
    onClick: () -> Unit
) {
    val base = when (state) {
        OptState.CORRECT -> Mint
        OptState.WRONG -> Coral
        else -> accent
    }
    val scale by animateFloatAsState(if (state == OptState.CORRECT) 1.03f else 1f, tween(250), label = "pop")
    val fillAlpha = when (state) {
        OptState.CORRECT, OptState.WRONG -> 0.28f
        OptState.DIM -> 0.03f
        OptState.IDLE -> 0.08f
    }
    val borderAlpha = if (state == OptState.DIM) 0.15f else 0.8f
    val textAlpha = if (state == OptState.DIM) 0.4f else 1f
    val shape = RoundedCornerShape(18.dp)

    Row(
        Modifier
            .fillMaxWidth()
            .offset { IntOffset(shakeX.roundToInt(), 0) }
            .scale(scale)
            .clip(shape)
            .background(base.copy(alpha = fillAlpha))
            .border(1.5.dp, base.copy(alpha = borderAlpha), shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(base.copy(alpha = 0.9f)),
            contentAlignment = Alignment.Center
        ) {
            Text(letter, color = Night, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(14.dp))
        Text(text, color = TextMain.copy(alpha = textAlpha), fontSize = 17.sp, fontWeight = FontWeight.Medium)
    }
}

// ---------- Итог ----------
@Composable
fun ResultScreen(r: RoundResult, total: Int, onAgain: () -> Unit, onMenu: () -> Unit) {
    val context = LocalContext.current
    val newRank = rankOf(r.newXp)
    val levelUp = newRank.from > rankOf(r.oldXp).from

    var target by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { target = r.correct.toFloat() / total }
    val ring by animateFloatAsState(target, tween(1200), label = "ring")

    val headline = when {
        r.correct == total -> "Безупречно!"
        r.correct >= 20 -> "Мощное заклинание!"
        r.correct >= 14 -> "Неплохо, маг!"
        else -> "Магия требует практики"
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val strokeW = 16.dp.toPx()
                val inset = strokeW / 2
                val arcSize = Size(size.width - strokeW, size.height - strokeW)
                drawArc(
                    color = Color.White.copy(alpha = 0.12f),
                    startAngle = -90f, sweepAngle = 360f, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(strokeW, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(Cyan, Pink, Gold, Cyan)),
                    startAngle = -90f, sweepAngle = 360f * ring, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(strokeW, cap = StrokeCap.Round)
                )
            }
            Text("${r.correct}/$total", color = TextMain, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
        }

        Text(headline, color = TextMain, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (r.challenge) Text("🧙 Испытание Архимага", color = Gold, fontWeight = FontWeight.Bold)
        Text("+${r.gained} XP", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        val skipped = r.answers.count { it.selectedAnswer == null }
        val wrong = total - r.correct - skipped
        Text("Ошибок: $wrong  •  Пропусков: $skipped", color = TextDim, fontSize = 13.sp)
        if (levelUp) {
            Text("🎉 Новое звание: ${newRank.title}!", color = Mint, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        } else {
            Text("Звание: ${newRank.title}", color = TextDim, fontSize = 14.sp)
        }
        if (r.newRecord) Text("🏆 Новый рекорд!", color = Gold, fontWeight = FontWeight.Bold)

        Text("Разбор ответов", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        r.answers.forEachIndexed { i, item ->
            Column(
                Modifier.fillMaxWidth().glass(if (item.wasCorrect) Mint else Coral).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("${i + 1}. ${item.question}", color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Ваш ответ: ${item.selectedAnswer ?: "Время вышло — пропуск"}",
                    color = if (item.wasCorrect) Mint else Coral,
                    fontSize = 12.sp
                )
                Text("Правильно: ${item.correctAnswer}", color = Mint, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(8.dp))
        MagicButton("Ещё раунд", Modifier.fillMaxWidth()) { onAgain() }
        GhostButton("Поделиться результатом", Modifier.fillMaxWidth()) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Я набрал ${r.correct} из $total в «$APP_NAME» и ношу звание «${newRank.title}»! Сможешь лучше?"
                )
            }
            context.startActivity(Intent.createChooser(send, "Поделиться результатом"))
        }
        TextButton(onClick = onMenu) { Text("В меню", color = TextDim) }
    }
}

/** Место под рекламу. Пока ADS_ENABLED = false, ничего не показывает.
 *  Когда подключите рекламный SDK, вставьте сюда его баннер по документации сети. */
@Composable
fun AdBanner() {
    if (!ADS_ENABLED) return
    Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
        Text("Здесь будет реклама", color = TextDim, fontSize = 11.sp)
    }
}
