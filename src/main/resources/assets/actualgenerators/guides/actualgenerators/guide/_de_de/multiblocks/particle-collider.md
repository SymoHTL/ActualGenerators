---
navigation:
  title: Teilchenbeschleuniger
  parent: multiblocks/index.md
  icon: actualgenerators:particle_collider
  position: 100
item_ids:
  - actualgenerators:particle_collider
  - actualgenerators:beam_magnet
  - actualgenerators:beam_tube
  - actualgenerators:detector
translated_from: "c5606ac5"
---

# Teilchenbeschleuniger

Der Teilchenbeschleuniger stellt <ItemLink id="darmstadtium_ingot" /> aus Blei und Nickel her. Er kann auch Blei in Gold
umwandeln und Echoscherben und Nethersterne duplizieren. Der größte Ring stellt <ItemLink id="quark_glue" /> her und
kann ein Schwarzes Loch erzeugen.

<Multiblock id="particle_collider">
  <BlockAnnotationTemplate id="actualgenerators:particle_collider">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:extreme_temperature_casing">
    Luken und ein Kollisionszeitgeber können diesen Block ersetzen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:beam_tube">
    Durch dieses Rohr fliegen die Teilchen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:beam_magnet">
    Die Magnete um das Rohr halten die Teilchen auf ihrer Bahn.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:detector">
    Hier kollidieren die Teilchen.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Setze den Controller, stelle die Größe ein und baue den Ring wie unter [Multiblöcke bauen](building.md) beschrieben.
2. Ersetze einige Extremtemperaturgehäuse durch Luken. Du brauchst eine Energie-Eingabeluke, eine Item-Eingabeluke und
   eine Item-Ausgabeluke.
3. Öffne das Fenster und stelle die [Geschwindigkeit](collision-speed.md) für dein Rezept ein.

Den Platz im Inneren des Rings kannst du für andere Blöcke nutzen.

## Größen

| Größe | Höchste Geschwindigkeit | Kollisionen auf einmal |
|---|---|---|
| 15×3×15 | <Number of="particle_collider.topBeam[0]" unit="TeV" /> | 1 |
| 23×3×23 | <Number of="particle_collider.topBeam[1]" unit="TeV" /> | 4 |
| 31×3×31 | <Number of="particle_collider.fullSpeed" unit="TeV" /> | 9 |

Bis <Number of="particle_collider.topBeam[2]" unit="TeV" /> verarbeitet ein größerer Ring ein Rezept in kürzerer Zeit.
Die Energie pro Kollision bleibt gleich.

## Rezepte

<Recipes type="colliding" />

## Aufwärmen

Die Teilchen brauchen <Number of="particle_collider.climbTicks" unit="Ticks" />, um ihre Geschwindigkeit zu erreichen.
In dieser Zeit verbraucht der Ring schon Energie. Reicht die Energie nicht aus, werden die Teilchen schnell langsamer.
Die Charge wartet dann, und es gehen keine Items verloren. Ein Energiespeicher wie der
[Fluxtresor](../storage/flux-vault.md) sorgt für eine gleichmäßige Versorgung.

## Problemlösung

<Status ids="not_formed, no_power, no_energy_hatch, too_slow, too_fast, ring_too_small, no_black_hole, ingredient_missing, too_little, no_item_input_hatch, no_item_output_hatch, no_room" />

## Herstellung

<Row>
<RecipeFor id="particle_collider" />
<RecipeFor id="beam_magnet" />
</Row>

<Row>
<RecipeFor id="beam_tube" />
<RecipeFor id="detector" />
</Row>

## Siehe auch

- [Kollisionsgeschwindigkeit](collision-speed.md): Regler, Kollisionszeitgeber, Quarkkleber und Schwarze Löcher
