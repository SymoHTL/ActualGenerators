---
navigation:
  title: World Machines
  icon: actualgenerators:block_shifter
  position: 66
item_ids:
  - actualgenerators:block_shifter
  - actualgenerators:pump
  - actualgenerators:harvester
  - actualgenerators:arc_pylon
  - actualgenerators:liquid_experience_bucket
---

# World Machines

Four machines that work in the world around them and not on what is in their slots: the
**Block Shifter** breaks and sets blocks, the **Pump** takes fluids, the **Harvester** cuts plants
and sows them again, the **Arc Pylon** strikes mobs.
Each has the [chassis](machines.md) of every machine: faces, redstone modes, the Config Card,
the four [upgrades](upgrades.md).

A new mode or area counts once you have left it alone for a second. So you can click through the
modes, or turn them with the mouse wheel, and nothing happens on the way.

## The area

Each works in a box. The **Area** tab on the window's right edge opens it: a size and an offset for
each axis of the world, west to east, down to up and north to south, and an eye that draws the box
in the world. A click on an arrow is one block, a right click or a shift-click four. Until you set
anything the box is a small one at the machine: the block in front of a Block Shifter, 5×5×5 under a
Pump, 5×3×5 round a Harvester and 5×5×5 round an Arc Pylon.

**A [tier](tiers.md) makes the largest area larger and lets the machine take more of it at once**; the
upgrades do the rest, as on any machine. It pays for each block it takes, so a bigger batch draws more FE.

| Tier | Longest edge, in blocks | Batch | With every upgrade in, a Harvester or Block Shifter takes |
|------|------|------|------|
| none | 5 | x1 | 9 a tick |
| iron | 9 | x2 | 18 a tick |
| gold | 13 | x4 | 36 a tick |
| diamond | 17 | x6 | 54 a tick |
| netherite | 25 | x10 | 90 a tick |
| ultimate | 33 | x14 | 126 a tick, for 204,120 FE/t |

A Pump moves half as many buckets, an Arc Pylon throws half as many arcs, but never more than there are mobs.

The offset goes as far as the edge does. Take the tier out and the machine works the part it
still can; put it back and the old box is back.

A machine that finds nothing to do goes to sleep. It wakes when a block in its box changes or a
plant in it grows, so a large box that is quiet costs the server next to nothing.

Everything they do to the world they do as the player who placed them, so in a claim that keeps
you out they stand still and say "Area is claimed". Only a Pump on Pump asks nobody, since it leaves
the pool as it is. The **Config Card** carries the area, the
setting and the kinds of block a Block Shifter knows.

A server can limit how many blocks they work in a tick, one machine and all together. What does not fit into one tick
follows in the next.

With **Auto-output** on what they take goes straight into the store, the pipe or the [Logic Pad](logic-pads.md)
at an output face, and only what finds no room there into their own slots (sixteen, a Pump has one) or their tank.
With those full they stand still and leave what is left where it is.

## Block Shifter

<BlockImage id="actualgenerators:block_shifter" scale="4" />

<RecipeFor id="actualgenerators:block_shifter" />

One button, three settings:

- **Break** takes the blocks out, from the top down.
- **Place** sets the blocks out of its three slots into free spots, from the bottom up, facing as a
  dispenser in its place would set them.
- **Swap** takes a block out and sets one of its own in the same place, in the same tick.

**The first block of a kind is as much work as four.** After that the machine knows the
kind and takes it at full speed. What it knows stays with it when it is broken or taken
down, and a Config Card adds it to what the next one knows.

It breaks like a netherite pickaxe. An enchanted book with **Silk Touch** or **Fortune** in its book
slot counts for every block it breaks, and is used up after 14,336 of them; the tooltip says how many
are left. Hoppers, pipes and pads fill the book slot as well, so with a chest of books it runs on
by itself. With an Ultimate Tier Upgrade a book never wears out.

It never takes a fluid, a block that cannot be broken, or one that holds something: chests and
machines are safe in its box. In Swap it leaves doors and other things two blocks tall alone.

