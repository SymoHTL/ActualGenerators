---
navigation:
  title: Stores
  icon: actualgenerators:depot
  position: 72
item_ids:
  - actualgenerators:flux_vault
  - actualgenerators:flux_rack
  - actualgenerators:stratum_tank
  - actualgenerators:depot
  - actualgenerators:crate
  - actualgenerators:flux_glass
---

# Stores

Three multiblocks that keep things and do nothing else: the **Flux Vault** keeps FE, the
**Stratum Tank** fluids and the **Depot** items. None of them needs power, takes an upgrade or
loses anything over time.

## The shape they share

A cube three, five, seven or nine blocks wide. The floor and the crown are casing, the walls
between them are **Flux Glass** or the same casing, mixed as you like. The controller sits in the
floor, in the middle of the front.

| Width | Casing | Walls | Inside |
|---|---|---|---|
| 3 | 17 | 8 | 1 |
| 5 | 49 | 48 | 27 |
| 7 | 97 | 120 | 125 |
| 9 | 161 | 224 | 343 |

**Hatches go in the floor and the crown only**, and each stands in for one casing. The Build tab
lays the walls out of the Flux Glass you carry and goes on with casing when the glass runs out; Flux
Racks and Crates you carry go inside in the same go, and the Build button says how many. For more of them in
a store that stands, take a block out of the wall, set them down inside and close it again.

<RecipeFor id="actualgenerators:flux_glass" />

### Doors

- A hatch of a store holds nothing itself: what goes in at one is in the store, and whatever the
  store holds can leave at any other, at any height.
- An item or a fluid hatch has a slot for a [Filter](filters.md). In an input hatch the Filter says what
  may come in, in an output hatch what may leave. The slot is there on the hatches of every
  multiblock, so two output hatches can sort what a Refinery makes.
- Nothing slows a door down: a plain hatch moves as much as an ultimate one, as fast as the block beside it
  takes or gives.
- The front of the controller is a door too, both ways, while the store stands: a pipe, a
  [Logic Pad](logic-pads.md) or an AE2 Storage Bus there reaches everything. No other controller has one.
- A **Redstone Hatch** tells how full the store is: on Energy for a vault, on Items for a tank or a
  Depot.
- The tab on the side of the window opens the store's [statistics](injector-and-tool.md): what
  went in and out over the last minute, ten minutes, hour or ten hours, by item or fluid, and how much was in it.

What a tank holds leaves on the controller's item and is there again when you put it down. A tank or a Depot
made smaller than what is in it keeps it all and takes nothing more until there is room.

## Flux Vault

<GameScene zoom="3" interactive={true}>
  <ImportStructure src="structures/flux_vault.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

Its casing is Pressure Casing and inside it stand **Flux Racks**. A rack has four cells, and a
[Flux Crystal](energy-storage.md) goes into each: click a cell with a crystal to put it in and with
an empty hand to take it out, or craft a rack together with one to four crystals. Kinds may be mixed, each
cell shows its own. To make a vault better, swap the crystals and keep the racks.

A standing vault's window does the same for all its racks at once. Click a crystal there to take a stack of it, right
click for half of one, and hold Shift to send it to your inventory. Click with crystals on the cursor to put them in, and
the button beside them puts in all you carry.

A crystal in a standing vault holds ten times what it holds in your pocket, and **the whole vault
doubles with every 200 crystals in it**, which is every 50 full racks:

| Width | Racks | Together | Full of Lead crystals | Full of Darmstadtium crystals |
|---|---|---|---|---|
| 3 | 1 | ×1.01 | 81.1 MFE | 20.8 GFE |
| 5 | 27 | ×1.45 | 3.1 GFE | 804 GFE |
| 7 | 125 | ×5.66 | 56.6 GFE | 14.5 TFE |
| 9 | 343 | ×116 | 3.2 TFE | 816 TFE |

What is in a crystal when the vault forms goes over to the vault, and a crystal taken out of a standing
vault comes out empty. A vault never holds more than its crystals have room for:

- A crystal the charge needs stays where it is. Use some of the charge first.
- Break a rack and its crystals come out full. **What the crystals left inside have no room for is lost.**
- Break a wall and nothing is lost: close it and the vault has its charge back. A rack you carry off meanwhile costs as much as one
  out of a closed vault.
- Break the controller and every crystal in the racks is filled. The rest is lost, and it is most of a full vault.

<RecipeFor id="actualgenerators:flux_vault" />
<RecipeFor id="actualgenerators:flux_rack" />

## Stratum Tank

<GameScene zoom="3" interactive={true}>
  <ImportStructure src="structures/stratum_tank.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

Nothing goes inside but fluids, up to eight at once. They lie in layers behind the glass, the heaviest at the
bottom. Every block of room is worth 256 buckets, and **the whole tank doubles with every 50 blocks of room in it**:

| Width | Together | Holds |
|---|---|---|
| 3 | ×1 | 256 buckets |
| 5 | ×1.45 | 10,050 buckets |
| 7 | ×5.66 | 181,019 buckets |
| 9 | ×116 | 10,199,993 buckets |

A tank made smaller keeps all that is in it. It takes nothing in until there is room again.

The window lists the layers. Click one with a bucket or a tank to take that fluid, and click the gauge with
a full one to pour it in. A bucket works on a hatch too: an output hatch fills it, with the fluid its Filter
names or else the lowest layer, and an input hatch empties it.

<RecipeFor id="actualgenerators:stratum_tank" />

## Depot

<GameScene zoom="3" interactive={true}>
  <ImportStructure src="structures/depot.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

A Depot keeps its items in **Crates**, one kind of item to a Crate. A Crate holds 65,536 items on its own, and
**each of them holds twice as much with every 50 Crates in the Depot**. A kind that
fills its Crate goes on in the next empty one. An ingot, its block and its nuggets are one kind:
put blocks in and take nuggets out. Pipes, Logic Pads and AE2 see a metal once, as ingots, and an output
hatch gives ingots; put a Filter that names the blocks or the nuggets in the hatch, and it gives those. The
window shows all three. Where a mod packs nine
cobblestone into one block and back, that is one kind too, counted in cobblestone.

| Width | Crates | Together | Items |
|---|---|---|---|
| 3 | 1 | ×1 | 65,536 |
| 5 | 27 | ×1.45 | 2,572,776 |
| 7 | 125 | ×5.66 | 46,341,000 |
| 9 | 343 | ×116 | 2,611,197,946 |

Take a Crate out or open a wall and the Crates have less room, but nothing is lost: a Crate with more in it than it has
room for keeps all of it, gives it out, and takes nothing in until there is room again.

The window is a list with a search box; `@` and a mod's name finds everything of that mod. A click
takes a stack, a right click half of one, a shift click sends the stack to your inventory, and a
click with something in your hand puts it in. The items stay in the Crates when the Depot is taken down.

<RecipeFor id="actualgenerators:depot" />

## Crate

<BlockImage id="actualgenerators:crate" scale="4" />

On its own a Crate is a drawer: a click with items puts them in, an empty hand takes a stack out, and
an empty hand while sneaking reads how much is in it. A Crate with something in it goes into no other Crate. Pipes, hoppers and pads reach it from every side. Broken, it keeps what it holds. Inside a
standing Depot only the Depot's doors reach it.

<RecipeFor id="actualgenerators:crate" />
