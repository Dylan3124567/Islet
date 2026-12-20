#everything thats one picture: items, books, bottles, shards and the sprites for the screens
from pathlib import Path
from PIL import Image, ImageOps
import art
import heads

HERE = Path(__file__).parent
MOTIFS = {name: art.sections(lines)[0] for name, lines in art.blocks(HERE / "motifs.txt").items()}
BASES = art.blocks(HERE / "bases.txt")
#how an item sits in the hand
HOLDS = ("hand", "rod", "bow")


def motif(name, changes):
    #changes look like A=ff0000, the material can come along as A=ff0000:metal
    _, colors, drawings, _ = MOTIFS[name]
    colors = {k: v[:] for k, v in colors.items()}
    for change in changes:
        words = change[2:].split(":")
        colors[change[0]] = words + colors.get(change[0], ["", "cloth"])[len(words):]
    ramps, patterns = art.palette(colors)
    rows = drawings[0][2]
    return art.grid(rows, max(map(len, rows)), len(rows)).pattern(patterns).image(ramps)


def stamp(img, mark, x0, y0):
    #whats around the motif gets darker so it can be read on anything
    for y in range(mark.height):
        for x in range(mark.width):
            if not mark.getpixel((x, y))[3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                spot = (x0 + x + dx, y0 + y + dy)
                inside = 0 <= x + dx < mark.width and 0 <= y + dy < mark.height and mark.getpixel((x + dx, y + dy))[3]
                if inside or not (0 <= spot[0] < img.width and 0 <= spot[1] < img.height):
                    continue
                r, g, b, a = img.getpixel(spot)
                if a and a != 254:
                    img.putpixel(spot, (r * 5 // 9, g * 5 // 9, b * 5 // 9, 254 if a == 255 else a))
    for y in range(img.height):
        for x in range(img.width):
            if img.getpixel((x, y))[3] == 254:
                img.putpixel((x, y), img.getpixel((x, y))[:3] + (255,))
    img.alpha_composite(mark, (x0, y0))


def decorate(img, motifs):
    for name, at, *changes in motifs:
        x, y = map(int, at.split(","))
        mark = motif(name, [c for c in changes if "=" in c])
        if "flip" in changes:
            mark = ImageOps.mirror(mark)
        if "flat" in changes:
            img.alpha_composite(mark, (x, y))
        else:
            stamp(img, mark, x, y)
    return img


class Thing:
    def __init__(self, lines):
        self.hold, self.soft = None, False
        self.parts = {"": [{}, None, [], []]}
        for words, colors, drawings, motifs in art.sections(lines):
            if words and words[0] in HOLDS:
                self.hold = words[0]
            #lit like the helmets
            self.soft = self.soft or words == ["look"]
            name = words[0] if words and words[0] not in HOLDS + ("look",) else ""
            part = self.parts.setdefault(name, [{}, None, [], []])
            part[0].update(colors)
            part[3].extend(motifs)
            for x, y, rows in drawings:
                if x is None:
                    #new rows start over
                    part[1], part[2] = rows, []
                else:
                    part[2].append((x, y, rows))

    def frames(self):
        #the other frames start from the first one unless they bring their own picture
        base = self.parts[""]
        return {name: self.picture(base, part if name else None) for name, part in self.parts.items()}

    def picture(self, base, extra=None):
        colors, rows, marks, motifs = base
        if extra:
            colors = {**colors, **extra[0]}
            marks = extra[2] if extra[1] else marks + extra[2]
            rows = extra[1] or rows
            motifs = motifs + extra[3]
        if not rows:
            #its picture is in painted/
            return Image.new("RGBA", (16, 16))
        ramps, patterns = art.palette(colors)
        if self.soft:
            return decorate(heads.look([(0, 0, rows)] + marks, ramps), motifs)
        cells = art.grid(rows, max(map(len, rows)), len(rows))
        for x, y, lines in marks:
            cells.draw(lines, x, y)
        return decorate(cells.pattern(patterns).image(ramps), motifs)


TIERS = art.blocks(HERE / "rarity.txt")


def names(found):
    #a * stands for every rarity, see rarity.txt
    return [n.replace("*", tier) for n in found for tier in (TIERS if "*" in n else [""])]


def read(path):
    #names in small letters in items/ are only there for others to start from
    found = {}
    for name, lines in art.blocks(path, BASES).items():
        if name[0].islower() and path.parent.name == "items":
            continue
        for key in names([name]):
            value = lines + [":"] + TIERS[key[len(name) - 1:]] if "*" in name else lines
            try:
                found[key] = Thing(value)
            except (KeyError, ValueError) as e:
                raise ValueError("%s in %s: %r" % (key, path.name, e))
    return found


def items():
    found = {}
    for path in sorted((HERE / "items").glob("*.txt")):
        for key, thing in read(path).items():
            if key in found:
                raise ValueError(key + " is in there twice")
            found[key] = thing
    return found


def shards():
    #attribute name to its crystal, one line each in shards.txt
    cuts = art.blocks(HERE / "crystals.txt")
    found = {}
    for cut, lines in art.blocks(HERE / "shards.txt").items():
        for line in lines:
            key, color, name, *changes = line.split()
            if key in found:
                raise ValueError(key + " has two shards")
            top = 4 - (cut == "fish") * 2 + (cut in ("combat", "frog"))
            found[key] = Thing(["A=%s gem" % color] + cuts[cut] + [" ".join(["&" + name, "@", *changes])])
            place(found[key], top)
    return found


def place(thing, top):
    #puts the motif in the middle of the window
    for m in thing.parts[""][3]:
        rows = MOTIFS[m[0]][2][0][2]
        m[1] = "%d,%d" % (4 + (8 - max(map(len, rows))) // 2, top + (8 - len(rows)) // 2)


#every color a backpack comes in, without one its leather
DYES = dict(line.split() for line in (HERE / "dyes.txt").read_text().split("\n") if line)


def packs():
    found = {}
    for size in ("SMALL", "MEDIUM", "LARGE", "GREATER", "JUMBO"):
        base = BASES[size.lower() + "_pack"]
        found[size + "_BACKPACK"] = Thing(base)
        for name, color in DYES.items():
            found["%s_%s_BACKPACK" % (name, size)] = Thing(base + [":", "A=%s cloth" % color])
    return found


def runes():
    return {name: thing for name, thing in read(HERE / "runes.txt").items() if name.isupper()}


def rows(name):
    for line in open(HERE / name, encoding="utf8"):
        if line.strip() and line[0] != ";":
            yield line.split()


def books():
    return {name: Thing(BASES[cover] + [":", "A=%s leather" % color, "&%s %d,%d %s" % (mark, 4 + (cover == "tome"), (3 if cover == "tome" else 5) + (8 - height(mark)) // 2, " ".join(changes))]) for name, cover, color, mark, *changes in rows("books.txt")}


def height(mark):
    return len(MOTIFS[mark][2][0][2])


def potions():
    #three sizes of every bottle, and the same again for throwing
    found = {}
    for name, bottle, color, mark, *changes in rows("potions.txt"):
        for size in ("", "2", "3"):
            for shape, end in ((bottle, ""), ("splash", "_splash")):
                top = (6 if shape == "splash" else 7) + (8 - height(mark)) // 2
                found[name + ("_" + size if size else "") + end] = Thing(BASES[shape + size] + [":", "A=%s gem" % color, "&%s 4,%d %s" % (mark, top, " ".join(changes))])
    return found
