---
navigation:
  title: Placing Pads
  parent: logic-pads/index.md
  position: 10
---

# Placing Pads

Sneak and right-click a face of a block to place a Logic Pad on it. The pad can only access the block through this
face.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:furnace" x="1" z="0" p:lit="true" />
  <Block id="minecraft:stone_bricks" x="1" z="1" />
  <Block id="minecraft:barrel" x="1" y="1" z="1" p:facing="up" />
  <Pad x="1" y="1" z="0" side="down" receives="1" />
  <Pad x="1" y="1" z="0" side="south" sends="1" />
  <BoxAnnotation min="1 1 0" max="2 1.2 1" color="#dddddd">
    This pad is on top of the furnace.
  </BoxAnnotation>
  <BoxAnnotation min="1 1.2 0.8" max="2 2 1" color="#dddddd">
    This pad is on the barrel. Both pads share one block space.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

- **The face matters.** On a furnace, a pad on top inserts the items to smelt. A pad on the side inserts fuel. A
  pad on the bottom takes out the result.
- **Up to six pads fit into one block space**, one for each direction. A gap of one block between two machines has
  room for the pads of both.
- **For a row of machines**, sneak and right-click the edge of a pad you already placed. The next pad goes beside it,
  onto the next machine.
- **If you break the block behind a pad**, the pad drops together with its Filters and its upgrade.

## What a Pad Shows

| You see | Meaning |
|---|---|
| Colored ring | The colors of the channels this pad uses |
| Dark ring | In, Out and Push are all off |
| Bright red corners | The pad needs a redstone signal to work, or it is paused |
| Dark red corners | The pad stops while it has a redstone signal |

The corners show the setting of the pad. They do not change when the signal turns on or off.

## See also

- [Networks](networks.md)
- [Redstone](redstone.md)
- [Sides and Auto-output](../machines/sides.md)
