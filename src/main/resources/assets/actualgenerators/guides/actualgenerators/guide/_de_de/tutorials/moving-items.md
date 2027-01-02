---
navigation:
  title: Items zwischen Truhen bewegen
  parent: tutorials/index.md
  icon: minecraft:chest
  position: 10
translated_from: "4dbdfad2"
---

# Items zwischen Truhen bewegen

Diese Seite zeigt, was du an der Anlage aus [Dein erstes Netzwerk](../start/first-network.md) ändern kannst.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="4" p:facing="north" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <Block id="minecraft:chest" x="0" p:facing="north" />
  <Pad x="0" z="-1" side="south" receives="1" />
  <Block id="actualgenerators:energy_injector" x="2" z="2" p:facing="north" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    Dieses Pad nimmt Items aus der ersten Truhe.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 -0.2" max="1 1 0" color="#dddddd">
    Dieses Pad legt die Items in die zweite Truhe.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Nur bestimmte Items bewegen

Lege einen <ItemLink id="filter" /> in das Pad an der ersten Truhe. Das Pad transportiert dann nur noch die Items, die du
[erlaubst](../logic-pads/filters.md).

## Mehrere Zieltruhen

Platziere weitere Pads mit eingeschaltetem **In**. Normalerweise wird die nächstgelegene Truhe zuerst gefüllt. Du
kannst die Items auch auf alle Truhen verteilen. Klicke dafür im Feld **Out** auf den Knopf neben **Ziel**, bis dort
**Reihum** steht.

## Zwei getrennte Strecken

Mit einem zweiten [Kanal](../logic-pads/channels.md) verbindest du zwei andere Truhen im selben Netzwerk. Wähle den Kanal
in der Zahlenreihe, bevor du **Out** und **In** einschaltest. Items verlassen ihren Kanal nie.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| **Out** zeigt „wartet“ | Stelle den Redstone-Modus auf **Immer**. |
| Nichts bewegt sich | Prüfe, ob beide Pads denselben Kanal benutzen und ob der Energieinjektor Energie hat. |
| Die Items bewegen sich zu langsam | Lege ein [Stufen-Upgrade](../logic-pads/upgrades.md) in das Pad an der ersten Truhe. |

## Siehe auch

- [Eine Truhe mit Vorrat](stocked-chest.md)
- [Ein Lager sortieren](sorting.md)
