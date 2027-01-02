---
navigation:
  title: Erze
  parent: materials/index.md
  icon: actualgenerators:lead_ore
  position: 10
item_ids:
  - actualgenerators:lead_ore
  - actualgenerators:deepslate_lead_ore
  - actualgenerators:raw_lead
  - actualgenerators:raw_lead_block
  - actualgenerators:nickel_ore
  - actualgenerators:deepslate_nickel_ore
  - actualgenerators:raw_nickel
  - actualgenerators:raw_nickel_block
  - actualgenerators:silver_ore
  - actualgenerators:deepslate_silver_ore
  - actualgenerators:raw_silver
  - actualgenerators:raw_silver_block
  - actualgenerators:wolframite_ore
  - actualgenerators:deepslate_wolframite_ore
  - actualgenerators:raw_wolframite
  - actualgenerators:raw_wolframite_block
  - actualgenerators:bauxite_ore
  - actualgenerators:deepslate_bauxite_ore
  - actualgenerators:raw_bauxite
  - actualgenerators:raw_bauxite_block
  - actualgenerators:rock_salt
  - actualgenerators:salt
  - actualgenerators:salt_block
item_sections:
  drops: [raw_lead, raw_nickel, raw_silver, raw_wolframite, raw_bauxite, raw_lead_block, raw_nickel_block,
    raw_silver_block, raw_wolframite_block, raw_bauxite_block, salt, salt_block]
translated_from: "8b093344"
---

# Erze

Actual Generators bringt fünf Erze und Steinsalz ins Spiel. Sie kommen in jedem Biom der Oberwelt vor.

<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:lead_ore" x="5" y="1" />
  <Block id="actualgenerators:nickel_ore" x="4" y="1" />
  <Block id="actualgenerators:silver_ore" x="3" y="1" />
  <Block id="actualgenerators:wolframite_ore" x="2" y="1" />
  <Block id="actualgenerators:bauxite_ore" x="1" y="1" />
  <Block id="actualgenerators:rock_salt" x="0" y="1" />
  <Block id="actualgenerators:deepslate_lead_ore" x="5" />
  <Block id="actualgenerators:deepslate_nickel_ore" x="4" />
  <Block id="actualgenerators:deepslate_silver_ore" x="3" />
  <Block id="actualgenerators:deepslate_wolframite_ore" x="2" />
  <Block id="actualgenerators:deepslate_bauxite_ore" x="1" />
  <Block id="minecraft:stone" x="0" />
  <BlockAnnotationTemplate id="actualgenerators:wolframite_ore">
    Liefert Wolfram.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:bauxite_ore">
    Liefert Aluminium.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:rock_salt">
    Kommt nur in Stein vor, nicht in Tiefenschiefer.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Wo du sie findest

| Erz | Höhe (Y) | Am häufigsten bei | Spitzhacke |
|---|---|---|---|
| Bleierz | -24 bis 56 | 16 | Stein oder besser |
| Nickelerz | -64 bis 32 | -16 | Eisen oder besser |
| Silbererz | -64 bis 32 | -16 | Eisen oder besser |
| Wolframiterz | -64 bis 16 | Ganz unten | Eisen oder besser |
| Bauxiterz | -16 bis 112 | 48 | Stein oder besser |
| Steinsalz | 0 bis 192 | 96 | Jede |

Nickelerz, Silbererz und Wolframiterz sind an Höhlenwänden seltener. Grabe eigene Tunnel, um mehr davon zu finden.

Erze entstehen nur in neuen Chunks. Reise in einer bestehenden Welt in ein Gebiet, in dem du noch nicht warst.

## <a name="drops" />Was die Erze fallen lassen

<ItemGrid>
  <ItemIcon id="raw_lead" />
  <ItemIcon id="raw_nickel" />
  <ItemIcon id="raw_silver" />
  <ItemIcon id="raw_wolframite" />
  <ItemIcon id="raw_bauxite" />
  <ItemIcon id="salt" />
  <ItemIcon id="raw_lead_block" />
  <ItemIcon id="raw_nickel_block" />
  <ItemIcon id="raw_silver_block" />
  <ItemIcon id="raw_wolframite_block" />
  <ItemIcon id="raw_bauxite_block" />
  <ItemIcon id="salt_block" />
</ItemGrid>

Erze lassen ihr Rohmetall fallen, Steinsalz lässt <ItemLink id="salt" /> fallen. Die Verzauberung Glück erhöht die
Menge. Mit Behutsamkeit bekommst du den Block selbst.

Der <ItemLink id="resonance_crusher" /> macht aus 3 Rohmetallen 4 Staub. Aus Kupfererz macht er 5 Staub, aus
jedem anderen Metallerz 2 Staub. Aus jedem Block Steinsalz macht er 2 Salz.

Die <ItemLink id="refinery" /> kann Salz auch aus Wasser herstellen.

Neun Rohmetalle ergeben einen Block, und neun Salz ergeben einen Salzblock.

## Siehe auch

- [Metalle und Stäube](metals.md)
- [Mehr Barren aus Erzen](../tutorials/ore-processing.md)
- [Bohranlage](../multiblocks/drilling-rig.md)
