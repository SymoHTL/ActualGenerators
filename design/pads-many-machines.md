# Pads: many machines, filters, overview, ME and RS systems

Status: picked 2026-12-24, being built. What is not marked as his pick is a call of mine inside his words and his to
change.

His picks (question tool, 2026-12-24): the area run is on the **"Config Card (Recommended)"**; it is paid from
**"Inventory + ME/RS (Recommended)"**, nothing is crafted for it; out of an ME or RS system goes **"Only what the filter
allows (Recommended)"**; whole recipe sets without AE2: **"no patterns inside our mod"**.

## His words (2026-12-24)

To the comparison of our pads with the newest Logistics Network (1.18.1, 2026-11-25):

"Many machines we need our own fix/way of doing that atleast at the same level as them / Filters match theirs or
better / Overview add stuff if it doesnt degrade performance / Reach i like ours more / Items per tick, diamond /
netherite, idk if anybody needs more than we do"

To the list "what they have and we lack": "1 i think they have an area tool, i guess we add it again / 3 we
definately need that / 4 no / 5 wdym they read the me system directly / 6 we can add that / 7 we can add that / 8
wdym"

"also if we put a pad on a thingy that is a AE2 or refined storage "ingest" block we should skip the buffer and
directly tell them to add it based on their rules ofc (prio and all that)"

The numbers: 1 pads on many machines at once, 2 live rates in the overview, 3 a stock number per filter entry, 4 a
first link without power (**no**), 5 reading a whole ME system, 6 sharing with the FTB team, 7 searching and renaming
networks, 8 whole recipe sets without AE2. Reach and rates stay as they are. "I guess we add it again" lifts pick 7 of
`design/pad-window.md` ("it required too much brain for the avg minecraft player"), so the flow has to be short.

Logistics Network is All Rights Reserved: what it can do is the measure, nothing of it is copied.

## 1. Pads on many machines at once

His pick: the **Config Card** (discarded pick 7 was "Area link on the Config Card"; this flow is
two clicks and a button), since it holds the pad to copy and says today only "This card
holds a pad setup, not a machine's" when it is used on a machine.

