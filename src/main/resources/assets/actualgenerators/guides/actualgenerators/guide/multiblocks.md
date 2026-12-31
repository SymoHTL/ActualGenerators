---
navigation:
  title: Multiblocks
  icon: actualgenerators:annihilation_furnace
  position: 55
item_ids:
  - actualgenerators:machine_casing
  - actualgenerators:geothermal_casing
  - actualgenerators:extreme_temperature_casing
  - actualgenerators:redstone_hatch
  - actualgenerators:item_input_hatch
  - actualgenerators:item_output_hatch
  - actualgenerators:energy_input_hatch
  - actualgenerators:energy_output_hatch
  - actualgenerators:fluid_input_hatch
  - actualgenerators:fluid_output_hatch
  - actualgenerators:iron_item_input_hatch
  - actualgenerators:iron_item_output_hatch
  - actualgenerators:iron_energy_input_hatch
  - actualgenerators:iron_energy_output_hatch
  - actualgenerators:iron_fluid_input_hatch
  - actualgenerators:iron_fluid_output_hatch
  - actualgenerators:gold_item_input_hatch
  - actualgenerators:gold_item_output_hatch
  - actualgenerators:gold_energy_input_hatch
  - actualgenerators:gold_energy_output_hatch
  - actualgenerators:gold_fluid_input_hatch
  - actualgenerators:gold_fluid_output_hatch
  - actualgenerators:diamond_item_input_hatch
  - actualgenerators:diamond_item_output_hatch
  - actualgenerators:diamond_energy_input_hatch
  - actualgenerators:diamond_energy_output_hatch
  - actualgenerators:diamond_fluid_input_hatch
  - actualgenerators:diamond_fluid_output_hatch
  - actualgenerators:netherite_item_input_hatch
  - actualgenerators:netherite_item_output_hatch
  - actualgenerators:netherite_energy_input_hatch
  - actualgenerators:netherite_energy_output_hatch
  - actualgenerators:netherite_fluid_input_hatch
  - actualgenerators:netherite_fluid_output_hatch
  - actualgenerators:ultimate_item_input_hatch
  - actualgenerators:ultimate_item_output_hatch
  - actualgenerators:ultimate_energy_input_hatch
  - actualgenerators:ultimate_energy_output_hatch
  - actualgenerators:ultimate_fluid_input_hatch
  - actualgenerators:ultimate_fluid_output_hatch
  - actualgenerators:annihilation_furnace
  - actualgenerators:polymer_decking
  - actualgenerators:tesla_coil
  - actualgenerators:capacitance_cage
---

# Multiblocks

