#shapes in 3d that get lit and turned into pixels, how to use it is in tools/made/readme.txt
#x goes right, y goes up, z comes to you and the picture goes from -8 to 8
import numpy as np
import art

RAYS = 6 #along one side of a pixel
FAR = 14.0
INSIDE = 99 #the dark inside of something hollow
LIGHT = np.array([-0.55, 0.72, 0.55]) / np.linalg.norm([-0.55, 0.72, 0.55])
STEPS = (0.24, 0.37, 0.52, 0.70, 0.90)
#how much it takes from the light, how strong the shine is and how small
LOOKS = {"cloth": (1, 0, 8), "leather": (1, 0.15, 10), "metal": (0.85, 0.75, 14), "gem": (0.8, 0.8, 22), "glow": (0.6, 0.3, 6), "fur": (1, 0, 8), "bone": (0.95, 0.3, 12)}


def around(p, x, y, z):
    x, y, z = np.radians([x, y, z])
    a, b, c = p[..., 0], p[..., 1], p[..., 2]
    a, b = a * np.cos(z) + b * np.sin(z), -a * np.sin(z) + b * np.cos(z)
    a, c = a * np.cos(y) - c * np.sin(y), a * np.sin(y) + c * np.cos(y)
    b, c = b * np.cos(x) + c * np.sin(x), -b * np.sin(x) + c * np.cos(x)
    return np.stack([a, b, c], -1)


def noise(p, seed):
    i = np.floor(p).astype(int)
    t = p - i
    t = t * t * (3 - 2 * t)

    def corner(x, y, z):
        n = (i[..., 0] + x) * 374761 + (i[..., 1] + y) * 668265 + (i[..., 2] + z) * 987643 + seed * 144269
        n = (n ^ (n >> 13)) * 1274126177 & 0x7FFFFFFF
        return ((n ^ (n >> 16)) % 2048) / 1024 - 1

    out = 0
    for x in (0, 1):
        for y in (0, 1):
            for z in (0, 1):
                weight = np.prod([t[..., k] if on else 1 - t[..., k] for k, on in enumerate((x, y, z))], axis=0)
                out = out + weight * corner(x, y, z)
    return out


class Form:
    #f gives the distance to the surface and the material there
    def __init__(self, f):
        self.f = f

    def at(self, x=0, y=0, z=0):
        return Form(lambda p: self.f(p - np.array([x, y, z], float)))

    def turn(self, x=0, y=0, z=0):
        return Form(lambda p: self.f(around(p, x, y, z)))

    def size(self, x, y=None, z=None):
        by = np.array([x, x if y is None else y, x if z is None else z], float)

        def f(p):
            d, m = self.f(p / by)
            return d * by.min(), m
        return Form(f)

    def both(self):
        #the same again on the other side
        def f(p):
            return self.f(np.stack([np.abs(p[..., 0]), p[..., 1], p[..., 2]], -1))
        return Form(f)

    def __add__(self, other):
        def f(p):
            d, m = self.f(p)
            e, n = other.f(p)
            return np.minimum(d, e), np.where(e < d, n, m)
        return Form(f)

    def __sub__(self, other):
        def f(p):
            d, m = self.f(p)
            e, n = other.f(p)
            return np.maximum(d, -e), np.where(-e > d, n, m)
        return Form(f)

    def __and__(self, other):
        def f(p):
            d, m = self.f(p)
            return np.maximum(d, other.f(p)[0]), m
        return Form(f)

    def melt(self, other, k=1.0):
        #glued together with a soft seam
        def f(p):
            d, m = self.f(p)
            e, n = other.f(p)
            h = np.clip(0.5 + 0.5 * (e - d) / k, 0, 1)
            return e * (1 - h) + d * h - k * h * (1 - h), np.where(e < d, n, m)
        return Form(f)

    def rough(self, much=0.4, grain=2.0, seed=1):
        def f(p):
            d, m = self.f(p)
            return d * 0.8 + much * noise(p / grain, seed), m
        return Form(f)

    def paint(self, m, where):
        #another material where where(x, y, z) is true
        def f(p):
            d, old = self.f(p)
            return d, np.where(where(p[..., 0], p[..., 1], p[..., 2]), m, old)
        return Form(f)


def solid(d, m):
    return d, np.full(d.shape, m)


def flat(q, z):
    return np.hypot(np.maximum(q, 0), np.maximum(z, 0)) + np.minimum(np.maximum(q, z), 0)


def ball(r, m=0):
    return Form(lambda p: solid(np.linalg.norm(p, axis=-1) - r, m))