1. Used crouched on a finished pad: the card holds it (as today).
2. Used on the first machine: corner 1, a box is drawn from there to what the player looks at.
3. Used on the last machine: corner 2, and the window opens by itself.
4. The window: the kinds of block in the box with their counts (the clicked kind is chosen), the side (the clicked
   side is chosen, the six sides as in the side panel, more than one may be lit), what it takes ("32 pads, 40 with
   you", filters, upgrades), one button, Place.

Used at nothing: the corners go first, the card only when no corner is set. A corner is of one dimension. Corners are set
with the card in the main hand; in the off hand it sets up a pad as it is placed (pick 6). A card that holds a pad opens no
chest it is used on.

- **Set up like the card's pad**: network, channels, filters, upgrades, label. A block that has a pad on that side is
  left alone and counted ("4 have a pad there"); a switch sets those up too, off at first, and asks each pad's network.
- **A wrong run is taken back in the same window**: Take Off removes the pads on the chosen kind and side in the box, all of
  it back into the inventory. A second press on Place or Take Off stops the run.
- **Only whole pads are placed**: when the filters or upgrades of the card run out, the run ends there and says so. A pad
  without its filter would move everything.
- **Reach is shown before placing**: it is measured from the middle of all pads, so a big run can move the middle away from
  the old ones. The window says how many pads, old and new, would be out of reach; they are placed all the same.
- **Limits**, server config: a box of 32,768 blocks (theirs 10,000), 2,048 pads a run (theirs 2,048). Unloaded chunks in the
  box are not loaded for it, their share is counted.
- **Paid** with what the player carries, then out of the ME or RS system when a pad of the card's network stands on one of
  its Interfaces (his pick). Nothing is crafted for it.
- **Permission**: every place is asked like a hand's placing (`AsPlayer`, claims); a refused one is skipped and counted.
  The network is asked once (`PadSnapshot.mayBeUsedBy`).
- **Cost**: the box is read once when the window opens (32,768 block states) and nothing is read a tick. Placing goes 16
  pads a tick, as Build does: 2,048 pads in 6.4 seconds. The network works out its middle and tells its pads once a
  second and at the end, not once a pad.
- **Built 2026-12-24** as above. What the building decided, his to change: the corners stay on the card after the window
  closes, so using it inside the box opens the window again and Take Off is there the next day too; copying a pad starts
  the corners over; Take Off takes only pads of the card's network, and what does not fit into the inventory goes into the
  storage system and then to the floor; a filter that was set like the card's comes back blank; creative pays nothing and gets
  nothing back; nothing is paid out of a system for a Public network; a run goes on with the window closed; pads take the
  place of water, lava, grass and snow; free spots are done before pads that are set up too; a pad whose filters are very
large (nine full ones of long names is the most) is not copied and says so. Map and measurements:
  `knowledge/pads-on-many-machines.md`.

## 2. Filters

The filter stays one item with one list, In / Out and Allow / Block per entry (his picks), and since 2026-12-25 Push. His words,
2026-12-24: "our filters need a new settings if an entry should apply to push, we currently only have in / out". What the
building decided, his to change: a fresh entry counts for all three; an entry from before follows its Out; the pad a
push comes out of still goes by In; the three buttons carry the pad window's words In, Out, Push; "Match NBT" and "Ignore NBT"
became one button "NBT" that is on or off, to make room; a row of the list has two lines (the name, under it Allow or
Block and the three words) instead of A and B beside a cut name, and the window is 10 pixels taller for it. New:

| Theirs | Ours |
|---|---|
| exact item, tag, mod, name pattern, tooltip | Add offers Item, Tag, **Mod**, **Name** (was Item and Tag); a name finds the id and the English name, `*` stands for anything, a switch looks in the tooltip too |
| stock number per entry | **Keep per entry**: In fills up to it, Out leaves it behind; empty = the pad's own Keep |
| batch per entry | **Amount per entry**, for Out only: at most this many a send, never above the pad's tier |
| enchanted, durability, NBT rules | **Enchanted** any / yes / no, **Durability** from-to in percent, NBT as today |
| slots per entry | **Slots** ("1-9, 12"): only these slots of the block |
| side per entry | a pad on that side (a pad is a face) |
| 6 lists of 45, any or all of them | one list of 270 (was 64), Block wins over Allow; "all of them" = an entry with more than one condition (tag ingots **and** mod Mekanism) |

A click on an entry opens its page (as today for a tag); all numbers stand there, only Keep stands small on the icon. An
entry that fits nothing says "Matches nothing". Keep per entry counts for AE2's patterns as the pad's Keep does. The label,
the clipboard and the Config Card carry the new fields; a drag from JEI lands on the entry page too.
Cost: a block is counted once a send for all entries together (`Stock`); a name is compared once per kind of item and
remembered.

## 3. Overview

Tabs: **Now** (channels with items, mB and FE a tick, a chart of the last two minutes, the busiest sixteen things of the
chosen channel), **Pads** (the block each pad is on, with its picture, place, label, what it does; paused, out of reach, unloaded, no FE or
system off in plain words, and no other reasons: he had the pad window's log taken out; search; grouped by label; show in the
world; open its window), **Injectors**. Per tick, as everywhere. The chart starts empty when the window opens.

- Nothing is counted while nobody looks: one yes/no question a send. While a window is open: one addition a send and one
  list a second to that player.
- The list of pads goes over in parts (128 a tick), never 2,048 rows in one packet.
- "Open its window" ends the rule "the overview is read-only": only for a player who may use the network and whom the claim
  lets use the pad, only a loaded pad; the server asks again at every click.

Built 2026-12-25 (`knowledge/pads-overview.md`). Calls made while building, his to change: the first tab is called
"Live"; the rates are averaged over ten seconds and the chart has a column a second; at most 512 things a second
are named, the rest is in the total; a pad opens from afar only while it is loaded and in the viewer's dimension, and the claim is
asked when it opens; its network line leads back to the overview; pads with a label come first in the list and there are no
group headings; the search and the place in the list stay only when coming back from a pad; the window closes when the
viewer walks away from the block they opened it at; a pad on a storage system without power or a channel says "System off".

## 4. ME and RS systems

His wish: a pad on an Interface puts things straight into the system, by the system's rules.

- **In**: the send goes to the system's storage and not to the Interface's nine slots. The system decides where it goes
  (priority, partitions, what it refuses) and pays its own power. Off or without a channel: takes nothing. Keep counts
  what the whole system holds (a pad with Keep 64 on an Interface stops at 64 in the system: a line in the CHANGELOG).
- The Energy Injector is paid for the send as for any other.
- **Never past a Pattern Provider**: its return side has to be filled the ordinary way, or AE2's Lock Crafting never
  unlocks.
- **Out** (his pick): today a pad sees only the up to nine things the Interface is set to stock. What the filter
  allows comes out of the whole system; without an Allow entry it stays as it is today, since a pad would
  otherwise empty the whole system into a chest. On a Public network a pad keeps to what the Interface stocks, whatever the
  filter says: anyone may set that filter.
- Works for Interfaces as a block and as a cable part, for items and fluids. Chemicals are in an ME or RS system only with
  an add-on. His question of 2026-12-26: "Chemicals still go through the Interface's own slots why?" Since then an ME system
  with Applied Mekanistics takes and gives them straight, by the same rules (in as the system wants, Keep counts all of it,
  out only by an Allow entry); a Refined Storage system still through the Interface's own tanks. One class a mod under
  `compat/` (`ae2`, `refinedstorage`), named because he named them; only loaded with the mod.
- Cost: less than today (no nine-slot buffer in between, no summing up of slots).

## 5. Networks

- **Private / Team / Public** where it says Private / Public. Team = the maker's FTB team, asked of FTB Teams at every
  use, never saved as a list; a team mate has the rights of an invited player, and loses them with the team. Without the mod
  the switch has its two states and a Team network is Private. A new network starts private, as today.
- **Search** in the picker, from the first letter typed.
- **Rename** by the owner, with the pencil in the picker's row. Everything else stays (id, colour, pads).

## Not built

A first link without power ("no"), more reach, more items a tick, whole recipe sets without AE2 (the other mod's Recipe
Card; his answer: "no patterns inside our mod").
