"""A texture has ONE script that writes it (.claude/rules/art.md, "Textures"): when two scripts write the
same file, the last one run wins, and the look made in one of them is gone the next time the
other is run. It happened twice: the steel ingot and the hammer (generate_blast_furnace_textures.py
against the scripts those two belong to), and until 2026-12-13 generate_item_mockups.py's main() wrote
the Tesla coil and the capacitance cage over the ones of generate_tesla_textures.py.

This runs every art/mockups/generate_*.py the way it is run by hand (`python <script>` from the
repository root), each in its own process, in a throwaway copy of `art/` and `src/*/resources`,
so nothing in the repository is written. A file under `src/` whose modification time a script
changed, or which a script made, was written by it. A file written by two scripts is red, and
so is a file a script writes other than the repository has it (a pick put into a script and
never run, a texture changed by hand). A script that did not finish is NOT RUN, never clean:
what it would have written is unknown.

    python art/mockups/check_texture_owners.py              # exit 0 clean, 1 two writers, 2 NOT RUN
    python art/mockups/check_texture_owners.py --selftest   # seven cases on a made-up tree

Self-test mutations, each seen red on 2026-12-13 and restored: `len(who) > 1` made
`len(who) > 2` ("FAIL two scripts writing one file are refused"); a script's non-zero exit
ignored in `run_all` ("FAIL a script that dies is NOT RUN, not clean"); the byte comparison in
`drifts` made `and False` ("FAIL a script that writes something other than the committed file is
refused"). Its first run on the repository was red for a real defect: TWO WRITERS for the Tesla
coil and the capacitance cage (generate_item_mockups.py) and the Polymer Decking (an older
generate_decking_texture.py), each against generate_tesla_textures.py, whose files are the ones
committed. Both were removed; ore and shell scripts were NOT RUN in that first run, the first
for want of the game's client jar in the copy, the second because the item script had just
written the old coil over the one it checks.
"""

import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
COPIED = ("art", "src/main/resources", "src/generated/resources")


def snapshot(tree):
    """Every file under `tree/src` with its modification time."""
    found = {}
    for path in (tree / "src").rglob("*"):
        if path.is_file():
            found[path.relative_to(tree).as_posix()] = path.stat().st_mtime_ns
    return found


def run_all(tree, scripts):
    """Runs each script in `tree` and returns ({file: [scripts that wrote it]}, {script: why not run})."""
    writers = {}
    not_run = {}
    for script in scripts:
        before = snapshot(tree)
        done = subprocess.run([sys.executable, script], cwd=tree, capture_output=True, text=True,
                              timeout=600)
        if done.returncode != 0:
            tail = (done.stderr or done.stdout).strip().splitlines()
            not_run[script] = f"exit {done.returncode}: {tail[-1] if tail else 'no output'}"
            continue
        after = snapshot(tree)
        for name, stamp in after.items():
            if before.get(name) != stamp:
                writers.setdefault(name, []).append(script)
    return writers, not_run


def clashes(writers):
    return {name: who for name, who in sorted(writers.items()) if len(who) > 1}


def drifts(tree, reference, writers):
    """Files whose last writer writes something other than the file in `reference`: a pick put
    into a script that was never run, a texture changed by hand behind its script's back, or a
    file the script writes that the repository does not have."""
    return {name: who[-1] for name, who in sorted(writers.items())
            if not (reference / name).is_file()
            or content(reference / name) != content(tree / name)}


def content(path):
    """What a file holds. A text file is read without its carriage returns: git checks a
    .mcmeta out with CRLF on Windows and the scripts write LF, which is no drift."""
    data = path.read_bytes()
    return data if path.suffix == ".png" else data.replace(b"\r\n", b"\n")


