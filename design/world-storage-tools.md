# World machines, storage, tools and armour (2026-12-22)

Symo, 2026-12-22: "idk we need more, maybe chemical support in the pads, generally more complete of a
mod", and through the question tool, for what comes after the Growth Chamber, the Drilling Rig and the
Particle Collider: "World machines", "Storage", "Tools and armour". This note holds the candidates.
Nothing of it is built or registered. His picks here lead to a sheet with looks, names, recipes and
FE for each, and the build comes after his go on that sheet.

None of it goes into FTB Continuum 2 ("no new stuff there only fixes", the same day).

## 1. What holds for all of them

- The chassis every machine has: sides, redstone modes, the Config Card, upgrades where they buy
  something, a reason when it stands still, the numbers in the server config.
- A machine that breaks, places, takes or hurts asks the claim as the player who placed it, block by
  block, as the Photovore does. In a claim that says no it does nothing and says so.
- Nothing scans the world every tick. Each candidate says what wakes it.
- No fake player swings a tool, and no drone flies.

## 2. World machines

One block each, cost tier 1 to 3.

| Candidate | What it does | What only it has | What wakes it | Energy tier |
|---|---|---|---|---|
| **Breaker and placer** | One machine, a button for its mode: breaks what stands before it, places out of its slots, or swaps one for the other in one go. Up to 16 blocks in a line | It learns a block as the Resonance Crusher learns a material: the first of a kind is slow, every one after it fast. Silk Touch or Fortune from a book in its slot, burnt up slowly | A block update in its line | 1 |
| **Arc field** (mobs) | Tesla arcs strike the mobs round it. Drops as if a player killed them, experience as a fluid | An arc jumps on from mob to mob for less each time, so a crowd costs a tenth a head of what one alone does | A mob entering the chunk sections round it | 2 |
| **Pump** | Drinks the pool under it, source by source, and leaves air or stone, your choice | It measures the pool once: one of over 10,000 sources counts as a sea and never goes down | A block update at the pool | 1 |
| **Harvester** | Cuts and replants what is ripe on 9×9, and takes in what lies on the ground there | It never looks at the field: the game tells it when a plant grows | A plant's own growth | 1 |

The item collector of the first list was part of the Harvester and of the Arc field until 2026-12-23
(section 8). If he wants it as a machine of its own it is the smallest of all.

## 3. Storage

Multiblocks, through hatches as everything else, connected walls, the inside visible.

| Candidate | What it holds | What only it has | Cost tier |
|---|---|---|---|
| **Layered tank** | One tank from 3×3×3 to 9×9×9, 64 buckets for each block inside; the fluid stands in it as high as it is full | Several fluids at once, in layers, the light on the heavy one, as oil lies on water. A hatch gives what stands at its own height, so where the hatch sits is the filter | 2 |
| **Crystal vault** (FE) | A room whose inside is filled with Flux Crystals set as blocks: what it holds and how fast it moves it are the crystals'. No loss | It grows crystal by crystal without a new shell, and Lead, Nickel and Lithium may stand beside each other. The Surge Bank stays the fast one that leaks | 3 |
| **Warehouse** (items) | One kind of item for each block inside, 65,536 of it | Nuggets, ingots and blocks of one metal are one number in it, and it hands out whichever is asked for. AE2 and the pads see one store | 3 |

## 4. Tools and armour

Items that run on a Flux Crystal set into them, as the Flux Coupler does: a better crystal is more
range and more speed, and an empty one is swapped by hand or filled by the coupler.

| Candidate | What it does | What only it has |
|---|---|---|
| **Resonant drill** | Pickaxe and shovel in one, 1×1, 3×3 or a vein, chosen in its window | It tunes itself: the more of a stone you have mined, the faster it goes through that stone |
| **Arc saw** | Axe and shears, takes a tree down whole | The arc runs along the wood: the trunk and what hangs on it, never the house beside it |
| **Flux armour** | Four pieces, one crystal in the chestplate for all of them. Hits are paid in FE while there is some | Modules made from what our machines make: steps and speed, no fall damage, night sight, breath under water, and flight at the Particle Collider's end |
| **Coil gun** | A weapon that fires one arc | The arc jumps on to what stands near the target; in a storm of a Tesla Array it costs nothing |

