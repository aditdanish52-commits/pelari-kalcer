# Vertical 9:16 (1080x1920) cut of the Pelari Kalcer showcase, same timing and soundtrack as render.py.
# Each shot is either "crop" (a 9:16 slice around the subject, full bleed) or "fit" (the whole 16:9 frame
# in the middle over a blurred copy of itself), which keeps dialogue boxes and the race HUD readable.
# Text stays out of the zones the Reels UI covers (top ~200 px, bottom ~380 px, right edge buttons).
import math, subprocess, sys
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter
import render as R
from render import (NAVY, BLUE, WHITE, YELLOW, RED, F_XB, F_B, F_D, F_SYM, clamp, ease_out, ease_in_out,
                    back_out, text_img, paste_center, big, pill, GROW, LAND)

V = R.V
W, H, FPS, DUR = 1080, 1920, 30, 60.0
SW, SH = 1280, 720
FIT_H = 810                      # fit mode shows a 4:3 window (960x720 of the source) at 1080x810
FIT_Y = (H - FIT_H) // 2
CAP_Y = FIT_Y + FIT_H + 40                     # captions sit just under the fitted frame

def zc(z0, z1, cx, cy, d): return R.zc(z0, z1, cx, cy, d)

def grow_z(lt, t0=37.8):
    t = t0 + lt; z = 1.5
    for g in GROW:
        if t >= g: z *= 1 + 0.09 * math.exp(-(t - g) * 9)
    return (z, 632, 432)

def jiggle_z(lt, t0=43.0):
    t = t0 + lt; z = 1.45
    for g in LAND:
        if t >= g: z *= 1 + 0.05 * math.exp(-(t - g) * 10)
    return (z, 632, 420)

# (out start, out end, clip, src start, mode, fn) ; crop fn -> (z of full height, cx, cy); fit fn = 16:9 zoom
SEGS = [
    (1.2, 7.4, 'ride_front1.mp4', 0.4, 'crop', zc(1.0, 1.04, 630, 360, 6.2)),
    (7.4, 10.0, 'greet1.mp4', 0.2, 'fit', zc(1.3, 1.45, 640, 400, 2.6)),
    (10.0, 12.7, 'ride_back1.mp4', 1.0, 'crop', zc(1.0, 1.06, 640, 380, 2.7)),
    (12.7, 19.0, 'dialog1.mp4', 0.6, 'fit', zc(1.0, 1.06, 640, 420, 6.3)),
    (19.0, 20.0, 'race_win.mp4', 8.4, 'fit', lambda lt: (1.0 + 0.4 * ease_out(lt / 0.35), 660, 456)),
    (20.0, 25.0, 'race_lose.mp4', 9.9, 'fit', zc(1.0, 1.0, 640, 360, 1)),
    (25.0, 29.4, 'race_win.mp4', 14.2, 'fit', zc(1.0, 1.0, 640, 360, 1)),
    (29.4, 30.7, 'race_win.mp4', 27.8, 'fit', zc(1.0, 1.08, 640, 360, 1.3)),
    (30.7, 33.0, 'race_win.mp4', 29.2, 'crop', zc(1.0, 1.0, 640, 360, 2.3)),
    (33.0, 34.6, 'medal.mp4', 0.4, 'crop', zc(1.55, 1.75, 640, 372, 1.6)),
    (34.6, 35.8, None, 0, None, None),
    (35.8, 37.8, 'race_lose.mp4', 31.7, 'crop', zc(1.0, 1.08, 640, 330, 2.0)),
    (37.8, 43.0, 'grow.mp4', 0.9, 'crop', grow_z),
    (43.0, 46.4, 'jiggle.mp4', 0.6, 'crop', jiggle_z),
    (46.4, 49.2, 'runner_butt.mp4', 2.0, 'crop', zc(1.0, 1.05, 640, 380, 2.8)),
    (49.2, 51.8, 'race_falsestart.mp4', 10.1, 'fit', zc(1.0, 1.06, 640, 300, 2.6)),
    (51.8, 60.0, 'sunset.mp4', 0.2, 'crop', lambda lt: (1.0 + 0.4 * (1 - ease_in_out(lt / 3.2)), 520, 400)),
]

