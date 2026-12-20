#items that are a real 3d block: workbenches, pads, displays, little barns. every one is a few boxes in blocks/*.txt
#box A 1,0,1 14,12,14 is the material, the corner and the size. y goes up, north is the front
#a side name under a box starts a picture on it, both mirrors a box to the other side and four puts it in every corner
#only=north,south leaves the other sides out, good for signs that float
from pathlib import Path
from PIL import Image
import art
import parts

HERE = Path(__file__).parent
LIGHT = {"up": 0.35, "north": 0.1, "east": 0, "south": -0.1, "west": -0.1, "down": -0.8}
PATTERNS = {
    **art.PATTERNS,
    "planks": ["+....-..", "........", "..-.....", "--------", "..-....+", "........", "......-.", "--------"],
    "logs": ["+-..+-..", ".-...-..", ".-..+-..", "+-...-.."],
    "bricks": ["+++-+++-", "...-...-", "--------", "+-+++-++", ".-...-..", "--------"],
    "stone": ["..-..+..", ".--...-.", "+...-...", "..+.--.+", ".-......", "...-.+..", "-..+..--", ".+....-."],
    "roof": ["+.-+.-+.-", "..-..-..-", "---------"],
    "plain": ["."],
}


def numbers(text):
    return [float(n) for n in text.split(",")]


class Block:
    def __init__(self, name, lines):
        self.name, self.colors, self.boxes, self.frames = name, {}, [], []
        rows = None
        for line in lines:
            word, *more = line.split()
            if len(word) > 1 and word[1] == "=":
                #materials.txt style: color, kind and what its made of
                self.colors[word[0]] = [word[2:], *(more or ["cloth"])]
            elif word == "box":
                rows = None
                self.boxes.append((more[0], numbers(more[1]), numbers(more[2]), more[3:], {}))
            elif word in LIGHT and len(more) == 1:
                rows = []
                self.boxes[-1][4].setdefault(word, []).append((*(int(n) for n in more[0].split(",")), rows))
            elif word == "-":
                #starts over, only the colors stay
                self.boxes = []
            else:
                rows.append(line)

    def faces(self, letter, size, marks, light):
        color, kind, *pattern = self.colors[letter]
        ramps = [art.ramp(c, k) for c, k, *_ in (self.colors.get(ch, ["888888", "cloth"]) for ch in art.FILL)]
        nudge = PATTERNS[pattern[0]] if pattern else ["."]
        w, h, d = (max(1, round(n)) for n in size)
        found = {}
        for where, (a, b) in {"up": (w, d), "down": (w, d), "north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h)}.items():
            img = parts.side(a, b, art.ramp(color, kind), LIGHT[where] + light)
            for y in range(b):
                for x in range(a):
                    by = {"+": 0.45, "-": -0.6}.get(nudge[y % len(nudge)][x % len(nudge[y % len(nudge)])], 0)
                    if min(a, b) > 3 and (x in (0, a - 1) or y in (0, b - 1)):
                        by -= 0.35
                    if by:
                        level = 3 + light + LIGHT[where] + by + (0.5 - (y + 0.5) / b) * min(b, 8) * 0.22
                        img.putpixel((x, y), parts.tone(art.ramp(color, kind), level))
            for x, y, rows in marks.get(where, []):
                for j, row in enumerate(rows):
                    for i, ch in enumerate(row):
                        if ch == "." or not (0 <= x + i < a and 0 <= y + j < b):
                            continue
                        where_ = art.WHERE.get(ch)
                        img.putpixel((x + i, y + j), (0, 0, 0, 0) if ch == "_" else (*ramps[where_[0]][where_[1]][:3], 255) if where_ else tuple(art.Map().color(ch, ramps)[:3]) + (255,))
            found[where] = img
        return found

    def build(self):
        #every box and the pictures around it, then all pictures on one square sheet
        boxes = []
        for letter, start, size, more, marks in self.boxes:
            words = dict(w.split("=") for w in more if "=" in w)
            faces = self.faces(letter, size, marks, float(words.get("light", 0)))
            if "only" in words:
                faces = {where: faces[where] for where in words["only"].split(",")}
            for flipX, flipZ in [(0, 0)] + [(1, 0)] * ("both" in more or "four" in more) + [(0, 1)] * ("four" in more or "deep" in more) + [(1, 1)] * ("four" in more):
                at = [16 - start[0] - size[0] if flipX else start[0], start[1], 16 - start[2] - size[2] if flipZ else start[2]]
                element = {"from": at, "to": [a + s for a, s in zip(at, size)]}
                if "turn" in words:
                    axis, angle, *origin = words["turn"].split(",")
                    origin = [float(n) for n in origin] or [a + s / 2 for a, s in zip(at, size)]
                    if flipX:
                        origin[0] = 16 - origin[0]
                    element["rotation"] = {"origin": origin, "axis": axis, "angle": float(angle) * (-1 if flipX and axis != "x" else 1)}
                if self.colors[letter][1] == "glow":
                    element.update(shade=False, light_emission=12)
                boxes.append((element, faces))
        pictures = {}
        for _, faces in boxes:
            for img in faces.values():
                pictures.setdefault((img.size, img.tobytes()), img)
        room = 32
        while True:
            spots = pack(list(pictures), room)
            if spots:
                break
            room *= 2
        sheet = Image.new("RGBA", (room, room))
        for key, img in pictures.items():
            sheet.paste(img, spots[key])
        for element, faces in boxes:
            element["faces"] = {}
            for where, img in faces.items():
                x, y = spots[(img.size, img.tobytes())]
                element["faces"][where] = {"uv": [n * 16 / room for n in (x, y, x + img.width, y + img.height)], "texture": "#all"}
        texture = "islet:item/" + self.name.lower()
        return {"parent": "minecraft:block/block", "textures": {"all": texture, "particle": texture}, "elements": [e for e, _ in boxes]}, sheet


def pack(keys, room):
    #tallest first, in rows
    x = y = tall = 0
    spots = {}
    for key in sorted(keys, key=lambda k: (-k[0][1], -k[0][0])):
        (w, h), _ = key
        if x + w > room:
            x, y, tall = 0, y + tall, 0
        if w > room or y + h > room:
            return None
        spots[key] = (x, y)
        x, tall = x + w, max(tall, h)
    return spots


def load():
    blocks, found = {}, {}
    for path in sorted((HERE / "blocks").glob("*.txt")):
        for text in path.read_text().split("\n"):
            line = text.split(";")[0].strip()
            if line.startswith("["):
                names, _, base = line.strip("[]").partition(" < ")
                current = list(blocks[base]) if base else []
                for name in names.split():
                    blocks[name] = current
            elif line:
                current.append(line)
    for name, lines in blocks.items():
        if name.isupper():
            try:
                found[name] = Block(name, lines)
            except Exception as e:
                raise ValueError("in %s: %s" % (name, e))
    return found
