"""The second listening page, after Symo's review of 2026-12-23 (design/sounds.md, section 5).

A is the clip in the mod, B another idea for the same row, drawn here and nowhere else: a B he picks moves
into generate_sounds.py. Every clip plays at the loudness and the pitch it has in the game beside the
machine, which the first page did not do; the volumes are the ones in the code (`volumes` compares them).

    py -3 art/sounds/generate_sound_round_2.py <page.html>
"""

import base64
import math
import random
import re
import sys
import tempfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))

from generate_sound_candidates import RATE, TAU, add, band, faded, high, low, noise, room, shaped, silence, sparks, struck, tone
from generate_sounds import (CLIPS, FOLDER, LOOP, bubble, crackle, gusts, held, hiss, level, steady, swell, times, warm, wrap,
                             write)


def forms_b():
    """A low bell of steel, struck once."""
    out = struck(0.8, 147, ((1, 0.9, 0.2), (2.0, 0.35, 0.12), (2.76, 0.2, 0.08)), 2, 0.4)
    add(out, low(noise(0.05, 3, 0.008, 0.0005), 1500), 0, 0.7)
    return faded(room(low(out, 1800), 1.4, 0.22), 0.001, 0.35)


def furnace_b():
    """Fire alone: no bellows, more of the coal."""
    fire = times(steady(hiss(4.0, 114), lambda x: low(low(x, 340), 600)), gusts(4.0, 115, (1, 2, 3, 7, 11, 19), 0.4))
    out = wrap(silence(4.0), fire, 0, 2.2)
    wrap(out, crackle(4.0, 123, 34, 500, 2200), 0, 1.3)
    return steady(out, lambda x: room(x, 1.0, 0.18))


def annihilation_b():
    """The burn as a throb: a deep tone that swells twice a second, the roar behind it."""
    throb = times(steady(held(4.0, 65, "saw"), lambda x: low(low(x, 300), 420)),
                  [0.35 + 0.65 * (0.5 + 0.5 * math.sin(TAU * 8 * index / (4 * RATE))) ** 2 for index in range(4 * RATE)])
    out = wrap(silence(4.0), throb, 0, 0.8)
    wrap(out, times(steady(hiss(4.0, 151), lambda x: low(low(x, 260), 500)), gusts(4.0, 152, least=0.6)), 0, 2.0)
    return steady(out, lambda x: room(x, 1.7, 0.28))


def tap_b():
    """The ground breathes: two long surges of steam, water knocking between them."""
    surge = [max(0.12, math.sin(math.pi * ((index / RATE) % 2.0) / 2.0) ** 3) for index in range(4 * RATE)]
    out = wrap(silence(4.0), times(steady(hiss(4.0, 161), lambda x: low(high(x, 380), 1500)), surge), 0, 0.8)
    wrap(out, steady(hiss(4.0, 163), lambda x: low(low(x, 95), 140)), 0, 3.2)
    dice = random.Random(165)
    for _ in range(22):
        wrap(out, low(struck(0.2, dice.uniform(110, 210), ((1, 0.6, 0.05), (1.7, 0.25, 0.03)), dice.random(), 0.2), 700),
             dice.uniform(0, 4), dice.uniform(0.15, 0.5))
    return steady(out, lambda x: room(x, 1.5, 0.25))


def rig_b():
    """A hammer drill in stone: sixteen blows a second, the chips falling."""
    dice = random.Random(131)
    out = wrap(silence(4.0), steady(held(4.0, 72, "saw", wobble=0.0005, wobble_waves=20), lambda x: low(low(x, 300), 420)), 0, 0.05)
    load = gusts(4.0, 132, (1, 2, 3), 0.6)
    blows = silence(4.0)
    for index in range(64):
        at, hard = index * 4.0 / 64 + dice.uniform(0, 0.004), dice.uniform(0.7, 1.0)
        wrap(blows, tone(0.05, lambda t: 80 + 90 * math.exp(-t * 90), decay=0.014, attack=0.001), at, 0.8 * hard)
        wrap(blows, low(high(noise(0.05, dice.random(), 0.009, 0.0004), 500), 2400), at, 2.4 * hard)
    wrap(out, times(blows, load), 0, 1.0)
    wrap(out, crackle(4.0, 133, 20, 500, 1600, 0.02), 0, 0.9)
    return steady(out, lambda x: room(x, 1.2, 0.2))


def strike_b():
    """The beams meet as a discharge: a snap, a quarter second of arc, the boom behind."""
    out = silence(1.0)
    add(out, high(noise(0.03, 171, 0.004, 0.0002), 700), 0, 1.0)
    arc = low(high(noise(0.28, 172), 500), 3000)
    add(out, shaped(arc, lambda t: abs(math.sin(math.pi * 90 * t)) ** 3 * max(0.0, 1 - t / 0.27)), 0.004, 1.1)
    add(out, warm(tone(0.8, lambda t: 38 + 60 * math.exp(-t * 9), decay=0.2, attack=0.012), 2.0), 0.01, 0.9)
    return faded(room(out, 1.8, 0.3), 0.001, 0.4)


