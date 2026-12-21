// priority: 0
//
// Actual Generators in FTB Continuum 2 1.2.0: the era of every item of the mod, and three
// recipes changed so that an item's recipe agrees with its era.
// Copy this file to <server or instance>/kubejs/server_scripts/actualgenerators_eras.js,
// beside actualgenerators.js (RUN_GUIDE.md says where and how to check it took).
// It is a file of its own on purpose: a mistake made here cannot stop the other script.
//
// The pack reads an item's era from three item tags: ftb:era/prehistoric, ftb:era/modern and
// ftb:era/future. An item in none of them counts as Future. The tag stops nobody from making
// or using an item. What the pack does with it: an AE2 or Refined Storage network and the
// Time Vault refuse an item in an era earlier than the item's own.
// In game, with an item in your hand: /continuum2 era

// ---------------------------------------------------------------------------------------
// 1. Which era every item is of.
//
// Every item of the mod stands in exactly ONE of the three lists.
// To move an item: cut its line out of one list and paste it into another, then /reload.
//
// Prehistoric: what the first age can make and use. The Crude Blast Furnace and its steel,
// the first hatches, the Resonance Crusher, the Hydrostatic Generator, the tools, the dusts,
// and the upgrades those machines take.
// Modern: everything else. Its recipe needs a Modern material (lead, nickel, silver, salt,
// quartz, polymer ...), or it does nothing useful before (the Electric Blast Furnace, the
// Crystal Charger, the larger hatches), or it is logistics, which the pack opens in the
// Modern era (Logic Pads and everything that goes with them, the Spawner Siphon).
// Future: the Tesla Array, and the Unbound Link Card (which has no recipe in this pack).
// ---------------------------------------------------------------------------------------
const actualGeneratorsPrehistoric = [
  'actualgenerators:calcite_blend',
  'actualgenerators:calcite_dust',
  'actualgenerators:coal_dust',
  'actualgenerators:copper_dust',
  'actualgenerators:crude_blast_furnace',
  'actualgenerators:energy_upgrade',
  'actualgenerators:gold_dust',
  'actualgenerators:hammer',
  'actualgenerators:hydrostatic_generator',
  'actualgenerators:iron_dust',
  'actualgenerators:iron_item_input_hatch',
  'actualgenerators:iron_item_output_hatch',
  'actualgenerators:iron_tier_upgrade',
  'actualgenerators:item_input_hatch',
  'actualgenerators:item_output_hatch',
  'actualgenerators:machine_casing',
  'actualgenerators:magnet',
  'actualgenerators:overclock_upgrade',
  'actualgenerators:refractory_bricks',
  'actualgenerators:resonance_crusher',
  'actualgenerators:speed_upgrade',
  'actualgenerators:stack_upgrade',
  'actualgenerators:steel_ingot',
  'actualgenerators:wrench',
]