## 5. His picks (2026-12-22, through the question tool)

- World machines: all four, and in his words: "every arere is tied with an upgrade tier, they all have
  configurable ranges (x,y,z), speed is also ties to upgrade/augments, the pumpt however needs to work
  with a 2x2 or 3x1 infinite waterpool too (maybe a setting in the UI (Drain water / Pump)), also the
  harvester should directly replant the stuff it harvested (crops, kinda hard for trees maybe we can
  make it based on the last stem/log?)"
- Storage: all three, and in his words: "for the layered tank i dont like the only extrract at the
  height, every face needs to be able to pull any liquid, hatches should be able to specify which fluids
  they output/insert, crystal vault good idea we need to be careful with balancing tho (i think the
  current crystals also scale too fast/high), warehouse, hmm thats hard, 1 item type per block is kinda
  little but built it like this and i test and see if i like it"
- Tools: "Resonant drill", "Arc saw", "Flux armour", "Coil gun", all four.

What that changes against sections 2 and 3:

- Every world machine has a range of its own in x, y and z, set in its window. The largest area is the
  machine's tier, the speed its upgrades.
- The pump has two settings, "Drain" and "Pump". Pump works on the small endless pool a player digs
  (2×2, 3×1) and leaves it standing; Drain takes the water away.
- The harvester replants what it cut, in the same tick, from what it cut. For a tree: a sapling where
  the lowest log stood.
- The tank's layers are only how it looks. Any hatch and any face gives any fluid; each hatch can be
  set to the fluids it lets in or out.
- The crystals' sizes are looked at again before the vault is built: they go up ten times a rung
  (5M, 50M, 500M), his pick of 2026-12-18, and he now finds that too fast and too high.
- The warehouse is built as section 3 has it, and he tries it.

Next: the sheet, with looks, names, recipes and FE for each.

## 6. The sheet (2026-12-22)

Pictures, each drawn and checked by the script beside it (`--selftest`, one case GREEN and the rest
RED on 2026-12-22):

- `art/mockups/candidates/world_machines.png`, `generate_world_machine_candidates.py` (eight RED)
- `art/mockups/candidates/stores.png`, `generate_storage_candidates.py` (nine RED)
- `art/mockups/candidates/gear.png`, `generate_gear_candidates.py` (nine RED)

"Raw" is a rough count of what one costs in dug-up items, set beside the machines of its cost tier.
"Fitted" is with every upgrade slot full.

### The four world machines

What they share: one block with the chassis of every machine (sides, redstone, Config Card, the four
upgrades and the tier). **The tier sets the largest area and nothing else, the upgrades set the
speed.** The window has a size and an offset for x, y and z, and an eye that draws the box in the
world. The longest edge by tier, none / iron / gold / diamond / netherite / ultimate:

| | Edges |
|---|---|
| Small | 3 / 5 / 7 / 9 / 13 / 17 |
| **Middle** (recommended) | 5 / 9 / 13 / 17 / 25 / 33 |
| Large | 9 / 17 / 25 / 33 / 49 / 65 |

A machine goes through its box a bounded number of blocks a tick and sleeps after a pass that found
nothing, until the game tells it that something in the box changed. It asks the claim as its placer
for every block. What it takes goes into its own slots; with those full it stands still and says so.

| Machine | Names | Recipe | Raw | Cost tier | Energy tier |
|---|---|---|---|---|---|
| breaks and places | Block Shifter / Mason / Fracture Press | Machine Casing, 2 Droppers, 2 Pistons (built: 1 Dropper, section 8) | 55 | 1 | 1 |
| strikes mobs | Arc Field / Arc Pylon / Mob Grounder | Machine Casing, 4 Geothermal Casings, 2 Lightning Rods, 2 Copper Heating Coils (built: 5 and 1, section 8) | 155 | 3 | 2 |
| pump | Pump / Fluid Siphon / Sump Pump | Machine Casing, 2 buckets, 2 copper blocks | 46 | 1 | 1 |
| harvester | Harvester / Field Reaper / Crop Cutter | Machine Casing, 2 iron hoes, 2 hoppers | 42 | 1 | 1 |

