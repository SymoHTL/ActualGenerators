# The upgrade panel (2026-12-17)

The sheet is `art/mockups/candidates/upgrade-menu.png`, written by
`art/mockups/generate_upgrade_menu_candidates.py`: three ways to take the upgrade and tier
slots out of the window body behind a tab: A a panel beside the window with one typed slot a
row, B Mekanism's own (a list of types, the picked type's numbers, one slot for any upgrade),
C a page in the window; and A on the standing Electric Blast Furnace.

## Symo's words

- 2026-12-16, in the review of the Electric Blast Furnace's upgrade slots: "EBF upgrade slots ok
  yes multiblock non-energy generators should also have the upgrades, upgrades will have to move
  into a mekanism inspired menu tho"
- 2026-12-17, on the sheet: "i like 3A / 6A but i want the upgrade button to be where the
  export/import button is in the pad UI"

3A is A on a one-block machine (tier and four upgrades, a row a slot), 6A is A on the standing
Electric Blast Furnace (four rows, no tier).

## What is built

- **The tab** is the first thing in the bay at the window's right edge, `MachineLayout.
  UPGRADE_TAB` at `WIDTH, 6, 24 x 22`: the spot and the size of the pad window's Export tab
  (`LogicPadMenu.EXPORT_TAB`). A click shows or hides the panel. It is shut when a window is
  first opened and stays the way it was left for the rest of the session, across windows.
- **The panel** stands off the window's LEFT edge (`MachineLayout.upgradePanel(rows)`, 116 wide,
  four pixels off the window): a title, then a row for the tier where the machine takes one and
  a row for every upgrade type it takes. A row is its slot and up to three lines: what is
  fitted (`Speed  2 / 4`), what that buys in green, what it costs in red.
- **A row's figures are its own.** Speed and overclock multiply into one price; the Speed row
  shows the price of its speed and the Overclock row the price of its peak, so each row
  answers "what does one more of THIS do".
- **The slots take what they took.** One slot a type, the same caps, the same hints, the same
  tooltips. A shift-click fits an upgrade or a tier with the panel shut, into its own slot and
  nowhere else: the Resonance Crusher's input takes anything, and a shift-clicked upgrade went
  in there (found by the panel's test, 2026-12-17; with the slots out of sight it would have
  looked like the upgrade was gone).
- **A multiblock shows the tab only while it stands**, as it showed the slots only then.
- **The tier slot left the window body** (it stood left of the input slot) for the panel's
  first row; the Energy Injector's range and card slots moved one slot left into the room the
  energy upgrade's slot left.

## Calls made without a question, and why

- *The panel on the left although the tab is on the right.* On the right it would cover a
  multiblock's Build tab and the side panel, and the two could not be open together. Left of
  the window nothing else stands.
- *The side panel opens under the tab* in a window that has one (`SIDE_PANEL_UNDER_TAB`, y 32
  instead of 8). Only one-block machines have both; a controller has no side panel and a
  hatch no upgrades.
- *Rows of three lines and thirty pixels, the sheet drew two lines and twenty-four.* Energy
  buys two things (buffer and transfer) and the speed rows a figure and its price; with the
  count on the same line as either, a line did not fit.
- *116 pixels wide.* At auto GUI scale a 1440p or 4K screen is 426 wide and leaves 125 beside
  the window (`MachineLayout.ROOM_BESIDE`); 1080p leaves 152.
- *The tab is drawn like the Build tab* with two chevrons pointing up, not a picture of an
  upgrade item: the bay's tabs are flat glyphs.

## Reading of "multiblock non-energy generators should also have the upgrades"

Read as: the multiblocks that MAKE things take upgrades, which the Electric Blast Furnace,
the Refinery and the Chemical Reactor do. The Crude Blast Furnace has no FE in it and takes
none. The generator multiblocks (Tesla Array, Geothermal Tap, Annihilation Furnace) take none
either: his to change.

## Gates

`MachineFrameworkTests.everyRowOfTheUpgradePanelFits`,
`aShiftClickFitsAnUpgradeInItsOwnSlotWhetherThePanelIsOutOrNot` and the panel's part of `noWindowDrawsTwoThingsInTheSamePlace`. The screen's half (the click on
the tab, the drawing, what is remembered) is client code no gametest loads: a HAZARD in
`.claude/rules/windows.md`.
