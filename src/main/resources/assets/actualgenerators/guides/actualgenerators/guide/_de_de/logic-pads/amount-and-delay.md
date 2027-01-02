---
navigation:
  title: Menge und Takt
  parent: logic-pads/index.md
  position: 60
translated_from: "8240dca2"
---

# Menge und Takt

**Menge** und **Takt** legen fest, wie schnell ein Pad sendet. Beide stehen im Feld **Out**.

| Einstellung | Bedeutung |
|---|---|
| **Menge** | So viel sendet das Pad höchstens auf einmal |
| **Takt** | So viele Ticks liegen zwischen zwei Sendungen |

Ein neues Pad sendet so schnell, wie sein Stufen-Upgrade es erlaubt. Ändere die Werte nur, wenn es weniger senden soll.

**Beispiel:** Ein Pad mit Menge 1 und Takt 40 sendet alle 40 Ticks ein Item.

## Werte für Items

| Upgrade im Pad | Menge | Takt |
|---|---|---|
| Keines | <Number of="floor(logic_pads.itemsPerSecond[0] * max(logic_pads.itemDelayTicks[0], logic_pads.shortestDelayTicks[0]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[0], logic_pads.shortestDelayTicks[0])" unit="Ticks" /> |
| Eisen | <Number of="floor(logic_pads.itemsPerSecond[1] * max(logic_pads.itemDelayTicks[1], logic_pads.shortestDelayTicks[1]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[1], logic_pads.shortestDelayTicks[1])" unit="Ticks" /> |
| Gold | <Number of="floor(logic_pads.itemsPerSecond[2] * max(logic_pads.itemDelayTicks[2], logic_pads.shortestDelayTicks[2]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[2], logic_pads.shortestDelayTicks[2])" unit="Ticks" /> |
| Diamant | <Number of="floor(logic_pads.itemsPerSecond[3] * max(logic_pads.itemDelayTicks[3], logic_pads.shortestDelayTicks[3]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[3], logic_pads.shortestDelayTicks[3])" unit="Ticks" /> |
| Netherit | <Number of="floor(logic_pads.itemsPerSecond[4] * max(logic_pads.itemDelayTicks[4], logic_pads.shortestDelayTicks[4]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[4], logic_pads.shortestDelayTicks[4])" unit="Ticks" /> |
| Ultimativ | <Number of="floor(logic_pads.itemsPerSecond[5] * max(logic_pads.itemDelayTicks[5], logic_pads.shortestDelayTicks[5]) / 20)" /> | <Number of="max(logic_pads.itemDelayTicks[5], logic_pads.shortestDelayTicks[5])" unit="Ticks" /> |

Mit einem Netheritstufen-Upgrade oder einem Ultimativen Stufen-Upgrade kannst du den Takt auf
<Number of="logic_pads.shortestDelayTicks[4]" /> senken. Das Pad sendet dann weniger auf einmal, aber gleich viel pro Tick.

## Gut zu wissen

- Nur das sendende Pad hat eine Menge und einen Takt. Ein empfangendes Pad nimmt alles an, wofür sein Block Platz hat.
- Um zu begrenzen, wie viel ein Block bekommt, verwende [Max](keep.md).
- Klicke auf eine Zahl, um eine neue einzutippen. Auch `10k`, `64*3` oder `2s` (2 Sekunden) funktionieren.

## Siehe auch

- [Pad-Upgrades](upgrades.md) nennt die Werte für Fluide und Energie.
- [Priorität und Verteilung](priority.md)