The late-game generators are structures you build, not blocks you place. Every one is made of
a casing with one controller set into the middle of the front of its lowest course, facing out (the
Geothermal Fissure Tap's sits in its cap instead), and every one has a shape of its own:
the Annihilation Furnace is a hollow box of **Extreme Temperature Casing**, three to seven
blocks wide and deep and seven to fifteen tall, so 3×7×3 is the smallest furnace, 7×15×7 the largest, and 5×7×5 or
3×15×3 are furnaces too; the Geothermal Fissure Tap is a flat plate of its own casing with a 3×3 cap of Machine
Casing on top; the Tesla Array is a hexagonal deck with one huge coil standing on it. Each size
has its own limits, and the controller's window shows the shape before you place a single block.

<GameScene zoom="3" interactive={true}>
  <ImportStructure src="structures/annihilation_furnace.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="structures/geothermal_tap.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

<BlockImage id="actualgenerators:machine_casing" scale="4" />

**The size is the grade.** A controller takes no tier, and no upgrades either, except the
Electric Blast Furnace, the Refinery, the Chemical Reactor, the
[Growth Chamber](growth-chamber.md), the [Drilling Rig](drilling-rig.md) and the
[Particle Collider](particle-collider.md), which take the four [upgrades](upgrades.md) once they
stand. Every block
inside the furnace's shell is one more item per operation, so a 5×7×5 with forty-five blocks
inside does nine times the work of a 3×7×3 with five in the same time, and makes nine times
the FE/t; the tap's rating grows with the square of its plate. The buffer and the
hatch rate grow with it, the way they grow with the batch on a single-block machine. Want more?
Build bigger.

<RecipeFor id="actualgenerators:machine_casing" />

## The preview

Place the controller first, open it, and press the eye. A hologram of the structure stands in
the world round the controller: a ghost of every block still to be placed, Machine Casing and
the machine's own casing drawn as themselves; orange where a floor wants a fluid; red, through
walls, where something is in the way. Hold a hatch and every place one may go wears a green
frame, built or not: a hatch used on a casing takes its place and hands the casing back. The
steppers beside the eye set the sizes the controller lets you set — width, height and depth for
the Annihilation Furnace; one Size stepper where the whole shape follows from it, as on the Tesla
Array, the stores and the machines with three stops — and they stick until you change them. The label over the hologram says the size and what it buys. Build what
the hologram shows and the structure forms on the last block; what is already right is not
drawn, so the picture empties as you build.

The preview is yours alone. Nothing about it reaches the server or other players.

## Planning it

With JEI installed, look up the uses of a controller and turn to its **Multiblocks** page. It is
a calculator: `-` and `+` set the size, the coils and the upgrades, and a picture shows the
structure as it will stand. **Blocks** lists every block it takes and, under **Made of**, what
those blocks are crafted from. **Output** says how large a batch is, how long it takes, the FE/t
and what goes in and comes out a minute, for each recipe. **Goal** works it backwards: type the
rate you want and the page turns to the smallest structure, coils and upgrades that reach it, or
says how many of the largest it takes. A click on the arrow in a controller's window opens its
pages.

A [Drilling Rig](drilling-rig.md) is reckoned over the best chunk for the ore you picked, one where
it is the main ore: the page says up to how much of what comes up it is. Where the Thermal Probe
reads less, so does the rig, and several rigs need a chunk each.

## Building it

The tab on the right edge of a controller's window builds the structure for you. It lays the
blocks the preview shows, sixteen a tick and course by course from the ground up, **out of your
own inventory** — nothing else is spent — and once it stands the same tab reads **Resize**: set
the sliders to the new size and the window says what that would do — so many down, so many up —
or, in red, how many foreign blocks stand in the new footprint, and Rebuild stays gray until you
have cleared them. With the eye on, the hologram shows the new shape over the standing one: amber
on what comes down, red on what is in the way. Press Rebuild and the controller takes down every
block of its own that the new shape does not want, hands them back to you, and lays the rest.
Nothing that is not the structure's own is ever broken. What the buffer held stays through it. A
build stops when you run out, and says what it ran out of. Anything already in the right place is
left alone, so you can build half of it by hand and press the tab for the rest.

Hover the tab for the shopping list: every block the size still takes, how many you carry of how
many it needs, green when that is enough and red when it is not. For a Resize, what the old walls
give back is counted in.

Two things it will not do: it never breaks a block to make room, so dig the footprint out
(pressing the tab switches the hologram on, what is in the way is red on it, and the tooltip
counts it), and it never places what you are not carrying. A block that would go through a
player or a mob is counted as well, though nothing is red there: step aside and press the tab
again. Stay near the controller while it works: walk off, change dimension, die or log out and it stops, and says why. Press the tab
again and it goes on where it was; a resize that stopped part-way takes the rest of its old
walls down first, for whoever presses.

It also asks permission for every block, exactly as if you had placed it by hand: spawn
protection, the world border and claim mods (FTB Chunks and the rest) all get their say, and
anything they refuse is left alone and counted in the tooltip. Nothing is placed by a fake
player, so a claim you are a member of works and one you are not does not.

## Forming

Place the last casing and the structure forms on the next tick. The casings, the hatches and
the controller join up into one surface, rimmed only where the structure ends, the controller
keeping its front, and its window reads the size. The tap's plate becomes rings of fins round
its center, every second block from the outside in.
Break any casing and each block wears its own frame again the same tick. Nothing is scanned while nobody touches
the shell: the controller looks again only when a casing, hatch or controller is placed or
broken within its reach, when something inside a box changes, or when a chunk it reaches into
loads. What stands goes on standing while you lay blocks beside it, and a tap whose plate you
widen by hand is the wider one on the last plate.

A box will not form round anything inside it but air, and on the floor, a heating fluid; a
[store](stores.md) has its Flux Racks or Crates in there as well. Nothing forms round two controllers. Casings and hatches cannot be pushed by pistons, so a sealed box
stays sealed.

## Hatches

The controller's own faces move nothing, a [store's](stores.md) front excepted. Everything in or out goes through a **hatch**: a casing
with a door in it, set anywhere the structure's shell goes (the walls of a box, the cap of a tap,
the deck of an array, the floor and the crown of a store). Item, energy and fluid hatches each come as an **input hatch** and an
**output hatch**: the opening behind the glyph is blue with an arrow in for input, rust with an
arrow out for output, so a wall of hatches reads from across the room, and one is crafted into
the other in a crafting grid, grade, contents and all. A structure takes as many of each as you like, but
only the ones it has something for: an energy input hatch in a generator's wall, or a fluid hatch
in a furnace's, is a foreign block, the hologram marks it red and the box will not form round it.

