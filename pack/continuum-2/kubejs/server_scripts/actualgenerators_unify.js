// Actual Generators in FTB Continuum 2: the mod's materials become the pack's.
//
// The pack unifies materials with FTB Materials: every recipe that takes a material tag
// (c:dusts/iron, c:ingots/steel, c:raw_materials/lead ...) is rewritten to take the pack's
// one item for it, and what a recipe makes is swapped for that item when the item it names
// is on FTB Materials' list. The list is config/ftbmaterials/unifier-db.json plus every
// file in config/ftbmaterials/unifier/. THE FILE THAT DOES THE WORK IS
// config/ftbmaterials/unifier/actualgenerators.json, which goes in beside this script:
// without it the mod's Hammer, crusher and furnaces make the mod's own dust and steel,
// which no recipe in the pack takes, the mod's own included.
//
// This script does the two things that file cannot:
//   1. hides the replaced items in the recipe viewer;
//   2. gives every replaced item one recipe that turns it into the pack's item, one for
//      one, for what was made or mined before the file went in.
// The table below is that file's "items", line for line (the build checks that).

const actualGeneratorsReplaced = {
  'actualgenerators:aluminum_block': 'modern_industrialization:aluminum_block',
  'actualgenerators:aluminum_dust': 'modern_industrialization:aluminum_dust',
  'actualgenerators:aluminum_ingot': 'modern_industrialization:aluminum_ingot',
  'actualgenerators:bauxite_ore': 'ftbmaterials:aluminum_stone_ore',
  'actualgenerators:coal_dust': 'modern_industrialization:coal_dust',
  'actualgenerators:constantan_ingot': 'ftbmaterials:constantan_ingot',
  'actualgenerators:copper_dust': 'modern_industrialization:copper_dust',
  'actualgenerators:deepslate_bauxite_ore': 'ftbmaterials:aluminum_deepslate_ore',
  'actualgenerators:deepslate_lead_ore': 'modern_industrialization:deepslate_lead_ore',
  'actualgenerators:deepslate_nickel_ore': 'modern_industrialization:deepslate_nickel_ore',
  'actualgenerators:deepslate_silver_ore': 'modern_industrialization:deepslate_silver_ore',
  'actualgenerators:gold_dust': 'modern_industrialization:gold_dust',
  'actualgenerators:iron_dust': 'modern_industrialization:iron_dust',
  'actualgenerators:lead_block': 'modern_industrialization:lead_block',
  'actualgenerators:lead_dust': 'modern_industrialization:lead_dust',
  'actualgenerators:lead_ingot': 'modern_industrialization:lead_ingot',
  'actualgenerators:lead_ore': 'modern_industrialization:lead_ore',
  'actualgenerators:nickel_block': 'modern_industrialization:nickel_block',
  'actualgenerators:nickel_dust': 'modern_industrialization:nickel_dust',
  'actualgenerators:nickel_ingot': 'modern_industrialization:nickel_ingot',
  'actualgenerators:nickel_ore': 'modern_industrialization:nickel_ore',
  'actualgenerators:raw_bauxite': 'ftbmaterials:aluminum_raw_ore',
  'actualgenerators:raw_bauxite_block': 'ftbmaterials:aluminum_raw_block',
  'actualgenerators:raw_lead': 'modern_industrialization:raw_lead',
  'actualgenerators:raw_lead_block': 'modern_industrialization:raw_lead_block',
  'actualgenerators:raw_nickel': 'modern_industrialization:raw_nickel',
  'actualgenerators:raw_nickel_block': 'modern_industrialization:raw_nickel_block',
  'actualgenerators:raw_silver': 'modern_industrialization:raw_silver',
  'actualgenerators:raw_silver_block': 'modern_industrialization:raw_silver_block',
  'actualgenerators:raw_wolframite': 'modern_industrialization:raw_tungsten',
  'actualgenerators:raw_wolframite_block': 'modern_industrialization:raw_tungsten_block',
  'actualgenerators:salt': 'modern_industrialization:salt_dust',
  'actualgenerators:salt_block': 'modern_industrialization:salt_block',
  'actualgenerators:silicon': 'modern_industrialization:silicon_ingot',
  'actualgenerators:silver_block': 'modern_industrialization:silver_block',
  'actualgenerators:silver_dust': 'modern_industrialization:silver_dust',
  'actualgenerators:silver_ingot': 'modern_industrialization:silver_ingot',
  'actualgenerators:silver_ore': 'modern_industrialization:silver_ore',
  'actualgenerators:steel_ingot': 'modern_industrialization:steel_ingot',
  'actualgenerators:tungsten_block': 'modern_industrialization:tungsten_block',
  'actualgenerators:tungsten_dust': 'modern_industrialization:tungsten_dust',
  'actualgenerators:tungsten_ingot': 'modern_industrialization:tungsten_ingot'
}

// Ores of ours the pack has no ore block for: they stay ours, and go into the tag the
// pack's recipes ask for an ore by.
const actualGeneratorsOresKept = {
  'ftbmaterials:ores/tungsten': ['actualgenerators:wolframite_ore', 'actualgenerators:deepslate_wolframite_ore'],
  'ftbmaterials:ores/salt': ['actualgenerators:rock_salt']
}

const actualGeneratorsReplacedTag = id => 'actualgenerators:replaced/' + id.split(':')[1]

ServerEvents.tags('item', event => {
  // One id the game does not know drops a whole tag, and these tags are the pack's.
  Object.keys(actualGeneratorsReplaced).forEach(ours => {
    if (!Item.exists(ours) || !Item.exists(actualGeneratorsReplaced[ours])) {
      console.warn('actualgenerators_unify.js: no such item, left as it is: ' + ours + ' -> ' + actualGeneratorsReplaced[ours])
      return
    }
    event.add('c:hidden_from_recipe_viewers', ours)
    event.add(actualGeneratorsReplacedTag(ours), ours)
  })
  Object.keys(actualGeneratorsOresKept).forEach(tag => {
    actualGeneratorsOresKept[tag].filter(id => Item.exists(id)).forEach(id => event.add(tag, id))
  })
})

ServerEvents.recipes(event => {
  Object.keys(actualGeneratorsReplaced).forEach(ours => {
    const theirs = actualGeneratorsReplaced[ours]
    if (!Item.exists(ours) || !Item.exists(theirs)) return
    event.shapeless(theirs, ['#' + actualGeneratorsReplacedTag(ours)])
      .id('actualgenerators:continuum2/unify/' + ours.split(':')[1])
  })
})
