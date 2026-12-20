#the 3d parts of worn armor: crowns, horns, skirts and the star blanket. every part is a few boxes, the pictures around them are painted here
#x goes to the left of whoever wears it, y goes down and z to the back. a head is 8 wide and sits on y 0
import math
from PIL import Image
import armor
import art
import smooth
from heads import tone

ROOM = 64
#light on every side of a box
SIDES = {"up": 0.7, "north": 0.25, "west": -0.1, "east": -0.25, "south": -0.3, "down": -1.2}


def side(w, h, ramp, light):
    img = Image.new("RGBA", (w, h))
    for y in range(h):
        for x in range(w):
            level = 3 + light + (0.5 - (y + 0.5) / h) * min(h, 8) * 0.22 + (0.5 - (x + 0.5) / w) * min(w, 8) * 0.12
            if h > 2 and y == 0:
                level += 0.5
            if h > 2 and y == h - 1:
                level -= 0.7
            img.putpixel((x, y), tone(ramp, level))
    return img


def spin(turn):
    #the same order the game turns things in
    (a, b), (c, d), (e, f) = ((math.cos(math.radians(t)), math.sin(math.radians(t))) for t in turn)
    return [[e * c, e * d * b - f * a, e * d * a + f * b], [f * c, f * d * b + e * a, f * d * a - e * b], [-d, c * b, c * a]]


def angles(m):
    return tuple(round(math.degrees(t), 3) for t in (math.atan2(m[2][1], m[2][2]), math.asin(max(-1, min(1, -m[2][0]))), math.atan2(m[1][0], m[0][0])))


def times(m, v):
    return [sum(m[r][k] * v[k][0] for k in range(3)) for r in range(3)]


