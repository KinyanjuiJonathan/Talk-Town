package com.talktown.app

import java.util.Calendar

data class Word(
    val emoji: String,
    val en: String,
    val sw: String,
    val cat: String,
    val meaning: String,
    val exEn: String,
    val exSw: String,
    val note: String = "",
) {
    val id: String get() = "$cat:$en"
    /** The American English word, when it differs from the British one. */
    val us: String get() = Words.usOf(en)
    val hasUs: Boolean get() = us != en
    fun text(l: Lang) = if (l == Lang.SW) sw else if (AccentPref.us) us else en
    fun example(l: Lang) = if (l == Lang.EN) exEn else exSw
    /** All acceptable answers in [l] (British and American English are both accepted). */
    fun answers(l: Lang): List<String> = if (l == Lang.SW) listOf(sw) else listOf(en, us).distinct()
}

object Words {
    private val usWords = mapOf(
        "biscuit" to "cookie", "trousers" to "pants", "jumper" to "sweater", "lorry" to "truck",
        "mum" to "mom", "aeroplane" to "airplane", "wellies" to "rain boots", "maize" to "corn",
        "grey" to "gray", "grandad" to "grandpa", "porridge" to "oatmeal",
    )
    fun usOf(en: String): String = usWords[en] ?: en

    val categoryEmoji = linkedMapOf(
        "Greetings" to "👋", "Animals" to "🦁", "Food" to "🍌", "Family" to "👨‍👩‍👧", "Body" to "🖐️",
        "Colours" to "🎨", "Numbers" to "🔢", "Home" to "🏠", "School" to "🎒", "Nature" to "🌳",
        "Clothes" to "👕", "Actions" to "🏃", "Feelings" to "😊", "Transport" to "🚌", "Time" to "📅",
    )
    private val easy = setOf("Greetings", "Animals", "Food", "Family", "Body", "Colours", "Numbers", "Transport")

