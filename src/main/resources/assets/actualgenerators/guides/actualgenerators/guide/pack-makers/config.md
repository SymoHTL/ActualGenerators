---
navigation:
  title: Config Files
  parent: pack-makers/index.md
  position: 10
---

# Config Files

| File | Contents |
|---|---|
| `config/actualgenerators-server.toml` | All balance numbers |
| `config/actualgenerators-client.toml` | Display and sound settings of each player |

- On a multiplayer server, only the server file of the server is used. Players receive its values when they join.
- To use different values in one world, copy the server file into the `serverconfig` folder of that world.
- The comments in the files explain each key and give its unit.
- Most lists have one entry per tier, and the first entry is for a machine without a tier upgrade. In `gear`, most lists have one
  entry per Flux Crystal.
- An update of the mod does not change values in an existing file. Delete a key to get its new default.
- The guide reads its numbers from the server file, so it shows your values.

## Sections of the Server File

| Section | Contents |
|---|---|
| `machines` | Upgrades, tiers, warm-up, slot size |
| `energy_tiers` | Energy use of the five energy tiers |
| One section per generator | Output, energy buffer, transfer |
| One section per processing machine | Energy buffer, energy tier, heat, height |
| `multiblocks` | Building speed, hatch capacities |
| `world_machines` | Area, batch size and limits of all four World Machines |
| `block_shifter`, `pump`, `harvester`, `arc_pylon` | Settings of one World Machine |
| `flux_vault`, `stratum_tank`, `depot`, `crate`, `surge_bank` | Capacity and size |
| `stores` | Size factor and Storage Rings of the Flux Vault, the Stratum Tank and the Depot |
| One section per Flux Crystal | Capacity, transfer |
| `crystal_charger`, `flux_coupler` | Charging speed |
| `gear` | Tools, the Arc Suit and their modules |
| `logic_pads` | Range, speed per tier, energy cost |
| `statistics` | What networks and stores count |
| `corium` | Damage |
| `black_hole` | Black holes, the Containment Cell and the Slingshot |

## Energy Tiers

`energy_tiers.energyPerTick` lists the energy use of one operation. The key `energyTier` of a machine selects the tier.

| Tier | Energy use | Machines by default |
|---|---|---|
| 1 | <Number of="energy_tiers.energyPerTick[0]" unit="FE/t">20 FE/t</Number> | Resonance Crusher, Block Shifter, Pump, Harvester |
| 2 | <Number of="energy_tiers.energyPerTick[1]" unit="FE/t">100 FE/t</Number> | Arc Pylon |
| 3 | <Number of="energy_tiers.energyPerTick[2]" unit="FE/t">500 FE/t</Number> | Electric Blast Furnace, Refinery, Chemical Reactor, Drilling Rig |
| 4 | <Number of="energy_tiers.energyPerTick[3]" unit="FE/t">5,000 FE/t</Number> | Growth Chamber |
| 5 | <Number of="energy_tiers.energyPerTick[4]" unit="FE/t">50,000 FE/t</Number> | Particle Collider |

## Common Changes

| Goal | Key |
|---|---|
| Reduce the server load of World Machines | Lower `world_machines.maxWorkPerTick` and `maxWorkPerTickOfAll` |
| Make item and fluid transfers free | Set `logic_pads.energyPerItem` and `energyPerBucket` to 0 |
| Change the base range of networks | `logic_pads.baseRange` |
| Limit what one click of a Config Card changes | Lower `logic_pads.areaBlocks`, `areaPads` and `cardMachines` |
| Allow larger stores | `maxSize` in `flux_vault`, `stratum_tank` and `depot`, up to 15 |
| Change what large stores and Storage Rings are worth | `stores.largestSizeFactor` and `stores.ringFactors` |
| Stop Surge Banks from losing energy | Set `surge_bank.leakPermillePerSecond` to 0 |
| Make the Growth Chamber ignore vibrations | Set `growth_chamber.quietRadius` to 0 |
| Turn off the effect of Ore Maps | Set `drilling_rig.oreMapBonus` to 0 |
| Give every Geothermal Fissure Tap the same amount of brine per FE | Set `geothermal_tap.brineAreaPower` to 2 |
| Make Corium harmless | Set `corium.damagePerHit` to 0 |
| Record statistics all the time | Set `statistics.alwaysCount` to true |

## Client File

| Section | Contents |
|---|---|
| `overlay` | What the Linking Tool draws in the world |
| `storm` | Cloud, rain and lightning of the Tesla Array |
| `black_hole` | How a black hole is drawn |
| `sounds` | Volume of the machines |