def tesla_b():
    """Only the fine crackle, and a laboratory's quiet around it."""
    out = wrap(silence(4.0), crackle(4.0, 141, 30, 1400, 4200, 0.006), 0, 1.1)
    wrap(out, sparks(4.0, 121, 10, 2200), 0, 0.3)
    for pitch, gain, waves in ((110, 0.05, 1), (164.75, 0.035, 2), (220.25, 0.02, 1)):
        wrap(out, swell(held(4.0, pitch), waves, 0.5), 0, gain)
    wrap(out, steady(hiss(4.0, 143), lambda x: low(low(x, 380), 380)), 0, 0.22)
    return steady(out, lambda x: room(x, 2.0, 0.35))


def plant_b():
    """Fewer and larger: a tank that turns over slowly."""
    out, dice = silence(4.0), random.Random(111)
    for index in range(7):
        start = (index + dice.uniform(0, 0.6)) * 4 / 7
        for step in range(dice.randint(2, 4)):
            wrap(out, bubble(dice.uniform(0.16, 0.28), dice.uniform(75, 130) * (1 + 0.12 * step), 0.6), start + step * 0.09,
                 dice.uniform(0.4, 0.8))
    wrap(out, steady(hiss(4.0, 105), lambda x: low(low(x, 170), 220)), 0, 0.35)
    return steady(out, lambda x: low(room(x, 1.5, 0.3), 700))


def chamber_b():
    """Something grows in there: a few soft low notes, far apart, over quiet air."""
    out = silence(4.0)
    for at, pitch, gain in ((0.2, 131, 0.8), (1.3, 196, 0.5), (2.3, 165, 0.65), (3.3, 98, 0.8)):
        note = tone(1.5, pitch, "sine", 0.35, 0.03)
        add(note, tone(1.5, pitch * 3, "sine", 0.08, 0.01), 0, 0.1)
        wrap(out, faded(note, 0.03, 0.3), at, gain)
    wrap(out, times(steady(hiss(4.0, 119), lambda x: low(low(x, 300), 300)), gusts(4.0, 120, least=0.6)), 0, 0.5)
    wrap(out, held(4.0, 65.5), 0, 0.12)
    return steady(out, lambda x: low(room(x, 2.0, 0.35), 1100))


def latch(pitch, seed):
    """A latch: the click of the catch and the small thud of what it holds, as one."""
    out = silence(0.22)
    add(out, band(noise(0.03, seed, 0.004, 0.0003), 1500, 1.4), 0, 0.8)
    add(out, tone(0.18, lambda t: pitch * (1 + 0.5 * math.exp(-t * 60)), decay=0.03, attack=0.001), 0.006, 0.8)
    return faded(low(out, 2000), 0.001, 0.1)


def link_b():
    return latch(150, 181)


def unlink_b():
    return latch(105, 182)


# Each row: what he said, the volume in the game, the pitches it is heard at (one, or lowest to highest),
# the clip in the mod and the other idea.
ROWS = [
    ("multiblock_forms", "way too long, it needs to be like a single sound", 0.7, (1.0,), forms_b),
    ("crusher_work", "way quieter, maybe a lower octave", 0.22, (0.71, 1.0, 1.41), None),
    ("electric_furnace_work", "good (unchanged, here to compare)", 0.7, (1.0,), None),
    ("furnace_breath", "they each need a sound", 0.6, (1.0,), furnace_b),
    ("annihilation_roar", "they each need a sound", 0.6, (1.0,), annihilation_b),
    ("tap_steam", "they each need a sound", 0.5, (1.0,), tap_b),
    ("rig_work", "that are no drilling sounds", 0.7, (1.0,), rig_b),
    ("rig_clank", "good but too long", 0.7, (1.0,), None),
    ("collider_beam", "good (unchanged, here to compare)", 0.8, (0.5, 1.0, 2.0), None),
    ("collider_strike", "bad very bad", 0.8, (1.0,), strike_b),
    ("tesla_work", "no pew pew, only the crackling and a bit of laboratory", 0.8, (0.79, 1.0, 1.25), tesla_b),
    ("plant_bubble", "too high pitched, ambiance too loud", 0.4, (1.0,), plant_b),
    ("chamber_work", "full redo, very bad", 0.4, (1.0,), chamber_b),
    ("chamber_crack", "too high pitched", 0.5, (1.0,), None),
    ("machine_hum", "that in quieter could be our ambiance", 0.12, (1.0,), None),
    ("tool_link", "too long, too high pitched, like a USB stick", 0.5, (1.0,), link_b),
    ("tool_unlink", "too long, too high pitched, like a USB stick", 0.5, (1.0,), unlink_b),
]
NAMES = {1: ("",), 3: ("low", "middle", "high")}