    // emoji | English | Kiswahili | category | meaning | English example | Kiswahili example | British English tip
    private const val RAW = """
👋|hello|jambo|Greetings|A friendly word we say when we meet someone.|Hello! How are you?|Jambo! Habari yako?
🌅|good morning|habari za asubuhi|Greetings|What we say to greet someone in the morning.|Good morning, teacher!|Habari za asubuhi, mwalimu!
🌙|good night|usiku mwema|Greetings|What we say before going to bed.|Good night, sleep well.|Usiku mwema, lala salama.
🙏|thank you|asante|Greetings|What we say when someone helps us or gives us something.|Thank you for the gift.|Asante kwa zawadi.
🥺|please|tafadhali|Greetings|A kind, magic word we use when we ask for something.|Pass the salt, please.|Nipe chumvi, tafadhali.
😔|sorry|samahani|Greetings|What we say when we make a mistake or hurt someone.|Sorry, I made a mistake.|Samahani, nimekosea.
👋|goodbye|kwaheri|Greetings|What we say when we leave.|Goodbye, see you tomorrow!|Kwaheri, tuonane kesho!
🤗|welcome|karibu|Greetings|What we say to make a visitor feel happy to come in.|Welcome to my house.|Karibu nyumbani kwangu.
👍|yes|ndiyo|Greetings|A word that means you agree.|Yes, I would like some juice.|Ndiyo, ningependa juisi.
👎|no|hapana|Greetings|A word that means you do not agree.|No, thank you.|Hapana, asante.
🏆|well done|hongera|Greetings|What we say when someone does something good.|Well done, you did it!|Hongera, umeweza!
❓|how are you|habari yako|Greetings|A question to ask if someone is well.|Hello Amani, how are you?|Jambo Amani, habari yako?
😊|I am fine|nzuri|Greetings|A happy answer to "how are you?".|I am fine, thank you.|Nzuri, asante.
🐶|dog|mbwa|Animals|A furry pet that barks and wags its tail.|The dog is barking.|Mbwa anabweka.
🐱|cat|paka|Animals|A soft pet that says miaow and purrs.|The cat is drinking milk.|Paka anakunywa maziwa.
🐄|cow|ng'ombe|Animals|A big farm animal that gives us milk.|The cow gives us milk.|Ng'ombe anatupa maziwa.
🐐|goat|mbuzi|Animals|A farm animal with horns and a little beard.|The goat is eating grass.|Mbuzi anakula nyasi.
🐔|chicken|kuku|Animals|A farm bird that lays eggs.|The chicken laid an egg.|Kuku ametaga yai.
🦁|lion|simba|Animals|A big wild cat with a loud roar.|The lion is the king of the forest.|Simba ni mfalme wa msitu.
🐘|elephant|tembo|Animals|The biggest land animal, with a long trunk.|The elephant has a long trunk.|Tembo ana mkonga mrefu.
🦒|giraffe|twiga|Animals|A tall animal with a very long neck.|The giraffe has a very long neck.|Twiga ana shingo ndefu sana.
🦓|zebra|punda milia|Animals|A wild horse with black and white stripes.|The zebra has black and white stripes.|Punda milia ana mistari myeusi na myeupe.
🐒|monkey|tumbili|Animals|A clever animal that climbs trees.|The monkey climbs the tree.|Tumbili anapanda mti.
🐟|fish|samaki|Animals|An animal that lives and swims in water.|The fish swims in the water.|Samaki anaogelea majini.
🐦|bird|ndege|Animals|An animal with feathers and wings.|The bird is singing.|Ndege anaimba.
🐴|horse|farasi|Animals|A strong animal people can ride.|The horse runs fast.|Farasi anakimbia haraka.
🐰|rabbit|sungura|Animals|A small animal with long ears that hops.|The rabbit likes carrots.|Sungura anapenda karoti.
🐍|snake|nyoka|Animals|A long animal with no legs.|The snake is long.|Nyoka ni mrefu.
🦋|butterfly|kipepeo|Animals|An insect with big, colourful wings.|The butterfly has pretty wings.|Kipepeo ana mabawa mazuri.
🐝|bee|nyuki|Animals|A buzzing insect that makes honey.|The bee makes honey.|Nyuki hutengeneza asali.
🦆|duck|bata|Animals|A bird that swims and says quack.|The duck is swimming.|Bata anaogelea.
🐑|sheep|kondoo|Animals|A farm animal with soft wool.|The sheep has soft wool.|Kondoo ana sufu laini.
🦛|hippo|kiboko|Animals|A huge animal that loves the river.|The hippo lives in the river.|Kiboko anaishi mtoni.
🐊|crocodile|mamba|Animals|A long reptile with sharp teeth.|The crocodile has sharp teeth.|Mamba ana meno makali.
🐸|frog|chura|Animals|A small green animal that jumps and croaks.|The frog can jump high.|Chura anaweza kuruka juu.
🦏|rhino|kifaru|Animals|A big animal with a horn on its nose.|The rhino has a horn.|Kifaru ana pembe.
🐆|cheetah|duma|Animals|A spotty wild cat and the fastest runner.|The cheetah is the fastest animal.|Duma ni mnyama mwenye kasi zaidi.
🐭|mouse|panya|Animals|A tiny animal with a long tail.|The mouse is very small.|Panya ni mdogo sana.
🫏|donkey|punda|Animals|A strong animal with long ears that carries things.|The donkey carries water.|Punda anabeba maji.
🐫|camel|ngamia|Animals|An animal with humps that lives in the desert.|The camel lives in the desert.|Ngamia anaishi jangwani.
🐷|pig|nguruwe|Animals|A pink farm animal that says oink.|The pig likes mud.|Nguruwe anapenda matope.
🦉|owl|bundi|Animals|A bird with big eyes that is awake at night.|The owl wakes up at night.|Bundi huamka usiku.
🐢|tortoise|kobe|Animals|A slow animal with a hard shell.|The tortoise walks slowly.|Kobe anatembea polepole.
🐜|ant|sisimizi|Animals|A tiny insect that works very hard.|The ant is tiny but strong.|Sisimizi ni mdogo lakini ana nguvu.
💧|water|maji|Food|A clear drink we all need every day.|Please may I have some water?|Tafadhali naomba maji.
🥛|milk|maziwa|Food|A white drink that comes from cows.|I drink milk every morning.|Mimi hunywa maziwa kila asubuhi.
🍞|bread|mkate|Food|A food made from flour and baked in an oven.|I eat bread for breakfast.|Ninakula mkate wakati wa kifungua kinywa.
🍚|rice|wali|Food|Small white grains we cook and eat.|We are having rice for lunch.|Tunakula wali chakula cha mchana.
🍌|banana|ndizi|Food|A long yellow fruit.|The banana is yellow.|Ndizi ni ya manjano.
🥭|mango|embe|Food|A sweet, juicy fruit that grows on a tree.|This mango is sweet.|Embe hili ni tamu.
🍊|orange|chungwa|Food|A round, juicy fruit.|I peel the orange.|Ninamenya chungwa.
🍎|apple|tufaha|Food|A round, crunchy fruit.|An apple is good for you.|Tufaha ni zuri kwa afya.
🥚|egg|yai|Food|Food that comes from a chicken.|I had a boiled egg.|Nilikula yai la kuchemsha.
🍖|meat|nyama|Food|Food that comes from animals like cows and goats.|The meat is cooking.|Nyama inapikwa.
🍵|tea|chai|Food|A hot drink made with leaves.|Grandad drinks tea with milk.|Babu anakunywa chai ya maziwa.|In Britain, people love a cup of tea!
🍍|pineapple|nanasi|Food|A big, spiky fruit that is sweet inside.|The pineapple is juicy.|Nanasi lina maji mengi.
🍉|watermelon|tikiti maji|Food|A big green fruit that is red inside.|Watermelon is red inside.|Tikiti maji ni jekundu ndani.
🥥|coconut|nazi|Food|A hard brown fruit with white food and water inside.|The coconut fell from the tree.|Nazi imeanguka kutoka mtini.
🥔|potato|kiazi|Food|A vegetable that grows under the ground.|This potato is big.|Kiazi hiki ni kikubwa.
🌽|maize|mahindi|Food|A tall plant with yellow seeds we can roast.|We roast maize on the fire.|Tunachoma mahindi motoni.|In Britain it is often called sweetcorn.
🫘|beans|maharagwe|Food|Small seeds we cook and eat.|Beans make you strong.|Maharagwe yanakupa nguvu.
🍯|honey|asali|Food|A sweet, sticky food made by bees.|Bees make sweet honey.|Nyuki hutengeneza asali tamu.
🍪|biscuit|biskuti|Food|A small, sweet, crunchy snack.|Can I have a biscuit, please?|Naomba biskuti, tafadhali.|British children say biscuit; Americans say cookie.
🍲|soup|supu|Food|A hot food we eat with a spoon.|The soup is hot.|Supu ni ya moto.
🥕|carrot|karoti|Food|An orange vegetable that rabbits love.|Carrots are orange.|Karoti ni za rangi ya chungwa.
🍅|tomato|nyanya|Food|A round, red fruit we use in cooking.|The tomato is red.|Nyanya ni nyekundu.
🥣|porridge|uji|Food|A warm, soft breakfast food.|I have porridge in the morning.|Ninakunywa uji asubuhi.
🍽️|ugali|ugali|Food|A firm, filling food made from maize flour.|We eat ugali with sukuma wiki.|Tunakula ugali na sukuma wiki.
🫓|chapati|chapati|Food|A soft, round, flat bread.|Chapati is soft and tasty.|Chapati ni laini na tamu.
🧃|juice|juisi|Food|A drink made from fruit.|Orange juice is my favourite.|Juisi ya chungwa ndiyo ninayoipenda zaidi.|British spelling: favourite.
🍛|food|chakula|Food|What we eat to grow strong.|The food is ready!|Chakula kiko tayari!
👩|mum|mama|Family|Your mother.|My mum reads me a story.|Mama yangu ananisomea hadithi.|British children say mum; Americans say mom.
👨|dad|baba|Family|Your father.|My dad is tall.|Baba yangu ni mrefu.
👧|sister|dada|Family|A girl who has the same parents as you.|My sister is kind.|Dada yangu ni mpole.
👦|brother|kaka|Family|A boy who has the same parents as you.|My brother plays football.|Kaka yangu anacheza mpira.
👵|grandma|bibi|Family|The mother of your mum or dad.|Grandma tells good stories.|Bibi anasimulia hadithi nzuri.
👴|grandad|babu|Family|The father of your mum or dad.|Grandad has a garden.|Babu ana bustani.
👶|baby|mtoto mchanga|Family|A very young child.|The baby is sleeping.|Mtoto mchanga amelala.
🧒|child|mtoto|Family|A young boy or girl.|Every child loves to play.|Kila mtoto anapenda kucheza.
🤝|friend|rafiki|Family|Someone you like and play with.|You are my best friend.|Wewe ni rafiki yangu mpendwa.
🧑‍🏫|teacher|mwalimu|Family|A person who helps you learn at school.|Our teacher is kind.|Mwalimu wetu ni mpole.
👨‍👩‍👧|family|familia|Family|The people you live with and love.|I love my family.|Ninaipenda familia yangu.
👩‍🦱|aunt|shangazi|Family|The sister of your mum or dad.|My aunt visited us.|Shangazi yangu alitutembelea.
👨‍🦱|uncle|mjomba|Family|The brother of your mum or dad.|My uncle drives a lorry.|Mjomba wangu anaendesha lori.
🙂|head|kichwa|Body|The top part of your body with your face.|Put your hat on your head.|Vaa kofia kichwani.
👁️|eye|jicho|Body|What you see with.|I close one eye.|Ninafunga jicho moja.
👂|ear|sikio|Body|What you hear with.|I hear with my ears.|Ninasikia kwa masikio yangu.
👃|nose|pua|Body|What you smell with.|I smell with my nose.|Ninanusa kwa pua yangu.
👄|mouth|mdomo|Body|What you eat and talk with.|Open your mouth wide.|Fungua mdomo wako kwa upana.
✋|hand|mkono|Body|The part at the end of your arm.|Raise your hand.|Inua mkono wako.
🦵|leg|mguu|Body|What you stand and walk on.|I stand on one leg.|Ninasimama kwa mguu mmoja.
💇|hair|nywele|Body|What grows on your head.|My hair is curly.|Nywele zangu ni za kipilipili.
🦷|tooth|jino|Body|A small, hard, white thing in your mouth for biting.|My tooth fell out.|Jino langu limeng'oka.
🫃|tummy|tumbo|Body|The middle of your body where food goes.|My tummy is full.|Tumbo langu limejaa.
☝️|finger|kidole|Body|You have five on each hand.|I have ten fingers.|Nina vidole kumi.
🦿|knee|goti|Body|The part in the middle of your leg that bends.|I hurt my knee.|Niliumia goti.
🤷|shoulder|bega|Body|The top of your arm, next to your neck.|Touch your shoulders.|Gusa mabega yako.
🦒|neck|shingo|Body|The part between your head and shoulders.|A scarf keeps my neck warm.|Skafu inaipa shingo yangu joto.
🔴|red|nyekundu|Colours|The colour of tomatoes.|Tomatoes are red.|Nyanya ni nyekundu.|British spelling: colour, not color.
🔵|blue|bluu|Colours|The colour of the sky on a sunny day.|I have a blue pen.|Nina kalamu ya bluu.
🟢|green|kijani|Colours|The colour of grass and leaves.|Grass is green.|Nyasi ni za kijani.
🟡|yellow|manjano|Colours|The colour of the sun and bananas.|The sun is yellow.|Jua ni la manjano.
⚫|black|nyeusi|Colours|The colour of the night sky.|My shoes are black.|Viatu vyangu ni vyeusi.
⚪|white|nyeupe|Colours|The colour of milk and clouds.|Milk is white.|Maziwa ni meupe.
🟠|orange|rangi ya chungwa|Colours|The colour of carrots and oranges.|My ball is orange.|Mpira wangu ni wa rangi ya chungwa.
🩷|pink|waridi|Colours|A light red colour, like some flowers.|The flower is pink.|Ua ni la waridi.
🟣|purple|zambarau|Colours|A mix of red and blue.|Grapes can be purple.|Zabibu zinaweza kuwa za zambarau.
🟤|brown|kahawia|Colours|The colour of chocolate and tree trunks.|The tree trunk is brown.|Shina la mti ni la kahawia.
🩶|grey|kijivu|Colours|A mix of black and white, like an elephant.|The elephant is grey.|Tembo ni wa kijivu.|British spelling: grey. Americans write gray.
1️⃣|one|moja|Numbers|The number 1.|I have one nose.|Nina pua moja.
2️⃣|two|mbili|Numbers|The number 2.|I have two eyes.|Nina macho mawili.
3️⃣|three|tatu|Numbers|The number 3.|Count with me: one, two, three!|Hesabu nami: moja, mbili, tatu!
4️⃣|four|nne|Numbers|The number 4.|A cow has four legs.|Ng'ombe ana miguu minne.
5️⃣|five|tano|Numbers|The number 5.|I have five fingers on my hand.|Nina vidole vitano mkononi.
6️⃣|six|sita|Numbers|The number 6.|An ant has six legs.|Sisimizi ana miguu sita.
7️⃣|seven|saba|Numbers|The number 7.|There are seven days in a week.|Kuna siku saba katika wiki.
8️⃣|eight|nane|Numbers|The number 8.|A spider has eight legs.|Buibui ana miguu minane.
9️⃣|nine|tisa|Numbers|The number 9.|Count to nine.|Hesabu hadi tisa.
🔟|ten|kumi|Numbers|The number 10.|I have ten toes.|Nina vidole kumi vya miguu.
💯|one hundred|mia moja|Numbers|The number 100.|I can count to one hundred!|Ninaweza kuhesabu hadi mia moja!
🏠|house|nyumba|Home|A building where a family lives.|Our house has a red door.|Nyumba yetu ina mlango mwekundu.
🚪|door|mlango|Home|You open it to go in or out.|Please close the door.|Tafadhali funga mlango.
🪟|window|dirisha|Home|Glass in a wall that lets light in.|Open the window.|Fungua dirisha.
🛏️|bed|kitanda|Home|Where you sleep at night.|I go to bed at eight o'clock.|Ninaenda kulala saa mbili usiku.|Fun fact: in Kiswahili time, eight o'clock at night is "saa mbili usiku".
🪑|chair|kiti|Home|Something you sit on.|Sit on the chair.|Kaa kwenye kiti.
🍽️|table|meza|Home|A flat piece of furniture where we eat.|The food is on the table.|Chakula kiko mezani.
☕|cup|kikombe|Home|Something you drink from.|My cup is full of tea.|Kikombe changu kimejaa chai.
🍽️|plate|sahani|Home|A flat dish for food.|Wash your plate.|Osha sahani yako.
🥄|spoon|kijiko|Home|We use it to eat soup and porridge.|I eat soup with a spoon.|Ninakula supu kwa kijiko.
🍳|kitchen|jiko|Home|The room where food is cooked.|Mum is cooking in the kitchen.|Mama anapika jikoni.
🔑|key|ufunguo|Home|It opens a lock.|I lost my key.|Nimepoteza ufunguo wangu.
💡|lamp|taa|Home|It gives us light.|Switch on the lamp.|Washa taa.
🕰️|clock|saa|Home|It tells us the time.|The clock says nine o'clock.|Saa inaonyesha saa tatu.|In Kiswahili, nine o'clock in the morning is "saa tatu" — the day starts counting at sunrise!
🛌|pillow|mto|Home|A soft thing for your head in bed.|My pillow is soft.|Mto wangu ni laini.
🧣|blanket|blanketi|Home|It keeps you warm in bed.|The blanket keeps me warm.|Blanketi linanipa joto.
🛁|bathroom|bafu|Home|The room where you wash.|I wash in the bathroom.|Ninaoga bafuni.
📕|book|kitabu|School|Pages with words and pictures to read.|I am reading a book.|Ninasoma kitabu.
🖊️|pen|kalamu|School|You write with it using ink.|Write with your pen.|Andika kwa kalamu yako.
✏️|pencil|penseli|School|You write and draw with it.|My pencil is sharp.|Penseli yangu ina ncha kali.
🏫|school|shule|School|The place where children learn.|I walk to school.|Ninatembea kwenda shuleni.
🎒|bag|mkoba|School|You carry your books in it.|My books are in my bag.|Vitabu vyangu viko kwenye mkoba.
⚽|ball|mpira|School|A round toy you kick or throw.|Kick the ball!|Piga mpira teke!|In Britain, "football" means soccer.
📄|paper|karatasi|School|Thin sheets you write and draw on.|Draw on the paper.|Chora kwenye karatasi.
🔤|word|neno|School|Letters put together that mean something.|Say a new word.|Sema neno jipya.
📖|story|hadithi|School|A tale about people, animals or adventures.|Tell me a story.|Nisimulie hadithi.
🎵|song|wimbo|School|Words we sing to music.|Let's sing a song.|Tuimbe wimbo.
🖼️|picture|picha|School|A drawing or photo.|Look at the picture.|Tazama picha.
🪵|desk|dawati|School|A table you work at in class.|My desk is tidy.|Dawati langu ni safi.
🧑‍🎓|classroom|darasa|School|The room where a class learns.|Our classroom is bright.|Darasa letu lina mwanga.
☀️|sun|jua|Nature|The big bright star that gives us light in the day.|The sun is shining.|Jua linawaka.
🌙|moon|mwezi|Nature|It shines in the sky at night.|The moon is bright tonight.|Mwezi unang'aa usiku huu.
⭐|star|nyota|Nature|A tiny twinkling light in the night sky.|I can see a star.|Ninaona nyota.
🌧️|rain|mvua|Nature|Water that falls from the clouds.|It is raining.|Mvua inanyesha.
🌳|tree|mti|Nature|A tall plant with a trunk and leaves.|The tree is tall.|Mti ni mrefu.
🌸|flower|ua|Nature|The pretty, colourful part of a plant.|Smell the flower.|Nusa ua.
🏞️|river|mto|Nature|Water that flows across the land.|The river is wide.|Mto ni mpana.
🌊|sea|bahari|Nature|A huge area of salty water.|We swam in the sea.|Tuliogelea baharini.
⛰️|mountain|mlima|Nature|A very high hill.|Kilimanjaro is a big mountain.|Kilimanjaro ni mlima mkubwa.
🌌|sky|anga|Nature|The space above us where birds fly.|Birds fly in the sky.|Ndege wanaruka angani.
☁️|cloud|wingu|Nature|A soft white shape floating in the sky.|The cloud is white and fluffy.|Wingu ni jeupe na laini.
🌬️|wind|upepo|Nature|Moving air you can feel.|The wind is blowing.|Upepo unavuma.
🌱|grass|nyasi|Nature|Thin green plants that cover the ground.|The grass is wet.|Nyasi zimelowa.
🪨|stone|jiwe|Nature|A small, hard piece of rock.|This stone is heavy.|Jiwe hili ni zito.
🔥|fire|moto|Nature|Hot flames. Never touch it!|Fire is dangerous. Be careful!|Moto ni hatari. Kuwa mwangalifu!
🌈|rainbow|upinde wa mvua|Nature|Colourful stripes in the sky after rain.|Look at the rainbow!|Tazama upinde wa mvua!
🍃|leaf|jani|Nature|The flat green part of a tree.|The leaf is green.|Jani ni la kijani.
🌲|forest|msitu|Nature|A place with many, many trees.|Many animals live in the forest.|Wanyama wengi wanaishi msituni.
🏖️|sand|mchanga|Nature|Tiny bits of rock on the beach.|We built a sandcastle.|Tulijenga ngome ya mchanga.
👕|shirt|shati|Clothes|Clothes you wear on the top of your body.|My shirt is clean.|Shati langu ni safi.
👖|trousers|suruali|Clothes|Clothes that cover both your legs.|I wear trousers to school.|Ninavaa suruali kwenda shuleni.|In Britain we say trousers; Americans say pants.
👗|dress|gauni|Clothes|One piece of clothing with a top and a skirt.|She has a pretty dress.|Ana gauni zuri.
👟|shoes|viatu|Clothes|You wear them on your feet.|Put on your shoes.|Vaa viatu vyako.
🧢|hat|kofia|Clothes|You wear it on your head.|Wear a hat in the sun.|Vaa kofia juani.
🧦|socks|soksi|Clothes|Soft things you wear inside your shoes.|My socks are warm.|Soksi zangu zina joto.
🧶|jumper|sweta|Clothes|A warm, woolly top.|It's cold, wear a jumper.|Kuna baridi, vaa sweta.|In Britain we say jumper; Americans say sweater.
🧥|coat|koti|Clothes|A warm thing you wear outside.|Hang up your coat.|Tundika koti lako.
☂️|umbrella|mwavuli|Clothes|It keeps the rain off you.|Take an umbrella, it's raining.|Chukua mwavuli, mvua inanyesha.
🥾|wellies|buti|Clothes|Rubber boots for splashing in puddles.|I wear my wellies in the rain.|Ninavaa buti zangu mvua ikinyesha.|"Wellies" is short for wellington boots — a very British word!
😋|eat|kula|Actions|To put food in your mouth and swallow it.|Let's eat lunch.|Tule chakula cha mchana.
🥤|drink|kunywa|Actions|To swallow water, milk or juice.|Drink your water.|Kunywa maji yako.
😴|sleep|kulala|Actions|To rest with your eyes closed.|It's time to sleep.|Ni wakati wa kulala.
🏃|run|kukimbia|Actions|To move very fast on your feet.|I can run fast.|Ninaweza kukimbia haraka.
🚶|walk|kutembea|Actions|To move on your feet, step by step.|We walk to the park.|Tunatembea kwenda bustanini.
🦘|jump|kuruka|Actions|To push off the ground into the air.|Jump like a frog!|Ruka kama chura!
🤸|play|kucheza|Actions|To have fun with games and toys.|Let's play together.|Tucheze pamoja.
📚|read|kusoma|Actions|To look at words and understand them.|I like to read.|Ninapenda kusoma.
✍️|write|kuandika|Actions|To make letters and words with a pencil.|Write your name.|Andika jina lako.
🎤|sing|kuimba|Actions|To make music with your voice.|Birds sing in the morning.|Ndege huimba asubuhi.
💃|dance|kucheza ngoma|Actions|To move your body to music.|Let's dance to the music.|Tucheze ngoma.
🏊|swim|kuogelea|Actions|To move through water.|Fish can swim.|Samaki wanaweza kuogelea.
🗣️|talk|kuzungumza|Actions|To say words to someone.|Let's talk together.|Tuzungumze pamoja.
👂|listen|kusikiliza|Actions|To pay attention to sounds.|Listen carefully.|Sikiliza kwa makini.
👀|look|kutazama|Actions|To use your eyes to see something.|Look at me!|Nitazame!
😂|laugh|kucheka|Actions|The sound you make when something is funny.|The joke made me laugh.|Utani ule ulinichekesha.
😢|cry|kulia|Actions|When tears come from your eyes.|The baby is crying.|Mtoto analia.
🧼|wash|kuosha|Actions|To make something clean with water.|Wash your hands.|Osha mikono yako.
👩‍🍳|cook|kupika|Actions|To make food hot and ready to eat.|Dad likes to cook.|Baba anapenda kupika.
🪑|sit|kukaa|Actions|To rest on a chair or the floor.|Please sit down.|Tafadhali kaa chini.
🧍|stand|kusimama|Actions|To be up on your feet.|Stand up, please.|Simama, tafadhali.
👉|come|kuja|Actions|To move towards someone.|Come here, please.|Njoo hapa, tafadhali.
🚶‍➡️|go|kwenda|Actions|To move away to another place.|Let's go home.|Twende nyumbani.
🆘|help|kusaidia|Actions|To make things easier for someone.|Can you help me?|Unaweza kunisaidia?
📖|open|kufungua|Actions|To make something not closed.|Open your book.|Fungua kitabu chako.
😌|close|kufunga|Actions|To shut something.|Close your eyes.|Funga macho yako.
🖍️|draw|kuchora|Actions|To make a picture with a pencil or crayons.|I love to draw.|Ninapenda kuchora.
🧗|climb|kupanda|Actions|To go up something using your hands and feet.|Monkeys climb trees.|Tumbili hupanda miti.
🍬|share|kugawana|Actions|To give some of what you have to others.|Let's share the sweets.|Tugawane pipi.|In Britain we say sweets; Americans say candy.
😃|happy|furaha|Feelings|Feeling good and full of smiles.|I am happy today!|Nina furaha leo!
😞|sad|huzuni|Feelings|Feeling unhappy, like you might cry.|I feel sad.|Nina huzuni.
😠|angry|hasira|Feelings|Feeling cross and upset.|Take a deep breath when you are angry.|Vuta pumzi ndefu ukiwa na hasira.|"Cross" is a gentle British word for angry.
🥱|tired|kuchoka|Feelings|Feeling like you need a rest.|I am tired.|Nimechoka.
😨|scared|kuogopa|Feelings|Feeling afraid.|I am scared of the dark.|Ninaogopa giza.
🍽️|hungry|njaa|Feelings|When your tummy wants food.|I am hungry.|Nina njaa.
🥵|thirsty|kiu|Feelings|When you need a drink.|I am thirsty.|Nina kiu.
❤️|love|kupenda|Feelings|A big, warm feeling for someone.|I love you.|Nakupenda.
🐘|big|kubwa|Feelings|Not small; large.|The elephant is big.|Tembo ni mkubwa.
🐜|small|ndogo|Feelings|Not big; little.|The ant is small.|Sisimizi ni mdogo.
🌡️|hot|joto|Feelings|Very warm.|It is hot today.|Kuna joto leo.
🥶|cold|baridi|Feelings|Not warm at all.|The water is cold.|Maji ni baridi.
⚡|fast|haraka|Feelings|Moving very quickly.|The car is fast.|Gari linaenda haraka.
🐌|slow|polepole|Feelings|Not fast.|The tortoise is slow.|Kobe anaenda polepole.
👌|good|nzuri|Feelings|Nice and right.|Good job!|Kazi nzuri!
✨|clean|safi|Feelings|Not dirty.|My room is clean.|Chumba changu ni safi.
💝|kind|mkarimu|Feelings|Gentle and helpful to others.|Be kind to others.|Kuwa mkarimu kwa wengine.
🦸|brave|jasiri|Feelings|Not afraid to do something hard.|The lion is brave.|Simba ni jasiri.
🚗|car|gari|Transport|A machine with four wheels that drives on roads.|Dad drives the car.|Baba anaendesha gari.
🚌|bus|basi|Transport|A big vehicle that carries many people.|We take the bus to town.|Tunapanda basi kwenda mjini.
🚲|bicycle|baiskeli|Transport|It has two wheels and pedals.|I ride my bicycle.|Ninaendesha baiskeli yangu.
✈️|aeroplane|ndege|Transport|A machine that flies in the sky.|The aeroplane flies high.|Ndege inaruka juu.|In Britain we say aeroplane; Americans say airplane.
⛵|boat|mashua|Transport|It floats and sails on water.|The boat sails on the sea.|Mashua inasafiri baharini.
🚆|train|treni|Transport|A long vehicle that runs on rails.|The train is long.|Treni ni ndefu.
🏍️|motorbike|pikipiki|Transport|A bike with an engine.|The motorbike is noisy.|Pikipiki ina kelele.
🚚|lorry|lori|Transport|A big vehicle that carries heavy things.|The lorry carries sand.|Lori linabeba mchanga.|In Britain we say lorry; Americans say truck.
📅|Monday|Jumatatu|Time|The first school day of the week.|Today is Monday.|Leo ni Jumatatu.
📅|Tuesday|Jumanne|Time|The day after Monday.|On Tuesday we sing songs.|Jumanne tunaimba nyimbo.
📅|Wednesday|Jumatano|Time|The middle of the week.|Wednesday comes after Tuesday.|Jumatano inakuja baada ya Jumanne.
📅|Thursday|Alhamisi|Time|The day after Wednesday.|On Thursday I play football.|Alhamisi ninacheza mpira.
📅|Friday|Ijumaa|Time|The last school day of the week.|Friday is a happy day.|Ijumaa ni siku ya furaha.
📅|Saturday|Jumamosi|Time|The first day of the weekend.|On Saturday we visit Grandma.|Jumamosi tunamtembelea bibi.
📅|Sunday|Jumapili|Time|The last day of the weekend.|On Sunday we rest.|Jumapili tunapumzika.
📆|today|leo|Time|This day, right now.|Today is sunny.|Leo kuna jua.
⏭️|tomorrow|kesho|Time|The day after today.|See you tomorrow.|Tuonane kesho.
⏮️|yesterday|jana|Time|The day before today.|Yesterday I went to the park.|Jana nilienda bustanini.
🌄|morning|asubuhi|Time|The start of the day.|I eat breakfast in the morning.|Ninakula kifungua kinywa asubuhi.
🌆|evening|jioni|Time|The end of the day, before night.|We play in the evening.|Tunacheza jioni.
🌃|night|usiku|Time|When it is dark and we sleep.|The stars come out at night.|Nyota hutokea usiku.
🗓️|week|wiki|Time|Seven days.|A week has seven days.|Wiki ina siku saba.
"""

