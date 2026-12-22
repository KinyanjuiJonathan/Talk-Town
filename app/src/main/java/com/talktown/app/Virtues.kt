package com.talktown.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// ================================================================ Good Heart — Christian virtues through Bible stories

private class Both(val en: String, val sw: String) { val text: String get() = tr(en, sw) }
private infix fun String.sw(other: String) = Both(this, other)

private class Choice(val question: Both, val good: Both, val other: List<Both>, val why: Both)

private class Virtue(
    val id: String,
    val emoji: String,
    val name: Both,
    val meaning: Both,
    /** Where the story is in the Bible. */
    val storyRef: String,
    val storyTitle: Both,
    val story: List<Pair<String, Both>>,
    /** A Bible verse reference with its message in simple words for a child (not an exact quotation). */
    val verseRef: String,
    val verse: Both,
    val choices: List<Choice>,
    val promise: Both,
    val challenge: Both,
    val prayer: Both,
)

private val virtues = listOf(
    Virtue("kindness", "🤲", "Kindness" sw "Wema",
        "Kindness means helping others and being gentle, even when it is not easy." sw "Wema ni kuwasaidia wengine na kuwa mpole, hata kama si rahisi.",
        "Luke 10:25–37", "The Good Samaritan" sw "Msamaria Mwema", listOf(
            "🛤️" to ("A man was walking along a road. Robbers hurt him and left him on the ground." sw "Mtu mmoja alikuwa akitembea njiani. Wanyang'anyi walimuumiza na kumwacha chini."),
            "🚶" to ("Two people came by. They saw him, but they walked past." sw "Watu wawili walipita. Walimwona, lakini wakaendelea na safari."),
            "🫏" to ("Then a man from Samaria came. He stopped and felt sorry for the hurt man." sw "Kisha akaja mtu kutoka Samaria. Alisimama na kumhurumia mtu aliyeumia."),
            "🩹" to ("He cleaned the man's wounds, put him on his donkey and took him to a safe house." sw "Alimsafisha vidonda, akampandisha juu ya punda wake na kumpeleka mahali salama."),
            "💛" to ("Jesus said, \"Go and be kind like that.\"" sw "Yesu alisema, \"Nenda ukafanye wema kama huo.\""),
        ),
        "Ephesians 4:32", "Be kind to each other and forgive each other." sw "Muwe wema ninyi kwa ninyi, na msameheane.",
        listOf(
            Choice("A new child is sitting alone at school. What do you do?" sw "Mtoto mgeni amekaa peke yake shuleni. Utafanya nini?",
                "I say hello and ask them to play." sw "Nitamsalimia na kumwomba tucheze.",
                listOf("I walk past." sw "Nitapita tu.", "I laugh with my friends." sw "Nitacheka na marafiki zangu."),
                "Kind people notice when someone is alone and help them feel welcome." sw "Watu wema humwona aliye peke yake na kumkaribisha."),
            Choice("Your friend falls and hurts a knee. What do you do?" sw "Rafiki yako ameanguka na kuumia goti. Utafanya nini?",
                "I help my friend up and call a grown-up." sw "Nitamsaidia kuinuka na kumwita mtu mzima.",
                listOf("I keep playing." sw "Nitaendelea kucheza.", "I say it is not my problem." sw "Nitasema si shida yangu."),
                "The Good Samaritan stopped to help. We can stop and help too." sw "Msamaria Mwema alisimama kusaidia. Nasi tunaweza kusimama kusaidia."),
        ),
        "I will be kind today." sw "Leo nitakuwa mwema.",
        "Do one kind thing for someone today without being asked." sw "Leo mfanyie mtu jambo moja jema bila kuambiwa.",
        "Dear God, help me to be kind to everyone. Amen." sw "Mungu mpendwa, nisaidie kuwa mwema kwa kila mtu. Amina."),

    Virtue("sharing", "🍞", "Sharing" sw "Kugawana",
        "Sharing means giving some of what you have to others." sw "Kugawana ni kuwapa wengine sehemu ya ulicho nacho.",
        "John 6:1–14", "The boy who shared his lunch" sw "Mvulana aliyegawa chakula chake", listOf(
            "👥" to ("A very big crowd came to listen to Jesus. They became hungry." sw "Umati mkubwa sana ulikuja kumsikiliza Yesu. Wakawa na njaa."),
            "🧒" to ("A boy had five small loaves of bread and two fish." sw "Mvulana mmoja alikuwa na mikate mitano midogo na samaki wawili."),
            "🤲" to ("He gave his lunch to Jesus to share." sw "Alimpa Yesu chakula chake ili kigawanywe."),
            "🙏" to ("Jesus thanked God for the food and gave it to the people." sw "Yesu alimshukuru Mungu kwa chakula, kisha akawapa watu."),
            "🧺" to ("Everyone ate until they were full, and twelve baskets were left over!" sw "Kila mtu alikula akashiba, na vikapu kumi na viwili vikabaki!"),
        ),
        "Hebrews 13:16", "Do not forget to do good and to share with others." sw "Msisahau kutenda mema na kugawana na wengine.",
        listOf(
            Choice("You have two biscuits. Your friend has none. What do you do?" sw "Una biskuti mbili. Rafiki yako hana. Utafanya nini?",
                "I give one to my friend." sw "Nitampa rafiki yangu moja.",
                listOf("I eat both quickly." sw "Nitakula zote haraka.", "I hide them." sw "Nitazificha."),
                "When we share, there is enough joy for everyone." sw "Tunapogawana, furaha inatosha kwa wote."),
            Choice("Your little sister wants a turn with your toy. What do you do?" sw "Dada yako mdogo anataka zamu ya kuchezea kichezeo chako. Utafanya nini?",
                "I let her have a turn." sw "Nitampa zamu.",
                listOf("I say no, it is mine." sw "Nitakataa, ni changu.", "I take it to another room." sw "Nitakipeleka chumba kingine."),
                "The boy shared his lunch, and many people were helped." sw "Mvulana aligawa chakula chake, na watu wengi wakasaidika."),
        ),
        "I will share what I have." sw "Nitagawana nilicho nacho.",
        "Share a snack or a toy with someone today." sw "Leo gawana chakula au kichezeo na mtu.",
        "Dear God, thank you for all I have. Help me to share. Amen." sw "Mungu mpendwa, asante kwa yote niliyo nayo. Nisaidie kugawana. Amina."),

    Virtue("thankfulness", "🙏", "Thankfulness" sw "Shukrani",
        "Being thankful means remembering to say thank you to God and to people." sw "Kuwa na shukrani ni kukumbuka kumshukuru Mungu na watu.",
        "Luke 17:11–19", "The man who came back to say thank you" sw "Mtu aliyerudi kushukuru", listOf(
            "🧍" to ("Ten men were very sick. They called out, \"Jesus, please help us!\"" sw "Wanaume kumi walikuwa wagonjwa sana. Walipaza sauti, \"Yesu, tafadhali tusaidie!\""),
            "✨" to ("Jesus healed them, and they all became well." sw "Yesu aliwaponya, nao wote wakapona."),
            "🏃" to ("Nine of them ran off. They forgot to say thank you." sw "Tisa kati yao walikimbia. Walisahau kushukuru."),
            "🙇" to ("One man came back. He thanked Jesus with all his heart." sw "Mmoja alirudi. Alimshukuru Yesu kwa moyo wake wote."),
            "💛" to ("Jesus was glad that he remembered to say thank you." sw "Yesu alifurahi kwa kuwa alikumbuka kushukuru."),
        ),
        "1 Thessalonians 5:18", "Give thanks in everything." sw "Shukuruni kwa kila jambo.",
        listOf(
            Choice("Mum cooks your favourite food. What do you say?" sw "Mama amepika chakula unachokipenda. Utasema nini?",
                "Thank you, Mum!" sw "Asante, Mama!",
                listOf("I say nothing and eat." sw "Sitasema kitu, nitakula tu.", "I ask for something else." sw "Nitaomba kitu kingine."),
                "Saying thank you shows love to the person who helped you." sw "Kusema asante kunaonyesha upendo kwa aliyekusaidia."),
            Choice("You wake up to a sunny new day. What can you do?" sw "Umeamka na siku mpya yenye jua. Unaweza kufanya nini?",
                "I thank God for the new day." sw "Nitamshukuru Mungu kwa siku mpya.",
                listOf("I complain that it is morning." sw "Nitalalamika kuwa ni asubuhi.", "I stay cross all day." sw "Nitakuwa na hasira siku nzima."),
                "Every day is a gift, and we can thank God for it." sw "Kila siku ni zawadi, nasi tunaweza kumshukuru Mungu."),
        ),
        "I will say thank you." sw "Nitasema asante.",
        "Say thank you to three different people today." sw "Leo washukuru watu watatu tofauti.",
        "Dear God, thank you for my family, my food and this day. Amen." sw "Mungu mpendwa, asante kwa familia yangu, chakula changu na siku hii. Amina."),

    Virtue("forgiveness", "🤗", "Forgiveness" sw "Msamaha",
        "Forgiving means you stop being cross with someone who is sorry, and you love them again." sw "Kusamehe ni kuacha hasira kwa aliyeomba msamaha, na kumpenda tena.",
        "Luke 15:11–32", "The son who came home" sw "Mwana aliyerudi nyumbani", listOf(
            "💰" to ("A son asked his father for his money and went far away." sw "Mwana mmoja alimwomba baba yake mali yake, akaenda mbali."),
            "🎉" to ("He spent all the money on silly things. Soon he had nothing." sw "Alitumia mali yote kwa mambo ya kipuuzi. Punde hakuwa na kitu."),
            "🐷" to ("He was hungry and sad. He said, \"I will go home and say sorry.\"" sw "Alikuwa na njaa na huzuni. Akasema, \"Nitarudi nyumbani niombe msamaha.\""),
            "🏃" to ("His father saw him far away and ran to hug him." sw "Baba yake alimwona akiwa mbali, akakimbia kumkumbatia."),
            "🤗" to ("The father forgave him and made a big feast. God forgives us like that." sw "Baba alimsamehe na kufanya karamu kubwa. Mungu hutusamehe hivyo."),
        ),
        "Colossians 3:13", "Forgive each other, just as the Lord forgave you." sw "Sameheaneni, kama Bwana alivyowasamehe ninyi.",
        listOf(
            Choice("Your friend broke your crayon and says sorry. What do you do?" sw "Rafiki yako amevunja kalamu yako ya rangi na kuomba msamaha. Utafanya nini?",
                "I say, \"I forgive you.\"" sw "Nitasema, \"Nimekusamehe.\"",
                listOf("I break something of theirs." sw "Nitavunja kitu chake.", "I never play with them again." sw "Sitacheza naye tena."),
                "Forgiving makes friends again and makes your heart light." sw "Kusamehe hurudisha urafiki na kuufanya moyo wako kuwa mwepesi."),
            Choice("You did something wrong at home. What do you do?" sw "Umekosea nyumbani. Utafanya nini?",
                "I say sorry and tell the truth." sw "Nitaomba msamaha na kusema ukweli.",
                listOf("I hide and say nothing." sw "Nitajificha na kunyamaza.", "I blame my brother." sw "Nitamlaumu kaka yangu."),
                "The son came home and said sorry, and his father forgave him." sw "Mwana alirudi akaomba msamaha, na baba yake akamsamehe."),
        ),
        "I will forgive and say sorry." sw "Nitasamehe na kuomba msamaha.",
        "If someone says sorry today, answer, \"I forgive you.\"" sw "Mtu akikuomba msamaha leo, mjibu, \"Nimekusamehe.\"",
        "Dear God, thank you for forgiving me. Help me to forgive others. Amen." sw "Mungu mpendwa, asante kwa kunisamehe. Nisaidie kuwasamehe wengine. Amina."),

    Virtue("courage", "🦁", "Courage" sw "Ujasiri",
        "Courage means doing the right thing even when you feel afraid, because God is with you." sw "Ujasiri ni kufanya jambo jema hata ukiogopa, kwa sababu Mungu yu pamoja nawe.",
        "1 Samuel 17", "David and Goliath" sw "Daudi na Goliathi", listOf(
            "🗿" to ("A giant soldier called Goliath frightened everyone." sw "Askari mkubwa sana aitwaye Goliathi aliwaogopesha wote."),
            "🐑" to ("David was a young shepherd boy. He looked after sheep." sw "Daudi alikuwa mvulana mchungaji. Alichunga kondoo."),
            "🙏" to ("David said, \"God will help me.\"" sw "Daudi alisema, \"Mungu atanisaidia.\""),
            "🪨" to ("He took five smooth stones and his sling." sw "Alichukua mawe matano laini na kombeo lake."),
            "🎯" to ("With one stone, the giant fell. David was brave because he trusted God." sw "Kwa jiwe moja, jitu lilianguka. Daudi alikuwa jasiri kwa sababu alimtumaini Mungu."),
        ),
        "Joshua 1:9", "Be strong and brave. Do not be afraid, for God is with you wherever you go." sw "Uwe hodari na jasiri. Usiogope, kwa maana Mungu yu pamoja nawe kila uendako.",
        listOf(
            Choice("It is your first day in a new class and you feel shy. What do you do?" sw "Ni siku yako ya kwanza darasa jipya na unaona haya. Utafanya nini?",
                "I take a deep breath and say hello." sw "Nitavuta pumzi na kusalimia.",
                listOf("I hide behind the door." sw "Nitajificha nyuma ya mlango.", "I refuse to go in." sw "Nitakataa kuingia."),
                "God is with you, so you can be brave in new places." sw "Mungu yu pamoja nawe, kwa hiyo unaweza kuwa jasiri mahali papya."),
            Choice("Some children are teasing a smaller child. What do you do?" sw "Watoto wengine wanamchokoza mtoto mdogo. Utafanya nini?",
                "I tell them to stop and I get a teacher." sw "Nitawaambia waache, kisha nimwite mwalimu.",
                listOf("I join in." sw "Nitajiunga nao.", "I watch and laugh." sw "Nitatazama na kucheka."),
                "It takes courage to stand up for someone small, like David did." sw "Inahitaji ujasiri kumtetea aliye mdogo, kama Daudi alivyofanya."),
        ),
        "I will be brave, for God is with me." sw "Nitakuwa jasiri, kwa maana Mungu yu pamoja nami.",
        "Try one new thing today that you felt shy to do." sw "Leo jaribu jambo moja jipya uliloliogopa.",
        "Dear God, when I am afraid, help me to be brave. Amen." sw "Mungu mpendwa, ninapoogopa, nisaidie kuwa jasiri. Amina."),

    Virtue("honesty", "💬", "Honesty" sw "Ukweli",
        "Honesty means telling the truth and not taking what is not yours." sw "Ukweli ni kusema kweli na kutochukua kisicho chako.",
        "Luke 19:1–10", "Zacchaeus in the tree" sw "Zakayo juu ya mti", listOf(
            "💰" to ("Zacchaeus collected money from people, and he took more than he should." sw "Zakayo alikusanya fedha kutoka kwa watu, naye alichukua zaidi ya ilivyostahili."),
            "🌳" to ("He was short, so he climbed a tree to see Jesus." sw "Alikuwa mfupi, kwa hiyo alipanda mti ili amwone Yesu."),
            "👋" to ("Jesus looked up and said, \"Zacchaeus, come down. I am coming to your house.\"" sw "Yesu alitazama juu akasema, \"Zakayo, shuka. Nitakuja nyumbani kwako.\""),
            "😊" to ("Zacchaeus was so happy. He wanted to do what is right." sw "Zakayo alifurahi sana. Alitaka kutenda haki."),
            "🤝" to ("He said, \"I will give back what I took, and even more.\"" sw "Akasema, \"Nitarudisha nilichochukua, na hata zaidi.\""),
        ),
        "Ephesians 4:25", "Stop telling lies. Tell each other the truth." sw "Acheni uongo. Kila mtu aseme kweli na mwenzake.",
        listOf(
            Choice("You broke a cup by mistake. Mum asks what happened. What do you say?" sw "Umevunja kikombe kwa bahati mbaya. Mama anauliza nini kimetokea. Utasema nini?",
                "I broke it. I am sorry." sw "Nimekivunja. Samahani.",
                listOf("The cat did it." sw "Paka ndiye amevunja.", "I do not know." sw "Sijui."),
                "Telling the truth is brave, and people can trust you." sw "Kusema ukweli ni ujasiri, na watu wanaweza kukuamini."),
            Choice("You find some money on the classroom floor. What do you do?" sw "Umeokota pesa sakafuni darasani. Utafanya nini?",
                "I give it to the teacher." sw "Nitampa mwalimu.",
                listOf("I put it in my pocket." sw "Nitaiweka mfukoni.", "I buy sweets with it." sw "Nitanunua pipi."),
                "Honest people give back what is not theirs, like Zacchaeus did." sw "Watu wa kweli hurudisha kisicho chao, kama Zakayo alivyofanya."),
        ),
        "I will tell the truth." sw "Nitasema ukweli.",
        "Tell the truth all day today, even when it is hard." sw "Leo sema ukweli siku nzima, hata kama ni vigumu.",
        "Dear God, help me to always tell the truth. Amen." sw "Mungu mpendwa, nisaidie kusema ukweli kila wakati. Amina."),

    Virtue("obedience", "👂", "Obedience" sw "Utii",
        "Obedience means listening to God and to your parents, and doing what is right." sw "Utii ni kumsikiliza Mungu na wazazi wako, na kutenda yaliyo mema.",
        "Genesis 6–9", "Noah builds the ark" sw "Nuhu ajenga safina", listOf(
            "🔨" to ("God told Noah to build a very big boat called an ark." sw "Mungu alimwambia Nuhu ajenge mashua kubwa sana iitwayo safina."),
            "👂" to ("It was hard work, but Noah listened and obeyed." sw "Ilikuwa kazi ngumu, lakini Nuhu alisikiliza na kutii."),
            "🦒" to ("The animals came in, two by two." sw "Wanyama waliingia, wawili wawili."),
            "🌧️" to ("The rain came, and everyone in the ark was safe." sw "Mvua ilinyesha, na wote waliokuwa ndani ya safina walikuwa salama."),
            "🌈" to ("Afterwards God put a rainbow in the sky as a promise." sw "Baadaye Mungu aliweka upinde wa mvua angani kama ahadi."),
        ),
        "Ephesians 6:1", "Children, obey your parents, for this is right." sw "Enyi watoto, watiini wazazi wenu, kwa maana hili ni jema.",
        listOf(
            Choice("Dad says it is time to switch off the tablet. What do you do?" sw "Baba anasema ni wakati wa kuzima tableti. Utafanya nini?",
                "I switch it off straight away." sw "Nitaizima mara moja.",
                listOf("I pretend I did not hear." sw "Nitajifanya sikusikia.", "I shout and cry." sw "Nitapiga kelele na kulia."),
                "Listening the first time shows love and respect." sw "Kusikiliza mara ya kwanza kunaonyesha upendo na heshima."),
            Choice("Mum asks you to tidy your toys. What do you do?" sw "Mama anakuomba upange vichezeo vyako. Utafanya nini?",
                "I tidy them up with a smile." sw "Nitavipanga kwa tabasamu.",
                listOf("I say I will do it tomorrow." sw "Nitasema nitafanya kesho.", "I leave them on the floor." sw "Nitaviacha sakafuni."),
                "Noah obeyed even when the job was big. We can obey in small things." sw "Nuhu alitii hata kazi ilipokuwa kubwa. Nasi tunaweza kutii katika mambo madogo."),
        ),
        "I will listen and obey." sw "Nitasikiliza na kutii.",
        "Today, do what your parent asks the first time." sw "Leo fanya unachoambiwa na mzazi wako mara ya kwanza.",
        "Dear God, help me to listen and obey with a happy heart. Amen." sw "Mungu mpendwa, nisaidie kusikiliza na kutii kwa moyo wa furaha. Amina."),

    Virtue("love", "❤️", "Love" sw "Upendo",
        "Love means caring for others the way God cares for you." sw "Upendo ni kuwajali wengine kama Mungu anavyokujali.",
        "Mark 10:13–16", "Jesus and the children" sw "Yesu na watoto", listOf(
            "👨‍👩‍👧" to ("Mothers and fathers brought their children to see Jesus." sw "Akina mama na baba waliwaleta watoto wao kwa Yesu."),
            "✋" to ("Some of his friends said, \"Go away. Jesus is busy.\"" sw "Baadhi ya rafiki zake walisema, \"Ondokeni. Yesu ana shughuli.\""),
            "🗣️" to ("But Jesus said, \"Let the children come to me.\"" sw "Lakini Yesu alisema, \"Waacheni watoto waje kwangu.\""),
            "🤗" to ("He took the children in his arms and blessed them." sw "Aliwakumbatia watoto na kuwabariki."),
            "❤️" to ("Jesus loves every child, and that means you too." sw "Yesu anampenda kila mtoto, na wewe pia."),
        ),
        "1 John 4:19", "We love because God loved us first." sw "Sisi tunapenda kwa sababu Mungu alitupenda kwanza.",
        listOf(
            Choice("Grandma looks tired. How can you show love?" sw "Bibi anaonekana amechoka. Utaonyeshaje upendo?",
                "I give her a hug and bring her some water." sw "Nitamkumbatia na kumletea maji.",
                listOf("I make a lot of noise." sw "Nitapiga kelele nyingi.", "I ask her for sweets." sw "Nitamwomba pipi."),
                "Love is shown by small, caring actions." sw "Upendo huonyeshwa kwa matendo madogo ya kujali."),
            Choice("A child nobody plays with wants to join your game. What do you do?" sw "Mtoto asiyechezewa na mtu anataka kujiunga na mchezo wenu. Utafanya nini?",
                "I say, \"Come and play with us!\"" sw "Nitasema, \"Njoo tucheze pamoja!\"",
                listOf("I say there is no space." sw "Nitasema hakuna nafasi.", "I run away." sw "Nitakimbia."),
                "Jesus welcomed every child. We can welcome others too." sw "Yesu aliwakaribisha watoto wote. Nasi tunaweza kuwakaribisha wengine."),
        ),
        "God loves me, and I will love others." sw "Mungu ananipenda, nami nitawapenda wengine.",
        "Tell someone in your family, \"I love you,\" and give them a hug." sw "Mwambie mtu wa familia yako, \"Nakupenda,\" kisha umkumbatie.",
        "Dear God, thank you for loving me. Help me to love others. Amen." sw "Mungu mpendwa, asante kwa kunipenda. Nisaidie kuwapenda wengine. Amina."),
)

