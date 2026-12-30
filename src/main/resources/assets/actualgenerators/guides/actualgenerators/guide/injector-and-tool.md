---
navigation:
  title: Networks, the injector and the tool
  parent: logic-pads.md
  position: 40
item_ids:
  - actualgenerators:linking_tool
  - actualgenerators:energy_injector
  - actualgenerators:link_range_upgrade
  - actualgenerators:unbound_link_card
---

# Networks, the injector and the tool

## The Linking Tool

<RecipeFor id="actualgenerators:linking_tool" />

The **Linking Tool** does one thing: it puts pads and injectors on networks. Use it on an unlinked
pad or injector and the **network picker** opens: type a name and press Create, or pick a network
from the list. Use it on a linked one and the block's own window opens; its network line picks
(left click) or leaves (right click, twice within three seconds).

The tool remembers the last network it put a block on. The picker lists that one first, framed in
white, and **Enter** puts the block on it, so linking a row of pads is a click and Enter each. Type
a name first and Enter makes that network instead.

Hold the tool and every pad and injector in view is drawn through walls, in its network's color,
with the network's name; each network's center is drawn too, with a line from it to each pad. Round
the center a globe of lines marks the sphere a pad has to stand inside, with the reach written at
the top; the world hides it, so inside a base it stays out of the way. A network that reaches its
whole dimension has no globe. **Sneak and use** the tool to choose what it draws: pads, centers and lines, the reach,
and whether the first two show through walls. **Use** it in the air, with no block in reach, and the
**statistics** of the network it last picked open, from anywhere.

Under a pad's network name the tool draws small triangles for what that pad does, a column a
channel in the channel's color: up for sending, down for receiving. They are dim while the pad is
paused and on a pad that is on no network yet, where they show what it would do.

## A network is a named, colored thing you make

No pad ever joins a network on its own. A network with nothing left on it is kept, with its
channels, color and labels, until its owner clicks the cross on its row in the picker; there is no cross while anything is still on the
network. The **pencil** on a row gives one of your networks another name: type it, then the green
tick or Enter; Esc leaves it as it was. Its pads, labels and invited players stay. With more than eight
networks a **search box** stands over the list: it looks in the names and in the owners' names, and
Enter takes the first one found. The picker has sixteen dye cells
that paint the current network; a fresh network gets a color of its own so two are told apart
before anyone picks.

## Whose network it is

A network belongs to whoever created it, and it is **private** until they say otherwise: nobody
else sees it in their picker, can put a pad or injector on it, or can so much as open the window of
one that is on it. A refused click says so on the action bar. The picker shows the owner over the
colors, and under them a button that reads **Private** or **Public**; the owner clicks it to open the
network to everyone, and again to close it. Closing it takes the pads and injectors of everyone else off,
so while there are any the first click only asks.

With FTB Teams installed the button has a third state, **Team**: everyone in the owner's FTB team
uses the network as an invited player does. Allies are not in the team. Who leaves the team is off
the network at once, and the pads and injectors they placed come off with them. Without FTB Teams a
Team network is private, and keeps its pads.

Below that the owner invites players by name: type it and press Invite, or Enter. Invited players
use the network as the owner does, short of inviting others, painting it or opening it up. The
list shows who is invited, each with a crown that hands them the network (you stay invited) and an
**x** that takes them off. A player taken off can no longer open any pad on the network, and every
pad and injector they placed comes off it with them, the ones in far-off chunks when those load.
Breaking is never refused by the mod: that is a claim mod's job.

On a Public network a visitor can link an Energy Injector of their own and take it off again, but nobody else's.

Server operators (permission level 2) own every network, so nothing is stuck when an owner leaves
for good.

A network from before there were owners belongs to everyone, and its owner line reads **Claim**:
one click makes it yours, and private. While somebody else has pads or injectors on it, the first
click only asks, as they come off it.

## Reach is measured from the center

A network's center is the mean position of its pads in its home dimension, the one with the most
pads, moved every time a pad joins or leaves. Every pad of the network reaches as far from that
center as the network does, so a network grows from the middle out rather than from whichever pad
was placed first. The injectors do not count: one pays from anywhere while its chunk is loaded.

A network reaches 16 blocks until its reach is fitted in an **Energy Injector** on it: put Link Range
Upgrades and the Unbound Link Card in the injector's window, or sneak and use them on the injector. With more
than one injector on the network, the best one counts. Break an injector and it drops what it held,
and the network loses that reach.

