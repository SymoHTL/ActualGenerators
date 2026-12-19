# Re-gating: which recipes ask for the plants' and the furnace's products

Call 10 of `design/refinery-and-reactor.md`. The plan it follows is `design/progression.md`
sections 2 (the gates), 4 (materials) and 5 (tiers and hatch grades). Recipes are not save data,
so they can still change after the pack world's first day.

## 1. What no recipe takes today (2026-12-11)

Circuit Board, Lithium Carbonate, salt (only its block), tungsten, aluminium, lead and silver.
Silicon goes into the constantan coil only, nickel into constantan only, Polymer into the decking
only.

## 2. The calls, with my picks (sent 2026-12-11)

1. **The network**: (a) one Circuit Board in the Energy Injector and one in the Linking Tool,
   pads unchanged (pick: the network costs the Reactor once, two boards, about ten sugar and a few
   buckets carried by hand; never 300 boards) / (b) also pads, one board makes four / (c) none.
2. **Config Card**: paper and redstone as now (pick: CLAUDE.md calls it the cheap early-game card)
   / a Circuit Board and an ender pearl (progression section 4).
3. **Flux Coupler**: a Circuit Board in place of the bottom iron (pick) / unchanged.
4. **Photovore**: two silicon in place of the two glass (pick) / unchanged.
5. **Surge Bank**: lead blocks in place of the copper blocks, Polymer in the four corners (pick) /
   lead blocks only / unchanged.
6. **Geothermal Tap**: Polymer in place of the two copper (pick) / unchanged.
7. **Tier upgrades**: one of the tier below, four of the metal and ONE gate item, gold Polymer,
   diamond a Circuit Board, netherite a tungsten ingot (pick) / two of the tier below as section 5
   wrote it (a netherite upgrade is then 8 to 16 frames) / unchanged. Ultimate stays netherite and
   a nether star.
8. **Hatch grades**: energy hatches one Lithium Carbonate a grade from gold up, fluid hatches one
   Polymer a grade from gold up, item hatches unchanged (pick) / the gate items of 7 on every hatch
   / unchanged. One Lithium Carbonate is 4,000 mB of brine: about 5 minutes of the largest tap
   (67,500 FE/t), 45 of a 5x5 (7,500 FE/t).
9. **Tesla Array**: a tungsten block in place of the lightning rod on the controller, and the
   cages (the top loads) from aluminium ingots in place of iron bars, eight ingots and an amethyst
   making eight, so 5 to 215 aluminium an array (pick) / the tungsten block only / unchanged.
10. **Silver**: the Link Range Upgrade takes silver in place of gold (pick) / silver stays unused,
    for other mods.

## 3. Symo's answers (2026-12-11, verbatim)

"R1 b, how long do you think until players get to that point? , R2 stays, R3 your pick, R4 your
pick, R5 your pick, R6 your pick, R7 your pick, R8 your pick, R9 your pick, R10your pick"

So: 1 b (the Energy Injector and the Linking Tool take a Circuit Board each, and pads take one
board for four), the Config Card stays paper and redstone, 3 to 10 as picked above. The
defaults below stand (he did not object to them).

**1 b undone on 2026-12-15** in his balance review: the board is the Chemical Reactor's, a tier 3
machine, and "now i think we have to tweak the pad recepie since it basically needs a tier 3 power
consuming machine". His pick, "Whole network, no board": the pads, the injector and the tool take a
copper ingot where the board was. The board stays in the diamond tier upgrade and the Flux
Coupler. `design/energy-tiers.md`.

## 4. Defaults (taken unless Symo says otherwise)

- The Corrosion Cell as his call 5 has it (`progression.md` section 6): gold on top as the cathode,
  copper beside the frame, salt below in place of today's glass.
- Nothing new is registered: no switch module, no crystal tiers, no Steam Turbine in 0.1.
- The Annihilation Furnace, the four upgrades, the Crystal Charger, the filter, the wrench, the
  probe and the early generators keep their recipes.
- A new gate, `CraftingTests.everyMaterialOfOursIsUsed`: a material of ours that no recipe takes
  is red. Red today for the seven in section 1.
- The guide's recipe blocks and JEI follow from the recipes; the progression page says which
  plant opens what.