| Machine | One operation, bare | What it does | What only it has |
|---|---|---|---|
| breaks and places | 10 ticks, 200 FE a block; 40 ticks, 800 FE for the first of a kind. Fitted about 90 blocks a second for 14,580 FE/t | Break, Place or Swap, a button | It learns a kind of block and keeps it. A Silk Touch or Fortune book in its slot is used up slowly |
| strikes mobs | 20 ticks, 2,000 FE an arc: 10 damage, a jump to the next mob for 80 % of it, 8 mobs at most (Stack: more) | Drops as if its placer had killed them, no swinging and no fake player | Experience comes out as a fluid, Liquid Experience, 20 mB a point (`c:experience`), and a click on its tank drinks it |
| pump | 20 ticks, 400 FE a bucket | **Pump**: takes only from a source that comes back (2×2, 3×1) or from a pool of over 10,000 sources, and leaves it standing. **Drain**: takes the pool away and leaves air, or a block out of its slot | One look decides which of the two pools it stands over |
| harvester | 10 ticks, 200 FE a plant | Cuts what is ripe and sets it again in the same tick out of what it cut | A tree comes down whole and a sapling stands where the lowest log was, four for a 2×2 trunk |

### The three stores

One slider of four stops, 3³ / 5³ / 7³ / 9³, so 1 / 27 / 125 / 343 blocks inside. Build, Resize, the
hologram, the calculator page and connected walls as every other multiblock. Three shapes for all
three: A casing frame with glass faces, B casing with a strip of glass up each side, C casing floor
and crown with glass walls.

- **Any hatch gives any fluid or item, at any height.** Every fluid and item hatch gets one Filter
  slot, for the Filter the pads use; an empty slot lets everything through.
- A store's hatches show the whole store and hold nothing themselves, and its controller is a door
  both ways, so one AE2 Storage Bus or one pad sees all of it.
- Breaking loses nothing: a Crate keeps its items on its item, a crystal its charge, and the tank's
  fluid leaves on the controller's item, as a hatch's does.

| Store | Names | Holds, a block inside | At 3³ / 5³ / 7³ / 9³ | Walls | Cost tier |
|---|---|---|---|---|---|
| tank | Layered Tank / Stratum Tank / Fluid Column | 256 buckets, 8 fluids in all | 256 / 6,912 / 32,000 / 87,808 buckets | Machine Casing, Reactor Glass | 2 |
| FE | Crystal Vault / Flux Vault / Lattice Bank | the Flux Crystal set there | see below | Pressure Casing, Reactor Glass | 3 |
| items | Warehouse / Depot / Bulk Store | a Crate: one kind of item, 65,536 of it | 1 / 27 / 125 / 343 kinds | Polymer Decking, Reactor Glass | 3 |

The tank's figure went up from section 3's 64 buckets: the ultimate fluid hatch alone holds 4,096.
In the warehouse nuggets, ingots and blocks of one metal are one number, and two Crates may hold the
same kind. A Crate shows how full it is in four steps. The vault loses nothing; the Surge Bank stays
the store that is there early.

**The Flux Crystals' sizes** ("we need to be careful with balancing tho (i think the current crystals
also scale too fast/high)"):

| | Lead | Nickel | Lithium | A full 9³ vault of Lithium |
|---|---|---|---|---|
| **A: five times a rung** (recommended) | 2M at 20k/t | 10M at 100k/t | 50M at 500k/t | 17 GFE, 171M FE/t |
| B: four times a rung | 5M at 50k/t | 20M at 200k/t | 80M at 800k/t | 27 GFE, 274M FE/t |
| C: ten times, as today | 5M at 50k/t | 50M at 500k/t | 500M at 5M/t | 171 GFE, 1.7 GFE/t |

The largest Tesla Array makes 3.4M FE/t, 68M in a storm. In A a full vault holds four minutes of a
calm one, in C 42 minutes. In A the Lead crystal stays under the Surge Bank's 4M. A world that has a config
file already keeps its numbers until the lines in it are changed.

### Tools and armour

A Flux Crystal set into each is its battery and its grade: Lead works as iron does, Nickel as
diamond, Lithium as netherite. None of them wears out. Empty, a tool does nothing and says so.

