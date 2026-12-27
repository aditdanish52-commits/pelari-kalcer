# Pelari Kalcer showcase, 60 s at 30 fps, styled as a sports broadcast from "KSN" (Kalcer Sports Network):
# live bug, lower thirds, towel-stripe wipes, punchy titles, and a music credit whenever the song plays.
import math, subprocess, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageEnhance, ImageFilter

V = '/tmp/claude-0/s/391135519956/scratchpad/vid/'
W, H, FPS, DUR = 1280, 720, 30, 60.0
NAVY, BLUE, WHITE, YELLOW, RED = (13, 27, 74), (29, 79, 214), (255, 255, 255), (255, 210, 31), (226, 38, 38)
FX = '/usr/share/fonts/opentype/inter/'
def font(name, size): return ImageFont.truetype(FX + name, size)
F_XB = lambda s: font('Inter-ExtraBold.otf', s)
F_B = lambda s: font('Inter-Bold.otf', s)
F_D = lambda s: font('InterDisplay-Bold.otf', s)
F_SYM = lambda s: ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', s)

def clamp(x, a=0.0, b=1.0): return max(a, min(b, x))
def ease_out(x): x = clamp(x); return 1 - (1 - x) ** 3
def ease_in_out(x): x = clamp(x); return x * x * (3 - 2 * x)
def back_out(x, s=2.2):
    x = clamp(x); x -= 1; return x * x * ((s + 1) * x + s) + 1

# ---------------------------------------------------------------- clip reading
class Reader:
    def __init__(self, path, start):
        self.start = start
        self.p = subprocess.Popen(['ffmpeg', '-v', 'error', '-ss', f'{start:.3f}', '-i', V + path,
                                   '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'], stdout=subprocess.PIPE)
        self.idx = -1; self.frame = None
    def get(self, src_t):
        want = max(0, int(round((src_t - self.start) * FPS)))
        while self.idx < want:
            b = self.p.stdout.read(W * H * 3)
            if len(b) < W * H * 3: break
            self.frame = b; self.idx += 1
        return Image.frombuffer('RGB', (W, H), self.frame, 'raw', 'RGB', 0, 1)
    def close(self): self.p.kill()

def zoom(img, z, cx, cy):
    if z <= 1.001 and abs(cx - W / 2) < 1 and abs(cy - H / 2) < 1: return img
    cw, ch = W / z, H / z
    x0 = clamp(cx - cw / 2, 0, W - cw); y0 = clamp(cy - ch / 2, 0, H - ch)
    return img.resize((W, H), Image.BILINEAR, box=(x0, y0, x0 + cw, y0 + ch))

