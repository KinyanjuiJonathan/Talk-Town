"""Records Kiko's built-in British voice for every fixed line (see voice_lines.py).

Needs: pip install sherpa-onnx==1.12.26 numpy, ffmpeg, and the unpacked model
https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-multi-lang-v1_0.tar.bz2
(the older kokoro-en-v0_19 adds a stray vowel to single words: "pig" comes out as "piggy")
Run:   python3 make_voice_clips.py path/to/kokoro-multi-lang-v1_0
Only missing clips are made, and clips for lines that have gone are deleted.
"""
import os, subprocess, sys
import numpy as np
from voice_lines import collect, file_name

EMMA = 21
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets/voice/en-GB")


def tidy(a):
    """Trims silence, evens out the loudness and leaves a short pause at the end."""
    a = np.asarray(a, dtype=np.float32)
    loud = np.flatnonzero(np.abs(a) > 0.01)
    if len(loud) == 0: raise ValueError("silent")
    a = a[max(0, loud[0] - 960):loud[-1] + 2400]
    voiced = a[np.abs(a) > 0.02]
    a = a * min(0.11 / float(np.sqrt(np.mean(voiced ** 2))), 0.95 / float(np.abs(a).max()))
    return np.concatenate([a, np.zeros(3000, np.float32)])


def main(d):
    import sherpa_onnx
    m = sherpa_onnx.OfflineTtsModelConfig(kokoro=sherpa_onnx.OfflineTtsKokoroModelConfig(
        model=d + "/model.onnx", voices=d + "/voices.bin", tokens=d + "/tokens.txt", data_dir=d + "/espeak-ng-data",
        lexicon=d + "/lexicon-gb-en.txt," + d + "/lexicon-zh.txt"), num_threads=2)
    tts = sherpa_onnx.OfflineTts(sherpa_onnx.OfflineTtsConfig(model=m))
    os.makedirs(OUT, exist_ok=True)
    lines = {file_name(k): v for k, v in collect().items()}
    for old in set(os.listdir(OUT)) - set(lines): os.remove(os.path.join(OUT, old))
    todo = [(f, t) for f, t in lines.items() if not os.path.exists(os.path.join(OUT, f))]
    for i, (f, t) in enumerate(todo):
        say = t if t[-1] in ".!?\"" else t[0].upper() + t[1:] + "."
        a = tts.generate(say, sid=EMMA, speed=1.0)
        part = os.path.join(OUT, f + ".part")
        try:
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "f32le", "-ar", str(a.sample_rate), "-ac", "1", "-i", "-",
                            "-c:a", "libopus", "-b:a", "24k", "-application", "voip", "-f", "ogg", part], input=tidy(a.samples).tobytes(), check=True)
            os.replace(part, os.path.join(OUT, f))
        except Exception as e: print("FAILED", repr(t), e, flush=True)
        if i % 100 == 0: print(i, "/", len(todo), flush=True)
    print("done", flush=True)


if __name__ == "__main__": main(sys.argv[1].rstrip("/"))
