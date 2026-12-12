# Ores and materials

Item 2 of the first release (`design/release-0.1.md`). Every ore has to be in the mod before
the pack world is created: an ore added later is only in chunks nobody has visited yet.

## What Symo was shown and what he said (2026-12-08)

The proposal, as sent:

| Ore | Found like | Drops | Becomes |
|---|---|---|---|
| Lead | iron (common, mid depth) | raw lead | furnace |
| Nickel | gold (rarer, deep) | raw nickel | furnace |
| Silver | gold (rarer, deep) | raw silver | furnace |
| Rock salt | coal, near the surface | salt directly, fortune works | nothing needed |
| Wolframite | diamond (rare, very deep) | raw wolframite | Electric Blast Furnace only |
| Bauxite | copper (common, shallow) | raw bauxite | Electric Blast Furnace only |

"Items per metal: raw, dust and ingot only; no nuggets or storage blocks until a recipe asks."
"Tags and worldgen: everything sits under `c:` tags so the pack's own lead or nickel counts
too. Our worldgen is on by default and can be turned off by datapack." Names offered: Lead Ore,
Nickel Ore, Silver Ore, Wolframite Ore, Bauxite Ore, Tungsten, Aluminium; for the salt "Rock
Salt", "Halite" or "Salt Ore".

His answer: **"2 go however we should have block form of the Ores, rock salt"**.

Read as: the proposal stands; there ARE storage blocks; the salt is named Rock Salt. "Block
form of the Ores" is taken as a block of nine for every raw ore and for every metal, and a
block of salt. If he meant something else by it, that is one line to change.

## What is registered

| | Ore blocks | Raw | Block of raw | Dust | Ingot | Block |
|---|---|---|---|---|---|---|
| Lead | Lead Ore, Deepslate Lead Ore | Raw Lead | Block of Raw Lead | Lead Dust | Lead Ingot | Block of Lead |
| Nickel | Nickel Ore, Deepslate Nickel Ore | Raw Nickel | Block of Raw Nickel | Nickel Dust | Nickel Ingot | Block of Nickel |
| Silver | Silver Ore, Deepslate Silver Ore | Raw Silver | Block of Raw Silver | Silver Dust | Silver Ingot | Block of Silver |
| Wolframite | Wolframite Ore, Deepslate Wolframite Ore | Raw Wolframite | Block of Raw Wolframite | with the EBF | Tungsten, with the EBF | with the EBF |
| Bauxite | Bauxite Ore, Deepslate Bauxite Ore | Raw Bauxite | Block of Raw Bauxite | with the EBF | Aluminium, with the EBF | with the EBF |
| Rock salt | Rock Salt (the rock itself) | Salt (the item it drops) | | | | Block of Salt |

Ids are the names in lower case with underscores (`deepslate_lead_ore`, `raw_lead_block`,
`rock_salt`, `salt`, `salt_block`). They are frozen from the day the pack world exists.

Wolframite and bauxite stopped at the raw lump and its block until 2026-12-09. Their worldgen
had to be in before the pack world; what they become is the Electric Blast Furnace's, and
tungsten and aluminium were registered with it (dust, ingot and block each, the ingot from
the furnace only; `design/electric-blast-furnace.md`).

## Where each is found

Each mirrors the vanilla ore it was said to be "found like": same vein size, same veins a
chunk, same heights. All numbers are worldgen JSON (`data/actualgenerators/worldgen/`), so a
datapack moves any of them.

| Ore | Vein | Veins a chunk | Height | Mirrors | Pickaxe |
|---|---|---|---|---|---|
| Lead | 9 | 10 | -24 to 56, most at 16 | iron's middle band | stone |
| Nickel | 9, half skipped where they touch air | 4 | -64 to 32, most at -16 | gold | iron |
| Silver | 9, half skipped where they touch air | 4 | -64 to 32, most at -16 | gold | iron |
| Wolframite | 4, half skipped where they touch air | 7 | bottom of the world, thinning upward to 16 | diamond | iron |
| Wolframite, buried | 8, never touching air | 4 | the same | diamond's buried vein | iron |
| Bauxite | 10 | 16 | -16 to 112, most at 48 | copper | stone |
| Rock salt | 17 | 6 | 0 to 192, most at 96 | coal's lower band at a third of its count | any pickaxe |

