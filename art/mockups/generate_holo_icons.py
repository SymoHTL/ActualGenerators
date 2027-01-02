"""Every technical item icon and the Logic Pad, as placed and in a hand, in the holo glass style
(the colors and the letters of a map are holo_glass.py's). Run from the repository root:

    python art/mockups/generate_holo_icons.py              check(), then every texture
    python art/mockups/generate_holo_icons.py --selftest   check() on broken pictures, each case red with its own message

The icons come in three families: a module is a hologram over a projector, a machine upgrade a chip
whose pane carries the sign, a card a dark plate with a lit one.

check() asserts what the eye misses:
- every texture is there, sixteen by sixteen, and no pixel is half clear (the item renderer would cut it or draw it whole);
- 90 % of an icon's outline is told from the game's slot and from our windows' dark one (`holo_glass.stands_out`);
- no two items are nearly alike: at least ALIKE of their 256 pixels are clearly different (`holo_glass.apart`);
- all states of one tool share their outline, and each crystal lights it in its own colour;
- the five tiers light one bar more each, and the five crystals, which share one shape, are a step of brightness apart;
- what is held works at the top of the picture or on its upper left, away from the player; the rest of a tool is its handle;
- the pad's pieces are its ring, each pixel once, its corners lie on flat plate, and its narrow sides read plain rim;
- every colour is in art/palette.gpl."""

import json
import math
import sys
from pathlib import Path

from PIL import Image

import holo_glass as holo
from generate_item_mockups import CASING

ROOT = Path(__file__).resolve().parents[2]
TEXTURES = ROOT / "src/main/resources/assets/actualgenerators/textures"
MODELS = ROOT / "src/generated/resources/assets/actualgenerators/models"
PALETTE = ROOT / "art/palette.gpl"

CRYSTALS = ("lead", "nickel", "silver", "lithium", "darmstadtium")
TIERS = ("iron", "gold", "diamond", "netherite", "ultimate")
ALIKE = 60  # pixels of 256 two items must differ in
STEP = 5  # of brightness (CIE L*) between any two crystals
NUMBER_TOP = 9  # the first row the game writes a stack's number in (`item/StackedBar.NUMBER_TOP`)
DARK_FOOT = 45  # the brightness a crystal's foot may have behind that white number


TURN = 16  # pictures until the drop of Exotic Matter is what it was
FRAME_TICKS = 3
SWELLS = 16  # pixels its outline may gain and lose from one picture to the next
# What the Compound Pebble needs beside its three ramps: the glow of its glue, and the two ramps' shade as it is, not deepened as glass.
PRESSED = {"w": holo.LIGHTS["cyan"][2], "W": holo.LIGHTS["cyan"][3], "B": holo.LIGHTS["lonsdaleite"][1], "Q": holo.LIGHTS["darmstadtium"][1]}


def rows(text):
    return text.split()


# ---------------------------------------------------------------- what is held, and the odd ones: metal, light, second light

