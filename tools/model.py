#items made of 3d shapes. every file in models/ calls make for its items, see models/readme.txt
import importlib.util
from pathlib import Path
import art
import things
import wear
from forms import *

HERE = Path(__file__).parent
MADE = {}


class Model:
    def __init__(self, form, colors, marks, hold, frames, light):
        self.form, self.colors, self.marks, self.hold, self.more, self.light = form, [c.split() for c in colors], marks, hold, frames, light

    def frames(self, worn=()):
        #worn is the colors of the armor set, they come first
        colors = [list(c) for c in worn] + self.colors
        out = {"": self.picture(colors, self.form, self.marks)}
        for name, (form, marks) in self.more.items():
            out[name] = self.picture(colors, form, marks)
        return out

    def picture(self, colors, form, marks):
        cells = render(form, [c[1] for c in colors], **self.light)
        _, _, drawings, motifs = art.sections([line.rstrip() for line in marks.split("\n") if line.strip()])[0]
        for x, y, rows in drawings:
            cells.draw(rows, x or 0, y or 0)
        return things.decorate(cells.image([art.ramp(*c[:2]) for c in colors]), motifs)


def make(names, form, *colors, marks="", hold=None, frames={}, **light):
    for name in names.split():
        if name in MADE:
            raise ValueError(name + " is made twice")
        MADE[name] = Model(form, colors, marks, hold, frames, light)


def load(only=None):
    for path in sorted((HERE / "models").glob("*.py")):
        if only is not None and path.stem not in only:
            continue
        spec = importlib.util.spec_from_file_location("models_" + path.stem, path)
        spec.loader.exec_module(importlib.util.module_from_spec(spec))
    return MADE
