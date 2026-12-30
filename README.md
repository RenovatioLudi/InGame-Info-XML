# InGame Info XML

[![CurseForge downloads](https://cf.way2muchnoise.eu/1896245.svg)](https://www.curseforge.com/minecraft/mc-mods/ingame-info-xml-modern)

A port of InGame Info XML (tag `2.9.10`), a text HUD built from a template file, for Minecraft 1.20.1
(Forge, Fabric) and 1.21.1, 26.1.2, 26.2, 26.3 and 26.4 (NeoForge, Fabric). Not affiliated with the GTNH team.

## What it does
A file in `config/ingameinfoxml/` describes the HUD, written in XML, JSON or the mod's text syntax. Its lines can sit at
nine places on the screen and can show plain text, tags such as `{x}`, `{biome}` or `{seed}`, maths, conditions and item
icons. On first start the folder gets the original 1.7.10 templates, adapted to modern items and biomes, in eleven languages.

## Using it
- Commands: `/igi reload`, `load <file>`, `save <file>`, `enable`, `disable`, `taglist` and `config`.
- The key that shows and hides the HUD is under Controls > InGame Info XML and has no default. If there is a second
  template, `InGameInfo2.xml`, the key cycles through hidden, the first one and the second one.
- Options are in `config/ingameinfoxml.cfg` and in the config screen (`/igi config`, or the Config button in the mod
  list; on Fabric that needs Mod Menu).

The mod works when only the client has it. On a server, the `{seed}`, `{nextrain}`, `{exhaustion}` and `{slimes}` tags
also need the server to have it. Without it the first three read 0, `?` and 0.00, and `{slimes}` is true only in swamps.

## Coming from 1.7.10
Copy `config/InGameInfoXML.cfg` and the `config/InGameInfoXML/` folder into the new instance's `config/` before the
first start. The mod reads them while there is nothing under the lowercase names, and your templates and options carry on
as they were.

- Old item names with damage values, such as `minecraft:skull` with 4, become the items they turned into.
- The modded icons in the original templates become the vanilla ones the templates shipped here use.
- Some biomes have new names since 1.7.10, so a condition that compares `{biome}` with an old name needs the new one.
- The original Chinese template picks biome names by 1.7.10's biome numbers, so its biome line is wrong here. Put the mod's
  own `InGameInfo_zh_CN.xml` (in the jar under `assets/ingameinfoxml/templates/`) over your copy.

## Differences from the 1.7.10 InGame Info XML
- There are no tags for Thaumcraft, Blood Magic, Simply Jetpacks, TerraFirmaCraft or GregTech.
- Items no longer have metadata. An old item name still uses it to pick the item; on a current name an icon ignores it.
  The numeric id tags give the current registry's numbers.
- The font is each version's own. A few punctuation marks differ in width from 1.7.10's.
- Screen backgrounds and buttons use each version's own art.
- With Xaero's Minimap installed, InGame Info moves the map to the top right the first time, where the 1.7.10 setup has its map. It
  does this only if the map and the top-left text are still where they started and the template is one that comes with
  the mod, and never a second time.
- If you put the map back in the top-left corner, the top-left text starts to the right of it, level with the top of the
  map, or at the original's height while a boss bar is up. Once you edit the template or change the top-left offsets, the text
  stays where you put it.
- `{potioneffect0}` and the other potion tags numbered 0 give the first active effect, so the default HUD shows it. In
  the original these tags do not exist: the default HUD leaves the first effect out and shows a stray `0` in the bottom right
  corner.
- An icon moves along when the text before it on its line gets longer or shorter. In the original it stays where it first
  appeared, and longer text can run over it.

## Building
`tools/build.sh all` builds every version, and `tools/build.sh 26.2` builds one. The jars to test land in `dist/dev/`.

## Credits and license
Ported from [GTNewHorizons/InGame-Info-XML](https://github.com/GTNewHorizons/InGame-Info-XML), originally by Lunatrius
(MIT). The templates under `assets/ingameinfoxml/templates/` come from the GT New Horizons modpack and are CC BY-NC-SA 4.0.
Everything else is MIT, see `LICENSE`.
