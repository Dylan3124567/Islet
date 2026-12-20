#a burning set has a few pictures that play one after the other, the flames climb and the last picture runs into the first
import math
import art

FRAMES = 8


def frame(img, number):
    part = number / FRAMES * 2 * math.pi
    out = img.copy()
    for y in range(img.height):
        for x in range(img.width):
            color = img.getpixel((x, y))
            l, c, h = art.oklch("%02x%02x%02x" % color[:3])
            #only the fire moves, not a belt or a buckle
            if not color[3] or c < 0.05 or 130 < h < 330:
                continue
            heat = 0.07 * math.sin(part + y * 1.1 + x * 1.7) + 0.05 * math.sin(2 * part + y * 1.9 - x * 0.8)
            h = (h + 60) % 360 - 60
            h += heat * (180 if h < 75 else 60)
            out.putpixel((x, y), art.rgb(min(0.98, max(0.3, l + heat)), c * (1 - max(0, heat)), h) + (color[3],))
    return out
