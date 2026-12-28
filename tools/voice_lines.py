"""Collects the fixed English and Kiswahili lines Talk Town says, split into sentences, from the Kotlin sources.

key() and sentences() must stay the same as Clips.key() and Clips.sentences() in Clips.kt.
"""
import glob, os, re, unicodedata, hashlib

SRC = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/java/com/talktown/app")
SKIP = {"Setup.kt", "MicTest.kt", "Updater.kt", "Ui.kt", "Clips.kt", "Rewards.kt"}
# Recordings that came out unclear, and Swahili names an English voice should not say. The phone's voice says these.
UNCLEAR = """vroom vroom|aww|knee|walk|four|wow|phew|roar|gitega|tortoise|kobe the tortoise|aunt|lorry|hop like a frog|ho ho|eye
|start the clock|ugali|jambo|huye|maun|wau|msumbiji|misri|afrika|madagaska|aljeria|kameruni|ufaransa|uswidi|norwei|ugiriki|urusi
|marekani|kanada|meksiko|nyuzilandi|yaoundé|stockholm|bergen|ottawa|swakopmund|jina lako ni nani|kiswahili|uturuki|ureno|uingereza
|ujerumani|moroko|senegali|magari|vumbua|amerika kaskazini|tujifunze lugha gani kwanza|dire dawa|i4|porsche cayenne|abuja|osaka"""
UNCLEAR = {x.strip() for x in UNCLEAR.replace("\n", "").split("|")}
LIT = re.compile(r'"((?:[^"\\\n]|\\.)*)"')
SW = set("""ni na ya wa kwa la za cha vya hii hiki hili huyu wewe mimi yako yangu wako wangu lako langu katika kutoka gani nini
sana tena hebu gari kubwa mtu watu mtoto mungu yesu hana ana nina una tuna lenye yenye mwenye kama kisha lakini hapana ndiyo bado
kabisa zuri vizuri moja mbili tatu nne tano sita saba nane tisa kumi wapi nani ili kila hakuna rangi neno sasa pamoja jambo asante
tafadhali rafiki leo siku chagua cha kufanya kutambua sehemu dunia kuhesabu kuzidisha jina lako tujifunze lugha kwanza injini huvuta turbo wala supachaja kiingereza ulaya kusini hulima nyingi kiswahili""".split())
EN = set("""the a an is are you your my it its i to of and in on for with what who how which can we he she they his her was were do
does did this that from has have had yes no please thank not let's look say go be at by me when where why there them our up one two
hello good very i'm it's don't good try well done that's you're wow""".split())


def clean(t):
    t = "".join(" " if unicodedata.category(c) in ("So", "Cn") or c in "\ufe0f\u200d" else c for c in t)
    return t.replace("’", "'")


def key(t):
    """Letters, digits and apostrophes only, plus a final ? so questions keep their own tune."""
    t = clean(t).strip()
    if re.search(r"[+×÷=%<>_/−*#&@]", t) or re.search(r"\d\s*-|-\s*\d", t):
        return ""
    k = " ".join("".join(c if c.isalnum() or c == "'" else " " for c in t.lower()).split())
    return k + "?" if k and re.search(r"\?[\"”')]*$", t) else k


def sentences(t):
    return [s for s in re.split(r"(?<=[.!?])\s+|(?<=[.!?][\"”])\s+", clean(t).strip()) if key(s)]


def file_name(k):
    return hashlib.sha1(k.encode("utf-8")).hexdigest()[:12] + ".ogg"


def words():
    s = open(os.path.join(SRC, "Words.kt"), encoding="utf-8").read()
    for line in s.split('"""')[1].strip().splitlines():
        f = [x.strip() for x in line.split("|")]
        if len(f) >= 7:
            yield from (f[1], f[4], f[5], *f[7:8])


def swahili_words():
    s = open(os.path.join(SRC, "Words.kt"), encoding="utf-8").read()
    for line in s.split('"""')[1].strip().splitlines():
        f = [x.strip() for x in line.split("|")]
        if len(f) >= 7:
            yield from (f[2], f[6])


