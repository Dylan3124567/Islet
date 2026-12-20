#blocks and gadgets
import model
from model import *

gold = "f4b42c metal"
iron = "b8c0cc metal"


def make(name, *args, fit=15.8, hold=None, **more):
    model.make(name, *args, fit=fit, hold=hold, **more)


hull = (ball(7, 0).size(1.15, 0.8, 0.6) - box(20, 10, 12, 0).at(0, 5)) - (ball(6, INSIDE).size(1.15, 0.8, 0.5) - box(20, 10, 12, 0).at(0, 6.2)).at(0, 1.2)


make("FESTIVE_FRISBEE", (drum(6.8, 1.8, 0, round=0.7) + drum(4.8, 2.1, 1, round=0.2) + drum(2.6, 2.4, 2, round=0.2) + many(ball(0.6, 3).at(5.8 * np.cos(a), 0.9, 5.8 * np.sin(a)) for a in np.arange(0, 6.2, 0.785))).turn(x=40).turn(z=-18), "2aa84a leather", "f4f0e8 leather", "e8303c leather", "ffd84a metal")
make("RUSTY_SPOON", slant(rod((0, -8.8, 0), (0, 2.4, 0), 0.95, 0) + (ball(3.2, 0).size(0.95, 1.35, 0.6) - ball(2.6, 1).size(0.95, 1.35, 0.6).at(0, 0, 1.6)).at(0, 5.6) + ball(1.3, 0).at(0, -8.8)), "b8683a metal", "8a4426 metal", grain=0.14)
