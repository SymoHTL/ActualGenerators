# Balance in FTB Continuum 2: a proposal (2026-12-20)

Decided on 2026-12-20: section 7. No number of the mod was changed. Section 8 is the pack as
installed, read after his picks; where it says otherwise than a section before it, it is right.

He stopped playing the pack on 2026-12-23 ("dont worry about continuum anymore we stopped playing").
The files named here under `pack/continuum-2/` and the three build checks on them left the repo on
2026-12-24 on his pick "Remove them (Recommended)"; the last commit with them is 32338e0
(`git show 32338e0:pack/continuum-2/RUN_GUIDE.md`). The jar's branch `continuum/fixes` stays.

## 1. What he said (2026-12-20, verbatim)

"ok the pack i am going to play TOMORROW is FTB continuum 2, we will not be able to add it
officially sadly but i still want to add my mod since i find it awesome, so after doing
everything else on your todo you will prepare / check if my mod works greatly with the modpack
then at the end you will propose balance changes based on the modpack (especially for the
annhilation furnance since there is probably an easy way to get infinite obsidian)"

## 2. What the figures stand on

**Read off the jars** the compat run resolves (FTB's public manifest, pack 136, version 1.2.0,
the mods' own default recipes and default configs, by `javap` and by reading their recipe
JSON). **Not read: the pack's KubeJS scripts, configs and datapacks.** An expert pack removes
and rewrites recipes, so every "the pack can" below means "the mod as shipped can"; whether
Continuum 2 leaves it in is open until its files are read. Where a line is from memory and not
from a jar it says so.

## 3. The pack's power, in FE

Modern Industrialization counts in EU; its default is 10 FE an EU (`forgeEnergyPerEu`).

| What | Figure in the jar | In FE a tick |
|---|---|---|
| Oritech basic / bio / lava / fuel generator | 32 / 64 / 64 / 256 | the same |
| MI steam turbine LV / MV / HV | 32 / 128 / 512 EU/t | 320 / 1,280 / 5,120 |
| MI diesel generator LV / MV / HV | 64 / 256 / 1,024 EU/t | 640 / 2,560 / 10,240 |
| MI cable LV / MV / HV / EV | 32 / 128 / 1,024 / 8,192 EU/t | 320 / 1,280 / 10,240 / 81,920 |
| MI large steam turbine, large diesel generator | 16,384 EU/t | 163,840 |
| MI plasma turbine (fusion) | 1,048,576 EU/t | 10,485,760 |

Ours, from the `[balance]` rows: early generators 32 to 400, the Combustor 1,250 (3,750
fitted), the Geothermal Tap 833 to 67,500, the Tesla Array 56,000 to 3,408,000 in clear
weather and twenty times that in its storm, the Annihilation Furnace below. Draconic
Evolution's and NuclearCraft's reactors reach millions a tick (memory, not read).

So our ladder sits in the pack's decades from the bottom to the Tesla Array: the tap's largest
plate is under MI's large turbine, the largest array in clear weather is a third of a plasma
turbine. The one machine out of line is the furnace.

