package com.talktown.app

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

// ================================================================ World Explorer: countries, maps, flags and cities

/** A country. [id] matches its shape on the map; [cont] is 0 Africa, 1 Europe, 2 Asia, 3 North America, 4 South America, 5 Oceania. */
class Land(
    val id: String, val flag: String, val en: String, val sw: String, val capital: String, val city: String, val cont: Int,
    val factEn: String, val factSw: String,
) {
    val name: String get() = tr(en, sw)
    val fact: String get() = tr(factEn, factSw)
}

private val continents = listOf(
    "Africa" to "Afrika", "Europe" to "Ulaya", "Asia" to "Asia", "North America" to "Amerika Kaskazini", "South America" to "Amerika Kusini", "Oceania" to "Oshenia",
)
private fun continentName(i: Int): String = tr(continents[i].first, continents[i].second)

/** The part of the map shown for each continent: west, south, east, north (in degrees). */
private val continentBox = listOf(
    floatArrayOf(-20f, -36f, 52f, 38f), floatArrayOf(-12f, 34f, 45f, 72f), floatArrayOf(25f, -12f, 150f, 56f),
    floatArrayOf(-170f, 5f, -50f, 75f), floatArrayOf(-85f, -57f, -32f, 14f), floatArrayOf(110f, -48f, 180f, -8f),
)
private val eastAfricaBox = floatArrayOf(22f, -13f, 52f, 16f)
private val eastAfrica = setOf("404", "834", "800", "646", "108", "231", "706", "728", "729", "180")

