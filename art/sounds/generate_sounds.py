"""The mod's sounds, as .ogg files in the jar (design/sounds.md; knowledge/sounds.md).

    py -3 art/sounds/generate_sounds.py                 writes every clip, then checks what it wrote
    py -3 art/sounds/generate_sounds.py --check         checks the files that are there
    py -3 art/sounds/generate_sounds.py --page <file>   writes one page to listen to them on
    py -3 art/sounds/generate_sounds.py --selftest      proves each check red on a clip made wrong

Needs ffmpeg with libvorbis. Every sample is worked out here with the pieces of
generate_sound_candidates.py, whose clips are the ones Symo picked from; nothing is taken from a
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
import random
import struct
import subprocess
import sys
import tempfile
import wave
from pathlib import Path

from generate_sound_candidates import (BELL, PLATE, RATE, TAU, add, band, faded, glow_formed, glow_link, high, low, noise,
                                       room, shaped, silence, sparks, struck, tone)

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
    """A filter or an echo as it is once it has been round: the third time round, kept."""
    return through(samples * 3)[-len(samples):]


def swell(samples, waves, depth):
    """Louder and softer, a whole number of times in the clip."""
    return [value * (1 - depth / 2 + depth / 2 * math.sin(TAU * waves * index / len(samples))) for index, value in enumerate(samples)]


# ---------------------------------------------------------------- the laboratory

def crusher_work():
    out = silence(2.4)
    for beat in range(4):
        wrap(out, struck(0.6, 520, ((1, 0.8, 0.3), (1.005, 0.6, 0.3), (2.7, 0.2, 0.12)), beat, 0.1), beat * 0.6, 0.7)
        wrap(out, high(low(noise(0.3, beat + 3, 0.09), 5200), 1500), beat * 0.6 + 0.02, 0.4)
    return steady(out, lambda x: room(x, 1.3, 0.35))


def collider_beam():
    out = silence(2.4)
    for ratio, gain in ((1, 0.45), (1.006, 0.45), (1.5, 0.18), (2.01, 0.12)):
        wrap(out, held(2.4, 300 * ratio, wobble=0.0006, wobble_waves=12), 0, gain)
    return steady(out, lambda x: room(x, 1.9, 0.4))


def collider_strike():
    out = add(silence(1.8), struck(1.3, 1174.7, BELL, 5, 0.1), 0, 0.8)
    return faded(room(add(out, struck(1.2, 1760.0, BELL, 6, 0.05), 0.1, 0.5), 1.9, 0.4), 0.001, 0.5)


def tesla_work():
    out = silence(3.0)
    for pitch, gain in ((60, 0.6), (120.5, 0.35), (241, 0.12)):
        wrap(out, held(3.0, pitch, "triangle", wobble=0.0003, wobble_waves=9), 0, gain)
    dice = random.Random(3)
    for index in range(7):
        start = dice.uniform(1800, 3600)
        wrap(out, tone(0.22, lambda t, s=start: s * math.exp(-t * 9), "sine", 0.06), 0.3 + index * 0.4, 0.3)
    wrap(out, sparks(3.0, 21, 9, 6500), 0, 0.3)
    return steady(out, lambda x: room(x, 1.8, 0.4))


def plant_bubble():
    """Bubbles: each a soft note that climbs as it comes up, over a kettle's murmur."""
    out, dice = silence(3.0), random.Random(11)
    for _ in range(26):
        start, length = dice.uniform(170, 520), dice.uniform(0.05, 0.14)
        climb = lambda t, s=start, l=length: s * (1 + 0.9 * t / l)
        wrap(out, faded(tone(length, climb, "sine", length * 0.7), 0.008, 0.02), dice.uniform(0, 3), dice.uniform(0.2, 0.7))
    wrap(out, swell(steady(hiss(3.0, 5), lambda x: low(x, 240)), 2, 0.6), 0, 1.1)
    wrap(out, held(3.0, 82, wobble=0.0004, wobble_waves=3), 0, 0.12)
    return steady(out, lambda x: room(x, 1.2, 0.35))


