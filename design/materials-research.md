# Materials research: what the machines would need in reality

Symo, 2026-09-09: "we have to do some real world research on what minerals / materials our
machines would need irl which we then can speck down to minecraft stuff". This note is that
research. Section 1 answers the question that started it (how a polymer deck is made), section 2
walks every machine, section 3 is the material set that falls out of it, section 4 sketches where
the progression gates would sit, and section 5 is the calls that are Symo's before anything is
built. Rule from CLAUDE.md throughout: a material is registered only when a recipe needs it.

## 1. How a polymer is made

**Feedstock to pellet.** Every commodity plastic is a chain of small molecules (monomers) joined
into long ones. The monomer comes from one of three places:

- **Fossil**: crude oil is distilled into naphtha (or natural gas gives ethane); a *steam cracker*
  heats it to 800 to 900 °C with steam and no oxygen, which breaks it into ethylene, propylene and
  butadiene. This is where most of the world's plastic starts.
- **Bio-ethanol**: sugar cane is crushed, the juice fermented to ethanol, the ethanol dehydrated
  over an alumina catalyst at about 400 °C into ethylene. Braskem sells polyethylene made this way
  ("green PE"); chemically it is the same plastic as the fossil one.
- **Natural rubber**: latex tapped from rubber trees is already a polymer (polyisoprene); it is
  coagulated, then *vulcanised* by heating with sulphur, which cross-links the chains and turns a
  gum into a durable elastomer.

The monomer goes into a *polymerisation reactor* (pressure, heat, a catalyst such as
Ziegler-Natta or a metallocene) and comes out as a melt, which is extruded into strands and cut
into **pellets**. Pellets are how plastic is shipped and sold: a bag of small translucent grains.
The pellets are *compounded* (melted with additives: stabilisers, colour, fillers such as glass
fibre or carbon black, flame retardants) and then formed by **extrusion** (sheet, pipe, cable
jacket), **injection moulding** (parts) or **compression pressing** (thick sheets and panels).

**An insulating deck** in the real world is one of: an HDPE or polypropylene sheet, a
glass-reinforced polyester/epoxy panel (GRP, the stuff of boat hulls and substation walkways), or
a rubber mat (EPDM or nitrile, the mats laid in front of switchgear). Around a high-voltage coil
the same polymers do the other insulating jobs too: enamel on the winding wire, cross-linked
polyethylene (XLPE) on cables, and a polypropylene film as the dielectric of the capacitors.

**Specced down.** Vanilla has no oil, so the fossil route is out. Two routes stand:

- **Sugar cane route** (recommended): sugar cane, a farmable vanilla crop, is the feedstock;
  fermentation and dehydration are one machine step (the refiner of section 4) that turns cane or
  sugar into Polymer. Real, renewable, and a big farm scales the way the array's bill wants.
- **Rubber route**: a slime ball is the latex; vulcanising it with blaze powder (standing in for
  sulphur, which vanilla lacks) gives the elastomer. Also real, but a slime farm is a slime chunk
  away and slime reads as "rubber" rather than "plastic".

