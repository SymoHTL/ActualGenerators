// priority: 0
//
// Actual Generators in FTB Continuum 2 1.2.0: the mod's machines open where the pack's do.
// Copy this file to <server or instance>/kubejs/server_scripts/actualgenerators_gates.js,
// beside the mod's other scripts (RUN_GUIDE.md says where and how to check it took).
// It is a file of its own on purpose: a mistake made here cannot stop the other scripts.
//
// Without it the mod is a way round the pack's ladder. The pack's steel is seven iron dust
// and coke through a Steam Blast Furnace, behind bronze, a boiler and coke; the mod's was two
// iron dust and a blend of calcite and coal in a box of bricks. The mod's Machine Casing was
// that steel and bricks, so its crusher (two dust an ore, two diamonds a diamond ore) and
// its generators stood before the pack's first Bronze Macerator.
//
// What this file does, each part on its own below:
//   1. The mod makes no steel. The Machine Casing takes the pack's.
//   2. The mod's four casings each take a part of Modern Industrialization's ladder:
//      LV, the Cupronickel Coil, MV and HV.
//   3. The mod makes no tungsten ingot.
//   4. The mod makes no silicon; its recipes take the pack's Silicon Ingot.
//   5. Nothing of the mod's smelts in a furnace.
//   6. The Resonance Crusher crushes no diamond ore and no emerald ore.
//   7. The Hammer makes no dust, and is no longer made.
// The crusher's bonus for a tuned material is a line of the mod's config, not of this
// file (RUN_GUIDE.md, section 2).
// The mod's ores are switched off by the data pack beside this file, not here.
//
// What is already made or built stays as it is: this file takes recipes out, it takes
// nothing out of a world. After a change: /reload in game (operator), or restart the server.

// ---------------------------------------------------------------------------------------
// The recipes of the mod that are taken out and not written again.
// To have one back: delete its line.
// ---------------------------------------------------------------------------------------
const actualGeneratorsRecipesOut = [
  // 1. Steel: the mod's steel recipe (the Crude and the Electric Blast Furnace both ran it),
  //    the Crude Blast Furnace itself, which made nothing else, and the Calcite Blend,
  //    which went into nothing else.
  'actualgenerators:blast_smelting/steel_ingot',
  'actualgenerators:crude_blast_furnace',
  'actualgenerators:calcite_blend',

  // 3. Tungsten: the pack's comes out of Modern Industrialization's Electric Blast Furnace
  //    in the Extreme Voltage chapter. The mod's Extreme Temperature Casing and Tesla Array
  //    take that ingot.
  'actualgenerators:blast_smelting/tungsten_ingot_from_dust',
  'actualgenerators:blast_smelting/tungsten_ingot_from_raw',

  // 4. Silicon: the pack's is Modern Industrialization's Silicon Ingot.
  'actualgenerators:blast_smelting/silicon',

  // 5. Furnace and blast furnace recipes for dusts, raw ores and ores. The pack's rule is
  //    that these smelt in Modern Industrialization's furnaces only.
  'actualgenerators:smelting/copper_ingot_from_dust',
  'actualgenerators:smelting/gold_ingot_from_dust',
  'actualgenerators:smelting/iron_ingot_from_dust',
  'actualgenerators:smelting/lead_ingot_from_dust',
  'actualgenerators:smelting/lead_ingot_from_ore',
  'actualgenerators:smelting/lead_ingot_from_raw',
  'actualgenerators:smelting/nickel_ingot_from_dust',
  'actualgenerators:smelting/nickel_ingot_from_ore',
  'actualgenerators:smelting/nickel_ingot_from_raw',
  'actualgenerators:smelting/silver_ingot_from_dust',
  'actualgenerators:smelting/silver_ingot_from_ore',
  'actualgenerators:smelting/silver_ingot_from_raw',
  'actualgenerators:blasting/copper_ingot_from_dust',
  'actualgenerators:blasting/gold_ingot_from_dust',
  'actualgenerators:blasting/iron_ingot_from_dust',
  'actualgenerators:blasting/lead_ingot_from_dust',
  'actualgenerators:blasting/lead_ingot_from_ore',
  'actualgenerators:blasting/lead_ingot_from_raw',
  'actualgenerators:blasting/nickel_ingot_from_dust',
  'actualgenerators:blasting/nickel_ingot_from_ore',
  'actualgenerators:blasting/nickel_ingot_from_raw',
  'actualgenerators:blasting/silver_ingot_from_dust',
  'actualgenerators:blasting/silver_ingot_from_ore',
  'actualgenerators:blasting/silver_ingot_from_raw',

  // 6. Gems out of the Resonance Crusher: a diamond or an emerald ore gave two, and a
  //    quarter more from a tuned crusher, where the pack's macerator gives two.
  'actualgenerators:crushing/diamond_ore',
  'actualgenerators:crushing/emerald_ore',

  // 7. The Hammer: a dust out of an ingot or a raw ore by hand, before the pack's first
  //    macerator. Its sixteen recipes are out, and its own, since it does nothing else.
  //    The mod's Refractory Bricks take any calcite dust; the pack's comes out of its
  //    macerator (Calcite Ore).
  'actualgenerators:hammer',
  'actualgenerators:hammer/aluminum_dust_from_ingot',
  'actualgenerators:hammer/aluminum_dust_from_raw',
  'actualgenerators:hammer/calcite_dust',
  'actualgenerators:hammer/coal_dust',
  'actualgenerators:hammer/copper_dust_from_ingot',
  'actualgenerators:hammer/gold_dust_from_ingot',
  'actualgenerators:hammer/iron_dust_from_ingot',
  'actualgenerators:hammer/iron_dust_from_raw',
  'actualgenerators:hammer/lead_dust_from_ingot',
  'actualgenerators:hammer/lead_dust_from_raw',
  'actualgenerators:hammer/nickel_dust_from_ingot',
  'actualgenerators:hammer/nickel_dust_from_raw',
  'actualgenerators:hammer/silver_dust_from_ingot',
  'actualgenerators:hammer/silver_dust_from_raw',
  'actualgenerators:hammer/tungsten_dust_from_ingot',
  'actualgenerators:hammer/tungsten_dust_from_raw',
]