| Item | Names | Costs | What it does |
|---|---|---|---|
| drill | Resonant Drill / Tuning Drill / Core Drill | 200 FE a block | Pickaxe and shovel. 1×1, 3×3 or the vein, set in its window. The more of one stone it has cut, the faster it cuts that one |
| saw | Arc Saw / Arc Cutter / Timber Saw | 200 FE a log | Axe and shears. The whole tree in one cut, never the house beside it |
| gun | Coil Gun / Arc Caster / Gauss Rifle | 2,000 FE a shot, one a second | 8 / 12 / 20 damage by the crystal, then 3 / 5 / 8 jumps for 80 % each, reach 24 / 32 / 48 blocks. Free under a Tesla Array's storm |
| armour | Flux Armour / Arc Suit / Lattice Plate | 5,000 FE a point of damage | Four pieces, one crystal in the chestplate for all. As strong as its crystal, as leather when it is empty |

The armour's modules, one item each: Servo (steps and speed), Damper (falls, 1,000 FE a block), Sight
(night vision, out of a Scintillator Crystal), Breather (under water, out of Reactor Glass) and
Flight (out of Darmstadtium, 500 FE a tick in the air). The others draw about 20 FE a tick while they
work.

### Taken unless he says otherwise

- The arc field strikes hostile mobs only until a button says all; it never strikes a player, a tamed
  animal or one with a name tag.
- The harvester takes in what lies on the ground in its box, and so does the arc field (out again on 2026-12-23, section 8).
- A tool's window opens on a crouched click at nothing, as the Config Card's gestures go.
- Gun and arc field ask the claim and the server's rule for hurting players; the gun hits a player
  only where the server allows it.

## 7. His picks off the sheet (2026-12-22, through the question tool)

| | Pick |
|---|---|
| Names, world machines | "Block Shifter / Arc Pylon / Pump / Harvester" |
| Names, stores | Set B: Stratum Tank / Flux Vault / Depot |
| Names, tools | Set B: Tuning Drill / Arc Cutter / Arc Caster / Arc Suit |
| Block Shifter | 3, blueprint |
| Arc Pylon | 1, small coil |
| Pump | "3 impeller but remove the copper pipe thingy" |
| Harvester | 2, reel |
| Largest area | Middle: 5 / 9 / 13 / 17 / 25 / 33 |
| Shape of the stores | "C but the walls can be casing too (top and bottom have to be casings) hatches only allowed at teh top and the bottom" |
| Flux Crystal as a block | "3 cell rack with connectable textures" |
| Crate | 1, steel box with a window |
| Tuning Drill | 2, tuning fork |
| Arc Cutter | 3, arc in a bow |
| Arc Caster | 1, long, three coils |
| Arc Suit | 2, steel and copper |

**The Flux Crystals.** Of the three sizes on the sheet: "maybe we need more crytal tiers". Asked again:
five tiers, "5, with Silver": Lead / Nickel / Silver / Lithium / Darmstadtium, each made out of two of
the one before, and "4x" a step: 2M / 8M / 32M / 128M / 512M FE, a hundredth of it a tick.

**The Flux Vault.** Of 176 GFE for the largest: "idk 176 GFE is kinda low no?" It is: read off the
pack's own files, one Ultimate Induction Cell holds 1.6 TFE there and Draconic Evolution's core 2.14
TFE at tier 7 and no end at tier 8. Then, of a rack that holds many times its crystal: "hmm lets to 7
TFE but the cost of 1 rack has to include smth that makes sense that the crystal then can store more
energy, however i think so that anybody actually uses this we need like it having to scale
eqponentially the more crystals are in if that makes sense, since the energy is getting denser and
denser it can somehow hold more, because like everybody would chose appliedFlux or draconic evolution
storage over this". So:

