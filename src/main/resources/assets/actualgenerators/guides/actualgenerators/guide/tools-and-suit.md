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

Three tools and a suit of armor that run on a [Flux Crystal](energy-storage.md). The crystal is
the battery and the grade at once: put a better one in and the same tool digs, shoots or protects
better. Nothing here wears out.

## The crystal in it

Pick a Flux Crystal up in your inventory and right-click the tool with it: it goes in, and the one
that was in it comes back with the charge it has left. The window does the same. It opens with the
key "Arc Suit and tool settings" (I, unless you change it in the controls) for the tool in your hand or the suit you
wear, and when you sneak and use a tool in the air.

Everything costs a share of what the crystal holds when it is full: a block or a hit 0.01 %, a shot 0.1 %.
So a full charge digs ten thousand blocks with every crystal, and a better one digs them faster and harder.

A [Flux Coupler](energy-storage.md) in your bag charges the crystal in the tool, and so does any charger
of another mod. With an Uplink (below) in it a tool charges itself near your network. A Crystal Charger takes crystals only, so take the crystal out for that. Nothing can draw
charge out of a tool. You are told when it falls under a tenth and when what is left does not pay for one more
block or shot: from then on it is no tool until it is charged. What each one costs stands in its tooltip.

In creative nothing is paid, but there has to be a crystal in it.

| Crystal | Mining level | Speed | Arc Caster | Arc Suit | Blocks of any damage | Modules in a tool |
|---|---|---|---|---|---|---|
| Lead | iron | 10 | 8 damage, 3 jumps, 24 blocks | 15 armor | 40 % | 1 |
| Nickel | diamond | 18 | 12, 5, 32 | 20, toughness 8 | 55 % | 2 |
| Silver | diamond | 26 | 16, 6, 40 | 20, toughness 10 | 65 % | 3 |
| Lithium | netherite | 36 | 20, 8, 48 | 20, toughness 12 | 80 % | 4 |
| Darmstadtium | netherite | 50 | 26, 10, 64 | 24, toughness 16 | 95 % | 5, the Arc Cutter 4 |

The **mining level** says which blocks give you something: with Diamond the drill and the cutter mine all that a diamond tool can. It stands in the
tooltip of the tool and of the crystal, and in the tool's window.

The window shows what the next crystal would give, after an arrow or when you point at the line. For comparison: a netherite pickaxe or axe has a mining speed of 9,
and 35 with Efficiency V. The drill and the cutter take Efficiency as well.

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
hit was. While you sneak, the drill digs one block whatever
it is set to.

**It tunes itself.** A drill gets faster at what it digs: after a thousand blocks of one kind it
is twice as fast on that kind. It remembers sixteen kinds, and its window lists the best. Blocks broken in
creative do not count.

<RecipeFor id="actualgenerators:tuning_drill" />

## Arc Cutter

Cut any log of a tree and the whole tree comes down, up to 1,024 logs, each for the price of a block; the leaves come with it for
nothing and drop what leaves drop. With too little charge for all of it the top comes down and the trunk stands.
Two buttons in its window switch between **Whole trees** and **Single logs**, where it cuts only the log you mine. While you sneak, it
cuts one log either way.

A big tree falls from the top and takes a moment. Put the cutter away meanwhile and the rest stays standing; cut any log of
it within five minutes and it goes on.

A tree stands on earth or on roots and has leaves of its own that you did not place. A house has none, so only the
log you cut goes, and a house built against a trunk stays when the tree falls. Logs of the same wood
within two steps of a trunk go with it, a ring of them on the grass as well, unless something else you built
touches them. And logs of the same wood that touch the
leaves look like branches: they go with the tree, and so do up to four logs on from them and
what stands straight under or over those. Keep a house of the same wood clear of the leaves.

It also strips logs, scrapes copper, shears sheep, carves pumpkins, empties hives and takes a wolf's armor off. It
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

A tool has one slot for each step of its crystal, one with Lead and five with Darmstadtium (the Arc Cutter has four, as many as there
are modules for it), in the panel at the left of its window. A module goes in there or by a right click with it onto the tool in your inventory, any of them into any slot,
and each has a switch. Put a smaller crystal in and the modules in the slots it does not open stay where they are and stay inactive until a better one is
back.

| Module | Goes into | Does | Costs |
|---|---|---|---|
| Haste | all three | 50 % more mining speed; the caster shoots every 0.6 s | Blocks, hits and shots cost 50 % more |
| Magnet | all three | What you mine or kill with this tool goes straight into your inventory, experience included | 0.005 % per swing, tree or shot that brought something |
| Area | drill, caster | 5x5 instead of 3x3 and veins of up to 128 blocks; three more targets, each up to 12 blocks from the last | Shots cost 50 % more |
| Smelting | drill | Automatically smelts what you mine, but not with Silk Touch | 0.005 % per item |
| Replanting | cutter | Replants felled trees with their own saplings | 0.01 % per sapling |
| Live Edge | caster | Three more targets and 25 % more damage | Shots cost 50 % more |
| Focus | caster | The arc hits only one target, for twice the damage | Shots cost 50 % more |
| Stun | caster | Stuns targets for 2 s; players and bosses get Slowness at most | 0.02 % per target |
| Uplink | all three, and the [Flux Coupler](energy-storage.md) | Wirelessly charges the tool in your hand, or the crystal in the coupler, from your networks' Energy Injectors | Nothing |

Focus is incompatible with Area and with Live Edge, and no module goes in twice. What Area and Live Edge give adds up, and so does
what they cost.

