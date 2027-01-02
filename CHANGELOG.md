# Changelog

## 0.1.0 (not released yet)

The first release, for Minecraft 1.21.1 on NeoForge 21.1.236 or later (built and tested on
21.1.236). Nothing else is required; JEI, Jade and GuideME are used when they are there.
The game's text and the guide are in English and German, numbers included ("1,000.5" and
"1.000,5").

### Generators

- **Impact Dynamo**: catches falling blocks, pays FE by how far they fell and keeps the block.
- **Hydrostatic Generator**: paid by the water sources above it.
- **Photovore**: eats placed light sources and pays by how brightly they burned.
- **Corrosion Cell**: weathers copper one stage at a time and harvests the reaction. A block with less copper in it than a full
  one, such as Cut Copper or a slab, generates as much less.
- **Spawner Siphon**: holds a spawner's countdown and banks FE for every spawn it denies.
- **Enchantment Combustor**: burns the enchantments off gear and hands the gear back.
- **Geothermal Fissure Tap**: a plate over the finite heat pockets of the chunks it covers,
  its rating growing with the square of the plate; brings up Thermal Brine by the area of it, so a
  small tap makes little power and brine that is of use.
- **Tesla Array**: the endgame. A hexagonal deck under one huge coil, paid day and night, double
  in rain, twenty times in a storm, and from size 3 on it can seed a storm over itself.

### Machines

- **Resonance Crusher** (ores to dust between the prongs of a tuning fork on **Magnet Coils**, in three sizes, 9, 45 or 175 ores at
  a time: three raw ore make four dust, blocks of raw ore go in whole; each material has its own frequency, and the first ore of a
  new one calibrates it: after that an ore takes a quarter less time and FE, and anything else gives an extra piece now and then),
  **Crude Blast Furnace** (steel, no FE), **Electric Blast Furnace** (heating coils set its
  heat), both with a button that has them smelt what a furnace smelts, a batch at once, **Refinery** and
  **Chemical Reactor** (items and fluids through hatches),
  **Growth Chamber** (crystals from a seed, in a place where nothing shakes the ground),
  **Drilling Rig** (raw ore from under the bedrock, each chunk its own, up to four; up to three
  **Ore Maps** in it make it bring up more of the ore you want),
  **Particle Collider** (set by a slider to the speed its particles collide at, up to 0.99 of the speed of light: Darmstadtium out
  of lead and nickel, Blocks of Gold out of Blocks of Lead, a second Echo Shard or Nether Star in the larger rings, at full speed 64
  Quark Glue out of any pair, and out of a Block of Darmstadtium and a Block of Lonsdaleite a black hole; the faster, the longer it takes and
  the more FE a tick. One particle speeds up during the whole batch, seen and heard, and they collide the moment it has its speed.
  A **Collision Timer** in its wall sets the speed by what lies in the hatch), **Surge Bank**, **Crystal Charger** (fitted, ten Lead Flux Crystals a tick),
  five **Flux Crystals** (Lead, Nickel, Silver, Lithium and Darmstadtium, each made out of two of
  the one before and four times its size and rate) and the **Flux Coupler**, which charges what you carry and wear from the
  crystals in it, or with an Uplink Module from your networks' Energy Injectors; with Curios it has its own slot there.
- They make what the game gives only to those who go out and look for it. The crusher: sand, sugar, bone meal, string, magma cream
  and two scrap out of an Ancient Debris. The plants: clay, slime, gunpowder, leather, sponges, obsidian, magma, dragon's breath and
  Bottles o' Enchanting. Out of one of its own the Growth Chamber grows lapis, prismarine, calcite and, slowly, diamonds and
  emeralds (these two and lapis in our own Thermal Brine alone), and the Particle Collider makes a second Heavy Core, Elytra, Enchanted Golden Apple or Heart of the Sea.
- **Corium**, made in the Chemical Reactor of the Thermal Brine of our own tap alone, burns whoever stands in it ten times as hard
  as lava and what is dropped into it as lava does, lights nothing and leaves water alone.
