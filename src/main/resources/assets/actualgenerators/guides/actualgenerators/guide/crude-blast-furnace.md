---
navigation:
  title: Crude Blast Furnace
  icon: actualgenerators:crude_blast_furnace
  position: 56
item_ids:
  - actualgenerators:crude_blast_furnace
  - actualgenerators:refractory_bricks
  - actualgenerators:steel_ingot
  - actualgenerators:coal_dust
  - actualgenerators:calcite_dust
  - actualgenerators:calcite_blend
  - actualgenerators:magnet
  - actualgenerators:hammer
  - actualgenerators:wrench
---

# Crude Blast Furnace

The first machine you build, and the one every other machine is built from. A coal-fired box of
**Refractory Bricks** that makes steel, and steel is what the Machine Casing every machine is
built round is crafted from. There is no FE anywhere in it.

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="structures/crude_blast_furnace.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## The box

Three by three, three or four tall, of Refractory Bricks, with the controller in the bottom row
of the front wall facing out. Open the controller and press the eye to see it. The block inside
is the batch: a 3×3×3 does one operation at a time, a 3×4×3 two. And the height is the
**draft**: the taller box also runs a third faster, the way a real shaft furnace draws harder
the taller its stack.

<RecipeFor id="actualgenerators:refractory_bricks" />
<RecipeFor id="actualgenerators:crude_blast_furnace" />

## The doors

The controller has no slots of its own. Everything goes into an **Item Input Hatch** set into
the wall, fuel included: any coal (coal, charcoal, a block of coal), dust and flux, all in the
hatch's own slots, by hand through its window or by hopper, pipe or pad. The furnace takes its
charge and its coal out of every input hatch in the wall and the steel lands in an **Item
Output Hatch**'s slots. A hatch's faces are set up in its own side panel like any machine's,
and its IN or OUT toggle
(or the Wrench, used on the hatch while sneaking) makes it move things itself: an input hatch on IN beside a
chest of dust and coal, an output hatch on OUT beside an empty one, and the furnace runs on its
own. An energy or fluid hatch in the wall is a foreign
block: the box will not form round one, and the hologram marks it red.

<RecipeFor id="actualgenerators:item_input_hatch" />
<RecipeFor id="actualgenerators:item_output_hatch" />

## The fire

The flame beside the arrow is the fuel in hand, up to a piece of coal's worth. Fuel is burned only
when an operation starts and only as much as it needs: two hundred burn ticks per item made, so
a piece of coal covers eight items and a block of coal eighty. Nothing burns while the furnace
waits for a charge, and the window says **No fuel** when a charge waits and there is nothing left to burn.

## What it makes

| In | Out | Time at 3 tall |
|---|---|---|
| 2 Iron Dust + 1 Calcite Blend | 1 Steel Ingot | 20 s |

Steel and nothing else; the [Electric Blast Furnace](electric-blast-furnace.md) makes more off the same list.
Calcite Blend is a coal dust and a calcite dust crafted together, eight at a time; the first
dust comes from the **Hammer** in a crafting grid with an ingot, a raw ore or a lump of coal,
until you have a Resonance Crusher to do it in bulk. Everything structural is then crafted from
the steel: four round a Refractory Brick make four **Machine Casing**, the middle of every
machine's recipe and the wall of the bigger multiblocks, and four of the next metal round a hatch
make the hatch one grade up. The **Magnet** is four iron dust round redstone.

<RecipeFor id="actualgenerators:hammer" />
<RecipeFor id="actualgenerators:calcite_blend" />
<ItemImage id="actualgenerators:steel_ingot" scale="4" />
<RecipeFor id="actualgenerators:machine_casing" />
<RecipeFor id="actualgenerators:magnet" />

## Redstone

A **Redstone Hatch** in the wall works as on every multiblock: in Control it starts and stops the
furnace, in Working it reports whether an operation is running.
