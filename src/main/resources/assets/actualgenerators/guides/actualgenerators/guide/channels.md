---
navigation:
  title: Channels
  parent: logic-pads.md
  position: 10
---

# Channels

A network has sixteen channels, one per dye colour. Each channel carries **any set** of items,
fluids, energy and redstone for the whole network: one kind, two, or all of them. With Mekanism
installed there is one more, its **chemicals**. A pad's window shows
the sixteen as a palette along the top: the colour, faded while the channel carries nothing, and
an arrow up or down when this pad sends or receives on it. Click a cell to pick the channel.

## Three levels

The window is three levels, one band each:

1. **The palette** picks a channel.
2. **The tabs** under it pick a kind: Items, Fluids, Energy or Redstone, and with Mekanism
   Chemicals after the fluids. The tabs are pictures, since the names do not fit; the band above them names the channel. The small box on a tab is
   filled in the network's colour and ticked when the channel carries that kind, and dark when
   it does not.
3. **The open tab** is everything this pad does with that kind on that channel: whether the
   channel carries it, In, Out and Push with a redstone button under each, the spread, the Filter
   slot and the four numbers.

Nothing on a tab is shared with another tab. A pad can pour energy on white while it trickles
items on white, each with its own numbers, its own spread and its own redstone modes. Items,
fluids, chemicals and the redstone tab have a Filter slot each; energy has none, and no Keep.

## What a channel carries

The first thing on a tab is a box with a check mark: whether the channel carries the tab's kind,
for the whole network. Click it to switch. A channel with nothing switched on carries nothing, and
every colour waits to be told.

Before a pad is on a network the kinds live on the pad, and the first network it joins takes them
for every channel nobody has given a job yet.

## What this pad does with it

- **In**: this pad receives this kind on the channel.
- **Out**: this pad sends this kind on the channel, pulling it out of the block behind it.
- **Push**: what the block behind the pad pushes into it leaves on the channel. Out is the timed
  pull; Push is the door, and a hopper or a pattern provider behind the pad wants only the door.
  See [Logic Pads](logic-pads.md).

Click to toggle; any of them may be on at once. The two are separate on purpose. One pad on a chest can
send cobblestone on white and receive iron on lime, or send and receive on the same channel. A
face that can only be one or the other is the most common complaint about wired logistics, and
a pad is a face.

Two pads on one block can send to each other: a machine's output goes back into its input, and a chest's items go into the slots
the other pad's filter names. The block itself comes last, after every other receiver of the same priority. To keep what
a machine makes out of its own input, give the pad on In a filter or a channel of its own.

## Spread

Every sending pad has its own spread for each kind on each channel, shown on the spread button
by two letters. Two pads that send on the same channel can each spread their own way, and a pad's
spread can be set before the pad is on a network. A left click goes to the next one, a right click
to the one before, and the tooltip lists all four:

- **Nearest first** (NF): a sender hands everything to the highest-priority receiver, nearest first
  among equals, and only moves on when that one is full. This is what "send it over there" means,
  so it is the default.
- **Round robin** (RR): each send goes whole to the next receiver in line, and the line moves along
  one place every send, so three chests fill in turn.
- **Random** (RN): each send goes whole to a receiver picked at random.
- **Even split** (ES): a sender shares what it has on offer evenly among its receivers, and the
  front of the queue moves along one place every send, so three chests fill together rather than in
  turn. It shares what is actually there, never the budget: a chest holding sixty-four never hands
  all sixty-four to the first receiver. What a full one leaves of its share goes to the others in
  the same send.

Priority comes first under every spread, highest first and nearest first among equals. Round
robin and Random take their turns among the receivers of the highest priority, and Even split
shares among them. A lower priority gets something only once every receiver above it is full,
so an overflow chest at a low priority works under any spread. The first
three cost one insert per send and one more for every full receiver passed over;
even split costs one per receiver, which is what filling everything at once is worth. With
hundreds of receivers on one channel that adds up, so it is the one to pick on purpose.

## Redstone

Under In, Out and Push sits a torch button each: that job's redstone mode.

- **Ignored**: runs whatever the signal.
- **Needs a signal**: runs only while there is one.
- **Needs no signal**: stops while there is one.

A left click steps forward, a right click back, and the tooltip lists all three. To switch a job
off, press In, Out or Push itself. The signal is the
one into the pad's own block: a lever or a redstone block beside the pad, not a redstone block
beside the machine it is on.

A fresh pad starts with In and Push on Ignored and Out on Needs a signal: it pulls nothing out
of its block until a lever beside it is on or Out is set to Ignored, and it receives and passes
on what is pushed into it either way. Each job has its
own mode, so a pad can keep taking items while a signal holds back what it sends, and items on
white can wait for a lever while energy on white keeps flowing.

For redstone *over* the network, a level read behind one pad and put out behind another, see
[Redstone over the network](redstone.md): the fourth tab.
