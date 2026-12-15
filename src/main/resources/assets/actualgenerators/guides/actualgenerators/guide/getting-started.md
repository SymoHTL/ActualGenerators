---
navigation:
  title: Getting started
  icon: actualgenerators:machine_frame
  position: 10
item_ids:
  - actualgenerators:machine_frame
---

# Getting started

Everything routes through one part: the **Machine Frame**. Iron, copper and a little redstone.

<RecipeFor id="actualgenerators:machine_frame" />

A machine is a frame plus the things that say what it does: two for the first machines, and for
the later ones what a furnace or a plant makes (a lead block, Polymer, a Circuit Board). The frame
is the part every machine shares, so the cost of a whole tier moves with one recipe.

## A first generator

The **Corrosion Cell** is the early one. It eats copper and gives FE while the copper turns green;
it needs nothing but the copper. The salt it is built with comes from [Rock Salt](ores.md), which
any pickaxe takes.

<RecipeFor id="actualgenerators:corrosion_cell" />

Place it, drop copper in, and it runs. Every machine opens a window on a plain right click; every
window has the same chrome, so once one is familiar they all are. See [the machine chassis](machines.md).

## Moving the energy

Nothing in this mod is a cable. Energy, items and fluids all travel through [Logic Ports](logic-ports.md):
flat pads stuck onto a face, put on a named network with the Linking Tool. A working link is two
pads, one Energy Injector, and two clicks in the pad window. The pages under Logic Ports walk
through it, and the Linking Tool draws the whole network in the world while you hold it.

The pads, the injector and the tool take copper, amethyst and iron, and the injector a Machine
Frame, so a network is there from the first steel. A machine set to push on a face also hands its
energy to the block beside it (see [the machine chassis](machines.md)).

## What to read next

- [Upgrades](upgrades.md) if a machine is too slow.
- [Tiers](tiers.md) if it is too slow and you are not made of FE.
- [Generators](generators.md) for the rest of the roster.
