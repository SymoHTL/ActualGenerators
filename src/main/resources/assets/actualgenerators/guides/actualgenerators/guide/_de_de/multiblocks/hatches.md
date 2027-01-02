---
navigation:
  title: Luken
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
translated_from: "5b232592"
---

# Luken

Luken bringen Items, Fluide und Energie in einen Multiblock hinein und wieder heraus. Eingabeluken haben einen blauen
Pfeil, Ausgabeluken einen orangefarbenen.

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

## Luken einbauen

Nimm eine Luke in die Hand, schleiche und klicke mit rechts auf ein Gehäuse. Die Luke ersetzt das Gehäuse. Du kannst
mehrere Luken derselben Art einbauen. Jede Maschine nimmt aber nur die Arten an, die sie nutzt.

Depots und Schichttanks nehmen auch [Lager-Erweiterungen](../storage/add-ons.md) an. Du baust sie genauso ein.

Eine Eingabeluke wird zur Ausgabeluke, wenn du sie in eine Werkbank legst. Umgekehrt geht es genauso.

Wenn sich zwei Multiblöcke eine Wand teilen, arbeitet eine Luke in dieser Wand nur für einen von ihnen. Gib jeder
Maschine ihre eigenen Luken.

## Luken anschließen

Rohre, Trichter und Logik-Pads funktionieren an jeder Außenseite einer Luke. Klicke mit rechts auf die Luke, um ihre
Seiten einzustellen. Dort schaltest du auch **Auto-Eingang** oder **Auto-Ausgang** ein und kannst einen
<ItemLink id="filter" /> einlegen.

![Das Fenster einer Item-Eingabeluke](../pictures/hatch-window.png)

## <a name="tiers" />Stufen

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

Bessere Luken fassen mehr. Eine Energieluke vergrößert den Energiepuffer der Maschine um ihr Fassungsvermögen.

| Stufe | Slots × Items | Fluid | Energie |
|---|---|---|---|
| Einfach | <Number of="multiblocks.hatchItemSlots[0]" /> × <Number of="multiblocks.hatchItemsPerSlot[0]" /> | <Number of="multiblocks.hatchFluidCapacity[0]" unit="mB" /> | keine |
| Eisen | <Number of="multiblocks.hatchItemSlots[1]" /> × <Number of="multiblocks.hatchItemsPerSlot[1]" /> | <Number of="multiblocks.hatchFluidCapacity[1]" unit="mB" /> | <Number of="multiblocks.hatchEnergyCapacity[1]" unit="FE" /> |
| Gold | <Number of="multiblocks.hatchItemSlots[2]" /> × <Number of="multiblocks.hatchItemsPerSlot[2]" /> | <Number of="multiblocks.hatchFluidCapacity[2]" unit="mB" /> | <Number of="multiblocks.hatchEnergyCapacity[2]" unit="FE" /> |
| Diamant | <Number of="multiblocks.hatchItemSlots[3]" /> × <Number of="multiblocks.hatchItemsPerSlot[3]" /> | <Number of="multiblocks.hatchFluidCapacity[3]" unit="mB" /> | <Number of="multiblocks.hatchEnergyCapacity[3]" unit="FE" /> |
| Netherit | <Number of="multiblocks.hatchItemSlots[4]" /> × <Number of="multiblocks.hatchItemsPerSlot[4]" /> | <Number of="multiblocks.hatchFluidCapacity[4]" unit="mB" /> | <Number of="multiblocks.hatchEnergyCapacity[4]" unit="FE" /> |
| Ultimativ | <Number of="multiblocks.hatchItemSlots[5]" /> × <Number of="multiblocks.hatchItemsPerSlot[5]" /> | <Number of="multiblocks.hatchFluidCapacity[5]" unit="mB" /> | <Number of="multiblocks.hatchEnergyCapacity[5]" unit="FE" /> |

Jede Stufe wird aus der vorigen hergestellt. Eine Fluidluke behält dabei ihr Fluid. Beim Fluxtresor, Schichttank und Depot
spielt die Stufe keine Rolle.

## <a name="redstone-hatch" />Redstone-Luke

Im Modus **Steuerung** wirkt ein Redstone-Signal an der Luke wie ein Signal am Controller. In den anderen Modi gibt die
Luke ein Signal aus. Es zeigt zum Beispiel, ob die Maschine arbeitet oder wie voll ihr Energiepuffer ist. An einer
[Eindämmungszelle](containment-cell.md) zeigt es die Größe des Schwarzen Lochs.

## Erweiterungen

Manche Multiblöcke nehmen Erweiterungen an. Eine Erweiterung ist ein Block, mit dem die Maschine eine neue Funktion
bekommt. Du baust sie wie eine Luke ein: Nimm sie in die Hand, schleiche und klicke mit rechts auf ein Gehäuse.

| Erweiterung | Maschine | Funktion |
|---|---|---|
| <ItemLink id="collision_timer" /> | [Teilchenbeschleuniger](collision-speed.md) | Stellt die Geschwindigkeit für jedes Rezept ein |

## Problemlösung

<Status ids="no_item_input_hatch, no_item_output_hatch, no_room.hatch, filtered, hatch_taken" />

## Herstellung

<Row>
<RecipeFor id="item_input_hatch" />
<RecipeFor id="iron_item_input_hatch" />
<RecipeFor id="redstone_hatch" />
</Row>