// What can no longer be made is hidden in the recipe viewer. (The mod's steel, its silicon
// and its other materials are hidden by actualgenerators_unify.js.)
const actualGeneratorsNoLongerMade = [
  'actualgenerators:crude_blast_furnace',
  'actualgenerators:calcite_blend',
  'actualgenerators:hammer',
]

ServerEvents.tags('item', (event) => {
  // One unknown id in a tag and the game drops the WHOLE tag, and this one is shared by
  // every mod of the pack. So an id the game does not know is left out and named in
  // logs/kubejs/server.log.
  actualGeneratorsNoLongerMade.forEach((id) => {
    if (Item.exists(id)) {
      event.add('c:hidden_from_recipe_viewers', id)
    } else {
      console.warn('actualgenerators_gates.js: no such item, not hidden: ' + id)
    }
  })
})

// ---------------------------------------------------------------------------------------
// The recipes that are written again: each is the mod's own recipe with one part of the
// pack's in it. A recipe is rewritten only while every part it names exists; otherwise the
// mod's recipe stays and logs/kubejs/server.log says which part was missing.
// To have the mod's recipe back: delete that one call (from "actualGeneratorsGate(" to its
// closing bracket).
// ---------------------------------------------------------------------------------------
const actualGeneratorsGate = (event, name, count, pattern, key) => {
  const missing = Object.keys(key)
    .map((letter) => key[letter])
    .filter((part) => !part.startsWith('#') && !Item.exists(part))
  if (!Item.exists('actualgenerators:' + name)) {
    missing.push('actualgenerators:' + name)
  }
  if (missing.length > 0) {
    console.warn('actualgenerators_gates.js: ' + name + ' keeps the recipe of the mod, no such item: ' + missing.join(', '))
    return
  }
  event.remove({ id: 'actualgenerators:' + name })
  event
    .shaped(Item.of('actualgenerators:' + name, count), pattern, key)
    .id('actualgenerators:continuum2/' + name)
}

ServerEvents.recipes((event) => {
  actualGeneratorsRecipesOut.forEach((id) => {
    event.remove({ id: id })
  })

  // 2. The Machine Casing (every machine of the mod is built on it): four steel round
  //    Refractory Bricks as before, and a Basic Machine Hull, the pack's Low Voltage hull,
  //    in a corner. Four casings a craft, as before.
  actualGeneratorsGate(event, 'machine_casing', 4, ['HS ', 'SBS', ' S '], {
    B: 'actualgenerators:refractory_bricks',
    H: 'modern_industrialization:basic_machine_hull',
    S: '#c:ingots/steel',
  })

  // 2. The Copper Heating Coil (the mod's Electric Blast Furnace): a Cupronickel Coil, the
  //    coil of the pack's own Electric Blast Furnace, where the bottom copper ingot was.
  actualGeneratorsGate(event, 'copper_heating_coil', 2, ['CCC', 'CBC', 'CKC'], {
    B: 'actualgenerators:refractory_bricks',
    C: '#c:ingots/copper',
    K: 'modern_industrialization:cupronickel_coil',
  })

  // 2. The Geothermal Casing (the Geothermal Tap, the Surge Bank, the Photovore): an
  //    Advanced Machine Hull, the pack's Medium Voltage hull, where the lower coil was.
  actualGeneratorsGate(event, 'geothermal_casing', 1, ['PHP', 'CMC', 'PAP'], {
    A: 'modern_industrialization:advanced_machine_hull',
    C: 'actualgenerators:machine_casing',
    H: 'actualgenerators:copper_heating_coil',
    M: 'minecraft:magma_block',
    P: 'actualgenerators:polymer',
  })

  // 2. The Extreme Temperature Casing (the Annihilation Furnace, the Tesla Array): a Turbo
  //    Machine Hull, the pack's High Voltage hull, where the middle tungsten ingot was.
  actualGeneratorsGate(event, 'extreme_temperature_casing', 1, ['OTO', 'GUG', 'OTO'], {
    G: 'actualgenerators:geothermal_casing',
    O: '#c:obsidians',
    T: '#c:ingots/tungsten',
    U: 'modern_industrialization:turbo_machine_hull',
  })

  // 4. The three recipes of the mod that took silicon take the pack's Silicon Ingot,
  //    the rest as it was.
  actualGeneratorsGate(event, 'constantan_heating_coil', 1, ['KSK', 'SCS', 'KSK'], {
    C: 'actualgenerators:copper_heating_coil',
    K: '#c:ingots/constantan',
    S: 'modern_industrialization:silicon_ingot',
  })
  actualGeneratorsGate(event, 'distillation_tray', 2, ['KBK', 'SCS', 'KBK'], {
    B: 'minecraft:iron_bars',
    C: 'actualgenerators:machine_casing',
    K: '#c:ingots/constantan',
    S: 'modern_industrialization:silicon_ingot',
  })
  actualGeneratorsGate(event, 'reactor_glass', 2, ['SGS', 'GCG', 'SGS'], {
    C: 'actualgenerators:machine_casing',
    G: '#c:glass_blocks',
    S: 'modern_industrialization:silicon_ingot',
  })
})
