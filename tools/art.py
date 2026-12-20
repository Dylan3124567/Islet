#the drawing core. pictures are text maps, every letter says which material and how bright, see shapes/readme.txt
import math
from PIL import Image

SHADES = ["012345", "abcdef", "ghijkl", "mnopqr", "stuvwx"]
WHERE = {ch: (r, i) for r, row in enumerate(SHADES) for i, ch in enumerate(row)}
FILL = "ABCDE"
HOLE, WHITE, BLACK, GLASS = "X", "W", "K", "~"

#how far the dark shades drop and how far the light ones climb, per material
MATERIALS = {
    "cloth": ((0.42, 0.63, 0.82, 1), (0.17, 0.36), 0.95),
    "metal": ((0.34, 0.55, 0.78, 1), (0.42, 0.88), 0.5),
    "leather": ((0.38, 0.58, 0.80, 1), (0.20, 0.40), 0.85),
    "gem": ((0.44, 0.64, 0.84, 1), (0.45, 0.92), 0.5),
    "glow": ((0.60, 0.76, 0.90, 1), (0.45, 0.90), 0.6),
    "fur": ((0.40, 0.60, 0.80, 1), (0.28, 0.55), 0.8),
    "bone": ((0.40, 0.62, 0.83, 1), (0.40, 0.78), 0.6),
}

#on a player every pixel is a whole texel wide, so worn colours stay closer together
WORN = (0.97, 0.95, 0.24)

#small repeating tiles that nudge the shade up or down
PATTERNS = {
    "scale": ["-.-.", "....", ".-.-", "...."],
    "chain": ["+-", "-+"],
    "fur": ["..-..+", "+.-.+.", ".+...-", "-.+..-"],
    "knit": ["-.+.", ".+.-"],
    "weave": ["-..", ".-.", "..-"],
    "ribs": ["-.."],
    "bands": ["+", ".", "-"],
    "quilt": ["-...", ".-.-", "..-.", ".-.-"],
    "bark": ["-..+.", "-..+-", ".-...", "+-..-"],
    "brick": ["..-.", "----", "-...", "----"],
    "speck": [".....+.", "..-....", "......-", ".+.....", "....-.."],
    "check": ["++--", "++--", "--++", "--++"],
}
#the busy ones are calmer on a player
WORN_PATTERNS = {
    **PATTERNS,
    "scale": ["-...", "....", "..-.", "...."],
    "chain": ["-...", "..-."],
    "fur": ["..-...", ".....+", "-.....", "...-.."],
    "quilt": ["-...", "....", "..-.", "...."],
    "brick": ["....-...", "....-...", "--------", "-.......", "-.......", "--------"],
    "knit": ["-...", "..-."],
}


def oklch(color):
    r, g, b = [c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in (int(color[i:i + 2], 16) / 255 for i in (0, 2, 4))]
    l = (0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b) ** (1 / 3)
    m = (0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b) ** (1 / 3)
    s = (0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b) ** (1 / 3)
    a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
    b = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
    return 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s, math.hypot(a, b), math.degrees(math.atan2(b, a)) % 360


def linear(light, chroma, hue):
    a, b = chroma * math.cos(math.radians(hue)), chroma * math.sin(math.radians(hue))
    l = (light + 0.3963377774 * a + 0.2158037573 * b) ** 3
    m = (light - 0.1055613458 * a - 0.0638541728 * b) ** 3
    s = (light - 0.0894841775 * a - 1.2914855480 * b) ** 3
    return (4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s, -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s, -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s)


def rgb(light, chroma, hue):
    out = linear(light, chroma, hue)
    #too colourful for a screen, give up some chroma until it fits
    while chroma > 0.001 and (min(out) < -0.001 or max(out) > 1.001):
        chroma *= 0.94
        out = linear(light, chroma, hue)
    out = [min(1, max(0, c)) for c in out]
    return tuple(round(255 * (c * 12.92 if c <= 0.0031308 else 1.055 * c ** (1 / 2.4) - 0.055)) for c in out)


