---
navigation:
  title: Blockversetzer
  parent: world/index.md
  icon: actualgenerators:block_shifter
  position: 10
item_ids:
  - actualgenerators:block_shifter
translated_from: "5ad3ea08"
---

# Blockversetzer

Der Blockversetzer baut Blöcke in seiner [Zone](index.md) ab, setzt sie oder ersetzt sie. Er kann auch
[Werkzeuge und verzauberte Bücher](block-shifter-tools.md) benutzen und [Fluide sammeln](block-shifter-fluids.md).

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:block_shifter" x="0" y="0" z="1" p:facing="north" />
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    Die Standardzone ist der Block direkt davor.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="block_shifter">
  <Fact label="Standardzone" text="1×1×1 davor" />
  <Fact label="Zeit pro Block" of="block_shifter.baseTicks" unit="Ticks" />
  <Fact label="Verbrauch" of="energy_tiers.energyPerTick[0]" unit="FE/t" />
  <Fact label="Energiepuffer" of="block_shifter.capacity" unit="FE" />
  <Fact label="Übertragung" of="block_shifter.transferRate" unit="FE/t" />
  <Fact label="Jeder Tank" of="block_shifter.tank / 1000" unit="Eimer" />
</Facts>
</Row>

## Modi

Klicke auf den Modus-Knopf, um den Modus zu wechseln.

- **Abbauen** entfernt Blöcke von oben nach unten.
- **Setzen** füllt freie Stellen von unten nach oben mit Blöcken aus den Eingabeslots.
- **Tauschen** ersetzt Blöcke durch die Blöcke aus den Eingabeslots.

Ohne Werkzeug hat der Blockversetzer die Abbaustufe einer Netheritspitzhacke. Truhen, Maschinen, Spawner und ähnliche Blöcke
baut er nicht ab.

Wenn du nichts umstellst, kommen Blöcke zum Setzen oben hinein und abgebaute Blöcke unten heraus.

## Arbeitsgeschwindigkeit

Der erste Block jeder Art dauert <Number of="block_shifter.learnMultiplier" />-mal so lange. Danach gilt für alle Blöcke dieser
Art die normale Zeit. Das bleibt auch so, wenn du die Maschine abbaust und wieder aufstellst.

## Filter

Lege einen [Filter](index.md) in den ersten Filterslot, um festzulegen, welche Blöcke die Maschine abbaut (**In**) und setzt
(**Out**). Schalte im Modus Tauschen beim alten Block **Out** und beim neuen Block **In** aus.

Lege einen Filter in den zweiten Slot, um festzulegen, welche Beute bleibt. **Beute, die dieser Filter nicht erlaubt, wird
zerstört.** Erfahrung bleibt immer erhalten.

## Problemlösung

<Status ids="no_power, no_input, nothing_to_break, no_free_spot, no_room, filter_leaves_nothing, tool_worn, claimed" />

## Herstellung

<RecipeFor id="block_shifter" />

## Siehe auch

- [Blockversetzer: Werkzeuge](block-shifter-tools.md)
- [Blockversetzer: Fluide](block-shifter-fluids.md)
- [Maschinen für die Welt](index.md)
- [Seiten und automatische Ausgabe](../machines/sides.md)
