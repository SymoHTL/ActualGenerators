# The first release: the 2026-12-08 lock-in

Symo's asks and picks for the first public release, verbatim where it matters. Open work that
follows from them is in `TODO.md`.

Symo, 2026-12-08: "we now need to lock in, i want to play a modpack in 1.5 weeks and i need the
mod in a really stable state, good code, no bugs, good balancing, extremely good performance,
1. we now have to fully test the item "portals" (i forgot what they are called) with other mods
and all their QOL features, 2. we finish the other generators and the general mod-loop, 3 even
more testing and then the first actual realease".

## His answers to the five calls

1. The pack and pulling its mods into the dev environment: "yes, we will play FTB Evolution 2".
2. Scope: "a", which was: the pads first, then ores, then the loop (Electric Blast Furnace,
   Refinery, Chemical Reactor, every recipe re-gated); anything else arrives in an update.
3. The three generators the README still listed as ideas (Portal Flux Generator, Storm
   Capacitor, Crystal Resonator): "the ones currenlly built are the one we will have, if you
   have good ideas that fit we can build them later too".
4. Release: "public release github modrinth, curseforge, i will probably also have to make a yt
   video :), we will fininalize / upgrade the textures before release".
5. "yes" to: done means CI green, his "In game, not yet seen" list cleared and a two-hour
   session in the pack without a crash; block ids and save formats are frozen from the day the
   pack world is created; every ore is in before that day.

## The version finding and his call

FTB Evolution 2 runs on Minecraft 26.1.2 (NeoForge 26.1.2.x), and so does ATM11 (his
question: "which version is atm 11?"). The mod is built for 1.21.1 and cannot load there. Put
to him as port now or play a 1.21.1 pack, his call: "i think its best that we finish the mod
for 1.21.1 and then once everything is realease ready we upgrade it to 26.1.2". On the pack for
the playthrough: "idk atm 10 maybe?". ATM10 is Minecraft 1.21.1 on NeoForge (pack 8.7 on the mod list read
that day; 8.1 named NeoForge 21.1.249, the build this mod compiles against), so it is the test
target until he names another.

He named another on 2026-12-12: "i have a big world in Infinity Legacy II 4.3 (MC 1.21.1,
NeoForge 21.1.236), i could test there?", and asked whether it takes ATM10's place as the test
pack (the 2 h session and the mods the compat run adds): "yes". It runs NeoForge 21.1.236, older
than the 21.1.249 the mod compiles against, so the build and the gametests are run against .236
before a jar goes into that world, and the world is backed up first.

## What the port will be, measured that day

A trial compile of the unchanged sources against NeoForge 26.1.2.130 (Gradle 9.2.1,
ModDevGradle 2.0.149, Java 25, the integrations left out): 1,779 errors in 135 of 212 files on
the first compiler pass, which is a lower bound. The waves between the two versions that reach
this mod: `ResourceLocation` became `Identifier`; item, fluid and energy handlers were replaced
by a transactional transfer API (NeoForge 21.9); block entity data moved to
`ValueInput`/`ValueOutput`; gametests are registered as functions and instances, the
annotation is gone (1.21.5); NeoForge's block state and item model providers are gone (21.4);
rendering was rewritten in 1.21.5, 1.21.6, 1.21.9, 1.21.11 and 26.1, which reaches every
window, both world renderers and the connected casing model. JEI, Jade, GuideME and spark all
have 26.1.2 builds.

## Getting it played (moved out of the README on 2026-12-12)

The README's section, kept as it stood: it is strategy, not store-page text.

Being good is not the same as being installed, and the things that decide the
second are mostly not code:

- **Publish on CurseForge and Modrinth**, even at 0.1. Kitchen-sink packs pull
  from CurseForge; a mod that is not there does not exist to them.
- **EMI** alongside the JEI and Jade support that already ships. Pack authors
  read a missing recipe viewer as a bug, not a gap.
- **A smaller pack first.** Inclusion in the big kitchen-sink packs follows
  people asking for a mod, and people ask for what they have already played.
