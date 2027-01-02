"""The mod's sounds, as .ogg files in the jar (knowledge/sounds.md).

    py -3 art/sounds/generate_sounds.py                 writes every clip, then checks what it wrote
    py -3 art/sounds/generate_sounds.py --check         checks the files that are there
    py -3 art/sounds/generate_sounds.py --page <file>   writes one page to listen to them on
    py -3 art/sounds/generate_sounds.py --selftest      proves each check red on a clip made wrong

Needs ffmpeg with libvorbis. Every sample is worked out here with the pieces of
generate_sound_candidates.py, which made the first clips; nothing is taken from a
recording, another mod or the game.

Two sorts of clip. A LOOP is what a working machine sounds like: the client plays it round and round
for as long as it hears that the machine works, so its end has to run into its start. It is worked
out round a circle: a tone has a whole number of waves in the clip, what is struck near the end rings
on at the start, and filters and echoes run three times round with the last round kept. A STRIKE is
heard once and ends in silence. Every clip has one channel: the game places a clip of two channels
nowhere, it plays at full loudness at any distance.
"""
import base64
import math
import os
import random
import struct
import subprocess
import sys
import tempfile
import wave
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

from generate_sound_candidates import PLATE, RATE, TAU, add, band, faded, high, low, noise, room, shaped, silence, sparks, struck, tone

FOLDER = Path(__file__).resolve().parents[2] / "src/main/resources/assets/actualgenerators/sounds"


# ---------------------------------------------------------------- round a circle

def held(seconds, hertz, shape="sine", wobble=0.0, wobble_waves=0):
    """A tone with a whole number of waves in the clip, so that its end runs into its start."""
    many = int(seconds * RATE)
    waves = max(1, round(hertz * seconds))
    out = []
    for index in range(many):
        share = index / many
        part = (waves * share + wobble * hertz * math.sin(TAU * wobble_waves * share)) % 1.0
        out.append({"sine": math.sin(TAU * part), "saw": 2 * part - 1, "square": 1.0 if part < 0.5 else -1.0,
                    "triangle": 4 * abs(part - 0.5) - 1}[shape])
    return out


def hiss(seconds, seed):
    dice = random.Random(seed)
    return [dice.uniform(-1, 1) for _ in range(int(seconds * RATE))]


def wrap(into, what, at=0.0, gain=1.0):
    """What does not fit before the end rings on at the start."""
    start = int(at * RATE)
    for index, value in enumerate(what):
        into[(start + index) % len(into)] += value * gain
    return into


def steady(samples, through):
    """A filter or an echo as it is once it has been round, kept: the third time, or the second of a long clip."""
    return through(samples * (2 if len(samples) >= 8 * RATE else 3))[-len(samples):]


def swell(samples, waves, depth):
    """Louder and softer, a whole number of times in the clip."""
    return [value * (1 - depth / 2 + depth / 2 * math.sin(TAU * waves * index / len(samples))) for index, value in enumerate(samples)]


def gusts(seconds, seed, waves=(1, 2, 3, 5, 7), least=0.3):
    """A level that wanders between least and 1 and ends where it began."""
    dice, many = random.Random(seed), int(seconds * RATE)
    parts = [(wave_count, dice.uniform(0, TAU), 1 / math.sqrt(wave_count)) for wave_count in waves]
    out = [sum(gain * math.sin(TAU * count * index / many + phase) for count, phase, gain in parts) for index in range(many)]
    bottom, top = min(out), max(out)
    return [least + (1 - least) * (value - bottom) / (top - bottom) for value in out]


def times(samples, levels):
    return [value * by for value, by in zip(samples, levels)]


def warm(samples, drive):
    """Pushed into a soft ceiling: a plain tone gets the rough edge of something heavy."""
    return [math.tanh(value * drive) for value in samples]


def crackle(seconds, seed, many, lowest, highest, longest=0.012):
    """Embers: short dry cracks, most of them faint and a few loud, none at a beat."""
    dice, out = random.Random(seed), silence(seconds)
    for _ in range(int(many * seconds)):
        length = dice.uniform(0.004, longest)
        crack = band(noise(length * 4, dice.random(), length, 0.0004), dice.uniform(lowest, highest), 1.2)
        wrap(out, crack, dice.uniform(0, seconds), 0.12 + dice.random() ** 4)
    return out


def bubble(length, pitch, climb):
    """One bubble: a note that climbs a little as it comes up and is gone."""
    return faded(tone(length, lambda t: pitch * (1 + climb * t / length), "sine", length * 0.6), 0.012, length * 0.35)


# ---------------------------------------------------------------- the laboratory

