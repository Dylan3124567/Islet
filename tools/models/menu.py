#buttons in the menus, as things you could hold
import model
from model import *


def make(name, *args, fit=15.5, **more):
    model.make("menu/" + name, *args, fit=fit, **more)


handle = rod((0, -8.4, 0), (0, 5, 0), 1.1, 0)


def flask(glass=0, liquid=1, cork=2):
    shape = lathe([(0, -7), (3.6, -7), (5.4, -5), (5.8, -2.4), (5.2, -0.4), (3.4, 1.4), (1.6, 2.6), (1.6, 5), (2.4, 5.2), (2.4, 6), (0, 6)], glass)
    return shape.paint(liquid, lambda x, y, z: (y < -0.6) & (np.abs(x) < 4.9)) + drum(1.3, 2.4, cork).at(0, 6.6)


gold = "f0b030 metal"
wood = "8a5a30 leather"
iron = "c0c8d4 metal"

make("pets", (rod((-3.8, -3.8, 0), (3.8, 3.8, 0), 1.5, 0) + many(ball(2.3, 0).at(x, y) for x, y in ((-5.4, -3), (-3, -5.6), (3, 5.6), (5.4, 3))) + drum(2.3, 2, 1).turn(z=-45) + ball(1.4, 2).at(1.8, -1.9, 1.6)), "efe6cc bone", "d0303a leather", gold)
make("skills", slant(plate([(-2.2, -2), (-2.2, 7.4), (0, 10), (2.2, 7.4), (2.2, -2)], 2.4, 0, 0, 2.2) + box(8, 1.8, 2.4, 1, 0.5).at(0, -2.8) + rod((0, -3.4, 0), (0, -7.6, 0), 1.1, 2) + ball(1.7, 1).at(0, -8.4) + ball(1.3, 3).at(0, -2.8, 1)), "4ad8e0 gem", gold, "5a3418 leather", "e0304a gem")
make("bazaar", corner(box(11.4, 4.4, 6.6, 0).at(0, -4.8) + many(rod((x, -5, z), (x, 4, z), 0.6, 3) for x in (-5.2, 5.2) for z in (-3, 3)) + (box(13.4, 1.2, 9.4, 1, 0.4) + many(box(2, 1.5, 9.7, 2, 0.4).at(x, 0) for x in (-4.4, 0, 4.4)) + many(box(2.1, 2, 1, 2 if i % 2 else 1, 0.4).at(-6.4 + 2.15 * i, -1.2, 4.6) for i in range(7))).turn(x=20).at(0, 5) + many(ball(1.1, m).at(x, -2, 1.6) for x, m in ((-3.6, 4), (-1.4, 5), (1, 4), (3.4, 5))), -20, 16), "a06a38 leather", "f2ead8 cloth", "d8342e cloth", "5a3418 leather", "f8c030 metal", "5ab83a leather")
ingot = plate([(-3.6, -1.4), (-2.7, 1.4), (2.7, 1.4), (3.6, -1.4)], 5, 0, 0.3)
make("bank", corner(ingot.turn(y=90).at(-3, -3.4) + ingot.turn(y=90).at(3, -3.4) + ingot.turn(y=90).at(0, 0.2), -24, 30).size(1.05).at(0, 1), "f8b828 metal")
make("quests", slant(drum(2.8, 11.6, 0).rough(0.2, 2) + drum(1.3, 1.4, 2).turn(z=0).both().at(0, 6.3) + drum(1.3, 1.4, 2).at(0, -6.3) + drum(3.1, 1.8, 1) + ball(1.6, 1).at(1.4, 0, 2.8) + plate([(0, 0), (1.4, -4), (2.6, -3.4), (1.6, 0)], 1, 1).at(1, 0, 3), -50), "e8d4a0 cloth", "c82a34 cloth", "8a5a30 leather", grain=0.09)
make("warp", ball(6.6, 0) + ball(3.4, 1).at(0.8, -0.6, 4.6) + ball(1.8, 2).at(1, -0.6, 7), "1f7a70 gem", "0c3a40 gem", "5af0c8 glow", grain=0.16)
make("calendar", corner(box(11, 10.6, 2.6, 0, 0.3).at(0, -1) + box(11.4, 3.2, 3, 1, 0.3).at(0, 4.2) + rod((3, 4.6, 1.4), (3, 7.6, 0), 0.65, 2).both() + box(2.6, 2.4, 0.6, 1).at(1.4, -2.2, 1.4), -24, 12), "f0ead8 cloth", "c8303a leather", iron, marks="@4,8\n-.-\n@10,8\n-\n@4,11\n-.-\n@4,13\n-.-.-")
make("filter", lathe([(0, -8), (1.3, -8), (1.5, -2.6), (6.8, 3.8), (6.8, 5), (0, 5)], 0).turn(x=24) - ball(5.2, INSIDE).size(1, 0.5, 1).at(0, 5.2, 2) + ball(4, 1).size(1.1, 0.5, 1).at(0, 3.4, 2.4) + ball(1.2, 1).at(0, -7, 3), iron, "3a8ae8 gem")


def way(m):
    #a wooden arrow board
    board = plate([(-7, 3), (0, 3), (0, 6.6), (7.6, 0), (0, -6.6), (0, -3), (-7, -3)], 3.4, m, 0.3, 1)
    return board + ball(0.8, 1).at(-5, 0, 1.8) + ball(0.8, 1).at(1.4, 0, 1.8)


