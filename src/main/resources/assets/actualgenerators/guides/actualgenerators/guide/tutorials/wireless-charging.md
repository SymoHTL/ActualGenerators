---
navigation:
  title: Charging Tools Wirelessly
  parent: tutorials/index.md
  icon: actualgenerators:uplink_module
  position: 160
---

# Charging Tools Wirelessly

With an Uplink Module, a tool charges in your hand while you are near your Energy Injector.

You need:

- an <ItemLink id="uplink_module" />
- a <ItemLink id="tuning_drill" />, an <ItemLink id="arc_cutter" /> or an <ItemLink id="arc_caster" /> with a Flux
  Crystal
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />

## Setup

1. Place the Energy Injector beside a generator or energy storage.
2. Right-click the Energy Injector with the Linking Tool and create a network. You do not need any Logic Pads.
3. Open your inventory, pick up the Uplink Module and right-click the tool with it.
4. Hold the tool in your hand. It charges while you are within reach of the network.

Without upgrades, the reach is <Number of="logic_pads.baseRange" unit="blocks" />.
[Link Range Upgrades](../logic-pads/networks.md) in the Energy Injector extend it.

To see whether the tool is charging, press <KeyBind id="key.actualgenerators.gear" /> while you hold it.

## Charging Everything You Carry

A <ItemLink id="flux_coupler" /> with an Uplink Module charges every item in your inventory that stores energy.

1. Right-click with the Flux Coupler to open it.
2. Put a Flux Crystal into the left slot. An empty crystal works too.
3. Put the Uplink Module into the slot with the picture of the module.

The Flux Coupler works anywhere in your inventory.

## Troubleshooting

| You see | Solution |
|---|---|
| "No network in range" | Move closer to your network, or extend its reach. The network must be yours, or you must be a member. |
| "Injector low on FE" | Supply the Energy Injector with more energy. It keeps <Number of="gear.uplinkLeaves" />% for its pads. |
| "No crystal" | Put a Flux Crystal into the Flux Coupler. |

## See also

- [Flux Coupler](../storage/flux-coupler.md)
- [Tool Modules](../tools/tool-modules.md)
