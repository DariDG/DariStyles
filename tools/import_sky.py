"""Import OptiFine/MCPatcher overworld skies (world0) from extracted pack folders.
Usage: python -I import_sky.py <extracted_items_dir> <mod_root>
Writes textures to assets/daristyles/textures/sky/<id>/, a preview per sky, and assets/daristyles/skies.json."""
import colorsys, hashlib, json, re, shutil, sys
from pathlib import Path
from PIL import Image

src, mod = Path(sys.argv[1]), Path(sys.argv[2])
A = mod / 'src/main/resources/assets/daristyles'
OUT_TEX = A / 'textures/sky'
MAX_W = 1024  # 3 faces x ~341 px – keeps the jar small
BLENDS = {'add', 'alpha', 'replace', 'multiply', 'screen', 'dodge', 'burn', 'subtract', 'overlay'}

def parse_props(text):
    props = {}
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith('#') or '=' not in line:
            continue
        k, v = line.split('=', 1)
        props[k.strip()] = v.strip()
    return props

def ticks(t):
    """OptiFine time 'hh:mm' -> world ticks (6:00 = 0)."""
    m = re.match(r'^(\d{1,2}):(\d{2})$', t or '')
    if not m:
        return None
    h, mi = int(m.group(1)), int(m.group(2))
    return int((h * 1000 + mi * 1000 / 60 - 6000) % 24000)

def clean_name(d):
    parts = [s for s in d.split('__') if s]
    name = parts[-1] if len(parts) > 1 and len(parts[-1]) >= 3 else parts[0]
    name = re.sub(r'^root_?', '', name).split('_zip_')[-1]
    name = re.sub(r'\.zip$', '', name)
    name = re.sub(r'_+', ' ', name).strip(' .-!')
    name = re.sub(r'^FrozenMod Bundled Packs ', '', name)
    return re.sub(r'\s+', ' ', name)[:40] or 'Sky'

def slug(s):
    return re.sub(r'[^a-z0-9]+', '_', s.lower()).strip('_')[:36] or 'sky'

def accent(img):
    small = img.convert('RGB').resize((32, 32))
    px = list(small.getdata())
    px.sort(key=lambda p: -(max(p) - min(p)) - sum(p) / 6)
    top = px[:200]
    r = sum(p[0] for p in top) // len(top); g = sum(p[1] for p in top) // len(top); b = sum(p[2] for p in top) // len(top)
    h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    l = min(max(l, 0.5), 0.75)
    r, g, b = [int(c * 255) for c in colorsys.hls_to_rgb(h, l, s)]
    return 0xFF000000 | r << 16 | g << 8 | b

shutil.rmtree(OUT_TEX, ignore_errors=True)
skies, seen, used, credits, color_counts = [], set(), set(), [], {}


def color_key(argb):
    """Farbname (Sprachschlüssel) aus der Akzentfarbe – statt des Pack-Namens."""
    r, g, b = (argb >> 16) & 255, (argb >> 8) & 255, argb & 255
    h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    if s < 0.15:
        return 'white' if l > 0.8 else 'black' if l < 0.2 else 'gray'
    deg = h * 360
    for limit, key in ((15, 'red'), (45, 'orange'), (70, 'yellow'), (100, 'lime'), (160, 'green'),
                       (195, 'cyan'), (250, 'blue'), (285, 'purple'), (320, 'magenta'), (345, 'pink'), (361, 'red')):
        if deg < limit:
            return key
    return 'red'