Lead has iron's middle band only, not its mountain band or its small veins, so it is rarer
than iron. Rock salt is its own rock: it replaces stone only and has no deepslate form (its
band ends where deepslate begins). Ores are in every biome tagged `minecraft:is_overworld`
and nowhere else.

**Turning one off**: each ore is one biome modifier,
`data/actualgenerators/neoforge/biome_modifier/<lead_ore|nickel_ore|silver_ore|wolframite_ore|bauxite_ore|rock_salt>.json`.
A datapack that puts `{"type": "neoforge:none"}` at that path removes that ore from the world.
The blocks and items stay, so recipes that ask for `c:ingots/lead` take another mod's lead.

## What they drop and become

- An ore drops its raw lump, more with Fortune, itself with Silk Touch; the pickaxe is in the
  table above and a lesser one gets nothing. Rock Salt drops one Salt (Fortune works) and a
  little experience, like coal.
- Lead, nickel and silver: raw, ore or dust into an ingot in a furnace or a blast furnace;
  ore or raw into two dust in the Resonance Crusher; raw or ingot into one dust with the
  Hammer. The same shape iron, copper and gold already have.
- Rock Salt (the block, taken with Silk Touch) crushes into two Salt.
- Nine make a block and a block gives nine back, for every raw lump, every ingot and salt.
- Nothing of ours smelts raw wolframite or raw bauxite.
- The Crude Blast Furnace still makes steel and nothing else.

## Tags

