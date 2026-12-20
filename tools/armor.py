#puts the armor sets together, the icon of every piece and the two textures thats drawn on a player
from pathlib import Path
from PIL import Image, ImageOps
import art
import heads
import smooth

HERE = Path(__file__).parent
KINDS = {"helmet": "hat", "chestplate": "chest", "leggings": "legs", "boots": "boots"}
FILES = {"hat": "hats", "chest": "chests", "legs": "legs", "boots": "boots"}
#which parts of the worn picture belong to which piece
PARTS = {"front": "chest", "back": "chest", "arm": "chest", "leg": "legs", "belt": "legs", "boot": "boots", "face": "hat", "side": "hat", "nape": "hat", "top": "hat"}
PLAIN_TOP = ["23333332", "34444443", "34555543", "34555543", "34444443", "34444443", "34333343", "23333332"]


#how the light falls on every side of a player, per row from the top and per column from the left. digits are steps, 5 is as painted
LIGHT = {
    "front": ("677765544433", "46776543"),
    "back": ("667665544433", "45665543"),
    "side": ("334445544433", "5554"),
    "arm": ("877665555443", "5665"),
    "armFront": ("766665555443", "6654"),
    "inner": ("233344444333", "4444"),
    "leg": ("344556665443", "5665"),
    "legFront": ("345556665443", "5665"),
    "legInner": ("233344444333", "4444"),
    "legBack": ("344455544433", "4554"),
    "hatFront": ("87655544", "56676655"),
    "hatSide": ("76655443", "45555566"),
    "hatBack": ("76554443", "45666554"),
    "top": ("67777776", "67777776"),
}
STEP = 0.022


class Shape:
    def __init__(self, lines):
        self.icon, self.worn = [], {}
        here = self.icon
        for line in lines:
            if line[0] == ":":
                here = self.worn[line[1:]] = []
            else:
                here.append(line)

    def column(self, part, i):
        return [row.split()[i] for row in self.worn[part]]


SHAPES = {kind: {name: Shape(lines) for name, lines in art.blocks(HERE / "shapes" / (file + ".txt")).items()} for kind, file in FILES.items()}
SHAPES["hat"]["plain"] = Shape([":worn"] + heads.PLAIN)


class Piece:
    def __init__(self):
        self.shape = None
        self.colors = {}
        self.icon = None
        self.whole = None
        self.marks = []
        self.worn = {}
        #only helmets out of heads/ have these two
        self.look = []
        self.parts = []


class Set:
    def __init__(self, name, lines):
        self.name = name
        self.colors = {}
        self.pieces = {}
        self.same = ()
        last = None
        for words, colors, drawings, _ in art.sections(lines):
            if not words:
                self.colors.update(colors)
            elif words[0] in FILES:
                last = self.pieces.setdefault(words[0], Piece())
                if len(words) > 1:
                    last.shape = SHAPES[words[0]][words[1]]
                last.colors.update(colors)
                for x, y, rows in drawings:
                    if x is None:
                        last.icon = rows
                    else:
                        last.marks.append((x, y, rows))
            elif words[0] == "look":
                #without a place its a new picture, with one it goes on top
                if drawings and drawings[0][0] is None:
                    self.pieces["hat"].look = []
                self.pieces["hat"].look += drawings
            elif words[0] == "part":
                if "new" in words:
                    self.pieces["hat"].parts = []
                self.pieces["hat"].parts += [row for _, _, rows in drawings for row in rows]
            elif words[0] == "same":
                #these pieces are worn the way their icon looks
                self.same = words[1:]
            elif words[0] == "icon":
                #an icon of its own, the marks are only for the worn one then
                self.pieces[words[1]].whole = drawings[0][2]
            else:
                piece = self.pieces[PARTS[words[0]]]
                piece.worn.setdefault(words[0], []).extend((x or 0, y or 0, rows) for x, y, rows in drawings)

    def palette(self, kind, worn=False):
        return art.palette(self.colors, self.pieces[kind].colors, worn=worn)

    def icon(self, kind, made={}):
        piece = self.pieces[kind]
        if self.name + ":" + kind in made:
            return made[self.name + ":" + kind].frames(art.materials(self.colors, piece.colors))[""]
        ramps, patterns = self.palette(kind)
        if piece.look:
            return heads.look(piece.look, ramps)
        cells = art.grid(piece.whole or piece.icon or piece.shape.icon)
        for x, y, rows in [] if piece.whole else piece.marks:
            cells.draw(rows, x, y)
        img = cells.pattern(patterns).image(ramps)
        #light comes from the top left here too
        for y in range(16):
            for x in range(16):
                cell = cells.cells[y][x]
                if isinstance(cell, list) and cell[1] > 0:
                    lit(img, (x, y), cell, round(3 - (x + 1.5 * y) * 0.16))
        return img


