# Actual Generators in FTB Continuum 2: run guide

For FTB Continuum 2 **1.2.0** (Minecraft 1.21.1, NeoForge 21.1.268) and Actual Generators
**0.1.0**. The pack does not ship the mod; this is how to add it to a server made from the
server pack, to every player's client, and to a single-player instance, and how to see that
it took.

Why each setting is what it is: `design/continuum-2-balance.md`. What was run against the
pack and what was not: section 11 here and `knowledge/pack-compat-run.md`.

## 1. What you add

Two files. Nothing of the pack is edited or replaced.

| File | Where it comes from | Where it goes | Who needs it |
|---|---|---|---|
| `actualgenerators-1.21.1-0.1.0.jar` | `build/libs/` of this repository after `./gradlew build` | the `mods` folder | the server AND every player |
| `actualgenerators.js` | `pack/continuum-2/kubejs/server_scripts/` of this repository | `kubejs/server_scripts/` | the server only (single player: your own instance) |

The jar is the mod. The script is the pack's settings for it: the Annihilation Furnace burns
no obsidian, and the Unbound Link Card cannot be crafted (section 6).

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
4. Copy `actualgenerators.js` into the server folder's `kubejs/server_scripts` folder.
   Expected: it sits beside the pack's own folders there (`recipes`, `tags`, `systems` ...).
   Its name clashes with none of the pack's files.
5. Start the server the way you always do (the server pack's start script, or your panel).
   Expected: it starts as before and ends on a line like `Done (63.2s)! For help, type "help"`.
6. Look at what the start wrote:
   - `config/actualgenerators-server.toml` now exists in the server folder. It holds every
     balance number of the mod; the server sends it to each player who joins. You do not
     need to change anything in it.
   - `logs/kubejs/server.log` has no line with `actualgenerators.js` and `Error` in it.
   - `logs/latest.log` has no line `Couldn't load tag actualgenerators:annihilation_refused`.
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
3. Copy `actualgenerators.js` into the instance folder's `kubejs/server_scripts` folder.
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
5. **The era of our items.** Hold any item of the mod and run `/continuum2 era`.
   Expected: it names the item's era, and for an item of the mod that is the Future
   (section 8 says what that means). The command is the pack's own; it was read off the
   pack's mod, not run.
6. **The script itself**, after any change to it: `/reload`, then check 2 again.

## 6. What the script does, and how to change it

`actualgenerators.js` has two parts. Edit it with any text editor; after a change run
`/reload` in game or restart the server.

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

**Eras for the mod's items.** The pack reads an item's era from the item tags
`ftb:era/prehistoric`, `ftb:era/modern` and `ftb:era/future`; an item in none of them is of
the Future. Putting an item of the mod into an earlier era is one more line in the script,
inside `ServerEvents.tags('item', ...)`:

```js
event.add('ftb:era/modern', ['actualgenerators:logic_pad', 'actualgenerators:linking_tool'])
```

Which machine belongs to which era is a design of its own; nothing is tagged today.

## 8. What is different in this pack

Read off the pack's files as installed (1.2.0) and off its mods.

- **Everything of the mod is of the Future era.** Making, placing and using it is not
  stopped in any era. What the pack does stop for a Future item in the Prehistoric and the
  Modern era: an AE2 network there neither takes nor gives it, the Time Vault refuses it,
  and a quest does not hand it out. A full hatch, a Flux Coupler holding a crystal and a
  filter with entries count as containers and enter no vault in any era.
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
- **The mod is taken out**: copy the world first. Remove the jar AND the script (the script
  names an item of the mod; without the mod that line is an unknown id). Every block and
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
| A machine stands still | Its window and Jade say the one thing it waits for |
| A number in the config looks old | An existing `actualgenerators-server.toml` keeps its values when the mod's defaults change; delete a line (or the file) and the next start writes the default |

## 11. What was checked, and what was not

Checked: every gametest of the mod (610) on a server among about 290 of the pack's server
mods at the pack's versions, five runs, no crash; the ten tests red there are the pack's own
rules at work or the test rig's (`knowledge/pack-compat-run.md`). The script was loaded by
the pack's KubeJS in that server, and the tests that burn obsidian and craft the card went
red for it.

Not checked: the mod in the real pack with the pack's own scripts and configs loaded; a game
client of the pack (its 39 client-only mods against the mod's windows and renderers, and the
recipe viewer hiding the card); the commands of section 5 typed in a game; the server pack
itself (its folders are taken to be the instance's); a Logic Pad network set up by one
player's bodies in two eras; the pack's quests. The first launch is that test: if it fails,
section 10.
