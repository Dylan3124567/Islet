#things to eat and drink, and odd leftovers
import model
from model import *

gold = "f4b42c metal"


def make(name, *args, fit=15.8, **more):
    model.make(name, *args, fit=fit, **more)


def around(n, r, start=0.2):
    return [(r * np.cos(a), r * np.sin(a)) for a in start + np.arange(n) * 2 * np.pi / n]


def dots(m, r, *at):
    return many(ball(r, m).at(*p) for p in at)


def cake(*more, high=4.6, top=1.8):
    return corner(drum(6.4, high, 0).at(0, -2.6) + drum(6.6, top, 1, round=0.6).at(0, high / 2 - 2) + many(ball(1.1, 1).at(x, high / 2 - 3.2, z) for x, z in around(8, 6.2)) + many(more), 0, 30)


make("PET_CAKE", cake(ball(1.8, 2).size(1.2, 0.5, 1).at(0, 1.6, 1.2), *(ball(0.9, 2).at(x, 1.6, z) for x, z in ((-2.4, -1), (-0.8, -2.2), (0.8, -2.2), (2.4, -1)))), "e8c48a leather", "f48ab8 cloth", "8a4a2a leather")


jar = (lathe([(0, -7), (4.4, -7), (5.8, -5), (5.8, 0), (4, 2.4), (2, 3.4), (2, 5), (2.8, 5.2), (2.8, 6), (0, 6)], 0).paint(1, lambda x, y, z: (np.abs(x) < 4.4) & (y < 0.8) & (y > -5.8)) + drum(1.6, 2.2, 2).at(0, 6.8))
make("EMPTY_ODONATA_BOTTLE", jar, "d4e8f0 gem", "a8c4d0 gem", "9a6a3a leather", marks="@4,7\nWW\nW\n@10,12\nW", lift=0.04)
make("BOTTLED_ODONATA", jar, "d4e8f0 gem", "a8c4d0 gem", "9a6a3a leather", marks="&dragonfly 4,6", lift=0.04)
bowl = lathe([(0, -6.4), (3, -6.4), (5.6, -4), (7, 0), (0, 0)], 0)
make("GREAT_WHITE_TOOTH_MEAL", corner(bowl + ring(6.6, 0.9, 0) + ball(6, 1).size(1, 0.5, 1).rough(0.5, 1.4, 3) + many(plate([(-1.6, 0), (1.6, 0), (0, 5)], 1.4, 2, 0.2, 0.8).turn(z=a).at(x, 1.6, z) for x, z, a in ((-3, 1, 14), (0.4, 2.4, -6), (3.4, 0.6, -18), (0.4, -2.4, 4))), 0, 26), "9a6030 leather", "e8dcc4 bone", "ffffff bone", grain=0.1)
make("MINING_PUMPKIN", (drum(7, 3.4, 0, round=1) + drum(5.8, 1.6, 1).at(0, 1.3) + many(ball(1.2, 0).at(x, 1.4, z) for x, z in around(14, 6.4)) + many(gem(1.2, 0.7, 6, 2).at(x, 2.4, z) for x, z in ((-2.6, -1), (1.4, -2.6), (2.8, 1.2), (-0.8, 2.4)))).turn(x=40), "c8843a leather", "f0801c gem", "4af0ff gem", grain=0.08)
loaf = ball(5.6, 0).size(1.5, 0.82, 0.9).rough(0.25, 2, 4) + many(box(0.9, 1, 5, 1, 0.3).turn(y=-24).at(x, 4, 1.6) for x in (-4.4, -1.4, 1.6, 4.6))
make("NOT_VERY_MOLDY_BREAD", loaf.turn(x=24).turn(z=24) + dots(2, 1.1, (-4, -1, 4.4), (3.8, 3.6, 3.6)), "d08a3c leather", "f8d898 leather", "6ab850 leather", grain=0.08)
make("VERY_MOLDY_BREAD", loaf.turn(x=24).turn(z=24) + dots(2, 1.9, (-4.6, -0.6, 3), (3.8, 3.6, 2.6), (0.4, 1.6, 3.6)) + dots(3, 1, (-1.6, -2, 4.6), (2, 0.4, 4.6), (5.6, 2.4, 3.6), (-5.6, -3, 3)), "a8884c leather", "d0bc84 leather", "3a8a3a leather", "8ad07a leather", grain=0.16)
make("CHILLED_PRISTINE_POTATO", ball(5.8, 0).size(1.25, 0.85, 0.9).rough(0.35, 2.4, 4).turn(z=24) + many(gem(1.3, 1, 6, 1).turn(z=a).at(x, y, z) for x, y, z, a in ((-4.4, -2.6, 3.4, 20), (-0.6, 2.8, 4, -10), (4, 3.6, 3, -36), (1.8, -1.6, 4.6, 12), (-5.6, 1, 1.6, 50))), "d8b46a leather", "a8f0ff gem", lift=0.04)
make("FROZEN_WATER_PUNGI", slant(tube([(0, 8.6, 0), (0, 4, 0)], 1, 1) + ball(3.6, 0).size(1, 1.05, 0.9).at(0, 1.4) + (rod((1.3, -1, 1), (1.6, -8, 1), 1.15, 1)).both() + dots(2, 0.6, (1.6, -3, 2.2), (1.6, -5, 2.2), (-1.6, -4, 2.2)) + ring(1.4, 0.6, 3).at(0, 4.6)) + many(plate([(-0.9, 0), (0.9, 0), (0, -3.4)], 1, 0).at(x, y, 2) for x, y in ((-3.4, -3), (0.6, -0.6))), "8ae0ff gem", "4a9ad8 gem", "1a3a6a gem", "f4faff gem", lift=0.04)
make("CADUCOUS_LEGUME", (ball(3.6, 0).size(2.2, 0.95, 0.8) - ball(3, 1).size(2.1, 0.8, 1).at(0, 0.4, 2.4) + dots(2, 1.5, (-4, 0, 1.4), (-1.3, 0.2, 2), (1.5, 0.2, 2), (4.1, 0, 1.4)) + rod((7, 0, 0), (9, 1.4, 0), 0.8, 0)).turn(z=34), "5aa83a leather", "c8e08a leather", "e03a5a gem")
make("CADUCOUS_FEEDER", corner(bowl + ring(6.6, 0.9, 0) + ball(5.6, 1).size(1, 0.4, 1) + dots(2, 2.2, (-3, 1.6, 1), (1, 1.8, 2.8), (3.4, 1.4, -1), (-0.4, 3, -1.4)) + many(plate([(0, 0), (1.4, 2), (0, 4.4), (-1.4, 2)], 0.8, 1).turn(z=a).at(x, 3, 0) for x, a in ((-3.4, 24), (2.6, -22))) + gem(1.5, 1, 6, 3).at(0, -3, 6), 0, 22), "8a5a30 leather", "4aa83a leather", "ff7a2a gem", gold)
make("AGARIMOO_TONGUE", tube([(6.4, 6.4, -1), (2.4, 3.6, 0.6), (-2, -0.6, 1.4), (-5, -4.4, 0.6)], 3.3, 0, 2.9).size(1, 1, 0.6) + tube([(6, 6, 0.6), (2.4, 3.4, 2.2), (-1.6, -0.4, 2.8), (-4, -3.2, 2.2)], 0.6, 1) + dots(2, 0.9, (0.6, 3.4, 2), (-3.6, -0.6, 2), (2.4, 0.6, 2)), "ff7a8a gem", "c83a5a leather", "ffc8d0 gem")
make("LIL_PAD", (drum(6.8, 2.4, 0, round=0.8) - plate([(0, 0), (3, 9), (-3, 9)], 5).turn(x=-90) + many(plate([(0, 0), (1.4, 1.8), (0, 4), (-1.4, 1.8)], 1, 1).turn(x=-30).turn(y=a).at(3, 1.6, -2.4) for a in range(0, 360, 60)) + ball(1, 2).at(3, 2.6, -2.4)).turn(x=38), "4ac83a leather", "ff8ad0 cloth", "ffe05a glow", marks="@4,9\nK...K\n@5,11\nKKK")
make("TRUE_ESSENCE", ball(4.8, 0).at(0, -2).melt(tube([(0, 0, 0), (0, 4, 0), (0.6, 8, 0)], 3, 0, 0.1), 2) + ball(2, 1).at(-0.4, -2.4, 4), "2ad8c0 gem", "f0fffa glow", lift=0.04)
make("FROSTY_SNOW_BALL", ball(5.8, 0).rough(0.4, 2, 5) + many(gem(1.4, 0.9, 6, 1).turn(z=a).at(x, y, z) for x, y, z, a in ((-4, 2.4, 3.4, 30), (3.4, -2.6, 4, -20), (1.4, 3.6, 4.4, -8), (-2, -3.8, 4, 16))), "f0f8ff cloth", "7ad0ff gem", lift=0.03)
make("MYSTERIOUS_MEAT", ball(5.2, 0).size(1.15, 1, 0.9).rough(0.5, 2, 5).melt(rod((2, 2, 0), (5.5, 5.5, 0), 1.2, 0), 1.5) + rod((4.5, 4.5, 0), (6.6, 6.6, 0), 0.8, 1) + ball(1.1, 1).at(6.9, 5.9, 0) + ball(1.1, 1).at(5.9, 6.9, 0), "c85a48 leather", "e8dcc0 bone")
make("SPOOKY_PIE", (drum(7.4, 3.4, 0, round=1) + drum(5.8, 1.4, 1).at(0, 1.2) + many(ball(1.1, 0).at(x, 1.4, z) for x, z in around(14, 6.6)) + many(ball(r, 2).size(1, 0.7, 1).at(x, 2.2, z) for x, z, r in ((-2.4, 0.4, 1.6), (2.2, -1.2, 1.6), (0.6, 2.6, 1.4)))).turn(x=42), "c8803a leather", "f0761a gem", "fff4e0 cloth", grain=0.08, marks="@4,4\nK.....K\nKK...KK\n.......\nK.K.K.K\n.KKKKK")
