---
navigation:
  title: Labels, the card and the clipboard
  parent: logic-pads.md
  position: 60
---

# Labels, the card and the clipboard

Three ways to set up many pads at once, one pad's settings at a time. All three carry the pad's
links on every channel and kind, its filters, its upgrade, its label and
its network.

## Labels

The box at the top left of a pad's window takes a **label**. Click it and type,
or pick one of the labels the pad's network already knows from the list that opens under it: the
list narrows as you type, like an address bar.

**Every pad with the same label on the same network has the same settings.** Change anything on
one of them by hand (a switch, a number, a filter dropped in) and every other pad wearing the
label takes the change at once; pads whose chunk is not loaded take it when it loads.
A pad that takes a label the network already knows asks which way round: **Take its settings**
makes this pad like the others, **Push mine to it** makes the others like this pad. A label the
network has not seen yet takes this pad's settings. Empty the box to take the label off; a pad
without a label follows nobody.

A labeled pad off any network keeps its label, and is set up like the label when it joins one.
Held, the Linking Tool shows a pad's label under its network name, and the overview lists it on
the pad's line.

Filters replicate too, out of your inventory: a pad that needs a filter it does not have gets a
blank Filter from your inventory with the right contents written on it. A pad that gets none,
because you had no blank Filter or because its chunk loaded with nobody there, is remembered:
the label box of every pad wearing the label shows a red banner counting the pads that still
lack a filter, until each has one. A blank Filter put into such a pad becomes the label's
filter, and a change made at such a pad leaves the others their filter. Click the banner to
hide it until the count changes. After a server restart a pad is counted once its chunk has
loaded, and a pad whose chunk is not loaded when the label's filter is taken out stays counted
until it loads.

**The [tier upgrade](tiers.md) goes the same way.** Put one into a pad, in its window or by using it while sneaking on
it, and every other pad with the label gets the same tier out of your inventory; what they had comes back to
you. Take it out of one and it comes out of all of them, every one of them back to you, at your feet when your
inventory is full. Is there none left for a pad, it keeps the tier it has, and the banner counts it. So it does
with a pad whose chunk was not loaded: nobody was there to give it one. Change the tier in any pad of the label
with enough of them in your inventory and all of them follow.

After any of this, and after a Config Card, an import or a build, a text over the hotbar says what was
taken out of your inventory and what came back into it.

**To delete a label**, open the list and click the red cross beside it, then click it again. It comes off every
pad that wears it, and they keep their settings, filters and tiers. A pad whose chunk is not loaded loses it
when it loads. Anybody who may use the network can delete its labels.

## The Config Card on a pad

The **Config Card** copies a pad like it copies a machine: sneak and use it on the pad. Use it on
another pad and it asks: **This pad**, or **This pad and the whole wall of pads around it**. The
second walks from pad block to pad block, neighbor to neighbor and never diagonally, and sets up
every pad on the same side as the one you clicked, so a wall of chests with a pad on each is one
click. A block with no pad on that side ends the walk there. One use reaches 256 pads and says so where
the wall goes on. Pads on networks that are not yours are skipped and counted. Filters and upgrades come out of your inventory, and an upgrade the
copied pad did not have comes back to you; the card puts the pads on the copied pad's network when
you may use it.

Hold the card in your **off hand** while you place pads and every pad you place is set up from it as
it goes on, filters and upgrades out of your inventory the same way.

A card copied off a network you may not use sets up nothing, not even without the network; the same
goes for imported text.

Use the card in the air to clear it.

## One pad on many machines

A card that holds a pad puts it on a whole row, wall or hall of machines:

1. Use the card on the **first machine**. A box is drawn from it to whatever you look at.
2. Use it on the **last machine**, at the opposite corner. A window opens.
3. Press **Place**.

The window lists the kinds of block in the box; the one you clicked is chosen, and so is the side you
clicked. Light more sides, or other ones, on the cross beside the list: every block of the chosen kind gets
a pad on every lit side that is free. Under the list stands what it takes, green when you have enough. Hover
it for how many you carry.

Every pad is set up like the one on the card: network, channels, numbers, label, filters and upgrades. You pay
the pads, blank Filters and upgrades out of your inventory. What you do not carry comes out of your ME or
Refined Storage system when a pad of the card's network is on one of its Interfaces and the network is not
Public. Nothing is crafted for it. When something runs out the run ends there: a pad without its filter is
never placed.

- **Pads that stand there already** are left alone. The button with the barred ring in the lower right sets
  them up like the card's pad too, as far as their network is yours to use.
- **Take Off** takes the card's network's pads off the lit sides again, with all they hold, back to you: the way
  out of a wrong side.
- **Stop** stands where Place was while it runs. Closing the window does not stop it; walking into another
  dimension does.
- A red line says how many pads, old and new, would be **out of reach**: reach is measured from the middle
  of all pads of a network.
- Spots inside somebody's claim are skipped and counted.

The box stays on the card. Use the card on any block inside it to open the window again, outside it to start
a new box, and in the air to give up the box; the card then still holds the pad. A box has up to 32,768
blocks and one press does up to 2,048 pads; a server can set other limits.

<RecipeFor id="actualgenerators:config_card" />

## Export and import

The first two tabs at the right edge of the pad's window share a setup. **Export** puts the pad's setup on your
clipboard as text; **Import** applies whatever pad setup is on the clipboard to this pad (click twice when the pad is already set up). Paste the
text into a chat message, a wiki or a friend's message, and they import it on theirs. Every number
that comes off the clipboard is clamped as the window's buttons would clamp it, and text that is not
a pad's setup is refused whole.
