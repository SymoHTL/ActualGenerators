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
  - actualgenerators:feeder_module
  - actualgenerators:purifier_module
  - actualgenerators:shield_module
  - actualgenerators:long_reach_module
  - actualgenerators:fins_module
  - actualgenerators:heat_guard_module
  - actualgenerators:spring_module
  - actualgenerators:soft_soles_module
  - actualgenerators:booster_module
  - actualgenerators:magnet_module
  - actualgenerators:wide_field_module
  - actualgenerators:induction_module
  - actualgenerators:seeder_module
  - actualgenerators:live_edge_module
  - actualgenerators:focus_module
  - actualgenerators:stun_module
  - actualgenerators:uplink_module
---

# Tools and the Arc Suit

Three tools and a suit of armour that run on a [Flux Crystal](energy-storage.md). The crystal is
the battery and the grade at once: put a better one in and the same tool digs, shoots or protects
better. Nothing here wears out.

## The crystal in it

Pick a Flux Crystal up in your inventory and right-click the tool with it: it goes in, and the one
that was in it comes back with the charge it has left. The window does the same. It opens with the
key "Arc Suit and tool settings" (I, unless you change it in the controls) for the tool in your hand or the suit you
wear, and when you use a tool crouched at nothing.

Everything costs a share of what the crystal holds when it is full: a block or a hit 0.01 %, a shot 0.1 %.
So a full charge digs ten thousand blocks with every crystal, and a better one digs them faster and harder.

A [Flux Coupler](energy-storage.md) in your bag charges the crystal in the tool, and so does any charger
of another mod. With an Uplink (below) in it a tool charges itself near your network. A Crystal Charger takes crystals only, so take the crystal out for that. Nothing can draw
charge out of a tool. You are told when it falls under a tenth and when what is left does not pay for one more
block or shot: from then on it is no tool until it is charged. What each one costs stands in its tooltip.

In creative nothing is paid, but there has to be a crystal in it.

| Crystal | Digs like | Speed | Arc Caster | Arc Suit | Blocks of any damage | Modules in a tool |
|---|---|---|---|---|---|---|
| Lead | iron | 6 | 8 damage, 3 jumps, 24 blocks | 15 armour | 40 % | 1 |
| Nickel | diamond | 8 | 12, 5, 32 | 20, toughness 8 | 55 % | 2 |
| Silver | diamond | 8.5 | 16, 6, 40 | 20, toughness 10 | 65 % | 3 |
| Lithium | netherite | 9 | 20, 8, 48 | 20, toughness 12 | 80 % | 4 |
| Darmstadtium | netherite | 12 | 26, 10, 64 | 24, toughness 16 | 95 % | 5 |

The window shows what the next crystal would give, after an arrow.

## Tuning Drill

Pickaxe and shovel in one. A hit with it on a mob costs as much as a block, and what breaks at a touch costs
nothing. Its window has three buttons:

- **1x1**: the block it hits.
- **3x3**: the face around that block, flat to the side you hit. What comes along is dug with a pickaxe
  or a shovel and is at most three times as hard as the block in the middle. Chests, machines
  and everything else that holds something stay.
- **Vein**: an ore takes all of its kind that touches it with it, up to 64 blocks. On anything but ore it
  digs one block.

The blocks that will go are outlined before you swing, fainter where something is before them. All they drop lies where the block you
hit was. Crouched, the drill digs one block whatever
it is set to.

**It tunes itself.** A drill gets faster at what it digs: after a thousand blocks of one kind it
is twice as fast on that kind. It remembers sixteen kinds, and its window lists the best. Blocks broken in
creative do not count.

<RecipeFor id="actualgenerators:tuning_drill" />

## Arc Cutter

Cut any log of a tree and the whole tree comes down, up to 1,024 logs, each for the price of a block; the leaves come with it for
nothing and drop what leaves drop. With too little charge for all of it the top comes down and the trunk stands.
Crouched, it cuts one log.

A big tree falls from the top and takes a moment. Put the cutter away meanwhile and the rest stays standing; cut any log of
it within five minutes and it goes on.

A tree stands on earth or on roots and has leaves of its own that you did not place. A house has none, so only the
log you cut goes, and a house built against a trunk stays when the tree falls. Logs of the same wood
within two steps of a trunk go with it, a ring of them on the grass as well, unless something else you built
touches them. And logs of the same wood that touch the
leaves look like branches: they go with the tree, and so do up to four logs on from them and
what stands straight under or over those. Keep a house of the same wood clear of the leaves.

