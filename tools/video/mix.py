# Soundtrack for the Pelari Kalcer showcase (60 s). The song plays only in the opening and the closing;
# everything between is music synthesized here, with the mod's own sound effects placed on the action.
import subprocess, numpy as np
from scipy.signal import lfilter, butter

SR = 44100
DUR = 60.0
N = int(SR * DUR)
SND = '/home/user/pelari-kalcer/src/main/resources/assets/pelarikalcer/sounds/'
SONG = '/home/user/pelari-kalcer/reference/song-panggil-aku-pelari-kalcer.mp3'
rng = np.random.default_rng(7)

def load(path):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', path, '-f', 'f32le', '-ac', '2', '-ar', str(SR), '-'],
                         capture_output=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2).copy()

mix = np.zeros((N, 2), np.float32)

def put(sig, t, gain=1.0, pan=0.0):
    if sig.ndim == 1:
        sig = np.stack([sig * (1 - max(0, pan)), sig * (1 + min(0, pan))], 1)
    i = int(t * SR)
    if i >= N: return
    j = min(N, i + len(sig))
    mix[i:j] += sig[:j - i] * gain

def env(n, a=0.005, r=None, dec=None):
    t = np.arange(n) / SR
    e = np.minimum(1, t / max(a, 1e-4))
    if dec: e *= np.exp(-t / dec)
    if r:
        k = int(r * SR)
        if k < n: e[-k:] *= np.linspace(1, 0, k)
    return e

def lp(x, f, order=2):
    b, a = butter(order, f / (SR / 2), 'low'); return lfilter(b, a, x)

def hp(x, f, order=2):
    b, a = butter(order, f / (SR / 2), 'high'); return lfilter(b, a, x)

def osc(kind, freq, dur, vib=0.0, vibf=5.0):
    t = np.arange(int(dur * SR)) / SR
    f = freq * (1 + vib * np.sin(2 * np.pi * vibf * t))
    ph = np.cumsum(f) / SR
    if kind == 'sin': return np.sin(2 * np.pi * ph)
    if kind == 'saw': return 2 * (ph % 1) - 1
    if kind == 'sq': return np.sign(np.sin(2 * np.pi * ph))
    if kind == 'tri': return 2 * np.abs(2 * (ph % 1) - 1) - 1

def note(n):  # midi -> Hz
    return 440 * 2 ** ((n - 69) / 12)

# ---------------- drums
def kick(d=0.35, f0=140, f1=42):
    t = np.arange(int(d * SR)) / SR
    f = f1 + (f0 - f1) * np.exp(-t * 28)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 9)

def snare(d=0.22):
    n = int(d * SR); t = np.arange(n) / SR
    return (hp(rng.standard_normal(n), 1200) * 0.6 + np.sin(2 * np.pi * 190 * t) * 0.5) * np.exp(-t * 18)

def hat(d=0.05, open_=False):
    n = int((0.18 if open_ else d) * SR); t = np.arange(n) / SR
    return hp(rng.standard_normal(n), 7000) * np.exp(-t * (14 if open_ else 70)) * 0.5

def clap(d=0.2):
    n = int(d * SR); t = np.arange(n) / SR
    x = hp(rng.standard_normal(n), 900)
    e = np.exp(-t * 22) + 0.6 * np.exp(-np.maximum(0, t - 0.012) * 40) * (t > 0.012)
    return x * e * 0.6

# ---------------- 1. stinger 0..1.2: riser into a hit
def stinger():
    d = 1.05; n = int(d * SR); t = np.arange(n) / SR
    noise = rng.standard_normal(n)
    out = np.zeros(n)
    # sweeping band of noise
    for k in range(0, n, 2048):
        seg = noise[k:k + 2048]
        fc = 300 + 6000 * (k / n) ** 2
        out[k:k + len(seg)] = lp(hp(seg, max(60, fc * 0.5)), min(18000, fc * 1.8))
    out *= (t / d) ** 2 * 0.5
    put(out, 0.05, 0.7)
    boom = kick(0.9, 120, 35) * 1.0
    put(boom, 1.1, 0.9)
    chord = sum(osc('saw', note(m), 1.2) for m in (62, 66, 69, 74)) / 4
    put(lp(chord, 2500) * env(len(chord), 0.004, dec=0.35), 1.1, 0.35)
    put(hat(open_=True), 1.1, 0.5)

