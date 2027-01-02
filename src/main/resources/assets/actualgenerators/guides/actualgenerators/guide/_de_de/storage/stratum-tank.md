---
navigation:
  title: Schichttank
  parent: storage/index.md
  icon: actualgenerators:stratum_tank
  position: 30
item_ids:
  - actualgenerators:stratum_tank
translated_from: "54e6db3e"
---

# Schichttank

Der Schichttank ist ein Multiblock, der bis zu <Number of="stratum_tank.fluids" /> verschiedene Fluide lagert.

<Multiblock id="stratum_tank">
  <BlockAnnotationTemplate id="actualgenerators:stratum_tank">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:flux_glass">
    Die Wände können aus Fluxglas oder Maschinengehäuse bestehen.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Setze den Controller, öffne ihn und wechsle zum Reiter **Bauen**. Dort stehen die Blöcke, die noch fehlen.
2. Klicke auf das Auge, um eine Vorschau der Struktur zu sehen. Mit **Bauen** setzt du die Blöcke aus deinem
   Inventar.
3. Setze eine Fluid-Eingabeluke und eine Fluid-Ausgabeluke ein. Sie können jedes Maschinengehäuse in der obersten oder
   untersten Ebene ersetzen.

[Multiblöcke bauen](../multiblocks/building.md) erklärt diese Schritte genauer.

## Größen

Alle Fluide teilen sich das Fassungsvermögen des Tanks.

| Größe | Fassungsvermögen |
|---|---|
| 3×3×3 | <Number of="stratum_tank.bucketsPerBlock" unit="Eimer" /> |
| 5×5×5 | <Number of="stratum_tank.bucketsPerBlock * 27 * stores.largestSizeFactor ^ (27 / 343)" unit="Eimer" /> |
| 7×7×7 | <Number of="stratum_tank.bucketsPerBlock * 125 * stores.largestSizeFactor ^ (125 / 343)" unit="Eimer" /> |
| 9×9×9 | <Number of="stratum_tank.bucketsPerBlock * 343 * stores.largestSizeFactor" unit="Eimer" /> |

Ein Band aus [Speicherringen](storage-rings.md) vervielfacht das Fassungsvermögen.

Wenn du den Tank verkleinerst und die Fluide nicht mehr hineinpassen, verlierst du nichts. Er nimmt erst neue Fluide an,
wenn wieder Platz ist.

## Füllen und leeren

- Klicke im Fenster mit einem vollen Eimer auf den Tank, um das Fluid einzufüllen.
- Klicke mit einem leeren Eimer auf ein Fluid in der Liste, um es zu entnehmen.
- Du kannst Eimer auch direkt an den Luken mit einem Rechtsklick füllen und leeren.

Lege einen [Filter](../logic-pads/filters.md) in eine Fluid-Ausgabeluke, um festzulegen, welches Fluid sie ausgibt.

Eine [Vernichter-Erweiterung](void-add-on.md) in der obersten oder untersten Ebene vernichtet ankommende Fluide, für die
kein Platz mehr ist.

Der Controller behält die Fluide, wenn du ihn abbaust. Setze ihn wieder hin und baue den Tank neu auf, um sie
zurückzubekommen.

## Problemlösung

<Status ids="not_formed" />

## Herstellung

<Row>
<RecipeFor id="stratum_tank" />
<RecipeFor id="flux_glass" />
</Row>

## Siehe auch

- [Speicherringe](storage-rings.md)
- [Lager-Erweiterungen](add-ons.md)
- [Lager](index.md)
- [Pumpe](../world/pump.md)
