#the soft gradients dylan paints, as a last pass over a finished picture. tones of one colour run into each other, details stay sharp
import math
from PIL import Image
from art import oklch, rgb

NEAR = [(x, y, 1 if x == 0 or y == 0 else 0.6) for x in (-1, 0, 1) for y in (-1, 0, 1) if x or y]


def lab(color):
    l, c, h = oklch("%02x%02x%02x" % color[:3])
    return l, c * math.cos(math.radians(h)), c * math.sin(math.radians(h))


def blend(cells, spot, skip, amount):
    here = cells[spot]
    total, weight = list(here), 1
    for dx, dy, part in NEAR:
        at = (spot[0] + dx, spot[1] + dy)
        if at not in cells or at in skip:
            continue
        other = cells[at]
        part *= max(0, 1 - math.hypot(other[1] - here[1], other[2] - here[2]) / 0.07) * max(0, 1 - abs(other[0] - here[0]) / 0.24)
        weight += part
        total = [t + o * part for t, o in zip(total, other)]
    return [h + (t / weight - h) * amount for h, t in zip(here, total)]


def shade(l, a, b, by):
    #lighter only goes as far as theres room, so nothing washes out
    l = min(0.99, max(0.1, l + by * (1.15 - l * 0.35 if by < 0 else (1.06 - l) * 1.9)))
    c, h = math.hypot(a, b), math.degrees(math.atan2(b, a))
    if c > 0.02:
        turn = ((290 if by < 0 else 95) - h + 180) % 360 - 180
        h += max(-abs(by) * 90, min(abs(by) * 90, turn))
        c *= 1.03 if by < 0 else 0.98
    return rgb(l, c, h) + (255,)


def item(img, amount=0.5, light=0.08, rim=0.05):
    #light comes from the top left, the edge at the bottom right gets a bit darker
    w, h = img.size
    cells = {(x, y): lab(img.getpixel((x, y))) for y in range(h) for x in range(w) if img.getpixel((x, y))[3] == 255}
    line = {(x, y) for x, y in cells if cells[x, y][0] < 0.42 and any(p not in cells for p in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)))}
    inside = cells.keys() - line

    def run(x, y, dx, dy):
        n = 0
        while (x + dx * n, y + dy * n) in inside:
            n += 1
        return n

    out = img.copy()
    for x, y in inside:
        lit = min(run(x, y, -1, 0), run(x, y, 0, -1), 1.5 * run(x, y, -1, -1))
        dim = min(run(x, y, 1, 0), run(x, y, 0, 1), 1.5 * run(x, y, 1, 1))
        by = light * (dim - lit) / (dim + lit) * min(1, (dim + lit) / 6)
        if dim <= 1.5 and lit > 2:
            by -= rim
        out.putpixel((x, y), shade(*blend(cells, (x, y), line, amount), by))
    return out


def side(img, amount=0.5):
    #one side of a body, the light is already on it
    cells = {(x, y): lab(img.getpixel((x, y))) for y in range(img.height) for x in range(img.width) if img.getpixel((x, y))[3] == 255}
    out = img.copy()
    for spot in cells:
        out.putpixel(spot, shade(*blend(cells, spot, (), amount), 0))
    return out
