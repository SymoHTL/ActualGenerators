# Prose that kept a word or a fact the mod had dropped

**Rule** (`.claude/rules/words.md`, "One word for one thing, and a name starts every word with a capital"):
gate `checkProseUsesNoRetiredWord` in `./gradlew build`.

## What happened (2026-12-18)

Symo, 2026-12-15: "thats another thing you will have to check for the whole mod, that the
naming and references are consistent". The review of the wording was marked done in `TODO.md`
on 2026-12-17. The next day the README was read whole against what had been retired since,
and a list of retired words was run over the README, the CHANGELOG, the guide and the lang
file. Thirteen lines still used one:

- README: "finished lot", "a pushed lot", "Crouch-use", "crouch-using" twice.
- Guide: "lot" or "lots" on eight pages (`energy-storage`, `logic-pads`, `multiblocks`,
  `pad-numbers`, `pad-upgrades`, `redstone`, `resonance-crusher`, `tiers`).

The lang file and the CHANGELOG had none. A "done" in a list is not a check.

Reading found what no word list can: facts that were no longer true.

- "filters and upgrades included" and "on a labelled pad it reaches every pad wearing the
  label": the label handing on an upgrade, the feature he had removed on 2026-12-16 ("i got
  only 1 back and in the second one it was also gone, remove this feature").
- The Tesla Array's "fill its tank with water": the controller has no tank, the water goes
  in through Fluid Input Hatches.
- "sits spent for twice that": the 48,000 ticks count from the press, the storm is 24,000 of
  them, so the array can be seeded again twenty minutes after the storm ends. The guide said
  "held off for forty afterwards".
- "flashes ... for seven seconds": `LinkOverlayRenderer.HIGHLIGHT_MILLIS` is 7,500.

Seventeen other figures of the README were read against `ServerConfig` and the block
entities the same day and matched.

## The gate, and what it does not see

`checkProseUsesNoRetiredWord` reads every line of the four kinds of file against six
patterns and names the file, the line and the word to use. Seen red on the thirteen lines
before any was fixed. "lot" is matched as a noun: "a lot" and "lots of" pass. With no guide
page or a file missing it fails as "nothing was checked".

It sees words. A sentence that states a retired behaviour in words still in use passes it;
that is a judgment step: a change that retires a behaviour is followed by a grep of the
README and the guide for the thing's name, the same day.
