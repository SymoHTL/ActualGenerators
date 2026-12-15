# A provider line that was never generated

**What happened.** 432aef3 (the Electric Blast Furnace, 2026-12-09) added
`add("jade.actualgenerators.coil_heat", "Heat %s")` to `ModLanguageProvider`, but the
`en_us.json` it committed had not been regenerated. Jade's line on a heating coil would have
shown the raw key `jade.actualgenerators.coil_heat` in the pack. Nothing could see it: the
gametest server loads no Jade client, `assertLinesFit` walks windows rather than Jade lines, and
CI built and ran the tests from the sources without asking whether `src/generated` was what
they write. The next `runData` (for the shell models, the same day) changed `en_us.json`, and
that diff is how it was found.

**The trap.** `src/generated` is committed, so it is a second copy of what the providers say,
and the build reads the copy. A provider line added without a `runData` is silently absent
from the jar, and so is a hand edit's opposite: a generated file edited by hand ships the edit
until the next `runData` throws it away.

**The gate.** The CI step "Generated resources are datagen's" (`.github/workflows/build.yml`,
after the build) runs `runData` on the clean checkout and fails when anything under
`src/generated` differs from the commit, except the two `.cache` files, which carry the time
of the run. Its red is the diff that found this: a local `runData` on 432aef3's sources changed
`en_us.json`. The step itself had not yet run in CI when this was written; the push after it
is its first run.