It also strips logs, scrapes copper, shears sheep, carves pumpkins, empties hives and takes a wolf's armour off. It
takes leaves and cobwebs whole and cuts everything else an axe cuts. A block, a hit on a mob and a click that does something cost the same, leaves nothing.
A mangrove's roots fall with it, for the price of a log each, and only those that are in mud or in the ground stay. The fungi of the Nether and trees that lean more than four logs to the side are cut log by log.

<RecipeFor id="actualgenerators:arc_cutter" />

## Arc Caster

Use it and an arc hits the first thing in line, then jumps from monster to monster, up to eight
blocks at a time and a fifth weaker with every jump. It never jumps to a player, a villager, a pet or anything
with a name. A shot costs 0.1 % of the crystal, hit or miss, and there is one a second.

Under a storm that a [Tesla Array](generators.md) seeded, the sky pays for the shot.

<RecipeFor id="actualgenerators:arc_caster" />

## Modules for the tools

A tool has one slot for each step of its crystal, one with Lead and five with Darmstadtium, in the panel at the left of its
window. A module goes in there or by a right click with it onto the tool in your inventory, any of them into any slot,
and each has a switch. Put a smaller crystal in and the modules in the slots it does not open stay where they are and rest until a better one is
back.

| Module | Goes into | Does | Costs |
|---|---|---|---|
| Booster | all three | Digs half as fast again; the caster shoots every 0.6 s | Blocks, hits and shots half as much again |
| Magnet | all three | What drops, and the experience, goes to you | 0.005 % for a swing, tree or shot that brought something |
| Wide Field | drill, caster | 5x5 for 3x3 and 128 blocks of a vein; three more jumps of up to 12 blocks | A shot half as much again |
| Induction | drill | What drops comes out smelted, not with Silk Touch | 0.005 % an item |
| Seeder | cutter | Plants the tree again out of what it drops | 0.01 % a sapling |
| Focus | caster | The arc does not jump and hits twice as hard | A shot half as much again |
| Stun | caster | What the arc hits stands still for 2 s; players and bosses are slowed at most | 0.02 % for each |
| Uplink | all three | Charges the tool in your hand out of your networks' Energy Injectors | Nothing |

Focus and Wide Field do not go together, and none goes in twice.

The **Uplink** works by itself while you hold the tool in either hand. Stand as near to a network's pads as another pad could be: 16
blocks from the middle of them, twice as far with each Range Upgrade in its [Energy Injector](injector-and-tool.md). It has to be a
network that is yours or that you are a member of, and in the same dimension. Somebody else's Public one gives nothing. The tool charges as fast as its crystal
takes it, and an injector keeps the last tenth for its pads. The tool's window says how it goes.

Each module says on itself what it fits. Hold Shift over a tool or a piece of the suit and it shows the modules it takes; point at a
free slot in the window and it shows those that go in now. While the window is open, the ones you carry that would go in have a
glowing frame.

The **Live Edge Module** of older versions fits into nothing any more. An Arc Cutter that still has one gives it back when you hold it or open
its window.

<RecipeFor id="actualgenerators:booster_module" />
<RecipeFor id="actualgenerators:magnet_module" />
<RecipeFor id="actualgenerators:wide_field_module" />
<RecipeFor id="actualgenerators:induction_module" />
<RecipeFor id="actualgenerators:seeder_module" />
<RecipeFor id="actualgenerators:focus_module" />
<RecipeFor id="actualgenerators:stun_module" />
<RecipeFor id="actualgenerators:uplink_module" />

## Arc Suit

The crystal sits in the chestplate and feeds all four pieces. Without it, or once it is empty, the
suit is leather. On top of its armour it takes a share off any damage, magic, fire and falls too, but not off the void:
between 40 % with Lead and 95 % with Darmstadtium for the whole suit, of which the chestplate does the most and the helmet and the
boots the least. Every point of damage it takes off costs 0.25 % of the crystal. The better crystals also
keep you on your feet: a full suit takes off a fifth of a knock with Silver, two fifths with Lithium and three
fifths with Darmstadtium.

<RecipeFor id="actualgenerators:arc_helmet" />
<RecipeFor id="actualgenerators:arc_chestplate" />
<RecipeFor id="actualgenerators:arc_leggings" />
<RecipeFor id="actualgenerators:arc_boots" />

### Looks

