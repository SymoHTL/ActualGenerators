---
navigation:
  title: Sides and Auto-output
  parent: machines/index.md
  icon: minecraft:hopper
  position: 10
---

# Sides and Auto-output

You can choose what goes in and out on each of the six sides of a machine.

By default, most machines accept items at the top and output them at the bottom. Energy works on all sides of most
machines.

![The side configuration of a machine](../pictures/side-configuration.png)

## Changing a Side

1. Open the machine and click the **Side configuration** button.
2. Choose the tab for items, fluids or energy.
3. Left-click a side to switch to the next mode. Right-click goes back.

| Mode | What it does |
|---|---|
| Disabled | Nothing can pass. |
| None | Hoppers, pipes and Logic Pads can insert and extract. The machine itself moves nothing here. |
| Input | Things can only go in. |
| Output | Things can only come out. |
| Input and output | Things can go in and come out. |

If you rotate the machine with a [Wrench](../tools/wrench.md), the side settings rotate with it.

## Auto-output and Auto-input

With **Auto-output** on, the machine pushes its products into the blocks at its output sides. With **Auto-input** on,
it pulls from the blocks at its input sides. No hopper or pipe is needed.

Both are off at first on most machines. Items, fluids and energy have their own switches.

For example, turn on Auto-output in the energy tab of a generator. It then powers every machine that touches it.

## Multiblocks

The controller of a multiblock has no sides to set. Items, fluids and energy go through its
[hatches](../multiblocks/hatches.md).

## See also

- [Config Card](../tools/config-card.md)
- [Moving Items Between Chests](../tutorials/moving-items.md)
