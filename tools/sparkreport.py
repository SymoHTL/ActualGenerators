#!/usr/bin/env python3
"""Reads the spark profiles the dev client writes for every play session and compares two of them.

    python tools/sparkreport.py                          newest profile in run/config/spark, against the one before it
    python tools/sparkreport.py new.sparkprofile         one profile on its own
    python tools/sparkreport.py old.sparkprofile new.sparkprofile
    python tools/sparkreport.py --callers glBindVertexArray [--depth N (4)]    who calls a frame, instead of the tables
    options: --top N (20)   --thread NAME (only that thread)   --mod ID (actualgenerators)   --selftest

Every figure is a share of the thread's sampled time, so two sessions of different lengths compare;
the number in brackets is the change against the older profile in percentage points. "self" is time
in the frame itself, "incl" is the frame and everything it called, counted once however deep it
recurses. "--callers" takes the end of a frame's name and gives its inclusive time by who called it,
the nearest caller first: a graphics call that is hot says nothing until one knows whose it is.
No dependencies: the protobuf wire format is decoded by hand (spark_sampler.proto and
spark.proto in the spark repository).
"""
import gzip
import re
import struct
import sys
from collections import defaultdict
from datetime import datetime
from pathlib import Path

PROFILE_DIR = Path(__file__).resolve().parent.parent / "run" / "config" / "spark"
PACKAGE = "dev.symo.actualgenerators"
MOD = "actualgenerators"
PREFIXES = [(PACKAGE, MOD), ("net.minecraft.", "minecraft"), ("com.mojang.", "minecraft"),
            ("net.neoforged.", "neoforge"), ("cpw.mods.", "neoforge"), ("java.", "java"), ("jdk.", "java"),
            ("sun.", "java"), ("javax.", "java"), ("org.lwjgl.", "lwjgl"), ("io.netty.", "netty")]
STRIP = [PACKAGE + ".", "net.minecraft.", "com.mojang.", "net.neoforged."]
# A lambda's hidden class is numbered per run; the number would make every lambda new in every diff.
LAMBDA = re.compile(r"\$\$Lambda/0x[0-9a-f]+")


# --- protobuf wire format ---------------------------------------------------------------------

def varint(buf, i):
    result, shift = 0, 0
    while True:
        b = buf[i]
        i += 1
        result |= (b & 0x7F) << shift
        if not b & 0x80:
            return result, i
        shift += 7


def fields(buf):
    """Yields (field number, wire type, value) for a message: ints for varints, bytes otherwise."""
    i, n = 0, len(buf)
    while i < n:
        key, i = varint(buf, i)
        num, wt = key >> 3, key & 7
        if wt == 0:
            v, i = varint(buf, i)
        elif wt == 1:
            v, i = buf[i:i + 8], i + 8
        elif wt == 2:
            ln, i = varint(buf, i)
            v, i = buf[i:i + ln], i + ln
        elif wt == 5:
            v, i = buf[i:i + 4], i + 4
        else:
            raise ValueError(f"wire type {wt} at byte {i}")
        yield num, wt, v


def doubles(wt, v):
    return list(struct.unpack(f"<{len(v) // 8}d", v)) if wt == 2 else [struct.unpack("<d", v)[0]]


def ints(wt, v):
    if wt != 2:
        return [v]
    out, i = [], 0
    while i < len(v):
        x, i = varint(v, i)
        out.append(x)
    return out


def double(wt, v):
    return doubles(wt, v)[0]


def entry(buf):
    k = val = None
    for num, wt, v in fields(buf):
        if num == 1:
            k = v
        elif num == 2:
            val = v
    return k, val


# --- spark's messages ---------------------------------------------------------------------------

def node(buf):
    n = {"cls": "", "method": "", "times": [], "children": []}
    for num, wt, v in fields(buf):
        if num == 3:
            n["cls"] = v.decode()
        elif num == 4:
            n["method"] = v.decode()
        elif num == 8:
            n["times"] += doubles(wt, v)
        elif num == 9:
            n["children"] += ints(wt, v)
    return n


def thread(buf):
    t = {"name": "", "nodes": [], "times": [], "children": []}
    for num, wt, v in fields(buf):
        if num == 1:
            t["name"] = v.decode()
        elif num == 3:
            t["nodes"].append(node(v))
        elif num == 4:
            t["times"] += doubles(wt, v)
        elif num == 5:
            t["children"] += ints(wt, v)
    return t


