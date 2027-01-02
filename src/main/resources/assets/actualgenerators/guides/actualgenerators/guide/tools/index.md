---
navigation:
  title: Tools and the Arc Suit
  icon: actualgenerators:tuning_drill
  position: 90
---

# Tools and the Arc Suit

These tools help you build, mine and fight. Some of them use energy.

| Item | What it does |
|---|---|
| <ItemLink id="wrench" /> | Rotates machines and picks them up |
| <ItemLink id="hammer" /> | Makes dusts in a crafting grid |
| <ItemLink id="config_card" /> | Copies the setup of machines and Logic Pads |
| <ItemLink id="tuning_drill" /> | Powered pickaxe and shovel |
| <ItemLink id="arc_cutter" /> | Powered axe and shears |
| <ItemLink id="arc_caster" /> | Powered ranged weapon |
| [Arc Suit](arc-suit.md) | Powered armor |
| <ItemLink id="slingshot" /> | Shoots pebbles at a black hole |

## Installing a Flux Crystal

The powered tools and the Arc Suit need a [Flux Crystal](../storage/flux-crystals.md). The crystal is their
battery, and a better crystal also makes them stronger.

Pick up a crystal in your inventory and right-click the tool with it. For the Arc Suit, use the chestplate.

## Settings

Press <KeyBind id="key.actualgenerators.gear" /> to open the settings of the tool in your hand or of the Arc Suit.
You can also sneak and right-click the air with a tool. You can change the crystal, the
[modules](tool-modules.md) and the modes there.

## Energy Use

Better crystals do not last longer. They make the tools faster and stronger instead.

| Action | Uses per full crystal |
|---|---|
| Mining a block or hitting a mob | <Number of="1000000 / gear.blockShare" /> |
| Shooting the Arc Caster | <Number of="1000000 / gear.shotShare" /> |

You can charge a tool with a [Flux Coupler](../storage/flux-coupler.md), an <ItemLink id="uplink_module" /> or a
charger from another mod. The Crystal Charger only accepts the crystal itself.

## Durability and Enchantments

Powered tools and the Arc Suit never break. They accept the normal enchantments for their type, except Unbreaking
and Mending. The Arc Caster accepts no enchantments.

## See also

- [Charging Tools Wirelessly](../tutorials/wireless-charging.md)
- [Tool Modules](tool-modules.md)
- [Suit Modules](suit-modules.md)
