"""Sound candidates for Symo to listen to (design/sounds.md): six moments, each in two styles.

    py -3 art/sounds/generate_sound_candidates.py <folder>

writes <folder>/<style>_<name>.wav and one page, <folder>/sounds.html, with every clip in it. Every
sample is worked out here; nothing is taken from a recording, another mod or the game. Nothing of it
is in the jar: what he picks gets its own script and its .ogg files.

Styles: "iron" is a workshop (metal, noise, weight), "glow" is a laboratory (soft tones, glass, air).
"""
import base64
import math
import random
import struct
import sys
import wave
from pathlib import Path

RATE = 44100
TAU = 2 * math.pi


def silence(seconds):
    return [0.0] * int(seconds * RATE)


def add(into, what, at=0.0, gain=1.0):
    start = int(at * RATE)
    for index, value in enumerate(what):
        if start + index < len(into):
            into[start + index] += value * gain
    return into


def tone(seconds, pitch, shape="sine", decay=None, attack=0.004, wobble=0.0, wobble_rate=5.0):
    """pitch: hertz, or a function of the time in seconds. decay: seconds to a third, or None to hold."""
    out, phase = [], 0.0
    for index in range(int(seconds * RATE)):
        t = index / RATE
        hertz = pitch(t) if callable(pitch) else pitch
        phase += hertz * (1 + wobble * math.sin(TAU * wobble_rate * t)) / RATE
        part = phase % 1.0
        value = {"sine": math.sin(TAU * part), "saw": 2 * part - 1, "square": 1.0 if part < 0.5 else -1.0,
                 "triangle": 4 * abs(part - 0.5) - 1}[shape]
        level = min(1.0, t / attack) * (math.exp(-t / decay) if decay else 1.0)
        out.append(value * level)
    return out


def noise(seconds, seed, decay=None, attack=0.002):
    dice = random.Random(seed)
    out = []
    for index in range(int(seconds * RATE)):
        t = index / RATE
        out.append(dice.uniform(-1, 1) * min(1.0, t / attack) * (math.exp(-t / decay) if decay else 1.0))
    return out


def low(samples, hertz):
    """A one-pole low pass; hertz may be a function of time."""
    out, held = [], 0.0
    for index, value in enumerate(samples):
        cut = hertz(index / RATE) if callable(hertz) else hertz
        held += (1 - math.exp(-TAU * cut / RATE)) * (value - held)
        out.append(held)
    return out


def high(samples, hertz):
    return [value - slow for value, slow in zip(samples, low(samples, hertz))]


def band(samples, hertz, sharp=8.0):
    """A resonant band pass (a biquad)."""
    w = TAU * hertz / RATE
    alpha = math.sin(w) / (2 * sharp)
    a0 = 1 + alpha
    b0, a1, a2 = alpha / a0, -2 * math.cos(w) / a0, (1 - alpha) / a0
    x1 = x2 = y1 = y2 = 0.0
    out = []
    for x in samples:
        y = b0 * (x - x2) - a1 * y1 - a2 * y2
        x2, x1, y2, y1 = x1, x, y1, y
        out.append(y)
    return out


def shaped(samples, level):
    return [value * level(index / RATE) for index, value in enumerate(samples)]


def room(samples, size=1.0, wet=0.25):
    """A small room: four echoes that feed back, summed under the dry sound."""
    out = list(samples)
    for delay, back in ((0.0297, 0.62), (0.0371, 0.58), (0.0411, 0.55), (0.0437, 0.52)):
        step = int(delay * size * RATE)
        line = list(samples)
        for index in range(step, len(line)):
            line[index] += line[index - step] * back
        for index, value in enumerate(line):
            out[index] += value * wet * 0.3
    return out


def struck(seconds, pitch, partials, seed, hit=0.25):
    """Struck metal: partials (ratio, level, decay) and the knock that starts them."""
    out = add(silence(seconds), low(noise(min(seconds, 0.06), seed, 0.012), 3500), 0, hit)
    for ratio, level, decay in partials:
        add(out, tone(seconds, pitch * ratio, decay=decay, attack=0.001), 0, level)
    return out


PLATE = ((1, 0.8, 0.22), (2.32, 0.5, 0.13), (3.86, 0.34, 0.08), (5.21, 0.2, 0.05), (7.4, 0.12, 0.03))
BELL = ((1, 0.7, 0.9), (2.01, 0.3, 0.6), (2.99, 0.2, 0.4), (4.2, 0.12, 0.25))