def rolling(buf):
    r = {}
    for num, wt, v in fields(buf):
        r[{1: "mean", 2: "max", 3: "min", 4: "median", 5: "p95"}.get(num, num)] = double(wt, v)
    return r


def statistics(buf):
    s = {"heap_used": 0, "heap_max": 0, "gc": {}, "mspt": {}}
    for num, wt, v in fields(buf):
        if num == 1:
            for n1, w1, v1 in fields(v):
                if n1 == 1:
                    for n2, w2, v2 in fields(v1):
                        if n2 == 1:
                            s["heap_used"] = v2
                        elif n2 == 4:
                            s["heap_max"] = v2
        elif num == 2:
            k, gc = entry(v)
            total = avg = 0
            for n1, w1, v1 in fields(gc):
                if n1 == 1:
                    total = v1
                elif n1 == 2:
                    avg = double(w1, v1)
            s["gc"][k.decode()] = (total, avg)
        elif num == 5:
            for n1, w1, v1 in fields(v):
                if n1 in (1, 2):
                    s["mspt"]["1m" if n1 == 1 else "5m"] = rolling(v1)
    return s


def metadata(buf):
    m = {"start": 0, "end": 0, "interval": 0, "comment": "", "platform": "", "engine": 0, "ticks": 0, "stats": {}}
    for num, wt, v in fields(buf):
        if num == 2:
            m["start"] = v
        elif num == 3:
            m["interval"] = v
        elif num == 6:
            m["comment"] = v.decode()
        elif num == 7:
            m["platform"] = " ".join(v1.decode() for n1, w1, v1 in fields(v) if n1 in (2, 3, 4))
        elif num == 8:
            m["stats"] = statistics(v)
        elif num == 11:
            m["end"] = v
        elif num == 12:
            m["ticks"] = v
        elif num == 16:
            m["engine"] = v
    return m


def window(buf):
    w = {"median": 0.0, "max": 0.0, "cpu": 0.0}
    for num, wt, v in fields(buf):
        if num == 2:
            w["cpu"] = double(wt, v)
        elif num == 5:
            w["median"] = double(wt, v)
        elif num == 6:
            w["max"] = double(wt, v)
    return w


def parse(raw):
    if raw[:2] == b"\x1f\x8b":
        raw = gzip.decompress(raw)
    data = {"meta": metadata(b""), "threads": [], "sources": {}, "windows": []}
    for num, wt, v in fields(raw):
        if num == 1:
            data["meta"] = metadata(v)
        elif num == 2:
            data["threads"].append(thread(v))
        elif num == 3:
            k, val = entry(v)
            data["sources"][k.decode()] = val.decode()
        elif num == 7:
            k, val = entry(v)
            data["windows"].append(window(val))
    return data


# --- the numbers ---------------------------------------------------------------------------------

def source_of(cls, sources):
    for prefix, mod in PREFIXES[:1]:
        if cls.startswith(prefix):
            return mod
    if cls in sources:
        return sources[cls]
    for prefix, mod in PREFIXES[1:]:
        if cls.startswith(prefix):
            return mod
    return "other"


def short(cls):
    for prefix in STRIP:
        if cls.startswith(prefix):
            return cls[len(prefix):]
    return cls


def analyse(t, sources):
    """Self and inclusive time per method and per mod, inclusive counted once per path."""
    nodes = t["nodes"]
    incl = [sum(n["times"]) for n in nodes]
    self_ = [incl[i] - sum(incl[c] for c in n["children"]) for i, n in enumerate(nodes)]
    total = sum(t["times"]) or sum(incl[c] for c in t["children"])
    key = [LAMBDA.sub("$$Lambda", n["cls"]) + "." + n["method"] for n in nodes]
    mod = [source_of(n["cls"], sources) for n in nodes]
    r = {"total": total, "method_self": defaultdict(float), "method_incl": defaultdict(float),
         "mod_self": defaultdict(float), "mod_incl": defaultdict(float), "mod_of": {}}
    for i in range(len(nodes)):
        r["method_self"][key[i]] += self_[i]
        r["mod_self"][mod[i]] += self_[i]
        r["mod_of"][key[i]] = mod[i]
    on_path = defaultdict(int)
    mods_on_path = defaultdict(int)
    stack = [(c, True) for c in reversed(t["children"])]
    while stack:
        i, entering = stack.pop()
        if entering:
            if not on_path[key[i]]:
                r["method_incl"][key[i]] += incl[i]
            if not mods_on_path[mod[i]]:
                r["mod_incl"][mod[i]] += incl[i]
            on_path[key[i]] += 1
            mods_on_path[mod[i]] += 1
            stack.append((i, False))
            stack.extend((c, True) for c in reversed(nodes[i]["children"]))
        else:
            on_path[key[i]] -= 1
            mods_on_path[mod[i]] -= 1
    return r