ITEMS = {
    "wrench": ("housing", "red", "steel", """
................
.........ssss...
........sqqs....
........sqs...s.
........sqqs.ss.
........sqqqsqs.
........sqqqqqs.
.......3ssssss..
.....d323.......
....dbb2........
...dbbba........
..dbbba.........
.dbbba..........
.dbba...........
.aaa............
................"""),
    "linking_tool": ("housing", "cyan", "purple", """
...........dd...
..........dbbc..
.........dbeebc.
.........cbeebc.
..........cbbc..
........3..cc...
.......321......
......321.......
.....321........
....sq1.........
...sqqp.........
..sqqp..........
.sqqp...........
.pqp............
..r.............
................"""),
    "thermal_probe": ("plate", "heat", None, """
............51..
............41..
...5555555551...
..511111111111..
..51aabbbbaa11..
..51abbccbba11..
..51bbcddccb11..
..51bcdeedcb11..
..51bbcddcbb11..
..51aabccbaa11..
..511111111111..
..433333333331..
..43dd34343431..
..133333333331..
...1433333321...
....11111111...."""),
    "hammer": ("gunmetal", "steel", None, """
................
.......55m......
......5545m.....
......54435m....
.....4333334m...
......m233334m..
.......2232334m.
......43222232m.
.....4332m22221.
....43321.1111..
...sr321...1....
..43rq1.........
.4332p..........
33321...........
.mm1............
................"""),
    "filter": ("plate", "cyan", None, """
.55555555555554.
.51111111111113.
.511111G1111113.
.51111GG1444413.
.51G1GG11111113.
.51GGG114441113.
.511G1111111113.
.51111111111113.
.51n111n1111113.
.511n1n11444413.
.5111n111111113.
.511n1n11444113.
.51n111n1111113.
.51111111111113.
.43333333333333.
................"""),
    "config_card": ("plate", "cyan", None, """
..555555555.....
..5h2h2h2h24....
..5i2i2i2i224...
..522222222223..
..511111111113..
..511d1dd1d113..
..51dddddddc13..
..511dd11dc113..
..51dd1111cc13..
..51dd1111cc13..
..511dd11cc113..
..51ddcccccc13..
..511d1cc1c113..
..511111111113..
..433333333333..
................"""),
    # The reach as arcs from a corner of the card.
    "link_range_upgrade": ("plate", "cyan", None, """
...5555555554...
..522222222223..
..51bbbbb11113..
..5111111bb113..
..51cccc111b13..
..511111cc1b13..
..51111111c1b3..
..51ddd111c1b3..
..51111d111cb3..
..51ee11d11cb3..
..51ee11d11cb3..
..511111111113..
..52hi2hi2hi23..
..52hi2hi2hi23..
...3333333333...
................"""),
    # A portal on the same card: every dimension.
    "unbound_link_card": ("plate", "purple", None, """
...5555555554...
..522222222223..
..5111dddd1113..
..511dbbbbc113..
..51dbcccbbc13..
..51dcbbbcbc13..
..51dbbeebcc13..
..51dbceebbc13..
..51dbcbbbcc13..
..51dbbcccbc13..
..511cbbbbc113..
..5111cccc1113..
..52hi2hi2hi23..
..52hi2hi2hi23..
...3333333333...
................"""),
    # The ground from above, its lines of height closing round the spot to drill: the ore it is for is drawn there, eight by
    # eight at (4, 4), by the game (`client/OreMapDecorator`).
    "ore_map": ("housing", "orange", None, """
................
.45555555555553.
.23333333333331.
..dbbaaaaaaabd..
..dbaabbbbaaad..
..daabaaaabaad..
..dabaaccaabad..
..dabaceecabac..
..cabaceecabac..
..cabaaccaabac..
..caabaaaabaac..
..caaabbbbaabc..
..cbaaaaaaabbc..
.45555555555553.
.23333333333331.
................"""),
    "containment_cell": ("housing", "violet", None, """
.11..........11.
1551dddddddd1551
1541aaaaaaaa1541
.11aaaaaaaaaa11.
..daaaaaaaaaad..
..daaabddbaaad..
..daad0000daad..
..daab0000baad..
..deee0000eeed..
..daab0000baad..
..daad0000daad..
..daaabddbaaad..
.11aaaaaaaaaa11.
1555555555555551
1433333cc3333321
.11111111111111."""),
    "slingshot": ("gunmetal", "violet", None, """
................
.455........455.
.344........444.
.334........433.
.233........332.
.233........332.
.233........332.
..233......332..
...233....332...
....23333332....
.....122221.....
......srq.......
......srq.......
......srq.......
......rqp.......
......ppp......."""),
    # Pieces of the stone and of the metal pressed together until they fit, and the glue that glows between them.
    "compound_pebble": ("housing", "lonsdaleite", "darmstadtium", """
................
................
.....ppppppp....
...ppttssWddpp..
..peWssssWccccp.
.peddWssrccccwp.
peddddWwcwccwccp
pWWWdwccccwwwBBp
pssrwwwcccwQQwwp
prrwrrwccBwQQQQp
prrwrrrwwwwQQQp.
.pwrrrQwBBBwwQp.
..prQQwBBBBBpp..
...ppwwBBBpp....
.....ppppp......
................"""),
    "circuit_board": ("housing", "green", None, """
................
dddddddddddddddd
daaaaaaaaaaaaaaa
dacccahahahaeaca
dacaah3333haccca
daeah322221aacaa
dacaa31ed12hacca
daccah1dc12aaeca
dacaa322221haaca
daeaah1111aaccca
dacccahahahacaea
daaaaaaaaaaaaaaa
aaaaaaaaaaaaaaaa
.hiahiahiahiahi.
.HHaHHaHHaHHaHH.
................"""),
    # A bar with its poles and its field, so that it is not the Magnet Module's horseshoe.
    "magnet": ("plate", "red", "blue", """
................
...5555555555...
.55..........55.
................
.dddddddsssssss.
.dbbbbbaqqqqqqr.
.d6aa6aaqq66ppr.
.d66a6aaq6ppppr.
.d6a66aaqp6pppr.
.d6aa6aaqpp6ppr.
.d6aa6aaq66pppr.
.cccccccrrrrrrr.
................
.55..........55.
...5555555555...
................"""),
    # A rod of glass in steel caps, and the flash a particle leaves in it.
    "scintillator_crystal": ("housing", "cyan", "yellow", """
............53..
...........5433.
..........14332.
.........1c13321
........dccb1221
.......drbbb111.
......dssbxx1...
.....dsttsrxa...
....drsttsbba...
...dccbssxaa....
.51ccbbrcaa.....
5541bbxxa.......
54331xxa........
.33321a.........
..3321..........
...21..........."""),
}

# ---------------------------------------------------------------- tools and crystals that take a crystal's light

DRILL = """
..........da....
.........dba....
........dba.....
.......dba.ee...
......dba...d.da
.....dba.ee..dba
.....da...d.dba.
.....dba...dba..
.....cdba.dba...
....34bbcbba....
....3422aaa.....
...4311.........
..431...........
.431............
431.............
.1.............."""
CUTTER = """
................
..........cddd..
.........cddee..
........cdde5m..
.......cdde1m...
......cdde1443..
.....cdde144m...
....cdde1443m...
...bcde1443m....
..55dd1443m.....
...441443m......
..544343m.......
.43cd33m........
3332mmm.........
.mmm............
................"""
CASTER = """
.........51.....
........541..ee.
.......5431ceee.
......5431eeee..
.....5431cec1c..
....543111e11141
....431c1cec1431
...541eeeee1431.
..544cec1c1431..
.54433e111431...
544ee3211431....
44eed222111.....
433d22211.......
13322241........
.1222111........
..1111112......."""
TOOLS = {"tuning_drill": ("housing", DRILL), "arc_cutter": ("gunmetal", CUTTER), "arc_caster": ("plate", CASTER)}
CRYSTAL = """
.......00.......
......0dc0......
.....0cdeb0.....
.....0cdeb0.....
....0ccdebb0....
....0ccddbb0....
...0bccddbba0...
...0bccddbba0...
...0bccddbba0...
...050cddb040...
...0550cb0430...
...0555044430...
....05544330....
.....054330.....
......0000......
................"""

# Empty, an arc plays between the jaws; holding, a crystal stands there. The clip and its bar never change.
COUPLER = """
................
..33........33..
.3121......3121.
.31deb.dd.bed21.
.3121.dddd.3121.
.31deb.cc.bed21.
.3121......3121.
.3121......3121.
.31213333333121.
.31111111111121.
.31dddddddddc21.
.31dbeebbbbbc21.
.31cbbbbbbbbc21.
.31cccccccccc11.
..111111111111..
................"""
# The same, for its slot in Curios while that is empty: that mod's empty slots are one grey outline each.
EMPTY_SLOT = """
................
..00........00..
.0..0......0..0.
.0..0..00..0..0.
.0..0.0..0.0..0.
.0..0......0..0.
.0..0......0..0.
.0..0......0..0.
.0...000000...0.
.0............0.
.0..00000000..0.
.0..0......0..0.
.0..00000000..0.
.0............0.
..000000000000..
................"""
EMPTY_GREY = (85, 85, 85, 255)
HELD = """
..dc..
.cdeb.
ccdebb
ccddbb
bcddba
50db04
550043
.5433."""

