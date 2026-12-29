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
the sixteen in a row under its header, each with its number, which is dark while the channel carries nothing.
Where this pad does something the cell is filled with the channel's colour. Click a cell to pick the channel.

## Three levels

The window is three levels:

1. **The channels** in a row. The box at its end names the one you picked; click it to give the
   channel a name of its own. A channel this pad does something on is filled with its colour, and three
   marks at its foot say what: blue is In, orange is Out, purple is Push, dark is off.
2. **The tabs** under them pick a kind: Items, Fluids, Energy or Redstone, and with Mekanism
   Chemicals after the fluids. The same three marks
   stand under each tab, for that kind on the open channel.
3. **The cards** are everything this pad does with that kind on that channel: **In** at the left, **Push**
   under it, **Out** at the right, each with a switch in its head. A card that is on shows its settings, one that is not
   says what it would do. The Filter for the kind lies below, beside your inventory.

The head of a card that is on says how much really goes through it a tick, over the last few seconds, or in a word why
nothing does: *waits* for a redstone signal, *paused*, *too far*, *no network*. Hover over it for the whole reason and what
to do about it.

Nothing on a tab is shared with another tab. A pad can pour energy on white while it trickles
items on white, each with its own numbers, its own spread and its own redstone modes. Items,
fluids, chemicals and the redstone tab have a Filter slot each; energy has none, and no Keep.

## What a channel carries

A channel carries a kind while a pad of the network has one of its cards on for it: nothing else is to be set. Switch
the last one off and the kind is off the channel. Every channel is empty until then.

A pad can be set up before it is on a network. Its cards come along when it joins one and go with it when it leaves.

## What this pad does with it

- **In**: this pad receives this kind on the channel.
- **Out**: this pad sends this kind on the channel, pulling it out of the block behind it.
- **Push**: what the block behind the pad pushes into it leaves on the channel. Out is the timed
  pull; Push is the door, and a hopper or a pattern provider behind the pad wants only the door.
  See [Logic Pads](logic-pads.md).

Click anywhere on a card's head to switch it; any of them may be on at once. In and Out are separate on purpose. One pad on a chest can
send cobblestone on white and receive iron on lime, or send and receive on the same channel. A
face that can only be one or the other is the most common complaint about wired logistics, and
a pad is a face.

Two pads on one block can send to each other: a machine's output goes back into its input, and a chest's items go into the slots
the other pad's filter names. To keep what a machine makes out of its own input, give the pad on In a filter or a channel of its own.

## Spread

Every sending pad has its own spread for each kind on each channel, one for what it sends and one for what is
pushed into it: the button **To** on Out's card, and the first one on Push's. Two pads that send on the same channel can each spread their own way, and a pad's
spread can be set before the pad is on a network. A left click goes to the next one, a right click
to the one before, and the tooltip lists all four:

- **Nearest first** ("Nearest" on the button): a sender hands everything to the highest-priority receiver, nearest first
  among equals, and only moves on when that one is full. This is what "send it over there" means,
  so it is the default.
- **Round robin** ("Turns"): each send goes whole to the next receiver in line, and the line moves along
  one place every send, so three chests fill in turn.
- **Random**: each send goes whole to a receiver picked at random.
- **Even split** ("Even"): a sender shares what it has on offer evenly among its receivers, and the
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

In, Out and Push have a redstone button each, the one with the lever.

- **Always**: runs whatever the signal.
- **With signal**: runs only while there is one.
- **No signal**: stops while there is one.

A left click steps forward, a right click back, and the tooltip lists all three. While the signal holds
a job back, its button is red and its head says *waits*. To switch a job
off, click its head. The signal is the
one into the pad's own block: a lever or a redstone block beside the pad, not a redstone block
beside the machine it is on.

A fresh pad starts with In and Push on Always and Out on With signal: it pulls nothing out
of its block until a lever beside it is on or Out is set to Always, and it receives and passes
on what is pushed into it either way. Each job has its
own mode, so a pad can keep taking items while a signal holds back what it sends, and items on
white can wait for a lever while energy on white keeps flowing.

For redstone *over* the network, a level read behind one pad and put out behind another, see
[Redstone over the network](redstone.md): the last tab.