A hatch is a machine and is set up like one. Click it and its own window opens: an item hatch
shows its slots, a fluid hatch its tank, an energy hatch the structure's buffer and what the
hatch lends it, and every one the side panel every machine has, showing the hatch's six faces
relative to the way you placed it; faces that look into the structure are grayed out. The
tab with the controller's picture beside the window opens the controller's window, and Esc brings you
back to the hatch. A hatch that is in no structure has no such tab and says so. In a wall that two boxes share, a hatch works for the box that had it first. The other box says
"Hatch already in use" when it stands still for want of it: give it a hatch in a wall of its own. A face is **Disabled**,
**None** or the hatch's own way: **Input** on an input hatch, **Output** on an output one. A hopper, a pipe or a
Logic Pad works it from outside unless it is disabled. Under
the cross is the toggle every machine has, **IN** on an input hatch and **OUT** on an output one:
on, the hatch moves things through the faces set to its own way itself, pulling in or pushing out on the
structure's own transfer pass; a hatch has no redstone mode, the toggle is the switch. Every
face that is not disabled wears a marker in the hatch's color, one set to None only the marker's corners. Sneak and use
the **Wrench**, or any other mod's wrench, on the hatch and that toggle flips without opening
anything. What it does to a machine is on [the chassis page](machines.md). Placed, a hatch has
every face set to its own way and moves nothing itself. An item input hatch on IN beside a chest and an
energy output hatch on OUT beside a bank is a furnace running with no pipes at all.

The window of an item or a fluid hatch has a slot for a [Filter](filters.md) at the lower right. In an input hatch the Filter's
entries for **In** say what may come in, in an output hatch those for **Out** what may go there: two output hatches
with a Filter each sort what a Refinery makes. Push means nothing in a hatch. An empty slot lets everything through. When no output hatch
lets a product through, the machine stops and says **Blocked by Filter**. The Geothermal Fissure Tap alone runs
on: it is there for the power, and brine no hatch takes is lost, as it is with a full one.

Sneak and use a hatch on a casing, or on another hatch, and it takes its place and hands the
old block back; hold one and every spot it may go is framed green. A standing structure refuses a
hatch on a spot that takes none, and a kind it has no use for, and says which of the two it is.

Hatches come in grades. An **Iron**, **Gold**, **Diamond**, **Netherite** or **Ultimate** hatch
is the same door with more behind it: an energy hatch lends the structure's buffer FE (a netherite
one eight billion, an ultimate one sixty-five billion, and every energy hatch in the wall adds its
share), an item hatch has more slots that hold more each (four of a stack on a plain one, twelve
of 1,024 on netherite, twelve of 2,048 on ultimate), a fluid hatch a bigger tank (eight buckets on
a plain one, 1,024 on netherite, 4,096 on ultimate). On a [store](stores.md) the grade makes no
difference. A structure that makes more in
a tick than it can hold wants graded energy hatches, and the biggest Tesla Array in a storm
makes tens of millions.
Four of the metal round the hatch of the grade below makes the next, the same ladder the machine
tiers climb; the ultimate one is the netherite hatch, a Nether Star and a Darmstadtium Ingot
out of the [Particle Collider](particle-collider.md). From gold up, an energy
hatch's grade also takes a Lithium Carbonate and a fluid hatch's a Polymer; item hatches take
the metal alone. What the buffer holds is the controller's and stays: take a graded hatch out, or take
the whole structure down to rebuild it, and nothing is lost, the buffer only refuses more until
it has been spent down.