class Part:
    def __init__(self, name, alone=False):
        self.name, self.alone = name, alone
        self.cubes, self.faces, self.bright, self.cloth, self.glow, self.low = [], [], [], None, None, None

    def box(self, on, start, size, color, kind="metal", pivot=(0, 0, 0), turn=(0, 0, 0), grow=0, marks=None, both=False, light=0):
        #marks are small text pictures per side, their letters are colors
        ramp = art.ramp(color, kind)
        w, h, d = size
        shape = {"up": (w, d), "down": (w, d), "west": (d, h), "east": (d, h), "north": (w, h), "south": (w, h)}
        faces = {}
        for where, (a, b) in shape.items():
            img = side(a, b, ramp, SIDES[where] + light)
            for x, y, rows, colors in (marks or {}).get(where, []):
                for j, row in enumerate(rows):
                    for i, ch in enumerate(row):
                        if ch != "." and x + i < a and y + j < b:
                            spot = colors[ch]
                            img.putpixel((x + i, y + j), (0, 0, 0, 0) if spot is None else tuple(int(spot[k:k + 2], 16) for k in (0, 2, 4)) + (255,))
            faces[where] = img
        for flip in (False, True) if both else (False,):
            s = -1 if flip else 1
            cube = {"on": on, "from": [-start[0] - w if flip else start[0], start[1], start[2]], "box": list(size), "grow": list(grow) if isinstance(grow, tuple) else [grow] * 3,
                "pivot": [pivot[0] * s, pivot[1], pivot[2]], "turn": [turn[0], turn[1] * s, turn[2] * s]}
            if flip:
                cube["mirror"] = True
                cube["on"] = on.replace("left", "right")
            self.cubes.append(cube)
            self.faces.append(faces)
            self.bright.append(faces if kind == "glow" else None)
        return self

    def horn(self, on, at, thick, long, count, color, tip, kind, turn=(0, 0, 0), bend=(0, 0, 0), both=False, light=0):
        #a few boxes in a row, every one is turned a bit more and has more of the color of the tip
        way = spin(turn)
        for i in range(count):
            part = i / max(1, count - 1)
            wide = thick[0] + (thick[1] - thick[0]) * part
            size = max(1, round(wide))
            mixed = "".join("%02x" % round(int(color[k:k + 2], 16) * (1 - part) + int(tip[k:k + 2], 16) * part) for k in (0, 2, 4))
            spare = (wide - size) / 2
            self.box(on, (-size / 2, -long, -size / 2), (size, long, size), mixed, kind, pivot=at, turn=angles(way), grow=(spare, 0.15, spare), both=both, light=light)
            at = [a + b for a, b in zip(at, times(way, [[0], [-long], [0]]))]
            way = [[sum(way[r][k] * m[k][c] for k in range(3)) for c in range(3)] for m in (spin(bend),) for r in range(3)]
        return self

    def eyes(self, img):
        #what glows on the flat part of the helmet glows here again
        nothing = Image.new("RGBA", (8, 8))
        faces = {name: img.crop((x, y, x + 8, y + 8)) for name, x, y in (("up", 8, 0), ("down", 16, 0), ("west", 0, 8), ("north", 8, 8), ("east", 16, 8), ("south", 24, 8))}
        self.cubes.append({"on": "head", "from": [-4, -8, -4], "box": [8, 8, 8], "grow": [1.01] * 3, "pivot": [0, 0, 0], "turn": [0, 0, 0]})
        self.faces.append({name: nothing for name in faces})
        self.bright.append(faces)
        return self

    def hang(self, kind, length, flare, img, glow=None):
        self.cloth, self.picture, self.glow = {"kind": kind, "length": length, "flare": flare}, img, glow
        return self

    def build(self):
        #the cloth is at the top left, boxes go in rows under it, the same box twice shares its place
        sheet = Image.new("RGBA", (ROOM, 128))
        top = 0
        if self.cloth:
            sheet.paste(self.picture, (0, 0))
            top = self.picture.height + 1
        x, y, tall, known = 0, top, 0, {}
        shine = Image.new("RGBA", sheet.size)
        for cube, faces, bright in sorted(zip(self.cubes, self.faces, self.bright), key=lambda e: -e[0]["box"][1] - e[0]["box"][2]):
            w, h, d = cube["box"]
            key = (w, h, d) + tuple(f.tobytes() for f in (bright or faces).values())
            if key not in known:
                if x + 2 * (w + d) > ROOM:
                    x, y, tall = 0, y + tall, 0
                known[key] = (x, y)
                for name, at in (("up", (d, 0)), ("down", (d + w, 0)), ("west", (0, d)), ("north", (d, d)), ("east", (d + w, d)), ("south", (d + w + d, d))):
                    #the game draws the bottom upside down
                    img = faces[name].transpose(Image.FLIP_TOP_BOTTOM) if name == "down" else faces[name]
                    sheet.paste(img, (x + at[0], y + at[1]))
                    if bright:
                        shine.paste(bright[name].transpose(Image.FLIP_TOP_BOTTOM) if name == "down" else bright[name], (x + at[0], y + at[1]))
                x, tall = x + 2 * (w + d), max(tall, h + d)
            cube["uv"] = list(known[key])
        height = 32
        while height < y + tall:
            height *= 2
        json = {"texture": self.name, "size": [ROOM, height], "cubes": self.cubes}
        if self.alone:
            json["alone"] = True
        if self.cloth:
            json["cloth"] = self.cloth
        glows = []
        for img in self.glow or []:
            full = shine.crop((0, 0, ROOM, height))
            full.paste(img, (0, 0))
            glows.append(full)
        if self.low is not None and any(self.bright):
            #eyes never go out completely
            json["low"] = self.low
            glows = [shine.crop((0, 0, ROOM, height))]
        if glows:
            json["glow"] = len(glows)
        return json, sheet.crop((0, 0, ROOM, height)), glows


def crown(name, gold, gem, stones=None):
    #a thin band with uneven spikes on it, the middle one holds the big stone. thats how dylan drew it
    p = Part(name, alone=True)
    band = {"up": [(1, 1, ["x" * 8] * 8, {"x": None})], "down": [(1, 1, ["x" * 8] * 8, {"x": None})]}
    if stones:
        for s in ("north", "south", "west", "east"):
            band[s] = [(i, 1, ["ab"], {"a": stones[0], "b": stones[1]}) for i in (1, 4, 7)]
    p.box("head", (-5, -8, -5), (10, 3, 10), gold, marks=band)

    def spike(x, z, h, along, stone=False):
        #wide at the bottom, so it grows out of the band
        if along:
            p.box("head", (x - 1, -9, z), (3, 1, 1), gold)
        else:
            p.box("head", (x, -9, z - 1), (1, 1, 3), gold)
        p.box("head", (x, -8 - h, z), (1, h - 1, 1), gold, light=0.3)
        if stone:
            p.box("head", (x, -9 - h, z), (1, 1, 1), gem, "gem", grow=0.12)

    for z in (-5, 4):
        spike(-3, z, 3, True, True)
        spike(2, z, 3, True, True)
    for x in (-5, 4):
        spike(x, -3, 3, False)
        spike(x, 2, 3, False)
        p.box("head", (x, -13, -0.5), (1, 5, 1), gold, light=0.2)
        p.box("head", (x, -14, -0.5), (1, 1, 1), gem, "gem", grow=0.12)
        for z in (-5, 4):
            p.box("head", (x, -12, z), (1, 4, 1), gold)
            p.box("head", (x, -13, z), (1, 1, 1), gem, "gem", grow=0.12)
    p.box("head", (-1, -13, -5), (2, 5, 1), gold, light=0.5, grow=(0, 0, 0.1))
    p.box("head", (-1.5, -15.5, -5.5), (3, 3, 2), gem, "gem", light=0.4)
    p.box("head", (-1, -12, 4), (2, 4, 1), gold)
    return p


