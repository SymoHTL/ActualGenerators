---
navigation:
  title: Eine Mobfarm
  parent: tutorials/index.md
  icon: minecraft:spawner
  position: 150
translated_from: "a425a21f"
---

# Eine Mobfarm

Ein Lichtbogenmast tötet die Kreaturen eines Spawners und sammelt ihre Beute und Erfahrung ein.

Du brauchst:

- einen Spawner
- einen <ItemLink id="arc_pylon" /> und ein <ItemLink id="iron_tier_upgrade" />
- jeweils ein <ItemLink id="logic_pad" /> für den Lichtbogenmast, die Truhe und den Generator
- einen <ItemLink id="energy_injector" /> mit Energie
- ein <ItemLink id="linking_tool" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:spawner" x="1" y="0" z="1" />
  <Block id="actualgenerators:arc_pylon" x="1" y="1" z="1" p:facing="north" p:half="lower" />
  <Block id="actualgenerators:arc_pylon" x="1" y="2" z="1" p:facing="north" p:half="upper" />
  <Pad x="1" y="1" z="0" side="south" sends="1" receives="1" />
  <Block id="minecraft:chest" x="4" y="0" z="1" p:facing="north" />
  <Pad x="4" y="0" z="0" side="south" receives="1" />
  <BoxAnnotation min="1 1 0.8" max="2 2 1" color="#dddddd">
    Dieses Pad schickt die Beute weg und empfängt Energie.
  </BoxAnnotation>
  <BoxAnnotation min="4 0 0.8" max="5 1 1" color="#dddddd">
    Dieses Pad legt die Beute in die Truhe.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Grabe um den Spawner einen Raum von 9×9 Blöcken frei. Er muss mindestens 3 Blöcke hoch sein. Beleuchte ihn nicht.
2. Platziere den Lichtbogenmast oben auf dem Spawner und setze das Eisenstufen-Upgrade ein.
3. Öffne den Reiter **Zone** und stelle die **Größe** von **X** und **Z** auf 9.
4. Platziere ein Pad am Lichtbogenmast, eines an der Truhe und eines an deinem Generator. Füge alle Pads und den
   Energieinjektor zu einem Netzwerk hinzu.
5. Öffne das Pad am Lichtbogenmast. Schalte **Out** im Reiter **Items** ein und stelle den Redstone-Modus auf **Immer**.
   Schalte **In** im Reiter **Energie** ein.
6. Öffne das Pad an der Truhe. Schalte **In** im Reiter **Items** ein.
7. Öffne das Pad am Generator. Schalte **Out** im Reiter **Energie** ein und stelle den Redstone-Modus auf **Immer**.

Der Spawner funktioniert nur, solange du höchstens 16 Blöcke entfernt bist.

Um die Erfahrung zu bekommen, öffne den Lichtbogenmast und klicke mit leerer Hand auf seinen Tank.

## Energie aus einem Spawner

Dieser Lichtbogenmast verbraucht bis zu <Number of="2 * energy_tiers.energyPerTick[1]" unit="FE/t" />. Ein
<ItemLink id="spawner_siphon" /> an einem **anderen** Spawner erzeugt
<Number of="spawner_siphon.energyPerSpawn * 4 / 500" unit="FE/t" />. Am selben Spawner würde der Siphon verhindern, dass
Kreaturen spawnen.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| Es spawnen keine Kreaturen | Entferne alle Fackeln und anderen Lichtquellen rund um den Spawner. |
| „Ausgang ist voll“ | Leere die Truhe. Der Lichtbogenmast stoppt, wenn seine Slots voll sind. |
| „Zu wenig Energie“ | Prüfe bei beiden Pads den Reiter **Energie**. |

## Siehe auch

- [Lichtbogenmast](../world/arc-pylon.md)
- [Ein Lager sortieren](sorting.md)
