---
navigation:
  title: Config Card
  parent: tools/index.md
  icon: actualgenerators:config_card
  position: 30
item_ids:
  - actualgenerators:config_card
---

# Config Card

The Config Card copies the setup of one machine to other machines. It copies [Logic Pads](../logic-pads/sharing-setups.md)
too.

<ItemImage id="config_card" scale="4" />

## Copying a Machine

1. Sneak and right-click the machine you want to copy.
2. Right-click another machine with the card. A window opens.
3. Choose **This one** or **All connected**, then click **Set Up**.

[A Wall of Machines](../tutorials/machine-wall.md) shows an example and explains the window.

If you hold the card in your off hand, every machine of this type that you place is set up immediately.

## Copied Settings

| Setting | Machines |
|---|---|
| Side configuration, auto-input and auto-output | All machines with sides |
| Redstone mode | All machines |
| Upgrades and tier | All machines with upgrade slots |
| Learned recipes | Resonance Crusher |
| Area and mode | [World machines](../world/index.md) |
| Learned block types | Block Shifter |
| Selected size | [Multiblocks](../multiblocks/index.md) |
| Filter | [World machines](../world/index.md), [Hatches](../multiblocks/hatches.md) |
| Redstone signal | [Hatches](../multiblocks/hatches.md) |
| Network, <ItemLink id="link_range_upgrade" /> and <ItemLink id="unbound_link_card" /> | [Energy Injector](../logic-pads/energy-injector.md) |

Each copied Filter uses up a blank <ItemLink id="filter" />.

Tools, books, Ore Maps and blocks in the slots of a machine are not copied. The window lists what is not on the card.

On a different type of machine, the card applies the settings that both machines have.

## Using Items from an ME or RS System

Upgrades, Filters and Logic Pads come from your inventory first. A linked card takes the rest from your storage system.

- **Applied Energistics 2:** Put the card into the link slot of a Wireless Access Point.
- **Refined Storage:** Sneak and right-click a block of the network with the card.

You must be in wireless range of the system. The tooltip of the card shows the link.

## Clearing the Card

| Action | Effect |
|---|---|
| Right-click the air | Clears the setup. The link stays. |
| Sneak and right-click the air | Removes the link. The setup stays. |

## Crafting

<RecipeFor id="config_card" />

## See also

- [One Setup for Many Machines](../tutorials/copying-pads.md)
- [Sides](../machines/sides.md)
