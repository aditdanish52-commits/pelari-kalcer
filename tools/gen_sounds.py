"""Synthesizes the mod's small sounds (everything except the song) and writes sounds.json."""
import json, os, subprocess, tempfile, wave
import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src/main/resources/assets/pelarikalcer/sounds")
SR = 44100
rng = np.random.default_rng(7)


def t(d):
    return np.arange(int(SR * d)) / SR


def env(n, a=0.005, r=0.08):
    e = np.ones(n)
    ai, ri = max(1, int(a * SR)), max(1, int(r * SR))
    e[:ai] = np.linspace(0, 1, ai)
    e[-ri:] *= np.linspace(1, 0, ri)
    return e


def tone(freq, d, shape="sine"):
    x = t(d)
    ph = 2 * np.pi * np.cumsum(np.broadcast_to(freq, x.shape)) / SR
    if shape == "square":
        return np.sign(np.sin(ph)) * 0.6
    if shape == "tri":
        return 2 / np.pi * np.arcsin(np.sin(ph))
    if shape == "saw":
        return 2 * ((ph / (2 * np.pi)) % 1) - 1
    return np.sin(ph)


def save(name, y, gain=0.8):
    y = np.asarray(y, dtype=float)
    y = y / (np.max(np.abs(y)) + 1e-9) * gain
    with tempfile.TemporaryDirectory() as d:
        w = os.path.join(d, "a.wav")
        with wave.open(w, "wb") as f:
            f.setnchannels(1); f.setsampwidth(2); f.setframerate(SR)
            f.writeframes((y * 32767).astype(np.int16).tobytes())
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", w, "-c:a", "libvorbis", "-q:a", "5", os.path.join(OUT, name + ".ogg")], check=True)


def blip():
    d = 0.055
    y = tone(np.linspace(720, 860, int(SR * d)), d, "square") * 0.5 + tone(np.linspace(1440, 1700, int(SR * d)), d) * 0.3
    return y * env(len(y), 0.002, 0.03)


def beep():
    d = 0.18
    return (tone(880, d) + 0.3 * tone(1760, d)) * env(int(SR * d), 0.003, 0.05)


def go():
    # a referee whistle: a trilling high tone
    d = 0.75
    x = t(d)
    f = 2600 + 120 * np.sin(2 * np.pi * 28 * x)
    y = tone(f, d) + 0.25 * tone(f * 2, d) + 0.08 * rng.standard_normal(len(x))
    return y * env(len(x), 0.01, 0.15) * (0.75 + 0.25 * np.sin(2 * np.pi * 28 * x))


def boing():
    d = 0.5
    x = t(d)
    f = 180 + 260 * np.exp(-x * 9) + 25 * np.sin(2 * np.pi * 14 * x) * np.exp(-x * 4)
    y = tone(f, d) + 0.4 * tone(f * 2.01, d, "tri")
    return y * np.exp(-x * 5) * env(len(x), 0.002, 0.05)


def notes(seq, shape="tri", bright=0.3):
    out = []
    for f, d in seq:
        if f == 0:
            out.append(np.zeros(int(SR * d))); continue
        y = tone(f, d, shape) + bright * tone(f * 2, d) + 0.15 * tone(f * 3, d)
        out.append(y * env(len(y), 0.01, min(0.12, d * 0.5)))
    return np.concatenate(out)


def win():
    C, E, G, C2 = 523.25, 659.25, 783.99, 1046.5
    return notes([(C, 0.12), (E, 0.12), (G, 0.12), (C2, 0.22), (0, 0.04), (G, 0.1), (C2, 0.5)], "square", 0.15)


def lose():
    # "wah wah wah waaah", each step sliding down
    parts = []
    for f0, d in [(392, 0.32), (370, 0.32), (349, 0.32), (330, 0.9)]:
        x = t(d)
        f = f0 * (1 - 0.03 * x / d)
        if d > 0.5:
            f = f * (1 + 0.02 * np.sin(2 * np.pi * 6 * x))
        y = tone(f, d, "saw") * 0.6 + tone(f, d) * 0.6
        # a soft low-pass by moving average for a muted brass feel
        k = 12
        y = np.convolve(y, np.ones(k) / k, mode="same")
        parts.append(y * env(len(x), 0.03, 0.1))
    return np.concatenate(parts)


def medal():
    d = 0.9
    x = t(d)
    y = np.zeros(len(x))
    for i, f in enumerate([1318.5, 1568, 2093]):
        s = int(i * 0.07 * SR)
        seg = tone(f, d - i * 0.07) * np.exp(-np.arange(len(x) - s) / SR * 5)
        y[s:] += seg[:len(x) - s]
    return y * env(len(x), 0.002, 0.1)


def foul():
    a = go()[: int(SR * 0.28)]
    gap = np.zeros(int(SR * 0.08))
    return np.concatenate([a, gap, a])


def grow():
    d = 0.7
    x = t(d)
    f = 140 * np.power(2.6, x / d)
    y = tone(f, d, "tri") + 0.3 * tone(f * 1.5, d)
    y *= 1 + 0.3 * np.sin(2 * np.pi * 9 * x)
    return y * env(len(x), 0.02, 0.12)


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn, g in [("blip", blip, 0.6), ("beep", beep, 0.8), ("go", go, 0.75), ("boing", boing, 0.85), ("win", win, 0.7),
                        ("lose", lose, 0.75), ("medal", medal, 0.7), ("foul", foul, 0.75), ("grow", grow, 0.7)]:
        save(name, fn(), g)
    sounds = {
        "theme": {"sounds": [{"name": "pelarikalcer:theme", "stream": True, "attenuation_distance": 32}],
                  "subtitle": "subtitles.pelarikalcer.theme"},
    }
    for n in ["blip", "beep", "go", "boing", "win", "lose", "medal", "foul", "grow"]:
        sounds[n] = {"sounds": [{"name": "pelarikalcer:" + n}], "subtitle": "subtitles.pelarikalcer." + n}
    with open(os.path.join(os.path.dirname(OUT), "sounds.json"), "w") as f:
        json.dump(sounds, f, indent=2)
    print("sounds written")


if __name__ == "__main__":
    main()
