#the helmets hypixel made out of player heads. heads/ has their item in :look, whats on the face and the sides, and the 3d things in :part
#a capital letter in :look is a whole shape that gets its light on its own, small letters and digits are like everywhere else
import math
from pathlib import Path
from PIL import Image
import art

HERE = Path(__file__).parent
LIGHT = (-0.52, -0.62, 0.59)
PLAIN = ["33333333 33333333 33333333"] * 8


def tone(ramp, level):
    #between two steps of a ramp
    level = min(4.999, max(0, level))
    low = int(level)
    return tuple(round(a + (b - a) * (level - low)) for a, b in zip(ramp[low], ramp[low + 1])) + (255,)


def lit(x, y, box):
    #as if the shape was a ball
    x0, y0, x1, y1 = box
    u, v = ((at - (a + b) / 2) / ((b - a + 1) / 2) for at, a, b in ((x, x0, x1), (y, y0, y1)))
    far = math.hypot(u, v)
    if far > 1:
        u, v = u / far, v / far
    level = 0.24 + 0.76 * (u * LIGHT[0] + v * LIGHT[1] + math.sqrt(max(0, 1 - u * u - v * v)) * LIGHT[2])
    return 0.9 + 4 * max(0, level) ** 1.25


def shapes(chars):
    #capital letters that touch are one shape
    left = {spot for spot, ch in chars.items() if ch in art.FILL}
    while left:
        todo, shape = [left.pop()], []
        while todo:
            x, y = spot = todo.pop()
            shape.append(spot)
            for near in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if near in left and chars[near] == chars[spot]:
                    left.remove(near)
                    todo.append(near)
        yield shape


def look(drawings, ramps):
    cells, soft = {}, set()
    for x0, y0, rows in drawings:
        chars = {((x0 or 0) + i, (y0 or 0) + j): ch for j, row in enumerate(rows) for i, ch in enumerate(row) if ch not in ". "}
        if any(not (0 <= x < 16 and 0 <= y < 16) for x, y in chars):
            raise ValueError("doesnt fit: %r" % rows)
        for spot, ch in chars.items():
            soft.discard(spot)
            if ch == "_":
                cells.pop(spot, None)
            elif ch in art.WHERE:
                cells[spot] = art.WHERE[ch]
            elif ch in "+-":
                cells[spot] = (cells[spot][0], min(5, max(0, cells[spot][1] + (1 if ch == "+" else -1))))
            elif ch not in art.FILL:
                cells[spot] = ch
        for shape in shapes(chars):
            box = [f(spot[i] for spot in shape) for f in (min, max) for i in (0, 1)]
            #whats in front throws a small shadow, more of it away from the light
            near = {}
            for x, y in shape:
                for dx, dy, dark in ((-1, 0, 0.8), (-1, 1, 0.8), (0, 1, 1.5), (1, 1, 1.5), (1, 0, 1.5)):
                    near[x + dx, y + dy] = max(dark, near.get((x + dx, y + dy), 0))
            for spot, dark in near.items():
                if spot in soft and chars.get(spot) not in tuple(art.FILL):
                    cells[spot] = (cells[spot][0], max(0.6, cells[spot][1] - dark))
            for spot in shape:
                cells[spot] = (art.FILL.index(chars[spot]), lit(*spot, box))
                soft.add(spot)
    img = Image.new("RGBA", (16, 16))
    for (x, y), cell in cells.items():
        if isinstance(cell, str):
            img.putpixel((x, y), art.Map().color(cell, ramps))
            continue
        level = cell[1]
        if (x, y) in soft:
            level = edge(cells, x, y, level)
        img.putpixel((x, y), tone(ramps[cell[0]], round(level * 4) / 4))
    return img


def edge(cells, x, y, level):
    #a dark line around everything, the side with the light gets a softer one. thin things keep their color
    def run(dx, dy):
        n = 0
        while (x + dx * (n + 1), y + dy * (n + 1)) in cells:
            n += 1
        return n
    left, right, up, down = run(-1, 0), run(1, 0), run(0, -1), run(0, 1)
    if min(left, right, up, down) > 0:
        return level
    thin = min(left + right, up + down) + 1
    if thin == 1:
        return level * 0.85
    if right and down:
        return max(level, 2.8) if thin == 2 else 1.3
    return 1.5 if thin == 2 else 0.1


def load(sets):
    #a set thats there already only gets the helmet, its other pieces stay as they are
    known = {}
    for path in sorted((HERE / "heads").glob("*.txt")):
        for name, lines in art.blocks(path, known).items():
            known[name] = lines
            sets[name] = [line for line in sets.get(name, [])] + [":hat plain"] + [":hat" if line == ":" else line for line in lines]
    return sets
