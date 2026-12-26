---
paths:
  - "src/main/java/**/menu/**"
  - "src/main/java/**/client/*Screen.java"
  - "src/main/java/**/client/C*.java"
  - "src/main/java/**/client/Mod*.java"
  - "src/main/java/**/client/MultiblockPreviewRow.java"
  - "src/main/java/**/gametest/PadWindowTests.java"
  - "src/main/java/**/gametest/MachineFrameworkTests.java"
  - "src/main/java/**/gametest/MachineWindowText.java"
  - "src/main/java/**/gametest/MenuClasses.java"
---

# Windows and UI

Code map and what each rule cost: `knowledge/windows-and-ui.md`, `knowledge/window-text-rules.md`.

**The menu decides, the screen draws.** What a line says, which box it is in, which picture a button wears,
whether a press does something: all of it is in the menu, where a gametest on a dedicated server can read it.
HAZARD, for every rule here: that the SCREEN draws what the menu says is client code no gametest loads. A client
gametest would be the gate. Predicates that still live in screens and have no gate: `FilterScreen.canReset`,
`FilterScreen.canMatch`, the seed button of `TeslaArrayScreen`.

**What several windows do alike stands once.** Slots of the player: `PlayerSlots`. A slot only the machine fills:
`MachineMenu.ResultSlot`. A machine with slots in and out: `InOutMachineMenu`. A controller: `MultiblockControllerMenu`
with its `MultiblockData`, drawn by `MultiblockScreen`. A thing held in the hand: `HeldItemMenu`. A window without slots:
`SlotlessScreen`. Bars, buttons and tooltips: `Chrome`. A new window starts from one of these; none has a class of its own
that only names its texture. HAZARD: no gate, a second copy is seen only by reading.

**A window outlives its block on both sides.** The client builds it through `WindowBlock` (the server says where the
block stands and which it is; one the client has not is built from the block alone), a tool's window is told which tool
it is, and `stillValid` asks the very block it was opened on (`isRemoved`). Gates in `MachineFrameworkTests`:
`everyWindowIsBuiltByAClientThatHasNoSuchBlock`, `everyWindowClosesWithItsBlockThoughAnotherTakesItsPlace`;
`GearTests.theWindowIsTheToolsWhateverIsInThatSlotByThen`.

## Boxes and text

- **Everything drawn is a `MachineLayout.Box` in the menu's `chrome(page)`**, text and captions included. A new
  window adds itself to the walker. Gate: `MachineFrameworkTests.noWindowDrawsTwoThingsInTheSamePlace`.
- **Text is a line in the menu's box, in every shipped language at its longest numbers**, drawn only through
  `Chrome.drawLine`. A line that can be too long has a shorter form; shorten the words, never widen the box. A
  dialog alone on the screen may grow to its words while it stays under the smallest screen (`DialogText`).
  - No raw draw calls or `Chrome.text` in `client/` outside `Chrome`: gate `checkPadWindowTextIsFitted`.
  - Machine windows: `MachineFrameworkTests.assertLinesFit`,
    `MachineFrameworkTests.everyWordAWindowPlacesIsALineInItsBox`,
    `MachineFrameworkTests.theSizeRowTheResizePopoverAndTheInjectorsButtonFitTheirWords`.
  - Pad windows, gates in `PadWindowTests`: `everyLineOfThePadWindowFits`, `everyLineOfTheFilterWindowFits`,
    `everyLineOfTheOverviewFits`, `aNetworksNameAndItsCountsNeverMeetInThePicker`.
  - The window of a store that stands: `StoreTests.everyLineOfAStandingStoresWindowFits`.
- **The first line of a split goes through `Chrome.firstLine`** (an empty text splits into no lines). Gate:
  `checkNoFirstLineOfASplit`.
- A window fits 1080p at auto GUI scale: height at most about 240. It draws its own background from the job it
  does. Every slot says what it is with a faded hint sprite. `Chrome.TEXT` and `Chrome.MUTED` carry no alpha: OR in
  `0xFF000000` before a `fill`.

## Layers and panels

- **No window draws its background itself**: `Screen.render` does, and a second call drew the whole panel twice a frame.
  Gate: `checkNoWindowDrawsItsBackgroundTwice`. **What is being typed survives a resize** (`TypedText`, in each screen's
  `resize`), and a hologram belongs to its dimension (`ByDimension`). HAZARD for both: client code no gametest loads.
- **`MachineScreen.render` is final**: background, slots and labels, side panel, `renderOverlay` at `OVERLAY_Z`
  (popovers), tooltips. The progress arrow is framework too (`hasProgressArrow`, `progress`).