# ---------------------------------------------------------------- the machines' upgrades

CHIP = """
................
..333333333332..
.31111111111121.
.31dddddddddc21.
331d########c211
.31d########c21.
331d########c211
.31d########c21.
.31d########c21.
331d########c211
.31d########c21.
331d########c211
.31cccccccccc21.
.32222222222221.
..111111111111..
................"""
CHIPS = {
    "speed_upgrade": ("orange", "bbbbbbbb edbbddbb bedbbddb bbedbbdd bbedbbdd bedbbddb edbbddbb bbbbbbbb"),
    "energy_upgrade": ("cyan", "bbbbbeeb bbbbeebb bbbeebbb bbeeeeeb bbbbeebb bbbeebbb bbeebbbb bbebbbbb"),
    "overclock_upgrade": ("purple", "bbbeebbb bbeeeebb beeeeeeb eebeebee bbbeebbb bbbeebbb bbbddbbb bbbddbbb"),
    "stack_upgrade": ("green", "bbeeeebb eeeeeeee dbeeeebd bdbbbbdb cbddddbc bcbbbbcb bbccccbb bbbbbbbb"),
}

# ---------------------------------------------------------------- the modules: twelve rows of hologram over the projector

PROJECTOR = """
................
.....3deed1.....
....32222221....
.....111111....."""
MODULES = {
    "sight": ("lime", """
................
.....dddddd.....
...ddxxxxxxdd...
..dbbbddddbbba..
.dxxxdeeddaxxxa.
dbbbbdeeddabbbba
dxxxxddddaaxxxxa
.dbbbaddaabbbba.
..dxxxaaaaxxxa..
...aabbbbbbaa...
.....aaaaaa.....
................"""),
    "breather": ("blue", """
..........ddd...
.........debbd..
.........dbbba..
...dddd..dbbba..
..dbbbbd..aaa...
.dbeebbbd.......
.dbebbbba..dd...
.dbbbbbba.deba..
.dbbbbbba.dbba..
..dbbbba...aa...
...aaaa.........
................"""),
    "flight": ("white", """
.............dd.
..........dddbd.
.......dddbbbba.
.....ddbbbbbba..
....dbbbbbaaddd.
...dbbbaaddbbba.
..dbbbddbbbbba..
..dbbbbbbaaddd..
..dbbbaaddbbba..
..dbbbbbbbbba...
..abbbbbbaaa....
...aaaaaa......."""),
    "servo": ("cyan", """
..ddd...ddd.....
..dbba..dbba....
...dxxa..dxxa...
....dbba..dbba..
.....dxxa..dxxa.
......dbba..dbba
.....dxxa..dxxa.
....dbba..dbba..
...dxxa..dxxa...
..dbba..dbba....
..aaa...aaa.....
................"""),
    "damper": ("pink", """
..dddddddddddd..
..aaaaaaaaaaaa..
........ddddd...
...dddddbbbba...
...abbbbaaaa....
....aaaaddddd...
...dddddbbbba...
...abbbbaaaa....
....aaaaddddd...
...dddddbbbba...
...abbbbaaaa....
..dddddddddddd.."""),
    "booster": ("yellow", """
.......dd.......
......dbba......
.....dbbbba.....
.....dxeexa.....
.....dbeeba.....
.....dxxxxa.....
....ddbbbbaa....
...dbdxxxxaba...
...dbdbbbbaba...
...aa.dccd.aa...
......eeee......
.......ee......."""),
    "magnet": ("magnet", """
..555......555..
..535......535..
..555......555..
..dxc......dxc..
..dbc......dbc..
..dxc......dxc..
..dbbc....dbbc..
..dxxxcddcxxxc..
...cbebbbbbbc...
....cxxxxxxc....
.....cccccc.....
................"""),
    "wide_field": ("teal", """
..dddadddaddda..
..dxxadxxadxxa..
..dbbadbbadbba..
..aaaaaaaaaaaa..
..dddaeeeeddda..
..dxxaeeeedxxa..
..dbbaeeeedbba..
..aaaaeeeeaaaa..
..dddadddaddda..
..dxxadxxadxxa..
..dbbadbbadbba..
..aaaaaaaaaaaa.."""),
    "induction": ("heat", """
.......d........
.......dd.......
......dabd......
...d..dabba.....
...dd.daaxa.d...
..dabddabbbdba..
..daxxddxxxxxa..
..dabbdedbbbba..
..daxdeeedxxxa..
..dabdeeeedbba..
...aaxdeedxxa...
....aaaaaaaa...."""),
    "seeder": ("green", """
..ddd......ddd..
.dxxxd....dxxxa.
.dbebbd..dbebba.
.dxxexa..dxexxa.
..abbebadbebba..
...aaxxdaxxaa...
.....aadbaa.....
.......da.......
.......da.......
...ddddddddda...
...abbbbbbbba...
....aaaaaaaa...."""),
    "live_edge": ("lead", """
.......d........
......dcb.......
......dcb.......
.ee...dcba...ee.
.ee.e.dcba.e.ee.
...e.edcbae.e...
......dcba......
......dcba......
...ddddddddda...
...aaaadbaaaa...
......dcba......
......aaaa......"""),
    "focus": ("red", """
.......dd.......
.....dddddd.....
...ddaaddaadd...
...da..dd..ad...
..da........ad..
.dddd..ee..dddd.
.dddd..ee..dddd.
..da........ad..
...da..dd..ad...
...ddaaddaadd...
.....dddddd.....
.......dd......."""),
    "stun": ("violet", """
...dddddddddd...
..dxxxxxxxxxxa..
..dbebebbebeba..
..dxxexxxxexxa..
..dbebebbebeba..
..dxxxxxxxxxxa..
..dbbbbbbbbbba..
..dxxxeeeexxxa..
..dbbebbbbebba..
..dxxxxxxxxxxa..
...aaaaaaaaaa...
................"""),
    "uplink": ("cyan", """
..........ddda..
.........aaadda.
.dd......dda.dda
.abd......dda.da
.abbd...ee.da.da
.axxxd.eee.da...
.abbbbdee.......
.axxxxxed.......
..abbbbbbd......
..aaxxxxxxd.....
...aaabbbbbd....
.....aaaaaa....."""),
    "feeder": ("orange", """
.........dddd...
.......ddbbbbd..
......dbeebbbbd.
.....dbebbbbcba.
.....dbbbbbbcba.
.....dbbbbbbcba.
.....dbbbbccba..
.....dabccbba...
.dd.eeaaaaaa....
deede...........
.deed...........
..dd............"""),
    "purifier": ("steel", """
................
....eeeeeeee....
..deeeeeeeeeed..
.dbdeeeeeeeedba.
.dbbddddddddbba.
.daxbbbbbbbbxaa.
..dbxbbbbbbxba..
..dbxbbbbbbxba..
..dbxbbbbbbxba..
...dbxbbbbxba...
...dbbbbbbbba...
....aaaaaaaa...."""),
    # A Totem of Undying: the module saves from death. Its id is from when it gave yellow hearts.
    "shield": ("yellow", """
....dddddddd....
...dcccccccca...
...dcaaccaaca...
...dcaecceaca...
...dcccbbccca...
.ddddcbbbbcaaaa.
.dcccccccccccca.
.dccbbccccbbcca.
..aaadccccaaaa..
.....dcbbca.....
......dcca......
.......aa......."""),
    "long_reach": ("green", """
................
...dddd.........
da.dcccd....eeee
da.dccccdddddbba
da.dcccccccceaxa
da.dcccaaaaadbba
da.dccca....aaaa
da.dcaaa........
da.dccca........
da.dcaa.........
...aaaa.........
................"""),
    "fins": ("teal", """
..........ddd...
..dddd...dbbba..
.dbbbbdd.dbbba..
.daaabbbd.aaa...
.....abbbd......
....dbbbbbbdd...
..ddbbbbbbbbba..
.dbbbaaaaaaaaa..
..aaa...........
.dd...dd...dd...
deeeddeeeddeeedd
.aaaaaaaaaaaaaa."""),
    "heat_guard": ("red", """
e.......dd......
.ea.....dbd.....
..ea...dbba.....
...ea..dbbba....
..d.ea.dbbbba...
..dd.ea.bbbbba..
.dbbd.ea.bbbba..
.dbbbb.ea.bbba..
.dbbbbe.ea.bba..
.abbbee..ea.ba..
..abbee...ea....
...aaaaa...ea..."""),
    "spring": ("lime", """
......dd.....dd.
.....dbba....aa.
....dbbbba......
...dbbbbbba..dd.
..dbbbbbbbba.aa.
..aaadbbaaaa....
.....dbba....dd.
.....dbba....aa.
.....dbba.......
.....dbba....dd.
.....aaaa....aa.
................"""),
    "soft_soles": ("violet", """
..dddddd........
..dbbbba.e...e..
..daaaaa..e.e...
..dbbbba...e....
..dbbbba..e.e...
..daaaba.e...e..
..dbbabbdd......
..dbbbabbbdd....
..dbbbbbbbbba...
..dbbbbbbbbba...
..eeeeeeeeeee...
...aaaaaaaaa...."""),
}