for d in sorted([d for d in src.iterdir() if d.is_dir()], key=lambda d: d.name.lower()):
    worlds = [p for p in [d / 'optifine/sky/world0', d / 'mcpatcher/sky/world0'] if p.is_dir()]
    if not worlds:
        continue
    wdir = worlds[0]
    props_files = sorted(wdir.glob('*.properties'), key=lambda p: [int(x) if x.isdigit() else x for x in re.split(r'(\d+)', p.stem)])
    layers, files = [], {}
    for pf in props_files:
        if pf.name.startswith('._') or not re.match(r'^sky\d+$', pf.stem):
            continue
        try:
            p = parse_props(pf.read_text(encoding='utf-8-sig', errors='replace'))
        except Exception:
            continue
        source = p.get('source', f'./{pf.stem}.png')
        source = source.replace('\\', '/')
        if source.startswith('./'):
            tex = wdir / source[2:]
        else:
            tex = d / re.sub(r'^(assets/)?minecraft/', '', source)
        if not tex.exists() or tex.suffix.lower() != '.png':
            continue
        try:
            img = Image.open(tex); img.load()
        except Exception:
            continue
        w, h = img.size
        if w < 6 or abs(w / h - 1.5) > 0.05:  # must be a 3x2 cube layout
            continue
        blend = p.get('blend', 'add').lower()
        if blend not in BLENDS:
            blend = 'add'
        fade = None
        if 'startFadeIn' in p or 'endFadeOut' in p:
            sfi, efi, sfo, efo = (ticks(p.get(k)) for k in ('startFadeIn', 'endFadeIn', 'startFadeOut', 'endFadeOut'))
            if None not in (sfi, efi, efo):
                if sfo is None:  # OptiFine: startFadeOut = endFadeOut - (endFadeIn - startFadeIn)
                    sfo = (efo - ((efi - sfi) % 24000)) % 24000
                fade = [sfi, efi, sfo, efo]
        try:
            axis = [float(x) for x in p.get('axis', '0.0 0.0 1.0').split()][:3]
            if len(axis) != 3:
                axis = [0.0, 0.0, 1.0]
        except ValueError:
            axis = [0.0, 0.0, 1.0]
        try:
            speed = float(p.get('speed', '1'))
        except ValueError:
            speed = 1.0
        weather = [x for x in p.get('weather', 'clear').lower().split() if x in ('clear', 'rain', 'thunder')] or ['clear']
        key = tex.name
        files[key] = img
        layers.append({'texture': key, 'blend': blend, 'rotate': p.get('rotate', 'true').lower() != 'false',
                       'speed': speed, 'axis': axis, 'fade': fade, 'weather': weather})
    if not layers:
        continue
    hv = hashlib.sha1(b''.join(hashlib.sha1(files[l['texture']].tobytes()).digest() for l in layers)
                      + json.dumps(layers, sort_keys=True).encode()).hexdigest()
    if hv in seen:
        continue
    seen.add(hv)
    name = clean_name(d.name)
    sid = f'sky_{len(used) + 1:02d}'  # neutrale ID ohne Pack-Namen
    used.add(sid)

    out_dir = OUT_TEX / sid
    out_dir.mkdir(parents=True, exist_ok=True)
    tex_ids = {}
    for i, (fname, img) in enumerate(files.items()):
        im = img.convert('RGBA')
        if im.width > MAX_W:
            im = im.resize((MAX_W, MAX_W * 2 // 3), Image.LANCZOS)
        out_name = f'layer{i}.png'
        im.save(out_dir / out_name, optimize=True)
        tex_ids[fname] = f'daristyles:textures/sky/{sid}/{out_name}'
    for l in layers:
        l['texture'] = tex_ids[l['texture']]

    # Vorschau: Seiten-Fläche (untere Reihe, Mitte) der Ebene, die mittags am stärksten sichtbar ist
    def noon_vis(l):
        f = l['fade']
        if not f:
            return 1
        t = 6000
        sfi, efi, sfo, efo = f
        inside = lambda a, b: (a <= t <= b) if a <= b else (t >= a or t <= b)
        return 1 if inside(efi, sfo) else 0
    main = max(layers, key=lambda l: (noon_vis(l), l['blend'] in ('replace', 'alpha')))
    main_img = files[[k for k, v in tex_ids.items() if v == main['texture']][0]].convert('RGBA')
    fw = main_img.width // 3
    face = main_img.crop((fw, main_img.height // 2, fw * 2, main_img.height)).resize((64, 64), Image.LANCZOS)
    bg = Image.new('RGBA', face.size, (20, 22, 36, 255)); bg.alpha_composite(face)
    bg.save(out_dir / 'preview.png')

    acc = accent(bg)
    ck = color_key(acc)
    color_counts[ck] = color_counts.get(ck, 0) + 1
    credits.append(f'{sid}  <-  {name}')
    skies.append({'id': sid, 'color': ck, 'number': color_counts[ck], 'accent': acc,
                  'preview': f'daristyles:textures/sky/{sid}/preview.png', 'layers': layers})

(A / 'skies.json').write_text(json.dumps(skies, indent=1, ensure_ascii=False), encoding='utf-8')

# Herkunft nur lokal (nicht in der Mod, per .gitignore nicht auf GitHub)
local = mod / 'tools' / 'pack_credits.local.txt'
prev = local.read_text(encoding='utf-8').split('\n=== Himmel ===')[0].rstrip('\n') if local.exists() else ''
local.write_text(prev + '\n\n=== Himmel ===\n' + '\n'.join(credits) + '\n', encoding='utf-8')
size = sum(f.stat().st_size for f in OUT_TEX.rglob('*.png')) / 1e6
print(f'skies={len(skies)} layers={sum(len(s["layers"]) for s in skies)} size={size:.1f}MB')