def chamber_work():
    """Glass that sings: three close notes that beat against one another, and now and then a drop on it."""
    out = silence(4.0)
    for pitch, gain, waves in ((523.3, 0.22, 2), (524.8, 0.22, 3), (784.0, 0.10, 1), (1046.5, 0.05, 3)):
        wrap(out, swell(held(4.0, pitch), waves, 0.8), 0, gain)
    for at, pitch in ((0.5, 2093.0), (1.7, 1568.0), (2.9, 2349.3)):
        wrap(out, struck(0.9, pitch, ((1, 0.5, 0.3), (2.76, 0.2, 0.12)), int(at * 10), 0.02), at, 0.22)
    return steady(out, lambda x: room(x, 1.8, 0.45))


def chamber_crack():
    out = silence(1.0)
    for at, seed, gain in ((0.0, 1, 1.0), (0.035, 2, 0.6), (0.09, 3, 0.8), (0.17, 4, 0.35)):
        add(out, high(noise(0.09, seed, 0.014, 0.0005), 2600), at, gain)
        add(out, struck(0.5, 1900 + 370 * seed, ((1, 0.5, 0.09), (1.47, 0.4, 0.07), (2.09, 0.3, 0.05)), seed, 0.05), at, gain * 0.7)
    return faded(room(out, 0.9, 0.25), 0.001, 0.3)


def machine_hum():
    out = silence(2.0)
    for pitch, gain in ((100, 0.5), (200.5, 0.22), (301, 0.08)):
        wrap(out, held(2.0, pitch, wobble=0.0003, wobble_waves=2), 0, gain)
    wrap(out, steady(hiss(2.0, 8), lambda x: band(x, 520, 1.6)), 0, 0.3)
    return steady(out, lambda x: room(x, 1.0, 0.2))


def tool_link():
    return faded(glow_link(), 0.001, 0.25)


def tool_unlink():
    out = add(silence(0.8), struck(0.5, 1318.5, BELL, 2, 0.05), 0, 0.5)
    return faded(room(add(out, struck(0.6, 880.0, BELL, 1, 0.05), 0.1, 0.6), 1.0, 0.3), 0.001, 0.25)


# ---------------------------------------------------------------- the workshop

def electric_furnace_work():
    out = wrap(silence(2.6), steady(held(2.6, 100, "saw"), lambda x: low(x, 700)), 0, 0.5)
    wrap(out, steady(held(2.6, 50.4, "square"), lambda x: low(x, 300)), 0, 0.35)
    wrap(out, sparks(2.6, 4, 16, 3000), 0, 0.55)
    wrap(out, steady(hiss(2.6, 5), lambda x: low(x, 380)), 0, 1.3)
    return steady(out, room)


def furnace_breath():
    """Fire behind a wall: it draws and lets go, once in the clip, and something in it cracks."""
    out = wrap(silence(3.2), swell(steady(hiss(3.2, 14), lambda x: low(x, 300)), 1, 0.7), 0, 1.6)
    wrap(out, swell(steady(hiss(3.2, 15), lambda x: band(x, 170, 1.2)), 1, 0.9), 0.3, 0.9)
    wrap(out, sparks(3.2, 23, 5, 1700), 0, 0.5)
    return steady(out, lambda x: room(x, 1.5, 0.3))


def rig_work():
    out = wrap(silence(2.4), steady(held(2.4, 45, "saw"), lambda x: low(x, 260)), 0, 0.6)
    wrap(out, swell(steady(hiss(2.4, 31), lambda x: band(x, 430, 1.5)), 12, 0.9), 0, 0.8)
    wrap(out, steady(hiss(2.4, 32), lambda x: low(x, 200)), 0, 1.1)
    return steady(out, lambda x: room(x, 1.3))


def rig_clank():
    out = add(silence(1.1), struck(0.9, 240, PLATE, 1, 0.7), 0, 0.9)
    return faded(room(add(out, struck(0.7, 310, PLATE, 2, 0.4), 0.09, 0.4), 1.4), 0.001, 0.4)