val lands = listOf(
    Land("404", "🇰🇪", "Kenya", "Kenya", "Nairobi", "Mombasa", 0, "Kenya is home to lions, elephants and giraffes, and to very fast runners.", "Kenya ina simba, tembo na twiga, na wakimbiaji hodari sana."),
    Land("834", "🇹🇿", "Tanzania", "Tanzania", "Dodoma", "Dar es Salaam", 0, "Mount Kilimanjaro, the highest mountain in Africa, is in Tanzania.", "Mlima Kilimanjaro, mlima mrefu zaidi Afrika, uko Tanzania."),
    Land("800", "🇺🇬", "Uganda", "Uganda", "Kampala", "Jinja", 0, "The River Nile begins its long journey at Lake Victoria in Uganda.", "Mto Nile huanza safari yake ndefu kutoka Ziwa Victoria nchini Uganda."),
    Land("646", "🇷🇼", "Rwanda", "Rwanda", "Kigali", "Huye", 0, "Rwanda is called the land of a thousand hills. Mountain gorillas live there.", "Rwanda huitwa nchi ya milima elfu. Sokwe wa milimani huishi huko."),
    Land("108", "🇧🇮", "Burundi", "Burundi", "Gitega", "Bujumbura", 0, "Burundi is famous for its royal drummers.", "Burundi ni maarufu kwa wapiga ngoma wake wa kifalme."),
    Land("231", "🇪🇹", "Ethiopia", "Ethiopia", "Addis Ababa", "Dire Dawa", 0, "Coffee first came from Ethiopia.", "Kahawa ilitoka kwanza Ethiopia."),
    Land("706", "🇸🇴", "Somalia", "Somalia", "Mogadishu", "Kismayo", 0, "Somalia has the longest coast on the mainland of Africa.", "Somalia ina pwani ndefu zaidi katika bara la Afrika."),
    Land("728", "🇸🇸", "South Sudan", "Sudan Kusini", "Juba", "Wau", 0, "South Sudan is the newest country in the world. It began in 2011.", "Sudan Kusini ni nchi changa zaidi duniani. Ilianza mwaka 2011."),
    Land("729", "🇸🇩", "Sudan", "Sudan", "Khartoum", "Port Sudan", 0, "Sudan has more old pyramids than Egypt.", "Sudan ina piramidi nyingi za kale kuliko Misri."),
    Land("180", "🇨🇩", "DR Congo", "Kongo (DRC)", "Kinshasa", "Lubumbashi", 0, "The great Congo rainforest and the Congo River are here.", "Msitu mkubwa wa Kongo na Mto Kongo viko hapa."),
    Land("566", "🇳🇬", "Nigeria", "Nigeria", "Abuja", "Lagos", 0, "More people live in Nigeria than in any other country in Africa.", "Nigeria ina watu wengi kuliko nchi nyingine yoyote Afrika."),
    Land("710", "🇿🇦", "South Africa", "Afrika Kusini", "Pretoria", "Cape Town", 0, "South Africa has three capital cities. Pretoria is one of them.", "Afrika Kusini ina miji mikuu mitatu. Pretoria ni mmojawapo."),
    Land("818", "🇪🇬", "Egypt", "Misri", "Cairo", "Alexandria", 0, "The great pyramids were built in Egypt a very long time ago.", "Piramidi kubwa zilijengwa Misri zamani sana."),
    Land("288", "🇬🇭", "Ghana", "Ghana", "Accra", "Kumasi", 0, "Ghana grows lots of cocoa, which is used to make chocolate.", "Ghana hulima kakao nyingi, inayotumika kutengeneza chokoleti."),
    Land("504", "🇲🇦", "Morocco", "Moroko", "Rabat", "Casablanca", 0, "Part of the Sahara, the biggest hot desert in the world, is in Morocco.", "Sehemu ya Sahara, jangwa kubwa zaidi la joto duniani, iko Moroko."),
    Land("686", "🇸🇳", "Senegal", "Senegali", "Dakar", "Saint-Louis", 0, "Dakar is the city furthest west on the mainland of Africa.", "Dakar ni mji ulio magharibi zaidi katika bara la Afrika."),
    Land("894", "🇿🇲", "Zambia", "Zambia", "Lusaka", "Livingstone", 0, "The huge Victoria Falls are between Zambia and Zimbabwe.", "Maporomoko makubwa ya Victoria yako kati ya Zambia na Zimbabwe."),
    Land("716", "🇿🇼", "Zimbabwe", "Zimbabwe", "Harare", "Bulawayo", 0, "Zimbabwe is named after the old stone city of Great Zimbabwe.", "Zimbabwe imepewa jina la mji wa kale wa mawe, Great Zimbabwe."),
    Land("508", "🇲🇿", "Mozambique", "Msumbiji", "Maputo", "Beira", 0, "Mozambique has a very long coast on the Indian Ocean.", "Msumbiji ina pwani ndefu sana kwenye Bahari ya Hindi."),
    Land("450", "🇲🇬", "Madagascar", "Madagaska", "Antananarivo", "Toamasina", 0, "Madagascar is a huge island. Lemurs live in the wild only there.", "Madagaska ni kisiwa kikubwa sana. Lemur huishi porini huko tu."),
    Land("012", "🇩🇿", "Algeria", "Aljeria", "Algiers", "Oran", 0, "Algeria is the biggest country in Africa.", "Aljeria ni nchi kubwa zaidi Afrika."),
    Land("024", "🇦🇴", "Angola", "Angola", "Luanda", "Huambo", 0, "In Angola, most people speak Portuguese.", "Nchini Angola, watu wengi huzungumza Kireno."),
    Land("516", "🇳🇦", "Namibia", "Namibia", "Windhoek", "Swakopmund", 0, "The Namib Desert has giant red sand dunes beside the sea.", "Jangwa la Namib lina vilima vikubwa vya mchanga mwekundu kando ya bahari."),
    Land("072", "🇧🇼", "Botswana", "Botswana", "Gaborone", "Maun", 0, "In Botswana, the Okavango River spreads out and ends in the desert.", "Nchini Botswana, Mto Okavango hutawanyika na kuishia jangwani."),
    Land("120", "🇨🇲", "Cameroon", "Kameruni", "Yaoundé", "Douala", 0, "Cameroon's football team is called the Indomitable Lions.", "Timu ya mpira ya Kameruni huitwa Simba Wasioshindika."),
    Land("454", "🇲🇼", "Malawi", "Malawi", "Lilongwe", "Blantyre", 0, "Lake Malawi has more kinds of fish than any other lake.", "Ziwa Malawi lina aina nyingi za samaki kuliko ziwa lingine lolote."),
    Land("826", "🇬🇧", "United Kingdom", "Uingereza", "London", "Edinburgh", 1, "English, the language of this app, comes from here.", "Kiingereza, lugha ya programu hii, kinatoka hapa."),
    Land("250", "🇫🇷", "France", "Ufaransa", "Paris", "Marseille", 1, "The Eiffel Tower is in Paris.", "Mnara wa Eiffel uko Paris."),
    Land("276", "🇩🇪", "Germany", "Ujerumani", "Berlin", "Munich", 1, "Many famous cars, like BMW and Mercedes, are made in Germany.", "Magari mengi maarufu, kama BMW na Mercedes, hutengenezwa Ujerumani."),
    Land("380", "🇮🇹", "Italy", "Italia", "Rome", "Venice", 1, "Pizza comes from Italy, and the country is shaped like a boot.", "Piza inatoka Italia, na nchi hii ina umbo la buti."),
    Land("724", "🇪🇸", "Spain", "Hispania", "Madrid", "Barcelona", 1, "Spain is famous for football and for flamenco dancing.", "Hispania ni maarufu kwa mpira wa miguu na ngoma ya flamenco."),
    Land("620", "🇵🇹", "Portugal", "Ureno", "Lisbon", "Porto", 1, "Portugal is at the western edge of Europe, beside the Atlantic Ocean.", "Ureno iko ukingoni mwa magharibi mwa Ulaya, kando ya Bahari ya Atlantiki."),
    Land("528", "🇳🇱", "Netherlands", "Uholanzi", "Amsterdam", "Rotterdam", 1, "The Netherlands is famous for windmills, tulips and bicycles.", "Uholanzi ni maarufu kwa vinu vya upepo, maua ya tulipu na baiskeli."),
    Land("752", "🇸🇪", "Sweden", "Uswidi", "Stockholm", "Gothenburg", 1, "In the far north of Sweden, the summer sun shines at midnight.", "Kaskazini kabisa mwa Uswidi, jua la kiangazi huwaka usiku wa manane."),
    Land("578", "🇳🇴", "Norway", "Norwei", "Oslo", "Bergen", 1, "Norway has deep sea valleys called fjords.", "Norwei ina mabonde marefu ya bahari yaitwayo fjord."),
    Land("300", "🇬🇷", "Greece", "Ugiriki", "Athens", "Thessaloniki", 1, "The Olympic Games began in Greece long ago.", "Michezo ya Olimpiki ilianza Ugiriki zamani."),
    Land("643", "🇷🇺", "Russia", "Urusi", "Moscow", "Saint Petersburg", 1, "Russia is the biggest country in the world. It stretches across Europe and Asia.", "Urusi ni nchi kubwa zaidi duniani. Inaenea Ulaya na Asia."),
    Land("792", "🇹🇷", "Turkey", "Uturuki", "Ankara", "Istanbul", 2, "Istanbul is a city that sits on two continents, Europe and Asia.", "Istanbul ni mji ulio katika mabara mawili, Ulaya na Asia."),
    Land("156", "🇨🇳", "China", "China", "Beijing", "Shanghai", 2, "The Great Wall of China is thousands of kilometres long. Giant pandas live in China.", "Ukuta Mkuu wa China una urefu wa maelfu ya kilomita. Panda wakubwa huishi China."),
    Land("356", "🇮🇳", "India", "India", "New Delhi", "Mumbai", 2, "More people live in India than in any other country.", "India ina watu wengi kuliko nchi nyingine yoyote."),
    Land("392", "🇯🇵", "Japan", "Japani", "Tokyo", "Osaka", 2, "Japan is made of many islands and has very fast bullet trains.", "Japani imeundwa na visiwa vingi na ina treni za kasi sana."),
    Land("410", "🇰🇷", "South Korea", "Korea Kusini", "Seoul", "Busan", 2, "Many phones and televisions are made in South Korea.", "Simu na televisheni nyingi hutengenezwa Korea Kusini."),
    Land("682", "🇸🇦", "Saudi Arabia", "Saudi Arabia", "Riyadh", "Jeddah", 2, "Most of Saudi Arabia is desert.", "Sehemu kubwa ya Saudi Arabia ni jangwa."),
    Land("784", "🇦🇪", "United Arab Emirates", "Falme za Kiarabu", "Abu Dhabi", "Dubai", 2, "The Burj Khalifa in Dubai is the tallest building in the world.", "Burj Khalifa huko Dubai ndilo jengo refu zaidi duniani."),
    Land("586", "🇵🇰", "Pakistan", "Pakistani", "Islamabad", "Karachi", 2, "K2, the second highest mountain in the world, stands on the edge of Pakistan.", "K2, mlima wa pili kwa urefu duniani, uko mpakani mwa Pakistani."),
    Land("764", "🇹🇭", "Thailand", "Tailandi", "Bangkok", "Chiang Mai", 2, "Thailand is known for elephants and tasty, spicy food.", "Tailandi inajulikana kwa tembo na chakula kitamu chenye viungo."),
    Land("360", "🇮🇩", "Indonesia", "Indonesia", "Jakarta", "Surabaya", 2, "Indonesia is made of more than seventeen thousand islands.", "Indonesia imeundwa na visiwa zaidi ya elfu kumi na saba."),
    Land("840", "🇺🇸", "United States", "Marekani", "Washington, D.C.", "New York", 3, "The United States has fifty states.", "Marekani ina majimbo hamsini."),
    Land("124", "🇨🇦", "Canada", "Kanada", "Ottawa", "Toronto", 3, "Canada is the second biggest country in the world. Its flag has a maple leaf.", "Kanada ni nchi ya pili kwa ukubwa duniani. Bendera yake ina jani la mti wa mepo."),
    Land("484", "🇲🇽", "Mexico", "Meksiko", "Mexico City", "Guadalajara", 3, "Maize and chocolate first came from Mexico and its neighbours.", "Mahindi na chokoleti vilitoka kwanza Meksiko na majirani zake."),
    Land("388", "🇯🇲", "Jamaica", "Jamaika", "Kingston", "Montego Bay", 3, "Jamaica is an island famous for reggae music and very fast sprinters.", "Jamaika ni kisiwa maarufu kwa muziki wa rege na wakimbiaji wa kasi sana."),
    Land("076", "🇧🇷", "Brazil", "Brazili", "Brasília", "Rio de Janeiro", 4, "Most of the Amazon, the biggest rainforest in the world, is in Brazil.", "Sehemu kubwa ya Amazon, msitu mkubwa zaidi wa mvua duniani, iko Brazili."),
    Land("032", "🇦🇷", "Argentina", "Ajentina", "Buenos Aires", "Córdoba", 4, "Argentina loves football and a dance called the tango.", "Ajentina inapenda mpira wa miguu na ngoma iitwayo tango."),
    Land("170", "🇨🇴", "Colombia", "Kolombia", "Bogotá", "Medellín", 4, "Colombia grows coffee and beautiful flowers.", "Kolombia hulima kahawa na maua mazuri."),
    Land("604", "🇵🇪", "Peru", "Peru", "Lima", "Cusco", 4, "The old mountain city of Machu Picchu is in Peru.", "Mji wa kale wa milimani, Machu Picchu, uko Peru."),
    Land("036", "🇦🇺", "Australia", "Australia", "Canberra", "Sydney", 5, "Kangaroos and koalas live in Australia.", "Kangaruu na koala huishi Australia."),
    Land("554", "🇳🇿", "New Zealand", "Nyuzilandi", "Wellington", "Auckland", 5, "The kiwi, a bird that cannot fly, lives in New Zealand.", "Kiwi, ndege asiyeweza kuruka, huishi Nyuzilandi."),
)

