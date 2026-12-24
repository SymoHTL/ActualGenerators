# The pad window and the pad's colour in the world (2026-12-11)

The mockup is `art/mockups/candidates/pad-window.html`: today's window, the proposed one (section
2, its "What changed against today" list is the spec) and the colour options (section 3). The
pads' earlier picks (labels, the card, export and import) are `design/pad-config.md`.

## Symo's words, in order

- On the first version: "many thingss i want improved about the pads is visual too, the pads
  should change their ingame color based on what channel is picked, the UI inside also needs to
  get waaaaay better UX/UI, maybe mock it up in html or smth"
- On the second: "3c, the new pad UI looks good but some text gets rendered outside". (c) is the
  split ring: one slice per channel, up to four, clockwise from the top, lowest first; more than
  four gives four slices and a white pupil.
- On the questions (P1 to P9 below), 2026-12-11: "P1 1, P2 per pad, P3 one click, P4 wdym, P5 your
  pick, P6 yes the player has it in the hand so it is probably intended, P7 yes, P8 yes, P9 yes"
- Later the same day: "1 thing in the new pad UI remove the "=" at the calculation and the per
  second figure, in mc everyone cares about /t"
- On the report that asked P4 again, 2026-12-11: "1 keep it out, 2 commit, then continue"
- On the report of P5, P6, P8 and C6 and the P7 question, 2026-12-12: "P7 a, hmm, i think we
  discard this feature i think it required too much brain for the avg minecraft player" /
  "P8 it should copy the filter from the pad right? thats the copy button? also fluids should
  also get listed/copied" / "P6 no you cant steal other players settings if you dont have access
  to their network"

## The picks

1. Roles are named **In / Out / Push**.
2. **Pause is per pad**: the pad moves nothing and keeps its setup. New saved state on the pad.
3. Switching on In or Out for a kind the channel does not carry turns that kind on as well: **one
   click**.
4. The "Inventory" caption: he asked what it means (the grey word vanilla draws over the player's
   own slots in every container window). The mockup drops it so the network line sits in its row
   and the window stays 240 tall; built that way, asked again in the report. His answer
   (2026-12-11): "1 keep it out". **No "Inventory" caption.**
5. The Linking Tool remembers the last network: the picker shows it first, framed, and **Enter
   joins** it.