**FE does not run MI's machines unless the pack says so**: `bidirectionalEnergyCompat` is off
in MI's defaults (its comment: "We recommend leaving this to false unless the other mods have
been balanced accordingly"). EU comes out of MI as FE, FE does not go in. Whether Continuum 2
switched it on is in its config, not read. Oritech, Mekanism, AE2, NuclearCraft, Draconic
Evolution, Create Additions and the rest take our FE (the compat table's rows).

## 4. The Annihilation Furnace

What it pays today: a block's hardness times `energyPerHardness` (12,500), no less than
`minEnergyPerBlock` (6,250) and no more than `maxEnergyPerBlock` (500,000), at Corium heat and a
full load; lava heat pays four tenths. The smallest box (3x7x3) burns 10 blocks a second, the
largest (7x15x7) 650.

| Block | Hardness | FE a block today |
|---|---|---|
| stone | 1.5 | 18,750 |
| cobblestone | 2 | 25,000 |
| deepslate, end stone | 3 | 37,500 |
| iron block | 5 | 62,500 |
| ancient debris | 30 | 375,000 |
| obsidian, crying obsidian, netherite block | 50 | 500,000 (the cap) |

### Where obsidian and lava come from (the mods' default recipes)

- **Oritech's cooler**: a bucket of lava gives 2 obsidian in 200 ticks.
- Industrial Foregoing's stonework: 1,000 mB of lava, 1 obsidian. MI's vacuum freezer: a
  bucket, 1 obsidian, 2 EU/t for 2,400 ticks. Create: a magma block washed gives obsidian.
  PneumaticCraft and NuclearCraft make it too.
- **Lava without end**: Create's hose pulley counts lava as bottomless
  (`create:bottomless/allow` holds lava; the pool size it needs is memory), NuclearCraft has a
  lava collector, XyCraft makes lava.
- **Actually Additions' Lava Factory makes a lava block for 150,000 FE**, a figure in its code,
  not its config.

### What that is worth

| | FE |
|---|---|
| A bucket of lava in Oritech's own lava generator (64 FE/t, 1,200 ticks) | 76,800 |
| The same bucket as 2 obsidian in our furnace | 1,000,000 |
| The Lava Factory's price for that bucket | 150,000 |

Two things follow. A bucket of lava is worth thirteen times as much through our furnace as
through the pack's own lava generator. And the Lava Factory, a cooler and the furnace are a
loop that pays 850,000 FE a bucket out of nothing: 150,000 in, 1,000,000 out. The loop pays as
long as an obsidian is worth more than 75,000 FE.

Obsidian is not the only free block. Cobblestone is free in every tech pack (Create's drills
on a generator, Industrial Foregoing's stonework for nothing) and pays 25,000 FE a block, a
third of what Oritech gives for a whole bucket of lava. Ten cobblestone a second into the
smallest furnace is 12,500 FE/t, more than MI's HV diesel generator.

The top end is held by throughput, not by the price: 16,250,000 FE/t on obsidian takes 650
obsidian a second, which is 325 buckets of lava a second and thousands of coolers at their
base speed.

### Options

FE a tick at Corium heat and a full load; "loop" is the Lava Factory's bucket through a cooler.

| | An obsidian | A cobblestone | A lava bucket as obsidian | Loop, a bucket | Smallest, cobble / obsidian | Largest, cobble / obsidian |
|---|---|---|---|---|---|---|
| Today | 500,000 | 25,000 | 1,000,000 | +850,000 | 12,500 / 250,000 | 812,500 / 16,250,000 |
| A. Cap only: `maxEnergyPerBlock` 50,000 | 50,000 | 25,000 | 100,000 | -50,000 | 12,500 / 25,000 | 812,500 / 1,625,000 |
| **B. A tenth of everything**: `energyPerHardness` 1,250, `minEnergyPerBlock` 625, `maxEnergyPerBlock` 50,000 | 50,000 | 2,500 | 100,000 | -50,000 | 1,250 / 25,000 | 81,250 / 1,625,000 |
| C. Obsidian and crying obsidian refused (tag `actualgenerators:annihilation_refused`) | 0 | 25,000 | 0 | none | 12,500 / none | 812,500 / none |
| D. Leave it | as today | | | | | |

- **A** closes the loop and puts a lava bucket a little over Oritech's 76,800. It leaves free
  cobblestone at 25,000 a block, and every block of hardness 4 and up pays the same 50,000.
- **B** is the agent's recommendation for this pack: a tenth of the whole scale. A lava bucket
  is worth 100,000 FE through a tier-4 multiblock on Corium against 76,800 in a one-block
  generator; free cobblestone into the smallest box is 1,250 FE/t, an MV generator's worth; the
  largest box on obsidian is 1.6M FE/t, between MI's large turbine and its plasma turbine and
  under the Tesla Array, which costs a tier more. On his ladder that moves the furnace from
  "250k at 3x7x3, 16M at 7x15x7" to 25k and 1.6M: one decade down, both still in the bands the
  ladder names for late and endgame.
- **C** is data only (a KubeJS tag line or a datapack in the instance). It takes obsidian out
  and leaves cobblestone, and the next free hard block takes obsidian's place.
- A cap between A's and today's keeps the loop: at 100,000 an obsidian the loop still pays
  50,000 a bucket.

### How a pick reaches the game

- **In his instance, no new jar**: the three keys stand under `[annihilation_furnace]` in
  `config/actualgenerators-server.toml` (the instance's config folder; on a dedicated server
  the server's, which it sends to the clients). The file is written on the first launch with
  the mod in. This is what fits "tomorrow".
- **As the mod's defaults**: a new jar. A default never reaches a toml that already exists.
  Standalone, with nothing that makes obsidian for free, today's numbers are his ladder's; a
  change of the defaults is a call about every pack, not this one.

## 5. What else the pack changes about the mod

Each of these is a finding with what could be done; none is done.

1. **Our steel is everybody's steel.** Our Crude Blast Furnace makes steel out of two iron dust
   and a calcite blend with no power, and the ingot is in `c:ingots/steel` beside MI's,
   Mekanism's, Oritech's and TFMG's. Every recipe of the pack that takes the tag takes ours: if
   Continuum 2 gates steel behind MI's blast furnace, ours is a way round it. The other way
   round, the pack's steel makes our Machine Casing, so our machines open when the pack's steel
   does. A KubeJS line removing our `blast_smelting/steel_ingot` recipe would close the way
   round; the pack's scripts say whether steel is gated at all.
2. **Everything of ours is craftable from the first day**: our recipes take vanilla items and
   `c:` tags, and nothing of the pack's stages them (section 6: the pack's eras gate carrying
   and storing, not crafting). Logic Pads are wireless item, fluid and
   energy transport with no cable, and our generators give FE before MI's first turbine. For a
   private add-on that may be what he wants; gating is a KubeJS file for his instance, written
   after the pack's scripts are read.
3. **Our ores may not be in the ground.** They are laid in `#minecraft:is_overworld` biomes.
   The pack carries FTB Team Bases, Lost Cities and FTB Unearthed; what the world is made of is
   in its files. Every material of ours has another mod's item in its tag (lead, nickel,
   silver, tungsten, aluminium, salt, silicon, constantan, steel: the `tag` rows of the compat
   table), so the mod is buildable without our ores. Calcite dust is ours alone; it is hammered
   out of the game's calcite and only the Crude Blast Furnace's steel needs it.
4. **The Geothermal Tap** measures depth from the dimension's own floor
   (`level.getMinBuildHeight()`), so it works in a team-base dimension as in the overworld.
5. **The Tesla Array** pays for weather only where the dimension has weather; its own storm
   (cloud seeding) works anywhere. Its 68M FE/t in a storm is six times MI's plasma turbine for
   as long as the storm lasts: on his ladder as "endgame", and the one figure of ours above
   anything read off the pack's jars.
6. **MI and our FE**: section 3. If he wants our generators to run MI, that is MI's switch in
   the pack's config, and MI's own warning about balance applies to exactly our furnace.

## 6. The pack's eras, and what they do to the mod

Read off the pack's companion mod (`ftbcontinuum2companion`, data namespace `continuum2`) with
`javap` and out of its data files: the jar's DEFAULTS. The pack's own config and its item tags
are in its files, which are not read yet, so every "by default" below may be otherwise in the
pack as shipped (read since: section 8). `/continuum2 era` with an item in the hand says what
the pack makes of it.

### What the pack does

- **Three eras, each a set of dimensions**: prehistoric (`ftb:prehistoric`, the overworld),
  modern (`ftb:modern`, the Nether, the End, the Lost City and others), future
  (`ftb:future_hub`, the team bases, AE2's spatial storage and others).
- **A player does not walk between eras.** A dimension change that crosses eras is cancelled
  unless the pack's own time travel granted it ("The way closes. Nothing but a shell crosses
  between eras."); the player has a body, a "shell", in each era, so nothing in a pocket
  crosses. Creative and spectator pass.
- **An item has an era**: the lowest era whose tag it carries (in the pack as installed
  `ftb:era/prehistoric`, `ftb:era/modern`, `ftb:era/future`), and an item with none of them is of the era the config names,
  **by default the future**. An item that holds items, a fluid or an entity in its components
  is a "container" and crosses nothing.
- **The Time Vault** is the pack's way to send things across: it takes an item only in an era
  at or after the item's own ("%s has not been invented yet in this era."), never a container.
- **Every way round it that the pack knows is shut by a mixin**: AE2's network storage (an
  insert or an extract of an item later than the era of whoever acts moves nothing), Refined
  Storage, RFTools Storage and Builder, Modular Routers, PneumaticCraft's Aerial Interface,
  Advanced Peripherals, Just Dire Things, Tempad, Mekanism's frequencies, Integrated Dynamics,
  quest rewards. Wireless ENERGY (Flux Networks, Excessive Utilities' wireless FE, Irregular
  Implements' spectre coils, NauTec) is allowed from an era on, by default **modern**.
- Crafting is not asked: nothing in the jar stops an item of a later era from being made.

### What that means for the mod

1. **Logic Pads are the one wireless network the pack does not know.** A network whose Energy
   Injector holds the Unbound Link Card reaches every dimension, so it carries items, fluids
   and energy from one era into another, past the Time Vault and past every gate above. The
   card costs a nether star, four ender eyes, two shulker shells and two Link Range Upgrades,
   the first three found in the modern era's dimensions;
   the pads, the Linking Tool and the injector are craftable in the first era. Whether a
   player's body in another era can put a pad on the network (it owns the network if the shell
   is the same player) is NOT tested; by the code a pad joins a network its player may use,
   wherever the pad stands, once the reach covers it.
2. **Pads move energy without a cable from the first era**, where the pack allows wireless
   energy from the modern era on. Inside one era that is a convenience, not a way round a
   gate: the energy still has to be made there.
3. **Nothing of ours carries an era tag, so by default everything of ours is of the future.**
   What follows, by default: an AE2 network in the prehistoric or the modern era takes none of
   our items and gives none (the pads against AE2 work there for the pack's own tagged items
   only), a Time Vault there refuses them, and a quest cannot hand them out there. Making and
   using them is not stopped anywhere. A full hatch, a Flux Coupler holding a crystal and a
   filter with entries are containers and enter no vault.
4. **The whole-pack gametest run shows the gate**: its level is the overworld, the
   prehistoric era, and nothing is tagged without the pack's files, so the five AE2 tests are
   red there (192 cobblestone left lying in the interface, no crafting job finishing). The
   pack's gate working, not a fault of the pads. With the pack's tags the same rigs would move
   what the era allows.

### Options (nothing is done; each is his call)

- **P1. Leave it.** He plays his own instance and decides for himself what to carry across.
  Nothing changes.
- **P2. No Unbound Link Card in this pack**: a KubeJS line in his instance removing the
  recipe (`event.remove({ output: 'actualgenerators:unbound_link_card' })`). A network then
  stays in one dimension, so in one era; the pads keep every other use. No new jar. On a
  server with others this is the one that keeps the pack's gate whole. (My recommendation, if
  he wants the pack as its makers meant it.)