    val all: List<Word> by lazy {
        RAW.lines().map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { line ->
            val f = line.split("|").map { it.trim() }
            if (f.size < 7) null else Word(f[0], f[1], f[2], f[3], f[4], f[5], f[6], f.getOrElse(7) { "" })
        }
    }

    fun forAge(band: Int): List<Word> = if (band == 0) all.filter { it.cat in easy } else all

    fun search(query: String, cat: String?): List<Word> {
        val q = query.trim().lowercase()
        val base = if (cat == null) all else all.filter { it.cat == cat }
        if (q.isEmpty()) return base
        val starts = base.filter { it.en.lowercase().startsWith(q) || it.us.lowercase().startsWith(q) || it.sw.lowercase().startsWith(q) }
        val contains = base.filter {
            it !in starts && (it.en.lowercase().contains(q) || it.us.lowercase().contains(q) || it.sw.lowercase().contains(q) ||
                it.meaning.lowercase().contains(q))
        }
        return starts + contains
    }

    fun wordOfTheDay(): Word {
        val c = Calendar.getInstance()
        val idx = (c.get(Calendar.YEAR) * 400 + c.get(Calendar.DAY_OF_YEAR)) % all.size
        return all[idx]
    }

    /** Short single words, good for spelling games. */
    fun spellable(lang: Lang, band: Int): List<Word> = forAge(band).filter {
        val t = it.text(lang)
        t.length in 3..(if (band >= 2) 8 else 5) && t.all { ch -> ch.isLetter() }
    }
}