def toward(hue, target, amount):
    return hue + max(-amount, min(amount, (target - hue + 180) % 360 - 180))


def ramp(color, material="cloth", worn=False):
    #outline, deep, shadow, middle, light, shine. shadows lean cool and lights lean warm
    dark, light, fade = MATERIALS[material]
    l, c, h = oklch(color)
    l = max(l, 0.25)
    if worn:
        deep, high, most = WORN
        dark = [1 - (1 - d) * deep for d in dark]
        light = [min(up * high, most * (i + 1) / (1 - l)) if l < 1 else 0 for i, up in enumerate(light)]
    cool = h + 8 if 122 < h < 200 else 270 if 200 <= h < 270 else 290
    warm = 200 if 160 < h < 275 else (345 if 275 <= h < 360 else 100)
    out = []
    for i in range(6):
        if i < 4:
            level = l * dark[i]
            hue = toward(h, cool, (26, 18, 9, 0)[i])
            chroma = c * (0.85, 1, 1.03, 1)[i]
        else:
            level = l + (1 - l) * light[i - 4]
            hue = toward(h, warm, (8, 16)[i - 4])
            chroma = c * (1 - (1 - fade) * (0.5, 1)[i - 4])
        if c < 0.012:
            hue, chroma = (285, 0.018) if i < 3 or l < 0.45 else (95, 0.008 if i > 3 else c)
        out.append(rgb(level, chroma, hue))
    return out


def shift(color, by):
    #lighter gets warmer, darker gets cooler, same as the ramps
    l, c, h = oklch("%02x%02x%02x" % color[:3])
    level = min(0.99, max(0.12, l + by * (0.5 + l * 0.6)))
    if c > 0.012:
        h = toward(h, 290 if by < 0 else 345 if 275 <= h < 360 else 200 if 160 < h < 275 else 100, abs(by) * 110)
    return rgb(level, c * (1.04 if by < 0 else 0.97), h) + color[3:]


def rows(text):
    return [line.rstrip() for line in text.strip("\n").split("\n")]


class Map:
    #a grid of cells. a cell is None, a letter for the odd ones, or [material, shade, fixed]
    def __init__(self, width=16, height=16):
        self.width, self.height = width, height
        self.cells = [[None] * width for _ in range(height)]

    def get(self, x, y):
        return self.cells[y][x] if 0 <= x < self.width and 0 <= y < self.height else None

    def draw(self, lines, x0=0, y0=0, fixed=True):
        auto = []
        for j, line in enumerate(lines):
            for i, ch in enumerate(line):
                x, y = x0 + i, y0 + j
                if ch in ". " or not (0 <= x < self.width and 0 <= y < self.height):
                    continue
                old = self.cells[y][x]
                solid = isinstance(old, list)
                if ch == "_":
                    self.cells[y][x] = None
                elif ch in WHERE:
                    self.cells[y][x] = [WHERE[ch][0], WHERE[ch][1], fixed]
                elif ch in FILL:
                    if solid:
                        self.cells[y][x] = [FILL.index(ch), old[1], False]
                    else:
                        self.cells[y][x] = [FILL.index(ch), 3, False]
                        auto.append((x, y))
                elif ch in "+-":
                    if solid:
                        self.cells[y][x] = [old[0], min(5, max(0, old[1] + (1 if ch == "+" else -1))), True]
                elif ch in (HOLE, WHITE, BLACK, GLASS):
                    self.cells[y][x] = ch
                else:
                    raise ValueError("dont know the letter %r in %r" % (ch, line))
        self.light(auto)
        return self

    def light(self, spots):
        #a rounded bevel for parts that were only filled in, light comes from the top left
        flat = {(x, y): self.cells[y][x][0] for x, y in spots}
        def run(x, y, dx, dy):
            n = 0
            while flat.get((x + dx * n, y + dy * n)) == flat[(x, y)]:
                n += 1
            return n
        for x, y in spots:
            lit = min(run(x, y, -1, 0), run(x, y, 0, -1), 1.5 * run(x, y, -1, -1))
            dim = min(run(x, y, 1, 0), run(x, y, 0, 1), 1.5 * run(x, y, 1, 1))
            turn = (dim - lit) / (dim + lit)
            open_ = [self.get(x + dx, y + dy) is None for dx, dy in ((-1, 0), (0, -1), (1, 0), (0, 1))]
            if any(open_):
                shade = 0 if open_[2] or open_[3] else 1
            else:
                shade = 5 if turn > 0.6 else 4 if turn > 0.2 else 3 if turn > -0.2 else 2 if turn > -0.6 else 1
            self.cells[y][x][1] = shade

    def pattern(self, names, tiles=PATTERNS):
        #names holds one pattern per material
        for y in range(self.height):
            for x in range(self.width):
                cell = self.cells[y][x]
                if not isinstance(cell, list) or cell[2] or not 1 < cell[1] < 6 or not names[cell[0]]:
                    continue
                tile = tiles[names[cell[0]]]
                mark = tile[y % len(tile)]
                mark = mark[x % len(mark)]
                if mark != ".":
                    cell[1] = min(5, max(1, cell[1] + (1 if mark == "+" else -1)))
        return self

    def color(self, cell, pal):
        if cell == WHITE:
            return (255, 255, 255, 255)
        if cell == BLACK:
            return (18, 16, 24, 255)
        if cell == GLASS:
            return (206, 230, 242, 90)
        if cell == HOLE:
            return tuple(int(c * 0.62) for c in pal[0][0]) + (255,)
        return pal[cell[0]][cell[1]] + (255,)

    def image(self, pal, holes=True):
        img = Image.new("RGBA", (self.width, self.height), (0, 0, 0, 0))
        for y in range(self.height):
            for x in range(self.width):
                cell = self.cells[y][x]
                if cell is None or (cell == HOLE and not holes):
                    continue
                img.putpixel((x, y), self.color(cell, pal))
        return img


