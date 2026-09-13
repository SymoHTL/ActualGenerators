---
name: window-text-rules
description: "Symo's 2026-09-08 UI complaint and the rule it produced: text lives in a menu-owned box, is measured by a test in every shipped language, and shrinks before it ever overlaps"
metadata:
  type: feedback
---

Symo, 2026-09-08, on the multiblock windows: "the text in the UI in basically all multiblocks is
overflowing onto other UI elements, i thought i told you to build tests for that so it never
happens again". He was right and the test could not have caught it: `noWindowDrawsTwoThingsInThe
SamePlace` checks the boxes a menu declares, and every readout line was a `drawString` at a
hardcoded x that no box covered.

**Why:** a rule that only covers what is easy to see is not a rule. The layout test existed since
the first machine window and the readouts had been overlapping the tank, the progress arrow and
two machines' item slots the whole time.

**How to apply:** anything drawn in a window is a `MachineLayout.Box` the MENU publishes, text
included (`MachineMenu.textLines()`), because a dedicated server is where the test runs. Then two
follow-ups he asked for unprompted, both worth doing on any future UI work:
- "cant we also do like textsize tests? because also differrent languages have different size
  text" — the test walks every `lang/*.json` the mod ships, not just en_us, and `TextWidth` gives
  CJK glyphs nine pixels. A language nobody has translated is what the runtime shrink is for.
- "can we do like flexible text? which like breaks into the next line or smth" — told him no
  wrapping in the three-line readout (lines are 14px apart, a wrapped line lands on the next
  fact) and shrink-to-0.75-then-ellipsis-then-tooltip instead. He took it.
- "i like the worst-case numbers" — the test substitutes the widest number a line could ever
  carry rather than what the machine happens to say.

A machine window is 176 pixels wide and a tank plus a gauge leaves about fifteen characters:
shorten the string, never widen the box. Related: [[design-before-build]].
