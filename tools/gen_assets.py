"""Towel and medal textures, medal item sprites and item models."""
import json, os, random
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(ROOT, "src/main/resources/assets/pelarikalcer")
R = random.Random(3)

TIERS = {1: ((205, 127, 50), (140, 80, 30), (240, 175, 110)),
         2: ((200, 205, 215), (130, 138, 150), (250, 252, 255)),
         3: ((250, 200, 50), (175, 125, 20), (255, 240, 160)),
         4: ((31, 95, 214), (250, 200, 50), (140, 200, 255))}
RED, WHITE = (206, 17, 38), (245, 245, 245)


def towel():
    im = Image.new("RGBA", (32, 32))
    p = im.load()
    for y in range(32):
        for x in range(32):
            v = 236 + R.randint(-10, 8)
            p[x, y] = (v, v, min(255, v + 4), 255)
    blue = (70, 140, 230, 255)
    for x in range(32):
        p[x, 6] = blue                    # a stripe round the wrap
        for y in (18, 19):                # stripes near the end of each towel tail
            p[x, y] = blue
        p[x, 21] = (210, 214, 222, 255)   # fringe
        if x % 2 == 0:
            p[x, 21] = (190, 196, 206, 255)
    for x in range(14):                   # the back drape gets a stripe too
        p[x, 10] = blue
    im.save(os.path.join(A, "textures/entity/towel.png"))


def medal_entity():
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    p = im.load()
    for x in range(8):
        for y in range(7):
            p[x, y] = (RED if x % 4 < 2 else WHITE) + (255,)
    for t, (base, dark, light) in TIERS.items():
        ox = (t - 1) * 8
        for x in range(7):
            for y in range(8, 12):
                p[ox + x, y] = base + (255,)
        # the face: rim, a light corner and a mark in the middle
        for x in range(0, 4):
            for y in range(8, 12):
                edge = x in (0, 3) or y in (8, 11)
                p[ox + x, y] = (dark if edge else base) + (255,)
        p[ox + 1, 9] = light + (255,)
        p[ox + 2, 10] = (dark if t != 4 else (255, 255, 255)) + (255,)
        for x in range(3):
            for y in range(16, 18):
                p[ox + x, y] = dark + (255,)
    im.save(os.path.join(A, "textures/entity/medal.png"))


K = ["X..X", "X.X.", "XX..", "X.X.", "X..X"]
STAR = ["..X..", ".XXX.", "XXXXX", ".X.X.", "X...X"]


def medal_item(t):
    base, dark, light = TIERS[t]
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = im.load()
    # ribbon: a V from the top corners down to the disc
    for y in range(0, 7):
        for k in range(3):
            xl, xr = 2 + y // 2 + k, 13 - y // 2 - k
            col = RED if k < 2 else WHITE
            p[xl, y] = col + (255,)
            p[xr, y] = (WHITE if k < 2 else RED) + (255,)
    for x in range(6, 10):                # the clasp
        p[x, 6] = dark + (255,)
    cx, cy, r = 7.5, 10.5, 5.0
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if d <= r:
                c = dark if d > r - 1.1 else base
                if d <= r - 1.1 and (x - cx) + (y - cy) < -3.2:
                    c = light
                p[x, y] = c + (255,)
    glyph = STAR if t == 4 else K
    gx, gy = (5 if t == 4 else 6), 8
    for j, row in enumerate(glyph):
        for i, ch in enumerate(row):
            if ch == "X":
                p[gx + i, gy + j] = ((255, 230, 120) if t == 4 else dark) + (255,)
    im.save(os.path.join(A, f"textures/item/kalcer_medal_{t}.png"))


def models():
    d = os.path.join(A, "models/item")
    os.makedirs(d, exist_ok=True)
    for t in range(1, 5):
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"pelarikalcer:item/kalcer_medal_{t}"}},
                  open(os.path.join(d, f"kalcer_medal_{t}.json"), "w"), indent=2)
    json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "pelarikalcer:item/kalcer_medal_1"},
               "overrides": [{"predicate": {"pelarikalcer:tier": t / 4}, "model": f"pelarikalcer:item/kalcer_medal_{t}"} for t in range(2, 5)]},
              open(os.path.join(d, "kalcer_medal.json"), "w"), indent=2)
    json.dump({"parent": "minecraft:item/template_spawn_egg"}, open(os.path.join(d, "pelari_kalcer_spawn_egg.json"), "w"), indent=2)


def main():
    for sub in ("textures/entity", "textures/item"):
        os.makedirs(os.path.join(A, sub), exist_ok=True)
    towel()
    medal_entity()
    for t in range(1, 5):
        medal_item(t)
    models()
    # a preview sheet of the item sprites, for checking by eye
    sheet = Image.new("RGBA", (16 * 4 * 8 + 24, 16 * 8), (60, 60, 70, 255))
    for t in range(1, 5):
        sp = Image.open(os.path.join(A, f"textures/item/kalcer_medal_{t}.png")).resize((128, 128), Image.NEAREST)
        sheet.alpha_composite(sp, ((t - 1) * 134, 0))
    sheet.save(os.path.join(ROOT, "build", "medal_preview.png"))
    print("assets written")


if __name__ == "__main__":
    main()
