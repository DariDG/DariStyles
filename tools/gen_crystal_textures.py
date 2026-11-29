"""
Erzeugt die Kristall-Style-Texturen von DariStyles (und das Mod-Icon).

Aufruf (im Projektordner):
    python tools/gen_crystal_textures.py

Benötigt Pillow:  python -m pip install pillow

Layout = Vanilla-Modell des End-Kristalls (64x32 Modell-Einheiten), hier in 2-facher
Auflösung (128x64). Die Pixel sind komplett selbst gezeichnet – nur die Position der
Flächen (UV-Layout) entspricht dem Vanilla-Modell, sonst passt die Textur nicht aufs Modell.

  Glas  : Box 8x8x8   bei UV (0, 0)   -> äußere + innere Glashülle
  Kern  : Box 8x8x8   bei UV (32, 0)  -> der Würfel in der Mitte
  Sockel: Box 12x4x12 bei UV (0, 16)  -> Platte unten (nur beim Drachenkampf sichtbar)
"""

import math
import os
import random

from PIL import Image

SCALE = 2  # 2 Pixel pro Modell-Einheit
OUT_DIR = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "daristyles")
TEX_DIR = os.path.join(OUT_DIR, "textures", "entity", "crystal")


# --------------------------------------------------------------------------- Helfer

def hex_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def box_faces(u, v, w, h, d):
    """Flächen einer Minecraft-Box im Textur-Layout (in Modell-Einheiten): Name -> (x, y, breite, höhe)."""
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "east": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "south": (u + d + w + d, v + d, w, h),
    }


def each_face(img, faces, painter):
    """Ruft painter(px, x, y, w, h) für jeden Pixel jeder Fläche auf (x/y relativ zur Fläche)."""
    px = img.load()
    for name, (fx, fy, fw, fh) in faces.items():
        x0, y0, W, H = fx * SCALE, fy * SCALE, fw * SCALE, fh * SCALE
        for y in range(H):
            for x in range(W):
                c = painter(name, x, y, W, H)
                if c is not None:
                    px[x0 + x, y0 + y] = c if len(c) == 4 else c + (255,)


# --------------------------------------------------------------------------- Muster für den Kern

