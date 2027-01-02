---
navigation:
  title: Status und Lichter
  parent: machines/index.md
  icon: minecraft:redstone_lamp
  position: 30
translated_from: "ac8c2054"
---

# Status und Lichter

Jede Maschine zeigt in ihrem Fenster, was sie gerade tut. Wenn sie nicht arbeitet, steht dort der Grund.

## Die Statuszeile

| Farbe | Bedeutung |
|---|---|
| Grün | Die Maschine arbeitet. |
| Gelb | Die Maschine wartet. Sie macht von selbst weiter, zum Beispiel wenn neue Items ankommen. |
| Rot | Es gibt ein Problem, das du beheben musst. |

Halte den Mauszeiger über die Zeile, um zu sehen, was du tun kannst.

## Häufige Probleme

<Status ids="no_power, no_room, no_recipe, ingredient_missing, not_formed" />

## Energie und Fortschritt

Halte den Mauszeiger über den Energiebalken, um die gespeicherte Energie zu sehen. Dort steht auch, wie viele FE/t die
Maschine verbraucht oder erzeugt.

Halte den Mauszeiger über den Fortschrittsbalken, um den Fortschritt in Prozent zu sehen. Mit einer Rezeptanzeige wie JEI
kannst du den Balken anklicken. Dann siehst du alle Rezepte der Maschine.

## Lichter

Die Lichter einer Maschine leuchten, solange sie arbeitet. Ein Multiblock leuchtet als Ganzes. Kurz nachdem die Maschine
stoppt, gehen die Lichter aus.

Der Fluxtresor, der Schichttank, das Depot und der Stoßspeicher leuchten immer.

## Geräusche

Die meisten Maschinen machen bei der Arbeit Geräusche. Von jeder Art hörst du nur die zwei nächsten Maschinen.

Der Regler **Blöcke** in den Geräuschoptionen von Minecraft ändert die Lautstärke. Wenn nur diese Maschinen
leiser sein sollen, ändere `machineVolume` in der Datei `config/actualgenerators-client.toml`.

## Siehe auch

- [Redstone-Modi](redstone.md)
- [Seiten und automatische Ausgabe](sides.md)
