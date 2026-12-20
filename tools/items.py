#reads the item lists and picks the ones hypixel has no art for
import glob
import json
import re
from collections import defaultdict
from pathlib import Path

PIECES = ("helmet", "chestplate", "leggings", "boots")
PIECE_RE = re.compile(r"_(HELMET|CHESTPLATE|LEGGINGS|BOOTS)(_NEW)?$")
PERFECT = re.compile(r"^PERFECT_(?:HELMET|CHESTPLATE|LEGGINGS|BOOTS)_(\d+)$")
TAGS = re.compile(r"§.|%%\w+%%")
#one item on hypixel, but every color and every mood looks different
COLORS = "AQUA BLACK GREEN LIME ORANGE PINK PURPLE RED YELLOW".split()
PARTY = {"PARTY_HAT_CRAB": COLORS, "PARTY_HAT_CRAB_ANIMATED": COLORS, "PARTY_HAT_SLOTH": "CHEEKY COOL CUTE DERP FLUSHED GRUMPY HAPPY REGULAR SHOCK TEARS".split()}
SKIP = re.compile(r"^(ENCHANTED_|ORGANIC_|MIRRORED_|TEST_|CANCEL_)")


def clean(text):
    return TAGS.sub("", text).strip()


def loadItems(hyPath, neuDir):
    items = {}
    for entry in json.loads(Path(hyPath).read_text(encoding="utf8"))["items"]:
        color = tuple(int(c) for c in entry["color"].split(",")) if entry.get("color") else None
        items[entry["id"]] = dict(
            id=entry["id"], name=clean(entry["name"]), material=entry["material"],
            category=entry.get("category", ""), color=color, art=not entry.get("item_model", "minecraft:").startswith("minecraft:"), vanilla=False,
        )
    for path in sorted(glob.glob(str(Path(neuDir) / "items" / "*.json"))):
        d = json.loads(Path(path).read_text(encoding="utf8"))
        key = d["internalname"]
        if key in items or ";" not in key:
            continue
        model = re.search(r'ItemModel:"([^"]+)"', d["nbttag"])
        if model and not model.group(1).startswith("minecraft:"):
            continue
        items[key] = dict(
            id=key, name=clean(d["displayname"]), material=d["itemid"].split(":")[1].upper(),
            category="", color=None, art=False, vanilla=bool(d.get("vanilla")),
        )
    for id, looks in PARTY.items():
        for look in looks:
            items[id + "_" + look] = dict(items[id], id=id + "_" + look, name=items[id]["name"] + ", " + look.lower())
    return items


def pieceOf(item):
    if item["material"] == "MONSTER_EGG":
        return None
    m = PIECE_RE.search(item["id"])
    if m:
        return m.group(1).lower()
    cat = item["category"].lower()
    return cat if cat in PIECES else None


def setKey(item):
    perfect = PERFECT.match(item["id"])
    return "PERFECT_" + perfect.group(1) if perfect else PIECE_RE.sub("", item["id"])


def keep(item):
    #true for items that should get a texture of ours
    i = item["id"]
    if item["art"] or item["vanilla"]:
        return False
    if item["material"] in ("SKULL_ITEM", "SKULL"):
        #the only skulls we draw are the ones somebody wears
        return pieceOf(item) == "helmet" and item["category"] != "COSMETIC"
    if ":" in i or "-" in i or item["category"] == "COSMETIC" or SKIP.match(i):
        return False
    return i.replace("_", "") != item["material"].replace("_", "")


def armorSets(items):
    groups = defaultdict(list)
    for item in items.values():
        if keep(item) and pieceOf(item):
            groups[setKey(item)].append(item)
    return groups
