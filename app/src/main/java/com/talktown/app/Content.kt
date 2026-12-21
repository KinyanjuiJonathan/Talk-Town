package com.talktown.app

// ---------------------------------------------------------------- Talk Café conversations

data class Turn(
    val ask: String,
    val keywords: List<String>,
    /** The best answer. May hold slots like {name}, {age}, {colour} filled from what the child has told Kiko. */
    val model: String,
    val wrong: List<String>,
    /** What this answer tells Kiko about the child (name, age, colour, fruit, feeling), if anything. */
    val slot: String? = null,
)

data class Chat(val emoji: String, val title: String, val lang: Lang, val turns: List<Turn>, val hard: Boolean = false, val free: Boolean = false)

private fun t(ask: String, keywords: String, model: String, wrong: String, slot: String? = null) =
    Turn(ask, keywords.split(";").map { it.trim() }, model, wrong.split(";").map { it.trim() }, slot)

private const val EN_COLOURS = "red;blue;green;yellow;black;white;orange;pink;purple;brown;grey;gray"
private const val EN_NUMBERS = "one;two;three;four;five;six;seven;eight;nine;ten;1;2;3;4;5;6;7;8;9;10"
private const val SW_COLOURS = "nyekundu;bluu;samawati;kijani;manjano;nyeusi;nyeupe;waridi;zambarau;kahawia;chungwa;kijivu;rangi"
private const val EN_ANIMALS = "lion;elephant;giraffe;zebra;monkey;dog;cat;cow;goat;hippo;rhino;cheetah;crocodile;snake;bird;fish;rabbit;horse;tiger;bear;animal"
private const val SW_ANIMALS = "simba;tembo;twiga;punda milia;tumbili;mbwa;paka;ng'ombe;mbuzi;kiboko;kifaru;duma;mamba;nyoka;ndege;samaki;sungura;farasi"
private const val EN_FOOD = "rice;ugali;chapati;chicken;fish;beans;meat;bread;eggs;pizza;chips;banana;mango;pilau;porridge;pasta;fruit;cake;food"
private const val SW_FOOD = "wali;ugali;chapati;kuku;samaki;maharagwe;nyama;mkate;mayai;chipsi;ndizi;embe;pilau;uji;matunda;keki"
private const val SW_NUMBERS = "moja;mbili;tatu;nne;tano;sita;saba;nane;tisa;kumi;miwili;mitatu;mitano"

