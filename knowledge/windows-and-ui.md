---
name: windows-and-ui
description: "Machine windows: no diagnosis text, the click rules, text in menu-owned boxes measured by assertLinesFit, one button id per window, the JEI bay, the fixed render layers, the side panel, and the UI-is-not-lazy list"
metadata:
  type: project
---

# Windows and UI

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in CLAUDE.md beside their gates; this is the map and the story.

- **No diagnosis text.** The per-guard "why it is not moving" readout (`LinkProblem`) was removed
  at Symo's request ("completely remove the debug log shit"). The window states facts instead —
  network name and size, reach (red "out of reach" on the network line), what the channel carries,
  what the pad does on it — and the held tool shows the network in the world. Do not bring the
  problem list back; make the facts visible where the player is looking.
- **A left click does the thing; a right click is only ever the bigger step, the previous mode
  or leaving**: arrows step 1 / 8 (shift or right) / 64 (ctrl), the redstone button walks back,
  the network line leaves. Nothing else changes meaning with the button, and every number is
  typeable (`AmountExpression`: 400k, 1.5M, 2B, 64*3, (2k+500)/2, 2s; Enter sets, Esc leaves).
  The old "left toggles, right goes exclusive / cycles the role" scheme was "kinda confusing" and
  went with the tab redesign. `LogicPadScreen.mouseClicked` maps clicks; a tooltip's last line
  says what a click does.
- **Text is drawn in a BOX, and the box is the menu's** (`MachineMenu.textLines()` ->
  `TextLine(box, component)`, `readoutBox(line)`, `MachineLayout.readoutLine/belowSlots`): a
  `drawString` at a hardcoded x is text no test can see, and every window's readout was running
  onto the tank, the progress arrow and, on two machines, the item slots. The lines live in the
  MENU, not the screen, so a dedicated server can measure them. `MachineScreen` draws a line that
  does not fit at three quarters size and then cuts it short with an ellipsis, which is where a
  translation half again as long lands. The boxes stop at whatever stands to the right --
  tank, gauge, energy bar, the arrow in line 2's row, and any SLOT in that row -- and a window
  with slots down its middle writes under them (`belowSlots`, two lines rather than three).
  `assertLinesFit` measures every line of every window in EVERY language file the mod ships
  (`MachineWindowText`, `TextWidth` -- a table of vanilla's advances, since a server has no font;
  CJK counts as nine pixels), with numbers swapped for the widest a machine could ever show: nine
  digits for a line with one number (FE reaches millions), five for a line with two (a pair is
  always counts), three for one followed by a percent sign. A tank plus a gauge leaves about
  fifteen characters, which is why the strings are as short as they are -- shorten the string,
  never widen the box.
