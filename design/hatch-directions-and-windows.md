# Hatches: input and output blocks, own windows (2026-09-09 to 09-11)

Symo's 2026-09-09 evening asks for input/output hatches (one block per direction, shapeless conversion, both directly craftable, wrench crouch-click toggles auto, controllers say which they take), then the same night's reversal to hatches with their own slots, tanks and windows (model B, built 2026-09-11); untested in game. Symo's asks and picks as built, verbatim where it matters; where it lives in code is in `.claude/rules/multiblocks.md`.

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

## What an input hatch pulls by itself (2026-12-12)

The defect: an item input hatch's own pull took ANY item, so beside one store holding two
ingredients (a drawer controller, a chest of iron dust and calcite blend) it filled every slot
with whichever item the store listed first, the second ingredient never got in, and the lot
never started. Asked with four options, Symo picked, verbatim: "Ingredients + free slot /
Recommended / Its own pull takes only items a recipe of its controller uses. It never fills its
last empty slot with an item it already holds while the store has another ingredient. Pipes,
pads and hands still put in anything.  but it also detects like patterns and stuff, so if a
2x2 drawer is attacked and it contains 2 ingredients of an recepie it pulls the max multiple of
that recepie it can, and pulls nothing else".

How it is built (`machine/multiblock/HatchIntake`, asked by `HatchBlockEntity.autoTransfer`):

1. The controller says what its hatches take (`MultiblockControllerBlockEntity.hatchIntake`):
   the item ingredients of every recipe it would run (a blast furnace only those at or under
   its heat and with no fluid; a plant its own recipe kind), and the items it takes one kind at
   a time with no recipe: the Crude Blast Furnace's fuel, whatever the Annihilation Furnace
   burns.
2. One recipe a pass, per store: the one whose ingredients the store offers the most kinds of;
   a tie goes to the recipe whose ingredients the hatch already holds the most kinds of, then
   to the one with the fewest ingredients nobody has offered, then to the first by id (the
   plants' own rule, most kinds first, read off the store).
3. The ratio: the hatch is topped up to the largest whole multiple of that recipe that the
   store can hand over for every ingredient it offers and the hatch has room for, counting what
   the hatch already holds. Nothing else comes in. An ingredient the store does not offer does
   not bound the multiple: another hatch, a pipe or a pad may bring it.
4. The free slot, his rule widened to every ingredient: the pull leaves one empty slot for each
   ingredient of the recipe that neither the store offers nor the hatch holds, and in the Crude
   Blast Furnace one for the fuel while the hatch holds none. So a hatch that met the dust
   first still takes the blend when it comes, and no store order stalls a lot.
5. The fuel goes into one slot of a hatch at most (four is the smallest hatch); whatever the
   Annihilation Furnace burns fills every slot, as before.
6. Unchanged: pipes, pads, hoppers and a hand put anything into an input hatch; the controller
   still takes its lot from every hatch together.

Calls made for him (overrule any): rule 2's tie order; rule 4 keeping a slot per missing
ingredient rather than only "the last" one; the one fuel slot; fluid hatches unchanged (a tank
holds one fluid, so it has no mix to sort).

Cost: a pass reads every slot of the store three times and looks each item up in a table per
item kind (built once per controller, recipe reload and heat, every ingredient tested once per
kind); the multiple is found by halving from the hatch's room down, each step laying the
recipe's item kinds into a model of the hatch's slots: about fifteen steps of a dozen slots for
the largest hatch, a pass every `autoIoIntervalTicks` (10).
Gates: `HatchIntakeTests`: `<controller>PullsOnlyWhatItUses` for the Crude and Electric Blast
Furnaces, the Refinery, the Chemical Reactor and the Annihilation Furnace (one store holding a
recipe's ingredients, another recipe's ingredient and junk: only that recipe's come in, in its
ratio, and the controller works), `aHatchThatMetOneIngredientFirstStillTakesTheOther`, and the
walker `everyControllerWithAnItemInputHatchHasAnIntakeTest`. Seen red on 2026-12-12: the old
pull (all seven, each "pulled minecraft:dirt" / "filled its last slot" / "does not say what its
hatches pull"); no slot kept (only the met-first test); the multiple not bounded by the hatch
(the three ratio tests, "held 192 iron_dust and 0 calcite_blend").