def crusher_work():
    """The ring of the material an octave below the first one, begun softly, with the crunch behind a wall."""
    out = silence(2.4)
    for beat in range(4):
        ring = struck(0.6, 260, ((1, 0.8, 0.26), (1.005, 0.6, 0.26), (2.7, 0.08, 0.1)), beat, 0.0)
        wrap(out, shaped(ring, lambda t: min(1.0, t / 0.045)), beat * 0.6 + 0.12, 0.7)
        wrap(out, low(low(noise(0.34, beat + 3, 0.1, 0.03), 1100), 1400), beat * 0.6 + 0.14, 0.9)
    return steady(out, lambda x: room(x, 1.3, 0.3))


def collider_beam():
    """
    The first chord, an octave lower, and as loud at every moment: whatever swells in it would go at its own beat
    beside the light one sees, out of step with its speed. The game adds the passes, one for each round of that
    light, and plays the clip from half as fast to twice as fast (processing/BeamHum). Nothing over 300 Hz but
    the overtones.
    """
    out = silence(2.4)
    for ratio, gain in ((1, 0.9), (1.5, 0.22), (2, 0.16)):
        wrap(out, held(2.4, 150 * ratio, wobble=0.0006, wobble_waves=12), 0, gain)
    wrap(out, steady(hiss(2.4, 201), lambda x: low(band(x, 520, 1.1), 900)), 0, 0.2)
    return steady(out, lambda x: room(x, 1.9, 0.3))


def swept(seconds, seed, hertz):
    """Air that rushes by: noise through a band that moves, hertz a function of the time."""
    air = noise(seconds, seed)
    return high(low(low(air, hertz), hertz), lambda t: hertz(t) * 0.45)


def gentle(samples, seconds):
    """Begun softly: a rounded hill up to the whole of it and no edge, so that it is a push and never a knock."""
    return shaped(samples, lambda t: 0.5 - 0.5 * math.cos(math.pi * min(1.0, t / seconds)))


def collider_insert():
    """No rush and no knock: a great switch turns over somewhere behind a wall, and the current through the magnets swells and dies away."""
    out = silence(0.9)
    add(out, gentle(low(struck(0.3, 98, ((1, 0.8, 0.09), (1.47, 0.5, 0.06)), 1, 0.0), 900), 0.03), 0, 0.5)
    surge = warm(low(low(add(tone(0.9, 100, "saw"), tone(0.9, 50.3, "triangle"), 0, 0.8), 420), 420), 1.8)
    add(out, shaped(gentle(surge, 0.12), lambda t: math.exp(-t / 0.22)), 0, 0.9)
    return faded(room(warm(out, 1.2), 1.5, 0.24), 0.001, 0.3)


def collider_strike():
    """The air is drawn in for a fifth of a second and comes back as one deep soft blow, with the hall's steel ringing under it."""
    out = silence(1.0)
    drawn_in = swept(0.25, 311, lambda t: 300 + 1000 * (t / 0.25) ** 2)
    add(out, shaped(drawn_in, lambda t: (t / 0.25) ** 3 * min(1.0, (0.25 - t) / 0.05)), 0, 2.4)
    add(out, gentle(warm(tone(0.82, lambda t: 34 + 70 * math.exp(-t * 9), decay=0.28), 1.6), 0.07), 0.17, 1.3)
    add(out, gentle(low(struck(0.8, 92, ((1, 0.7, 0.3), (1.51, 0.4, 0.2), (2.23, 0.25, 0.12)), 313, 0.0), 900), 0.07), 0.19, 0.6)
    add(out, gentle(low(noise(0.7, 314, 0.14), 420), 0.07), 0.17, 1.2)
    return faded(room(warm(out, 1.2), 2.0, 0.3), 0.01, 0.4)


def arcs(seconds, many, seed, longest):
    """Electricity in the air: a rough buzz at twice the mains, in bursts of no length one could count."""
    dice, out = random.Random(seed), silence(seconds)
    for index in range(many):
        length = dice.uniform(0.05, longest)
        rough = high(low(noise(length, dice.random()), 5200), 900)
        jitter = dice.uniform(94, 106)
        burst = shaped(rough, lambda t, l=length, j=jitter: abs(math.sin(math.pi * j * t)) ** 5 * min(1.0, t / 0.002, (l - t) / (l * 0.6)))
        at = (index + dice.uniform(0.05, 0.75)) * seconds / many
        wrap(out, burst, at, dice.uniform(0.35, 1.0))
        wrap(out, high(noise(0.01, dice.random(), 0.002, 0.0002), 1200), at, 0.9)
    return out


