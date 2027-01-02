---
navigation:
  title: Filter
  parent: logic-pads/index.md
  icon: actualgenerators:filter
  position: 90
item_ids:
  - actualgenerators:filter
translated_from: "75218349"
---

# Filter

Ein Filter bestimmt, welche Items, Fluide oder Chemikalien ein Pad bewegt. Ohne Filter geht alles durch.

## Einen Filter verwenden

1. Öffne das Pad und wähle den Kanal und den Reiter.
2. Lege einen Filter in den Slot **Filter** unten im Fenster.
3. Klicke mit rechts auf den Filter im Slot, um ihn zu öffnen.
4. Füge einen [Eintrag](filter-entries.md) hinzu, zum Beispiel ein Item oder ein Tag.
5. Stelle den Eintrag auf **Frei** oder **Stopp**.

![Das Fenster eines Filters mit einem geöffneten Eintrag](../pictures/filter-window.png)

Jeder Kanal hat einen Filterslot für Items, einen für Fluide und einen für Chemikalien. Energie hat keinen Filter.

## Einstellungen eines Eintrags

| Knopf | Wirkung |
|---|---|
| **Frei** | Nur was zu einem Eintrag mit **Frei** passt, geht durch. |
| **Stopp** | Was zu diesem Eintrag passt, geht nie durch. Das gilt auch, wenn ein anderer Eintrag es erlaubt. |
| **In** | Der Eintrag gilt für alles, was das Pad in seinen Block legt. |
| **Out** | Der Eintrag gilt für alles, was das Pad aus seinem Block holt. |
| **Push** | Der Eintrag gilt für alles, was der Block in das Pad schiebt. |

Bei einem neuen Eintrag sind **In**, **Out** und **Push** eingeschaltet.

## Beispiele

- **Nur Barren senden:** Füge das Tag `c:ingots` hinzu und stelle es auf **Frei**.
- **Alles außer Bruchstein senden:** Füge Bruchstein hinzu und stelle ihn auf **Stopp**.

## Einen Filter füllen und kopieren

- Nimm einen Filter in die Hand, schleiche und klicke mit rechts auf eine Truhe, einen Tank oder eine Maschine. Der
  ganze Inhalt kommt auf die Liste.
- Mach dasselbe bei einem anderen Block, um den Block selbst auf die Liste zu setzen.
- Mach dasselbe bei einer Kreatur, um die Kreatur auf die Liste zu setzen.
- Lege den Filter zusammen mit einem leeren Filter in die Werkbank, um ihn zu kopieren.
- Lege den Filter allein in die Werkbank, um ihn zu leeren.

[Luken](../multiblocks/hatches.md) für Items und Fluide haben ebenfalls einen Filterslot. Dasselbe gilt für die
[Maschinen für die Welt](../world/index.md), den [Photovore](../generators/photovore.md) und den
[Aufpralldynamo](../generators/impact-dynamo.md).

## Herstellung

<RecipeFor id="filter" />

## Siehe auch

- [Filtereinträge](filter-entries.md)
- [Ein Lager sortieren](../tutorials/sorting.md)
