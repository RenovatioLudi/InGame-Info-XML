# Changelog

## 0.1.4
- Added the `{biomeprecipitation}` tag from GTNH 2.9.3. The English, Japanese and Chinese templates use it, so the
  weather line now says there is no precipitation in the Nether and in other mods' dry biomes. Templates you haven't
  changed are updated on the next start.
- As in GTNH, a template put in `config/` itself under the name set in the options moves into the template folder at
  start, over the one there.
- As in GTNH, `{mouseoveruniquename}` is empty while you look at a player or at the Ender Dragon.

## 0.1.3
- The scoreboard, the action bar and titles now draw over the text where they meet it, as GTNH draws its scoreboard
  and action bar.

## 0.1.2
- Fixed a crash at startup on NeoForge 26.4.0.6-beta and newer, which renamed NeoForge's HUD classes. The 26.4
  NeoForge jar now works on builds from both before and after the rename.
- Fixed the whole HUD disappearing on 26.x after turning on hitboxes (F3+B), chunk borders (F3+G) or any other F3 line
  set to always show.
- Fixed item icons showing over the chat on 1.20.1 and on Fabric 1.21.1.
- Fixed a crash from a very long line, for example a long file read by {file}.
- Each jar now asks for its exact Minecraft version, so other versions refuse it with a message instead of crashing.
- Fixed a crash on Windows from a template name with a character that file names cannot have there, such as `?` or a
  trailing space.
- With replaceDebug on, F3 lines set to always show stay on screen while F3 is closed (26.x).
- With replaceDebug on, only the F3 text is replaced now. The frame time and ping graphs show as they do in GTNH,
  and so does the profiler pie chart on 26.x.
- Saturation, Instant Health and Instant Damage draw no potion icon, as in GTNH.
- The Simplified Chinese template now names your biome correctly. It was still matching 1.7.10's biome numbers. An
  unedited copy from an earlier version is updated when the game starts.
- A letter saved in another encoding, such as an accented one typed in an ANSI editor, no longer resets your settings
  when it is in the settings file, and no longer blanks a line read with {file}.
- On 1.20.1, moving between servers behind a proxy no longer keeps the last server's seed and rain time.
- With replaceDebug on, Forge 1.20.1 no longer hides the demo timer and other mods' corner text while F3 is closed.
- A `.txt` template with a very long run of text now fails to load with a message instead of crashing the game, and
  `/igi save` to `.json` no longer fails on very large whole numbers.

## 0.1.1
- With Xaero's Minimap installed, the map is moved to the top right once, where GTNH has its map, so it no longer
  covers the text. If you move it back to the top left, the text starts to the right of it, level with the top of the map
  (a boss bar pushes the text back down to GTNH's height).
- A layout you have set up is left alone. The map is only moved if it, the text and the template are all as they came,
  and only a template that comes with the mod, at the default top-left offsets, steps aside. Without Xaero's Minimap the
  text is where GTNH puts it.

## 0.1.0
- First version, ported from GTNH's InGame Info XML 2.9.8: the text HUD and its templates, the tags, the `/igi` commands,
  the tag list and config screens, and the toggle key.
