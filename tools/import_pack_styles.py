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
SINGLE = {'totem': 'totem_of_undying', 'pearl': 'ender_pearl', 'wind_charge': 'wind_charge', 'gap': 'golden_apple', 'mace': 'mace',
          'egap': 'enchanted_golden_apple', 'xp_bottle': 'experience_bottle', 'breeze_rod': 'breeze_rod'}
TOOLS = {'sword': 'sword', 'axe': 'axe', 'pickaxe': 'pickaxe'}
PREFIX = {'totem': 't', 'pearl': 'p', 'wind_charge': 'w', 'gap': 'g', 'mace': 'm', 'elytra': 'e', 'armor': 'r', 'crystal': 'y', 'egap': 'ge', 'xp_bottle': 'xb', 'breeze_rod': 'br',
          'trident': 'tr', 'fire': 'f', 'tnt': 'tn', 'stone': 'st', 'grass': 'gr', 'effects': 'ef', 'particles': 'pa',
          'hearts': 'he', 'hunger': 'hu', 'xp_bar': 'xp', 'sword': 's', 'axe': 'x', 'pickaxe': 'k',
          'anchor': 'a', 'cobweb': 'c', 'obsidian': 'o', 'shield': 'd', 'inventory': 'i', 'hotbar': 'h'}


def sha(p):
    return hashlib.sha1(Path(p).read_bytes()).hexdigest()


BLOCKED = set()
_bl = MOD / 'tools' / 'import_blocklist.txt'
if _bl.exists():
    for line in _bl.read_text(encoding='utf-8').splitlines():
        parts = line.split('#')[0].split()
        if len(parts) == 2:
            BLOCKED.add((parts[0], parts[1]))


def blocked(cat, img):
    return (cat, hashlib.sha1(img.tobytes()).hexdigest()) in BLOCKED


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


def color_key(argb):
    """Farbname (Sprachschlüssel) aus der Akzentfarbe – statt des Pack-Namens."""
    r, g, b = (argb >> 16) & 255, (argb >> 8) & 255, argb & 255
    h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    if s < 0.15:
        return 'white' if l > 0.8 else 'black' if l < 0.2 else 'gray'
    deg = h * 360
    if 15 <= deg < 45 and l < 0.45:
        return 'brown'
    for limit, key in ((15, 'red'), (45, 'orange'), (70, 'yellow'), (100, 'lime'), (160, 'green'),
                       (195, 'cyan'), (250, 'blue'), (285, 'purple'), (320, 'magenta'), (345, 'pink'), (361, 'red')):
        if deg < limit:
            return key
    return 'red'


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


# ---------------------------------------------------------------- Resourcepack-Kategorien
# Kategorie → Datei-Muster (relativ zu assets/minecraft). Diese Dateien landen später 1:1 im erzeugten Pack.
RP_CATEGORIES = {
    'trident': ['textures/item/trident.png', 'textures/entity/trident.png'],
    'fire': ['textures/block/fire_0.png', 'textures/block/fire_1.png'],
    'tnt': ['textures/block/tnt_side.png', 'textures/block/tnt_top.png', 'textures/block/tnt_bottom.png'],
    'stone': ['textures/block/stone.png'],
    'grass': ['textures/block/grass_block_top.png', 'textures/block/grass_block_side.png',
              'textures/block/grass_block_side_overlay.png', 'textures/block/grass_block_snow.png'],
    'effects': ['textures/mob_effect/*.png'],
    'particles': ['textures/particle/*.png'],
    'hearts': ['textures/gui/sprites/hud/heart/*.png'],
    'hunger': ['textures/gui/sprites/hud/food_*.png'],
    'xp_bar': ['textures/gui/sprites/hud/experience_bar_*.png'],
}
# Mindestens eine dieser Dateien muss da sein, sonst ist der Satz zu unvollständig
RP_REQUIRED = {
    'trident': ['textures/entity/trident.png', 'textures/item/trident.png'],
    'fire': ['textures/block/fire_0.png'],
    'hearts': ['textures/gui/sprites/hud/heart/full.png'],
    'hunger': ['textures/gui/sprites/hud/food_full.png'],
    'xp_bar': ['textures/gui/sprites/hud/experience_bar_progress.png', 'textures/gui/sprites/hud/experience_bar_background.png'],
}


