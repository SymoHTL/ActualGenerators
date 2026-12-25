# The network overview

Built anew 2026-12-25 to his "Overview add stuff if it doesnt degrade performance" (`design/pads-many-machines.md`,
section 3). Rules and gates: `.claude/rules/pad-networks.md`. Tests: `PadOverviewTests`, and
`PadWindowTests.everyLineOfTheOverviewFits` for its words.

## The map

| Class | Does |
|---|---|
| `NetworkTraffic` | what arrived, a second at a time, by channel, kind and thing; exists only while a window asks for it |
| `LinkNetworkManager.watch` | the asking: an open overview does it every tick, two seconds after the last time the counts are dropped |
| `NetworkOverview` | the header the opening packet carries, and one `Pad` or `Injector` |
| `NetworkOverviewMenu` | the server's side works out what to tell; the client's keeps the pads and the two minutes of the chart |
| `OverviewPadsPayload`, `OverviewLivePayload` | the pads that changed; the rates, once a second |
| `LogicPadMenu.Afar`, `AfarPadPayload` | a pad's own window opened from its row, and the pad as it is now |

## Three tabs

- **Live**: a kind (items, fluids, chemicals, energy), a channel or all of them; the rate a tick over the last ten seconds, a
  chart with a column a second, the channels with their rates and their senders and receivers, and the busiest things with a
  rate each.
- **Pads**: a picture of the block, its place or label, what it does and what is wrong with it ("System off" for one on an
  ME or RS system without power or a channel); a search; a click flashes the block in the world, the button at the end opens the
  pad's window.
- **Injectors**: what each holds and what it pays a tick.

## Why it is the way it is

- **Nobody looking costs one null check a send.** The counts hang on the network and not on a player, so two people looking
  count once. Nothing of it is saved.
- **Counted where it arrives.** Each mover in `LinkTransfer`, each push in `PadFace` and the whole pattern in `WholePush` writes
  down what went in, after it went in. The simulated half of a push writes nothing; AE2 and most tubes ask twice.
- **The chart is the window's own.** The server keeps ten seconds, for the busiest things. A window opened now starts with an
  empty chart and says "Counting from now".
- **The rate is the middle of ten seconds.** A pad sends every so many ticks, up to a hundred and more apart with a Delay; a
  rate of the last second alone goes on and off with it. The chart's columns show each second as it was.
- **A thing past the 512th in one second has no name** but is in the total: a chest of a thousand enchanted books would be a
  thousand entries a second.
- **The pads go over 128 a tick, and then only what changed**, looked at every fifth tick. A pad keeps its place in the list for as
  long as the window is open, so a click means the row it was made on; one that is gone leaves its place empty.
- **A pad's window from afar is drawn from a stand-in.** The viewer's client may not have the pad's chunk. The opening packet
  carries the pad, and after a change the window is told again. It stays open while the viewer stands by the block the overview was
  opened at, the pad is loaded and on that network, and they may use both.
- **Its network line leads back to the overview** and not to the picker: the picker would be the far pad's.

- **A look at a pad must not load the chunk beside it.** A pad's chunk can be the last one loaded, with its machine, its signal or its
  comparator's block in the next. Asking a level for a block there loads the chunk, on the server thread, for every such pad and
  every look. The row shows the block the pad saw last, and a signal is read from loaded blocks only.

## Measured

[perf] row of `anOpenOverviewCostsLittle`: over fourteen runs a send of up to 64 items takes 1.3 to 2.4 us, and up to
0.8 us more while an overview is open (in some of them nothing that could be measured); the overview's look at 202 pads takes 0.05 to
0.11 ms, every ten ticks.

## Seen red

Every test but the [perf] row (which only writes its numbers down), with its own message: "System off" turned round and
swapped with "Paused" on the wire, the row, the comparator and the signal each loading the chunk beside, the counts never dropped, a channel off by one, one too many of a fluid, a chemical and FE, a
simulated push counted, a pushed thing counted twice, a pattern's fluid not counted, every pad told again at every look, a pad that
left kept in the window, labels unsorted, a second told twice drawn twice, the claim not asked, a click answered a
second late, the network's members not asked, a pad off the network left open, seconds past the tenth kept, a window from afar not told
of a change. Not gated: that a pad in another dimension does not open (the test world is one dimension).
