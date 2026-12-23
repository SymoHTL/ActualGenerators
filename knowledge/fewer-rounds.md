---
name: fewer-rounds
description: Symo's 2026-09-09 ask to reflect over three days of work so we need fewer messages - what cost him a message (calls made alone, bug instances instead of classes, balance decades, no changelog on start mc, dropped asks, unchecked sheets, per-frame walks) and the standing fixes for each.
metadata:
  type: feedback
---

On 2026-09-09 Symo asked for a reflection over 2026-09-06 to 09-09 "to optimize yourself, we have
to do less intercommunication". The transcript's ~40 substantive messages from him sorted into:
new asks (about 8, unavoidable), reversals of calls I made alone (9), in-game bugs a class test
would have caught (5 messages, 8 bugs), balance numbers he had to correct (5), picks from candidate
sheets (5, two of them rounds a checked sheet would have skipped), dropped or lost questions (2),
process asks he should not have needed (changelog since last test, "build tests so it never
happens again", "reflect").

**Why:** every one of those buckets is a message that a habit on my side removes. He is the only
one who can see the game, so a round of his is the scarce resource; my turns are cheap.

**How to apply** (also the "How a round goes" section at the top of CLAUDE.md, which is where it
is read first):
- Design note FIRST with every call in it as short options -- shape, gesture, name (three
  options), balance decade, permission story -- in one message; questions before the build, as
  plain text at the top, never through a tool at the end of a long turn. Where the mod has the
  pattern already, use it instead of asking. A direction he states covers every sibling.
- An in-game bug gets a test for its CLASS (walk every window / menu / machine / block) before
  the instance is fixed; he reported text overflow three times before it had a guard.
- New machines are placed on his balance ladder (in `.claude/rules/machines.md` beside the balance-row rule) in the
  design note, bare and fitted.
- Every "start mc" hands over `TODO.md` ("In game, not yet seen") unprompted; every in-game report is answered
  with what he has not yet seen.
- Answer every ask in his message, in his order, marked done / answered / deferred.
- A candidate sheet is self-checked (tiling asserted in the script, every orientation, wall
  scale and 1x) and never sent if I would not pick from it myself.
- Anything per frame or per tick over a structure-sized set gets a cost line and a cache.
- A button that does nothing: read the constants and the dispatch chain first
  ([[read-the-constants-first]]).
- Guards added that day: `everyMachineHasABalanceRow`, `generate_tesla_textures.check`,
  `assertLaidFromTheGround`; earlier in the window `assertLinesFit`, `everyMenuButtonHasItsOwnId`.

Related: [[design-before-build]] (the 09-06 blow-up this generalises), [[window-text-rules]],
CLAUDE.md ("Run the client and do the thing before calling it done").
