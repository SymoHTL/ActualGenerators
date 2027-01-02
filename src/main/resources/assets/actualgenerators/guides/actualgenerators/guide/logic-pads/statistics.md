---
navigation:
  title: Statistics
  parent: logic-pads/index.md
  position: 140
---

# Statistics

The **Statistics** window shows what a network moves over time. It also lists the pads that do not work and tells you
why.

## Opening the Window

- Click the **Statistics** tab at the edge of a pad's or an Energy Injector's window.
- Or right-click the air with the <ItemLink id="linking_tool" />. This shows the last network you added a block to.

Counting usually starts when you open the window, so wait a few seconds for the first values. Click a row to show its
line in the graph.

## Finding a Problem

Open the **Pads** tab. The pads on the right do not move anything. Each one shows a reason.

| Reason | Solution |
|---|---|
| **Out of reach** | Extend the [reach](networks.md) of the network. |
| **No power to send** | Supply the [Energy Injector](energy-injector.md) with FE. |
| **No receiver** | Turn on **In** for the same channel and tab on another pad. |
| **No sender** | Turn on **Out** for the same channel and tab on another pad. |
| **Not accepted** | The receivers are full, or a Filter or Keep stops the transfer. |
| **Held by redstone** | Set the [redstone mode](redstone.md) of the card to **Always**. |
| **Nothing to send** | The block is empty, or a Filter or Keep stops the transfer. |
| **Paused** | Click the Pause tab in the pad's window. |
| **System off** | The ME or Refined Storage system at the pad needs power or a channel. |
| **Unloaded** | The chunk of the pad is not loaded. |
| **Nothing switched on** | Turn on **In**, **Out** or **Push** in the window of the pad. |
| **Waits for something** | The pad works, but nothing arrived lately. |
| **Moved nothing lately** | The block has too many slots to check. See whether the Filter allows the items. |

## See also

- [In, Out and Push](in-out-push.md)
- [Energy Injector](energy-injector.md)