- **P3. A config switch in the mod** (`links.unboundCard = false`: the card is still an item,
  a network takes none). A new key and a new jar; worth it only if other packs will want it.
- **P4. Tag our items into eras** (a datapack or KubeJS file in his instance: which of ours is
  prehistoric, modern, future), so AE2 and the Time Vault treat them like the pack's own. This
  is a design of its own (which machine belongs to which era) and wants the pack's files
  first.

### Two smaller findings of the same run

- **The End has the overworld's weather in this pack.** Among the pack's mods the End's
  dimension type has skylight, and the Tesla Array pays the world's rain (x2) and storm (x20)
  wherever the dimension has skylight (`TeslaArrayBlockEntity`, `hasSkyLight`). The mod is
  VanillaBackport: it brings the End's sky flashes of 1.21.9 and sets skylight on the End's
  dimension type in a mixin (`end_flashes/DimensionTypeMixin`). Options: leave it; or pay the
  world's weather only where the biome at the array has rain (that would also end the bonus
  in a desert). Not changed.
- **Industrial Foregoing's cobblestone costs nothing** (its stonework recipe needs lava and
  water and uses neither), so the Annihilation Furnace's cheapest fuel is free and endless in
  this pack: 25,000 FE a block today, 2,500 under option B of section 4.

