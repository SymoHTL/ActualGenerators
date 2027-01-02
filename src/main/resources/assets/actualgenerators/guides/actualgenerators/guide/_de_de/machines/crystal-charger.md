---
navigation:
  title: Kristalllader
  parent: machines/index.md
  icon: actualgenerators:crystal_charger
  position: 50
item_ids:
  - actualgenerators:crystal_charger
translated_from: "e37a0bbb"
---

# Kristalllader

Der Kristalllader lädt [Fluxkristalle](../storage/flux-crystals.md). Er kann sie auch entladen, damit du die Energie
zurückbekommst. Beim Laden und beim Entladen geht keine Energie verloren.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:hopper" x="0" y="2" z="0" p:facing="down" />
  <Block id="actualgenerators:crystal_charger" x="0" y="1" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="0" y="0" z="0" p:facing="west" />
  <Block id="minecraft:barrel" x="-1" y="0" z="0" p:facing="up" />
  <BoxAnnotation min="0 2 0" max="1 3 1" color="#dddddd">
    Kristalle kommen von oben hinein.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    Fertige Kristalle kommen unten heraus.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="crystal_charger">
  <Fact label="Ladegeschwindigkeit" of="crystal_charger.transferRate" unit="FE/t" />
  <Fact label="Energiepuffer" of="crystal_charger.capacity" unit="FE" />
</Facts>
</Row>

## Laden

1. Versorge den Lader mit Energie. Er nimmt sie an allen Seiten außer der Vorderseite an.
2. Lege Fluxkristalle in den Eingabeslot. Teilweise geladene Kristalle funktionieren auch.
3. Nimm die geladenen Kristalle aus dem Ausgabeslot.

## Entladen

1. Klicke auf den Modus-Knopf. Sein Tooltip wechselt von **Lädt Kristalle** zu **Entlädt Kristalle**.
2. Lege geladene Kristalle hinein. Ihre Energie geht in den Puffer des Laders.
3. Entnimm die Energie an der **Vorderseite** des Laders.

## Gut zu wissen

- Verwende nie zwei Arten von Kristallen gleichzeitig. Der Lader stoppt, solange fertige Kristalle einer anderen Art im
  Ausgabeslot liegen.
- Mit Energie-Upgrades lädt er schneller. Mit <Number of="machines.maxEnergyUpgrades" /> dieser Upgrades lädt er bis zu
  <Number of="crystal_charger.crystalsAtOnce" /> Kristalle gleichzeitig. Andere Upgrades nimmt er nicht an.

## Problemlösung

<Status ids="no_crystal, no_power, no_room, buffer_full" />

## Herstellung

<RecipeFor id="crystal_charger" />

## Siehe auch

- [Fluxkristalle](../storage/flux-crystals.md)
- [Fluxkoppler](../storage/flux-coupler.md)
