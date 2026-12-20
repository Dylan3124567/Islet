#shows the 3d items like an inventory does: python tools/showblocks.py <out.png> <columns> [names]
import sys
import numpy as np
from PIL import Image, ImageDraw
import blocks

SIZE = 112
#corner, along the width and down the height, as parts of a box
SIDES = {
    "up": ((0, 1, 0), (1, 0, 0), (0, 0, 1)), "down": ((0, 0, 1), (1, 0, 0), (0, 0, -1)),
    "north": ((1, 1, 0), (-1, 0, 0), (0, -1, 0)), "south": ((0, 1, 1), (1, 0, 0), (0, -1, 0)),
    "east": ((1, 1, 1), (0, 0, -1), (0, -1, 0)), "west": ((0, 1, 0), (0, 0, 1), (0, -1, 0)),
}
SHADE = {"up": 1, "down": 0.5, "north": 0.74, "south": 0.74, "east": 0.88, "west": 0.88}


def turned(axis, angle):
    a = np.radians(angle)
    c, s = np.cos(a), np.sin(a)
    return np.array({"x": [[1, 0, 0], [0, c, -s], [0, s, c]], "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]], "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])


def draw(block, yaw=225):
    model, sheet = block.build()
    picture = np.array(sheet).astype(float)
    view = turned("x", 30) @ turned("y", yaw)
    out, depth = np.zeros((SIZE, SIZE, 4)), np.full((SIZE, SIZE), -1e9)
    zoom = SIZE / 16 * 0.625
    for e in model["elements"]:
        low, full = np.array(e["from"], float), np.array(e["to"], float) - e["from"]
        spin = e.get("rotation")
        for where in e["faces"]:
            corner, across, down = SIDES[where]
            a, b, c = low + full * corner, full * across, full * down
            if spin:
                way, o = turned(spin["axis"], spin["angle"]), np.array(spin["origin"])
                a, b, c = way @ (a - o) + o, way @ b, way @ c
            a, b, c = (view @ (a - 8)) * zoom, (view @ b) * zoom, (view @ c) * zoom
            a, b, c = ([v[0], -v[1], v[2]] for v in (a, b, c))
            if abs(b[0] * c[1] - b[1] * c[0]) < 1e-6:
                continue
            a[0], a[1] = a[0] + SIZE / 2, a[1] + SIZE / 2
            ys, xs = np.mgrid[0:SIZE, 0:SIZE] + 0.5
            s, t = np.linalg.solve(np.array([b[:2], c[:2]]).T, np.array([xs.ravel() - a[0], ys.ravel() - a[1]])).reshape(2, SIZE, SIZE)
            z = a[2] + s * b[2] + t * c[2]
            u0, v0, u1, v1 = (n * sheet.width / 16 for n in e["faces"][where]["uv"])
            ok = (s >= 0) & (s < 1) & (t >= 0) & (t < 1) & (z > depth)
            u, v = (u0 + s * (u1 - u0)).astype(int).clip(0, sheet.width - 1), (v0 + t * (v1 - v0)).astype(int).clip(0, sheet.width - 1)
            ok &= picture[v, u, 3] > 25
            color = picture[v[ok], u[ok]] * [*[1 if e.get("light_emission") else SHADE[where]] * 3, 1]
            out[ok], depth[ok] = color, z[ok]
    return Image.fromarray(out.clip(0, 255).astype("uint8"))


def main():
    found = blocks.load()
    names = sys.argv[3:] or list(found)
    wide = int(sys.argv[2])
    out = Image.new("RGB", (wide * (SIZE + 8), -(-len(names) // wide) * (SIZE + 18)), (139, 139, 139))
    for i, name in enumerate(names):
        x, y = i % wide * (SIZE + 8) + 4, i // wide * (SIZE + 18)
        img = draw(found[name])
        out.paste(img, (x, y), img)
        ImageDraw.Draw(out).text((x, y + SIZE + 2), name.lower()[:20], fill="white")
    out.save(sys.argv[1])


if __name__ == "__main__":
    main()