<BlockImage id="actualgenerators:item_input_hatch" scale="2" />
<BlockImage id="actualgenerators:item_output_hatch" scale="2" />
<BlockImage id="actualgenerators:energy_output_hatch" scale="2" />
<BlockImage id="actualgenerators:fluid_input_hatch" scale="2" />
<BlockImage id="actualgenerators:redstone_hatch" scale="2" />

- **Item Input Hatch** and **Item Output Hatch**: slots of their own, for a hand, a hopper, a
  pipe or a Logic Pad; the structure takes its charge out of every input hatch and puts
  what it makes into any output hatch with room. A Crude Blast Furnace wants one of each.
  Click either for its slots; an output hatch's only give, an input hatch's take and give.
- **Energy Input Hatch** and **Energy Output Hatch**: the controller's FE buffer. A generator
  takes only output hatches; each hands out up to the controller's rate, so more hatches drain a
  big box faster. Input hatches feed the electric ones, from the Electric Blast Furnace to the
  Particle Collider. Click one and its window shows the buffer.
- **Fluid Input Hatch** and **Fluid Output Hatch**: a tank of their own: the tap's brine lands
  in its output hatches, the Refinery and the Chemical Reactor take and give through them, the Growth
  Chamber takes brine and the Drilling Rig mud, the array's water is poured into its input hatches, with a bucket on
  the hatch or on the tank in its window.
- **Redstone Hatch**: a signal in, or a reading out. Click it for its own window, six rows:
  - **Control**: a signal reaching the hatch counts as a signal at the controller, for its
    redstone mode. Put the lever where you stand, not where the controller is.
  - **Formed**: full signal while the box stands.
  - **Working**: full signal while the controller is working.
  - **Energy**: how full the buffer is, nought to fifteen.
  - **Items**: how full the input slots are, nought to fifteen; on a Drilling Rig, which has none, the output
    slots; on a tank or a Depot, how full the store is.
  - **Efficiency**: the controller's efficiency, nought to fifteen.

  A reporting hatch powers what touches it, a lamp or dust beside it, and nothing through a
  block. It never powers its own box: a
  redstone hatch beside the controller is not read as a signal, so a lamp on the hatch cannot
  start the furnace that lit it.

<RecipeFor id="actualgenerators:item_input_hatch" />
<RecipeFor id="actualgenerators:item_output_hatch" />
<RecipeFor id="actualgenerators:energy_output_hatch" />
<RecipeFor id="actualgenerators:fluid_input_hatch" />
<RecipeFor id="actualgenerators:redstone_hatch" />
<RecipeFor id="actualgenerators:wrench" />

The same items make both: the hopper above the door feeds in, the hopper below it draws out,
the way a hopper does on a chest. Either becomes the other in a crafting grid on its own.

A hatch never ticks: its controller's pass works it. An item hatch keeps its slots and a fluid
hatch its tank whether the box stands or not, and an energy hatch hands out its controller's
buffer while the box stands, so a pad or a pipe on a hatch never has to be reconnected. The hatch of a
[store](stores.md) keeps nothing: it opens straight into the store.

## Annihilation Furnace

<BlockImage id="actualgenerators:annihilation_furnace" scale="4" />

Mass into energy. Feed it blocks, any blocks, and it pays by how much block they were: a block's
**hardness** is its mass, times a configured FE per point, between a configured floor and
ceiling. Cobblestone (hardness 2) is worth 25,000 FE by default, deepslate 37,500, obsidian the
500,000 ceiling; a torch or a sapling gets the 6,250 floor. A pack's own blocks are worth
whatever their hardness says, with no recipe written anywhere.

Only blocks burn. Ingots, tools and food do not, nor do blocks that cannot be broken, nor
anything in the block tag `actualgenerators:annihilation_refused`, which holds the shulker boxes
by default, nor a block with anything written on it, such as a full Crate you picked up: it
would take its contents with it. The hatch's own pull leaves those where
they are, and one put into the hatch by hand or by a pipe stays there.

### Heat

A cold furnace eats nothing. The heat is what stands on its floor, the lowest layer inside the
box: **Corium**, one bucket per floor block, is full heat, and lava is a poor second at
forty percent. The floor's heat is the average over it, so a 5×7×5 wants nine buckets on its
nine floor blocks; one bucket in the middle spreads, but only the source block counts.

