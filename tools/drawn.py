#takes the file saved in textures.html and puts the edits in the mod, run it from the project folder:
#python tools/drawn.py <islet-textures.zip>
#the edits stay in tools/drawn, so textures.py and hud.py put them back after drawing everything again
import json
import shutil
import sys
import zipfile
from io import BytesIO
from pathlib import Path
from zlib import crc32
from PIL import Image

HERE = Path(__file__).parent
DRAWN = HERE / "drawn"
ART = Path("src/main/resources/assets/islet/textures")
FOLDER = "assets/islet/textures/"


def pictures():
    return {path.relative_to(DRAWN).as_posix(): path for path in sorted(DRAWN.rglob("*.png"))}


def copy():
    for name, path in pictures().items():
        if not (ART / name).exists():
            print("no texture for", name)
        elif not helmet(path, ART / name):
            shutil.copyfile(path, ART / name)


def helmet(path, ours):
    #a sheet from before its helmet was drawn gets that helmet, everything he painted stays
    if "equipment/humanoid/" not in path.as_posix():
        return False
    img, top = Image.open(path).convert("RGBA"), (0, 0, 64, 16)
    if img.crop(top).getbbox():
        return False
    img.paste(Image.open(ours).convert("RGBA").crop(top), (0, 0))
    img.save(ours)
    return True


def unpack(file):
    before = set(pictures())
    old = json.loads((HERE / "ratings.json").read_text(encoding="utf8"))
    with zipfile.ZipFile(file) as pack:
        ratings = json.loads(pack.read("ratings.json"))
        for path, r in ratings.items():
            r["edited"] = old.get(path, {}).get("edited", 0)
        names = [n[len(FOLDER):] for n in pack.namelist() if n.startswith(FOLDER) and n.endswith(".png")]
        for name in names:
            #only pictures the mod has, so nothing lands anywhere else
            if ".." in name or not (ART / name).exists():
                print("no texture for", name)
                continue
            data = pack.read(FOLDER + name)
            Image.open(BytesIO(data)).verify()
            (DRAWN / name).parent.mkdir(parents=True, exist_ok=True)
            (DRAWN / name).write_bytes(data)
            #the page stops showing an edit once its in here
            ratings.get(name[:-4], {})["edited"] = crc32(data)
    (HERE / "ratings.json").write_text(json.dumps(ratings, indent=1, ensure_ascii=False) + "\n", encoding="utf8", newline="\n")
    print(len(names), "edits,", sum("rating" in r for r in ratings.values()), "ratings")
    for name in sorted(before - set(names)):
        print("drawn earlier and kept:", name)
    for path, r in sorted(ratings.items(), key=lambda e: e[1].get("rating", 11)):
        if r.get("rating", 11) <= 5 or "note" in r:
            print(r.get("rating", "-"), path, r.get("note", ""))


if __name__ == "__main__":
    unpack(sys.argv[1])
    copy()