/** The groups a child can explore. */
private val scopes: List<Pair<Pair<String, String>, (Land) -> Boolean>> = listOf(
    ("🦁 East Africa" to "🦁 Afrika Mashariki") to { l: Land -> l.id in eastAfrica },
    ("🌍 Africa" to "🌍 Afrika") to { l: Land -> l.cont == 0 },
    ("🏰 Europe" to "🏰 Ulaya") to { l: Land -> l.cont == 1 },
    ("🐼 Asia and Oceania" to "🐼 Asia na Oshenia") to { l: Land -> l.cont == 2 || l.cont == 5 },
    ("🗽 The Americas" to "🗽 Amerika") to { l: Land -> l.cont == 3 || l.cont == 4 },
    ("🌐 Whole world" to "🌐 Dunia nzima") to { _: Land -> true },
)

// ---------------------------------------------------------------- The map

class GeoShape(val id: String, val rings: List<FloatArray>) {
    /** west, south, east, north */
    val box: FloatArray = floatArrayOf(180f, 90f, -180f, -90f).also { b ->
        for (r in rings) for (i in r.indices step 2) {
            b[0] = min(b[0], r[i]); b[2] = max(b[2], r[i]); b[1] = min(b[1], r[i + 1]); b[3] = max(b[3], r[i + 1])
        }
    }