- Four machines that work in a box of the world, its size and offset set for each axis and drawn
  in the world: the **Block Shifter** (breaks, places or swaps blocks, learns each kind once, takes a
  Silk Touch or Fortune book, which an Ultimate Tier Upgrade never uses up; what ores give a player as experience goes into a
  tank as Liquid Experience, and with its Fluids button on it takes the source blocks of its area into a second one), the **Pump** (draws from a pool that never runs dry and leaves it, or
  drains one and fills the hole), the **Harvester** (cuts what is ripe and sows it again in the same
  tick, fells whole trees, mangroves with their roots too, and plants again what stood there) and the **Arc Pylon** (arcs that jump from mob to mob,
  drops into its slots, experience into its tank as Liquid Experience; its button says hostile mobs, all
  mobs, everything or players only). A tier makes their area
  larger, up to 33 blocks an edge, and has them take up to 14 times as much at once; the upgrades make them faster, up to 126 blocks or
  plants a tick, and the config limits how many blocks they work in a tick. What they gather lies in sixteen slots.
- The **Black Hole**: it destroys everything within 11 blocks and pulls everything within 24. What it takes makes it
  larger, and too much at once makes it collapse. A **Containment Cell**, used on it, closes a force field around it
  that things pass through and nobody else does. The cell requires 2,000,000 FE a tick and starts with a full
  buffer. Its hatches are built in, one for energy, one for items and one for redstone on each side: it feeds the hole what comes
  in there, without ever stopping by itself, and says its size as a redstone signal. A **Compound Pebble**, shot past the
  hole with the **Slingshot**, can split in two: the hole gets smaller, and one half comes out as **Exotic Matter**.
  It leaves alone what its owner may not break, unbreakable blocks, and what two tags for modpacks list.
- Three stores, multiblocks of three to nine blocks a side that need no power: the **Flux Vault** (FE in **Flux
  Racks**, four Flux Crystals of any metal to a rack), the **Stratum Tank** (up to eight fluids in layers behind its
  glass) and the **Depot** (items in **Crates**). The larger one is,
  the more each block in it holds, up to 20 times as much: 140 TFE, 1.76 million buckets and 449 million items. A closed band of
  **Storage Rings** round the walls multiplies that, Steel by 3, Tungsten by 10, Darmstadtium by 40 and Exotic Matter by
  1,000,000; taken off again it takes nothing with it. Hatches in the floor and the crown, walls of **Flux Glass** or
  casing. Add-ons go where the hatches go: the **Compression Add-on** counts the nuggets, the ingots, the blocks and whatever
  packs those nine to one again in a Depot as one type and lets you choose the form pipes and storage systems see, the
  **Void Add-on** destroys what comes into a Depot or a Stratum Tank and no longer fits, and the **Crafting Add-on**
  is a crafting grid over everything in a Depot. AE2, Refined Storage and Jade read the true amount of a store, past two billion
  too. A Crate on its own is a drawer. The vault's window puts crystals in and takes them out by the stack, and all
  you carry with one key.
- Tools and armor run by the Flux Crystal in them, better with a better one: the **Tuning Drill** (one block, 3x3 or
  the vein, and faster at what it has dug before), the **Arc Cutter** (whole trees, a big one over several ticks, or single logs by a switch, and
  leaves a house beside them alone that keeps clear of the leaves), the **Arc Caster** (an arc that jumps from monster to monster) and the **Arc Suit** with thirteen
  modules. Helmet: Night Vision, Water Breathing, **Saturation** (eats food from your inventory) and **Purification** (keeps harmful effects off).
  Chestplate: Flight, **Undying** (a hit that would kill you leaves you standing, once a minute, before a Totem of Undying is used) and **Reach** (blocks and mobs). Leggings: Swiftness (separate speeds for walking and
  sprinting, with or without FOV effects), **Fins** (nothing slows down your movement, swimming or mining) and **Fire Resistance**. Boots:
  Feather Falling, **Jump Boost** (up to four blocks) and **Silencer** (no vibrations from your steps). Everything they do costs a share of what the crystal
  holds, so a full charge does as much with every crystal. From Lithium on drill and cutter are faster than netherite with Efficiency V.
  The suit takes 40 to 95 % off any damage, magic and falls too.
  What one swing or tree drops lies in one place, and the drill outlines what it will take, through walls as well. Their window
  opens with a key of its own (I).
- The Arc Suit is worn as a model of its own in three looks, **Bulwark**, **Vector** and **Stormcaller**, picked for each piece
  in its window, free. Its lights shine in the dark in the color of the crystal. The leggings step up a block by a switch
  of their own, whatever the speed is set to. Armor trims do not show on it.