object Talks {
    val all: List<Chat> = listOf(
        Chat("👋", "Meeting a New Friend", Lang.EN, listOf(
            t("Hello! I'm Kiko. What's your name?", "my name is;i am;i'm;im;name;called", "My name is {name}.", "It is raining.;I like cake.", "name"),
            t("Lovely to meet you! How are you today?", "fine;good;happy;well;great;okay;ok;brilliant;super;not bad;all right;alright;wonderful;amazing;tired;sad;thank", "I'm very well, thank you.", "I am a table.;Blue."),
            t("How old are you?", "years;old;$EN_NUMBERS", "I am {age}.", "I am a car.;Yes, please.", "age"),
            t("What's your favourite colour?", EN_COLOURS, "My favourite colour is {colour}.", "My favourite colour is Tuesday.;I am sleeping.", "colour"),
        )),
        Chat("🍌", "At the Market", Lang.EN, listOf(
            t("Good morning! What would you like to buy?", "please;like;want;some;banana;bananas;mango;mangoes;orange;oranges;apple;apples;pineapple;cookie;cookies;biscuit;biscuits", "I would like some {fruit}, please.", "I would like a cloud.;Goodnight.", "fruit"),
            t("Lovely! How many would you like?", EN_NUMBERS, "Three, please.", "Purple.;I am a monkey."),
            t("Here you are! What do we say?", "thank you;thanks;thank", "Thank you very much!", "Go away!;I want more!"),
            t("Goodbye! Have a lovely day!", "bye;goodbye;you too;see you;thank you", "Goodbye! You too!", "Good morning!;I am hungry."),
        )),
        Chat("🏫", "At School", Lang.EN, listOf(
            t("Good morning! Have you got your book?", "yes;no;have;got;here", "Yes, I have got my book.", "I am a book.;The sun is hot."),
            t("What do you like to do at break time?", "play;run;football;skip;skipping;eat;talk;read;draw;chase;tag", "I like to play football.", "I like to sleep on the bus.;Seven."),
            t("Can you count to five?", "one;two;three;four;five", "One, two, three, four, five!", "Red, blue, green!;Hello!"),
            t("What do we say when we need help?", "help;please;excuse me", "Excuse me, can you help me, please?", "Give it to me now!;Goodbye."),
        )),
        Chat("😊", "How Do You Feel?", Lang.EN, listOf(
            t("Hello! How are you feeling today?", "happy;sad;tired;good;fine;excited;angry;great;well;okay", "I feel {feeling} today!", "I feel like a banana.;Tuesday.", "feeling"),
            t("What makes you happy?", "play;playing;family;friends;mum;mom;dad;ice cream;games;stories;singing;dancing", "Playing with my friends makes me happy.", "A table makes me happy.;No."),
            t("If a friend is sad, what can you do?", "help;hug;share;play;talk;kind;smile;cuddle", "I can give them a hug and play with them.", "I can laugh at them.;I can run away."),
        )),
        Chat("👨‍👩‍👧", "My Family", Lang.EN, listOf(
            t("Tell me about your family. Who lives with you?", "mum;mom;dad;sister;brother;grandma;grandad;grandpa;baby;family;mother;father;aunt;uncle", "I live with my mum, dad and sister.", "I live with a crocodile.;It is Monday."),
            t("Have you got a brother or a sister?", "yes;no;brother;sister;brothers;sisters", "Yes, I have got a little brother.", "Yes, I have got a lorry.;Orange."),
            t("What do you like to do with your family?", "play;eat;cook;read;walk;sing;watch;go;visit;dance", "I like to cook with my family.", "I like to be cross.;Fish."),
        )),
        Chat("🌦️", "The Weather", Lang.EN, listOf(
            t("Look outside! What's the weather like?", "sunny;sun;rain;raining;rainy;cloudy;windy;hot;cold;warm", "It is sunny and warm.", "It is a sandwich.;I am five."),
            t("What do you wear when it is raining?", "coat;umbrella;wellies;boots;rain boots;raincoat;jacket", "I wear my coat and wellies.", "I wear my swimming costume.;Nothing."),
            t("What do you like to do on a sunny day?", "play;swim;run;park;beach;outside;picnic;football", "I like to play in the park.", "I like to sleep in the fridge.;Rain."),
        )),

        Chat("👋", "Rafiki Mpya", Lang.SW, listOf(
            t("Jambo! Mimi ni Kiko. Jina lako ni nani?", "jina langu;naitwa;mimi ni;jina", "Jina langu ni {name}.", "Mvua inanyesha.;Ninapenda keki.", "name"),
            t("Nafurahi kukutana nawe! Habari yako leo?", "nzuri;salama;njema;poa;sijambo;safi;vizuri", "Nzuri sana, asante.", "Meza.;Bluu."),
            t("Una miaka mingapi?", "miaka;nina;$SW_NUMBERS", "Nina {age}.", "Mimi ni gari.;Ndiyo, tafadhali.", "age"),
            t("Unapenda rangi gani?", SW_COLOURS, "Ninapenda {colour}.", "Ninapenda Jumanne.;Nimelala.", "colour"),
        )),
        Chat("🍌", "Sokoni", Lang.SW, listOf(
            t("Habari za asubuhi! Ungependa kununua nini?", "ndizi;embe;maembe;chungwa;machungwa;nanasi;tafadhali;nataka;naomba;ningependa", "Naomba {fruit}, tafadhali.", "Naomba wingu.;Usiku mwema.", "fruit"),
            t("Vizuri! Unataka ngapi?", SW_NUMBERS, "Tatu, tafadhali.", "Zambarau.;Mimi ni tumbili."),
            t("Haya, chukua! Tunasema nini?", "asante", "Asante sana!", "Ondoka!;Nataka zaidi!"),
            t("Kwaheri! Siku njema!", "kwaheri;nawe;asante;tuonane", "Kwaheri! Nawe pia!", "Habari za asubuhi!;Nina njaa."),
        )),
        Chat("🏫", "Shuleni", Lang.SW, listOf(
            t("Habari za asubuhi! Una kitabu chako?", "ndiyo;hapana;nina;kitabu", "Ndiyo, nina kitabu changu.", "Mimi ni kitabu.;Jua ni la moto."),
            t("Unapenda kufanya nini wakati wa mapumziko?", "kucheza;kukimbia;mpira;kusoma;kula;kuchora;napenda;ninapenda", "Ninapenda kucheza mpira.", "Ninapenda kulala basini.;Saba."),
            t("Unaweza kuhesabu hadi tano?", "moja;mbili;tatu;nne;tano", "Moja, mbili, tatu, nne, tano!", "Nyekundu, bluu, kijani!;Jambo!"),
            t("Tunasema nini tunapohitaji msaada?", "nisaidie;tafadhali;samahani;msaada;saidia", "Samahani, tafadhali nisaidie.", "Nipe sasa hivi!;Kwaheri."),
        )),
        Chat("😊", "Unajisikiaje?", Lang.SW, listOf(
            t("Habari! Unajisikiaje leo?", "furaha;huzuni;nimechoka;vizuri;nzuri;salama;najisikia", "Nina {feeling} leo!", "Ninajisikia kama ndizi.;Jumanne.", "feeling"),
            t("Nini kinakufurahisha?", "kucheza;familia;marafiki;mama;baba;rafiki;hadithi;kuimba", "Kucheza na marafiki zangu kunanifurahisha.", "Meza inanifurahisha.;Hapana."),
            t("Rafiki yako akiwa na huzuni, utafanya nini?", "nitamkumbatia;kumkumbatia;kucheza;nitamsaidia;kumsaidia;kuzungumza;nitacheza;nitamfariji", "Nitamkumbatia na kucheza naye.", "Nitamcheka.;Nitakimbia."),
        )),
        Chat("👨‍👩‍👧", "Familia Yangu", Lang.SW, listOf(
            t("Niambie kuhusu familia yako. Unaishi na nani?", "mama;baba;dada;kaka;bibi;babu;familia;shangazi;mjomba", "Ninaishi na mama, baba na dada yangu.", "Ninaishi na mamba.;Ni Jumatatu."),
            t("Una kaka au dada?", "ndiyo;hapana;kaka;dada", "Ndiyo, nina kaka mdogo.", "Ndiyo, nina lori.;Chungwa."),
            t("Unapenda kufanya nini na familia yako?", "kucheza;kula;kupika;kusoma;kutembea;kuimba;ninapenda;napenda", "Ninapenda kupika na familia yangu.", "Ninapenda kuwa na hasira.;Samaki."),
        )),
        Chat("🌦️", "Hali ya Hewa", Lang.SW, listOf(
            t("Tazama nje! Hali ya hewa ikoje?", "jua;mvua;mawingu;upepo;joto;baridi", "Kuna jua na joto.", "Ni sandwichi.;Nina miaka mitano."),
            t("Unavaa nini mvua ikinyesha?", "koti;mwavuli;buti;viatu", "Ninavaa koti na buti.", "Ninavaa nguo za kuogelea.;Hakuna."),
            t("Unapenda kufanya nini siku ya jua?", "kucheza;kuogelea;kukimbia;bustani;bustanini;ufukweni;nje;mpira", "Ninapenda kucheza bustanini.", "Ninapenda kulala friji.;Mvua."),
        )),

        Chat("🎂", "My Birthday", Lang.EN, listOf(
            t("When it's your birthday, what do you like to eat?", "cake;sweets;candy;ice cream;rice;chicken;chapati;pilau;food;biscuits;cookies;pizza;chips", "I like to eat cake.", "I like to eat a chair.;Tomorrow."),
            t("Who comes to your birthday party?", "friends;family;mum;mom;dad;grandma;grandad;grandpa;cousins;brother;sister;everyone", "My friends and family come to my party.", "The moon comes.;Green."),
            t("What do you say when someone gives you a present?", "thank you;thanks", "Thank you very much!", "Is that all?;No."),
        )),
        Chat("🦁", "At the Zoo", Lang.EN, listOf(
            t("Which animal do you like best?", EN_ANIMALS, "I like the lion best.", "I like the table best.;Tuesday."),
            t("Is an elephant big or small?", "big;huge;large;enormous;giant", "An elephant is very big.", "An elephant is tiny.;Yellow."),
            t("What does a giraffe have?", "neck;long;tall;spots;legs", "A giraffe has a very long neck.", "A giraffe has wheels.;Seven."),
        )),
        Chat("🍽️", "Favourite Food", Lang.EN, listOf(
            t("What is your favourite food?", EN_FOOD, "My favourite food is rice.", "My favourite food is shoes.;Blue."),
            t("What do you like to drink?", "water;milk;juice;tea;soda;porridge;cocoa;chocolate", "I like to drink juice.", "I like to drink sand.;Four."),
            t("Are you hungry now?", "yes;no;hungry;little;full;not", "Yes, I am a little hungry.", "I am a hungry.;Tomorrow."),
        )),
        Chat("🌅", "My Day", Lang.EN, listOf(
            t("What time do you wake up in the morning?", "o'clock;wake;six;seven;eight;five;early;morning;6;7;8;5", "I wake up at seven o'clock.", "I wake up at banana.;Green."),
            t("What do you do before you go to school?", "brush;wash;eat;breakfast;dress;teeth;bath;shower;tea;porridge;uniform", "I brush my teeth and eat breakfast.", "I fly to the moon.;Purple."),
            t("What did you do yesterday?", "played;went;ate;read;watched;visited;helped;learnt;learned;yesterday;was;did", "Yesterday I played with my friends.", "Yesterday I will play.;Three."),
            t("What will you do tomorrow?", "will;going;tomorrow;play;go;visit;school;read", "Tomorrow I will go to school.", "Tomorrow I went to school.;Orange."),
        ), hard = true),
        Chat("🙋", "Asking Nicely", Lang.EN, listOf(
            t("You are thirsty. How do you ask for water politely?", "please;may i;can i;could i", "Please may I have some water?", "Give me water!;Water now!"),
            t("You bumped into a friend by mistake. What do you say?", "sorry;excuse", "Sorry! Are you all right?", "Move!;Ha ha!"),
            t("You don't understand the teacher. What can you say?", "again;repeat;understand;help;please;explain;pardon", "Sorry, could you say that again, please?", "Be quiet!;I am going home."),
            t("Your friend shares a snack with you. What do you say?", "thank;thanks;kind", "Thank you for sharing!", "I want it all!;Go away."),
        ), hard = true),

        Chat("🎂", "Siku Yangu ya Kuzaliwa", Lang.SW, listOf(
            t("Siku yako ya kuzaliwa, unapenda kula nini?", "keki;pipi;aiskrimu;wali;kuku;chapati;pilau;chakula;biskuti;chipsi", "Ninapenda kula keki.", "Ninapenda kula kiti.;Kesho."),
            t("Nani huja kwenye sherehe yako?", "marafiki;familia;mama;baba;bibi;babu;binamu;kaka;dada;wote", "Marafiki na familia yangu huja.", "Mwezi huja.;Kijani."),
            t("Unasema nini ukipewa zawadi?", "asante;nashukuru", "Asante sana!", "Ni hiyo tu?;Hapana."),
        )),
        Chat("🦁", "Bustani ya Wanyama", Lang.SW, listOf(
            t("Unampenda mnyama gani zaidi?", SW_ANIMALS, "Ninampenda simba zaidi.", "Ninampenda meza zaidi.;Jumanne."),
            t("Tembo ni mkubwa au mdogo?", "mkubwa;kubwa", "Tembo ni mkubwa sana.", "Tembo ni mdogo sana.;Manjano."),
            t("Twiga ana shingo ya namna gani?", "ndefu;refu", "Twiga ana shingo ndefu.", "Twiga ana shingo fupi.;Tatu."),
        )),
        Chat("🍽️", "Chakula Ninachopenda", Lang.SW, listOf(
            t("Unapenda chakula gani zaidi?", SW_FOOD, "Ninapenda wali zaidi.", "Ninapenda viatu zaidi.;Bluu."),
            t("Unapenda kunywa nini?", "maji;maziwa;juisi;chai;soda;uji", "Ninapenda kunywa juisi.", "Ninapenda kunywa mchanga.;Nne."),
            t("Una njaa sasa?", "ndiyo;hapana;njaa;kidogo;nimeshiba;sina", "Ndiyo, nina njaa kidogo.", "Mimi ni njaa.;Kesho."),
        )),
        Chat("🌅", "Siku Yangu", Lang.SW, listOf(
            t("Unaamka saa ngapi asubuhi?", "saa;asubuhi;mapema;kumi na mbili;moja;mbili", "Ninaamka saa kumi na mbili asubuhi.", "Ninaamka saa ndizi.;Kijani."),
            t("Unafanya nini kabla ya kwenda shule?", "mswaki;kuoga;ninaoga;kula;ninakula;kunywa;chai;uji;kuvaa;sare", "Ninapiga mswaki na kunywa chai.", "Ninaruka hadi mwezini.;Zambarau."),
            t("Jana ulifanya nini?", "nilicheza;nilienda;nilikula;nilisoma;nilitazama;nilisaidia;jana", "Jana nilicheza na marafiki zangu.", "Jana nitacheza.;Tatu."),
            t("Kesho utafanya nini?", "nitaenda;nitacheza;nitasoma;kesho;nitamtembelea", "Kesho nitaenda shuleni.", "Kesho nilienda shuleni.;Chungwa."),
        ), hard = true),
        Chat("🙋", "Kuomba kwa Adabu", Lang.SW, listOf(
            t("Una kiu. Unaombaje maji kwa adabu?", "tafadhali;naomba;samahani", "Tafadhali, naomba maji.", "Nipe maji!;Maji sasa!"),
            t("Umemgonga rafiki kwa bahati mbaya. Unasema nini?", "samahani;pole;nisamehe", "Samahani! Uko salama?", "Ondoka!;Ha ha!"),
            t("Hujamwelewa mwalimu. Unaweza kusema nini?", "tena;rudia;sielewi;sijaelewa;tafadhali;nisaidie", "Samahani mwalimu, tafadhali rudia.", "Nyamaza!;Ninaenda nyumbani."),
            t("Rafiki yako amekugawia chakula. Unasema nini?", "asante;nashukuru", "Asante kwa kunigawia!", "Nataka chote!;Ondoka."),
        ), hard = true),
    )

