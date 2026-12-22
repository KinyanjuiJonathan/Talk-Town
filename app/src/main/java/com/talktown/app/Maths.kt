package com.talktown.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

// ================================================================ Number Land — maths from the very beginning

private class MathQ(
    val visual: String,
    val prompt: String,
    val options: List<String>,
    val answer: Int,
    val explain: String,
    val labels: List<List<String>>,
    val bigOptions: Boolean = true,
) {
    /** Objects the child can touch and count, when the question has them. */
    var board: Board? = null
    /** True when the choices are the question itself (find the number, pick the bigger group), so they always show and must be tapped. */
    var tapOnly = false
    /** For "which group has more": the two groups as (picture, how many). */
    var pair: List<Pair<String, Int>>? = null
    fun with(b: Board?) = apply { board = b }
}

/**
 * Touchable objects for a question.
 * kind: 0 = one group, 1 = two groups to put together, 2 = a group with some to take away, 3 = equal groups, 4 = things to share.
 */
private class Board(val kind: Int, val emoji: String, val groups: List<Int>, val remove: Int = 0, val footer: String = "") {
    val total: Int get() = groups.sum()
    /** How many objects are left to count. */
    val countable: Int get() = if (kind == 2) total - remove else total
}

private class MathLevel(
    val emoji: String,
    val en: String,
    val sw: String,
    val teachEn: String,
    val teachSw: String,
    /** A step-by-step picture story that teaches the idea (picture, what Kiko says). */
    val lesson: (() -> List<Pair<String, String>>)? = null,
    val make: () -> MathQ,
)

private val things = listOf("🍎", "🍌", "⭐", "🐟", "🌸", "🚗", "🐥", "🍪", "🎈", "🥭")
private fun w(v: Int) = Coach.numWord(v, AppLang.lang)
private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }
private fun group(e: String, k: Int) = (1..k).map { e }.chunked(5).joinToString("\n") { it.joinToString("") }
private fun countAloud(k: Int) = (1..k).joinToString(", ") { w(it) }

private fun numQ(visual: String, prompt: String, answer: Int, min: Int, max: Int, explain: String, count: Int = 4): MathQ {
    val others = (min..max).filter { it != answer }.sortedBy { abs(it - answer) + Random.nextFloat() }.take(count - 1)
    val opts = (others + answer).shuffled()
    return MathQ(visual, prompt, opts.map { "$it" }, opts.indexOf(answer), explain, opts.map { Coach.numLabels(it) })
}

private fun countQ(max: Int): MathQ {
    val k = Random.nextInt(1, max + 1)
    val e = things.random()
    return numQ(
        group(e, k), tr("How many? Count them!", "Hesabu! Ni ngapi?"), k, 1, max,
        tr("Let's count: ${countAloud(k)}. There are ${w(k)}!", "Tuhesabu: ${countAloud(k)}. Ni ${w(k)}!"),
        count = minOf(4, max),
    ).with(Board(0, e, listOf(k)))
}

private fun findQ(max: Int): MathQ {
    val k = Random.nextInt(1, max + 1)
    return numQ("🔎", tr("Find the number ${w(k)}.", "Tafuta namba ${w(k)}."), k, 1, max,
        tr("This is ${w(k)}: $k.", "Hii ni ${w(k)}: $k.")).apply { tapOnly = true }
}

private fun moreQ(): MathQ {
    val a = Random.nextInt(1, 7)
    var b = Random.nextInt(1, 7)
    if (b == a) b = if (a == 6) 5 else a + 1
    val e = things.shuffled().take(2)
    val hi = maxOf(a, b)
    val lo = minOf(a, b)
    return MathQ(
        "⚖️", tr("Which group has more?", "Kundi lipi lina vingi zaidi?"),
        listOf(group(e[0], a), group(e[1], b)), if (a > b) 0 else 1,
        tr("${cap(w(hi))} is more than ${w(lo)}.", "${cap(w(hi))} ni zaidi ya ${w(lo)}."),
        listOf(emptyList(), emptyList()), bigOptions = false,
    ).apply { tapOnly = true; pair = listOf(e[0] to a, e[1] to b) }
}

private fun nextQ(steps: List<Int>, maxFirst: Int): MathQ {
    val s = steps.random()
    val a = s * Random.nextInt(1, maxFirst + 1)
    val seq = listOf(a, a + s, a + 2 * s)
    val ans = a + 3 * s
    return numQ(
        seq.joinToString(", ") + ", ?", tr("What comes next?", "Namba ipi inafuata?"), ans, maxOf(0, ans - 6), ans + 6,
        seq.joinToString(", ") { w(it) } + ", " + w(ans) + "!",
    )
}