def tesla_work():
    """The crackle and nothing that falls or whistles; under it the transformer and the air of the hall."""
    out = wrap(silence(4.0), arcs(4.0, 9, 41, 0.34), 0, 0.8)
    wrap(out, sparks(4.0, 21, 14, 2600), 0, 0.4)
    for pitch, gain in ((50, 0.03), (100, 0.06), (200.25, 0.025)):
        wrap(out, held(4.0, pitch, "triangle"), 0, gain)
    wrap(out, times(steady(hiss(4.0, 43), lambda x: low(low(x, 420), 420)), gusts(4.0, 44, least=0.6)), 0, 0.5)
    return steady(out, lambda x: low(room(x, 1.8, 0.3), 5000))


def plant_bubble():
    """A tank that turns over now and then: a bubble or two every four to six seconds, the murmur far under them."""
    out = silence(20.0)
    for at, pitches in ((3.0, (96, 112)), (7.6, (128,)), (12.6, (84, 101, 118)), (16.4, (109,))):
        for step, pitch in enumerate(pitches):
            wrap(out, bubble(0.24, pitch, 0.5), at + step * 0.13, 0.7 - 0.12 * step)
    wrap(out, times(steady(hiss(20.0, 5), lambda x: low(low(x, 200), 260)), gusts(20.0, 6, (1, 2, 3), 0.7)), 0, 0.45)
    return steady(out, lambda x: low(room(x, 1.4, 0.3), 800))


def chamber_work():
    """Something grows in there: a soft low note every five to eight seconds, over quiet air."""
    out = silence(24.0)
    for at, pitch, gain in ((2.5, 131, 0.8), (8.5, 196, 0.5), (13.5, 165, 0.65), (19.0, 98, 0.8)):
        note = tone(1.5, pitch, "sine", 0.35, 0.03)
        add(note, tone(1.5, pitch * 3, "sine", 0.08, 0.01), 0, 0.1)
        wrap(out, faded(note, 0.03, 0.3), at, gain)
    wrap(out, times(steady(hiss(24.0, 119), lambda x: low(low(x, 300), 300)), gusts(24.0, 120, (1, 2, 3), 0.6)), 0, 0.5)
    wrap(out, held(24.0, 65.5), 0, 0.12)
    return steady(out, lambda x: low(room(x, 2.0, 0.35), 1100))


def chamber_crack():
    """A crystal gives inside the vessel: thick ice on a lake, heard more in the ground than in the air."""
    out = silence(0.8)
    for at, seed, gain in ((0.0, 1, 1.0), (0.07, 3, 0.5)):
        add(out, low(low(noise(0.12, seed, 0.02, 0.0008), 900), 1200), at, gain * 2.2)
        add(out, struck(0.35, 118 + 14 * seed, ((1, 0.6, 0.06), (1.47, 0.3, 0.04)), seed, 0.0), at, gain * 0.6)
    return faded(room(low(out, 1100), 1.2, 0.25), 0.001, 0.3)


def machine_hum():
    out = silence(2.0)
    for pitch, gain in ((100, 0.5), (200.5, 0.22), (301, 0.08)):
        wrap(out, held(2.0, pitch, wobble=0.0003, wobble_waves=2), 0, gain)
    wrap(out, steady(hiss(2.0, 8), lambda x: band(x, 520, 1.6)), 0, 0.3)
    return steady(out, lambda x: room(x, 1.0, 0.2))


def tock(pitch, seconds=0.24):
    """One dull knock, a latch falling shut: never two notes, which say a stick was plugged in."""
    out = struck(seconds, pitch, ((1, 0.9, 0.028), (1.58, 0.3, 0.016)), 5, 0.0)
    add(out, low(noise(0.03, 6, 0.005, 0.0005), 900), 0, 0.7)
    return faded(low(out, 1300), 0.001, 0.1)


def tool_link():
    return tock(300)


def tool_unlink():
    return tock(205)


# ---------------------------------------------------------------- the workshop

def multiblock_forms():
    """One heavy clamp going home."""
    out = silence(0.65)
    add(out, warm(tone(0.5, lambda t: 55 + 70 * math.exp(-t * 26), decay=0.09, attack=0.002), 1.8), 0, 1.0)
    add(out, low(struck(0.5, 165, ((1, 0.7, 0.12), (2.32, 0.4, 0.07), (3.86, 0.2, 0.04)), 1, 0.9), 1700), 0.006, 0.7)
    return faded(room(out, 1.1, 0.18), 0.001, 0.25)


def electric_furnace_work():
    out = wrap(silence(2.6), steady(held(2.6, 100, "saw"), lambda x: low(x, 700)), 0, 0.5)
    wrap(out, steady(held(2.6, 50.4, "square"), lambda x: low(x, 300)), 0, 0.35)
    wrap(out, sparks(2.6, 4, 16, 3000), 0, 0.55)
    wrap(out, steady(hiss(2.6, 5), lambda x: low(x, 380)), 0, 1.3)
    return steady(out, room)


