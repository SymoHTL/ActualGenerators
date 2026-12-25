---
paths:
  - "src/main/java/**/logistics/Filter*.java"
  - "src/main/java/**/logistics/NamePattern.java"
  - "src/main/java/**/logistics/SlotList.java"
  - "src/main/java/**/logistics/ThingNames.java"
  - "src/main/java/**/menu/Filter*.java"
  - "src/main/java/**/client/Filter*.java"
  - "src/main/java/**/item/FilterItem.java"
  - "src/main/java/**/gametest/Filter*.java"
---

# Filters

How it is built: `knowledge/pad-filters.md`. His picks: `design/pads-many-machines.md`, 2, and `design/pad-window.md`.

- **A filter is an ITEM with ONE list of up to 270 entries** (`FilterItem`, `FilterContents.MAX_ENTRIES`), edited in its
  own window and dropped into a pad's or a hatch's slot. An entry is an item (or the fluid or chemical in it), a tag, a
  mod or a name; it has In, Out, Push and Allow or Block of its own. Its slots are ghosts, fluids drain by `FluidStack`. Gates:
  `FilterTests`, `FilterTermsTests.aFullFilterTakesNoMoreEntriesAndStillChangesTheOnesItHas`.
- **Every condition of an entry has to hold, and entries stand beside each other** (`FilterTerms`): mod, name, enchanted
  and durability narrow the one entry; another entry widens the list. Gate:
  `FilterTermsTests.everyConditionOfAnEntryHasToHold`.
- **What a filter says about one thing is one `FilterRule`, and every mover asks for that** and reads no entry itself:
  Block wins; of several entries that fit, the first Keep and the first Amount count and all their slots together; a
  Block for some slots takes those slots out alone. Gate: `FilterTermsTests.whatSeveralEntriesSayAboutOneThing`.
- **In, Out and Push are three questions, and each mover asks its own** (`PadAction`, `FilterContents.lookup`): a pad's door asks for
  Push, its timed send for Out, the pad a thing comes out of for In whatever brought it, a hatch for In or Out. A door that
  asked for Out is the shape of the defect (Symo, 2026-12-24: "our filters need a new settings if an entry should apply to
  push"). An entry for Push alone has no Keep, Amount or slots. Gates: `FilterTests.pushIsAnActionOfItsOwnAndAnOldEntrysFollowsItsOut`,
  `HatchIntakeTests.aHatchReadsNoEntryForPush`; in `FilterMoveTests` `aPushGoesByTheEntriesForPush`,
  `aPushedFluidGoesByTheEntriesForPush`, `aPushedChemicalGoesByTheEntriesForPush`, `whatAPadSendsByItselfIgnoresTheEntriesForPush`.
- **An entry's Keep stands in for the pad's Keep for what it matches**, in, out, pushed and in a pattern, counted over
  the whole block; its Amount is for Out alone and never lifts a tier's rate; its slots hold for the sender, the
  receiver, a push and a pattern. Gates in `FilterMoveTests`: `aSenderLeavesWhatEachEntryKeeps`,
  `aReceiverFillsUpToWhatEachEntryKeeps`, `aSendCarriesNoMoreOfAThingThanItsEntrysAmount`,
  `aThingGoesOutOfAndIntoTheSlotsItsEntryNames`, `aBlockForSomeSlotsKeepsAThingOutOfThoseAlone`,
  `aPushKeepsToTheSlotsAndTheKeepOfAnEntry`, `aPatternLandsInTheSlotsItsEntriesName`, `aFluidsEntryKeepsAndMeters`,
  `aStockReadingCountsTheSlotsAnEntryNames`; `PatternAltarTests.howMuchLiesOnABlockIsItsPadsKeep`.
- **A storage system has no slots and a hatch no numbers**: there an entry's slots, and at a hatch its Keep and Amount too,
  count for nothing. Gates: `FilterMoveTests.aStorageSystemHasNoSlotsAnEntryCouldName`,
  `HatchIntakeTests.aHatchReadsNoneOfAnEntrysNumbers`.
- **A filter's answer about a thing is worked out once** (`FilterLookup`) and forgotten when the tags are read again or
  the language changes. A loop over the entries in a mover is the shape of the defect. Gates:
  `FilterTermsTests.aReloadOfTheTagsIsLookedAtAgain`, the `[perf]` row of
  `FilterTermsTests.aFullFilterIsReadOnceForEachKindOfThing`.
- **A name is words, `*` and `|`, never a regular expression** (`NamePattern`): a player on a server could write one
  that never ends. Names are read in the language of the side that asks, on a server mostly English; an id is the same
  everywhere, so a name looks in both. Gates: `FilterTermsTests.aNameIsFoundByAPartAStarOrAnEither`,
  `FilterTermsTests.aNameIsAlsoLookedForUnderTheItemsNameWhereTheEntrySaysSo`. HAZARD: a player whose game speaks German sees
  names the server does not know; the window says so and nothing translates them.
- **The page shows only the boxes that can mean something for the entry** (`FilterTermsLayout.of`), and what is typed is
  read there and nowhere else. Gates: `FilterTermsTests.anEntrysPageHasTheBoxesThatSaySomethingAboutIt`,
  `FilterTermsTests.everyBoxOfAnEntrysPageReadsWhatIsTyped`.
- **What a client sends is made one the save can write** before it goes on the item, and every text of an entry has a longest
  length that its box, its packet and its save share (`FilterTermsLayout.longest`, `SlotList.LONGEST`). Gates:
  `FilterTests.anEntryAClientSendsIsOneTheSaveCanWrite`, `FilterTermsTests.aListOfSlotsIsNeverTooLongToSend`,
  `FilterTermsTests.theLongestAnEntryHoldsGoesThroughItsBox`,
  `FilterTermsTests.whatAnEntryAsksForComesBackFromASaveAndOverTheWire`.
- **`Entry.equals` is written by hand and names every part of the record.** A stack is sent to its player again only when
  its filter no longer equals the old one, so a part left out is a button that changes nothing on the screen.
  Gate: `FilterTests.everyPartOfAnEntryTellsTwoApart`.
