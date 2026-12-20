#shows helmets without starting the game, the item and somebody wearing it from three sides:
#python tools/view.py <out.png> <sets...>
import sys
import numpy as np
from PIL import Image, ImageDraw
import armor
import parts
import smooth

SIZE, ZOOM = (180, 180), 7.8
SKIN = (196, 148, 118, 255)
#the sides of a box like the game has them: corner, along the width, down the height, where it is in the picture
SIDES = [
    ((0, 1, 0), (1, 0, 0), (0, 0, -1), lambda w, h, d: (d, 0, w, d)),
    ((0, 1, 1), (1, 0, 0), (0, 0, -1), lambda w, h, d: (d + w, 0, w, d)),
    ((0, 0, 1), (0, 0, -1), (0, 1, 0), lambda w, h, d: (0, d, d, h)),
    ((0, 0, 0), (1, 0, 0), (0, 1, 0), lambda w, h, d: (d, d, w, h)),
    ((1, 0, 0), (0, 0, 1), (0, 1, 0), lambda w, h, d: (d + w, d, d, h)),
    ((1, 0, 1), (-1, 0, 0), (0, 1, 0), lambda w, h, d: (2 * d + w, d, w, h)),
]
SIDES[0] = ((0, 0, 1), (1, 0, 0), (0, 0, -1), SIDES[0][3])
BODY = [((-4, -8, -4), (8, 8, 8), (0, 0)), ((-4, 0, -2), (8, 12, 4), (16, 16)), ((-8, 0, -2), (4, 12, 4), (40, 16)), ((4, 0, -2), (4, 12, 4), (40, 16))]


class Scene:
    def __init__(self, yaw, pitch):
        y, p = np.radians(yaw), np.radians(pitch)
        turn = np.array([[np.cos(y), 0, np.sin(y)], [0, 1, 0], [-np.sin(y), 0, np.cos(y)]])
        self.view = np.array([[1, 0, 0], [0, np.cos(p), -np.sin(p)], [0, np.sin(p), np.cos(p)]]) @ turn
        self.pixels = np.zeros(SIZE[::-1] + (4,))
        self.depth = np.full(SIZE[::-1], 1e9)

    def box(self, start, size, uv, picture, grow=(0, 0, 0), pivot=(0, 0, 0), turn=(0, 0, 0), mirror=False, light=True):
        low, full = np.array(start) - grow, np.array(size) + 2 * np.array(grow)
        way = self.view @ np.array(parts.spin(turn))
        base = self.view @ np.array(pivot)
        for corner, across, down, place in SIDES:
            u0, v0, uw, vh = place(*(int(s) for s in size))
            a = base + way @ (low + full * corner)
            b, c = way @ (full * across), way @ (full * down)
            self.side(a, b, c, picture, (uv[0] + u0, uv[1] + v0, uw, vh), mirror, light)

    def side(self, a, b, c, picture, uv, mirror, light):
        normal = np.cross(b, c)
        if abs(normal[2]) < 1e-6:
            return
        a2, b2, c2 = a[:2] * ZOOM + (SIZE[0] / 2, SIZE[1] * 0.78), b[:2] * ZOOM, c[:2] * ZOOM
        corners = np.array([a2, a2 + b2, a2 + c2, a2 + b2 + c2])
        x0, y0 = np.maximum(0, np.floor(corners.min(0))).astype(int)
        x1, y1 = np.minimum(SIZE, np.ceil(corners.max(0)) + 1).astype(int)
        if x0 >= x1 or y0 >= y1:
            return
        xs, ys = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
        s, t = np.linalg.solve(np.array([b2, c2]).T, np.array([xs.ravel() - a2[0], ys.ravel() - a2[1]])).reshape(2, *xs.shape)
        z = a[2] + s * b[2] + t * c[2]
        ok = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
        u = (1 - s if mirror else s) * uv[2]
        u, v = np.clip(u.astype(int), 0, uv[2] - 1) + uv[0], np.clip((t * uv[3]).astype(int), 0, uv[3] - 1) + uv[1]
        colors = np.zeros(xs.shape + (4,))
        colors[ok] = picture[v[ok], u[ok]]
        here = self.depth[y0:y1, x0:x1]
        ok &= (colors[..., 3] > 25) & (z < here)
        if light:
            normal = normal / np.linalg.norm(normal) * (1 if normal[2] < 0 else -1)
            colors[..., :3] *= min(1, 0.72 + 0.3 * max(0, normal @ (-0.3, -0.75, -0.6)) + 0.08)
        here[ok] = z[ok]
        self.pixels[y0:y1, x0:x1][ok] = colors[ok]


def draw(set_, part, yaw, pitch):
    scene = Scene(yaw, pitch)
    skin = np.zeros((64, 64, 4)) + SKIN
    layer = np.array(armor.drawWorn(set_)["humanoid"]).astype(float)
    for start, size, uv in BODY:
        scene.box(start, size, (0, 0), skin, mirror=start[0] > 0)
    for start, size, uv in BODY[1 if part and part.alone else 0:]:
        scene.box(start, size, uv, layer, (1, 1, 1), mirror=start[0] > 0)
    if part:
        data, picture, glows = part.build()
        for lit, img in [(True, picture)] + [(False, g) for g in glows]:
            for cube in data["cubes"]:
                grow = np.array(cube["grow"]) + (0 if lit else 0.02)
                scene.box(cube["from"], cube["box"], cube["uv"], np.array(img).astype(float), grow, cube["pivot"], cube["turn"], "mirror" in cube, lit)
    return Image.fromarray(scene.pixels.astype("uint8"))


def card(set_):
    icon = smooth.item(set_.icon("hat"))
    armor.drawWorn(set_)
    hat = set_.pieces["hat"]
    part = parts.read(set_) if hat.parts or hat.shine.getbbox() else None
    out = Image.new("RGB", (132 + 3 * 168, 168), (139, 139, 139))
    big = icon.resize((128, 128), 0)
    out.paste(big, (2, 2), big)
    out.paste(icon, (4, 136), icon)
    for i, (yaw, pitch) in enumerate(((-32, 18), (62, 12), (148, 18))):
        img = draw(set_, part, yaw, pitch)
        out.paste(img, (126 + i * 168, -8), img)
    ImageDraw.Draw(out).text((26, 138), set_.name.lower(), fill="white")
    return out


def main():
    sets = armor.load()
    cards = [card(sets[name]) for name in sys.argv[2:]]
    wide = min(2, len(cards))
    out = Image.new("RGB", (wide * 640, -(-len(cards) // wide) * 172), (60, 60, 60))
    for i, c in enumerate(cards):
        out.paste(c, (i % wide * 640, i // wide * 172))
    out.save(sys.argv[1])


if __name__ == "__main__":
    main()
