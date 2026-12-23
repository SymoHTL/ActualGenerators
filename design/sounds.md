# Sounds (2026-12-22)

Symo, 2026-12-22: "omg i just thought of it, do we have any sounds?"

No. There is no sound file and no registered sound of ours, and every machine works without a noise.
What is heard is the game's own: the click in a window, blocks placed and broken (the autobuild's
too), an upgrade or a tier fitted, a Filter taking a block's contents, Corium's burn, the Tesla
Array's thunder and rain. That was 2026-12-22; built on 2026-12-23 (section 4). His first answer the same
day: "Mixed, I'll say which", a style a row; the rows are section 3.

## 1. What there is to pick

`art/sounds/generate_sound_candidates.py` works out twelve samples, six moments in two styles, and
writes one page with a player for each. Every sample is made by the script, as the textures are:
nothing is recorded, nothing comes from another mod.

| Moment | When it is heard |
|---|---|
| A multiblock forms | once, with the last block |
| The Resonance Crusher | while it works. Its ring is the frequency of the material, so another ore is another note |
| The Electric Blast Furnace | low, while it works |
| The Particle Collider | the note is the speed of its beam, a strike is a collision |
| The Tesla Array | deeper the larger it is |
| The Linking Tool | two notes up for linking, the same two down for unlinking |

- **Workshop**: metal, weight, noise.
- **Laboratory**: soft tones, glass, air.

## 2. Taken unless he says otherwise

- The other machines get theirs in the style he picks: the furnaces and the tap a low breath, the
  plants a bubbling, the Growth Chamber glass and a crack when it is shaken, the Drilling Rig a clank
  at every pipe, the one-block machines something quiet.
- Pads make no sound at all: a base has hundreds.
- Everything goes over the game's Blocks slider, has a subtitle in both languages, and a key in the
  client config takes the machines' sounds off or down.
- A machine that starts or stops still tells no client (`.claude/rules/machines.md`): a working machine sends one sound
  every two seconds to the players within sixteen blocks, and the client plays the nearest few only.
  That is one small packet a machine every two seconds, and nothing for a machine nobody is near.
- They do not go into FTB Continuum 2, which gets fixes only.

## 3. His picks (2026-12-22, through the question tool)

Asked which rows are Laboratory, he ticked five of the six; the one left is Workshop.

| Moment | Style |
|---|---|
| A multiblock forms | Laboratory |
| The Resonance Crusher | Laboratory |
| The Electric Blast Furnace | Workshop |
| The Particle Collider | Laboratory |
| The Tesla Array | Laboratory |
| The Linking Tool | Laboratory |

The machines without a sample follow the row they are nearest to: the Crude Blast Furnace, the
Annihilation Furnace, the Geothermal Tap and the Drilling Rig the Electric Blast Furnace's, the rest
the Resonance Crusher's. That split is not his, and his to change.

## 4. Built (2026-12-23)

Fifteen clips made by `art/sounds/generate_sounds.py`; how they are played is `knowledge/sounds.md`. Heard in no game
yet. The agent's calls, his to change: every volume, pitch and subtitle; one shared breath for the Crude Blast Furnace,
the Annihilation Furnace and the Geothermal Tap, one bubbling for the Refinery and the Chemical Reactor, one quiet hum for
every one-block machine but the crusher; the hatches, the Surge Bank and the Energy Injector silent, since they only hold
what passes; the two nearest machines of a kind are played, the rest not; pasting a Config Card and breaking a pad make
no sound of ours; the volume is a line in the client config and not a screen.