def callers(t, wanted, depth):
    """Inclusive time of every frame whose name ends in wanted, by the chain of callers above it, nearest first."""
    nodes = t["nodes"]
    names = [LAMBDA.sub("$$Lambda", n["cls"]) + "." + n["method"] for n in nodes]
    chains = defaultdict(float)
    stack = [(c, ()) for c in t["children"]]
    while stack:
        i, above = stack.pop()
        if names[i].endswith(wanted):
            chains[above] += sum(nodes[i]["times"])
            continue  # What it calls is in its own time already, a call of itself too.
        stack.extend((c, (names[i], *above)[:depth]) for c in nodes[i]["children"])
    return chains


def pct(part, total):
    return 100.0 * part / total if total else 0.0


def delta(now, before):
    if before is None:
        return "  new "
    return f"{now - before:+5.1f}"


def seconds(ms):
    s = int(ms / 1000)
    return f"{s // 60} min {s % 60:02d} s" if s >= 60 else f"{s} s"


def header(path, data):
    m = data["meta"]
    when = datetime.fromtimestamp(m["start"] / 1000).strftime("%Y-%m-%d %H:%M") if m["start"] else "?"
    engine = "async" if m["engine"] == 1 else "java"
    print(f'{path.name}   "{m["comment"]}"   {when}, {seconds(m["end"] - m["start"])}   '
          f'interval {m["interval"] / 1000:g} ms, {engine} sampler   {m["platform"]}')


