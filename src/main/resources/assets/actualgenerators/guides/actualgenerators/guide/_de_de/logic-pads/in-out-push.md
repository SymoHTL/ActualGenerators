---
navigation:
  title: In, Out und Push
  parent: logic-pads/index.md
  position: 40
translated_from: "2e21c612"
---

# In, Out und Push

**In**, **Out** und **Push** legen fest, was ein Pad auf einem Kanal tut. Jedes hat im Fenster des Pads ein eigenes Feld.
Klicke oben auf ein Feld, um es ein- oder auszuschalten.

| Feld | Wirkung |
|---|---|
| **In** | Das Pad empfängt aus dem Kanal und füllt seinen Block. |
| **Out** | Das Pad holt den Inhalt aus seinem Block und sendet ihn. |
| **Push** | Das Pad sendet, was sein Block in das Pad schiebt. |

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="1" z="0" p:facing="up" />
  <Pad x="0" z="0" side="east" sends="1" />
  <Block id="minecraft:hopper" x="1" z="2" p:facing="west" />
  <Pad x="0" z="2" side="east" sends="1" />
  <Block id="minecraft:barrel" x="4" z="1" p:facing="up" />
  <Pad x="4" z="0" side="south" receives="1" />
  <BoxAnnotation min="0.8 0 0" max="1 1 1" color="#dddddd">
    **Out**: Ein Fass gibt seine Items nie von selbst aus. Deshalb holt das Pad sie heraus.
  </BoxAnnotation>
  <BoxAnnotation min="0.8 0 2" max="1 1 3" color="#dddddd">
    **Push**: Der Trichter schiebt seine Items in das Pad.
  </BoxAnnotation>
  <BoxAnnotation min="4 0 0.8" max="5 1 1" color="#dddddd">
    **In**: Dieses Pad empfängt die Items von beiden.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Wann du Push verwendest

Verwende **Push** bei Blöcken, die ihren Inhalt von selbst ausgeben. Das sind zum Beispiel Trichter, ME
Schablonen-Provider aus AE2 und Maschinen mit automatischer Ausgabe. Lass **Out** bei diesen Pads aus.

Push kostet keine FE und hat weder Menge noch Takt. Wenn kein Empfänger Platz hat, bleibt alles im Block.

## Problemlösung

Oben in jedem Feld steht, wie viel es pro Tick bewegt. Wenn es angehalten ist, siehst du dort eines dieser Wörter.

| Du siehst | Lösung |
|---|---|
| **wartet** | Der Redstone-Modus hält dieses Feld an. Stelle ihn auf **Immer**. |
| **Pause** | Klicke auf den Pause-Reiter am rechten Rand des Fensters. |
| **zu weit** | Das Pad ist außer Reichweite. Erhöhe die [Reichweite](networks.md) des Netzwerks. |
| **kein Netz** | Füge das Pad mit dem <ItemLink id="linking_tool" /> zu einem Netzwerk hinzu. |

## Siehe auch

- [Redstone](redstone.md)
- [AE2: Autocrafting mit vielen Maschinen](../tutorials/ae2-patterns.md)