private fun addQ(maxSum: Int, pictures: Boolean): MathQ {
    val a = Random.nextInt(1, maxSum)
    val b = Random.nextInt(1, maxSum - a + 1)
    val e = things.random()
    return numQ(
        if (pictures) group(e, a) + "\n➕\n" + group(e, b) else "$a + $b = ?",
        tr("${cap(w(a))} and ${w(b)} more. How many altogether?", "${cap(w(a))} na ${w(b)} zaidi. Jumla ni ngapi?"),
        a + b, 1, maxSum + 2,
        tr("${cap(w(a))} and ${w(b)} make ${w(a + b)}.", "${cap(w(a))} na ${w(b)} ni ${w(a + b)}."),
    ).with(if (pictures) Board(1, e, listOf(a, b)) else null)
}

private fun subQ(max: Int, pictures: Boolean): MathQ {
    val a = Random.nextInt(2, max + 1)
    val b = Random.nextInt(1, a)
    val e = things.random()
    return numQ(
        if (pictures) group(e, a) + "\n➖\n" + group(e, b) else "$a − $b = ?",
        tr("${cap(w(a))} take away ${w(b)}. How many are left?", "${cap(w(a))} ukitoa ${w(b)}. Zimebaki ngapi?"),
        a - b, 0, max,
        tr("${cap(w(a))} take away ${w(b)} leaves ${w(a - b)}.", "${cap(w(a))} ukitoa ${w(b)} ni ${w(a - b)}."),
    ).with(if (pictures) Board(2, e, listOf(a), remove = b) else null)
}

private val shapes = listOf(
    Triple("⚪", "circle", "duara"), Triple("🟦", "square", "mraba"), Triple("🔺", "triangle", "pembetatu"),
    Triple("⭐", "star", "nyota"), Triple("❤️", "heart", "moyo"), Triple("🥚", "oval", "umbo la yai"),
)

private fun shapeQ(): MathQ {
    val opts = shapes.shuffled().take(3)
    val target = opts.random()
    val names = opts.map { tr(it.second, it.third) }
    val name = tr(target.second, target.third)
    return MathQ(
        target.first, tr("What shape is this?", "Hili ni umbo gani?"), names, opts.indexOf(target),
        tr("This shape is a $name.", "Umbo hili ni $name."), names.map { listOf(it) }, bigOptions = false,
    )
}

private fun timesQ(): MathQ {
    val s = listOf(2, 5, 10).random()
    val g = Random.nextInt(1, 6)
    val visual = if (s == 2) (1..g).joinToString("   ") { "🍎🍎" } else "$g × $s = ?"
    return numQ(
        visual, tr("${cap(w(g))} groups of ${w(s)}. How many altogether?", "Makundi ${w(g)} ya ${w(s)}. Jumla ni ngapi?"),
        g * s, maxOf(0, g * s - 8), g * s + 8,
        tr("${cap(w(g))} times ${w(s)} is ${w(g * s)}.", "${cap(w(g))} mara ${w(s)} ni ${w(g * s)}."),
    ).with(if (s == 2) Board(3, "🍎", List(g) { 2 }) else null)
}

private fun doubleQ(): MathQ {
    val a = Random.nextInt(1, 6)
    val e = things.random()
    return numQ(
        group(e, a) + "\n➕\n" + group(e, a), tr("Double ${w(a)}. How many?", "${cap(w(a))} mara mbili ni ngapi?"), 2 * a, 1, 12,
        tr("Double ${w(a)} is ${w(2 * a)}.", "${cap(w(a))} mara mbili ni ${w(2 * a)}."),
    ).with(Board(1, e, listOf(a, a)))
}

private fun groupsQ(): MathQ {
    val g = Random.nextInt(1, 4)
    val n = Random.nextInt(1, 4)
    val e = things.random()
    return numQ(
        (1..g).joinToString("   ") { e.repeat(n) },
        tr("${cap(w(g))} groups of ${w(n)}. How many altogether?", "Makundi ${w(g)} ya ${w(n)}. Jumla ni ngapi?"), g * n, 1, 12,
        tr("${cap(w(g))} times ${w(n)} is ${w(g * n)}.", "${cap(w(g))} mara ${w(n)} ni ${w(g * n)}."),
    ).with(Board(3, e, List(g) { n }))
}

