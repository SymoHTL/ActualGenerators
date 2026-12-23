# A config default changed in code never reaches a file that exists

2026-12-12, found while looking into the reach rework. The four dev game directories
(`run/config`, `run/compat-client/config`, `run/bench-client/config`,
`run/gametest-bench/config`) each held an `actualgenerators-server.toml` written months of
commits earlier. NeoForge loads a file that exists as it is: a key it lacks is added with the
code's default, a value it cannot read is corrected, and every value it can read stays, whatever
the code now says. So those clients ran on:

- tier lists of five entries, from before the Ultimate tier (`ServerConfig.tierValue` clamps to
  the last entry, so an Ultimate block read the Elite numbers and nothing crashed to say so);
- `injectorCapacity` 200,000 and `injectorTransferRate` 5,000, where the code's defaults are
  32,000,000 and `Integer.MAX_VALUE`;
- `maxRangeUpgrades` 4. Its meaning changed that day: it was how many range upgrades a PAD took,
  and became how many an injector takes before its network reaches the whole dimension (21). With
  the old value, four upgrades would have read "Reach: the whole dimension";
- keys the code no longer has (`rangePerUpgrade`, `amountItems`), which NeoForge leaves in place.

Nothing caught it. The gametest runs wipe their config directory before every run
(`build.gradle`, the `doFirst` of `runGameTestServer`), so every test sees the code's defaults;
only a hand-launched client reads the old file, and what it shows looks like a balance bug.

The files were moved aside as `actualgenerators-server.toml.stale-2026-12-12`; the next launch
writes the current defaults.

Since the same day every dev client and `runServer` delete their `actualgenerators-server.toml`
before they start (`build.gradle`, the `doFirst` beside the run configurations; Symo: "3 yes"), so
a dev run always reads the code's defaults. The client config (the player's own choices) stays.
Seen working on 2026-12-12: the stale file put back in `run/config` read `maxRangeUpgrades = 4`,
and after `./gradlew runServer` it read 21 and `injectorCapacity = 32000000`.

## What follows from it

- Before release this costs nothing: the dev runs wipe the file themselves.
- After 0.1.0 every player's world is such a file. A default changed in code reaches nobody who
  has played; a changed default that matters goes into the changelog with the line to edit.
- A key whose MEANING or UNIT changes after 0.1.0 gets a new name, so an old value is dropped
  instead of read with the new meaning, and the old name stays defined so it is never taken
  again. The names and types are in `frozen-ids.txt` since 2026-12-12 (`knowledge/frozen-ids.md`);
  the meaning is `.claude/rules/saves.md`'s HAZARD list.
