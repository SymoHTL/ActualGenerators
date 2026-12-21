# Actual Generators in FTB Continuum 2: run guide

For FTB Continuum 2 **1.2.0** (Minecraft 1.21.1, NeoForge 21.1.268) and Actual Generators
**0.1.0**. The pack does not ship the mod; this is how to add it to a server made from the
server pack, to every player's client, and to a single-player instance, and how to see that
it took.

Why each setting is what it is: `design/continuum-2-balance.md`. What was run against the
pack and what was not: section 11 here and `knowledge/pack-compat-run.md`.

## 1. What you add

Five files. Nothing of the pack is edited or replaced.

| File | Where it comes from | Where it goes | Who needs it |
|---|---|---|---|
| `actualgenerators-1.21.1-0.1.0.jar` | `build/libs/` of this repository after `./gradlew build` | the `mods` folder | the server AND every player |
| `actualgenerators.js` | `pack/continuum-2/kubejs/server_scripts/` of this repository | `kubejs/server_scripts/` | the server only (single player: your own instance) |
| `actualgenerators_eras.js` | the same folder | `kubejs/server_scripts/` | the server only (single player: your own instance) |
| `actualgenerators_unify.js` | the same folder | `kubejs/server_scripts/` | the server only (single player: your own instance) |
| `actualgenerators.json` | `pack/continuum-2/config/ftbmaterials/unifier/` of this repository | `config/ftbmaterials/unifier/` | the server only (single player: your own instance) |

**`actualgenerators.json` is not optional.** The pack turns every mod's dusts, ingots, raw
ores and metal blocks into one item each (FTB Materials), and without this file the mod's
Hammer, crusher and furnaces make dust and steel that no recipe takes, the mod's own
included. `actualgenerators_unify.js` goes with it (section 6).

The jar is the mod. The first two scripts are the pack's settings for it (section 6):
`actualgenerators.js`, the Annihilation Furnace burns no obsidian and the Unbound Link Card
cannot be crafted; `actualgenerators_eras.js`, every item of the mod has its era, and three
recipes take an ingredient of that era. Each works without the other.

Everybody uses the **same jar file**. A player with another build of it, or without it, is
refused when joining.

"The server folder" below is the folder of the unpacked server pack: the one that holds
`mods`, `config` and `kubejs` side by side. "The instance folder" is the same thing for a
client: in the CurseForge app, right-click the FTB Continuum 2 profile and choose
**Open Folder**.

## 2. The server

1. Stop the server: type `stop` in its console and wait until the window says the world is
   saved and the process ends. Never copy files into a running server.
2. If the world already exists, copy the world folder (named in `server.properties`,
   `level-name`, usually `world`) somewhere else first. A world that has run with the mod
   loses every block and item of the mod when the jar is taken out again.
3. Copy `actualgenerators-1.21.1-0.1.0.jar` into the server folder's `mods` folder.
   Expected: the file sits beside the pack's own jars (about 300 of them).
4. Copy `actualgenerators.js`, `actualgenerators_eras.js` and `actualgenerators_unify.js`
   into the server folder's `kubejs/server_scripts` folder.
   Expected: they sit beside the pack's own folders there (`recipes`, `tags`, `systems` ...).
   Their names clash with none of the pack's files.
4a. Copy `actualgenerators.json` into the server folder's `config/ftbmaterials/unifier`
   folder.
   Expected: it sits beside the pack's own files there (`mekanism.json`, `oritech.json` ...).
