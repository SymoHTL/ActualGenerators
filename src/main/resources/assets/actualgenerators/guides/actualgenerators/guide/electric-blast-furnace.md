---
navigation:
  title: Electric Blast Furnace
  icon: actualgenerators:electric_blast_furnace
  position: 58
item_ids:
  - actualgenerators:electric_blast_furnace
  - actualgenerators:copper_heating_coil
  - actualgenerators:constantan_heating_coil
  - actualgenerators:silicon
  - actualgenerators:constantan_ingot
---

# Electric Blast Furnace

The second furnace: everything the [Crude Blast Furnace](crude-blast-furnace.md) makes, on FE
and faster, and what needs more heat than coal gives: **Silicon**, **Constantan**,
**Aluminium** and **Tungsten**.

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="structures/electric_blast_furnace_1.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## The box

One slider with three stops. Machine Casing makes the bottom and the top course, and between
them the courses go Refractory Bricks, Heating Coil, Refractory Bricks and so on, a brick
course first and last. The controller stands in the middle of the bottom course of the front
wall, and the hatches go in the casing courses too.

| Stop | Size | Coil rings | Batch |
|---|---|---|---|
| 1 | 3×5×3 | 1 | 3 |
| 2 | 5×7×5 | 2 | 45 |
| 3 | 7×9×7 | 3 | 175 |

The space inside is the batch, as in every box. The Build tab lays it out of your inventory, from
the ground up, with Copper Heating Coils in the coil courses, and the Resize tab moves it to
another stop. A resize takes down only the furnace's own blocks and keeps a coil that
already stands where the new size wants one, whatever its metal.

<GameScene zoom="2" interactive={true}>
  <ImportStructure src="structures/electric_blast_furnace_3.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

<RecipeFor id="actualgenerators:copper_heating_coil" />
<RecipeFor id="actualgenerators:electric_blast_furnace" />

## Heat

The furnace's heat is its worst coil: Copper Heating Coils give **heat 2**, Constantan Heating
Coils **heat 3**, and one copper coil among constantan ones makes it a heat 2 furnace. The
window's first line says the heat. A recipe runs at or under the furnace's heat, and a hotter
furnace runs it faster: the recipe's time times its heat over the furnace's. Steel takes 20 s in
the Crude Blast Furnace, 10 s on copper coils and under 7 s on constantan.

FE is drawn while it works, 500 FE a tick for every item in the batch on copper coils and that
times the heat over copper's on hotter ones, so an item costs the same on either coil: the hotter
furnace is faster, not cheaper.

<RecipeFor id="actualgenerators:constantan_heating_coil" />

## What it makes

| In | Out | Heat | Time at that heat | FE an operation |
|---|---|---|---|---|
| 2 Iron Dust + 1 Calcite Blend | 1 Steel Ingot | 1 | 20 s | 100,000 |
| 1 Quartz + 2 Coal Dust | 1 Silicon | 2 | 20 s | 200,000 |
| 1 Copper Ingot + 1 Nickel Ingot | 2 Constantan Ingot | 2 | 20 s | 200,000 |
| 1 Raw Bauxite or Aluminium Dust + 1 Coal Dust | 1 Aluminium Ingot | 2 | 40 s | 400,000 |
| 1 Raw Wolframite or Tungsten Dust + 1 Coal Dust | 1 Tungsten Ingot | 3 | 60 s | 900,000 |

So the first furnace on copper coils makes the silicon and the constantan for the second coil,
and the second coil makes tungsten.

## Doors, power and upgrades

An **Energy Input Hatch** brings the FE, **Item Input** and **Item Output Hatches** take the
charge in and the products out, and a **Redstone Hatch** works as on every box. A fluid hatch is
refused: no recipe here takes a fluid.

The charge leaves the input hatches when a batch starts and the products land in the output
hatches when it ends; room for them is kept first. Without FE the batch waits where it is and
loses nothing. Break the controller in the middle of a batch and you get the charge back.

It takes the four **upgrades**, as the Refinery and the Chemical Reactor do and no other box. Once it stands, its window has the
Upgrades tab at the top of its right edge and the ramp in its bottom row, as on any machine:
Speed and Overclock make it faster at the usual extra FE, Stack multiplies the batch, Energy
grows the buffer.