# ---------------------------------------------------------------- the pictures

# Where the pouch of the slingshot is: at rest, and in the three pictures of one that is drawn, towards the player.
POUCH = {None: (7, 5), 0: (9, 7), 1: (11, 10), 2: (13, 13)}
FORK_ENDS = ((2, 2), (13, 2))


def slingshot(drawn_to=None):
    """The fork over its band; drawn, there is something in the pouch."""
    metal, light, second, text = ITEMS["slingshot"]
    letters = holo.table(metal, light, second)
    image = Image.new("RGBA", (holo.SIZE, holo.SIZE), holo.CLEAR)
    px, py = POUCH[drawn_to]
    for x, y in FORK_ENDS:
        steps = max(abs(px - x), abs(py - y))
        for step in range(steps + 1):
            image.putpixel((x + round((px - x) * step / steps), y + round((py - y) * step / steps)), letters["c"] + (255,))
    fork = holo.painted(rows(text), letters)
    image.paste(fork, (0, 0), fork)
    for x, y, letter in ((-1, 0, "b"), (0, 0, "b"), (1, 0, "b"), (-1, 1, "a"), (0, 1, "a"), (1, 1, "a")) if drawn_to is None else (
            (-1, -1, "d"), (0, -1, "e"), (1, -1, "c"), (-1, 0, "d"), (0, 0, "1"), (1, 0, "1"), (-1, 1, "b"), (0, 1, "b"), (1, 1, "b")):
        image.putpixel((px + x, py + y), letters[letter] + (255,))
    return image


def bars(step):
    """A tier's screen: five bars like a signal's strength, `step` of them lit."""
    grid = [list(row) for row in [".44444444444444.", *["4111111111111112"] * 14, ".22222222222222."]]
    for bar in range(5):
        x, top = 1 + 3 * bar, 10 - 2 * bar
        for y in range(top, 14):
            grid[y][x:x + 2] = "32" if bar >= step else "ed" if y == top else "dc"
    return ["".join(row) for row in grid]


