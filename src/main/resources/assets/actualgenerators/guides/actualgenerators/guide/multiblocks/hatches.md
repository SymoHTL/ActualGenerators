---
navigation:
  title: Hatches
  parent: multiblocks/index.md
  icon: actualgenerators:item_input_hatch
  position: 20
item_ids:
  - actualgenerators:item_input_hatch
  - actualgenerators:item_output_hatch
  - actualgenerators:energy_input_hatch
  - actualgenerators:energy_output_hatch
  - actualgenerators:fluid_input_hatch
  - actualgenerators:fluid_output_hatch
  - actualgenerators:redstone_hatch
  - actualgenerators:iron_item_input_hatch
  - actualgenerators:iron_item_output_hatch
  - actualgenerators:iron_energy_input_hatch
  - actualgenerators:iron_energy_output_hatch
  - actualgenerators:iron_fluid_input_hatch
  - actualgenerators:iron_fluid_output_hatch
  - actualgenerators:gold_item_input_hatch
  - actualgenerators:gold_item_output_hatch
  - actualgenerators:gold_energy_input_hatch
  - actualgenerators:gold_energy_output_hatch
  - actualgenerators:gold_fluid_input_hatch
  - actualgenerators:gold_fluid_output_hatch
  - actualgenerators:diamond_item_input_hatch
  - actualgenerators:diamond_item_output_hatch
  - actualgenerators:diamond_energy_input_hatch
  - actualgenerators:diamond_energy_output_hatch
  - actualgenerators:diamond_fluid_input_hatch
  - actualgenerators:diamond_fluid_output_hatch
  - actualgenerators:netherite_item_input_hatch
  - actualgenerators:netherite_item_output_hatch
  - actualgenerators:netherite_energy_input_hatch
  - actualgenerators:netherite_energy_output_hatch
  - actualgenerators:netherite_fluid_input_hatch
  - actualgenerators:netherite_fluid_output_hatch
  - actualgenerators:ultimate_item_input_hatch
  - actualgenerators:ultimate_item_output_hatch
  - actualgenerators:ultimate_energy_input_hatch
  - actualgenerators:ultimate_energy_output_hatch
  - actualgenerators:ultimate_fluid_input_hatch
  - actualgenerators:ultimate_fluid_output_hatch
item_sections:
  tiers: [iron_item_input_hatch, iron_item_output_hatch, iron_energy_input_hatch, iron_energy_output_hatch,
    iron_fluid_input_hatch, iron_fluid_output_hatch, gold_item_input_hatch, gold_item_output_hatch,
    gold_energy_input_hatch, gold_energy_output_hatch, gold_fluid_input_hatch, gold_fluid_output_hatch,
    diamond_item_input_hatch, diamond_item_output_hatch, diamond_energy_input_hatch, diamond_energy_output_hatch,
    diamond_fluid_input_hatch, diamond_fluid_output_hatch, netherite_item_input_hatch, netherite_item_output_hatch,
    netherite_energy_input_hatch, netherite_energy_output_hatch, netherite_fluid_input_hatch,
    netherite_fluid_output_hatch, ultimate_item_input_hatch, ultimate_item_output_hatch, ultimate_energy_input_hatch,
    ultimate_energy_output_hatch, ultimate_fluid_input_hatch, ultimate_fluid_output_hatch]
  redstone-hatch: [redstone_hatch]
---

# Hatches

Hatches move items, fluids and energy into and out of a multiblock. Input hatches have a blue arrow, and output
hatches have an orange arrow.

<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:item_input_hatch" x="0" y="1" p:facing="north" />
  <Block id="actualgenerators:fluid_input_hatch" x="1" y="1" p:facing="north" />
  <Block id="actualgenerators:energy_input_hatch" x="2" y="1" p:facing="north" />
  <Block id="actualgenerators:redstone_hatch" x="3" y="1" p:facing="north" />
  <Block id="actualgenerators:item_output_hatch" x="0" p:facing="north" />
  <Block id="actualgenerators:fluid_output_hatch" x="1" p:facing="north" />
  <Block id="actualgenerators:energy_output_hatch" x="2" p:facing="north" />
  <Block id="actualgenerators:machine_casing" x="3" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Adding Hatches

Sneak and right-click a casing with a hatch in your hand. The hatch replaces the casing. You can add several
hatches of the same kind, but each machine accepts only the kinds it uses.

To turn an input hatch into an output hatch or back, put it in a crafting grid.

Depots and Stratum Tanks also accept [Storage Add-ons](../storage/add-ons.md). You install them in the same way.

If two multiblocks share a wall, a hatch in that wall works for only one of them. Give each machine its own hatches.

## Connecting Hatches

Pipes, hoppers and Logic Pads work on every outer side of a hatch. Right-click the hatch to change its sides, to turn
on **Auto-input** or **Auto-output**, or to add a <ItemLink id="filter" />.

![The window of an Item Input Hatch](../pictures/hatch-window.png)

## <a name="tiers" />Tiers

