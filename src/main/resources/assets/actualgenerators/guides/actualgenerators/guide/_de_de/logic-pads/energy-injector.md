---
navigation:
  title: Energieinjektor
  parent: logic-pads/index.md
  icon: actualgenerators:energy_injector
  position: 130
item_ids:
  - actualgenerators:energy_injector
translated_from: "1eccd259"
---

# Energieinjektor

Der Energieinjektor liefert die FE, die ein Netzwerk für den Transport von Items, Fluiden und Chemikalien benötigt.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:energy_injector" x="0" />
  <Block id="actualgenerators:surge_bank" x="1" />
  <BlockAnnotationTemplate id="actualgenerators:energy_injector">
    Bezieht seine Energie automatisch aus dem Stoßspeicher.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="energy_injector">
  <Fact label="Energiepuffer" of="logic_pads.injectorCapacity" unit="FE" />
</Facts>
</Row>

## Aufbau

1. Stelle den Energieinjektor neben einen Generator oder einen Energiespeicher. Er bezieht seine Energie automatisch von dort.
2. Nimm ein <ItemLink id="linking_tool" />, klicke mit rechts auf den Energieinjektor und wähle dein Netzwerk.

Du kannst ihn auch über ein Logik-Pad im selben Netzwerk versorgen.

## Energiekosten

| Was transportiert wird | Kosten |
|---|---|
| Items | <Number of="logic_pads.energyPerItem" unit="FE" /> pro Item |
| Fluide und Chemikalien | <Number of="logic_pads.energyPerBucket" unit="FE" /> pro Eimer |
| Energie und Redstone-Signale | Kostenlos |
| Alles, was **Push** sendet | Kostenlos |

Ohne Energie sendet **Out** keine Items, Fluide oder Chemikalien mehr.

## Die Reichweite erhöhen

Diese Upgrades passen in den Energieinjektor: <ItemLink id="link_range_upgrade" /> und <ItemLink id="unbound_link_card" />.
Auf der Seite [Netzwerke](networks.md) steht, wie weit das Netzwerk damit reicht.

## Herstellung

<RecipeFor id="energy_injector" />

## Siehe auch

- [Statistik](statistics.md)
- [Werkzeuge kabellos laden](../tutorials/wireless-charging.md)
