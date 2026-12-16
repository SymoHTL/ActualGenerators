# Progression: the machines to build and the gates between them

The scope-out Symo asked for after `materials-research.md` (2026-09-09), carrying his answers to
that note. Target: a playthrough near Mekanism's length, tens of hours; realistic-ish, bounded, "a
child of Mekanism and Modern Industrialization" and not more than that. Nothing here is built;
section 6 is what is still his to call.

## 1. Decisions already made (Symo, 2026-09-09)

- Vanilla lacking a material is no reason not to add it. Tungsten and aluminium go in for the
  array; nickel, lead and silver will probably follow; ores are datapack-disableable worldgen.
- **Polymer** comes from **sugar cane**, with more steps than cane to polymer in one machine.
- **Steel** is made from **iron dust and calcite blend**. Calcite blend: 1 coal dust + 1 calcite
  dust crafted together give 8 blend. One steel ingot is 2 iron dust and 1 blend (the note says
  "calcite dust" in the second sentence; read as the blend, to confirm).
- **Machine Frame, casings and hatches are made FROM the blast furnace's steel**, in the
  crafting grid (Symo's correction in game, 2026-09-09 night: not smelted in it); the furnace
  is a multiblock. There is a
  **basic Blast Furnace** first and an **Electric Blast Furnace (EBF)** later that takes upgrades;
  both multiblocks.
- Hydrostatic Generator wants a **magnet** item of its own, not lodestone (far too dear for
  32 FE/t).
- Corrosion Cell: **gold and saltwater**, so **salt** is added; whether a mixer or centrifuge makes
  the saltwater or the refinery does is open.
- Photovore, Impact Dynamo, Geothermal Tap, Surge Bank, Flux Coupler: as the research note maps
  them.
- Spawner Siphon: steel, a hopper, a magnet and ender pearls. Enchantment Combustor: nether
  bricks, an enchanting table, any enchanted book. Resonance Crusher: steel, copper and something
  for the vibration, sticky pistons on a machine frame. Logic Ports, Energy Injector, Linking
  Tool, Config Card: as mapped, plus ender pearls.
  (Built 2026-12-16, on the Machine Casing that took the frame's place that day; the Config
  Card without the pearl, his "R2 stays" of 2026-12-11, `design/re-gating.md`.)
- **Corium**: either something only thermal brine gives through the refinery, from which Corium is
  then made, or Corium is renamed to something the brine can plausibly give.
- **Annihilation Furnace** also takes **water**, and wants **turbine blocks inside at the top**:
  the matter burns in the liquid, heats water to steam, the steam turns the turbines.
- Crystal Charger and Flux Crystal: lithium would be good, but lithium is geothermal-tier at the
  earliest, so either an earlier battery chemistry or a lithium ore.
- **Machine tiers** each need at least two of the tier below plus the tier's own gate items
  (polymer, lithium for the energy hatches, and so on).

## 2. The gates

Five gates, each a machine the player has to build and run, a farm or a mine, and a bulk bill.
No gate is reachable on farmed vanilla alone from the second one up.

| Gate | What opens it | What it unlocks |
|---|---|---|
| 0. Bricks and iron | A hammer (hand-made dusts) and the **basic Blast Furnace**, a box of refractory bricks fired with coal, no FE | Steel; sintered magnets; frames, casings, hatches |
| 1. Steel | Steel from the basic furnace | The Resonance Crusher (dusts in bulk with bonus); the early generators; salt from boiled water; lead for the first battery tier; Logic Ports, the Energy Injector and the Linking Tool (since 2026-12-15, `design/energy-tiers.md`); the Surge Bank waits for Polymer |
| 2. Polymer and silicon | The **Fermenter**, **Refinery** and **Chemical Reactor** running on cane; the **EBF** (FE, copper coils, refractory) making silicon | Polymer, circuit boards, Photovore, Flux Coupler, Surge Bank, the Geothermal Tap (Polymer piping) |
| 3. Brine | A tap running: thermal brine through the Refinery and the Reactor | Corium, lithium, the Annihilation Furnace, the Li-ion crystal tier, nickel for the mid tier |
| 4. Tungsten and aluminium | Wolframite and bauxite through the EBF | The Tesla Array: tungsten spark gaps, aluminium top loads, Polymer decking and insulation, silicon switch modules, the nether star and dragon's breath |

## 3. The machines

New machines, in the order a player meets them. Everything with a chassis takes the usual
upgrades and tiers; the furnaces are boxes and the box is the grade.

1. **Hammer** (tool): crafts an ingot or an ore into dust by hand, with durability. The bootstrap:
   the crusher needs a frame, the frame needs steel, steel needs dust. Alternative in section 6.
2. **Basic Blast Furnace** (multiblock, no FE, burns coal): refractory brick shell, a controller,
   item hatches only, a fuel slot. Recipes are a datapack type (`blasting` of our own): steel from
   2 iron dust + 1 calcite blend; a magnet sintered from iron dust and redstone; the Machine
   Frame, casings and hatches from steel; lead and nickel from their dusts. Size sets throughput
   and batch, like every box.
3. **Electric Blast Furnace** (multiblock, FE, all hatch kinds, upgrades): machine casing and
   refractory with copper heating coils as a special block. Everything the basic furnace does,
   faster, plus what needs an arc: silicon from quartz and coal, tungsten from wolframite, aluminium
   from bauxite with carbon electrodes (the Hall-Héroult cell folded in; a separate electrolyser is
   section 6), the alloys the tiers ask for.
4. **Fermenter** (chassis): sugar and water to ethanol, a fluid. Cane to sugar stays vanilla.
5. **Refinery** (chassis, fluids in and out): ethanol dehydrated to ethylene; thermal brine split
   into magmatic residue, lithium salt and salt; water boiled to salt in bulk.
6. **Chemical Reactor** (chassis): ethylene to Polymer (pellets pressed to the sheet in one step,
   the item is the sheet); magmatic residue and FE to Corium; circuit boards from Polymer, glass and
   copper.
7. **Steam Turbine** (block, a structure part): the Annihilation Furnace wants a layer of them
   under its ceiling, water through a fluid hatch, a config figure of water per FE.

That is six new machines, one tool and one structure block. Not on the list: a mixer (saltwater is
a crafting recipe, water bucket and salt), an electrolyser (aluminium goes through the EBF), a
press (Polymer is the sheet).

## 4. Materials and parts

New, all need-driven, with the recipe that needs them:

| Material | From | Needed by |
|---|---|---|
| Iron, coal, calcite and every ore's **dust** | hammer early, crusher later with bonus | steel, blend, magnets |
| **Calcite blend** | 1 coal dust + 1 calcite dust, crafted, 8 at a time | steel |
| **Steel** | basic furnace | frames, casings, hatches, crusher, tap, everything structural |
| **Refractory bricks** | bricks + calcite dust | the furnaces' shells |
| **Magnet** | iron dust + redstone, sintered | Hydrostatic Generator, Spawner Siphon, crusher motor |
| **Copper coil** | copper ingots, crafted | generators, the EBF's heating coils |
| **Salt** | water boiled in a furnace early, refinery in bulk | saltwater |
| **Saltwater** | water bucket + salt, crafted | Corrosion Cell |
| **Ethanol**, **Ethylene** (fluids) | fermenter, refinery | Polymer |
| **Polymer** | reactor; ring of eight round an empty centre makes four decking | decking, coil insulation, capacitor dielectric, circuit boards, tap piping, tier gates |
| **Silicon** | EBF, quartz + coal | Photovore, circuit boards, switch modules |
| **Circuit board** | reactor, Polymer + glass + copper | Flux Coupler, the diamond tier (the network's three took it from 2026-12-11 to 12-15) |
| **Thermal brine** (fluid) | the tap, in place of Corium | refinery |
| **Magmatic residue** | refinery, from brine only | Corium |
| **Lithium** | refinery, from brine; an ore is section 6 | Li-ion crystal tier, energy hatch grades |
| **Lead** | ore, smelted | the first battery tier, the Surge Bank's plates |
| **Nickel** | ore, smelted | the mid battery tier, the EBF's heating elements (nichrome) |
| **Silver** | ore, smelted; only if a recipe asks | contacts in the switch module, else dropped |
| **Tungsten** | wolframite ore, EBF | the array's spark gaps, the netherite tier |
| **Aluminium** | bauxite ore, EBF | the array's top loads |
| **Switch module** | silicon + tungsten + circuit board | the array's cages |

Ores with worldgen (datapack-disableable): lead, nickel, wolframite, bauxite; silver and lithium
if section 6 says so. Calcite stays vanilla's (geodes): one dust per eight blend keeps the demand
low.

## 5. Machine tiers and hatch grades

A tier's installer takes two of the tier below, the tier's metal, and the gate item of that
stage, so a diamond machine is not a diamond and a frame:

| Tier | Two of | Metal | Gate item |
|---|---|---|---|
| Iron | Machine Frame | iron | steel |
| Gold | iron tier | gold | Polymer |
| Diamond | gold tier | diamond | silicon (a circuit board) |
| Netherite | diamond tier | netherite | tungsten |

Hatch grades the same way, with the energy hatch asking lithium from its gold grade up and the
fluid hatch Polymer.

## 6. Symo's calls, answered (2026-09-09, later)

1. Bootstrap dust: **the hammer**.
2. Steel: **2 iron dust + 1 calcite blend**, confirmed.
3. Three machines in the Polymer chain **only if each has enough recipes to deserve being one**.
   The Fermenter had one product with several inputs, so it folds into the Refinery: cane to sugar
   stays vanilla, sugar to ethanol and ethanol to ethylene are both Refinery recipes, ethylene to
   Polymer is the Reactor's. Four steps, two machines. Section 3 is updated below.
4. Magnet: **sintered in the basic furnace**.
5. Salt: boiling water down to salt and mixing it back into saltwater "seems weird", and it is.
   **No saltwater item.** The Corrosion Cell is crafted with salt as its electrolyte fill (gold
   cathode, salt, frame, copper), and salt comes from a **rock salt (halite) ore**, hammered or
   crushed; the Refinery's brine gives salt in bulk later. Water is not fed either: a sealed cell.
6. The residue is **Thermal Sludge**; Corium keeps its name and is made from Thermal Sludge and FE
   in the Reactor.
7. Battery chemistries as the crystal tiers; **lithium is brine-only**, no ore.
8. Aluminium through the **EBF**.
9. **Silver is in.**
10. Refinery and Reactor are **multiblocks** too ("we are a multiblock heavy mod").

### 3, revised: the machines

1. **Hammer** (tool).
2. **Basic Blast Furnace** (multiblock, coal-fired, no FE): design note `design/blast-furnace.md`.
3. **Electric Blast Furnace** (multiblock, FE, upgrades).
4. **Refinery** (multiblock, fluids): sugar to ethanol, ethanol to ethylene, thermal brine to
   Thermal Sludge + lithium salt + salt, water to salt.
5. **Chemical Reactor** (multiblock): ethylene to Polymer, Thermal Sludge + FE to Corium, circuit
   boards from Polymer, glass and copper.
6. **Steam Turbine** (block, a structure part of the Annihilation Furnace).

Ores: lead, nickel, silver, rock salt, wolframite, bauxite. Fluids: ethanol, ethylene, thermal
brine, Thermal Sludge (or an item), Corium (exists).

## 7. The cost ladder (2026-12-15)

Symo found the machines too cheap ("modern industrialization is waaaaaaay more exponential in
the progression"). Each machine has a cost tier, and each tier costs about five times the one
below it, through chained recipes: a tier's wall block is crafted out of the tier below's and the
tier's own product. The Annihilation Furnace has its own Extreme Temperature Casing. His answers,
the tiers and the measured bill are in `design/cost-ladder.md`.
