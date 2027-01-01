---
navigation:
  title: Logic Pads
  icon: actualgenerators:logic_pad
  position: 80
item_ids:
  - actualgenerators:logic_pad
---

# Logic Pads

Wireless logistics for items, fluids, energy and a redstone level, and for Mekanism's chemicals
where that mod is installed. No cables, no pipes: a
**Logic Pad** is a flat pad stuck onto a face, and pads on the same named network hand things to
each other.

<RecipeFor id="actualgenerators:logic_pad" />

## A pad is a face

Sneak and place a Logic Pad against a face of a chest, tank or machine. One block position holds
up to six pads, one per direction, so a single pad block in a one-wide gap serves the machines on
both sides. Pads are waterloggable and water never washes one off. A pad aimed at the edge of
another pad goes beside it, on the machine behind its own spot, so a row along a wall of machines
goes on by clicking along the row; a builder's wand or gadget from another mod lays the whole wall.

A pad has no inventory, no tank and no buffer. It reads and writes the block it is on through that
block's own sided capability, so a machine's face rules still apply and a pad never gets round them.

## A working link

1. Put two pads on one network with the **Linking Tool** (see [the injector and the tool](injector-and-tool.md)).
2. Open a pad's window. Pick a channel in the row of sixteen and open the tab of the kind you
   want to move. Then switch **Out** on at the sending pad and **In** on at the receiving one: click the head of its card.
3. A fresh Out waits for a redstone signal, and its head says so: *waits*.
   Give the pad a signal, or click the redstone button on Out's card until it says *Always*.

Nothing else is set up for you: a fresh network carries nothing, and a
pad does nothing until In or Out is on. Filters, priorities, keep, amount and delay are all optional.

What cannot be taken back asks for a second click within three seconds: leaving a network, Reset,
Import on a pad that is already set up, and closing or claiming a network other players have pads on.
The button turns red and its tooltip says what is lost.

A pad can be set up completely before it is on any network. The network line reads red until it
is on one, and what you set comes along.

## What a pad shows

A placed pad wears what it does. Its ring takes the color of every channel the pad sends, receives
or passes a push on, shared between them, lowest channel first, clockwise from the top; a pad that
does nothing yet has a dark ring. The corners say what the pad asks of redstone: bright red where a
job that is switched on needs a signal, and while the pad is paused; dark red where
one runs only without a signal; plain where every job ignores it. A fresh Out starts on With
signal, so a sending pad wears bright red corners until that is changed.

The corners follow the setting, never the signal: a lever beside a pad changes nothing about how it
looks.

## Wireless costs FE for things, not for power

An **Energy Injector** is linked onto a network the same way a pad is, and pays FE for the items,
fluids and chemicals its pads send; the prices per item and per bucket are server config. Energy, redstone and
what a block pushes into a pad are free, so a network whose injectors are flat still carries those. A network's
reach is fitted in its injector too: without one it reaches sixteen blocks from its center. An injector's window says what it
paid a tick, over the last second.

## Pushing into a pad

A pad is also a door. Anything the block behind it pushes into the pad (an AE2 pattern provider, a
hopper, a pipe from any mod) goes straight out on the channels where the pad has **Push** on, to the same
receivers a send would reach, and whatever nobody takes is handed back in the same moment. The pad
holds nothing in between: no inventory, no tank, no buffer.

What is pushed is free and unmetered: no FE, no Amount, no Delay and no keep-behind, since the
pusher's own limits are the limits. Everything else still applies:
Push's redstone mode, the filters at both ends, priority, the pad's spread and the receivers' keep. Items,
fluids, energy and chemicals all go through this way.

**Push** is its own switch beside In and Out. Out is the timed pull from the block behind the pad, and a
hopper there would be pulled from as well as pushing, so leave Out off unless you want both.

