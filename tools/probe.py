#writes the stacks the client test puts on screen, same json shape the saved menus use
import json
import blocks
import items

#the sets somebody wears in the pictures, a few of every kind
WORN = """BLAZE SUPERIOR_DRAGON HOLLOW DUECES_BUILDER_CLAY ETALPTSEHC_NORI STONE NETHERITE
ANTI_BITE_SCARF ANTI_BITE_SCARF_2 ARMOR_OF_THE_RESISTANCE YOUNG_DRAGON OLD_DRAGON UNSTABLE_DRAGON WISE_DRAGON
SHADOW_ASSASSIN POWER_WITHER WISE_WITHER TANK_WITHER SPEED_WITHER END LAPIS_ARMOR
GOLEM_ARMOR HARDENED_DIAMOND MINER_OUTFIT SORROW DIVAN MELON FERMENTO
CRIMSON AURORA TERROR FERVOR PROTECTOR_DRAGON FINAL_DESTINATION PERFECT_12
CROPIE SQUASH MAGMA_LORD THUNDER ARMOR_OF_YOG HEAT GLOSSY_MINERAL
INFERNAL_CRIMSON INFERNAL_AURORA INFERNAL_TERROR INFERNAL_FERVOR INFERNAL_HOLLOW STRONG_DRAGON ZOMBIE_SOLDIER
ARACHNE GREAT_SPOOK CROWN_OF_GREED CRYPT_WITHERLORD CELESTE MINOS_HUNTER HEAVY DIAMOND_HUNTER FAIRY GOLD_HUNTER ZOMBIE_LORD GLACITE
EMPEROR NECROMANCER_LORD GHAST_HEAD STARRED_REAPER REAPER ELEANOR_CAP BURNING_AURORA HOT_AURORA FIERY_AURORA FLAMING ELEGANT_TUXEDO CHEAP_TUXEDO HELIX_ARMOR DIVER
BONZO_MASK SPIRIT_MASK PIG_MASK WITCH_MASK TIKI_MASK CREEPER_HAT SQUID_HAT CRYSTALLIZED_HEART
PRECURSOR_EYE FROGGLES KRAMPUS WARDEN MENDER_CROWN VOODOO FLEX
DIAMOND_NECRON_HEAD SUNFLOWER_HEAD MEGA_LUCK PARTY_HAT_CRAB PARTY_HAT_CRAB_AQUA PARTY_HAT_SLOTH_HAPPY SKELETON_HAT""".split()
MATERIAL = {"GOLD": "golden", "IRON": "iron", "DIAMOND": "diamond", "CHAINMAIL": "chainmail"}
HAND = {"hand": "iron_sword", "bow": "bow", "rod": "fishing_rod", None: "paper"}
#names of buttons in the menus, with the plain icon hypixel gives them
BUTTONS = {"Your Skills": "diamond_sword", "Collections": "painting", "Recipe Book": "book", "Trades": "emerald", "Quests & Chapters": "writable_book", "Calendar and Events": "clock", "Storage": "ender_chest",
    "Pets": "bone", "Settings": "redstone_torch", "Fast Travel": "player_head", "Profile Management": "name_tag", "Booster Cookie": "cookie", "Mining XI": "stone_pickaxe", "Farming Collections": "golden_hoe",
    "Combat Recipes": "stone_sword", "Sort": "hopper", "Search": "oak_sign", "Go Back": "arrow", "Close": "barrier", "Next Page": "arrow", "Auction House": "golden_horse_armor", "Deposit Coins": "chest", "Not A Button": "stone"}


#the 3d ones, and whats new since the last round
BLOCKS = [name for name in blocks.load() if name.isupper()]
NEW = [name.split(" ")[0].strip("[]\n") for file in ("discs", "leftovers") for name in open("tools/items/%s.txt" % file, encoding="utf8") if name.startswith("[") and name.strip("[]\n").isupper()][:54]


def stack(item, data, extra={}):
    return {"id": "minecraft:" + item, "count": 1, "components": {"minecraft:custom_data": data, **extra}}


def tags(id):
    #a party hat has its color or mood in a tag of its own
    for hat, looks in items.PARTY.items():
        if id.startswith(hat + "_") and id[len(hat) + 1:] in looks:
            return {"id": hat, "party_hat_emoji" if "SLOTH" in hat else "party_hat_color": id[len(hat) + 1:].lower()}
    return {"id": id}


def spread(found, count):
    return [found[i * len(found) // count] for i in range(min(count, len(found)))]


def write(path, found, loose, books, shards, runes):
    groups = items.armorSets(found)
    armor = {}
    for name in sorted(groups):
        for piece in groups[name]:
            dye = {"minecraft:dyed_color": piece["color"][0] << 16 | piece["color"][1] << 8 | piece["color"][2]} if piece["color"] else {}
            kind = items.pieceOf(piece)
            armor.setdefault(name, {})[kind] = stack("player_head" if "SKULL" in piece["material"] else "%s_%s" % (MATERIAL.get(piece["material"].split("_")[0], "leather"), kind), tags(piece["id"]), dye)
    effects = ["speed", "strength", "mana", "critical", "haste", "archery", "experience", "adrenaline", "stun"]
    out = {
        "armor": [armor[name][kind] for name in spread([n for n in armor if len(armor[n]) == 4], 13) for kind in items.PIECES],
        "heads": [armor[name]["helmet"] for name in spread([n for n in armor if armor[n].get("helmet", {}).get("id") == "minecraft:player_head"], 54)],
        "gear": [stack(HAND[loose[key].hold], {"id": key}) for key in spread(sorted(loose), 54)],
        "books": [stack("enchanted_book", {"id": "ENCHANTED_BOOK", "enchantments": {key: 5}}) for key in spread(sorted(books), 27)]
            + [stack("potion", {"id": "POTION", "potion": name, "potion_level": level, "splash": level == 4}) for level in (1, 4, 5) for name in effects],
        "shards": [stack("player_head", {"id": "ATTRIBUTE_SHARD", "attributes": {key: 1}}) for key in spread(sorted(shards), 54)],
        "runes": [stack("player_head", {"id": "RUNE", "runes": {key.upper(): 1}}) for key in spread(sorted(runes), 54)],
        "blocks": [stack("player_head", {"id": key}) for key in spread(BLOCKS, 54)],
        "more_blocks": [stack("player_head", {"id": key}) for key in BLOCKS if key not in spread(BLOCKS, 54)],
        "new": [stack("player_head", {"id": key}) for key in NEW],
        "buttons": [{"id": "minecraft:" + icon, "count": 1, "components": {"minecraft:custom_name": {"text": name, "italic": False}}} for name, icon in BUTTONS.items()]
            + [stack("nether_star", {"id": "SKYBLOCK_MENU"})],
        "worn": [list(armor[name].values()) for name in WORN],
    }
    with open(path, "w", newline="\n") as file:
        json.dump(out, file, indent=1)
