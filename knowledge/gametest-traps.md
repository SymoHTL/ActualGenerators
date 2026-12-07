---
name: gametest-traps
description: "Gametests drive the player's click (useItemOn through a mock player), build the rig the way a player does, and share one server whose world and config are wiped per run; each trap cost an evening"
metadata:
  type: project
---

# Gametests: the gesture, the rig, the shared server

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in CLAUDE.md beside their gates; this is the map and the story.

- **Test the gesture, not the method.** `ServerPlayerGameMode.useItemOn` asks the BLOCK first and
  the item second: a block whose `useWithoutItem` opens a window returns `CONSUME` and the item's
  `useOn` never runs, so the only click that reaches an item is a crouch — which is also the
  gesture that means "the other way round". Consequences, all learned the hard way:
  - An item that acts on a block hooks **`onItemUseFirst`**, never `useOn`. `useOn` is unreachable
    on any block of ours, because every one of them opens a window.
  - A gametest that calls `ItemStack.useOn(...)` or a block method directly proves NOTHING about a
    player's click. Drive `player.gameMode.useItemOn(...)` — `LinkPortTests.rightClick` does it,
    and `LinkPortTests.testPlayer` makes a connection-less `ServerPlayer` that survives it
    (`makeMockServerPlayerInLevel` runs the whole join, and Jade's greeting payload kills it). It
    also overrides `openMenu` to set `containerMenu` without a packet, so a click that opens a
    window (the tool's picker, the pad's window) can be followed by `clickMenuButton` calls.
  - This shipped a linking tool that could only ever UNLINK, past 124 green tests.
- **Build the rig the way a player builds it.** A gametest that calls `setBlock` and the manager
  proves the arithmetic and nothing else; `aPlayerCanBuildAWorkingLinkWithNothingButTheItems`
  places the pads by clicking barrels with the port item, puts them on a network through the
  tool's picker and sets the channel up with the pad window's own buttons, and it is the one that
  catches "doesn't work". Two facts it cost an evening to learn: the `platform`
  template's floor lands on helper-relative **y=1**, so a placed rig stands a layer above where the
  `setBlock` tests write; and placing a block against anything with a right-click action (a barrel,
  any machine) is a **crouch**, because the block's own window wins otherwise.
  Gametests all run on ONE server at once, so `LinkNetworkManager` is shared: never assert a
  global count or an empty list, search for your own network by id or a name only your test uses.
  The gametest server has its own game directory (`run/gametest`) and its world is deleted before
  every run (`build.gradle`): the structures are never cleared at the end, so a kept world carried
  every earlier run's networks into the next one and "the network is not there before it is made"
  failed on the second run and never the first. Its server config (`run/gametest/config`) is
  wiped with it: NeoForge keeps a config value once written, so a changed default in
  `ServerConfig` was not what the tests saw until the file went (the tap rated 120 a plate
  after its default became 20). **A test that moves a config value moves it for every test
  running beside it**: the array's balance row once set the altitude heights for the length of
  its reading and the seeding test, running at the same time, found its buffer refilled and
  failed one run in three. Read the number, never set it.