def chip(glass):
    glass = glass.split()
    return [row.replace("#" * 8, glass[y - 4]) if "#" in row else row for y, row in enumerate(rows(CHIP))]


def tool(name, light):
    metal, text = TOOLS[name]
    return holo.painted(rows(text), holo.table(metal, light))


def coupler(crystal=None):
    image = holo.painted(rows(COUPLER), holo.table("housing", "cyan"))
    if crystal:
        image.paste(holo.painted(rows(HELD), holo.table("ceramic", crystal)), (5, 0))
    return image


def empty_slot():
    image = Image.new("RGBA", (holo.SIZE, holo.SIZE), holo.CLEAR)
    for y, row in enumerate(rows(EMPTY_SLOT)):
        for x, letter in enumerate(row):
            if letter == "0":
                image.putpixel((x, y), EMPTY_GREY)
    return image


def rainbow(share):
    """A light's ramp, `share` of the way round from violet over pink and cyan back to violet. Whole ramps, so every shade is one of ours."""
    ramps = [holo.LIGHTS[name] for name in ("violet", "pink", "cyan")]
    return ramps[round(share * len(ramps)) % len(ramps)]


def exotic_matter(tick):
    """A drop that keeps neither its shape nor its color: at `tick` of TURN its edge has swelled elsewhere and the colors have run on."""
    turn = 2 * math.pi * tick / TURN
    image = Image.new("RGBA", (holo.SIZE, holo.SIZE), holo.CLEAR)
    places = [(x, y) for y in range(holo.SIZE) for x in range(holo.SIZE)]
    for x, y in places:
        dx, dy = x + .5 - 8, y + .5 - 8
        angle = math.atan2(dy, dx)
        reach = 5.5 + .8 * math.sin(3 * angle + turn) + .6 * math.sin(2 * angle - turn)
        if math.hypot(dx, dy) <= reach:
            lit = (-dx - dy) / (reach * math.sqrt(2))
            ramp = rainbow((dx - dy) / 32 + .25 * math.sin(dx * .55 + turn) * math.cos(dy * .5 - turn) + tick / TURN)
            image.putpixel((x, y), ramp[4 if lit > .62 else 3 if lit > .2 else 2 if lit > -.45 else 1] + (255,))
    there = holo.seen(image)
    for x, y in set(places) - there:
        if {(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)} & there:
            image.putpixel((x, y), holo.LIGHTS["violet"][0] + (255,))
    return image


def moving():
    """Every texture that moves, by its path, as its pictures one after the other."""
    return {"item/exotic_matter": [exotic_matter(tick) for tick in range(TURN)]}


def drawn():
    """Every texture by its path under textures/."""
    out = {}
    for name, (metal, light, second, text) in ITEMS.items():
        letters = holo.table(metal, light, second)
        letters.update(PRESSED if name == "compound_pebble" else {})
        if name == "wrench":
            letters["q"] = holo.ramp("2B394A")[0]  # deeper than the steel's own glass, or the head is one grey
        out[f"item/{name}"] = holo.painted(rows(text), letters)
    for name, frames in moving().items():
        out[name] = frames[0]
    out["item/slingshot"] = slingshot()
    for stage in range(3):
        out[f"item/slingshot/pulling_{stage}"] = slingshot(stage)
    for name in TOOLS:
        out[f"item/{name}"] = tool(name, "out")
        for crystal in CRYSTALS:
            out[f"item/{name}/{crystal}_flux_crystal"] = tool(name, crystal)
    out["item/flux_coupler"] = coupler()
    out["slot/empty_flux_coupler_slot"] = empty_slot()
    for crystal in CRYSTALS:
        out[f"item/flux_coupler/holding_{crystal}_flux_crystal"] = coupler(crystal)
        out[f"item/{crystal}_flux_crystal"] = holo.painted(rows(CRYSTAL), holo.table("ceramic", crystal))
    for step, tier in enumerate(TIERS, 1):
        out[f"item/{tier}_tier_upgrade"] = holo.painted(bars(step), holo.table("plate", tier))
    for name, (light, glass) in CHIPS.items():
        out[f"item/{name}"] = holo.painted(chip(glass), holo.table("housing", light))
    for name, (light, text) in MODULES.items():
        out[f"item/{name}_module"] = holo.painted(rows(text) + rows(PROJECTOR), holo.table("housing", light))
    out["block/logic_pad"], out["block/logic_pad_off"] = pad_base(), pad_off()
    for name, spots in pad_parts().items():
        mask = Image.new("RGBA", (holo.SIZE, holo.SIZE), holo.CLEAR)
        for (x, y), grey in spots.items():
            mask.putpixel((PAD_AT + x, PAD_AT + y), (grey, grey, grey, 255))
        out[f"block/{name}"] = mask
    return out


# ---------------------------------------------------------------- the Logic Pad

# The ring, twelve by twelve at (2, 2) of the texture: x, y and z are its body, which the pad's model tints by
# channel, 0 and 1 its outline, its unlit eye and the screws. The corners round the screws are red while the pad
# waits for redstone; a tint of the plate's own color hides them.
PAD_RING = rows("""
0...0000...0
..00xxxx00..
.0xxyyyyxx0.
.0xyz11zyx0.
0xyy1001yyx0
0xyz1001zyx0
0xyz1001zyx0
0xyy1001yyx0
.0xyz11zyx0.
.0xxyyyyxx0.
..00xxxx00..
0...0000...0""")
PAD_AT = 2
PAD_EYE = [(x, y) for y in range(4, 8) for x in (5, 6)]
PAD_CORNERS = [(1, 0), (0, 1), (1, 1), (10, 0), (11, 1), (10, 1), (0, 10), (1, 11), (1, 10), (11, 10), (10, 11), (10, 10)]
PAD_GREY = {"x": 168, "y": 212, "z": 255}  # a tint multiplies, so what it colours is grey
# Sixteen pieces, one a channel when a pad is on all of them; fewer channels share the ring (the rule is
# `logistics/PadLook.wedgeChannel`).
PAD_WEDGES = 16
PAD_FIRST_CHANNEL = (249, 255, 254)  # white dye, `PadLook.ringColour(0)`: the pad in a hand is a pad on that channel