- **A showcase clip of the generators**, because novelty is the whole pitch and
  it does not survive a screenshot of a GUI.

An honest read of the pitch itself: the generators are the case — a Spawner
Siphon, an Enchantment Combustor and a Photovore are things the big packs have
no equivalent of, while ore processing is a crowded room the Crusher enters
with a novel mechanic and a lot of competition. The sleeper is the Flux
Crystal: packs are AE2-heavy, and a processing pattern that turns an empty
crystal into a full one is autocraftable energy with no integration code behind
it. Logic Pads are the weakest card competitively — the gaps above are real,
but the room is full — so they mostly have to be fast, obvious and not lag.

## The freeze day (his "6 yes but we need to review everything before that", 2026-12-12)

The freeze is the day the jar goes into his Infinity Legacy II world. That day
`frozen_since=<date>` goes into `gradle.properties`, and from that commit on CI's step "Frozen
lists only grow" refuses any deleted line of `frozen-ids.txt` (871 lines on 2026-12-12: every id,
every block state value, every config key with its type) or `frozen-save-keys.txt` (199: every
`KEY_` value, codec field name and `SavedData` name). How each list is checked:
`knowledge/frozen-ids.md`.

Free after the freeze: every name a player reads (the lang files), textures and models, recipes,
balance numbers and config defaults (a new default reaches only a config file not yet written,
`knowledge/stale-server-config.md`), the guide pages, and new ids (a line added is fine).

The review before it:

- The code, 2026-12-12: four reviewers, one a subsystem, about thirty findings, each fixed with
  its test seen red (`knowledge/review-2026-12-12.md`); then the speed swap mid-operation, the
  charged crystal in a recipe and the hatch recipes that dropped the fluid.
- The README against the code: thirty findings, applied the same day.
- The ids against their English names: 141 items, 14 whose id words differ from the name. Eleven
  are `x_block` named "Block of X", which is the game's own order (`iron_block` is "Block of
  Iron"). The three `aluminum_*` are named "Aluminium" (the block is among the eleven too): the id
  follows the spelling of the `c:` tags.
  One is `geothermal_tap`, named "Geothermal Fissure Tap" because the name grew after the id.
  The id stays unless he says otherwise; a player sees it only in commands and F3.
- His, and none of them frozen, so none of them holds the freeze: the `[balance]` table, the
  textures, the "In game, not yet seen" list in `TODO.md`.

On the day: back up the world (as before every jar), set `frozen_since`, then commit and push.
The CI step then prints "frozen since <date>" instead of its NOT ACTIVE warning.

His picks of 2026-12-13 (four questions, his options as he picked them):

- The client: "Dev client, then jar". `runClient -Pcompat` for the "In game, not yet seen"
  list first, then the jar into his Infinity Legacy II world, backed up, for the 2 h session.
- The freeze: "When I start the world". He names the day his world first gets the jar, and
  `frozen_since` is set to it then.
- The textures: "Claude polishes first". A scripted pass over the weakest mockups, sent as
  candidate sheets for him to pick from; his redraw of the finals stays.
- The `[balance]` table: "Read it later". He was sent the table (every machine bare and fitted)
  and names the numbers to move in his own time.

## His picks of 2026-12-20, late (seven questions, his options as he picked them)

Asked after his "everything else in TODO done? release polisshed?" and "then do it maybe?".

- **Priority**: "Priority first (Recommended)". The option read: "Under every spread the
  highest priority is served first: Round robin and Random take turns among those receivers,
  Even split shares among them. A lower priority gets something only once every receiver
  above it is full (an overflow chest works under any spread)."
- **A label's filter on a pad that could not get one**: "Remember + count (Recommended)".
  The option read: "The network remembers which pads still lack the filter. The existing
  banner ('3 pads: no filter') counts them until each has one; a blank Filter put into such a
  pad by hand becomes the label's filter. The pad keeps moving everything meanwhile, as
  today, and never wipes the label's filter."