def cloth(icon, length, hem=None):
    #a skirt out of its own icon: the middle of it goes around, sides first. 6 wide sides and 10 wide front and back
    rows = [y for y in range(16) if icon.getpixel((7, y))[3]]
    top, low = min(rows), max(rows)
    out = Image.new("RGBA", (32, length))
    for y in range(length):
        at = top + 1 + round((y + 0.5) / length * (low - top - 1) - 0.5)
        line = [x for x in range(16) if icon.getpixel((x, at))[3]]
        left, right = min(line) + 1, max(line) - 1
        def color(part):
            return icon.getpixel((round(left + part * (right - left)), at))
        for x in range(10):
            out.putpixel((6 + x, y), color((x + 0.5) / 10))
            #the back is the front without what sits in the middle
            near = (x + 0.5) / 10
            out.putpixel((22 + x, y), color(near * 0.5 if near < 0.5 else 0.5 + near * 0.5))
        for x in range(6):
            out.putpixel((x, y), color(0.02 + x * 0.05))
            out.putpixel((16 + x, y), color(0.72 + x * 0.05))
    return out


def skirt(name, icon, length=10, flare=2.6):
    tall = length + 3
    return Part(name).hang("skirt", length, flare, smooth.side(cloth(icon, tall)))


def horns(name, dark, tip):
    p = Part(name)
    #thick where they start, then up and a little inwards
    p.box("head", (0, -2, -1.5), (3, 3, 3), dark, "bone", pivot=(4.2, -5.5, 0), turn=(0, 0, -15), both=True, light=-0.4)
    p.box("head", (0, -5, -1), (2, 5, 2), dark, "bone", pivot=(6, -6, 0), turn=(0, 0, 14), both=True)
    p.box("head", (0.5, -4, -0.5), (1, 4, 1), tip, "bone", pivot=(6.9, -10.4, 0), turn=(0, 0, -6), both=True, light=0.5, grow=(0.1, 0, 0.1))
    return p


def ghast():
    #a small ghast that fits over a head, with its legs hanging around the neck
    p = Part("ghast_head", alone=True)
    c = {"k": "3c3a46", "t": "b4c0d8", "m": "1e1c26", "g": "d4d0e0"}
    face = [(1, 2, ["kk....kk", ".k....k.", ".t....t.", ".t.kk.t.", "..kmmk.."], c)]
    spots = [(2, 3, ["g"], c), (6, 5, ["gg"], c), (4, 1, ["g"], c)]
    p.box("head", (-5, -9, -5), (10, 9, 10), "f2f1f6", "cloth", marks={"north": face, "west": spots, "east": spots, "south": spots, "up": spots})
    for i, (x, z) in enumerate(((-4.5, -4.5), (2.5, -4.5), (-4.5, -1), (2.5, -1), (-4.5, 2.5), (-1, 2.5), (2.5, 2.5))):
        p.box("head", (x, 0, z), (2, (3, 4, 5)[(i * 2) % 3], 2), "e2e0ea", "cloth", light=-0.2)
    return p


