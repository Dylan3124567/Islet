#makes textures.html, a page to draw on every texture:
#python tools/page.py <hyitems.json>
import base64
import json
import re
import sys
from collections import defaultdict
from pathlib import Path
import items

HERE = Path(__file__).parent
ROOT = Path("src/main/resources/assets/islet")
ART = ROOT / "textures"
FOLDERS = {"menu": "Menu icons", "attribute_shard": "Shards", "enchanted_book": "Enchanted books", "potion": "Potions", "rune": "Runes"}
KINDS = {
    "Weapons": "SWORD LONGSWORD BOW ARROW WAND GAUNTLET ARROW_POISON",
    "Tools": "PICKAXE DRILL AXE HOE SPADE SHOVEL SHEARS FISHING_ROD FISHING_WEAPON VACUUM LASSO CHISEL FISHING_NET",
    "Accessories and equipment": "ACCESSORY NECKLACE CLOAK BELT GLOVES BRACELET",
    "Pet items": "PET_ITEM",
    "Travel scrolls": "TRAVEL_SCROLL",
}
ORDER = ["Armor", "Weapons", "Tools", "Accessories and equipment", "Shards", "Enchanted books", "Potions", "Runes", "Pet items", "Travel scrolls", "Other items", "Menu icons", "Interface", "Blocks"]
FRAMES = {"_pulling_0": "pulled a bit", "_pulling_1": "pulled halfway", "_pulling_2": "pulled all the way", "_cast": "cast"}
WORN = {"humanoid": "worn", "humanoid_leggings": "worn leggings"}


#the 3d ones, their picture is all the sides next to each other
SOLID = {path.stem for path in (ROOT / "models/item").glob("*.json") if "elements" in json.loads(path.read_text())}
PIECE = re.compile(r"\s*\b(Helmet|Chestplate|Leggings|Boots)\b")
POTION = re.compile(r"^(.+?)(?:_([23]))?(_splash)?$")


def title(key):
    return key.replace("_", " ").capitalize()


def potion(entry, key):
    effect, level, splash = POTION.match(key.split("/")[1]).groups()
    entry["set"] = effect
    entry["name"] = title(effect) + {None: "", "2": ", level 3 and up", "3": ", level 5 and up"}[level] + (", splash" if splash else "")


def models(node):
    if isinstance(node, dict):
        if isinstance(node.get("model"), str):
            yield node["model"]
        for value in node.values():
            yield from models(value)
    elif isinstance(node, list):
        for value in node:
            yield from models(value)


def users():
    #the items that show a picture, the same pixels share one file
    found = defaultdict(list)
    for path in sorted((ROOT / "items").rglob("*.json")):
        key = path.relative_to(ROOT / "items").with_suffix("").as_posix()
        for model in models(json.loads(path.read_text())):
            name = json.loads((ROOT / "models" / (model.split(":")[1] + ".json")).read_text())["textures"]
            name = (name.get("layer0") or name["all"]).split(":")[1]
            if key not in found[name]:
                found[name].append(key)
    return found


def itemEntry(path, keys, known):
    name = path.split("/")[-1]
    key = next((k for k in keys if name.startswith(k.replace("/", "_").replace(";", "_"))), keys[0] if keys else name)
    frame = next((text for end, text in FRAMES.items() if name.endswith(end)), "")
    names = [known[k.upper()]["name"] if k.upper() in known else title(k.split("/")[-1]) for k in keys]
    entry = {"name": (known[key.upper()]["name"] if key.upper() in known else title(key.split("/")[-1])) + (", " + frame if frame else "")}
    if len(names) > 1:
        entry["uses"] = names
    item = known.get(key.upper())
    if name in SOLID:
        entry["kind"] = "Blocks"
    elif "/" in key:
        entry["kind"] = FOLDERS[key.split("/")[0]]
        if key.startswith("potion/"):
            potion(entry, key)
    elif item and items.pieceOf(item):
        entry["kind"] = "Armor"
        entry["set"] = items.setKey(item).lower()
    else:
        category = item["category"] if item else ""
        entry["kind"] = next((kind for kind, all in KINDS.items() if category in all.split()), "Other items")
    return entry


def main():
    known = items.loadItems(sys.argv[1], "")
    tiers = {i["id"]: i.get("tier", "COMMON") for i in json.loads(Path(sys.argv[1]).read_text(encoding="utf8"))["items"]}
    used = users()
    ratings = json.loads((HERE / "ratings.json").read_text(encoding="utf8"))
    out = []
    for file in sorted(ART.rglob("*.png")):
        path = file.relative_to(ART).with_suffix("").as_posix()
        name = file.stem
        if path.startswith("item/"):
            entry = itemEntry(path, used.get(path, []), known)
            tier = next((tiers[k.upper()] for k in used.get(path, []) if k.upper() in tiers), "")
            if tier:
                entry["tier"] = tier.lower()
        elif path.startswith("entity/parts/"):
            entry = {"name": title(name) + ", 3D part", "kind": "Armor", "set": re.sub("_(leggings|cap|glow.)$", "", name)}
        elif path.startswith("entity/"):
            entry = {"name": title(name) + ", " + WORN[path.split("/")[2]], "kind": "Armor", "set": name, "worn": path.split("/")[2]}
        else:
            entry = {"name": title(name), "kind": "Blocks" if path.startswith("block/") else "Interface"}
            if path.startswith("gui/"):
                entry["name"] += " (%s)" % (path.split("/")[2] if path.count("/") > 2 else "panels")
        entry["path"] = path
        if ratings.get(path, {}).get("edited"):
            entry["took"] = ratings[path]["edited"]
        entry["png"] = base64.b64encode(file.read_bytes()).decode()
        meta = Path(str(file) + ".mcmeta")
        if meta.exists():
            entry["meta"] = meta.read_text()
        out.append(entry)

    #the icons are there twice, for the items in a menu and for our own screens
    icons = {entry["png"]: entry for entry in out if entry["kind"] == "Menu icons"}
    for entry in [e for e in out if e["kind"] == "Interface" and e["png"] in icons]:
        icons[entry["png"]].setdefault("also", []).append(entry["path"])
        out.remove(entry)

    #a set is called like its pieces without the word for the piece
    sets = {entry["set"]: title(entry["set"]) for entry in out if "set" in entry}
    for entry in out:
        if entry["kind"] == "Armor" and "worn" not in entry and PIECE.search(entry["name"]):
            sets[entry["set"]] = re.sub("^of (the )?", "", PIECE.sub("", entry["name"]).strip())
    for entry in out:
        if "worn" in entry:
            entry["name"] = sets[entry["set"]] + ", " + WORN[entry["worn"]]
    out.sort(key=lambda e: (ORDER.index(e["kind"]), e.get("set", ""), "worn" in e, e["name"].lower() if "set" not in e else ""))
    page = (HERE / "page.html").read_text(encoding="utf8")
    data = json.dumps({"textures": out, "sets": sets}, ensure_ascii=False, separators=(",", ":")).replace("</", "<\\/")
    Path("textures.html").write_text(page.replace("/*DATA*/", "const DATA = " + data + ";"), encoding="utf8", newline="\n")
    print(len(out), "pictures,", len(sets), "sets")


if __name__ == "__main__":
    main()
