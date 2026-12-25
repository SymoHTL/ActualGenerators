# The filter: entries, conditions, numbers

LIVING. Built 2026-12-24 (Symo, to the comparison with Logistics Network: "Filters match theirs or better", and of an
amount to keep per entry "3 we definately need that"). His picks: `design/pads-many-machines.md`, 2. The rules with
their gates: `.claude/rules/pad-filters.md`. The window's shape before that: `knowledge/logic-pads.md`, "Filters are an ITEM".

## The pieces

- `FilterContents`: the list, up to 270 entries. `Entry` has a kind (item or fluid or chemical, tag, mod, name), a
  picture, In, Out, Push (`PadAction`), Allow or Block, and its `FilterTerms`.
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
`FilterTermsTests.aFullFilterIsReadOnceForEachKindOfThing`): 24 to 60 microseconds an item the first time, 0.3 to 0.8 after
that (26 runs). A pad asks the same few items over and over, so after its first pass 270 entries cost what three do. What a thing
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

## In, Out and Push

Until 2026-12-25 an entry had In and Out alone and a push asked the list for Out, so a pad on a Pattern Provider could not
let patterns through and take one thing out by itself. Now:

| What moves | The pad it leaves by | The pad it arrives at |
|---|---|---|
| a timed send | Out | In |
| a pipe, a machine or a hopper pushing into a pad | Push | In |
| an AE2 pattern (`WholePush`) | Push | In |
| a hatch of ours | Out | In |

The switch is saved as `push`. An entry without it was saved before and follows its Out, so a filter from an older world does what
it did. The stock reading asks In and Out, as before: nothing is pushed there.

An entry for Push alone has no Keep, no Amount and no slots, because a door has no block of its own to count or fill;
the window hides those boxes, and a Block with slots left over from before is a plain Block there
(`FilterLookup`, `Entry.isAboutTheBlock`). An entry for Out and Push that names slots blocks no push: it speaks about slots.

The row in the window has two lines since then, the name over the words: three words and the mode beside the name would have
left 56 pixels for the name.

## Traps met while building it

- An Allow entry for every slot followed by one that names slots must stay every slot: joining lists by "add its slots"
  narrowed it. `FilterRule` remembers that one entry was for all of them.
- A receiver starts from its slot hint, so a test with several free slots cannot say which one is filled first. Name
  one slot.
- A button that goes through states needs its way back (`checkCyclesGoBothWays`): Enchanted turns with both mouse buttons.
- Two mutations in one set can hide each other (a filter that forgets nothing hid that a system's slots were asked). A
  mutation that shows nothing gets a set of its own before the test is called weak.
- A mutation that stays green can be a bug in the code and not in the test: sending `send` in place of `push` was not
  noticed because `Entry.equals` did not compare Push (2026-12-25). In the game that would have been a button whose mark
  never changes, since a stack that equals the old one is not sent again.
- **A block that tells clients all it holds can lock a chunk.** Until 2026-12-25 a pad sent its Filters with its chunk. A client
  reads 2 MiB of one block; thirteen full Filters of long names on the pads of one block are over it, and whoever comes near is
  thrown out, again each time they join. Nothing a client draws asks for them, and an open window gets its slots from the menu, so
  they are not sent any more. Found by the acceptance judge reading the code. The machines had it too, with a heavy enough
  thing in a slot (a box full of written books in an input hatch): `ClientTag.fitted` leaves the biggest part out there. Red
  on nearly every block of ours with a slot before the fix.
- **A text that can grow past its packet throws the player out.** A slot list is written anew from what was typed ("1,3,5,7..."), so
  a short box could give a long text; over 256 letters it is refused now, as a typing mistake is. And the box took 64 letters while an
  entry held 256: opened and left, it cut the entry short. Both lengths come from one place since 2026-12-25.
- `minecraft:ingots` is a valid id of a tag nobody has. A word typed into the tag box goes to the closest tag there IS, and
  only a text with a colon that matches none is taken as written.

## Seen red

`FilterTermsTests`, `FilterMoveTests` and the Push tests, each with its own message: a name pattern that always fits, the shown name
not looked at, mod, Enchanted and wear not asked, a text longer than its box, the wrong entry removed, a kept answer that
outlives `/reload`, Keep, Amount and slots left out of each mover one at a time, a push asked for as Out for each kind and for a
pattern, an old entry's Push always on, a hatch that reads Push, Out asked for as Push, Push not compared.

## What it does not do

No regular expressions, no search in what other mods add to a tooltip by code (that code is the client's), no list of
conditions joined by OR inside one entry (a second entry is that), no batch for In (a receiver takes what the send carries).
