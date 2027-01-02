---
navigation:
  title: Priority and Spread
  parent: logic-pads/index.md
  position: 70
---

# Priority and Spread

**Priority** and **Spread** set which pad receives first when several pads have **In** on for the same channel.

## Priority

Pads with a higher Priority receive first. A pad with a lower Priority only gets what the others have no room for.
The setting is on the **In** card. It starts at 0 and can be negative.

**Example:** Two chests receive on the same channel. The main chest has Priority 0 and the overflow chest has
Priority -1. The overflow chest only receives items when the main chest is full.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="4" z="1" p:facing="up" />
  <Pad x="4" z="0" side="south" sends="1" />
  <Block id="minecraft:barrel" x="2" z="1" p:facing="up" />
  <Pad x="2" z="0" side="south" receives="1" />
  <Block id="minecraft:barrel" x="0" z="1" p:facing="up" />
  <Pad x="0" z="0" side="south" receives="1" />
  <BoxAnnotation min="4 0 0.8" max="5 1 1" color="#dddddd">
    Sends the items.
  </BoxAnnotation>
  <BoxAnnotation min="2 0 0.8" max="3 1 1" color="#dddddd">
    Main storage with Priority 0. It is filled first.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0.8" max="1 1 1" color="#dddddd">
    Overflow storage with Priority -1. It is filled last.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Spread

Spread sets how a pad divides its items between receivers with the **same** Priority. Click the **To** button on the
**Out** card of the sending pad to change it. **Push** has its own **To** button.

| Button | Effect |
|---|---|
| **Nearest** | Fills the nearest block first. This is the default. |
| **Turns** | Each send goes to the next receiver in turn. |
| **Random** | Each send goes to a random receiver. |
| **Even** | Every send is divided equally between all receivers. |

To supply a row of machines evenly, use **Turns** or **Even**.

## See also

- [Sorting a Storage Room](../tutorials/sorting.md)
- [Keep](keep.md)
