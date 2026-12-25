# Rules that no longer hold

One line a rule: what it said, when it went, on whose word, what holds now. The rule files
(`.claude/rules/`) say only what holds today, so an old comment, commit or memory that quotes one of
these is out of date. The stories are in the files named. The full text of the rules as one file, with
every quote and date, is in git: `git show 9a6a264:CLAUDE.md`.

| Retired | What it said | What holds now |
|---|---|---|
| 2026-12-15 | "an Energy Injector pays every pass", energy included, with a permille toll | moving energy is free (his "it shouldnt cost energy to move energy"); `design/energy-tiers.md` |
| 2026-12-16 | the Machine Frame, "the frame is eight steel in a ring" | one Machine Casing; `crude-blast-furnace.md` |
| 2026-12-16 | one redstone mode for all a link does (save key `Redstone`) | In, Out and Push each have their own; `logic-pads.md` |
| 2026-12-16 | the spread as a setting of the network's channel (`ChannelSettings`) | the spread is the sending pad's own (his "yes spread per Pad"); `logic-pads.md` |
| 2026-12-16 | a label carries upgrades too (his earlier "this should also apply to all upgrades") | a label carries settings and filters, never an upgrade (his "remove this feature"); `logic-pads.md` |
| 2026-12-16 | a pad's look capped at four slices with a white pupil (pick 3c) | up to sixteen channels share the ring; `pad-look.md` |
| 2026-12-17 | a fourth redstone mode, "Off" | three modes (his pick "Three, no Off"); a save that holds it reads as Ignored |
| 2026-12-18 | "Flux Crystals are ONE item" | several items of one class; `design/battery-chemistries.md` |
| 2026-12-19 | the FE/t of a window is the mean of the last twenty ticks | what happened on that tick; the Energy Injector alone keeps the mean; `energy-and-balance.md` |
| 2026-12-19 | "a pad hears redstone into its own block AND into the block it is on" (`padHosts`) | its own block only; that rule was the agent's misreading; `logic-pads.md` |
| 2026-12-19 | Out starts at "Needs no signal" | Out starts at Needs a signal; `logic-pads.md` |
| 2026-12-19 | "a receiver's Amount is counted over the send" (`intakeLeft`, `intakeSend`) | only Out is held to an Amount and a Delay; `logic-pads.md` |
| 2026-12-19 | Corium spares a dropped item | it burns one as lava does; `corium-and-geothermal-tap.md` |
| 2026-12-20 | "a pass that moved nothing backs off", the whole network asleep for forty ticks | each sender lies quiet for itself; `logic-pads.md`, `showroom.md` |
| 2026-12-20 | priority counts under Nearest first only | priority decides before the spread, under every spread; `logic-pads.md` |
| 2026-12-21 | "nothing is frozen yet" (his, of 2026-12-15) | ids, config keys and save keys are only added; `frozen-ids.md` |
| 2026-12-22 | a new item gets its line in one of the FTB Continuum 2 era lists | that pack gets fixes only; the line goes into `not-in-this-pack.txt` |
| 2026-12-24 | a pattern over many single blocks lies one item a block, waits until all of them are empty, and needs Keep 1 only for a recipe of one item | the pad's Keep says how much, AE2 says when (his "our pads dont decide that"); `logic-pads.md` |
| 2026-12-23 | Push starts at "Needs no signal" | Push starts at Ignored (his "passthough sshould be on ignore redstone default not no signal"); a placed pad keeps what it has; `logic-pads.md` |
| 2026-12-23 | an even split leaves a full receiver's share for the next send | the others get it in the same send (`Turns`); `logic-pads.md` |
| 2026-12-23 | Reactor Glass is not see-through (his call 3 of 2026-12-09, "yes solid") | it is (his "reactor glass should also be see through"); `refinery-and-reactor.md` |
| 2026-12-23 | the tap's controller stands in the cap, the chamber's and the collider's one block above the floor | every controller but the tap's (2026-12-24, below) sits in the lowest course, in the middle of the front; `multiblocks.md` |
| 2026-12-23 | a part of a pattern is never split over two routes | never over two machines; over the doors of one it is; `logic-pads.md` |
| 2026-12-23 | the rules, their stories and the list of standing gates in one CLAUDE.md of 165,000 bytes, loaded into every session (he asked for it to shrink) | a short CLAUDE.md, `.claude/rules/` loaded with the files they cover, stories here; gate `checkTheInstructionFilesStayTrue` |
| 2026-12-24 | FTB Continuum 2 gets fixes only, from the branch `continuum/fixes`; a new item of ours gets a line in its `not-in-this-pack.txt`; the files for that pack are held against the mod by three build checks | nothing is made for that pack any more (his "dont worry about continuum anymore we stopped playing", and "Remove them" to the question whether its rules, files and checks go). The rule file, `pack/continuum-2/` and the checks `checkThePackScriptGivesEveryItemOneEra`, `checkThePackGatesFitTheMod` and `checkThePacksUnifierHasEveryMaterialOfOurs` are in git: `git show 32338e0:.claude/rules/continuum-2.md`; the last jar's branch stays |
| 2026-12-24 | the Crystal Charger works at an even pace when it is fed in jumps (built 2026-12-23) | it works at the rate its buffer pays for, as before (his "thats not a fix, and actually it doesnt need a fix, if it only gets energy every other tick that isnt my problem, it is displaying correctly"); `energy-and-balance.md` |
| 2026-12-24 | the Geothermal Fissure Tap's controller sits in the lowest course too, in the front edge of its plate | it sits in the middle of a side of the cap (his "i think the tap has to be the one exclusion since it would otherwisse always be in its own way when resizing"); `corium-and-geothermal-tap.md` |
| 2026-12-24 | an altar takes a pattern laid out over its blocks when it is Draconic Evolution's, known by name, or has a Keep on every pad | any mod's does, told by the blocks themselves (his "it has to work for everything not just this one thing i tested with"); `logic-pads.md` |
| 2026-12-24 | an arc never strikes a player, whatever its button says, and its kill is the placer's | two more modes strike players, and a kill is a player's and nobody's (his "they should count as player kills but not the players kills, it also needs targeting modes for everything, and just players"); `world-machines.md` |
| 2026-12-25 | the network overview is read-only and rides the opening packet | it shows live rates and opens a pad's own window (his "Overview add stuff if it doesnt degrade performance"); the pads come over in parts and the rates once a second; `pads-overview.md` |

Two things the old file said that were already untrue when it was split: a "Crystal Resonator" among the
generators (never built), and a v0.1 target of "2-3 early generators" (nine are built).