# ---------------------------------------------------------------- graphics
_cache = {}
def text_img(text, f, fill=WHITE, stroke=NAVY, sw=0, shadow=None):
    key = (text, f.path, f.size, fill, stroke, sw, shadow)
    if key in _cache: return _cache[key]
    l, t, r, b = f.getbbox(text, stroke_width=sw)
    pad = 12 + (abs(shadow[0]) + abs(shadow[1]) if shadow else 0)
    im = Image.new('RGBA', (r - l + pad * 2, b - t + pad * 2), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    if shadow:
        d.text((pad - l + shadow[0], pad - t + shadow[1]), text, font=f, fill=shadow[2], stroke_width=sw, stroke_fill=shadow[2])
    d.text((pad - l, pad - t), text, font=f, fill=fill, stroke_width=sw, stroke_fill=stroke)
    _cache[key] = im
    return im

def paste_center(ov, im, cx, cy, scale=1.0, alpha=1.0, angle=0.0):
    if scale != 1.0:
        im = im.resize((max(1, int(im.width * scale)), max(1, int(im.height * scale))), Image.BILINEAR)
    if angle: im = im.rotate(angle, Image.BILINEAR, expand=True)
    if alpha < 1.0:
        a = im.getchannel('A').point(lambda v: int(v * alpha)); im = im.copy(); im.putalpha(a)
    ov.alpha_composite(im, (int(cx - im.width / 2), int(cy - im.height / 2)))

def big(ov, text, cx, cy, t, size=110, dur=None, color=WHITE):
    """Title that slams in with an overshoot and a yellow offset shadow."""
    im = text_img(text, F_D(size), fill=color, stroke=NAVY, sw=max(4, size // 14), shadow=(7, 8, YELLOW + (255,)))
    s = 0.6 + 0.4 * back_out(t / 0.22)
    a = clamp(t / 0.08)
    if dur is not None and t > dur - 0.2: a *= clamp((dur - t) / 0.2); s *= 1 + (0.2 - (dur - t)) * 0.4
    paste_center(ov, im, cx, cy, s, a)

def lower_third(ov, text, t, dur, y=556, tag='KSN', top=False):
    inn = ease_out(t / 0.3); out = ease_out((t - (dur - 0.25)) / 0.25) if t > dur - 0.25 else 0
    if top: y = 96
    f = F_B(30); tw = int(f.getlength(text))
    x = 48 - (1 - inn) * (tw + 260) - out * (tw + 260)
    d = ImageDraw.Draw(ov)
    # tag
    d.polygon([(x, y), (x + 96, y), (x + 84, y + 54), (x - 12, y + 54)], fill=BLUE + (255,))
    d.text((x + 42, y + 27), tag, font=F_XB(24), fill=WHITE, anchor='mm')
    # bar
    bx = x + 90
    d.polygon([(bx, y), (bx + tw + 52, y), (bx + tw + 40, y + 54), (bx - 12, y + 54)], fill=(255, 255, 255, 240))
    d.rectangle((bx - 6, y + 54, bx + tw + 36, y + 60), fill=YELLOW + (255,))
    d.text((bx + 16, y + 27), text, font=f, fill=NAVY, anchor='lm')

def live_bug(ov, t):
    d = ImageDraw.Draw(ov)
    d.rounded_rectangle((24, 22, 214, 62), 8, fill=(0, 0, 0, 150))
    pulse = 0.55 + 0.45 * (0.5 + 0.5 * math.sin(t * 6))
    d.ellipse((38, 34, 54, 50), fill=(RED[0], RED[1], RED[2], int(255 * pulse)))
    d.text((64, 42), 'LANGSUNG', font=F_XB(20), fill=WHITE, anchor='lm')
    d.rectangle((166, 22, 214, 62), fill=BLUE + (255,))
    d.text((190, 42), 'KSN', font=F_XB(18), fill=WHITE, anchor='mm')

def song_bug(ov, t, dur):
    a = clamp(t / 0.4) * (clamp((dur - t) / 0.4))
    if a <= 0: return
    f = F_B(19); s = 'Panggil Aku Pelari Kalcer  —  Mister Kardus'
    tw = int(f.getlength(s))
    x1 = W - 26; x0 = x1 - tw - 62; y0 = H - 66 + (1 - ease_out(t / 0.4)) * 30
    layer = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(layer)
    d.rounded_rectangle((x0, y0, x1, y0 + 40), 10, fill=(0, 0, 0, 165))
    bounce = abs(math.sin(t * 5)) * 4
    d.text((x0 + 24, y0 + 20 - bounce), '♪', font=F_SYM(22), fill=YELLOW, anchor='mm')
    d.text((x0 + 44, y0 + 20), s, font=f, fill=WHITE, anchor='lm')
    if a < 1: layer.putalpha(layer.getchannel('A').point(lambda v: int(v * a)))
    ov.alpha_composite(layer)

def towel_band(ov, p):
    """The signature wipe: a diagonal towel (white with two blue stripes) sweeps across; covers all at p=0.5."""
    if p <= 0 or p >= 1: return
    d = ImageDraw.Draw(ov)
    bw = 1900; slant = 420
    x = -bw - slant + (W + bw + slant * 2) * ease_in_out(p)
    def band(a, b, col):
        d.polygon([(x + a + slant, 0), (x + b + slant, 0), (x + b, H), (x + a, H)], fill=col)
    band(0, bw, (246, 246, 244, 255))
    for a, b in ((180, 300), (360, 420), (bw - 420, bw - 360), (bw - 300, bw - 180)):
        band(a, b, BLUE + (255,))
    band(-40, 0, NAVY + (255,)); band(bw, bw + 40, NAVY + (255,))

def letterbox(ov, h=70):
    d = ImageDraw.Draw(ov); d.rectangle((0, 0, W, h), fill=(0, 0, 0, 255)); d.rectangle((0, H - h, W, H), fill=(0, 0, 0, 255))

def pill(ov, text, cx, cy, col, t):
    a = clamp(t / 0.15); s = 0.5 + 0.5 * back_out(t / 0.25)
    f = F_XB(24); tw = int(f.getlength(text))
    im = Image.new('RGBA', (tw + 48, 50), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle((0, 0, tw + 47, 49), 25, fill=col + (255,), outline=WHITE + (255,), width=3)
    lum = col[0] * 0.3 + col[1] * 0.59 + col[2] * 0.11
    d.text(((tw + 48) / 2, 25), text, font=f, fill=NAVY if lum > 140 else WHITE, anchor='mm')
    paste_center(ov, im, cx, cy, s, a)

VIGNETTE = None
def vignette():
    global VIGNETTE
    if VIGNETTE is None:
        yy, xx = np.mgrid[0:H, 0:W]
        r = np.sqrt(((xx - W / 2) / (W / 2)) ** 2 + ((yy - H / 2) / (H / 2)) ** 2)
        a = (np.clip(r - 0.75, 0, 1) / 0.6) ** 1.6 * 110
        arr = np.zeros((H, W, 4), np.uint8); arr[..., 3] = np.clip(a, 0, 255).astype(np.uint8)
        VIGNETTE = Image.fromarray(arr, 'RGBA')
    return VIGNETTE

# ---------------------------------------------------------------- the edit
# each segment: out start, out end, clip, src start, zoom fn(local t) -> (z, cx, cy)
def zc(z0, z1, cx, cy, d):
    return lambda lt: (z0 + (z1 - z0) * ease_in_out(lt / d), cx, cy)
GROW = [38.1, 39.3, 40.4, 41.6, 42.7]
LAND = [43.47, 44.07, 44.63, 45.27, 45.87]
def grow_zoom(lt, t0=37.8):
    t = t0 + lt; z = 2.15
    for g in GROW:
        if t >= g: z *= 1 + 0.09 * math.exp(-(t - g) * 9)
    return (z, 632, 432)
def jiggle_zoom(lt, t0=43.0):
    t = t0 + lt; z = 2.0
    for g in LAND:
        if t >= g: z *= 1 + 0.05 * math.exp(-(t - g) * 10)
    return (z, 632, 420)

SEGS = [
    (1.2, 7.4, 'ride_front1.mp4', 0.4, zc(1.0, 1.12, 640, 380, 6.2)),
    (7.4, 10.0, 'greet1.mp4', 0.2, zc(1.3, 1.45, 640, 400, 2.6)),
    (10.0, 12.7, 'ride_back1.mp4', 1.0, zc(1.05, 1.15, 640, 420, 2.7)),
    (12.7, 19.0, 'dialog1.mp4', 0.6, zc(1.0, 1.06, 640, 420, 6.3)),
    (19.0, 20.0, 'race_win.mp4', 8.4, lambda lt: (1.0 + 0.75 * ease_out(lt / 0.35), 660, 456)),
    (20.0, 25.0, 'race_lose.mp4', 9.9, zc(1.0, 1.0, 640, 360, 1)),
    (25.0, 29.4, 'race_win.mp4', 14.2, zc(1.0, 1.0, 640, 360, 1)),
    (29.4, 30.7, 'race_win.mp4', 27.8, zc(1.0, 1.08, 640, 360, 1.3)),
    (30.7, 33.0, 'race_win.mp4', 29.2, zc(1.08, 1.0, 640, 300, 2.3)),
    (33.0, 34.6, 'medal.mp4', 0.4, zc(2.2, 2.5, 640, 372, 1.6)),
    (34.6, 35.8, None, 0, None),
    (35.8, 37.8, 'race_lose.mp4', 31.7, zc(1.0, 1.12, 640, 300, 2.0)),
    (37.8, 43.0, 'grow.mp4', 0.9, grow_zoom),
    (43.0, 46.4, 'jiggle.mp4', 0.6, jiggle_zoom),
    (46.4, 49.2, 'runner_butt.mp4', 2.0, zc(1.6, 1.7, 640, 470, 2.8)),
    (49.2, 51.8, 'race_falsestart.mp4', 10.1, zc(1.0, 1.06, 640, 300, 2.6)),
    (51.8, 60.0, 'sunset.mp4', 0.2, lambda lt: (1.0 + 0.6 * (1 - ease_in_out(lt / 3.2)), 560, 400)),
]

CAPTIONS = [  # start, end, text, top?
    (1.5, 3.5, 'Pagi-pagi, ada yang lagi jogging di desa...', False),
    (7.6, 9.9, 'Muncul siang hari, nyapa siapa aja', False),
    (10.1, 12.6, 'Larinya mulus: lutut & siku beneran nekuk', False),
    (13.0, 15.6, 'Klik kanan buat ngobrol', True),
    (15.8, 18.9, 'Potret animasi + banter khas Jaksel', True),
    (20.2, 23.0, 'Garis finish 90–130 blok, ditandai sinar emas', False),
    (23.3, 24.9, 'GAS! Dia langsung ngebut', False),
    (25.2, 29.3, 'HUD balapan: posisi, waktu, sisa meter', False),
    (30.9, 32.9, 'Menang? Dapat Kalcer Medal!', False),
    (33.05, 34.55, 'Empat tingkat, bisa dipakai di dada', True),
    (36.3, 37.75, '...bokongnya membesar.', False),
    (38.0, 42.9, 'Tiap kalah, naik satu ukuran (maks. 5)', True),
    (43.1, 46.3, 'Makin gede, makin goyang!', False),
    (46.5, 49.1, 'Pelari Kalcer juga bisa kalah, lho', False),
    (49.3, 51.7, 'Curang? Langsung diskualifikasi', False),
]

def overlays(ov, t):
    if t >= 51.8: letterbox(ov)
    # broadcast furniture
    if 1.2 <= t < 34.6 or 35.8 <= t < 51.8: live_bug(ov, t)
    for a, b, s, top in CAPTIONS:
        if a <= t < b: lower_third(ov, s, t - a, b - a, top=top)
    if 1.4 <= t < 12.65: song_bug(ov, t - 1.4, 12.65 - 1.4)
    if 52.0 <= t < 60.0: song_bug(ov, t - 52.0, 8.2)
    # titles
    if 3.7 <= t < 7.2:
        big(ov, 'PELARI KALCER', W / 2, 300, t - 3.7, 118, 3.5)
        if t >= 3.95:
            im = text_img('Mod NeoForge 1.21.1', F_B(34), fill=WHITE, stroke=NAVY, sw=3)
            paste_center(ov, im, W / 2, 392, 1.0, clamp((t - 3.95) / 0.2) * clamp((7.2 - t) / 0.2))
    if 19.0 <= t < 20.0: big(ov, 'DITANTANG LARI!', W / 2, 250, t - 19.0, 104, 1.0)
    if 33.1 <= t < 34.6:
        for i, (name, col) in enumerate((('PERUNGGU', (196, 122, 58)), ('PERAK', (205, 212, 220)),
                                          ('EMAS', (244, 196, 48)), ('KALCER SEJATI', (139, 92, 246)))):
            ts = t - 33.15 - i * 0.12
            if ts > 0: pill(ov, name, 250 + i * 250 + (60 if i == 3 else 0), 600, col, ts)
    if 37.8 <= t < 43.0:
        n = sum(1 for g in GROW if t >= g)
        if n:
            g = GROW[n - 1]
            big(ov, f'UKURAN {n}', 1010, 330, t - g, 78)
    for i, g in enumerate(LAND):
        if g <= t < g + 0.55:
            lt = t - g
            im = text_img('BOING!', F_D(70), fill=YELLOW, stroke=NAVY, sw=6, shadow=(5, 6, (255, 255, 255, 255)))
            paste_center(ov, im, 880 if i % 2 == 0 else 400, 300 + (i % 3) * 30, 0.5 + 0.6 * back_out(lt / 0.15),
                         clamp((0.55 - lt) / 0.15), angle=(-12 if i % 2 == 0 else 10))
    if 49.3 <= t < 51.7:
        im = text_img('elytra  ·  ramuan  ·  teleport  ·  nyolong start', F_B(24), fill=WHITE, stroke=NAVY, sw=3)
        paste_center(ov, im, W / 2, 520, 1.0, clamp((t - 49.5) / 0.25) * clamp((51.7 - t) / 0.2))
    # outro
    if t >= 51.8:
        if 52.5 <= t < 56.2:
            big(ov, 'PELARI KALCER', W / 2, 250, t - 52.5, 112, 3.7)
            if t >= 52.8:
                im = text_img('Mod NeoForge 1.21.1  ·  v1.1.0', F_B(32), fill=WHITE, stroke=NAVY, sw=3)
                paste_center(ov, im, W / 2, 340, 1.0, clamp((t - 52.8) / 0.25) * clamp((56.2 - t) / 0.2))
        if 56.3 <= t:
            a = clamp((t - 56.3) / 0.35)
            for txt, f, y, col in (('MUSIK', F_XB(22), 214, YELLOW),
                                   ('“Panggil Aku Pelari Kalcer” — Mister Kardus (YouTube)', F_B(32), 256, WHITE),
                                   ('dipakai dengan kredit, bukan untuk komersial', F_B(22), 298, (220, 225, 235))):
                paste_center(ov, text_img(txt, f, fill=col, stroke=(0, 0, 0), sw=3), W / 2, y, 1.0, a)
            if t >= 57.6:
                big(ov, 'Sampai ketemu di garis finish!', W / 2, 420, t - 57.6, 54)

def stinger(t):
    """0..1.2 s: KSN ident on navy with towel stripes."""
    img = Image.new('RGB', (W, H), NAVY)
    d = ImageDraw.Draw(img, 'RGBA')
    off = (t * 600) % 240
    for k in range(-2, 9):
        x = k * 240 + off - 300
        d.polygon([(x, 0), (x + 60, 0), (x - 140, H), (x - 200, H)], fill=(29, 79, 214, 90))
    ov = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    big(ov, 'KSN', W / 2, 300, t - 0.1, 160)
    if t > 0.3:
        paste_center(ov, text_img('KALCER SPORTS NETWORK', F_XB(34), fill=WHITE), W / 2, 420, 1.0, clamp((t - 0.3) / 0.2))
    if t > 0.5:
        paste_center(ov, text_img('● SIARAN LANGSUNG', F_B(26), fill=(255, 120, 120)), W / 2, 470, 1.0, clamp((t - 0.5) / 0.2))
    img = img.convert('RGBA'); img.alpha_composite(ov)
    return img

def black_card(t):
    img = Image.new('RGBA', (W, H), (8, 8, 14, 255))
    ov = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    s = 'TAPI KALAU KALAH...'
    n = min(len(s), int(t / 0.045) + 1)
    shake = (math.sin(t * 60) * 3 if t > 0.85 else 0)
    im = text_img(s[:n], F_D(84), fill=WHITE, stroke=(120, 0, 0), sw=4)
    paste_center(ov, im, W / 2 + shake, H / 2)
    img.alpha_composite(ov)
    return img

def main():
    enc = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS),
                            '-i', '-', '-i', V + 'soundtrack.wav', '-c:v', 'libx264', '-preset', 'medium', '-crf', '18',
                            '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '192k', '-movflags', '+faststart', '-shortest',
                            V + 'pelari-kalcer-showcase.mp4'], stdin=subprocess.PIPE)
    total = int(DUR * FPS)
    seg_i = -1; reader = None
    vig = vignette()
    for fi in range(total):
        t = fi / FPS
        if t < 1.2:
            img = stinger(t)
        else:
            k = next(i for i, s in enumerate(SEGS) if s[0] <= t < s[1])
            a, b, clip, src, zf = SEGS[k]
            if k != seg_i:
                if reader: reader.close()
                reader = Reader(clip, src) if clip else None
                seg_i = k
            if clip is None:
                img = black_card(t - a)
            else:
                lt = t - a
                frame = reader.get(src + lt)
                z, cx, cy = zf(lt)
                frame = zoom(frame, z, cx, cy)
                frame = ImageEnhance.Color(frame).enhance(1.12)
                img = frame.convert('RGBA')
                img.alpha_composite(vig)
        ov = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        overlays(ov, t)
        # towel wipes at the section changes
        for c in (1.2, 12.7, 19.0, 51.8):
            if c - 0.28 <= t < c + 0.28: towel_band(ov, (t - (c - 0.28)) / 0.56)
        # white flash on the big hits
        for c in (20.0, 35.8, 30.75):
            if c <= t < c + 0.18:
                ImageDraw.Draw(ov).rectangle((0, 0, W, H), fill=(255, 255, 255, int(200 * (1 - (t - c) / 0.18))))
        img.alpha_composite(ov)
        enc.stdin.write(img.convert('RGB').tobytes())
        if fi % 150 == 0: print(f'{t:5.1f}s', flush=True)
    enc.stdin.close(); enc.wait()
    if reader: reader.close()
    print('done')

if __name__ == '__main__':
    if len(sys.argv) > 1:   # preview single frames: render.py t1 t2 ...
        vig = vignette()
        for ts in sys.argv[1:]:
            t = float(ts)
            if t < 1.2: img = stinger(t)
            else:
                a, b, clip, src, zf = next(s for s in SEGS if s[0] <= t < s[1])
                if clip is None: img = black_card(t - a)
                else:
                    r = Reader(clip, src); fr = r.get(src + t - a); r.close()
                    z, cx, cy = zf(t - a)
                    img = ImageEnhance.Color(zoom(fr, z, cx, cy)).enhance(1.12).convert('RGBA'); img.alpha_composite(vig)
            ov = Image.new('RGBA', (W, H), (0, 0, 0, 0)); overlays(ov, t)
            for c in (1.2, 12.7, 19.0, 51.8):
                if c - 0.28 <= t < c + 0.28: towel_band(ov, (t - (c - 0.28)) / 0.56)
            img.alpha_composite(ov)
            img.convert('RGB').save(V + f'prev_{ts}.png')
        print('previews written')
    else:
        main()
