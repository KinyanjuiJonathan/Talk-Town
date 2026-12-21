package com.talktown.app

import java.util.Calendar

/** Open questions Kiko can ask about anything, each with an example answer and sometimes a follow-up. */
object FreeTalk {
    // question | example answer | follow-up question | example answer
    private const val EN = """
What is your favourite game?|My favourite game is football.|Who do you play it with?|I play with my friends.
What did you eat today?|I ate rice and beans.|Was it yummy?|Yes, it was very yummy.
What is your best friend's name?|My best friend is called Amani.|What do you like to do together?|We like to play together.
What do you want to be when you grow up?|I want to be a doctor.|Why?|Because I want to help people.
What makes you laugh?|Funny stories make me laugh.
What is your favourite animal?|My favourite animal is the lion.|What does it look like?|It is big and brown.
Where do you like to go at the weekend?|I like to go to the park.|Who goes with you?|I go with my family.
What can you see around you right now?|I can see a table and a chair.
What is your favourite song?|I like the alphabet song.|Can you sing a little bit for me?|La la la!
If you could fly like me, where would you go?|I would fly to the sea.|What would you do there?|I would swim and play.
What do you like to do when it rains?|I like to read stories inside.
Who cooks the food at your home?|My mum cooks the food.|What is the yummiest thing they cook?|Chapati is the yummiest.
What is the best thing about school?|The best thing is playing with my friends.
What did you dream about last night?|I dreamt about a big bird.
What is your favourite fruit?|My favourite fruit is mango.|What colour is it?|It is yellow.
Do you have a pet, or would you like one?|I would like a puppy.|What would you call it?|I would call it Simba.
What do you do to help at home?|I help to wash the plates.
What is your favourite story?|My favourite story is about a brave zebra.
What would you buy at the market?|I would buy bananas and bread.
What do you like to draw?|I like to draw houses and trees.
How do you get to school?|I walk to school.|Is it far or near?|It is near.
What is your favourite day of the week?|My favourite day is Saturday.|Why do you like it?|Because I can play all day.
What is something you are really good at?|I am good at running.
What makes a good friend?|A good friend is kind and shares.
What did you do this morning?|I brushed my teeth and had breakfast.
What is the weather like today?|It is sunny today.|Do you like that weather?|Yes, I like sunny days.
What is the funniest animal?|The monkey is the funniest.|Why is it funny?|Because it jumps and makes faces.
What would you like to learn next?|I would like to learn to swim.
"""
    private const val SW = """
Unapenda mchezo gani zaidi?|Ninapenda mchezo wa mpira.|Unacheza na nani?|Ninacheza na marafiki zangu.
Umekula nini leo?|Nimekula wali na maharagwe.|Kilikuwa kitamu?|Ndiyo, kilikuwa kitamu sana.
Rafiki yako mpendwa anaitwa nani?|Rafiki yangu anaitwa Amani.|Mnapenda kufanya nini pamoja?|Tunapenda kucheza pamoja.
Ukikua unataka kuwa nani?|Ninataka kuwa daktari.|Kwa nini?|Kwa sababu ninataka kusaidia watu.
Nini kinakuchekesha?|Hadithi za kuchekesha zinanichekesha.
Unampenda mnyama gani?|Ninampenda simba.|Anafananaje?|Ni mkubwa na wa kahawia.
Unapenda kwenda wapi mwishoni mwa wiki?|Ninapenda kwenda bustanini.|Unaenda na nani?|Ninaenda na familia yangu.
Unaona nini karibu nawe sasa?|Ninaona meza na kiti.
Unapenda wimbo gani?|Ninapenda wimbo wa alfabeti.|Unaweza kuniimbia kidogo?|La la la!
Kama ungeweza kuruka kama mimi, ungeenda wapi?|Ningeenda baharini.|Ungefanya nini huko?|Ningeogelea na kucheza.
Unapenda kufanya nini mvua ikinyesha?|Ninapenda kusoma hadithi ndani.
Nani hupika chakula nyumbani kwenu?|Mama hupika chakula.|Chakula gani ni kitamu zaidi?|Chapati ni tamu zaidi.
Nini kizuri zaidi shuleni?|Kucheza na marafiki zangu.
Uliota nini jana usiku?|Niliota ndege mkubwa.
Unapenda tunda gani zaidi?|Ninapenda embe zaidi.|Lina rangi gani?|Lina rangi ya manjano.
Una mnyama wa kufuga, au ungependa kuwa naye?|Ningependa mtoto wa mbwa.|Ungemwita nani?|Ningemwita Simba.
Unasaidia kufanya nini nyumbani?|Ninasaidia kuosha vyombo.
Unapenda hadithi gani zaidi?|Ninapenda hadithi ya punda milia jasiri.
Ungenunua nini sokoni?|Ningenunua ndizi na mkate.
Unapenda kuchora nini?|Ninapenda kuchora nyumba na miti.
Unafikaje shuleni?|Ninatembea kwenda shuleni.|Ni mbali au karibu?|Ni karibu.
Unapenda siku gani ya wiki?|Ninapenda Jumamosi.|Kwa nini unaipenda?|Kwa sababu ninacheza siku nzima.
Unaweza kufanya nini vizuri sana?|Ninaweza kukimbia vizuri.
Rafiki mzuri ni yupi?|Rafiki mzuri ni mpole na hugawana.
Ulifanya nini leo asubuhi?|Nilipiga mswaki na kunywa chai.
Hali ya hewa ikoje leo?|Leo kuna jua.|Unaipenda hali hiyo?|Ndiyo, ninapenda siku za jua.
Mnyama gani anachekesha zaidi?|Tumbili anachekesha zaidi.|Kwa nini anachekesha?|Kwa sababu anaruka na kufanya vituko.
Ungependa kujifunza nini tena?|Ningependa kujifunza kuogelea.
"""