- **The jar for his first day**: "Tonight's jar if green". The option read: "Start on the
  second jar, provided its build and its three test runs (default, bare, among the pack's
  mods) are green by morning. It has not been through a whole-pack server run." The jar of
  2026-12-20 (main 2a2be38) stays beside it as the fallback.
- **The freeze**: "Freeze from 2026-12-21 (Recommended)". `frozen_since=2026-12-21`; the pack
  is FTB Continuum 2 now, not Infinity Legacy II as "The freeze day" above still says.
- **Languages**: first "what does mekansim ship?" (Mekanism in his pack ships 79 language
  files, AE2 18, JEI 32, read off the jars' file lists), then "English + German". The option
  read: "I write de_de tonight (about 700 lines), every window line fitted by the text tests.
  You would have to read it for tone, and every later text change needs both." The German
  words are the agent's, his to change.
- **The jar's name**: "actualgenerators-1.21.1-0.1.0.jar (Recommended)".
- **The one-line description**: "A (Recommended)": "Novel generators, multiblock machines
  and wireless Logic Pads for items, fluids and energy."

## His picks of 2026-12-21 (two questions, his options as he picked them)

- **Numbers in German text**: "German way: 1.000". The option read: "German text groups with
  a dot and uses a decimal comma. A code change in how every number is written, with its own
  tests; not in today's jar." The question showed "1.000 FE" and "8,4 MFE/t". The jar of
  2026-12-21 still writes "1,000 FE" in German; built 2026-12-23. My calls in it, his to
  change: a number typed in a German game is read the German way too ("1.500" is fifteen
  hundred), and a mark that cannot stand between thousands is a decimal in both languages
  ("1.5M", "1,5M"); coordinates ("-1204 64 2310"), the sides of a box ("5×7×5"), the number
  in a network's suggested name and what a box for typing opens with ("1500000", so that a digit
  can be put in anywhere) have no marks; the FE bar in Jade is written by Jade, in its own way.
- **Pressing Build while another player's build runs, after a wait**: it says "It is being built
  already" ("Daran wird schon gebaut"), and to somebody who has walked off by then "Too far away
  to build" ("Zum Bauen zu weit weg"). The words are the agent's (2026-12-24), his to change.
- **The logo for the mods list**: "A: Tesla Array block". The first sheet drew its two blocks
  flat ("why are they so squashed?"); he picked from the redrawn one. Built the same day:
  `actualgenerators.png` at the jar's root, `logoBlur=false`.

## The store pages (drafts, 2026-12-12)

Drafts only. The upload, the accounts and the go are his (his "public release github modrinth,
curseforge"). The field limits below are from memory and were not checked against either site.

- **Name**: Actual Generators. **Version**: 0.1.0, NeoForge, Minecraft 1.21.1, loader range
  `[21.1.236,)` (Infinity Legacy II's NeoForge, the one it is built and tested on since
  2026-12-12; `knowledge/integrations.md`). **Licence**: LGPL-3.0-or-later. **Source and issues**: the GitHub repository.
- **Side**: client and server, both required. **Dependencies**: none required; JEI, Jade and
  GuideME are optional.
- **Release channel**: beta, as the default for him to overrule, because the textures are
  placeholders and the CHANGELOG says so.
- **Short summary** (one line, under 50 characters): "Novel generators, machines and wireless
  logistics".
- **Long summary** (under 256 characters): "Nine generators nobody has built before (a Spawner
  Siphon, a Photovore, a Tesla Array that seeds its own storm), a steel-to-polymer machine loop
  and Logic Pads: wireless pads that carry items, fluids, energy and redstone."
- **Categories**: technology, transportation and storage, plus worldgen for the ores.
- **Description**: the README from the top through "Integrations", without "Downloads",
  "Development" and "License". The README is checked against the code (2026-12-12), so the page
  says only what the mod does.
- **Changelog**: `CHANGELOG.md`, the 0.1.0 section.
- **Gallery**: his, after the textures are redrawn (his "we will fininalize / upgrade the
  textures before release"); the video is his too.