5. Start the server the way you always do (the server pack's start script, or your panel).
   Expected: it starts as before and ends on a line like `Done (63.2s)! For help, type "help"`.
6. Look at what the start wrote:
   - `config/actualgenerators-server.toml` now exists in the server folder. It holds every
     balance number of the mod; the server sends it to each player who joins. You do not
     need to change anything in it.
   - `logs/kubejs/server.log` has no line with `actualgenerators.js` or
     `actualgenerators_eras.js` and `Error` in it, and no line `no such item, left out of its
     era`.
   - `logs/kubejs/server.log` has no line `actualgenerators_unify.js: no such item`.
   - `logs/latest.log` has no line `Couldn't load tag actualgenerators:annihilation_refused`,
     no line `Couldn't load tag ftb:era/`, no line `Couldn't load tag
     c:hidden_from_recipe_viewers` and no line `can't read json file` with
     `actualgenerators.json` in it.
7. Make yourself an operator if you are not one (`op <your name>` in the server console):
   the checks of section 5 use commands.

## 3. Every player's client

1. Close the game.
2. Open the instance folder (CurseForge app: right-click the profile, **Open Folder**).
3. Copy the same `actualgenerators-1.21.1-0.1.0.jar` into its `mods` folder.
4. Start the pack and join the server.
   Expected: you join as before. `config/actualgenerators-client.toml` appears in the
   instance folder (looks only: effects that can be turned down).

A client does not need the script. Recipes and tags come from the server.

If a player is refused with a message about missing or mismatched mods or registries: that
player's jar is missing or is another file than the server's.

## 4. Single player

The instance is its own server.

1. Close the game.
2. Copy the jar into the instance folder's `mods` folder.
3. Copy the three scripts into the instance folder's `kubejs/server_scripts` folder, and
   `actualgenerators.json` into its `config/ftbmaterials/unifier` folder.
4. Start the pack and open (or make) the world.
   Expected: `config/actualgenerators-server.toml` and `config/actualgenerators-client.toml`
   appear in the instance folder.

## 5. See that it took

In game, as an operator (single player: with cheats on).

1. **The mod is there.** Search `@actualgenerators` in the recipe viewer.
   Expected: the mod's items (Logic Pad, Linking Tool, Crude Blast Furnace ...).
2. **The furnace refuses obsidian.** Stand ON a block of obsidian and run
   `/execute if block ~ ~-1 ~ #actualgenerators:annihilation_refused`
   Expected: `Test passed`. On cobblestone the same command says `Test failed`.
   Without the script obsidian says `Test failed` too.
3. **The same in a built furnace** (when you have one): an item input hatch beside a chest
   of obsidian pulls none of it, and obsidian put in by hand is left lying while the status
   line says there is nothing to work on.
4. **No Unbound Link Card.** Search `Unbound Link Card` in the recipe viewer.
   Expected: it is not listed. (With hidden items shown it is there and has no recipe.)
5. **The era of our items.** Hold the item and run `/continuum2 era`.
   Expected: a Hammer is Prehistoric, a Logic Pad is Modern, a Tesla Array is Future
   (section 6 has the whole list). Without `actualgenerators_eras.js` every item of the mod
   says Future. The command is the pack's own; it was read off the pack's mod, not run.
6. **The three recipes.** Look up the Logic Pad, the Spawner Siphon and the Tesla Array in
   the recipe viewer.
   Expected: the pad's recipe has an Eye of Ender in its middle, the siphon's a Blaze Rod in
   each top corner, the array's a Draconium Ingot in its top right corner, and each item has
   that one recipe only.
7. **The pack's materials.** Use the Hammer on raw iron in a crafting grid.
   Expected: Modern Industrialization's Iron Dust, and the Crude Blast Furnace makes its
   Steel Ingot. The mod's own dusts, ingots, raw ores and metal blocks are not listed in the
   recipe viewer. One made before the file went in turns into the pack's in a crafting grid.
8. **A script itself**, after any change to it: `/reload`, then check 2 or 5 again. After a
   change to `actualgenerators.json`: restart the server.

## 6. What the scripts do, and how to change them

Edit them with any text editor; after a change run `/reload` in game or restart the server.

### `actualgenerators.js`

It has two parts.

**The Annihilation Furnace's refusal list.** The furnace is paid by a block's hardness, and
it turns away every block in the block tag `actualgenerators:annihilation_refused`. The mod
itself puts shulker boxes in that tag. The script adds obsidian, crying obsidian and
Chipped's variants of both. Why: in this pack a Lava Factory makes a lava block for
150,000 FE, a cooler makes two obsidian of it, and the furnace paid 500,000 FE for each.

- Refuse another block: add a line with its id to the list `annihilationFurnaceRefuses`,
  for example `'ftb:compressed_obsidian',`. A whole tag of blocks is `'#namespace:tag'`.
- Burn obsidian again: delete its lines from the list.
- **Every id in the list must exist.** With one unknown id in it the game drops the whole
  tag, and the furnace burns everything again, shulker boxes included. `logs/latest.log`
  then says `Couldn't load tag actualgenerators:annihilation_refused`. Check 2 of section 5
  after every change.

**The Unbound Link Card.** A Logic Pad network reaches as far as the Link Range Upgrades in
its Energy Injector say, inside the dimension of its centre. The Unbound Link Card takes
that limit away for every dimension, and in this pack a dimension is an era. The script
removes the card's recipe and hides the card. To have the card back: delete the last two
blocks of the script (`ServerEvents.recipes` and `ServerEvents.tags('item', ...)`).

A card that was made before the script was added keeps working.

### `actualgenerators_eras.js`

**The era of every item.** The pack reads an item's era from the item tags
`ftb:era/prehistoric`, `ftb:era/modern` and `ftb:era/future`; an item in none of them counts
as Future. The tag stops nobody from making or using an item. What the pack does with it: an
AE2 or Refined Storage network and the Time Vault refuse an item in an era earlier than the
item's own, and the Time Vault takes an item only in its own era or a later one. The script
has three lists, and every item of the mod stands in exactly one:

- **Prehistoric** (24): the Crude Blast Furnace, Refractory Bricks, steel, the Machine
  Casing, the Magnet, the Hammer, the Wrench, Calcite Blend and the five dusts of the first
  age (calcite, coal, copper, gold, iron), the plain and the iron item hatches, the
  Resonance Crusher, the Hydrostatic Generator,
  and what those two take: the Energy, Speed, Overclock and Stack Upgrade and the Iron Tier
  Upgrade.
- **Modern** (117): everything else. Either its recipe needs a Modern material (lead,
  nickel, silver, salt, quartz, polymer ...), or it does nothing useful before (the Electric
  Blast Furnace and its coils, the Crystal Charger, the energy, fluid and larger item
  hatches), or it is logistics, which the pack opens in the Modern era: the Logic Pad, the
  Linking Tool, the Filter, the Config Card, the Energy Injector, and the Spawner Siphon like
  every spawner machine of the pack.
- **Future** (2): the Tesla Array, and the Unbound Link Card (which the other script leaves
  without a recipe).

To move an item: cut its line out of one list and paste it into another, then `/reload` and
check 5 of section 5. A line must stay inside one of the three lists.

**An id the game does not know is left out, and the log says so.** With one unknown id in a
tag the game drops the WHOLE tag, and here that would be the pack's own era tag with its
thousands of items. So the script asks the game for every id first; an id it does not know
(a typing mistake, an older jar) is skipped, its item stays Future, and
`logs/kubejs/server.log` has the line `no such item, left out of its era: <id>`.

**Three recipes**, so that what an item is made of is of the item's era. Each is the mod's
own recipe with one ingredient changed or added:

| Item | Era | What changed |
|---|---|---|
| Logic Pad (four a craft) | Modern | an Eye of Ender where the Ender Pearl was |
| Spawner Siphon | Modern | a Blaze Rod in each top corner |
| Tesla Array | Future | a Draconium Ingot (Draconic Evolution) in the top right corner |

To have the mod's own recipe back, delete that item's block in the script, from its `if` to
the closing brace. The Linking Tool, the Filter, the Config Card and the Energy Injector are
Modern by their tag alone: their recipes are the mod's, and nothing stops a player making
them earlier. Only the pad was changed.

### `actualgenerators.json` and `actualgenerators_unify.js`: the pack's materials

FTB Continuum 2 unifies materials with FTB Materials. When recipes load it does two things
to every recipe of every mod: an ingredient that asks for a material by tag (`c:dusts/iron`,
`c:ingots/steel`, `c:raw_materials/lead` ...) is rewritten to take the pack's ONE item for
it, and an item a recipe makes is swapped for the pack's item when the item is on its list.
The list is `config/ftbmaterials/unifier-db.json` plus every file in
`config/ftbmaterials/unifier/`; the pack ships one such file a mod, and
`actualgenerators.json` is ours.

- `"items"`: 42 items of the mod and the pack's item each becomes. The dusts the
  pack has an item for (iron, copper, gold, coal, lead, nickel, silver, tungsten, aluminium), Salt, the
  ingots (steel, lead, nickel, silver, tungsten, aluminium, constantan), the raw ores and
  their blocks, the metal blocks, Silicon, and the ore blocks of lead, nickel, silver and
  bauxite as items. Most become Modern Industrialization's; constantan, raw aluminium, the
  aluminium ore and Silicon become FTB Materials' own. What the mod's recipes MAKE is then
  the pack's item, and so is what its ores drop.
- `"ore_blocks"`: the same eight ore blocks in the ground. In chunks made after the file
  went in, a vein of the mod is laid as the pack's ore block, as the pack does with every
  other mod's ores. Chunks that exist keep the mod's ore blocks; mined, they drop the pack's
  raw ore. **To keep the mod's ore blocks in new chunks, delete the `"ore_blocks"` part.**
- Calcite Dust, wolframite ore and Rock Salt stay the mod's: the pack has no item for the
  first and no ore block for the other two.

To take one item out of the unification, delete its line in BOTH files (the script's table
is the json's `"items"`, line for line) and restart the server.

`actualgenerators_unify.js` does what the json cannot: it hides the 42 replaced items in the
recipe viewer (the pack's tag `c:hidden_from_recipe_viewers`), gives each ONE recipe that
turns it into the pack's item, one for one, for what was made or mined before the file went
in (`actualgenerators:continuum2/unify/...`), and puts wolframite ore and Rock Salt into the
tags the pack's recipes ask for an ore by (`ftbmaterials:ores/tungsten`, `.../salt`). It
leaves out an id the game does not know and says so (`no such item, left as it is`).

## 7. Settings for later (nothing here is switched on)

**The furnace's numbers.** If free cobblestone turns out to be too much power (it pays
25,000 FE a block; Industrial Foregoing makes it for nothing in the Modern era), the three
numbers stand in `config/actualgenerators-server.toml` under `[annihilation_furnace]`:

| Key | As shipped | A tenth of everything |
|---|---|---|
| `energyPerHardness` | 12500 | 1250 |
| `minEnergyPerBlock` | 6250 | 625 |
| `maxEnergyPerBlock` | 500000 | 50000 |

Stop the server, change the numbers, start it. On a server only the server's file counts.
The table of what each setting pays is in `design/continuum-2-balance.md`, section 4.

**Another era for an item of the mod**: section 6, `actualgenerators_eras.js`.

## 8. What is different in this pack

Read off the pack's files as installed (1.2.0) and off its mods.

- **Every item of the mod has an era** by `actualgenerators_eras.js` (section 6); without
  that script everything of the mod is of the Future. Making, placing and using an item is
  not stopped in any era. What the pack does stop for an item in an era before its own: an
  AE2 network there neither takes nor gives it, the Time Vault refuses it, and a quest does
  not hand it out. A full hatch, a Flux Coupler holding a crystal and a filter with entries
  count as containers and enter no vault in any era.
- **Nothing crosses eras in a pocket**, so what you build of the mod in one era stays in
  that era, and with the script a pad network stays in one too.
- **Steel from the first day.** The pack's steel is a Prehistoric material and the mod's
  Crude Blast Furnace makes steel from iron dust and Calcite Blend, so the first machines
  open in the Prehistoric.
- **Lead, nickel, silver, tungsten and aluminium are Modern materials** in the pack, and the
  mod's own ores are laid only in the Modern era's world (it uses the overworld's biomes;
  the Prehistoric world has its own). Every recipe of the mod takes the pack's ingots too
  (`c:` tags), so the mod's ores are never needed.
- **Three machines need a Modern item whatever else you have**: the Photovore (glowstone),
  the Enchantment Combustor (nether bricks) and the Tesla Array (dragon's breath and a
  nether star).
- **Modern Industrialization takes none of the mod's power.** The pack leaves MI's
  `bidirectionalEnergyCompat` off, so MI machines run on MI's own generators only. Mekanism,
  AE2, Oritech, Ender IO and the other FE mods take it.
- **Logic Pads carry energy without a cable in the Prehistoric**, where the pack allows its
  own wireless energy only from the Modern era on. Inside one era that is a convenience: the
  power still has to be made there.
- **A Tesla Array in the End gets rain and storms.** The pack's VanillaBackport gives the
  End a sky, and the array pays the world's weather wherever there is one: twice its rating
  in rain, twenty times in a storm.
- **The pack turns every `minecraft:blast_furnace` in a recipe into a furnace**, in the
  mod's recipes as in everybody's.

## 9. Updates, and taking the mod out

- **The pack is updated** (CurseForge or the server pack): afterwards look whether the jar
  is still in `mods` and the script still in `kubejs/server_scripts`, on the server and on
  every client. Put back what is gone, then run the checks of section 5. A new pack version
  can move items between eras or change recipes the notes of section 8 stand on.
- **The mod is updated**: stop the server, copy the world, replace the jar on the server and
  on every client with the one new file, start. Never two jars of the mod in one `mods`
  folder.
- **The mod is taken out**: copy the world first. Remove the jar AND both scripts
  (`actualgenerators.js` names an item of the mod; without the mod that line is an unknown
  id). Every block and
  item of the mod is gone from the world on the next start, and what stood in them with it.

## 10. When something goes wrong

Send these files, from the side that had the problem (server folder or instance folder):

- `logs/latest.log`
- `logs/kubejs/server.log`
- the newest file in `crash-reports`, if the game crashed
- `config/actualgenerators-server.toml`

| What you see | What it usually is |
|---|---|
| The server does not start after the jar went in | Read the last `ERROR` lines of `logs/latest.log`; take the jar out again to get the server back, and send the log |
| A player cannot join: mods or registries do not match | That player's jar is missing or another file |
| Obsidian still burns | The script is not in `kubejs/server_scripts` of the SERVER, or an id in its list is unknown (`Couldn't load tag` in `logs/latest.log`) |
| The Unbound Link Card can still be crafted | The same script; `/reload` after a change |
| An item of the mod says Future where section 6 says otherwise | `actualgenerators_eras.js` is not in `kubejs/server_scripts` of the SERVER, or its id was left out (`no such item` in `logs/kubejs/server.log`) |
| Items of OTHER mods have lost their era | `logs/latest.log` says `Couldn't load tag ftb:era/...`: take `actualgenerators_eras.js` out, `/reload`, and send both logs |
| The Logic Pad, the Spawner Siphon or the Tesla Array has two recipes, or the old one | An error in `actualgenerators_eras.js` (`logs/kubejs/server.log`); `/reload` after a change |
| The Hammer, the crusher or a furnace gives the mod's OWN dust or steel, and nothing takes it | `actualgenerators.json` is not in `config/ftbmaterials/unifier` of the SERVER, or the server was not restarted after it went in |
| The mod's own dusts and ingots are listed in the recipe viewer | `actualgenerators_unify.js` is not in `kubejs/server_scripts` of the SERVER |
| A machine stands still | Its window and Jade say the one thing it waits for |
| A number in the config looks old | An existing `actualgenerators-server.toml` keeps its values when the mod's defaults change; delete a line (or the file) and the next start writes the default |

## 11. What was checked, and what was not

Checked: every gametest of the mod (648) on a server among about 290 of the pack's server
mods at the pack's versions, no crash; the twelve tests red there are the pack's own rules at
work, the test rig's, or the first script doing its job (`knowledge/pack-compat-run.md`).
Both scripts were loaded by the pack's KubeJS in that server with 0 errors and 0 warnings:
144 items put into tags, three recipes added and four taken out, no tag dropped, and the
tests that burn obsidian and craft the card went red for the first script.

NOT RUN at all: `actualgenerators.json` and `actualgenerators_unify.js`. They were written on
2026-12-21 from FTB Materials' code and the pack's own list, after the first session showed
the mod's dust and steel fitting nothing; the test server above had FTB Materials without the
pack's list, so it unified nothing and its green tests said nothing about this.

Not checked: the mod and the scripts in the real pack with the pack's own scripts, configs
and era tags loaded (in the test server the era tags held the mod's items only, so what the
pack does with an item of each era was not seen); a game
client of the pack (its 39 client-only mods against the mod's windows and renderers, and the
recipe viewer hiding the card); the commands of section 5 typed in a game; the server pack
itself (its folders are taken to be the instance's); a Logic Pad network set up by one
player's bodies in two eras; the pack's quests. The first launch is that test: if it fails,
section 10.