def sparks(seconds, seed, many, pitch=5200):
    dice = random.Random(seed)
    out = silence(seconds)
    for _ in range(int(many * seconds)):
        length = dice.uniform(0.006, 0.03)
        add(out, high(noise(length, dice.random(), length / 3), pitch), dice.uniform(0, seconds - 0.05), dice.uniform(0.15, 0.8))
    return out


def faded(samples, start=0.08, end=0.25):
    whole = len(samples) / RATE
    return shaped(samples, lambda t: min(1.0, t / start, max(0.0, (whole - t) / end)))


# ---------------------------------------------------------------- the workshop

def iron_formed():
    out = silence(1.5)
    for at, pitch, gain in ((0.0, 190, 0.5), (0.13, 150, 0.7), (0.3, 84, 1.0)):
        add(out, struck(1.1, pitch, PLATE, at, 0.6), at, gain)
    add(out, faded(low(tone(1.1, 55, "saw"), 260), 0.3, 0.5), 0.35, 0.5)
    return room(out, 1.4)


def iron_crusher():
    out = silence(2.4)
    for beat in range(4):
        at = beat * 0.6
        add(out, struck(0.5, 110, PLATE, beat, 0.8), at, 0.8)
        add(out, low(noise(0.4, beat + 9, 0.11), 1900), at + 0.03, 0.9)
        add(out, tone(0.55, 620, "triangle", 0.2, wobble=0.01, wobble_rate=30), at + 0.02, 0.22)
    return room(out)


def iron_furnace():
    hum = [a * 0.5 + b * 0.35 for a, b in zip(low(tone(2.6, 100, "saw"), 700), low(tone(2.6, 50.4, "square"), 300))]
    out = add(hum, sparks(2.6, 4, 16, 3000), 0, 0.55)
    add(out, low(noise(2.6, 5), 380), 0, 1.3)
    return faded(room(out))


def iron_collider():
    climb = lambda t: 70 + 640 * (min(t, 3.4) / 3.4) ** 1.7
    out = [a * 0.4 + b * 0.25 for a, b in zip(low(tone(4.6, climb, "saw"), 1500), tone(4.6, lambda t: climb(t) * 1.503, "triangle"))]
    add(out, shaped(band(noise(4.6, 8), 900, 2), lambda t: min(1, t / 3.4)), 0, 1.2)
    add(out, struck(1.0, 70, PLATE, 3, 1.0), 3.5, 1.2)
    add(out, sparks(0.5, 12, 60), 3.5, 0.9)
    return faded(room(out, 1.6), 0.3, 0.6)


def iron_tesla():
    buzz = low(tone(3.0, 100, "saw", wobble=0.004, wobble_rate=7), 1800)
    out = [value * (0.55 + 0.25 * math.sin(TAU * 1.3 * i / RATE)) for i, value in enumerate(buzz)]
    for at, seed in ((0.5, 1), (1.25, 2), (1.42, 3), (2.3, 4)):
        add(out, high(noise(0.22, seed, 0.05), 1400), at, 1.2)
        add(out, low(noise(0.4, seed + 50, 0.12), 300), at, 1.6)
    return faded(room(out, 1.8))


def iron_link():
    out = add(silence(0.6), struck(0.3, 900, PLATE, 1, 0.5), 0, 0.5)
    return room(add(out, struck(0.45, 1350, PLATE, 2, 0.4), 0.11, 0.6))


# ---------------------------------------------------------------- the laboratory

def glow_formed():
    out = silence(2.0)
    for step, pitch in enumerate((196.0, 293.7, 392.0, 587.3)):
        add(out, struck(1.6, pitch, BELL, step, 0.05), step * 0.11, 0.5)
    add(out, faded(tone(1.7, 98, wobble=0.004), 0.4, 0.8), 0.2, 0.5)
    return room(out, 1.7, 0.4)


def glow_crusher():
    out = silence(2.4)
    for beat in range(4):
        add(out, struck(0.6, 520, ((1, 0.8, 0.3), (1.005, 0.6, 0.3), (2.7, 0.2, 0.12)), beat, 0.1), beat * 0.6, 0.7)
        add(out, high(low(noise(0.3, beat + 3, 0.09), 5200), 1500), beat * 0.6 + 0.02, 0.4)
    return room(out, 1.3, 0.35)


def glow_furnace():
    out = silence(2.6)
    for pitch, gain in ((110, 0.5), (110.7, 0.5), (220.4, 0.22), (331, 0.12)):
        add(out, tone(2.6, pitch, wobble=0.002, wobble_rate=0.8), 0, gain)
    add(out, band(noise(2.6, 2), 620, 1.4), 0, 0.9)
    return faded(room(out, 1.5, 0.35), 0.4, 0.5)


