#stones, crystals, dust and other small things
import model
from model import *

gold = "f4b42c metal"


def make(names, *args, fit=15.6, **more):
    model.make(names, *args, fit=fit, **more)


def spots(m, r, *at):
    return many(ball(r, m).at(*p) for p in at)


def heap(high):
    #dust with a few crystals in it
    wide = 4.6 + high * 0.22
    out = lathe([(0, -7.6), (wide + 1.4, -7.6), (wide, -6), (wide * 0.45, high - 9.4), (0, high - 7.6)], 0).rough(0.35, 1.5, 5)
    return out + many(gem(1.3, 0.8, 6, 1).turn(z=a).at(x * wide / 7, y * high / 12 - 7, z * wide / 7) for x, y, z, a in ((-4, 1.4, 4.6, 24), (2.6, 1.6, 5.4, -30), (0.2, 5, 3.6, 10), (5.2, 1, 3.4, -50), (-1.8, 8, 1.8, 20)))




def dial(*more):
    return (drum(6.6, 2.6, 0, round=0.6) + drum(5, 3, 1) + many(more)).turn(x=48)


make("ECHOLOCATOR", dial(ring(4, 0.6, 2).at(0, 1.5), ring(2, 0.6, 2).at(0, 1.5), ball(0.9, 3).at(0, 1.8)), "2a6a8a metal", "0a2a44 gem", "3ad8f0 glow", "f0ffff glow")
make("FALLEN_STAR_TRACKER", dial(plate(star(5, 4.6, 2), 1.6, 2, 0.2, 1.4).turn(x=-90).at(0, 2)), "3ac8c0 metal", "14405a gem", "ffd83a glow")
make("TALISMAN_ENRICHMENT_SWAPPER", (ring(5.6, 1.3, 0).turn(x=90) - box(3, 5, 5).at(5.6, 2) - box(3, 5, 5).at(-5.6, -2)) + plate([(-2.8, 0), (2.8, 0), (0, 3.8)], 2.4, 0, 0, 1).at(5.6, -0.4) + plate([(-2.8, 0), (2.8, 0), (0, -3.8)], 2.4, 0, 0, 1).at(-5.6, 0.4) + gem(2.6, 1.2, 6, 1), gold, "4a8aff gem")
make("SCARF_FRAGMENT", tube([(-6.4, -5, 0), (-3.4, -0.6, 1), (0.6, 0.4, 1.6), (3, 3.6, 1), (7, 4.6, 0)], 2.9, 0).size(1, 1, 0.5).paint(1, lambda x, y, z: np.abs(x + y * 0.8 + 3.4) < 1).paint(1, lambda x, y, z: np.abs(x + y * 0.8 - 4.6) < 1).rough(0.25, 1.6, 3) + many(rod((-7.4 + i * 1.7, -6 - i * 0.3, 0.4), (-9 + i * 1.9, -8.6 - i * 0.2, 0.4), 0.6, 1) for i in range(3)), "e02a3c cloth", "f6ecdc cloth")
make("MINING_CORE", ball(4.2, 1) + ring(6, 1.2, 0).turn(x=70) + ring(6, 1.2, 0).turn(x=70).turn(z=90) + spots(2, 1.1, (4.4, 4.4, 2), (-4.4, -4.4, 2), (4.4, -4.4, 2), (-4.4, 4.4, 2)), "5a6a84 metal", "4affd8 glow", gold)
make("PLASMA_NUCLEUS", ball(4.4, 0) + ring(6, 0.8, 1).turn(x=66, z=30) + ring(6, 0.8, 1).turn(x=66, z=-40) + ball(1.2, 2).at(5.2, 3, 2) + ball(1.2, 2).at(-4.6, 3.9, 2), "3ae0ff glow", "ff3ad0 gem", "ffffff glow")
make("SILENT_PEARL", ball(6.2, 0).paint(1, lambda x, y, z: np.abs(y + 0.35 * x) < 0.9) + ball(1.5, 2).at(0, 0, 5.6), "2a8a7a gem", "0e3a3c metal", "a0ffe8 gem", grain=0.12)
heart = ball(2.7, 0).at(2.1, 1.6).both().melt(plate([(-4.4, 0.8), (4.4, 0.8), (0, -5)], 3.4, 0, 0.8), 0.8)
make("MOON_CHUNK", (ball(6.2, 0) - ball(2, 1).at(-1.6, 2, 6) - ball(1.5, 1).at(2.6, -0.6, 5.8) - ball(1.3, 1).at(-1.6, -3.4, 5) - ball(1, 1).at(3, 3.6, 4) - box(9, 9, 12, 0).turn(z=28).at(7.6, -7)).rough(0.35, 2, 6), "d8d4c4 bone", "8a8678 bone", grain=0.12)
make("THORN_FRAGMENT", tube([(-6, -6, 0), (-2, -2.4, 1), (2.6, 1.2, 1), (6.8, 7, 0)], 3.1, 0, 0.5) + many(rod(a, b, 1.5, 1, 0.4) for a, b in (((-3, -2, 1), (-6.6, 1.4, 1)), ((0.4, 1, 1), (-2, 5.6, 1)), ((1, -0.6, 1), (5, -3.6, 1)), ((-2.6, -3.6, 1), (0.6, -7, 1)))), "c8f4f4 gem", "4aa8b8 gem", lift=0.04)
jar = lathe([(0, -6.8), (4.8, -6.8), (5.4, -5.8), (5.4, 2.4), (4, 3.8), (4, 4.6), (0, 4.6)], 0)
make("MIXED_MITE_GEL", jar.paint(1, lambda x, y, z: (y < 1.2) & (y > -5.8) & (np.abs(x) < 4.5)) + drum(4.6, 1.8, 2, round=0.4).at(0, 5.4) + spots(3, 1, (-2, -1, 5), (1.8, -2.6, 5), (-0.6, -4.2, 5), (2.2, 0.2, 4.8)), "cfe4ea gem", "ff8a1c gem", "a8703a leather", "4a2410 leather")
make("POTATO_SILVER_MEDAL", (plate([(0, 0), (4.2, 8), (7, 7), (2.6, -0.6)], 1, 1).both().at(0, -0.4, -1) + (drum(4.6, 1.8, 0, round=0.5)).turn(x=90).at(0, -3) + ball(2.3, 2).size(1.2, 0.85, 0.5).turn(z=20).at(0, -3, 1.2)), "ccd4e0 metal", "d82a3a cloth", "c8924a leather")
egg = lathe([(0, -6.6), (3.2, -6), (5, -3.4), (5.2, -1), (4.2, 2.6), (2.4, 5.6), (0, 6.8)], 0)
make("METAPHORIC_EGG", egg.paint(1, lambda x, y, z: np.sin(x * 0.9 + y * 0.5) > 0.45).paint(2, lambda x, y, z: np.sin(x * 0.6 - y * 0.9 + 1) > 0.66).turn(z=-12), "a84af8 gem", "ff9a2a gem", "3ad8f0 gem")
make("BRIDGE_EGG", egg.paint(1, lambda x, y, z: np.abs(y - 0.5) < 1.2).paint(2, lambda x, y, z: np.abs(y + 1.9) < 1.2).turn(z=-14) + spots(2, 0.8, (-1.4, 4, 3.4), (1.8, -4.4, 4)), "f4ead4 bone", "4aa83a leather", "8a5a34 leather", grain=0.1)
make("STONE_BRIDGE", egg.paint(1, lambda x, y, z: np.abs(y - 0.5) < 1.2).paint(2, lambda x, y, z: np.abs(y + 1.9) < 1.2).turn(z=-14) + spots(2, 0.8, (-1.4, 4, 3.4), (1.8, -4.4, 4)), "c8c8ce bone", "8a8c96 bone", "585a64 bone", grain=0.12)
make("BEDWARS_WOOL", corner(box(11, 11, 11, 0, 0.6).rough(0.35, 1.4, 4).paint(1, lambda x, y, z: (y < -1.6) & (np.abs(x) < 2.2) & (z > 4)).paint(1, lambda x, y, z: (y < -1.6) & (np.abs(z) < 2.2) & (x > 4))), "4aa83a cloth", "7a4a26 leather", grain=0.16)
make("SHIMMERING_WOOL", corner(box(11, 11, 11, 0, 0.6).rough(0.35, 1.4, 4) + spots(1, 0.9, (-3, 2, 5.6), (2.4, -2, 5.6), (-1, -4, 5.6), (5.6, 2.4, 1), (5.6, -2, -2), (-2, 5.6, 1), (2, 5.6, -2))), "f4b4e8 cloth", "8af4ff glow", grain=0.12)