A pattern of an AE2 pattern provider or of a Refined Storage Autocrafter goes whole to ONE machine. Every pad on the provider's faces is
one door, and all the pattern's ingredients go to a single block whose pads take every one of them
(a hatch counts as its structure's controller). A Metallurgic Infuser with one pad for the metal and
one for the infusing item gets both; two pads on the provider, on two networks, work the same. While
the machines a pattern fits are busy or full it is refused, and the autocrafting system keeps the ingredients. With
AE2's blocking mode on, a machine that still holds ingredients of a pattern gets no second one, so
twenty patterns go to twenty idle machines.

In the Pattern Access Terminal a provider with a pad goes by the machine the pad leads to, "Furnace (Pad)" for instance; where it leads to
several kinds, by its network's name, and the tooltip lists them. An Autocrafter at a pad takes the same name.

A Refined Storage Autocrafter pushes out of the side it faces, so the pad with Push goes there. Its setting that locks it
until the connected machine is empty works like AE2's blocking mode: a machine that still holds an item or a fluid is passed over.

Items and fluids go together in one pattern: switch both kinds on in the channel, **Push** at the
provider's pad and **In** at the machine's, each on both kinds. A machine of one block needs one
pad. A multiblock needs a pad on every input hatch its recipe uses, and all the hatches of one
standing multiblock count as one machine: ours, and those of Modern Industrialization, Immersive
Engineering, Oritech, NuclearCraft and Advanced Rocketry. Every hatch of any other multiblock counts as a machine of its own, and
blocking mode does not see what lies in the others.

Crafting that is laid out over many single blocks, an altar with its pedestals or a fusion core with
its injectors, works with any mod. Put a pad on every block of it, all on one channel, give the pad on the
middle block the highest priority and set **Keep** to 1 on every pad. When no block there could hold every
ingredient, the pattern is spread over them, all of it or nothing: its first item goes to the pad with the
highest priority, the others to the blocks round it.

- **Keep** says how much a block gets. Without it a block that holds a stack is given a stack: of nine
  chests for nine pedestals, all nine lie on one.
- The pads do not wait for a craft to finish. AE2's pattern provider does, if you tell it: set its **Lock
  Crafting** to **Until primary crafting result is returned** and send the finished item back into that
  provider. With its **Blocking Mode** on, the next pattern waits while an ingredient still lies on any of
  the blocks.
- A provider with two altars needs a channel for each. On one channel the pads cannot tell them apart.
- Mark the middle block by its priority every time. Where all the pads of an altar have the same one, a
  block alone on another channel with a higher priority is taken for the middle.
- A machine that could hold every ingredient, empty or not, gets the pattern whole or the pattern waits
  for it. Only a pattern of one single item or fluid goes by Keep there too: with a Keep below its amount it
  is spread, over pedestals and over other mods' machines of one block alike. For machines leave Keep off, or
  set it to that amount.
- Machines that each take only some of the ingredients look like an altar when they share a channel, and
  the parts are spread over them. Give each of them a channel of its own.
- The hatches of any other mod's multiblock work the same way when they are all on one channel with
  nothing else on it.

With Applied Mekanistics a pattern can ask for a chemical too, and it goes the same way: Push on the chemicals tab
at the provider, In on the chemicals tab at the machine. A Mekanism chemical tank takes only so much at once, so a
pattern that asks for more than that never goes into one. Machines take it.

## A pad on an ME or Refined Storage Interface

A pad on an AE2 Interface, the block or the flat one on a cable, or on a Refined Storage Interface brings
things straight into the system behind it, past the Interface's few slots.

- **In** hands items, fluids and chemicals straight to the system. It puts them where it always would: by the
  priorities of its drives, storage buses and disks and by what those are set to take. A system that is
  full, off or out of channels takes nothing, and nothing is lost.
- **Keep** counts everything the system holds. Keep 64 on such a pad stops at 64 in the whole system,
  however they got there, and two pads on two Interfaces of one system count the same things.
- **Out** takes only what the Interface has in stock, in its own slots and tanks, whatever the filter names. Set
  the Interface to stock what the pad is to take.
- On the redstone tab, **stock** reads how many the system has of what the filter allows for Out. Without an Allow
  entry, and on a public network, it reads what the Interface has in stock.
- Chemicals need a system that can store them: AE2 with Applied Mekanistics. In any other system they go into
  the Interface's own tanks, if it has any.

A pad on an AE2 Pattern Provider is a pad on a machine like any other: what it brings goes into the provider, so
Lock Crafting sees the finished item come back.

## Mekanism's chemicals

With Mekanism installed a pad's window has a fifth tab, **Chemicals**, between Fluids and Energy:
hydrogen, sulfuric acid, infuse types, slurries, everything that mod keeps in its chemical tanks. It
works like the fluids tab in every way: In, Out and Push, a spread, a Filter slot, the four numbers in
millibuckets, a fluid's rate for the pad's tier and a fluid's price from the injectors. A pad reads the
sides of a Mekanism machine as a tube does, so a side set to give nothing gives a pad nothing. Its
tubes and its ejecting machines push into a pad with **Push** on.

Radioactive chemicals move like any other. What a tank refuses stays where it was.

## Pages

- [Channels](channels.md): sixteen colors, any set of kinds, a tab per kind, spread and redstone.
- [The four numbers](pad-numbers.md): priority, keep, amount, delay, and typing them.
- [Redstone over the network](redstone.md): a level read at one pad and put out at another, for free.
- [Filters](filters.md): a filter item per channel and kind, a list of items, tags, mods and names, each allowing or blocking, with a Keep, an Amount and slots of its own.
- [The injector and the tool](injector-and-tool.md): networks, names, colors, reach and its upgrades, the overlay, the overview.
- [Pad upgrades](pad-upgrades.md): the tier of a pad.
- [Labels, the card and the clipboard](labels-and-cards.md): the same settings on many pads at once.