def box(x, y, z, m=0, round=0.0):
    half = np.array([x, y, z], float) / 2 - round

    def f(p):
        q = np.abs(p) - half
        return solid(np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - round, m)
    return Form(f)


def rod(a, b, r, m=0, r2=None):
    a, b = np.array(a, float), np.array(b, float)
    r2 = r if r2 is None else r2

    def f(p):
        t = np.clip((p - a) @ (b - a) / ((b - a) @ (b - a)), 0, 1)
        return solid(np.linalg.norm(p - a - t[..., None] * (b - a), axis=-1) - r - (r2 - r) * t, m)
    return Form(f)


def tube(points, r, m=0, r2=None):
    #a bent rod through all the points, like a horn or a tail
    r2 = r if r2 is None else r2
    n = len(points) - 1
    out = None
    for i in range(n):
        part = rod(points[i], points[i + 1], r + (r2 - r) * i / n, m, r + (r2 - r) * (i + 1) / n)
        out = out.melt(part, 0.4) if out else part
    return out


def drum(r, h, m=0, r2=None, round=0.0):
    #stands up, r is the bottom and r2 the top
    r2 = r if r2 is None else r2

    def f(p):
        t = np.clip(p[..., 1] / h + 0.5, 0, 1)
        return solid(flat(np.hypot(p[..., 0], p[..., 2]) - r - (r2 - r) * t + round, np.abs(p[..., 1]) - h / 2 + round) - round, m)
    return Form(f)


def ring(r, thick, m=0):
    #lies flat
    return Form(lambda p: solid(np.hypot(np.hypot(p[..., 0], p[..., 2]) - r, p[..., 1]) - thick, m))


def outline(points, x, y):
    #distance to the edge of a shape made of corners, negative inside
    pts = np.array(points, float)
    near = np.full(x.shape, 1e9)
    sign = np.ones(x.shape)
    for a, b in zip(pts, np.roll(pts, 1, axis=0)):
        ex, ey = b - a
        wx, wy = x - a[0], y - a[1]
        t = np.clip((wx * ex + wy * ey) / (ex * ex + ey * ey), 0, 1)
        near = np.minimum(near, (wx - ex * t) ** 2 + (wy - ey * t) ** 2)
        c = np.stack([y >= a[1], y < b[1], ex * wy > ey * wx])
        sign = np.where(c.all(0) | (~c).all(0), -sign, sign)
    return sign * np.sqrt(near)


def plate(points, deep, m=0, round=0.0, edge=0.0):
    #a flat shape with some depth. edge makes it thinner towards its rim, like a blade or a leaf
    def f(p):
        q = outline(points, p[..., 0], p[..., 1])
        thick = deep / 2 - (np.clip(1 + q / edge, 0, 1) * deep / 2 * 0.9 if edge else 0)
        return solid(flat(q + round, np.abs(p[..., 2]) - thick + round) * (0.7 if edge else 1) - round, m)
    return Form(f)


def lathe(points, m=0):
    #the right half of a bottle or vase turned around the middle, corners are (distance, height)
    return Form(lambda p: solid(outline(points, np.hypot(p[..., 0], p[..., 2]), p[..., 1]), m))


def gem(r, tall=1.0, sides=6, m=0, cut=0.55):
    #straight faces, a smaller cut makes the points steeper
    turns = 2 * np.pi * (np.arange(sides) + 0.5) / sides
    faces = np.array([(np.cos(a), up, np.sin(a)) for a in turns for up in (cut, -cut)])
    faces /= np.linalg.norm(faces, axis=1)[:, None]
    return Form(lambda p: solid((p @ faces.T).max(-1) - r, m)).size(1, tall, 1)


def star(points, r, r2, turn=90):
    #corners for plate
    angles = [np.radians(turn + 180 * i / points) for i in range(points * 2)]
    return [((r if i % 2 == 0 else r2) * np.cos(a), (r if i % 2 == 0 else r2) * np.sin(a)) for i, a in enumerate(angles)]


def many(forms):
    out = None
    for form in forms:
        out = out + form if out else form
    return out


def corner(f, y=-35, x=27):
    #how blocks sit in an inventory
    return f.turn(y=y).turn(x=x)


def slant(f, turn=-45):
    #tools are made standing up and then lean to the right
    return f.turn(z=turn)


def normals(form, p):
    out = np.zeros_like(p)
    for axis in range(3):
        step = np.zeros(3)
        step[axis] = 0.05
        out[:, axis] = form.f(p + step)[0] - form.f(p - step)[0]
    return out / np.maximum(np.linalg.norm(out, axis=1), 1e-9)[:, None]