private fun shareQ(): MathQ {
    val k = if (Random.nextInt(4) == 0) 3 else 2
    val each = Random.nextInt(1, if (k == 2) 5 else 3)
    val total = k * each
    val friends = if (k == 2) "wawili" else "watatu"
    return numQ(
        group("🍬", total) + "\n" + (1..k).joinToString("  ") { "🧒" },
        tr("Share ${w(total)} between ${w(k)} friends. How many does each friend get?", "Gawa ${w(total)} kwa marafiki $friends. Kila mmoja anapata ngapi?"),
        each, 1, 6,
        tr("${cap(w(total))} shared by ${w(k)} is ${w(each)} each.", "${cap(w(total))} kugawanya kwa ${w(k)} ni ${w(each)} kila mmoja."),
    ).with(Board(4, "🍬", listOf(total), footer = (1..k).joinToString("  ") { "🧒" }))
}

// ---- Picture stories that teach each idea, one small step at a time

private fun countLesson(max: Int) = (1..max).map { k -> group("🍎", k) to tr("${cap(w(k))}.", "${cap(w(k))}.") } +
    listOf(group("🍎", max) to tr("Let's count them: ${countAloud(max)}!", "Tuhesabu: ${countAloud(max)}!"))

private fun addLesson() = listOf(
    "🍎🍎" to tr("Here are two apples.", "Hapa kuna matufaha mawili."),
    "🍎🍎  ➕  🍎" to tr("One more apple comes.", "Tufaha moja zaidi linakuja."),
    "🍎🍎🍎" to tr("Now count them all: one, two, three. Two and one make three!", "Sasa hesabu yote: moja, mbili, tatu. Mbili na moja ni tatu!"),
    "2 + 1 = 3" to tr("We write it like this: two plus one equals three.", "Tunaandika hivi: mbili jumlisha moja ni tatu."),
)

private fun subLesson() = listOf(
    "🍌🍌🍌" to tr("Here are three bananas.", "Hapa kuna ndizi tatu."),
    "🍌🍌🍌  ➖  🍌" to tr("The monkey eats one banana.", "Tumbili anakula ndizi moja."),
    "🍌🍌" to tr("Count what is left: one, two. Three take away one leaves two!", "Hesabu zilizobaki: moja, mbili. Tatu ukitoa moja ni mbili!"),
    "3 − 1 = 2" to tr("We write it like this: three minus one equals two.", "Tunaandika hivi: tatu kutoa moja ni mbili."),
)

private fun doubleLesson() = listOf(
    "⭐⭐" to tr("Here are two stars.", "Hapa kuna nyota mbili."),
    "⭐⭐   ⭐⭐" to tr("Double means the same again: two more stars.", "Mara mbili ni ileile tena: nyota mbili zaidi."),
    "⭐⭐⭐⭐" to tr("Count them: one, two, three, four. Double two is four!", "Hesabu: moja, mbili, tatu, nne. Mbili mara mbili ni nne!"),
)

private fun groupsLesson() = listOf(
    "🍪🍪" to tr("This is one group of two biscuits.", "Hili ni kundi moja la biskuti mbili."),
    "🍪🍪   🍪🍪" to tr("Now there are two groups of two.", "Sasa kuna makundi mawili ya mbili."),
    "🍪🍪   🍪🍪   🍪🍪" to tr("Three groups of two. Count them all: six!", "Makundi matatu ya mbili. Hesabu zote: sita!"),
    "3 × 2 = 6" to tr("We say: three times two is six.", "Tunasema: tatu mara mbili ni sita."),
)

private fun shareLesson() = listOf(
    "🍬🍬🍬🍬" to tr("Here are four sweets.", "Hapa kuna pipi nne."),
    "🧒   🧒" to tr("Two friends want to share them fairly.", "Marafiki wawili wanataka kugawana sawa."),
    "🧒🍬🍬   🧒🍬🍬" to tr("One for you, one for you, until they are all gone. Each friend gets two!", "Moja kwako, moja kwako, hadi ziishe. Kila rafiki anapata mbili!"),
    "4 ÷ 2 = 2" to tr("We say: four shared by two is two.", "Tunasema: nne kugawanya kwa mbili ni mbili."),
)

