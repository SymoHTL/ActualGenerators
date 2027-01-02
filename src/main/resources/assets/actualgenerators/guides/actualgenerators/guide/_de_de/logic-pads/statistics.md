---
navigation:
  title: Statistik
  parent: logic-pads/index.md
  position: 140
translated_from: "d768d4f8"
---

# Statistik

Das Fenster **Statistik** zeigt, was ein Netzwerk im Lauf der Zeit bewegt. Es listet auch die Pads auf, die nicht arbeiten, und
nennt den Grund.

## Das Fenster öffnen

- Klicke auf den Reiter **Statistik** am Rand des Fensters eines Pads oder Energieinjektors.
- Oder nimm das <ItemLink id="linking_tool" /> in die Hand und klicke mit rechts in die Luft. Dann siehst du das Netzwerk, zu
  dem du zuletzt einen Block hinzugefügt hast.

Meist wird erst gezählt, wenn du das Fenster öffnest. Warte deshalb ein paar Sekunden auf die ersten Werte. Klicke auf eine
Zeile, um ihre Linie im Diagramm zu sehen.

## Ein Problem finden

Öffne den Reiter **Pads**. Die Pads auf der rechten Seite bewegen nichts. Bei jedem steht ein Grund.

| Grund | Lösung |
|---|---|
| **Außer Reichweite** | Erhöhe die [Reichweite](networks.md) des Netzwerks. |
| **Kein Strom zum Senden** | Versorge den [Energieinjektor](energy-injector.md) mit FE. |
| **Kein Empfänger** | Schalte an einem anderen Pad **In** für denselben Kanal und Reiter ein. |
| **Kein Sender** | Schalte an einem anderen Pad **Out** für denselben Kanal und Reiter ein. |
| **Nicht angenommen** | Die Empfänger sind voll, oder ein Filter oder der Wert Max verhindert den Transport. |
| **Redstone-Stopp** | Stelle den [Redstone-Modus](redstone.md) des Feldes auf **Immer**. |
| **Nichts zu senden** | Der Block ist leer, oder ein Filter oder der Wert Behält verhindert den Transport. |
| **Pausiert** | Klicke im Fenster des Pads auf den Pause-Reiter. |
| **System aus** | Das ME- oder Refined-Storage-System am Pad benötigt Energie oder einen Kanal. |
| **Nicht geladen** | Der Chunk des Pads ist nicht geladen. |
| **Nichts eingeschaltet** | Schalte im Fenster des Pads **In**, **Out** oder **Push** ein. |
| **Wartet auf etwas** | Das Pad arbeitet, aber zuletzt ist nichts angekommen. |
| **Zuletzt nichts bewegt** | Der Block hat zu viele Slots zum Prüfen. Sieh nach, ob der Filter die Items erlaubt. |

## Siehe auch

- [In, Out und Push](in-out-push.md)
- [Energieinjektor](energy-injector.md)