def shadows(form, p, n):
    start = p + n * 0.25
    t = np.full(len(p), 0.2)
    out = np.ones(len(p))
    for _ in range(20):
        d = form.f(start + LIGHT * t[:, None])[0]
        out = np.minimum(out, np.clip(6 * d / t, 0, 1))
        t += np.clip(d, 0.15, 1.4)
    return out


def march(form, xs):
    #walks from the viewer until it touches something
    X, Y = np.meshgrid(xs, -xs)
    p = np.stack([X, Y, np.full(X.shape, FAR)], -1).reshape(-1, 3)
    hit = np.zeros(len(p), bool)
    m = np.zeros(len(p), int)
    alive = np.arange(len(p))
    for _ in range(90):
        d, k = form.f(p[alive])
        done = d < 0.02
        hit[alive[done]] = True
        m[alive[done]] = k[done]
        alive, d = alive[~done], d[~done]
        p[alive, 2] -= d * 0.85
        alive = alive[p[alive, 2] > -FAR]
        if not len(alive):
            break
    return p, hit, m


def filled(form, size):
    #moved to the middle and made as big as size pixels
    p, hit, _ = march(form, np.arange(-13, 13, 0.25))
    low, high = p[hit, :2].min(0), p[hit, :2].max(0)
    by = size / (high - low).max()
    x, y = -(low + high) / 2 * by
    return form.size(by).at(x, y)


def render(form, looks, grain=0.05, seed=7, lift=0.0, fit=None):
    #a picture map with material and shade for every pixel
    if fit:
        form = filled(form, fit)
    p, hit, m = march(form, (np.arange(16 * RAYS) + 0.5) / RAYS - 8)
    out = art.Map()
    i = np.where(hit)[0]
    if not len(i):
        raise ValueError("nothing to see")
    n = normals(form, p[i])
    shade = shadows(form, p[i], n)
    middle = LIGHT + np.array([0, 0, 1])
    look = np.array([LOOKS[looks[k]] if k < len(looks) else (1, 0, 8) for k in m[i]])
    tone = np.zeros(len(p))
    tone[i] = 0.2 + 0.08 * (1 + n[:, 1]) + look[:, 0] * 0.62 * np.clip(n @ LIGHT, 0, 1) * (0.35 + 0.65 * shade)
    tone[i] += look[:, 1] * 0.55 * np.clip(n @ (middle / np.linalg.norm(middle)), 0, 1) ** look[:, 2] * shade
    tone[i] += lift + grain * noise(np.floor(p[i]) * [0.9, 0.9, 0], seed)
    #dull things get a bit more range
    low, high = np.percentile(tone[i], (4, 97))
    tone = tone + 0.6 * ((tone - low) / max(high - low, 0.2) * 0.72 + 0.22 - tone)

    def cells(a):
        return a.reshape(16, RAYS, 16, RAYS).swapaxes(1, 2).reshape(16, 16, -1)
    hit, tone, m, depth = cells(hit), cells(tone), cells(m), cells(p[:, 2])
    there = np.pad(hit.mean(-1) >= 0.5, 1)
    far = np.full((18, 18), -FAR)
    for y in range(16):
        for x in range(16):
            if not there[y + 1, x + 1]:
                continue
            on = hit[y, x]
            kind = np.bincount(m[y, x][on]).argmax()
            mine = on & (m[y, x] == kind)
            far[y + 1, x + 1] = depth[y, x][mine].mean()
            out.cells[y][x] = art.HOLE if kind == INSIDE else [int(kind), int(np.searchsorted(STEPS, tone[y, x][mine].mean())), True]
    edges(out, there, far)
    return out


def edges(out, there, far):
    #the side away from the light gets the dark line, the lit side stays softer
    for y in range(16):
        for x in range(16):
            cell = out.cells[y][x]
            if not isinstance(cell, list):
                continue
            up, down, left, right = [not there[y + 1 + b, x + 1 + a] for a, b in ((0, -1), (0, 1), (-1, 0), (1, 0))]
            if up and down or left and right:
                cell[1] = min(3, max(1, cell[1]))
            elif down or right:
                cell[1] = min(cell[1], 0 if down else 1)
            elif up or left:
                cell[1] = max(1, min(cell[1], 2))
            #something closer throws a line on whats behind it
            elif max(far[y, x + 1], far[y + 1, x]) - far[y + 1, x + 1] > 1.5:
                cell[1] = max(0, cell[1] - 1)
