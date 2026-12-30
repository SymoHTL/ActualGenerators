---
navigation:
  title: Getting started
  icon: actualgenerators:machine_casing
  position: 10
---

# Getting started

Everything routes through one part: the **Machine Casing**, four steel round a Refractory Brick,
four at a time. Steel comes out of a blast furnace and nowhere else, and the
[Crude Blast Furnace](crude-blast-furnace.md) is the one you can build without any, so it comes first.

<RecipeFor id="actualgenerators:machine_casing" />

A machine is a casing plus the things that say what it does: a few for the first machines, and
for the later ones what a furnace or a plant makes (a lead block, a Circuit Board, Geothermal Casings). The
same casing is the wall of the bigger multiblocks.

## A first generator

The **Corrosion Cell** is the early one. It takes copper blocks and gives FE while they turn green;
it needs nothing but the copper. The salt it is built with comes from [Rock Salt](ores.md), which
any pickaxe takes.

<RecipeFor id="actualgenerators:corrosion_cell" />

Place it, drop blocks of copper in, and it runs. Every machine opens a window on a plain right click; every
window has the same chrome, so once one is familiar they all are. See [the machine chassis](machines.md).

## Moving the energy

Nothing in this mod is a cable. Energy, items and fluids all travel through [Logic Pads](logic-pads.md):
flat pads stuck onto a face, put on a named network with the Linking Tool. A working link is two
pads, one Energy Injector, and a few clicks in the pad window. The pages under Logic Pads walk
through it, and the Linking Tool draws the whole network in the world while you hold it.

The pads, the injector and the tool take copper, amethyst and an ender pearl each, and the
injector a Machine Casing, so a network is there from the first steel; the Config Card is paper
and redstone. A machine set to push on a face also hands its
energy to the block beside it (see [the machine chassis](machines.md)).

## What to read next

- [Upgrades](upgrades.md) if a machine is too slow.
- [Tiers](tiers.md) if it is too slow and you are not made of FE.
- [Generators](generators.md) for the rest of the roster.
