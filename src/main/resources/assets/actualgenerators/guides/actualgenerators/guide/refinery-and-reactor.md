---
navigation:
  title: Refinery and Chemical Reactor
  icon: actualgenerators:refinery
  position: 59
item_ids:
  - actualgenerators:refinery
  - actualgenerators:distillation_tray
  - actualgenerators:chemical_reactor
  - actualgenerators:reactor_glass
  - actualgenerators:polymer
  - actualgenerators:lithium_carbonate
  - actualgenerators:circuit_board
  - actualgenerators:ethanol_bucket
  - actualgenerators:ethylene_bucket
  - actualgenerators:thermal_brine_bucket
  - actualgenerators:thermal_sludge_bucket
  - actualgenerators:corium_bucket
---

# Refinery and Chemical Reactor

Two plants that work in fluids. The **Refinery** splits things: sugar into ethanol, ethanol into
ethylene, and the brine a [Geothermal Fissure Tap](generators.md) brings up into sludge, salt
and lithium. The **Chemical Reactor** puts things together: ethylene into **Polymer**, sludge
into **Corium**, and Polymer, glass and copper into **Circuit Boards**.

<GameScene zoom="3" interactive={true}>
  <ImportStructure src="structures/refinery_1.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## The Refinery

A column with one slider and three stops. Machine Casing makes the two bottom courses and the
two top ones. Between them, the courses alternate Distillation Tray and casing, starting with
trays. The controller stands in the middle of the bottom course of the front wall, and the
hatches go in the casing.

| Stop | Size | Tray courses | Batch |
|---|---|---|---|
| 1 | 3×7×3 | 2 | 5 |
| 2 | 5×9×5 | 3 | 63 |
| 3 | 7×11×7 | 4 | 225 |

<GameScene zoom="2" interactive={true}>
  <ImportStructure src="structures/refinery_3.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

<RecipeFor id="actualgenerators:distillation_tray" />
<RecipeFor id="actualgenerators:refinery" />

## The Chemical Reactor

A cube with one slider and three stops: Machine Casing along its twelve edges and Reactor Glass
in its six faces, so you see into it. The controller stands in the middle of the bottom edge of the front, and the
hatches go on the edges.

| Stop | Size | Batch |
|---|---|---|
| 1 | 3×3×3 | 1 |
| 2 | 5×5×5 | 27 |
| 3 | 7×7×7 | 125 |

<GameScene zoom="3" interactive={true}>
  <ImportStructure src="structures/chemical_reactor_2.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

<RecipeFor id="actualgenerators:reactor_glass" />
<RecipeFor id="actualgenerators:chemical_reactor" />

The Build tab lays either plant out of your inventory, from the ground up. The Resize tab moves
it to another stop, taking down only the plant's own blocks.

## What they make

One operation of each; the batch multiplies it.

| Plant | In | Out | Time | FE |
|---|---|---|---|---|
| Refinery | 1 Sugar + 250 mB Water | 125 mB Ethanol | 5 s | 50,000 |
| Refinery | 250 mB Ethanol | 125 mB Ethylene + 125 mB Water | 5 s | 50,000 |
| Refinery | 4,000 mB Thermal Brine | 1,000 mB Thermal Sludge + 4 Salt + 1 Lithium Carbonate | 20 s | 200,000 |
| Refinery | 1,000 mB Water | 1 Salt | 5 s | 50,000 |
| Reactor | 250 mB Ethylene | 1 Polymer | 5 s | 50,000 |
| Reactor | 1,000 mB Thermal Sludge | 1,000 mB Corium | 20 s | 200,000 |
| Reactor | 1 Polymer + 1 Glass Pane + 1 Copper Ingot | 1 Circuit Board | 10 s | 100,000 |
| Reactor | 1 Clay Ball + 1,000 mB Water | 1,000 mB Drilling Mud | 5 s | 50,000 |

So a Polymer costs 4 sugar and a bucket of water, a quarter of which comes back, and a bucket
of Corium costs four buckets of brine. Four Polymer and four Aluminum Ingots around an Extreme Temperature Casing make four Polymer Decking, the deck of the
[Tesla Array](generators.md). Corium is the heat of the [Annihilation Furnace](multiblocks.md); it
flows like lava and never makes new source blocks, so what you pour is what you have. It sets
nothing alight and does not turn to stone beside water, and whoever stands in it burns ten
times as fast as in lava.

When the hatches hold what two recipes take, the one that asks for more kinds of input runs:
sugar and water make ethanol. Water alone becomes salt, so a Refinery that runs out of sugar
starts turning its water into salt, and so does one whose ethanol has nowhere to go.

<RecipeFor id="actualgenerators:polymer_decking" />

## What the products open

The large uses; JEI shows every recipe.

- **Circuit Boards**: the Photovore, the Surge Bank, the Flux Vault, the Growth Chamber, the Flux
  Coupler, the diamond [tier](tiers.md) upgrade, the [tools and every module](tools-and-suit.md).
- **Polymer**: Geothermal Casing (the Geothermal Fissure Tap's plate, and four each in the Photovore, the
  Surge Bank and the Flux Coupler), the tap's controller, the gold tier upgrade, fluid hatches
  from gold up, the Tesla Array's decking, Crates, Flux Racks, the Circuit Board itself and the Arc
  Suit.
- **Reactor Glass**: the Chemical Reactor's own walls, the Photovore, the Flux Coupler, and the Particle
  Collider's Beam Tubes and Detectors.
- **Lithium Carbonate**: energy hatches from gold up and the Lithium Flux Crystal.
- **Drilling Mud**: what the [Drilling Rig](drilling-rig.md) runs on.

## Doors, power and upgrades

An **Energy Input Hatch** brings the FE: 500 FE a tick for every operation in the batch, in
either plant. **Item** and **Fluid Input Hatches** take the charge in, and **Item**
and **Fluid Output Hatches** take the products out. A fluid output hatch holds one fluid, so
ethylene, which comes with water, wants two of them. A **Redstone Hatch** works as on every box.

The charge leaves the input hatches when a batch starts, and the products land in the output
hatches when it ends; room for them is kept first. Without FE the batch waits and loses nothing.
If you break the controller in the middle of a batch, the items drop and the fluids go back into
their hatches.

Both take the four **upgrades** behind the window's Upgrades tab once they stand, as the
[Electric Blast Furnace](electric-blast-furnace.md) does.