/** Which virtues the child has finished (one heart each). */
object VirtueStore {
    var done by mutableStateOf<Set<String>>(emptySet())
        private set
    private var loaded = false
    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        done = ctx.getSharedPreferences("talktown", Context.MODE_PRIVATE).getStringSet("virtuesDone", emptySet())?.toSet() ?: emptySet()
    }
    fun finish(ctx: Context, id: String) {
        done = done + id
        ctx.getSharedPreferences("talktown", Context.MODE_PRIVATE).edit().putStringSet("virtuesDone", done).apply()
    }
}

@Composable
fun VirtuesScreen(app: TalkTownState, back: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { VirtueStore.load(ctx) }
    var open by remember { mutableStateOf<Virtue?>(null) }
    val v = open
    if (v != null) { VirtueLesson(app, v) { open = null }; return }
    val hearts = VirtueStore.done.size
    SkyBackground(top = Color(0xFFFFE3B0), bottom = Color(0xFFFFFAF0)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Good Heart", "Moyo Mwema"), "🕊️", back, app.progress.stars)
            Column(Modifier.padding(16.dp)) {
                Kiko(tr("Let's grow a good heart! Each story teaches something Jesus wants us to do.", "Tukuze moyo mwema! Kila hadithi inafundisha jambo ambalo Yesu anataka tufanye."))
                Spacer(Modifier.height(10.dp))
                WhiteCard(Modifier.fillMaxWidth()) {
                    Text(tr("My heart garden", "Bustani ya moyo wangu"), fontWeight = FontWeight.ExtraBold, color = Palette.Grape, fontSize = 17.sp)
                    Text(virtues.joinToString(" ") { if (it.id in VirtueStore.done) "🌸" else "🌱" }, fontSize = 30.sp)
                    Text(tr("$hearts of ${virtues.size} flowers have grown.", "Maua $hearts kati ya ${virtues.size} yamechanua."), fontSize = 14.sp, color = Palette.Ink)
                }
                Spacer(Modifier.height(12.dp))
                virtues.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { item ->
                            val done = item.id in VirtueStore.done
                            Column(
                                Modifier.weight(1f).padding(vertical = 6.dp).shadow(6.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                                    .background(if (done) Color(0xFFE7F8EA) else Color.White).clickable { open = item }.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(item.emoji, fontSize = 46.sp)
                                Text(item.name.text, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, textAlign = TextAlign.Center)
                                Text(if (done) "🌸 " + tr("Done", "Imekamilika") else item.storyTitle.text, fontSize = 13.sp,
                                    color = if (done) Palette.Grass else Palette.Ink.copy(alpha = 0.7f), textAlign = TextAlign.Center)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

@Composable
private fun VirtueLesson(app: TalkTownState, v: Virtue, back: () -> Unit) {
    val ctx = LocalContext.current
    val lang = AppLang.lang
    // 0 meaning, 1 story, 2 choices, 3 promise, 4 challenge
    var stage by remember(v) { mutableIntStateOf(0) }
    var page by remember(v) { mutableIntStateOf(0) }
    var qi by remember(v) { mutableIntStateOf(0) }
    var picked by remember(v) { mutableStateOf<String?>(null) }
    var heard by remember(v) { mutableStateOf<String?>(null) }
    var saidIt by remember(v) { mutableStateOf(false) }
    val talker = remember(v) { Talker(app) }
    val cel = rememberCelebration()
    DisposableEffect(v) { onDispose { talker.cancel() } }
    val choice = v.choices.getOrNull(qi)
    val options = remember(v, qi) { choice?.let { (it.other + it.good).shuffled() } ?: emptyList() }
    val micOn = app.listener.available && app.micGranted()

    LaunchedEffect(v, stage, page, qi) {
        delay(300)
        when (stage) {
            0 -> talker.say(v.name.text + ". " + v.meaning.text, lang, false)
            1 -> talker.say(v.story[page].second.text, lang, false)
            2 -> choice?.let { talker.say(it.question.text, lang, false) }
            3 -> talker.say(
                tr("The Bible teaches us: ", "Biblia inatufundisha: ") + v.verse.text + " " + tr("Now say with me: ", "Sasa sema pamoja nami: ") + v.promise.text,
                lang, micOn,
                onHeard = { h ->
                    heard = h.first()
                    saidIt = true
                    talker.say(Grader.praise(lang), lang, false)
                },
            )
            else -> talker.say(tr("Your heart challenge: ", "Zoezi la moyo wako: ") + v.challenge.text, lang, false)
        }
    }

    SkyBackground(top = Color(0xFFFFE3B0), bottom = Color(0xFFFFFAF0)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(v.name.text, v.emoji, back, app.progress.stars)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when (stage) {
                    0 -> {
                        Text(v.emoji, fontSize = 110.sp)
                        Text(v.name.text, fontSize = 36.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                        Spacer(Modifier.height(8.dp))
                        WhiteCard(Modifier.fillMaxWidth()) {
                            Text(v.meaning.text, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Palette.Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.height(16.dp))
                        FunButton(tr("📖 Hear the story", "📖 Sikiliza hadithi"), Palette.Orange, Modifier.fillMaxWidth()) { stage = 1 }
                    }
                    1 -> {
                        val (emoji, text) = v.story[page]
                        Text(v.storyTitle.text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Grape, textAlign = TextAlign.Center)
                        Text(tr("From the Bible: ${v.storyRef}", "Kutoka kwenye Biblia: ${v.storyRef}"), fontSize = 13.sp, color = Palette.Ink.copy(alpha = 0.7f))
                        Spacer(Modifier.height(8.dp))
                        WhiteCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(emoji, fontSize = 110.sp)
                                Text(text.text, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Palette.Ink, textAlign = TextAlign.Center)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("${page + 1} / ${v.story.size}", fontWeight = FontWeight.Bold, color = Palette.Ink)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            FunButton("◀", Palette.Sea, Modifier.weight(1f), enabled = page > 0) { page-- }
                            FunButton("🔊", Palette.Orange, Modifier.weight(1f)) { app.say(text.text, lang) }
                            FunButton("▶", Palette.Grass, Modifier.weight(1f)) { if (page + 1 < v.story.size) page++ else stage = 2 }
                        }
                    }
                    2 -> if (choice != null) {
                        Kiko(tr("What would you do?", "Wewe ungefanya nini?"))
                        Spacer(Modifier.height(8.dp))
                        WhiteCard(Modifier.fillMaxWidth()) {
                            Text(choice.question.text, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                        }
                        Spacer(Modifier.height(8.dp))
                        options.forEach { o ->
                            val state = when { picked == null -> 0; o === choice.good -> 1; o.text == picked -> 2; else -> 0 }
                            OptionTile(o.text, state, false, Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                if (picked == null) {
                                    picked = o.text
                                    val right = o === choice.good
                                    if (right) app.progress.addStars(1)
                                    talker.say((if (right) Grader.praise(lang) else tr("Let's think again. A good heart would say: ", "Tufikiri tena. Moyo mwema ungesema: ") + choice.good.text) + " " + choice.why.text, lang, false)
                                }
                            }
                        }
                        if (picked != null) {
                            Text(choice.why.text, fontSize = 17.sp, color = Palette.Grape, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
                            FunButton(tr("Next ▶", "Endelea ▶"), Palette.Grass, Modifier.fillMaxWidth()) {
                                picked = null
                                if (qi + 1 < v.choices.size) qi++ else stage = 3
                            }
                        }
                    }
                    3 -> {
                        Text("📖", fontSize = 70.sp)
                        WhiteCard(Modifier.fillMaxWidth()) {
                            Text(tr("The Bible teaches us", "Biblia inatufundisha") + " (${v.verseRef})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Palette.Orange)
                            Text(v.verse.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                            Text(tr("In simple words for children. Read the full verse together in your Bible.", "Kwa maneno rahisi kwa watoto. Someni mstari kamili pamoja kwenye Biblia yenu."),
                                fontSize = 12.sp, color = Palette.Ink.copy(alpha = 0.6f))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(tr("Say it with Kiko:", "Sema pamoja na Kiko:"), fontWeight = FontWeight.Bold, color = Palette.Ink)
                        Text("“${v.promise.text}”", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Palette.Grape, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        if (micOn && !saidIt) TurnIndicator(app, talker.phase, lang)
                        heard?.let { Text(tr("I heard: ", "Nimesikia: ") + it, fontSize = 14.sp, color = Palette.Ink) }
                        Spacer(Modifier.height(12.dp))
                        FunButton(tr("Next ▶", "Endelea ▶"), Palette.Grass, Modifier.fillMaxWidth()) { stage = 4 }
                    }
                    else -> {
                        Text("🌱", fontSize = 80.sp)
                        Text(tr("Your heart challenge", "Zoezi la moyo wako"), fontSize = 24.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                        WhiteCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Text(v.challenge.text, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Palette.Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                        WhiteCard(Modifier.fillMaxWidth().padding(vertical = 8.dp).clickable { app.say(v.prayer.text, lang) }) {
                            Text(tr("🙏 A short prayer (tap to hear)", "🙏 Sala fupi (gusa kusikiliza)"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Palette.Orange)
                            Text(v.prayer.text, fontSize = 19.sp, color = Palette.Ink)
                        }
                        Spacer(Modifier.height(10.dp))
                        FunButton(tr("✅ I will do it!", "✅ Nitafanya!"), Palette.Grass, Modifier.fillMaxWidth(), fontSize = 22) {
                            if (v.id !in VirtueStore.done) { VirtueStore.finish(ctx, v.id); app.progress.addStars(5) }
                            cel.fire()
                            talker.say(tr("Wonderful! A new flower has grown in your heart garden.", "Vizuri sana! Ua jipya limechanua kwenye bustani ya moyo wako."), lang, false, onSpoken = { back() })
                        }
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
        CelebrationLayer(cel)
    }
}