LOOP, STRIKE = "loop", "strike"
# name of the file: (how it is heard, what makes it, what Symo reads beside it)
CLIPS = {
    "multiblock_forms": (STRIKE, lambda: faded(glow_formed(), 0.001, 0.5), "A multiblock forms (picked)"),
    "crusher_work": (LOOP, crusher_work, "Resonance Crusher (picked; another material, another note)"),
    "electric_furnace_work": (LOOP, electric_furnace_work, "Electric Blast Furnace (picked)"),
    "furnace_breath": (LOOP, furnace_breath, "Crude Blast Furnace, Annihilation Furnace, Geothermal Fissure Tap (new)"),
    "rig_work": (LOOP, rig_work, "Drilling Rig (new)"),
    "rig_clank": (STRIKE, rig_clank, "Drilling Rig, another pipe goes down (new)"),
    "collider_beam": (LOOP, collider_beam, "Particle Collider's beam (picked; higher the faster it is)"),
    "collider_strike": (STRIKE, collider_strike, "Particle Collider, a collision (picked)"),
    "tesla_work": (LOOP, tesla_work, "Tesla Array (picked; deeper the larger)"),
    "plant_bubble": (LOOP, plant_bubble, "Refinery, Chemical Reactor (new)"),
    "chamber_work": (LOOP, chamber_work, "Growth Chamber (new)"),
    "chamber_crack": (STRIKE, chamber_crack, "Growth Chamber, shaken (new)"),
    "machine_hum": (LOOP, machine_hum, "Every other machine, quiet (new)"),
    "tool_link": (STRIKE, tool_link, "A pad or an injector linked (picked)"),
    "tool_unlink": (STRIKE, tool_unlink, "Unlinked (picked)"),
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


def wrong_with(name, kind, path, drawn):
    """What is wrong with a file, or None. drawn: the samples it was made from."""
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
        last = max(abs(value) for value in samples[-200:]) / top
        if last > 0.02:
            return f"{name}: ends at {last:.0%} of its loudest, which clicks"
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
    if alike(samples, drawn) < 0.9:
        return f"{name}: the file is not what the script draws ({alike(samples, drawn):.2f})"
    return None


def check(folder, drawn):
    wrong = [wrong_with(name, kind, folder / f"{name}.ogg", drawn[name]) for name, (kind, _, _) in CLIPS.items()]
    wrong += [f"{path.name}: no clip of this script" for path in sorted(folder.glob("*")) if path.stem not in CLIPS]
    return [line for line in wrong if line]


# A length the encoder gives back whole.
SECONDS = 1.2


def selftest():
    """Each check, on a clip made wrong in the one way it is for."""
    whole = int(SECONDS * RATE)
    good_loop = level(held(SECONDS, 220))
    good_strike = level(struck(SECONDS, 600, ((1, 1, 0.05),), 1, 0.1))
    cut = level(held(SECONDS, 220))[:-int(RATE / 880)]
    dying = level(shaped(held(SECONDS, 220), lambda t: math.exp(-t * 4)))
    cases = [
        ("a loop as it should be", LOOP, good_loop, good_loop, 1, None),
        ("a strike as it should be", STRIKE, good_strike, good_strike, 1, None),
        ("two channels", LOOP, good_loop, good_loop, 2, "2 channels"),
        ("shorter than drawn", LOOP, good_loop[:whole // 2], good_loop, 1, "were drawn"),
        ("silent", LOOP, [0.0] * whole, good_loop, 1, "its loudest is"),
        ("a strike cut off", STRIKE, good_loop, good_loop, 1, "which clicks"),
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


def main():
    if "--selftest" in sys.argv:
        sys.exit(1 if selftest() else 0)
    if "--page" in sys.argv:
        page(sys.argv[sys.argv.index("--page") + 1])
        return
    drawn = {name: level(make()) for name, (_, make, _) in CLIPS.items()}
    if "--check" not in sys.argv:
        FOLDER.mkdir(parents=True, exist_ok=True)
        for name, samples in drawn.items():
            write(FOLDER / f"{name}.ogg", samples)
    wrong = check(FOLDER, drawn)
    print("\n".join(wrong) if wrong else f"{len(drawn)} clips, {sum(p.stat().st_size for p in FOLDER.glob('*.ogg'))} bytes: right")
    sys.exit(1 if wrong else 0)


if __name__ == "__main__":
    main()
