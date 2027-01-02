---
navigation:
  title: Bohranlage
  parent: multiblocks/index.md
  icon: actualgenerators:drilling_rig
  position: 90
item_ids:
  - actualgenerators:drilling_rig
  - actualgenerators:derrick_frame
  - actualgenerators:drill_pipe
  - actualgenerators:ore_map
item_sections:
  ore-maps: [ore_map]
translated_from: "d551fe29"
---

# Bohranlage

Die Bohranlage fördert Roherze. Sie verbraucht Energie und Bohrschlamm, den ein [Chemiereaktor](chemical-reactor.md)
herstellt. Sie entfernt keine Blöcke aus der Welt, und die Erze gehen nie aus.

<Multiblock id="drilling_rig">
  <BlockAnnotationTemplate id="actualgenerators:drilling_rig">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:extreme_temperature_casing">
    Luken können diesen Block ersetzen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:fluid_input_hatch">
    Hier kommt Bohrschlamm hinein.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:derrick_frame">
    Das Gerüst des Turms.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:drill_pipe">
    Das Bohrgestänge in der Mitte. Es bestimmt, in welchem Chunk die Anlage arbeitet.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Finde mit einer <ItemLink id="thermal_probe" /> heraus, welche Erze ein Chunk hat.
2. Baue die Struktur wie unter [Multiblöcke bauen](building.md) beschrieben. Das Bohrgestänge muss in diesem Chunk
   stehen.
3. Baue eine Energie-Eingabeluke, eine Fluid-Eingabeluke und eine Item-Ausgabeluke ein.

Die Anlage bohrt zuerst bis zum Boden der Welt hinunter. Das dauert
<Number of="drilling_rig.ticksPerBlock" unit="Ticks" /> pro Block. Baue sie deshalb möglichst tief unten. Wenn du den
Controller abbaust, muss sie wieder von vorn anfangen.

## Größen

| Größe | Erze auf einmal | Energie |
|---|---|---|
| 5×8×5 | 1 | <Number of="energy_tiers.energyPerTick[drilling_rig.energyTier - 1]" unit="FE/t" /> |
| 7×11×7 | 4 | <Number of="energy_tiers.energyPerTick[drilling_rig.energyTier - 1] * 4" unit="FE/t" /> |
| 9×14×9 | 9 | <Number of="energy_tiers.energyPerTick[drilling_rig.energyTier - 1] * 9" unit="FE/t" /> |

Mit Stapel-Upgrades fördert die Anlage mehr Erze auf einmal. Mit <Number of="machines.maxStackUpgrades" /> davon sind es
<Number of="1 + machines.batchPerStackUpgrade * machines.maxStackUpgrades" />-mal so viele. Der Energieverbrauch pro Erz
bleibt gleich.

## Erze

<Recipes type="drilling" />

Jeder Chunk in der Oberwelt hat vier dieser Erze. Jeder Chunk im Nether hat Quarz und Gold. Im Ende gibt es keine Erze.

Mehrere Anlagen in einem Chunk teilen sich den Ertrag einer einzigen Anlage. Baue die nächste in einem anderen Chunk.

## <a name="ore-maps" />Erzkarten

Mit einer Erzkarte fördert die Anlage ein bestimmtes Erz häufiger. Die Karte wirkt nur, wenn der Chunk dieses Erz hat.

Stelle sie aus einer Leeren Karte und dem gewünschten Item her, zum Beispiel Roheisen oder Kohle. Lege die Erzkarte dann
in einen der drei Kartenslots der Anlage. Sie wird nicht verbraucht.

![Das Fenster der Bohranlage mit den Kartenslots](../pictures/drilling-rig-maps.png)

## Problemlösung

<Status ids="not_formed, no_mud, no_power, no_energy_hatch, no_fluid_input_hatch, no_item_output_hatch, no_ore, no_room" />

## Herstellung

<Row>
<RecipeFor id="drilling_rig" />
<RecipeFor id="derrick_frame" />
<RecipeFor id="drill_pipe" />
</Row>

## Siehe auch

- [Luken](hatches.md)
- [Erze](../materials/ores.md)
