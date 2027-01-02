---
navigation:
  title: Surge Bank
  parent: storage/index.md
  icon: actualgenerators:surge_bank
  position: 10
item_ids:
  - actualgenerators:surge_bank
---

# Surge Bank

The Surge Bank is a fast energy buffer. It stores FE for machines that need a lot of energy for a short time.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:surge_bank" x="0" y="0" z="0" p:facing="north" />
  <DiamondAnnotation pos="0.5 0.5 0" color="#ff8800">
    The front outputs energy.
  </DiamondAnnotation>
  <DiamondAnnotation pos="0 0.5 0.5" color="#00aaff">
    The other sides accept energy.
  </DiamondAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="surge_bank">
  <Fact label="Capacity" of="surge_bank.capacity" unit="FE" />
  <Fact label="Transfer" of="surge_bank.transferRate" unit="FE/t" />
</Facts>
</Row>

By default, the front outputs energy and all other sides accept energy. You can change this in the
[side configuration](../machines/sides.md).

Surge Banks that touch each other share their energy.

## Energy Loss

If a Surge Bank is not used for <Number of="surge_bank.leakIdleTicks" unit="ticks" />, it starts to lose
<Number of="surge_bank.leakPermillePerSecond / 200" />% of its energy per tick.

Use a [Flux Vault](flux-vault.md) to store energy for a long time.

**A Surge Bank loses all its energy when you break it or pick it up with a Wrench.**

## Crafting

<RecipeFor id="surge_bank" />

## See also

- [Powering a Room of Machines](../tutorials/powering-machines.md)
- [Flux Vault](flux-vault.md)
