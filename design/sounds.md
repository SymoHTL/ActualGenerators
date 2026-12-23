# Sounds (2026-12-22)

Symo, 2026-12-22: "omg i just thought of it, do we have any sounds?"

No. There is no sound file and no registered sound of ours, and every machine works without a noise.
What is heard is the game's own: the click in a window, blocks placed and broken (the autobuild's
too), an upgrade or a tier fitted, a Filter taking a block's contents, Corium's burn, the Tesla
Array's thunder and rain. That was 2026-12-22; built on 2026-12-23 (section 4), most of it made again the same day (sections 5 and 6). His first answer the same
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

## 5. His review of the fifteen, and the second round (2026-12-23)

Verbatim: "audio review: A multiblock forms (picked) is way too long, it needs to be like a single sound, Resonance
Crusher (picked; another material, another note) needs to be way quiter its annoying as hell, maybe a lower octave or
what its called, Electric Blast Furnace (picked) is good, Crude Blast Furnace, Annihilation Furnace, Geothermal Fissure
Tap (new) they each need a sound, the sound provided works for none of them, Drilling Rig (new) that are no drilling
sounds, Drilling Rig, another pipe goes down (new) good but too long, Particle Collider's beam (picked; higher the faster
it is) good, Particle Collider, a collision (picked) bad very bad, Tesla Array (picked; deeper the larger) no pew pew,
maybe only the crackling of electricity and a bit of ambiance laboratory, Refinery, Chemical Reactor (new) too high
pitched, ambiance too loud, Growth Chamber (new) full redo, very bad, Growth Chamber, shaken (new) too high pitched, Every
other machine, quiet (new) i suppose, that in quiter could be our ambiance for like non laboratory machines, A pad or an
injector linked (picked) too long too high pitched, Unlinked (picked) too long too high pitched, also the pad sounds make
me thing of usb connection which is not good"

| Row | What became of it |
|---|---|
| A multiblock forms | one heavy clamp, 0.65 s (it was 2.2) |
| Resonance Crusher | an octave lower, begun softly, at a third of the volume |
| Electric Blast Furnace, the collider's beam | unchanged |
| Crude Blast Furnace | a coal fire, fed twice by the bellows, the coal cracks |
| Annihilation Furnace | its own sound: a deep roar, the melt turning over |
| Geothermal Fissure Tap | its own sound: steam that rushes and falls off over a rumble |
| Drilling Rig | a bit on rock: eleven teeth a second and the grind, the motor behind |
| Another pipe | the same clank, half as long |
| A collision | one blow, a crack and the hall |
| Tesla Array | arcs and snaps at no beat, nothing that falls; a quiet transformer |
| Refinery, Chemical Reactor | bubbles an octave and more lower, the murmur at a third |
| Growth Chamber | two low tones in thick steel, a simmer |
| Growth Chamber, shaken | ice in place of glass, two octaves lower |
| Every other machine | the same hum at half the volume; the same hum lies far behind the four workshop machines |
| Linked, unlinked | one dull knock, 0.24 s, the second lower |

A second idea (B) for eleven of the rows was only on the page. His ears decided A or B a row (section 6). The volumes and what each is made of are the agent's.

## 6. His ears on the second page, and the third round (2026-12-23)

Verbatim: "A multiblock forms A / A multiblock forms ok / Crude Blast Furnace B / Annihilation Furnace B / Geothermal
Fissure Tap the waves are too often in both / Drilling Rig wtf is that we are no jamaican band / Drilling Rig, another
pipe goes down good / Particle Collider's beam (higher the faster it is) ok / Particle Collider, a collision B / Tesla
Array (deeper the larger) A / Refinery, Chemical Reactor space out the beeps/boops waaaaay further / Growth Chamber B but
space it out waaay further / Growth Chamber, shaken still to high / Every other machine, quiet ok i think / A pad or an
injector linked A / Unlinked A"

The second "A multiblock forms ok" stood where the Resonance Crusher is on the page, and is read as his yes to it.

| Row | What became of it |
|---|---|
| Crude Blast Furnace, Annihilation Furnace, a collision | his B, as he heard it |
| Growth Chamber | his B, a note every five to eight seconds (it was one a second), 24 s round |
| Refinery, Chemical Reactor | a bubble or two every four to six seconds (it was seven a second), 20 s round |
| Geothermal Fissure Tap | A: an even hiss that rises once in twenty seconds. B: no rise at all |
| Drilling Rig | nothing in it is struck any more. A: a long grind and the motor. B: the motor, sagging under load |
| Growth Chamber, shaken | A: thick ice, more than an octave lower. B: one dull thud with a split in it |

The third page had only these open rows. His answer the same day, verbatim: "Geothermal Fissure Tap A / Drilling Rig A /
Refinery, Chemical Reactor A / Growth Chamber A / Growth Chamber, shaken A". A is the clip in the mod for each, so every
clip has his yes now. None of them has been heard in the game.
