# Balance in FTB Continuum 2: a proposal (2026-12-20)

Nothing here is decided and no number has been changed. Every option is Symo's pick.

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
pack as shipped. `/continuum2 era` with an item in the hand says what the pack makes of it.

### What the pack does

- **Three eras, each a set of dimensions**: prehistoric (`ftb:prehistoric`, the overworld),
  modern (`ftb:modern`, the Nether, the End, the Lost City and others), future
  (`ftb:future_hub`, the team bases, AE2's spatial storage and others).
- **A player does not walk between eras.** A dimension change that crosses eras is cancelled
  unless the pack's own time travel granted it ("The way closes. Nothing but a shell crosses
  between eras."); the player has a body, a "shell", in each era, so nothing in a pocket
  crosses. Creative and spectator pass.
- **An item has an era**: the lowest era whose tag it carries (`ftb:prehistoric`,
  `ftb:modern`, `ftb:future`), and an item with none of them is of the era the config names,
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

## 7. His picks

(empty until he answers)
