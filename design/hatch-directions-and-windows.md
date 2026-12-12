# Hatches: input and output blocks, own windows (2026-09-09 to 09-11)

Symo's 2026-09-09 evening asks for input/output hatches (one block per direction, shapeless conversion, both directly craftable, wrench crouch-click toggles auto, controllers say which they take), then the same night's reversal to hatches with their own slots, tanks and windows (model B, built 2026-09-11); untested in game. Symo's asks and picks as built, verbatim where it matters; where it lives in code is in CLAUDE.md.

Symo, 2026-09-09 evening, after the Crude Blast Furnace shipped: "we have multiple item hatches
but we dont know where input or output is, i guess we have to make input and output ones, they
should be craftable to the other variant shapelessly ofc". His answers to the eight calls in
the design note: look **C** (tinted opening plus arrow badge, despite the arrow overlapping the
glyph, which I flagged); split item, energy AND fluid hatches; the side panel stays and a
**Wrench** is added whose crouch-click toggles auto on the clicked face ("it should enable
autoautput/autoinput on this side /on/off toggle"); clean id rename, old worlds lose their
hatches (pre-release); names "Item Input Hatch" / "Item Output Hatch"; both directions directly
craftable ("we will have to switch smth in the recepie") plus the shapeless conversion at
every grade; controllers declare which
kind and direction they take and the hologram frames green only where the held hatch fits;
the redstone hatch unchanged.

The first recipe pair (hopper for input, dropper for output) was sent back the same evening:
"you cant make the interchangeable but one recepie more expensive they should require the
exact same items but in a different position". Now one hopper in both, above the door for
input and below it for output, vanilla's own feed-from-above / draw-from-below.

**Why:** a wall of identical hatches could not be read; two recipes that convert into each
other for free must cost the same, or one is never crafted; every other multiblock mod (Modular
Machinery, GregTech) has the pair, and the auto flags per kind made no sense once a hatch has
one kind and one direction.

Sent back in game the same night: "why did you remove the auto output/input toggle for the
hatches in the GUI?" -- the three-state face button (off / open / auto per face) was mine, and
the panel he asked for has the toggle. Now: faces open or off, ONE auto flag per hatch shown as
the IN toggle (input hatch) or the OUT toggle (output hatch), the wrench flips the same flag.
Same message: "the hatches, machine frame and machine casing and magnet should not get crafted
in the fucking blast furnace" -- the furnace makes steel, those four are crafted from it.

**Same message, the bigger reversal:** "i now noticed that the hatches item and fluid NEED to
have their own UI because i cant even input coal without automations and i dont want to be
able to do it over the main UI since the player could add basically 50 hatches to every
multiblock". His answers to the four calls (2026-09-09, 22:07): "1. B 2. yes main window loses
slots / fluids, no no fluid in main window; 3. own 4. yes keep, we also need new textures for
the steel ingot and for the hammer" -- model B: every item or fluid hatch holds its own slots
or tank and opens its own window; controller windows lose their slots and any fluid display;
energy hatches get their own window too (showing the controller's buffer); the controller line
in the hatch window stays and opens the controller's window. Built 2026-09-11 (`HatchMenu`,
`HatchItemView`/`HatchFluidView` on the controller), untested in game.

**2026-09-11, on the model-B report:** "no no redstone mode, they have the same
autoinput/autooutput config like the machines" -- I had gated a hatch's auto transfer by the
chassis redstone mode and its window showed the button; a hatch's automation is the IN/OUT
toggle and nothing else (`MachineMenu.hasRedstoneButton()` false on `HatchMenu`). And on "a
hand may put items into output hatch slots": "no???? the user does it over the GUI? wtf" -- an
output hatch's slots are take-only in the window (`HatchMenu.OutputSlot`, shift-click refused
too), an input hatch's take and give. Textures (the ingot's pick was overtaken on 2026-12-08, `design/ores.md`, "The look": every
ingot is the game's iron ingot in its metal's colours): his pick C for the steel ingot and C for the
hammer (shipped). Answers 1-3 of that report wait for the client.

**How to apply:** a hatch has no redstone mode and no redstone button; an output hatch's slots
refuse a hand; a hatch face is open or off, the hatch has one auto toggle (IN or OUT, the
machine panel's own), never a per-face auto and never a hidden third state; a new controller overrides `acceptsHatch(kind, direction)`
if the default (every direction of every kind it offers) is wrong; a new hatch texture is cut
from the plain one by `art/mockups/generate_hatch_directions.py --cut C`. See
`design/hatch-grades-and-resize.md` for the grades and `TODO.md` ("In game, not yet seen") for the click list.