private val levels = listOf(
    MathLevel("🍎", "Count to 3", "Hesabu hadi 3", "Numbers tell us how many. Touch each one and count: one, two, three!",
        "Namba hutuambia ni ngapi. Gusa kila kimoja na uhesabu: moja, mbili, tatu!", lesson = { countLesson(3) }) { countQ(3) },
    MathLevel("🖐️", "Count to 5", "Hesabu hadi 5", "You have five fingers on one hand. Let's count to five!",
        "Una vidole vitano kwenye mkono mmoja. Tuhesabu hadi tano!", lesson = { countLesson(5) }) { countQ(5) },
    MathLevel("🔟", "Count to 10", "Hesabu hadi 10", "Two hands have ten fingers. Let's count all the way to ten!",
        "Mikono miwili ina vidole kumi. Tuhesabu hadi kumi!") { countQ(10) },
    MathLevel("🔎", "Know your numbers", "Zijue namba", "Every number has its own shape. Listen, then find the number I say.",
        "Kila namba ina umbo lake. Sikiliza, kisha tafuta namba ninayosema.") { findQ(10) },
    MathLevel("⚖️", "More or fewer", "Zaidi au pungufu", "Sometimes one group has more. Count both groups and pick the bigger one.",
        "Wakati mwingine kundi moja lina vingi zaidi. Hesabu makundi yote mawili, chagua lililo kubwa.") { moreQ() },
    MathLevel("➡️", "What comes next?", "Nini kinafuata?", "Numbers go in order: one, two, three, four. Which number comes next?",
        "Namba hufuatana: moja, mbili, tatu, nne. Namba ipi inafuata?") { nextQ(listOf(1), 7) },
    MathLevel("➕", "Adding with pictures", "Kujumlisha kwa picha", "Adding means putting together. Two apples and one more apple make three apples.",
        "Kujumlisha ni kuweka pamoja. Matufaha mawili na moja zaidi ni matatu.", lesson = { addLesson() }) { addQ(5, true) },
    MathLevel("➖", "Taking away with pictures", "Kutoa kwa picha", "Taking away means some go. Three apples, eat one, and two are left.",
        "Kutoa ni kuondoa baadhi. Matufaha matatu, ukila moja, yanabaki mawili.", lesson = { subLesson() }) { subQ(5, true) },
    MathLevel("👯", "Doubles", "Mara mbili", "Double means the same number again. Double one is two. Double two is four.",
        "Mara mbili ni kuongeza idadi ileile tena. Moja mara mbili ni mbili. Mbili mara mbili ni nne.", lesson = { doubleLesson() }) { doubleQ() },
    MathLevel("✖️", "Groups of (times)", "Makundi (kuzidisha)", "Times means groups of. Two groups of two sweets is four sweets.",
        "Kuzidisha ni makundi. Makundi mawili ya pipi mbili ni pipi nne.", lesson = { groupsLesson() }) { groupsQ() },
    MathLevel("➗", "Sharing (dividing)", "Kugawa", "Dividing means sharing fairly, so everyone gets the same.",
        "Kugawa ni kugawana sawa, ili kila mmoja apate idadi sawa.", lesson = { shareLesson() }) { shareQ() },
    MathLevel("➕", "Adding to 10", "Kujumlisha hadi 10", "Now we add bigger numbers. Count the first group, then keep counting the second.",
        "Sasa tunajumlisha namba kubwa zaidi. Hesabu kundi la kwanza, kisha endelea na la pili.") { addQ(10, Random.nextBoolean()) },
    MathLevel("➖", "Taking away to 10", "Kutoa hadi 10", "Start with the big number and count back to take away.",
        "Anza na namba kubwa, kisha hesabu kurudi nyuma ili kutoa.") { subQ(10, Random.nextBoolean()) },
    MathLevel("🔺", "Shapes", "Maumbo", "Shapes are all around us. A ball is a circle. A roof can be a triangle.",
        "Maumbo yako kila mahali. Mpira ni duara. Paa linaweza kuwa pembetatu.") { shapeQ() },
    MathLevel("🧮", "Count to 20", "Hesabu hadi 20", "After ten come eleven, twelve, thirteen, all the way to twenty!",
        "Baada ya kumi huja kumi na moja, kumi na mbili, hadi ishirini!") { countQ(20) },
    MathLevel("➕", "Adding to 20", "Kujumlisha hadi 20", "Big sums! Start from the bigger number and count on.",
        "Hesabu kubwa! Anza na namba kubwa zaidi kisha endelea kuhesabu.") { addQ(20, false) },
    MathLevel("➖", "Taking away to 20", "Kutoa hadi 20", "Count backwards from the big number to find what is left.",
        "Hesabu kurudi nyuma kutoka namba kubwa ili kupata kinachobaki.") { subQ(20, false) },
    MathLevel("🦘", "Counting in 2s, 5s and 10s", "Kuhesabu kwa 2, 5 na 10", "We can count in jumps! Two, four, six. Five, ten, fifteen. Ten, twenty, thirty.",
        "Tunaweza kuhesabu kwa kuruka! Mbili, nne, sita. Tano, kumi, kumi na tano. Kumi, ishirini, thelathini.") { nextQ(listOf(2, 5, 10), 3) },
    MathLevel("✖️", "Times with 2, 5 and 10", "Kuzidisha kwa 2, 5 na 10", "Times means groups of. Three groups of two apples is six apples.",
        "Kuzidisha ni makundi. Makundi matatu ya matufaha mawili ni matufaha sita.") { timesQ() },
)

