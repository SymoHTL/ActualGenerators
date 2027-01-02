package dev.symo.actualgenerators.datagen;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.PadLook;
import dev.symo.actualgenerators.machine.multiblock.CoilPiece;
import dev.symo.actualgenerators.machine.multiblock.DrillPipeBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.ShellPattern;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModOres;
import dev.symo.actualgenerators.storage.CrateBlock;
import dev.symo.actualgenerators.world.ArcPylonBlock;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.symo.actualgenerators.hole.ContainmentBaseBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.CustomLoaderBuilder;
import net.neoforged.neoforge.client.model.generators.ModelBuilder;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

public class ModBlockStateProvider extends BlockStateProvider {
    /** The connected casing loader, {@code ConnectedCasingModel.ID}; a client class datagen does not load. */
    private static final ResourceLocation CONNECTED_CASING =
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "connected_casing");
    /*
     * Of a hundred formed blocks, how many wear the plain tile and then each detail tile in the
     * middle of their faces (ShellPattern.middleFor). The detail tiles and their sheet are
     * art/mockups/generate_shell_variants.py's, whose check() reads these shares back out of the
     * models.
     */
    /** The casing and the deck: bolts, a vent, a recessed panel, a pilot light. */
    private static final int[] CASING_SHARES = {55, 17, 12, 10, 6};
    /** The wall a hatch's own texture is rimmed as ({@code MultiblockCasingBlock.surface}). */
    private static final String HATCH_WALL = "machine_casing";
    /** The walls a hatch is let into besides {@link #HATCH_WALL}, each rimming it with its own plate and its own edge. */
    private static final String[] HATCH_JOINS = {"polymer_decking", "refractory_bricks", "extreme_temperature_casing", "pressure_casing",
            ContainmentBaseBlock.SURFACE};
    /** Cracked brick, scorched brick, band tensioner (the sight hole was sent back). */
    private static final int[] BRICK_SHARES = {60, 15, 15, 10};
    /** Clamp, lead, thermocouple; while the furnace works all of them glow, and these are not seen. */
    private static final int[] HEATING_COIL_SHARES = {70, 12, 10, 8};
    /** Terminals, clamp, gauge; while the fork swings none of them is seen. */
    private static final int[] MAGNET_COIL_SHARES = {64, 14, 12, 10};
    /** Standoff, arc burn, corona, clamp band: few, the tower is forty courses of one block. */
    private static final int[] TESLA_COIL_SHARES = {90, 3, 3, 1, 3};
    /** Vent slots, inspection hatch, brine pipe, salt crust. */
    private static final int[] PLATE_SHARES = {70, 10, 8, 7, 5};
    /** Gauge, handwheel, draw-off nozzle, thermometer: on the lowest tray course only. */
    private static final int[] TRAY_SHARES = {40, 15, 15, 15, 15};
    /** A double glint, graduations, a short glint, and rarely a sensor port. */
    private static final int[] GLASS_SHARES = {55, 18, 13, 12, 2};
    /** The Growth Chamber's drum: gauge, valve wheel, patched plate, pilot light. */
    private static final int[] DRUM_SHARES = {62, 12, 10, 10, 6};
    /** The derrick's lattice: a bolted gusset over the cross, a work lamp. Holes are what it is, so few. */
    private static final int[] LATTICE_SHARES = {80, 13, 7};
    /** The drill pipe: a painted ring, mud on it. */
    private static final int[] PIPE_SHARES = {74, 12, 14};
    /** How wide a side of the drill pipe is for one so far from the middle: eight of them, and the pipe's box is a side wide the other way. */
    private static final float EIGHTH = (float) Math.tan(Math.PI / 8);
    /** Out from the middle to the pipe's cut ends: the bore lies on the block's border, a hair in front of them. */
    private static final float CUT = 7.9F;
    /** The magnets' tanks: a cable port, a relief valve, frost. */
    private static final int[] TANK_SHARES = {66, 13, 9, 12};
    /** The detector's rack: crystals lit by a hit, a track through them, a readout board, a dead one. */
    private static final int[] RACK_SHARES = {52, 16, 14, 12, 6};
    /** Flux Glass: a double glint, a short one low in a corner. */
    private static final int[] PANE_SHARES = {78, 13, 9};
    private static final int[] NO_DETAILS = {};
    /** How far out in its block a pane of a force field lies, in pixels: a hair inside, or it fights with what stands beside the cell. */
    private static final float FIELD_OUT = 15.95F;
    private static final List<String> SEE_THROUGH = List.of("see_through");
    private static final List<String> LOWEST_COURSE_ONLY = List.of("lowest_course_only");
    /** The walls of {@link #HATCH_JOINS} whose floor and lid are another plate than their sides: {@code <name>_top_panel}. */
    private static final Set<String> WALLS_WITH_ENDS = Set.of("pressure_casing", ContainmentBaseBlock.SURFACE);


    public ModBlockStateProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, ActualGenerators.MODID, existingFileHelper);
    }

    @Override
    protected void registerStatesAndModels() {
        ModelFile corrosionCell = models().orientableWithBottom(
                "corrosion_cell",
                modLoc("block/corrosion_cell_side"),
                modLoc("block/corrosion_cell_front"),
                modLoc("block/corrosion_cell_bottom"),
                modLoc("block/corrosion_cell_top"));

        horizontalBlock(ModBlocks.CORROSION_CELL.get(), corrosionCell);
        simpleBlockItem(ModBlocks.CORROSION_CELL.get(), corrosionCell);

        ModelFile hydrostatic = models().orientableWithBottom(
                "hydrostatic_generator",
                modLoc("block/hydrostatic_generator_side"),
                modLoc("block/hydrostatic_generator_front"),
                modLoc("block/hydrostatic_generator_bottom"),
                modLoc("block/hydrostatic_generator_top"));

        horizontalBlock(ModBlocks.HYDROSTATIC_GENERATOR.get(), hydrostatic);
        simpleBlockItem(ModBlocks.HYDROSTATIC_GENERATOR.get(), hydrostatic);

        ModelFile photovore = models().orientableWithBottom(
                "photovore",
                modLoc("block/photovore_side"),
                modLoc("block/photovore_front"),
                modLoc("block/photovore_bottom"),
                modLoc("block/photovore_top"));

        horizontalBlock(ModBlocks.PHOTOVORE.get(), photovore);
        simpleBlockItem(ModBlocks.PHOTOVORE.get(), photovore);

        machine(ModBlocks.IMPACT_DYNAMO.get(), "impact_dynamo");
        machine(ModBlocks.SPAWNER_SIPHON.get(), "spawner_siphon");
        machine(ModBlocks.ENCHANTMENT_COMBUSTOR.get(), "enchantment_combustor");
        machine(ModBlocks.SURGE_BANK.get(), "surge_bank");
        machine(ModBlocks.ENERGY_INJECTOR.get(), "energy_injector");
        machine(ModBlocks.CRYSTAL_CHARGER.get(), "crystal_charger");
        machine(ModBlocks.BLOCK_SHIFTER.get(), "block_shifter");
        machine(ModBlocks.HARVESTER.get(), "harvester");
        machine(ModBlocks.PUMP.get(), "pump");
        arcPylon();
        linkPad();
        multiblock();
        ores();
        // The fluid block is drawn by the fluid renderer; the model only names its particle.
        getVariantBuilder(ModBlocks.CORIUM.get()).partialState().setModels(new ConfiguredModel(
                models().getBuilder("corium").texture("particle", modLoc("block/corium_still"))));
        // The chemicals are water in their own colour, so their particle is water's.
        for (ModFluids.Chemical chemical : ModFluids.CHEMICALS) {
            getVariantBuilder(chemical.source().get().defaultFluidState().createLegacyBlock().getBlock()).partialState()
                    .setModels(new ConfiguredModel(models().getBuilder(chemical.name()).texture("particle", mcLoc("block/water_still"))));
        }
    }

    /**
     * An ore is two layers: the game's own stone or deepslate, by reference, and our grains on
     * top, one grain texture for both rocks. So no pixel of the game's stone is in our files and
     * a resource pack that changes stone changes our ores with it. Twelve quads a block where a
     * plain cube has six, in the cutout layer; nothing about an ore ticks or has a renderer.
     */
    private void ores() {
        BlockModelBuilder layered = models().getBuilder("ore")
                .parent(models().getExistingFile(mcLoc("block/block")))
                .renderType("cutout_mipped")
                .texture("particle", "#base");
        layered.element().from(0, 0, 0).to(16, 16, 16)
                .allFaces((direction, face) -> face.texture("#base").cullface(direction)).end();
        layered.element().from(0, 0, 0).to(16, 16, 16)
                .allFaces((direction, face) -> face.texture("#overlay").cullface(direction)).end();

        for (ModOres.Metal metal : ModOres.METALS) {
            ResourceLocation grains = modLoc("block/" + metal.name() + "_ore");
            cube(metal.ore().get(), models().getBuilder(metal.name() + "_ore").parent(layered)
                    .texture("base", mcLoc("block/stone")).texture("overlay", grains));
            cube(metal.deepslateOre().get(), models().getBuilder("deepslate_" + metal.name() + "_ore").parent(layered)
                    .texture("base", mcLoc("block/deepslate")).texture("overlay", grains));
            plainCube(metal.rawBlock().get(), "raw_" + metal.name() + "_block");
            plainCube(metal.block().get(), metal.product() + "_block");
        }
        plainCube(ModOres.ROCK_SALT.get(), "rock_salt");
        plainCube(ModOres.SALT_BLOCK.get(), "salt_block");
        ModBlocks.packedMaterials().forEach(block -> plainCube(block.get(), block.getId().getPath()));
    }

    private void plainCube(Block block, String name) {
        cube(block, models().cubeAll(name, modLoc("block/" + name)));
    }

    private void cube(Block block, ModelFile model) {
        simpleBlock(block, model);
        simpleBlockItem(block, model);
    }

    /**
     * The shell blocks: connected models once the structure stands, plain cubes while it does not.
     * The controllers keep their fronts and join the wall with their other five faces; the tap's
     * plate becomes rings of fins.
     */
    private void multiblock() {
        casing(ModBlocks.MACHINE_CASING.get(), "machine_casing", "machine_casing", CASING_SHARES);
        // The fourth rung's wall: the casing's plate and tiles, soot-dark and glowing.
        casing(ModBlocks.EXTREME_TEMPERATURE_CASING.get(), "extreme_temperature_casing", "extreme_temperature_casing", CASING_SHARES);
        coil(ModBlocks.GEOTHERMAL_CASING.get(), "geothermal_casing");
        // Four detail tiles, the casing's own trick: a deck is thousands of blocks and one
        // motif repeated that many times reads as a grid.
        casing(ModBlocks.POLYMER_DECKING.get(), "polymer_decking", "polymer_decking", CASING_SHARES);
        // Fire brick: the loose block a plain bond, the formed wall strapped with iron, cracked and scorched here and there.
        casing(ModBlocks.REFRACTORY_BRICKS.get(), "refractory_bricks", "refractory_bricks", BRICK_SHARES);
        // A tray course comes every second course of the Refinery; only the lowest one wears details.
        casing(ModBlocks.DISTILLATION_TRAY.get(), "distillation_tray", "distillation_tray", TRAY_SHARES, LOWEST_COURSE_ONLY);
        pane(ModBlocks.REACTOR_GLASS.get(), "reactor_glass", GLASS_SHARES);
        // A hatch stands in a casing wall or in the array's deck, and is rimmed with whichever.
        casing(ModBlocks.REDSTONE_HATCH.get(), "redstone_hatch", "machine_casing", NO_DETAILS, HATCH_JOINS);
        casing(ModBlocks.COLLISION_TIMER.get(), "collision_timer", "extreme_temperature_casing", NO_DETAILS, HATCH_JOINS);
        for (var hatch : ModBlocks.allHatches()) {
            casing(hatch.get(), hatch.getId().getPath(), "machine_casing", NO_DETAILS, HATCH_JOINS);
        }

        ModelFile tapIdle = models().orientableWithBottom(
                "geothermal_tap",
                modLoc("block/geothermal_tap_side"),
                modLoc("block/geothermal_tap_front"),
                modLoc("block/geothermal_tap_bottom"),
                modLoc("block/geothermal_tap_top"));
        // It stands in a side of the cap, so formed it is rimmed with the Machine Casing round it.
        controller(ModBlocks.GEOTHERMAL_TAP.get(), "geothermal_tap", tapIdle, "geothermal_tap_front_formed", "machine_casing", NO_DETAILS);

        // Loose it has the faces of a machine of its own; in the beam of its fork it is casing with its front on.
        ModelFile crusherIdle = models().orientableWithBottom(
                "resonance_crusher",
                modLoc("block/resonance_crusher_side"),
                modLoc("block/resonance_crusher_front"),
                modLoc("block/resonance_crusher_bottom"),
                modLoc("block/resonance_crusher_top"));
        controller(ModBlocks.RESONANCE_CRUSHER.get(), "resonance_crusher", crusherIdle, "resonance_crusher_front_formed", "machine_casing", NO_DETAILS);

        ModelFile crudeIdle = models().orientableWithBottom(
                "crude_blast_furnace",
                modLoc("block/refractory_bricks"),
                modLoc("block/crude_blast_furnace_front"),
                modLoc("block/refractory_bricks"),
                modLoc("block/refractory_bricks"));
        controller(ModBlocks.CRUDE_BLAST_FURNACE.get(), "crude_blast_furnace", crudeIdle, "crude_blast_furnace_front_formed", "refractory_bricks", NO_DETAILS);

        ModelFile electricIdle = models().orientableWithBottom(
                "electric_blast_furnace",
                modLoc("block/machine_casing"),
                modLoc("block/electric_blast_furnace_front"),
                modLoc("block/machine_casing"),
                modLoc("block/machine_casing"));
        controller(ModBlocks.ELECTRIC_BLAST_FURNACE.get(), "electric_blast_furnace", electricIdle,
                "electric_blast_furnace_front_formed", "machine_casing", NO_DETAILS);
        for (Block plant : new Block[]{ModBlocks.REFINERY.get(), ModBlocks.CHEMICAL_REACTOR.get()}) {
            String name = BuiltInRegistries.BLOCK.getKey(plant).getPath();
            ModelFile idle = models().orientableWithBottom(
                    name,
                    modLoc("block/machine_casing"),
                    modLoc("block/" + name + "_front"),
                    modLoc("block/machine_casing"),
                    modLoc("block/machine_casing"));
            controller(plant, name, idle, name + "_front_formed", "machine_casing", NO_DETAILS);
        }
        // The vessel, the derrick and the ring; each controller wears the wall it is let into.
        drum(ModBlocks.PRESSURE_CASING.get(), "pressure_casing", DRUM_SHARES);
        lattice(ModBlocks.DERRICK_FRAME.get(), "derrick_frame", LATTICE_SHARES);
        drillPipe();
        drum(ModBlocks.BEAM_MAGNET.get(), "beam_magnet", TANK_SHARES);
        tube(ModBlocks.BEAM_TUBE.get(), "beam_tube");
        casing(ModBlocks.DETECTOR.get(), "detector", "detector", RACK_SHARES);
        wallController(ModBlocks.GROWTH_CHAMBER.get(), "pressure_casing", "pressure_casing_top");
        wallController(ModBlocks.DRILLING_RIG.get(), "extreme_temperature_casing", "extreme_temperature_casing");
        wallController(ModBlocks.PARTICLE_COLLIDER.get(), "extreme_temperature_casing", "extreme_temperature_casing");

        // The stores: a glass one sees through, what stands inside,
        // and a controller in each one's own wall.
        pane(ModBlocks.FLUX_GLASS.get(), "flux_glass", PANE_SHARES);
        rack(ModBlocks.FLUX_RACK.get(), "flux_rack");
        crate(ModBlocks.CRATE.get(), "crate");
        wallController(ModBlocks.STRATUM_TANK.get(), "machine_casing", "machine_casing");
        wallController(ModBlocks.FLUX_VAULT.get(), "pressure_casing", "pressure_casing_top");
        wallController(ModBlocks.DEPOT.get(), "machine_casing", "machine_casing");
        // What one is taught is let into its floor or its crown as a hatch is, and wears that wall's plate.
        ModBlocks.STORE_ADD_ONS.values().forEach(addOn -> casing(addOn.get(), addOn.getId().getPath(), "machine_casing", NO_DETAILS, HATCH_JOINS));
        // A ring round their walls: read along the wall, and lit in the color of its grade while the store stands.
        ModBlocks.STORAGE_RINGS.values().forEach(ring -> column(ring.get(), ring.getId().getPath(), NO_DETAILS, true, false));

        containmentCell();

        // A coil course is read along the wall, like the array's coil up its tower: a side and an end.
        // Formed, its sides wear detail tiles, and glow while the furnace works.
        column(ModBlocks.COPPER_HEATING_COIL.get(), "copper_heating_coil", HEATING_COIL_SHARES, true, false);
        column(ModBlocks.CONSTANTAN_HEATING_COIL.get(), "constantan_heating_coil", HEATING_COIL_SHARES, true, false);
        // The fork's electromagnet is laid the same way, its light where theirs is heat.
        column(ModBlocks.MAGNET_COIL.get(), "magnet_coil", MAGNET_COIL_SHARES, true, false);

        column(ModBlocks.TESLA_COIL.get(), "tesla_coil", TESLA_COIL_SHARES, false, true);
        // A ring seen from above or below is one bolted plate round the tower, not its rails.
        column(ModBlocks.CAPACITANCE_CAGE.get(), "capacitance_cage", NO_DETAILS, false, true);
        ModelFile arrayIdle = models().orientableWithBottom(
                "tesla_array",
                modLoc("block/machine_casing"),
                modLoc("block/tesla_array_front"),
                modLoc("block/machine_casing"),
                modLoc("block/machine_casing"));
        // The array's controller stands in the deck, so it wears the deck: plate, detail tiles and all.
        controller(ModBlocks.TESLA_ARRAY.get(), "tesla_array", arrayIdle, "tesla_array_front_formed", "polymer_decking", CASING_SHARES);
    }

    /**
     * The Containment Cell: a base in the magnets and the plate of the collider it comes out of, the controller and the hatches in it, the
     * projectors at the corners, and the field as panes on the outside of its blocks, with a bright line where two of them meet.
     */
    private void containmentCell() {
        String magnet = ContainmentBaseBlock.SURFACE;
        ModelFile edge = models().getExistingFile(modLoc("block/" + magnet));
        ModelFile edgeFormed = withEnds(connected("containment_base_formed", magnet + "_formed", magnet + "_panel", null, null, null, null,
                TANK_SHARES, null), magnet);
        String plate = "extreme_temperature_casing";
        ModelFile floor = models().getExistingFile(modLoc("block/" + plate));
        ModelFile floorFormed = connected("containment_floor_formed", plate + "_formed", plate + "_panel", null, null, null, null, NO_DETAILS, null);
        getVariantBuilder(ModBlocks.CONTAINMENT_BASE.get()).forAllStates(state -> {
            boolean formed = state.getValue(MultiblockCasingBlock.FORMED);
            return ConfiguredModel.builder().modelFile(state.getValue(ContainmentBaseBlock.EDGE)
                    ? formed ? edgeFormed : edge : formed ? floorFormed : floor).build();
        });

        String projector = "containment_projector";
        ModelFile loose = models().cubeAll(projector, modLoc("block/" + projector));
        ModelFile formed = withEnds(connected(projector + "_formed", magnet + "_formed", projector + "_panel", null, null, null, null, NO_DETAILS, null), magnet);
        getVariantBuilder(ModBlocks.CONTAINMENT_PROJECTOR.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(MultiblockCasingBlock.FORMED) ? formed : loose).build());

        String cell = "containment_cell";
        ModelFile idle = models().orientableWithBottom(cell, modLoc("block/" + magnet), modLoc("block/" + cell + "_front"),
                modLoc("block/" + magnet + "_top"), modLoc("block/" + magnet + "_top"));
        controller(ModBlocks.CONTAINMENT_CELL.get(), cell, idle, cell + "_front_formed", magnet, NO_DETAILS);
        forceField();
    }

    private void forceField() {
        ResourceLocation pane = modLoc("block/containment_field");
        ResourceLocation line = modLoc("block/containment_field_edge");
        Block field = ModBlocks.CONTAINMENT_FIELD.get();
        MultiPartBlockStateBuilder builder = getMultipartBuilder(field);
        List<Direction> sides = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP);
        for (Direction side : sides) {
            builder.part().modelFile(pane("containment_field_" + side.getSerializedName(), pane, side, null)).addModel()
                    .condition(PipeBlock.PROPERTY_BY_DIRECTION.get(side), true).end();
            for (Direction other : sides) {
                if (other.getAxis() != side.getAxis()) {
                    builder.part().modelFile(pane("containment_field_" + side.getSerializedName() + "_" + other.getSerializedName(), line, side, other)).addModel()
                            .condition(PipeBlock.PROPERTY_BY_DIRECTION.get(side), true).condition(PipeBlock.PROPERTY_BY_DIRECTION.get(other), true).end();
                }
            }
        }
    }

    /**
     * A pane on one side of a block, seen from both of its sides and lit by itself.
     *
     * @param towards the edge its picture's top is at, or null for a picture that lies any way
     */
    private ModelFile pane(String name, ResourceLocation texture, Direction side, @Nullable Direction towards) {
        float out = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? FIELD_OUT : 16 - FIELD_OUT;
        // The line lies a hair further out than the pane it is on.
        float at = towards == null ? out : side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? out + 0.02F : out - 0.02F;
        Direction.Axis axis = side.getAxis();
        BlockModelBuilder model = models().getBuilder(name).renderType("translucent").ao(false)
                .texture("pane", texture).texture("particle", texture);
        var element = model.element()
                .from(axis == Direction.Axis.X ? at : 0, axis == Direction.Axis.Y ? at : 0, axis == Direction.Axis.Z ? at : 0)
                .to(axis == Direction.Axis.X ? at : 16, axis == Direction.Axis.Y ? at : 16, axis == Direction.Axis.Z ? at : 16)
                .shade(false);
        for (Direction face : new Direction[]{side, side.getOpposite()}) {
            element.face(face).texture("#pane").emissivity(15, 15).rotation(towards == null ? ModelBuilder.FaceRotation.ZERO : turned(face, towards)).end();
        }
        element.end();
        return model;
    }

    /** How a face's picture is turned so that its top is at that edge of the block. */
    private static ModelBuilder.FaceRotation turned(Direction face, Direction towards) {
        // The way the top, the right, the bottom and the left of a picture point on that face, as the game lays one.
        Direction top = face.getAxis() != Direction.Axis.Y ? Direction.UP : face == Direction.UP ? Direction.NORTH : Direction.SOUTH;
        Direction right = switch (face) {
            case UP, DOWN -> Direction.EAST;
            default -> face.getCounterClockWise();
        };
        if (towards == top) {
            return ModelBuilder.FaceRotation.ZERO;
        }
        if (towards == right) {
            return ModelBuilder.FaceRotation.CLOCKWISE_90;
        }
        return towards == top.getOpposite() ? ModelBuilder.FaceRotation.UPSIDE_DOWN : ModelBuilder.FaceRotation.COUNTERCLOCKWISE_90;
    }

    /** A controller that wears one wall's plate all round and its own front: {@code <name>_front}, and {@code _front_formed}. */
    private void wallController(Block block, String wall, String end) {
        String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
        ModelFile idle = models().orientableWithBottom(name, modLoc("block/" + wall), modLoc("block/" + name + "_front"),
                modLoc("block/" + end), modLoc("block/" + end));
        controller(block, name, idle, name + "_front_formed", wall, NO_DETAILS);
    }

    /** Gives a model a top and a bottom that join like its sides, with the plate and the rim of {@code <name>_top}. */
    private static BlockModelBuilder withEnds(BlockModelBuilder model, String name) {
        ResourceLocation end = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "block/" + name + "_top");
        return model.texture("end_panel", end.withSuffix("_panel")).texture("end_frame", end.withSuffix("_formed"));
    }

    /** Reactor Glass and Flux Glass: seen through like the girders, and framed wherever its own kind ends. */
    private void pane(Block block, String name, int[] shares) {
        ModelFile loose = models().cubeAll(name, modLoc("block/" + name)).renderType("cutout");
        ModelFile formed = connected(name + "_formed", name + "_formed", name + "_panel", null, null, null, null, shares, null,
                List.of("see_through", "own_surface"));
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(MultiblockCasingBlock.FORMED) ? formed : loose)
                .build());
        simpleBlockItem(block, loose);
    }

    /**
     * The Flux Rack: its bars run on into the next rack, and its four cells show the crystal in
     * each, dark while it stands in no vault. The connected model both ways, for only that one
     * reads the cells; the item is the dark one.
     */
    private void rack(Block block, String name) {
        ModelFile loose = cells(connected(name, name, name + "_empty", null, null, null, null, NO_DETAILS, null,
                List.of("own_surface", "cells")), name, "_dark");
        ModelFile formed = cells(connected(name + "_formed", name + "_formed", name + "_empty", null, null, null, null, NO_DETAILS, null,
                List.of("own_surface", "cells")), name, "");
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(MultiblockCasingBlock.FORMED) ? formed : loose)
                .build());
        simpleBlockItem(block, loose);
    }

    /** What a cell shows: {@code cell_0} the empty socket, then the five crystals in the order of {@code ModItems.fluxCrystals()}. */
    private ModelFile cells(BlockModelBuilder rack, String name, String dark) {
        rack.parent(models().getExistingFile(mcLoc("block/block"))).texture("cell_0", modLoc("block/" + name + "_empty"));
        String[] crystals = {"lead", "nickel", "silver", "lithium", "darmstadtium"};
        for (int n = 0; n < crystals.length; n++) {
            rack.texture("cell_" + (n + 1), modLoc("block/" + name + "_" + crystals[n] + dark));
        }
        return rack;
    }

    /** The Crate: a box with a window on how full it is, whose rim runs on into the next Crate of a Depot. */
    private void crate(Block block, String name) {
        ModelFile[] loose = new ModelFile[4];
        ModelFile[] formed = new ModelFile[4];
        for (int fill = 0; fill < 4; fill++) {
            String full = name + "_" + fill;
            loose[fill] = models().cubeAll(full, modLoc("block/" + full));
            formed[fill] = connected(full + "_formed", full, full + "_panel", null, null, null, null, NO_DETAILS, null, List.of("own_surface"));
        }
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile((state.getValue(MultiblockCasingBlock.FORMED) ? formed : loose)[state.getValue(CrateBlock.FILL)])
                .build());
        simpleBlockItem(block, loose[0]);
    }

    /**
     * A shell block with a side that joins like any casing's and a lid of its own from above and
     * below, which joins as well: the Growth Chamber's drum and the Particle Collider's magnets.
     */
    private void drum(Block block, String name, int[] shares) {
        ModelFile loose = models().cubeColumn(name, modLoc("block/" + name), modLoc("block/" + name + "_top"));
        ModelFile formed = withEnds(connected(name + "_formed", name + "_formed", name + "_panel", null, null, null, null, shares, null), name);
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(MultiblockCasingBlock.FORMED) ? formed : loose)
                .build());
        simpleBlockItem(block, loose);
    }

    /**
     * The Drilling Rig's girders: a block with holes, legs and beams along the edges where the
     * derrick ends and the cross running on where it does not, seen from inside as well.
     */
    private void lattice(Block block, String name, int[] shares) {
        ModelFile loose = models().cubeAll(name, modLoc("block/" + name)).renderType("cutout");
        ModelFile formed = connected(name + "_formed", name + "_formed", name + "_panel", null, null, null, null, shares, null, SEE_THROUGH);
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(MultiblockCasingBlock.FORMED) ? formed : loose)
                .build());
        simpleBlockItem(block, loose);
    }

    /** The Particle Collider's tube: the beam along its sides, and from above straight on or round the bend of its piece. */
    private void tube(Block block, String name) {
        ModelFile loose = models().cubeAll(name, modLoc("block/" + name));
        String along = name + "_formed";
        String bend = name + "_bend";
        Map<CoilPiece, ModelFile> pieces = new EnumMap<>(CoilPiece.class);
        pieces.put(CoilPiece.RING_X, connected(name + "_x", along, along, along, "nw", null, null, NO_DETAILS, null));
        pieces.put(CoilPiece.RING_Z, connected(name + "_z", along, along, along, "swap", null, null, NO_DETAILS, null));
        // The bend's texture goes round its top-left corner, the corner the middle of the turn is at.
        pieces.put(CoilPiece.CORNER_SE, connected(name + "_se", along, along, bend, "nw", null, null, NO_DETAILS, null));
        pieces.put(CoilPiece.CORNER_NE, connected(name + "_ne", along, along, bend, "sw", null, null, NO_DETAILS, null));
        pieces.put(CoilPiece.CORNER_NW, connected(name + "_nw", along, along, bend, "se", null, null, NO_DETAILS, null));
        pieces.put(CoilPiece.CORNER_SW, connected(name + "_sw", along, along, bend, "ne", null, null, NO_DETAILS, null));
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(!state.getValue(MultiblockCasingBlock.FORMED) ? loose
                        : pieces.getOrDefault(state.getValue(CoilPiece.COIL), pieces.get(CoilPiece.RING_X)))
                .build());
        simpleBlockItem(block, loose);
    }

    /**
     * The drill pipe, out of the measures of its block ({@link DrillPipeBlock}): lying the way it was
     * laid, in a rig that stands with a painted ring or mud on some of them, and with a plate round it
     * where the derrick holds it. The game turns a box by 45 degrees at the most, which is all eight
     * sides take: four boxes, each with its two outer sides and nothing else.
     */
    private void drillPipe() {
        BlockModelBuilder plain = pipe("drill_pipe", "drill_pipe");
        var laid = ConfiguredModel.builder().modelFile(plain).weight(PIPE_SHARES[0]);
        for (int look = 1; look < PIPE_SHARES.length; look++) {
            laid = laid.nextModel().modelFile(models().getBuilder("drill_pipe_" + look).parent(plain)
                    .texture("pipe", modLoc("block/drill_pipe_" + look))).weight(PIPE_SHARES[look]);
        }
        List<ConfiguredModel> looks = List.of(laid.build());
        ModelFile collared = pipe("drill_pipe_collared", "drill_pipe").texture("collar", modLoc("block/drill_pipe_collar")).element()
                .from(0, DrillPipeBlock.COLLAR_LOW, 0).to(16, DrillPipeBlock.COLLAR_HIGH, 16).allFaces((side, face) -> {
                    face.texture("#collar");
                    if (side.getAxis().isHorizontal()) {
                        face.uvs(0, 0, 16, DrillPipeBlock.COLLAR_HIGH - DrillPipeBlock.COLLAR_LOW).cullface(side);
                    }
                }).end();
        getVariantBuilder(ModBlocks.DRILL_PIPE.get()).forAllStates(state -> {
            Direction.Axis axis = state.getValue(DrillPipeBlock.AXIS);
            int down = axis == Direction.Axis.Y ? 0 : 90;
            int round = axis == Direction.Axis.X ? 90 : 0;
            List<ConfiguredModel> worn = state.getValue(DrillPipeBlock.COLLAR) ? List.of(new ConfiguredModel(collared))
                    : state.getValue(MultiblockCasingBlock.FORMED) ? looks : List.of(new ConfiguredModel(plain));
            return worn.stream().map(look -> new ConfiguredModel(look.model, down, round, false, look.weight)).toArray(ConfiguredModel[]::new);
        });
        // A slot shows it larger than a block, or it would be six pixels wide there.
        simpleBlockItem(ModBlocks.DRILL_PIPE.get(), plain.transforms()
                .transform(ItemDisplayContext.GUI).rotation(30, 225, 0).scale(0.75F).end()
                .end());
    }

    /**
     * A pipe upright. Its picture has four of the eight sides, three pixels each, in the order they
     * lie round the pipe (north, the slanted one after it, west, the next slanted one), and the other
     * four are the same again: so a groove that leaves the picture on the right comes in on the left.
     * Right of them is one colour each for a cut end and the bore, since the boxes lie across each
     * other there.
     */
    private BlockModelBuilder pipe(String name, String texture) {
        BlockModelBuilder model = models().withExistingParent(name, mcLoc("block/block")).ao(false)
                .texture("particle", modLoc("block/" + texture)).texture("pipe", modLoc("block/" + texture));
        round(model, DrillPipeBlock.HALF, 0, 16, (side, slanted, face) -> {
            int left = (side.getAxis() == Direction.Axis.X ? 6 : 0) + (slanted ? 3 : 0);
            face.uvs(left, 0, left + 3, 16);
        });
        for (Direction end : new Direction[]{Direction.DOWN, Direction.UP}) {
            across(model, DrillPipeBlock.HALF, 8 - CUT, 8 + CUT, end, face -> face.uvs(12, 6, 16, 9).cullface(end));
            across(model, 2, 0, 16, end, face -> face.uvs(12, 9, 16, 13).cullface(end));
        }
        return model;
    }

    /** What a side of a pipe is given: which of its box's it is, and whether the box is one of the turned ones. */
    private interface PipeSide {
        void wear(Direction side, boolean slanted, ModelBuilder<BlockModelBuilder>.ElementBuilder.FaceBuilder face);
    }

    /** The eight sides of a pipe. */
    private static void round(BlockModelBuilder model, float half, float low, float high, PipeSide wears) {
        eighths(model, half, low, high, (element, slanted, along) -> {
            for (Direction side : along == Direction.Axis.X ? new Direction[]{Direction.WEST, Direction.EAST} : new Direction[]{Direction.NORTH, Direction.SOUTH}) {
                var face = element.face(side).texture("#pipe");
                wears.wear(side, slanted, face);
                face.end();
            }
        });
    }

    /** The eight-sided face of a pipe's end: the four boxes together are all of it. */
    private static void across(BlockModelBuilder model, float half, float low, float high, Direction end,
                               Consumer<ModelBuilder<BlockModelBuilder>.ElementBuilder.FaceBuilder> wears) {
        eighths(model, half, low, high, (element, slanted, along) -> {
            var face = element.face(end).texture("#pipe");
            wears.accept(face);
            face.end();
        });
    }

    private interface PipeBox {
        void face(ModelBuilder<BlockModelBuilder>.ElementBuilder element, boolean slanted, Direction.Axis along);
    }

    private static void eighths(BlockModelBuilder model, float half, float low, float high, PipeBox faces) {
        for (boolean slanted : new boolean[]{false, true}) {
            for (Direction.Axis along : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
                float x = along == Direction.Axis.X ? half : half * EIGHTH;
                float z = along == Direction.Axis.Z ? half : half * EIGHTH;
                var element = model.element().from(8 - x, low, 8 - z).to(8 + x, high, 8 + z);
                if (slanted) {
                    element.rotation().origin(8, 8, 8).axis(Direction.Axis.Y).angle(45).end();
                }
                faces.face(element, slanted, along);
                element.end();
            }
        }
    }

    /**
     * A shell block that is a column rather than part of a surface: the array's towers are read
     * up and down, not across, so they wear a side and an end rather than a connected plate.
     * Formed with detail tiles, it is a connected model whose frame is its panel: the
     * side drawn whole as one quad, one of its {@code shares}' tiles, and for a coil or a Storage Ring that turns
     * {@code hot} one of its four glowing tiles while the machine works. Its end {@code joins} the ends beside it (the
     * towers are as many blocks thick as the array is large), or is one picture a block where no
     * two of them are ever seen side by side: a heating coil's course has casing above and below
     * it, a ring's the glass.
     */
    private void column(Block block, String name, int[] shares, boolean hot, boolean endJoins) {
        ModelFile loose = models().cubeColumn(name, modLoc("block/" + name), modLoc("block/" + name + "_top"));
        BlockModelBuilder formed = connected(name + "_formed", name + "_formed", name + "_formed",
                endJoins ? null : name + "_top_formed", endJoins ? null : "nw", null, null, shares, hot ? name : null);
        if (endJoins) {
            withEnds(formed, name);
        }
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(MultiblockCasingBlock.FORMED) ? formed : loose)
                .build());
        simpleBlockItem(block, loose);
    }

    /**
     * A controller: its own oriented model while loose; formed, a connected casing with its front
     * on the face it faces, one model per facing since the connected model is laid in world
     * directions and takes no rotation. Its other five faces are {@code shell}'s -- the casing's
     * for a box, the deck's for the array -- with that shell's detail tiles in the middle, as often as {@code shares} says.
     */
    private void controller(Block block, String name, ModelFile idle, String frontFormed, String shell, int[] shares) {
        controller(block, idle, facing -> {
            BlockModelBuilder model = connected(name + "_formed_" + facing.getSerializedName(), shell + "_formed",
                    shell + "_panel", null, null, facing, frontFormed, shares, null);
            return WALLS_WITH_ENDS.contains(shell) ? withEnds(model, shell) : model;
        });
    }

    private void controller(Block block, ModelFile idle, Function<Direction, ModelFile> formedFacing) {
        Map<Direction, ModelFile> formed = new EnumMap<>(Direction.class);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            formed.put(facing, formedFacing.apply(facing));
        }
        getVariantBuilder(block).forAllStates(state -> {
            Direction facing = state.getValue(MultiblockControllerBlock.FACING);
            if (state.getValue(MultiblockControllerBlock.FORMED)) {
                return ConfiguredModel.builder().modelFile(formed.get(facing)).build();
            }
            return ConfiguredModel.builder().modelFile(idle).rotationY(((int) facing.toYRot() + 180) % 360).build();
        });
        simpleBlockItem(block, idle);
    }

    /**
     * A shell block: loose, the plain block; formed, the connected model that shows its own rim
     * only where the structure ends and {@code panel}'s plate where it goes on
     * ({@code actualgenerators:connected_casing}). A hatch is a plain block of the wall it stands in
     * with its door on it ({@code <hatch>_formed}, nothing round the door); a casing's middle is one of its tiles ({@code <panel>_panel_1}
     * and up), picked by position as often as {@code shares} says, so a wall is not a grid of one
     * motif. {@code joins} names the other surfaces the block may stand in and be rimmed with,
     * their plate where the wall goes on and their edge where the structure ends.
     */
    private void casing(Block block, String name, String panel, int[] shares, String... joins) {
        casing(block, name, panel, shares, List.of(), joins);
    }

    /** The same with switches: a block whose detail tiles go on the lowest of its courses only ({@code ShellPattern.middleFor}). */
    private void casing(Block block, String name, String panel, int[] shares, List<String> flags, String... joins) {
        ModelFile loose = models().cubeAll(name, modLoc("block/" + name));
        BlockModelBuilder formed = connected(name + "_formed", (joins.length > 0 ? HATCH_WALL : name) + "_formed", panel + "_panel",
                null, null, null, null, shares, null, flags, joins);
        if (joins.length > 0) {
            formed.texture("door", modLoc("block/" + name + "_formed")).texture("particle", modLoc("block/" + name));
        }
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(MultiblockCasingBlock.FORMED) ? formed : loose)
                .build());
        simpleBlockItem(block, loose);
    }

    /**
     * The tap's plate: loose, the plain block; formed, plain plate or a piece of a ring of fins,
     * the fins laid from the corner that faces the plate's centre ({@code CoilPiece}).
     */
    private void coil(Block block, String name) {
        ModelFile loose = models().cubeAll(name, modLoc("block/" + name));
        String plate = name + "_plate";
        String ring = name + "_ring";
        String corner = name + "_ring_corner";
        ModelFile plain = connected(plate, plate, plate, null, null, null, null, PLATE_SHARES, null);
        Map<CoilPiece, ModelFile> pieces = new EnumMap<>(CoilPiece.class);
        pieces.put(CoilPiece.RING_X, connected(name + "_ring_x", ring, ring, ring, "nw", null, null, NO_DETAILS, null));
        pieces.put(CoilPiece.RING_Z, connected(name + "_ring_z", ring, ring, ring, "swap", null, null, NO_DETAILS, null));
        // The texture's top-left corner is the corner that faces the centre.
        pieces.put(CoilPiece.CORNER_SE, connected(name + "_ring_se", ring, ring, corner, "nw", null, null, NO_DETAILS, null));
        pieces.put(CoilPiece.CORNER_NE, connected(name + "_ring_ne", ring, ring, corner, "sw", null, null, NO_DETAILS, null));
        pieces.put(CoilPiece.CORNER_NW, connected(name + "_ring_nw", ring, ring, corner, "se", null, null, NO_DETAILS, null));
        pieces.put(CoilPiece.CORNER_SW, connected(name + "_ring_sw", ring, ring, corner, "ne", null, null, NO_DETAILS, null));
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(!state.getValue(MultiblockCasingBlock.FORMED) ? loose
                        : pieces.getOrDefault(state.getValue(CoilPiece.COIL), plain))
                .build());
        simpleBlockItem(block, loose);
    }

    /**
     * One connected-casing model: the block's own texture, the plate it joins with, and for a
     * piece of the plate its top and how it is laid, for a controller its front and where it faces;
     * the middle tiles' {@code shares} (none, or the plain tile's and one a detail tile), and for a
     * heating coil or a ring the name its four glowing tiles go by ({@code <hot>_hot} and the rest).
     * {@code flags} are the model's switches ({@code ConnectedCasingModel}): {@code see_through},
     * {@code lowest_course_only}, {@code own_surface}.
     */
    private BlockModelBuilder connected(String model, String frame, String panel,
                                        @Nullable String top, @Nullable String topMap,
                                        @Nullable Direction front, @Nullable String frontTexture,
                                        int[] shares, @Nullable String hot, String... joins) {
        return connected(model, frame, panel, top, topMap, front, frontTexture, shares, hot, List.of(), joins);
    }

    private BlockModelBuilder connected(String model, String frame, String panel,
                                        @Nullable String top, @Nullable String topMap,
                                        @Nullable Direction front, @Nullable String frontTexture,
                                        int[] shares, @Nullable String hot, List<String> flags, String... joins) {
        int variants = Math.max(0, shares.length - 1);
        String wrong = shares.length == 0 ? null : ShellPattern.wrongShares(shares, variants);
        if (wrong != null) {
            throw new IllegalArgumentException(model + ": " + wrong);
        }
        BlockModelBuilder builder = models().getBuilder(model)
                .customLoader((parent, helper) -> new CustomLoaderBuilder<BlockModelBuilder>(CONNECTED_CASING, parent, helper, false) {
                    @Override
                    public JsonObject toJson(JsonObject json) {
                        json = super.toJson(json);
                        if (topMap != null) {
                            json.addProperty("top_map", topMap);
                        }
                        if (front != null) {
                            json.addProperty("front", front.getSerializedName());
                        }
                        if (variants > 0) {
                            json.addProperty("variants", variants);
                            JsonArray list = new JsonArray();
                            for (int share : shares) {
                                list.add(share);
                            }
                            json.add("shares", list);
                        }
                        if (hot != null) {
                            json.addProperty("hot", true);
                        }
                        for (String flag : flags) {
                            json.addProperty(flag, true);
                        }
                        if (joins.length > 0) {
                            json.addProperty("wall", HATCH_WALL);
                            JsonArray names = new JsonArray();
                            for (String join : joins) {
                                names.add(join);
                            }
                            json.add("joins", names);
                        }
                        return json;
                    }
                })
                .end()
                .texture("panel", modLoc("block/" + panel))
                .texture("frame", modLoc("block/" + frame))
                .texture("particle", modLoc("block/" + frame));
        if (top != null) {
            builder.texture("top", modLoc("block/" + top));
        }
        if (frontTexture != null) {
            builder.texture("front", modLoc("block/" + frontTexture));
        }
        for (int tile = 1; tile <= variants; tile++) {
            builder.texture("variant_" + tile, modLoc("block/" + panel + "_" + tile));
        }
        if (hot != null) {
            for (String tile : new String[]{"hot", "hot_right_end", "hot_left_end", "hot_alone"}) {
                builder.texture(tile, modLoc("block/" + hot + "_" + tile));
            }
        }
        for (String join : joins) {
            builder.texture("panel_" + join, modLoc("block/" + join + "_panel"));
            builder.texture("frame_" + join, modLoc("block/" + join + "_formed"));
            if (WALLS_WITH_ENDS.contains(join)) {
                builder.texture("panel_" + join + "_end", modLoc("block/" + join + "_top_panel"));
                builder.texture("frame_" + join + "_end", modLoc("block/" + join + "_top_formed"));
            }
        }
        return builder;
    }

    /**
     * A flat pad two pixels deep, authored pointing north and rotated onto whichever face it was
     * placed against. The x=90 / x=270 pair is the vanilla convention for pointing a north-facing
     * model down and up.
     */
    private void linkPad() {
        // Multipart rather than variants: six faces are six independent yes/no answers, and
        // writing them as variants would be sixty-four states saying the same six things.
        MultiPartBlockStateBuilder builder = getMultipartBuilder(ModBlocks.LOGIC_PAD.get());
        for (Direction facing : Direction.values()) {
            builder.part()
                    .modelFile(placedPad(facing))
                    .rotationX(facing == Direction.DOWN ? 90 : facing == Direction.UP ? 270 : 0)
                    .rotationY(switch (facing) {
                        case SOUTH -> 180;
                        case WEST -> 270;
                        case EAST -> 90;
                        default -> 0;
                    })
                    .addModel()
                    .condition(LogicPadBlock.FACE_PROPERTIES.get(facing), true)
                    .end();
        }
        // The item is the same pad centered in the block space: at the edge it sat off to one side
        // of its slot in the hotbar and the inventory. A slot draws it larger than it draws a
        // block, a plate being a thin thing that was six pixels wide there; the angle is a block's
        // own. Its texture is a placed pad on its first channel, gate
        // PadLookTests.thePadInAHandLooksLikeAPadOnItsFirstChannel.
        ModelFile item = models().withExistingParent("logic_pad_item", mcLoc("block/block"))
                .texture("particle", modLoc("block/logic_pad"))
                .texture("pad", modLoc("block/logic_pad"))
                .element()
                .from(2, 2, 7)
                .to(14, 14, 9)
                // Its narrow sides read the plate's rim, as a placed pad's do. The game's own choice for a plate in the middle
                // of the block is the rows 7 and 8, straight through the ring.
                .allFaces((direction, face) -> {
                    face.texture("#pad");
                    switch (direction.getAxis()) {
                        case X -> face.uvs(0, 2, 2, 14);
                        case Y -> face.uvs(2, 0, 14, 2);
                        case Z -> {
                        }
                    }
                })
                .end()
                .transforms()
                .transform(ItemDisplayContext.GUI).rotation(30, 225, 0).scale(0.85f).end()
                .end();
        simpleBlockItem(ModBlocks.LOGIC_PAD.get(), item);
    }

    /**
     * The pad on one face of its block: the plate with a dark ring, and over the side a player
     * sees the parts of {@link PadLook}, each one quad the block's colour handler tints (the
     * ring's sixteen pieces by channel, the corners by what the pad asks of redstone). A model a
     * face, because a tint index has to say whose pad it is: six pads share one block.
     */
    private ModelFile placedPad(Direction facing) {
        BlockModelBuilder model = models().withExistingParent("logic_pad_" + facing.getSerializedName(), mcLoc("block/block"))
                .renderType("cutout")
                .texture("particle", modLoc("block/logic_pad"))
                .texture("pad", modLoc("block/logic_pad_off"));
        model.element()
                .from(2, 2, 0)
                .to(14, 14, 2)
                .allFaces((direction, face) -> {
                    face.texture("#pad");
                    if (direction == Direction.NORTH) {
                        face.cullface(direction); // Its back, against the block it is on.
                    }
                })
                .end();
        for (int part = 0; part < PadLook.PARTS; part++) {
            String texture = PadLook.texture(part);
            model.texture(texture, modLoc("block/" + texture));
            // The same box as the plate, so the part lies on it; only the side that is seen.
            model.element()
                    .from(2, 2, 0)
                    .to(14, 14, 2)
                    .face(Direction.SOUTH).texture("#" + texture).tintindex(PadLook.tintIndex(facing, part)).end()
                    .end();
        }
        return model;
    }

    /**
     * Two blocks out of the boxes the block itself names ({@link ArcPylonBlock#LOWER} and
     * {@link ArcPylonBlock#UPPER}), and an item that shows both. Every face takes the pixels it
     * stands in front of, so boxes that meet show one picture.
     */
    private void arcPylon() {
        BlockModelBuilder lower = pylonModel("arc_pylon", true, false);
        BlockModelBuilder upper = pylonModel("arc_pylon_upper", false, true);
        horizontalBlock(ModBlocks.ARC_PYLON.get(),
                state -> state.getValue(ArcPylonBlock.HALF) == DoubleBlockHalf.UPPER ? upper : lower);
        // Two blocks in the place of one: smaller, and down until the middle of both is the slot's.
        simpleBlockItem(ModBlocks.ARC_PYLON.get(), pylonModel("arc_pylon_whole", true, true).transforms()
                .transform(ItemDisplayContext.GUI).rotation(30, 225, 0).translation(0, -1.9F, 0).scale(0.42F).end()
                .transform(ItemDisplayContext.GROUND).translation(0, 1, 0).scale(0.2F).end()
                .transform(ItemDisplayContext.FIXED).translation(0, -4, 0).scale(0.45F).end()
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).rotation(75, 45, 0).translation(0, 2.5F, -1.5F).scale(0.3F).end()
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).rotation(0, 45, 0).translation(0, -2, 0).scale(0.32F).end()
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND).rotation(0, 225, 0).translation(0, -2, 0).scale(0.32F).end()
                .end());
    }

    private BlockModelBuilder pylonModel(String name, boolean lower, boolean upper) {
        BlockModelBuilder model = models().getBuilder(name)
                .parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", modLoc("block/arc_pylon_side"));
        for (String face : List.of("front", "side", "foot", "coil", "bottom", "upper_side", "top")) {
            if (face.equals("upper_side") || face.equals("top") ? upper : lower) {
                model.texture(face, modLoc("block/arc_pylon_" + face));
            }
        }
        if (lower) {
            ArcPylonBlock.LOWER.forEach(part -> pylonPart(model, part, 0, side -> switch (side) {
                case UP -> part.high() == 16 ? null : part.high() > 4 ? "coil" : "foot";
                case DOWN -> "bottom";
                case NORTH -> "front";
                default -> "side";
            }));
        }
        if (upper) {
            ArcPylonBlock.UPPER.forEach(part -> pylonPart(model, part, lower ? 16 : 0, side ->
                    side.getAxis().isHorizontal() ? "upper_side" : side == Direction.DOWN && part.low() == 0 ? null : "top"));
        }
        return model;
    }

    /** The box, and the same a quarter turned where that is another one. */
    private static void pylonPart(BlockModelBuilder model, ArcPylonBlock.Part part, int lift, Function<Direction, @Nullable String> wears) {
        for (boolean turned : part.across() == part.along() ? new boolean[]{false} : new boolean[]{false, true}) {
            int x = turned ? part.along() : part.across();
            int z = turned ? part.across() : part.along();
            var element = model.element().from(8 - x, part.low() + lift, 8 - z).to(8 + x, part.high() + lift, 8 + z);
            for (Direction side : Direction.values()) {
                String texture = wears.apply(side);
                if (texture == null) {
                    continue;
                }
                var face = element.face(side).texture("#" + texture);
                if (lift != 0 && side.getAxis().isHorizontal()) {
                    // Past the first sixteen the game's own rows run out of the picture: the half's own, spelled out.
                    int left = side == Direction.NORTH || side == Direction.SOUTH ? 8 - x : 8 - z;
                    face.uvs(left, 16 - part.high(), 16 - left, 16 - part.low());
                }
                int out = switch (side) {
                    case DOWN -> 16 - part.low() - lift;
                    case UP -> part.high() + lift;
                    case NORTH, SOUTH -> 8 + z;
                    case WEST, EAST -> 8 + x;
                };
                if (out == 16) {
                    face.cullface(side); // It ends where its block does: a block there hides it.
                }
                face.end();
            }
            element.end();
        }
    }

    /** A four-face machine: side, front, top and bottom, facing whichever way it was placed. */
    private void machine(net.minecraft.world.level.block.Block block, String name) {
        ModelFile model = models().orientableWithBottom(
                name,
                modLoc("block/" + name + "_side"),
                modLoc("block/" + name + "_front"),
                modLoc("block/" + name + "_bottom"),
                modLoc("block/" + name + "_top"));
        horizontalBlock(block, model);
        simpleBlockItem(block, model);
    }
}