Each piece can look three ways: **Bulwark**, heavy plate; **Vector**, a glass visor and shields of light; **Stormcaller**, copper and
two coils. The Look button in the piece's window changes it, a left click to the next and a right click to the one before. It costs
nothing and changes nothing else, and you can mix them. The lights have the colour of the crystal in the chestplate and are out without
one. The suit takes no armour trims.

### Modules

Each goes into its own piece, by a right click with it in the inventory or in that piece's window,
and has a switch there. The key "Arc Suit and tool settings" (I) opens the window of what you wear, with a tab for each
piece.

| Module | Piece | Does | Draws |
|---|---|---|---|
| Sight | Helmet | You see in the dark | A full crystal lasts 83 minutes |
| Breather | Helmet | Air under water | 83 minutes under water |
| Feeder | Helmet | Eats food out of your inventory when you are hungry, never more than fits | 0.02 % a meal |
| Purifier | Helmet | Takes Poison, Wither, Blindness, Nausea and Hunger off you | 0.1 % for each |
| Flight | Chestplate | You fly as in creative | 21 minutes in the air |
| Shield | Chestplate | Four yellow hearts that take a hit before your own do | 0.25 % for each half heart it builds up |
| Long Reach | Chestplate | You build and break three blocks further away | 0.005 % a block beyond your own reach |
| Servo | Leggings | Faster, and a whole block is a step | 83 minutes of walking at full speed |
| Fins | Leggings | You swim much faster, and nothing slows you or your digging | 83 minutes of what they do |
| Heat Guard | Leggings | Fire, lava and magma blocks cost charge and no hearts | 0.05 % for each half heart |
| Damper | Boots | Takes a fall | 0.05 % for each block that would hurt |
| Spring | Boots | You jump higher, up to four blocks | 0.01 % for each block higher |
| Soft Soles | Boots | Sculk sensors and the Warden do not hear your steps | 0.002 % a step |

The Servo has two sliders in the leggings' window, one for walking and one for sprinting: how much of its speed it uses, in steps of ten.
Less speed costs less. At the top you go 60 % faster with Lead and twice as fast with Darmstadtium. Below them are two switches. Stepping up a
block works at any speed, also at 0 %, where the Servo costs nothing. With FOV off, the Servo's speed does not widen your field of view.

While the Flight Module works no fall hurts you, as in creative, and the Damper is not asked. When the crystal
runs dry in the air both stop, so look at the charge before you go up.

The **Feeder** takes the most filling food that fits whole. It leaves alone what you eat for another reason than hunger, such as golden apples
and chorus fruit, and what is bad for you, such as rotten flesh.

The **Shield** begins to build up five seconds after the last hit, one heart a second. The yellow hearts of a golden apple come on top of
its own, and it never fills those up.

With **Fins** water, lava, soul sand, honey, slime, cobwebs, berry bushes and powder snow do not slow your walk, and you dig as fast
in the air and under water as on the ground. Sneaking, Slowness and Mining Fatigue still slow you. They cost nothing while nothing would slow you.

The **Heat Guard** also puts you out. A bath in lava costs 0.4 % a second, and once the crystal cannot pay, it burns.

The **Spring** has a slider in the boots' window, from the normal jump of one block to four, in half blocks. Sneak and jump for a normal
one. Coming down from your own jump never hurts.

With **Soft Soles** only walking, landing and swimming are silent. What you build, break, open or shoot is heard, and so is a step onto a
sculk sensor itself.

<RecipeFor id="actualgenerators:sight_module" />
<RecipeFor id="actualgenerators:breather_module" />
<RecipeFor id="actualgenerators:flight_module" />
<RecipeFor id="actualgenerators:servo_module" />
<RecipeFor id="actualgenerators:damper_module" />
<RecipeFor id="actualgenerators:feeder_module" />
<RecipeFor id="actualgenerators:purifier_module" />
<RecipeFor id="actualgenerators:shield_module" />
<RecipeFor id="actualgenerators:long_reach_module" />
<RecipeFor id="actualgenerators:fins_module" />
<RecipeFor id="actualgenerators:heat_guard_module" />
<RecipeFor id="actualgenerators:spring_module" />
<RecipeFor id="actualgenerators:soft_soles_module" />

## Enchantments

The drill takes what a pickaxe takes, the cutter what an axe takes and each piece of the suit what
its kind of armour takes, except Unbreaking and Mending. The Arc Caster takes none.
