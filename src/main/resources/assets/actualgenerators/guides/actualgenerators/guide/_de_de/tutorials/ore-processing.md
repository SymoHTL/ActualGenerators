---
navigation:
  title: Mehr Barren aus Erzen
  parent: tutorials/index.md
  icon: minecraft:iron_ore
  position: 130
translated_from: "37d9d3ca"
---

# Mehr Barren aus Erzen

Ein Resonanzbrecher macht aus 3 Rohmetallen 4 Staub. Die meisten Erze, die du mit Behutsamkeit abgebaut hast, ergeben 2
Staub. Ein Ofen schmilzt jeden Staub zu einem Barren. Diese Anlage braucht weder Rohre noch Logik-Pads.

Du brauchst:

- einen <ItemLink id="resonance_crusher" /> und die Blöcke für seine [kleinste Größe](../multiblocks/resonance-crusher.md)
- eine Item-Eingabeluke, eine Item-Ausgabeluke und eine Energie-Eingabeluke
- einen Ofen mit Brennstoff
- eine <ItemLink id="corrosion_cell" /> oder einen anderen Generator
- einen Trichter und eine Truhe

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="0" y="0" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="1" y="0" z="0" p:facing="west" />
  <Block id="minecraft:furnace" x="1" y="1" z="0" p:facing="north" p:lit="true" />
  <ImportStructure src="../structures/resonance_crusher_1.snbt" pos="1 2 0" />
  <Block id="actualgenerators:item_output_hatch" x="1" y="2" z="0" p:facing="north" p:formed="true" />
  <Block id="actualgenerators:energy_input_hatch" x="3" y="2" z="0" p:facing="north" p:formed="true" />
  <Block id="actualgenerators:item_input_hatch" x="3" y="4" z="0" p:facing="north" p:formed="true" />
  <Block id="actualgenerators:corrosion_cell" x="4" y="2" z="0" p:facing="north" />
  <BlockAnnotationTemplate id="actualgenerators:item_input_hatch">
    Lege die Erze in diese Luke.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:item_output_hatch">
    Gibt den Staub in den Ofen darunter aus.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="minecraft:chest">
    Sammelt die Barren.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Platziere eine Truhe und daneben einen Trichter, der in die Truhe zeigt. Platziere einen Ofen auf dem Trichter.
2. Baue den kleinsten Resonanzbrecher so, dass eines seiner Enden auf dem Ofen steht.
3. Ersetze den Block direkt auf dem Ofen durch die Item-Ausgabeluke. Klicke mit rechts auf die Luke und schalte den
   **Auto-Ausgang** ein.
4. Ersetze den Block am anderen Ende durch die Energie-Eingabeluke. Platziere den Generator neben dieser Luke.
5. Klicke im Generator auf den Knopf **Seitenkonfiguration**. Schalte im Reiter **Energie** den **Auto-Ausgang** ein.
6. Ersetze einen der oberen Blöcke durch die Item-Eingabeluke.
7. Lege Brennstoff in den Ofen und Erze in die Item-Eingabeluke.

Beim ersten Erz jedes Materials kalibriert sich der Brecher. Das dauert länger. Danach braucht dieses Erz
<Number of="resonance_crusher.tunedOreSavingPermille / 10" unit="%" /> weniger Zeit und Energie.

## Schneller schmelzen

Der kleinste Brecher stellt genug Staub für etwa
<Number of="floor(9 * 2 * 200 * 1000 / resonance_crusher.ticksPerOperation / (1000 - resonance_crusher.tunedOreSavingPermille))" /> Öfen her. Mit Logik-Pads kannst du
[mehrere Öfen versorgen](supplying-furnaces.md).

Wolframstaub und Aluminiumstaub schmelzen nicht in einem normalen Ofen. Benutze dafür einen
[Elektrischen Hochofen](../multiblocks/electric-blast-furnace.md).

## Problemlösung

| Du siehst | Lösung |
|---|---|
| „Ausgang ist voll“ | Prüfe, ob der **Auto-Ausgang** der Item-Ausgabeluke eingeschaltet ist und der Ofen Brennstoff hat. |
| „Zu wenig Energie“ | Prüfe den **Auto-Ausgang** des Generators. |

## Siehe auch

- [Resonanzbrecher](../multiblocks/resonance-crusher.md)
- [Erze](../materials/ores.md)
