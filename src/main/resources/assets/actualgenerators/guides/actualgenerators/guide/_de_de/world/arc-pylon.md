---
navigation:
  title: Lichtbogenmast
  parent: world/index.md
  icon: actualgenerators:arc_pylon
  position: 40
item_ids:
  - actualgenerators:arc_pylon
translated_from: "521f6ae6"
---

# Lichtbogenmast

Der Lichtbogenmast tötet Kreaturen in seiner [Zone](index.md) mit Lichtbögen. Er sammelt ihre Beute und ihre Erfahrung. Stelle
ihn dort auf, wo Kreaturen spawnen, und versorge ihn mit Energie.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:arc_pylon" x="0" y="0" z="0" p:facing="north" p:half="lower" />
  <Block id="actualgenerators:arc_pylon" x="0" y="1" z="0" p:facing="north" p:half="upper" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="arc_pylon">
  <Fact label="Standardzone" text="5×5×5 um ihn herum" />
  <Fact label="Schaden" of="arc_pylon.damage" />
  <Fact label="Kreaturen pro Lichtbogen" of="arc_pylon.mobsPerArc" />
  <Fact label="Zeit pro Lichtbogen" of="arc_pylon.baseTicks" unit="Ticks" />
  <Fact label="Verbrauch" of="energy_tiers.energyPerTick[1]" unit="FE/t" />
  <Fact label="Tank" of="arc_pylon.tank / 1000" unit="Eimer" />
</Facts>
</Row>

Ein Lichtbogen trifft die Kreatur, die am nächsten ist. Dann springt er auf andere Kreaturen in der Zone über. Jeder
Sprung verursacht <Number of="arc_pylon.keptPerJumpPermille / 10" />% des vorherigen Schadens. Lichtbögen gehen durch Wände.

Mit Stapel- und Stufen-Upgrades erzeugt er mehrere Lichtbögen gleichzeitig.

## Ziele

Klicke auf den Modus-Knopf, um die Ziele zu wählen. Voreingestellt ist **Nur feindliche Kreaturen**.

**Die Modi „Alles“ und „Nur Spieler“ treffen auch dich.** Spieler im Kreativmodus nehmen keinen Schaden.

Sollen nur bestimmte Kreaturen getroffen werden, lege einen [Filter](index.md) in den ersten Filterslot. Klicke mit rechts
auf ihn, dann auf **Eintrag hinzufügen** und auf **Kreatur**, und wähle eine Kreatur aus der Liste. Du kannst auch den Filter
in die Hand nehmen, schleichen und mit rechts auf eine Kreatur klicken.

Stelle einen Eintrag auf **Stopp**, um eine Art zu schützen. Füge den Tag `c:bosses` hinzu, um alle Bosse anzugreifen.

## Beute und Erfahrung

Die Kreaturen hinterlassen dieselbe Beute wie beim Tod durch einen Spieler. Die Items kommen in die Slots des
Lichtbogenmasts. Sind die Slots voll, greift er keine Kreaturen mehr an.

Lege einen Filter in den zweiten Filterslot, um festzulegen, welche Beute bleibt. **Beute, die dieser Filter nicht erlaubt,
wird zerstört.** Erfahrung bleibt immer erhalten.

Die Erfahrung kommt als Flüssige Erfahrung in den Tank. Jeder Erfahrungspunkt ergibt
<Number of="arc_pylon.experienceMillibuckets" unit="mB" />. Öffne das Fenster und klicke mit leerer Hand auf den Tank, um die
Erfahrung zu bekommen.

Rohre und [Logik-Pads](../logic-pads/index.md) können die Flüssige Erfahrung in andere Tanks leiten. Sie funktioniert auch mit
anderen Mods, die flüssige Erfahrung unterstützen.

## Problemlösung

<Status ids="no_target, no_power, no_room, filter_leaves_nothing, pvp_off, claimed" />

## Herstellung

<RecipeFor id="arc_pylon" />

## Siehe auch

- [Eine Mobfarm](../tutorials/mob-farm.md)
- [Maschinen für die Welt](index.md)