Blocks to place go in at the top and what it broke comes out at the bottom, until you set the faces
otherwise. A bare one takes 9 ticks for a block and draws 20 FE/t.

## Pump

<BlockImage id="actualgenerators:pump" scale="4" />

<RecipeFor id="actualgenerators:pump" />

Two settings, for the two things a pool can be:

- **Pump** draws from a pool that never runs dry and leaves it as it is. That is water in a 2×2 or
  three in a row, where the game puts a source back whenever one is taken, or a pool of at least
  10,000 sources of anything, like a lava sea of the Nether. Over any other pool it says "Pool would
  run dry" and does nothing.
- **Drain** takes the pool away, from the top layer down. Put blocks into its slot and it sets one
  wherever a source was; leave the slot empty and it leaves air. A block that cannot stand there, like
  a torch over another hole, stays in the slot, and the window says "Cannot be placed" until you put
  in another. A block of two parts, like a door, does not go in.
  It dries waterlogged blocks too.

Its box is the hole under it until you set another. The tank holds 16 buckets, more with
a [tier](tiers.md) and [Stack upgrades](upgrades.md), and one fluid at a time. The fluid comes out of every face. A bare one
takes 18 ticks for a bucket and draws 20 FE/t.

## Harvester

<BlockImage id="actualgenerators:harvester" scale="4" />

<RecipeFor id="actualgenerators:harvester" />

It cuts what is ripe and sows it again in the same tick, with a seed out of the harvest:

- Crops, nether wart and cocoa go back to their first age.
- Sweet berries and glow berries are picked, and the plant stays.
- Melons and pumpkins are taken and the stem stays. The stem has to be in the box, and so has the fruit.
- Sugar cane, cactus and bamboo are cut down to their lowest block.
- **A tree comes down whole**, leaves and all, and the sapling that stood there is planted again, four
  for a trunk of 2×2. Only the lowest log has to be in the box. A mangrove's is up to seven blocks above its sapling, and its roots go with it. A tree has leaves that grew there:
  the wall of a log house is none, and a house that only touches the trunk stays. Logs of the same wood that
  touch the leaves look like branches: they go with the tree, and so do up to four logs on from them and what
  stands straight under or over those.

Items that lie in its box are not its harvest and stay where they are. A plant that gives its fruit only
to a hand and drops nothing when it is cut is left alone. What a pack's other plants
need to be cut is a [tag](pack-makers.md).

The huge fungi of the Nether are left alone. So are trees that lean more than four logs to the side. What it cuts comes out at the bottom. A bare one takes 9 ticks for a plant and draws 20 FE/t, a tree
as much as a carrot.

## Arc Pylon

<BlockImage id="actualgenerators:arc_pylon" scale="4" />

<RecipeFor id="actualgenerators:arc_pylon" />

Two blocks tall. It throws an arc at the nearest mob in its box: 10 damage, five hearts. From there the
arc jumps to the next one, 80 % as strong with every jump, for up to 8 mobs. Walls do not stop it.
A **tier** and **Stack upgrades** throw more arcs at a time.

Its button says whom it strikes:

- **Hostile mobs**, which is where it starts.
- **All mobs**, but none that somebody owns, no young animal and none with a name tag.
- **Everything**: pets, named and young mobs, and every player, you too.
- **Players only**, you too.

Players in creative are spared, and where PvP is off or a claim forbids it no player is struck.

What dies drops as if a player had killed it, but it counts as nobody's kill. The drops go into its slots. The experience goes into its
tank as **Liquid Experience**, 20 mB a point. Click the tank with an empty hand and you drink it, or
send it on through a face, a pipe or a [Logic Pad](logic-pads.md); any mod that knows
`c:experience` takes it. With the tank full the experience lies there as orbs; with the slots full it
strikes no mob until there is room and says "Output is full", on **Everything** also while it goes on at
players. A mob that an arc does not hurt is left alone for five seconds. It never takes an item that somebody dropped, and what a
player loses stays on the ground where they died.

A bare one takes 18 ticks for an arc and draws 100 FE/t.
