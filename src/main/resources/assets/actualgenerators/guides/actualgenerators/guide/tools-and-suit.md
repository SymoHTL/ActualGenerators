---
navigation:
  title: Tools and the Arc Suit
  icon: actualgenerators:tuning_drill
  position: 74
item_ids:
  - actualgenerators:tuning_drill
  - actualgenerators:arc_cutter
  - actualgenerators:arc_caster
  - actualgenerators:arc_helmet
  - actualgenerators:arc_chestplate
  - actualgenerators:arc_leggings
  - actualgenerators:arc_boots
  - actualgenerators:sight_module
  - actualgenerators:breather_module
  - actualgenerators:flight_module
  - actualgenerators:servo_module
  - actualgenerators:damper_module
---

# Tools and the Arc Suit

Three tools and a suit of armour that run on a [Flux Crystal](energy-storage.md). The crystal is
the battery and the grade at once: put a better one in and the same tool digs, shoots or protects
better. Nothing here wears out.

## The crystal in it

Pick a Flux Crystal up in your inventory and right-click the tool with it: it goes in, and the one
that was in it comes back with the charge it has left. The tool's own window does the same; it
opens when you use the tool crouched at nothing.

A [Flux Coupler](energy-storage.md) in your bag charges the crystal in the tool, and so does any charger
of another mod. A Crystal Charger takes crystals only, so take the crystal out for that. Nothing can draw
charge out of a tool. You are told when it falls under a tenth and when it is empty.

| Crystal | Digs like | Speed | Arc Caster | Arc Suit |
|---|---|---|---|---|
| Lead | iron | 6 | 8 damage, 3 jumps, 24 blocks | 15 armour |
| Nickel | diamond | 8 | 12, 5, 32 | 20, toughness 8 |
| Silver | diamond | 8.5 | 16, 6, 40 | 20, toughness 10 |
| Lithium | netherite | 9 | 20, 8, 48 | 20, toughness 12 |
| Darmstadtium | netherite | 12 | 26, 10, 64 | 24, toughness 16 |

## Tuning Drill

Pickaxe and shovel in one, 200 FE a block. Its window has three buttons:

- **1x1**: the block it hits.
- **3x3**: the face around that block, flat to the side you hit. What comes along is dug with a pickaxe
  or a shovel and is at most three times as hard as the block in the middle. Chests, machines
  and everything else that holds something stay.
- **Vein**: an ore takes all of its kind that touches it with it, up to 64 blocks. On anything but ore it
  digs one block.

The blocks that will go are outlined before you swing. Crouched, the drill digs one block whatever
it is set to.

**It tunes itself.** A drill gets faster at what it digs: after a thousand blocks of one kind it
is twice as fast on that kind. It remembers sixteen kinds, and its window lists the best.

<RecipeFor id="actualgenerators:tuning_drill" />

## Arc Cutter

Cut any log of a tree and the whole tree comes down, 200 FE a log; the leaves come with it for
nothing and drop what leaves drop. A tree stands on earth and has leaves of its own that you did not
place. A house has none, so only the log you cut goes, and a house built against a trunk stays when
the tree falls. Wood you laid into the leaves counts as a branch: it goes, and up to four logs past it. With too little charge for all of it the top comes down and the trunk stands.
Crouched, it cuts one log.

It also strips logs, scrapes copper, shears sheep and takes leaves and cobwebs whole. Mangroves and the
fungi of the Nether are cut log by log.

<RecipeFor id="actualgenerators:arc_cutter" />

## Arc Caster

Use it and an arc hits the first thing in line, then jumps from monster to monster, up to eight
blocks at a time and a fifth weaker with every jump. It never jumps to a player, a villager, a pet or anything
with a name. A shot is 2,000 FE, hit or miss, and there is one a second.

Under a storm that a [Tesla Array](generators.md) seeded, the sky pays for the shot.

<RecipeFor id="actualgenerators:arc_caster" />

## Arc Suit

The crystal sits in the chestplate and feeds all four pieces. Without it, or once it is empty, the
suit is leather. Every point of damage its armour takes off a hit costs 5,000 FE. The better crystals also
keep you on your feet: a full suit takes off a fifth of a knock with Silver, two fifths with Lithium and three
fifths with Darmstadtium.

<RecipeFor id="actualgenerators:arc_helmet" />
<RecipeFor id="actualgenerators:arc_chestplate" />
<RecipeFor id="actualgenerators:arc_leggings" />
<RecipeFor id="actualgenerators:arc_boots" />

### Modules

Each goes into its own piece, by a right click with it in the inventory or in that piece's window,
and has a switch there. A piece you wear opens its window on a right click in your inventory, with nothing on the cursor.

| Module | Piece | Does | Draws |
|---|---|---|---|
| Sight | Helmet | You see in the dark | 20 FE/t while it is on |
| Breather | Helmet | Air under water | 20 FE/t under water |
| Flight | Chestplate | You fly as in creative | 500 FE/t in the air |
| Servo | Leggings | A fifth faster, and a whole block is a step | 20 FE/t while you walk |
| Damper | Boots | Takes a fall | 1,000 FE for each block that would hurt |

<RecipeFor id="actualgenerators:sight_module" />
<RecipeFor id="actualgenerators:breather_module" />
<RecipeFor id="actualgenerators:flight_module" />
<RecipeFor id="actualgenerators:servo_module" />
<RecipeFor id="actualgenerators:damper_module" />

## Enchantments

The drill takes what a pickaxe takes, the cutter what an axe takes and each piece of the suit what
its kind of armour takes, except Unbreaking and Mending. The Arc Caster takes none.
