how the 3d items work

every file in here does "from model import *" and calls make once per item:
make("MYSTERIOUS_MEAT", ball(5).rough(0.5, 2).melt(rod((2, 2, 0), (5, 5, 0), 1.2), 1.5) + ball(1.1, 1).at(6.4, 5.4), "c85a48 leather", "e8dcc0 bone")
the picture goes from -8 to 8, x right, y up, z to you. light comes from the top left
the colors are the materials 0, 1, 2... of the shapes: hex and cloth leather metal gem glow fur or bone
for armor the name is SET:hat SET:chest SET:legs or SET:boots, 0 to 4 are the colors A to E of the set in sets/, your own come after them from 5

shapes, m is the material
ball(r, m) box(x, y, z, m, round) drum(r, high, m, r2, round) ring(r, thick, m) rod(a, b, r, m, r2) tube(points, r, m, r2)
plate(corners, deep, m, round, edge) a flat shape, edge makes it thin at the rim like a blade or a leaf
lathe(corners, m) the right half of a bottle turned around, gem(r, tall, sides, m, cut) cut stone, star(points, r, r2) corners for plate
wear.chest sleeves skirt legs boots hat, bodies to build armor on, see wear.py
INSIDE as a material is a dark hole

what you can do with them
a + b together, a - b cuts b out, a & b only where both are, a.melt(b, k) soft seam, many(list) adds a whole list
.at(x, y, z) .turn(x, y, z) in degrees .size(s) or .size(x, y, z) .both() mirrors it to the other side
.rough(much, grain, seed) makes it lumpy, .paint(m, lambda x, y, z: y > 2) another material in one spot
drum and ring stand straight, .turn(x=40) tips them towards you so you see the top

make(names, form, colors..., marks, hold, frames, grain, seed, lift, fit)
marks are pixels on top, the same letters as in shapes/readme.txt: "@4,3\n.5\n+-" puts rows at 4,3 and &skull 4,4 a motif
hold is hand rod or bow, frames is {"pulling_0": (form, marks)} for the other pictures of a bow or rod
grain is how uneven the surface is (0.05), lift makes everything lighter, fit=15.5 moves it to the middle and makes it 15.5 pixels big

python tools/look.py out.png <items, sets or a file in here> shows the old one next to the new one