    /** Question groups in a fresh random order. Each group is a question and, sometimes, its follow-up. */
    fun groups(lang: Lang): List<List<Turn>> {
        val rows = (if (lang == Lang.SW) SW else EN).lines().map { it.trim() }.filter { it.isNotEmpty() }.map { it.split("|") }
        val models = rows.map { it[1] }
        fun turn(ask: String, model: String) = Turn(ask, emptyList(), model, models.filter { it != model }.shuffled().take(2))
        return rows.shuffled().map { r ->
            if (r.size >= 4) listOf(turn(r[0], r[1]), turn(r[2], r[3])) else listOf(turn(r[0], r[1]))
        }
    }

    // ------------------------------------------------------------ The child asks Kiko

    private val enDays = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
    private val swDays = listOf("Jumapili", "Jumatatu", "Jumanne", "Jumatano", "Alhamisi", "Ijumaa", "Jumamosi")
    private val enJokes = listOf(
        "Why did the banana go to the doctor? Because it wasn't peeling well!",
        "What do you call a sleeping bull? A bulldozer!",
        "Why can't a bicycle stand up by itself? Because it is two-tyred!",
        "What do elephants take on holiday? Their trunks!",
    )
    private val swRiddles = listOf(
        "Kitendawili! Nyumba yangu haina mlango. Jibu ni: yai!",
        "Kitendawili! Kuku wangu ametaga mibani. Jibu ni: nanasi!",
    )
    private val enNum = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty")
    private val swNum = listOf("sifuri", "moja", "mbili", "tatu", "nne", "tano", "sita", "saba", "nane", "tisa", "kumi")

    private fun num(s: String): Int? = s.toIntOrNull() ?: enNum.indexOf(s).takeIf { it >= 0 } ?: swNum.indexOf(s).takeIf { it >= 0 }

    private fun sum(text: String, lang: Lang): String? {
        val m = Regex("([a-z0-9]+) (plus|add|and|minus|take away|times|jumlisha|kutoa|ukitoa|mara) ([a-z0-9]+)").find(text) ?: return null
        val a = num(m.groupValues[1]) ?: return null
        val b = num(m.groupValues[3]) ?: return null
        val op = m.groupValues[2]
        val r = when (op) {
            "plus", "add", "and", "jumlisha" -> a + b
            "minus", "take away", "kutoa", "ukitoa" -> a - b
            else -> a * b
        }
        if (r !in 0..100) return null
        val w = { n: Int -> Coach.numWord(n, lang) }
        return if (lang == Lang.SW) "${w(a)} $op ${w(b)} ni ${w(r)}." else "${w(a)} $op ${w(b)} is ${w(r)}."
    }

    private fun wordIn(text: String, lang: Lang): Word? = Words.all
        .filter { (" $text ").contains(" " + Grader.normalize(it.text(lang)) + " ") || (lang == Lang.EN && (" $text ").contains(" " + it.en + " ")) }
        .maxByOrNull { it.text(lang).length }

    fun isBye(heard: List<String>): Boolean {
        val h = " " + Grader.normalize(heard.firstOrNull() ?: "") + " "
        return listOf(" bye ", " goodbye ", " see you ", " i am done ", " i'm done ", " kwaheri ", " kwa heri ", " nimemaliza ", " tuonane ").any { h.contains(it) }
    }

