"""
Holt die für DariStyles relevanten Dateien aus Texturepacks – aus ZIP-Dateien UND entpackten Ordnern
(auch ZIPs in ZIPs / ZIPs in Ordnern).

Aufruf:
    python -I tools/extract_pack_assets.py <ausgabe_ordner> <quelle> [<quelle> ...]

<quelle> = eine .zip-Datei oder ein Ordner (z. B. texturepacks/). Pro gefundenem Pack entsteht in
<ausgabe_ordner> ein Unterordner mit dem Inhalt von "assets/minecraft" (nur die benötigten Dateien).

Sicherheit: Es wird nichts ausgeführt. Packs, die Programmcode enthalten (.class, .jar, .exe, ...),
werden komplett übersprungen und gemeldet. Ausgabepfade werden bereinigt.
"""
import io, os, re, sys, zipfile
from pathlib import Path

out_root = Path(sys.argv[1])
sources = [Path(p) for p in sys.argv[2:]]
out_root.mkdir(parents=True, exist_ok=True)

WANT = re.compile(
    r'assets/minecraft/('
    r'textures/item/(totem_of_undying|wind_charge|ender_pearl|golden_apple|enchanted_golden_apple|mace|elytra|broken_elytra|elytra_broken)\.png(\.mcmeta)?'
    r'|textures/item/(wooden|wood|stone|iron|golden|gold|diamond|netherite|copper)_(sword|axe|pickaxe)\.png(\.mcmeta)?'
    r'|textures/block/(respawn_anchor_[a-z0-9_]+|cobweb|obsidian)\.png(\.mcmeta)?'
    r'|textures/entity/(shield_base|shield_base_nopattern|elytra)\.png'
    r'|textures/entity/equipment/wings/elytra\.png'
    r'|textures/entity/end_crystal/end_crystal\.png'
    r'|textures/item/(breeze_rod|experience_bottle|trident)\.png(\.mcmeta)?'
    r'|textures/entity/trident\.png'
    r'|textures/block/(fire_0|fire_1|tnt_side|tnt_top|tnt_bottom|stone|grass_block_top|grass_block_side|grass_block_side_overlay|grass_block_snow)\.png(\.mcmeta)?'
    r'|textures/mob_effect/[a-z_]+\.png'
    r'|textures/particle/[a-z_0-9]+\.png(\.mcmeta)?'
    r'|textures/gui/sprites/hud/(heart/[a-z_]+|food_[a-z_]+|experience_bar_[a-z_]+)\.png(\.mcmeta)?'
    r'|textures/gui/icons\.png'
    r'|textures/item/(chainmail|iron|golden|gold|diamond|netherite|copper)_(helmet|chestplate|leggings|boots)\.png(\.mcmeta)?'
    r'|textures/entity/equipment/(humanoid|humanoid_leggings)/(chainmail|iron|gold|diamond|netherite|copper)\.png'
    r'|textures/models/armor/(chainmail|iron|gold|diamond|netherite)_layer_(1|2)\.png'
    r'|textures/gui/container/inventory\.png'
    r'|textures/gui/widgets\.png'
    r'|textures/gui/sprites/hud/(hotbar|hotbar_selection|hotbar_offhand_left|hotbar_offhand_right)\.png(\.mcmeta)?'
    r'|(optifine|mcpatcher)/sky/.*'
    r')$', re.I)
CODE = re.compile(r'\.(exe|jar|bat|cmd|ps1|vbs|dll|js|scr|lnk|msi|py|sh|class|hta|reg)$', re.I)
MAX = 30_000_000
written = 0
skipped_code = set()


def safe(name):
    return re.sub(r'[^A-Za-z0-9._-]+', '_', name).strip('_')[:90] or 'x'


def store(label, path, data):
    global written
    m = WANT.search(path)
    root = path[:m.start()].rstrip('/')
    rel = m.group(0)[len('assets/minecraft/'):]
    target = out_root / safe(f'{label}__{root}') / Path(*[safe(p) for p in rel.split('/')])
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(data)
    written += 1


def handle_zip(zf, label):
    names = [i.filename for i in zf.infolist()]
    if any(CODE.search(n) for n in names):
        skipped_code.add(label)
        return
    for info in zf.infolist():
        n = info.filename.replace('\\', '/')
        if n.lower().endswith('.zip') and info.file_size < 400_000_000:
            try:
                with zipfile.ZipFile(io.BytesIO(zf.read(info))) as inner:
                    handle_zip(inner, f'{label}/{n}')
            except Exception:
                pass
        elif WANT.search(n) and not n.endswith('/') and info.file_size <= MAX:
            store(label, n, zf.read(info))


def handle_dir(base):
    # Packs mit Code finden (Ordner, in dem irgendwo eine Code-Datei liegt) → ganzen Top-Ordner überspringen
    for top in sorted(p for p in base.iterdir()):
        label = f'dir/{top.name}'
        if top.is_file():
            if top.suffix.lower() == '.zip':
                try:
                    with zipfile.ZipFile(top) as z:
                        handle_zip(z, f'zip/{top.name}')
                except Exception as e:
                    print('ZIP nicht lesbar:', top.name, e)
            continue
        files = [p for p in top.rglob('*') if p.is_file()]
        if any(CODE.search(p.name) for p in files):
            skipped_code.add(label)
            continue
        for p in files:
            rel = p.relative_to(base).as_posix()
            if p.suffix.lower() == '.zip':
                try:
                    with zipfile.ZipFile(p) as z:
                        handle_zip(z, f'dir/{rel}')
                except Exception:
                    pass
            elif WANT.search(rel) and p.stat().st_size <= MAX:
                # Label = Top-Ordner; store() schneidet am "assets/minecraft" ab
                store('dir', rel, p.read_bytes())


for src in sources:
    if src.is_dir():
        handle_dir(src)
    elif src.suffix.lower() == '.zip':
        with zipfile.ZipFile(src) as z:
            handle_zip(z, f'zip/{src.name}')

print(f'{written} Dateien extrahiert')
for s in sorted(skipped_code):
    print('ÜBERSPRUNGEN (enthält Programmcode):', s)