def extras():
    #small things that stick out of helmets that are flat otherwise
    fin = Part("diamond_hunter")
    fin.box("head", (-0.5, -11, -3), (1, 2, 7), "1a8a9c", "gem").box("head", (-0.5, -13, -0.5), (1, 2, 5), "2fb4c4", "gem").box("head", (-0.5, -14, 2), (1, 1, 3), "4fd8e0", "gem")
    fin.box("head", (4.8, -5, -1), (1, 3, 3), "ff8a3a", "gem", both=True).box("head", (5.2, -4, 1.4), (1, 2, 4), "1a8a9c", "gem", pivot=(0, 0, 0), turn=(0, 14, 0), both=True)
    heavy = Part("heavy")
    heavy.box("head", (-1, -10.2, -5.6), (2, 3, 2), "c83c34", light=0.3).box("head", (4.9, -5, -1), (1, 3, 3), "5c5e66", both=True).box("head", (5.9, -4, 0), (1, 1, 1), "c9c9c6", both=True)
    ninja = Part("glacite")
    for x, turn in ((-2.2, 8), (0.2, -10)):
        ninja.box("head", (x, 0, 0), (2, 6, 1), "1c3358", "cloth", pivot=(0, -4, 4.9), turn=(24, 0, turn))
    ninja.box("head", (-1.5, -5.5, 4.6), (3, 3, 2), "2a4a7c", "cloth")
    for x, z, h in ((-3, -3, 2), (2, -2, 3), (-1, 1, 3), (1.5, 3, 2)):
        ninja.box("head", (x, -8.8 - h, z), (1, h, 1), "d8f6ff", "gem", light=0.6)
    feather = Part("eleanor_cap")
    feather.box("head", (0, -7, 0), (1, 7, 3), "fff4dc", "fur", pivot=(4.6, -6, -1), turn=(-35, 0, 12), light=0.4).box("head", (0.2, -8, 1), (1, 1, 2), "fff4dc", "fur", pivot=(4.6, -6, -1), turn=(-35, 0, 12), light=0.6)
    feather.box("head", (-1, -6.5, -6), (2, 2, 1), "2fbf8a", "gem")
    return {"ELEANOR_CAP": feather, "DIAMOND_HUNTER_HELMET": fin, "HEAVY_HELMET": heavy, "GLACITE_HELMET": ninja}


def blanket(name):
    #the celeste helmet is a blanket with the night sky on it. it hangs over the shoulders, its stars glow and a small moon circles over it
    p = Part(name)
    width, tall = 44, 18
    sky = [art.ramp(c, "cloth") for c in ("c98ce8", "c98ce8", "a873dc", "6a4ab8", "3a2a88", "241c60")]
    img = Image.new("RGBA", (width, tall))
    for y in range(tall):
        at = y / (tall - 1) * (len(sky) - 1.001)
        for x in range(width):
            fold = 0.55 * math.sin(x * math.pi / 3 + 0.6) * (0.4 + y / tall)
            a, b = (tone(sky[i], 3 + fold) for i in (int(at), int(at) + 1))
            img.putpixel((x, y), tuple(round(m + (n - m) * (at % 1)) for m, n in zip(a, b)))
    #the hem is gold like the rim of the hood
    gold = art.ramp("ffe9a8", "metal")
    for x in range(width):
        img.putpixel((x, tall - 1), tone(gold, 3.6 + math.sin(x * math.pi / 3)))
        img.putpixel((x, tall - 2), tone(gold, 2.2 + math.sin(x * math.pi / 3)))
    glows = [Image.new("RGBA", (width, tall)) for _ in range(3)]
    spots = [(3, 8), (8, 11), (12, 7), (16, 12), (20, 8), (25, 13), (18, 15), (28, 6), (31, 10), (36, 12), (41, 8), (22, 10), (4, 14), (39, 14), (14, 14), (27, 9), (33, 14), (22, 5)]
    for i, (x, y) in enumerate(spots):
        glows[i % 3].putpixel((x, y), (255, 250, 214, 255))
        img.putpixel((x, y), (236, 220, 250, 255))
        if i % 4 == 0:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                glows[i % 3].putpixel((x + dx, y + dy), (214, 196, 255, 130))
    p.hang("blanket", tall, 0, img, glows)
    moon = [".xx", "xx.", "x..", "xx.", ".xx"]
    for y, row in enumerate(moon):
        line = [x for x, ch in enumerate(row) if ch == "x"]
        p.box("halo", (line[0] - 1, y - 16, -8), (len(line), 1, 1), "fff0b0", "glow", light=1)
    for turn in (90, 180, 270):
        up = -13.5 - (turn == 180)
        for start, size in (((-0.5, up, -7.5), (1, 3, 1)), ((-1.5, up + 1, -7.5), (3, 1, 1))):
            p.box("halo", start, size, "fff6cc", "glow", turn=(0, turn, 0), light=1, grow=-0.15)
    return p


#a whole material in the picture of a box is its middle tone
FLAT = str.maketrans("ABCDE", "3djpv")


def numbers(text):
    return tuple(float(n) for n in text.split(","))


