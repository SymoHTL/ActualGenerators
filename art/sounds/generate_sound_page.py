"""The listening page for the clips Symo has not said yes to yet (design/sounds.md, sections 5 and 6).

A is the clip in the mod, B another idea for the same row, drawn here and nowhere else: a B he picks moves
into generate_sounds.py and its row goes. Every clip plays at the loudness and the pitch it has in the game
beside the machine; the volumes are the ones in the code (`volumes` compares them).

    py -3 art/sounds/generate_sound_page.py <page.html> [<folder for the B clips>]
"""

import base64
import math
import re
import sys
import tempfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))

from generate_sound_candidates import RATE, TAU, add, faded, high, low, noise, room, silence, tone
from generate_sounds import CLIPS, FOLDER, LOOP, held, hiss, level, rough, steady, times, wrap, write


def tap_b():
    """No rise at all: the steam as even as a kettle's, further back, and the ground under it."""
    out = wrap(silence(8.0), steady(hiss(8.0, 161), lambda x: low(low(high(x, 300), 1100), 1800)), 0, 0.4)
    wrap(out, steady(hiss(8.0, 163), lambda x: low(low(x, 95), 140)), 0, 1.4)
    return steady(out, lambda x: room(x, 1.5, 0.25))


def rig_b():
    """The machine more than the rock: a heavy gear motor that sags under load once in eight seconds."""
    load = [0.5 - 0.5 * math.cos(TAU * index / (8 * RATE)) for index in range(8 * RATE)]
    motor = silence(8.0)
    for pitch, gain in ((46, 1.0), (92.25, 0.6), (138.5, 0.25)):
        wrap(motor, held(8.0, pitch, "saw", wobble=0.012, wobble_waves=1), 0, gain)
    out = wrap(silence(8.0), steady(motor, lambda x: low(low(x, 420), 700)), 0, 0.35)
    grind = times(steady(hiss(8.0, 131), lambda x: low(low(high(x, 120), 420), 800)), rough(8.0, 132, 30, 0.3))
    wrap(out, times(grind, [0.55 + 0.45 * value for value in load]), 0, 2.2)
    return steady(out, lambda x: room(x, 1.1, 0.18))


def crack_b():
    """One dull thud with a split in it, lower still."""
    out = silence(0.6)
    add(out, tone(0.4, lambda t: 62 + 50 * math.exp(-t * 40), decay=0.07, attack=0.002), 0, 0.9)
    add(out, low(low(noise(0.1, 191, 0.016, 0.0008), 600), 800), 0, 2.4)
    return faded(room(low(out, 700), 1.2, 0.22), 0.001, 0.25)


# Each row: what he said, the volume in the game, the pitches it is heard at (one, or lowest to highest),
# the clip in the mod and the other idea.
ROWS = [
    ("electric_furnace_work", "good (unchanged, to set your volume by)", 0.7, (1.0,), None),
    ("tap_steam", "the waves are too often in both", 0.5, (1.0,), tap_b),
    ("rig_work", "we are no jamaican band", 0.7, (1.0,), rig_b),
    ("plant_bubble", "space out the beeps/boops waaaaay further", 0.4, (1.0,), None),
    ("chamber_work", "B but space it out waaay further", 0.4, (1.0,), None),
    ("chamber_crack", "still too high", 0.5, (1.0,), crack_b),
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


PAGE = """<!doctype html><html lang="en"><meta charset="utf-8"><title>Sounds, round 3</title>
<style>body{font:15px system-ui;margin:24px;max-width:980px;background:#16181c;color:#e6e6e6}table{border-collapse:collapse;width:100%}
th,td{padding:10px;border-bottom:1px solid #333;text-align:left;vertical-align:middle}th{font-weight:500}small{display:block;color:#9aa0a8;font-weight:400}
button{font:inherit;color:#e6e6e6;background:#2a2e35;border:1px solid #444;border-radius:6px;padding:6px 12px;margin:2px;cursor:pointer}
button.on{background:#c8742c;border-color:#c8742c;color:#fff}thead td{color:#9aa0a8}</style>
<h1>Sounds, round 3</h1>
<p>Everything plays as loud as it is in the game right beside the block, so set your volume once with row 1, which you called good.
A machine's sound goes round until you click it again; rows 2, 4 and 5 are twenty seconds and longer, so give them time. A is in the mod now, B is another idea for the same row.</p>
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
