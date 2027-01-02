---
navigation:
  title: Aufpralldynamo
  parent: generators/index.md
  icon: actualgenerators:impact_dynamo
  position: 40
item_ids:
  - actualgenerators:impact_dynamo
translated_from: "50af893f"
---

# Aufpralldynamo

Der Aufpralldynamo erzeugt Energie, wenn fallende Blöcke auf ihm landen, zum Beispiel Sand, Kies oder Ambosse. Spieler
und Kreaturen, die auf ihn fallen, liefern keine Energie.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:sand" x="0" y="5" z="0" />
  <Block id="minecraft:sand" x="0" y="3" z="0" />
  <Block id="actualgenerators:impact_dynamo" x="0" y="1" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="0" y="0" z="0" p:facing="west" />
  <Block id="minecraft:barrel" x="-1" y="0" z="0" p:facing="up" />
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    Ein Trichter holt die gefallenen Blöcke aus dem Dynamo.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="impact_dynamo">
  <Fact label="Energie pro Block Fallhöhe" of="impact_dynamo.energyPerBlockFallen" unit="FE" />
  <Fact label="Maximale Fallhöhe" of="impact_dynamo.maxFallDistance" unit="Blöcke" />
  <Fact label="Energiepuffer" of="impact_dynamo.capacity" unit="FE" />
  <Fact label="Übertragung" of="impact_dynamo.transferRate" unit="FE/t" />
</Facts>
</Row>

## Energie pro fallendem Block

Je tiefer ein Block fällt, desto mehr Energie liefert er. Diese Zahlen gelten, sobald der Dynamo aufgewärmt ist.

| Fallhöhe | Energie |
|---|---|
| 10 Blöcke | <Number of="impact_dynamo.energyPerBlockFallen * min(10, impact_dynamo.maxFallDistance)" unit="FE" /> |
| 30 Blöcke | <Number of="impact_dynamo.energyPerBlockFallen * min(30, impact_dynamo.maxFallDistance)" unit="FE" /> |
| <Number of="impact_dynamo.maxFallDistance" unit="Blöcke" /> oder mehr | <Number of="impact_dynamo.energyPerBlockFallen * impact_dynamo.maxFallDistance" unit="FE" /> |

## Dauerbetrieb

Der gefallene Block landet in den Ausgabeslots des Dynamos. Du kannst ihn also wiederverwenden. Hole ihn unten mit einem
Trichter, einem Rohr oder einem [Logik-Pad](../logic-pads/index.md) heraus. Ein
[Blockversetzer](../world/block-shifter.md) im Modus Setzen kann ihn erneut fallen lassen.

Der Dynamo muss sich erst [aufwärmen](index.md). Lass mindestens alle
<Number of="impact_dynamo.warmTicksPerImpact" unit="Ticks" /> einen Block fallen, damit er warm bleibt.

Ambosse können beim Aufprall zerbrechen. Verwende für eine automatische Anlage Sand oder Kies.

Der Dynamo nimmt nur Energie-Upgrades an.

## Filter

Lege einen <ItemLink id="filter" /> in den Slot **Filter**, um festzulegen, welche fallenden Blöcke der Dynamo auffängt.
Andere Blöcke bleiben auf ihm liegen und liefern keine Energie.

## Problemlösung

<Status ids="no_impact, no_room, filter_leaves_nothing, buffer_full" />

## Herstellung

<RecipeFor id="impact_dynamo" />

## Siehe auch

- [Generatoren im Vergleich](index.md)
- [Blockversetzer](../world/block-shifter.md)