Both could feed the same item. Polymer is the item (Symo's name); the icon is a pressed sheet
(candidate C in `art/mockups/candidates/polymer.png`); the deck recipe is a ring of eight Polymer
round an empty centre for four Polymer Decking (Symo, 2026-09-09).

## 2. Machine by machine

| Machine | Real counterpart | What it is made of, and where that comes from | Minecraft mapping |
|---|---|---|---|
| Machine Frame, casings, hatches | Welded steel frame with bolted sheet panels | Structural steel: iron ore + coke + limestone in a blast furnace gives pig iron, which is blown with oxygen (BOF) or remelted in an electric arc furnace (EAF) to burn the carbon down to steel | **Steel** from a blast furnace machine: iron + coal or charcoal, calcite (vanilla, in geodes) as an optional flux |
| Hydrostatic Generator | Hydro turbine (Pelton or Francis runner) on a generator | Runner: stainless steel or bronze; generator: copper windings on a laminated silicon-steel core with permanent magnets or field coils; steel shaft and bearings | Copper (exists), steel, a magnet: **lodestone** is vanilla's magnet |
| Corrosion Cell | Galvanic cell (Daniell cell, Cu/Zn) | Two metals of different nobility in an electrolyte (brine or acid); the less noble one dissolves. The mod's cell eats copper, so copper is the anode and it wants a nobler cathode: silver, gold or a carbon (graphite) electrode | Copper (exists) + gold or a **charcoal electrode** + salt water. No zinc needed |
| Photovore | Photodiode array or light-dependent resistor | Silicon: quartz sand reduced with coal in an electric arc furnace at about 2,000 °C (metallurgical silicon), then purified and doped. LDRs use cadmium sulphide | **Silicon** from the same blast furnace (arc furnace stage): quartz + coal. Vanilla's daylight detector (quartz + glass) is the precedent |
| Impact Dynamo | Piezoelectric stack, or a rack, flywheel and generator | Quartz or PZT ceramic crystals for piezo; hardened steel, springs, copper for the mechanical version | Amethyst or quartz (both vanilla), steel, copper |
| Spawner Siphon | No real counterpart (a field clamp on a spawner) | Electromagnet: copper coil on an iron core, steel clamp | Copper, iron or steel, lodestone |
| Enchantment Combustor | No real counterpart; a furnace with heat recovery | Refractory lining (fireclay or alumina bricks), stainless heat exchanger, thermocouples (nickel alloys) | Bricks or nether bricks (vanilla), steel, copper |
| Geothermal Fissure Tap | Geothermal power plant | Wells with steel casing and cement; brine pumps; heat exchangers in titanium or stainless because the brine carries H2S and chlorides; an organic Rankine cycle turbine with a light hydrocarbon (isopentane) as working fluid; polymer or fibreglass brine piping. The brine itself carries silica, lithium, zinc and manganese: Salton Sea plants mine lithium from it | Steel (a lot), copper, **Polymer** (pipes, working fluid). The tap's byproduct becomes **thermal brine**, a hot mineral-laden raw output |
| Corium (the refiner's product) | No real counterpart as a fuel; real corium is a reactor meltdown melt of fuel, zirconium cladding, steel and concrete. The nearest real process is brine concentration: evaporating the brine leaves a mineral-rich residue and lithium salts | A **refiner** concentrates thermal brine: the heavy melt is Corium, lithium salts and silica come off as byproducts | Corium comes from the refiner, not straight from the tap (Symo, 2026-09-09); **lithium** is the byproduct that ties the tap to storage |
| Annihilation Furnace | Nearest real thing: a plasma arc furnace or plasma gasifier | Graphite electrodes, water-cooled copper, refractory lining, confinement coils | Obsidian (already in), copper coils, steel, a **graphite** electrode from coal |
| Tesla Array | Tesla coil, Wardenclyffe | Primary and secondary windings of copper (litz wire for the primary); insulation: enamel on the wire, polymer or PTFE spacers, mineral oil; capacitors: metal foil with a polypropylene film dielectric; a spark gap with tungsten or copper electrodes, or a solid-state switch (silicon IGBTs); a spun aluminium or copper toroid; copper ground rods in salted earth | Copper coils (exist), **Polymer** (decking, coil insulation, capacitor dielectric in the cages), **silicon** for a solid-state switch module, steel. Tungsten and aluminium have no vanilla source: the nether star already gates the controller |
| Resonance Crusher | Jaw or cone crusher with vibrating screens | Manganese-steel jaws, spring steel, an induction motor (copper, steel, magnets) | Steel, copper, lodestone |
| Surge Bank | Capacitor bank or supercapacitors | Aluminium foil electrodes, activated carbon, a polymer dielectric or separator, electrolyte; or a steel flywheel | **Polymer** (dielectric), copper or iron foil, charcoal (activated carbon), redstone |
| Crystal Charger, Flux Crystal | Battery and charger | Lithium-ion cells: lithium, cobalt or nickel, graphite anode, copper and aluminium foils, a polymer separator, electrolyte | Amethyst stays the crystal; **lithium** from the refiner for the charger and higher-capacity crystals, if lithium is wanted at all |
| Flux Coupler | Charging electronics | Silicon, copper, a polymer case | Silicon, copper, Polymer |
| Logic Ports, Energy Injector, Linking Tool, Config Card | Radio electronics | Printed circuit boards (FR4: glass-fibre cloth in epoxy, copper clad), silicon chips, gold-plated contacts, ferrite antennas | A **circuit board** from Polymer + glass + copper; silicon; gold (exists) |
| Machine tiers (iron, gold, diamond, netherite) | Grades of the same machine | As now | As now |

## 3. The material set this implies

Registered only when a recipe in the chain needs it; the ones in bold are new.

- **Steel**: iron + carbon in the blast furnace. Frames, casings, hatches, the crusher, the tap's
  plate. The one material nearly every recipe wants, which makes it the first gate.
- **Silicon**: quartz + coal in the blast furnace. Photovore, the array's switch modules, ports.
- **Polymer**: sugar cane (or slime + blaze powder) in the refiner. Decking, coil insulation,
  capacitor dielectric, circuit boards, the tap's piping.
- **Thermal brine** (fluid) and **Corium** (fluid, exists): the tap makes brine, the refiner makes
  Corium from it.
- **Lithium** (optional): the refiner's byproduct from brine. Storage and crystals. If crystals
  stay amethyst-only, lithium is not needed and should not be registered.
- **Graphite** or a charcoal electrode: from coal. Electrodes for the corrosion cell and the
  annihilation furnace. Could stay plain charcoal and register nothing.
- Copper, iron, gold, redstone, quartz, amethyst, calcite, lodestone, obsidian, glass, bricks:
  vanilla, already in or free to use.
- Not worth a material: zinc (a charcoal electrode does the cell's job), chromium and titanium
  (steel stands in), tungsten and aluminium (no vanilla source; the nether star already gates the
  array). Nickel, lead and silver from the README's early list stay unregistered until a recipe
  asks for them.

## 4. Where the gates would fall (a sketch for the scope-out, nothing decided)

Symo's target is a playthrough the length of Mekanism's: tens of hours, four or five gates, each
one a machine, a farm and a bulk bill, and no tier reachable on farmed vanilla alone.

1. **Bootstrap**: the **Blast Furnace** is the one machine made from vanilla (bricks, iron, a
   furnace). It makes steel, and the Machine Frame asks for steel, so every other machine is
   behind it. That is Mekanism's shape too: the metallurgic infuser makes the steel the casings
   want.
2. **Steel tier**: frames, the early generators, the crusher, casings and hatches.
3. **Silicon and Polymer**: the **Refiner** (Polymer from sugar cane) and the blast furnace's
   silicon unlock the photovore, the logic ports and injector, the charger, the tap (Polymer
   piping), the surge bank.
4. **Brine**: the tap's brine into the refiner gives Corium (the annihilation furnace's heat) and
   lithium (storage), so the late generators sit behind a running tap.
5. **The array**: decking from Polymer, coils insulated with Polymer, cages carrying a silicon
   switch module, the controller keeping its nether star and dragon's breath. The "byproduct of
   another machine" gate is then the switch module or the lithium, both from machines a player
   has to build and run first.

## 5. Symo's calls

1. **Polymer route**: (a) sugar cane through the refiner, (b) slime + blaze powder, (c) both into
   the same item. Recommend (a).
2. **One refiner or two machines**: one Refiner with recipe types (brine to Corium and lithium,
   cane to Polymer), like the crusher's datapack recipe type, or a separate cracker for Polymer.
   Recommend one.
3. **Blast furnace as a multiblock** (structure size replaces tiers: a bigger box smelts faster
   and unlocks silicon) or a single block. Recommend multiblock, the framework is there.
4. **Lithium**: register it (storage tier, crystals) or leave crystals amethyst-only.
5. **Steel on the Machine Frame**, making the blast furnace the first machine: yes or no.
6. **The array's machine-made gate**: the silicon switch module in the cages, lithium, Polymer
   alone, or something else.
