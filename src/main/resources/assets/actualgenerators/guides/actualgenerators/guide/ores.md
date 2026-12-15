---
navigation:
  title: Ores
  icon: actualgenerators:lead_ore
  position: 57
item_ids:
  - actualgenerators:lead_ore
  - actualgenerators:deepslate_lead_ore
  - actualgenerators:raw_lead
  - actualgenerators:raw_lead_block
  - actualgenerators:lead_dust
  - actualgenerators:lead_ingot
  - actualgenerators:lead_block
  - actualgenerators:nickel_ore
  - actualgenerators:deepslate_nickel_ore
  - actualgenerators:raw_nickel
  - actualgenerators:raw_nickel_block
  - actualgenerators:nickel_dust
  - actualgenerators:nickel_ingot
  - actualgenerators:nickel_block
  - actualgenerators:silver_ore
  - actualgenerators:deepslate_silver_ore
  - actualgenerators:raw_silver
  - actualgenerators:raw_silver_block
  - actualgenerators:silver_dust
  - actualgenerators:silver_ingot
  - actualgenerators:silver_block
  - actualgenerators:wolframite_ore
  - actualgenerators:deepslate_wolframite_ore
  - actualgenerators:raw_wolframite
  - actualgenerators:raw_wolframite_block
  - actualgenerators:bauxite_ore
  - actualgenerators:deepslate_bauxite_ore
  - actualgenerators:raw_bauxite
  - actualgenerators:raw_bauxite_block
  - actualgenerators:tungsten_dust
  - actualgenerators:tungsten_ingot
  - actualgenerators:tungsten_block
  - actualgenerators:aluminum_dust
  - actualgenerators:aluminum_ingot
  - actualgenerators:aluminum_block
  - actualgenerators:rock_salt
  - actualgenerators:salt
  - actualgenerators:salt_block
---

# Ores

Five ores and a salt, in every overworld biome. Each is found the way an ore of the game's is,
so what you know about iron, gold, diamond, copper and coal finds these.

| Ore | Found like | Heights | Most at | Pickaxe |
|-----|------------|---------|---------|---------|
| Lead | iron | -24 to 56 | 16 | stone |
| Nickel | gold | -64 to 32 | -16 | iron |
| Silver | gold | -64 to 32 | -16 | iron |
| Wolframite | diamond | the bottom of the world to 16 | the bottom | iron |
| Bauxite | copper | -16 to 112 | 48 | stone |
| Rock Salt | coal, a third as often | 0 to 192 | 96 | any |

Nickel, silver and wolframite hide the way gold and diamond do: of the ore that would touch a
cave, half is not there, so a cave wall shows less than the rock behind it holds.

## Lead, nickel and silver

<BlockImage id="actualgenerators:lead_ore" scale="4" />
<BlockImage id="actualgenerators:nickel_ore" scale="4" />
<BlockImage id="actualgenerators:silver_ore" scale="4" />

An ore drops its raw lump, more with Fortune, and itself under Silk Touch. A lump, an ore or a
dust smelts into an ingot in a furnace or a blast furnace.

The [Resonance Crusher](resonance-crusher.md) makes two dusts of a lump or an ore, so crushing
first doubles the metal. Before there is a crusher, the **Hammer** makes one dust of a lump or
an ingot in a crafting grid.

Nine lumps make a Block of Raw Lead, nine ingots a Block of Lead, and either block gives its
nine back.

<RecipesFor id="actualgenerators:lead_dust" />
<RecipesFor id="actualgenerators:nickel_dust" />
<RecipesFor id="actualgenerators:silver_dust" />

## Wolframite and bauxite

<BlockImage id="actualgenerators:wolframite_ore" scale="4" />
<BlockImage id="actualgenerators:bauxite_ore" scale="4" />

No furnace smelts these two: tungsten and aluminium need more heat than coal gives. The
[Electric Blast Furnace](electric-blast-furnace.md) makes their ingots, aluminium on copper
coils and tungsten on constantan, from the raw lump or its dust with a Coal Dust. The crusher
and the Hammer make **Tungsten Dust** and **Aluminium Dust** as they do for every metal, and
nine lumps or nine ingots make a block.

<RecipesFor id="actualgenerators:tungsten_dust" />
<RecipesFor id="actualgenerators:aluminum_dust" />

## Rock Salt

<BlockImage id="actualgenerators:rock_salt" scale="4" />

A rock of its own, in stone only and mostly above sea level. Any pickaxe takes it. It drops
**Salt**, more with Fortune; a block taken with Silk Touch crushes into two. Nine Salt make a
Block of Salt.

<RecipesFor id="actualgenerators:salt" />

## What they are for

- **Lead**: two blocks of it in the [Surge Bank](energy-storage.md).
- **Nickel**: with copper into constantan, the hotter heating coil of the
  [Electric Blast Furnace](electric-blast-furnace.md).
- **Silver**: the Link Range Upgrade, the reach of a pad network.
- **Tungsten**: the netherite [tier](tiers.md) upgrade, and a block of it in the Tesla Array's
  controller.
- **Aluminium**: the Tesla Array's Capacitance Cages.
- **Salt**: the Corrosion Cell.

## Other mods and packs

Everything here is under the common tags (`c:ores/lead`, `c:raw_materials/lead`,
`c:dusts/lead`, `c:ingots/lead`, `c:storage_blocks/lead`, and the same for the others), so
another mod's lead is lead in every recipe, and another mod's machines take ours. Wolframite is
tagged as `tungsten`, bauxite as `aluminum`, Rock Salt and Salt as `salt`.

Where each ore is found is data. A datapack changes any number under
`data/actualgenerators/worldgen/`, and takes an ore out of the world with a file at
`data/actualgenerators/neoforge/biome_modifier/lead_ore.json` that holds
`{"type": "neoforge:none"}`. An ore only appears in chunks made after the mod was added.
