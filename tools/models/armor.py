#armor pieces in 3d, their own colors start at 5
from model import *
import wear


def mirror(f):
    return f + Form(lambda p: f.f(p * np.array([-1, 1, 1])))


def band(m, r=6.5, y=0, high=1.1):
    return drum(r, high, m).at(0, y)


def collar(m, y=-0.8, r=6.4, t=1.2):
    return drum(r, t, m).at(0, y)


def belt(m, buckle):
    return box(11.4, 1.5, 5.6, m, 0.5).at(0, 7.6) + box(2.2, 1.8, 0.8, buckle, 0.3).at(0, 7.6, 2.9)


def cuffs(m, h=1.6):
    return drum(2.5, h, m).at(3.3, -6.4).both()


def knees(m, r=1.7):
    return ball(r, m).size(1, 1.1, 0.7).at(3.3, -0.4, 2.2).both()


def stripe(m):
    return box(0.9, 12, 5.3, m, 0.2).at(5.6, 2, 0).both()


#magma cube helmet: dark dome, glowing cracks, narrow jaw like dylan drew it
make("ARMOR_OF_MAGMA:hat", wear.hat(0, 6.6, 5, (6.8, 4.2)) + band(1, 6.9, 2.6, 1) + band(1, 6.9, 0.6, 1)
    + mirror(box(1.5, 3, 5, 0, 0.5).at(4.2, -4.6, 3.6)), marks="@6,5\n+\n.d\n@10,11\nd\n")

make("BOUNCY:hat", wear.hat(0, 6.2, 4.5, (6, 4)) + band(1, 6.5, -0.4, 1.3) + rod((0, 5, 0), (0, 7.4, 0), 0.5, 2) + ball(1.3, 3).at(0, 7.6)
    + mirror(ball(1.1, 3).at(4.6, 2.4, 3.6)))

make("SPONGE:hat", (box(11.4, 10.6, 10.6, 0, 2.2) - box(6, 4.5, 8, INSIDE, 0.5).at(0, -2, 4.2)
    - ball(1.2, INSIDE).at(-3.4, 3.2, 5.4) - ball(0.9, INSIDE).at(3.6, 2.4, 5.4) - ball(1, INSIDE).at(0.4, 4.2, 5.4) - ball(1.1, INSIDE).at(-5.4, -1, 3) - ball(0.9, INSIDE).at(5.6, 0.6, 2)
    - ball(1.2, INSIDE).at(-1.2, 0.6, 5.4)).turn(y=-8).turn(x=8) + box(10, 1.2, 10, 1, 0.4).at(0, -5.4, 0).turn(y=-8), grain=0.07)

make("SEA_LANTERN_HAT:hat", (box(10.6, 10.6, 10.6, 1, 0.5) + box(8.2, 8.2, 11.2, 0, 0.5) + box(11.2, 8.2, 8.2, 0, 0.5) + box(8.2, 11.2, 8.2, 0, 0.5)).turn(y=-32).turn(x=22), lift=0.04)

#diamond hunter: diamond cut dome with a fin on top and an orange brow gem
make("DIAMOND_HUNTER:hat", wear.hat(0, 6.4, 4.8, (6.6, 4)) + band(1, 6.7, -0.2, 1) + plate([(-1, 4), (-3.6, 9), (3.6, 9.4), (3, 4)], 1, 2, 0.4, 2).turn(x=0).at(0, 1.2, 0)
    + ball(1.2, 3).at(0, 3, 6) + mirror(ball(1.1, 3).at(3.6, -1.4, 5.2)), marks="@5,8\nWXWWXW\nXXXXXX\nWXWXXW\n", lift=0.03)

make("BRONZE_HUNTER:hat", wear.hat(0, 6.4, 4.4, (6.4, 3.6)) + band(1, 6.8, -1.2, 1.2) + box(3, 3.4, 1.4, 1, 0.5).at(0, 3.6, 6.1) + mirror(drum(1.5, 6.7, 1).turn(z=90).at(0, -1, 1))
    + mirror(box(1.6, 3, 1.6, 0, 0.5).at(6.4, -3, 0)), grain=0.07)

make("SALMON:hat", wear.hat(0, 6.4, 4.6, (6.4, 3.6)) + plate([(-3.6, 5.4), (0, 10), (4.2, 5.2)], 0.9, 1, 0.3, 2).at(0, 0, 0) + mirror(ball(1.6, 2).at(5.4, 1.6, 2.4))
    + mirror(ball(0.8, 4).at(6.6, 1.8, 3)) + band(1, 6.7, -2, 0.9), grain=0.07)

