#the old picture next to the new one, big and in the size of the game:
#python tools/look.py <out.png> <items, sets or files from models/...>
import sys
from pathlib import Path
from PIL import Image, ImageDraw
import armor
import model
import things

ART = Path("src/main/resources/assets/islet/textures")
SLOT = (139, 139, 139)
BIG = 6
KINDS = {"hat": "helmet", "chest": "chestplate", "legs": "leggings", "boots": "boots"}


def old(name):
    key, _, kind = name.partition(":")
    path = ART / "item" / ((key + "_" + KINDS[kind] if kind else key).lower().replace("/", "_") + ".png")
    return Image.open(path).convert("RGBA") if path.exists() else Image.new("RGBA", (16, 16))


def card(name, imgs, worn=None):
    width = len(imgs) * (16 * BIG + 4) + 40 + (44 * 5 + 6 if worn else 0)
    out = Image.new("RGB", (width, 16 * BIG + 16), (62, 62, 62))
    for i, img in enumerate(imgs):
        place(out, img, i * (16 * BIG + 4) + 2, 2, BIG)
    place(out, imgs[-1], len(imgs) * (16 * BIG + 4) + 2, 2, 2)
    if worn:
        place(out, worn, width - 44 * 5 - 2, 0, 4)
    ImageDraw.Draw(out).text((3, 16 * BIG + 3), name, fill=(240, 240, 240))
    return out


def place(out, img, x, y, scale):
    img = img.resize((img.width * scale, img.height * scale), 0)
    out.paste(SLOT, (x, y, x + img.width, y + img.height))
    out.paste(img, (x, y), img)


def main():
    files = [arg for arg in sys.argv[2:] if (model.HERE / "models" / (arg + ".py")).exists()]
    made = model.load(files)
    names = [name for name in made if name not in sys.argv] if files else []
    if len(files) < len(sys.argv) - 2:
        made = model.load([p.stem for p in (model.HERE / "models").glob("*.py") if p.stem not in files])
    sets = armor.load()
    drawn = things.items()
    cards = []
    for name in names + [arg for arg in sys.argv[2:] if arg not in files]:
        key, _, kind = name.partition(":")
        if kind:
            cards.append(card(name, [old(name), sets[key].icon(kind, made)]))
        elif name in sets:
            kinds = [kind for kind in KINDS if kind in sets[name].pieces]
            cards.append(card(name, [sets[name].icon(kind, made) for kind in kinds], armor.dressed(armor.drawWorn(sets[name]))))
        else:
            cards.append(card(name, [old(name)] + list((made.get(name) or drawn[name]).frames().values())))
    wide, rows, row = 1500, [], []
    for c in cards:
        if row and sum(x.width + 6 for x in row) + c.width > wide:
            rows.append(row)
            row = []
        row.append(c)
    rows.append(row)
    out = Image.new("RGB", (max(sum(c.width + 6 for c in r) for r in rows), sum(r[0].height + 6 for r in rows)), (30, 30, 30))
    y = 0
    for row in rows:
        x = 0
        for c in row:
            out.paste(c, (x, y))
            x += c.width + 6
        y += row[0].height + 6
    out.save(sys.argv[1])
    print(len(cards), "cards", out.size)


if __name__ == "__main__":
    main()
