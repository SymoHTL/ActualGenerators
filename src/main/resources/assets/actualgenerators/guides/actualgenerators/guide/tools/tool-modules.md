---
navigation:
  title: Tool Modules
  parent: tools/index.md
  icon: actualgenerators:booster_module
  position: 90
item_ids:
  - actualgenerators:booster_module
  - actualgenerators:magnet_module
  - actualgenerators:wide_field_module
  - actualgenerators:induction_module
  - actualgenerators:seeder_module
  - actualgenerators:live_edge_module
  - actualgenerators:focus_module
  - actualgenerators:stun_module
  - actualgenerators:uplink_module
item_sections:
  modules: [booster_module, magnet_module, wide_field_module, induction_module, seeder_module, live_edge_module,
    focus_module, stun_module]
  uplink: [uplink_module]
---

# Tool Modules

Tool modules improve the [Tuning Drill](tuning-drill.md), the [Arc Cutter](arc-cutter.md) and the
[Arc Caster](arc-caster.md).

To install a module, pick it up in your inventory and right-click the tool with it. You can turn every module on or
off in the settings (<KeyBind id="key.actualgenerators.gear" />).

Better Flux Crystals give a tool more module slots. A tool accepts each module only once.

## <a name="modules" />Modules

The percentages refer to the capacity of the crystal. A plus sign means that each action uses more energy than normal.

| Module | Tools | Effect | Energy |
|---|---|---|---|
| <ItemLink id="booster_module" /> | All | Mines <Number of="(gear.boosterSpeed - 1000) / 10" />% faster. The Arc Caster shoots every <Number of="gear.boosterCasterTicks" unit="ticks" /> | +<Number of="gear.boosterCosts" />% |
| <ItemLink id="magnet_module" /> | All | Moves drops and experience into your inventory | 1% per <Number of="10000 / gear.pullShare" unit="uses" /> |
| <ItemLink id="wide_field_module" /> | Drill | Mines <Number of="gear.wideFieldBlocks" />×<Number of="gear.wideFieldBlocks" /> blocks, or veins of up to <Number of="gear.wideFieldVein" unit="blocks" /> | None |
| <ItemLink id="wide_field_module" /> | Caster | <Number of="gear.wideFieldJumps" /> more targets and jumps of up to <Number of="gear.wideFieldJumpBlocks" unit="blocks" /> | +<Number of="gear.wideFieldCosts" />% |
| <ItemLink id="induction_module" /> | Drill | Smelts the drops. Does not work with Silk Touch | 1% per <Number of="10000 / gear.smeltShare" unit="items" /> |
| <ItemLink id="seeder_module" /> | Cutter | Replants the saplings | 1% per <Number of="10000 / gear.saplingShare" unit="saplings" /> |
| <ItemLink id="live_edge_module" /> | Caster | <Number of="gear.liveEdgeTargets" /> more targets and <Number of="(gear.liveEdgeDamage - 1000) / 10" />% more damage | +<Number of="gear.liveEdgeCosts" />% |
| <ItemLink id="focus_module" /> | Caster | <Number of="gear.focusDamage / 1000" />× damage, but only one target | +<Number of="gear.focusCosts" />% |
| <ItemLink id="stun_module" /> | Caster | Stuns targets for <Number of="gear.stunTicks" unit="ticks" /> | 1% per <Number of="10000 / gear.stunShare" unit="targets" /> |
| <ItemLink id="uplink_module" /> | All | Charges the tool in your hand wirelessly | None |

You cannot use the Focus Module together with the Area Module or the Live Edge Module.

## <a name="uplink" />Uplink Module

The Uplink Module takes energy from the [Energy Injectors](../logic-pads/energy-injector.md) in your networks. You
must be within the reach of the network and in the same dimension as an Energy Injector. It also works in the
[Flux Coupler](../storage/flux-coupler.md).

## Crafting

<Row>
<RecipeFor id="booster_module" />
<RecipeFor id="magnet_module" />
</Row>
<Row>
<RecipeFor id="wide_field_module" />
<RecipeFor id="induction_module" />
</Row>
<Row>
<RecipeFor id="seeder_module" />
<RecipeFor id="live_edge_module" />
</Row>
<Row>
<RecipeFor id="focus_module" />
<RecipeFor id="stun_module" />
</Row>
<RecipeFor id="uplink_module" />

## See also

- [Charging Tools Wirelessly](../tutorials/wireless-charging.md)
- [Suit Modules](suit-modules.md)
