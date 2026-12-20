#makes all the art of Islet out of the text pictures in this folder. run it from the project folder:
#python tools/textures.py <hyitems.json> <neurepo folder> [--probe <json>]
#same input, same output. every generated file is listed in tools/generated.txt so old ones get removed
import argparse
import hashlib
import json
from io import BytesIO
from pathlib import Path
from PIL import Image, ImageChops, ImageColor
import armor
import art
import blocks
import drawn
import fire
import items
import match
import model
import parts
import smooth
import things

HERE = Path(__file__).parent
ROOT = Path("src/main/resources/assets/islet")
LIST = HERE / "generated.txt"
PARENT = {"hand": "handheld", "rod": "handheld_rod", "bow": "bow", None: "generated"}
#which tag tells them apart, and the folder the pictures are in
VARIANTS = {
    "ENCHANTED_BOOK": {"field": "enchantments", "dir": "enchanted_book", "keys": True},
    "ATTRIBUTE_SHARD": {"field": "attributes", "dir": "attribute_shard", "keys": True},
    "RUNE": {"field": "runes", "dir": "rune", "keys": True},
    "UNIQUE_RUNE": {"field": "runes", "dir": "rune", "keys": True},
    "POTION": {"field": "potion", "dir": "potion", "keys": False, "level": "potion_level", "steps": [3, 5], "flag": "splash"},
}
made = set()
pictures = {}
hand = drawn.pictures()
#pictures that started from one of his, they need no more shading
PAINTED = HERE / "painted"
BURNING = ("FLAMING",)


def write(path, data):
    path = ROOT / path
    path.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(data, dict):
        data = (json.dumps(data, indent=1) + "\n").encode()
    if isinstance(data, Image.Image):
        #optimised so the jar stays small
        out = BytesIO()
        data.save(out, "PNG", optimize=True)
        data = out.getvalue()
    if not path.exists() or path.read_bytes() != data:
        path.write_bytes(data)
    made.add(path.as_posix())


def painted(folder, name):
    path = PAINTED / folder / (name + ".png")
    return Image.open(path).convert("RGBA") if path.exists() else None


def picture(name, img, parent):
    img = painted("item", name) or smooth.item(img)
    #the same pixels share one file, a hand drawn one is always on its own
    key = name if "item/%s.png" % name in hand else hashlib.sha1(img.tobytes() + parent.encode()).hexdigest()
    if key not in pictures:
        pictures[key] = name
        write("textures/item/%s.png" % name, img)
        write("models/item/%s.json" % name, {"parent": "minecraft:item/" + parent, "textures": {"layer0": "islet:item/" + name}})
    return {"type": "minecraft:model", "model": "islet:item/" + pictures[key]}


def definition(refs):
    if "pulling_0" in refs:
        return {"type": "minecraft:condition", "property": "minecraft:using_item", "on_false": refs[""],
            "on_true": {"type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05, "fallback": refs["pulling_0"],
                "entries": [{"threshold": 0.65, "model": refs["pulling_1"]}, {"threshold": 0.9, "model": refs["pulling_2"]}]}}
    if "cast" in refs:
        return {"type": "minecraft:condition", "property": "minecraft:fishing_rod/cast", "on_false": refs[""], "on_true": refs["cast"]}
    return refs[""]


def item(key, frames, hold=None):
    name = key.lower().replace("/", "_").replace(";", "_")
    refs = {frame: picture(name + ("_" + frame if frame else ""), img, PARENT[hold]) for frame, img in frames.items()}
    write("items/%s.json" % key.lower(), {"model": definition(refs)})


def dress(found, made):
    sets = armor.load()
    special = {}
    for key, pieces in sorted(items.armorSets(found).items()):
        layers = armor.drawWorn(sets[key])
        for piece in pieces:
            kind = armor.KINDS[items.pieceOf(piece)]
            icon = sets[key].icon(kind, made)
            item(piece["id"], {"": icon})
            name = piece["id"].lower()
            path = hand.get("item/%s.png" % name)
            own = Image.open(path).convert("RGBA") if path else painted("item", name)
            look = own or smooth.item(icon)
            if kind in ("legs", "hat"):
                special[piece["id"]] = key, kind, look
            if own or sets[key].pieces[kind].whole or sets[key].name + ":" + kind in made or kind in sets[key].same:
                if kind == "chest":
                    match.chest(layers["humanoid"], look, "around" if "around" in sets[key].same else "keep" if "back" in sets[key].pieces["chest"].worn else None)
                elif kind == "legs":
                    layers["humanoid_leggings"] = match.legs(look)
                elif kind == "boots":
                    match.boots(layers["humanoid"], look)
            write("equipment/%s.json" % piece["id"].lower(), {"layers": {layer: [{"texture": "islet:" + key.lower()}] for layer in layers}})
        hat = painted("hat", key.lower())
        if hat:
            layers["humanoid"].paste(hat, (0, 0))
        for layer, img in layers.items():
            write("textures/entity/equipment/%s/%s.png" % (layer, key.lower()), img)
            for i in range(1, fire.FRAMES) if key in BURNING else ():
                write("textures/entity/equipment/%s/%s_%d.png" % (layer, key.lower(), i), fire.frame(img, i))
        for i in range(1, fire.FRAMES) if key in BURNING else ():
            for piece in pieces:
                write("equipment/%s/%d.json" % (piece["id"].lower(), i), {"layers": {layer: [{"texture": "islet:%s_%d" % (key.lower(), i)}] for layer in layers}})
    for id, part in parts.make(sets, special).items():
        data, picture, glows = part.build()
        write("parts/%s.json" % id.lower(), data)
        write("textures/entity/parts/%s.png" % part.name, picture)
        for i, glow in enumerate(glows):
            write("textures/entity/parts/%s_glow%d.png" % (part.name, i), glow)
    return len(sets)