#straw hay bale helmet with a rope band
make("FARM_ARMOR:hat", wear.hat(0, 6.4, 5, (6, 4.6)) + drum(6.7, 1.3, 2).at(0, -0.6) + rod((-6.4, 3.4, 1), (6.4, 3.4, 1), 0.5, 2) + many(rod((x, 5.6, 0), (x + dx, 8.4, 0), 0.45, 3) for x, dx in ((-3.6, -1), (-1, 0.4), (1.8, 1.4), (4, 1.2))) + many(rod((x, 1.8, 6), (x + 0.5, 5.4, 6.2), 0.4, 3) for x in (-5, 4.4)), "e8c640 cloth ribs", "f6e08a cloth", "a8641e leather", "f6e08a cloth", grain=0.08)
#hollowed cactus with a pink flower
make("CACTUS:hat", wear.hat(0, 6.2, 5, (6, 4.6)) + many(rod((x, 6, 0), (x, -4, 0), 0.5, 1).turn(y=a) for x, a in ((-1.6, 0), (1.6, 0))) + ball(2.2, 3).at(-2.2, 5, 2.6) + ball(0.9, 2).at(-2.2, 5.2, 4.6) + many(ball(0.5, 2).at(x, y, z) for x, y, z in ((-5, 1, 2.5), (5.2, 0, 2), (-3, 4, 4.5), (4, 3, 4), (-5.6, -3, 1), (5.6, -3.4, 1))), "3fa43a leather ribs", "8fd05a cloth", "f4f0d8 bone", "f07ab8 cloth", marks="@4,4\nk\n@12,5\nk\n@3,9\nk\n@11,9\nk\n@7,11\nk", grain=0.07)

make("LAPIS_ARMOR:hat", wear.hat(5, 6.2, 5, (6, 4.6)) + collar(6, -0.8, 6.4, 1.3) + box(1.6, 5, 1, 6, 0.4).at(0, 3.6, 5.6) + many(ball(0.8, 8).at(x, -2.1, 6.2) for x in (-1.5, 1.5)) + ball(1, 6).at(0, 6.4, 0), "2440c8 cloth quilt", "e8c048 metal", "1a2470 leather", "6fe0ff gem")
make("EMERALD_ARMOR:hat", wear.hat(5, 6.2, 5, (6.4, 4.4)) + collar(6, -0.6) + gem(1.7, 2.2, 6, 8).at(0, 3.4, 6.1).size(1, 1, 0.5) + ball(1, 6).at(0, 6.6, 0), "18b84c gem", "f0c040 metal", "0c5a2c leather", "7dffa0 gem")
make("GLACITE:hat", wear.hat(5, 6.2, 5, (6.4, 4.4)) + many(rod((x, 4.4, 2), (x * 1.2, 8.2, 2), 0.7, 7, 0.1) for x in (-2.6, 0, 2.6)) + collar(6, -0.8, 6.4, 1), "5ad8f0 gem", "2a8ab0 leather", "ffffff glow", "b8f0ff gem")
make("HEAVY:hat", wear.hat(5, 6.2, 5, (6.4, 2.2)) + collar(6, -0.5, 6.4, 1.4) + box(1.3, 3, 1, 7).at(0, 4.8, 6), "8a8d92 metal", "e9ebee metal", "c83c34 metal", "3a3c44 leather")


def torso(m, belt=None, neck=2.4, **k):
    out = wear.chest(m, neck=neck, **k)
    if belt is not None:
        out = out + box(9.6, 1.4, 5.6, belt, 0.4).at(0, -4.4)
    return out


make("ARMOR_OF_MAGMA:chest", torso(0, 1) + box(9.8, 1, 5.5, 1, 0.3).at(0, 2.4) + box(9.8, 1, 5.5, 2, 0.3).at(0, -1) + ball(1.9, 3).at(0, 0.6, 2.4)
    + mirror(ball(3.2, 0).size(1.05, 0.5, 1).at(4.9, 5) + box(1.2, 4, 1.2, 1, 0.3).turn(z=20).at(3.2, 1.2, 2.5)), marks="@3,6\n.dd\n@10,9\nd\n@4,10\nd\n", grain=0.07)

make("ARMOR_OF_MAGMA:legs", wear.legs(0) + box(11, 1.2, 5.4, 1, 0.4).at(0, 6.6) + mirror(drum(2.9, 1.4, 1).at(3.3, -5.6)) + mirror(ball(1.6, 2).size(1, 1.2, 0.7).at(3.3, -0.4, 2.2))
    + mirror(box(1, 3, 1, 3, 0.2).turn(z=15).at(3.8, 3.2, 2.4)), grain=0.07)

make("ZOMBIE_COMMANDER:legs", wear.legs(5, 2.7, 2.15, 9.5) + belt(6, 7) + cuffs(6) + stripe(8) + knees(6, 1.4), "e8dfc8 cloth", "2a1a1c leather", "f0c344 metal", "c01430 cloth")
