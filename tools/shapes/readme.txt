how the maps work

0 to 5 is the first material from its outline to its shine, a to f the second, g to l the third, m to r the fourth, s to x the fifth
A B C D E is a material with the shade worked out: on an empty spot it gets a bevel, on something thats already there it only changes the material
+ and - make whats there one step lighter or darker, _ rubs it out, . leaves it alone
X is a dark hole, W white, K black, ~ glass

[name] starts a block, [name < other] starts with everything the other one has, ; starts a comment
A=ff8800 metal scale gives a material its colour, what its made of and a pattern, both lists are in art.py
@x,y puts the lines below it on top of the picture at that spot
chests, legs, boots and hats have the 16x16 item picture first and how its worn after :worn
worn chests have a row for every pixel row of the body: front, back, outside of the arm, front of the arm
worn legs: outside, front, inside and back of a leg, then :belt with front and back of the hips, lined up with the bottom
worn boots: outside, front, inside, back, lined up with the sole
worn hats: side (back to front), front, back, then :top
:icon hat in a set is a whole item picture for that piece, the marks are only worn then. the light on a player is LIGHT in armor.py

items, icons and sprites
: starts a new part. :hand :rod and :bow say how its held, :pulling_0 or :cast are extra frames that start from the first picture
&skull 4,4 A=ff0000 puts a picture out of motifs.txt on top, flip turns it around, flat leaves out the dark edge
names in small letters in items/ are only there to start from, a * in a name makes one for every rarity in rarity.txt
[talk/box:6] in sprites.txt is cut in nine with a border of 6
