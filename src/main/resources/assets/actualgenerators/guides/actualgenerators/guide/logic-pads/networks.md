---
navigation:
  title: Networks
  parent: logic-pads/index.md
  icon: actualgenerators:linking_tool
  position: 20
item_ids:
  - actualgenerators:linking_tool
  - actualgenerators:link_range_upgrade
  - actualgenerators:unbound_link_card
item_sections:
  reach: [link_range_upgrade, unbound_link_card]
---

# Networks

Logic Pads only send to pads on the same network. You create networks and add pads to them with the Linking Tool.

## Joining a Network

1. Right-click a pad or an <ItemLink id="energy_injector" /> with the Linking Tool.
2. To create a network, type a name and click **Create**. To join one, click it in the list.
3. Right-click the next pad and press Enter to add it to the same network.

![The list of networks](../pictures/network-picker.png)

To leave a network, open the pad and right-click the network's name twice.

While you hold the Linking Tool, you see nearby pads and the names of their networks through walls.

## Access

A new network is private. To change this, open a pad and click the network's name.

| Setting | Who can use the network |
|---|---|
| **Private** | You and the players you invite |
| **Team** | Your FTB team and the players you invite (requires FTB Teams) |
| **Public** | Everyone |

## <a name="reach" />Reach

The center of a network is the average position of its pads. Pads that are too far from the center stop working.
Upgrades in an Energy Injector on the network extend the reach. Each Link Range Upgrade doubles it.

| Upgrades | Reach |
|---|---|
| None | <Number of="logic_pads.baseRange" unit="blocks" /> |
| 1 Link Range Upgrade | <Number of="logic_pads.baseRange * 2" unit="blocks" /> |
| 4 Link Range Upgrades | <Number of="logic_pads.baseRange * 16" unit="blocks" /> |
| <Number of="logic_pads.maxRangeUpgrades" /> Link Range Upgrades | The whole dimension |
| 1 Unbound Link Card | All dimensions |

If a network has several Energy Injectors, only the longest reach among them counts. Pads and Energy Injectors only
work while their chunks are loaded.

## Crafting

<Row>
<RecipeFor id="linking_tool" />
<RecipeFor id="link_range_upgrade" />
<RecipeFor id="unbound_link_card" />
</Row>

## See also

- [Your First Network](../start/first-network.md)
- [Channels](channels.md)
