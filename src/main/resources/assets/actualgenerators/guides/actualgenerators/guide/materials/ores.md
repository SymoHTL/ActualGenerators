---
navigation:
  title: Ores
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
---

# Ores

Actual Generators adds five ores and Rock Salt. They generate in every Overworld biome.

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
    Gives tungsten.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:bauxite_ore">
    Gives aluminum.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:rock_salt">
    Generates in stone only, not in deepslate.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Where to Find Them

| Ore | Height (Y) | Most common at | Pickaxe |
|---|---|---|---|
| Lead Ore | -24 to 56 | 16 | Stone or better |
| Nickel Ore | -64 to 32 | -16 | Iron or better |
| Silver Ore | -64 to 32 | -16 | Iron or better |
| Wolframite Ore | -64 to 16 | The lowest layers | Iron or better |
| Bauxite Ore | -16 to 112 | 48 | Stone or better |
| Rock Salt | 0 to 192 | 96 | Any |

Nickel Ore, Silver Ore and Wolframite Ore are rarer on cave walls. Dig your own tunnels to find more of them.

Ores only generate in new chunks. In an existing world, travel to an area you have not visited yet.

## <a name="drops" />Drops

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

Ores drop their raw metal, and Rock Salt drops <ItemLink id="salt" />. Fortune increases the amount. With Silk Touch,
you get the block itself.

The <ItemLink id="resonance_crusher" /> makes 4 dusts from 3 raw metals. It makes 5 dusts from Copper Ore and 2 dusts from
every other metal ore. It also makes 2 Salt from each block of Rock Salt.

The <ItemLink id="refinery" /> can also make Salt from water.

Nine raw metals make a block, and nine Salt make a Block of Salt.

## See also

- [Metals and Dusts](metals.md)
- [More Ingots from Ores](../tutorials/ore-processing.md)
- [Drilling Rig](../multiblocks/drilling-rig.md)
