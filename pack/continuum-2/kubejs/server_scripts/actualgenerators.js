// priority: 0
//
// Actual Generators in FTB Continuum 2 1.2.0.
// Copy this file to <server or instance>/kubejs/server_scripts/actualgenerators.js
// (RUN_GUIDE.md beside it says where and how to check it took).
//
// Server scripts are read by the SERVER only (in single player: by your own instance).
// A player who joins needs the mod's jar, not this file.
// After a change: /reload in game (operator), or restart the server.

// ---------------------------------------------------------------------------------------
// 1. The Annihilation Furnace burns no obsidian.
//
// The furnace turns away every block in the block tag actualgenerators:annihilation_refused,
// whatever its hardness. In this pack a Lava Factory makes a lava block for 150,000 FE, a
// cooler makes two obsidian of it, and the furnace paid 500,000 FE an obsidian: power out of
// nothing. Chipped's obsidian variants are cut from obsidian one for one, so they are refused
// with it.
//
// To refuse another block: add its id (or '#namespace:tag') to the list.
// To burn obsidian again: delete the lines of the list you do not want.
// Every id in the list must exist: one unknown id and the game drops the WHOLE tag
// (it says so in logs/latest.log: "Couldn't load tag actualgenerators:annihilation_refused").
// ---------------------------------------------------------------------------------------
const annihilationFurnaceRefuses = [
  'minecraft:obsidian',
  'minecraft:crying_obsidian',
  '#chipped:obsidian',
  '#chipped:crying_obsidian',
]

ServerEvents.tags('block', (event) => {
  event.add('actualgenerators:annihilation_refused', annihilationFurnaceRefuses)
})

// ---------------------------------------------------------------------------------------
// 2. No Unbound Link Card.
//
// With the card in its Energy Injector a Logic Pad network reaches every dimension, so it
// would carry items, fluids and energy from one era into another, past the Time Vault and
// past every gate the pack puts on AE2, Mekanism and the rest. Without the card a network
// stays in the dimension of its centre (Link Range Upgrades still widen it there).
//
// The recipe is removed and the card hidden from the recipe viewer. A card that already
// exists in a world still works; this removes the way to make one.
// ---------------------------------------------------------------------------------------
ServerEvents.recipes((event) => {
  event.remove({ output: 'actualgenerators:unbound_link_card' })
})

ServerEvents.tags('item', (event) => {
  event.add('c:hidden_from_recipe_viewers', 'actualgenerators:unbound_link_card')
})