- A rack is a block out of 4 crystals of its tier, 4 Polymer and a Capacitance Cage ("Polymer +
  Capacitance Cage"). It holds 40 times one crystal of its tier: 80M / 320M / 1.28G / 5.12G / 20.48G.
- **The whole vault's total doubles with every 50 racks in it** ("Double every 50"): the sum of the
  racks times 2^(racks / 50). With the best racks 1 / 27 / 125 / 343 of them hold 0.02 / 0.8 / 14 /
  816 TFE; 343 Lead racks 3.2 TFE.
- The charge is the controller's and leaves on the controller's item; a rack is a block and carries
  none. A vault made smaller keeps what it holds and takes nothing more until there is room.

**The wrench on our own machines**: "Turn + pick up": a click turns the machine, a crouched click takes
it down into the player's inventory with everything in it. On a hatch the crouched click stays the
toggle. A controller whose multiblock stands is not turned.

**Sounds** (`design/sounds.md`): Laboratory for a multiblock that forms, the Resonance Crusher, the
Particle Collider, the Tesla Array and the Linking Tool; Workshop for the Electric Blast Furnace.

## 8. The four world machines as built (2026-12-23)

Symo on the pylon, 2026-12-23, after the picks: "maybe we make the arc pylon 2 high?" Taken as a yes:
it is two blocks tall, the foot and the ball, one machine and one item. The sheet with the redrawn
pylon went to him the same day with the line that he should say so if something should change.

Symo, 2026-12-23, playing the showroom: "why tf does the harvester collect dropped items?" It was this
note's idea (section 2), not his. Out again, and out of the Arc Pylon with it: neither takes an item
or an orb it did not bring about itself.

Symo, the same day: "why does the arc pylon attrakt mobs?" Nobody had asked for that: the arc was the
placer's stand-in's, who stands at the ball, so whatever an arc did not kill came for it and called its
kind. An arc has no attacker now; the kill still counted as the placer's for drops and experience.
Symo on that, 2026-12-24: "wdym yours? they should count as player kills but not the players kills, it
also needs targeting modes for everything, and just players". A kill is a player's and nobody's now.
His picks for the two new modes, through the question tool the same day: whom it never hits, "Nobody,
me too" (every player in the area, the one who placed it as well; PvP off still means no players);
whether "Everything" spares pets, name-tagged mobs and babies, "No, really everything"; what a killed
player leaves, "On the ground (Recommended)".
My calls in it, his to change: players in creative are spared; a claim that forbids the placer to hurt a
player there is obeyed; an armour stand is no target; the line "PvP is off" when that leaves the mode
"Players only" nobody; the death message, the game's own for lightning with the block's name in it ("... was struck by lightning while
fighting Arc Pylon"); a player who has just joined or come back is left alone for the three seconds in which nothing hurts them; the two buttons' pictures (a skull, a head) and words.
And: "why does the block place/breaker thingy stack items to 72?" A machine's slot holds eight
batches (`slotOperations`), never less than a stack; with Stack Upgrades for nine blocks a batch that is
72. It is every machine's rule since the Resonance Crusher, so that a batch is never cut short by a slot.
Asked whether slots should round up to whole stacks, he picked "Whole stacks": every machine's slot does
now, so those 72 are 128.

What differs from the sheet, all of it his to change:

- **Two recipes, because of the cost ladder.** The Block Shifter takes one Dropper and not two (58
  dug-up items; the Pump and the Harvester 48 each). The Arc Pylon takes five Geothermal Casings
  and one Lightning Rod and not four and two (161): with the sheet's recipe a machine of cost tier 3
  cost less than two and a half times the dearest of tier 2 (`BillTests`).
- The first box, while nobody has set one: the block in front of a Block Shifter, 5×5×5 under a Pump,
  5×3×5 round a Harvester, 5×5×5 round an Arc Pylon. The offset goes as far as the edge does.
- An arc passes walls. A young animal is spared as well. A pylon with a full tank goes on and leaves
  the experience lying as orbs; with full slots it strikes no mob, and players where its button says so. Its
  window says "Output is full" whenever it spares mobs for that ("we need like a text in the UI that it
  complaints about a full inventory", 2026-12-24), so never on "Players only".
  A charged arc with nobody left to strike waits for the next one. At most eight arcs are drawn, five
  times a second at most.
- A Block Shifter leaves alone what holds something (a chest, a machine) and, in Swap, doors and
  whatever else is two blocks tall. What it takes it takes as a netherite pickaxe would.
- A Harvester leaves trees alone that stand on no earth: mangroves on their roots, the huge fungi of
  the Nether on nylium.
- The four hum as every one-block machine does (`MachineBlockEntity.workSound`): none has a clip of its
  own.
- German: Blockversetzer and the other names in `ModGermanLanguageProvider`; the area is "Zone".
- In the showroom they stand in a place of their own (`/showroom go world`), the Pump beside the
  Refinery, whose water it brings (`knowledge/showroom.md`).

## 9. The stores before the build: pictures and open calls (2026-12-23)

Asked for in section 7: the rack as a connected texture, walls of glass and casing mixed, hatches in
floor and crown only. Three sheets, drawn from the textures the blocks would have:

- `art/mockups/candidates/store_blocks.png` and `stores_built.png`, by
  `art/mockups/generate_store_textures.py` (`--selftest`: one GREEN, nineteen RED on 2026-12-23)
- `art/mockups/candidates/store_windows.png`, by `art/mockups/generate_store_windows.py`, which stops
  when a line runs out of its window

His answers, the same day:

| Asked | Pick |
|---|---|
| How the glass looks | "1: steel frame" |
| Its name | "Structural Glass"; told that Mekanism has a block of that name: "Flux Glass" |
| What Build lays for walls | "Whatever I carry": glass first, casing where the glass runs out |
| The racks' name, per metal | "no its 1 rack type no?", then: "One Flux Rack, 4 cells" |

Reactor Glass was not to be the glass of the stores: he had picked it "not see through". (He made it see-through on
2026-12-23; the stores keep the Flux Glass he picked.)

**One Flux Rack** and not five. It is made empty, out of 4 Polymer and a Capacitance Cage, and has four
cells. A crystal goes in with a click or at the crafting table (a rack and up to four crystals), metals
may be mixed, each cell shows its own. A cell holds ten times its crystal, so four of a kind are the 40
times of section 7. The vault doubles with every 200 crystals in it, which is every 50 full racks: an
empty cell adds nothing. The drawn sheets still show five racks.

Taken unless he says otherwise:

- **Glass**: eight Glass round one Machine Casing give eight. It joins its own kind only, so its frame
  goes round the whole window; casing beside it runs on.
- **Racks and Crates** join their own kind too. The cells of a rack are dark while it is loose and lit
  in a vault that stands.
- **What is in a crystal** set into a rack goes over to the vault when it stands, as far as there is
  room.
- **The controller** stands in the front wall, one block above the floor (overruled the same day, section 10), and is a door both ways for
  pipes, pads and AE2. No other controller has doors; the stores are the exception.
- **A Crate alone** works as a drawer: a click with items puts them in, an empty hand takes a stack,
  pipes and pads reach it. In a Depot only the Depot's doors do.
- **Depot**: ingot, block and nugget of one metal are one number shown as three entries. A click takes
  a stack, a right click half of one, a shifted click sends it to the inventory, a click with
  something in the hand puts it in.
- **Tank**: a bucket on a line of the list takes that fluid, a full one on the gauge pours in. The
  heaviest fluid is drawn lowest; every hatch reaches every fluid.
- **Hatches**: one slot for the pads' Filter in every fluid and item hatch, on every multiblock. Empty,
  it lets everything through.
- **Vault**: the window says what the racks' number makes of them ("125 racks together: 5.66 times").

## 10. The stores as built (2026-12-23)

Symo, the same day, on every multiblock: "also every multiblock heart/brain block needs to be on the bottommost
middle (crystal grower is y +1)". So the controller of a store sits in the middle of the floor's front edge,
not in the front wall as section 9 had it. Its front is still a door both ways.

What section 9 did not say, all of it his to change:

- **Recipes.** Flux Vault: a Machine Casing between 2 Pressure Casings, a Circuit Board above, a block of lead below.
  Stratum Tank: a Machine Casing between 2 Flux Glass and 2 Distillation Trays. Depot: 6 Polymer Decking, a hopper, a Machine Casing, a Crate; it had
  fewer Decking first and cost less than its step of the ladder asks (`BillTests`). Crate: 4 Steel, 4 Polymer, a
  chest. Dug-up items: tank 713, Depot 3,885, vault 5,459.
- **A vault has no pace of its own.** A door passes what the block beside it takes or gives, and the grade of a
  hatch makes no difference on any store. An energy hatch lends a vault no buffer.
- **The tank** takes eight kinds at the most. A bucket on an input hatch only pours in, on an output hatch only takes
  out: what its Filter names, or else the lowest layer. Each layer is drawn at least an eighth of a block high.
- **The Depot's window** has a cell for every form, sorted by name, "@mod" in the search box, and a right click empties
  the box.
- **A Crate** that holds something goes into no other Crate. An item with a name or an enchantment is a kind of
  its own.
- **A crystal** taken out of a standing vault comes out empty: its charge is the vault's.
- **The Filter in a hatch**: an input hatch reads its IN side, an output hatch its OUT side. A shift-clicked Filter goes to
  that slot first.
- **A hatch used crouched** on a spot of a standing structure that takes none (a glass wall, a heating coil), or of a
  kind the machine has no use for (a fluid hatch in a vault), is refused and says which, on every multiblock. Before,
  it went in and the structure came down.
- **Ingots first.** A hopper under a Crate, or an output hatch without a Filter, gives a metal as ingots, then as blocks,
  then as nuggets.
- **In creative** a Crate, rack, vault or tank with something in it drops itself when it is broken, as the game's shulker
  boxes do; an empty one drops nothing. Hatches and machines with a rest in them still drop only their items.
- **An output Filter that keeps the product in** has a status of its own: "Filter keeps it in".
- **The Build button** says how many of the racks and Crates carried go inside.
- **A full cursor over the Depot's list** says why it does not go in: no Crate has room, or it is a Crate with something in it.
- **A creeper** no longer deletes a block that keeps something on its item. That was so for every machine and hatch that
  takes its settings, its slots or a fluid along.
- **A redstone hatch** on Items gives a tank's or a Depot's fill.
- **Stores make no sound.**
- The config lets a store go to 15 a side.
- German: the names in `ModGermanLanguageProvider`.
- In the showroom they stand east of the base (`/showroom go stores`).

## 11. The tools and the suit before the build (2026-12-23)

Sections 6 and 7 hold what he picked. This is what they left open. All of it is the agent's and his to change.

**The two crystals the sheet did not know.** It was drawn with three; there are five since his pick of the ladder.

| Crystal | Digs as | Speed | Caster: damage, jumps, reach | Suit: armour, toughness, stands firm |
|---|---|---|---|---|
| Lead | iron | 6 | 8, 3, 24 | 15, 0, 0 |
| Nickel | diamond | 8 | 12, 5, 32 | 20, 8, 0 |
| Silver | diamond | 8.5 | 16, 6, 40 | 20, 10, 0.2 |
| Lithium | netherite | 9 | 20, 8, 48 | 20, 12, 0.4 |
| Darmstadtium | netherite | 12 | 26, 10, 64 | 24, 16, 0.6 |

Lead, Nickel and Lithium are the sheet's three grades. The suit without charge is leather: 7 armour.

**The crystal.** A right click with one on the cursor onto the tool in the inventory swaps it, and so does the
window. It is the battery as it stands: the Flux Coupler and every other mod's charger fill it in the tool, a
Crystal Charger fills it outside (its slot takes crystals and nothing else), and nothing draws on it. A module goes into its piece the same two ways.

**Tuning Drill.** Its window has three buttons in one row, 1x1, 3x3 and the vein. 3x3 lies flat to the face that
was hit; a neighbour comes along only if it is dug with a pickaxe or a shovel, is at most three times as hard
as the block in the middle and is no machine or chest (nothing with a block entity). The vein is for ores (`c:ores`):
the same block or an ore of the same metal, corners included, 64 at the most; anything else it digs one at a time. Crouched it digs one block. Every block is broken as the player, so a claim is asked for each, and each
costs 200 FE; what breaks at a touch costs nothing. The other blocks are outlined before the swing. **The
tuning**: it counts what it has cut of each kind of block, sixteen kinds, and is up to twice as fast on one it has
cut a thousand of. The window lists the best of them.

**Arc Cutter.** The tree is found as the Harvester finds one: a trunk with its foot on earth and leaves of its own.
Logs fall as if the player had broken them, 200 FE each; the leaves go with them and drop what decaying ones
drop, for nothing. No foot or no leaves, and it cuts one log: a house stays. Crouched it cuts one. A click strips
a log and shears a sheep.

**Arc Caster.** A click fires, once a second. The arc hits the first thing in line, then jumps from monster to
monster. It never jumps to a player, a villager, a pet or anything with a name. A miss costs the same. Under a
Tesla Array's storm the shot is free.

**Arc Suit.** The crystal is in the chestplate and serves all four pieces; without the chestplate the others are
leather. A point of damage the suit takes off costs 5,000 FE. Sight and Breather go into the helmet, Flight into
the chestplate, the Servo into the leggings, the Damper into the boots, each with a button in that piece's
window. The Servo draws only while its wearer moves, the Breather under water, Sight while it is on.

**Enchantments.** Drill, Cutter and suit take the ones their kind takes in the game, but for Unbreaking and
Mending: nothing here wears out. The Caster takes none.

**Recipes.** The crystal is the dear part, and it is bought once; the tool around it is steel, copper and one
Circuit Board.

| | Made of |
|---|---|
| Tuning Drill | 2 Tungsten Ingots, 2 Steel Ingots, Magnet, Circuit Board |
| Arc Cutter | 3 Steel Ingots, 2 Copper Heating Coils, Polymer, Circuit Board |
| Arc Caster | 3 Copper Heating Coils, 2 Steel Ingots, Magnet, Polymer, Circuit Board |
| Arc Helmet | 5 Steel Ingots, a Copper Ingot, 2 Polymer |
| Arc Chestplate | 5 Steel Ingots, a Copper Ingot, 2 Polymer, Circuit Board |
| Arc Leggings | 5 Steel Ingots, a Copper Ingot, 2 Polymer |
| Arc Boots | 4 Steel Ingots, a Copper Ingot, 2 Polymer |
| Servo | 2 Magnets, a Piston, 2 Polymer, Circuit Board |
| Damper | 4 Polymer, a Slime Ball, Circuit Board |
| Sight | Scintillator Crystal, 2 Glass Panes, Circuit Board |
| Breather | 2 Reactor Glass, 2 Polymer, Circuit Board |
| Flight | 4 Darmstadtium Ingots, 2 Magnets, 2 Circuit Boards |

**What came up in the build** (2026-12-23, all his to change):

- The suit's recipes in the shape of the game's armour did not fit nine slots with their extras; the table above holds
  what is built.
- A hit with the drill or the cutter costs 200 FE like a block, and so does a click that strips, shears or carves; the hits are
  the game's own pickaxe's and axe's.
- The Arc Caster cannot be enchanted at all. It sounds like the game's lightning, quieter and higher.
- The modules are called Sight Module, Breather Module, Flight Module, Servo Module, Damper Module.
- A piece of the suit that is worn opens its window on a right click in the inventory.
- Mangroves and the fungi of the Nether are no trees to the Arc Cutter, as to the Harvester; there it cuts one log.
- Logs of the same wood that touch a tree's leaves look like branches and go with it: up to four logs on from the
  last leaf, and what stands straight under or over those. Nothing tells a post under a beam from a trunk under a
  crown. A tree that leans more than four times (none of the game's does) is cut log by log. The house behind it stays, and so does one that only touches the trunk. The same now holds for the
  Harvester.
- What a thing costs stands in its tooltip, and once more in the tooltip of the charge bar in its window.
- The player is told at a tenth of the charge, and a tool is empty when what is left does not pay for one more block or shot:
  no block is dug for less than it costs. The suit runs on what is left to the last FE.
- In creative nothing is paid, but a crystal has to be in the tool. The drill takes its other blocks and the cutter the
  whole tree there too, without drops, and the drill is not tuned by it. A worn piece opens no window from the
  creative inventory.
- While the Flight Module works no fall hurts and the Damper is not asked, as in creative flight: the game asks nobody
  about a fall of a player who may fly. With the crystal dry in the air both are gone.
- In the config as well (section `gear`): full hits a second of drill and cutter (1.2 and 1.0, the game's pickaxe and
  axe), sixteen kinds a drill remembers, the Servo's half block, and enchantability 14.
- A Crystal Charger takes no tools. They are charged by the Flux Coupler, by any other mod's charger, or by
  putting in a full crystal.