def pattern_facets(x, y, W, H, rnd):
    # diagonale Facetten wie ein geschliffener Edelstein
    return ((x + y) // 4 + (x - y) // 4) % 2 * 0.25


def pattern_cracks(x, y, W, H, rnd):
    # leuchtende Risse
    v = math.sin(x * 1.3 + math.sin(y * 0.9) * 2.2) * math.cos(y * 1.1 - x * 0.4)
    return 1.0 if abs(v) < 0.12 else 0.0


def pattern_snow(x, y, W, H, rnd):
    cx, cy = W / 2 - 0.5, H / 2 - 0.5
    dx, dy = abs(x - cx), abs(y - cy)
    if dx < 1 or dy < 1 or abs(dx - dy) < 0.8:
        return 0.9 if max(dx, dy) < W * 0.42 else 0.0
    return 0.0


def pattern_bubbles(x, y, W, H, rnd):
    for (bx, by, r) in ((4, 5, 2.2), (11, 9, 2.8), (6, 12, 1.5), (12, 3, 1.3)):
        dd = math.hypot(x - bx, y - by)
        if abs(dd - r) < 0.6:
            return 1.0
        if dd < r * 0.5:
            return 0.5
    return 0.0


def pattern_inlay(x, y, W, H, rnd):
    cx, cy = W / 2 - 0.5, H / 2 - 0.5
    d = abs(x - cx) + abs(y - cy)
    if abs(d - 5) < 0.7:
        return 1.0
    if d < 2.2:
        return 0.8
    return 0.0


def pattern_stars(x, y, W, H, rnd):
    return 1.0 if rnd.random() < 0.07 else 0.0


def pattern_petals(x, y, W, H, rnd):
    for (bx, by) in ((4, 4), (11, 6), (7, 11), (13, 13), (2, 12)):
        dx, dy = x - bx, y - by
        if dx * dx * 0.6 + dy * dy * 1.4 < 3.2:
            return 1.0
    return 0.0


# --------------------------------------------------------------------------- Styles

STYLES = {
    #  id         glas        kern-hell   kern-dunkel  muster-farbe  muster
    "amethyst": ("#d9a8ff", "#c58cff", "#3e1670", "#f2dcff", pattern_facets),
    "bloodmoon": ("#ff6b6b", "#b3121c", "#2a0306", "#ff3b3b", pattern_cracks),
    "frost": ("#e6fbff", "#9ee8ff", "#1b5d86", "#ffffff", pattern_snow),
    "toxic": ("#b8ff8a", "#5ee62e", "#0d3a06", "#e2ffcf", pattern_bubbles),
    "royal": ("#fff1b0", "#ffcc33", "#6b3b00", "#fff8dc", pattern_inlay),
    "void": ("#9a7cd6", "#3a2366", "#05030a", "#e8dcff", pattern_stars),
    "sakura": ("#ffd6ea", "#ff9cc8", "#8a2453", "#fff0f7", pattern_petals),
}


def make_texture(style_id, glass_hex, core_hi_hex, core_lo_hex, pat_hex, pattern):
    rnd = random.Random(style_id)  # fester Seed -> bei jedem Lauf identisch
    glass = hex_rgb(glass_hex)
    hi, lo, pat = hex_rgb(core_hi_hex), hex_rgb(core_lo_hex), hex_rgb(pat_hex)
    img = Image.new("RGBA", (64 * SCALE, 32 * SCALE), (0, 0, 0, 0))

    # Glas: heller Rahmen, gepunktete Innenkante, Glanzstreifen oben links, Mitte durchsichtig
    def glass_painter(face, x, y, W, H):
        edge = x == 0 or y == 0 or x == W - 1 or y == H - 1
        corner = (x in (0, W - 1)) and (y in (0, H - 1))
        if corner:
            return (255, 255, 255)
        if edge:
            return mix(glass, (255, 255, 255), 0.15 if (x + y) % 2 else 0.0)
        inner = x == 1 or y == 1 or x == W - 2 or y == H - 2
        if inner and (x + y) % 2 == 0:
            return mix(glass, (0, 0, 0), 0.25)
        if 2 <= x <= 5 and y == 7 - x:  # kleiner Glanz
            return (255, 255, 255)
        return None

    each_face(img, box_faces(0, 0, 8, 8, 8), glass_painter)

    # Kern: radialer Verlauf von hell (Mitte) nach dunkel (Rand) + Muster + Rand-Schattierung
    def core_painter(face, x, y, W, H):
        cx, cy = W / 2 - 0.5, H / 2 - 0.5
        dist = math.hypot(x - cx, y - cy) / (W / 2 * 1.2)
        c = mix(hi, lo, dist)
        p = pattern(x, y, W, H, rnd)
        if p:
            c = mix(c, pat, p)
        if x == 0 or y == 0 or x == W - 1 or y == H - 1:
            c = mix(c, (0, 0, 0), 0.35)
        if face == "top":
            c = mix(c, (255, 255, 255), 0.08)
        elif face == "bottom":
            c = mix(c, (0, 0, 0), 0.2)
        return c

    each_face(img, box_faces(32, 0, 8, 8, 8), core_painter)

    # Sockel: dunkler Stein mit Rauschen und einer Kante in der Glasfarbe
    stone_a, stone_b = (28, 26, 34), (52, 48, 60)

    def base_painter(face, x, y, W, H):
        c = mix(stone_a, stone_b, rnd.random() * 0.8)
        if face in ("north", "south", "east", "west") and y == 0:
            c = mix(glass, (0, 0, 0), 0.3)
        if face == "top" and (x in (0, W - 1) or y in (0, H - 1)):
            c = mix(glass, (0, 0, 0), 0.45)
        return c

    each_face(img, box_faces(0, 16, 12, 4, 12), base_painter)

    path = os.path.join(TEX_DIR, style_id + ".png")
    img.save(path)
    print("geschrieben:", os.path.normpath(path))


def make_icon():
    """128x128 Mod-Icon: facettierter Edelstein im DariStyles-Lila auf dunklem Grund."""
    size = 128
    img = Image.new("RGBA", (size, size), (18, 18, 25, 255))
    px = img.load()
    hi, lo, glow = hex_rgb("#e3c2ff"), hex_rgb("#5b2a9a"), hex_rgb("#b57edc")
    cx, cy = 64, 64
    for y in range(size):
        for x in range(size):
            dx, dy = x - cx + 0.5, y - cy + 0.5
            d = abs(dx) + abs(dy) * 0.8  # Raute
            if d < 44:
                t = (dx + dy + 60) / 120  # Licht von oben links
                c = mix(hi, lo, t)
                if abs(dx) < 1.5 or abs(abs(dx) - abs(dy) * 0.8) < 1.2:  # Facettenlinien
                    c = mix(c, (255, 255, 255), 0.35)
                if d > 41:
                    c = mix(c, (255, 255, 255), 0.6)
                px[x, y] = c + (255,)
            elif d < 56:
                a = (56 - d) / 12
                base = px[x, y][:3]
                px[x, y] = mix(base, glow, a * 0.45) + (255,)
    path = os.path.join(OUT_DIR, "icon.png")
    img.save(path)
    print("geschrieben:", os.path.normpath(path))


if __name__ == "__main__":
    os.makedirs(TEX_DIR, exist_ok=True)
    for sid, args in STYLES.items():
        make_texture(sid, *args)
    make_icon()