def tick_line(data, before):
    def figures(d):
        ws = d["windows"]
        if ws:
            return sorted(w["median"] for w in ws)[len(ws) // 2], max(w["max"] for w in ws)
        mspt = d["meta"]["stats"].get("mspt", {}).get("5m")
        return (mspt.get("median", 0), mspt.get("max", 0)) if mspt else (0, 0)

    med, worst = figures(data)
    was = figures(before) if before else None
    tail = f"   (was {was[0]:.1f} / {was[1]:.0f})" if was else ""
    s = data["meta"]["stats"]
    heap = f"   heap {s['heap_used'] / 2 ** 30:.1f} / {s['heap_max'] / 2 ** 30:.1f} GB" if s.get("heap_max") else ""
    gc = "   gc " + ", ".join(f"{k} {n} x {avg:.0f} ms" for k, (n, avg) in s["gc"].items()) if s.get("gc") else ""
    print(f"client tick median {med:.1f} ms, worst window max {worst:.0f} ms{tail}{heap}{gc}")


def table(title, rows, top, total, before_rows, before_total, name):
    """rows: dict key -> ms; before_rows: the older profile's. Ranked by the larger of the two shares,
    so a frame that fell away reads 0.0 with its drop rather than vanishing from the list."""
    print(f" {title}")
    keys = set(rows) | (set(before_rows) if before_rows else set())
    shares = {k: (pct(rows.get(k, 0.0), total),
                  pct(before_rows[k], before_total) if before_rows is not None and k in before_rows else None)
              for k in keys}
    shown = 0
    for key in sorted(keys, key=lambda k: -max(shares[k][0], shares[k][1] or 0.0)):
        now, was = shares[key]
        if max(now, was or 0.0) < 0.05 or shown == top:
            break
        change = f" ({delta(now, was)})" if before_rows is not None else ""
        print(f"  {now:5.1f}%{change}  {name(key)}")
        shown += 1
    if not shown:
        print("  (nothing)")


def report(new_path, new, old_path=None, old=None, top=20, only=None, mod=MOD):
    header(new_path, new)
    if old:
        print("against ", end="")
        header(old_path, old)
    tick_line(new, old)
    olds = {t["name"]: t for t in old["threads"]} if old else {}
    longest = max((sum(t["times"]) for t in new["threads"]), default=0.0)
    for t in new["threads"]:
        # spark throws in the odd thread with a few milliseconds on it; not worth a block each
        if only and t["name"] != only or not only and sum(t["times"]) < longest / 20:
            continue
        r = analyse(t, new["sources"])
        b = analyse(olds[t["name"]], old["sources"]) if t["name"] in olds else None
        was = f"   (was {b['total'] / 1000:.1f} s)" if b else ""
        print(f"\n== {t['name']}   sampled {r['total'] / 1000:.1f} s{was}")
        print(" by mod              self%            incl%")
        mods = set(r["mod_self"]) | (set(b["mod_self"]) if b else set())
        for m in sorted(mods, key=lambda m: -max(r["mod_self"][m], b["mod_self"][m] if b else 0.0)):
            cells = []
            for which in ("mod_self", "mod_incl"):
                share = pct(r[which][m], r["total"])
                change = f" ({delta(share, pct(b[which][m], b['total']) if m in b[which] else None)})" if b else ""
                cells.append(f"{share:5.1f}{change}")
            print(f"  {m:<18} {cells[0]:<16} {cells[1]}")
        def of_mod(a, which):
            return {k: v for k, v in a[which].items() if a["mod_of"][k] == mod} if a else None

        table(f"{mod}, by inclusive time", of_mod(r, "method_incl"), top, r["total"],
              of_mod(b, "method_incl"), b["total"] if b else 0, short)
        table(f"{mod}, by self time", of_mod(r, "method_self"), top, r["total"],
              of_mod(b, "method_self"), b["total"] if b else 0, short)
        table("hottest frames, every mod, by self time", r["method_self"], top, r["total"],
              b["method_self"] if b else None, b["total"] if b else 0, short)


def callers_report(path, data, wanted, depth, top=20, only=None):
    header(path, data)
    for t in data["threads"]:
        chains = callers(t, wanted, depth)
        if not chains or only and t["name"] != only:
            continue
        total = sum(t["times"])
        print(f"\n== {t['name']}   {wanted}: {pct(sum(chains.values()), total):.1f}% incl, called by")
        for above, time in sorted(chains.items(), key=lambda c: -c[1])[:top]:
            print(f"  {pct(time, total):5.2f}%  {' < '.join(short(name) for name in above) or '(nothing)'}")


# --- self-check: a profile written by hand through the same wire format -------------------------

def enc_varint(n):
    out = bytearray()
    while True:
        b = n & 0x7F
        n >>= 7
        if n:
            out.append(b | 0x80)
        else:
            out.append(b)
            return bytes(out)


def enc(num, wt, payload):
    return enc_varint(num << 3 | wt) + (enc_varint(payload) if wt == 0 else
                                        enc_varint(len(payload)) + payload if wt == 2 else payload)


def enc_str(num, s):
    return enc(num, 2, s.encode())


def selftest():
    def n(cls, method, times, children, packed=True):
        t = enc(8, 2, struct.pack(f"<{len(times)}d", *times)) if packed else b"".join(enc(8, 1, struct.pack("<d", x)) for x in times)
        c = enc(9, 2, b"".join(enc_varint(x) for x in children)) if packed else b"".join(enc(9, 0, x) for x in children)
        return enc(3, 2, enc_str(3, cls) + enc_str(4, method) + t + c)

    nodes = [n("net.minecraft.client.Minecraft", "run", [70.0, 30.0], [1, 2]),
             n(PACKAGE + ".client.Foo", "draw", [40.0, 20.0], [3], packed=False),
             n("snownee.jade.Bar", "tick", [30.0], []),
             n(PACKAGE + ".client.Foo$$Lambda/0x00001f6124cfde0", "draw", [20.0], [])]
    t = enc(2, 2, enc_str(1, "Render thread") + b"".join(nodes) + enc(4, 2, struct.pack("<2d", 70.0, 30.0)) + enc(5, 2, enc_varint(0)))
    meta = enc(1, 2, enc(2, 0, 1_700_000_000_000) + enc(3, 0, 4000) + enc_str(6, "Test") + enc(11, 0, 1_700_000_060_000))
    source = enc(3, 2, enc_str(1, "snownee.jade.Bar") + enc_str(2, "jade"))
    win = enc(7, 2, enc(1, 0, 1) + enc(2, 2, enc(5, 1, struct.pack("<d", 3.5)) + enc(6, 1, struct.pack("<d", 90.0))))
    data = parse(meta + t + source + win)
    assert data["meta"]["comment"] == "Test" and data["meta"]["interval"] == 4000
    assert data["sources"] == {"snownee.jade.Bar": "jade"} and data["windows"][0]["max"] == 90.0
    r = analyse(data["threads"][0], data["sources"])
    assert r["total"] == 100.0
    assert r["method_self"]["net.minecraft.client.Minecraft.run"] == 10.0
    assert r["method_self"][PACKAGE + ".client.Foo.draw"] == 40.0, r["method_self"]
    assert r["method_self"][PACKAGE + ".client.Foo$$Lambda.draw"] == 20.0, "lambda number not stripped"
    assert r["method_incl"][PACKAGE + ".client.Foo.draw"] == 60.0
    r2 = analyse({"name": "Render thread", "nodes": [{"cls": "x.Y", "method": "z", "times": [5.0], "children": []}],
                  "times": [5.0], "children": [0]}, {})
    assert r2["mod_self"] == {"other": 5.0}
    assert r["mod_self"] == {"minecraft": 10.0, MOD: 60.0, "jade": 30.0}, dict(r["mod_self"])
    assert r["mod_incl"] == {"minecraft": 100.0, MOD: 60.0, "jade": 30.0}, dict(r["mod_incl"])
    report(Path("new.sparkprofile"), data, Path("old.sparkprofile"), data)
    # a frame that fell away still shows, with its drop
    import io
    from contextlib import redirect_stdout
    out = io.StringIO()
    with redirect_stdout(out):
        report(Path("new.sparkprofile"), parse(meta + t.replace(b"snownee.jade.Bar", b"snownee.jade.Baz") + source + win),
               Path("old.sparkprofile"), data)
    assert "0.0% (-30.0)  snownee.jade.Bar.tick" in out.getvalue(), out.getvalue()
    # who calls a frame: one time for each way to it, the nearest caller first, and a frame in itself once
    hot = [n("a.Game", "frame", [100.0], [1, 3, 5]), n("a.World", "draw", [50.0], [2]), n("org.lwjgl.GL", "bind", [50.0], []),
           n("a.Screen", "draw", [30.0], [4]), n("org.lwjgl.GL", "bind", [30.0], [6]), n("a.Other", "rebind", [20.0], []),
           n("org.lwjgl.GL", "bind", [25.0], [])]
    called = parse(enc(2, 2, enc_str(1, "Render thread") + b"".join(hot) + enc(4, 2, struct.pack("<d", 100.0)) + enc(5, 2, enc_varint(0))))
    who = callers(called["threads"][0], "GL.bind", 1)
    assert who == {("a.World.draw",): 50.0, ("a.Screen.draw",): 30.0}, dict(who)
    out = io.StringIO()
    with redirect_stdout(out):
        callers_report(Path("new.sparkprofile"), called, "GL.bind", 2)
    assert "GL.bind: 80.0% incl" in out.getvalue() and "50.00%  a.World.draw < a.Game.frame" in out.getvalue(), out.getvalue()
    print("\nselftest ok")


def main(argv):
    if "--selftest" in argv:
        return selftest()
    top, only, mod, wanted, depth, paths = 20, None, MOD, None, 4, []
    it = iter(argv)
    for a in it:
        if a == "--top":
            top = int(next(it))
        elif a == "--thread":
            only = next(it)
        elif a == "--mod":
            mod = next(it)
        elif a == "--callers":
            wanted = next(it)
        elif a == "--depth":
            depth = int(next(it))
        else:
            paths.append(Path(a))
    if not paths:
        paths = sorted(PROFILE_DIR.glob("profile-*.sparkprofile"), key=lambda p: p.stat().st_mtime)[-2:]
        if not paths:
            sys.exit(f"no profiles in {PROFILE_DIR}")
    new_path = paths[-1]
    if wanted:
        return callers_report(new_path, parse(new_path.read_bytes()), wanted, depth, top, only)
    old_path = paths[0] if len(paths) > 1 else None
    report(new_path, parse(new_path.read_bytes()), old_path, parse(old_path.read_bytes()) if old_path else None,
           top, only, mod)


if __name__ == "__main__":
    main(sys.argv[1:])