## 7. His picks (2026-12-20, verbatim)

Asked with the question tool, four questions.

1. **The furnace**: "C, but that has to be achieveable through a config / kubejs very easily".
   Obsidian and crying obsidian are refused through the block tag
   `actualgenerators:annihilation_refused`, which the mod has had all along
   (`ModTags.Blocks.ANNIHILATION_REFUSED`: shulker boxes by default, a block in it is worth
   nothing and the hatch's own pull leaves it lying). So the pick is one KubeJS tag line in the
   pack and NO new jar. The question's option text said C "needs a code change and a new jar":
   that was wrong, and this note's own line ("C is data only") was right. The mod's default tag
   is not changed. The furnace's three numbers are not changed (he picked C, not A or B), so
   cobblestone still pays 25,000 FE a block.
2. **The Unbound Link Card**: "Remove its recipe (Recommended)" (P2). One KubeJS line, and the
   card is hidden from the recipe viewer through the pack's own item tag
   `c:hidden_from_recipe_viewers`. A card already made still works.
3. **The pack's files**: "i downloaded it through Curseforge, for all the stull i will have to
   apply to the server pack i want a VERY detailed README/RUN_GUIDE". The installed instance
   was read (section 8), and the guide is `pack/continuum-2/RUN_GUIDE.md` with the script
   beside it, `pack/continuum-2/kubejs/server_scripts/actualgenerators.js`.
4. **Pull requests 4 and 5**: "Merge both (Recommended)".

Not asked and left as they are, his to change: the End's weather (section 6), no item of ours
tagged into an earlier era (P4), the cobblestone figure.

### The script, seen working

The whole-server-set run with the script in the test server's `kubejs/server_scripts` (about
290 of the pack's mods, the pack's KubeJS 2101.7.2): KubeJS loaded it without an error line,
the tag loaded whole (the two `#chipped:` references resolved), and exactly three tests went
red beside the ten that are red in every such run, each with its own message:
`onlyBlocksBurnAndTheirHardnessIsTheirMass` ("Expected obsidian at hardness fifty is capped at
the ceiling to be 500000, but was 0"), `annihilationFurnaceObsidianRate`
("annihilation_obsidian should be making power bare, read 0.0 FE/t") and
`everythingTheModAddsCanBeMade` ("a survival player cannot get
[actualgenerators:unbound_link_card (no recipe makes it and nothing in the ground drops
it)]"). Not seen: the recipe viewer hiding the card (no client), and the script beside the
pack's own scripts (the test server has the pack's mods, not its `kubejs` folder).

## 8. The pack as installed (1.2.0, read 2026-12-20 after his picks)

Read off the instance's files (`config/`, `kubejs/`, `datapacks/ftb.zip`); nothing was run
from it. Where a section above says "by default" or "open until its files are read", this is
the answer.

- **The era tags are `ftb:era/prehistoric`, `ftb:era/modern` and `ftb:era/future`**: item
  tags in `datapacks/ftb.zip`, plain lists of ids (19,050 / 10,313 / 449). Nothing of ours is
  in one, and `untagged_item_era = "future"` (`config/ftbcontinuum2companion-server.toml`),
  so **everything of ours is a Future-era item**: AE2 and the Time Vault in the first two
  eras take none of it. The AE2 gate and every other gate of section 6 is on,
  `wireless_energy_min_era = "modern"`, `cross_era_guard = true`.
- **The eras' dimensions**: `ftb:prehistoric` (its own biomes and terrain), `ftb:modern` (the
  overworld's biomes and terrain), `ftb:future_hub`, `ftb:edge_of_time`. The game's own
  overworld is a place players are sent out of, not an era.
- **Our ores are in the Modern era's ground and not in the Prehistoric one's**: they are laid
  in `#minecraft:is_overworld` biomes, which `ftb:modern` uses. That fits the pack, whose
  lead, nickel, silver, tungsten and aluminium ingots are Modern-era items too, and every
  recipe of ours takes the `c:` tag. Section 5, finding 3: answered.
- **Steel is a Prehistoric item in the pack** (`ftbmaterials:steel_ingot`, MI's and TFMG's),
  so our Crude Blast Furnace is no way round a gate. Section 5, finding 1: nothing to do.
- **What of ours waits for the Modern era by its recipe**: the Enchantment Combustor (nether
  bricks), the Photovore (glowstone), the Tesla Array (dragon's breath, a nether star) and
  the Unbound Link Card (removed). Everything else is made of Prehistoric vanilla items and
  `c:` tags; what those tags hold in the first era decides the rest (constantan, for the
  better coil, is Modern).
- **The loop of section 4 is a Modern-era loop**: obsidian is a Prehistoric item; crying
  obsidian, the Lava Factory, Oritech's cooler and Industrial Foregoing's stonework are
  Modern. The Lava Factory keeps a recipe in the pack (rewritten,
  `ftb:actuallyadditions/lava_factory_controller_lv`). Nether portals do not open in the pack.
- **MI takes no FE**: `bidirectionalEnergyCompat = false` in the pack's own
  `config/modern_industrialization-startup.toml`, as section 3 read off the jar.
- **KubeJS** `2101.7.2-build.381`. The pack hides items with the item tag
  `c:hidden_from_recipe_viewers` and rewrites recipes in `ServerEvents.recipes`; one of its
  lines turns every `minecraft:blast_furnace` in a recipe into a furnace. Its server configs
  are in `config/`, so ours is `config/actualgenerators-server.toml` there too.
- `chipped:obsidian` and `chipped:crying_obsidian` (block tags, 67 blocks each) are obsidian
  cut into other looks at the same hardness: the script refuses them with it. The pack's
  `ftb:compressed_obsidian` is nine obsidian in one block of hardness 50, worth at most what
  one obsidian was, so the loop loses through it and it is not refused.

## 9. The mod's items on the pack's eras (his picks, 2026-12-21)

His question, verbatim: "what are the Era tags? like you presented the stages nicely cant we
map that to what the mods in the pack are already gated to?" He was sent a table of the mod's
stages against the pack's three eras with three picks, and answered: "1 a, 2 a, 3a".

- **1 a**: the Logic Pad, the Linking Tool, the Filter, the Config Card and the Energy
  Injector are Modern, and "the pad's ender pearl becomes an eye of ender so tag and recipe
  agree".
- **2 a**: the Spawner Siphon is Modern, "like every spawner machine in the pack, with one
  Modern ingredient added".
- **3 a**: the Tesla Array is Future: "a Draconium ingot goes on the controller's recipe".

Built as `pack/continuum-2/kubejs/server_scripts/actualgenerators_eras.js`, a second script
beside the first; nothing of it is in the jar. Three lists, every item of ours in exactly one
(gate `checkThePackScriptGivesEveryItemOneEra`):

- **Prehistoric, 24**: what the Crude Blast Furnace and the first machines are made of and
  make (the five dusts, the calcite blend, steel, Refractory Bricks, the furnace, the plain
  and the iron item hatches, the Hammer, the Wrench, the Machine Casing, the magnet), the
  Hydrostatic Generator, the Resonance Crusher, the four upgrades and the iron tier upgrade.
- **Future, 2**: the Tesla Array and the Unbound Link Card.
- **Modern, 117**: everything else.

Three recipes are taken out and written again under `actualgenerators:continuum2/`: four
Logic Pads with an Eye of Ender where the pearl was; the Spawner Siphon with a Blaze Rod in
each top corner; the Tesla Array with a Draconium Ingot in the top right corner (only where
Draconic Evolution's ingot exists; without it the mod's own recipe stays).

**The agent's calls inside his picks, each his to change** (one line of the script each; the
run guide's section 6 says how):

- The five upgrades are Prehistoric. The sentence he was sent said the upgrades go to Modern
  "since they do nothing useful before it"; that was wrong: they fit the Prehistoric crusher
  and generator, and an item of a later era made in the Prehistoric cannot go into the Time
  Vault there.
- The siphon's Modern ingredient is two Blaze Rods (he picked "one Modern ingredient", not
  which).
- One Draconium Ingot on the array, in the top right corner.
- The Unbound Link Card is Future (it has no recipe in the pack; the tag only says where a
  card given by a command may travel).
- Only the pad's recipe changed: the Linking Tool, the Filter, the Config Card and the Energy
  Injector are Modern by tag alone.

Seen working (2026-12-21, the whole server set at the pack's versions with both scripts in,
`knowledge/pack-compat-run.md`): both scripts loaded with 0 errors and 0 warnings, 144 items
put into tags, 3 recipes added and 4 taken out, no tag dropped, and
`everythingTheModAddsCanBeMade` red for the card alone, so the pad, the siphon and the array
are still reached with their new recipes. Not seen: the real pack, where the era tags also
hold every other mod's items; `/continuum2 era` typed with an item of ours in hand; what AE2,
Refined Storage and the Time Vault do with one.

## 10. The pack's materials (his first session, 2026-12-21)

His words, verbatim: "why are the dusts not changed to the ones of the modpack when
availible??"

What happened: the pack unifies materials with FTB Materials 21.1.4 (not Almost Unified). Read
off its classes (`unification/recipe/RecipeTweaker.scanAndMutateJsonObject`, `UnifierDB`): when
recipes load, in every JSON object of every recipe a `"tag"` that is on its list of item tags
becomes `"item"` with the pack's one item, and an `"id"` or `"item"` that is on its list of
items becomes the pack's item. The list is `config/ftbmaterials/unifier-db.json` (633 tags,
803 items) plus the files of `config/ftbmaterials/unifier/`, one a mod. Ours was on neither,
so our recipes TOOK Modern Industrialization's iron dust and steel and MADE our own, which
then went into nothing. Section 8 read the pack's KubeJS and its era tags and did not read
`config/ftbmaterials/`.