private val stageNames = mapOf(
    0 to ("🌱 Start here" to "🌱 Anza hapa"),
    6 to ("🌿 Adding, taking away, groups and sharing" to "🌿 Kujumlisha, kutoa, makundi na kugawa"),
    14 to ("🌳 Bigger numbers" to "🌳 Namba kubwa"),
)

@Composable
fun MathsScreen(app: TalkTownState, back: () -> Unit) {
    var level by remember { mutableStateOf<Int?>(null) }
    val li = level
    if (li == null) MathPath(app, back) { level = it }
    else MathLevelRun(app, li, onExit = { level = null }, onNext = { level = if (li + 1 < levels.size) li + 1 else null })
}

@Composable
private fun MathPath(app: TalkTownState, back: () -> Unit, open: (Int) -> Unit) {
    val unlocked = app.progress.mathUnlocked
    var hint by remember { mutableStateOf<String?>(null) }
    SkyBackground(top = Color(0xFFFFE08A), bottom = Color(0xFFFFFBEA)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Number Land", "Nchi ya Namba"), "🔢", back, app.progress.stars)
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Kiko(hint ?: tr("Let's learn maths step by step. Start at number one!", "Tujifunze hesabu hatua kwa hatua. Anza na namba moja!")) }
                itemsIndexed(levels) { i, lv ->
                    Column {
                        stageNames[i]?.let {
                            Text(tr(it.first, it.second), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink,
                                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                        }
                        val locked = i > unlocked
                        val done = i < unlocked
                        Row(
                            Modifier.fillMaxWidth().shadow(if (locked) 0.dp else 5.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
                                .background(if (locked) Color(0xFFE9EDF3) else Color.White)
                                .clickable {
                                    if (locked) {
                                        hint = tr("Finish level ${unlocked + 1} first, then this one opens!", "Maliza hatua ya ${unlocked + 1} kwanza, kisha hii itafunguka!")
                                        app.say(hint ?: "", AppLang.lang)
                                    } else open(i)
                                }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(if (done) Palette.Grass else if (locked) Color(0xFFCBD2DC) else Palette.Orange),
                                contentAlignment = Alignment.Center) {
                                Text(if (done) "✓" else "${i + 1}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(lv.emoji, fontSize = 30.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(tr(lv.en, lv.sw), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
                                color = if (locked) Color.Gray else Palette.Ink, modifier = Modifier.weight(1f))
                            Text(if (locked) "🔒" else "▶", fontSize = 22.sp, color = Palette.Orange)
                        }
                    }
                }
                item { Spacer(Modifier.height(30.dp)) }
            }
        }
    }
}