make("next", way(0).turn(y=-18).turn(x=10), "4ab03a leather", "f0e4b8 metal", grain=0.03)
make("previous", way(0).turn(z=180).turn(y=18).turn(x=10), "e08e34 leather", "f0e4b8 metal", grain=0.03)
make("back", way(0).turn(z=180).turn(y=18).turn(x=10), "9ca0ae bone", "4a4e5a metal", grain=0.03)
make("close", (box(15, 4.2, 3.4, 0, 0.5).turn(z=45) + box(15, 4.2, 3.8, 0, 0.5).turn(z=-45)).turn(y=-10).turn(x=10), "e8343a gem", lift=0.03)
make("confirm", plate([(-7.4, 0), (-4, 3.6), (-1.4, 0.8), (4.2, 7.4), (7.6, 4), (-1.4, -6.2)], 3.8, 0, 0.2, 2).turn(y=-16).turn(x=12), "2ac04a gem", lift=0.04)
make("potions", flask().turn(z=-14), "c8dcec gem", "f03aa0 gem", "8a5a30 leather")
make("alchemy", lathe([(0, -7), (4.4, -7), (5.6, -5.6), (1.7, 1.8), (1.7, 5), (2.5, 5.2), (2.5, 6), (0, 6)], 0).paint(1, lambda x, y, z: (y < -1.4)) + drum(1.3, 2.2, 2).at(0, 6.8) + ball(0.9, 3).at(-1.4, -4, 4.6) + ball(0.7, 3).at(1.6, -5, 4.6) + ball(0.6, 3).at(0.4, -2.8, 3.6), "c8dcec gem", "8a3af0 gem", "8a5a30 leather", "e0b8ff gem")
make("purse", many(drum(3.6, 1.5, 0, round=0.4).at(x, y, z) for x, y, z in ((-3, -6, 0), (-2.7, -4.2, 0.2), (-3.2, -2.4, 0), (3, -6, 1.4), (3.3, -4.2, 1.4), (-2.8, -0.6, 0), (-3.1, 1.2, 0))).turn(x=26) + (drum(3.9, 1.5, 0, round=0.4) + ring(2.3, 0.5, 1).at(0, 0.7) + box(0.9, 1.8, 2.4, 1)).turn(x=64).turn(z=-14).at(3.4, 1.4, 2), "f8b828 metal", "c8801c metal", grain=0.05)
emerald = gem(4.4, 1.35, 6, 0, 0.75)
make("trades", emerald.size(0.78).turn(z=14).at(-2.8, 1.8) + emerald.size(0.78).turn(z=-16).at(3, -1.8, 4), "22c44a gem")
make("fishing", slant(rod((0, -8.6, 0), (0, 9, 0), 0.85, 0, 0.5), -42) + slant(drum(1.3, 3.4, 1).at(0, -6.4) + drum(1.4, 1.4, 2).turn(x=90).at(1.5, -2.6, 0.6), -42) + rod((5.6, 6, 0), (5.6, -2.4, 0), 0.42, 3) + ball(1.5, 4).at(5.6, -3), "8a5a30 leather", "4a2c18 leather", iron, "e8ecf4 cloth", "e0303a leather")
make("mining", slant(handle + plate([(-7.4, 0.6), (-5.6, 4.4), (0, 6.6), (5.6, 4.4), (7.4, 0.6), (4, 2.8), (0, 3.4), (-4, 2.8)], 2.4, 1, 0.2, 1.3).at(0, 1) + box(2.8, 2.6, 2.8, 1, 0.3).at(0, 5.8)), wood, "4ad0e0 gem")
make("farming", slant(handle + plate([(-7, 3), (-5.2, 6.8), (1.6, 7.4), (1.6, 4.2), (-3.4, 3.8)], 2.4, 1, 0.2, 1.2).at(0, 0.4) + box(2.8, 2.6, 2.8, 1, 0.3).at(0, 5.8)), wood, "f8b828 metal")
make("combat", slant(plate([(-2.3, -2), (-2.3, 7.4), (0, 10), (2.3, 7.4), (2.3, -2)], 2.4, 0, 0, 2.3) + box(9, 1.9, 2.4, 1, 0.5).at(0, -2.8) + ball(1.2, 1).at(4.4, -2.2).both() + rod((0, -3.4, 0), (0, -7.6, 0), 1.1, 2) + ball(1.7, 1).at(0, -8.4)), "d0d8e4 metal", gold, "5a3418 leather")
make("lock", corner(box(10.4, 8.4, 4.4, 0, 0.8).at(0, -3) + ring(3.2, 1.05, 1).size(1, 1, 1.25).turn(x=90).at(0, 2) + drum(1.2, 1, 2).turn(x=90).at(0, -2.2, 2.4) + box(1.1, 3, 1, 2).at(0, -4, 2.4), -24, 10), gold, "a8b0bc metal", "3a2410 leather")
make("levels", lathe([(0, -7), (4, -7), (5.4, -5), (5.6, -1), (4, 1.6), (1.8, 2.8), (1.8, 4.8), (2.6, 5), (2.6, 6), (0, 6)], 0).paint(1, lambda x, y, z: (y < 0.4) & (np.abs(x) < 4.8)) + drum(1.4, 2.2, 2).at(0, 6.8) + plate(star(5, 3, 1.4), 1, 3).at(0, -2.6, 5.4), "d0f0c8 gem", "58c82a gem", "8a5a30 leather", "f8ff8a glow")
make("graph", corner(box(13, 1.6, 7.4, 0, 0.3).at(0, -6) + box(2.6, 4, 3.4, 1, 0.2).at(-4, -3.4) + box(2.6, 7, 3.4, 2, 0.2).at(0, -1.8) + box(2.6, 10.6, 3.4, 3, 0.2).at(4, 0), -26, 22), "8a5a30 leather", "e0443a gem", "f0b830 gem", "3ac04a gem")
