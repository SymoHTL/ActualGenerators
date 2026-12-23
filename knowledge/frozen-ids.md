# The frozen ids: what a world keeps of the mod by name

A saved chunk names every block in it and the value of every state property; a saved stack
names its item and its data components; a block entity, a fluid and a menu are found by id.
When an id is gone the game does not complain: the block turns to air, the stack vanishes,
the state falls back to its default. Symo's terms for the first release (2026-12-08): ids and
save formats freeze from the day the pack world is made.

`frozen-ids.txt` in the project root lists, one line each, every id of ours in every registry
`BuiltInRegistries.REGISTRY` holds (NeoForge's fluid types and attachment types are in it too)
as `<registry> <id>`, and every value of every state property of our blocks as
`state <block> <property>=<value>`. 737 lines on 2026-12-12: 92 blocks, 141 items, 19 block
entity types, 24 menus, 10 fluids and 5 fluid types, 8 data components, 4 recipe types and 7
serializers (the two hatch recipes' that evening), a creative tab, 426 state values; 871 with
the config keys below.

Gate: `FrozenIdTests.everyIdAWorldKeepsIsInTheFrozenListAndStillRegistered`, on every gametest
run (plain, `-Pbare`, `-Pcompat`, CI). Red both ways: a line that is no longer registered, and a
registered id with no line, so a new id goes into the list in the commit that adds it and a
removed one is a deleted line someone has to look at. `./gradlew runGameTestServer -Pwriteids`
writes the list from what is registered; that run fails on purpose, since it checked nothing.
Seen red on 2026-12-12 with `steel_ingot` deleted from the list and a `field_projector` item
added to it: both named in one message.

## The save keys (2026-12-12)

`frozen-save-keys.txt` lists what a world keeps by name INSIDE a save: every `KEY_` constant of
production code as `key <class> <value>` (162 on 2026-12-12), every codec field name as
`field <class> <name>` (32: the filter's and the config card's data components, and the three
recipe types a datapack writes), and every `SavedData` file as `saveddata <name>` (the pad
networks, the heat pockets). Gate: `checkSaveKeysAreFrozen` in `./gradlew build`, which reads the
source, not a running game: every save of ours writes and reads its keys through `KEY_`
constants (there was not one literal key in production code on 2026-12-12), and the check makes
that a rule, so a key it cannot see is red too. Jade's providers (`compat/`) send their keys to
the client and are not saved, so they are left out. `./gradlew build -Pwriteids` writes the
list and fails. Seen red on 2026-12-12: `PadFace.KEY_NETWORK_NAME` renamed to `NetName` (both
lines named), and a `putInt("Oops", ...)` beside a `putInt(DEFAULT_NAME, ...)` (both lines
named).

## The config keys (2026-12-12)

A config file that exists is read as it is (`knowledge/stale-server-config.md`): a key the code
dropped stays in the file, and a key defined again under that name reads the old value; a value
of another type is corrected to the default. So `frozen-ids.txt` also lists every key of the
server and the client config with the type of its default, `config <server|client> <path>
<type>` (134 on 2026-12-12: 127 server, 7 client), from `ServerConfig.SPEC` and
`ClientConfig.SPEC` in the same walk. A key no longer used stays defined, its comment saying it
does nothing. Seen red on 2026-12-12 with `machines.speedPerUpgrade` renamed `speedPerUpgradeX`
and `machines.maxSpeedUpgrades` made a long: all four lines named. A new meaning or unit under
the same name and type is not seen (`.claude/rules/saves.md`, HAZARD list).

Not covered, each a way to lose a world that the lists do not see:

- deleting a line together with its id: the test is green. Since 2026-12-12 the CI step
  "Frozen lists only grow" refuses it, once `frozen_since` in `gradle.properties` holds the
  freeze day; until then it says NOT ACTIVE as a warning. It holds 2026-12-21 since the
  commit of that day (Symo's pick of 2026-12-20, "Freeze from 2026-12-21": the jar goes into
  his FTB Continuum 2 world that day), so from that commit on a line is only ever added.
- the TYPE of a save key (an int read back as a long loads as 0), and a data component whose
  codec is a bare value with no field names: frozen by its id only.
- datapack registries (worldgen features, biome modifiers): a missing one costs new chunks
  their ores, not what is already built.
