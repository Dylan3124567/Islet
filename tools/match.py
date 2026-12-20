#makes worn armor out of the finished icons, so both look like the same thing. only for pieces whose icon was drawn on its own
from PIL import Image, ImageOps
import armor
import art
import smooth


class Icon:
    #a 16x16 picture without its outline
    def __init__(self, img):
        self.img = img.convert("RGBA")
        self.solid = {(x, y) for y in range(16) for x in range(16) if self.img.getpixel((x, y))[3] > 127}
        self.edge = {(x, y) for x, y in self.solid if any(p not in self.solid for p in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)))}

    def row(self, y, x0, x1):
        #the colors of one row from the first solid one to the last, outline pixels only when theres nothing else
        spots = [x for x in range(x0, x1 + 1) if (x, y) in self.solid]
        inner = [x for x in spots if (x, y) not in self.edge]
        return [self.img.getpixel((x, y)) for x in inner or spots]

    def both(self, y, width, count):
        #one side of the picture is lit and the other one isnt, the middle of both is what the cloth really looks like
        left, right = self.row(y, 0, width - 1), self.row(y, 16 - width, 15)[::-1]
        if not left or not right:
            return [None] * count
        out = []
        for a, b in zip(spread(left, count), spread(right, count)):
            near = sum(abs(p - q) for p, q in zip(a, b)) < 260
            out.append(tuple((p + q) // 2 for p, q in zip(a, b)) if near else a)
        return out

    def rows(self, x0, x1):
        ys = [y for x, y in self.solid if x0 <= x <= x1]
        return min(ys), max(ys)


def spread(colors, count):
    #stretches a few colors over more pixels, or the other way around
    return [colors[min(len(colors) - 1, int((i + 0.5) / count * len(colors)))] for i in range(count)]


def strip(rows, lights, push=1.0):
    #rows of colors to a picture, with the light of that side of the body on it
    img = Image.new("RGBA", (len(rows[0]), len(rows)))
    for y, row in enumerate(rows):
        for x, color in enumerate(row):
            if color:
                if lights:
                    down, across = armor.LIGHT[lights]
                    color = art.shift(color, (int(down[y]) + int(across[x]) - 10) * armor.STEP * push)
                img.putpixel((x, y), color)
    return smooth.side(img, 0.35)


def mix(a, b, part):
    return tuple(round(p + (q - p) * part) for p, q in zip(a, b))


def calm(rows):
    #the back of something is its front without what sits in the middle, only the edges of every row are used
    out = []
    for row in rows:
        solid = [c for c in row if c]
        out.append([mix(solid[0], solid[-1], x / 7) if solid else None for x in range(8)])
    #a single odd row is part of a picture too
    for y in range(1, len(out) - 1):
        if out[y][0] and out[y - 1][0] and out[y + 1][0]:
            apart = lambda p, q: sum(abs(m - n) for m, n in zip(p[3], q[3]))
            if min(apart(out[y], out[y - 1]), apart(out[y], out[y + 1])) > 150 and apart(out[y - 1], out[y + 1]) < 150:
                out[y] = [mix(p, q, 0.5) for p, q in zip(out[y - 1], out[y + 1])]
    return out


def chest(sheet, img, back=None):
    #back is keep for one thats drawn already and around when the pattern goes all the way around
    icon = Icon(img)
    top, low = icon.rows(4, 11)
    top = min(y for y in range(top, top + 5) if (4, y) in icon.solid and (11, y) in icon.solid)
    front = []
    for i in range(12):
        y = top + round(i * (low - top) / 11)
        line = []
        for x in range(4, 12):
            if (x, y) in icon.solid:
                inside = x + (1 if x < 8 else -1)
                if (x, y) in icon.edge and (inside, y) in icon.solid and i > 1:
                    line.append(art.shift(icon.img.getpixel((inside, y)), -0.05))
                else:
                    line.append(icon.img.getpixel((x, y)))
            else:
                line.append(None)
        front.append(line)
    full = [[c or next((d for d in row[::-1] if d), None) for c in row] if i > 2 else row for i, row in enumerate(front)]
    sheet.paste((0, 0, 0, 0), (16, 16, 32, 32))
    sheet.paste((0, 0, 0, 0), (40, 16, 56, 32))
    sheet.paste(strip(full, None), (20, 20))
    if back == "around":
        behind = [row[::-1] if all(row) else full[4][::-1] for row in full]
    elif back != "keep":
        behind = calm([row if row[0] and row[-1] else full[3] for row in full])
    if back != "keep":
        sheet.paste(strip(behind, "back"), (32, 20))
    edge = [[next((c for c in row if c), None)] * 4 for row in full]
    side = strip(edge, "side")
    sheet.paste(side, (16, 20))
    sheet.paste(ImageOps.mirror(side), (28, 20))
    for x in (0, 1, 6, 7):
        color = full[0][x]
        for y in range(4):
            if color:
                sheet.putpixel((20 + x, 16 + y), art.shift(color, 0.03))
    #a wide hem reaches as far out as the sleeves, so the sleeve ends at the first gap
    first, last = icon.rows(0, 2)
    while last > first and any(not any((x, y) in icon.solid for x in range(3)) for y in range(first, last)):
        last -= 1
    if first + 1 <= last:
        first += 1
    sleeve = [icon.both(y, 4, 4) for y in range(first, last + 1)]
    sleeve = (sleeve[:1] + sleeve)[:12]
    sleeve += [[None] * 4] * (12 - len(sleeve))
    flat = [[row[1], row[1], row[2], row[2]] for row in sleeve]
    sheet.paste(strip(flat, "arm"), (40, 20))
    sheet.paste(strip(sleeve, "armFront", 0.6), (44, 20))
    sheet.paste(strip(flat, "inner"), (48, 20))
    sheet.paste(strip(flat, "armFront", 0.8), (52, 20))
    for y in range(4):
        for x, color in enumerate(sleeve[0]):
            if color:
                sheet.putpixel((44 + x, 16 + y), art.shift(color, 0.05 if 0 < y < 3 else 0.02))
    return sheet


def legs(img):
    sheet = Image.new("RGBA", (64, 32))
    icon = Icon(img)
    top, low = icon.rows(0, 15)
    #where the legs part
    split = next((y for y in range(top, low) if (7, y) not in icon.solid or (8, y) not in icon.solid), top + 3)
    split = min(split, top + 4)
    belt = [spread(icon.row(y, 0, 15), 8) for y in range(top, split)][-3:]
    gap = 12 - len(belt)
    front = [[None] * 8] * gap + belt
    sheet.paste(strip(front, None), (20, 20))
    sheet.paste(strip(calm(front), "back"), (32, 20))
    side = strip([[r[0]] * 4 for r in front], "side")
    sheet.paste(side, (16, 20))
    sheet.paste(ImageOps.mirror(side), (28, 20))
    leg = []
    span = low - split
    for i in range(12):
        #short ones stop early
        y = split + (i if span < 9 else round(i * span / 11))
        leg.append(icon.both(y, 8, 4) if y <= low else [None] * 4)
    around(sheet, leg)
    return sheet


def around(sheet, leg):
    outer = [[r[0], r[0], r[1], r[1]] for r in leg]
    sheet.paste(strip(outer, "leg"), (0, 20))
    sheet.paste(strip(leg, "legFront", 0.5), (4, 20))
    sheet.paste(strip([[r[2], r[2], r[3], r[3]] for r in leg], "legInner"), (8, 20))
    sheet.paste(strip([r[::-1] for r in leg], "legBack"), (12, 20))


def boots(sheet, img):
    icon = Icon(img)
    top, low = icon.rows(0, 7)
    count = max(4, min(9, round((low - top + 1) * 0.62)))
    top += 1
    sheet.paste((0, 0, 0, 0), (0, 16, 16, 32))
    rows = [[None] * 4] * (12 - count)
    for i in range(count):
        y = top + round(i * (low - top) / (count - 1))
        rows.append(icon.both(y, 8, 4))
    around(sheet, rows)
    for y in range(4):
        for x in range(4):
            sheet.putpixel((8 + x, 16 + y), art.shift(rows[-1][x], -0.12))
    return sheet
