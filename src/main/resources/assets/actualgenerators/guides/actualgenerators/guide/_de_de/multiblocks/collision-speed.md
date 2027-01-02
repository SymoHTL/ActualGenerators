---
navigation:
  title: Kollisionsgeschwindigkeit
  parent: multiblocks/index.md
  icon: actualgenerators:collision_timer
  position: 105
item_ids:
  - actualgenerators:collision_timer
  - actualgenerators:quark_glue
item_sections:
  collision-timer: [collision_timer]
  quark-glue: [quark_glue]
translated_from: "092ef724"
---

# Kollisionsgeschwindigkeit

Jedes Rezept des [Teilchenbeschleunigers](particle-collider.md) benötigt eine genaue Geschwindigkeit. Stelle sie mit dem
Regler **Kollision mit** ein. Bei jeder anderen Geschwindigkeit startet das Rezept nicht, und es werden keine Items
verbraucht. Ein neuer Beschleuniger steht auf 0,066 c, der niedrigsten Geschwindigkeit. Ein c ist die
Lichtgeschwindigkeit.

Eine Charge, die schon läuft, wird noch mit der alten Geschwindigkeit fertig.

## Energie

| Geschwindigkeit | Energieverbrauch |
|---|---|
| Bis 0,103 c (<Number of="particle_collider.topBeam[0]" unit="TeV" />) | <Number of="energy_tiers.energyPerTick[4]" unit="FE/t" /> |
| 0,132 c (<Number of="particle_collider.topBeam[1]" unit="TeV" />) | <Number of="energy_tiers.energyPerTick[4] * particle_collider.topBeam[1] / particle_collider.topBeam[0]" unit="FE/t" /> |
| 0,198 c (<Number of="particle_collider.topBeam[2]" unit="TeV" />) | <Number of="energy_tiers.energyPerTick[4] * particle_collider.topBeam[2] / particle_collider.topBeam[0]" unit="FE/t" /> |
| 0,990 c (<Number of="particle_collider.fullSpeed" unit="TeV" />) | <Number of="particle_collider.fullSpeedEnergy" unit="FE/t" /> |

## <a name="collision-timer" />Kollisionszeitgeber

Der Kollisionszeitgeber wählt die Geschwindigkeit, die die Items in der Eingabeluke benötigen. So kann ein Ring mehrere
Rezepte nacheinander verarbeiten. Nimm ihn in die Hand, schleiche und klicke mit rechts auf ein Gehäuse des Rings, um
ihn einzubauen. Einer pro Ring genügt.

Mit ihm zerbrechen Items nie zu Quarkkleber. Baue ihn aus, wenn du Quarkkleber herstellen willst.

<RecipeFor id="collision_timer" />

## <a name="quark-glue" />Quarkkleber

Bei der höchsten Geschwindigkeit zerbrechen die Zutaten aller anderen Rezepte.
Jedes Paar ergibt 64 Quarkkleber und verbraucht 120.000.000.000 FE.
Nimm dafür billige Items wie Blei und Nickel und mindestens eine Eisen-Item-Ausgabeluke.

In echten Beschleunigern passiert das auch. Wenn am Large Hadron Collider Bleikerne zusammenstoßen, schmelzen sie zu
Quarks und Gluonen. Vom Blei bleibt nichts übrig. Der Name der Gluonen kommt vom englischen Wort für Kleber, „glue“.

## Schwarzes Loch

Ein <ItemLink id="darmstadtium_block" /> und ein <ItemLink id="lonsdaleite_block" /> erzeugen bei der höchsten
Geschwindigkeit ein Schwarzes Loch. Es entsteht dort, wo die Teilchen kollidieren, und verschlingt den Ring. Halte eine
Eindämmungszelle bereit.

Das Rezept dauert 6.000 Ticks und verbraucht insgesamt 120.000.000.000 FE.

Das Rezept startet nicht, wenn das Schwarze Loch einen Ort erreichen könnte, an dem du keine Blöcke abbauen darfst.

Echte Teilchen mit dieser Geschwindigkeit würden ebenfalls ein Schwarzes Loch erzeugen. Dabei zählt nur ihre Energie,
also würde jedes Material funktionieren. Im Spiel zerbrechen alle anderen Materialien schon vorher.
