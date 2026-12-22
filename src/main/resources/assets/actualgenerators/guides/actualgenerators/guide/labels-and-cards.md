---
navigation:
  title: Labels, the card and the clipboard
  parent: logic-pads.md
  position: 60
---

# Labels, the card and the clipboard

Three ways to set up many pads at once, one pad's settings at a time. All three carry the pad's
links on every channel and kind, what its channels carry, its filters, its label and its network.
The card and the clipboard carry its upgrade too; a label never does.

## Labels

The box at the top of a pad's window, where a title would be, takes a **label**. Click it and type,
or pick one of the labels the pad's network already knows from the list that opens under it: the
list narrows as you type, like an address bar.

**Every pad with the same label on the same network has the same settings.** Change anything on
one of them by hand (a switch, a number, a filter dropped in) and every other pad wearing the
label takes the change at once; pads whose chunk is not loaded take it when it loads. An upgrade
is the pad's own: a label puts none in and takes none out.
A pad that takes a label the network already knows asks which way round: **Take its settings**
makes this pad like the others, **Push mine to it** makes the others like this pad. A label the
network has not seen yet takes this pad's settings. Empty the box to take the label off; a pad
without a label follows nobody.

A labelled pad off any network keeps its label, and is set up like the label when it joins one.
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

## The Config Card on a pad

The **Config Card** copies a pad like it copies a machine: crouch and use it on the pad. Use it on
another pad and it asks: **This pad**, or **This pad and every touching pad on the same face**. The
second walks from pad block to pad block, neighbour to neighbour and never diagonally, and sets up
every pad on the same side as the one you clicked, so a wall of chests with a pad on each is one
click. A block with no pad on that side ends the walk there. Pads on networks that are not yours
are skipped and counted. Filters and upgrades come out of your inventory, and an upgrade the
copied pad did not have comes back to you; the card puts the pads on the copied pad's network when
you may use it.

Hold the card in your **off hand** while you place pads and every pad you place is set up from it as
it goes on, filters and upgrades out of your inventory the same way.

A card copied off a network you may not use sets up nothing, not even without the network; the same
goes for imported text.

Use the card at nothing (at the sky) to blank it.

<RecipeFor id="actualgenerators:config_card" />

## Export and import

Two tabs hang off the right edge of the pad's window. **Export** puts the pad's setup on your
clipboard as text; **Import** applies whatever pad setup is on the clipboard to this pad. Paste the
text into a chat message, a wiki or a friend's message, and they import it on theirs. Every number
that comes off the clipboard is clamped as the window's arrows would clamp it, and text that is not
a pad's setup is refused whole.