The pad window's network line turns red with "out of reach" when a pad is too far.

### Link Range Upgrade

<RecipeFor id="actualgenerators:link_range_upgrade" />

Each one doubles the reach: 32 blocks with one, 256 with four, 16,384 with ten. A full slot, 21 of
them, reaches every pad in the network's home dimension, however far.

### Unbound Link Card

<RecipeFor id="actualgenerators:unbound_link_card" />

Every dimension, at any distance: the only way a pad in the Nether joins a network centered in the
Overworld. A network takes one card; every other injector on it refuses a second.

## The Energy Injector

<BlockImage id="actualgenerators:energy_injector" scale="4" />

<RecipeFor id="actualgenerators:energy_injector" />

Moving things costs FE, and the injector is what pays. Link it onto a network with the same tool and
the same two clicks as a pad. Every send of items, fluids or chemicals is paid for out of the injectors on the
network, a price per item and per bucket, and every budget is clamped to what the network can afford
before anything moves, so with flat injectors no pad sends any of the three. Energy, redstone and
what a block pushes into a pad are free: moving power costs no power.

It holds 32 million FE and takes in as much as anything gives it in a tick: no cap of its own. A [tool with an
Uplink](tools-and-suit.md) charges itself out of it, too, and so does a [Flux Coupler](energy-storage.md) with one. Both leave it a tenth.

The injector **auto-pulls energy by default**, as only the Surge Bank also does: set beside a
generator or a bank, it fills without a pad. A pad on the same network can feed it too, since
energy moves free.

Its window says what comes in and what goes out a tick and draws both over the last two minutes, from the moment
it is opened. Point at the graph and both rows show that second. Point at the network to see how many pads it pays for
and what they cost it.

Injectors are drawn by the tool like pads, but they are not part of the reach and get no line to
the center.

## The overview

Every network row in the picker ends in an eye. Click it and the network is laid out in three tabs at the
right edge, under its name, its owner and its center. Looking joins nothing; the arrow at the top left is the picker again.

- **Live** is what the network moves. Pick items, fluids or energy (chemicals too with Mekanism) and a channel, or all
  channels. The rate is per tick, averaged over the last ten seconds; the chart has a column for every second and
  holds two minutes; at the bottom right are the things that move most, with how much of each came in during the last minute, hover one for
  its rate. Counting starts when the window opens.
- **Pads** is every pad on the network: the block it is on, its label or place, and a piece for each link in the channel's
  color with the kind's picture and an arrow for In, Out and Push; "+3" says how many more there are, and pointing at the line
  names them all. Under the name stands how the pad does: "In reach", or what is wrong with it, such as "Paused", or "System off" for a pad on
  an ME or Refined Storage system without power or a channel. The bar at the front of the line is green, red where something is wrong
  and gray where the chunk is not loaded. Type in the box to find a pad by its label, its block or its place.
- **Injectors** is every injector, what it holds and what it pays a tick.

Click a pad or injector line and the block flashes red in the world for seven and a half seconds, through walls, tool in
hand or not. The button at the end of a pad's line opens that pad's own window from where you stand: the pad has to
be loaded and in your dimension, and a claim that keeps you from the pad keeps you from its window. The network's line in that
window leads back to the overview.

## Statistics

What a network moved over time: the last minute, ten minutes, hour or ten hours, picked at the top. The
tab on the side of an Energy Injector's window and of every pad's opens it, and so does the Linking Tool used in
the air. An injector that is on no network shows its own FE.

- **Items**, **Fluids** and **Chemicals** (with Mekanism) list every thing that moved, the busiest first, each
  with its rate per tick. **Energy** has what came in on the left and what went out on the right, each with the
  pads and injectors it went through; FE a pad brings to the network's own injector has come in and is still there.
- Click a row to draw its line, up to four at once; a fifth takes the place of the first. Until you
  click, the busiest three are drawn. Point at the graph and every row shows what it was at that moment.
- **Pads** has the pads that move most on the left, and on the right those that stand still, with the reason: out
  of reach, nobody takes it, held by redstone, nothing to send and so on. What you have to see to comes first.

Counting starts when somebody opens the window and ends two seconds after the last one closes it, so a network
nobody looks at pays nothing for it. On a server where `alwaysCount` is on in the config, everything is counted all
the time and the window opens with what went before. A restart begins anew. A network names 64 items, 64 fluids and 64
chemicals; what moves less than those is one row, "Others".

The [stores](stores.md) have the same window for what goes in and out of them.