CAPTIONS = [
    (1.5, 3.5, 'Pagi-pagi, ada yang lagi jogging di desa...'),
    (7.6, 9.9, 'Muncul siang hari, nyapa siapa aja'),
    (10.1, 12.6, 'Larinya mulus: lutut & siku beneran nekuk'),
    (13.0, 15.6, 'Klik kanan buat ngobrol'),
    (15.8, 18.9, 'Potret animasi + banter khas Jaksel'),
    (20.2, 23.0, 'Garis finish 90–130 blok, ditandai sinar emas'),
    (23.3, 24.9, 'GAS! Dia langsung ngebut'),
    (25.2, 29.3, 'HUD balapan: posisi, waktu, sisa meter'),
    (30.9, 32.9, 'Menang? Dapat Kalcer Medal!'),
    (33.05, 34.55, 'Empat tingkat, bisa dipakai di dada'),
    (36.3, 37.75, '...bokongnya membesar.'),
    (38.0, 42.9, 'Tiap kalah, naik satu ukuran (maks. 5)'),
    (43.1, 46.3, 'Makin gede, makin goyang!'),
    (46.5, 49.1, 'Pelari Kalcer juga bisa kalah, lho'),
    (49.3, 51.7, 'Curang? Langsung diskualifikasi'),
]

# ------------------------------------------------------------------ frames
def crop_frame(fr, z, cx, cy):
    ch = SH / z; cw = ch * 9 / 16
    x0 = clamp(cx - cw / 2, 0, SW - cw); y0 = clamp(cy - ch / 2, 0, SH - ch)
    return fr.resize((W, H), Image.LANCZOS, box=(x0, y0, x0 + cw, y0 + ch))

def fit_frame(fr, z, cx, cy):
    inner = R.zoom(fr, z, cx, cy)
    # background: a blurred, darkened full-height slice of the same frame
    small = inner.resize((72, 128), Image.BILINEAR, box=(SW / 2 - 202, 0, SW / 2 + 202, SH))
    bg = small.filter(ImageFilter.GaussianBlur(4)).resize((W, H), Image.BILINEAR)
    bg = ImageEnhance.Brightness(bg).enhance(0.55)
    img = bg.convert('RGBA')
    d = ImageDraw.Draw(img)
    d.rectangle((0, FIT_Y - 8, W, FIT_Y), fill=BLUE + (255,))
    d.rectangle((0, FIT_Y + FIT_H, W, FIT_Y + FIT_H + 8), fill=YELLOW + (255,))
    img.paste(inner.resize((W, FIT_H), Image.LANCZOS, box=(160, 0, 1120, SH)), (0, FIT_Y))
    return img

VIG = None
def vignette():
    global VIG
    if VIG is None:
        yy, xx = np.mgrid[0:H, 0:W]
        r = np.sqrt(((xx - W / 2) / (W / 2)) ** 2 + ((yy - H / 2) / (H / 2)) ** 2)
        a = (np.clip(r - 0.8, 0, 1) / 0.6) ** 1.6 * 110
        arr = np.zeros((H, W, 4), np.uint8); arr[..., 3] = np.clip(a, 0, 255).astype(np.uint8)
        # soft dark gradient at top and bottom so white text stays readable on bright sky
        g = np.zeros((H,), np.float32)
        g[:420] = np.linspace(110, 0, 420); g[-520:] = np.linspace(0, 120, 520)
        arr[..., 3] = np.clip(arr[..., 3].astype(np.float32) + g[:, None], 0, 255).astype(np.uint8)
        VIG = Image.fromarray(arr, 'RGBA')
    return VIG

# ------------------------------------------------------------------ graphics
def wrap(text, f, maxw):
    words = text.split(); lines = []; cur = ''
    for w_ in words:
        t = (cur + ' ' + w_).strip()
        if f.getlength(t) <= maxw or not cur: cur = t
        else: lines.append(cur); cur = w_
    lines.append(cur); return lines