def literals():
    vocab_en, vocab_sw = set(EN), set(SW)
    for w in words(): vocab_en |= set(key(w).rstrip("?").split())
    for w in swahili_words(): vocab_sw |= set(key(w).rstrip("?").split())
    for f in sorted(glob.glob(SRC + "/*.kt")):
        if os.path.basename(f) in SKIP: continue
        s = re.sub(r'""".*?"""', '""', open(f, encoding="utf-8").read(), flags=re.S)
        for m in LIT.finditer(s):
            raw = m.group(1)
            if "$" in raw or "{" in raw or ";" in raw: continue
            before, after = s[max(0, m.start() - 12):m.start()], s[m.end():m.end() + 6]
            t = raw.replace('\\"', '"').replace("\\n", " ").replace("\\'", "'")
            if "\\" in t or not re.search(r"[A-Za-z]", t): continue
            toks = key(t).rstrip("?").split()
            if not toks or t.startswith("•") or "(?" in t or "[" in t or t.startswith("Deprecated"): continue
            if len(toks) > 2 and all(len(w) <= 4 for w in toks) and t == t.lower() and t[-1] not in ".!?,": continue  # letter sounds to listen for
            if (len(toks) > 5 and t == t.lower() and t[-1] not in ".!?") or re.fullmatch(r"[a-z]{2}-[A-Z]{2}|[\d. ]+", t): continue
            if before.endswith('" sw '): continue
            if not after.startswith(" sw "):
                en = sum(w in vocab_en for w in toks); sw = sum(w in vocab_sw for w in toks)
                names = os.path.basename(f) in ("CarData.kt", "Spot.kt", "Geo.kt") and sw == 0 and t[0].isupper()
                if (sw >= en and sw) or (en == 0 and len(toks) > 1 and not names): continue
                # One bare word is only spoken when it is a proper word, not a setting name.
                if len(toks) == 1 and not names and not (en and (t[0].isupper() or t[-1] in ".!?")): continue
            yield t


def collect():
    """key -> the sentence as written, first spelling wins."""
    out = {}
    for t in list(words()) + list(literals()):
        for s in sentences(t):
            s = " ".join(s.split()).strip()
            if key(s).rstrip("?") not in UNCLEAR: out.setdefault(key(s), s)
    return out


def swahili_literals():
    """The Kiswahili half of every English/Kiswahili pair, and lines that stand alone in Kiswahili."""
    files = [f for f in sorted(glob.glob(SRC + "/*.kt")) if os.path.basename(f) not in SKIP]
    texts = [(os.path.basename(f), re.sub(r'""".*?"""', '""', open(f, encoding="utf-8").read(), flags=re.S)) for f in files]
    pairs = []  # certain pairs: tr("english", "kiswahili") and "english" sw "kiswahili"
    for _, s in texts:
        pairs += re.findall(r'\btr\(\s*"((?:[^"\\\n]|\\.)*)"\s*,\s*"((?:[^"\\\n]|\\.)*)"', s)
        pairs += re.findall(r'"((?:[^"\\\n]|\\.)*)" sw "((?:[^"\\\n]|\\.)*)"', s)
    en_vocab, sw_vocab = set(EN), set(SW)
    for w in words(): en_vocab |= set(key(w).rstrip("?").split())
    for w in swahili_words(): sw_vocab |= set(key(w).rstrip("?").split())
    for e, w in pairs:
        if "$" not in e + w:
            en_vocab |= set(key(e).rstrip("?").split()); sw_vocab |= set(key(w).rstrip("?").split())
    sure = {w for _, w in pairs}
    for _, s in texts:
        for m in LIT.finditer(s):
            raw = m.group(1)
            if "$" in raw or "{" in raw or "(?" in raw or "[" in raw or raw.startswith("•"): continue
            t = raw.replace('\\"', '"').replace("\\n", " ").replace("\\'", "'")
            toks = key(t).rstrip("?").split()
            if "\\" in t or ";" in t or not toks or not re.search(r"[A-Za-z]", t): continue
            if raw not in sure:
                en = sum(w in en_vocab and w not in sw_vocab for w in toks)
                sw = sum(w in sw_vocab and w not in en_vocab for w in toks)
                if sw <= en: continue
                if len(toks) == 1 and not t[0].isupper(): continue
                if len(toks) > 5 and t == t.lower() and t[-1] not in ".!?": continue
            yield t


def collect_swahili():
    out = {}
    for t in list(swahili_words()) + list(swahili_literals()):
        for s in sentences(t):
            s = " ".join(s.split()).strip()
            out.setdefault(key(s), s)
    return out


if __name__ == "__main__":
    import sys
    for k, v in (collect_swahili() if "sw" in sys.argv else collect()).items(): print(v)