- **The side panel's place is the menu's** (`MachineMenu.sidePanel`): under the upgrade tab where there is one,
  above the bay's `BUILD_TAB`. **Anything drawn outside the window's rectangle is reserved from JEI**
  (`ActualGeneratorsJeiPlugin`, `getGuiExtraAreas`): the bay's tabs, the side panel, the upgrade panel.
- **A face in the side panel shows the block that stands at it** (`MachineMenu.neighbour`, read from the client's own
  world every ten ticks while the panel is out, never a frame), with the setting's colour round it; the letter only where
  there is none. Gate: `MachineFrameworkTests.everySidePanelKnowsTheBlockAtEachFace`.
- **Upgrade and tier slots are in the upgrade panel, never in the window body** (`MachineLayout.upgradePanel`,
  `upgradeRows`; tab `UPGRADE_TAB` at the top of the right bay, panel off the left edge). What a slot takes never
  asks whether the panel is out; a shift-clicked upgrade goes into its own slot and nowhere else. Upgrade tooltips
  are numbers only, green for what it buys, red for what it costs. Gates:
  `MachineFrameworkTests.everyRowOfTheUpgradePanelFits`,
  `MachineFrameworkTests.aShiftClickFitsAnUpgradeInItsOwnSlotWhetherThePanelIsOutOrNot`. `design/upgrade-panel.md`.

## Buttons

- **A left click does the thing; a right click is the bigger step, the previous choice or leaving.** Steppers 1 /
  8 (shift or right) / 64 (ctrl); every number can be typed (`AmountExpression`; Enter sets, Esc leaves).
- **A cycling button goes one on with a left click and one back with a right**: a next id and a back id, stepping
  from what the block is set to NOW, `next()` and `previous()` on the enum, tooltip `Chrome.cycleTooltip`. Nothing
  with a sign cycles, nor anything with more than about four states. Gates:
  `MachineFrameworkTests.everyCyclingButtonGoesOnWithALeftClickAndBackWithARight`, `checkCyclesGoBothWays`.
- **A control is there only where a press does something**, and the menu says so (`canStep`, `showsPreviewRow`,
  `canNudge`, `canDelete`, `canLeave`). A fact it carried stays as a flat mark or word, never a greyed button.
  Gates: `MachineFrameworkTests.aStepperIsThereOnlyWhileAPressMovesItsNumber`,
  `LogicPadTests.aPickersCrossAndLeaveAreThereOnlyWhileAPressDoesSomething`, `MachineFrameworkTests.assertWindowFits`.
- **A square button wears a picture of what it is set to**, named by the menu (`Icons`), another for every setting.
  Gate: `MachineFrameworkTests.everySquareButtonWearsAPictureOfWhatItIsSetTo`.
  `knowledge/item-and-button-pictures.md`.
- **A button id belongs to ONE window in the chain**: a concrete window numbers its own from
  `SUBCLASS_BUTTON_START`; a range over a list the world grows starts at a multiple of
  `NetworkPickerMenu.LIST_ROOM`. Gates: `MachineFrameworkTests.everyMenuButtonHasItsOwnId`,
  `LogicPadTests.everyPickerButtonPressesItsOwnRowHoweverLongTheListsAre`. HAZARD: the width of a fixed range is
  not seen by the walker.
- **Tooltips are one line of fact and one line of hint**; the last line says what a click does. Only a cycling
  button lists its choices. HAZARD: no gate.

## Slots

- **A window's slot over a block's items is a `BlockSlot`, never a bare `SlotItemHandler`**: vanilla's shift-click
  changes the stack in place and tells nobody. A hand puts in what the BLOCK takes and carries out a stack at most;
  a menu with block slots calls `BlockSlot.clickedPastAStack` first in `clicked`. Gates:
  `MachineFrameworkTests.everyWindowTellsItsBlockWhatAShiftClickMoved`,
  `MachineFrameworkTests.everySlotTakesByHandWhatItHoldsAndGivesAStackAtATime`.
  `knowledge/shift-click-into-block-slots.md`.

## The pad window

- It states facts and carries no diagnosis text (he had the problem list removed). A machine's window does say why
  it stands still.
- **The triangles at the top say what the pad does**: one only where the role is on AND the channel carries the
  kind, dimmed while paused, decided in `LogicPadMenu.arrows`. Gate:
  `PadWindowTests.theTrianglesAtTheTopShowWhatThePadDoesAfterEveryPress`.
- The Guide tab is there only with GuideME (`GuideCompat`). Gate:
  `PadWindowTests.theGuideTabOpensAPageTheGuideHas`.
- **What a window writes on the client before the server has answered is taken back when the server turns it down**
  (`FilterMenu.refused`: the window is sent again, once a tick). Gate: `FromClientTests.anEntryTurnedDownIsNotShownAsKept`.