def in_the_hall(out):
    """The workshop's own hum far behind a machine of it, the same one that every plain machine has."""
    hum = machine_hum()
    for at in range(0, len(out) // RATE, 2):
        wrap(out, hum, at, 0.05)
    return out


def furnace_breath():
    """Fire alone: no bellows, more of the coal."""
    fire = times(steady(hiss(4.0, 114), lambda x: low(low(x, 340), 600)), gusts(4.0, 115, (1, 2, 3, 7, 11, 19), 0.4))
    out = wrap(silence(4.0), fire, 0, 2.2)
    wrap(out, crackle(4.0, 123, 34, 500, 2200), 0, 1.3)
    return steady(out, lambda x: room(x, 1.0, 0.18))


def tap_steam():
    """Steam out of a crack in the ground: it hisses evenly over a rumble, and rises once in twenty seconds."""
    steam = steady(hiss(20.0, 61), lambda x: low(low(high(x, 420), 1900), 3200))
    rise = [0.42 + 0.58 * math.sin(math.pi * min(1.0, max(0.0, index / RATE - 6.0) / 8.0)) ** 2 for index in range(20 * RATE)]
    out = wrap(silence(20.0), times(steam, rise), 0, 0.5)
    wrap(out, steady(hiss(20.0, 63), lambda x: low(low(x, 95), 140)), 0, 1.7)
    return steady(in_the_hall(out), lambda x: room(x, 1.4, 0.25))


def rough(seconds, seed, hertz, least):
    """A level that shivers without a beat, as something hard does that is dragged over stone."""
    wander = steady(hiss(seconds, seed), lambda x: low(low(x, hertz), hertz))
    top = max(abs(value) for value in wander)
    return [least + (1 - least) * min(1.0, 2.2 * abs(value) / top) for value in wander]


def rig_work():
    """A bit boring into rock: one long grind and the motor that turns it. Nothing in it is struck, so nothing rings."""
    grind = times(steady(hiss(8.0, 31), lambda x: low(low(high(x, 160), 700), 1300)), rough(8.0, 32, 38, 0.25))
    out = wrap(silence(8.0), swell(grind, 10, 0.3), 0, 2.4)
    wrap(out, times(steady(hiss(8.0, 33), lambda x: low(low(x, 90), 130)), rough(8.0, 34, 14, 0.4)), 0, 2.0)
    motor = steady(held(8.0, 58, "saw", wobble=0.0006, wobble_waves=3), lambda x: low(low(x, 300), 420))
    wrap(out, swell(motor, 10, 0.15), 0, 0.3)
    return steady(in_the_hall(out), lambda x: room(x, 1.0, 0.15))


def rig_clank():
    """The clank, gone in half a second."""
    out = add(silence(0.55), struck(0.5, 240, tuple((ratio, gain, decay * 0.55) for ratio, gain, decay in PLATE), 1, 0.7), 0, 0.9)
    return faded(room(out, 1.0, 0.18), 0.001, 0.25)


# ---------------------------------------------------------------- the black hole

def hole_hum():
    """Three low notes that are no chord, as loud at every moment; the game plays it deeper the larger the hole is."""
    out = silence(4.0)
    for pitch, gain in ((41, 0.8), (61.75, 0.45), (83, 0.25)):
        wrap(out, held(4.0, pitch, wobble=0.0008, wobble_waves=3), 0, gain)
    wrap(out, steady(hiss(4.0, 401), lambda x: low(low(x, 150), 200)), 0, 0.5)
    return steady(warm(out, 1.6), lambda x: low(room(x, 2.0, 0.3), 700))


def boom(seconds, seed, brightest, deep=90, weight=1.5):
    """A blow that starts as all there is to hear and sinks until only the ground is left."""
    rush = low(low(noise(seconds, seed, seconds * 0.24, 0.004), lambda t: 40 + brightest * math.exp(-t * 4.5 / seconds * 1.6)), 2600)
    fall = tone(seconds, lambda t: 22 + (deep - 22) * math.exp(-t * 5 / seconds), decay=seconds * 0.3, attack=0.004)
    return add(shaped(rush, lambda t: 2.4), warm(fall, 2.6), 0, weight)


def hole_born():
    """Nothing at all for half a second, and then everything."""
    out = add(silence(4.0), boom(3.4, 411, 1400), 0.55, 1.0)
    add(out, high(noise(0.05, 412, 0.008, 0.0002), 700), 0.55, 0.9)
    return faded(room(warm(out, 1.7), 2.6, 0.3), 0.001, 0.9)


def hole_breaks_out():
    """Glass that gives, and the same blow, shorter and sharper."""
    out = silence(2.4)
    for at, seed in ((0.0, 421), (0.03, 422), (0.08, 423)):
        add(out, high(struck(0.4, 1450 + 260 * (seed - 421), ((1, 0.5, 0.05), (1.63, 0.35, 0.035), (2.71, 0.2, 0.02)), seed, 0.5), 900), at, 0.5)
    add(out, boom(2.1, 424, 2500, 80), 0.1, 1.0)
    return faded(room(warm(out, 1.7), 2.0, 0.28), 0.001, 0.6)


def hole_ends():
    """Everything is drawn in, and what comes back is small."""
    out = silence(2.8)
    drawn_in = swept(0.7, 431, lambda t: 160 + 1700 * (t / 0.7) ** 2)
    add(out, shaped(drawn_in, lambda t: (t / 0.7) ** 2 * min(1.0, (0.7 - t) / 0.01)), 0, 2.6)
    add(out, boom(1.9, 432, 900, 70), 0.72, 1.0)
    return faded(room(warm(out, 1.6), 2.2, 0.3), 0.001, 0.7)


def hole_eats():
    """Something falls in: a note that is drawn down and out of hearing."""
    out = tone(0.55, lambda t: 40 + 130 * math.exp(-t * 6), "triangle", 0.18, 0.006)
    add(out, low(noise(0.3, 441, 0.07, 0.01), lambda t: 900 * math.exp(-t * 9) + 80), 0, 0.7)
    return faded(room(low(out, 900), 1.2, 0.22), 0.001, 0.25)


def cell_cracks():
    """A pane that holds still gives a little more."""
    out = silence(0.45)
    for at, pitch, gain in ((0.0, 2050, 1.0), (0.035, 2720, 0.6), (0.06, 1630, 0.5)):
        add(out, high(struck(0.25, pitch, ((1, 0.6, 0.03), (1.47, 0.4, 0.02), (2.63, 0.2, 0.012)), int(pitch), 0.7), 800), at, gain)
    return faded(room(out, 0.8, 0.2), 0.001, 0.15)


def cell_passes():
    """Something goes through the force field: a drop on water, turned upside down."""
    out = tone(0.2, lambda t: 1500 - 1900 * t, "sine", 0.05, 0.004)
    add(out, tone(0.2, lambda t: 760 - 900 * t, "sine", 0.07, 0.004), 0, 0.5)
    return faded(room(out, 0.9, 0.25), 0.001, 0.1)


def cell_builds():
    """The field comes up: a tone that climbs for as long as the cell takes to stand."""
    rising = tone(1.9, lambda t: 190 * 2 ** (1.9 * t / 1.9), "triangle", attack=0.15)
    add(rising, tone(1.9, lambda t: 286 * 2 ** (1.9 * t / 1.9), "sine", attack=0.3), 0, 0.5)
    out = shaped(low(rising, 1500), lambda t: 0.55 + 0.45 * math.sin(TAU * 9 * t) ** 2)
    return faded(room(out, 1.4, 0.25), 0.02, 0.5)


def slingshot_shot():
    """A band lets go: a dry slap and the string that shivers after it."""
    out = low(struck(0.3, 310, ((1, 0.8, 0.045), (2.01, 0.3, 0.02)), 451, 0.4), 1800)
    add(out, band(noise(0.05, 452, 0.012, 0.0004), 1300, 1.0), 0, 0.9)
    return faded(room(out, 0.5, 0.12), 0.001, 0.12)


def pebble_splits():
    """A hit: two clear notes one after the other, the second above the first."""
    out = silence(0.75)
    add(out, struck(0.6, 880, ((1, 0.8, 0.16), (2.0, 0.3, 0.1), (3.01, 0.12, 0.05)), 461, 0.2), 0, 1.0)
    add(out, struck(0.55, 1320, ((1, 0.8, 0.2), (2.0, 0.3, 0.1)), 462, 0.1), 0.09, 0.9)
    return faded(room(out, 1.5, 0.3), 0.001, 0.3)


LOOP, STRIKE = "loop", "strike"
# name of the file: (how it is heard, what makes it, the text beside it)
CLIPS = {
    "multiblock_forms": (STRIKE, multiblock_forms, "A multiblock forms"),
    "crusher_work": (LOOP, crusher_work, "Resonance Crusher (another material, another note)"),
    "electric_furnace_work": (LOOP, electric_furnace_work, "Electric Blast Furnace"),
    "furnace_breath": (LOOP, furnace_breath, "Crude Blast Furnace"),
    "tap_steam": (LOOP, tap_steam, "Geothermal Fissure Tap"),
    "rig_work": (LOOP, rig_work, "Drilling Rig"),
    "rig_clank": (STRIKE, rig_clank, "Drilling Rig, another pipe goes down"),
    "collider_beam": (LOOP, collider_beam, "Particle Collider's beam (higher the faster it is)"),
    "collider_insert": (STRIKE, collider_insert, "Particle Collider, the particle is let in"),
    "collider_strike": (STRIKE, collider_strike, "Particle Collider, a collision"),
    "tesla_work": (LOOP, tesla_work, "Tesla Array (deeper the larger)"),
    "plant_bubble": (LOOP, plant_bubble, "Refinery, Chemical Reactor"),
    "chamber_work": (LOOP, chamber_work, "Growth Chamber"),
    "chamber_crack": (STRIKE, chamber_crack, "Growth Chamber, shaken"),
    "machine_hum": (LOOP, machine_hum, "Every other machine, quiet"),
    "hole_hum": (LOOP, hole_hum, "A black hole (deeper the larger)"),
    "hole_born": (STRIKE, hole_born, "A black hole is born: silence first"),
    "hole_breaks_out": (STRIKE, hole_breaks_out, "A black hole breaks out of its cell"),
    "hole_ends": (STRIKE, hole_ends, "A black hole falls in on itself"),
    "hole_eats": (STRIKE, hole_eats, "Something falls into a black hole"),
    "cell_cracks": (STRIKE, cell_cracks, "Containment Cell, the field gives"),
    "cell_passes": (STRIKE, cell_passes, "Containment Cell, something goes through the field"),
    "cell_builds": (STRIKE, cell_builds, "Containment Cell, it builds itself"),
    "slingshot_shot": (STRIKE, slingshot_shot, "Slingshot"),
    "pebble_splits": (STRIKE, pebble_splits, "A pebble splits at a black hole"),
    "tool_link": (STRIKE, tool_link, "A pad or an injector linked"),
    "tool_unlink": (STRIKE, tool_unlink, "Unlinked"),
}
# At 3 and 4 the encoder itself put a jump into the seam of the collider's loop that the samples do not have.
QUALITY = "5"
# What the encoder leaves off the end of a clip of some lengths. A strike is silent there; a loop may lose nothing.
LEFT_OFF = 128
LOUDEST = 0.8


# ---------------------------------------------------------------- files

def level(samples):
    top = max(1e-9, max(abs(value) for value in samples))
    return [value / top * LOUDEST for value in samples]


def ffmpeg(arguments, given):
    ran = subprocess.run(["ffmpeg", "-v", "error", "-y", *arguments], input=given, capture_output=True)
    if ran.returncode:
        raise SystemExit("ffmpeg: " + ran.stderr.decode(errors="replace"))
    return ran.stdout


def write(path, samples, channels=1):
    """The same samples give the same bytes: nothing of the day or the machine goes into the file."""
    raw = b"".join(struct.pack("<h", int(value * 32767)) * channels for value in samples)
    ffmpeg(["-f", "s16le", "-ar", str(RATE), "-ac", str(channels), "-i", "-", "-c:a", "libvorbis", "-q:a", QUALITY,
            "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(path)], raw)


def read(path):
    """(channels, rate, samples of the first channel)."""
    with tempfile.TemporaryDirectory() as folder:
        plain = Path(folder) / "clip.wav"
        ffmpeg(["-i", str(path), "-c:a", "pcm_s16le", str(plain)], None)
        with wave.open(str(plain), "rb") as clip:
            channels, rate = clip.getnchannels(), clip.getframerate()
            data = clip.readframes(clip.getnframes())
    values = struct.unpack(f"<{len(data) // 2}h", data)
    return channels, rate, [value / 32767 for value in values[::channels]]


def alike(one, other):
    """How far two clips are the same: 1 the same, 0 nothing to do with one another."""
    many = min(len(one), len(other))
    both = sum(a * b for a, b in zip(one, other))
    return both / math.sqrt(max(1e-9, sum(a * a for a in one[:many]) * sum(b * b for b in other[:many])))


def swells(samples):
    """How loud the quietest tenth of a second is beside the loudest."""
    part = RATE // 10
    loud = [math.sqrt(sum(v * v for v in samples[at:at + part]) / part) for at in range(0, len(samples) - part + 1, part)]
    return min(loud) / max(loud)


def onset(samples):
    """By how much of its loudest a clip gets louder at most from one fiftieth of a second to the next."""
    part = RATE // 50
    loud = [0.0] + [math.sqrt(sum(v * v for v in samples[at:at + part]) / part) for at in range(0, len(samples) - part + 1, part)]
    return max(after - before for before, after in zip(loud, loud[1:])) / max(loud)


def wrong_with(name, kind, path, drawn, even=False, soft=False):
    """What is wrong with a file, or None. drawn: the samples it was made from; even: it may have no beat of its own; soft: no knock either."""
    if not path.exists():
        return f"{name}: no file"
    channels, rate, samples = read(path)
    if channels != 1:
        return f"{name}: {channels} channels, which the game plays at full loudness at any distance"
    if rate != RATE:
        return f"{name}: {rate} samples a second and not {RATE}"
    if not 0 <= len(drawn) - len(samples) <= (LEFT_OFF if kind == STRIKE else 0):
        return f"{name}: {len(samples)} samples and {len(drawn)} were drawn"
    top = max(abs(value) for value in samples)
    if top < 0.3 or top >= 0.999:
        return f"{name}: its loudest is {top:.2f}"
    if kind == STRIKE:
        longest = TAKES_ITS_TIME.get(name, LONGEST_STRIKE)
        if len(samples) > longest * RATE:
            return f"{name}: {len(samples) / RATE:.2f} s of something heard once, and {longest} is the longest"
        last = max(abs(value) for value in samples[-200:]) / top
        if last > 0.02:
            return f"{name}: ends at {last:.0%} of its loudest, which clicks"
        if soft:
            sharpest = max(abs(a - b) for a, b in zip(samples, samples[1:])) / top
            if sharpest > SHARPEST:
                return f"{name}: jumps by {sharpest:.2f} of its loudest from one sample to the next, which is a knock"
            if onset(samples) > ONSET:
                return f"{name}: gets louder by {onset(samples):.2f} of its loudest in a fiftieth of a second, which is a thump"
    else:
        step = max(abs(a - b) for a, b in zip(samples, samples[1:]))
        seam = abs(samples[0] - samples[-1])
        # A wave can be at its steepest just there, and the encoder moves every sample a little.
        if seam > 1.25 * step:
            return f"{name}: jumps by {seam:.3f} where it starts again and nowhere else by more than {step:.3f}"
        part = len(samples) // 8
        loud = [math.sqrt(sum(v * v for v in samples[at:at + part]) / part) for at in (0, len(samples) - part)]
        if min(loud) < 0.25 * max(loud):
            return f"{name}: its two ends are {loud[0]:.3f} and {loud[1]:.3f} loud, which is heard every time round"
        if even and swells(samples) < 0.8:
            return f"{name}: swells from {swells(samples):.2f} to 1 by itself, and the game gives it its beat"
    if alike(samples, drawn) < 0.9:
        return f"{name}: the file is not what the script draws ({alike(samples, drawn):.2f})"
    return None


# Loops whose beat comes from what is seen in the game, so there may be none in the clip.
EVEN = {"collider_beam", "hole_hum"}
# Strikes that come on top of a hum somebody stands in all day: they swell and do not knock. By how much of its loudest a clip may jump from one
# sample to the next, and get louder from one fiftieth of a second to the next.
SOFT = {"collider_insert", "collider_strike"}
SHARPEST = 0.15
ONSET = 0.45
# A strike has to be heard as one single sound, and one of 2.2 seconds was not.
LONGEST_STRIKE = 1.0
# What happens once and is over, and no machine ever strikes twice: as long as it takes.
TAKES_ITS_TIME = {"hole_born": 4.0, "hole_breaks_out": 2.4, "hole_ends": 2.8, "cell_builds": 1.9}


def check(folder, drawn):
    wrong = [wrong_with(name, kind, folder / f"{name}.ogg", drawn[name], name in EVEN, name in SOFT) for name, (kind, _, _) in CLIPS.items()]
    wrong += [f"{path.name}: no clip of this script" for path in sorted(folder.glob("*")) if path.stem not in CLIPS]
    return [line for line in wrong if line]


# A length the encoder gives back whole.
SECONDS = 1.2


def selftest():
    """Each check, on a clip made wrong in the one way it is for."""
    whole = int(SECONDS * RATE)
    good_loop = level(held(SECONDS, 220))
    good_strike = level(struck(1.0, 600, ((1, 1, 0.05),), 1, 0.1))
    cut_strike = level(struck(1.0, 600, ((1, 1, 5.0),), 1, 0.1))
    long_strike = level(struck(1.4, 600, ((1, 1, 0.05),), 1, 0.1))
    cut = level(held(SECONDS, 220))[:-int(RATE / 880)]
    dying = level(shaped(held(SECONDS, 220), lambda t: math.exp(-t * 4)))
    cases = [
        ("a loop as it should be", LOOP, good_loop, good_loop, 1, None),
        ("a strike as it should be", STRIKE, good_strike, good_strike, 1, None),
        ("two channels", LOOP, good_loop, good_loop, 2, "2 channels"),
        ("shorter than drawn", LOOP, good_loop[:whole // 2], good_loop, 1, "were drawn"),
        ("silent", LOOP, [0.0] * whole, good_loop, 1, "its loudest is"),
        ("a strike cut off", STRIKE, cut_strike, cut_strike, 1, "which clicks"),
        ("a strike that goes on", STRIKE, long_strike, long_strike, 1, "is the longest"),
        ("a loop cut in a wave", LOOP, cut, cut, 1, "where it starts again"),
        ("a loop that dies away", LOOP, dying, dying, 1, "every time round"),
        ("another clip under the name", LOOP, level(held(SECONDS, 333)), good_loop, 1, "not what the script draws"),
    ]
    failed = 0
    with tempfile.TemporaryDirectory() as folder:
        for name, kind, samples, drawn, channels, expected in cases:
            path = Path(folder) / "case.ogg"
            write(path, samples, channels)
            said = wrong_with("case", kind, path, drawn)
            fine = said is None if expected is None else said is not None and expected in said
            failed += not fine
            print(f"{'ok ' if fine else 'BAD'} {name}: {said}")
        for name, samples, fine in (("a steady loop", good_loop, True), ("a loop with a beat", level(shaped(held(SECONDS, 220), lambda t: 0.6 + 0.4 * math.cos(TAU * 5 * t / SECONDS))), False)):
            path = Path(folder) / "even.ogg"
            write(path, samples)
            said = wrong_with("case", LOOP, path, samples, True)
            right = said is None if fine else said is not None and "by itself" in said
            failed += not right
            print(f"{'ok ' if right else 'BAD'} {name}: {said}")
        swelling = level(gentle(struck(1.0, 110, ((1, 1, 0.1),), 1, 0.0), 0.08))
        knocking = level(add(list(swelling), high(noise(0.03, 312, 0.005, 0.0002), 500), 0.2, 1.0))
        for name, samples, expected in (("a strike that swells", swelling, None), ("one with a crack in it", knocking, "a knock"),
                                        ("one that sets in at once", level(struck(1.0, 110, ((1, 1, 0.1),), 1, 0.0)), "a thump")):
            path = Path(folder) / "soft.ogg"
            write(path, samples)
            said = wrong_with("case", STRIKE, path, samples, soft=True)
            right = said is None if expected is None else said is not None and expected in said
            failed += not right
            print(f"{'ok ' if right else 'BAD'} {name}: {said}")
        missing = wrong_with("case", LOOP, Path(folder) / "none.ogg", good_loop)
        failed += missing is None
        print(f"{'ok ' if missing else 'BAD'} no file: {missing}")
    return failed


def page(target):
    rows = []
    for name, (kind, _, what) in CLIPS.items():
        sound = base64.b64encode((FOLDER / f"{name}.ogg").read_bytes()).decode()
        again = " loop" if kind == LOOP else ""
        rows.append(f'<tr><th>{what}</th><td><audio controls{again} src="data:audio/ogg;base64,{sound}"></audio></td></tr>')
    Path(target).write_text(f"""<!doctype html><html lang="en"><meta charset="utf-8"><title>The mod's sounds</title>
<style>body{{font:15px system-ui;margin:24px;max-width:860px;background:#16181c;color:#e6e6e6}}table{{border-collapse:collapse;width:100%}}
th,td{{padding:10px;border-bottom:1px solid #333;text-align:left}}th{{font-weight:500}}audio{{width:300px}}</style>
<h1>The mod's sounds</h1><p>A machine's sound goes round until you stop it, as it does beside a machine that works.</p>
<table>{''.join(rows)}</table></html>""", encoding="utf-8")


def drawn_as(name):
    return level(CLIPS[name][1]())


def draw(names):
    """Every clip worked out, each in a process of its own."""
    with ProcessPoolExecutor(min(8, os.cpu_count() or 1)) as pool:
        return dict(zip(names, pool.map(drawn_as, names)))


def main():
    if "--selftest" in sys.argv:
        sys.exit(1 if selftest() else 0)
    if "--page" in sys.argv:
        page(sys.argv[sys.argv.index("--page") + 1])
        return
    drawn = draw(CLIPS)
    if "--check" not in sys.argv:
        FOLDER.mkdir(parents=True, exist_ok=True)
        for name, samples in drawn.items():
            write(FOLDER / f"{name}.ogg", samples)
    wrong = check(FOLDER, drawn)
    print("\n".join(wrong) if wrong else f"{len(drawn)} clips, {sum(p.stat().st_size for p in FOLDER.glob('*.ogg'))} bytes: right")
    sys.exit(1 if wrong else 0)


if __name__ == "__main__":
    main()