def glow_collider():
    climb = lambda t: 130 + 750 * (min(t, 3.4) / 3.4) ** 1.5
    out = silence(4.8)
    for ratio, gain in ((1, 0.45), (1.006, 0.45), (1.5, 0.18), (2.01, 0.12)):
        add(out, tone(4.8, lambda t, r=ratio: climb(t) * r, wobble=0.003), 0, gain)
    add(out, struck(1.3, 1174.7, BELL, 5, 0.1), 3.45, 0.8)
    add(out, struck(1.2, 1760.0, BELL, 6, 0.05), 3.55, 0.5)
    return faded(room(out, 1.9, 0.4), 0.4, 0.7)


def glow_tesla():
    out = silence(3.0)
    for pitch, gain in ((60, 0.6), (120.5, 0.35), (241, 0.12)):
        add(out, tone(3.0, pitch, "triangle", wobble=0.006, wobble_rate=3), 0, gain)
    dice = random.Random(3)
    for index in range(7):
        start = dice.uniform(1800, 3600)
        add(out, tone(0.22, lambda t, s=start: s * math.exp(-t * 9), "sine", 0.06), 0.3 + index * 0.36, 0.3)
    add(out, sparks(3.0, 21, 9, 6500), 0, 0.3)
    return faded(room(out, 1.8, 0.4), 0.3, 0.5)


def glow_link():
    out = add(silence(0.8), struck(0.5, 880.0, BELL, 1, 0.05), 0, 0.5)
    return room(add(out, struck(0.6, 1318.5, BELL, 2, 0.05), 0.1, 0.6), 1.0, 0.3)


MOMENTS = [
    ("formed", "A multiblock forms", "once, when the last block goes in"),
    ("crusher", "The Resonance Crusher at work", "its ring is the frequency of the material: another ore, another note"),
    ("furnace", "The Electric Blast Furnace at work", "low, for as long as it works"),
    ("collider", "The Particle Collider climbs and collides", "the note is the speed of the beam, the strike a collision"),
    ("tesla", "The Tesla Array", "deeper the larger it is"),
    ("link", "The Linking Tool links a pad", "the same two notes the other way round for unlinking"),
]
STYLES = [("iron", "Workshop"), ("glow", "Laboratory")]


def save(path, samples):
    top = max(1e-9, max(abs(value) for value in samples))
    with wave.open(str(path), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(b"".join(struct.pack("<h", int(value / top * 0.8 * 32767)) for value in samples))
    return len(samples) / RATE


def check(name, samples):
    """A clip somebody can listen to: not silent, no number that is none, and no click where it starts or stops."""
    if any(value != value or abs(value) == math.inf for value in samples):
        return f"{name}: a sample is no number"
    top = max(abs(value) for value in samples)
    if top < 0.05:
        return f"{name}: silent"
    if abs(samples[-1]) / top > 0.02:
        return f"{name}: ends at {abs(samples[-1]) / top:.0%} of its loudest, which clicks"
    return None


def main():
    folder = Path(sys.argv[1])
    folder.mkdir(parents=True, exist_ok=True)
    wrong, rows = [], []
    for name, what, when in MOMENTS:
        cells = []
        for style, _ in STYLES:
            samples = globals()[f"{style}_{name}"]()
            wrong += filter(None, [check(f"{style}_{name}", samples)])
            path = folder / f"{style}_{name}.wav"
            seconds = save(path, samples)
            sound = base64.b64encode(path.read_bytes()).decode()
            cells.append(f'<td><audio controls src="data:audio/wav;base64,{sound}"></audio><small>{seconds:.1f} s</small></td>')
            print(f"{path.name}: {seconds:.1f} s")
        rows.append(f"<tr><th>{what}<small>{when}</small></th>{''.join(cells)}</tr>")
    heads = "".join(f"<th>{title}</th>" for _, title in STYLES)
    (folder / "sounds.html").write_text(f"""<!doctype html><html lang="en"><meta charset="utf-8"><title>Sound candidates</title>
<style>body{{font:15px system-ui;margin:24px;max-width:980px;background:#16181c;color:#e6e6e6}}table{{border-collapse:collapse;width:100%}}
th,td{{padding:12px;border-bottom:1px solid #333;text-align:left;vertical-align:top}}small{{display:block;color:#9aa0a8;font-weight:400;margin-top:4px}}
audio{{width:290px}}</style><h1>Sound candidates</h1><p>Six moments in two styles. Pick a style, or one for each row.</p>
<table><tr><th></th>{heads}</tr>{''.join(rows)}</table></html>""", encoding="utf-8")
    if wrong:
        print("\n".join(wrong))
        sys.exit(1)


if __name__ == "__main__":
    main()