def pad_wedge(x, y, wedges=PAD_WEDGES):
    """Which wedge of the ring a pixel lies in, clockwise from the top."""
    angle = math.degrees(math.atan2(x - 5.5, 5.5 - y)) % 360
    return int(angle * wedges // 360) % wedges


def pad_body():
    """Every pixel of the ring's body with its grey: (x, y) -> shade."""
    return {(x, y): PAD_GREY[letter] for y, row in enumerate(PAD_RING) for x, letter in enumerate(row) if letter in PAD_GREY}


def pad_parts(wedges=PAD_WEDGES):
    """The overlays the pad's model lays over the plate and tints, by texture name: the wedges of the ring and the corners."""
    parts = {f"logic_pad_wedge_{wedge}": {at: grey for at, grey in pad_body().items() if pad_wedge(*at, wedges) == wedge}
             for wedge in range(wedges)}
    parts["logic_pad_corners"] = {at: 255 for at in PAD_CORNERS}
    return parts


def pad_plate():
    """The plate with nothing on it, the side of a pad that lies against its machine: a flat face in a plain rim, which the
    pad's narrow sides read."""
    image = Image.new("RGBA", (holo.SIZE, holo.SIZE), CASING[3] + (255,))
    image.paste(CASING[2] + (255,), (PAD_AT, PAD_AT, 14, 14))
    return image


def pad_with(light):
    """The plate with the ring's body in one colour, its grey times that."""
    image = pad_plate()
    for y, row in enumerate(PAD_RING):
        for x, letter in enumerate(row):
            if letter in "01":
                image.putpixel((PAD_AT + x, PAD_AT + y), CASING[int(letter)] + (255,))
    for (x, y), grey in pad_body().items():
        image.putpixel((PAD_AT + x, PAD_AT + y), tuple(channel * grey // 255 for channel in light) + (255,))
    return image


def pad_base():
    """The Logic Pad in a hand: the placed pad on the first channel."""
    return pad_with(PAD_FIRST_CHANNEL)


def pad_off():
    """The placed pad on no channel, what its overlays lie on: a renderer that knows no tint still shows a pad."""
    return pad_with(CASING[2])


def pad_check(wedges=PAD_WEDGES, parts=None):
    """The wedges are the ring, each pixel once, none empty and the four quarters alike; the corners lie on flat plate."""
    parts = parts or pad_parts(wedges)
    rings = [parts[f"logic_pad_wedge_{n}"] for n in range(wedges)]
    assert sorted(at for ring in rings for at in ring) == sorted(pad_body()), "the pad's wedges do not cover its ring once each"
    quarters = [sum(len(rings[quarter * wedges // 4 + n]) for n in range(wedges // 4)) for quarter in range(4)]
    assert all(rings) and max(quarters) - min(quarters) <= 1, f"the pad's wedges are uneven: {quarters}"
    for x, y in parts["logic_pad_corners"]:
        assert PAD_RING[y][x] == ".", f"the pad's corner pixel {x}, {y} does not lie on flat plate"


# ---------------------------------------------------------------- check()

def model(name):
    return json.loads((MODELS / f"{name}.json").read_text())


def shown(textures, name, size=holo.SIZE):
    """An item as a slot shows it: the pad is a slab, everything else its picture."""
    return holo.slab(textures[name], size, model("block/logic_pad_item")) if name == "block/logic_pad" else textures[name]


def lit(textures, name):
    """What of a tool works: the pixels two crystals light differently, or the glass of a tool that takes none."""
    if name.rpartition("/")[2] in TOOLS:
        one, other = (textures[f"{name}/{crystal}_flux_crystal"] for crystal in ("lead", "silver"))
        return {at for at in holo.seen(one) if one.getpixel(at) != other.getpixel(at)}
    item = name.rpartition("/")[2]
    metal, light, second, _ = ITEMS[item]
    letters = holo.table(metal, light, second)
    works = {letters[letter] + (255,) for letter in WORKS_WITH[item]}
    return {at for at, colour in holo.pixels(textures[name]).items() if colour in works}


WORKS_WITH = {"wrench": "s", "linking_tool": "bcde", "hammer": "5", "slingshot": "abc"}  # the letters of the working end
HANDHELD = (*WORKS_WITH, *TOOLS)


def check(textures=None, light=None, parts=None, models=model, films=None):
    textures, light = textures or drawn(), light or holo.LIGHTS
    for name, frames in (films or moving()).items():
        for n, frame in enumerate(frames):
            following = frames[(n + 1) % len(frames)]
            swelled, change = len(holo.seen(frame) ^ holo.seen(following)), holo.apart(frame, following)
            assert swelled <= SWELLS, f"the outline of {name} jumps by {swelled} pixels from picture {n} to the next"
            assert 4 <= change <= 60, f"{name} moves by {change} pixels from picture {n} to the next"
            for slot, ground in (("the game's", holo.VANILLA), ("our dark", holo.DARK)):
                share = holo.stands_out(frame, ground)
                assert share >= .9, f"only {share:.0%} of the outline of picture {n} of {name} stands out on {slot} slot"
    for name, image in textures.items():
        assert image.size == (holo.SIZE, holo.SIZE), f"{name} is {image.size}"
        clear = [colour for colour in holo.pixels(image).values() if colour[3] not in (0, 255)]
        assert not clear, f"{name} has {len(clear)} half-clear pixels"

    items = {name: shown(textures, name) for name in textures if name.startswith("item/") or name == "block/logic_pad"}
    for name, image in items.items():
        # A crystal's foot is dark for the number's sake and melts into our dark slot: there the glass over it is
        # what is seen, and its side in the shade is under that contrast on the three darker ones.
        to, least = (NUMBER_TOP, .7) if family(name) == "crystals" else (holo.SIZE, .9)
        for slot, ground, to, least in (("the game's", holo.VANILLA, holo.SIZE, .9), ("our dark", holo.DARK, to, least)):
            share = holo.stands_out(image, ground, to=to)
            assert share >= least, f"only {share:.0%} of the outline of {name} stands out on {slot} slot"

    names = list(items)
    for n, name in enumerate(names):
        for other in names[n + 1:]:
            if family(name) != family(other):
                apart = holo.apart(items[name], items[other])
                assert apart >= ALIKE, f"{name} and {other} are nearly alike: {apart} pixels apart"

    for name in (*TOOLS, "flux_coupler"):
        states = {at: image for at, image in textures.items() if at.startswith(f"item/{name}/")}
        assert len({frozenset(holo.seen(image)) for image in states.values()}) == 1, f"the {name}'s outline changes with its crystal"
        if name in TOOLS:
            assert holo.seen(textures[f"item/{name}"]) == holo.seen(next(iter(states.values()))), f"the empty {name} has another outline"
        states[f"item/{name}"] = textures[f"item/{name}"]
        for one in states:
            for two in states:
                apart = holo.apart(states[one], states[two])
                assert one == two or apart >= 12, f"{one} and {two} look the same: {apart} pixels apart"

    for step, tier in enumerate(TIERS, 1):
        image, low = textures[f"item/{tier}_tier_upgrade"], light[tier][2]
        got = sum(image.getpixel((2 + 3 * bar, 12))[:3] == low for bar in range(5))
        assert got == step, f"the {tier} tier lights {got} bars instead of {step}"
    glass = {}
    for crystal in CRYSTALS:
        image, shades = textures[f"item/{crystal}_flux_crystal"], light[crystal][:4]
        values = [holo.lightness(colour) for *colour, there in holo.pixels(image).values() if there and tuple(colour) in shades]
        glass[crystal] = sum(values) / len(values) if values else 0
    order = sorted(glass, key=glass.get)
    for dark, bright in zip(order, order[1:]):
        step = glass[bright] - glass[dark]
        assert step >= STEP, f"the crystals {dark} and {bright} are told apart by their colour alone, {step:.1f} of brightness apart"

    for crystal in CRYSTALS:
        image = textures[f"item/{crystal}_flux_crystal"]
        foot = [at for at in holo.seen(image) if at[1] >= NUMBER_TOP and image.getpixel(at)[:3] not in light[crystal]]
        dark = max(holo.lightness(image.getpixel(at)[:3]) for at in foot)
        assert dark <= DARK_FOOT, f"the foot of a {crystal} crystal is as bright as {dark:.0f} under a stack's number"

    for name in HANDHELD:
        spots = lit(textures, f"item/{name}")
        lean, height = sum(x + y - 15 for x, y in spots) / len(spots), sum(y - x for x, y in spots) / len(spots)
        assert lean <= 0, f"what the {name} works with looks at the player: {lean:.1f}"
        assert height < 0, f"the {name} is held by its working end"
    for name in (*ITEMS, *TOOLS):
        parent = models(f"item/{name}")["parent"].removeprefix("minecraft:")
        assert parent == ("item/handheld" if name in HANDHELD else "item/generated"), f"the {name} is held as {parent}"
    blade = lit(textures, "item/arc_cutter")
    assert sum(x + y > 15 for x, y in blade) <= len(blade) / 10, "the Arc Cutter's blade looks at the player"

    pad_check(parts=parts)
    pad, masks = textures["block/logic_pad"], [f"block/{name}" for name in pad_parts()]
    rim = {pad.getpixel((x, y)) for x in range(16) for y in range(16) if min(x, y) < 2 or max(x, y) > 13}
    assert rim == {CASING[3] + (255,)}, "the pad's narrow sides read more than plain rim"
    (box,) = models("block/logic_pad_item")["elements"]
    for side in ("up", "down", "east", "west"):
        u0, v0, u1, v1 = box["faces"][side].get("uv") or holo.own_uv(side, box["from"], box["to"])
        assert max(u0, u1) <= 2 or max(v0, v1) <= 2, f"the {side} side of the pad in a hand reads its ring"
    for name in masks:
        assert all(red == green == blue for red, green, blue, there in holo.pixels(textures[name]).values() if there), f"{name} is no grey mask"

    known = {tuple(map(int, line.split()[:3])) for line in PALETTE.read_text().splitlines() if line[:3].strip().isdigit()}
    for ramp, shades in {**light, **{f"the metal {name}": metal for name, metal in holo.METALS.items()},
                         "copper": holo.COPPER, "the grip": holo.GRIP, "a mark": [holo.RIM, holo.YES, holo.NO]}.items():
        assert set(shades) <= known, f"{ramp} is not in art/palette.gpl"
    return textures


def family(name):
    """The item a picture is a state of: its own name, but one for the tiers and one for the crystals."""
    item = name.split("/")[1]
    return "tiers" if item.endswith("_tier_upgrade") else "crystals" if item.endswith("flux_crystal") else item


def selftest():
    def put(name, change):
        def make():
            textures = drawn()
            textures[name] = change(textures)
            return {"textures": textures}
        return make

    def dot(name, at, colour):
        def change(textures):
            image = textures[name].copy()
            image.putpixel(at, colour)
            return image
        return change

    def flipped(tool_name, *turns):
        def make():
            textures = drawn()
            for name in [name for name in textures if tool_name in name]:
                for turn in turns:
                    textures[name] = textures[name].transpose(turn)
            return {"textures": textures}
        return make

    def missing():
        textures = drawn()
        textures.pop("item/filter")
        return {"textures": textures}

    def same_bars():
        textures = drawn()
        textures["item/gold_tier_upgrade"] = holo.painted(bars(1), holo.table("plate", "gold"))
        return {"textures": textures}

    def two_as_bright():
        """Ramps on which nickel and silver are as bright as each other."""
        old = {"nickel": "0A3A28 24965C 56CC84 B0F4C4 F2FFF4", "silver": "4A280A C47C20 EEB24C FFE4A2 FFFAEC"}
        new = {name: holo.LIGHTS[name] for name in old}
        holo.LIGHTS.update({name: holo.ramp(text) for name, text in old.items()})
        try:
            return {"textures": drawn(), "light": dict(holo.LIGHTS)}
        finally:
            holo.LIGHTS.update(new)

    def short_wedge():
        parts = pad_parts()
        parts["logic_pad_wedge_3"].popitem()
        return {"parts": parts}

    def corner_on_the_ring():
        parts = pad_parts()
        parts["logic_pad_corners"][5, 2] = 255
        return {"parts": parts}

    def modelled(name, change):
        def models(asked):
            found = model(asked)
            if asked == name:
                change(found)
            return found
        return lambda: {"models": models}

    white = (255, 255, 255, 255)
    cases = [
        ("the textures as they are", dict, None),
        ("a texture of the wrong size", put("item/filter", lambda t: Image.new("RGBA", (32, 16))), "is (32, 16)"),
        ("a half-clear pixel", put("item/filter", dot("item/filter", (5, 5), (255, 0, 0, 128))), "half-clear"),
        ("an icon lost on the game's slot", put("item/filter", lambda t: Image.new("RGBA", (16, 16), (0x80, 0x88, 0x90, 255))), "on the game's slot"),
        ("an icon lost on the dark slot", put("item/filter", lambda t: Image.new("RGBA", (16, 16), (0x1A, 0x1D, 0x24, 255))), "on our dark slot"),
        ("two items alike", put("item/magnet_module", lambda t: t["item/magnet"]), "nearly alike"),
        ("a tool that grows with its crystal", put("item/arc_cutter/silver_flux_crystal", dot("item/arc_cutter/silver_flux_crystal", (0, 0), white)),
         "outline changes"),
        ("an empty tool of another shape", put("item/arc_cutter", dot("item/arc_cutter", (0, 0), white)), "has another outline"),
        ("a tool that hides its crystal", put("item/arc_cutter/silver_flux_crystal", lambda t: t["item/arc_cutter/nickel_flux_crystal"]), "look the same"),
        ("two tiers with as many bars", same_bars, "lights 1 bars instead of 2"),
        ("two crystals as bright as each other", two_as_bright, "by their colour alone"),
        ("a crystal with a white foot", put("item/lead_flux_crystal", lambda t: holo.painted(rows(CRYSTAL), {
            **holo.table("ceramic", "lead"), "5": (255, 255, 255)})), "is as bright as 100"),
        ("a crystal with one grey pixel in its foot", put("item/lead_flux_crystal", dot("item/lead_flux_crystal", (7, 13), (0xA0, 0xA0, 0xA0, 255))),
         "is as bright as"),
        ("a crystal whose glass is lost on the dark slot", put("item/lead_flux_crystal", lambda t: Image.new("RGBA", (16, 16), (0x1A, 0x1D, 0x24, 255))),
         "on our dark slot"),
        ("a cutter with its blade towards the player", flipped("arc_cutter", Image.TRANSPOSE, Image.ROTATE_180), "looks at the player"),
        ("a wrench held by its head", flipped("wrench", Image.ROTATE_180), "held by its working end"),
        ("a hammer held like a clock", modelled("item/hammer", lambda found: found.update(parent="item/generated")), "is held as"),
        ("a picture that stands still", lambda: {"films": {"item/exotic_matter": [exotic_matter(0)] * TURN}}, "moves by 0 pixels"),
        ("a picture that jumps where it begins again", lambda: {"films": {"item/exotic_matter": moving()["item/exotic_matter"][:TURN // 2]}}, "jumps by"),
        ("a picture of something else among them", lambda: {"films": {"item/exotic_matter": [*moving()["item/exotic_matter"][1:], drawn()["item/filter"]]}},
         "jumps by"),
        ("a wedge with a pixel less", short_wedge, "do not cover"),
        ("a corner on the ring", corner_on_the_ring, "flat plate"),
        ("a pad with a mark on its rim", put("block/logic_pad", dot("block/logic_pad", (7, 1), white)), "plain rim"),
        ("a pad whose sides are left to the game", modelled("block/logic_pad_item", lambda found: found["elements"][0]["faces"]["up"].pop("uv")),
         "reads its ring"),
        ("a mask with a colour", put("block/logic_pad_corners", dot("block/logic_pad_corners", (3, 2), (255, 0, 0, 255))), "no grey mask"),
        ("a ramp nobody wrote down", lambda: {"light": {**holo.LIGHTS, "plaid": [(1, 2, 3)]}}, "not in art/palette.gpl"),
    ]
    good = True
    for name, make, message in cases:
        try:
            check(**make())
            said = None
        except AssertionError as error:
            said = str(error)
        right = said is None if message is None else said is not None and message in said
        good &= right
        print(f"{'GREEN' if said is None else 'RED'}  {name}{'' if right else '  <-- WRONG: ' + str(said)}")
    return good


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    textures = check()
    for name, image in textures.items():
        path = TEXTURES / f"{name}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        image.save(path)
    for name, frames in moving().items():
        film = Image.new("RGBA", (holo.SIZE, holo.SIZE * len(frames)))
        for n, frame in enumerate(frames):
            film.paste(frame, (0, n * holo.SIZE))
        film.save(TEXTURES / f"{name}.png")
        (TEXTURES / f"{name}.png.mcmeta").write_text(json.dumps({"animation": {"frametime": FRAME_TICKS, "interpolate": False}}, indent=2) + "\n", newline="\n")
    print(f"checked and wrote {len(textures)} textures")


if __name__ == "__main__":
    main()
