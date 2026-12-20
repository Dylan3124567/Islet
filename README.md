# Islet

Makes Hypixel SkyBlock feel like a real mod instead of a chest full of glass panes.

- SkyBlock items are in JEI, with their recipe, shop, forge, trade and drop pages
- items and armor that Hypixel hasn't drawn get their own textures, and so do the helmets that are just player heads. Crowns, horns and skirts are real 3D parts
- shops, the auction house, the bazaar, the bank, crafting, pets and the other menus are real screens
- the inventory has a 3x3 crafting grid, your equipment, sacks and buttons to almost every menu
- NPCs talk in a dialogue box, and level ups, drops and other game messages pop up instead of filling the chat
- invites, friend requests and trades are cards with buttons, so you don't have to open the chat to accept
- a chat for your co-op that doesn't go through Hypixel, with pictures and a translator
- a quest log, markers and a compass show where to go
- a guide book with every item, where to get it and what to do next
- everything is translated to Portuguese, Spanish, Macedonian and Russian, it follows the language of your game

It only does something on SkyBlock. Everywhere else the game is vanilla.

![menus](pictures/menus.png)
![runes and blocks](pictures/items.png)
![guide](pictures/guide.png)

## Install
Put the jar from [releases](https://github.com/Dylan3124567/Islet/releases/latest) in your `mods` folder, with Fabric API. Add JEI if you want the recipes.

Needs Minecraft 26.3, Fabric and Java 25. It doesn't need any other SkyBlock mod.

Islet updates itself. It looks at the releases here when the game starts, and a new version is used the next time you start it. You can turn that off under Updates in the settings.

## Use
- `/islet` opens the settings, every part can be turned off
- `/islet hud` moves the HUD around
- `/islet quests` and `/islet guide` open the quest log and the guide
- `/islet dump` starts or stops saving the menus you open to `islet/menus`, for fixing a layout
- `/islet chat` opens the co-op chat. One of you makes it, the others join with the code
- J and K accept and deny the newest card. The other keys have no buttons set, pick them in Controls under Islet
- hold Show Original Menu to see a menu the way Hypixel sends it

Some SkyBlock mods change the same screens. If two HUDs or inventories overlap, turn it off in one of them.

One key press or click sends one command or click to the server at most. Nothing is automatic.

The co-op chat sends its messages and pictures encrypted through [ntfy.sh](https://ntfy.sh). Messages in another language go to [MyMemory](https://mymemory.translated.net) to be translated, without names. Both can be changed in the settings.

Translate on this computer, also in the settings, does it inside the game instead. It's off at first because it wants a decent PC and about 110 MB of memory. The language file isn't part of the mod, the game downloads the one it needs from the releases here (about 70 MB) and removes it when you turn it off. So far there's Portuguese to English and English to Portuguese, other languages still go to MyMemory.

The item list is downloaded the first time you start the game, so the first start needs internet.

## Build
`gradlew build`, the jar ends up in `build/libs`.

## Credits
- item and recipe data: [NotEnoughUpdates item repo](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO), MIT
- quest and guide facts: [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki), in our own words. The NPC lines the translation looks up were read there too
- ideas, and the wording of the chat messages Hypixel sends: [Skyblocker](https://github.com/SkyblockerMod/Skyblocker) and [SkyHanni](https://github.com/hannibal002/SkyHanni). No code was copied from them
- language files for the translator: [Argos Translate](https://github.com/argosopentech/argos-translate), the same ones [LibreTranslate](https://github.com/LibreTranslate/LibreTranslate) uses, with our own list of chat faces and slang added (`tools/chat`). They're made from [OPUS-MT](https://github.com/Helsinki-NLP/Opus-MT) by Jörg Tiedemann and Santhosh Thottingal, CC-BY 4.0

Not made by or connected to Hypixel.

Licence: LGPL-3.0-or-later