- Nine modules for the tools, one slot for each step of the crystal, four at most in the Arc Cutter: **Haste** (faster), **Magnet** (drops come to
  you), **Area** (5x5, longer veins, more targets), **Smelting** (smelts what the drill mines), **Replanting** (replants felled trees),
  **Live Edge** (three more targets, more damage), **Focus** (one target, twice the damage), **Stun** and **Uplink** (wirelessly charges the tool in your hand from your networks' Energy
  Injectors).
- Every module and upgrade says what it fits. With Shift held a tool, a piece of the suit and an upgrade show it in pictures, a free
  slot shows what goes in, and the modules you carry that would go in are marked while the tool's window is open.
- The Block Shifter, the Harvester and the Arc Pylon have a second slot for a Filter, for their drops: what it does not allow is
  destroyed, and experience is always kept.
- Every item and fluid hatch has a slot for a Filter, and so have the Block Shifter, the Pump, the Harvester, the Arc Pylon, the
  Photovore and the Impact Dynamo: what the Filter does not allow is left alone. The Filter opens in its slot with a right click.
- The Block Shifter has a slot for a tool, beside the one for a book. It breaks blocks with it as a hand does, with its enchantments and
  all it does by itself, wears it by as much, stops before it breaks and charges one that runs on FE.
- A Filter used while sneaking on a block that holds nothing, or on a mob, puts that block or mob on its list. Its window also has a
  list of every mob to pick from, with a search by name and id.
- The **Wrench** turns a machine and, used while sneaking, takes it down into your inventory with everything
  it held but the FE in its buffer, which is lost as under a pickaxe; on a hatch it flips the IN or OUT toggle. It does the same to other mods' machines where
  a mod lets any wrench do that, and their wrenches do it to ours.
- One chassis for every machine: input and output per side (or None, which leaves the side to pipes
  and other machines), redstone modes, four upgrades (energy, speed, overclock, stack), and five tiers for pads and the machines
  that work in the world. Upgrades
  and the tier go in a panel beside the window, behind a tab, each row saying what is fitted,
  what it buys and what it costs.
- The **Config Card** copies a machine whole: sides, redstone mode, area, size, network, Filters, upgrades and tier. Sneak
  and use it on the finished machine, then use it on another one: a window sets up this one or all of its kind connected to it, up
  to 256, and says beforehand what that takes, what you have and what you get back. A machine you place with the card in your
  off hand is set up at once. Upgrades come out of your inventory and then out of the ME or Refined Storage system the
  card is linked to (the link slot of a Wireless Access Point; sneak and use on a block of a Refined Storage network).
- The mouse wheel turns every button that goes through its settings, in every window, puts a switch on (up) or off (down)
  and counts a number with arrows up and down.
  A machine that works in the world goes by a new setting after a second, so nothing breaks by one you only pass.
- Machines that make things draw on five energy tiers, 20 to 50,000 FE a tick an operation:
  the crusher, the Block Shifter, the Pump and the Harvester on the first, the Arc Pylon on the second,
  the Electric Blast Furnace, both plants and the Drilling Rig on the third, the Growth
  Chamber on the fourth, the Particle Collider on the fifth.
- An ore out of the Drilling Rig takes 200,000 FE, a tenth of what it took in the test builds; its speed and its mud are
  the same. A config file written by one of those keeps the old price: delete the key `energyTier` under
  `[drilling_rig]` in `actualgenerators-server.toml` to get the new one.
- Every multiblock has its controller in the middle of the front of its lowest course, but for the
  Geothermal Fissure Tap, which has it in a side of its cap. Each is one connected surface once it
  stands, drawn with as few quads as its picture needs. Reactor Glass is see-through.
- Machines shine while they work, a multiblock on its hatches and heating coils too, and go dark two seconds after.
  Flux Vaults, Stratum Tanks, Depots and Surge Banks always shine.
- A machine that finds nothing in its area says where the area lies: "Area: 1×1×1, 1 block in front of the machine".
- Lightning does no damage to a player who wears a piece of the Arc Suit, and a strike fully charges the crystal in the chestplate.
- Machines are heard while they work: the crusher at the frequency of its material, the collider
  at the speed of its particle, a multiblock when it forms, the Linking Tool when it links and
  unlinks. Subtitles in both languages, and a volume for the machines in the client config.
