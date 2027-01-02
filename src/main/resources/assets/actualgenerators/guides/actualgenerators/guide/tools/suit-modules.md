---
navigation:
  title: Suit Modules
  parent: tools/index.md
  icon: actualgenerators:flight_module
  position: 80
item_ids:
  - actualgenerators:sight_module
  - actualgenerators:breather_module
  - actualgenerators:feeder_module
  - actualgenerators:purifier_module
  - actualgenerators:flight_module
  - actualgenerators:shield_module
  - actualgenerators:long_reach_module
  - actualgenerators:servo_module
  - actualgenerators:fins_module
  - actualgenerators:heat_guard_module
  - actualgenerators:damper_module
  - actualgenerators:spring_module
  - actualgenerators:soft_soles_module
item_sections:
  modules: [sight_module, breather_module, feeder_module, purifier_module, flight_module, shield_module,
    long_reach_module, servo_module, fins_module, heat_guard_module, damper_module, spring_module, soft_soles_module]
---

# Suit Modules

Suit modules add abilities to the [Arc Suit](arc-suit.md). Each module fits into one piece.

To install a module, pick it up in your inventory and right-click the piece with it. You can turn every module on
or off in the settings (<KeyBind id="key.actualgenerators.gear" />).

## <a name="modules" />Modules

The percentages refer to the capacity of the crystal. A time shows how long a full crystal lasts.

| Module | Piece | Effect | Energy |
|---|---|---|---|
| <ItemLink id="sight_module" /> | Helmet | Night Vision | <Number of="floor(1000000 / gear.moduleShare / 1200)" unit="minutes" /> |
| <ItemLink id="breather_module" /> | Helmet | Water Breathing | <Number of="floor(1000000 / gear.moduleShare / 1200)" unit="minutes" /> |
| <ItemLink id="feeder_module" /> | Helmet | Eats food from your inventory | 1% per <Number of="10000 / gear.feedShare" unit="food items" /> |
| <ItemLink id="purifier_module" /> | Helmet | Protects you from Poison, Wither, Blindness, Nausea and Hunger | 1% per <Number of="10000 / gear.cureShare" unit="effects" /> |
| <ItemLink id="flight_module" /> | Chestplate | Creative Flight | <Number of="floor(1000000 / gear.flightShare / 1200 + 0.5)" unit="minutes" /> |
| <ItemLink id="shield_module" /> | Chestplate | Prevents death once every <Number of="gear.undyingRestTicks / 20" unit="seconds" /> | <Number of="gear.undyingShare / 10000" />% per use |
| <ItemLink id="long_reach_module" /> | Chestplate | +<Number of="gear.longReachBlocks" unit="blocks" /> of reach | 1% per <Number of="10000 / gear.reachShare" unit="uses" /> |
| <ItemLink id="servo_module" /> | Leggings | More walking speed, sprinting speed and step height | <Number of="floor(1000000 / gear.moduleShare / 1200)" unit="minutes" /> |
| <ItemLink id="fins_module" /> | Leggings | Faster swimming. Water, Soul Sand, honey and cobwebs do not slow you down | <Number of="floor(1000000 / gear.moduleShare / 1200)" unit="minutes" /> |
| <ItemLink id="heat_guard_module" /> | Leggings | No damage from fire and lava | 1% per <Number of="10000 / gear.heatShare" unit="half hearts" /> |
| <ItemLink id="damper_module" /> | Boots | No fall damage | 1% per <Number of="10000 / gear.fallShare" unit="blocks" /> |
| <ItemLink id="spring_module" /> | Boots | Jumps up to <Number of="gear.springBlocks" unit="blocks" /> high | 1% per <Number of="10000 / gear.leapShare" unit="extra blocks" /> |
| <ItemLink id="soft_soles_module" /> | Boots | Sculk Sensors and Wardens do not hear your steps | 1% per <Number of="10000 / gear.hushShare" unit="steps" /> |

## Good to Know

- **Flight stops when the crystal is empty, and you can die from the fall.** Check the energy before you fly.
- The Undying Module only works while the crystal has enough energy for one use. It does not work in the void.
- The Saturation Module never eats golden apples or harmful food.
- The Swiftness and Jump Boost Modules have sliders in the settings. Sneak to make a normal jump.

## Crafting

<Row>
<RecipeFor id="sight_module" />
<RecipeFor id="breather_module" />
</Row>
<Row>
<RecipeFor id="feeder_module" />
<RecipeFor id="purifier_module" />
</Row>
<Row>
<RecipeFor id="flight_module" />
<RecipeFor id="shield_module" />
</Row>
<Row>
<RecipeFor id="long_reach_module" />
<RecipeFor id="servo_module" />
</Row>
<Row>
<RecipeFor id="fins_module" />
<RecipeFor id="heat_guard_module" />
</Row>
<Row>
<RecipeFor id="damper_module" />
<RecipeFor id="spring_module" />
</Row>
<RecipeFor id="soft_soles_module" />

## See also

- [Arc Suit](arc-suit.md)
- [Tool Modules](tool-modules.md)
