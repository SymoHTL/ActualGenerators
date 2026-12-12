# The frozen ids: what a world keeps of the mod by name

A saved chunk names every block in it and the value of every state property; a saved stack
names its item and its data components; a block entity, a fluid and a menu are found by id.
When an id is gone the game does not complain: the block turns to air, the stack vanishes,
the state falls back to its default. Symo's terms for the first release (2026-12-08): ids and
save formats freeze from the day the pack world is made.

`frozen-ids.txt` in the project root lists, one line each, every id of ours in every registry
`BuiltInRegistries.REGISTRY` holds (NeoForge's fluid types and attachment types are in it too)
as `<registry> <id>`, and every value of every state property of our blocks as
`state <block> <property>=<value>`. 734 lines on 2026-12-12: 92 blocks, 141 items, 19 block
entity types, 24 menus, 10 fluids and 5 fluid types, 7 data components, 4 recipe types and 5
serializers, a creative tab, 426 state values.

Gate: `FrozenIdTests.everyIdAWorldKeepsIsInTheFrozenListAndStillRegistered`, on every gametest
run (plain, `-Pbare`, `-Pcompat`, CI). Red both ways: a line that is no longer registered, and a
registered id with no line, so a new id goes into the list in the commit that adds it and a
removed one is a deleted line someone has to look at. `./gradlew runGameTestServer -Pwriteids`
writes the list from what is registered; that run fails on purpose, since it checked nothing.
Seen red on 2026-12-12 with `steel_ingot` deleted from the list and a `field_projector` item
added to it: both named in one message.

Not covered, each a way to lose a world that the list does not see:

- deleting a line together with its id: the test is green. A CI step that fails when the diff
  against main deletes a line would be the gate, once the freeze day has come.
- the keys a block entity writes into its save and the names of `SavedData` files (the pad
  networks, the heat pockets): a renamed key loads as empty.
- datapack registries (worldgen features, biome modifiers): a missing one costs new chunks
  their ores, not what is already built.