def load():
    blocks = {}
    for path in sorted((HERE / "sets").glob("*.txt")):
        for name, lines in art.blocks(path).items():
            if name in blocks:
                raise ValueError(name + " is in two files")
            blocks[name] = lines
    found = {}
    for name, lines in heads.load(blocks).items():
        try:
            found[name] = Set(name, lines)
        except (KeyError, ValueError) as e:
            raise ValueError("%s: %r" % (name, e))
    return found


def lit(img, at, cell, by):
    #whats bright already doesnt get washed out
    img.putpixel(at, art.shift(img.getpixel(at), min(by, 5 - cell[1]) * STEP))


def soft(rows):
    #worn pictures have no black edges
    return [r.translate(str.maketrans("0agms", "1bhnt")).replace("_", ".") for r in rows]


def dim(cells, by):
    for row in cells.cells:
        for cell in row:
            if isinstance(cell, list):
                cell[1] = max(1, cell[1] - by)
    return cells


def flank(front, width=4):
    #the side of the body follows the edge of the front, a bit darker
    out = art.Map(width, front.height)
    for y in range(front.height):
        near = [c for c in front.cells[y][:2] if isinstance(c, list)]
        if not isinstance(front.cells[y][0], list):
            continue
        level = max(c[1] for c in near)
        for x in range(width):
            out.cells[y][x] = [near[0][0], max(1, level - (1 if 0 < x < width - 1 else 2)), False]
    return out


def lid(cells, rows):
    #the top of a shoulder, one step brighter than the row under it
    out = art.Map(4, 4)
    for y in range(4):
        for x in range(4):
            cell = cells.cells[0][x]
            if isinstance(cell, list):
                out.cells[y][x] = [cell[0], min(4, cell[1] + (1 if 0 < y < 3 else 0)), False]
    return out


class Sheet:
    def __init__(self, set_, kind):
        self.ramps, self.patterns = set_.palette(kind, True)
        self.kinds = [m for _, m, _ in art.materials(set_.colors, set_.pieces[kind].colors)]
        self.img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
        self.shine = self.img.copy()
        #a whole head is dark inside, on a normal helmet you see the skin there
        self.holes = bool(set_.pieces[kind].look)

    def put(self, cells, x, y, lights=(), mirror=False, from_=0, width=None):
        img = cells.image(self.ramps, self.holes)
        for py, row in enumerate(cells.cells):
            for px, cell in enumerate(row):
                if isinstance(cell, list) and self.kinds[cell[0]] == "glow":
                    at = cells.width - 1 - px if mirror else px
                    self.shine.putpixel((x + at, y + py), img.getpixel((px, py)))
        #a wide strip has one light after the other, glowing parts dont get any
        for i, (down, across) in enumerate(LIGHT[l] for l in lights):
            for px in range(len(across)):
                for py in range(cells.height):
                    cell = cells.cells[py][i * len(across) + px]
                    if isinstance(cell, list) and self.kinds[cell[0]] != "glow":
                        lit(img, (i * len(across) + px, py), cell, (int(down[py]) + int(across[px]) - 10) * 1.5)
            part = (i * len(across), 0, (i + 1) * len(across), cells.height)
            img.paste(smooth.side(img.crop(part)), part)
        img = img.crop((from_, 0, from_ + (width or cells.width), cells.height))
        self.img.alpha_composite(ImageOps.mirror(img) if mirror else img, (x, y))


