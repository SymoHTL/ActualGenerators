# One pad on many machines: the Config Card's box

Built 2026-12-24 to his words and picks in `design/pads-many-machines.md`, section 1. Rules and gates:
`.claude/rules/pad-networks.md`, "One pad on many machines". Tests: `PadAreaTests`.

## The map

| Class | Does |
|---|---|
| `PadArea` | the corners on the card (component `pad_area`): one, or two and with them a box of one dimension |
| `ConfigCardItem` | the clicks: first corner, last corner, open again inside the box, let go outside it |
| `PadSites` | the box read once: kinds of block with something to move, and for a kind and a side the free, taken, blocked and unloaded spots |
| `PadSurvey` | what a press would do: how many, what it takes, what there is, how many end up out of reach |
| `PadSupply` | what is paid with and where things go back to: inventory, then the network's ME or RS system, then the floor |
| `PadRun` | one press on Place or Take Off: sixteen pads a tick, one run a player, a tally of every refusal |
| `PadAreaMenu`, `PadAreaWindowText`, `PadAreaScreen` | the window; the server works a `State` out and sends it, the client looks nothing up |

`PadSnapshot` tells what a pad takes (`Parts`) and sets one up out of a `PadSupply`; a card used on one pad, a flood and a
run all go through it.

## Why it is the way it is

- **Counting and doing are two looks at the world.** The window counts from the box as it was read; the run looks at every spot
  once more before it does anything there, and Place reads the box again when it is pressed. A machine broken in between is
  passed over and counted.
- **A refused place must not drop.** `AsPlayer` places the block, posts the event and takes the block back when a claim
  says no. Taking it back ran the block's own removal, which dropped a pad nobody had paid. The undo runs with
  `restoringBlockSnapshots` set, as the game's own undo does. Test: `aClaimIsAskedForEverySpotAndNothingIsMinted`.
- **Whole pads only, and paid is what was taken.** What the next pad takes is asked for as a whole before the block is placed: a pad
  without its filter would move everything. Once the block stands, all of it is taken in one go (`PadSupply.paying`), and the pad is
  set up out of that and nothing else. If something is missing after all, the pad comes off again and the run ends with "Not
  enough". Until 2026-12-25 the run went by what the system HELD: a Refined Storage disk on "Insert only" counts there and gives
  nothing, and pads and filters came out of it for nothing.
- **The first system that is on pays.** Of two systems on one network the first was taken, on or off.
- **The limit holds for a finished box too.** A box on a card can be from before the config got smaller, or from another server.
- **A pad with too much in its filters is not copied.** The card is an item everybody around is sent, and a client throws itself out at
  a tag of 2 MiB. The most that goes on (1.5 MiB as the game counts it) is nine full filters of names of 64 letters, about 250 kB on
  the wire; the tenth is refused, and the card keeps what it had. Export says the same.
- **A Filter somebody has set is never taken** as payment: only a blank one is (`PadSupply.pays`). Same for the ones in a
  storage system.
- **The network is told once a second while a run goes on.** Each join moves the network's middle and with it which pads are in
  reach; told a pad at a time that is 2,048 x 2,048 looks. `LinkNetworkManager.quietly` holds it back, and the run settles
  it every twentieth tick and at its end.
- **Take Off gives back in the order Place pays**, the other way round: inventory, system, floor. It takes only pads of the
  card's network off, so a wrong box over somebody else's pads takes nothing.
- **The side cross is seen from where the player stood** when the window opened, and does not turn with them.

## Measured

[perf] row of `aRunOfTwoThousandPadsStaysCheap`, 20 runs, most of them beside other gradle runs: a box of 8,208 blocks opens in 34 to
86 ms the first time and 0.9 to 1.5 ms after that; 2,048 pads are on in 128 ticks at 1.6 to 3.3 ms a tick on average, 11 to 29 ms at
worst and 39 ms in one run. Nothing runs when no run goes on.

## Seen red

Every test of `PadAreaTests` was seen red with its own message under mutations of the four classes
above, among them: the undo without its flag, pads paid on a system's word, what is held counted as what there is, an upgrade
not asked for, the rest not given back, a finished box not held to the limit, a copy of any size, a system taken though it is off, a set Filter accepted as payment, the system not charged, the shared plate of two pads
removed whole, `quietly` switched off (the average went from 1.6 to 18.9 ms a tick). Not gated: the count of blocks in
unloaded chunks (a gametest's box is always loaded).
