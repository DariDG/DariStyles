"""
Importiert Styles aus entpackten Texturepacks in DariStyles.

Aufruf:
    python -I tools/import_pack_styles.py <vanilla_assets_dir> <entpackt_1> [<entpackt_2> ...]

<vanilla_assets_dir> = .../assets/minecraft aus der Minecraft-Client-Jar (zum Herausfiltern unveränderter Texturen).
Jeder <entpackt_N>-Ordner enthält einen Unterordner pro Pack mit dessen "assets/minecraft"-Inhalt
(textures/..., models/..., ...). So erzeugt von den Extract-Skripten.

Erzeugt unter src/main/resources/assets/daristyles:
  textures/item/<kategorie>/...      Item-Texturen (Totem, Perle, Windkugel, Schwert, Axt, Spitzhacke)
  textures/block/anchor|cobweb/...   Block-Texturen
  textures/gui/inventory/<id>.png    Inventar-Hintergründe
  textures/gui/sprites/hotbar/<id>/  Hotbar-Sprites
  textures/preview/<kategorie>/<id>.png   Vorschaubilder fürs Menü
  items/..., models/...              Item-Definitionen und Modelle
und die Java-Klasse style/PackStyles.java.
Jedes Bild wird neu gespeichert (nur Bilddaten werden übernommen).
"""
import colorsys, hashlib, json, re, shutil, sys
from pathlib import Path
from PIL import Image

MOD = Path(__file__).resolve().parent.parent
A = MOD / 'src/main/resources/assets/daristyles'
VAN = Path(sys.argv[1])
SOURCES = [Path(p) for p in sys.argv[2:]]

MATS = ['wooden', 'stone', 'copper', 'iron', 'golden', 'diamond', 'netherite']
ALIAS = {'wood': 'wooden', 'gold': 'golden'}
ANCHOR_TEX = ['side0', 'side1', 'side2', 'side3', 'side4', 'top', 'top_off', 'bottom']
HOTBAR_PARTS = ['hotbar', 'hotbar_selection', 'hotbar_offhand_left', 'hotbar_offhand_right']
SINGLE = {'totem': 'totem_of_undying', 'pearl': 'ender_pearl', 'wind_charge': 'wind_charge'}
TOOLS = {'sword': 'sword', 'axe': 'axe', 'pickaxe': 'pickaxe'}
PREFIX = {'totem': 't', 'pearl': 'p', 'wind_charge': 'w', 'sword': 's', 'axe': 'x', 'pickaxe': 'k',
          'anchor': 'a', 'cobweb': 'c', 'inventory': 'i', 'hotbar': 'h'}


def sha(p):
    return hashlib.sha1(Path(p).read_bytes()).hexdigest()


VANILLA = set()
for p in VAN.rglob('*.png'):
    VANILLA.add(sha(p))


def clean_name(d):
    parts = [s for s in d.split('__') if s]
    name = parts[-1] if len(parts) > 1 and len(parts[-1]) >= 3 else parts[0]
    name = re.sub(r'^root_?', '', name).split('_zip_')[-1]
    name = re.sub(r'\.zip$', '', name)
    name = re.sub(r'_+', ' ', name).strip(' .-!')
    name = re.sub(r'^FrozenMod Bundled Packs ', '', name)
    name = name.replace('T rkis', 'Türkis').replace('Christmasr', 'Christmas').replace(' zip ', ' ')
    return re.sub(r'\s+', ' ', name)[:40] or 'Pack'


def slug(s):
    return re.sub(r'[^a-z0-9]+', '_', s.lower()).strip('_')[:36] or 'pack'


def load(p):
    try:
        img = Image.open(p)
        img.load()
        return img.convert('RGBA')
    except Exception:
        return None


def frames(img):
    w, h = img.size
    return h // w if h > w and h % w == 0 else 1


def valid_square(img):
    """Item/Block-Textur: Breite Zweierpotenz, Höhe = Vielfaches der Breite."""
    w, h = img.size
    return 8 <= w <= 512 and (w & (w - 1)) == 0 and h % w == 0