    fun contains(lon: Float, lat: Float): Boolean {
        if (lon < box[0] || lon > box[2] || lat < box[1] || lat > box[3]) return false
        for (r in rings) {
            var inside = false
            val n = r.size / 2
            var j = n - 1
            for (i in 0 until n) {
                val xi = r[i * 2]; val yi = r[i * 2 + 1]; val xj = r[j * 2]; val yj = r[j * 2 + 1]
                if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) inside = !inside
                j = i
            }
            if (inside) return true
        }
        return false
    }
}

/** Country outlines from Natural Earth (public domain), kept inside the app so maps work offline. */
object GeoMap {
    @Volatile private var shapes: List<GeoShape>? = null

    fun load(ctx: Context): List<GeoShape> {
        shapes?.let { return it }
        val out = mutableListOf<GeoShape>()
        try {
            ctx.assets.open("geo/world.txt").bufferedReader().useLines { lines ->
                for (line in lines) {
                    val parts = line.split("|")
                    if (parts.size < 3) continue
                    val rings = parts[2].split(";").mapNotNull { ring ->
                        val v = ring.trim().split(" ").mapNotNull { it.toIntOrNull() }
                        if (v.size < 8) null else FloatArray(v.size) { v[it] / 10f }
                    }
                    if (rings.isNotEmpty()) out += GeoShape(parts[0], rings)
                }
            }
        } catch (e: Exception) { }
        shapes = out
        return out
    }
}