def sprites(icons):
    gui = "textures/gui/sprites/"
    for name, icon in icons.items():
        write(gui + "icon/%s.png" % name, painted("item", "menu_" + name) or smooth.item(icon.frames()[""]))
    for name in ("purse", "bits"):
        write(gui + "hud/%s.png" % name, smooth.item(icons[name].frames()[""]))
    for name, thing in things.read(HERE / "sprites.txt").items():
        name, _, border = name.partition(":")
        img = thing.frames()[""]
        path = ("textures/" if name.startswith("block/") else gui) + name + ".png"
        write(path, img)
        if border:
            write(path + ".mcmeta", {"gui": {"scaling": {"type": "nine_slice", "width": img.width, "height": img.height, "border": int(border)}}})


def pad():
    #one arrow as wide as the pad, every frame it is two pixels further. the game stretches it over all the blocks
    w, h = 64, 32
    arrow = ["fffbe0"] * 2 + ["ffe04a"] * 4 + ["ffb020"] * 5 + ["f27a12"] * 4 + ["b8440e"] * 2 + ["141c40"] * 2
    floor = ["26346e"] * 5 + ["1c2858"] * 6 + ["141c40"] * 2
    rim = ["0e1430", "3a8ad8", "9adcff", "3a8ad8", "0e1430"]
    frame = Image.new("RGBA", (w, h))
    for x in range(w):
        side = min(x, w - 1 - x)
        for y in range(h):
            row = (arrow + floor)[int(y - (w / 2 - side) * 0.75) % h]
            frame.putpixel((x, y), ImageColor.getrgb("#" + (rim[side] if side < len(rim) else row)) + (255,))
    strip = Image.new("RGBA", (w, h * h // 2))
    for y in range(0, strip.height, h):
        strip.paste(ImageChops.offset(frame, 0, -(y // h) * 2), (0, y))
    write("textures/block/pad.png", strip)
    write("textures/block/pad.png.mcmeta", {"animation": {"frametime": 1, "width": w, "height": h}})


def solid():
    #real 3d blocks, they win over a flat drawing
    found = blocks.load()
    for name, block in found.items():
        name = name.lower()
        model, sheet = block.build()
        write("models/item/%s.json" % name, model)
        write("textures/item/%s.png" % name, sheet)
        write("items/%s.json" % name, {"model": {"type": "minecraft:model", "model": "islet:item/" + name}})
    return found


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("hyitems")
    ap.add_argument("neurepo")
    ap.add_argument("--probe")
    args = ap.parse_args()

    found = items.loadItems(args.hyitems, args.neurepo)
    models = model.load()
    worn = dress(found, models)
    icons = things.read(HERE / "icons.txt")
    block = solid()
    loose = {name: thing for name, thing in {**things.items(), **things.packs()}.items() if name not in block}
    #an enchanted one is the same thing, the game makes it shine
    copies = {"ENCHANTED_" + name: name for name in loose if "ENCHANTED_" + name in found and "ENCHANTED_" + name not in loose}
    loose.update({copy: loose[name] for copy, name in copies.items()})
    folders = {"": loose, "enchanted_book/": things.books(), "potion/": things.potions(), "attribute_shard/": things.shards(), "rune/": things.runes(), "menu/": icons}
    for key, thing in models.items():
        folder = key[:key.find("/") + 1]
        if ":" not in key:
            folders[folder][key[len(folder):]] = thing
    for folder, group in folders.items():
        #copies last, what they copy has to be there
        for key, thing in sorted(group.items(), key=lambda e: (e[0] in copies, e[0])):
            if key in copies and "item/%s.png" % key.lower() not in hand:
                write("items/%s.json" % key.lower(), json.loads((ROOT / ("items/%s.json" % copies[key].lower())).read_text()))
            else:
                item(folder + key, thing.frames(), thing.hold)
    sprites(icons)
    pad()
    write("variants.json", VARIANTS)

    old = set(LIST.read_text().split()) if LIST.exists() else set()
    for path in sorted(old - made):
        Path(path).unlink(missing_ok=True)
    LIST.write_text("\n".join(sorted(made)) + "\n", newline="\n")
    drawn.copy()
    print(worn, "sets,", ", ".join("%d %s" % (len(g), f.strip("/") or "items") for f, g in folders.items()) + ",", len(block), "blocks,", len(pictures), "pictures")
    bare = [i["id"] for i in found.values() if items.keep(i) and not items.pieceOf(i) and ";" not in i["id"] and i["id"] not in loose and i["id"] not in block]
    print(len(bare), "items keep their plain look")
    if args.probe:
        import probe
        probe.write(args.probe, found, loose, folders["enchanted_book/"], folders["attribute_shard/"], folders["rune/"])


if __name__ == "__main__":
    main()