def lower_third(ov, text, t, dur, y=CAP_Y):
    inn = ease_out(t / 0.3); out = ease_out((t - (dur - 0.25)) / 0.25) if t > dur - 0.25 else 0
    f = F_B(42); lines = wrap(text, f, 760)
    tw = max(int(f.getlength(l)) for l in lines); bh = 26 + 54 * len(lines)
    x = 40 - (1 - inn) * (tw + 300) - out * (tw + 300)
    d = ImageDraw.Draw(ov)
    d.polygon([(x, y), (x + 110, y), (x + 96, y + bh), (x - 14, y + bh)], fill=BLUE + (255,))
    d.text((x + 48, y + bh / 2), 'KSN', font=F_XB(30), fill=WHITE, anchor='mm')
    bx = x + 104
    d.polygon([(bx, y), (bx + tw + 60, y), (bx + tw + 46, y + bh), (bx - 14, y + bh)], fill=(255, 255, 255, 242))
    d.rectangle((bx - 8, y + bh, bx + tw + 40, y + bh + 8), fill=YELLOW + (255,))
    for i, l in enumerate(lines):
        d.text((bx + 18, y + 13 + 27 + i * 54), l, font=f, fill=NAVY, anchor='lm')

def live_bug(ov, t):
    d = ImageDraw.Draw(ov); x, y = 40, 214
    d.rounded_rectangle((x, y, x + 290, y + 54), 10, fill=(0, 0, 0, 160))
    pulse = 0.55 + 0.45 * (0.5 + 0.5 * math.sin(t * 6))
    d.ellipse((x + 18, y + 16, x + 40, y + 38), fill=(RED[0], RED[1], RED[2], int(255 * pulse)))
    d.text((x + 52, y + 27), 'LANGSUNG', font=F_XB(26), fill=WHITE, anchor='lm')
    d.rectangle((x + 222, y, x + 290, y + 54), fill=BLUE + (255,))
    d.text((x + 256, y + 27), 'KSN', font=F_XB(24), fill=WHITE, anchor='mm')

def song_bug(ov, t, dur):
    a = clamp(t / 0.4) * clamp((dur - t) / 0.4)
    if a <= 0: return
    f = F_B(28); s1 = 'Panggil Aku Pelari Kalcer'; s2 = 'Mister Kardus'
    tw = int(max(f.getlength(s1), F_B(24).getlength(s2)))
    x0 = 40 - (1 - ease_out(t / 0.4)) * 40; y0 = 284
    layer = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(layer)
    d.rounded_rectangle((x0, y0, x0 + tw + 86, y0 + 84), 12, fill=(0, 0, 0, 170))
    bounce = abs(math.sin(t * 5)) * 5
    d.text((x0 + 34, y0 + 42 - bounce), '♪', font=F_SYM(34), fill=YELLOW, anchor='mm')
    d.text((x0 + 64, y0 + 26), s1, font=f, fill=WHITE, anchor='lm')
    d.text((x0 + 64, y0 + 60), s2, font=F_B(24), fill=(255, 225, 120), anchor='lm')
    if a < 1: layer.putalpha(layer.getchannel('A').point(lambda v: int(v * a)))
    ov.alpha_composite(layer)

def big2(ov, lines, cx, cy, t, size, dur=None, gap=None):
    gap = gap or int(size * 1.02)
    y = cy - gap * (len(lines) - 1) / 2
    for i, l in enumerate(lines):
        big(ov, l, cx, y + i * gap, t - i * 0.08, size, dur)

def towel_band(ov, p):
    if p <= 0 or p >= 1: return
    d = ImageDraw.Draw(ov)
    bw = 1700; slant = 700
    x = -bw - slant + (W + bw + slant * 2) * ease_in_out(p)
    def band(a, b, col):
        d.polygon([(x + a + slant, 0), (x + b + slant, 0), (x + b, H), (x + a, H)], fill=col)
    band(0, bw, (246, 246, 244, 255))
    for a, b in ((170, 290), (350, 410), (bw - 410, bw - 350), (bw - 290, bw - 170)):
        band(a, b, BLUE + (255,))
    band(-40, 0, NAVY + (255,)); band(bw, bw + 40, NAVY + (255,))

