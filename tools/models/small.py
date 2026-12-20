#keys, rings, stones and tools
from model import *


def key(bow, teeth, spin=40, big=1.18, cut=-7.5):
    #bow at the top left, shaft to the bottom right
    shaft = rod((0, 2.5, 0), (0, cut, 0), 0.95, 0)
    out = bow.at(0, 5.2) + shaft
    for w, y in teeth:
        out = out + box(w, 1.5, 1.7, 0, 0.3).at(w / 2 + 0.6, y)
    return (out).turn(z=spin).size(big).at(0.8, 0.2)


def loop(r=3.1, m=0):
    return ring(r, 1.05, m).turn(x=90)




def rock(r=6, sq=(1.1, 0.8, 0.9), seed=2, much=0.9, grain=2.2):
    return ball(r, 0).size(*sq).rough(much, grain, seed)


make("DARK_PEBBLE", rock(6.4, (1.15, 0.75, 0.9), 7, 0.4, 3).turn(x=18, z=-12), "505060 metal", "706080 metal", grain=0.1)
make("POLISHED_PEBBLE", rock(6.2, (1.1, 0.75, 0.9), 3, 0.25, 3).turn(x=18, z=-12), "b8bcc8 metal", "8890a0 metal", grain=0.05)


def handle(a=-8, b=5.5, r=0.9, m=2, cap=True):
    out = rod((0, a, 0), (0, b, 0), r, m)
    return out + ball(r + 0.35, 1).at(0, a - 0.3) if cap else out


def tool(parts, spin=-45):
    return parts.turn(z=spin).size(1.1).at(0.3, 0.3)


def hammer(big):
    head = box(8.4 * big, 4.8 * big, 3.8, 0, 0.8).at(0, 4.4) + box(1.3, 5.2 * big, 4.1, 1, 0.3).at(4.4 * big, 4.4) + box(1.3, 5.2 * big, 4.1, 1, 0.3).at(-4.4 * big, 4.4)
    return tool(handle(-8, 4, 0.9, 2) + head)




def wrench():
    head = (ring(3.1, 1.5, 0).turn(x=90) - box(2.6, 3.4, 5, 0).at(0, 3.4)).at(0, 6.4)
    return tool(handle(-8, 4, 1.05, 1) + head)


def shovel():
    head = (box(6.4, 7.6, 1.6, 0, 0.9) + box(6.4, 1.2, 2.2, 1, 0.5).at(0, 3.4)).at(0, 4.2)
    return tool(rod((0, -4, 0), (0, 1, 0), 0.8, 1) + head + ring(1.5, 0.6, 1).turn(x=90).at(0, -6.4).size(1, 1, 1))


make("PLASTIC_SHOVEL", shovel(), "f0c030 cloth", "e84a3a cloth", hold="hand", lift=0.06)


def staff(top, y=3.5, m=0):
    wand = rod((0, -7.4, 0), (0, y, 0), 0.9, m) + ball(1.2, 1).at(0, -7.6)
    return (wand + top.at(0, y + 2.2)).turn(z=-45).size(1.1).at(-0.9, -1.0)


def cage(m, r=3.2):
    return ring(r, 0.5, m).turn(x=90) + ring(r, 0.5, m).turn(z=90) + ring(r, 0.5, m)


