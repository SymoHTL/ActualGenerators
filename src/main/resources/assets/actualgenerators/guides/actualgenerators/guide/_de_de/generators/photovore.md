---
navigation:
  title: Photovore
  parent: generators/index.md
  icon: actualgenerators:photovore
  position: 30
item_ids:
  - actualgenerators:photovore
translated_from: "00db9e90"
---

# Photovore

Der Photovore erzeugt Energie, indem er Lichtquellen in seiner Nähe verbraucht, zum Beispiel Fackeln, Leuchtstein und
Froschlichter. Setze sie höchstens <Number of="photovore.radius" unit="Blöcke" /> von ihm entfernt. Er verbraucht immer
zuerst die Lichtquelle, die am nächsten ist. Der Block ist danach weg.

**Halte ihn von den Lichtern deiner Basis fern.** Er verbraucht sie ebenfalls. Leuchtfeuer, Portale, Lava und Feuer
verbraucht er nicht.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:photovore" x="1" z="1" />
  <Block id="minecraft:glowstone" x="0" z="2" />
  <Block id="minecraft:sea_lantern" x="2" z="0" />
  <Block id="minecraft:ochre_froglight" x="2" z="2" />
  <BlockAnnotationTemplate id="minecraft:glowstone">
    Erzeugt <Number of="photovore.energyPerLightLevel * 15 * photovore.richPermille / 1000" unit="FE" />
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="minecraft:ochre_froglight">
    Erzeugt <Number of="photovore.energyPerLightLevel * 15 * photovore.preciousPermille / 1000" unit="FE" />
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="photovore">
  <Fact label="Reichweite" of="photovore.radius" unit="Blöcke" />
  <Fact label="Zeit pro Block" of="photovore.grazeTicks" unit="Ticks" />
  <Fact label="Energiepuffer" of="photovore.capacity" unit="FE" />
  <Fact label="Übertragung" of="photovore.transferRate" unit="FE/t" />
</Facts>
</Row>

## Energie pro Lichtquelle

Hellere und seltenere Blöcke liefern mehr Energie. Der Ertrag pro Tick gilt ohne Upgrades.

| Lichtquelle | Energie | Ertrag |
|---|---|---|
| Fackel | <Number of="photovore.energyPerLightLevel * 14" unit="FE" /> | <Number of="photovore.energyPerLightLevel * 14 / photovore.grazeTicks" unit="FE/t" /> |
| Leuchtstein, Seelaterne, Pilzlicht, Endstab | <Number of="photovore.energyPerLightLevel * 15 * photovore.richPermille / 1000" unit="FE" /> | <Number of="photovore.energyPerLightLevel * 15 * photovore.richPermille / 1000 / photovore.grazeTicks" unit="FE/t" /> |
| Froschlichter | <Number of="photovore.energyPerLightLevel * 15 * photovore.preciousPermille / 1000" unit="FE" /> | <Number of="photovore.energyPerLightLevel * 15 * photovore.preciousPermille / 1000 / photovore.grazeTicks" unit="FE/t" /> |

Mit Geschwindigkeits- und Übertaktungs-Upgrades verbraucht er die Blöcke schneller, aber jeder Block liefert weniger Energie.
Mit Stapel-Upgrades verbraucht er mehrere Blöcke auf einmal.

## Filter

Lege einen <ItemLink id="filter" /> in den Slot **Filter**, um festzulegen, welche Lichtquellen der Photovore verbraucht.
Füge zum Beispiel die Fackel hinzu und stelle sie auf **Stopp**. Dann bleiben die Fackeln in deiner Basis stehen.

## Problemlösung

<Status ids="no_light, filter_leaves_nothing, buffer_full, claimed" />

## Herstellung

<RecipeFor id="photovore" />

## Siehe auch

- [Generatoren im Vergleich](index.md)
- [Filter](../logic-pads/filters.md)
- [Upgrades und Stufen](../upgrades/index.md)
