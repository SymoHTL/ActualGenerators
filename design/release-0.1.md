# The first release: the 2026-12-08 lock-in

Symo's asks and picks for the first public release, verbatim where it matters. Open work that
follows from them is in `TODO.md`.

Symo, 2026-12-08: "we now need to lock in, i want to play a modpack in 1.5 weeks and i need the
mod in a really stable state, good code, no bugs, good balancing, extremely good performance,
1. we now have to fully test the item "portals" (i forgot what they are called) with other mods
and all their QOL features, 2. we finish the other generators and the general mod-loop, 3 even
more testing and then the first actual realease".

## His answers to the five calls

1. The pack and pulling its mods into the dev environment: "yes, we will play FTB Evolution 2".
2. Scope: "a", which was: the pads first, then ores, then the loop (Electric Blast Furnace,
   Refinery, Chemical Reactor, every recipe re-gated); anything else arrives in an update.
3. The three generators the README still listed as ideas (Portal Flux Generator, Storm
   Capacitor, Crystal Resonator): "the ones currenlly built are the one we will have, if you
   have good ideas that fit we can build them later too".
4. Release: "public release github modrinth, curseforge, i will probably also have to make a yt
   video :), we will fininalize / upgrade the textures before release".
5. "yes" to: done means CI green, his "In game, not yet seen" list cleared and a two-hour
   session in the pack without a crash; block ids and save formats are frozen from the day the
   pack world is created; every ore is in before that day.

## The version finding and his call

FTB Evolution 2 runs on Minecraft 26.1.2 (NeoForge 26.1.2.x), and so does ATM11 (his
question: "which version is atm 11?"). The mod is built for 1.21.1 and cannot load there. Put
to him as port now or play a 1.21.1 pack, his call: "i think its best that we finish the mod
for 1.21.1 and then once everything is realease ready we upgrade it to 26.1.2". On the pack for
the playthrough: "idk atm 10 maybe?". ATM10 is Minecraft 1.21.1 on NeoForge (pack 8.7 on the mod list read
that day; 8.1 named NeoForge 21.1.249, the build this mod compiles against), so it is the test
target until he names another.

He named another on 2026-12-12: "i have a big world in Infinity Legacy II 4.3 (MC 1.21.1,
NeoForge 21.1.236), i could test there?", and asked whether it takes ATM10's place as the test
pack (the 2 h session and the mods the compat run adds): "yes". It runs NeoForge 21.1.236, older
than the 21.1.249 the mod compiles against, so the build and the gametests are run against .236
before a jar goes into that world, and the world is backed up first.

## What the port will be, measured that day

A trial compile of the unchanged sources against NeoForge 26.1.2.130 (Gradle 9.2.1,
ModDevGradle 2.0.149, Java 25, the integrations left out): 1,779 errors in 135 of 212 files on
the first compiler pass, which is a lower bound. The waves between the two versions that reach
this mod: `ResourceLocation` became `Identifier`; item, fluid and energy handlers were replaced
by a transactional transfer API (NeoForge 21.9); block entity data moved to
`ValueInput`/`ValueOutput`; gametests are registered as functions and instances, the
annotation is gone (1.21.5); NeoForge's block state and item model providers are gone (21.4);
rendering was rewritten in 1.21.5, 1.21.6, 1.21.9, 1.21.11 and 26.1, which reaches every
window, both world renderers and the connected casing model. JEI, Jade, GuideME and spark all
have 26.1.2 builds.