def face(rows, width, height, bottom=False):
    cells = art.Map(width, height)
    return cells.draw(rows, 0, height - len(rows) if bottom else 0, fixed=False)


def marked(cells, drawings):
    for x, y, rows in drawings:
        cells.draw(rows, x, y)
    return cells


def drawHat(set_):
    piece, sheet = set_.pieces["hat"], Sheet(set_, "hat")
    side, front, back = (face(piece.shape.column("worn", i), 8, 8) for i in range(3))
    top = face(piece.shape.worn.get("top", PLAIN_TOP), 8, 8)
    marked(front, piece.worn.get("face", [(x - 4, y - 3, soft(r)) for x, y, r in piece.marks]))
    for cells, part in ((side, "side"), (back, "nape"), (top, "top")):
        marked(cells, piece.worn.get(part, []))
    for cells in (side, front, back, top):
        cells.pattern(sheet.patterns, art.WORN_PATTERNS)
    sheet.put(side, 0, 8, ["hatSide"])
    sheet.put(front, 8, 8, ["hatFront"])
    sheet.put(side, 16, 8, ["hatSide"], mirror=True)
    sheet.put(back, 24, 8, ["hatBack"])
    sheet.put(top, 8, 0, ["top"])
    piece.shine = sheet.shine.crop((0, 0, 32, 16))
    return sheet.img


def drawChest(set_):
    piece, sheet = set_.pieces["chest"], Sheet(set_, "chest")
    front, back = (face(piece.shape.column("worn", i), 8, 12) for i in range(2))
    outer, ahead = piece.shape.column("worn", 2), piece.shape.column("worn", 3)
    arm = face([o + a + a[::-1] for o, a in zip(outer, ahead)], 12, 12)
    marked(front, piece.worn.get("front", [(x - 4, y - 2, soft(r)) for x, y, r in piece.marks]))
    marked(back, piece.worn.get("back", []))
    marked(arm, piece.worn.get("arm", []))
    side = flank(front)
    inner = art.Map(4, 12)
    for y in range(12):
        inner.cells[y] = [c[:] if isinstance(c, list) else c for c in arm.cells[y][3::-1]]
    dim(inner, 1)
    tops = art.Map(8, 4)
    for x in (0, 1, 6, 7):
        cell = front.cells[0][x]
        for y in range(4):
            tops.cells[y][x] = [cell[0], 4 if x in (1, 6) else 3, False] if isinstance(cell, list) else None
    for cells in (front, back, arm, side, inner):
        cells.pattern(sheet.patterns, art.WORN_PATTERNS)
    sheet.put(side, 16, 20, ["side"])
    sheet.put(front, 20, 20, ["front"])
    sheet.put(side, 28, 20, ["side"], mirror=True)
    sheet.put(back, 32, 20, ["back"])
    sheet.put(tops, 20, 16)
    sheet.put(arm, 40, 20, ["arm", "armFront"], width=8)
    sheet.put(inner, 48, 20, ["inner"])
    sheet.put(arm, 52, 20, ["arm", "armFront", "armFront"], from_=8, width=4)
    sheet.put(lid(arm, 1), 44, 16)
    return sheet.img


def legMarks(piece):
    #icon legs are three wide and worn ones four, so the middle is used twice
    out = []
    for x, y, rows in piece.marks:
        for j, row in enumerate(soft(rows)):
            cells = {x + i: ch for i, ch in enumerate(row)}
            line = "".join(cells.get(i, ".") for i in (3, 4, 4, 5))
            if y + j >= 4:
                out.append((4, y + j - 4, [line]))
    return out