Built the same hour, beside the jar and not in it:

- `pack/continuum-2/config/ftbmaterials/unifier/actualgenerators.json`: `"items"`, 42 items
  of ours and the pack's item for each, worked out from the pack's own tag list (every item
  of ours in a tag that list has: 34) and the pack's ore items for lead, nickel, silver and
  bauxite (8); `"ore_blocks"`, those eight blocks, so new chunks lay the pack's ore.
- `pack/continuum-2/kubejs/server_scripts/actualgenerators_unify.js`: hides the 42, one
  recipe each into the pack's item, wolframite ore and Rock Salt into FTB Materials' ore tags.
- `pack/continuum-2/unified-tags.json`, the pack's item for the 34 tags, and the build gate
  `checkThePacksUnifierHasEveryMaterialOfOurs`.

**The agent's calls, each his to change:**

- He said "dusts"; the file covers every material form the pack has an item for (ingots,
  steel, raw ores, metal blocks, Salt, Silicon), since each was broken the same way.
- The eight ore blocks are replaced in the ground in new chunks, as the pack does with every
  other mod's ores. Deleting `"ore_blocks"` keeps ours.
- The one-for-one recipes out of our items into the pack's, for what was made before.
- Wolframite ore and Rock Salt stay ours (the pack's list has no ore block for either).

Not run: neither file has been in a server or a game. A game was running on the PC when they
were written, so the test server was not started beside it.

## 11. The pack's ladder (his first session, 2026-12-21)

His words, verbatim: "we need more fixes, our steel is way easier, the resonance crusher is
also broken (in terms of gating/easy access earlier) and many things more i didnt even see
yet"

Read as a class: everything of ours that makes or does, in the pack, something earlier or
cheaper than the pack's own route to it.

**Section 8 was wrong about steel** ("Steel is a Prehistoric item in the pack ... so our
Crude Blast Furnace is no way round a gate ... nothing to do"). It compared the ERA TAG of
the item and never the ROUTE to it. An era tag gates carrying and storing; only what a recipe
takes gates making.

What the routes are (read off the pack's quests, its KubeJS and Modern Industrialization's
recipes; not played):

| | The pack | Ours, as shipped |
|---|---|---|
| Steel | bronze, a steam boiler, a bronze furnace, a mixer, Fire Clay Bricks, coke, then seven iron dust and coke dust an ingot through the Steam Blast Furnace | two iron dust and a Calcite Blend (coal dust and calcite dust, eight a craft) in a box of bricks, no power |
| A crusher | the Bronze Macerator: an ore gives two raw, a raw one dust and half a second; diamond ore gives two only in the electric one | the Resonance Crusher out of that steel: two dust an ore or a raw (copper three), two diamonds a diamond ore |
| Machines | one hull a voltage: Basic (LV), Advanced (MV), Turbo (HV); tungsten in the Extreme Voltage chapter | every machine out of the Machine Casing, four steel and a Refractory Bricks block for four |
| Dusts and ores in a furnace | removed for every metal (145 lines of the pack's `mi_materials.js`) | twelve smelting and twelve blasting recipes of ours |
| Silicon | Modern Industrialization's Silicon Ingot (the pack's `silicon.js` puts it wherever the gem stood) | our own, out of our Electric Blast Furnace; the materials fix of section 10 turned it into the gem nothing takes |
| The six ores | the pack's own veins, every other mod's ores switched off by a `neoforge:none` file | ours laid in the Modern era's ground beside them |

### His picks (2026-12-21, verbatim; the option's text in brackets)

1. Steel: "No steel from ours" (Our steel recipe out and the Crude Blast Furnace hidden in
   the pack. Steel only from the pack's furnace; our Machine Casing takes that steel.)
2. Machines: "With electricity (Recommended)" (The Machine Casing also takes MI's Basic
   Machine Hull (Modern, LV). Crusher, generators and the pads' injector open where the
   pack's electric machines do; 2 diamonds an ore is then the pack's own electric rate.)
3. Later tiers: "Follow MI's ladder (Recommended)" (Copper Heating Coil takes a Cupronickel
   Coil (our Electric Blast Furnace and plants beside the pack's), Geothermal Casing an
   Advanced Machine Hull (MV), Extreme Temperature Casing a Turbo Machine Hull (HV). Our
   tungsten recipe out: Annihilation Furnace and Tesla Array need the pack's EV tungsten.)
4. Ores: "All six off (Recommended)" (New chunks get none of ours; the six come from the
   pack's own veins. Chunks already generated keep what they have.)

Said to him with the question and taken unless he says otherwise: our furnace recipes for
dusts and ores go out in the pack; our Silicon goes out and our recipes take the pack's
Silicon Ingot; the era lists follow the new gates; the pads, the Hammer and the generators'
figures stay.

### Built, beside the jar and not in it

- `pack/continuum-2/kubejs/server_scripts/actualgenerators_gates.js`: thirty recipes of ours
  taken out (steel, the Crude Blast Furnace, the Calcite Blend, two for tungsten, silicon,
  twelve smelting and twelve blasting), the furnace and the blend hidden, and seven recipes
  written again: the four casings with a part of the pack's ladder each, and the Constantan
  Heating Coil, the Distillation Tray and the Reactor Glass with the pack's Silicon Ingot.
- `pack/continuum-2/datapacks/actualgenerators_no_ores/`: a data pack with one
  `{"type": "neoforge:none"}` file for each of our six biome modifiers.
- `actualgenerators_eras.js`: thirteen items from Prehistoric to Modern (11 / 130 / 2).
- Silicon in the unifier file, the unify script's table and `unified-tags.json`:
  `modern_industrialization:silicon_ingot`, not `ftbmaterials:silicon_gem`.
- The build gate `checkThePackGatesFitTheMod`.

What the casings gate, worked out over our own recipes (32 items): with the Basic Machine
Hull, 18 (the Machine Casing, the Resonance Crusher, the Hydrostatic Generator, the Impact
Dynamo, the Corrosion Cell, the Enchantment Combustor, the Spawner Siphon, the Crystal
Charger, the Energy Injector, the Refinery, the Chemical Reactor, the Distillation Tray, the
Reactor Glass and the five tier upgrades); with the Cupronickel Coil, 3 (both coils and the
Electric Blast Furnace); with the Advanced Machine Hull, 5 (the Geothermal Casing and Tap,
the Photovore, the Surge Bank, the Flux Coupler); with the Turbo Machine Hull, 6 (the Extreme
Temperature Casing, the Annihilation Furnace, the Polymer Decking, the Tesla Coil, the
Capacitance Cage, the Tesla Array).

### The agent's calls, each his to change

- One hull makes FOUR Machine Casings (the mod's count a craft is kept).
- Where the pack's part sits: the hull in the casing's empty top left corner; the Cupronickel
  Coil for the bottom copper of the coil (seven copper left); the Advanced Machine Hull for
  the lower Copper Heating Coil of the Geothermal Casing (one coil left); the Turbo Machine
  Hull for the middle tungsten of the Extreme Temperature Casing (two tungsten left).
- The hatches, the four upgrades, the tier upgrades and the Wrench are Modern by their tag:
  they do nothing without a machine. The hatches, the four upgrades and the Wrench take no
  casing, so nothing stops a player making them earlier.
- The Crude Blast Furnace and the Calcite Blend are hidden, not removed: one that stands
  keeps standing and says "No recipe for this".
- Constantan and aluminium stay in our Electric Blast Furnace, which makes nothing else now.
- OVERTAKEN 2026-12-22 (the addendum below): Calcite Dust stays ours and is made with the Hammer in the Prehistoric. The pack has its
  own (Modern Industrialization's, off a macerator, a quest of its MV chapter) and takes it
  by item, so ours goes into our Refractory Bricks and nowhere of the pack's. Making ours
  into the pack's, as section 10 did for the other dusts, would hand the pack's out early.
- The pads' recipes and every FE figure stay. (OVERTAKEN 2026-12-22: "The Hammer (level
  with Modern Industrialization's Forge Hammer)" stays.)
- The in-game guide still says how the mod's own steel and tungsten are made; only a new jar
  changes a guide page, and a jar is not what this fix is.

### Not run

Nothing of this has been in a server or a game: a game was running on the PC. What holds it
is the build gate (ten mutations, each red with its own message), Node reading the script's
syntax, and the pack's files: the ids of the three hulls, the Cupronickel Coil and the
Silicon Ingot are in Modern Industrialization's jar, the pack's own data pack
(`datapacks/ftb.zip`) switches other mods' ores off with the same file, and that folder is
read by FTB Obsidian (`Obsidian.DATA_PACKS_PATH`, the game directory's `datapacks`, added as
a source of server data packs; read off the class's strings). Whether FTB Materials takes a
unifier line whose target is not its own list's item for that tag is not known.

### 2026-12-22: the crusher's gems and bonus, the Hammer

He asked: "does the resonance cursher have the diamong recepie removed? what all did you
change". It had not: no crushing recipe was touched on 2026-12-21. What the answer flagged:
the option he had picked ("With electricity") said "2 diamonds an ore is then the pack's own
electric rate", and that left out the crusher's bonus for a tuned material (config
`tunedBonusPermille`, 250 as shipped, so about 2.5 an ore) and the raw ores (two dust each
against the pack's macerator's one and a half). Three options were put to him: the gem
recipes out, the bonus to nought, the other yields down to the macerator's.

His words: "remove diamond and emerald and set the bonus to 0, also remove hammer recepies".

Built, beside the jar and not in it:

- `actualgenerators_gates.js` takes out nineteen more recipes (49 in all): the crusher's
  `crushing/diamond_ore` and `crushing/emerald_ore`, the Hammer's sixteen (`hammer/...`) and
  the Hammer's own.
- The bonus is the mod's server config, which no script reaches: one line he changes on the
  server, `tunedBonusPermille = 0` under `[resonance_crusher]` in
  `config/actualgenerators-server.toml` (the run guide, section 2, step 6b).
- The build gate also reads that nothing a removal made is left on show with no recipe.

The agent's calls, each his to change:

- The Hammer's own recipe is out too and the Hammer is hidden in the recipe viewer: with
  its sixteen recipes gone it does nothing. One made before stays.
- Calcite Dust moves from the Prehistoric list to the Modern one: only the crusher makes
  ours now. The first Refractory Bricks take the pack's, through the tag `c:dusts/calcite`
  (Modern Industrialization's Calcite Dust; the pack lays Calcite Ore in its Prehistoric
  lapis veins and its macerator crushes it in two steps at 2 EU a tick; read off
  `kubejs/server_scripts/recipes/mi_materials.js` and `datapacks/ftb.zip`).
- The crusher's other yields stay (two dust an ore or a raw ore, three copper, redstone 8,
  lapis 12, quartz 2, coal 2): he picked the first two options and not the third.

Not run: nothing of this in a server or a game. The gate was red twice by mutation, each
with its own message; Node read both scripts' syntax.