def accent(img):
    w = img.width
    first = img.crop((0, 0, w, min(w, img.height)))
    px = [p for p in first.getdata() if p[3] > 128]
    if not px:
        return 0xFFB57EDC
    best = sorted(px, key=lambda p: -(max(p[:3]) - min(p[:3])))[:max(4, len(px) // 4)]
    r = sum(p[0] for p in best) // len(best); g = sum(p[1] for p in best) // len(best); b = sum(p[2] for p in best) // len(best)
    hh, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    l = min(max(l, 0.5), 0.75)
    r, g, b = [int(c * 255) for c in colorsys.hls_to_rgb(hh, l, s)]
    return 0xFF000000 | r << 16 | g << 8 | b


def write_json(p, obj):
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, indent=2), encoding='utf-8')


def save_tex(img, src_png, dst):
    dst.parent.mkdir(parents=True, exist_ok=True)
    img.save(dst)
    mc = Path(str(src_png) + '.mcmeta')
    if mc.exists():
        try:
            anim = json.loads(mc.read_text(encoding='utf-8-sig')).get('animation')
            if isinstance(anim, dict) and frames(img) > 1:
                write_json(Path(str(dst) + '.mcmeta'), {'animation': anim})
        except Exception:
            pass


def save_preview(cat, sid, img):
    """Vorschau: erstes Animationsbild, max. 256 px breit."""
    if img.height > img.width and img.height % img.width == 0:
        img = img.crop((0, 0, img.width, img.width))
    if img.width > 256:
        img = img.resize((256, max(1, img.height * 256 // img.width)), Image.NEAREST)
    dst = A / f'textures/preview/{cat}/{sid}.png'
    dst.parent.mkdir(parents=True, exist_ok=True)
    img.save(dst)
    return img.size


# ---------------------------------------------------------------- aufräumen
for sub in ['textures/item', 'textures/block', 'textures/gui', 'textures/preview', 'items', 'models']:
    shutil.rmtree(A / sub, ignore_errors=True)

packs = []
for s in SOURCES:
    packs += [d for d in s.iterdir() if d.is_dir()]
packs.sort(key=lambda d: d.name.lower())

styles = {c: [] for c in PREFIX}
credits = []
used = set()
seen = {c: set() for c in PREFIX}


def new_id(cat, name):
    base = f'{PREFIX[cat]}_{slug(name)}'
    sid, n = base, 2
    while sid in used:
        sid = f'{base}_{n}'; n += 1
    used.add(sid)
    return sid


def add(cat, name, sid, acc, fr, extra, preview_img):
    pw, ph = save_preview(cat, sid, preview_img)
    styles[cat].append((sid, name, acc, fr, extra, pw, ph))
    credits.append(f'{cat}/{sid}  <-  {name}' + (f'  ({extra})' if extra and cat in TOOLS else ''))


for d in packs:
    name = clean_name(d.name)
    item = d / 'textures/item'
    block = d / 'textures/block'

    # ---- einzelne Items
    for cat, vanilla_name in SINGLE.items():
        p = item / f'{vanilla_name}.png'
        if not p.exists() or sha(p) in VANILLA:
            continue
        img = load(p)
        if img is None or not valid_square(img):
            continue
        key = sha(p)
        if key in seen[cat]:
            continue
        seen[cat].add(key)
        sid = new_id(cat, name)
        save_tex(img, p, A / f'textures/item/{cat}/{sid}.png')
        write_json(A / f'models/item/{cat}/{sid}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'daristyles:item/{cat}/{sid}'}})
        write_json(A / f'items/{cat}/{sid}.json', {'model': {'type': 'minecraft:model', 'model': f'daristyles:item/{cat}/{sid}'}})
        add(cat, name, sid, accent(img), frames(img), '', img)

    # ---- Werkzeug-Sätze
    if item.exists():
        for cat, suffix in TOOLS.items():
            found = {}
            for f in item.glob(f'*_{suffix}.png'):
                mat = ALIAS.get(f.stem[:-len(suffix) - 1], f.stem[:-len(suffix) - 1])
                if mat in MATS and sha(f) not in VANILLA:
                    img = load(f)
                    if img is not None and valid_square(img):
                        found[mat] = (f, img)
            if not found:
                continue
            key = tuple(sorted((m, sha(f)) for m, (f, _) in found.items()))
            if key in seen[cat]:
                continue
            seen[cat].add(key)
            sid = new_id(cat, name)
            for mat, (f, img) in found.items():
                save_tex(img, f, A / f'textures/item/{cat}/{sid}/{mat}.png')
                parent = 'minecraft:item/handheld'
                write_json(A / f'models/item/{cat}/{sid}/{mat}.json', {'parent': parent, 'textures': {'layer0': f'daristyles:item/{cat}/{sid}/{mat}'}})
                write_json(A / f'items/{cat}/{sid}/{mat}.json', {'model': {'type': 'minecraft:model', 'model': f'daristyles:item/{cat}/{sid}/{mat}'}})
            mats = [m for m in MATS if m in found]
            main = found.get('diamond', found[mats[0]])[1]
            add(cat, name, sid, accent(main), frames(main), ','.join(mats), main)

    # ---- Respawn-Anker
    if block.exists():
        found = {}
        for t in ANCHOR_TEX:
            f = block / f'respawn_anchor_{t}.png'
            if f.exists() and sha(f) not in VANILLA:
                img = load(f)
                if img is not None and img.width == img.width and img.height % img.width == 0 and (img.width & (img.width - 1)) == 0:
                    found[t] = (f, img)
        if found:
            key = tuple(sorted((t, sha(f)) for t, (f, _) in found.items()))
            if key not in seen['anchor']:
                seen['anchor'].add(key)
                sid = new_id('anchor', name)
                tex = {}
                for t in ANCHOR_TEX:
                    if t in found:
                        save_tex(found[t][1], found[t][0], A / f'textures/block/anchor/{sid}/{t}.png')
                        tex[t] = f'daristyles:block/anchor/{sid}/{t}'
                    else:
                        tex[t] = f'minecraft:block/respawn_anchor_{t}'
                for c in range(5):
                    write_json(A / f'models/block/anchor/{sid}/charge_{c}.json', {
                        'parent': 'minecraft:block/cube_bottom_top',
                        'textures': {'bottom': tex['bottom'], 'side': tex[f'side{c}'], 'top': tex['top_off'] if c == 0 else tex['top']}})
                write_json(A / f'items/anchor/{sid}.json', {'model': {'type': 'minecraft:model', 'model': f'daristyles:block/anchor/{sid}/charge_0'}})
                prev = 'side4' if 'side4' in found else next(iter(found))
                img = found[prev][1]
                add('anchor', name, sid, accent(img), frames(img), prev, img)

        # ---- Spinnennetz
        f = block / 'cobweb.png'
        if f.exists() and sha(f) not in VANILLA:
            img = load(f)
            if img is not None and valid_square(img) and sha(f) not in seen['cobweb']:
                seen['cobweb'].add(sha(f))
                sid = new_id('cobweb', name)
                save_tex(img, f, A / f'textures/block/cobweb/{sid}.png')
                write_json(A / f'models/block/cobweb/{sid}.json', {'parent': 'minecraft:block/cross', 'textures': {'cross': f'daristyles:block/cobweb/{sid}', 'particle': f'daristyles:block/cobweb/{sid}'}})
                write_json(A / f'models/item/cobweb/{sid}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'daristyles:block/cobweb/{sid}'}})
                write_json(A / f'items/cobweb/{sid}.json', {'model': {'type': 'minecraft:model', 'model': f'daristyles:item/cobweb/{sid}'}})
                add('cobweb', name, sid, accent(img), frames(img), '', img)

    # ---- Inventar
    f = d / 'textures/gui/container/inventory.png'
    if f.exists() and sha(f) not in VANILLA:
        img = load(f)
        if img is not None and img.width == img.height and img.width >= 256 and sha(f) not in seen['inventory']:
            seen['inventory'].add(sha(f))
            sid = new_id('inventory', name)
            dst = A / f'textures/gui/inventory/{sid}.png'
            dst.parent.mkdir(parents=True, exist_ok=True)
            img.save(dst)
            s = img.width / 256
            crop = img.crop((0, 0, int(176 * s), int(166 * s))).resize((176, 166), Image.NEAREST)
            add('inventory', name, sid, accent(crop), 1, '', crop)

    # ---- Hotbar (neue Sprites oder altes widgets.png)
    parts = {}
    sp = d / 'textures/gui/sprites/hud'
    for part in HOTBAR_PARTS:
        f = sp / f'{part}.png'
        if f.exists():
            img = load(f)
            if img is not None:
                parts[part] = img
    if 'hotbar' not in parts:
        f = d / 'textures/gui/widgets.png'
        img = load(f) if f.exists() else None
        if img is not None and img.width == img.height and img.width >= 256:
            s = img.width / 256
            box = lambda x, y, w, h: img.crop((int(x * s), int(y * s), int((x + w) * s), int((y + h) * s)))
            parts = {'hotbar': box(0, 0, 182, 22), 'hotbar_selection': box(0, 22, 24, 24),
                     'hotbar_offhand_left': box(24, 22, 29, 24), 'hotbar_offhand_right': box(53, 22, 29, 24)}
    if 'hotbar' in parts:
        hb = parts['hotbar']
        ratio_ok = abs(hb.width / hb.height - 182 / 22) < 0.6
        key = hashlib.sha1(b''.join(p.tobytes() for p in parts.values())).hexdigest()
        if ratio_ok and key not in seen['hotbar'] and hashlib.sha1(hb.tobytes()).hexdigest() not in {
                hashlib.sha1(load(VAN / 'textures/gui/sprites/hud/hotbar.png').tobytes()).hexdigest()}:
            seen['hotbar'].add(key)
            sid = new_id('hotbar', name)
            for part, img in parts.items():
                dst = A / f'textures/gui/sprites/hotbar/{sid}/{part}.png'
                dst.parent.mkdir(parents=True, exist_ok=True)
                img.save(dst)
            prev = hb.resize((182, 22), Image.NEAREST)
            if 'hotbar_selection' in parts:
                sel = parts['hotbar_selection'].resize((24, 24 if parts['hotbar_selection'].height > parts['hotbar_selection'].width * 0.97 else 23), Image.NEAREST)
                canvas = Image.new('RGBA', (184, 24), (0, 0, 0, 0))
                canvas.alpha_composite(prev, (1, 1))
                canvas.alpha_composite(sel, (0, 0))
                prev = canvas
            add('hotbar', name, sid, accent(hb), 1, ','.join(p for p in HOTBAR_PARTS if p in parts), prev)

# ---------------------------------------------------------------- Java
def jstr(s):
    return '"' + s.replace('\\', '\\\\').replace('"', '\\"') + '"'


blocks = []
for cat, items in styles.items():
    body = ',\n'.join(f'\t\t\t\tnew PackStyle({jstr(cat)}, {jstr(i)}, {jstr(n)}, 0x{a:08X}, {f}, {jstr(x)}, {pw}, {ph})'
                      for i, n, a, f, x, pw, ph in items)
    blocks.append(f'\t\tmap.put({jstr(cat)}, List.of(\n{body}\n\t\t));' if items else f'\t\tmap.put({jstr(cat)}, List.of());')

java = '''package com.dari.daristyles.style;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AUTOMATISCH ERZEUGT von tools/import_pack_styles.py – nicht von Hand bearbeiten.
 * Styles aus Texturepacks, je Kategorie. Herkunft siehe assets/daristyles/CREDITS.txt.
 */
public final class PackStyles {

	/** Kategorie-Schlüssel (z. B. "totem", "sword") → Styles. */
	public static final Map<String, List<PackStyle>> BY_CATEGORY = build();

	private PackStyles() {
	}

	public static List<PackStyle> get(String category) {
		return BY_CATEGORY.getOrDefault(category, List.of());
	}

	private static Map<String, List<PackStyle>> build() {
		Map<String, List<PackStyle>> map = new LinkedHashMap<>();
''' + '\n'.join(blocks) + '''
		return map;
	}
}
'''
(MOD / 'src/main/java/com/dari/daristyles/style/PackStyles.java').write_text(java, encoding='utf-8')

cred = A / 'CREDITS.txt'
text = cred.read_text(encoding='utf-8')
text = re.split(r'\n=== (Totems / Schwerter / Anker|Items, Blöcke & GUI) ===', text)[0].rstrip('\n')
sky = ''
if '\n=== Himmel ===' in cred.read_text(encoding='utf-8'):
    sky = '\n=== Himmel ===' + cred.read_text(encoding='utf-8').split('\n=== Himmel ===')[1]
    text = text.split('\n=== Himmel ===')[0].rstrip('\n')
text += '\n\n=== Items, Blöcke & GUI ===\n' + '\n'.join(credits) + '\n' + sky
cred.write_text(text, encoding='utf-8')
print(' '.join(f'{c}={len(v)}' for c, v in styles.items()))