# ---------------- 2. "ngobrol" groove: lofi funk, 96 bpm
def groove(t0, t1, bpm=96):
    beat = 60 / bpm
    chords = [(57, 60, 64, 67), (53, 57, 60, 64), (55, 59, 62, 65), (52, 55, 59, 62)]  # Am7 Fmaj7 G7 Em7
    bass = [45, 41, 43, 40]
    t = t0; bar = 0
    while t < t1:
        c = chords[bar % 4]
        # rhodes: sine + soft 2nd harmonic, tremolo
        for off, ln in ((0, 1.6), (2.5, 1.2)):
            d = ln * beat
            sig = sum(osc('sin', note(m), d) + 0.25 * osc('sin', note(m) * 2, d) for m in c) / len(c)
            sig *= env(len(sig), 0.01, r=0.15, dec=0.9) * (1 + 0.15 * np.sin(2 * np.pi * 5 * np.arange(len(sig)) / SR))
            if t + off * beat < t1: put(sig, t + off * beat, 0.22, pan=-0.15)
        # bass line
        for off, m in ((0, 0), (1.5, 0), (2, 7), (3, 12), (3.5, 10)):
            d = 0.45 * beat
            sig = lp(osc('saw', note(bass[bar % 4] + m), d), 500) * env(int(d * SR), 0.005, r=0.05)
            if t + off * beat < t1: put(sig, t + off * beat, 0.32)
        # drums: boom-bap, swung hats
        for b in range(4):
            tb = t + b * beat
            if tb >= t1: break
            if b in (0, 2): put(kick(0.3, 110, 45), tb, 0.55)
            if b == 2 and bar % 2: put(kick(0.3, 110, 45), tb + beat * 0.75, 0.35)
            if b in (1, 3): put(snare(), tb, 0.28)
            put(hat(), tb, 0.12, 0.3); put(hat(), tb + beat * 0.6, 0.08, 0.3)
        t += 4 * beat; bar += 1

# ---------------- 3. race track: 172 bpm breakbeat with saw bass and a square lead
def race(t0, t1, bpm=172):
    beat = 60 / bpm
    prog = [50, 50, 46, 48]  # D D Bb C
    lead = [74, 77, 81, 79, 77, 74, 72, 74, 77, 79, 81, 84, 81, 79, 77, 76]
    t = t0; bar = 0
    while t < t1:
        root = prog[bar % 4]
        # breakbeat pattern over two beats x2: K . S . . K S .
        pat = [('k', 0), ('s', 1), ('k', 1.5), ('s', 3), ('k', 2.75)]
        for kind, off in pat:
            tb = t + off * beat
            if tb >= t1: continue
            if kind == 'k': put(kick(0.25, 150, 48), tb, 0.6)
            else: put(snare(0.18), tb, 0.36)
        for e8 in range(8):
            tb = t + e8 * beat / 2
            if tb < t1: put(hat(), tb, 0.1 if e8 % 2 else 0.16, 0.25)
        # rolling saw bass in eighths, octave jumps
        for e8 in range(8):
            tb = t + e8 * beat / 2
            if tb >= t1: break
            m = root + (12 if e8 % 2 else 0)
            d = beat / 2 * 0.9
            sig = lp(osc('saw', note(m - 12), d) + 0.5 * osc('saw', note(m - 12) * 1.005, d), 900)
            put(sig * env(len(sig), 0.003, r=0.03), tb, 0.22)
        # lead: square, 16th-ish phrase every other bar
        if bar >= 2:
            for k in range(8):
                tb = t + k * beat / 2
                if tb >= t1: break
                m = lead[(bar * 8 + k) % len(lead)]
                d = beat / 2 * 0.85
                sig = lp(osc('sq', note(m), d, vib=0.004, vibf=6), 3500) * env(int(d * SR), 0.004, r=0.04)
                put(sig, tb, 0.09, pan=0.2)
        # pad
        d = 4 * beat
        pad = sum(osc('saw', note(root + x), d) for x in (12, 16, 19)) / 3
        put(lp(pad, 1200) * env(len(pad), 0.2, r=0.3), t, 0.07, pan=-0.2)
        t += 4 * beat; bar += 1

# ---------------- 4. countdown tension: pulsing low note rising
def tension(t0, t1):
    d = t1 - t0; n = int(d * SR); tt = np.arange(n) / SR
    f = 55 * 2 ** (tt / d * 1.0)
    sig = np.sin(2 * np.pi * np.cumsum(f) / SR) + 0.4 * (2 * ((np.cumsum(f * 2) / SR) % 1) - 1)
    sig = lp(sig, 700) * (0.6 + 0.4 * np.sin(2 * np.pi * 4 * tt) ** 2) * np.minimum(1, tt / 0.3)
    put(sig, t0, 0.22)
    noise = hp(rng.standard_normal(n), 3000) * (tt / d) ** 3
    put(noise, t0, 0.15)

