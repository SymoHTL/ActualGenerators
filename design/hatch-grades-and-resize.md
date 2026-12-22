# Hatch grades and resizing a standing structure (2026-09-09)

Symo's 2026-09-09 asks and picks for graded hatches (Mekanism/Modular Machinery style, item and fluid too; the "no in/out pair" call was reversed the same evening, hatches are now input or output blocks, and since 2026-09-11 item and fluid hatches hold their own slots and tanks, see `design/hatch-directions-and-windows.md`) and resizing a standing multiblock (slider stays, confirmation popover, only its own blocks broken); built that day, untested in game.. Symo's asks and picks as built, verbatim where it matters; where it lives in code is in `.claude/rules/multiblocks.md`.

Symo, 2026-09-09, after the morning in-game report: "since we now have the always accurate values
of the amount of energy a generator generates we should add different tiers of hatches too, since
the tesla array can make up to 40 M FE per tick the buffer would only hold 2 ticks" and "we cant
upgrade the structure after building it ... i suggest we leave the slider in but add a little
confirmation dialog when the user tries to upgrade/downgrade a multiblock, it then only breaks the
blocks the multiblock had and so on so it cant break anything that is not part of the multiblock
and/or the player has to first clear the area of any non multiblock blocks". Then: "for the Hatch
Tiers i want it like mekansim/modular machienery, however we will do it for item and fluid hatches
too, also i think we need separate input/output hatches or do we not? what do you think? ... for
Resize a standing structure: 1 thing for the unforming clamps it wil lbe clamped/lost since we
now have the different hatch tiers this doesnt apply anymore, yeah go with the changes".

**Calls made (mine, stated in the report; overturn if he says so):**
- Grades are separate blocks per `MachineTier` (`<tier>_<kind>_hatch`), a grade LENDS capacity
  to the controller (energy FE / item slot room / fluid mB, config lists per tier), the
  controller holds the contents; the buffer is never clamped when capacity shrinks, so nothing
  is lost when a hatch goes or the box unforms for a rebuild. Not MM's hatch-held buffers.
  **Overturned for items and fluids on 2026-09-09 night** ("the hatches item and fluid NEED to
  have their own UI", see `design/hatch-directions-and-windows.md`): since 2026-09-11 an item or fluid
  hatch HOLDS its own slots (`hatchItemSlots` x `hatchItemsPerSlot` per tier) or tank
  (`hatchFluidCapacity`) and the controller reads all of them through views; only the energy
  grade still lends the buffer.
- No separate input/output hatches: the per-face mode already says which way a face goes and
  one hatch can be both on different faces.
- Resize: the Build tab becomes Resize while something stands, a popover in the window asks
  "Rebuild X as Y?", the take-down is only the standing structure's own shell/special blocks the
  new shape does not want (never a controller, never anything foreign), through the break event
  a claim mod cancels, top course first, into the inventory; then the normal ground-up build.
  Foreign blocks in the new footprint (wall or interior) are counted and left for the player.

Built 2026-09-09 (patch129 + patch130), tests green, untested in game: see `TODO.md` ("In game, not yet seen").

**2026-09-09 evening report and what it changed:** Jade read every energy hatch as full (the FE
capability is an int; the buffer is not): the capability now reports the fraction and Jade gets
the longs through `compat/jade/MachineEnergyView`. The Resize tab sat behind the hatch-opened side
panel: tab moved under the panel, panel is a `MachineLayout.SIDE_PANEL` box the layout test and
JEI see. The efficiency text showed through the popover: `MachineScreen.render` is final and the
overlay is drawn at z 300. "It didn't inform me about the blocks in the way and just started
building": the popover asks the server for the plan (down / up / in the way) and Rebuild is
refused while anything foreign stands in the new footprint. The hologram now draws over a
standing box (amber = comes down). His questions answered (overturned two days later: the slots are the hatches' now): the furnace's four slots are the
controller's own inventory (four lots at once), an item hatch is a door onto all four; one
NETHERITE energy hatch lends 8.192G FE (config `hatchEnergyCapacity`), which is the 8.5G he saw on
a big furnace.

**2026-09-09 night:** his in-game report: 1, 2, 3, 5, 6, 7 fixed/ok; 4 (four furnace slots) "ok but
dont know if that makes sense" -- answered: four lots at once because a lot is one block type
(FE per item is the block's hardness) and a mixed feed would jam one slot. New ask: fps hitches
with a hatch or something in hand, "optimize the multiblocks more, also the cloudseeding rendering
and the hatch stuff" -- the perf pass (shape cache, verdict memo, baked marks, baked storm slab,
DRAW_RANGE 8, profiler sections) went in that night, untested in game.