def grid(lines, width=16, height=16):
    if any(len(l) > width for l in lines) or len(lines) > height:
        raise ValueError("too big: " + repr([l for l in lines if len(l) > width] or len(lines)))
    return Map(width, height).draw(lines, fixed=False)


def blocks(path, known={}):
    #[name name] starts a block, [name < other] starts with everything the other one has. ; is a comment, blank lines dont count
    found = {}
    for number, line in enumerate(open(path, encoding="utf8"), 1):
        line = line.rstrip()
        if not line or line[0] == ";":
            continue
        if line[0] == "[":
            names, _, parent = line.strip("[]").partition("<")
            lines = (found.get(parent.strip()) or known[parent.strip()]) + [":"] if parent else []
            for name in names.split():
                if name in found:
                    raise ValueError("%s:%d %s is in there twice" % (path, number, name))
                found[name] = lines
        else:
            lines.append(line)
    return found


def sections(lines):
    #splits a block at its : lines. every section is its header words, its colours, its drawings as (x, y, rows) and its motifs
    out = [([], {}, [], [])]
    for line in lines:
        if line[0] == ":":
            out.append((line[1:].split(), {}, [], []))
        elif line[0] == "@":
            x, y = line[1:].split(",")
            out[-1][2].append((int(x), int(y), []))
        elif line[0] == "&":
            out[-1][3].append(line[1:].split())
        elif line[1:2] == "=":
            out[-1][1][line[0]] = line[2:].split()
        else:
            if not out[-1][2]:
                out[-1][2].append((None, None, []))
            out[-1][2][-1][2].append(line)
    return out


def materials(*colors):
    #hex, material and pattern of all five letters, later ones win
    mixed = {}
    for c in colors:
        mixed.update(c)
    return [(mixed.get(letter, ["888888"]) + ["cloth", None][len(mixed.get(letter, [""])) - 1:])[:3] for letter in FILL]


def palette(*colors, worn=False):
    found = materials(*colors)
    return [ramp(color, material, worn) for color, material, _ in found], [pattern for _, _, pattern in found]
