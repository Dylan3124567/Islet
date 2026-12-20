# draws the rarity backs and bundles the npc sell prices: python tools/hud.py <hyitems.json>
from PIL import Image, ImageDraw
import json
import sys
import drawn

SPRITES = "src/main/resources/assets/islet/textures/gui/sprites/"


def rarity(name, circle):
    # white with a stronger edge, the code tints it. 16x16 so it covers exactly the item
    size = 16
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    big = 8
    mask = Image.new("L", (size * big, size * big), 0)
    draw = ImageDraw.Draw(mask)
    box = [0, 0, size * big - 1, size * big - 1]
    if circle:
        draw.ellipse(box, fill=255)
    else:
        draw.rounded_rectangle(box, radius=3 * big, fill=255)
    mask = mask.resize((size, size), Image.LANCZOS)
    inner = Image.new("L", (size * big, size * big), 0)
    draw = ImageDraw.Draw(inner)
    if circle:
        draw.ellipse([big, big, size * big - 1 - big, size * big - 1 - big], fill=255)
    else:
        draw.rounded_rectangle([big, big, size * big - 1 - big, size * big - 1 - big], radius=2 * big, fill=255)
    inner = inner.resize((size, size), Image.LANCZOS)
    for x in range(size):
        for y in range(size):
            edge = mask.getpixel((x, y))
            body = inner.getpixel((x, y))
            alpha = int(edge * (0.55 + 0.45 * (1 - body / 255)))
            img.putpixel((x, y), (255, 255, 255, alpha))
    img.save(SPRITES + name + ".png")


def sell():
    # the id and what the npc pays, from the hypixel item list
    with open(sys.argv[1], encoding="utf8") as file:
        items = json.load(file)["items"]
    prices = {item["id"]: item["npc_sell_price"] for item in items if item.get("npc_sell_price")}
    with open("src/main/resources/assets/islet/sell_prices.json", "w", newline="\n") as file:
        json.dump(prices, file, separators=(",", ":"))


if __name__ == "__main__":
    rarity("rarity_square", False)
    rarity("rarity_circle", True)
    drawn.copy()
    if len(sys.argv) > 1:
        sell()