/** Turns places on the globe into places on the screen for one part of the world. */
private class GeoView(val focus: FloatArray, val w: Float, val h: Float) {
    private val k = cos(Math.toRadians(((focus[1] + focus[3]) / 2f).toDouble())).toFloat()
    private val sc = min(w / ((focus[2] - focus[0]) * k), h / (focus[3] - focus[1]))
    private val ox = (w - (focus[2] - focus[0]) * k * sc) / 2f
    private val oy = (h - (focus[3] - focus[1]) * sc) / 2f
    fun x(lon: Float) = ox + (lon - focus[0]) * k * sc
    fun y(lat: Float) = oy + (focus[3] - lat) * sc
    fun lon(x: Float) = (x - ox) / (k * sc) + focus[0]
    fun lat(y: Float) = focus[3] - (y - oy) / sc
    fun sees(s: GeoShape): Boolean = x(s.box[2]) > 0f && x(s.box[0]) < w && y(s.box[1]) > 0f && y(s.box[3]) < h
    fun path(s: GeoShape): Path = Path().apply {
        for (r in s.rings) {
            moveTo(x(r[0]), y(r[1]))
            for (i in 2 until r.size step 2) lineTo(x(r[i]), y(r[i + 1]))
            close()
        }
    }
}

/** A map of one part of the world, with one country lit up. Small countries get a pulsing ring so they can be found. */
@Composable
fun WorldMap(focus: FloatArray, highlight: String?, modifier: Modifier = Modifier, onTap: ((String) -> Unit)? = null) {
    val ctx = LocalContext.current
    val shapes = remember { GeoMap.load(ctx.applicationContext) }
    val pulse by rememberInfiniteTransition(label = "pin").animateFloat(0f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Restart), label = "pin")
    val tap by rememberUpdatedState(onTap)
    val land = Color(0xFFBFE39B)
    val hot = Color(0xFFFF7A33)
    val hotEdge = Color(0xFFD9480F)
    BoxWithConstraints(modifier.shadow(5.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Color(0xFFBDE6FF))) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val view = remember(w, h, focus[0], focus[1], focus[2], focus[3]) { GeoView(focus, w, h) }
        val paths = remember(view) { shapes.filter { view.sees(it) }.map { it to view.path(it) } }
        Canvas(Modifier.fillMaxSize().pointerInput(view) {
            detectTapGestures { p ->
                val lon = view.lon(p.x)
                val lat = view.lat(p.y)
                shapes.firstOrNull { it.id.isNotEmpty() && it.contains(lon, lat) }?.let { tap?.invoke(it.id) }
            }
        }) {
            for ((s, path) in paths) if (s.id != highlight) {
                drawPath(path, land)
                drawPath(path, Color.White, style = Stroke(2f))
            }
            for ((s, path) in paths) if (s.id == highlight) {
                drawPath(path, hot)
                drawPath(path, hotEdge, style = Stroke(4f))
                val span = max(view.x(s.box[2]) - view.x(s.box[0]), view.y(s.box[1]) - view.y(s.box[3]))
                if (span < size.minDimension * 0.14f) {
                    val c = Offset(view.x((s.box[0] + s.box[2]) / 2f), view.y((s.box[1] + s.box[3]) / 2f))
                    drawCircle(hotEdge.copy(alpha = 1f - pulse), radius = size.minDimension * (0.05f + 0.09f * pulse), center = c, style = Stroke(6f))
                    drawCircle(hotEdge, radius = size.minDimension * 0.05f, center = c, style = Stroke(4f))
                }
            }
        }
    }
}

