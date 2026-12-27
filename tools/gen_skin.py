"""
Builds the runner's 64x64 skin (classic arms) from the front/back preview the user supplied
(reference/skin-preview.png). Front and back faces are sampled cell by cell; the sides, tops and bottoms the preview
can't show are blended from the neighbouring edges.
"""
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src/main/resources/assets/pelarikalcer/textures/entity/pelari_kalcer.png")


def grab(im, x0, x1, y0, y1):
    cw, ch = (x1 - x0 + 1) / 16, (y1 - y0 + 1) / 32
    g = {}
    for j in range(32):
        for i in range(16):
            cx, cy = x0 + (i + 0.5) * cw, y0 + (j + 0.5) * ch
            px = sorted(im.getpixel((int(cx + dx), int(cy + dy))) for dx in (-2, 0, 2) for dy in (-2, 0, 2))
            g[i, j] = px[4] + (255,)
    return g


def mix(a, b, t):
    return tuple(int(a[k] + (b[k] - a[k]) * t) for k in range(3)) + (255,)


def main():
    im = Image.open(os.path.join(ROOT, "reference/skin-preview.png")).convert("RGB")
    F = grab(im, 0, 196, 0, 400)      # front view: the character's right on the viewer's left
    B = grab(im, 247, 449, 0, 400)    # back view: the character's left on the viewer's left
    sk = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    p = sk.load()

    def face(u, v, src, gx, gy, w, h):
        for j in range(h):
            for i in range(w):
                p[u + i, v + j] = src[gx + i, gy + j]

    def side(u, v, w, h, front_col, back_col, gy, front_at_right):
        """A side face w wide: a blend from the back edge to the front edge, per row."""
        for j in range(h):
            fc, bc = F[front_col, gy + j], B[back_col, gy + j]
            for i in range(w):
                t = i / (w - 1)
                p[u + i, v + j] = mix(bc, fc, t) if front_at_right else mix(fc, bc, t)

    def fill(u, v, w, h, c):
        for j in range(h):
            for i in range(w):
                p[u + i, v + j] = c

    # ---- head (8x8x8): front x4..11 rows 0..7
    face(8, 8, F, 4, 0, 8, 8)
    face(24, 8, B, 4, 0, 8, 8)
    side(0, 8, 8, 8, 4, 11, 0, True)      # right side: back edge (left of the back view's right) to front
    side(16, 8, 8, 8, 11, 4, 0, False)    # left side
    cap = F[7, 0]
    fill(8, 0, 8, 8, cap)                  # top: the cap
    for i in range(8):                     # a brim line at the front of the top
        p[8 + i, 7] = F[4 + i, 1]
    fill(16, 0, 8, 8, F[7, 7])             # under the chin
    # ---- body (8x12x4): rows 8..19
    face(20, 20, F, 4, 8, 8, 12)
    face(32, 20, B, 4, 8, 8, 12)
    side(16, 20, 4, 12, 4, 11, 8, True)
    side(28, 20, 4, 12, 11, 4, 8, False)
    fill(20, 16, 8, 4, F[7, 8])            # shoulders top
    fill(28, 16, 8, 4, F[7, 19])           # bottom (waistband)
    # ---- right arm (4x12x4): front x0..3, back x12..15
    face(44, 20, F, 0, 8, 4, 12)
    face(52, 20, B, 12, 8, 4, 12)
    side(40, 20, 4, 12, 0, 15, 8, True)    # outer
    side(48, 20, 4, 12, 3, 12, 8, False)   # inner
    fill(44, 16, 4, 4, F[1, 8]); fill(48, 16, 4, 4, F[1, 19])
    # ---- left arm: front x12..15, back x0..3
    face(36, 52, F, 12, 8, 4, 12)
    face(44, 52, B, 0, 8, 4, 12)
    side(32, 52, 4, 12, 12, 3, 8, True)    # inner
    side(40, 52, 4, 12, 15, 0, 8, False)   # outer
    fill(36, 48, 4, 4, F[14, 8]); fill(40, 48, 4, 4, F[14, 19])
    # ---- right leg (4x12x4): front x4..7 rows 20..31, back x8..11
    face(4, 20, F, 4, 20, 4, 12)
    face(12, 20, B, 8, 20, 4, 12)
    side(0, 20, 4, 12, 4, 11, 20, True)
    side(8, 20, 4, 12, 7, 8, 20, False)
    fill(4, 16, 4, 4, F[5, 20]); fill(8, 16, 4, 4, F[5, 31])
    # ---- left leg: front x8..11, back x4..7
    face(20, 52, F, 8, 20, 4, 12)
    face(28, 52, B, 4, 20, 4, 12)
    side(16, 52, 4, 12, 8, 7, 20, True)
    side(24, 52, 4, 12, 11, 4, 20, False)
    fill(20, 48, 4, 4, F[9, 20]); fill(24, 48, 4, 4, F[9, 31])
    # ---- jointed limbs: the runner's arms and legs are two boxes each, a 6-high upper half on the limb's own
    # texture and a 7-high lower half (1 px tucked into the joint) laid out in the unused overlay areas.
    def lower(su, sv, du, dv):
        sides = sk.crop((su, sv + 4 + 5, su + 16, sv + 16))       # last 7 rows of the 12-high sides
        bottom = sk.crop((su + 8, sv, su + 12, sv + 4))
        sk.paste(sides, (du, dv + 4))
        sk.paste(bottom, (du + 8, dv))
        sk.paste(bottom, (du + 4, dv))                            # top: hidden inside the joint
    lower(40, 16, 40, 32)   # right arm  -> right sleeve area
    lower(32, 48, 48, 48)   # left arm   -> left sleeve area
    lower(0, 16, 0, 32)     # right leg  -> right pants area
    lower(16, 48, 0, 48)    # left leg   -> left pants area
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    sk.save(OUT)
    print("skin written")


if __name__ == "__main__":
    main()
