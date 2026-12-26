# TODO

Open work, roughly in the order it should happen. Anything with a look, a gesture or a balance
number gets a design note and a go before it is built (CLAUDE.md, "Design before build").

## The state machines, and code that is written twice (Symo, 2026-12-26)

His words: "yes merge both when green, then review all state machines, maybe move repeated code into helper methods and all
that".

- [x] Every state machine read against one list of questions (what leads out of a state, what wakes it, what stays set, what
  is saved half-way), each find fixed with a test for its kind
- [x] Code that stands in two or more places and means the same thing moved into one helper

## Everything ready and hard to break (Symo, 2026-12-26)

His words: "Out takes only what an Allow entry names, you mean what is like in the interface slots yes? / Chemicals
still go through the Interface's own slots why? / 1 other thing what happens when the ME/RS system is full? do the items
then get put into the return block? / how is performance looking in general? / also we need the icons of the blocks the
sisdes are targeting in the sides config of the blocks that have side settings / in JEI the recepies are kinda all weird
aligned", and "find more bugs we need to be very hardened and ready for everything", and "we also need a new icon for the
progress, maybe just a striped green bar?", and of the three looks: "B".

- [x] The recipe pages stand on one grid (built 2026-12-26, under "In game, not yet seen")
- [x] The block at every face, as a picture in the side settings (built 2026-12-26, under "In game, not yet seen")
- [x] The progress bar, green with stripes that point the way (built 2026-12-26, under "In game, not yet seen")
- [x] A bug hunt through the whole mod, each find fixed with a test for its kind (three rounds, 2026-12-26,
  `knowledge/hardening-2026-12-26.md`)