# ---------------- 5. comedy oom-pah: tuba + clarinet, 124 bpm, F major
def oompah(t0, t1, bpm=124):
    beat = 60 / bpm
    prog = [(41, 48), (36, 43), (41, 48), (36, 43), (46, 41), (41, 36), (36, 43), (41, 48)]  # F C F C Bb F C F
    chordtones = {41: (65, 69, 72), 36: (64, 67, 72), 46: (65, 70, 74)}
    mel = [72, 74, 76, 77, 79, 77, 76, 74, 72, 76, 79, 84, 81, 77, 79, 72]
    t = t0; bar = 0
    while t < t1:
        lo, hi = prog[bar % len(prog)]
        for b in range(4):
            tb = t + b * beat
            if tb >= t1: break
            if b % 2 == 0:   # oom
                d = beat * 0.6
                m = lo if b == 0 else hi
                sig = lp(osc('saw', note(m), d, vib=0.01, vibf=5), 600) * env(int(d * SR), 0.03, r=0.08)
                put(sig, tb, 0.45)
            else:            # pah: short staccato chord
                d = beat * 0.25
                sig = sum(osc('sq', note(x), d) for x in chordtones[lo]) / 3
                put(lp(sig, 2200) * env(len(sig), 0.004, r=0.04), tb, 0.08, pan=-0.2)
        # clarinet-ish melody in eighths with bouncy vibrato
        for k in range(4):
            tb = t + k * beat
            if tb >= t1: break
            m = mel[(bar * 4 + k) % len(mel)]
            d = beat * 0.8
            s = osc('sq', note(m), d, vib=0.012, vibf=6) * 0.6 + osc('tri', note(m), d) * 0.4
            put(lp(s, 2600) * env(len(s), 0.02, r=0.06), tb, 0.09, pan=0.25)
        for b in (1, 3):
            if t + b * beat < t1: put(snare(0.1), t + b * beat, 0.1)
        t += 4 * beat; bar += 1

def whoosh(t, d=0.45, g=0.35):
    n = int(d * SR); tt = np.arange(n) / SR
    x = rng.standard_normal(n); out = np.zeros(n)
    for k in range(0, n, 1024):
        fc = 400 + 5000 * np.sin(np.pi * k / n)
        seg = x[k:k + 1024]
        out[k:k + len(seg)] = lp(hp(seg, fc * 0.6), fc * 1.6)
    put(out * np.sin(np.pi * tt / d) ** 2, t - d / 2, g)

def heartbeat(t):
    put(kick(0.25, 80, 40), t, 0.9); put(kick(0.25, 70, 38), t + 0.22, 0.6)

def scratch(t):
    d = 0.3; n = int(d * SR); tt = np.arange(n) / SR
    f = 900 * np.exp(-tt * 8) + 200
    sig = np.sign(np.sin(2 * np.pi * np.cumsum(f) / SR)) * 0.4 + hp(rng.standard_normal(n), 2000) * 0.3
    put(lp(sig, 4000) * np.exp(-tt * 6), t, 0.4)

# ================= layout =================
stinger()
song = load(SONG)
s1 = song[: int((12.67 - 1.2) * SR)].copy()
s1[-int(0.25 * SR):] *= np.linspace(1, 0, int(0.25 * SR))[:, None]
put(s1, 1.2, 0.85)
whoosh(12.7)
groove(12.7, 19.0)
# typewriter blips on the first dialogue line
blip = load(SND + 'blip.ogg')
for k in range(20): put(blip, 12.95 + k * 0.09, 0.35)
# "DITANTANG LARI!" hit
put(kick(0.6, 120, 38), 19.0, 0.8); put(clap(), 19.0, 0.6); put(hat(open_=True), 19.0, 0.4)
tension(19.3, 23.1)
beep = load(SND + 'beep.ogg')
for t in (20.1, 21.1, 22.1): put(beep, t, 0.9)
put(load(SND + 'go.ogg'), 23.1, 0.9)
race(23.1, 34.6)
put(load(SND + 'win.ogg'), 30.8, 0.95)
put(load(SND + 'medal.ogg'), 31.6, 0.8)
scratch(34.55)
heartbeat(34.9); heartbeat(35.4)
put(load(SND + 'lose.ogg'), 35.9, 1.0)
oompah(37.8, 51.8)
grow = load(SND + 'grow.ogg')
for t in (38.1, 39.3, 40.4, 41.6, 42.7): put(grow, t - 0.05, 0.9)
boing = load(SND + 'boing.ogg')
for t in (43.47, 44.07, 44.63, 45.27, 45.87): put(boing, t, 0.75)
put(load(SND + 'foul.ogg'), 49.5, 0.9)
whoosh(51.8)
s2 = song[int(3.27 * SR): int(11.47 * SR)].copy()
s2[: int(0.3 * SR)] *= np.linspace(0, 1, int(0.3 * SR))[:, None]
s2[-int(1.2 * SR):] *= np.linspace(1, 0, int(1.2 * SR))[:, None]
put(s2, 51.8, 0.85)

# master: gentle limiter
peak = np.max(np.abs(mix))
mix = np.tanh(mix / max(1e-6, peak) * 1.6) * 0.89
out = '/tmp/claude-0/s/391135519956/scratchpad/vid/soundtrack.wav'
subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', '2', '-i', '-', out],
               input=mix.astype(np.float32).tobytes())
print('soundtrack written', out)