def icons_hearts(d):
    """Alte Packs (bis 1.20.1): Herzen stecken in textures/gui/icons.png → in einzelne Sprites zerlegen."""
    f = d / 'textures/gui/icons.png'
    if not f.exists() or sha(f) in VANILLA:
        return {}
    img = load(f)
    if img is None or img.width != img.height or img.width < 256:
        return {}
    s = img.width / 256
    cut = lambda x, y: img.crop((int(x * s), int(y * s), int((x + 9) * s), int((y + 9) * s)))
    names = {'container': (16, 0), 'full': (52, 0), 'half': (61, 0), 'container_blinking': (25, 0),
             'full_blinking': (70, 0), 'half_blinking': (79, 0)}
    return {f'textures/gui/sprites/hud/heart/{n}.png': cut(x, y) for n, (x, y) in names.items()}


def rp_preview(cat, imgs):
    """Vorschaubild für eine Resourcepack-Kategorie."""
    def first(rel):
        im = imgs.get(rel)
        if im is None:
            return None
        return im.crop((0, 0, im.width, min(im.width, im.height))) if im.height > im.width else im

    def grid(items, cell=16, cols=4):
        items = [i for i in items if i is not None][:cols * cols]
        if not items:
            return None
        rows = (len(items) + cols - 1) // cols
        out = Image.new('RGBA', (cols * cell, rows * cell), (0, 0, 0, 0))
        for i, im in enumerate(items):
            fr = im.crop((0, 0, im.width, min(im.width, im.height)))
            out.alpha_composite(fr.resize((cell, cell), Image.NEAREST), ((i % cols) * cell, (i // cols) * cell))
        return out

    if cat == 'trident':
        p = first('textures/item/trident.png')
        if p is None:
            e = imgs['textures/entity/trident.png']
            p = e.crop((0, 0, e.width // 2, e.height))
        return p
    if cat == 'fire':
        return first('textures/block/fire_0.png')
    if cat == 'tnt':
        return first('textures/block/tnt_side.png') or first('textures/block/tnt_top.png')
    if cat == 'stone':
        return first('textures/block/stone.png')
    if cat == 'grass':
        side = first('textures/block/grass_block_side.png')
        top = first('textures/block/grass_block_top.png')
        base = side or top
        if base is None:
            return None
        base = base.copy()
        ov = first('textures/block/grass_block_side_overlay.png')
        if side is not None and ov is not None:  # Grasrand ist grau und wird vom Spiel grün gefärbt → hier nachfärben
            ov = ov.convert('RGBA').resize(base.size, Image.NEAREST)
            tint = Image.new('RGBA', ov.size, (124, 189, 107, 255))
            colored = Image.blend(ov, tint, 0.6)
            base.paste(colored, (0, 0), ov.split()[3])
        elif side is None:
            tint = Image.new('RGBA', base.size, (124, 189, 107, 255))
            base = Image.blend(base, tint, 0.55)
        return base
    if cat in ('effects', 'particles'):
        return grid([imgs[k] for k in sorted(imgs)])
    if cat == 'hearts':
        order = ['full', 'half', 'container', 'full_blinking', 'absorbing_full', 'withered_full', 'frozen_full', 'poisoned_full']
        return grid([imgs.get(f'textures/gui/sprites/hud/heart/{n}.png') for n in order], 18, 4)
    if cat == 'hunger':
        order = ['food_full', 'food_half', 'food_empty', 'food_full_hunger', 'food_half_hunger', 'food_empty_hunger']
        return grid([imgs.get(f'textures/gui/sprites/hud/{n}.png') for n in order], 18, 3)
    if cat == 'xp_bar':
        bg = imgs.get('textures/gui/sprites/hud/experience_bar_background.png')
        pr = imgs.get('textures/gui/sprites/hud/experience_bar_progress.png')
        base = (bg or pr).convert('RGBA').resize((182, 5), Image.NEAREST)
        if bg is not None and pr is not None:
            p = pr.convert('RGBA').resize((182, 5), Image.NEAREST).crop((0, 0, 120, 5))
            base.alpha_composite(p, (0, 0))
        return base
    return None


# ---------------------------------------------------------------- aufräumen
for sub in ['textures/item', 'textures/block', 'textures/gui', 'textures/preview', 'textures/entity/shield', 'textures/entity/elytra', 'textures/entity/armor', 'textures/entity/crystal/pack', 'rp', 'items', 'models']:
    shutil.rmtree(A / sub, ignore_errors=True)

packs = []
for s in SOURCES:
    packs += [d for d in s.iterdir() if d.is_dir()]
packs.sort(key=lambda d: d.name.lower())

styles = {c: [] for c in PREFIX}
credits = []
used = set()

# Bereits vorhandene (von Hand gepflegte) Kristall-Texturen – neue Pack-Kristalle, die gleich aussehen, überspringen
CRYSTAL_KNOWN = set()
for _p in (A / 'textures/entity/crystal').glob('*.png'):
    _i = load(_p)
    if _i is not None:
        CRYSTAL_KNOWN.add(hashlib.sha1(_i.tobytes()).hexdigest())
seen = {c: set() for c in PREFIX}


def new_id(cat, name):
    """Neutrale ID ohne Pack-Namen, z. B. "totem_07"."""
    sid = f'{cat}_{len([s for s in used if s.startswith(cat + "_")]) + 1:02d}'
    used.add(sid)
    return sid


color_counts = {}


def add(cat, name, sid, acc, fr, extra, preview_img):
    pw, ph = save_preview(cat, sid, preview_img)
    ck = color_key(acc)
    color_counts[(cat, ck)] = color_counts.get((cat, ck), 0) + 1
    styles[cat].append((sid, ck, color_counts[(cat, ck)], acc, fr, extra, pw, ph))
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
        parent = 'minecraft:item/handheld_mace' if cat == 'mace' else 'minecraft:item/generated'
        write_json(A / f'models/item/{cat}/{sid}.json', {'parent': parent, 'textures': {'layer0': f'daristyles:item/{cat}/{sid}'}})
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

        # ---- Obsidian (ganzer Block, alle Seiten gleich)
        f = block / 'obsidian.png'
        if f.exists() and sha(f) not in VANILLA:
            img = load(f)
            if img is not None and valid_square(img) and sha(f) not in seen['obsidian'] and not blocked('obsidian', img):
                seen['obsidian'].add(sha(f))
                sid = new_id('obsidian', name)
                save_tex(img, f, A / f'textures/block/obsidian/{sid}.png')
                write_json(A / f'models/block/obsidian/{sid}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'daristyles:block/obsidian/{sid}'}})
                write_json(A / f'items/obsidian/{sid}.json', {'model': {'type': 'minecraft:model', 'model': f'daristyles:block/obsidian/{sid}'}})
                add('obsidian', name, sid, accent(img), frames(img), '', img)

    # ---- Resourcepack-Kategorien (werden von der Mod in ein eigenes Pack kopiert, Wechsel = Neuladen)
    for cat, patterns in RP_CATEGORIES.items():
        files = {}
        for pat in patterns:
            for f in d.glob(pat):
                if f.is_file() and f.suffix == '.png' and sha(f) not in VANILLA:
                    files[f.relative_to(d).as_posix()] = f
        if cat == 'hearts' and not files:
            files = icons_hearts(d)
        if not files or (cat in RP_REQUIRED and not any(r in files for r in RP_REQUIRED[cat])):
            continue
        key = tuple(sorted((rel, sha(f) if isinstance(f, Path) else hashlib.sha1(f.tobytes()).hexdigest()) for rel, f in files.items()))
        if key in seen[cat]:
            continue
        imgs = {rel: (load(f) if isinstance(f, Path) else f) for rel, f in files.items()}
        imgs = {rel: im for rel, im in imgs.items() if im is not None}
        if not imgs:
            continue
        prev = rp_preview(cat, imgs)
        if prev is None or blocked(cat, prev):
            continue
        seen[cat].add(key)
        sid = new_id(cat, name)
        for rel, im in imgs.items():
            dst = A / 'rp' / cat / sid / rel
            dst.parent.mkdir(parents=True, exist_ok=True)
            im.save(dst)
            src = files[rel]
            if isinstance(src, Path):
                mc = Path(str(src) + '.mcmeta')
                if mc.exists():
                    try:
                        anim = json.loads(mc.read_text(encoding='utf-8-sig')).get('animation')
                        if isinstance(anim, dict):
                            write_json(Path(str(dst) + '.mcmeta'), {'animation': anim})
                    except Exception:
                        pass
        add(cat, name, sid, accent(prev), 1, str(len(imgs)), prev)

    # ---- Kristall (nur neue, die es noch nicht als eigenen Style gibt)
    f = d / 'textures/entity/end_crystal/end_crystal.png'
    if f.exists() and sha(f) not in VANILLA:
        img = load(f)
        if img is not None and img.width == img.height * 2 and img.width >= 64                 and hashlib.sha1(img.tobytes()).hexdigest() not in CRYSTAL_KNOWN and sha(f) not in seen['crystal']                 and not blocked('crystal', img):
            seen['crystal'].add(sha(f))
            sid = new_id('crystal', name)
            dst = A / f'textures/entity/crystal/pack/{sid}.png'
            dst.parent.mkdir(parents=True, exist_ok=True)
            img.save(dst)
            s = img.width / 64
            core = img.crop((int(40 * s), int(8 * s), int(48 * s), int(16 * s))).resize((32, 32), Image.NEAREST)
            add('crystal', name, sid, accent(core), 1, '', core)

    # ---- Rüstung: Item-Bilder + getragene Texturen (neu: equipment/humanoid[_leggings], alt: models/armor/*_layer_N)
    ARMOR_MATS = {'chainmail': 'chainmail', 'iron': 'iron', 'golden': 'gold', 'gold': 'gold', 'diamond': 'diamond', 'netherite': 'netherite', 'copper': 'copper'}
    found_items, found_worn = {}, {}
    if item.exists():
        for f in item.glob('*.png'):
            m = re.match(r'^(chainmail|iron|golden|gold|diamond|netherite|copper)_(helmet|chestplate|leggings|boots)$', f.stem)
            if m and sha(f) not in VANILLA:
                img = load(f)
                if img is not None and valid_square(img):
                    mat = 'golden' if m.group(1) == 'gold' else m.group(1)
                    found_items[f'{mat}_{m.group(2)}'] = (f, img)
    eq = d / 'textures/entity/equipment'
    old_armor = d / 'textures/models/armor'
    for mat in ('chainmail', 'iron', 'gold', 'diamond', 'netherite', 'copper'):
        for layer, new_dir, old_n in (('humanoid', 'humanoid', 1), ('leggings', 'humanoid_leggings', 2)):
            f = eq / new_dir / f'{mat}.png'
            if not f.exists():
                f = old_armor / f'{mat}_layer_{old_n}.png'
            if f.exists() and sha(f) not in VANILLA:
                img = load(f)
                if img is not None and img.width == img.height * 2 and img.width >= 64:
                    found_worn[f'{mat}_{layer}'] = (f, img)
    if found_items or found_worn:
        key = tuple(sorted((k, sha(f)) for k, (f, _) in {**found_items, **found_worn}.items()))
        first = (found_items or found_worn)[next(iter(found_items or found_worn))][1]
        if key not in seen['armor'] and not blocked('armor', first):
            seen['armor'].add(key)
            sid = new_id('armor', name)
            for part, (f, img) in found_items.items():
                save_tex(img, f, A / f'textures/item/armor/{sid}/{part}.png')
                write_json(A / f'models/item/armor/{sid}/{part}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'daristyles:item/armor/{sid}/{part}'}})
                write_json(A / f'items/armor/{sid}/{part}.json', {'model': {'type': 'minecraft:model', 'model': f'daristyles:item/armor/{sid}/{part}'}})
            for part, (f, img) in found_worn.items():
                dst = A / f'textures/entity/armor/{sid}/{part}.png'
                dst.parent.mkdir(parents=True, exist_ok=True)
                img.save(dst)
            # Vorschau: bis zu 4 Rüstungsteile im 2x2-Raster (bevorzugt Diamant/Netherit)
            order = sorted(found_items, key=lambda p: (0 if p.startswith('diamond') else 1 if p.startswith('netherite') else 2, p))
            pieces = [found_items[p][1].crop((0, 0, found_items[p][1].width, found_items[p][1].width)).resize((16, 16), Image.NEAREST) for p in order[:4]]
            if pieces:
                prev = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
                for i, pc in enumerate(pieces):
                    prev.alpha_composite(pc, ((i % 2) * 16, (i // 2) * 16))
            else:
                w = first
                s = w.width / 64
                prev = w.crop((int(16 * s), int(16 * s), int(40 * s), int(32 * s))).resize((48, 32), Image.NEAREST)  # Brustteil
            add('armor', name, sid, accent(prev), 1, ','.join(sorted(found_items) + sorted(found_worn)), prev)

    # ---- Elytra: Rücken-Textur (Pflicht) + Item-Bild (optional, auch "kaputt")
    ent = d / 'textures/entity'
    f = ent / 'equipment/wings/elytra.png'
    if not f.exists():
        f = ent / 'elytra.png'  # alter Pfad (bis 1.21.1)
    if f.exists() and sha(f) not in VANILLA:
        img = load(f)
        if img is not None and img.width == img.height * 2 and img.width >= 64 and sha(f) not in seen['elytra']                 and not blocked('elytra', img):
            seen['elytra'].add(sha(f))
            sid = new_id('elytra', name)
            dst = A / f'textures/entity/elytra/{sid}.png'
            dst.parent.mkdir(parents=True, exist_ok=True)
            img.save(dst)
            parts = 'wings'
            fi = item / 'elytra.png'
            ii = load(fi) if fi.exists() and sha(fi) not in VANILLA else None
            if ii is not None and valid_square(ii):
                save_tex(ii, fi, A / f'textures/item/elytra/{sid}.png')
                fb = item / 'elytra_broken.png'
                if not fb.exists():
                    fb = item / 'broken_elytra.png'  # alter Dateiname
                ib = load(fb) if fb.exists() else None
                broken = f'daristyles:item/elytra/{sid}_broken' if ib is not None and valid_square(ib) else 'minecraft:item/elytra_broken'
                if ib is not None and valid_square(ib):
                    save_tex(ib, fb, A / f'textures/item/elytra/{sid}_broken.png')
                write_json(A / f'models/item/elytra/{sid}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'daristyles:item/elytra/{sid}'}})
                write_json(A / f'models/item/elytra/{sid}_broken.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': broken}})
                write_json(A / f'items/elytra/{sid}.json', {'model': {'type': 'minecraft:condition', 'property': 'minecraft:broken',
                    'on_false': {'type': 'minecraft:model', 'model': f'daristyles:item/elytra/{sid}'},
                    'on_true': {'type': 'minecraft:model', 'model': f'daristyles:item/elytra/{sid}_broken'}}})
                parts += ',item'
            s = img.width / 64
            wing = img.crop((int(22 * s), 0, int(46 * s), int(22 * s))).resize((48, 44), Image.NEAREST)  # rechter Flügel (Vorderseite)
            add('elytra', name, sid, accent(wing), 1, parts, wing)

    # ---- Schild (Entity-Textur 64x64; "nopattern" = mit Logo, "base" = Grundplatte für Banner-Muster)
    f = ent / 'shield_base_nopattern.png'
    if f.exists() and sha(f) not in VANILLA:
        img = load(f)
        if img is not None and img.width == img.height and img.width >= 64 and sha(f) not in seen['shield']                 and not blocked('shield', img):
            seen['shield'].add(sha(f))
            sid = new_id('shield', name)
            # im Schild-Atlas landet alles unter entity/shield/ (gilt für alle Namespaces)
            (A / 'textures/entity/shield').mkdir(parents=True, exist_ok=True)
            img.save(A / f'textures/entity/shield/dari_{sid}_nopattern.png')
            parts = 'nopattern'
            fb = ent / 'shield_base.png'
            if fb.exists() and sha(fb) not in VANILLA:
                ib = load(fb)
                if ib is not None and ib.size == img.size:
                    ib.save(A / f'textures/entity/shield/dari_{sid}_base.png')
                    parts += ',base'
            s = img.width / 64
            front = img.crop((int(1 * s), int(1 * s), int(13 * s), int(23 * s))).resize((48, 88), Image.NEAREST)
            add('shield', name, sid, accent(front), 1, parts, front)

    # ---- Inventar
    f = d / 'textures/gui/container/inventory.png'
    if f.exists() and sha(f) not in VANILLA:
        img = load(f)
        if img is not None and img.width == img.height and img.width >= 256 and sha(f) not in seen['inventory']                 and not blocked('inventory', img):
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
    body = ',\n'.join(f'\t\t\t\tnew PackStyle({jstr(cat)}, {jstr(i)}, {jstr(ck)}, {num}, 0x{a:08X}, {f}, {jstr(x)}, {pw}, {ph})'
                      for i, ck, num, a, f, x, pw, ph in items)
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

# Herkunft nur lokal festhalten – nicht in der Mod-Jar und (per .gitignore) nicht auf GitHub.
local = MOD / 'tools' / 'pack_credits.local.txt'
sky = ''
if local.exists() and '\n=== Himmel ===' in local.read_text(encoding='utf-8'):
    sky = '\n=== Himmel ===' + local.read_text(encoding='utf-8').split('\n=== Himmel ===')[1]
local.write_text('DariStyles – Herkunft der Pack-Styles (nur lokal, wird nicht veröffentlicht)\n\n'
                 + '\n'.join(credits) + '\n' + sky, encoding='utf-8')
(A / 'CREDITS.txt').unlink(missing_ok=True)
print(' '.join(f'{c}={len(v)}' for c, v in styles.items()))