private fun boxFor(land: Land, scope: Int): FloatArray = if (scope == 0) eastAfricaBox else continentBox[land.cont]

// ---------------------------------------------------------------- Screens

@Composable
fun GeoScreen(app: TalkTownState, back: () -> Unit) {
    var scope by remember { mutableIntStateOf(0) }
    var mode by remember { mutableIntStateOf(0) }   // 0 menu, 1 explore, 2 flags, 3 capitals, 4 map, 5 mix
    val pool = remember(scope) { lands.filter(scopes[scope].second) }
    when (mode) {
        1 -> { GeoExplore(app, pool, scope) { mode = 0 }; return }
        2, 3, 4, 5 -> { GeoQuiz(app, pool, scope, mode) { mode = 0 }; return }
    }
    SkyBackground(top = Color(0xFF9BE7D8), bottom = Color(0xFFF1FFFB)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("World Explorer", "Mvumbuzi wa Dunia"), "🌍", back, app.progress.stars)
            Column(Modifier.padding(16.dp)) {
                Kiko(tr("Let's travel the world! Where shall we go?", "Tusafiri duniani! Twende wapi?"))
                Spacer(Modifier.height(12.dp))
                Text(tr("1. Pick a part of the world", "1. Chagua sehemu ya dunia"), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Palette.Ink)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    scopes.forEachIndexed { i, (label, _) -> FilterChip(scope == i, { scope = i }, { Text(tr(label.first, label.second)) }) }
                }
                Text(tr("${pool.size} countries", "Nchi ${pool.size}"), fontSize = 14.sp, color = Palette.Ink.copy(alpha = 0.7f))
                Spacer(Modifier.height(12.dp))
                Text(tr("2. Pick what to do", "2. Chagua cha kufanya"), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Palette.Ink)
                listOf(
                    Triple(1, tr("🗺️ Explore the countries", "🗺️ Vumbua nchi"), Palette.Teal),
                    Triple(2, tr("🏳️ Flag game", "🏳️ Mchezo wa bendera"), Palette.Berry),
                    Triple(3, tr("🏛️ Capital cities game", "🏛️ Mchezo wa miji mikuu"), Palette.Grape),
                    Triple(4, tr("📍 Find it on the map", "📍 Itafute kwenye ramani"), Palette.Orange),
                    Triple(5, tr("🎲 Mix them all", "🎲 Changanya yote"), Palette.Grass),
                ).forEach { (m, label, color) ->
                    FunButton(label, color, Modifier.fillMaxWidth().padding(vertical = 5.dp), fontSize = 19) { mode = m }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

@Composable
private fun GeoExplore(app: TalkTownState, pool: List<Land>, scope: Int, back: () -> Unit) {
    val lang = AppLang.lang
    var idx by remember(pool) { mutableIntStateOf(0) }
    val land = pool[idx.coerceIn(pool.indices)]
    fun tell() = app.say(
        tr("${land.en}. The capital city is ${land.capital}. Another city is ${land.city}. It is in ${continents[land.cont].first}. ${land.factEn}",
            "${land.sw}. Mji mkuu ni ${land.capital}. Mji mwingine ni ${land.city}. Iko ${continents[land.cont].second}. ${land.factSw}"), lang)
    LaunchedEffect(land.id) { delay(350); tell() }
    SkyBackground(top = Color(0xFF9BE7D8), bottom = Color(0xFFF1FFFB)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Explore", "Vumbua"), "🗺️", back, app.progress.stars)
            Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // Tapping another country on the map jumps to it, if it is one we know.
                WorldMap(boxFor(land, scope), land.id, Modifier.fillMaxWidth().height(250.dp)) { id ->
                    val i = pool.indexOfFirst { it.id == id }
                    if (i >= 0) idx = i
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(land.flag, fontSize = 64.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(land.name, fontSize = 28.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                        Text("${idx + 1} / ${pool.size}", fontSize = 13.sp, color = Palette.Ink.copy(alpha = 0.6f))
                    }
                }
                Spacer(Modifier.height(6.dp))
                WhiteCard(Modifier.fillMaxWidth()) {
                    Text(tr("🏛️ Capital city: ", "🏛️ Mji mkuu: ") + land.capital, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
                    Text(tr("🏙️ Another city: ", "🏙️ Mji mwingine: ") + land.city, fontSize = 17.sp, color = Palette.Ink)
                    Text(tr("🌍 Continent: ", "🌍 Bara: ") + continentName(land.cont), fontSize = 17.sp, color = Palette.Ink)
                    Spacer(Modifier.height(6.dp))
                    Text("💡 " + land.fact, fontSize = 17.sp, color = Palette.Grape, fontWeight = FontWeight.Bold)
                    if (land.id == "404") {
                        Spacer(Modifier.height(8.dp))
                        Text(tr("More cities in Kenya: Kisumu, Nakuru and Eldoret.", "Miji mingine Kenya: Kisumu, Nakuru na Eldoret."), fontSize = 15.sp, color = Palette.Ink)
                        Text(tr("Neighbours: Tanzania, Uganda, South Sudan, Ethiopia and Somalia.", "Majirani: Tanzania, Uganda, Sudan Kusini, Ethiopia na Somalia."), fontSize = 15.sp, color = Palette.Ink)
                        Text(tr("The flag: black for the people, red for the struggle for freedom, green for the land, white for peace, and a shield with two spears to defend that freedom.",
                            "Bendera: nyeusi kwa watu, nyekundu kwa mapambano ya uhuru, kijani kwa ardhi, nyeupe kwa amani, na ngao na mikuki miwili ya kulinda uhuru huo."), fontSize = 15.sp, color = Palette.Ink)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FunButton("◀", Palette.Sea, Modifier.weight(1f), enabled = idx > 0) { idx -= 1 }
                    FunButton("🔊", Palette.Orange, Modifier.weight(1f)) { tell() }
                    FunButton("▶", Palette.Grass, Modifier.weight(1f), enabled = idx < pool.size - 1) { idx += 1 }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

/** kind: 1 flag to name, 2 name to flag, 3 capital, 4 map, 5 continent. */
private class GeoQ(val kind: Int, val land: Land, val options: List<String>, val answer: Int, val labels: List<List<String>>)

private fun makeGeoQ(kind: Int, land: Land, pool: List<Land>): GeoQ {
    if (kind == 5) {
        val picks = (listOf(land.cont) + continents.indices.filter { it != land.cont }.shuffled().take(3)).shuffled()
        return GeoQ(kind, land, picks.map { continentName(it) }, picks.indexOf(land.cont),
            picks.map { listOf(continents[it].first.lowercase(), continents[it].second.lowercase()) })
    }
    // Wrong answers come from the same part of the world first, so the choice is a fair one.
    val others = (pool.filter { it.id != land.id }.shuffled() + lands.filter { it.id != land.id }.shuffled()).distinctBy { it.id }
        .filter { kind != 3 || it.capital != land.capital }.take(3)
    val picks = (others + land).shuffled()
    return GeoQ(
        kind, land,
        picks.map { when (kind) { 2 -> it.flag; 3 -> it.capital; else -> it.name } },
        picks.indexOf(land),
        picks.map { when (kind) { 2 -> emptyList<String>(); 3 -> listOf(it.capital.lowercase()); else -> listOf(it.en.lowercase(), it.sw.lowercase()) } },
    )
}

@Composable
private fun GeoQuiz(app: TalkTownState, pool: List<Land>, scope: Int, mode: Int, back: () -> Unit) {
    val lang = AppLang.lang
    val rounds = 8
    var game by remember { mutableIntStateOf(0) }
    val order = remember(game, pool) { pool.shuffled() }
    var qn by remember(game) { mutableIntStateOf(0) }
    var correct by remember(game) { mutableIntStateOf(0) }
    var picked by remember(game, qn) { mutableIntStateOf(-1) }
    val ear = remember { AnswerEar(app) }
    val cel = rememberCelebration()
    DisposableEffect(Unit) { onDispose { ear.stop() } }
    val finished = qn >= rounds
    val q = remember(game, qn) {
        val land = order[qn % order.size]
        val kind = when (mode) { 2 -> if (qn % 2 == 0) 1 else 2; 3 -> 3; 4 -> 4; else -> listOf(1, 2, 3, 4, 5).random() }
        makeGeoQ(kind, land, pool)
    }
    val prompt = when (q.kind) {
        1 -> tr("Which country has this flag?", "Bendera hii ni ya nchi gani?")
        2 -> tr("Tap the flag of ${q.land.en}.", "Gusa bendera ya ${q.land.sw}.")
        3 -> tr("What is the capital city of ${q.land.en}?", "Mji mkuu wa ${q.land.sw} ni upi?")
        4 -> tr("Which country is orange on the map?", "Nchi ipi ina rangi ya chungwa kwenye ramani?")
        else -> tr("Which continent is ${q.land.en} in?", "${q.land.sw} iko bara gani?")
    }
    val choose: (Int) -> Unit = { i ->
        if (picked < 0 && !finished && i in q.options.indices) {
            picked = i
            val right = i == q.answer
            if (right) correct++
            val teach = when (q.kind) {
                1, 2 -> tr("This is the flag of ${q.land.en}.", "Hii ni bendera ya ${q.land.sw}.")
                3 -> tr("The capital of ${q.land.en} is ${q.land.capital}.", "Mji mkuu wa ${q.land.sw} ni ${q.land.capital}.")
                4 -> tr("That country is ${q.land.en}.", "Nchi hiyo ni ${q.land.sw}.")
                else -> tr("${q.land.en} is in ${continents[q.land.cont].first}.", "${q.land.sw} iko ${continents[q.land.cont].second}.")
            }
            ear.say((if (right) Grader.praise(lang) else Grader.tryAgain(lang)) + " " + teach, lang) { qn++ }
        }
    }
    LaunchedEffect(game, qn) {
        if (finished) {
            val pct = correct * 100 / rounds
            app.progress.addStars(correct)
            app.progress.recordQuiz(pct)
            if (pct >= 60) cel.fire()
            ear.say(tr("You got $correct out of $rounds. ", "Umepata $correct kati ya $rounds. ") + if (pct >= 60) Grader.praise(lang) else tr("Let's explore and try again.", "Tuvumbue kisha tujaribu tena."), lang) { }
        } else {
            delay(300)
            if (q.kind == 2) ear.say(prompt, lang) { } else ear.ask(prompt, lang, q.labels) { choose(it) }
        }
    }
    SkyBackground(top = Color(0xFF9BE7D8), bottom = Color(0xFFF1FFFB)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("World Explorer", "Mvumbuzi wa Dunia"), "🌍", back, app.progress.stars)
            Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (finished) {
                    Text("🏆", fontSize = 90.sp)
                    Text("$correct / $rounds", fontSize = 46.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                    StarsEarned(when { correct >= 7 -> 3; correct >= 5 -> 2; correct >= 1 -> 1; else -> 0 }, size = 44)
                    Spacer(Modifier.height(16.dp))
                    FunButton(tr("🔁 Play again", "🔁 Cheza tena"), Palette.Grass, Modifier.fillMaxWidth()) { game++ }
                    Spacer(Modifier.height(10.dp))
                    FunButton(tr("🌍 Back to the world", "🌍 Rudi duniani"), Palette.Teal, Modifier.fillMaxWidth(), onClick = back)
                } else {
                    Text(tr("Question ${qn + 1} of $rounds", "Swali ${qn + 1} kati ya $rounds") + "   ✔️ $correct", fontWeight = FontWeight.Bold, color = Palette.Ink)
                    Spacer(Modifier.height(8.dp))
                    when (q.kind) {
                        1 -> Text(q.land.flag, fontSize = 120.sp)
                        4 -> WorldMap(boxFor(q.land, scope), q.land.id, Modifier.fillMaxWidth().height(260.dp))
                        2 -> Text(q.land.name, fontSize = 34.sp, fontWeight = FontWeight.Black, color = Palette.Ink, textAlign = TextAlign.Center)
                        else -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(q.land.flag, fontSize = 64.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(q.land.name, fontSize = 30.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(prompt, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        Text("🔊", fontSize = 26.sp, modifier = Modifier.clip(RoundedCornerShape(50)).clickable { if (picked < 0) ear.say(prompt, lang) { } }.padding(8.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    q.options.indices.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { i ->
                                val state = when { picked < 0 -> 0; i == q.answer -> 1; i == picked -> 2; else -> 0 }
                                OptionTile(q.options[i], state, q.kind == 2, Modifier.weight(1f).padding(vertical = 5.dp)) { choose(i) }
                            }
                        }
                    }
                    if (ear.micOn && picked < 0 && q.kind != 2) {
                        Spacer(Modifier.height(6.dp))
                        TurnIndicator(app, ear.talker.phase, lang)
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
        CelebrationLayer(cel)
    }
}