6. A **Config Card in the off hand** while a pad is placed applies its snapshot to the new pad
   (filters and upgrades out of the inventory, as every apply). Settings off a network the
   player may not use go on **nowhere**, network or not, and that holds for every way settings
   go on (the off hand, the card's paste, Import): 2026-12-12, "no you cant steal other players
   settings if you dont have access to their network".
7. ~~Area link on the Config Card~~: **discarded** 2026-12-12 ("it required too much brain for
   the avg minecraft player"), and **back since 2026-12-24** ("i guess we add it again", on the Config
   Card by his pick), as a run between two corners with a window: `pads-many-machines.md`, 1.
8. **Crouch-use a Filter on a chest, a tank or a machine** adds every item and fluid in it as an
   EXACT entry, up to the filter's 64 (270 since 2026-12-24). **On a pad** it adds the pad's filter to the end of the
   held one (the filter under the view the pad's window last showed, else the pad's first set
   one; refused on a network the player may not use), never writing over what is set. Held as a
   stack, one filter comes off with the list (2026-12-12).
9. **Using a Link Range or tier upgrade on a pad** fits it into that face's slot; a full slot says
   so. **Reach moved to the Energy Injector** on 2026-12-12, verbatim: "a, but the energy
   injector doesnt have to be in range the range is from all the pad's center, also we should
   make it so one can put in waay more upgrades, how many powers of 2 for in the same dimension
   infinite range? the unbound card should now be the across dimensions and infinite range one
   yes in the injector, idc about existing upgrades since we have no release yet". Built: every
   range upgrade doubles the network's reach from 16, a full slot of 21 is the whole dimension,
   the card is every dimension, one a network; both go in the injector (its window or a
   crouch-use), and a crouch-use on a pad says where they go. The tier stays the pad's.
10. **The rate line is per tick, with no "="**: "0.4 items/t (4/10t)", "256 mB/t", "2,048 FE/t".
    No per-second figure anywhere in the window.
11. **The filter window has a Reset tab** (2026-12-12, his question "do we have a reset button in
    the filter UI?"; there was none, only crafting a set filter alone). Built as the pad window's
    Reset, the pattern the mod already has: one tab in a bay on the window's right edge, the
    first click arms it for three seconds, the second takes every entry off. The filter stays in
    the hand, blank, and stacks with blanks again.

## The pad's look in the world (2026-12-15 and 2026-12-16)

The sheets are `art/mockups/generate_pad_look_candidates.py` (the last one,
`art/mockups/candidates/pad-looks.png`, is the look that is built). His words, in order:

- The review after the client run, 2026-12-15: "they dont change their texture color like we
  already discussed?", "redstone settings should change the texture same for if the pad is
  paused", "we should add small arrows to the linking tool that show what the pad does/would do".
  The next day: "Pad colours yeah build it you dumbass stop forgetting".
- On the first sheet (the ring in up to four slices, a pause look of its own with a fade and
  bars, a lamp for the redstone setting, three ways to draw the tool's arrows): "paused and needs
  redstone signal should be the same, so remove 2 completely, for the redstone stuff ignored
  should be no visual change, needs redstone should be rather bright red in all 4 corners and a
  dark red when it needs low redstone (we dont switch any texture based on if a redstone signal
  is applied or smth since that could lead to lag), for the channels can you show me what it
  would look like if we split the whole thing up by the max channels?  4, T1 without the squares
  tho,"
- On the second (ring A: up to four slices, his 3c; B: the ring in sixteen fixed pieces, a place
  a channel; C: the whole plate in sixteen cells): "1, B but could we like make it like A but
  like get it to display up to all 16 channels? how would that work? would it be performant?
  also do we really have 16 channels? it feels like the ui doesnt give that many / 2, also B ofc
  / 3, T1"
- On the third (B's sixteen pieces shared by A's rule with no cap of four, the corners, T1 with
  no squares): "beautiful".

What is built (`logistics/PadLook`, and the rule beside its gate in `.claude/rules/pads.md`):

1. **The ring is sixteen pieces, shared by the channels the pad does something on**, lowest
   first, clockwise from the top: one channel wears the whole ring, two a half each, sixteen a
   piece each. A channel counts where a role is on AND the channel carries the kind, the rule of
   the triangles in the pad window. A pad that does nothing wears the plate's own colour. The
   eye is dark; the white pupil of 3c is gone with the cap of four. RETIRED with this: pick 3c
   as it stood ("up to four, more than four gives four slices and a white pupil").
2. **The corners say what the pad asks of redstone**, three pixels round each mounting screw:
   nothing for "Ignored", bright red for "Needs a signal", dark red for "Needs no signal". **A
   paused pad wears the bright corners** and has no look of its own. Nothing follows the SIGNAL,
   only the setting.
3. **The Linking Tool draws triangles and no squares**: a column a channel in the channel's
   colour, up for sending, down for receiving, under the network's name.

The agent's calls inside those picks, his to change: only switched-on actions on carried kinds
count for the corners, and the brighter wins where two actions differ; "Never" wears the bright
corners (it moves nothing either); the tool's triangles are dim on a paused pad and on a pad on
no network ("would do"); gray is lifted toward white so it does not read as the plate. RETIRED
2026-12-19: "the item keeps its blue ring" (`design/item-icons.md`). A fixed place a channel (pure B) is one function, `PadLook.wedgeChannel`.
With his default for a fresh pad (Out "Needs a signal" since 2026-12-19, his word of
2026-12-18: "pad output redstone should default to needs a signal"; Push "Ignored" since
2026-12-23, his "passthough sshould be on ignore redstone default not no signal")
every sending pad wears the bright corners until its mode is set to "Ignored".

## Only Out is held to an Amount (2026-12-19)

His report, 2026-12-18: "um i think the pad extracting from the tesla coil isnt working like is
8.4 MFE/t but is filling up, but when i turn on push its empty instantly". The agent's answer
named two caps: the sender's tier rate and the RECEIVING pad's Amount, counted over a send.
His reply, 2026-12-19: "Tesla Array and the pad, its the fucking showroom tesla thingy, also
wdym its capped by the receiving pad's amount? only the "Out" caps based on the upgrade, In and
Passthrough have no limits". On holding a push to the tier's rate: "4 no push is passive so not
our problem".

What stands: a send carries the SENDING pad's Amount; a receiving pad takes all of it its block
has room for (Keep still stops a receiver of items or of a fluid); a push through a pad's door
is counted by nobody. The receiver's count over a send was the agent's design and is gone.

The agent's, his to change: a pad that only receives still shows its Amount and Delay, which do
nothing until Out is on. (An even split left a full receiver's share for the next send until
2026-12-23; now the others get it in the same one.)

## A sender waits for itself (2026-12-20)

With the cap gone the showroom's array still filled among the pack's mods. Cause: after any
pass that moved nothing the whole NETWORK slept forty ticks, so a sender with plenty to move
waited behind one with nothing and behind every wake that came between two of its sends. Not
his ask in so many words, the fix for his report above: a sender that moved nothing lies quiet
for itself and holds up no other (`knowledge/logic-pads.md`).

The agent's, his to change: a sender whose receivers were all full is still not tried again for
up to forty ticks (`idleIntervalTicks`) unless something wakes its network, and a machine
emptying its buffer wakes nobody.

## 2026-12-20: priority under the three turning spreads

His pick, "Priority first (Recommended)", the option as it read: "Under every spread the highest
priority is served first: Round robin and Random take turns among those receivers, Even split
shares among them. A lower priority gets something only once every receiver above it is full (an
overflow chest works under any spread)." The other option was to keep the code as it was
(priority decides under Nearest first only) and say so in the window. Built 2026-12-21
(`knowledge/logic-pads.md`, "Priority decides before the spread").