def copy_tree(target):
    for part in COPIED:
        source = ROOT / part
        if source.exists():
            shutil.copytree(source, target / part, ignore=shutil.ignore_patterns("__pycache__"))
    # generate_ore_textures.py recolours the game's own iron pieces, read out of the client jar a
    # build leaves here; without one that script is NOT RUN, never skipped.
    artifacts = target / "build/moddev/artifacts"
    for jar in (ROOT / "build/moddev/artifacts").glob("*client-extra*.jar"):
        artifacts.mkdir(parents=True, exist_ok=True)
        shutil.copy2(jar, artifacts / jar.name)


def report(writers, not_run, drifted):
    for name, who in clashes(writers).items():
        print(f"TWO WRITERS {name}: {', '.join(who)}")
    for name, script in drifted.items():
        print(f"DRIFTS {name}: {script} writes something other than the file in the repository")
    for script, why in not_run.items():
        print(f"NOT RUN {script}: {why}")
    if clashes(writers) or drifted:
        return 1
    if not_run:
        return 2
    print(f"clean: {len(writers)} files written, each by one script and each as the repository has it")
    return 0


def main():
    with tempfile.TemporaryDirectory(prefix="texture-owners-") as temp:
        tree = Path(temp)
        copy_tree(tree)
        scripts = sorted(p.relative_to(tree).as_posix()
                         for p in (tree / "art" / "mockups").glob("generate_*.py"))
        writers, not_run = run_all(tree, scripts)
        print(f"ran {len(scripts) - len(not_run)} of {len(scripts)} scripts")
        return report(writers, not_run, drifts(tree, ROOT, writers))


def selftest():
    cases = []

    def case(label, scripts, expect):
        with tempfile.TemporaryDirectory(prefix="texture-owners-test-") as temp:
            tree, committed = Path(temp) / "tree", Path(temp) / "committed"
            for root in (tree, committed):
                (root / "src").mkdir(parents=True)
                (root / "src" / "old.png").write_text("old")
            (committed / "src" / "one.png").write_text("a")
            (committed / "src" / "two.png").write_text("b")
            (committed / "src" / "frames.png.mcmeta").write_bytes(b"{\r\n}\r\n")
            (committed / "src" / "three.png").write_bytes(b"a\r\n")
            names = []
            for name, body in scripts.items():
                (tree / name).write_text(body)
                names.append(name)
            writers, not_run = run_all(tree, names)
            got = (sorted(clashes(writers)), sorted(not_run), sorted(drifts(tree, committed, writers)))
            ok = got == expect
            cases.append(ok)
            print(("ok   " if ok else "FAIL ") + label + ("" if ok else f": got {got}"))

    write = "from pathlib import Path\nPath('src/{0}').write_text('{1}')\n"
    case("two scripts writing one file are refused",
         {"a.py": write.format("old.png", "a"), "b.py": write.format("old.png", "b")},
         (["src/old.png"], [], ["src/old.png"]))
    case("two scripts writing a file each are clean",
         {"a.py": write.format("one.png", "a"), "b.py": write.format("two.png", "b")},
         ([], [], []))
    case("a script that dies is NOT RUN, not clean",
         {"a.py": write.format("one.png", "a"), "b.py": "raise SystemExit(3)\n"},
         ([], ["b.py"], []))
    case("a script that writes something other than the committed file is refused",
         {"a.py": write.format("one.png", "changed")},
         ([], [], ["src/one.png"]))
    case("a script that writes a file the repository does not have is refused",
         {"a.py": write.format("new.png", "a")},
         ([], [], ["src/new.png"]))
    case("a text file that differs only in its line endings is clean",
         {"a.py": "from pathlib import Path\nPath('src/frames.png.mcmeta').write_bytes(b'{\\n}\\n')\n"},
         ([], [], []))
    case("a picture that differs by a carriage return is refused",
         {"a.py": "from pathlib import Path\nPath('src/three.png').write_bytes(b'a\\n')\n"},
         ([], [], ["src/three.png"]))
    print(f"{sum(cases)} of {len(cases)} cases pass")
    return 0 if all(cases) else 1


if __name__ == "__main__":
    os.chdir(ROOT)
    sys.exit(selftest() if "--selftest" in sys.argv else main())
