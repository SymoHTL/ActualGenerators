---
navigation:
  title: The machine chassis
  icon: actualgenerators:resonance_crusher
  position: 20
item_ids:
  - actualgenerators:config_card
---

# The machine chassis

Every machine in the mod, generators included, is built on one chassis. Learn it once.

## Faces

Each of the six faces has a mode per kind of thing the machine moves (items, fluids, energy):

- **Disabled**: nothing passes, whoever moves it.
- **None**: the machine moves nothing here itself. Pipes, hoppers, pads and other machines put in and take out as they like.
- **Input**: things only go in.
- **Output**: things only come out.
- **Input and output**: things go in and come out.

The face buttons in the window are a cross of six squares; a left click steps a face forward, a right
click steps it back. A face says what is *allowed* through it. A pipe or a pad on that face may pull
or push whatever the mode allows, whenever it likes.

## The Wrench

Use the **Wrench** on a machine and it turns a quarter clockwise, its side settings going round with
its front. Sneak and use it, and the machine comes down into your inventory with everything it
held: upgrades, the items in its slots, a batch it was working on. What finds no room falls where
the machine stood, and the FE in its buffer is lost, as under a pickaxe. A controller whose
multiblock stands, is being built or is half taken down is not turned, since the structure needs it
where it is; it can still be taken down.

Any other mod's wrench does the same, and ours turns other mods' machines or takes them down
where that mod lets any wrench do it. In somebody else's claim neither happens.
On a hatch, used while sneaking, it is a switch and not a change: whoever may open the hatch there may flip it.

## Auto-input and auto-output

Under the face cross sit two more switches per kind: **Auto-output** and **Auto-input**. These are
the machine's own initiative: with Auto-output on, it shoves its output into whatever sits on an
output face; with Auto-input on, it takes from whatever sits on an input face. A face set to None is
left out of both.

What a machine makes with Auto-output on goes straight into the neighbor and never through its own
slot. Only what the neighbor has no room for lies in the slot or the tank, until there is room again.
A multiblock does the same past its output hatches: first into whatever stands past the ones that push,
then into the slots of any of them.

Both are **off** on a freshly placed machine. Two blocks come with energy switched on: the Energy
Injector pulls it in, the Surge Bank does both. Any other machine moves nothing on its own until told to,
but its faces still let anything else move things through them. The two questions are kept apart
on purpose: "leave this face open for a pipe" and "go and fill the chest next door" are different
wishes, and a mod that merges them makes one of them impossible.

Auto transfer runs in bulk on an interval, but the interval never caps the throughput. An energy
pass carries the whole configured FE/t for every tick since the last pass, and an item pass is
brought forward whenever a slot can no longer cover one more batch.

## Redstone

The redstone button, the one with the lever, cycles through the redstone modes: Ignored, where it shows the sign
for endless, Needs a signal with the lever on, and Needs no signal with the lever off.
Left click next, right click previous. A machine that is not allowed to run makes
nothing and uses nothing up; what its IN and OUT toggles move goes on.

The mouse wheel turns every such button too, in every window of the mod: down is the left click, up the right one.
Over a switch, up turns it on and down turns it off. Over a number with arrows, up is more and down is less, with Shift and Ctrl in bigger steps.

## What you see

A machine's lights go on with its first tick of work and go out two seconds after the last. A multiblock lights up all over,
its hatches and heating coils too. A store, an Energy Injector and a Surge Bank have no work of their own: they shine while
something goes in or out.

## What you hear

A machine is heard while it works and falls silent when it stops, so a base that goes quiet tells you something ran
out. The Resonance Crusher rings at the frequency of its material, the Particle Collider speeds up and slows down with
its particle and is heard when it lets one in and when it collides, a larger Tesla Array is deeper, and a multiblock
clanks once when it forms. Of each kind the two nearest machines are played. The game's Blocks slider sets how loud; `machineVolume` in
`config/actualgenerators-client.toml` takes the machines down (100 to 0) without touching anything else.

## The Config Card

The **Config Card** copies a machine's whole configuration: face modes, auto switches, redstone
mode, the Resonance Crusher's learned recipes, and the area and the setting of a
[World Machine](world-machines.md). Sneak and use it on a machine to copy;
use it on another to paste. The card is cheap on purpose, so copying is what you do rather than
clicking six faces twice.

<RecipeFor id="actualgenerators:config_card" />

## Breaking a machine

Breaking a machine drops everything it held: inputs, outputs, upgrades and its tier. A pickaxe
that ate your upgrades would be a bug.

## Reading the window

- The **energy meter** on the right is the buffer, with capacity and FE/t on hover.
- The **ramp bar** in the bottom row is the overclock ramp on a processing machine, and the
  warm-up on a passive generator. Same bar, different label.
- The **Upgrades tab** at the top of the window's right edge opens a panel beside the window:
  a row for the tier and one for every [upgrade](upgrades.md) the machine takes, each with its
  slot, how many are fitted, what that buys (green) and what it costs (red). Click the tab
  again to put the panel away. A shift-click fits an upgrade or a tier with the panel shut.
- The **progress arrow**, where there is one, says what fraction of the current operation is done,
  and "Nothing in progress" when idle.
- Every empty upgrade slot draws a faded picture of what it takes. Nothing is a bare square.
- A machine with a **tank** shows it beside the gauge, with the fluid, the amount and the
  capacity on hover. Click the tank with a bucket or any fluid container on the cursor and it
  fills from the tank, or empties into it, whichever the tank allows; a stack of buckets fills
  one and puts it in your inventory. A bucket used on the block itself does the same before
  the window opens.