const actualGeneratorsModern = [
  'actualgenerators:aluminum_block',
  'actualgenerators:aluminum_dust',
  'actualgenerators:aluminum_ingot',
  'actualgenerators:annihilation_furnace',
  'actualgenerators:bauxite_ore',
  'actualgenerators:capacitance_cage',
  'actualgenerators:chemical_reactor',
  'actualgenerators:circuit_board',
  'actualgenerators:config_card',
  'actualgenerators:constantan_heating_coil',
  'actualgenerators:constantan_ingot',
  'actualgenerators:copper_heating_coil',
  'actualgenerators:corium_bucket',
  'actualgenerators:corrosion_cell',
  'actualgenerators:crystal_charger',
  'actualgenerators:deepslate_bauxite_ore',
  'actualgenerators:deepslate_lead_ore',
  'actualgenerators:deepslate_nickel_ore',
  'actualgenerators:deepslate_silver_ore',
  'actualgenerators:deepslate_wolframite_ore',
  'actualgenerators:diamond_energy_input_hatch',
  'actualgenerators:diamond_energy_output_hatch',
  'actualgenerators:diamond_fluid_input_hatch',
  'actualgenerators:diamond_fluid_output_hatch',
  'actualgenerators:diamond_item_input_hatch',
  'actualgenerators:diamond_item_output_hatch',
  'actualgenerators:diamond_tier_upgrade',
  'actualgenerators:distillation_tray',
  'actualgenerators:electric_blast_furnace',
  'actualgenerators:enchantment_combustor',
  'actualgenerators:energy_injector',
  'actualgenerators:energy_input_hatch',
  'actualgenerators:energy_output_hatch',
  'actualgenerators:ethanol_bucket',
  'actualgenerators:ethylene_bucket',
  'actualgenerators:extreme_temperature_casing',
  'actualgenerators:filter',
  'actualgenerators:fluid_input_hatch',
  'actualgenerators:fluid_output_hatch',
  'actualgenerators:flux_coupler',
  'actualgenerators:geothermal_casing',
  'actualgenerators:geothermal_tap',
  'actualgenerators:gold_energy_input_hatch',
  'actualgenerators:gold_energy_output_hatch',
  'actualgenerators:gold_fluid_input_hatch',
  'actualgenerators:gold_fluid_output_hatch',
  'actualgenerators:gold_item_input_hatch',
  'actualgenerators:gold_item_output_hatch',
  'actualgenerators:gold_tier_upgrade',
  'actualgenerators:impact_dynamo',
  'actualgenerators:iron_energy_input_hatch',
  'actualgenerators:iron_energy_output_hatch',
  'actualgenerators:iron_fluid_input_hatch',
  'actualgenerators:iron_fluid_output_hatch',
  'actualgenerators:lead_block',
  'actualgenerators:lead_dust',
  'actualgenerators:lead_flux_crystal',
  'actualgenerators:lead_ingot',
  'actualgenerators:lead_ore',
  'actualgenerators:link_range_upgrade',
  'actualgenerators:linking_tool',
  'actualgenerators:lithium_carbonate',
  'actualgenerators:lithium_flux_crystal',
  'actualgenerators:logic_pad',
  'actualgenerators:netherite_energy_input_hatch',
  'actualgenerators:netherite_energy_output_hatch',
  'actualgenerators:netherite_fluid_input_hatch',
  'actualgenerators:netherite_fluid_output_hatch',
  'actualgenerators:netherite_item_input_hatch',
  'actualgenerators:netherite_item_output_hatch',
  'actualgenerators:netherite_tier_upgrade',
  'actualgenerators:nickel_block',
  'actualgenerators:nickel_dust',
  'actualgenerators:nickel_flux_crystal',
  'actualgenerators:nickel_ingot',
  'actualgenerators:nickel_ore',
  'actualgenerators:photovore',
  'actualgenerators:polymer',
  'actualgenerators:polymer_decking',
  'actualgenerators:raw_bauxite',
  'actualgenerators:raw_bauxite_block',
  'actualgenerators:raw_lead',
  'actualgenerators:raw_lead_block',
  'actualgenerators:raw_nickel',
  'actualgenerators:raw_nickel_block',
  'actualgenerators:raw_silver',
  'actualgenerators:raw_silver_block',
  'actualgenerators:raw_wolframite',
  'actualgenerators:raw_wolframite_block',
  'actualgenerators:reactor_glass',
  'actualgenerators:redstone_hatch',
  'actualgenerators:refinery',
  'actualgenerators:rock_salt',
  'actualgenerators:salt',
  'actualgenerators:salt_block',
  'actualgenerators:silicon',
  'actualgenerators:silver_block',
  'actualgenerators:silver_dust',
  'actualgenerators:silver_ingot',
  'actualgenerators:silver_ore',
  'actualgenerators:spawner_siphon',
  'actualgenerators:surge_bank',
  'actualgenerators:tesla_coil',
  'actualgenerators:thermal_brine_bucket',
  'actualgenerators:thermal_probe',
  'actualgenerators:thermal_sludge_bucket',
  'actualgenerators:tungsten_block',
  'actualgenerators:tungsten_dust',
  'actualgenerators:tungsten_ingot',
  'actualgenerators:ultimate_energy_input_hatch',
  'actualgenerators:ultimate_energy_output_hatch',
  'actualgenerators:ultimate_fluid_input_hatch',
  'actualgenerators:ultimate_fluid_output_hatch',
  'actualgenerators:ultimate_item_input_hatch',
  'actualgenerators:ultimate_item_output_hatch',
  'actualgenerators:ultimate_tier_upgrade',
  'actualgenerators:wolframite_ore',
]

