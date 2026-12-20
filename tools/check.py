#looks over what textures.py wrote: every definition points at a model, every model at a picture
import json
import sys
from pathlib import Path
from PIL import Image

root = Path("src/main/resources/assets/islet")
bad = []


def modelsIn(node):
    if isinstance(node, dict):
        if "model" in node and isinstance(node["model"], str):
            yield node["model"]
        for v in node.values():
            yield from modelsIn(v)
    elif isinstance(node, list):
        for v in node:
            yield from modelsIn(v)


for path in (root / "items").rglob("*.json"):
    for model in modelsIn(json.loads(path.read_text())):
        file = root / "models" / (model.split(":")[1] + ".json")
        if not file.exists():
            bad.append("%s needs %s" % (path.name, model))
for path in (root / "models/item").glob("*.json"):
    name = next(iter(json.loads(path.read_text())["textures"].values())).split(":")[1]
    if not (root / "textures" / (name + ".png")).exists():
        bad.append("%s has no picture" % path.name)
solid = {path.stem for path in (root / "models/item").glob("*.json") if "elements" in json.loads(path.read_text())}
for path in (root / "textures/item").glob("*.png"):
    if path.stem not in solid and Image.open(path).size != (16, 16):
        bad.append("%s isnt 16x16" % path.name)
    if not Image.open(path).convert("RGBA").getbbox():
        bad.append("%s is empty" % path.name)
for path in (root / "equipment").rglob("*.json"):
    for layer, entries in json.loads(path.read_text())["layers"].items():
        if not (root / "textures/entity/equipment" / layer / (entries[0]["texture"].split(":")[1] + ".png")).exists():
            bad.append("%s has no %s layer" % (path.name, layer))
for path in (root / "parts").glob("*.json"):
    if not (root / "textures/entity/parts" / (json.loads(path.read_text())["texture"] + ".png")).exists():
        bad.append("%s has no picture" % path.name)
print("\n".join(bad[:20]) or "all good")
sys.exit(1 if bad else 0)
