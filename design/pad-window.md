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
   the avg minecraft player"). Not to be built.
8. **Crouch-use a Filter on a chest, a tank or a machine** adds every item and fluid in it as an
   EXACT entry, up to the filter's 64. **On a pad** it adds the pad's filter to the end of the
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