- **Compressed Diamond**, **Double** and **Triple Compressed Diamond**: nine of a block each, and back. Those of AllTheCompressed,
  Compressed Blocks and Compressium count as ours. **Lonsdaleite** grows out of a Triple Compressed Diamond in the Growth Chamber.
  Lonsdaleite and Darmstadtium come as nuggets and blocks too; both blocks carry a beacon.
- The Particle Collider shows the speed of its particle and the speed the other one is let in at, as a share of
  the speed of light, where other machines have a progress bar; Jade shows the same. You hear and see the
  particle speed up, collide and slow down: a light comes out of the detector and races round the tube as fast as the particle is, the faster the
  brighter the ring stays behind it, until all of it shines; the hum rises with the speed, and a collision sends out two rings of light, one level and one upright. No
  place of a ring flashes more than three times a second, and with the game's lightning flashes hidden the light comes round once a second at most.
- Multiblocks build themselves from the controller's window out of your inventory, show a
  hologram before the first block, and take hatches graded from plain to ultimate. A build or
  a resize that loses its player (logged out, dead, too far, the claim taken away) stops, says
  why, and the next press of the tab finishes it. The tab lists the blocks the size still takes
  and how many of them you carry.

### Logistics

- **Logic Pads**: wireless pads on machine faces, up to six on a block, on named networks
  with an owner and invites. Items, fluids, energy and a redstone level on sixteen channels;
  filters, four spreads, a Keep for what comes in and one for what goes out (each up to two billion), and an amount and a delay per pad. An Energy Injector
  pays for the items, fluids and chemicals a network moves (energy moves free), draws in its window what
  came in and went out over the last two minutes, and its Link Range Upgrades set the reach. In, Out and
  Push each have a redstone mode of their own (ignored, needs a signal, needs no signal), and
  Out and Push each have a spread of their own. Priority decides before the spread, whichever it is: the
  receivers of the highest priority are served first, and a lower one gets what they have no
  room for. The pads, the injector and the Linking Tool are made from copper, iron,
  amethyst and an ender pearl, so a network is there from the first steel.
- With Mekanism installed the pads carry its chemicals too: a tab of their own that works like the
  fluids tab, filters with chemicals and their tags, and tubes and ejecting machines that push
  into a pad. Without Mekanism nothing of it shows, and it is not required.
- Many pads, one setup: pads wearing one label on a network share their settings, their filters and
  their tier upgrade. Put an upgrade into one and every loaded pad of the label takes its own out of
  your inventory; take it out and all of them come back to you. A pad there was no filter or upgrade
  for keeps what it has and is counted by a red banner in every window of the label. A label is
  deleted from the list in the pad's window with two clicks; its pads keep their settings, filters
  and upgrades.
- One pad on many machines: a Config Card that holds a pad, used on the first and the last machine of
  a row, a wall or a hall, opens a window that puts the pad on every machine of a kind between them,
  on the sides you choose, up to 2,048 a press. Pads, Filters and upgrades come out of your inventory
  and then out of the ME or Refined Storage system the card is linked to, or the one the network's pads are on, unless the network is Public. The window
  says beforehand what it takes, what you have, what is missing and how many pads would be out of reach, and Take Off removes them again.
- Whatever a label, a Config Card, an import or a build takes out of your inventory, or puts back into it, is
  said once after the press, with how many of each, over the hotbar and over an open window too.
- The network overview, an eye in the list of networks, shows what a network moves a tick, by channel
  and by thing, with a chart of the last two minutes; every pad, with a search and a button that
  opens the pad's window from where you stand; and what every injector pays.
- **Statistics** over the last minute, ten minutes, hour or ten hours: every item, fluid and chemical a
  network moves with its rate and up to four of them on a graph, the FE that comes in and goes out and
  where, which pads do most, and which stand still and why. A tab on the Energy Injector and on every
  pad opens them, or the Linking Tool used in the air, and the three stores have their own. They count
  only while a window is open; a server setting makes them count all the time.
- A placed pad shows what it does: the channels it works on share its ring in their colors,
  red corners say it waits for a redstone signal or is paused (dark red: it runs without one),
  and the Linking Tool draws a triangle for every channel a pad sends or receives on.