def apart(grow, where, size, both, solid):
    #two sides in exactly the same place flicker, so the later box gets a bit bigger
    while True:
        low, high = [w - g for w, g in zip(where, grow)], [w + s + g for w, s, g in zip(where, size, grow)]
        spots = [(low, high)] + ([([-high[0]] + low[1:], [-low[0]] + high[1:])] if both else [])
        if not any(same(a, b) for a in spots for b in solid):
            solid += spots
            return grow
        grow = tuple(g + 0.06 for g in grow)


def same(a, b):
    meet = [min(a[1][i], b[1][i]) > max(a[0][i], b[0][i]) for i in range(3)]
    return any(abs(a[end][i] - b[end][i]) < 0.04 and meet[i - 1] and meet[i - 2] for i in range(3) for end in (0, 1))


def read(set_):
    #the lines in :part, one for every box or horn. a side of the box under it can get a picture: north 1,2 ab/ba
    piece = set_.pieces["hat"]
    colors = dict(zip(art.FILL, art.materials(set_.colors, piece.colors)))
    ramps = [art.ramp(color, kind) for color, kind, _ in colors.values()]
    boxes = []
    for line in piece.parts:
        what, *words = line.split()
        if what in SIDES:
            x, y = words[0].split(",")
            boxes[-1][2].setdefault(what, []).append((int(x), int(y), words[1].translate(FLAT).split("/")))
        else:
            boxes.append((what, words, {}))
    p = Part(set_.name.lower())
    p.low = 0.6
    #starts with the flat layer of the helmet itself
    solid = [([-5, -9, -5], [5, 1, 5])]
    for what, words, marks in boxes:
        if what == "alone":
            p.alone = True
            continue
        (color, kind, _), where = colors[words[0]], numbers(words[1])
        more = dict(w.split("=") for w in words[2:] if "=" in w)
        kind = more.get("kind", kind)
        turn, light, on = numbers(more.get("turn", "0,0,0")), float(more.get("light", 0)), more.get("on", "head")
        both, first = "both" in words, len(p.cubes)
        if what == "horn":
            tip = colors[more.get("tip", words[0])][0]
            p.horn(on, where, numbers(more["thick"]), int(more["long"]), int(more["n"]), color, tip, kind, turn, numbers(more.get("bend", "0,0,0")), both, light)
        else:
            sides = {}
            for side_, drawings in marks.items():
                for x, y, rows in drawings:
                    used = {ch: None if ch == "_" else "%02x%02x%02x" % (ramps[art.WHERE[ch][0]][art.WHERE[ch][1]] if ch in art.WHERE else art.Map().color(ch, ramps)[:3]) for row in rows for ch in row if ch != "."}
                    sides.setdefault(side_, []).append((x, y, rows, used))
            grow = numbers(more.get("grow", "0"))
            size = tuple(int(n) for n in numbers(words[2]))
            grow = grow if len(grow) > 1 else grow * 3
            if on == "head" and not any(turn):
                grow = apart(grow, [a + b for a, b in zip(where, numbers(more.get("at", "0,0,0")))], size, both, solid)
            p.box(on, where, size, color, kind, numbers(more.get("at", "0,0,0")), turn, grow, sides, both, light)
        if "swing" in words: #hangs on a spring in the game, the last one is the weight
            for cube in p.cubes[first:]:
                cube["swing"] = True
    if piece.shine.getbbox():
        p.eyes(piece.shine)
    return p


def make(sets, icons):
    #icons are the finished pictures of the leggings, so a skirt looks like its item
    found = {
        **extras(),
        "CROWN_OF_GREED": crown("crown_of_greed", "e0701c", "e0208c"),
        "GOLD_HUNTER_HELMET": crown("gold_hunter", "f0c040", "2fd8cc", stones=("5ff0e2", "1a9a90")),
        "GHAST_HEAD": ghast(),
        "CRYPT_WITHERLORD_HELMET": horns("crypt_witherlord", "2c2a36", "6c6a78"),
        "CELESTE_HELMET": blanket("celeste"),
    }
    for id, (key, kind, img) in icons.items():
        if kind == "hat":
            if sets[key].pieces["hat"].look and (sets[key].pieces["hat"].parts or sets[key].pieces["hat"].shine.getbbox()):
                found[id] = read(sets[key])
        elif sets[key].pieces["legs"].shape is armor.SHAPES["legs"]["skirt"]:
            found[id] = skirt(id.lower(), img)
    return found
