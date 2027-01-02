---
navigation:
  title: Multiblöcke
  icon: actualgenerators:electric_blast_furnace
  position: 40
translated_from: "7ab8afbf"
---

# Multiblöcke

Ein Multiblock ist eine große Maschine aus vielen Blöcken. Einer davon ist der Controller. Über ihn öffnest du das
Fenster der Maschine. Items, Fluide und Energie gelangen durch [Luken](hatches.md) hinein und heraus.

Wie du einen Multiblock baust, steht unter [Multiblöcke bauen](building.md).

## Maschinen

Die Größen sind Breite × Höhe × Tiefe. Größere Maschinen haben eine höhere Chargengröße. Das ist die Anzahl der Items,
die eine Maschine auf einmal verarbeitet.

| Multiblock | Was er tut | Größen |
|---|---|---|
| [Einfacher Hochofen](crude-blast-furnace.md) | Stellt Stahl her und schmilzt Items mit Kohle | 3×<Number of="crude_blast_furnace.minHeight" />×3, 3×<Number of="crude_blast_furnace.maxHeight" />×3 |
| [Resonanzbrecher](resonance-crusher.md) | Macht mehr Barren aus deinen Erzen | 3×4×1, 5×7×1, 7×11×3 |
| [Elektrischer Hochofen](electric-blast-furnace.md) | Stellt Stahl, Silizium, Konstantan, Aluminium und Wolfram her und schmilzt Items | 3×5×3, 5×7×5, 7×9×7 |
| [Raffinerie](refinery.md) | Trennt Thermalsole und stellt Ethanol und Ethylen her | 3×7×3, 5×9×5, 7×11×7 |
| [Chemiereaktor](chemical-reactor.md) | Stellt Polymer, Leiterplatten, Corium und Bohrschlamm her | 3×3×3, 5×5×5, 7×7×7 |
| [Kristallzuchtkammer](growth-chamber.md) | Züchtet Quarz, Amethyst, Fluxkristalle und Lonsdaleit | 3×4×3, 5×6×5, 7×8×7 |
| [Bohranlage](drilling-rig.md) | Fördert Roherze, die nie ausgehen | 5×8×5, 7×11×7, 9×14×9 |
| [Teilchenbeschleuniger](particle-collider.md) | Stellt Darmstadtium, Gold und Quarkkleber her, dupliziert Nethersterne | 15×3×15, 23×3×23, 31×3×31 |

Alle außer dem Einfachen Hochofen nehmen [Upgrades](../upgrades/index.md) an.

Ein [Schwarzes Loch](black-hole.md) ist keine Maschine. Du brauchst aber einen Multiblock, um es zu erzeugen, und eine
[Eindämmungszelle](containment-cell.md), um es festzuhalten.

## Generatoren

| Multiblock | Was er tut | Größen |
|---|---|---|
| [Geothermischer Spaltzapfer](../generators/geothermal-fissure-tap.md) | Erzeugt Energie aus Hitze tief unter der Erde | 5×2×5 bis <Number of="geothermal_tap.maxSize" />×2×<Number of="geothermal_tap.maxSize" /> |
| [Tesla-Anlage](../generators/tesla-array.md) | Erzeugt Energie aus dem Wetter, am meisten bei Gewitter | 7 bis 35 Blöcke breit |

## Lager

| Multiblock | Was er tut | Größen |
|---|---|---|
| [Fluxtresor](../storage/flux-vault.md) | Speichert Energie | 3×3×3 bis <Number of="flux_vault.maxSize" />×<Number of="flux_vault.maxSize" />×<Number of="flux_vault.maxSize" /> |
| [Schichttank](../storage/stratum-tank.md) | Lagert mehrere Fluide | 3×3×3 bis <Number of="stratum_tank.maxSize" />×<Number of="stratum_tank.maxSize" />×<Number of="stratum_tank.maxSize" /> |
| [Depot](../storage/depot.md) | Lagert große Mengen an Items | 3×3×3 bis <Number of="depot.maxSize" />×<Number of="depot.maxSize" />×<Number of="depot.maxSize" /> |
