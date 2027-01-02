---
navigation:
  title: Amount and Delay
  parent: logic-pads/index.md
  position: 60
---

# Amount and Delay

**Amount** and **Delay** set how fast a pad sends. Both are on the **Out** card.

| Setting | Meaning |
|---|---|
| **Amount** | The most the pad sends at once |
| **Delay** | The ticks between two sends |

A new pad sends as fast as its tier upgrade allows. You only need to change these values if it should send less.

**Example:** A pad with Amount 1 and Delay 40 sends one item every 40 ticks.

## Values for Items

| Upgrade in the pad | Amount | Delay |
|---|---|---|
| None | <Number of="floor(logic_pads.itemsPerSecond[0] * max(logic_pads.itemDelayTicks[0], logic_pads.shortestDelayTicks[0]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[0], logic_pads.shortestDelayTicks[0])" unit="ticks" /> |
| Iron | <Number of="floor(logic_pads.itemsPerSecond[1] * max(logic_pads.itemDelayTicks[1], logic_pads.shortestDelayTicks[1]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[1], logic_pads.shortestDelayTicks[1])" unit="ticks" /> |
| Gold | <Number of="floor(logic_pads.itemsPerSecond[2] * max(logic_pads.itemDelayTicks[2], logic_pads.shortestDelayTicks[2]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[2], logic_pads.shortestDelayTicks[2])" unit="ticks" /> |
| Diamond | <Number of="floor(logic_pads.itemsPerSecond[3] * max(logic_pads.itemDelayTicks[3], logic_pads.shortestDelayTicks[3]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[3], logic_pads.shortestDelayTicks[3])" unit="ticks" /> |
| Netherite | <Number of="floor(logic_pads.itemsPerSecond[4] * max(logic_pads.itemDelayTicks[4], logic_pads.shortestDelayTicks[4]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[4], logic_pads.shortestDelayTicks[4])" unit="ticks" /> |
| Ultimate | <Number of="floor(logic_pads.itemsPerSecond[5] * max(logic_pads.itemDelayTicks[5], logic_pads.shortestDelayTicks[5]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[5], logic_pads.shortestDelayTicks[5])" unit="ticks" /> |

With a Netherite or Ultimate Tier Upgrade, you can lower the Delay to
<Number of="logic_pads.shortestDelayTicks[4]" />. The pad then sends less at once, but the same amount per tick.

## Good to Know

- Only the sending pad has an Amount and a Delay. A receiving pad accepts everything its block has room for.
- To limit how much a block receives, use [Keep](keep.md).
- Click a number to type it. You can also type `10k`, `64*3` or `2s` (2 seconds).

## See also

- [Pad Upgrades](upgrades.md) has the rates for fluids and energy.
- [Priority and Spread](priority.md)