Everything is under the common tags, so another mod's lead is lead: `c:ores/<lead, nickel,
silver, tungsten, aluminum, salt>`, `c:ores_in_ground/stone` and `/deepslate`,
`c:ore_rates/singular`, `c:raw_materials/<...>`, `c:dusts/<lead, nickel, silver, salt>`,
`c:ingots/<lead, nickel, silver>`, `c:storage_blocks/<...>` and `/raw_<...>`. Wolframite is
under `tungsten` and bauxite under `aluminum` (the tags' spelling; the game says Aluminium).

What follows from that in a pack: a mod that smelts `c:raw_materials/aluminum` in a furnace
smelts our bauxite too, so "Electric Blast Furnace only" holds for this mod standing alone.
And where another mod has the same nine-ingots-to-a-block recipe, which block comes out is
the pack's to settle (All the Mods packs unify with Almost Unified).

## The look

Mockups, like every texture in the mod (`art/mockups/generate_ore_textures.py`, palette ramps
Lead, Nickel, Silver and four new ones: Wolframite, Bauxite, Salt, Steel). His finals replace
them. What he said about them, in order, all on 2026-12-08:

- "the ingots dont look like ingots and the ores also look kinda weird" (the first sheet: a
  grain shape per mineral, and ingots as the steel ingot's flat slab).
- "bro the ingots have to be actual minecraft style ingots???, the ores are fine"
- "nono touch it" (a slanted bar drawn by hand, with the steel ingot, his pick C of September,
  left as it was and said so. Read as: steel too).
- "1 question basically every mod just picks iron and changes its color, why dont we do that?"
  There was no reason: the rule is against copying another MOD's art, and the game's own gold
  and copper ingots are its iron ingot in other colours.
- "ALL" (shown the ingots done that way beside the drawn ones, and the raw lumps and both kinds
  of block done that way as an offer).

So:

- **The ingot, the raw lump, the block and the raw block of every metal are the game's iron
  ingot, raw iron, iron block and raw iron block in our colours** (`METAL_PICK = "recolour"`).
  The script reads the four out of the dev environment's jar and puts each shade where it
  falls on the metal's ramp; the check is that every colour lies on that ramp. The steel
  ingot is one of them. What was drawn by hand first is `METAL_PICK = "drawn"`.
- An ore block is two layers: the game's own stone (or deepslate) texture underneath, by
  reference, and a grain texture of ours on top. A resource pack that changes stone changes
  our ores with it, and the final art is only the grains, once per ore for both rocks.
- The grains are nuggets, the game's own way of drawing an ore: lumps wider than tall, bright
  along the top, a few specks between (`ORE_PICK = "nuggets"`). The first sheet's grain shapes
  are `ORE_PICK = "shapes"`. He called "the ores" fine after the nuggets were drawn; which of
  the two sheets he had in front of him then was not asked.
- The dusts, the Salt, Rock Salt and the Block of Salt are drawn by hand: the game has no
  dust and no salt to recolour.

Cost: an ore block draws twelve quads where a plain block draws six, in the cutout layer.
Nothing about an ore ticks.

## Calls made without asking (his to overturn)

1. "Block form" means storage blocks, raw and metal, and a Block of Salt.
2. Deepslate forms for the five metals, none for Rock Salt.
3. The pickaxe each asks for (stone for lead and bauxite, iron for nickel, silver and
   wolframite, any for Rock Salt). Wolframite's is no longer a call made alone. Symo,
   2026-12-08: "wolframite should be diamond no? or is that not realistic?" The answer he
   got: not realistic (the mineral is soft, about 4 to 4.5 on Mohs' scale; it is the metal
   and its carbide that are hard), but diamond would fit the game, a late ore behind a late
   pickaxe, and was the recommendation. His pick: "1 iron". Wolframite keeps the iron
   pickaxe.
4. The distribution table above, mirrored from vanilla; Rock Salt at a third of coal.
5. Rock Salt drops Salt directly. That is the proposal he answered; it replaces "hammered or
   crushed" of 2026-09-09 (`design/progression.md`, section 6.5). The Crusher still doubles it.
6. The ore blocks' two-layer look.
7. Wolframite and bauxite end at the raw lump until the EBF exists.
8. The item is "Salt", the rock is "Rock Salt", nine are a "Block of Salt"; storage blocks are
   named the vanilla way ("Block of Raw Lead", "Block of Lead").
9. No recipe of an existing machine asks for the new materials yet. Re-gating is item 3 of the
   release (the Corrosion Cell's salt, the Surge Bank's lead plates), one design note each.

10. Wolframite is tagged `tungsten` and bauxite `aluminum` (see Tags): the ore is named for
    the mineral, the tag for the metal another mod makes of it.
11. Nine make a block out of anything under the TAG (another mod's lead ingots too) and give
    OUR block; our block gives nine of OURS back.
12. "Everything registered can be made" is checked as a walk from what a survival player can
    get (`CraftingTests.everythingTheModAddsCanBeMade`): the ores in the ground, their drops,
    then every recipe whose ingredients are had. The Corium bucket is handed out and Polymer
    Decking is exempt, as before.

## In Infinity Legacy II

Almost Unified there (`knowledge/pack-compat-run.md`, "Almost Unified in Infinity Legacy
II") makes AllTheOres' metals and MI's tungsten the dominant ones and takes our five metal
veins out of new chunks; Rock Salt stays. Asked whether to put `actualgenerators` first in
his world's config, Symo, 2026-12-12: "Pack as shipped". Then: "ahh fuck true how will i get
the stuff for the items, hmm". The answer, read from the pack's files: AllTheOres lays lead,
nickel, silver and aluminium, MI lays tungsten in the overworld and the mining dimension
lays Allthemodium's, and every recipe of ours takes the `c:` tag, so all of it feeds our
machines. Only our metal ore blocks never exist there.

## What can go wrong for a player

- Chunks generated before the mod was added have no ores of ours. There is no retrogen.
- An ore turned off by datapack after the world was made stays where it already generated.