- **The pad window fits its text before it draws it** (2026-12-11, after "some text gets
  rendered outside" on the new pad window). Every line is a `PadWindowText.Line`: its box out of
  `LogicPadMenu.chrome(kind)`, its tone, and its forms from longest to shortest; `fit` takes the
  first form that fits and then cuts a name with "...". The screen draws only through
  `Chrome.drawLine`, never a `drawString` (`checkPadWindowTextIsFitted` in the build, red once
  with one `drawString` put back). `PadWindowTests.everyLineOfThePadWindowFits` measures every
  line the window can draw, built by the same methods the screen calls, in every shipped
  language: numbers swept over every m·10^e, the one under it and four-digit mantissas at the
  rounding edges (round values alone let a "123.4k" through), names of '@' and full-width
  glyphs at their longest, and the real window on every tab with every line inside a box of its
  chrome. One failure is reported per box, so a run names every box that overflows. Red once
  (2026-12-11) with three breakages at once: one decimal up to 999 in the short number, the Delay
  caption two letters short, and the label shown without its cut. Numbers are per tick, no "="
  and no per-second figure (Symo: "in mc everyone cares about /t"); `compact` gives "158k",
  `buckets` "1.25B", G for billions.
- **A button id belongs to ONE window in the chain** (`MultiblockControllerMenu.
  SUBCLASS_BUTTON_START` 600; the guard is `everyMenuButtonHasItsOwnId`, which reflects over every
  `BUTTON_*` in every menu class the mod ships -- `MenuClasses` walks the package the way
  `MachineWindowText` walks the language files): every button arrives at `clickMenuButton` as one
  number and the most derived override runs first, so two constants with the same value means one
  of them NEVER RUNS and says nothing. `TeslaArrayMenu.BUTTON_SEED` and the controller's
  `BUTTON_BUILD` were both 600, so Build on an array seeded a storm the array could not seed and
  looked broken ("i am pressing build and nothing is happening, no feedback no nothing", Symo
  2026-09-08; the furnace's own gametest was green the whole time, because only the array had the
  clash). A concrete window numbers its own buttons from `SUBCLASS_BUTTON_START`; the chassis
  buttons in `MachineMenu` may be reused deliberately (the coupler's on/off IS the mode button)
  and nothing else may be. Two hours went into the packet layer before the constants were read.
- **A list's buttons have their ids to themselves** (`NetworkPickerMenu.LIST_ROOM`, 65,536 a
  list). A row's button is `BASE + row`, and the walker above sees only the bases, never how far a
  range runs. The picker's bases were 1, 82, 128, 192 and 256, a few dozen apart, over lists the
  world grows: once a player could use 65 networks the eye on row 64 was the DELETE of row 0, the
  pick on row 63 painted the first colour, and past 46 members the hand-over to the first was the
  removal of the 47th. No player saw it; the compat run did (2026-12-12): its four hundred tests
  leave that many networks behind, and the overview test's eye, past row 64 in that order, came
  back "the eye is a button" false. Each list now starts at a multiple of `LIST_ROOM` and its
  dispatch reads only rows under it (`NetworkPickerMenu.row`); a button id is a var-int on the
  wire (`ServerboundContainerButtonClickPacket`), so the wide ids cost nothing. Gate
  `LogicPadTests.everyPickerButtonPressesItsOwnRowHoweverLongTheListsAre` (300 networks, 50
  members, the rows past every old edge; red with the old bases on the eye deleting row 36).
  Ranges over a fixed set (the pad window's enums and channels, the filter's 64 entries, the
  chassis' sides) sit a fixed width apart and nothing measures that width.
- **A tab in the BAY reserves its strip from JEI** (`ActualGeneratorsJeiPlugin.bay`,
  `IGuiContainerHandler.getGuiExtraAreas` for `MachineScreen` and `LogicPadScreen`): JEI knows
  only the rectangle it can read off `AbstractContainerScreen`, and lays its item list from
  `guiLeft + xSize` rightwards -- exactly where `MachineLayout.BAY_WIDTH` puts the Build tab and
  the pad's export and import tabs (at 1080p and auto GUI scale the window is 176 wide at x=152,
  so the bay is 328..352 and JEI's first column lands on it). Anything drawn outside the window's
  own rectangle declares itself.
- **The layers are fixed and `MachineScreen.render` is FINAL**: background and chrome
  (`renderBg`), slots and labels (vanilla), the side panel, the overlay (`renderOverlay`, where a
  popover goes), tooltips. The overlay is drawn at `OVERLAY_Z` 300: vanilla raises slot items to
  150 and their counts to 200, and every shadowed `drawString` puts its text 0.03 ABOVE the fill
  it sits on, so a popover drawn at z 0 had the efficiency percentage showing through it (Symo,
  2026-09-09: "make sure the layer rendering wont do that ever again"). A window never overrides
  `render`; it draws in `renderBg`/`renderMachineExtras`/`renderOverlay`. The pad's label
  popover is lifted the same way.
- **The side panel is a box and the bay tab sits UNDER it** (`MachineLayout.SIDE_PANEL` at
  `WIDTH + 4, 8, 62 x 96`, `BUILD_TAB` at y 108): a hatch's window opens with the panel out, and
  the Resize tab sat behind it while a hatch still opened the controller's window. The layout
  test builds five hatch windows (`HatchMenu`: plain and netherite item input, gold item
  output, fluid input, energy output) so the panel is in the check, and the JEI handler
  reserves the panel while it is open (`MachineScreen.isSidePanelOpen`).
- **Upgrades and the tier are in a panel beside the window** (2026-12-17, his pick in
  `design/upgrade-panel.md`): the tab `MachineLayout.UPGRADE_TAB` at the top of the right bay,
  the panel `upgradePanel(rows)` off the LEFT edge, a row a slot with three lines the menu
  builds (`MachineMenu.upgradeRows`, `upgradeLines`, `tierLines`). What makes it work:
  - The slots sit at a negative x. NeoForge's `AbstractContainerScreen.mouseClicked` does not
    call a click on a hovered slot "outside", so they click as any slot does; a click on the
    panel's BACKGROUND with a stack on the cursor would be a throw, hence
    `MachineScreen.hasClickedOutside`.
  - Open and shut is the client's own (`MachineMenu.setUpgradesOpen`, nothing sent; the
    server's copy is always open). A slot's `isActive` asks it, `mayPlace` never does:
    vanilla's `moveItemStackTo` asks `mayPlace` only, so a shift-click fits an upgrade with the
    panel shut and the client's guess matches the server.
  - A shift-clicked upgrade or tier goes into its OWN slot and nowhere else
    (`MachineMenu.quickMoveStack`). The crusher's input takes anything, the machine slots come
    first in the slot list, and the upgrade went in there; with the slots in view nobody had
    shift-clicked one into a crusher and looked. Found by the panel's own test on its first run.
  - The side panel moves under the tab in a window that has one (`MachineMenu.sidePanel()`);
    a controller has no side panel and a hatch no upgrades, so the Build tab, the side panel
    and the upgrade tab never all meet.
  - The rows are NOT in `textLines()`: `assertLinesFit` writes every number at 8,888,888 and
    no row would fit. They are counts and factors with a ceiling, so
    `everyRowOfTheUpgradePanelFits` walks the ceiling instead and measures each line as
    written (`TextWidth.asWritten`).
  - 116 pixels wide: a 1440p or 4K screen at auto GUI scale is 426 wide and leaves 125 beside
    a 176 window (`MachineLayout.ROOM_BESIDE`, `Box.fitsOnScreen`); 1080p leaves 152.
  - A readout line the screen cut with an ellipsis promised its full text on hover and never
    drew it (`shortened` was filled and not read); it does now, in every machine window.
- **UI is not a place to be lazy.** Cycling buttons (`next()` per click) are the cheapest control
  to write and the worst to use:
  - `Chrome.TEXT`/`MUTED` carry no alpha: fine for `drawString`, invisible with `fill`. OR in
    `0xFF000000` before filling (the field arrows shipped invisible).
  - Nothing with a sign cycles — priority has +/- and goes NEGATIVE.
  - Nothing with more than ~4 states cycles — channels are a palette of sixteen tabs along the top
    of the window (colour, kind glyph, this pad's role marker), never a cycling button.
  - A cycling button goes one ON with a left click and one BACK with a right, in every window
    (Symo, 2026-12-15: "every button thats a cycle button needs to have different cycle
    directions for left/right click"). The menu has two ids a button, next and back, and steps
    from what the block is set to now, so two clicks that cross on the wire never set a stale
    value; the screen draws the tooltip through `Chrome.cycleTooltip` (the title with the value
    in use, every choice with the one in use marked, the hint `cycle.hint` past two choices), the
    one tooltip longer than two lines. The cycling buttons today: a machine's redstone mode,
    every face of the side panel, the Tesla Array's seed mode, a pad's three redstone modes and
    its spread. A hatch's face has two states, so either click flips it. A set a click picks
    from directly (the redstone tab's three sources) is not a cycle. What shipped wrong: every
    one went forward only, and one click too many on a face cost three more. Gates
    `everyCyclingButtonGoesOnWithALeftClickAndBackWithARight` (3,326 presses in 56 windows; red
    for 135 buttons with the back ids stepping forward) and the build's `checkCyclesGoBothWays`;
    that the screen sends the back id on a right click has no gate.
  - Steppers take modifiers: click ±1, shift or right-click ±8, ctrl ±64 (`Screen.hasShiftDown`,
    `hasControlDown` — key mappings do not update while a screen is open).
  - A window draws its OWN background from the job it does. The machine sheet has an energy meter
    baked in; blitting it under a block with no energy shipped an energy meter on a pad.
  - Everything drawn is a `MachineLayout.Box` in the menu's `chrome(page)` — text lines and
    captions included, not just buttons. The priority readout that overlapped the tab button was
    a `drawString` the test could not see.
  - A window must fit 1080p at auto GUI scale, which is scale 4 = 270 logical pixels tall: keep
    HEIGHT ≤ ~240. The pad window is 240 (no "Inventory" caption): palette, one channel band, four kind tabs, one row of
    switches and a 2×2 of numbers, and that is all that fits.
  - Every slot says what it is: upgrade and filter slots draw a faded hint sprite, never a bare
    square the player has to guess at.
  - A window is designed from the job it does. Copying the machine window because it is there is
    how a pad ended up with machine chrome and no way to say "these but not those".

## One and many (2026-12-16)

The Tesla Array's window read "3048 coil" where it meant coils, and seventeen lines of the mod
put a number before a word with one form for every count (Symo: "UI strings for "multiples" 3048
coil is bad", "i cant have garbled english"). A line that counts has a twin under the same key
with `.one` after it, the same placeholders in it, and `Counted.key(key, count)` picks the twin
for exactly one; nothing else names a `.one` key. A line whose placeholder is not a count (a
rate, a size, a name) is listed in the test with what it is. Gates
`MachineFrameworkTests.everyLineThatCountsHasAFormForOne` and the build's
`checkCountsAreWrittenOneWay` (seen red with one `tesla.coils` asked for by its bare key).
`multiblock.size_hint.one` was a key of another meaning and is `size_hint.single` now.

## The status row (2026-12-16)

`MachineLayout.STATUS` (60, 100, 108 x 9) is the row of the inventory label, right of it: the
one place every machine window has free. The framework draws the machine's `Halt` there
(`knowledge/why-a-machine-stands-still.md`); `assertLinesFit` and
`noWindowDrawsTwoThingsInTheSamePlace` see it like any other line, and every reason is measured
against its width in every language.

## The triangles at the top of the pad window (2026-12-16)

They were read off the roles alone in the screen, so a kind whose carry box was off still
showed them, and a pad switched off and on again showed what it had been (Symo: "the UI at teh
top doesnt update its arrows when i toggle the whole thing off and then toggle in/out"). They
are `LogicPadMenu.arrows` now: a triangle only where the role is on AND the channel carries the
kind, dimmed while the pad is paused. Gate
`PadWindowTests.theTrianglesAtTheTopShowWhatThePadDoesAfterEveryPress`.

## A control is there only while a press does something (2026-12-17)

Symo, after sixteen minutes in the showroom: "Electric blast furnance overclock overlaps with
the size button, also we should only show buttons when they can be pressed". Two defects in one
sentence. The size row (`MachineLayout.MULTIBLOCK_ROW`) was in the chrome of a window whose
structure stood, where no press of it does anything, and on the Electric Blast Furnace, the
plants and the tap it lay over the ramp bar. And every window drew its steppers, crosses and
toggles whether or not a press would move anything.

- The MENU says whether a press does something: `MultiblockControllerMenu.canStep(extent, up)`
  and `showsPreviewRow()`, `LogicPadMenu.canNudge(field, up)`, `NetworkPickerMenu.
  canDelete(summary)` and `canLeave()`. The screen asks and draws nothing where the answer is
  no. A formed controller's chrome is the Build tab alone.
- Where the control that went carried a fact, the fact stays as a flat mark or word with its
  tooltip (the picker's own network, a filter entry's group), never as a greyed button.
- The server refuses what the screen no longer draws: `NetworkPickerMenu.clickMenuButton` took
  `BUTTON_LEAVE` from a pad on no network until this pass.
- Left as they were, on purpose: a blocked face in the side panel (it shows a state), the
  filter window's Remove with no entry picked (it is Back), the pad window's Reset on a blank
  pad, the Import tab, a right click on the line of a network the pad is not on, the radio
  already picked, the picker row of the pad's own network, Create with an empty name.

Gates: `MachineFrameworkTests.aStepperIsThereOnlyWhileAPressMovesItsNumber` (mutations:
`canStep` always true gives "the walk found the controllers' size steppers, live and at an
end: {... size live=88}", no dead one found; the pad's amount ceiling taken off `canNudge`
is the second), `LogicPadTests.aPickersCrossAndLeaveAreThereOnlyWhileAPressDoesSomething`
(`canDelete` without the pad count: "the owner's cross on a network with a pad on it: drawn,
and the press left the network standing"), and for the row `MachineFrameworkTests.
assertWindowFits` on a formed controller (the row put back: "electric_blast_furnace formed:
overclock bar overlaps multiblock row", and the same for the refinery and the tap). That the
screen asks is client code: HAZARD in `CLAUDE.md`.

## The network picker's rows (2026-12-17)

"in the network screen the names overlap with the amount of pads": the row drew the name at
the left and "68 pads · 1 inj" right-aligned with two `drawString` calls and no box, so a
long name ran under the counts. The rows are `menu/PickerWindowText` lines now, the way the
pad window's are: the counts take their width at the right, the name gets what is left less
`GAP` (6), the counts fall back to a short form before the name is cut, and the name is never
under `MIN_NAME` (24). The screen draws them through `Chrome.drawLine` and
`checkPadWindowTextIsFitted` refuses a `drawString` in `NetworkPickerScreen`.

The test found a second line on its first run: the empty list's "No networks yet. Name one and
create it." was 205 pixels in a row of 130. It is two rows now (`picker.empty`,
`picker.empty.hint`). A window nobody had walked had a line that never fitted; the walker is
what finds them, not the report.

Gate `PadWindowTests.aNetworksNameAndItsCountsNeverMeetInThePicker` (mutation, `GAP` taken out
of the name's box: "the name's box ends at 114 and the counts start at 114, under 6 clear
pixels apart"). The four windows that still drew their own text then are the next section.

## The filter, the overview, the size row and the injector's button (2026-12-17)

`FilterScreen`, `NetworkOverviewScreen`, `MultiblockPreviewRow` and the button of
`EnergyInjectorScreen` placed their strings themselves. Moving each to lines its menu builds
(`menu/FilterWindowText`, `menu/OverviewWindowText`, `MultiblockControllerMenu.stepperLines`
and `popoverLines`, `EnergyInjectorMenu.networkLine`) found eight lines nobody had reported:

- The filter's tag page said "Type a tag above, or click the slot with an item to see its
  tags" on one row: 313 pixels on 160. Two rows now (`…tags.none.empty`, `….more`).
- "No entries: anything passes" (140 pixels) stood in a row's 72-pixel label. Its own box,
  `FilterMenu.EMPTY_LINE`, in `emptyChrome()`.
- The filter's name and an entry's name were not cut at all.
- The overview's second line was owner, access and centre in one, cut at the last word that
  fitted: it said "Centre" and never the coordinates. The centre has a line of its own
  (`NetworkOverviewMenu.CENTRE`, "Centre x y z", the bare numbers at the world border); the
  list starts eleven pixels lower and shows 14 rows, not 15.
- "No channel carries anything yet" was 163 pixels in 154: a shorter second form.
- A channel's row lost its counts as soon as it carried three kinds. Four forms: the kinds
  by name, by letter (I F E R), the letters joined, and last without the colour's name (the
  dot is the colour, the tooltip names it and now lists the kinds).
- An injector's row dropped "FE" at ordinary coordinates. Four forms: held / capacity FE,
  without the unit, held alone, the position alone. An unloaded injector's tooltip did not say
  "Unloaded"; it does.
- The injector's network button drew a 24-character name over its edges: the name is cut.

What the walkers hold: a line whose words are ours fits its box whole in every state
(`LineCheck.fits`, `fitsAsWritten`); a line somebody else made as long as they liked (a name
off an anvil, a label, a dimension) has a box with room for a cut line to say something
(`placed`, 30 pixels); every line's box lies in a box of the window's chrome. Gates
`PadWindowTests.everyLineOfTheFilterWindowFits`, `everyLineOfTheOverviewFits`,
`MachineFrameworkTests.theSizeRowTheResizePopoverAndTheInjectorsButtonFitTheirWords` and
`checkPadWindowTextIsFitted` over the six screens.

Seen red (run `r19-red`, 3 tests, 15 failures, each the walker's own message): the old lang
texts (the 313-pixel hint, the missing short form) and seven mutations, `emptyline` (the
empty line back in the row label), `oneformchannel` (a channel's row with one form),
`inj2` / `inj3` (the injector's shorter forms gone), `onecentre` (the centre with one form),
`uncutnetwork` (the button's name not cut), `narrowpopover` (the popover's line in 60
pixels). The build check red with `drawstr` (a `drawString` back in `EnergyInjectorScreen`).
Run `r20-red`, mutation `injnostored` (the injector's "held alone" form gone): "an injector
at -99999, -64, -99999 holding 999999 of 2000000 FE: its row says only where it is".

Two traps from that run:

- **A mutation can hide a real defect behind the same failure key.** `LineCheck` keeps the
  first failure per kind of line, so `oneformchannel` and `inj2` each reported their own row
  and hid two real ones: "Light Blue · IFER · 999▲ 999▼" was 149 pixels in 145 at the
  shortest form, and an injector holding `Long.MAX_VALUE` had no form that fitted. Both
  showed only in the first run WITHOUT mutations. A green run after the reverts is part of
  the red proof, never a formality.
- **A failure message over 1,024 characters breaks the game's test-report book** ("is too
  long: 1099, expected range [0-1024]"). `LineCheck.report` puts the first five failures in
  the message and every one in the log as `[text]`.

A third: `checkCountsAreWrittenOneWay` reads `tr("pads")` as the pad window's
`gui.actualgenerators.link.pads`, whatever prefix the file's own `tr` has. A heading like
the overview's "Pads (%s)" names its key whole (`OverviewWindowText.padsHeader`).

A fourth: a sweep's "too few to mean anything" floor is read off the first run, never
guessed. The filter's was written as 300 against 216 measured and the overview's as 10,000
against 8,150, and each guess cost a whole run that failed on nothing else.

## The words a screen still placed itself (2026-12-18)

The last strings no test measured: every machine window's title and "Inventory" (the game's
own `renderLabels`), the ramp bar's percentage, the side panel's letters (I F E R, F B L R U
D) and "IN" / "OUT", the Redstone Hatch's whole window, the Annihilation Furnace's
efficiency, the Tesla Array's weather figure, the Flux Coupler's title and rate, and the two
dialogs that are no container at all (the config card's question, `PadApplyScreen`; the
Linking Tool's overlay options, `LinkOverlayOptionsScreen`). They are lines the menu side
builds now: `menu/WindowText` (title, inventory label, bar percentage, and the side panel's
cells, which the screen draws AND clicks from), `menu/DialogText` (both dialogs, boxes
relative to the dialog's corner), and a line builder beside each readout
(`RedstoneHatchMenu.modeName` / `levelLine`, `MachineMenu.rampLine`,
`AnnihilationFurnaceMenu.efficiencyLine`, `TeslaArrayMenu.weatherLine`,
`FluxCouplerMenu.rateLine`). Nothing a player sees moved, except the two that did not fit:

- The config card's second button, "This pad and every touching pad on the same face", was
  257 pixels on a button with room for 216; the game's button scrolled it back and forth.
  **The dialog grew, the sentence stayed**: `DialogText.APPLY_WIDTH` 220 to 264. The guide
  (`labels-and-cards.md`) and the README quote that button word for word, and the dialog
  stands alone on the screen, so its width is nobody else's room; the test holds it under
  320 by 240, the smallest screen. This is the one place the rule "shorten the string, never
  widen the box" does not hold: a WINDOW's box is shared with slots, bars and JEI, a
  dialog's is not.
- The coupler's rate, "%s FE/t" on 60 pixels, fitted to 99,999 and was squeezed to three
  quarters from 100,000 up (64, 72, 78 and 92 pixels at 100,000, 1,000,000, 99,999,999 and
  the largest int). A second form through `PadWindowText.compact`: "100k FE/t". The exact
  figure is in the upgrade slot's tooltip.

Gate `MachineFrameworkTests.everyWordAWindowPlacesIsALineInItsBox`: it opens every window a
block of ours has (56; 54 machine windows, 47 side panels, 8 ramp bars, the Redstone Hatch)
and measures 1,543 lines; floors on those counts were read off the first run. The build
check `checkPadWindowTextIsFitted` reads every file of `client/` but `Chrome` now, refuses
`Button.builder(Component` (a button's word is a line's fitted form) and a container screen
with no `renderLabels` of its own (the game's labels are text no test sees).

Seen red:

- Run `r33-red`, no mutation: the two overflows above, five failures.
- The build check, a mutation each: `wbtn` (a literal on a button of `PadApplyScreen`),
  `wlabels` (`FluxCouplerScreen` without its `renderLabels`), `wdraw` (a `drawString` back
  in `MachineScreen`). Right after it was widened it named 16 offenders in 7 files.
- Run `r34-red`, fourteen mutations in one run, each its own message: `wlevel` ("Giving off
  0" is 58 pixels on 40), `wname` (a mode's name and its level meet), `wpitch` (two kind
  tabs share a place), `wface` (a face's letter in no box of the window), `wfacerow` (a face
  cell leaves the side panel, 47 windows), `wauto` ("IN" 12 on 10), `wweather` ("×12.5" 26
  on 20), `winv` ("Inventory" 52 on 40), `wtitle` ("Diamond Energy Output Hatch" 146 on
  100), `wbar` ("100%" 24 on 12), `wkind` (a tab's letter 6 on 4), `woverlay` ("Pads and
  injectors: OFF" 122 on 86), `wflooddy` (the card's two buttons share a place), `wchrome`
  (a machine window's chrome without its title).
- Run `r35-red`, three more: `wwide` (the card's dialog 330 wide: "a dialog is larger than
  the smallest screen"), `wrtitle` ("Redstone Hatch" 78 on 40), `wcchrome` (the coupler's
  rate box out of its chrome).
- Green after every revert: run `r36`.

Still not a line in a box, by what they are: tooltips, and the Linking Tool's lines in the
world (`LinkOverlayRenderer`; where they stand is `PadOverlayLayout`,
`PadLookTests.theLinesTheLinkingToolWritesStandClearOfThePlate`). That a screen draws the
menu's line at the menu's box is `CLAUDE.md`'s HAZARD "A screen draws the menu's line in the
menu's box".

## A background drawn twice a frame (2026-12-21)

The spark profile of his session of 2026-12-17 put the pad window at 5.4 %, the machine window
at 2.6 % and the picker at 0.6 % of the render thread while open, "a draw call for every fill
and every text". Reading the game's source for a way to batch them (NeoForge 21.1.236,
`AbstractContainerScreen.render`, line 136) showed the nearer cause: the game's `render` calls
`renderBackground`, which lays the dim and then `renderBg`, and `MachineScreen`,
`LogicPadScreen`, `FilterScreen` and `FluxCouplerScreen` each called `renderBackground`
themselves before `super.render`. That was the habit of 1.20.1, where a screen had to. Every
fill, blit and ghost item of the background ran twice a frame. Nobody saw it: the second pass
paints the window's opaque background over the first, so the picture is one pass's, and only
the dim behind the window was laid twice (the world behind our windows is darker than behind
a chest).

The fix is one line a screen: the call became `renderTransparentBackground`, the dim alone.
The dim is still laid twice, on purpose, so nothing he has seen changes; the game's lighter
dim is deleting that line, and his call. Gate: `checkNoWindowDrawsItsBackgroundTwice` in
`./gradlew build`, red for the four screens as they stood and, by mutation, for a
`super.renderBackground` called out of `render`. The two screens that extend `Screen` (the
picker, the overview) override `renderBackground` and hand on to the game's once; they were
never double.

What was looked at before calling the picture the same, all by reading, none in a client: no
`renderBg` writes a field; the only translucent things drawn in a background are the hover
wash (`Chrome.HOVER`, over a button's own fill of the same pass) and the ghost items of the
pad's and the injector's slots (over the slot's fill of the same pass). A translucent thing
drawn straight onto the dim, outside every opaque fill, would be fainter now; none was found.

Not built: batching the fills and text that are left (`GuiGraphics.drawManaged`). Read off
`GuiGraphics` of 21.1.236: in managed mode a fill waits in the buffer while `innerBlit` draws
at once, so a blit made after a fill would land under it; every blit of `client/` (24 call
sites) would have to flush first, and nothing but a client shows a layer gone wrong. The
figures above were measured with the background drawn twice, so the next profile says what is
left before anything that risky is built.
