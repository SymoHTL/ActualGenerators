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
translated_from: "9559cd86"
---

# Teilchenbeschleuniger

Der Teilchenbeschleuniger stellt <ItemLink id="darmstadtium_ingot" /> aus Blei und Nickel her. Er kann auch Bleiblöcke in Goldblöcke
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
| 15×3×15 | <Number of="speed(particle_collider.topBeam[0])" unit="c" /> (<Number of="particle_collider.topBeam[0]" unit="TeV" />) | 1 |
| 23×3×23 | <Number of="speed(particle_collider.topBeam[1])" unit="c" /> (<Number of="particle_collider.topBeam[1]" unit="TeV" />) | 4 |
| 31×3×31 | <Number of="speed(particle_collider.fullSpeed)" unit="c" /> (<Number of="particle_collider.fullSpeed" unit="TeV" />) | 9 |

Ein c ist die Lichtgeschwindigkeit. Ein Rezept dauert in jedem Ring gleich lang und verbraucht pro Kollision gleich viel
Energie.

## Rezepte

<Recipes type="colliding" />

## Kollision

Der Ring beschleunigt ein Teilchen während der ganzen Charge, und die Anzeige im Fenster füllt sich. Wenn die Anzeige
voll ist, kommt das zweite Teilchen in den Ring, und sie kollidieren. Bis <Number of="speed(particle_collider.fullSpeed)" unit="c" /> dauert es 6.000 Ticks.

Das Licht im Rohr zeigt die Geschwindigkeit. Mit der Option **Blitzlichter verstecken** des Spiels wird es langsamer.

Reicht die Energie nicht aus, wird das Teilchen schnell langsamer. Die Charge wartet dann, und es gehen keine Items
verloren. Sobald wieder genug Energie da ist, erreicht das Teilchen innerhalb von 40 Ticks seine alte Geschwindigkeit.
Ein Energiespeicher wie der [Fluxtresor](../storage/flux-vault.md) sorgt für eine gleichmäßige Versorgung.

## Echte Teilchenbeschleuniger

Der Large Hadron Collider beschleunigt seine Teilchen etwa 20 Minuten lang, bevor sie kollidieren. In winzigen Mengen
wird dort aus Blei Gold.

Darmstadtium wurde 1994 zum ersten Mal hergestellt. Dafür traf Nickel mit einem Zehntel der Lichtgeschwindigkeit auf
Blei.

Die Kopien von Items sind Energie, die auf einem sehr schweren Ziel zu Materie wird.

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
