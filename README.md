# 🏘️ Talk Town

A colourful, fully **offline** Android app that helps children aged **1–10** speak **British English** and **Kiswahili**. Kiko the parrot 🦜 guides them around town: they talk with him, look up words, answer questions, win stars, and play games.

## What's inside

| Place | What the child does |
|---|---|
| 🤗 **Friend's Corner** | The child chooses a friend (Lulu the bunny, Leo the lion cub, Tumi the monkey or Bolt the robot), drawn and animated by the app. The friend has a higher, child-like voice, asks polite questions, tells jokes and Kiswahili riddles, and plays high five, tickles, a touching game, dancing and a treasure catch with sounds and vibration. A voice wave shows the child they are being heard. Saying a favourite colour paints the whole app that colour. |
| ☕ **Talk Café** | Real conversations with Kiko (meeting a friend, the market, school, feelings, family, weather) in English or Kiswahili. Kiko asks, the child answers out loud (or taps an answer), and Kiko grades the answer, praises it, and shows a model sentence. |
| 📖 **Word House** | A built-in bilingual **dictionary / kamusi** with 240+ words. You can search in either language, each word has a meaning, example sentences in both languages, spoken audio and British English tips (jumper, lorry, biscuit, mum…). |
| 🎤 **Say It!** | Pronunciation practice for words and full sentences, scored with 1–3 stars. |
| 🏫 **Quiz School** | Auto-generated graded quizzes: picture → word, listen → picture, translate, fill the gap. Difficulty follows the child's age group. |
| 📚 **Story Corner** | Illustrated bilingual stories read aloud (including a Swahili proverb), followed by comprehension questions. |
| 🌍 **World Explorer** | 57 countries with their flag, capital, another city, continent and a fact, shown on a real map that works offline. Games: flags, capital cities, find it on the map, and a mix. It starts with East Africa. Map outlines come from Natural Earth (public domain). |
| ⏱️ **Quick Spot and Car Garage** | A timed naming game with 87 built-in car photos, including a "Sports and rare cars" set. The Car Garage shows one car at a time and reads out its engine facts: turbo, supercharger or neither, horsepower and top speed. |
| 🎡 **Games Park** | Memory Match, Bubble Pop, Spell It! and **Kiko Says** (a get-up-and-move listening game). |
| 🌟 **Sticker Album** | One new sticker for every 10 stars, plus a 🎁 daily gift, a 🔥 daily streak and a ✨ Word of the Day on the home screen. |
| 🔒 **Grown-ups' Corner** | Behind a maths gate. It shows a progress report and lets you change age group, learning focus and voice speed. It also checks offline voices and listening, checks for updates and resets progress. |

### Age groups
- 🐣 **1–3 Tiny Talkers:** easy topics, 2-choice questions, gentle grading, and tap answers by default.
- 🐥 **4–6 Little Explorers:** 3 choices, plus speaking and sentences.
- 🦅 **7–10 Super Speakers:** 4 choices, longer spelling words, translation and fill-the-gap questions, and stricter pronunciation marking.

## Hands-free conversations
In Talk Café and Say It!, Kiko speaks and then listens automatically, so the child doesn't press any buttons. If the child starts talking while Kiko is speaking, Kiko stops and listens. Answers are marked and Kiko moves on by himself. If a child stays quiet, Kiko asks once more and then waits for a tap on the microphone. Grown-ups can turn off interrupting in Grown-ups' Corner.

## Voices, colour and quiet voices
- Each part of the town uses its own voice where the phone has more than one: Kiko, the friend (higher pitch), a teacher voice for maths and quizzes, and a slower storyteller.
- The child's colour can be changed in Friend's Corner or Grown-ups' Corner.
- **Quiet-voice boost (experimental, Android 13+, off by default)** in Grown-ups' Corner: Talk Town records the microphone itself, turns soft voices up and passes that sound to the speech service. If the service will not accept it, the app goes back to normal listening by itself.

## British and American English
Pick 🇬🇧 British, 🇺🇸 American or both. Word House shows both words (biscuit / cookie, lorry / truck) and plays both accents. Either word is accepted as a correct answer.

## Offline
On first start, **Language setup** asks for the microphone and opens the voice installer. On Android 13+ it also starts the offline listening downloads by itself and shows a ✅ as each one finishes. When an offline pack is missing and the phone is online, listening uses the internet instead.

Everything (words, stories, conversations, games and progress) is stored inside the app. The app uses the phone's own text-to-speech and speech recognition. **For the best results, install these once while you're online:**
- **Voices:** Settings → Text-to-speech → Speech Services by Google → Install voice data → *English (United Kingdom)* and *Swahili*.
- **Listening:** Google app / Voice input → Offline speech recognition → download *English (UK)* and *Swahili*.

If listening isn't available for a language, the app switches to tap-the-answer mode so play carries on.

## Kiko's recorded voice
Fixed British English lines are recorded clips in `app/src/main/assets/voice/en-GB`, played by `Clips.kt`. They were generated with the Kokoro voice "Emma" (Apache 2.0). Lines that change (the child's name, sums), American English and Kiswahili use the phone's own voice.
After changing any wording, run `python3 tools/make_voice_clips.py <model folder>` (setup is described at the top of that file) to record the new lines. A line without a clip is spoken by the phone. Kiswahili lines are recorded with an Azure Kenyan voice by the "Record Kiswahili voice" action, which needs the repository secrets `AZURE_SPEECH_KEY` and `AZURE_SPEECH_REGION`. To add another language, put its clips in `assets/voice/<tag>`, for example `sw-KE`, using the same file names.

## Updates
Every push to `main` triggers GitHub Actions (`.github/workflows/build-release.yml`), which builds a signed APK and publishes it as a **GitHub Release** (`v1.0.<build number>`).
Whenever the phone is online, the app checks the latest release. If there is a newer version, a pop-up offers **Update now**, downloads the APK and opens Android's installer. The first time, Android asks the grown-up to allow Talk Town to install updates.

## Signing (important before sharing widely)
By default, builds are signed with the bundled development keystore in `keystore/`. Because this repository is public, add your own private key before you give the app to other families:
1. `keytool -genkeypair -keystore release.jks -alias talktown -keyalg RSA -keysize 2048 -validity 10000`
2. In GitHub → Settings → Secrets and variables → Actions, add `KEYSTORE_BASE64` (output of `base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

Android only installs updates signed with the same key. Changing the key later means uninstalling the app and installing it again, so pick your key early.

## Building locally
Open the project in Android Studio (Hedgehog or newer), or run `./gradlew assembleDebug`. It needs JDK 17 and Android SDK 35. The minimum supported Android version is 6.0 (API 23).

## Project layout
```
app/src/main/java/com/talktown/app/
  MainActivity.kt   navigation, update pop-up, onboarding, town map
  Core.kt           progress, text-to-speech, speech recognition, grading
  Updater.kt        GitHub-release self-updater
  Words.kt          English ↔ Kiswahili dictionary
  Content.kt        Talk Café conversations, stories, quiz generator
  Learn.kt          Word House, Talk Café, Say It!, Quiz School, Story Corner
  Games.kt          Memory Match, Bubble Pop, Spell It!, Kiko Says
  Rewards.kt        Sticker Album, Grown-ups' Corner
  Ui.kt             colours, Kiko, buttons, mic, confetti
```

## Photo credits
The car photos in `app/src/main/assets/cars/` come from Wikimedia Commons and are used under their free licences (mostly CC BY-SA). The photographer and licence for each photo are listed in `app/src/main/assets/cars/CREDITS.txt` and inside the app under Grown-ups' Corner → Car photos. Those photos keep their own licences.
