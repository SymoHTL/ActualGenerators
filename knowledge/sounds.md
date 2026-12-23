# Sounds

LIVING: when the code changes, this file changes in the same commit. His ask, the samples and his picks are in
`design/sounds.md`; the rules are in `.claude/rules/machines.md`, "Sounds".

## How a machine is heard

- **The beat.** While a machine works, `MachineBlockEntity.serverTick` plays its `workSound()` once every 40 ticks
  (`WorkSound.BEAT_TICKS`), with `Level.playSound`: the game sends it to the players within sixteen blocks and to nobody
  else. Nothing is sent when a machine starts or stops, and a machine that works every other tick still beats every two
  seconds. `nextBeat` is not saved.
- **The loop.** `client/MachineSounds` catches our round sounds in `PlayLevelSoundEvent.AtPosition`, cancels them and
  notes the machine (`HeardMachines.beat`). Twice a second it asks `HeardMachines.loud` which machines to play: within
  18 blocks, heard in the last 55 ticks, still standing, the two nearest of each sound. Each is one looping instance that
  glides to the volume and the pitch last said and fades when it is no longer said. Forty crushers are two crushers loud.
- **The strike.** Something that happened in the work (`MachineBlockEntity.strike`): a rig's pipe, a chamber's crack, a
  collision. At most one a second and machine, however fast it works. A multiblock's clank is played where the
  controller's `FORMED` flips to true, so a structure loaded with its chunk is silent.
- **The tool.** `LinkSound.answer` compares the network before and after a press at a pad or an injector, in every window
  that joins or leaves; a press that changed nothing is silent. Pasting a card and breaking a pad are silent too.
- **How loud.** Everything is on the game's Blocks slider; `sounds.machineVolume` in `config/actualgenerators-client.toml`
  (0 to 100) takes the machines down or off, not the tool's knock.

| Sound | Who | Pitch |
|---|---|---|
| `crusher.work` | Resonance Crusher | the frequency of the material |
| `electric_furnace.work` | Electric Blast Furnace | |
| `furnace.breath` | Crude Blast Furnace | |
| `annihilation.roar` | Annihilation Furnace | |
| `tap.steam` | Geothermal Tap | |
| `plant.bubble` | Refinery, Chemical Reactor | |
| `chamber.work`, `chamber.crack` | Growth Chamber | |
| `rig.work`, `rig.clank` | Drilling Rig | |
| `collider.beam`, `collider.strike` | Particle Collider | how far the beam has climbed, two octaves |
| `tesla.work` | Tesla Array | lower the larger it is |
| `machine.hum` | every other machine that works | |
| `multiblock.forms`, `tool.link`, `tool.unlink` | | |

## The clips

`art/sounds/generate_sounds.py` works out all seventeen as numbers and encodes them (ffmpeg): mono, so the game can place
them, and the round ones with their end laid over their start so the loop has no click. `--check` measures the committed
files (length, channels, loudness, the seam against the rest of the clip), `--selftest` proves each check red, `--page
<file>` writes a page with a player for each.

What his reviews taught (2026-12-23; `design/sounds.md` sections 5 and 6): a clip judged at full loudness on a page is not
the clip in the game, so a page plays each at its volume (`generate_sound_page.py`, which refuses to write when a
volume differs from the code's); a tone that runs all day stays under 400 Hz or it is "annoying as hell"; two notes up
and two down are what a computer says when a stick is plugged in. A struck note that comes back many times a second is a steel
drum, whatever it is meant to be. In a loop one hears all day an event comes every five seconds or more, so such a loop is
twenty seconds long (some 170 KB as a file, 1.8 MB unpacked in the client's memory).

## Cost

Server: one small packet every two seconds for a working machine with a player near it. Client: twice a second a sort of
the working machines within 18 blocks; nothing per frame, no walk over the world.

## What the tests found (2026-12-23)

- The collider's pitch followed its beam in whole TeV, so the smallest ring stood on one note for thirty seconds and
  jumped twice. It follows the climb itself now (`SoundTests.aRingClimbsInPitchAndStrikesWhenItsBatchIsThrough`).
- A rig in a gametest reaches bedrock after five blocks: the floor is five blocks above the bottom of the world.