def drawLegs(set_):
    piece, sheet = set_.pieces["legs"], Sheet(set_, "legs")
    strip = face(["".join(r.split()) for r in piece.shape.worn["worn"]], 16, 12)
    marked(strip, piece.worn.get("leg", legMarks(piece)))
    belt = piece.shape.worn["belt"]
    front, back = (face([r.split()[i] for r in belt], 8, 12, bottom=True) for i in range(2))
    up = 12 - len(belt)
    low = [(x - 4, y - 1 + up, soft(r[:max(0, 4 - y)])) for x, y, r in piece.marks if y < 4]
    marked(front, piece.worn.get("belt", low))
    side = flank(front)
    for cells in (strip, front, back, side):
        cells.pattern(sheet.patterns, art.WORN_PATTERNS)
    sheet.put(strip, 0, 20, ["leg", "legFront", "legInner", "legBack"])
    sheet.put(side, 16, 20, ["side"])
    sheet.put(front, 20, 20, ["front"])
    sheet.put(side, 28, 20, ["side"], mirror=True)
    sheet.put(back, 32, 20, ["back"])
    return sheet.img


def drawBoots(set_):
    piece, sheet = set_.pieces["boots"], Sheet(set_, "boots")
    rows = ["".join(r.split()) for r in piece.shape.worn["worn"]]
    strip = face(rows, 16, 12, bottom=True)
    marked(strip, [(x, y + 12 - len(rows), r) for x, y, r in piece.worn.get("boot", [])])
    strip.pattern(sheet.patterns, art.WORN_PATTERNS)
    sheet.put(strip, 0, 20, ["leg", "legFront", "legInner", "legBack"])
    sole = art.Map(4, 4)
    for y in range(4):
        for x in range(4):
            cell = strip.cells[11][4 + x]
            sole.cells[y][x] = [cell[0], 1, False] if isinstance(cell, list) else None
    sheet.put(sole, 8, 16)
    return sheet.img


def drawWorn(set_):
    #hat, chest and boots share a picture, legs have their own
    upper = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    for kind, draw in (("hat", drawHat), ("chest", drawChest), ("boots", drawBoots)):
        if kind in set_.pieces:
            upper.alpha_composite(draw(set_))
    out = {"humanoid": upper}
    if "legs" in set_.pieces:
        out["humanoid_leggings"] = drawLegs(set_)
    return out


def dressed(layers):
    #front, side and back of somebody wearing it, flat, for looking at it without starting the game
    skin = (196, 148, 118, 255)
    out = Image.new("RGBA", (44, 32), (0, 0, 0, 0))
    empty = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    upper, lower = layers["humanoid"], layers.get("humanoid_leggings", empty)

    def view(x0, head, body, arm, leg, wide, behind=False):
        for box in ((x0 + (4 if wide else 0), 0, 8, 8), (x0 + (4 if wide else 2), 8, 8 if wide else 4, 12), (x0 + (4 if wide else 2), 20, 8 if wide else 4, 12)) + (((x0, 8, 4, 12), (x0 + 12, 8, 4, 12)) if wide else ()):
            x, y, w, h = box
            out.paste(skin, (x, y, x + w, y + h))
        def cut(img, x, y, w, h, flip=False):
            part = img.crop((x, y, x + w, y + h))
            return ImageOps.mirror(part) if flip else part
        bodyX = x0 + (4 if wide else 2)
        for img in (lower, upper):
            out.alpha_composite(cut(img, leg, 20, 4, 12, behind), (bodyX, 20))
            if wide:
                out.alpha_composite(cut(img, leg, 20, 4, 12, not behind), (bodyX + 4, 20))
            out.alpha_composite(cut(img, body, 20, 8 if wide else 4, 12), (bodyX, 8))
        out.alpha_composite(cut(upper, arm, 20, 4, 12, behind), (x0 if wide else x0 + 2, 8))
        if wide:
            out.alpha_composite(cut(upper, arm, 20, 4, 12, not behind), (x0 + 12, 8))
        out.alpha_composite(cut(upper, head, 8, 8, 8), (x0 + (4 if wide else 0), 0))

    view(0, 8, 20, 44, 4, True)
    view(18, 0, 16, 40, 0, False)
    view(28, 24, 32, 52, 12, True, True)
    return out
