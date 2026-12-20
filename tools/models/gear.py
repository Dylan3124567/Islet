#tools and machines
import model
from model import *

wood = "9a6234 leather"
gold = "f4b42c metal"


def make(name, *args, fit=15.8, hold=None, **more):
    model.make(name, *args, fit=fit, hold=hold, **more)


def tool(name, form, *colors, **more):
    make(name, slant(form), *colors, hold="hand", **more)


def anvil(m, hot):
    return corner(box(11.4, 3.2, 5, m, 0.5).at(0, 2.2) + plate([(-5.4, 3.8), (-9, 3.2), (-5.4, 0.8)], 3.4, m) + box(5, 4, 3.6, m, 0.3).at(0, -1.2) + box(8.6, 2.6, 6, m, 0.5).at(0, -4.6) + hot, -28, 22)


make("CAKE_SOUL", corner(drum(6, 4.4, 0).at(0, -3.4) + drum(6.2, 2.2, 1, round=0.6).at(0, -0.4) + many(ball(1.1, 1).at(6 * np.cos(a), -2, 6 * np.sin(a)) for a in np.arange(0.2, 6.2, 0.8)) + many(ball(1, 2).at(4.2 * np.cos(a), 0.9, 4.2 * np.sin(a)) for a in np.arange(0.3, 6.2, 1.05)) + rod((0, 0, 0), (0, 4, 0), 0.8, 3) + ball(2, 4).size(0.8, 1.3, 0.8).at(0, 6.4), 0, 28), "f09ac8 leather", "fff4f8 cloth", "e83a6a gem", "f8e8b0 cloth", "5ad8ff glow")
tool("CARNIVAL_DART_TUBE", drum(1.7, 15, 0) + many(ring(1.75, 0.95, 1).turn(z=24).at(0, y) for y in (-5.6, -2.4, 0.8, 4)) + drum(2.4, 1.6, 2, round=0.4).at(0, 7.4) + drum(2.2, 1.6, 2, round=0.4).at(0, -7.4) + plate([(-0.8, 8), (0.8, 8), (0, 11.4)], 0.8, 3) , "f8f2ea cloth", "e8303c leather", gold, "3a8af8 gem")
tool("BERBERIS_BLOWGUN", drum(1.5, 15, 0).rough(0.3, 1.6, 3) + many(ring(1.6, 0.6, 1).at(0, y) for y in (-4.6, 0.6, 5.4)) + drum(2.1, 1.4, 1, 1.6).at(0, 7.4) + many(ball(1.15, 2).at(x, y, 1.4) for x, y in ((2.2, 3.4), (2.8, 1.6), (1.6, 2))) + plate([(0, 0), (2.4, 1.4), (4.6, 0.4), (2.2, -1)], 0.8, 3).turn(z=40).at(1.4, 3.6, 0.8) + plate([(0, 0), (2.2, 1.2), (4, 0.2), (2, -1)], 0.8, 3).turn(z=170).at(-1.2, -1.4, 0.8), "8a6a3c leather", "5a3a22 leather", "e82a4a gem", "4aa838 leather", grain=0.1)
tool("COCOA_NET", rod((0, -9, 0), (0, -0.6, 0), 1, 0) + ring(4.2, 0.95, 0).turn(x=90).at(0, 4) + many(rod((x, 4 - np.sqrt(16 - x * x), -0.4), (x, 4 + np.sqrt(16 - x * x), -0.4), 0.42, 1) for x in (-2.6, 0, 2.6)) + many(rod((-np.sqrt(16 - y * y), 4 + y, -0.4), (np.sqrt(16 - y * y), 4 + y, -0.4), 0.42, 1) for y in (-2.6, 0, 2.6)) + ball(2.2, 2).size(0.85, 1.2, 0.85).at(0.4, 3.8, 1.2) + ring(1.2, 0.6, 3).at(0, -1.4), "a0642e leather", "f0e6cc cloth", "c8662a leather", "d8303a leather")
make("MAGE_DUNGEON_ABILITY_2", corner(box(11, 10.4, 10.4, 0, 1).rough(0.6, 1.7, 3) + box(6.6, 6.4, 1.6, 1, 0.3).at(0, -0.8, 5.4) + rod((1, 5, 0), (2.6, 8, 0), 0.6, 2) + ball(1.5, 3).at(3, 8.6), -28, 18), "f4f0ea cloth", "e0a890 leather", "6a4a34 leather", "ff9a20 glow", marks="@4,8\nKW\n@8,9\nWK\n@6,11\n--", grain=0.05)
tool("HILT_OF_REVELATIONS", plate([(-2.2, -2), (-2.2, 3), (-1, 2.2), (0, 5), (0.8, 3.2), (2.2, 4.4), (2.2, -2)], 2.2, 0, 0, 1.8) + box(9.4, 2, 2.6, 1, 0.6).at(0, -2.8) + (ball(1.5, 1).at(4.6, -2.2)).both() + gem(1.5, 1.2, 6, 3).at(0, -2.8, 1.4) + rod((0, -3.4, 0), (0, -8, 0), 1.2, 2) + ball(1.9, 1).at(0, -8.8), "fff2b8 glow", gold, "4a2a8a leather", "5ae0ff gem")
tool("EMMETT_POINTER", rod((0, -8, 0), (0, 2.6, 0), 1.5, 0) + drum(1.9, 1.4, 1).at(0, 2.4) + drum(1.2, 2, 1, 1.5).at(0, 4.2) + ball(1, 3).at(0, -1.4, 1.2) + ball(1.5, 2).at(0, 5.6) + rod((0, 5, 0), (0, 10.6, 0), 0.5, 2) + drum(1.8, 1, 1).at(0, -7.4), "3c4054 metal", "c8d0dc metal", "ff2c3a glow", "ffd03a glow")
tool("THROWING_AXE", rod((0, -8, 0), (0, 5.4, 0), 1.1, 0) + (plate([(0.4, 2), (0.4, 5.6), (4.4, 7.4), (6, 3.8), (4.4, 0)], 2.2, 1, 0.2, 1.8)).both() + ball(1.5, 2).at(0, 3.8, 0.8) + many(ring(1.15, 0.5, 2).at(0, y) for y in (-7, -5.2, -3.4)), wood, gold, "d8303a leather")
head = plate([(-7.4, 0.6), (-5.6, 4.4), (0, 6.6), (5.6, 4.4), (7.4, 0.6), (4, 2.8), (0, 3.4), (-4, 2.8)], 2.4, 1, 0.2, 1.3).at(0, 1)
tool("SPARE_WOOD_PICKAXE", rod((0, -8.4, 0), (0, 5, 0), 1.1, 0) + head + box(2.8, 2.6, 2.8, 2, 0.3).at(0, 5.8), "7a4a24 leather", "c08a4a leather", "8a5a30 leather", grain=0.1)
tool("ICEBREAKER", rod((0, -8.4, 0), (0, 5, 0), 1.1, 0) + plate([(-8.2, 0), (-5.6, 5.2), (0, 7), (5.6, 5.2), (8.2, 0), (4, 3), (2, 2.4), (0, 3.6), (-2, 2.4), (-4, 3)], 2.6, 1, 0.2, 1.3).at(0, 1) + box(3, 2.8, 3, 2, 0.3).at(0, 5.8) + many(ring(1.1, 0.5, 2).at(0, y) for y in (-7, -2)), "3a5ab0 leather", "a0f0ff gem", "e8f4ff metal", lift=0.04)
tool("BLOCK_ZAPPER", rod((0, -6.4, 0), (0, 0, 0), 1.3, 1) + ball(1.7, 0).at(0, -6.6) + box(4.8, 5, 3.8, 0, 0.8).at(0, 1.6) + ball(1.1, 2).at(0, 1.6, 2) + drum(2.7, 1.2, 1).at(0, 4.4) + ball(2.9, 2).at(0, 7.2) + (tube([(2, 4, 0), (3.8, 6.4, 0), (3, 9, 0)], 0.7, 0)).both(), "7a8aa4 metal", "3a3440 leather", "3affd8 glow")
tool("DUNGEONBREAKER", rod((0, -8.4, 0), (0, 5, 0), 1.1, 0) + head + box(3, 2.8, 3, 2, 0.4).at(0, 5.8) + ball(1.1, 3).at(0, 5.8, 1.6) + ball(1.6, 2).at(0, -8.4), "3a3048 leather", "a04af8 gem", "4a4460 metal", "ff5ae0 glow", lift=0.04)
make("MAGE_DUNGEON_ABILITY_3", ball(5, 0).at(-1.4, -1.6).melt(tube([(0, 0, 0), (4, 4.6, 0), (7.4, 7.6, 0)], 2.8, 0, 0.3), 2).rough(0.7, 1.8, 4) + ball(3.4, 1).at(-2, -2, 2.6) + ball(1.6, 2).at(-2.8, -1.4, 4.8) + ball(0.8, 0).at(6.4, 1.6) + ball(0.8, 0).at(1, 7.2), "ff6a1c glow", "ffc83a glow", "fffbe0 glow")
tool("SILKWIRE_STICK", rod((0, -8.6, 0), (0, 8.6, 0), 1.1, 0) + many(ring(1.5, 0.6, 1).turn(x=12).at(0, y) for y in (-1, 0.2, 1.4, 2.6, 3.8)) + ball(1.2, 1).at(1.4, -1.6, 1) + tube([(1.4, -1.6, 1), (4, -3.4, 1), (3.6, -6.4, 1), (6, -7.6, 1)], 0.45, 1), "8a5a30 leather", "f4f6ff cloth")
tool("WAND_OF_WARDING", rod((0, -8.8, 0), (0, 2.4, 0), 1, 0) + many(ring(1.1, 0.5, 1).at(0, y) for y in (-7, -3)) + gem(3, 0.8, 6, 2).at(0, 6.4, 0.6) + tube([(0.6, 1.6, 0), (3.6, 4, 0), (3.2, 7.6, 0)], 0.8, 1).both() + ball(1.5, 1).at(0, -9), "5a3a8a leather", gold, "4ae8ff gem", lift=0.03)
tool("NEUROTOXIN_NEEDLE", drum(2, 8, 0).paint(1, lambda x, y, z: (y < 1.6) & (np.abs(x) < 1.5)) + drum(2.6, 1.2, 2).at(0, 4.4) + rod((0, 4, 0), (0, 8, 0), 0.7, 2) + drum(2.2, 1.1, 2).at(0, 8.2) + drum(1.4, 1.6, 2).at(0, -4.6) + rod((0, -5, 0), (0, -10, 0), 0.5, 2), "d4e4f0 gem", "c03af8 gem", "a0a8ba metal")
make("DEAD_CAT_DETECTOR", corner(box(9.6, 11, 4.4, 0, 0.8).at(0, -2) + plate([(1.6, 3), (4.6, 3), (4.4, 6.8)], 2.4, 0, 0.2).both() + box(7.4, 5.4, 1, 1, 0.2).at(0, 0, 2.2) + ball(0.9, 2).at(1.8, 0.8, 2.8).both() + box(1.4, 0.9, 1, 2).at(0, -1, 2.6) + many(ball(0.9, m).at(x, -5, 2.4) for x, m in ((-2.6, 3), (0, 4), (2.6, 2))), -24, 12), "5a6074 metal", "0f3a20 gem", "5aff6a glow", "ff4a4a gem", "ffd03a gem")
