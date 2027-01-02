---
navigation:
  title: Arc Pylon
  parent: world/index.md
  icon: actualgenerators:arc_pylon
  position: 40
item_ids:
  - actualgenerators:arc_pylon
---

# Arc Pylon

The Arc Pylon kills mobs in its [area](index.md) with electric arcs. It collects their drops and experience.
Place it where mobs spawn and supply it with energy.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:arc_pylon" x="0" y="0" z="0" p:facing="north" p:half="lower" />
  <Block id="actualgenerators:arc_pylon" x="0" y="1" z="0" p:facing="north" p:half="upper" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="arc_pylon">
  <Fact label="Default area" text="5×5×5 around it" />
  <Fact label="Damage" of="arc_pylon.damage" />
  <Fact label="Mobs per arc" of="arc_pylon.mobsPerArc" />
  <Fact label="Time per arc" of="arc_pylon.baseTicks" unit="ticks" />
  <Fact label="Energy use" of="energy_tiers.energyPerTick[1]" unit="FE/t" />
  <Fact label="Tank" of="arc_pylon.tank / 1000" unit="buckets" />
</Facts>
</Row>

An arc hits the nearest mob and then jumps to other mobs in the area. Each jump deals
<Number of="arc_pylon.keptPerJumpPermille / 10" />% of the previous damage. Arcs pass through walls.

Stack and Tier Upgrades create several arcs at the same time.

## Targets

Click the mode button to choose the targets. The default mode is **Hostile mobs only**.

**The modes "Everything" and "Players only" also hit you.** Players in Creative Mode take no damage.

For single types of mobs, put a [Filter](index.md) into the first Filter slot. Right-click it, click **Add an entry** and
then **Mob**, and choose a mob from the list. You can also sneak and right-click a mob with the Filter to add it.

Set an entry to **Block** to protect a type of mob. Add the tag `c:bosses` to attack all bosses.

## Drops and Experience

Mobs drop the same items as if a player had killed them. The items go into the slots of the Arc Pylon. It stops
attacking mobs when the slots are full.

Put a Filter into the second Filter slot to choose which drops it keeps. **Drops that this Filter does not allow are
destroyed.** Experience is always kept.

The experience goes into the tank as Liquid Experience. Each experience point gives
<Number of="arc_pylon.experienceMillibuckets" unit="mB" />. Open the window and click the tank with an
empty hand to receive the experience.

Pipes and [Logic Pads](../logic-pads/index.md) can move the Liquid Experience into other tanks. It also works with
other mods that support liquid experience.

## Troubleshooting

<Status ids="no_target, no_power, no_room, filter_leaves_nothing, pvp_off, claimed" />

## Crafting

<RecipeFor id="arc_pylon" />

## See also

- [A Mob Farm](../tutorials/mob-farm.md)
- [World Machines](index.md)