- A pad is a pad however it arrives: by hand, by Construction Sticks along a wall of machines,
  or by a Building Gadget that copied one; machines moved by the Cut and Paste Gadget take
  their pads along as they were. A pad aimed at another pad's edge goes beside it, and a pad
  nobody placed is the first player's who links it.
- A pad is also a door for whatever the block behind it pushes. A pattern of an AE2 pattern provider
  or of a Refined Storage Autocrafter goes whole to one machine through the pads on the provider, so a machine with one pad
  per ingredient gets every part; AE2's blocking mode counts per machine, and so does the Autocrafter's lock until the machine is empty. In the
  Pattern Access Terminal the provider goes by the machines behind the pads. Items, fluids and, with
  Applied Mekanistics, chemicals go together, and the ports of one multiblock of Modern Industrialization, Immersive Engineering,
  Oritech, NuclearCraft or Advanced Rocketry are one machine. A core with pedestals or injectors
  round it, of any mod, takes a pattern laid out over all its blocks: a pad on each, one channel for
  the whole of it, the core's pad on the highest priority, Keep 1 on all of them. None of these mods is required.
- A pad on an AE2 or Refined Storage Interface brings things straight into the system, by the
  system's own priorities, and Keep counts everything the system holds (Keep 64 stops at 64 in the
  whole system). Out takes only what the Interface has in stock. Chemicals too, in an ME system
  with Applied Mekanistics.
- Two pads on one block can send to each other: a machine's output back into its input, or a chest's
  items into the slots a filter names.
- A Filter holds up to 270 entries. An entry is an item, a fluid, a chemical, a tag, a whole mod or
  a name (`iron`, `*_ingot`, `raw*|*ore`), and can ask for several things at once: this tag, from
  that mod, enchanted or not, with this much durability left. Each entry can have its own Keep, its
  own Amount a send and its own slots of the block, so one pad stocks a machine with 64 of one thing
  and 16 of another. In, Out and Push are switched for each entry, so what is pushed into a pad has a
  list of its own; an entry from before does for Push what it does for Out.
- A network is private, public or, with FTB Teams installed, its owner's team's. Its owner can give it
  another name with the pencil in the network picker, and the picker has a search box once it lists
  more than eight networks.

### Windows

- One dark look for every window, with the color of the machine it belongs to; what works is lit, and a line at the
  bottom says why nothing happens. The tooltip of that line says what to do about it.
- Esc goes back to the window before, and a key at the top left does the same; E closes them all. A hatch leads to its
  controller by a tab.
- The Logic Pad's window has a card each for In, Push and Out, with a switch and only that card's settings. The head of a
  card says what goes through it per tick, or why nothing does, and a card that is off says what it would do. A kind
  is on a channel while a pad of the network has one of its cards on.
- The Filter, the network overview, the network picker and the pad area are as big as the Logic Pad's window. A Filter
  shows its list and the open entry side by side, and each row says what its entry does. The overview shows each pad's
  channels in their colors and how much of the busiest things came in during the last minute. The picker shows eight
  networks with their owner and their pads.
- What cannot be undone asks for a second click: leaving a network, handing it over, removing a member, pasting over a
  pad that is set up. A text box keeps what was typed when you click beside it, and a red one says what fits.

### World

- Lead, nickel, silver, wolframite, bauxite and Rock Salt in the overworld, each through a
  biome modifier a datapack can turn off. Chunks made before the mod was added get none.
- A dispenser pours our buckets and fills an empty one with our fluids, as it does with water and lava.

### Guide

- A GuideME guide with a page for every block and item. The pad window has a Guide tab that
  opens the Logic Pads page (only with GuideME installed), and the page "For Pack Makers" lists
  the config files, the recipe types, the tags and what another mod's block has to offer.

### Recipe viewer

- JEI pages that look like the machines' own windows: gauges for fluids, the energy bar, the
  arrow at the recipe's own time, and under a multiblock's recipe a strip that steps through its
  sizes. Pages for what the generators and the Crude Blast Furnace burn.
- A calculator page for every multiblock: size, coils and upgrades in, blocks, materials and
  what it makes a minute out; or type a goal and get the smallest box that reaches it.
- A click on the arrow in a machine's window opens its pages.

### Known issues

- No EMI support yet.
- With Ender IO 8.2.14-beta, a capacitor bank on a chunk border can take a server down when its
  chunks unload (Ender IO issue 1512, not this mod's).