@Composable
private fun MathLevelRun(app: TalkTownState, idx: Int, onExit: () -> Unit, onNext: () -> Unit) {
    val lv = levels[idx]
    val lang = AppLang.lang
    val total = 8
    var stage by remember(idx) { mutableIntStateOf(0) } // 0 = lesson, 1 = practice, 2 = result
    var round by remember(idx) { mutableIntStateOf(0) }
    var qi by remember(idx) { mutableIntStateOf(0) }
    var score by remember(idx) { mutableIntStateOf(0) }
    var picked by remember(idx) { mutableIntStateOf(-1) }
    val ear = remember(idx) { AnswerEar(app) }
    val steps = remember(idx) { lv.lesson?.invoke() ?: List(3) { lv.make() }.map { it.visual to it.explain } }
    var step by remember(idx) { mutableIntStateOf(0) }
    val qs = remember(idx, round) { List(total) { lv.make() } }
    val cel = rememberCelebration()
    DisposableEffect(idx) { onDispose { ear.stop() } }
    var reveal by remember(idx, round, qi) { mutableStateOf(false) }
    val q = qs[qi.coerceIn(0, total - 1)]
    val showKeys = app.progress.answerButtons || !ear.micOn || reveal || picked >= 0 || q.tapOnly
    // Objects the child has touched while counting, and whether groups were put together / taken away.
    val marked = remember(idx, round, qi) { mutableStateListOf<Int>() }
    var joined by remember(idx, round, qi) { mutableStateOf(false) }
    var teaching by remember(idx, round, qi) { mutableStateOf(false) }
    var showExtra by remember(idx, round, qi) { mutableStateOf(false) }
    val choose: (Int) -> Unit = { i ->
        if (picked < 0 && stage == 1) {
            picked = i
            val right = i == q.answer
            if (right) score++
            val advance = {
                picked = -1
                if (qi + 1 >= total) stage = 2 else qi++
            }
            val board = q.board
            val two = q.pair
            if (!right && two != null) {
                // Teach "more": count each group in turn, then light up the ones the bigger group has extra.
                teaching = true
                marked.clear()
                val hi = maxOf(two[0].second, two[1].second)
                val lo = minOf(two[0].second, two[1].second)
                lateinit var count: (Int, Int, () -> Unit) -> Unit
                count = { g, k, done ->
                    if (k > two[g].second) done()
                    else { marked.add(g * 100 + k - 1); ear.say(w(k), lang) { count(g, k + 1, done) } }
                }
                ear.say(Grader.tryAgain(lang) + " " + tr("Let's count each group. The first group:", "Tuhesabu kila kundi. Kundi la kwanza:"), lang) {
                    count(0, 1) {
                        ear.say(tr("The second group:", "Kundi la pili:"), lang) {
                            count(1, 1) {
                                showExtra = true
                                ear.say(q.explain + " " + tr("Look at the orange ones: that group has ${w(hi - lo)} more.", "Tazama zile za rangi ya chungwa: kundi hilo lina ${w(hi - lo)} zaidi."), lang) { advance() }
                            }
                        }
                    }
                }
            } else if (!right && board != null && board.kind != 4) {
                // Teach by counting together: each object lights up as Kiko says its number.
                teaching = true
                joined = true
                marked.clear()
                val n = board.countable
                lateinit var step: (Int) -> Unit
                step = { k ->
                    if (k > n) ear.say(if (board.kind == 0) tr("There are ${w(n)}!", "Ni ${w(n)}!") else q.explain, lang) { advance() }
                    else { marked.add(k - 1); ear.say(w(k), lang) { step(k + 1) } }
                }
                ear.say(Grader.tryAgain(lang) + " " + tr("Let's count together.", "Tuhesabu pamoja."), lang) { step(1) }
            } else ear.say(if (right) Grader.praise(lang) else Grader.tryAgain(lang) + " " + q.explain, lang) { advance() }
        }
    }

    LaunchedEffect(idx, stage, round, qi) {
        delay(300)
        when (stage) {
            0 -> ear.say(tr(lv.teachEn, lv.teachSw), lang)
            1 -> if (q.board != null) ear.ask(
                // He can count out loud for as long as he needs; the answer is taken when he says it as a sentence.
                q.prompt + " " + tr("When you have counted, say: They are…", "Ukimaliza kuhesabu, sema: Ziko…"), lang, q.labels, countAloud = true,
            ) { choose(it) } else ear.ask(q.prompt, lang, if (q.tapOnly) emptyList() else q.labels) { choose(it) }
            else -> {
                val pass = score >= 6
                if (pass) { app.progress.unlockMath(idx + 1); cel.fire() }
                app.progress.addStars(score / 2 + if (pass) 2 else 0)
                app.progress.recordGame()
                ear.say(
                    if (pass) tr("Wonderful! You got $score out of $total. The next level is open!", "Hongera! Umepata $score kati ya $total. Hatua inayofuata imefunguka!")
                    else tr("Good try! You got $score out of $total. Let's practise once more.", "Jitihada nzuri! Umepata $score kati ya $total. Tujizoeze tena."),
                    lang,
                )
            }
        }
    }

    SkyBackground(top = Color(0xFFFFE08A), bottom = Color(0xFFFFFBEA)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr(lv.en, lv.sw), lv.emoji, onExit, app.progress.stars)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when (stage) {
                    0 -> {
                        Kiko(tr(lv.teachEn, lv.teachSw))
                        Spacer(Modifier.height(12.dp))
                        // The story appears one step at a time; tap a step to hear it again.
                        steps.take(step).forEachIndexed { n, st ->
                            WhiteCard(Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { app.say(st.second, lang) }) {
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(tr("Step ${n + 1}", "Hatua ${n + 1}"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Palette.Orange)
                                    Visual(st.first, small = true)
                                    Text("🔊 " + st.second, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Palette.Ink, textAlign = TextAlign.Center)
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        if (step < steps.size) {
                            FunButton(if (step == 0) tr("Show me ▶", "Nionyeshe ▶") else tr("Next step ▶", "Hatua inayofuata ▶"), Palette.Orange, Modifier.fillMaxWidth()) {
                                step++
                                ear.say(steps[step - 1].second, lang)
                            }
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = { stage = 1 }) { Text(tr("Skip to practice", "Ruka hadi mazoezi"), fontSize = 15.sp) }
                        } else {
                            FunButton(tr("I'm ready! Let's practise ▶", "Niko tayari! Tujizoeze ▶"), Palette.Grass, Modifier.fillMaxWidth()) { stage = 1 }
                        }
                    }
                    1 -> {
                        LinearProgressIndicator(progress = { qi.toFloat() / total }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                            color = Palette.Grass, trackColor = Color.White)
                        Text(tr("Question ${qi + 1} of $total", "Swali ${qi + 1} kati ya $total") + "   ⭐ $score", fontWeight = FontWeight.Bold,
                            color = Palette.Ink, modifier = Modifier.padding(top = 6.dp))
                        Spacer(Modifier.height(8.dp))
                        WhiteCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                val bd = q.board
                                if (bd != null) CountBoard(bd, marked, joined, locked = teaching || picked >= 0) { joined = true }
                                else if (q.pair == null) Visual(q.visual, small = false)
                                Text(q.prompt, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, textAlign = TextAlign.Center)
                                if (picked >= 0 && picked != q.answer) Text(q.explain, fontSize = 17.sp, color = Palette.Grape, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        q.pair?.let { two -> MoreBoard(two, marked, locked = teaching || picked >= 0, picked = picked, answer = q.answer, extra = showExtra) { choose(it) } }
                        (if (showKeys && q.pair == null) q.options else emptyList()).chunked(2).forEachIndexed { r, pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                pair.forEachIndexed { c, opt ->
                                    val i = r * 2 + c
                                    val state = when { picked < 0 -> 0; i == q.answer -> 1; i == picked -> 2; else -> 0 }
                                    OptionTile(opt, state, q.bigOptions, Modifier.weight(1f).padding(vertical = 6.dp)) { choose(i) }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        if (!showKeys) TextButton(onClick = { reveal = true }) { Text(tr("👀 Show the answers", "👀 Onyesha majibu"), fontSize = 16.sp) }
                        if (ear.micOn && picked < 0 && !q.tapOnly) {
                            Spacer(Modifier.height(6.dp))
                            TurnIndicator(app, ear.talker.phase, lang)
                        }
                    }
                    else -> {
                        val pass = score >= 6
                        Text(if (pass) "🏆" else "💪", fontSize = 100.sp)
                        Text("$score / $total", fontSize = 46.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                        StarsEarned(when { score >= 8 -> 3; score >= 6 -> 2; else -> 1 }, size = 46)
                        Spacer(Modifier.height(20.dp))
                        if (pass && idx + 1 < levels.size)
                            FunButton(tr("Next level ▶", "Hatua inayofuata ▶"), Palette.Grass, Modifier.fillMaxWidth(), onClick = onNext)
                        Spacer(Modifier.height(10.dp))
                        FunButton(tr("🔁 Practise again", "🔁 Jizoeze tena"), Palette.Orange, Modifier.fillMaxWidth()) {
                            score = 0; qi = 0; round++; stage = 1
                        }
                        Spacer(Modifier.height(10.dp))
                        FunButton(tr("🔢 All levels", "🔢 Hatua zote"), Palette.Sea, Modifier.fillMaxWidth(), onClick = onExit)
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
        CelebrationLayer(cel)
    }
}

@Composable
private fun Visual(text: String, small: Boolean) {
    val size = when {
        text.length > 44 -> 26
        text.length > 24 -> 32
        text.length > 10 -> 40
        else -> 64
    } - if (small) 6 else 0
    Text(text, fontSize = size.sp, lineHeight = (size * 1.3f).sp, fontWeight = FontWeight.Black, color = Palette.Ink, textAlign = TextAlign.Center)
}

/** Objects the child can touch while counting. A touched object glows green so it is easy to see which are done. */
@Composable
private fun CountBoard(b: Board, marked: SnapshotStateList<Int>, joined: Boolean, locked: Boolean, onJoin: () -> Unit) {
    val small = b.total > 10
    var dragY by remember(b) { mutableFloatStateOf(0f) }

    @Composable
    fun Obj(i: Int, gone: Boolean) {
        val on = i in marked && !gone
        val scale by animateFloatAsState(if (on) 1.18f else 1f, spring(dampingRatio = 0.4f), label = "obj")
        Box(
            Modifier.padding(2.dp).size(if (small) 40.dp else 52.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (gone) 0.3f else 1f }
                .clip(CircleShape).background(if (on) Palette.Grass.copy(alpha = 0.35f) else Color.Transparent)
                .border(3.dp, if (on) Palette.Grass else Color.Transparent, CircleShape)
                .clickable(enabled = !locked && !gone) { if (i in marked) marked.remove(i) else marked.add(i) },
            contentAlignment = Alignment.Center,
        ) {
            Text(b.emoji, fontSize = if (small) 24.sp else 32.sp)
            if (gone) Text("✖", color = Palette.Berry, fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
    }

    @Composable
    fun Block(from: Int, until: Int, goneFrom: Int = Int.MAX_VALUE) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            (from until until).chunked(5).forEach { row -> Row { row.forEach { Obj(it, it >= goneFrom) } } }
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        when (b.kind) {
            1 -> if (joined) Block(0, b.total) else {
                Block(0, b.groups[0])
                Text("➕", fontSize = 26.sp)
                // The second group can be dragged up to join the first.
                Box(
                    Modifier.offset { IntOffset(0, dragY.roundToInt()) }.pointerInput(b) {
                        detectVerticalDragGestures(onDragEnd = { if (dragY < -40f) onJoin(); dragY = 0f }) { _, dy -> dragY = (dragY + dy).coerceIn(-220f, 0f) }
                    },
                ) { Block(b.groups[0], b.total) }
                TextButton(onClick = onJoin, enabled = !locked) { Text(tr("🤝 Put them together (or drag up)", "🤝 Ziweke pamoja (au buruta juu)"), fontSize = 15.sp) }
            }
            2 -> {
                Block(0, b.total, goneFrom = if (joined) b.total - b.remove else Int.MAX_VALUE)
                if (!joined) TextButton(onClick = onJoin, enabled = !locked) { Text(tr("✂️ Take ${b.remove} away", "✂️ Toa ${b.remove}"), fontSize = 15.sp) }
            }
            3 -> {
                var start = 0
                val spans = b.groups.map { n -> (start to start + n).also { start += n } }
                spans.chunked(2).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        line.forEach { (a, z) ->
                            Box(Modifier.clip(RoundedCornerShape(16.dp)).border(2.dp, Palette.Orange, RoundedCornerShape(16.dp)).padding(4.dp)) { Block(a, z) }
                        }
                    }
                }
            }
            else -> {
                Block(0, b.total)
                if (b.footer.isNotBlank()) Text(b.footer, fontSize = 34.sp)
            }
        }
        if (!locked) Text(
            tr("Touch each one as you count. Then say \"They are …\" or tap the number.", "Gusa kila kimoja unapohesabu. Kisha sema \"Ziko …\" au gusa namba."),
            fontSize = 13.sp, color = Palette.Ink.copy(alpha = 0.6f), textAlign = TextAlign.Center,
        )
    }
}

/** "Which group has more?" Two big groups to touch and count, each with its own button to choose it. */
@Composable
private fun MoreBoard(groups: List<Pair<String, Int>>, marked: SnapshotStateList<Int>, locked: Boolean, picked: Int, answer: Int, extra: Boolean, onChoose: (Int) -> Unit) {
    val lo = groups.minOf { it.second }
    groups.forEachIndexed { g, (emoji, n) ->
        val edge = when { picked < 0 -> Color.Transparent; g == answer -> Palette.Grass; g == picked -> Palette.Berry; else -> Color.Transparent }
        Column(
            Modifier.fillMaxWidth().padding(vertical = 6.dp).shadow(5.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Color.White)
                .border(5.dp, edge, RoundedCornerShape(24.dp)).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            (0 until n).chunked(6).forEach { row ->
                Row {
                    row.forEach { i ->
                        val key = g * 100 + i
                        val on = key in marked
                        // After counting, the ones the bigger group has extra turn orange.
                        val spare = extra && n > lo && i >= lo
                        val scale by animateFloatAsState(if (on || spare) 1.15f else 1f, spring(dampingRatio = 0.4f), label = "more")
                        Box(
                            Modifier.padding(3.dp).size(50.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
                                .background(when { spare -> Palette.Orange.copy(alpha = 0.45f); on -> Palette.Grass.copy(alpha = 0.35f); else -> Color.Transparent })
                                .border(3.dp, when { spare -> Palette.Orange; on -> Palette.Grass; else -> Color.Transparent }, CircleShape)
                                .clickable(enabled = !locked) { if (on) marked.remove(key) else marked.add(key) },
                            contentAlignment = Alignment.Center,
                        ) { Text(emoji, fontSize = 32.sp) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            FunButton(tr("👆 This group has more", "👆 Kundi hili lina vingi zaidi"), if (g == 0) Palette.Sea else Palette.Grape, Modifier.fillMaxWidth(), enabled = !locked, fontSize = 18) { onChoose(g) }
        }
    }
    if (!locked) Text(tr("Touch each one to count it, then choose a group.", "Gusa kila kimoja kukihesabu, kisha chagua kundi."), fontSize = 13.sp, color = Palette.Ink.copy(alpha = 0.6f))
}
