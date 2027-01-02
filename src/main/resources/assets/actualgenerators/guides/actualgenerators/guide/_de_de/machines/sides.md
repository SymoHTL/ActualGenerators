---
navigation:
  title: Seiten und automatische Ausgabe
  parent: machines/index.md
  icon: minecraft:hopper
  position: 10
translated_from: "a9d18b69"
---

# Seiten und automatische Ausgabe

Du kannst für jede der sechs Seiten einer Maschine festlegen, was dort hinein- und herausgeht.

Standardmäßig nehmen die meisten Maschinen Items oben an und geben sie unten aus. Energie kannst du bei
den meisten Maschinen an allen Seiten anschließen.

![Die Seitenkonfiguration einer Maschine](../pictures/side-configuration.png)

## Eine Seite einstellen

1. Öffne die Maschine und klicke auf den Knopf **Seitenkonfiguration**.
2. Wähle den Reiter für Items, Fluide oder Energie.
3. Klicke mit links auf eine Seite, um zum nächsten Modus zu wechseln. Ein Rechtsklick wechselt zum vorigen.

| Modus | Was er tut |
|---|---|
| Zu | Hier geht nichts durch. |
| Passiv | Trichter, Rohre und Logik-Pads können etwas hineinlegen und herausholen. Die Maschine selbst bewegt hier nichts. |
| Eingang | Hier geht nur etwas hinein. |
| Ausgang | Hier kommt nur etwas heraus. |
| Ein- und Ausgang | Hier geht etwas hinein und heraus. |

Wenn du die Maschine mit einem [Schraubenschlüssel](../tools/wrench.md) drehst, drehen sich die Einstellungen der Seiten
mit.

## Auto-Ausgang und Auto-Eingang

Mit **Auto-Ausgang** schiebt die Maschine ihre Produkte in die Blöcke neben ihren Ausgangsseiten. Mit **Auto-Eingang**
holt sie Nachschub aus den Blöcken neben ihren Eingangsseiten. Du brauchst dafür weder Trichter noch Rohre.

Beides ist bei den meisten Maschinen am Anfang ausgeschaltet. Items, Fluide und Energie haben jeweils eigene Schalter.

Ein Beispiel: Schalte bei einem Generator im Reiter für Energie den Auto-Ausgang ein. Dann versorgt er jede Maschine,
die ihn berührt.

## Multiblöcke

Der Controller eines Multiblocks hat keine Seiten zum Einstellen. Items, Fluide und Energie gehen durch seine
[Luken](../multiblocks/hatches.md).

## Siehe auch

- [Konfigurationskarte](../tools/config-card.md)
- [Items zwischen Truhen bewegen](../tutorials/moving-items.md)
