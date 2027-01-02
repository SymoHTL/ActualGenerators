---
navigation:
  title: Status and Lights
  parent: machines/index.md
  icon: minecraft:redstone_lamp
  position: 30
---

# Status and Lights

Every machine shows in its window what it is doing. If it is not working, the window shows the reason.

## The Status Line

| Color | Meaning |
|---|---|
| Green | The machine is working. |
| Yellow | The machine is waiting. It continues by itself, for example when new items arrive. |
| Red | There is a problem that you have to fix. |

Hover over the line to see what you can do about it.

## Common Problems

<Status ids="no_power, no_room, no_recipe, ingredient_missing, not_formed" />

## Energy and Progress

Hover over the energy bar to see the stored energy and the FE/t that the machine uses or generates.

Hover over the progress bar to see the progress in percent. If you have a recipe viewer such as JEI, click the bar to
see all recipes of the machine.

## Lights

The lights of a machine are on while it works. A multiblock lights up completely. They turn off shortly after the
machine stops.

The Flux Vault, the Stratum Tank, the Depot and the Surge Bank are always lit.

## Sounds

Most machines make a sound while they work. You only hear the two nearest machines of each type.

The **Blocks** slider in Minecraft's sound settings changes the volume. To make only these machines quieter, change
`machineVolume` in the file `config/actualgenerators-client.toml`.

## See also

- [Redstone Modes](redstone.md)
- [Sides and Auto-output](sides.md)
