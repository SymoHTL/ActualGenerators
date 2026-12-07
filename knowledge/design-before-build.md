---
name: design-before-build
description: "Symo's 2026-09-06 blow-up over round six (hatch I/O, coil, connected casings, gold frames) and what to do instead - show a design and a composite render before building anything with a look or a gesture"
metadata:
  type: feedback
---

On 2026-09-06 (multiblock round six) Symo sent back nearly everything in two rounds: a crouch-click
cycle for hatch pull/push ("awful wtf are you thinking"), gold frames on every shell spot
("confusing ass hell"), hatch auto in/out with no per-side control ("I CANT CONFIGURE IT FOR A
SPECIFIC SIDE"), a coil texture covering every plate block's whole top ("i didnt mean the whole
top, every like 2 blocks"), a formed-casing look that was still a repeated plus per block ("just
turns orange but is still repetetive"), and the controller left out of the connected look ("DO I
HAVE TO TELL YOU EVERYTING????"). He then asked for a reflection and a plan to iterate less.

**Why:** Every one of those was a design choice I made alone and cheaply, then shipped as code
without seeing it in context. Ponytail-style laziness was applied to the interaction and the look
instead of to the code; requests were read narrowly (rims only, one face, not the controller);
the chassis' own per-side model was not reused; textures were checked as single sprites, never
as a wall or a plate.

**How to apply:**
- Anything with a look or a gesture: BEFORE Java, a short design note (controls, what each click
  does, which mod/convention it mirrors: he cites Thermal Expansion, Mekanism, Modern
  Industrialization, XNet) plus a composite render made with PIL from the actual textures (a
  6x6 wall, a 9x9 plate from above, a hatch with its markers). Read the image. Get a "go".
- A new configurable thing is configured like the chassis: per side, mode plus auto flags, the
  side panel's cross. Never a hidden cycling gesture, never a single global switch for a thing
  that has sides.
- "The formed multiblock" means every block of it, controller included. List exclusions up front
  and ask; never ship a subset and mention it under "skipped".
- Batch every ambiguity into one message of short options before building, then build the whole
  thing once.
- Visual conventions he has stated (2026-09-06, second answer): the hatch is set up in "the
  exact fucking configuration panel we already build" for machines, faces relative to how the
  player placed the block (a FACING set on placement), faces looking into the structure greyed
  out; BOTH is drawn as a diagonal split blue/orange ("like a triangle toast"), no green, in the
  machine panel too; hatch faces wear Thermal-style markers in those colours; the controller
  joins the connected surface; the tap's plate = the casing's fin texture in rings every second
  block from the OUTSIDE in, corners as L pieces; casing surface = candidate F, random detail
  tiles by position (picked 2026-09-06 from `art/mockups/candidates/casing_all.png`); markers =
  the frame style. Composites at wall scale worked: he picked from them in one message.
- A composite must show EVERY orientation a piece is laid in and be read pixel by pixel: the
  first coil render had the fin corners lined up on one corner of four, and Symo caught it, not
  I. Pieces laid any way round (ring corners) are made symmetric (palindromic rows) so they
  cannot misalign.
- Outcome: the fourth take of round six (per-side hatch panel, split BOTH, frame markers,
  connected controller, random casing details, palindromic ring fins) was accepted in game on
  2026-09-06 ("i think its good now"). Nothing of the multiblock rounds is committed yet.

## The rule as CLAUDE.md carried it, 2026-09-06 to 09-13

- **Design before build.** Anything with a look or a gesture gets, BEFORE any Java: a short
  design note (controls, what each click does, which mod it mirrors — Symo cites Thermal,
  Mekanism, MI, XNet) and a PIL composite from the real textures (a wall, a plate from above, a
  hatch with its markers; `art/mockups/candidates/` holds them), and a go from Symo. Read the
  image. A new configurable thing is configured like the chassis: per side, the side panel's
  cross, mode plus auto flags — never a hidden gesture, never one global switch for a thing
  with sides. "The multiblock" means every block of it, controller included; exclusions are
  asked up front, never listed under "skipped" after. Ambiguities go in one batched message of
  short options, then one build. Round six (2026-09-06) was sent back twice for skipping all of
  this: a crouch-click cycle ("awful wtf are you thinking"), gold frames ("confusing ass hell"),
  a hatch with no sides ("I CANT CONFIGURE IT FOR A SPECIFIC SIDE"), a coil over every top, a
  plus per casing, no controller ("DO I HAVE TO TELL YOU EVERYTING????"). The composite has to
  show every way a piece is laid (all four corners of a ring, both ends of a wall) and be READ,
  not glanced at: the fin corners lined up on one corner of four and Symo saw it, the render did
  not. What worked: a candidate sheet at wall scale (`casing_all.png`, ten looks) and a marker
  sheet got picks in one message, and round six's fourth take was accepted in game. A
  STRUCTURE's design is an isometric voxel render at EVERY size it can be built
  (`art/mockups/generate_tesla_shapes.py`): the first array's plans and elevations read fine and
  the built field of sixteen posts "looks weird" in game; the isometric sheet of four designs got
  a pick in one message. Names of player-facing things are his: three options in the note
  ("Molten Slag" cost three messages to become Corium).