<ItemGrid>
  <ItemIcon id="iron_item_input_hatch" />
  <ItemIcon id="gold_item_input_hatch" />
  <ItemIcon id="diamond_item_input_hatch" />
  <ItemIcon id="netherite_item_input_hatch" />
  <ItemIcon id="ultimate_item_input_hatch" />
  <ItemIcon id="iron_item_output_hatch" />
  <ItemIcon id="gold_item_output_hatch" />
  <ItemIcon id="diamond_item_output_hatch" />
  <ItemIcon id="netherite_item_output_hatch" />
  <ItemIcon id="ultimate_item_output_hatch" />
  <ItemIcon id="iron_energy_input_hatch" />
  <ItemIcon id="gold_energy_input_hatch" />
  <ItemIcon id="diamond_energy_input_hatch" />
  <ItemIcon id="netherite_energy_input_hatch" />
  <ItemIcon id="ultimate_energy_input_hatch" />
  <ItemIcon id="iron_energy_output_hatch" />
  <ItemIcon id="gold_energy_output_hatch" />
  <ItemIcon id="diamond_energy_output_hatch" />
  <ItemIcon id="netherite_energy_output_hatch" />
  <ItemIcon id="ultimate_energy_output_hatch" />
  <ItemIcon id="iron_fluid_input_hatch" />
  <ItemIcon id="gold_fluid_input_hatch" />
  <ItemIcon id="diamond_fluid_input_hatch" />
  <ItemIcon id="netherite_fluid_input_hatch" />
  <ItemIcon id="ultimate_fluid_input_hatch" />
  <ItemIcon id="iron_fluid_output_hatch" />
  <ItemIcon id="gold_fluid_output_hatch" />
  <ItemIcon id="diamond_fluid_output_hatch" />
  <ItemIcon id="netherite_fluid_output_hatch" />
  <ItemIcon id="ultimate_fluid_output_hatch" />
</ItemGrid>

Better hatches hold more. An energy hatch adds its capacity to the energy buffer of the machine.

| Tier | Slots × items | Fluid | Energy |
|---|---|---|---|
| Basic | <Number of="multiblocks.hatchItemSlots[0]" /> × <Number of="multiblocks.hatchItemsPerSlot[0]" /> | <Number of="multiblocks.hatchFluidCapacity[0]" unit="mB" /> | none |
| Iron | <Number of="multiblocks.hatchItemSlots[1]" /> × <Number of="multiblocks.hatchItemsPerSlot[1]" /> | <Number of="multiblocks.hatchFluidCapacity[1]" unit="mB" /> | <Number of="multiblocks.hatchEnergyCapacity[1]" unit="FE" /> |
| Gold | <Number of="multiblocks.hatchItemSlots[2]" /> × <Number of="multiblocks.hatchItemsPerSlot[2]" /> | <Number of="multiblocks.hatchFluidCapacity[2]" unit="mB" /> | <Number of="multiblocks.hatchEnergyCapacity[2]" unit="FE" /> |
| Diamond | <Number of="multiblocks.hatchItemSlots[3]" /> × <Number of="multiblocks.hatchItemsPerSlot[3]" /> | <Number of="multiblocks.hatchFluidCapacity[3]" unit="mB" /> | <Number of="multiblocks.hatchEnergyCapacity[3]" unit="FE" /> |
| Netherite | <Number of="multiblocks.hatchItemSlots[4]" /> × <Number of="multiblocks.hatchItemsPerSlot[4]" /> | <Number of="multiblocks.hatchFluidCapacity[4]" unit="mB" /> | <Number of="multiblocks.hatchEnergyCapacity[4]" unit="FE" /> |
| Ultimate | <Number of="multiblocks.hatchItemSlots[5]" /> × <Number of="multiblocks.hatchItemsPerSlot[5]" /> | <Number of="multiblocks.hatchFluidCapacity[5]" unit="mB" /> | <Number of="multiblocks.hatchEnergyCapacity[5]" unit="FE" /> |

Each tier is crafted from the one before it. A Fluid Hatch keeps its fluid. The tier has no effect on a Flux Vault, a
Stratum Tank or a Depot.

## <a name="redstone-hatch" />Redstone Hatch

In **Control** mode, a redstone signal at the hatch works like a signal at the controller. In the other modes, the
hatch outputs a signal. It can show that the machine is working, how full its energy buffer is, or the size of the black
hole in a [Containment Cell](containment-cell.md).

## Add-Ons

Some multiblocks accept add-ons. An add-on is a block that gives the machine a new function. Place it like a hatch:
sneak and right-click a casing with the add-on in your hand.

| Add-on | Machine | Function |
|---|---|---|
| <ItemLink id="collision_timer" /> | [Particle Collider](collision-speed.md) | Sets the speed for each recipe |

## Troubleshooting

<Status ids="no_item_input_hatch, no_item_output_hatch, no_room.hatch, filtered, hatch_taken" />

## Crafting

<Row>
<RecipeFor id="item_input_hatch" />
<RecipeFor id="iron_item_input_hatch" />
<RecipeFor id="redstone_hatch" />
</Row>