- [x] Chemicals straight into the ME system, with the add-on that lets AE2 store them (built 2026-12-26, under "In game,
  not yet seen"; its test among the pack's mods waits until no client is open)

## Pads for many machines (Symo, 2026-12-24)

His words, to the comparison with the newest Logistics Network: "Many machines we need our own fix/way of doing
that atleast at the same level as them / Filters match theirs or better / Overview add stuff if it doesnt degrade
performance / Reach i like ours more / Items per tick, diamond / netherite, idk if anybody needs more than we do / 1 i
think they have an area tool, i guess we add it again / 3 we definately need that [an amount to keep, per filter
entry] / 4 no / 5 wdym they read the me system directly / 6 we can add that [sharing with an FTB team] / 7 we can add that
[search and rename networks] / 8 wdym / also if we put a pad on a thingy that is a AE2 or refined storage "ingest" block
we should skip the buffer and directly tell them to add it based on their rules ofc (prio and all that)".

His picks after that: the area on the Config Card; paid from the inventory and the ME/RS system; out of a system only
what the filter allows; "no patterns inside our mod". The whole design: `design/pads-many-machines.md`.

- [x] A, networks: search, rename, shared with an FTB team (built 2026-12-24, the clicks are under "In game, not yet
  seen"; its test with FTB Teams waits until no client is open)
- [x] B, a pad on an AE2 or Refined Storage Interface works on the whole system (built 2026-12-24, the clicks are
  under "In game, not yet seen"; its tests among the pack's mods wait until no client is open)
- [x] C, filters: mod, name, Keep, Amount and slots per entry, 270 entries (built 2026-12-24, the clicks are under
  "In game, not yet seen")
- [x] D, an area of machines gets its pads in one go, with the Config Card (built 2026-12-24, the clicks are under
  "In game, not yet seen")
- [x] "our filters need a new settings if an entry should apply to push, we currently only have in / out" (Symo,
  2026-12-24, while the above was being built): In, Out and Push on every entry (built 2026-12-25, the clicks are under
  "In game, not yet seen")
- [x] E, the overview: live rates, a chart, a pad list that can be searched (built 2026-12-25, the clicks are under
  "In game, not yet seen")

## From the showroom, second look (Symo, 2026-12-24)

His words, to the list of what was behind each bug and how it was fixed: "good thing i asked, 1 thats not a
fix, and actually it doesnt need a fix, if it only gets energy every other tick that isnt my problem, it is
displaying correctly / 2 that s good fix / 3 ok but how did you actually fix it? i wont support code that only
works for 1 specific fucking mod, we cant test them all, the passthroug hhas to somehow figure it out if it
should send a whole pattern to a whole machine or if the setup is some random in world autocrafting stuff where
there are many individual machines, it has to work for everything not just this one thing i tested with / [...] / 7
ohh, good thing you brought up the tap, i think the tap has to be the one exclusion since it would otherwisse
always be in its own way when resizing / [...] / 10 wdym yours? they should count as player kills but not the
players kills, it also needs targeting modes for everything, and just players". 2, 4, 5, 6, 8, 9 and 11: ok.

Built 2026-12-24, not yet seen in a client (the clicks are under "In game, not yet seen"):

- [x] 1, the Crystal Charger's even pace is out again.
- [x] 3, a pattern into a setup of many single blocks works for every mod, none named
  (`design/pads-and-ae2-patterns.md`). The classes for five mods' multiblocks stay: "Keep it as an extra",
  "multiblocks we sadly have todo for each mod since they are smth very different per mod".
  His answer to that: "Altars well no that still depends on the keep setting, if there is for example an altar
  that needs 9 chests and the users doesnt specify keep 1 it will get multiple items, thats user error / Only one
  craft runs at a time, and each altar needs its own channel. --- no, the user will have to uses AE2's wait until
  primary output returned or smth, our pads dont decide that / Keep 1 on every pad is only needed when the recipe is
  several of one item. - no". Built the same day.
- [x] 7, the Geothermal Fissure Tap's controller is in the side of its cap again.
- [x] 10, the Arc Pylon's kills are a player's and nobody's, and its button has "Everything" and "Players only"
  (`design/world-storage-tools.md`, section 8). "With full slots, "Everything" hits only players. we need like a text
  in the UI that it complaints about a full inventory": its window says "Output is full" then too.

## From the showroom (Symo, 2026-12-23)

His words: "the crystal charger swaps between -90k to idle every other tick with a max crystal inside /
also i still think there is smth wrong with like the max transfer, spawner siphon is full of energy
while the crystal charger is empty / reactor glass should also be see through"

"i found a bug with the AE2 passthrough, i made a draconic evolution crafting setup, 1 network, 21 pads,
18 on injectors with prio -1 and keep 1 item in and energy in, then in the fusion crafter keep 1 and prio
0 but Ae2 doesnt push into it, when i place a hopper next tot the provider and copy the settings of trhe
passthourgh pad to the one the hopper points at everythign works, also passthough sshould be on ignore
redstone default not no signal"

"also every multiblock heart/brain block needs to be on the bottommost middle (crystal grower is y +1) and
everythign needs conencted textures bro, dont worry about continuum anymore we stopped playing"

"the supercollider should have a way smaller "housing""

Built 2026-12-23, not yet seen in a client (the clicks are under "In game, not yet seen"):

- [x] 1, the Crystal Charger works evenly instead of in jumps. Out again on 2026-12-24, his word (above).
- [x] 2, an even split hands a full receiver's share to the ones that still take, in the same send.
- [x] 3, Reactor Glass is see through.
- [x] 4, a pattern of AE2 into a Draconic Evolution fusion setup (an altar and its pedestals).
- [x] 5, a fresh pad's Push starts on "Ignored".
- [x] 6, the controller of every multiblock sits in the bottom course, in the middle of the front (the tap's not,
  since 2026-12-24).
- [x] 7, every block of every multiblock has a connected texture.
- [x] 8, the Particle Collider's housing is much smaller.

## General improvements (Symo, 2026-12-22; `design/recipe-viewer.md`)

His words: "ok, general improvements we need todo, 1 JEI multiblock tier calculator / 2 JEI
genereally better UI, compare ours with like mekansim and so on / 3 Tier 2
machienes/multiblocks / 4 more stuff"

- [x] 1, the calculator, his pick "One size + tabs (Recommended)": a page per multiblock with its
  size, coils and upgrades, a Blocks and an Output tab. With it, from 4, the "Reverse
  calculator": type a rate, get the smallest size and upgrades that reach it. Built 2026-12-22
  (`knowledge/recipe-viewer.md`); untested in game, on the click list.
- [x] 2, the pages, his pick "A: our window (Recommended)": gauges, the energy bar, the size strip,
  the arrow at the recipe's own time; a click on a window's arrow opens its recipes, a "+" for
  the Resonance Crusher, pages for what the generators eat. Built 2026-12-22, the same.
- [x] 3, tier 2, his pick "New machines" (`design/new-machines.md`): of six candidates "Autoclave",
  "Deep Drill" and "Collider", on the sheet named "Growth Chamber", "Drilling Rig" and "Particle
  Collider". Built 2026-12-22 (`knowledge/chamber-rig-collider.md`); untested in game, on the
  click list.
- [ ] His to change in the three machines: what differs from the sheet (`design/new-machines.md`,
  section 6), the German names, the detail tiles of the new walls.
- [x] None of it goes into FTB Continuum 2: "nono this doesnt go into continuum no new stuff there
  only fixes" (2026-12-22). That pack's jar came from the branch `continuum/fixes`.
- [x] 4a, "Build shopping list": the Build tab's tooltip lists every block the size set still
  takes, how many you carry of how many, green or red; on a Resize what the old walls give back
  counts as carried. Built 2026-12-22 (`knowledge/multiblocks.md`); untested in game.
- [x] 4b, more stuff: "idk we need more, maybe chemical support in the pads, generally more complete
  of a mod". Mekanism's chemicals as a fifth kind of the pads, built 2026-12-22
  (`design/pads-chemicals.md`, its calls his to change; `knowledge/pads-chemicals.md`); untested
  in game, on the click list.
- [x] 4c, "AE2 for more mods": the ports of one standing multiblock of Immersive Engineering, Oritech,
  NuclearCraft and Advanced Rocketry are one machine to a pattern, as Modern Industrialization's
  are (`compat/StructurePorts`, `design/pads-and-ae2-patterns.md`, the last section). Built
  2026-12-22, run among those mods; untested in game, on the click list. Not TFMG's blast
  furnace: its hatch does not know its furnace.
- [ ] His to change in the chemicals: an AE2 pattern with a chemical in it is refused whole, as
  before; the rate and the price are a fluid's; radioactive ones move like any other.
- [x] Sounds. Symo, 2026-12-22: "omg i just thought of it, do we have any sounds?" Twelve samples went to him the
  same day, six moments in two styles; picked that night (`design/sounds.md` section 3): Laboratory everywhere but the
  Electric Blast Furnace, which is Workshop. Built 2026-12-23, reviewed by ear the same day and made again but for two (`design/sounds.md` section 5);
  every clip has his yes since the third page (section 6); untested in game, on the click list, with the calls that are his to change in section 4 there.
- [x] The Wrench and other mods. Symo, 2026-12-22: "also i think our wrench isnt really compatible with
  any other mod". It works on their blocks and theirs on our hatches (`knowledge/
  wrench-and-other-mods.md`); untested in game, on the click list.
- [x] A wrench, ours or another mod's, on a machine or a controller of ours. His pick
  2026-12-22: "Turn + pick up": a click turns the block, a crouched click takes it down into the
  inventory with what is in it; a controller whose multiblock stands is not turned; on a hatch the
  crouched click stays the IN or OUT toggle. Built that night; untested in game, on the click list.
- [ ] His to change in it: a plain click on a hatch still opens its window; a standing multiblock's
  controller can be taken down by the crouched click; the FE in the machine is lost, a Surge Bank's
  too, as under a pickaxe.
- [x] A press of Build or Resize that has to wait for its walk (the ninth within a second or two on one
  controller) was dropped without a word when another player pressed the same controller before its turn
  came. Found by the acceptance judge 2026-12-23 reading the code. Fixed 2026-12-24: every player's press
  waits for itself (`AnnihilationFurnaceTests.everyPlayersWaitingPressIsAnswered`). Needs two players to
  see in the game; nothing to click alone.
- [ ] After those machines, his picks for "more complete": "World machines", "Storage", "Tools and
  armour". The candidates and his picks (all eleven, with changes in his words) are in
  `design/world-storage-tools.md`, section 5; the sheet is section 6, his picks off it section 7. The order: world machines, stores, tools.
  - [x] World machines: the Block Shifter, the Pump, the Harvester and the Arc Pylon. Built 2026-12-23
    (`knowledge/world-machines.md`); untested in game, on the click list.
  - [ ] His to change in the four: two recipes that differ from the sheet, the first boxes, whom an arc
    spares, which trees stay, the windows' layout, the German names (`design/world-storage-tools.md`,
    section 8). And his own question, "maybe we make the arc pylon 2 high?": built two high.
  - [x] From the showroom, 2026-12-23: "why tf does the harvester collect dropped items?" It takes nothing it
    did not cut itself now, and the Arc Pylon nothing its own dead did not drop. "why does the arc pylon
    attrakt mobs?" The arc has no attacker any more, so what survives one has nobody to go for. Untested
    in game, on the click list.
  - [x] "why does the block place/breaker thingy stack items to 72?" (2026-12-23) Every machine's slot holds
    eight batches, and with its Stack Upgrades a batch is nine blocks. He picked "Whole stacks": a slot is
    rounded up to 64, 128 and so on, on every machine. Untested in game, on the click list.
  - [x] Their place in the sounds: they hum like every one-block machine. Untested in game.
  - [x] Stores: the Stratum Tank, the Flux Vault, the Depot and the Crate. Built 2026-12-23; the calls that are his
    to change are in `design/world-storage-tools.md`, section 10. Untested in game, on the click list. His
    own test: "warehouse, hmm thats hard, 1 item type per block is kinda little but built it like this and i test
    and see if i like it".
  - [x] Tools and the Arc Suit: the Tuning Drill, the Arc Cutter, the Arc Caster and the Arc Suit with five
    modules. Built 2026-12-23 (`knowledge/tools-and-suit.md`); the calls that are his to change are in
    `design/world-storage-tools.md`, section 11. Untested in game, on the click list.
- [x] The Flux Crystals' sizes: "i think the current crystals also scale too fast/high" (2026-12-22).
  Built 2026-12-23: five, Lead / Nickel / Silver / Lithium / Darmstadtium, times four a step from 2M
  FE (`design/battery-chemistries.md`, section 8, with the calls that are his to change). A world that
  has a config already keeps its old numbers for the three there were.

## FTB Continuum 2 (Symo, 2026-12-20 to 23): over

His words of 2026-12-23: "dont worry about continuum anymore we stopped playing", and on 2026-12-24
"Remove them (Recommended)" to the question whether its rules, its pack files and the build checks
on them go. They are out of the repo; the last commit with them is 32338e0, the branch
`continuum/fixes` stays. What was asked, picked and built for that pack is
`design/continuum-2-balance.md`, what the runs among its mods showed `knowledge/pack-compat-run.md`.
Everything still open that was about that pack alone (the calls inside its scripts, the proof run
of its files, the clicks in its world) is closed with it.

What it left that is not about that pack:

- [x] AE2 patterns of items and fluids. His question of 2026-12-22: "1 thing i just notices we have
  passthourgh and good support for ae2 but what about recepies that hav eitems and fluids? (modern
  industrialization?)"; his pick "Yes, always one machine (Recommended)". The hatches of one
  standing Modern Industrialization multiblock are one machine to a pattern
  (`compat/mi/MiCompat`), and two fluids at one machine need an input tank each
  (`design/pads-and-ae2-patterns.md`, the last section). The other mods' multiblocks: 4c above.
- [ ] His call: the world's weather where a dimension has skylight and no rain (the End among the
  mods of that pack): leave it, or pay only where the biome at the array has rain.
- [ ] His call: the cobblestone figure. Industrial Foregoing makes cobblestone for nothing and the
  Annihilation Furnace pays 25,000 FE a block of it.
- [ ] His call (the acceptance judge on pull request 4, 2026-12-20): the Flux Coupler's
  switch wears the same power picture switched on and off, its colour saying which; the
  Crystal Charger's two-state button wears two. A second picture, or his word that the colour
  is enough.
- [ ] His call: whether the build's versions and the jar's NeoForge floor move up from Infinity
  Legacy II's (the jar as built loads on 21.1.268; the floor is 21.1.236).

## His review of 2026-12-18, after the showroom client

His answers to the 32 steps, word for word (a step not named here he wrote "works" or "ok"
for), then what he added. A box is ticked when the thing is built AND its test was seen red;
"seen in game" is his and is the click list below.

- [x] Step 3: "ok but why does it show - 300,000,000 FE/T for a lithium crystal? smth in that
  calculation doessnt make sense". Built 2026-12-19: the figure was the charge the crystal
  still lacked (a fully fitted charger has no rate cap); it is measured now, with every other
  machine's (the box on the FE/t number below). Seen red: "crystal_charger fitted: ... it
  shows 0 FE/t and its buffer saw -50,000,000 FE/t over the last twenty ticks".
- [ ] Step 9: "if i press the resize window button the machines gets outlined but the outline
  only disappears after repoening the menu and pressing cancel, the resize menu should remember
  that it was open otherwise works". Built 2026-12-19, box open: the popover is remembered per
  controller for the session (`MultiblockPreview.isResizing`). Client code no gametest loads,
  so there is no test to see red (`.claude/rules/windows.md`, HAZARD); it waits for his eyes.
- [ ] Step 14: "yes works but like the text/ I/O-icons has a darker color/frontshadow when the
  mouse is left/right of the text". Built 2026-12-19, box open: every plate of the overlay is
  drawn before any word or triangle (`LinkOverlayRenderer.draw`). The cause is read off the
  game's source (a text batch is sorted by distance, the plate rides in it), not seen; client
  code, no test (`.claude/rules/windows.md`, HAZARD); it waits for his eyes.
- [x] Step 16: "works 1 problem i see tho is that is extremely OP now for mob farming, i sadly
  think it has to burn items". Built 2026-12-19: Corium burns a dropped item as lava does and
  spares netherite. Seen red: "cobblestone dropped into Corium is still there after two
  seconds". Read, not seen: a broken controller's spill beside a Corium floor can now burn.
- [x] Step 25: "wtf are you talking about??? why would/should the items stop? the redstone
  signal has to be applied to the block the pad is in not the block the pad is facing". Built
  2026-12-19: a pad hears redstone at its own block and nowhere else; hearing the block it is
  on was the agent's misreading of his words of 2026-12-16 and is taken out. Seen red: "30
  wrong at the 60 places a redstone block stands beside a pad or the block it is on".
- [x] Step 27: "no, with only coal it says in the UI both No fire and Nothing to work on at the
  bottom". Built 2026-12-19 for every window: the status line is the one place a reason
  stands. Seen red: "7 windows say why their machine stands still twice". Which readout lines
  went and which stayed plain ("Heat 0%", "Pocket 0%") is the agent's choice, his to change.
- [x] "we need to update: pad icon, flux coupler icon, link range upgrade, ultimate tier upgrade
  should be purple". Built over five sheets, approved off the sheet on 2026-12-20: "pad now
  ok, coupler A empty ok, and holding also ok, link upgrade ok, ultimate also ok". The pad in
  a hand is a placed pad on its first channel (white ring, 0.85 of a slot); the coupler is
  candidate A empty and candidate B with the held crystal's colours when it holds one; the
  range upgrade is on the Unbound Link Card's body; the Ultimate has a purple of its own.
  His words on every sheet: `design/item-icons.md`. Not seen in a client.
- [x] 2026-12-19: "also we have many UI buttons (side config, flux coupler UI) which have 0
  icons at all and are just plain squares, we need icons". Built 2026-12-19: every square
  button of every window wears a picture of what it is set to (`menu/Icons`). Seen red before
  the pictures. The glyphs are the agent's, his to change; not seen in a client.
- [x] "um i think the pad extracting from the tesla coil isnt working like is 8.4 MFE/t but is
  filling up, but when i turn on push its empty instantly". His answer to the first reply,
  2026-12-19: "Tesla Array and the pad, its the fucking showroom tesla thingy, also wdym its
  capped by the receiving pad's amount? only the "Out" caps based on the upgrade, In and
  Passthrough have no limits"; "4 no push is passive so not our problem". Two causes, both
  found by running the showroom's rig, both fixed: (1) a receiving pad's Amount was counted
  over a send, 20,480 FE a send for an untiered receiver, so the array stood full while its
  pad said 8.4 MFE/t; gone 2026-12-19, only Out is held. (2) Among the pack's mods it still
  filled: after any pass that moved nothing the whole network slept forty ticks, and the
  array's pad sent 81 to 117 times in 300 ticks where its Delay of 2 allows 150; since
  2026-12-20 a sender that moved nothing waits for itself. Seen red: "in the 50 ticks after it
  the sender sent 2 times, its Delay of 5 allows 10" and "the sender with plenty sent 4 times,
  its Delay of 5 allows 21". The showroom's array now peaks at 1,138,200 of 22,400,000 FE in
  the plain rig and 272,217 among the pack's mods. A push stays held to nothing. Not seen in
  a client.
- [x] "also i generally think the input/putput FE/T number is like wrong becausse it isnt
  instantly 0 when the buffer is full and it moves/uses/generated nothing". Built 2026-12-19
  as a mean over twenty ticks; his answer the same day: "FE/t number should be per tick like
  every other mod does it i think not per second aggregated only sent when the client needs
  it ofc". Rebuilt 2026-12-19: the figure is what the machine made or spent on the last tick
  it ticked (`machine/EnergyMeter.at`), worked out when a window or Jade asks. Seen red on
  every balance row, e.g. "tesla_array_storm fitted: ... standing still for 26 ticks on a
  full buffer, it shows 9,702,400 FE/t". What follows, his to change: a machine fed less than
  it draws shows its rate and 0 in turn; the Surge Bank's leak is kept out of its figure; the
  Energy Injector keeps its mean of twenty ticks.
- [x] "breaking a multiblock while its working drops the finished output, this could be abused,
  it should drop the inputs". Built 2026-12-19: the Crude Blast Furnace was the one that did
  it (the Electric Blast Furnace and the plants already gave the charge back); it keeps its
  charge until the batch is delivered. Seen red: "Expected iron dust on the floor after the
  controller was broken mid-lot ... to be 4, but was 0"; the walker over every controller
  with an item output hatch, red with the furnace's line out: "crude_blast_furnace takes an
  item output hatch and no test breaks it while it works". Fuel burnt stays burnt.
- [x] "pad output redstone should default to needs a signal". Built 2026-12-19. Seen red:
  "Expected Out's redstone mode on a fresh ITEM link to be WITH_SIGNAL, but was
  WITHOUT_SIGNAL". A fresh sender now sends nothing until a signal reaches its own block or
  Out is set to Ignored. Push was not named then; since 2026-12-23 it starts at Ignored (his word).

## His review of 2026-12-17, after 16 minutes in the showroom

Every clause is a box, in his order and his words. A box is ticked when the thing is built AND
its test was seen red; "seen in game" is his and is the click list below.

- [ ] "crude blast furnance fire icon has no background". Built 2026-12-17: the game's unlit
  flame is drawn under the lit one (`CrudeBlastFurnaceScreen`). Client code, no test can see
  it: the box stays open until he has seen it.
- [x] "Electric blast furnance overclock overlaps with the size button". Done 2026-12-17: a
  window whose structure stands has no size row (`MultiblockControllerMenu.extraChrome`).
  Red with the row put back: "electric_blast_furnace formed: overclock bar overlaps multiblock
  row", and the same for the refinery and the tap.
- [x] "also we should only show buttons when they can be pressed". Done 2026-12-17 for the
  size steppers, the pad window's steppers, the picker's cross and Leave, the filter window's
  Reset and Match, the Tesla Array's seed button; the menu says whether a press does
  something. Red: `aStepperIsThereOnlyWhileAPressMovesItsNumber` ("logic_pad pad, ITEM tab,
  number 1 up from 4: drawn, and its press left 4 standing") and
  `aPickersCrossAndLeaveAreThereOnlyWhileAPressDoesSomething` ("the owner's cross on a network
  with a pad on it: drawn, and the press left the network standing"). What was left as it
  was, and why, is in `knowledge/windows-and-ui.md`.
- [x] "the energy injector should show the energy usage over the last 20 ticks per tick".
  Done 2026-12-17: "Usage: N FE/t" in the injector's window, what THAT injector paid. Red
  with the count taken out: "what the injector says it paid in the last second is what its
  buffer lost to be 40, but was 0".
- [x] "also measure how and if the new error message have some kind of performance impact".
  Measured 2026-12-17: a Crude Blast Furnace standing still costs 12 to 168 ns a tick with the
  reason worked out, 0.0003 % of a tick at worst; the table is in
  `knowledge/why-a-machine-stands-still.md`.
- [x] "in the network screen the names overlap with the amount of pads". Done 2026-12-17: a
  row's name and counts are two boxes with a gap. Red: `aNetworksNameAndItsCountsNeverMeetInThePicker`,
  first for a line nobody had reported (the empty list's text, 205 pixels in 130), then with
  the gap taken out ("the name's box ends at 114 and the counts start at 114").
- [x] "what is redstone mode off? i dont think any mod has that, i think the modes are ignored,
  high, low and none". His picks through the question tool the same day: "Three, no Off
  (Recommended)" and "Needs a signal / Needs no signal". Done 2026-12-17: "Off" is gone from
  machines and pads, the guide and the README; a save that holds it reads as Ignored
  (`redstoneModesGateRunning`).
- [x] "the debug text when holding the linking tool is too close to the pad, hard to make out".
  Done 2026-12-17: the lines stand above the plate and half a block out from a wall, on a
  darker plate. Red: `theLinesTheLinkingToolWritesStandClearOfThePlate` ("stands across the
  plate", "under half a block"). The drawing itself is client code: his to see.
- [ ] "i only have like 230 fps in the showroom, 220 ish with the linking tool in hand".
  Answered from the profile of that session, nothing built: two thirds of the render thread
  is the game drawing chunks (no Sodium in the dev client); ours in the world is the Linking
  Tool's overlay at 0.57 %, which is the ten frames. Open: the pad window, the machine window
  and the picker make a draw call for every fill and every text (5.4 %, 2.6 % and 0.6 % of the
  render thread while open); batching them is the one thing of ours worth doing there.
- [x] "why do the metallyric infussers have 5 pads on them in the showroom?". Done
  2026-12-17: the rig put a pad on every face it did not know; a machine there wears a pad
  only where something passes (an infuser three). Seen under `-Pcompat`
  (`theShowroomsModsRunOnTheirOwn`, its watch "no machine wears a pad with nothing to do").
- [x] "can we make corium do like 10x the damage lava does? (still fire damange no fire
  spreading and no lava x water behaviour jsut damange)". Done 2026-12-17: 40 a hit against
  lava's 4 (`corium.damagePerHit`), lava's damage and cadence; it did no damage at all
  before. Red: `CoriumTests` ("the pig in Corium has lost 0.0, the pig in lava 80.0"; with
  lava in Corium's place "fires Corium lit over its planks ... to be 0, but was 8" and "a
  Corium source with water set beside it became Block{minecraft:obsidian}").

Open from this review:

- His question on the cost table, the same evening: "5 yeah but what if they switch from 1 tick
  to the next between status messages?" Measured and fixed 2026-12-17: a changed reason costs
  nothing that shows (a fitted crusher fed on every other tick, 20,000 changes of reason,
  1,752 ns a tick against 3,476 working), but every start and stop sent the block and its 768
  byte save to every client near it; it tells no client now. Red on all 19 balance rows first
  ("its block, with its whole save, was sent to every client near it on 21 of the reading's 51
  ticks"). `knowledge/why-a-machine-stands-still.md`.
  His pick, 2026-12-18, for the status line of a machine that works one tick and is starved
  the next: "(a) Hold one second (Recommended)". Built the same day: a reason that cut work
  short stays said for 20 ticks after the machine works again (`MachineBlockEntity.halt`).
  The agent's calls in it, his to change: every reason is held, not only the two about
  power; a machine that stood still for longer says nothing the moment it works; the later
  of two reasons wins; 20 ticks is a constant, no config key.
- "10 why does it need 3?" (the infuser's three pads in the showroom). Answered, nothing built:
  Mekanism's own side setup gives copper, the infusion item and the alloy a face each, the rig
  leaves that setup alone, and the copper comes off the base's network while the redstone comes
  off the mods' own. One pad would mean setting the infuser's sides by code.
- Text the screen still places itself, with no walker. Done 2026-12-17 for `FilterScreen`,
  `NetworkOverviewScreen`, `MultiblockPreviewRow` and the button of `EnergyInjectorScreen`
  (eight lines that never fitted came out of it, `knowledge/windows-and-ui.md`). Left:
  `RedstoneHatchScreen`, the title or bar caption of `AnnihilationFurnaceScreen`,
  `FluxCouplerScreen`, `TeslaArrayScreen`, `LinkOverlayOptionsScreen` and `PadApplyScreen`,
  and in `MachineScreen` the ramp bar's percentage, the side panel's letters and the auto
  button's "IN" / "OUT".
- The network overview's centre has a line of its own and the list shows 14 rows, not 15.
  His pick, 2026-12-18: "Keep the Centre line".
- Batch a window's fills and text into one draw (`LogicPadScreen`, `MachineScreen`,
  `NetworkPickerScreen`), read off the next spark profile.

## His review of 2026-12-15, after 58 minutes in the client

Every clause of it is a box, in his order and his words ("DONT FORGET ANYTHING I DONT WANT TO
HAVE TO GIVE THE SAME FEEDBACK AGAIN"). A box is ticked when the thing is built AND its test
was seen red; "seen in game" is his and is the click list below. Nothing is frozen ("nothing is
frozen yet i havent played in my world so you can change as you please").

**1) JEI, recipes, pad tiers**

- [x] "the output slot thingies are cooked for multiple outputs, in basically every machine with
  multiple outputs in jei": every category's slots, none over another, with a test over every
  recipe of every category. Done 2026-12-16: the pages are laid out by `recipe/RecipePage`
  (`everyRecipePageSaysEveryAmountAndDrawsNothingOverAnything`, red before: 142 wrong on 41 pages).
- [x] "it doesnt say how much input and output is needed for a recepie": an amount on every item
  and fluid slot. Done 2026-12-16, the same test.
- [x] "remove the machine frame and replace it with the machine casing". Done 2026-12-16: the
  frame item is gone, every machine recipe has a Machine Casing in its middle, a plain swap.
  His answer to the cost question was "wtf do you mean the machine casing is 4 steel": one craft
  is 4 steel round a Refractory Bricks block and gives 4 casings, so ONE casing is 1 steel and
  a quarter of a brick block where the frame was 8 steel. What one casing costs is his to
  change. The first machines' own parts and the third rung's three one-blocks changed with it
  so the cost ladder stays green (`design/cost-ladder.md` section 5).
- [x] "hide the frequency from JEI since the user has no control over it". Done 2026-12-16: the
  crusher's page says FE/t and seconds there.
- [x] "why does the ultimate tier upgrade say 409.6 ingame?": no fraction of an item on a tier.
  Done 2026-12-16: `itemsPerSecond` is 8 / 40 / 160 / 640 / 2,560 / 10,240 (it was 8 / 32 / 128
  / 512 / 2,048 / 8,192), so iron to ultimate read 2 / 8 / 32 / 128 / 512 items a tick. The new
  numbers are a call made without him: config defaults, his to change.
- [x] "we have to be able to make the delay only 1t, some setups require 1 tick stuff". Done
  2026-12-16: Delay goes down to one tick from iron up, for every kind; a send there carries
  the tier's rate for that wait (`aPadCanBeSetToSendEveryTickWhereAUnitATickFitsItsRate`).
- [x] "we need a new texture for corium matching its engame vibe" (a sheet, his pick). Done
  2026-12-16: his pick "void heat", read as look D "void heart" of
  `art/mockups/candidates/corium.png` (a void skin over a heat core; the sheet has no look of
  exactly that name, A is "void melt" and B "white heat"). Eight frames, one slow breath.
  Not seen in game.

**2) The pads**

- [x] "lets rename it to logic pad since everythign is named pad": ids, text and Java classes
  (his pick of 2026-12-16). Done 2026-12-16: `logic_pad`, the `logic_pads` config
  section, `LogicPad*` and `Pad*` classes; both frozen lists rewritten.
- [x] "thats another thing you will have to check for the whole mod, that the naming and
  references are consistent". Done 2026-12-17: every name and line read against the windows
  (the filter's marks are IN, OUT, A and B and its tooltip Allow and Block; "crouch and use";
  the Config Card says "Setup"; a lot is a Batch in the guide as in the window; thirty-six
  hatches read "input Hatch"), with a walker over every block and item name
  (`everyNameOfOursStartsItsWordsWithACapital`). 2026-12-18: that "done" was not: thirteen
  lines of the README and eight guide pages still said "lot" or "crouch-use", and the README
  still said a label carries its upgrades. Fixed, with the build check
  `checkProseUsesNoRetiredWord` (`knowledge/prose-drift.md`). Left to him: the item is the "Link Range
  Upgrade" while every line says "reach"; the filter's entry page says NBT ("Ignore data" is
  60 px in a 62 px box).
- [x] "they dont change their texture color like we already discussed?": the split ring, his
  pick 3c of `design/pad-window.md`, never built ("Pad colours yeah build it you dumbass stop
  forgetting"). Done 2026-12-16 after three sheets (his "beautiful" on the third): the channels
  a pad does something on share the ring, sixteen pieces, lowest first, clockwise from the top.
  `PadLookTests`, red by mutation (below). Not seen in a game client.
- [x] "redstone settings should change the texture same for if the pad is paused". Done
  2026-12-16 as he corrected the first sheet: bright red corners where a switched-on action
  needs a signal or the pad is paused, dark red where one needs no signal, nothing for
  "Ignored"; nothing follows the signal itself. With the start a fresh pad has (Out and Push
  "Needs no signal") every sending pad wears the dark corners until its mode is "Ignored".
  The mutations `PadLookTests` was seen red with, each with its own message: no telling when a
  carry box is switched, none when a joining pad brings a kind, the look reading the signal, a
  signal syncing the pad, a pause without corners, the ring's pieces dealt round instead of in
  runs, another plate colour, the part textures named one along.
- [x] "the redstone supplied to the block the pad takes up doesnt work, if i place a redstone
  block next to the pad it doesnt take that signal". Done 2026-12-16: a pad hears a signal into
  its own block and into the block it is on. Tested at the 60 places a redstone block can stand
  beside either, every facing; red before the fix for the 30 beside the block it is on
  (`aRedstoneBlockAtAnySideOfThePadOrItsBlockIsHeardByEveryAction`).
- [x] "redstone signal needs to be settable for each action (In, Out, Push) not all for 1 (Out
  and Push are defaulted to redstone off". Done 2026-12-16: a torch button under each of In,
  Out and Push, each its own mode. A fresh pad: In "Ignored", Out and Push "Needs no signal"
  (a signal stops them), all "Ignored" on the redstone tab. "Redstone off" read as "Needs no
  signal" is my reading and one line to change (`PadAction.startsWith`). What it changes: a
  pad on a machine held on by a lever sends nothing until Out is set to Ignored.
  `inOutAndPushEachHaveTheirOwnRedstoneModeAndAFreshPadStartsWithThem`, green on its first
  run, then red three ways (every default Ignored; the push door asking Out's mode; the
  receivers asking Out's mode).
- [x] "either a button that opens like a dropdown or a cycle though button" for the redstone
  modes, and "the sorting modes should also get the new button/menu". Done 2026-12-16: cycle
  buttons, the three torches and the spread button beside them; a left click one on, a right
  click one back, the tooltip lists every choice with the one in use marked.
- [x] "why is the spread mode shared per network? does it make sense doing it per node?": per
  sending pad ("yes spread per Pad"). Done 2026-12-16: the spread is the pad's own per channel
  and kind, settable before the pad is linked; the overview no longer lists one per channel.
  `twoSendersOnOneChannelEachSpreadTheirOwnWay`, green on its first run, then red with the
  order of a push's receivers read as nearest first whatever the pad says.
- [x] "we should add small arrows to the linking tool that show what the pad does/would do".
  Done 2026-12-16, his "T1 without the squares": under the network's name a column a channel
  in the channel's colour, a triangle up for sending and down for receiving; dim on a paused
  pad and on a pad on no network. Client code, no gate; not seen in a game client.
- [x] "Same label, one upgrade but when i took the upgrade out of 1 pad i got only 1 back and in
  the second one it was also gone, remove this feature": a label carries no upgrades, and
  nothing a label does loses an item. Done 2026-12-16
  (`nothingALabelDoesPutsAnUpgradeInOrTakesOneOut`); the config card and the clipboard still
  carry an upgrade out of the inventory, his to cut too.
- [x] "the UI at teh top doesnt update its arrows when i toggle the whole thing off and then
  toggle in/out". Done 2026-12-16, as read: a triangle only where the role is on AND the channel
  carries the kind, dimmed while the pad is paused
  (`theTrianglesAtTheTopShowWhatThePadDoesAfterEveryPress`). If he meant another toggle, his
  to say.

**"any other feature missing i 100% said to have?"** The check of every design note against the
code (2026-12-15) found these, none of them built:

- [x] A Guide tab in the pad window's bay (`art/mockups/candidates/pad-window.html`, "The bay
  gets three tabs under Export and Import: Pause, Reset and the Guide page"). Done 2026-12-17:
  the fifth tab, a question mark, there only in a game with GuideME; a click opens the Logic
  Pads page and shutting the guide comes back to the pad window. Not seen in game.
- [x] Enchantment Combustor: "nether bricks, an enchanting table, any enchanted book"
  (`design/progression.md`). Done 2026-12-16: the book on top, nether bricks beside the casing,
  the table below.
- [x] Resonance Crusher: "steel, copper and something for the vibration, sticky pistons".
  Done 2026-12-16: a Magnet on top (the vibration), sticky pistons beside the casing, copper,
  steel, copper below.
- [x] Impact Dynamo "as the research note maps them": amethyst or quartz, steel, copper. Done
  2026-12-16: amethyst or quartz above and below, steel beside the casing, copper corners.
- [x] Logic Pads, Energy Injector, Linking Tool: "as mapped, plus ender pearls". Done
  2026-12-16: one pearl in each. The Config Card of the same sentence stays paper and redstone,
  his later "R2 stays" (2026-12-11, `design/re-gating.md`).
- [x] Extreme Temperature Casing: his pick's text was "Geothermal Casing plus lithium or
  corium"; it is tungsten and obsidian. Left as it is, said to him again on 2026-12-16
  (`design/cost-ladder.md`, "Lithium and Corium stay out of the wall blocks"); his to change.
- [x] "Battery chemistries as the crystal tiers" (lead, nickel, lithium): built 2026-12-18 on
  his four picks (`design/battery-chemistries.md`, "As built"; gate `FluxCrystalTests`); not
  seen in a client, the clicks are under "In game, not yet seen". It was tracked nowhere until
  now. Symo, 2026-12-18: "battery chemistries i want". So it is in. The design note with
  his calls (one item or three, names, capacities, recipes, the look) goes to him before any
  Java: `design/battery-chemistries.md`. His picks, 2026-12-18: "x10 a rung", "Lead / Nickel /
  Lithium Flux Crystal", "Two" of the tier below, look "B: chemistry colour".
- [x] The guide's first page calls the frame "Iron, copper and a little redstone". Gone with
  the frame, 2026-12-16: the page opens on the Machine Casing and its recipe.

**4) Multiblocks**

- [x] "what happens when a player leaves while it is building? or gets kicked from a team while
  building all of that needs to be thourogly tested too": log out, die, change dimension, kicked
  from the claim's team, a save and a load, each in the middle of a build and of a rebuild.
  Done 2026-12-16: `BuildInterruptionTests` (21) and the FTB Teams kick under `-Pcompat`. Three
  defects found and fixed (a dead player kept building; a resize stopped part-way could never
  be finished; no stop said why); `knowledge/multiblocks.md`. Not run: a real portal trip.
- [x] "why do i not see the blocks i need to excavate for the autobuild when i press the
  button?" Done 2026-12-16: the press switches the hologram on, what is in the way is red on
  it, and the message says so. Client code: untested in game, on the click list.
- [x] "the crude blast furnance says "No fire" but i have all the inputs it needs (coald irondust
  and calcite blend": why his did not light, as a test of his setup. Done 2026-12-16 as far as
  it can be: coal, dust and blend clicked into the hatch by hand light the furnace within four
  ticks (`aChargePutIntoTheHatchByHandLightsAFurnaceThatStoodIdle`), so his stood still for one
  of the causes the window did not name (no output hatch, a full one, one dust where steel
  takes two). Which one is not known; the furnace names it now.
- [x] "we need clear errors saying why nothing is happening" and ""No fire" fix the status
  messages for every block that has one". Done 2026-12-16: every machine says the one thing it
  waits for, in its window's status row and in Jade (`everyMachineThatIsNotWorkingSaysWhy`,
  `aFurnaceThatDoesNotLightSaysWhatItWaitsFor`; `knowledge/why-a-machine-stands-still.md`).
- [x] "what is 2 per operation in in the jade UI? 2 seconds? 2 ingots?" Done 2026-12-16: the
  line reads "3x3x3 box, 2 items at a time".
- [x] "EBF upgrade slots ok yes multiblock non-energy generators should also have the upgrades,
  upgrades will have to move into a mekanism inspired menu tho". His pick on the sheet,
  2026-12-17: "i like 3A / 6A but i want the upgrade button to be where the export/import button
  is in the pad UI". Built 2026-12-17: a tab at the top of the right bay, a panel of rows off the
  window's left edge (`design/upgrade-panel.md`; `everyRowOfTheUpgradePanelFits`,
  `aShiftClickFitsAnUpgradeInItsOwnSlotWhetherThePanelIsOutOrNot`). The first half is read as
  the Electric Blast Furnace, the Refinery and the Chemical Reactor, which take them; the
  generator multiblocks and the Crude Blast Furnace take none, his to change.

**XX) Everywhere**

- [x] "UI strings for "multiples" 3048 coil is bad", ""3048 coil" in the fucking tesla array UI,
  i cant have garbled english": one and many for every counted word, with a walker. Done
  2026-12-16: eighteen lines with a form for one (`everyLineThatCountsHasAFormForOne`,
  `checkCountsAreWrittenOneWay`).
- [x] "stuff in the guide that is for mod authors or modpack authors in a separate guide ME
  section not just on every item/section". Done 2026-12-17: the page "For Pack Makers" (the
  two config files and their sections, the recipe types with their fields, the tags, the ore
  data, what another mod's block has to offer); the ores, crusher and generators pages keep one
  sentence for a player and point at it. Its title is his to change ("Packs and Other Mods",
  "Under the Hood").
- [x] "every button thats a cycle button needs to have different cycle directions for left/right
  click". Done 2026-12-16: a machine's redstone button, every face of the side panel, the
  Tesla Array's seed mode, a pad's torches and its spread: left one on, right one back.
  `everyCyclingButtonGoesOnWithALeftClickAndBackWithARight` (3,326 presses in 56 windows; red
  for 135 buttons with every back id stepping forward) and the build step
  `checkCyclesGoBothWays` (red six ways). Not gated: that the screen sends the back id on a
  right click (client code; `.claude/rules/windows.md` HAZARD).
- [x] "i cant put more than a stack into machines which can stack to multiple slots". Done
  2026-12-16: a hand puts in what the block takes and carries out a stack at a time, every slot
  of every window (`everySlotTakesByHandWhatItHoldsAndGivesAStackAtATime`, red before: 542 of
  1,787 clicks).
- [x] The GuideME error on `<GameScene interactive="true">`: "fix this also why didnt you catch
  it in the first place" (the fix and a build step that reads every page's tags). Done
  2026-12-16: eleven scenes on five pages, and `checkTheGuidePagesParse` in the build.

## The first release (Symo, 2026-12-08; his words and answers in `design/release-0.1.md`)

In his order. Target: playable in a 1.21.1 pack (Infinity Legacy II 4.3 on NeoForge 21.1.236, his world, his "yes" of 2026-12-12) by about
2026-12-18, then public on GitHub, Modrinth and CurseForge.

1. **The pads against other mods.**
   - Built, green locally and in CI (2026-12-08, pull request 2), not yet seen in a client:
     - the movers and the door against inventories that are not vanilla's
       (`ForeignInventoryTests`, seven defects fixed, `knowledge/pads-and-foreign-inventories.md`);
     - the run among the pack's real jars (`./gradlew runGameTestServer -Pcompat`, 75 tests
       over Sophisticated Storage, Functional Storage, AE2, Refined Storage, Mekanism, Create,
       Powah, Ender IO, Pipez, Immersive Engineering, Modern Industrialization and RFTools
       Power at Infinity Legacy II's versions since 2026-12-12, and since the same evening its
       CurseForge mods: FTB Chunks, Dank Storage, ProjectE, Entangled, Apothic Spawners,
       DimStorage, Draconic Evolution, Oritech and Integrated Dynamics in rigs, Flux Networks,
       LaserIO and Super Factory Manager in rigs since 2026-12-13, XNet and RFTools Storage
       since 2026-12-18, Integrated Tunnels in the table only;
       `knowledge/pack-compat-run.md`), an AE2 pattern provider pushing into a pad among them
       (his question: "did you test with ae2 pattern provider pushing into it?"), since
       2026-12-13 a whole AE2 crafting job through pads and a Resonance Crusher, and an AE2
       interface set to stock and a Refined Storage interface set to export handing their
       network's goods to a pad;
     - found by that run 2026-12-12 and fixed, not yet seen in a client: a dank docked under a
       pad that was already on the dock was never seen by the pad (the dock changes what it
       hands out without telling NeoForge); a pad now asks again after a block update at its
       block (`knowledge/pack-compat-run.md`, "the Dank dock");
     - a pad on a host swapped for another block (his "3 make it drop"; the rule and the two
       calls made for him in `knowledge/pad-breaking-and-drops.md`);
     - every pad feature in `knowledge/logic-pads.md` against its gametest: breaking, save and
       load, a chunk away and back and water had none (`PadLifecycleTests`; breaking destroyed
       a pad's filter and upgrades, `knowledge/pad-breaking-and-drops.md`), five thin ones
       got a test of their own;
     - the gametests on a server with none of JEI, Jade, GuideME and spark (`-Pbare`).
   - Fixed 2026-12-09, found by reading, not yet seen in a client: a shift-click that moved
     PART of a stack out of any window of ours (machine, hatch, a pad's range slot) or onto a
     stack already in it never told the block, so after a reload the block had the items
     back; and a shift-click topped up slots that refuse the item, result slots among them
     (`menu/BlockSlot`, `knowledge/shift-click-into-block-slots.md`).
   - Run 2026-12-17: Just Dire Things' inventory holder (a send there and back) and its first
     generator (fuelled through its pad, its power out through the same pad), and Industrial
     Foregoing's Resourceful Furnace fed and emptied through pads. The furnace hands its ore
     back through any face, so a pad that sends from it needs a Filter for the ingot; with one
     it delivers (`knowledge/pack-compat-run.md`, "A machine that hands its inputs back").
     Asked whether the guide should say so, he asked back (2026-12-18): "i dont understand?
     if the pad doesnt allow output/passthough how would it be a problem?" Answered: it is
     none for a pad that only receives there; only the pad with Out switched on at the
     furnace, the one that fetches the ingots, takes the ore too. The guide is left as it is
     until he says add it.
   - NOT RUN against the pads: the rest of Just Dire Things (table rows only; Flux Networks and
     LaserIO have had one each since 2026-12-13, a Surge Bank into a plug or a node and a point or
     a linked node into a bank, both at the bank's full 20,000 FE/t; Super Factory Manager one
     since the same day, feeding, powering and emptying a crusher and a hatch with no side named),
     Integrated Tunnels as a mover (it needs its network set up through that mod's own part
     data; left out on 2026-12-18, six other movers serve our faces in rigs), whether XNet
     moves anything THROUGH a pad's door (its controller lists a pad block on a connector;
     the rig moves through our machine's faces), Industrial
     Foregoing's other machines; Almost Unified (read from the pack's config, not run); other mods' pipes and cables on our
     machines' faces beyond Pipez, Mekanism, Flux, LaserIO and SFM (Pipez item, energy and fluid pipes on a
     Resonance Crusher and two fluid hatches ran 2026-12-12; Mekanism transporters, a universal
     cable and a mechanical pipe the same day, and a Surge Bank into a universal cable at the
     cable's full 3,200 FE/t once `machine/PerTickDoors` was in; it had been 330). Functional Storage is the pack's 1.5.7 in the run
     (read off the instance's mods folder 2026-12-12).
   - FTB Chunks claims, run on the server among FTB Chunks 2026-12-12 with his world's
     settings (`fake_players: "check"`, `def_fake_player_ids: true`), not yet seen in a
     client: a stranger's config card, Photovore and Build change nothing in a claim and the
     owner's do (`FtbChunksClaimTests`). A Photovore with no placer (one placed before
     `KEY_PLACER` existed, or by a machine) is `FakePlayerFactory.getMinecraft` and eats in no
     claim. A stranger's crouch-click hatch swap is refused by FTB itself at the click.
   - For the pack world, not ours to fix: with Ender IO 8.2.14-beta a capacitor bank on a
     chunk border can take the server down when its chunks unload (upstream
     Team-EnderIO/EnderIO#1512, open; `knowledge/pack-compat-run.md`). Banks off chunk
     borders or in loaded chunks until Ender IO ships a fix.
2. **Ores and materials** (lead, nickel, silver, rock salt, wolframite, bauxite;
   datapack-disableable), in before the pack world exists. Symo, 2026-12-08, on the proposal
   (ore, raw, dust and ingot per metal; rock salt found like coal and dropping salt;
   wolframite and bauxite through the Electric Blast Furnace only): "2 go however we should
   have block form of the Ores, rock salt". Read as: a storage block per raw ore and per
   metal, a block of salt, and the salt is named Rock Salt (`design/ores.md`, with the
   twelve calls made for him).
   - Built 2026-12-08 and green locally on all three runs (284 plain, 284 bare, 317
     among the pack's mods), on pull request 2 as `33ec059` (its CI run is the gate),
     not yet seen in a client: the ores and their worldgen, drops, recipes, tags, blocks,
     the guide page, `OreTests`.
   - Since the re-gating (aca999a, 2026-12-11) every metal and the salt go into a recipe (gate
     `CraftingTests.everyMaterialOfOursIsUsed`), and the guide's ores page sends wolframite and
     bauxite to the Electric Blast Furnace. Open: a world made before the ores has none in its
     old chunks (no retrogen).
   - Read 2026-12-12 among the pack's mods (`knowledge/pack-compat-run.md`, "Our materials in
     the pack"): Mekanism's and MI's salt share `c:dusts/salt` with ours; IE's and MI's
     aluminium share every aluminium tag; no furnace recipe of the run takes our raw bauxite or
     wolframite, while other mods' machines and IE's hammer do. In this pack IE's aluminium ore
     smelts in a furnace, so the re-gated recipes' aluminium does not wait for our Electric
     Blast Furnace there (tags over items, as CLAUDE.md wants it).
   - Almost Unified in Infinity Legacy II, read from its config and classes, not run
     (`knowledge/pack-compat-run.md`): `actualgenerators` is not in its `mod_priorities`, so
     recipes give AllTheOres' lead, nickel, silver, aluminium, steel and constantan and MI's
     tungsten instead of ours, ours are hidden in JEI, and its worldgen pass takes our five
     metal veins out (Rock Salt stays); AllTheOres and MI lay those metals instead, and every
     recipe of ours takes the tag. Decided 2026-12-12, Symo: "Pack as shipped"
     (`design/ores.md`). Not seen in his world yet.
   - A recipe over a shared tag can win over ours: in the compat run Oritech's uncrafting of
     `c:storage_blocks/raw_nickel` gives Oritech's raw nickel for our raw nickel block.
     `OreTests` now holds our own recipes to 9 of ours and the game's pick to 9 of the tag,
     with a `[compat]` row when another mod's recipe is picked.
   - Not checked: the guide page in a client (GuideME does not load on the gametest server).
   - Checked 2026-12-17, read off the instance's `kubejs` folder (206 files): 53 scripts take
     recipes out, 91 filters, all by a literal output or id; none of them is one of the 28
     things of other mods and the game that our recipes take, none replaces an input or an
     output, the four tag scripts touch no tag of ours, and no script or datapack of the pack
     names `actualgenerators`. Nothing of ours is changed by the pack's scripts.
3. **The loop**: Electric Blast Furnace, Refinery, Chemical Reactor, then every recipe and
   tier re-gated (`design/progression.md`). One design note and his go per machine.
   - Electric Blast Furnace: his calls 2026-12-09 ("EBF: 1 A, 2 2, 3 b, 4 Electric Blast
     Furnace, 5 c, 6 ok, 7 ok, 8 a"); built the same day, committed in 432aef3 with CI
     green, not yet seen in a client (`design/electric-blast-furnace.md` section 8,
     `knowledge/electric-blast-furnace.md`). Defaults taken there for him to overrule: no
     fluid hatch until a recipe has a fluid; the coil names "Copper / Constantan Heating
     Coil"; a build lays copper coils only.
     Built the same day, not yet seen in a client: the furnace in JEI's blast-smelting
     catalysts (the category's heat line was there), the guide page and its three scenes,
     Jade's heat line (432aef3 shipped it as the raw key `jade.actualgenerators.coil_heat`,
     its lang file not regenerated; fixed 2026-12-09,
     `knowledge/datagen-drift.md`). Silicon, aluminium and tungsten have had uses past the
     second coil since the re-gating (aca999a).
     Fixed the same day, before any client: a lot over 99 (1,575 steel at stop 3 fitted)
     could not be saved or sent to a player. Every stack now goes through
     `machine/OversizedStacks`, and every machine is saved, synced and loaded mid-work in the
     gametests (`knowledge/oversized-stacks-in-saves.md`).
   - Refinery and Chemical Reactor: built 2026-12-11 to his calls in
     `design/refinery-and-reactor.md` section 8, committed in aca999a, not seen in a client
     (`knowledge/refinery-and-reactor.md`). The Tap brings up Thermal Brine now and Corium
     comes out of the Reactor. Defaults he read and let stand (2026-12-11, "everythign else
     seems ok"): the crafting recipes of the Distillation Tray, the Reactor Glass, both
     controllers and the Polymer Decking; the brine price, 100,000 FE of tap work a millibucket
     (so 400,000 a millibucket of Corium). Leftover water turning into salt once the sugar is
     gone stays (his call 11, 2026-12-11).
4. **Before the release**: his review of the `[balance]` table; a performance pass read off
   spark; the textures finalized or upgraded (his words: "we will fininalize / upgrade the
   textures before release"); block ids and save formats frozen from the day the pack world
   is created (the ids, save keys, codec fields, `SavedData` names and config keys are listed and
   gated since 2026-12-12, `knowledge/frozen-ids.md`). **Frozen since 2026-12-21**: his pick of
   2026-12-20, "Freeze from 2026-12-21 (Recommended)", `frozen_since=2026-12-21` in
   `gradle.properties`; from that commit on a line of either list is only ever added
   (`design/release-0.1.md`, "His picks of 2026-12-20, late").
   - Done 2026-12-18: that a machine pays its energy tier is a reading of its balance row
     (`EnergyBalanceTests.tier`, `.claude/rules/machines.md` "Every machine has a balance row"); it was a
     HAZARD and the row the acceptance judge failed. Test code only, nothing to click.
   - The guide read against the code (his "rerun the guide check", 2026-12-18; two readers, 22
     pages, every finding confirmed in the code before a page changed). Fixed: 32 stale or
     wrong facts on 13 pages (the FE column of the Electric Blast Furnace and of the plants,
     written before the energy tiers, 8,000 where an item costs 100,000; the Tesla table's
     cages, 215 where the largest has 100; Polymer Decking's recipe; "the R button"; billions
     typed as `2B`; a set number "drawn in black"; what the palette and the tabs draw; energy's
     filter; which generators warm up and which take upgrades), and the overview's tooltip said
     7 s for a flash of 7.5. Not a page's fault, and his to decide:
     - [x] **Priority and the three turning spreads.** His pick of 2026-12-20: "Priority first
       (Recommended)". Built 2026-12-21: under every spread the receivers of the highest
       priority are served first, on the clock, through a pad's door and for a whole pattern
       (`PadPriorityTests`, twelve, and three cases of `PatternPushTests`; `.claude/rules/pads.md` "Priority
       decides before the spread"). Untested in game; on the click list below.
     - [x] **A label's filter on a pad that could not get one.** His pick of 2026-12-20:
       "Remember + count (Recommended)". Built 2026-12-21: the network remembers the pads, the
       banner of every window of the label counts them (pads, where it counted filter slots),
       a blank Filter put into one becomes the label's, and such a pad changed by hand no
       longer blanks every other pad's filter (`PadLabelFilterTests`, twelve). Not saved: after a
       restart a pad is counted once its chunk has loaded. Untested in game; on the click list.
       The acceptance judge of 2026-12-21 found the Config Card and the clipboard's Import
       outside it (a pasted pad without a Filter blanked the others on its next change); fixed
       the same day, the six paste tests seen red first. Its second round found data loaded
       over a standing pad on the same network (a gadget's paste) leaving that pad counted for
       the label it wore, and no test for a card bringing a pad onto a network under a label
       it knows: fixed the same day, five more tests (seventeen). Its third round found a pad
       that lacked the filter and was cut out by a gadget still counted, and counted twice
       once pasted elsewhere: fixed the same day, two more tests (nineteen). Left as a limit
       and said in the guide: a pad whose chunk is not loaded when the label's filter is
       taken out stays counted until it loads.
       Its fourth round passed (the era script's build check run again with its output
       kept), with one leftover it did not fail and nobody has fixed: `loadedPads` keeps
       any pad standing at a spot without asking which network it is on, so a pad of
       ANOTHER network pasted onto the block of a cut-out pad before the old network's
       next look (forty ticks at most) keeps the old label's count. Open: a check of
       the pad's network there, with a test seen red first.
     - The eight groups neither reader had read were read on 2026-12-21 (one reader, every
       finding looked up in the code before a page changed). True as written: the tap's rings
       of fins, a pad aimed at a plate's edge, AE2's blocking over twenty machines, the
       refused text and the tags under the filter's box, Keep over the whole block, the red
       "out of reach" line, the label list narrowing, a redstone level "on the next tick, both
       ways". Corrected: a reporting hatch powers what touches it and nothing through a block
       (the page said "like a lever"); a fresh Out starts on Needs a signal and wears bright
       red corners (the page still said Needs no signal and dark); the banner's click hides it
       until the count changes; the three pages that describe priority and the label's missing
       filter say what the code does since 2026-12-21; the RS source's line read "the signal
       into the pad or its block" and the banner's hint "None in your inventory to give
       them", both in English and German.
     - [ ] **A lever fixed ONTO the machine a pad is on.** Read off the game's own rules, not
       run: a lever powers the block it is fixed to strongly, and a strongly powered block
       powers the blocks beside it, so the pad's block very likely hears that lever through
       the machine, as a lamp in the pad's place would. His rule of 2026-12-18 is about a
       redstone block beside the machine (not heard, gated). The guide now claims only the
       redstone block. His call whether a lever on the machine should be heard; a gametest
       either way once he says.
   - The polish check of 2026-12-18 (his "check for any release polish we should do"). Done:
     the jar holds the mod and its licence and nothing of the dev tree (it carried the
     gametests, the data providers, datagen's cache and six test structures; gate
     `checkJarShipsOnlyTheMod`, `knowledge/release-jar.md`; since later that day the same
     check also asks the jar for every class and resource the build made, 1,811 files, and
     that none of the 385 classes outside `compat/` names a class of JEI, Jade, GuideME, AE2 or
     spark, or a class of `compat/` past the two doors that ask `ModList` first: the half of
     "never a hard dependency" a server run cannot see).
     Read and clean: every lang key
     main code names is in `en_us.json`, every config key has its comment, his client log of
     2026-12-17 names nothing of ours but the showroom line already fixed. NOT RUN: the jar
     itself loaded by a production NeoForge (the pack is the first time). Picked 2026-12-20
     and built 2026-12-21: the jar is `actualgenerators-1.21.1-0.1.0.jar`, the one-line
     description "Novel generators, multiblock machines and wireless Logic Pads for items,
     fluids and energy.", and the mod ships German beside English (his "English + German";
     `knowledge/second-language.md`; the German words are the agent's, his to read for tone).
     The logo for the mods list is picked and built (Symo, 2026-12-21: "A: Tesla Array
     block"): `src/main/resources/actualgenerators.png`, 288 square, written by
     `art/mockups/generate_logo_candidates.py` (`PICKED`), named by `logoFile` with
     `logoBlur=false` in the mods.toml template; in the jar (read off the jar), not seen in a
     mods list. The sheet is `art/mockups/candidates/logo.png` (2026-12-21, three candidates made
     of the mod's own textures, `art/mockups/generate_logo_candidates.py`): A the Tesla Array
     as a block, B a Surge Bank wearing a Logic Pad, C the Tesla Array's face flat. The
     first sheet drew the two blocks with sides only as tall as the top is deep (Symo,
     2026-12-21: "why are they so squashed?"); redrawn the same day at a slot's proportions
     (sides 1.25 of the top's depth, the game's 1.22), which the script now checks.
     Built 2026-12-23, not seen in the game: numbers in German text (Symo, 2026-12-21: "German
     way: 1.000"). Click list, with the game set to Deutsch: any machine's window reads "1.000
     FE", a pad's rate "8,4M", a recipe page its seconds as "7,5 s", Jade the same; Build on a
     multiblock says "1.234 Blöcke"; "1.500" typed into a pad's Amount is fifteen hundred and
     "1,5M" one and a half million; back in English all of it reads "1,000" and "8.4M".
     In both languages: the tooltip on an injector in the network's overview says "32,000,000 of
     32,000,000 FE" (it said "32000000" until 2026-12-24), and the Resize popover of a Tesla
     Array from its second size up counts its blocks the same way. A click on a pad's Amount of
     1,500 opens the box with "1500" in it; End, a 0 and Enter make it 15,000.
     On the release day: the CHANGELOG heading "0.1.0 (not released yet)" gets its date.
   - His picks of 2026-12-13 (`design/release-0.1.md`): the dev client `-Pcompat` for the list
     below, then the jar in his world for the 2 h session; the freeze on the day his world gets
     the jar, which he names; a scripted polish of the weakest mockups as candidate sheets for
     him to pick from; the `[balance]` table read by him later (sent to him 2026-12-13).
   - Done 2026-12-09: the README's status and roster match what is built (the three unbuilt
     generators came off: "the ones currenlly built are the one we will have"); the Field
     Projector came off on 2026-12-12 ("remove it idk what it even supposed to be"). Read
     through once more against the code after the Refinery and the Reactor on 2026-12-12
     (`dbfbef7`, with the changelog for 0.1.0).
   - The numbers he asked for ("can we get number for pipez and by Almana21 Logistics
     Network", "pipe benchmark we need"): measured 2026-12-08, `knowledge/pipe-benchmark.md`.
   - The test world he asked for ("can you actually programatically build me a test world? so
     we can debug/test performance in a stable manner?", "i also want the test world"): built
     2026-12-08, `./gradlew runClient -Pbench`, `knowledge/bench-world.md`. Its server half is
     gated. First client run 2026-12-09 (`run/bench-client/bench/world-2026-12-09_17.38.58.txt`,
     the numbers in `knowledge/bench-world.md`): 15 rows of 16 ok, the even split INVALID
     (the window was not in front); its server time read 4.2 ms against about 1.0 for the
     other spreads, which a valid row has to confirm before anything is changed.
   - Fixed 2026-12-09: **a dev client among the pack's mods crashed the first time it reached
     the title screen** (`runClient -Pcompat` at launch, the bench client on Save and Quit,
     after the save). Seen 2026-12-13 for the launch: the `-Pshowroom` client (the `-Pcompat`
     set) reached its title screen, went into its world and quit without a crash (Symo:
     "fine"); the bench client's Save and Quit not yet. Jade checks every plugin setting for a
     translation in a dev run only (`CommonProxy.isDevEnv()`) and Pipez 1.2.31 has none
     for `config.jade.plugin_pipez.pipe`. Never in a released pack; nothing of ours is in it.
     Those two runs now get a resource pack from `src/devrun/resources` that names it
     (`bench/DevPackFixes`; nothing of it is in the jar). The click list has the check.
   - Built 2026-12-09: a machine that SPENDS and stopped on an empty buffer is woken by the
     power for its next step arriving (`knowledge/energy-and-balance.md`; the charger and
     the largest furnace fitted lost about 2 % at the worst before). Looked at on
     2026-12-12 and left as it is: a generator stopped on a full buffer, beside a neighbour that
     took nothing, asks that neighbour again only at its interval pass, up to ten ticks late.
     That pass carries the whole interval's worth (`autoIo`, `ticksSinceAutoIo`), so the
     neighbour gets the same FE. What is lost is what the generator could have made while
     everything downstream was full, which is a surplus nobody could take. Waking it sooner
     would need a listener on another mod's buffer.
   - Built 2026-12-12 on Symo's pick ("Ingredients + free slot", `design/hatch-directions-and-windows.md`),
     not yet seen in a client: an item input hatch's own pull takes only what a recipe of its
     controller uses, in that recipe's ratio, a slot kept free per ingredient nobody has
     brought yet (`HatchIntake`, gate `HatchIntakeTests`). Before, beside one store holding
     iron dust and calcite blend it filled every slot with whichever came first and the lot
     never started.
   - Built 2026-12-12 on the pack's versions: the jar, the dev runs and CI now use Infinity
     Legacy II's NeoForge 21.1.236, JEI 19.27, Jade 15.10.5 and GuideME 21.1.17 (it was built on
     newer ones, so a method the pack does not have yet would only have failed in his world), and
     the loader range says `[21.1.236,)` (`knowledge/integrations.md`). No client has run on them.
   - Fixed 2026-12-12, not yet seen in a client: a Tesla Array controller broken and placed back
     seeded again at once, so a rebuild after every storm kept the array in one; the cooldown now
     rides on the controller's item (gate `TeslaArrayTests.aControllerBrokenAndPlacedBackSeedsNoSooner`).
   - Fixed 2026-12-12, not yet seen in a client: a machine face or a hatch pulling out of a
     store whose slot hands out a stack a call (a drawer, a stack-upgraded chest, most of the
     pack's storage) got 64 items a pass from it, so the largest Electric Blast Furnace ran
     lots of 44 where it takes 1,575 and the largest Refinery 69 of 2,025. The pass now asks a
     slot again while the other side takes all it gave (`machine/Movers`, gate `OwnPassTests`,
     which also reads what every machine hands on by its own pass and its lot).
   - The review before the freeze (his "6 yes but we need to review everything before that"):
     four read-only reviewers on 2026-12-12, about thirty findings. Fixed the same day, each with
     its test seen red, not yet seen in a client: fluids that had nowhere to go, the crusher's
     growing batch, overlapping ingredients counted twice, the Flux Coupler's stale charge, six
     siphons on one spawner, the array's weather in the End, the dynamo's suspicious sand, three
     gestures that asked no claim (the Photovore, the card's flood, the hatch swap), a filter
     entry a modified client could send, a picker left open by a removed guest, an empty item
     name that crashed the filter window, numbers in a German client, the Resize popover's
     walks, Keep counting a store for every slot. The story, and which test guards each, is in
     `knowledge/review-2026-12-12.md`; the click list below has what to look at.
   - Fixed the same evening, not yet seen in a client: speed upgrades swapped in or out in the
     middle of an operation (seven machines take them) no longer jump its progress; a book half
     burnt fitted and finished bare paid about 40 % extra. Progress is now a share of the whole
     (`MachineBlockEntity.WHOLE_OPERATION`, gate `SpeedSwapTests`). A charged Flux Crystal
     in the Flux Coupler's recipe no longer comes back empty (gate
     `CraftingTests.aRecipeOfOursGivesNothingOfOursBackButAWornTool`), and a hatch crafted into
     another keeps its fluid (gate `aHatchCraftedIntoAnotherKeepsWhatItCarries`).
   - Fixed 2026-12-13, found by reading, not yet seen in a client: a face of ours handed out a
     whole slot in one call (1,024 cobblestone from a netherite hatch) to a mod that asked for
     everything, where the item handler's contract allows a stack; a mod that then drops it
     makes a chunk that cannot be saved. A face now hands out a stack a call (gate
     `MachineFrameworkTests.noFaceOfOursHandsOutMoreThanAStackACall`); all three runs stayed
     green and the compat run's 525 table rows came out the same.
   - Open from that review, each with its reason:
     - closed 2026-12-13: the picker's opening packet with thousands of networks is no
       defect. NeoForge sends a window's opening data unbounded and splits it past a frame (read
       from its sources), and our codec carries 30,000 networks (gate `LogicPadTests.
       thePickersOpeningDataCarriesMoreNetworksThanOneFrameHolds`, `knowledge/review-2026-12-12.md`);
     - closed 2026-12-13, untested in game (client only, no gate): the hologram's GPU buffers
       and the storm's slabs now go when the player leaves a world, not at the next world's
       first frame, and the ghosts are baked again after F3+T or a resource pack switch
       (`ModelEvent.BakingCompleted`, fired on the render thread after the atlas upload).
5. **After the release**: the port to Minecraft 26.1.2 (FTB Evolution 2 and ATM11 run there;
   the trial compile and what it found are in `design/release-0.1.md`). The trial copy is a
   local worktree, `ActualGenerators-port`, branch `port/26.1`, never pushed.

## Progression (Symo, 2026-09-09; `design/progression.md`)

The chain he asked for is built: the research (`design/materials-research.md`), the Crude Blast
Furnace, the Electric Blast Furnace, the Refinery, the Chemical Reactor, the ores and the
re-gating of every recipe and tier (aca999a, `design/re-gating.md`). Open from it:

- **Playthrough length**: his target is "near Mekanism's length, tens of hours". Not measured;
  his pack session is the first reading.
- **The Annihilation Furnace takes water and turbine blocks** ("the matter burns in the liquid,
  heats water to steam, the steam turns the turbines", `design/progression.md` line 33): no
  Steam Turbine in 0.1 (`design/re-gating.md` section 4), so after the release.

## In game, not yet seen

Everything of 2026-12-24 and 2026-12-25 below needs the same new jar on the server and on every client: a client with an older one
is turned away when it joins.

- [ ] **Chemicals and the ME system (2026-12-26)**. With Mekanism, AE2 and Applied Mekanistics: a pad on a full chemical tank
      sends to a pad on an ME Interface, with a chemical cell in a drive. The chemical is in the terminal at once and never in
      the Interface's slots. Turn it round with a Filter that allows it: it comes out though the Interface stocks nothing.
      Without a Filter nothing comes out.
- [ ] **The windows after the clean-up (2026-12-26)**. Nothing should look different; open one of each and see that it does
      not: a machine with slots in and out (Resonance Crusher), one with a gauge (Surge Bank, Spawner Siphon), a multiblock
      before and after it stands (Electric Blast Furnace, a chemical plant), a hatch of each kind, the Redstone Hatch, the
      Flux Coupler, a drill or a piece of the Arc Suit, a Filter with more than five entries, the network picker, the
      overview, the Config Card's window over a box, and the recipe pages of the blast furnaces and the plants.
- [ ] **Our windows (2026-12-26)**. Open any window of ours: the world behind it is as dark as behind a chest, no darker.
      Type half a word into a search or a name and change the size of the game's window: the word is still there. Show a
      multiblock's hologram, go through a portal: it is not in the other world, and is there when you come back.
- [ ] **The block at every face (2026-12-26)**. Open the side settings of a machine with a chest, a pipe and another machine
      round it, then of a hatch: every face shows the block that stands there, small, with the colour of its setting round
      it. A face with nothing at it keeps its letter. Hover one: the side, the block's name in grey, then the settings.
      Break the chest with the window open: its picture goes within half a second.
- [ ] **The progress bar (2026-12-26)**. Look at a machine at work, the Flux Coupler and a recipe page in JEI: a slim bar
      that fills from the left with green stripes, each pointing to the right. The Flux Coupler's second gap has a plain
      arrow, since nothing is worked on there.
- [ ] **The recipe pages (2026-12-26)**. Page through our machines in JEI: the arrow, the energy bar and the FE a tick
      stand in one place on every page, slots stand in columns right beside the arrow, a tank outside them with its amount
      under it. The strip at the bottom has the size at the left, then minus and plus, and neither moves as the size changes.
- [ ] **The network overview (2026-12-25)**. The Linking Tool on an unlinked pad, the eye on a row that has pads and a flat
      out farm or two: the window opens on Live and says "Counting from now", after a second the chart gets a column, and one more
      each second. The little buttons over it pick items, fluids or energy; a click on a channel shows that channel alone,
      "All channels" the whole network; the pictures at the bottom are what moves most, hover one for its name and its rate a
      tick. Hover a column of the chart: how many seconds ago it was and its rate. Pads: the block, its place or label, the arrows; type a part of a label or "chest"; a click on the line flashes the
      block, the button at its end opens that pad's window though you stand elsewhere. Change something there, look
      at the pad: it changed. The network line leads back, the search and the place in the list are as you left them. A pad in the
      nether or in an unloaded chunk has no button. Cut the ME network's power: a pad on its Interface says "System off".
      Injectors: what each holds and pays. In German every line fits.
- [ ] **Networks: Team, another name, a search (2026-12-24)**. The Linking Tool on an unlinked pad, the button under the
      colours, with FTB Teams in the pack: left click goes Private, Team, Public, right click goes back; Team is blue. A
      friend in your FTB party sees the network in their picker and can put a pad on it; when they leave the party the
      network is gone from their picker and their pads come off. The pencil on a row of yours: the name turns into a
      text box, Enter or the green tick keeps the new one, Esc the old one. With seven networks or more a search box
      stands over the list and is ready to type in; Enter takes the first one found.
- [ ] **One pad on many machines (2026-12-24)**. A finished pad with a filter, the Config Card on it crouched. A row of
      chests: the card on the first one, a blue box follows what you look at; the card on the last one, the window opens
      with the chest chosen and the side you clicked lit. Under the list the pads and Filters it takes, green when you
      have enough. Place: the pads go on sixteen a tick with a sound, the last line says how many. Take Off: all of them
      are in your inventory again, the Filters blank. Look at the box from inside and from far away; a box over 32,768
      blocks is red. Light a second side on the cross. The button in the lower right wears a barred ring, and two arrows
      once it is pressed. With five Filters for ten chests: five pads and "Not enough: Filter". With an ME Interface
      on the network: what you do not carry comes out of the system. With an RS disk on "Insert only" nothing comes out of
      it. In German every line fits.
- [ ] **A filter's new entries (2026-12-24)**. A filter's window, Add an entry: four buttons, Item, Tag, Mod and Name. Mod:
      type "mine", Minecraft is first, Enter picks it. Name: type `*_ingot`, the page shows the ingots it finds. More on an
      item entry: Keep 64 for coal, a second entry with Keep 16 for redstone, the filter in an In pad on a chest: it
      stops at 64 coal and 16 redstone. Slots `1-9`: things go into the first row of the chest only. A tag entry with
      Durability 0 to 10 on an Out pad: only the worn out tools leave. Leave the world, join again and open that pad: the
      filter lies in its slot and its tooltip counts its entries as before. Click Enchanted left and right: it goes on and
      back. In German every caption fits.
- [ ] **Push on a filter's entry (2026-12-25)**. A filter's list: the name on the first line, under it Allow or Block and
      In, Out, Push, green where the entry counts. On an entry's page the buttons NBT, In, Out, Push, Allow stand in
      one row; a click turns one off. Leave Push alone on: More has no Keep, no Amount and no Slots. Then a hopper into a
      pad with Push on, its filter with cobblestone on Block for Push alone: cobblestone stays in the hopper, dirt goes. The
      same filter on Out: the pad still takes cobblestone out of a chest by itself. A filter from before
      has Push lit wherever Out is.
- [ ] **A pad on an ME Interface and on a Refined Storage Interface (2026-12-24)**. A chest with an Out pad, the
      Interface with an In pad, one channel: the items show up in the terminal at once and never lie in the Interface's
      nine slots; two drives with different priorities fill in the order AE2 says. Keep 100 on the In pad: it stops when
      the whole system holds 100 of an item. Then the pad on the Interface on Out with a chest's pad on In: without a
      filter nothing leaves but what the Interface itself stocks; with a filter that has an Allow entry for iron, iron
      leaves the system. On a public network nothing leaves the system, filter or not.
- [ ] **The even split (2026-12-23)**. Spawner Siphon, pads, Crystal Charger with the largest crystal in it: no siphon
      sits full while the charger is empty.
- [ ] **AE2 into many single blocks (2026-12-24)**. The Draconic Evolution fusion setup: one network, the provider's
      pad, the core's pad on priority 0, the injectors' on -1, all on one channel, Keep 1 on every pad, and the provider's
      Lock Crafting on "Until primary crafting result is returned", with the made item sent back into it. Ask AE2 for
      two crafts: the first item of the pattern lies on the core, one item on every injector round it, the craft starts
      with the redstone signal, and the second goes in once the made item is back in the provider. Then the same with an
      altar of any other mod.
- [ ] **The Arc Pylon's four modes (2026-12-24)**. The button in its window goes round: Hostile mobs, All mobs, Everything
      (a skull), Players only (a head). On "Everything" it strikes a named cow and you in survival; on "Players only"
      you and no mob, and what you lose lies on the ground. With PvP off in `server.properties` it strikes no
      player and says "PvP is off". What it kills gives you no "Monster Hunter". With its nine slots full it lets the
      mobs be and its window says "Output is full", on "Everything" while it strikes you as well.
- [ ] **A fresh pad's Push says "Ignored" (2026-12-23)**. Place a new pad, open Push: Redstone is on "Ignored". A pad
      that stood before keeps what it had.
- [ ] **Controllers at the bottom, joined walls, glass (2026-12-23)**. Every structure from before says it is not
      formed until its controller stands in the lowest course, in the middle of the front (what is in it stays): Growth
      Chamber, Particle Collider. The Geothermal Fissure Tap has it in the side of its cap, as it always had before
      2026-12-23; one laid on 23 or 24 December is taken down and built again. Then look at the
      roofs and the edges: one plate with one rim round it, no grid; a hatch at an edge has the wall's own edge
      (brown on the collider, bolted on the chamber). Reactor Glass: clear, with a steel frame round each window.
- [ ] **The Particle Collider's small housing (2026-12-23)**. Build lays a box of 3x3x3 in the middle of the ring's
      front, the ring runs into it on both sides; three sizes, 15, 23 and 31 long.
- [ ] **The tools and the Arc Suit (2026-12-23)**. `runClient -Pshowroom`, then `/showroom go stores`: the chest at the
      north end has one of each, charged, with the modules and more crystals beside them. Then `/gamemode survival`: in
      creative nothing costs charge, nothing drops, the drill does not tune and a worn piece opens no window.
      - Any of them: the tooltip says what it costs. With the crystal taken out, a hit on a block, a mob or a log
        says that there is none in it.
      - Any of them: pick a Flux Crystal up in the inventory and right-click the tool with it; the crystal in the picture
        changes and the old one is on the cursor. Used crouched at nothing the tool opens its window; a piece you
        wear opens on a right click in the inventory.
      - **Tuning Drill**: its window has three buttons, 1x1, 3x3 and vein. On 3x3 nine blocks are outlined before the
        swing and nine go; crouched only one. On vein one swing takes the whole ore. After some stone the
        window says how much faster it has become on stone.
      - **Arc Cutter**: cut an oak at its foot: the whole tree falls, leaves and all. Put a log hut against the trunk: it
        stays. Logs of the same wood that touch the leaves go with the tree, four logs far. Use it on a pumpkin
        (carved), a full hive (honeycombs) and your wolf in armour (the armour drops), each 200 FE; look whether
        the arm swings and it sounds as with shears.
      - **Arc Caster**: shoot into a few zombies at night: a crack, a blue arc, and it jumps from one to the next. Your
        dog and a cow beside them take nothing.
      - **Arc Suit**: with the crystal in the chestplate the armour bar is full, taken out it is leather. Sight: the
        night is bright. Flight: jump twice. Servo: walk up a hill without jumping. Damper: jump off a tower.
        Look at the suit on yourself from behind and in front (F5).
- [ ] **The stores (2026-12-23; every client needs the new jar, the protocol is 5)**. `runClient -Pshowroom`, then
      `/showroom go stores`; or by hand:
      - Any of them: put the controller down, carry Flux Glass and casing, press the Build tab. The walls are
        glass while you have it, then casing, and Racks or Crates you carry go inside. The window is
        a frame of steel with nothing across it. A hatch used crouched on the floor or the top goes in; on
        a wall it says that the wall takes none.
      - **Flux Vault**: click a cell of a Flux Rack with a Flux Crystal, the cell takes its colour. Mixed metals show
        side by side. When the vault stands the cells light up, and the window says how many crystals of each
        there are and how often they count together. Break the controller and put it down again: the charge
        is still there.
      - **Stratum Tank**: pour water, lava and Thermal Brine in at the controller or a hatch. They lie in
        layers behind the glass, the brine under the water. A bucket on a line of the list takes that fluid.
        A crouched click with an energy hatch on its floor says that a Stratum Tank takes none.
        Look at the layers from every side and through the top edge: nothing flickers.
      - **Depot**: put a stack of iron blocks in; the list has the block, the ingot and the nugget. A click takes a
        stack, a right click half, a shifted click sends it to the inventory. Type into the search box. With
        every Crate taken, hold something new over the list: a red line says that no Crate has room.
      - **Crate** on its own: a click with items puts them in, an empty hand takes a stack, a crouched empty hand
        says how many are in it. Break it and put it down again: they are still in it, in creative too.
      - The Build button with Racks or Crates in the bag: a grey line says how many go inside.
      - Any item or fluid hatch of any multiblock: the slot for a Filter is the one with the faded funnel.
- [ ] **The four machines that work in the world (2026-12-23; every client needs the new jar, the
      protocol is 4)**. `runClient -Pshowroom`, then `/showroom go world` and `/showroom go plants`; or
      by hand:
      - Any of them: the **Area** tab at the window's right edge opens three rows of size and offset; an
        arrow is one block, a right click or shift four; the eye draws the box in the world and it follows
        the numbers. A bare machine stops at 5, one with an Ultimate Tier Upgrade at 33.
      - **Block Shifter**: put it down facing a block. The first stone takes two seconds, every other half
        a one. The button beside the ramp goes from Break to Place to Swap. Take it down and put it
        down: it still knows the stone. With four Stack Upgrades and an Ultimate Tier Upgrade or without one, a
        slot fills to 64, 128 or another whole number of stacks, never to 72.
      - **Pump**: over a 2x2 of water on "Pump" the tank fills and the water stays; over a single source it
        says why it stands still. On "Drain" the pool is gone from the top down, and cobblestone in its slot
        fills the hole.
      - **Harvester**: ripe wheat is cut and stands there young in the same moment. An oak comes down
        whole and a sapling stands where its trunk was. Throw a stone into its area: it stays there.
      - **Arc Pylon**: two blocks tall. Zombies in its box are struck by arcs that jump from one to
        the next; their drops are in its slots, the tank fills with Liquid Experience and a click on it
        with an empty hand gives you the levels. A cow is struck only after the button says all, your dog
        only on "Everything". What an arc did not kill goes on as before and does not walk up to the pylon. With the mouse on
        its ball, Jade shows the machine.
- [ ] **Sounds (2026-12-23; the playing is client code no test loads)**. In the showroom, with the Blocks slider up and
      subtitles on: (1) Walk past the Resonance Crusher while it works: a low, quiet ringing that goes on without a gap or a click,
      another note for another ore, and it fades within a second or two of the last item. (2) Walk along several machines
      of one kind: it gets no louder than two of them, and the loop hands over as you walk without popping. (3) Finish a
      multiblock with its last block: one short clank; leave and come back: none. (4) The Particle Collider from a standing
      beam: the note climbs for a minute, a strike when a batch is through. (5) The Tesla Array at work, its small and its
      largest size: the larger is deeper. (6) The Drilling Rig on its way down clanks about once a second; an explosion
      beside a working Growth Chamber cracks. (7) Link a pad, then leave the network: one dull knock each, the second lower. (8) Set
      `machineVolume = 0` in `config/actualgenerators-client.toml`: the machines are silent, the Linking Tool is not. Say
      of each clip whether it annoys after five minutes: most run all day.
- [ ] **The Wrench on other mods' blocks (2026-12-22)**. With our Wrench: a click on a Create
      Gearbox or an AE2 ME Drive turns it, a crouched click takes it down; a crouched click takes a Mekanism Energized Smelter or an Ender IO Fluid Tank down. With another
      mod's wrench (AE2's, Create's): a crouched click on a hatch of ours flips its IN or OUT toggle,
      as our Wrench does.
- [ ] **The Wrench on our own machines (2026-12-22)**. A click on a Resonance Crusher turns it a quarter
      clockwise and opens no window; a crouched click puts it into the inventory with its upgrades
      and items. The controller of a standing multiblock says "Not turned: its multiblock stands" on a click
      ("... is being built" while Build runs) and comes down with the batch it works on on a crouched one. The
      same with AE2's or Create's wrench. Hold the mouse over the Wrench: two lines, what it does and that the
      stored FE is lost.
- [ ] **A crusher keeps its calibrations when it comes off (2026-12-23)**. Calibrate a Resonance Crusher on iron
      ore, break it or take it down: its tooltip says "Tuned to 1 material"; placed back it crushes iron at full
      speed at once.
- [ ] **Five Flux Crystals (2026-12-23)**. The creative tab and the recipe viewer show Lead, Nickel, Silver
      (amber in a silver cup), Lithium and Darmstadtium (violet in a teal cup), smallest first; the tooltips
      hold 2M / 8M / 32M / 128M / 512M FE. Load the Flux Coupler with a Silver and with a Darmstadtium one:
      its picture holds an amber and a violet shard.
- [ ] **The furnace's floor after a wait (2026-12-23)**. Pour one bucket of Corium on the controller of a formed
      5x7x5, wait ten seconds, pour eight more: every one goes in and the heat reads 100%; the tenth says
      "The floor is full".
- [ ] **What the review of the Wrench changed besides (2026-12-23)**. (1) A formed Annihilation Furnace: a bucket of
      lava used on the controller goes on to the floor, an empty one takes it back. With Mekanism's Gauge Dropper the
      lava stays and the line over the hotbar says "Only a whole bucket goes on or off the floor". In a claim that
      lets others use blocks and not build, a friend's bucket changes nothing and says "You may not build there" or "You may not change blocks here". (2) A controller placed a
      few blocks under the world's top, Build pressed: "Part of it would be outside the world: move the controller
      or pick a smaller size", and no casing leaves the inventory. (3) Name a stack of Machine Casing in an anvil and press Build: it lays them.
      (4) In the recipe viewer, a calculator's Blocks page: where the bill is longer than the page its heading reads
      "Made of (+3)", the number of lines left out. The steel page draws the Crude Blast Furnace, the pages for
      tungsten and aluminium the Electric one.
- [ ] **The Growth Chamber, the Drilling Rig and the Particle Collider (2026-12-22; no test loads the
      client's side)**. In the showroom (`runClient -Pshowroom`, `/showroom go plants`) the three stand
      at their first size and run. For the building: creative, flat ground, each controller placed alone, its window opened, the
      eye pressed. (1) The hologram: an upright vessel with cut corners and a glass strip up each
      side; a derrick that narrows to a crown with a pipe down the middle; a ring of arches with a
      box in front. Step the size with `+`: no stutter on the largest ring (31 across). (2) Build
      with the blocks in the inventory: the walls join into one surface with no block borders, the
      controller and every hatch in it; the glass shows the inside, the tube shows a beam that
      turns the corner where the ring does. (3) The chamber with an energy, an item and a fluid
      input hatch and an item output hatch, sand, one Nether Quartz a batch and Thermal Brine: the
      window counts up; a piston pushed or pulled back beside it: "Shaken", the arrow jumps back by a
      tenth, at most once in five seconds. A chamber of the first size on a floor laid for the
      second stands. (4) A Thermal Probe used in a chunk: under the heat line a chat
      line with four ores and their percent (in the End: "No ores for a Drilling Rig here"). A rig there with FE and Drilling Mud: "Drilling: n of
      m", then those ores in those shares; a second rig in the same chunk: "Shared by 2 rigs" and
      half the FE. (5) A collider with lead and nickel: "Beam: n of 2 TeV" climbs for a minute,
      then a Darmstadtium Ingot every 20 s; the power cut for a second costs five of the climb. An
      Echo Shard and an Amethyst Shard in the smallest ring: "Needs 7 TeV". (6) The recipe viewer:
      a page for each kind, the colliding one with its beam, and the three in the Multiblocks tab;
      the guide's three pages with a structure each. (7) The Ultimate Tier Upgrade and the
      ultimate hatches take a Nether Star and a Darmstadtium Ingot.
- [ ] **Chemicals on the pads (2026-12-22; server and every client need the same jar)**: with
      Mekanism, a pad's window has five tabs, the third a violet flask, "Chemicals"; none of the
      five pictures touches its box or its triangles. A pad on a chemical tank's front with Out
      (its redstone button on Ignored), one on another tank's back with In, a charged Energy
      Injector: the gas crosses, the line under the numbers says mB/t. A Filter in that tab's
      slot: right click its entry slot with a filled tank, or drag a chemical in from JEI, and
      the entry shows the chemical's picture in its colour and its name; crouch and use a Filter
      on a tank and its chemical is listed. Push on, Out off, and the tank set to eject: the gas
      crosses with nothing configured but the door. A pad set up before today still has every
      Filter on the tab it was on. A client with an older jar is refused at the door with a
      message naming the mod.
- [ ] **The Build tab's shopping list (2026-12-22)**: hover the Build tab of a controller that
      does not stand: a line for each block with "carried / needed", red where some are missing,
      green where there are enough; step the size and the numbers follow; put a stack of Machine
      Casing into the inventory and its line goes up. On a standing box, open Resize, set a
      bigger size and hover Rebuild or the tab: the same list, with the old walls counted in.
- [ ] **The recipe viewer (2026-12-22; no test loads the viewer's side)**. (1) Look up a Refinery's
      uses: its recipes show tall gauges with the amount under each, an energy bar on the right,
      an arrow with the seconds over it; under the line a size with a `+`, and a click on it
      steps 3×7×3 to 5×9×5 and changes the batch and the FE/t. (2) The **Multiblocks** tab of the
      same lookup: the structure stands in the picture, casings joined; `+` makes it larger;
      Blocks lists blocks and "Made of", a click on a slot opens that item's recipe; Output shows
      batch, seconds, FE/t, takes and makes a minute; `<` and `>` change the recipe. (3) **Goal**:
      a small window with a number field; type `500`, Enter: the page is back with the smallest
      box that makes 500 a minute; `100M` gives the largest and says how many in red. (4) In a
      Resonance Crusher's window a click on the arrow opens the crushing pages; the `+` on one
      puts the ore from your inventory into the crusher. (5) A click on the arrow in a formed
      Electric Blast Furnace's window opens its recipes and its calculator. (6) Pages exist for
      the Annihilation Furnace, Photovore, Enchantment Combustor, Geothermal Fissure Tap and
      the Crude Blast Furnace's fuel. What to look at in each: nothing over anything else, no
      black or purple block in the picture, no stutter while the size is stepped on the Tesla
      Array (its largest is the worst). (7) A Drilling Rig's Output (2026-12-23): under the ore
      stands "Up to 50% of the ore" (Nether quartz and gold: 67%) beside the rate, and a Goal asks for more rigs than before.
- [ ] **AE2 patterns of items and fluids (2026-12-22, run on the server only)**: a pattern provider
      with a pad, Push on for Items and Fluids on one channel; a Modern Industrialization
      Electric Blast Furnace with a pad on its item input hatch and one on its fluid input hatch,
      In on for both kinds on that channel; a processing pattern with an item and a fluid. The
      items and the fluid arrive in the two hatches of one furnace and the job finishes. A
      Chemical Reactor needs one pad with both kinds on. The same with an Immersive Engineering
      Mixer (sand, gravel, clay and water: a pad on its item side and one on its fluid input), an
      Oritech Refinery (two of its Machine Cores) or an Advanced Rocketry Chemical Reactor.

- Built 2026-12-21 on his picks of 2026-12-20 (priority, the label's filter, German, the jar's
  name), none of it seen in a client:
  - Three chests behind receiving pads on one channel, one at priority 5 and two at 0, the
    sender on Round robin: only the chest at 5 fills until it is full, then the other two
    take turns. The same on Random, and on Even split (the two share once the first is full).
  - Three pads wearing one label, one Filter in your inventory and no more: set the Filter up
    in one pad. The red banner in EVERY window of that label says 2 pads have no filter. Put a
    blank Filter into one of the two by hand: it becomes the label's filter and the banner
    says 1.
  - At the pad that still has no filter, change its Amount by hand: the other pads keep their
    filter (before, every one of them went blank).
  - The same through the other doors, no blank Filter in the inventory each time: a Config
    Card holding a labelled, filtered pad pasted onto a third pad of the network (and flooded
    over a row of them), and that pad's Export text imported into another. Each time the
    banner counts the pad that got no filter, and a number typed on that pad leaves the
    others' filters as they were.
  - Deutsch: a Hydrostatic generator with no water over it says "Kein stilles Wasser", a
    Photovore with nothing to eat "Kein Licht als Futter", a build that runs out of a block
    "Fehlt: <name>".
  - The game set to Deutsch: every window, tooltip, Jade line and item name of ours is German,
    and no line of a window is squeezed or cut with "…" where the English one is not. The
    words are in `knowledge/second-language.md`, his to change.
  - The mods list: the description reads "Novel generators, multiblock machines and wireless
    Logic Pads for items, fluids and energy."; the file is `actualgenerators-1.21.1-0.1.0.jar`;
    the logo beside it is the Tesla Array as a block, sharp pixels, not blurred.
  - A machine wearing a pad that lacks its label's filter (the banner counts it), copied and
    pasted over itself or another standing pad by a gadget that pastes blocks with their data
    (the Cut and Paste Gadget, `/clone`): the banner counts what the pad there now lacks, no
    more.
  - The same pad cut out with the Cut and Paste Gadget and not pasted: the banner in the
    other pads' windows goes down by one. Pasted somewhere else: it is counted once, and a
    blank Filter put into it takes the count to nought.
- After his review of 2026-12-18 (built 2026-12-19, none of it seen in a client):
  - Crystal Charger, fully fitted, a Darmstadtium Flux Crystal charging: the FE/t line is the
    charger's real draw, never a nine-digit negative; with the buffer empty it is 0 at once.
  - Any generator on a full buffer with nothing drawing: its FE/t is 0 on that tick and comes
    back when something draws. A Photovore or an Impact Dynamo shows a figure on the tick it
    is paid and 0 between; a machine fed less than it draws flickers between its rate and 0.
  - The showroom's Tesla Array (`/showroom go base`): its buffer stays near empty while the
    bank and the machines take, and its pad's window still says 8.4 MFE/t. Turning Push on
    changes nothing you can see.
  - Two senders on one network, one with an empty chest behind it: the other keeps sending
    at its Delay.
  - The pad in the inventory and in JEI: the placed plate with a white ring, a bit bigger
    than before, no blue.
  - The Flux Coupler in the inventory: empty, the U clip with the blue arc; with a crystal
    in, the low clip with that crystal's shard (lead blue-grey, nickel green, lithium pink);
    it changes when the crystal goes in and comes out.
  - The Link Range Upgrade: the Unbound Link Card's shape in grey with a blue signal mark.
    The Ultimate Tier Upgrade: a strong purple.
  - Every square button wears a small picture: the side button of any machine, the redstone
    mode button (another picture for each of the three modes), a controller's eye (hologram
    on and off), the Tesla Array's two, the Flux Coupler's switch (charging and
    discharging). Each readable on its button's colour.
  - A standing multiblock, Resize pressed, then Escape, then the window opened again: the
    popover is up again with its numbers and its Cancel; Cancel takes the outline away.
  - Linking Tool held near two or more pads, through a wall, crosshair moved left and right
    of a label: no words or triangles go dark behind a neighbour's plate.
  - An item thrown into Corium burns as in lava; a netherite ingot stays.
  - A lever or a redstone block on the MACHINE and not touching the pad: the pad does not
    hear it. The same beside the pad: heard, by every pad in that block space.
  - A fresh pad set to Out on a channel: bright red corners, and nothing leaves until a
    lever beside the pad is on or Out's torch is set to Ignored.
  - Crude Blast Furnace with coal and no charge: only "Nothing to work on", no "No fire";
    unformed windows say "Not formed" once; the Annihilation Furnace reads "Heat 0%" and the
    tap "Pocket 0%" in plain colour.
  - Crude Blast Furnace broken while the arrow runs: the dust and the blend lie there, no
    steel; the coal already burnt is gone.

- The Flux Coupler and a second kind of crystal (2026-12-18; the rest of the three crystals
  he saw that day): load a second kind after the first is spent and the coupler stops
  until the old empty is taken out of the output slot.

- The words the screens placed themselves (2026-12-18; not seen in a client). Nothing here
  should look different from before, except the two marked NEW:
  - Any machine window: its title and "Inventory" where they stood; the ramp bar's
    percentage in the middle of the bar.
  - The side panel of any machine: the kind tabs' letters (I F E R), the six faces' letters
    (F B L R U D), "IN" and "OUT" on the auto buttons; every cell still clicks.
  - Redstone Hatch window: its title, the six rows' mode names on the left, "Giving off N"
    on the right of the row in use.
  - Annihilation Furnace: the efficiency percentage on its bar. Tesla Array: the weather
    figure ("×1", "×2", "×20") beside its mark.
  - NEW, Flux Coupler: from 100,000 FE/t the rate reads "100k FE/t" (it was a squeezed
    "100,000 FE/t"); under that it is the grouped number as before; the upgrade slot's
    tooltip still gives the exact figure.
  - NEW, the config card used on a pad that touches others: the question is wider, and "This
    pad and every touching pad on the same face" stands whole on its button without
    scrolling.
  - Linking Tool used crouched: the overlay options, four switches with ": ON" / ": OFF",
    and Done.

- The held reason (2026-12-18, his pick "(a) Hold one second"; not seen in a client):
  - A machine that stood still for more than a second and is given what it lacked: the line
    is gone at once, not a second later.
- His review of 2026-12-17 (nothing of it seen in a client; showroom, `/showroom go mods` for
  the infusers):
  - Refinery, Chemical Reactor, Geothermal Tap, standing: no size row in the window (the
    Electric Blast Furnace he saw 2026-12-18). Break a casing: the row is back.
  - A controller not yet built: at the smallest size there is no minus, at the largest no
    plus; in between both.
  - Pad window: Keep at 0 has no minus (Amount and Delay he saw 2026-12-18).
  - Network picker: the cross is only on a network of yours with no pad and no injector on
    it; Leave only while the pad is on a network; with no network the list reads "No
    networks yet" and under it "Name one and create it".
  - Filter window: Reset only while there is something to reset, Match only on an entry it
    can change.

- The windows whose text moved into the menu (2026-12-17, nothing of it seen in a client):
  - Network overview (the eye in the picker): under the owner's line a second line, "Centre
    x y z", with the numbers; the list starts a little lower and shows 14 rows.
  - Overview, a channel carrying three or four kinds: the row reads "White · I F E R · 2▲ 3▼"
    (letters, the counts still on the row); its tooltip lists the kinds by name.
  - Overview, an injector far out: its row drops "FE", then the capacity, never the position;
    an unloaded injector's tooltip says "Unloaded".
  - Filter window, an entry's tag page with nothing typed: the hint is two rows ("Type a tag
    above, or click the" / "slot with an item to see its tags"), neither past the window.
  - Filter window with no entry: "No entries: anything passes" stands whole on its own line.
  - Filter named on an anvil with a very long name: the title ends in "..." inside the window.
  - A controller's size row and the Resize popover look as they did; the Energy Injector's
    network button cuts a long network name with "..." inside the button.
- The guide (2026-12-17, nothing of it seen in a client):
  - The guide's index lists "For Pack Makers" last; the page draws no red error box, its
    links open the crusher, furnace, plant, ores, storage and pad pages.
  - The ores, Resonance Crusher and Generators pages: the link "For pack makers" opens it.
- The names (2026-12-17, nothing of it seen in a client):
  - The filter's window: a row's marks read IN, OUT and A or B, none over another; an entry's
    page has the buttons IN, OUT and Allow or Block side by side, the text inside each. The
    filter's tooltip says Allow and Block.
  - The Config Card says "Setup copied" and "Setup applied"; the network picker's rows say
    "Click: join this network".
- The upgrade panel (2026-12-17, nothing of it seen in a client):
  - Close the window with the panel open and open another machine: the panel is the way it
    was left.
  - Rows: an empty one reads a grey "none fitted"; a generator's cost is a red "... % yield".
    Sixteen energy upgrades read "no transfer cap". The tier row: "Tier: Iron", "2x speed",
    "1x batch".
  - Hover a slot in the panel: the same tooltips as before. Hover the tab: "Upgrades".
  - A fifth speed upgrade shift-clicked stays in the inventory; a tier shift-clicked goes
    into its row.
  - With a stack on the cursor, click the panel's background: nothing is thrown.
  - At 1440p or 4K, auto GUI scale: the open panel does not run off the left of the screen.
  - The Electric Blast Furnace, the Refinery, the Chemical Reactor: no tab while nothing
    stands; standing, the tab above the Build tab and four rows, no tier.
  - The Energy Injector: the range and card slots are the first two of the bottom row; its
    energy upgrade is in the panel.
  - A readout line cut with an ellipsis (any window): hover it and the full line is the tooltip.
- The pad's look in the world (2026-12-16, nothing of it seen in a client):
  - Out's torch set to "Ignored": the corners go plain. "Needs no signal": dark red.
  - Sixteen channels on one pad: every piece of the ring is one channel, lowest first,
    clockwise from the top.
  - In another pad's window untick the kind's carry box: every pad that only did that kind on
    that channel loses the colour at once, without being touched.
  - The gray channel reads lighter than the plate, the black one darker.
  - From far off, and with shaders on, the ring neither shimmers nor fights the plate; and the
    same in the pack (Sodium).
  - Linking Tool in hand: the triangles are dim on a paused pad and on a pad on no network.
- Corium's new look (2026-12-16): a bucket of Corium poured on the floor and in the Annihilation
  Furnace: bright cells with a dark violet skin between them, breathing slowly; the flowing
  sides and the bucket's window show the same melt; the tank in a hatch window too.
- Pads with a builder's tool (2026-12-16, both tools run on the compat server only, by a test
  player):
  - A wall of barrels, pads in the OFF hand, an iron Construction Stick: crouch and use the
    stick on the front of one barrel. A pad goes on every barrel in reach (iron: 27), each
    yours (the Linking Tool links them without "not yours").
  - The stick crouch-used on the TOP EDGE of one of those pads: the next course gets its pads.
    With a Config Card that holds a pad in the off hand instead, the new pads come set up like
    the card's (network, label, channels).
  - By hand: a pad aimed at the EDGE of a pad goes beside it, on the machine behind its own
    spot. Aimed at a pad's FRONT: nothing happens, and no pad appears on the machine's far side.
  - A Building Gadget: crouch-use it on a pad (it copies the pad), mode Surface, then use it on
    a bare machine of a wall from a few blocks off. A pad goes in front of every machine in
    range, one pad out of the inventory each. They are nobody's until someone links one: the
    first player who links it owns it.
  - The Cut and Paste Gadget on a row of machines with pads behind them: cut, then paste a
    few blocks on. Every pad stands on its machine again, on its network, set up as it was,
    its filter and upgrades in it; nothing lies on the floor. (Run on the `-Pcompat` server
    2026-12-18, a row of six and a floor of twenty-four with the pads on top; before that
    day the row arrived bare with its pads on the floor. A floor of twenty-four with the pads
    UNDER the machines still arrives bare, every pad and upgrade on the floor where it was
    cut, the pads' settings gone: seen on the server that day. A pad that waits for the
    gadget would fix it; whether it should is his pick, `knowledge/pads-and-builders-tools.md`.)
- Building and resizing when something interrupts it (2026-12-16, run on the server only):
  - A controller with the hologram OFF and a dirt block where a wall goes: press Build. The
    hologram comes on, the dirt is red, the bar reads "1 block in the way, marked red; dig it
    out first" (or "Building N blocks" with the red mark still showing when other blocks can
    be laid).
  - A standing furnace, the Resize tab: the popover opens AND the hologram shows the new size,
    amber on what comes down. Cancel with nothing in the way: the hologram goes. Cancel with
    "N in the way" in red: the hologram stays, so the red blocks can be dug.
  - Start a big build and walk away past the box: "Build stopped: you are too far away". Come
    back, press Build: it goes on where it was.
  - Start a resize to a bigger box, press the tab again while the old walls come down ("Build
    stopped"). Press it once more: "Rebuilding: N down, M up", the rest of the old walls come
    down and the new box forms. The same after leaving the world mid-resize and coming back.
  - Die beside a running build: nothing more is laid, and nothing of the old walls is taken
    after the death; everything carried lies where it was dropped.
- The pads' redstone per job, the spread per pad, buttons that cycle both ways (2026-12-16, run
  on the server only). Survival, the showroom world:
  - A role that is off shows its torch unlit.
  - A hopper into a pad with Push on: items pass, with a redstone block beside the pad too (a
    fresh pad's Push ignores redstone). Push's torch to Needs no signal: the hopper keeps them.
  - The spread button on a pad with NO network: it cycles (NF, RR, RN, ES; right click back).
    Two sending pads on one channel into two chests, one NF and one RR: the first fills the
    nearest chest only, the second fills the two in turn.
  - The network overview (the eye in the picker): no spread beside a channel.
  - Any machine: the R button and every face square of the side panel go one on with a left
    click and one back with a right, the tooltip listing the choices. A hatch's face: either
    click flips it. The Tesla Array's seed button: by hand, whenever it can, on a redstone
    signal, and back with a right click.
- The frame is the casing, and his recipe words of 2026-09-09 (2026-12-16, run on the server
  only). In JEI, survival:
  - No Machine Frame anywhere: not in the creative tab, not in JEI.
  - Every machine's recipe has a Machine Casing in the middle. The casing itself: four steel
    round a Refractory Bricks block, four casings.
  - Impact Dynamo: amethyst OR quartz above and below (JEI cycles the two), steel left and
    right, copper corners. Enchantment Combustor: an enchanted book on top (any enchantment),
    nether bricks left and right, an enchanting table below. Resonance Crusher: a Magnet on
    top, sticky pistons left and right, copper, steel, copper below.
  - Logic Pad (four): amethyst on top, iron, an ender pearl, iron, then copper, redstone,
    copper. Linking Tool: the pearl between the two iron prongs. Energy Injector: the pearl
    bottom middle. Config Card: paper, redstone, paper, no pearl.
  - Photovore: Reactor Glass, glowstone, Reactor Glass over four Geothermal Casings and a
    Circuit Board. Surge Bank: four Geothermal Casings in the corners, a board on top, lead
    blocks left and right, a Constantan Heating Coil below. Flux Coupler: four Geothermal
    Casings in the corners, the coil on top, Reactor Glass either side of the crystal, a
    board below.
  - The guide's first page opens on the Machine Casing and shows its recipe.
- His review's fixes (2026-12-16, run on the server only). Survival, the showroom world:
  - A Crude Blast Furnace with nothing in it: the red line right of "Inventory" says "Nothing to
    work on". Coal alone: the same. Coal, ONE iron dust and a blend: "Needs more input". A
    second dust and no output hatch in the wall: "No Item Output Hatch". An output hatch full of
    cobblestone: "Output is full". Dust and blend, no coal: "No fuel". Lit: no line. Jade shows
    the same line under the block's name.
  - Every other machine, fresh: the crusher "Nothing to work on", a generator its own
    ("No still water above", "No spawner", "No light to eat", "Nothing has landed"), a
    controller with a missing wall "Not formed", a plant without power "Not enough energy" or
    "No Energy Hatch". A lever on a machine set to run without a signal: "Held by redstone".
  - Coal, dust and blend clicked into the furnace's input hatch by hand: it lights at once.
  - JEI, the Refinery, the Chemical Reactor, both furnaces and the crusher: no slot on another,
    an amount beside every item and fluid, "FE/t · s" on the crusher's page and no frequency.
  - The tier upgrades' tooltips: 2 / 8 / 32 / 128 / 512 items a tick, no fraction.
  - A pad with an iron tier or better: Delay steps down to 1, and at 1 its Amount tops out at
    the tier's items a tick; left alone it still reads the tier's own wait, muted.
  - The pad window's top: with Out on and the Items box of a channel ticked, the tab and the
    palette cell show the triangle; untick the box and it goes; pause the pad and it dims.
  - A network of one pad reads "1 pad"; "1 block in the way".
  - Jade on a multiblock controller: "3x3x3 box, 2 items at a time".

- Across a relog (2026-12-13, run on the server only): a Resonance Crusher partway through a
  crush (its arrow part full), leave the world and load it again: the arrow is where it was
  and the crush finishes. A machine set to run with a signal beside a lever that is on, and a
  pad whose channel runs with a signal: after the relog both run with the lever untouched, and
  a machine set to run without one stays stopped. A Tesla Array seeding on a signal, a lever
  held on beside it: loading the world seeds no storm.
- Three new item textures (2026-12-13, his picks off `art/mockups/candidates/tools.png`; the
  fourth, the Machine Frame, left the mod on 2026-12-16): the Wrench one open jaw
  with a red grip, the Linking Tool (A since 2026-12-15) a steel wand on a purple grip with a
  blue crystal and three sparks at the tip, the Filter a round steel sieve with one lit cell. In
  the inventory, in a hand and in JEI.
- The balance review (2026-12-15, `design/energy-tiers.md`, run on the server only): the pads,
  the injector and the Linking Tool crafted with a copper ingot (JEI shows copper, no board); a
  pad network with its injector drained still moves energy and stops moving items; a 5x5 tap on
  bedrock reads 833 FE/t at the top of its ramp (it read 7,500); a Crystal Charger with sixteen
  energy upgrades fills ten crystals a tick; the Electric Blast Furnace on copper draws 500 FE
  a tick for each item of its lot (1,500 at the smallest stop), the Refinery and the Reactor 500
  an operation, the crusher 20 bare (the smaller ladder of `design/cost-ladder.md`).
- The cost ladder (2026-12-15, `design/cost-ladder.md`, run on the server only): JEI shows the
  new recipes (Reactor Glass and Distillation Trays out of Machine Casing and silicon, Geothermal
  Casing out of Machine Casing, Polymer, copper coils and magma, the Extreme Temperature Casing
  out of Geothermal Casing, tungsten and obsidian, the Tesla's coil, cage and deck out of that,
  the Surge Bank, Photovore and Flux Coupler dearer). The Extreme Temperature Casing in the
  inventory and laid loose: a brown-grey scorched steel; an Annihilation Furnace built of it
  forms, its walls one surface with glowing vents, its hatches joining the wall, the hologram
  and Build asking for the new casing. A furnace standing in an old world of Machine Casing no
  longer forms until its walls are swapped.
- AE2 and Metallurgic Infusers (2026-12-13, run on the server only, his question in
  `design/pads-and-ae2-patterns.md`): a pattern provider with blocking on, one pad on a side
  (I/O network) and one on its top (infusing network); three or more infusers, each with a pad
  on the face that takes the copper (I/O, IN, and sending the alloy back) and one on the
  infusion face (infusing, IN; the bottom as Mekanism ships it, not the energy face, which
  takes redstone too and burns it); a processing pattern of copper ingot + redstone for infused
  alloy, a job for several. Every infuser gets one whole pattern (copper and redstone in the
  same machine), never two at once while blocking is on; the alloys come back and the job finishes.
  The provider's terminal lists the pads as Logic Pads under the network's name.
- Flux Networks and LaserIO (2026-12-13, read on the server only): a generator of ours with its
  front at a Flux Plug, a Flux Point beside a machine of ours: Flux's window shows the
  generator's whole output going in, and the machine fills at its face rate (a Surge Bank
  20,000 FE/t). The same with a laser node at the generator's front holding an energy card set
  to extract, and a linked node beside the machine with one set to insert.
- Super Factory Manager (2026-12-13, read on the server only): a manager with cables to a chest
  of raw iron, a Resonance Crusher, a chest for the dust and a power cell, its program naming no
  side (`INPUT FROM ore OUTPUT TO crusher`, `INPUT FROM crusher OUTPUT TO dust`,
  `INPUT fe:: FROM cell OUTPUT fe:: TO crusher` every tick): the ore goes in, the dust comes
  out, no ore lands in the dust chest, the crusher's power bar fills.
- After F3+T, and after switching a resource pack, with a hologram shown (2026-12-13): the
  ghosts are the blocks' own textures again, not stretched or wrong pieces of the atlas. Quit to
  the title screen with a hologram and a Tesla storm on screen and join again: both draw as
  before.
- A door that a cable takes a tick's worth a tick (2026-12-12/13, `machine/PerTickDoors`): a
  Surge Bank with a Mekanism basic universal cable on its front into a basic energy cube. The
  cube fills at about 3,200 FE/t (Mekanism's own readout: 8 kJ/t), where it was a tenth of
  that. The same with a Mekanism mechanical pipe on a Refinery's fluid output hatch set to
  OUT: the pipe carries its full rate, not a tenth.
- The pack's versions (2026-12-12): the jar built on NeoForge 21.1.236, JEI 19.27, Jade 15.10.5
  and GuideME 21.1.17 in his Infinity Legacy II instance: JEI shows our recipe categories, Jade
  our bars, the guide book opens.
- Our rendering among the pack's Sodium and Iris (2026-12-12, `knowledge/integrations.md`; read
  in Sodium's jar, never run): in his world, a formed Crude and Electric Blast Furnace and a
  Refinery show joined walls, detail tiles, glowing coil runs and the hatch markers; the
  hologram, the link overlay of a held Linking Tool and a Tesla storm draw. Then the same once
  with a shader pack on (Iris): anything missing, black or drawn through the world is a report.
- A Tesla Array that seeded a storm (2026-12-12): after the storm ends, break the controller and
  place it back; the seed button's tooltip still counts the cooldown down and a click on it
  seeds nothing.
- An item input hatch's own pull (2026-12-12, `design/hatch-directions-and-windows.md`): a
  Crude Blast Furnace with ONE item input hatch set to IN, a chest beside it holding dirt, iron
  dust, calcite blend and coal. The hatch takes dust and blend two to one, coal into one slot,
  never the dirt, and the furnace makes steel. Take the blend out of the chest and empty the
  hatch: it takes dust and coal and leaves a slot empty; put the blend back and it goes into
  that slot. On an Electric Blast Furnace a chest of raw bauxite, iron dust and blend: only
  the dust and the blend. A pipe or a pad into the same hatch still puts in anything.
- The review's fixes (2026-12-12, `knowledge/review-2026-12-12.md`). In survival unless it says:
  - A fluid input hatch with a bucket of water in it: mine it with a pickaxe; the item's tooltip
    says "Holds 1,000 mB of Water"; place it, and its window shows the water again. Crouch-click
    a gold fluid hatch onto a full iron one in a wall: the iron one comes back carrying its
    water. Resize a box smaller so a full fluid hatch comes down: the same.
  - A Refinery mid-lot (sugar and water in, no power), its input hatch then filled with lava:
    break the controller. The sugar drops, the controller's tooltip holds the water; place it back
    in its gap and the water goes into the output hatch.
  - The Flux Coupler with a charged crystal, working: click around in its window and close it;
    the crystal's charge only goes down.
  - A network picker open on a guest's screen while the owner removes them: the guest's
    Leave and rows do nothing any more.
  - The config card used on a pad whose flood reaches pads inside an FTB Chunks claim of
    another player (in the pack world): those pads are left as they were.
  - Two Spawner Siphons on one spawner: each shows half of what one alone makes.
  - The Resonance Crusher: one ore in, let it run, fill the slot just before the end: that
    operation gives one ore's worth; the next one takes the full batch.
  - A Photovore placed beside another player's claim with torches inside: the torches stay.
  - A Crude Blast Furnace whose output hatch is full: it shows it waits (no flicker, no work).
  - Suspicious sand dropped onto an Impact Dynamo: nothing in its output slots; normal sand:
    sand in them. Quit and rejoin within the warm window: the rate stays up.
  - The Resize popover: step a slider quickly ten times; the plan follows within a second, and
    every press shows its answer.
  - The formed casings and hatches look exactly as before (the model now shares its quads); the
    hologram over a standing structure, an eye switched on and something other than a hatch
    in hand: no hitch (read it off the session's spark profile against the last one).
  - A crouch-click with a hatch on another player's hatch inside their claim: nothing happens.
  - A Dank Storage dock with a pad on it set to receive items, the dank opened once and then
    put into the dock: a send from another pad lands in the dank; take the dank out and the
    pad sends nothing more there (2026-12-12, the pad asks again on a block update).
  - A pad with Keep set on a big drawer or barrel wall: it still keeps the number, and the
    spark profile shows less of `LinkTransfer` than before.
  - The numbers in every window read 1,000 FE and 1.5, also on a Windows whose region format is
    German (Java takes its locale from there, not from the game's language).
- The own pass out of a drawer (2026-12-12, `knowledge/machine-framework.md`), in the pack world:
  an Electric Blast Furnace at its largest, fitted, a netherite item input hatch with IN on
  beside a Functional Storage or Storage Drawers drawer of iron dust, a second beside a drawer
  of calcite blend, the output hatch with OUT on beside a chest: Jade or the window shows lots
  of 1,575 (not a few dozen), and the drawers go down by thousands a minute. A Resonance Crusher
  with its bottom face pulling from a drawer of ore: it never stops for want of ore.
  - An Enchantment Combustor with four speed upgrades, a Sharpness V book half burnt: take the
    upgrades out. The arrow stays at half and then crawls; put them back and it runs again from
    where it was. The same on a Resonance Crusher, a Photovore's graze bar and an Electric Blast
    Furnace mid-lot. Hovering the arrow gives the percentage.
  - A Flux Coupler crafted with a charged crystal: nothing stays in the grid, and JEI shows the
    recipe as before.
  - A fluid input hatch holding a bucket of water, crafted into an output hatch, and an iron one
    with water crafted up to gold: the new hatch's tooltip still says it holds the water, and
    placed, its window shows it. JEI shows the hatch recipes as before (shaped and shapeless).

- The re-gated recipes (2026-12-11, `design/re-gating.md`). In JEI, look up each and see the new
  ingredient: Logic Pad (a Circuit Board, makes four), Linking Tool and Energy Injector (a
  board), Flux Coupler (a board at the bottom), Corrosion Cell (gold on top, salt below),
  Photovore (silicon), Surge Bank (lead blocks, Polymer corners), Geothermal Tap (Polymer),
  Tesla Array (a tungsten block), Capacitance Cage (aluminium), Link Range Upgrade (silver), the
  gold / diamond / netherite tier upgrades (Polymer / board / tungsten ingot), and a gold energy
  and fluid hatch (Lithium Carbonate / Polymer). The guide's Getting started, Ores ("What they
  are for") and Refinery pages say the same.
- The Refinery and the Chemical Reactor (built 2026-12-11). In creative:
  - Both controllers, the Distillation Tray, the Reactor Glass, Polymer, Lithium Carbonate, the
    Circuit Board and the four new buckets are in the creative tab, each with its texture.
  - Place a Refinery controller, open it: the hologram at stop 1 (3x7x3), trays on the second
    and fourth course; Build with the blocks in the inventory lays it; the slider to 3 shows
    7x11x7 and Resize grows it. The same for the Reactor (glass in the faces, casing on the
    edges).
  - Formed: the walls one surface, the trays' details on their lowest course only, the glass's
    now and then.
  - Hatches: an energy input, an item and a fluid input, an item and two fluid outputs. Sugar
    and water in: the window says "Making Ethanol", the bar fills, ethanol lands in the output
    tank. Ethanol in: ethylene and water in two output hatches. Ethylene into a Reactor:
    Polymer. Brine from a tap: sludge, salt and Lithium Carbonate; sludge into a Reactor:
    Corium.
  - The window's three lines (Batch, the box's size, Making ...) fit, also at stop 3 fitted.
  - Break a controller mid-lot: the items drop, the fluids are back in their input hatches.
  - JEI: a Refining and a Reacting page with every recipe; Jade on the controller says what it
    makes.
  - The guide: the page "Refinery and Chemical Reactor" with its four scenes; the Generators
    page says the tap brings up brine.

- The new pad window (built 2026-12-11, `design/pad-window.md`; the mockup's section 2). Open a
  pad on a network:
  - 240 tall, no "Inventory" word over your slots; the network line (name, pads, injectors) in
    that row. Nothing anywhere draws outside its box, also with a 24-letter network name, a
    24-letter label and a 16-letter channel name.
  - The palette is one row of 16; the picked colour hangs a little lower; ▲/▼ show this pad's
    part. The band under it reads "Channel name: none (Red)"; click it, type a name, Enter: every
    pad of the network shows it.
  - Four tabs with a box each: click the box, the channel carries that kind (a tick); click again,
    it stops. On a kind the channel does not carry, one click on In (or Out, or Push) turns the
    role on AND carries the kind.
  - Redstone, source and spread are rows of segments, the picked one lit; hover says "In use".
  - The four numbers have - and + beside them (click 1, shift or right 8, ctrl 64); a click on
    the value types it, Enter sets, Esc leaves; "2G", "1.5B" on fluid.
  - The rate line under them per tick, no "=" and no per second; untiered "0.4 items/t
    (4/10t)", "256 mB/t (2.56B/10t)", "2,048 FE/t (20k/10t)".
  - The bay on the right: export, import, pause (the pad stops moving and the tab turns
    red with a play glyph; again runs it), reset (one click arms it for three seconds, the second blanks the
    pad and hands back its filters and upgrades).
  - Close and reopen: the window opens on the channel and tab you left.
  - Jade on a paused pad says "Paused: moves nothing".
  - The tier upgrade's tooltip gives the pad's items per tick ("0.4 items/t" untiered).
- Reach is the network's, in the Energy Injector (built 2026-12-12):
  - The injector's window: two new slots after the energy upgrade's, a faded range upgrade and
    a faded card in them while empty, and a line "Reach: 16 blocks" over the slot row.
  - Crouch and use a stack of Link Range Upgrades on the injector: the slot fills to 21, the
    action bar says "Installed 21 -- now 21 / 21"; again: "That injector already holds all it
    will count". The line reads "Reach: the whole dimension"; with 3 in, "Reach: 128 blocks".
  - Every pad's network tooltip in the pad window says the same reach; a held Linking Tool
    draws no globe while the network reaches its whole dimension.
  - An Unbound Link Card into the injector: "Reach: every dimension"; a pad in the Nether on
    the network sends. A second injector on that network refuses a second card ("This network
    already has one").
  - Crouch-use a range upgrade on a pad: red "Reach goes in the network's Energy Injector",
    and it stays in hand. The tooltips say "Doubles the network's reach..." and to crouch-use
    it on an Energy Injector.
  - Break the injector: the range upgrades and the card lie on the floor and the pads' reach
    is 16 again.
- Upgrades by crouch-use on a pad (built 2026-12-11, pick 9):
  - Two pads wearing one label: crouch-use a tier on one, and the other has it too, taken
    from your inventory; with none left the action bar ends "1 pads: no upgrade".
  - The guide's Pad upgrades page reads items per tick (0.4 /t untiered).
- A Filter crouch-used on a chest (built 2026-12-11, pick 8): every item in it goes on the list
  as an item entry, the action bar says "Listed 3 -- now 3 / 64"; again: "Everything in it is
  on the list already"; on an empty chest "Nothing in it to list". On a furnace's top the fuel
  and the result go on too.
- The same on a tank and on a pad (built 2026-12-12): crouch-use a blank filter on a lava
  cauldron or a machine's tank: the fluid goes on ("Listed 1"). On a pad with a filter, a blank
  one becomes its copy, and a set one keeps its list with the pad's on the end; open the pad's
  window on another channel's filter, close it, and that filter is the one copied. On a pad with
  no filter: "This pad holds no set filter". Hold three blanks: one set filter comes off into
  the inventory, two blanks stay in hand.
- The filter window's Reset tab (built 2026-12-12): open a set filter; the arrow tab hangs off
  the window's right edge, JEI's list stays clear of it. One click turns it red ("Reset: armed");
  wait three seconds and it goes back. Two clicks: the list reads "No entries: anything passes", and the
  filter in hand stacks with a blank one. On an entry's page the tab is not drawn.
- JEI onto the pad window's filter slot (built 2026-12-11, C6): with a Filter in the open slot,
  drag cobblestone out of JEI onto it; the slot lights up as a target while dragging, and the
  filter's window afterwards lists cobblestone once (a second drop adds nothing). On the fluids
  tab drag a water bucket: it goes on as water. An empty slot, and the energy tab, take no drop.
- The Linking Tool remembers its last network (built 2026-12-11, pick 5): make a network with the
  tool on one pad, use the tool on a second unlinked pad; that network is the first row, framed
  white, its tooltip says "This tool's last network"; Enter puts the pad on it and closes the
  picker. Type a name first and Enter makes a new network instead.
- A Config Card in the off hand while placing pads (built 2026-12-11, pick 6): copy a set-up pad
  with the card (crouch-use), put the card in the off hand, place pads with the main hand; each
  goes on already on the network, labelled and set up, the action bar says "Applied to 1 pads",
  a blank filter leaves the inventory for each filter. Without a card the pads go on blank.
  With a second player: a card copied off their private network (hand it over) sets up
  nothing, placed with it in the off hand or used on a pad of yours; the action bar says
  "Settings from a network that is not yours: nothing changed". Export their pad's text and
  Import it on yours: the same (built 2026-12-12).
- The pad rates and the Ultimate tier (built 2026-12-11, Symo's numbers):
  - The creative tab has the Ultimate Tier Upgrade (violet) and six ultimate hatches; JEI shows
    each made from the netherite one and a Nether Star.
  - A tier upgrade's tooltip reads its machine speed and batch, then the pad's items/t, mB/t
    and FE/t; the ultimate one "2.1G FE/t".
  - An untiered item pad moves four items every half second; a pad window's Amount reads 4 and
    Delay 10 ticks, with iron and up Delay 5. An ultimate energy pad's Amount fits its box.
  - An Energy Injector next to a big generator takes all it is given in a tick.
  - An ultimate machine and an ultimate hatch: the window shows the grade, and Jade the buffer.

- The showroom's mods area (built 2026-12-13, his "can you also put all these test rigs into the
  one world?"; the base, the tap, the light, the product chest and a fresh world each launch were
  seen 2026-12-13, his "fine i think"). `./gradlew runClient -Pshowroom`, then `/showroom go mods`:
  south of the base, every other-mods rig of the click list running on the base's power and
  stock, a sign at each: Mekanism's cable, cube and pipe, Flux, LaserIO, SFM, Create's funnel
  under a fitted crusher (flip the lever OFF and the dust drops into the hopper), AE2 with a
  terminal (ask for 4 Iron Dust and 4 Infused Alloy: both jobs finish, the alloy through four
  infusers with two pads each on two networks), and pads on a Sophisticated barrel, a dank in
  its dock, a Functional drawer, a Mekanism bin, a hopper, an Energized Smelter and a Powah
  cell, everything ending in the out chest at the right. The steps are part 5 of the click
  list. `design/showroom-mods.md`.
  - Still wanted back from the showroom: whether the controller windows should now be unified
    (the mockup comes first).
- The walls' detail tiles and the coils' glow (built 2026-12-09, committed in ede7cfe). Build an
  Electric Blast Furnace at stop 3, copper coils first, then constantan, and walk round it.
  - Bricks now and then cracked, scorched or with a band tensioner; no sight hole.
  - Coils now and then with a clamp, a lead or a thermocouple. Coils glow in runs of two to
    four along a course, never one alone; the glow fades at a run's ends and goes on round
    a corner; it is the dim glow of the first sheet.
  - Casing and deck look as they did.
  - A Tesla Array at its largest: about one tower coil in ten wears a detail.
  - A tap's plate: vents, an inspection hatch, a brine pipe or salt crust on about a third.
  - Jade on a coil of a standing furnace: "Heat 2" (or 3), not a raw key.
- Shift-clicks (fixed 2026-12-09). Fill the inventory but for a few spaces, shift-click a
  Resonance Crusher's input out, and shift-click a second Link Range Upgrade into an Energy
  Injector that holds one. Save and quit, load again: the crusher holds only what stayed in
  it, the injector holds both upgrades. Shift-click dust from the inventory onto the crusher's result slot
  holding the same dust: nothing goes in.
- The Electric Blast Furnace (built 2026-12-09). Wanted back: what looked wrong, and the
  window at each step.
  - Craft a Copper Heating Coil (eight copper round a Refractory Bricks, two a craft) and the
    furnace (a Machine Casing, two coils, two bricks). Place it, open it: three lines, the
    preview row, the Build tab; no upgrade slots while nothing stands.
  - Slider at stop 1, casings, bricks and coils in the inventory, Build: it lays casing
    below, brick, coil, brick, casing on top, round the controller, from the ground up.
  - Standing: the window shows "Heat 2", the box, the batch 3, the four upgrade slots and the
    ramp in the bottom row; shift-click an upgrade in. The hologram off and on again shows the
    coils green where they stand.
  - An energy input hatch and item input and output hatches into the casing courses (a fluid
    hatch should be refused, red in the hologram). Feed FE, 2 iron dust + 1 Calcite Blend:
    steel in 200 ticks at 40 FE a tick. The controller's front turns to its hot look when
    the box forms (it does not change while it works, as the crude furnace's does not).
  - Silicon (quartz + 2 coal dust) and constantan (copper + nickel ingot) on copper coils;
    four constantan, four silicon round a copper coil make a Constantan Heating Coil; swap
    every coil for it: "Heat 3", tungsten from raw wolframite + coal dust starts.
  - Resize from the tab to stop 2 and 3: the plan's counts, the old cap comes down, the bigger
    box goes up, the constantan coils that stood stay.
  - The textures of the two coils, the front (cold and lit), silicon, constantan, the
    tungsten and aluminium dust, ingots and blocks (mockups, for his redraw; aluminium dust
    sits close to iron and silver, silicon shares tungsten's blue-grey).
  - JEI: the furnace among the blast-smelting catalysts, a tungsten recipe saying heat 3;
    the guide's Electric Blast Furnace page and its three scenes; Jade looking at the
    standing controller: a "Heat 3" line.
  - Stop 3 with every upgrade in, mid-lot: save and quit, load the world again. The lot, its
    progress and the hatches' contents are as they were, and nothing was logged as dropped.
- The bench world (first run 2026-12-09: the tour went through and wrote 15 rows of 16;
  whether everything below LOOKED right is not yet reported). `./gradlew runClient -Pbench`,
  the window left in front and nothing touched for eight to nine minutes:
  - The client goes from the title screen into a new flat level by itself (noon, no mobs).
  - About five seconds after landing chat says "bench: 17 measurements at 12 stops. Hands
    off the mouse and keyboard until it says it is over." and the player is flown to eleven
    stops and held still at each (the rows go to the log and the file, not to chat).
    Expected at the stops: an empty plain; a hall of barrels with pads (five times,
    the fifth with a Linking Tool in the hand and the network drawn); tanks and batteries
    on pads; the largest Annihilation Furnace burning; the tallest Crude Blast Furnace; the
    largest Electric Blast Furnace on constantan coils (new since the first run); the
    15x15 Geothermal Tap; the size 5 Tesla Array, first under a clear sky, then with its
    storm cloud, rain and bolts over it; a hall of every machine running; a controller with
    its largest build hologram; the Pipez hall; the Logistics Network hall.
  - At the end chat reads `[bench] run over: rows=17 ok=… invalid=… not_run=… file=…`.
    Wanted back: that line; the rows are in `run/bench-client/bench/world-<stamp>.txt`.
  - Afterwards the player is free; `/bench go <stop>`, `/bench run <stop>`, `/bench tour`.
  - Leaving by Save and Quit reaches the title screen without a crash (the dev-run names
    pack, 2026-12-09).
  - Seen in that run: the level is made from the title screen, the flight, a row going
    INVALID when the window loses focus (the even split's). Wanted: `/bench run pads_items`
    once more with the window in front, and what the stops looked like.
- The Tesla Array after 2026-12-08:
  - Sizes 4 and 5: the hologram shows three of the six satellites one block further in than
    before, and the built array FORMS at size 5 (it could not before: three coil columns
    hung beside the deck). An array of size 4 or 5 standing in an old world is unformed
    until those three satellites are moved to where the hologram shows them.
  - An array with an energy output hatch set to OUT beside something that takes power (a
    Surge Bank, another mod's cell): under its seeded storm the hatch hands on twenty times
    the clear-sky figure, not about one and a half times.
  - The buffer (2026-12-09, `capacityPerCoil` 25,000 to 400,000): the array's window and
    Jade show a bar of 22.4M FE at size 1, 204.8M at size 2, 1,363.2M at size 5. A world
    whose server config was written before keeps 25000 until the line is edited.
  - A full array with its hatch's OUT toggle off and another mod's cable or a pad with a
    Delay taking the power: the bar starts to climb again on the tick after each visit,
    not up to a second later (hard to see by eye; what the other end receives over a
    minute is the thing to read).
- The ores (built 2026-12-08, 284 tests green, no client run and no chunk generated in
  a test). In a NEW world, creative first:
  - Spectator under the ground: lead around y 16, nickel and silver around y -16,
    wolframite at the bottom of the world, bauxite around y 48, pink Rock Salt in stone
    around y 96 (mountains). Each in stone and, below y 0, in deepslate with the deepslate
    showing through; Rock Salt in stone only. None in the Nether or the End.
  - The look: an ore block is the game's stone or deepslate with our nuggets on it; a
    resource pack's stone shows through. The raw lumps, ingots (steel too), blocks and raw
    blocks are the game's iron ones in each metal's colours.
  - Survival: lead and bauxite give nothing to a wooden pickaxe and a raw lump to a stone
    one; nickel, silver and wolframite need iron; Rock Salt gives Salt to any pickaxe.
    Fortune gives more, Silk Touch the block.
  - Raw lead, lead ore and lead dust each smelt and blast into a lead ingot; the Resonance
    Crusher makes two dust of a lump or an ore, and two Salt of a silk-touched Rock Salt;
    the Hammer makes one dust of a lump or an ingot.
  - Nine lumps, nine ingots, nine Salt make their block, and each block gives nine back.
  - Raw wolframite and raw bauxite: no furnace takes them, JEI shows only the block recipe.
  - JEI: every new item has its recipes; the guide (G on an ore) opens the Ores page, its
    table and block pictures draw.
  - The creative tab has all 32 new items.
- The pads after the 2026-12-08 hardening (311 tests green among the pack's mods, no client
  run; `./gradlew runClient -Pcompat` is the dev client with those mods):
  - A pad on a chest: replace the chest with stone in one step (`/setblock` on its position,
    or another mod's swapping tool; a piston does not move a chest). About a quarter of a second later the pad and what it held
    lie on the floor. Replace a chest with a barrel the same way: the pad stays.
  - A pad on a cauldron: fill it with lava and empty it again. The pad stays both times.
  - A pad on a waterlogged block (a chest under water): break the chest. The pad drops; it
    does not stay hanging on the water.
  - Try to place a pad against water, tall grass or a snow layer: it does not place.
  - An AE2 pattern provider facing a pad whose channel has PU on, a processing pattern in it,
    and a craft requested: the ingredients arrive in the machine at the other end of the
    network, all at once; when that machine cannot take the whole pattern nothing moves and
    the job waits in the network until it can (since 2026-12-13).
    The whole job (2026-12-13, run on the server only): a processing pattern of one raw iron
    for two iron dust, the provider's pad pushing on one channel to a pad on a Resonance
    Crusher's top and taking in on a second from a pad under it; ask a terminal for four
    dust: the job finishes by itself, two ore spent, the dust in the network.
  - Break a machine that has a pad with a filter and a tier upgrade on it: the pad, the
    filter and the upgrade lie on the floor.
  - A pad block between two machines with a pad on each: break one machine, that pad and
    what it held drop, the other pad stays and keeps sending. Break the pad block itself:
    two pads drop.
  - Pour a bucket of water over a pad and let water run past one: it stays, and keeps sending.
  - A pad on a nearly full Sophisticated barrel or drawer controller: nothing vanishes, what
    does not fit stays in the source.
  - A pad on a Functional drawer or a Mekanism bin as the source: a send is the pad's whole
    Amount, not one stack.
  - A hopper, a Powah cell and a Mekanism energy cube pointed at a pad with PU on: they empty
    through it.
  - A Mekanism smelter with one pad feeding ore and one taking ingots.
  - Leave the world and come back: every pad setting, filter, upgrade, network name, colour,
    channel setup and label is as it was, and sending resumes.
- Hatch windows (built 2026-09-11, 245 tests green, no client run): every item and fluid
  hatch holds its own goods and opens its own window (Symo, 2026-09-09 night: "the hatches
  item and fluid NEED to have their own UI"); the controller windows have no slots and no
  tank any more; an energy hatch's window shows the structure's buffer and what the hatch
  lends; the controller's name at the top of a hatch window opens the controller's window;
  the tap's corium and the array's water now live in fluid hatches (a bucket on the hatch or
  on the window's tank); the hammer texture (pick C off
  `art/mockups/candidates/steel_hammer.png`; the steel ingot is with the ores above); no redstone button on a hatch window (a hatch
  has no redstone mode); an output hatch's slots give only, by hand or shift-click.
- The Crude Blast Furnace: the brick wall and the strap when formed, the controller's glowing
  tap hole, the window (no energy bar, flame beside the arrow), coal and dust through an input
  hatch, steel out of an output hatch, the hologram refusing an energy hatch, the JEI page, the
  guide page, the hammer.
- Input and output hatches (built 2026-09-09 evening): the tinted openings and arrows on the
  door at wall scale, the panel with one toggle (IN or OUT), the wrench crouch-click and its
  action-bar line, the shapeless conversion, green frames only where the held hatch fits, auto
  pull/push through a chest beside a furnace. Frame, casing, magnet and graded hatches back in
  the crafting grid (from steel).
- Slider reset on window close: unreproduced, the exact clicks are wanted.
- The spark auto-profile: start and stop both reach the client log and the file appears; the one
  open question is whether the logout hold (about 1.4 s while spark writes) feels long.
- The performance pass (hatch-in-hand frames from an 8-block cache, a verdict per block state in
  the hologram's read, baked red and amber marks, a baked storm slab): if hitches remain, read
  the `actualgenerators_multiblock_preview` / `_storm` / `_link_overlay` slices on the Shift+F3
  pie (gameRenderer > level) and `python tools/sparkreport.py` after the session.
- Netherite trim muted on `art/mockups/candidates/hatch_tiers.png`.
- Hatch grades in a wall (the tier ring on the door), the storm slab, the amber take-down marks in
  the resize hologram.

## Content

- Generators: the nine built are the roster (Symo, 2026-12-08: "the ones currenlly built are the
  one we will have, if you have good ideas that fit we can build them later too"). Portal Flux
  Generator, Storm Capacitor and Crystal Resonator are not planned.
- Textures: every texture is still a mockup. Finals are hand-drawn in Aseprite (`art/README.md`).
  - His "Claude polishes first" (2026-12-13), first sheet: the four weakest item mockups, the
    Machine Frame, the Wrench, the Linking Tool and the Filter, each as now and three candidates
    (`art/mockups/candidates/tools.png`, from `art/mockups/generate_tool_candidates.py`). His
    picks (2026-12-13): "machine frame C, Wrench B, linking tool C, filter B" (the frame
    removed 2026-12-16), in the scripts
    that own them; on 2026-12-15 "lets switch the linking tool to version A" (the wand), in
    `generate_item_mockups.py`. Next sheet when he wants one: the weakest blocks (the plain Machine Casing,
    the Capacitance Cage's top, the plain Geothermal Casing).

## After 0.1

- EMI beside JEI and Jade.
- A showcase video of the generators (his: "i will probably also have to make a yt video").