    /** If the child asked Kiko something, this is Kiko's answer; otherwise null. */
    fun answerFor(heard: List<String>, lang: Lang, free: Boolean): String? {
        val text = Grader.normalize(heard.firstOrNull() ?: return null)
        val q = " $text "
        fun has(vararg parts: String) = parts.any { q.contains(it) }
        val day = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1
        if (lang == Lang.SW) {
            val asks = has(" nini ", " gani ", " wapi ", " nani ", " lini ", " ngapi ", " mingapi ", " je ", " kwa nini ", " unaweza ", " una ")
            return when {
                has(" jina lako ", " unaitwa nani ", " wewe ni nani ") -> "Naitwa Kiko! Mimi ni kasuku ninayependa kuongea."
                has(" una miaka mingapi ", " miaka mingapi ") -> "Nina miaka mitano. Kwa kasuku, mimi ni mkubwa!"
                has(" unaishi wapi ", " unakaa wapi ") -> "Ninaishi kwenye mwembe mkubwa hapa Talk Town."
                has(" unapenda kula ", " unakula nini ", " chakula gani ") -> "Ninapenda maembe na mbegu za alizeti!"
                has(" unapenda rangi ", " rangi gani ") && has(" unapenda ", " wewe ") -> "Ninapenda kijani, kama manyoya yangu!"
                has(" unaweza kuruka ") -> "Ndiyo! Ninaruka juu ya Talk Town kila asubuhi."
                has(" habari yako ", " hujambo ", " u hali gani ", " habari gani ") -> "Nzuri sana, asante! Kuongea nawe kunanifurahisha."
                has(" leo ni siku gani ", " siku gani leo ") -> "Leo ni ${swDays[day]}."
                has(" kitendawili ", " nichekeshe ", " kichekesho ", " utani ") -> swRiddles.random()
                has(" jumlisha ", " kutoa ", " ukitoa ", " mara ") && sum(text, lang) != null -> sum(text, lang)
                has(" kwa kiingereza ") -> wordIn(text, lang)?.let { "${it.sw} kwa Kiingereza ni ${it.text(Lang.EN)}." }
                has(" ni nini ", " maana ya ") -> animalFact(text) ?: wordIn(text, lang)?.let { "${it.emoji} ${it.sw}. ${it.exSw}" }
                has(" hulia ", " analia ", " sauti ", " mtoto wa ") -> animalFact(text)
                else -> null
            } ?: if (free && asks) "Swali zuri sana! Bado sijui jibu lake. Tumuulize mtu mzima pamoja." else null
        }
        val asks = Regex("^(what|why|how|who|where|when|which|can you|do you|are you|is it|is the|does|did you|will you|tell me)\\b").containsMatchIn(text)
        return when {
            has(" your name ", " who are you ") -> "My name is Kiko! I'm a parrot who loves to talk."
            has(" how old are you ") -> "I'm five years old. That's quite grown-up for a parrot!"
            has(" where do you live ") -> "I live in a big mango tree in Talk Town."
            has(" what do you eat ", " you like to eat ", " your favourite food ", " your favorite food ") -> "I love mangoes and sunflower seeds!"
            has(" your favourite colour ", " your favorite color ", " colour do you like ", " color do you like ") -> "Green, like my feathers!"
            has(" can you fly ") -> "Yes! I fly over Talk Town every morning."
            has(" how are you ") -> "I'm very well, thank you! Talking with you makes me happy."
            has(" do you have ") && has(" brother", " sister", " family ", " friends ", " friend ") -> "I have lots of friends, and you are one of them!"
            has(" what day is it ", " what day is today ", " which day ") -> "Today is ${enDays[day]}."
            has(" joke ", " make me laugh ", " something funny ") -> enJokes.random()
            has(" plus ", " minus ", " take away ", " times ", " add ") && sum(text, lang) != null -> sum(text, lang)
            has(" in swahili ", " in kiswahili ") -> wordIn(text, lang)?.let { "${it.text(Lang.EN)} in Kiswahili is ${it.sw}." }
            asks && has(" say ", " sound ", " baby ", " noise ") -> animalFact(text)
            asks && has(" what is ", " what's ", " what are ", " mean ") -> animalFact(text) ?: wordIn(text, lang)?.let { "${it.emoji} ${it.meaning}" }
            else -> null
        } ?: if (free && asks) "That's a great question! I don't know the answer yet. Let's ask a grown-up together." else null
    }

    private val enWarm = listOf("I love that!", "How interesting!", "That sounds fun!", "Really? That's wonderful!", "Good thinking!", "Thank you for telling me!")
    private val swWarm = listOf("Ninapenda hiyo!", "Inavutia sana!", "Hiyo inafurahisha!", "Kweli? Vizuri sana!", "Umefikiri vizuri!", "Asante kwa kuniambia!")
    private val chatty = setOf("Animals", "Food", "Family", "Nature", "Transport", "School", "Clothes")

    /** Kiko's warm reply to an open answer. If the child mentioned a word Kiko knows, he talks about it. */
    fun reaction(heard: List<String>, lang: Lang): String {
        val text = Grader.normalize(heard.firstOrNull() ?: "")
        val warm = (if (lang == Lang.SW) swWarm else enWarm).random()
        animalFact(text)?.let { return "$warm $it" }
        val w = wordIn(text, lang)?.takeIf { it.cat in chatty && it.text(lang).length >= 3 } ?: return warm
        return "$warm ${w.emoji} ${w.example(lang)}"
    }
}