    /** The open chat: Kiko asks about anything, and the child can ask him things too. */
    fun freeChat(l: Lang) = Chat("🎲", if (l == Lang.SW) "Ongea Chochote" else "Chat About Anything", l, emptyList(), free = true)

    fun forLang(l: Lang) = all.filter { it.lang == l }
}

// ---------------------------------------------------------------- Story Corner

data class Page(val emoji: String, val en: String, val sw: String)
data class StoryQ(val en: String, val sw: String, val options: List<Pair<String, String>>, val answer: Int)
data class Story(val emoji: String, val titleEn: String, val titleSw: String, val pages: List<Page>, val questions: List<StoryQ>)

object Stories {
    val all = listOf(
        Story("🌙", "Goodnight, Talk Town", "Usiku Mwema, Talk Town", listOf(
            Page("🌇", "The sun goes down over Talk Town.", "Jua linazama Talk Town."),
            Page("🐔", "The chickens go to sleep.", "Kuku wanaenda kulala."),
            Page("🐄", "The cows go to sleep.", "Ng'ombe wanaenda kulala."),
            Page("🌙", "The moon comes out and the stars shine.", "Mwezi unatokea na nyota zinang'aa."),
            Page("🦜", "Kiko says, \"Goodnight! Usiku mwema!\"", "Kiko anasema, \"Usiku mwema! Goodnight!\""),
            Page("😴", "Now it's time for you to sleep too. Sweet dreams!", "Sasa ni wakati wako wa kulala pia. Ndoto njema!"),
        ), listOf(
            StoryQ("What comes out at night?", "Nini kinatokea usiku?",
                listOf("🌙 The moon" to "🌙 Mwezi", "☀️ The sun" to "☀️ Jua", "🌈 A rainbow" to "🌈 Upinde wa mvua"), 0),
            StoryQ("What does Kiko say?", "Kiko anasema nini?",
                listOf("Good morning" to "Habari za asubuhi", "Goodnight" to "Usiku mwema", "Hurry up" to "Fanya haraka"), 1),
        )),
        Story("🦓", "Zuri the Brave Little Zebra", "Zuri, Punda Milia Jasiri", listOf(
            Page("🌅", "One sunny morning, a little zebra called Zuri woke up early.", "Asubuhi moja yenye jua, punda milia mdogo aitwaye Zuri aliamka mapema."),
            Page("💧", "Zuri was thirsty, so she walked to the river.", "Zuri alikuwa na kiu, kwa hiyo alitembea hadi mtoni."),
            Page("🐊", "At the river, she saw a crocodile in the water!", "Mtoni, alimwona mamba majini!"),
            Page("🤔", "Zuri did not panic. She stopped and thought.", "Zuri hakuogopa sana. Alisimama na kufikiri."),
            Page("🦒", "She called her friend Twiga the giraffe to help.", "Alimwita rafiki yake Twiga ili amsaidie."),
            Page("👀", "Twiga looked over the tall grass and found a safe pool.", "Twiga alitazama juu ya nyasi ndefu na kuona kidimbwi salama."),
            Page("😊", "Zuri drank the cool water and learnt that friends help each other.", "Zuri alikunywa maji baridi na kujifunza kwamba marafiki husaidiana."),
        ), listOf(
            StoryQ("Who is Zuri?", "Zuri ni nani?",
                listOf("🦓 A zebra" to "🦓 Punda milia", "🦁 A lion" to "🦁 Simba", "🐘 An elephant" to "🐘 Tembo"), 0),
            StoryQ("Why did Zuri go to the river?", "Kwa nini Zuri alienda mtoni?",
                listOf("💧 She was thirsty" to "💧 Alikuwa na kiu", "😴 She was sleepy" to "😴 Alikuwa na usingizi", "🍌 She wanted bananas" to "🍌 Alitaka ndizi"), 0),
            StoryQ("Who helped Zuri?", "Nani alimsaidia Zuri?",
                listOf("🐊 The crocodile" to "🐊 Mamba", "🦒 Twiga the giraffe" to "🦒 Twiga", "🐒 A monkey" to "🐒 Tumbili"), 1),
        )),
        Story("🥭", "Juma and the Mango Tree", "Juma na Mwembe", listOf(
            Page("🌳", "Juma had a big mango tree in his garden.", "Juma alikuwa na mwembe mkubwa bustanini kwake."),
            Page("🥭", "One day, the mangoes were ripe and yellow.", "Siku moja, maembe yalikuwa yameiva na ya manjano."),
            Page("🧺", "Juma picked ten mangoes and put them in a basket.", "Juma alichuma maembe kumi na kuyaweka kikapuni."),
            Page("👵", "He gave two mangoes to Grandma.", "Alimpa bibi maembe mawili."),
            Page("👫", "He shared the rest with his friends at school.", "Aliwagawia marafiki zake shuleni maembe yaliyobaki."),
            Page("💛", "Everyone said, \"Thank you, Juma!\" and Juma felt happy.", "Kila mtu alisema, \"Asante, Juma!\" na Juma alifurahi."),
        ), listOf(
            StoryQ("What tree did Juma have?", "Juma alikuwa na mti gani?",
                listOf("🥭 A mango tree" to "🥭 Mwembe", "🥥 A coconut tree" to "🥥 Mnazi", "🍌 A banana tree" to "🍌 Mgomba"), 0),
            StoryQ("How many mangoes did he pick?", "Alichuma maembe mangapi?",
                listOf("5️⃣ Five" to "5️⃣ Matano", "🔟 Ten" to "🔟 Kumi", "2️⃣ Two" to "2️⃣ Mawili"), 1),
            StoryQ("How did Juma feel?", "Juma alijisikiaje?",
                listOf("😢 Sad" to "😢 Huzuni", "😠 Cross" to "😠 Hasira", "😊 Happy" to "😊 Furaha"), 2),
        )),
        Story("🐢", "Kobe and the Rain", "Kobe na Mvua", listOf(
            Page("🐢", "Kobe the tortoise walked very slowly.", "Kobe alitembea polepole sana."),
            Page("🐇", "Sungura the rabbit laughed. \"You are far too slow!\"", "Sungura alicheka. \"Unaenda polepole mno!\""),
            Page("☁️", "Then big grey clouds came, and it began to rain.", "Kisha mawingu makubwa ya kijivu yakaja, na mvua ikaanza kunyesha."),
            Page("🏃", "Sungura ran here and there, looking for a dry place.", "Sungura alikimbia huku na huko akitafuta mahali pakavu."),
            Page("🐚", "Kobe just went inside his shell. He was dry and cosy.", "Kobe aliingia tu ndani ya gamba lake. Alikuwa mkavu na mwenye starehe."),
            Page("🌈", "When the rain stopped, Sungura said, \"Sorry, Kobe. Slow can be clever!\"", "Mvua ilipokoma, Sungura alisema, \"Samahani, Kobe. Polepole ni busara!\""),
            Page("📜", "Remember the saying: Haraka haraka haina baraka — rushing does not bring blessings.", "Kumbuka methali: Haraka haraka haina baraka."),
        ), listOf(
            StoryQ("Who walked slowly?", "Nani alitembea polepole?",
                listOf("🐢 Kobe the tortoise" to "🐢 Kobe", "🐇 Sungura the rabbit" to "🐇 Sungura", "🐴 A horse" to "🐴 Farasi"), 0),
            StoryQ("What happened after the clouds came?", "Nini kilitokea baada ya mawingu kuja?",
                listOf("☀️ It was sunny" to "☀️ Kulikuwa na jua", "🌧️ It rained" to "🌧️ Mvua ilinyesha", "❄️ It snowed" to "❄️ Theluji ilianguka"), 1),
            StoryQ("Where did Kobe stay dry?", "Kobe alikaa mkavu wapi?",
                listOf("🌳 Under a tree" to "🌳 Chini ya mti", "🐚 In his shell" to "🐚 Ndani ya gamba lake", "🏠 In a house" to "🏠 Ndani ya nyumba"), 1),
        )),
        Story("🛒", "Amani Goes to the Market", "Amani Aenda Sokoni", listOf(
            Page("👧", "Amani went to the market with her mum.", "Amani alienda sokoni na mama yake."),
            Page("🍅", "They bought red tomatoes and green sukuma wiki.", "Walinunua nyanya nyekundu na sukuma wiki."),
            Page("🍍", "Amani saw a big pineapple. \"Please may we buy it?\" she asked.", "Amani aliona nanasi kubwa. \"Tafadhali, tunaweza kulinunua?\" aliuliza."),
            Page("👩", "\"Yes, because you asked so nicely,\" said Mum.", "\"Ndiyo, kwa sababu umeomba kwa adabu,\" Mama alisema."),
            Page("🙏", "Amani said \"Thank you!\" to the kind seller.", "Amani alimwambia muuzaji mwema, \"Asante!\""),
            Page("🥗", "At home, they made a fruit salad together.", "Nyumbani, walitengeneza saladi ya matunda pamoja."),
        ), listOf(
            StoryQ("Who went with Amani?", "Nani alienda na Amani?",
                listOf("👩 Her mum" to "👩 Mama yake", "👨 Her dad" to "👨 Baba yake", "🧑‍🏫 Her teacher" to "🧑‍🏫 Mwalimu wake"), 0),
            StoryQ("What big fruit did Amani see?", "Amani aliona tunda gani kubwa?",
                listOf("🍉 A watermelon" to "🍉 Tikiti maji", "🍍 A pineapple" to "🍍 Nanasi", "🥥 A coconut" to "🥥 Nazi"), 1),
            StoryQ("What magic word did Amani use?", "Amani alitumia neno gani la adabu?",
                listOf("Please" to "Tafadhali", "Go away" to "Ondoka", "Hurry" to "Haraka"), 0),
        )),
    )
}

