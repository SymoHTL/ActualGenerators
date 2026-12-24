# The filter: entries, conditions, numbers

LIVING. Built 2026-12-24 (Symo, to the comparison with Logistics Network: "Filters match theirs or better", and of an
amount to keep per entry "3 we definately need that"). His picks: `design/pads-many-machines.md`, 2. The rules with
their gates: `.claude/rules/pad-filters.md`. The window's shape before that: `knowledge/logic-pads.md`, "Filters are an ITEM".

## The pieces

- `FilterContents`: the list, up to 270 entries. `Entry` has a kind (item or fluid or chemical, tag, mod, name), a
  picture, IN, OUT, Allow or Block, and its `FilterTerms`.
- `FilterTerms`: what else an entry asks for (mod, name, also in the tooltip, enchanted, durability from and to) and its
  own numbers (keep, amount, slots). Saved only where it says something, under save keys of its own, so an older
  filter is byte for byte what it was.
- `NamePattern`: a name as it was typed. `|` is either, `*` is anything and makes the whole name have to fit, else a part of
  it is enough. Small and capital letters are one. `ThingNames`: what a thing is called: the id, the shown name, and
  its enchantments, potion effects and lore, each read when the first entry asks and once.
- `SlotList`: `1-9, 12`, counted from 1 as a player counts, from 0 inside.
- `FilterRule`: what the whole list says about one thing: passes or not, Keep, Amount, the only slots and the never slots.
  `PASS` and `STOP` are the two that carry nothing.
- `FilterLookup`: the rules a filter has worked out, by kind of thing.
- `FilterThings`: everything the game has, for the window's previews and searches. Held by the open window and gone with it.

## What a filter of 270 entries costs

Asked about 1.513 items one after another (the `[perf]` row of
`FilterTermsTests.aFullFilterIsReadOnceForEachKindOfThing`): about 31 microseconds an item the first time, about 0,35 after
that. A pad asks the same few items over and over, so after its first pass 270 entries cost what three do. What a thing
carries itself (a name, wear, an enchantment) is no kind: those are held against the entries each time, and of the entries only
against the ones its kind could match.

The kept answers hang on two things outside the filter: the tags (`/reload`) and the language (names). Both drop all of
them. A test that reloads tags has to look through a filter that was asked BEFORE, or it proves nothing.

## The mover's side

`LinkTransfer` and `WholePush` ask `rule(...)` once per slot's content and then work with numbers:

- **Keep** goes through `PadChannel.keepUnder(rule)`: the entry's where it has one, else the pad's. `roomUnder` is what a
  receiver may still take, `surplusOver` what a sender may still give. Both count the whole block (`Stock`), never the
  named slots: "keep 64 coal" means 64 in the machine, wherever they lie.
- **Amount** is held against what this send already took of the thing, so four slots of coal do not carry four Amounts.
  It lies under the pad's own Amount, which lies under the tier.
- **Slots** are asked per slot (`FilterRule.slot`), on the simulated walk as on the real one. The walk that promises
  room to AE2 asks it too: a promise without it says yes to a pattern that then has nowhere to go.
- A storage system (`SystemStore`) has no slots, a fluid's tanks are not slots a player can name, and a hatch reads
  `passes` alone. There a Block for some slots blocks nothing.

## Traps met while building it

- An Allow entry for every slot followed by one that names slots must stay every slot: joining lists by "add its slots"
  narrowed it. `FilterRule` remembers that one entry was for all of them.
- A receiver starts from its slot hint, so a test with several free slots cannot say which one is filled first. Name
  one slot.
- A button that goes through states needs its way back (`checkCyclesGoBothWays`): Enchanted turns with both mouse buttons.
- Two mutations in one set can hide each other (a filter that forgets nothing hid that a system's slots were asked). A
  mutation that shows nothing gets a set of its own before the test is called weak.
- `minecraft:ingots` is a valid id of a tag nobody has. A word typed into the tag box goes to the closest tag there IS, and
  only a text with a colon that matches none is taken as written.

## What it does not do

No regular expressions, no search in what other mods add to a tooltip by code (that code is the client's), no list of
conditions joined by OR inside one entry (a second entry is that), no batch for In (a receiver takes what the send carries).
