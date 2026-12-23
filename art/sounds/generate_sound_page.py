"""The listening page for the clips Symo has not said yes to yet (design/sounds.md, sections 5 and 6).

A is the clip in the mod, B another idea for the same row, drawn here and nowhere else: a B he picks moves
into generate_sounds.py and its row goes. No row is open since 2026-12-23: he has said yes to every clip. Every clip plays at the loudness and the pitch it has in the game
beside the machine; the volumes are the ones in the code (`volumes` compares them).

    py -3 art/sounds/generate_sound_page.py <page.html> [<folder for the B clips>]
"""

import base64
import re
import sys
import tempfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))

from generate_sounds import CLIPS, FOLDER, LOOP, level, write


# Each row: what he said, the volume in the game, the pitches it is heard at (one, or lowest to highest),
# the clip in the mod and the other idea.
#     ("tap_steam", "the waves are too often in both", 0.5, (1.0,), tap_b),
ROWS = []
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
    if not ROWS:
        sys.exit("no row is open: nothing to listen to")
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


PAGE = """<!doctype html><html lang="en"><meta charset="utf-8"><title>Sounds</title>
<style>body{font:15px system-ui;margin:24px;max-width:980px;background:#16181c;color:#e6e6e6}table{border-collapse:collapse;width:100%}
th,td{padding:10px;border-bottom:1px solid #333;text-align:left;vertical-align:middle}th{font-weight:500}small{display:block;color:#9aa0a8;font-weight:400}
button{font:inherit;color:#e6e6e6;background:#2a2e35;border:1px solid #444;border-radius:6px;padding:6px 12px;margin:2px;cursor:pointer}
button.on{background:#c8742c;border-color:#c8742c;color:#fff}thead td{color:#9aa0a8}</style>
<h1>Sounds</h1>
<p>Everything plays as loud as it is in the game right beside the block, so set your volume once with a row you called good.
A machine's sound goes round until you click it again; some are twenty seconds and longer, so give them time. A is in the mod now, B is another idea for the same row.</p>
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