const actualGeneratorsFuture = [
  'actualgenerators:tesla_array',
  'actualgenerators:unbound_link_card',
]

ServerEvents.tags('item', (event) => {
  // One unknown id in a tag and the game drops the WHOLE tag, and here that would be the
  // pack's own era tag with its thousands of items. So an id the game does not know (an
  // older jar of the mod, a typing mistake) is left out and named in logs/kubejs/server.log.
  const known = (ids) => ids.filter((id) => {
    if (Item.exists(id)) {
      return true
    }
    console.warn('actualgenerators_eras.js: no such item, left out of its era: ' + id)
    return false
  })
  event.add('ftb:era/prehistoric', known(actualGeneratorsPrehistoric))
  event.add('ftb:era/modern', known(actualGeneratorsModern))
  event.add('ftb:era/future', known(actualGeneratorsFuture))
})

// ---------------------------------------------------------------------------------------
// 2. Three recipes, so that what an item is made of is of the item's era.
//
// Each is the mod's own recipe with one ingredient changed or added. To have the mod's
// recipe back, delete that block (from "if" to its closing brace).
// ---------------------------------------------------------------------------------------
ServerEvents.recipes((event) => {
  // The Logic Pad (Modern): an Eye of Ender (Modern) where the Ender Pearl (Prehistoric) was.
  if (Item.exists('actualgenerators:logic_pad')) {
    event.remove({ id: 'actualgenerators:logic_pad' })
    event
      .shaped(Item.of('actualgenerators:logic_pad', 4), [' A ', 'IEI', 'BRB'], {
        A: '#c:gems/amethyst',
        B: '#c:ingots/copper',
        E: 'minecraft:ender_eye',
        I: '#c:ingots/iron',
        R: '#c:dusts/redstone',
      })
      .id('actualgenerators:continuum2/logic_pad')
  }

  // The Spawner Siphon (Modern, like every spawner machine of the pack): a Blaze Rod
  // (Modern) in each top corner, the rest as it was.
  if (Item.exists('actualgenerators:spawner_siphon')) {
    event.remove({ id: 'actualgenerators:spawner_siphon' })
    event
      .shaped('actualgenerators:spawner_siphon', ['BHB', 'SFS', 'PMP'], {
        B: 'minecraft:blaze_rod',
        F: 'actualgenerators:machine_casing',
        H: 'minecraft:hopper',
        M: 'actualgenerators:magnet',
        P: '#c:ender_pearls',
        S: '#c:ingots/steel',
      })
      .id('actualgenerators:continuum2/spawner_siphon')
  }

  // The Tesla Array's controller (Future): one Draconium Ingot (Future) in the top right
  // corner, the rest as it was. Left alone where Draconic Evolution is not installed.
  if (Item.exists('actualgenerators:tesla_array') && Item.exists('draconicevolution:draconium_ingot')) {
    event.remove({ id: 'actualgenerators:tesla_array' })
    event
      .shaped('actualgenerators:tesla_array', [' RI', 'NFD', 'CCC'], {
        C: 'actualgenerators:tesla_coil',
        D: 'minecraft:dragon_breath',
        F: 'actualgenerators:machine_casing',
        I: 'draconicevolution:draconium_ingot',
        N: 'minecraft:nether_star',
        R: '#c:storage_blocks/tungsten',
      })
      .id('actualgenerators:continuum2/tesla_array')
  }
})