The **Uplink** works by itself while you hold the tool in either hand. Stand as near to a network's pads as another pad could be: 16
blocks from the middle of them, twice as far with each Link Range Upgrade in its [Energy Injector](injector-and-tool.md). It has to be a
network that is yours or that you are a member of, and in the same dimension. Somebody else's Public one gives nothing. The tool charges as fast as its crystal
takes it, and an injector keeps the last tenth for its pads. The tool's window says how it goes.

Each module says on itself what it fits. Hold Shift over a tool or a piece of the suit and it shows the modules it takes; point at a
free slot in the window and it shows those that go in now. While the window is open, the ones you carry that would go in have a
glowing frame.

<RecipeFor id="actualgenerators:booster_module" />
<RecipeFor id="actualgenerators:magnet_module" />
<RecipeFor id="actualgenerators:wide_field_module" />
<RecipeFor id="actualgenerators:induction_module" />
<RecipeFor id="actualgenerators:seeder_module" />
<RecipeFor id="actualgenerators:live_edge_module" />
<RecipeFor id="actualgenerators:focus_module" />
<RecipeFor id="actualgenerators:stun_module" />
<RecipeFor id="actualgenerators:uplink_module" />

## Arc Suit

The crystal sits in the chestplate and feeds all four pieces. Without it, or once it is empty, the
suit is leather. On top of its armor it takes a share off any damage, magic, fire and falls too, but not off the void:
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
nothing and changes nothing else, and you can mix them. The lights have the color of the crystal in the chestplate and are out without
one. The suit takes no armor trims.

### Modules

Each goes into its own piece, by a right click with it in the inventory or in that piece's window,
and has a switch there. The key "Arc Suit and tool settings" (I) opens the window of what you wear, with a tab for each
piece.

| Module | Piece | Does | Draws |
|---|---|---|---|
| Night Vision | Helmet | Night Vision | A full crystal lasts 83 minutes |
| Water Breathing | Helmet | Water Breathing | 83 minutes underwater |
| Saturation | Helmet | Automatically eats food from your inventory when you are hungry, without wasting any | 0.02 % per food item |
| Purification | Helmet | Protects you from Poison, Wither, Blindness, Nausea and Hunger | 0.1 % per effect |
| Flight | Chestplate | Flight as in Creative Mode | 21 minutes in the air |
| Undying | Chestplate | Saves you from a hit that would kill you, like a Totem of Undying | 25 % per prevented death |
| Reach | Chestplate | +3 block and entity interaction range | 0.005 % per block, hit or use beyond your normal range |
| Swiftness | Leggings | More walking and sprinting speed, and more step height | 83 minutes of walking at full speed |
| Fins | Leggings | You swim much faster, and nothing slows down your movement or your mining | 83 minutes of use |
| Fire Resistance | Leggings | No damage from fire, lava and magma blocks | 0.05 % per half heart prevented |
| Feather Falling | Boots | No fall damage | 0.05 % per block of fall height that would cause damage |
| Jump Boost | Boots | Jump up to four blocks high | 0.01 % per extra block |
| Silencer | Boots | Sculk Sensors and Wardens do not notice your footsteps | 0.002 % per step |

The **Swiftness** module has two sliders in the leggings' window, one for walking and one for sprinting. They set how much of the bonus is
used, in steps of ten percent. Less speed uses less energy. The maximum is 60 % with a Lead crystal and 100 % with a Darmstadtium one. Below
them are two switches. Step Height lets you walk up full blocks at any speed, also at 0 %, where the module costs nothing. With FOV off, the
extra speed does not change your field of view.

While the **Flight** module is active you take no fall damage, as in Creative Mode, and Feather Falling costs nothing. When the crystal
runs out in the air both stop, so check the charge before you take off.

The **Saturation** module eats the most filling food that does not waste any hunger points. It never touches food you eat for its effects,
such as golden apples and chorus fruit, or food with harmful effects, such as rotten flesh.

**Purification** keeps the effects off before they do anything, and removes those you already had when you put the helmet on. Where
something applies one again and again, such as a Wither Rose, you pay once per second.

The **Undying** module works while the crystal holds a quarter of its charge. A hit that would kill you leaves you with four hearts,
extinguishes you and does what a Totem of Undying does: your effects are removed, and you get Regeneration, Fire Resistance and a few seconds of
Absorption. The module needs 60 seconds until it works again. The chestplate's window shows when.
Taking the chestplate off or wearing another one does not change that. It does not save you from the void. It goes before a Totem of Undying, which
stays unused until the module is not ready.

With the **Reach** module you also hit, feed, milk, shear and trade from farther away. Opening a chest or a machine beyond your normal range
costs nothing.

With **Fins** water, lava, soul sand, honey, slime, cobwebs, berry bushes and powder snow do not slow you down, and you mine as fast
in the air and underwater as on the ground. Sneaking, Slowness and Mining Fatigue still slow you. They cost nothing while nothing would slow you.

The **Fire Resistance** module also extinguishes you. Standing in lava costs 0.4 % per second, and once the crystal is empty you take damage.

The **Jump Boost** module has a slider in the boots' window, from the normal jump of one block up to four, in half blocks. Sneak and jump for
a normal jump. You never take fall damage from your own jump.

The **Silencer** only covers walking, landing and swimming. What you build, break, open or shoot is heard, and so is a step onto a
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
its kind of armor takes, except Unbreaking and Mending. The Arc Caster takes none.
