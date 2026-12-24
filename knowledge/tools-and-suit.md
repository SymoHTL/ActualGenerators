---
name: tools-and-suit
description: "The Tuning Drill, the Arc Cutter, the Arc Caster and the Arc Suit as built: one crystal that is battery and grade, how a drill takes its other blocks and what the outline draws, how a tree is told from the house beside it (and the fresh leaves that say one step too many), the arc, what the suit puts on its wearer and when it is paid for, the windows of an item, the measured cost, and what the tests caught"
metadata:
  type: project
---

# The tools and the Arc Suit

LIVING: when the code changes, this file changes in the same commit. Symo's picks are in
`design/world-storage-tools.md` sections 6 and 7, what was decided for him in section 11. The rules stand in
`.claude/rules/items.md` beside their gates. Package `item/gear/`.

## One crystal, battery and grade

`GearPower` is the one place that knows the crystal: slot 0 of the component `SLOTS`, modules from slot 1 on.
`grade` is its place in `ModItems.fluxCrystals()`, `liveGrade` the same or -1 when what is left is less than
`Gear.least` (one block, one shot, for the suit 1 FE), so nothing is ever done for less than it costs; every number is
`GearStats.<what>(grade)` out of the config section `gear`. `door` is the FE capability: it takes at the
crystal's own rate and never gives, so no machine drains a tool. The picture is one model a crystal
(`GearPower.SHOWN_CRYSTAL`), as the Flux Coupler has it. A Crystal Charger takes crystals and no tools.

## The Tuning Drill

`DrillReach.alongWith` answers which blocks go with the one that is hit; the server breaks by it
(`TuningDrillItem.mineBlock`, and `hitInCreative`, since the game never asks `mineBlock` there) and the client draws it
(`DrillOutline`, asked again when the look, the setting or the crouch changes and else every four ticks). Each block
goes through `gameMode.destroyBlock`, so claims, Silk Touch, statistics and other mods' events see a player's break. The
tuning is a component with sixteen kinds, the most cut first; the one cut least gives way to a new kind.

## A tree and the house beside it

`world/TreeFeller` serves the Arc Cutter and the Harvester. A tree is read from its leaves down
(`ownLogs`): logs with leaves on them, then the wood under them, and aside only among the leaves and at most four
logs on. Found while testing it against ten kinds of tree the game grows, sixty seeds each:

- **Leaves of a tree that has just grown can say one step too many.** The game's own pass over a new tree
  (`TreeFeature.updateLeaves`) can visit a leaf twice, the second time from farther off, and in an order that hangs on
  where the tree stands. The number is put right only when something beside the leaf changes. So a leaf belongs to the
  tree when it says as many steps as the way to it, or more; asked for exactly as many, 38 leaves of one oak stayed in the air.
- **Some trees have leaves that hang on nothing** (an azalea's): they say 7 from the start and fall by
  themselves. Nobody has to cut those.
- **A log laid into the leaves looks like a branch**, and the leaves beside it say 1 a tick later. Nothing tells the two
  apart. So it goes with the tree, and so do four logs on from it, but not the house behind it.
- **A post under such a log looks like the trunk under a crown** and goes down to the ground with it; the guide says to
  keep a house of the same wood clear of the leaves.
- **A trunk leans, and following it is what lets a house in.** Slantwise down cost nothing at first, and so did the
  layer of four that moves over under a leaning trunk of four. Four ways a house went with it, all of 2026-12-23: a beam
  on two posts two logs farther than four, a sloping roof and a wall two logs thick to their ends
  (`GearTests.aRoofAndAThickWallGoNoFartherThanABranch`), a whole wall against the bare trunk of a dark oak, a floor of
  logs around a foot (`GearTests.aWallAtATrunkOfFourAndAFloorAroundAFootStay`). Now every step but straight up and down
  is one of the four; slantwise goes only from a log with neither wood nor earth under it onto one with no log over it,
  and a trunk of four leans only where there are not four straight below it.
  Four and not three: with three, one log of one cherry tree in sixty was left standing. With four, and leaning counted,
  two hundred trees of every kind came down whole (2026-12-24; the test grows six of each). A tree of another mod's that
  leans more than four times keeps its foot and is cut log by log.
- What touches the bare trunk from the side is never reached, whatever stands on earth there.
- A test of a house in the leaves ties it to the trunk with logs: wood that touches only leaves is never looked at, and
  such a test was green with the defect in it.

Mangroves and the fungi of the Nether are no trees here: no log on earth, or no leaves.

## The Arc Caster

The first target is what the player aims at (`ProjectileUtil`, blocks stop it, no chunk is loaded for it); from there the
arc goes to the nearest monster in sight within eight blocks, and what a monster is, `ArcPylonBlockEntity.isMonster`
says. Every target is asked for with the event a sword raises. The picture is the pylon's `ArcPayload`. Under a Tesla
Array's storm (`TeslaArrayBlockEntity.stormAt`) the shot is free.

## The Arc Suit

`ArcSuit.refresh` puts seven attribute modifiers on the player, on an equipment change and once a second from the
worn chestplate's `inventoryTick`; it compares before it writes, so a second in which nothing changed costs seven
comparisons. They are transient: nothing of it is saved on the player. The pieces themselves have leather's armour, and
the crystal adds what is missing to the grade's. The game asks nobody about a fall of a player who may fly
(`Player.causeFallDamage`), so with the Flight Module at work the Damper is never paid. A hit is paid for after it (`LivingDamageEvent.Post`) by the suit's share
of what armour took off. Sight is night vision without icon or bubbles, and only that one is taken away again.

## The windows

`GearMenu` is one window for all seven, `ItemContents` the container that writes through to the item (the Flux
Coupler's too). An item's own slot is a `LockedSlot`. That was not enough: a number key over another slot trades that one
with the tool's, and the game asks only the slot under the pointer. The Filter's and the coupler's windows had the
same hole; a walker over every item that opens a window holds it shut.

## Cost

A drill on 3x3 looks at 9 blocks a swing, on vein at most 64 x 26. The client asks the same at most every four ticks, only
with a drill in the hand. The largest jungle trees, about 120 logs and 290 leaves, fall in one tick of 4 to 13 ms (the `[perf]` row
of `GearTests.theLargestTreeIsFelledWithinATick`), most of it the game's own breaking of 120 logs.