def volumes():
    """The volume each sound has in the code, by the name of its clip."""
    code = {}
    folder = Path(__file__).parents[2] / "src/main/java/dev/symo/actualgenerators"
    for path in folder.rglob("*.java"):
        if "gametest" in path.parts:
            continue
        text = path.read_text(encoding="utf-8")
        for name, volume in re.findall(r"(?:ModSounds\.)(\w+)(?:, |\.get\(\), SoundSource\.BLOCKS, )(\d\.\d+)F", text):
            code[name.lower()] = float(volume)
        if path.name == "LinkSound.java":
            code["tool_link"] = code["tool_unlink"] = float(re.search(r"VOLUME = (\d\.\d+)F", text)[1])
    return code


def drawn(index):
    return level(ROWS[index][4]())


def main():
    target = Path(sys.argv[1])
    missing = set(CLIPS) - {row[0] for row in ROWS}
    if missing:
        sys.exit(f"no row for {sorted(missing)}")
    code = volumes()
    other = [f"{row[0]} is {row[2]} here and {code.get(row[0])} in the code" for row in ROWS if code.get(row[0]) != row[2]]
    if other:
        sys.exit("\n".join(other))
    others = [index for index, row in enumerate(ROWS) if row[4]]
    with ProcessPoolExecutor(8) as pool:
        clips = dict(zip(others, pool.map(drawn, others)))
    folder = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(tempfile.mkdtemp())
    folder.mkdir(parents=True, exist_ok=True)

    def cell(path, loop, volume, pitches):
        data = base64.b64encode(path.read_bytes()).decode()
        buttons = "".join(f'<button data-p="{pitch}">&#9654; {name}</button>' for pitch, name in zip(pitches, NAMES[len(pitches)]))
        return (f'<div class="clip" data-v="{volume}" data-l="{int(loop)}">{buttons}'
                f'<audio preload="auto" src="data:audio/ogg;base64,{data}"></audio></div>')

    rows = []
    for index, (name, said, volume, pitches, other) in enumerate(ROWS):
        kind, _, what = CLIPS[name]
        b = "<span>&ndash;</span>"
        if other:
            path = folder / f"{name}_b.ogg"
            write(path, clips[index])
            b = cell(path, kind == LOOP, volume, pitches)
        rows.append(f'<tr><td>{index + 1}</td><th>{what}<small>{said}</small></th>'
                    f'<td>{cell(FOLDER / f"{name}.ogg", kind == LOOP, volume, pitches)}</td><td>{b}</td></tr>')
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(PAGE.replace("ROWS", "".join(rows)), encoding="utf-8")
    print(f"{len(rows)} rows, {len(others)} with a B, {target.stat().st_size} bytes")


PAGE = """<!doctype html><html lang="en"><meta charset="utf-8"><title>Sounds, round 2</title>
<style>body{font:15px system-ui;margin:24px;max-width:980px;background:#16181c;color:#e6e6e6}table{border-collapse:collapse;width:100%}
th,td{padding:10px;border-bottom:1px solid #333;text-align:left;vertical-align:middle}th{font-weight:500}small{display:block;color:#9aa0a8;font-weight:400}
button{font:inherit;color:#e6e6e6;background:#2a2e35;border:1px solid #444;border-radius:6px;padding:6px 12px;margin:2px;cursor:pointer}
button.on{background:#c8742c;border-color:#c8742c;color:#fff}thead td{color:#9aa0a8}</style>
<h1>Sounds, round 2</h1>
<p>Everything plays as loud as it is in the game right beside the block, so set your volume once with row 3, which you called good.
A machine's sound goes round until you click it again. A is in the mod now, B is another idea for the same row.</p>
<table><thead><tr><td></td><td>What, and what you said</td><td>A</td><td>B</td></tr></thead><tbody>ROWS</tbody></table>
<script>
let on = null;
function stop() { if (on) { on.audio.pause(); on.button.classList.remove('on'); on = null; } }
document.querySelectorAll('.clip').forEach(clip => {
  const audio = clip.querySelector('audio');
  audio.preservesPitch = false;
  audio.volume = +clip.dataset.v;
  audio.loop = clip.dataset.l === '1';
  audio.addEventListener('ended', () => { if (on && on.audio === audio) stop(); });
  clip.querySelectorAll('button').forEach(button => button.addEventListener('click', () => {
    const same = on && on.button === button;
    stop();
    if (same) return;
    audio.playbackRate = +button.dataset.p;
    audio.currentTime = 0;
    audio.play();
    button.classList.add('on');
    on = {audio, button};
  }));
});
</script></html>"""


if __name__ == "__main__":
    main()
