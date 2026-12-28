"""Records Kiko's built-in Kenyan Kiswahili voice for every fixed line (see voice_lines.py), using Azure Speech.

Runs in GitHub Actions ("Record Kiswahili voice"), which holds the key. Needs numpy and ffmpeg, and:
  AZURE_SPEECH_KEY     the Speech resource key
  AZURE_SPEECH_REGION  its region, for example southafricanorth
  AZURE_VOICE          optional, sw-KE-ZuriNeural (woman) or sw-KE-RafikiNeural (man)
  LIMIT                optional, stop after this many clips (to try the voice first)
Only missing clips are made, so a stopped run can be started again. Azure's free tier allows 20 requests a minute.
"""
import os, re, subprocess, sys, time, urllib.error, urllib.request
from xml.sax.saxutils import escape
import numpy as np
from make_voice_clips import tidy
from voice_lines import collect_swahili, file_name

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets/voice/sw-KE")
GAP = float(os.environ.get("GAP", "3.1"))


def record(text, url, key, voice):
    ssml = f"<speak version='1.0' xml:lang='sw-KE'><voice name='{voice}'>{escape(text)}</voice></speak>"
    req = urllib.request.Request(url, ssml.encode("utf-8"), {
        "Ocp-Apim-Subscription-Key": key, "Content-Type": "application/ssml+xml",
        "X-Microsoft-OutputFormat": "raw-24khz-16bit-mono-pcm", "User-Agent": "talk-town"})
    for attempt in range(6):
        try:
            with urllib.request.urlopen(req, timeout=60) as r:
                return np.frombuffer(r.read(), "<i2").astype(np.float32) / 32768
        except urllib.error.HTTPError as e:
            if e.code in (401, 403): sys.exit("Azure refused the key. Check AZURE_SPEECH_KEY and that AZURE_SPEECH_REGION is the key's region.")
            if e.code == 400: raise
            time.sleep(15 * (attempt + 1))
        except OSError:
            time.sleep(15 * (attempt + 1))
    raise RuntimeError("Azure did not answer")


def main():
    key = os.environ.get("AZURE_SPEECH_KEY", "").strip()
    region = os.environ.get("AZURE_SPEECH_REGION", "").strip().lower().replace(" ", "")
    if not key or not region: sys.exit("Add the AZURE_SPEECH_KEY and AZURE_SPEECH_REGION secrets first.")
    if not re.fullmatch(r"[a-z0-9]+", region): sys.exit("AZURE_SPEECH_REGION should look like southafricanorth.")
    url = os.environ.get("AZURE_TEST_URL") or f"https://{region}.tts.speech.microsoft.com/cognitiveservices/v1"
    voice = os.environ.get("AZURE_VOICE") or "sw-KE-ZuriNeural"
    os.makedirs(OUT, exist_ok=True)
    lines = {file_name(k): v for k, v in collect_swahili().items()}
    for old in set(os.listdir(OUT)) - set(lines): os.remove(os.path.join(OUT, old))
    todo = [(f, t) for f, t in lines.items() if not os.path.exists(os.path.join(OUT, f))][:int(os.environ.get("LIMIT") or 0) or None]
    failed = 0
    for i, (f, t) in enumerate(todo):
        start = time.time()
        part = os.path.join(OUT, f + ".part")
        try:
            a = tidy(record(t if t[-1] in ".!?\"" else t[0].upper() + t[1:] + ".", url, key, voice))
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "f32le", "-ar", "24000", "-ac", "1", "-i", "-", "-c:a", "libopus",
                            "-b:a", "24k", "-application", "voip", "-f", "ogg", part], input=a.tobytes(), check=True)
            os.replace(part, os.path.join(OUT, f))
        except Exception as e:
            failed += 1
            print("FAILED", repr(t), e, flush=True)
            if failed > 20: sys.exit("Too many failures, stopping.")
        if i % 50 == 0: print(i, "/", len(todo), flush=True)
        time.sleep(max(0, GAP - (time.time() - start)))
    print("done", len(todo) - failed, "recorded,", failed, "failed", flush=True)


if __name__ == "__main__": main()