def overlays(ov, t, mode):
    if 1.2 <= t < 34.6 or 35.8 <= t < 51.8: live_bug(ov, t)
    if 1.4 <= t < 12.65: song_bug(ov, t - 1.4, 12.65 - 1.4)
    if 52.0 <= t < 60.0: song_bug(ov, t - 52.0, 8.2)
    for a, b, s in CAPTIONS:
        if a <= t < b: lower_third(ov, s, t - a, b - a, y=(1430 if mode == 'crop' else CAP_Y))
    if 3.7 <= t < 7.2:
        big2(ov, ['PELARI', 'KALCER'], W / 2, 560, t - 3.7, 170, 3.5)
        if t >= 3.95:
            paste_center(ov, text_img('Mod NeoForge 1.21.1', F_B(46), fill=WHITE, stroke=NAVY, sw=4), W / 2, 760,
                         1.0, clamp((t - 3.95) / 0.2) * clamp((7.2 - t) / 0.2))
    if 19.0 <= t < 20.0: big2(ov, ['DITANTANG', 'LARI!'], W / 2, 400, t - 19.0, 118, 1.0)
    if 33.1 <= t < 34.6:
        for i, (name, col) in enumerate((('PERUNGGU', (196, 122, 58)), ('PERAK', (205, 212, 220)),
                                          ('EMAS', (244, 196, 48)), ('KALCER SEJATI', (139, 92, 246)))):
            ts = t - 33.15 - i * 0.12
            if ts > 0: pill(ov, name, (300 if i % 2 == 0 else 780), 1250 + (i // 2) * 76, col, ts)
    if 37.8 <= t < 43.0:
        n = sum(1 for g in GROW if t >= g)
        if n: big(ov, f'UKURAN {n}', W / 2, 520, t - GROW[n - 1], 120)
    for i, g in enumerate(LAND):
        if g <= t < g + 0.55:
            lt = t - g
            im = text_img('BOING!', F_D(110), fill=YELLOW, stroke=NAVY, sw=8, shadow=(6, 7, (255, 255, 255, 255)))
            paste_center(ov, im, 760 if i % 2 == 0 else 320, 560 + (i % 3) * 50, 0.5 + 0.6 * back_out(lt / 0.15),
                         clamp((0.55 - lt) / 0.15), angle=(-12 if i % 2 == 0 else 10))
    if 49.3 <= t < 51.7:
        a = clamp((t - 49.5) / 0.25) * clamp((51.7 - t) / 0.2)
        for k, s in enumerate(('elytra  ·  ramuan', 'teleport  ·  nyolong start')):
            paste_center(ov, text_img(s, F_B(44), fill=WHITE, stroke=NAVY, sw=4), W / 2, 430 + k * 60, 1.0, a)
    if t >= 51.8:
        if 52.5 <= t < 56.2:
            big2(ov, ['PELARI', 'KALCER'], W / 2, 560, t - 52.5, 170, 3.7)
            if t >= 52.8:
                paste_center(ov, text_img('Mod NeoForge 1.21.1  ·  v1.1.0', F_B(44), fill=WHITE, stroke=NAVY, sw=4),
                             W / 2, 760, 1.0, clamp((t - 52.8) / 0.25) * clamp((56.2 - t) / 0.2))
        if 56.3 <= t:
            a = clamp((t - 56.3) / 0.35)
            for txt, f, y, col in (('MUSIK', F_XB(32), 470, YELLOW),
                                   ('“Panggil Aku Pelari Kalcer”', F_B(52), 536, WHITE),
                                   ('Mister Kardus (YouTube)', F_B(46), 602, WHITE),
                                   ('dipakai dengan kredit,', F_B(32), 666, (220, 225, 235)),
                                   ('bukan untuk komersial', F_B(32), 706, (220, 225, 235))):
                paste_center(ov, text_img(txt, f, fill=col, stroke=(0, 0, 0), sw=4), W / 2, y, 1.0, a)
            if t >= 57.6:
                big2(ov, ['Sampai ketemu', 'di garis finish!'], W / 2, 1300, t - 57.6, 84)

def stinger(t):
    img = Image.new('RGB', (W, H), NAVY); d = ImageDraw.Draw(img, 'RGBA')
    off = (t * 700) % 280
    for k in range(-3, 10):
        x = k * 280 + off - 300
        d.polygon([(x, 0), (x + 70, 0), (x - 330, H), (x - 400, H)], fill=(29, 79, 214, 90))
    ov = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    big(ov, 'KSN', W / 2, 840, t - 0.1, 240)
    if t > 0.3: paste_center(ov, text_img('KALCER SPORTS NETWORK', F_XB(48), fill=WHITE), W / 2, 1010, 1.0, clamp((t - 0.3) / 0.2))
    if t > 0.5: paste_center(ov, text_img('● SIARAN LANGSUNG', F_B(38), fill=(255, 120, 120)), W / 2, 1080, 1.0, clamp((t - 0.5) / 0.2))
    img = img.convert('RGBA'); img.alpha_composite(ov); return img

def black_card(t):
    img = Image.new('RGBA', (W, H), (8, 8, 14, 255)); ov = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    s1, s2 = 'TAPI KALAU', 'KALAH...'
    n = int(t / 0.045) + 1
    shake = math.sin(t * 60) * 4 if t > 0.85 else 0
    for k, (s, m) in enumerate(((s1, min(len(s1), n)), (s2, clamp(n - len(s1), 0, len(s2))))):
        if m: paste_center(ov, text_img(s[:int(m)], F_D(120), fill=WHITE, stroke=(120, 0, 0), sw=5),
                           W / 2 + shake, H / 2 - 70 + k * 140)
    img.alpha_composite(ov); return img

def frame_at(t, readers):
    if t < 1.2: return stinger(t), None
    k = next(i for i, s in enumerate(SEGS) if s[0] <= t < s[1])
    a, b, clip, src, mode, fn = SEGS[k]
    if clip is None: return black_card(t - a), None
    if readers.get('k') != k:
        if readers.get('r'): readers['r'].close()
        readers['r'] = R.Reader(clip, src); readers['k'] = k
    fr = readers['r'].get(src + t - a)
    fr = ImageEnhance.Color(fr).enhance(1.12)
    z, cx, cy = fn(t - a)
    img = crop_frame(fr, z, cx, cy).convert('RGBA') if mode == 'crop' else fit_frame(fr, z, cx, cy)
    img.alpha_composite(vignette())
    return img, mode

def compose(t, readers):
    img, mode = frame_at(t, readers)
    ov = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    overlays(ov, t, mode)
    for c in (1.2, 12.7, 19.0, 51.8):
        if c - 0.28 <= t < c + 0.28: towel_band(ov, (t - (c - 0.28)) / 0.56)
    for c in (20.0, 35.8, 30.75):
        if c <= t < c + 0.18:
            ImageDraw.Draw(ov).rectangle((0, 0, W, H), fill=(255, 255, 255, int(200 * (1 - (t - c) / 0.18))))
    img.alpha_composite(ov)
    return img.convert('RGB')

def main():
    enc = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS),
                            '-i', '-', '-i', V + 'soundtrack.wav', '-c:v', 'libx264', '-preset', 'medium', '-crf', '19',
                            '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '192k', '-movflags', '+faststart', '-shortest',
                            V + 'pelari-kalcer-showcase-reels.mp4'], stdin=subprocess.PIPE)
    readers = {}
    for fi in range(int(DUR * FPS)):
        enc.stdin.write(compose(fi / FPS, readers).tobytes())
        if fi % 300 == 0: print(f'{fi / FPS:5.1f}s', flush=True)
    enc.stdin.close(); enc.wait(); print('done')

if __name__ == '__main__':
    if len(sys.argv) > 1:
        for ts in sys.argv[1:]:
            compose(float(ts), {}).save(V + f'rprev_{ts}.png')
        print('previews written')
    else:
        main()