Corium comes out of a [Chemical Reactor](refinery-and-reactor.md), made from the brine a
Geothermal Fissure Tap brings up. You never have to open
the box: a bucket of corium or lava used on the controller goes on to the floor, on a block
that is empty or that the fluid has only spread to, and an empty bucket used on it takes one
back; whole buckets only. Corium placed on the floor stays; it does
not cool. Before you **Resize** to a smaller box, take back what stands where the new walls go.

### Efficiency

Heat times load is the furnace's **efficiency**, and every item pays that share of its worth.
Load is how the input hatches are managed: the furnace eats one batch at a time, one item per
block of interior, and up to a batch held in them is no load at all. Stuff them past the batch
and every item is paid less, in a straight line down to a quarter with every slot of every
input hatch full, so
a furnace buried under a chest of cobblestone makes a quarter of what a furnace fed a batch at
a time makes from the same cobblestone. Keep the hatches at the batch and the rating is what you
get. The window shows heat, load and the efficiency bar, and Jade shows the efficiency on the
controller.

### Rate

An operation takes ten ticks whatever its size and eats one item per block of interior, mixed
freely across every input hatch. The items are gone the moment it starts and the FE for the whole
batch is paid out evenly over the ten ticks, so nothing can be pulled back out half-burned and
nothing is paid twice. A full buffer pauses the payment rather than losing it. At full
efficiency a 3×7×3 fed cobblestone makes 12,500 FE/t; a 5×7×5, 112,500; a 7×15×7, 812,500.

<RecipeFor id="actualgenerators:annihilation_furnace" />

The window shows the box, the batch it buys and the rate coming out, or the preview controls
while there is no box; Jade shows the box, the batch and the efficiency on the controller, and
the FE bar on an energy hatch.

## Geothermal Fissure Tap

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="structures/geothermal_tap.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

A plate, not a box: a square of **Geothermal Casing** on the ground, five to fifteen on a side
and always odd, with a 3×3 cap of Machine Casing centered on top of it and the tap in the middle
of one of the cap's sides, facing out. Hatches go in the cap. The rating grows with the square
of the plate and the plate is what has to lie deep, so dig to bedrock and lay it there. A plate
works for one tap; two taps can lie edge to edge. See
[Generators](generators.md) for what it makes and the heat it draws on.

<RecipeFor id="actualgenerators:geothermal_casing" />

## Tesla Array

<GameScene zoom="3" interactive={true}>
  <ImportStructure src="structures/tesla_array.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

Neither a box nor a plate. **One size slider** sets the whole array: everything about it follows from
a single number, 1 to 5. The floor is a hexagon of **Polymer Decking**, wall to
wall, with the controller set into its near flat side facing out. Standing on it is one **rod**:
a square-cut tower whose corners are cut off, **Tesla Coil** round the outside, any **copper
block** up the middle, and a ring of **Capacitance Cage** at the top. Size 1 is that rod alone,
three blocks across and eight coils tall on a two-block plinth; from size 2 six more rods stand
round it on a hexagon, two thirds the height of the middle one.

<BlockImage id="actualgenerators:polymer_decking" scale="2" />
<BlockImage id="actualgenerators:tesla_coil" scale="2" />
<BlockImage id="actualgenerators:capacitance_cage" scale="2" />

| Size | Across | Tall | Coil | Copper | Cage | Decking |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 9 | 10 | 56 | 16 | 4 | 43 |
| 2 | 21 | 18 | 512 | 204 | 36 | 257 |
| 3 | 25 | 26 | 960 | 600 | 40 | 377 |
| 4 | 33 | 34 | 2,560 | 2,318 | 96 | 655 |
| 5 | 37 | 42 | 3,408 | 3,844 | 100 | 839 |

The space between the rods has to be open: air, snow and grass are fine, anything solid is not,
and a rod with anything over its middle stops counting altogether. The copper core takes copper at any
stage of its weathering, waxed or not, so an array left out in the rain never comes apart.
Energy hatches take the FE out and a fluid hatch fills the water tank; item hatches have nothing
to do here. See [Generators](generators.md) for what it makes, how the coils and the weather
pay, and what cloud seeding costs.

<RecipeFor id="actualgenerators:tesla_coil" />
<RecipeFor id="actualgenerators:capacitance_cage" />
<RecipeFor id="actualgenerators:tesla_array" />