// ---------------------------------------------------------------- Quiz generator

data class QuizQ(
    val prompt: String,
    val promptLang: Lang,
    val speak: String?,
    val big: String,
    val options: List<String>,
    val answer: Int,
    val optLang: Lang,
)

object QuizMaker {
    fun make(band: Int, langs: List<Lang>, count: Int = 10): List<QuizQ> {
        val all = Words.forAge(band)
        val shared = all.groupBy { it.emoji }.filter { it.value.size > 1 }.keys
        val pool = all.filter { it.emoji !in shared }
        val n = when (band) { 0 -> 2; 1 -> 3; else -> 4 }
        val types = when (band) { 0 -> listOf(0, 1); 1 -> listOf(0, 1, 2); else -> listOf(0, 1, 2, 2, 3) }
        val out = mutableListOf<QuizQ>()
        val used = mutableSetOf<String>()
        var guard = 0
        while (out.size < count && guard++ < 400) {
            val w = pool.random()
            if (w.id in used) continue
            val lang = langs.random()
            val distract = (pool.filter { it.cat == w.cat && it.emoji != w.emoji && it.text(lang) != w.text(lang) }.shuffled() +
                pool.filter { it.cat != w.cat && it.emoji != w.emoji }.shuffled()).distinctBy { it.text(lang) }.distinctBy { it.emoji }.take(n - 1)
            if (distract.size < n - 1) continue
            val opts = (distract + w).shuffled()
            val q = when (types.random()) {
                0 -> QuizQ(if (lang == Lang.EN) "What is this?" else "Hiki ni nini?", lang, null, w.emoji,
                    opts.map { it.text(lang) }, opts.indexOf(w), lang)
                1 -> QuizQ(if (lang == Lang.EN) "Listen! Which picture is it?" else "Sikiliza! Ni picha ipi?", lang, w.text(lang), "👂",
                    opts.map { it.emoji }, opts.indexOf(w), lang)
                2 -> {
                    // A translation question: asked in the app's language, answered in the app's language.
                    val p = if (lang == Lang.EN) "What is \"${w.sw}\" in English?" else "\"${w.text(Lang.EN)}\" kwa Kiswahili ni nini?"
                    QuizQ(p, lang, null, w.emoji, opts.map { it.text(lang) }, opts.indexOf(w), lang)
                }
                else -> {
                    val ex = w.example(lang)
                    val word = w.text(lang)
                    val idx = ex.lowercase().indexOf(word.lowercase())
                    if (idx < 0) continue
                    val blank = ex.substring(0, idx) + "_____" + ex.substring(idx + word.length)
                    QuizQ(if (lang == Lang.EN) "Fill the gap: $blank" else "Jaza nafasi: $blank", lang, null, w.emoji,
                        opts.map { it.text(lang) }, opts.indexOf(w), lang)
                }
            }
            used += w.id
            out += q
        }
        return out
    }
}
