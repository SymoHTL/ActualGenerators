package dev.symo.actualgenerators.datagen;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.MultiblockRigs;
import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.hole.CellShape;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.CoilPiece;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalReactorBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.RefineryBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlock;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.structures.NbtToSnbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Writes the structures the guide shows in its scenes: the smallest of every multiblock, formed,
 * with a hatch of each kind it takes, laid out the way the preview draws them and the tests
 * build them. A picture in the guide that disagreed with the hologram would be a bug, so the
 * picture is generated from the same conventions rather than saved from a world.
 */
public class ModGuideStructureProvider implements DataProvider {
    public static final String CRUDE_BLAST_FURNACE = "crude_blast_furnace";
    /** One per stop: {@code electric_blast_furnace_1} to {@code _3}. */
    public static final String ELECTRIC_BLAST_FURNACE = "electric_blast_furnace_";
    public static final String GEOTHERMAL_TAP = "geothermal_tap";
    /** One per stop: {@code refinery_1} to {@code _3}. */
    public static final String REFINERY = "refinery_";
    /** One per stop: {@code chemical_reactor_1} to {@code _3}. */
    public static final String CHEMICAL_REACTOR = "chemical_reactor_";
    /** One per stop each: {@code growth_chamber_1}, {@code drilling_rig_1}, {@code particle_collider_1} and on. */
    private static final List<ChemicalRecipe.Kind> SHAPED = List.of(ChemicalRecipe.Kind.GROWING,
            ChemicalRecipe.Kind.DRILLING, ChemicalRecipe.Kind.COLLIDING);
    /** One per stop: {@code resonance_crusher_1} to {@code _3}. */
    public static final String RESONANCE_CRUSHER = "resonance_crusher_";
    public static final String TESLA_ARRAY = "tesla_array";
    /** Five blocks along each edge: large enough to see a store's inside, small enough for a page. */
    private static final int STORE = 5;

    private final PackOutput.PathProvider structures;

    public ModGuideStructureProvider(PackOutput output) {
        this.structures = output.createPathProvider(PackOutput.Target.RESOURCE_PACK,
                "guides/" + ActualGenerators.MODID + "/guide/structures");
    }

    @Override
    public CompletableFuture<?> run(CachedOutput output) {
        return CompletableFuture.runAsync(() -> {
            write(output, CRUDE_BLAST_FURNACE, crude());
            for (int stop = ElectricBlastFurnaceBlockEntity.MIN_STOP; stop <= ElectricBlastFurnaceBlockEntity.MAX_STOP; stop++) {
                write(output, ELECTRIC_BLAST_FURNACE + stop, electric(stop));
            }
            for (int stop = ChemicalPlantBlockEntity.MIN_STOP; stop <= ChemicalPlantBlockEntity.MAX_STOP; stop++) {
                write(output, REFINERY + stop, refinery(stop));
                write(output, CHEMICAL_REACTOR + stop, reactor(stop));
                for (ChemicalRecipe.Kind kind : SHAPED) {
                    write(output, BuiltInRegistries.BLOCK.getKey(ModBlocks.plant(kind)).getPath() + "_" + stop,
                            shaped(MultiblockRigs.plan(kind, stop), MultiblockRigs.PlantHatches.of(BlockPos.ZERO, kind, stop).doors()));
                }
                MultiblockRigs.Fork fork = new MultiblockRigs.Fork(BlockPos.ZERO, stop);
                write(output, RESONANCE_CRUSHER + stop, shaped(fork.plan(), inFront(fork)));
            }
            write(output, GEOTHERMAL_TAP, tap());
            write(output, TESLA_ARRAY, array());
            write(output, "stratum_tank", store(ModBlocks.STRATUM_TANK.get(), HatchKind.FLUID, 0));
            write(output, "flux_vault", store(ModBlocks.FLUX_VAULT.get(), HatchKind.ENERGY, 0));
            write(output, "depot", store(ModBlocks.DEPOT.get(), HatchKind.ITEM, 0));
            write(output, "storage_rings", store(ModBlocks.STRATUM_TANK.get(), HatchKind.FLUID, 1));
            write(output, "containment_cell", cell());
            write(output, "store_add_ons", withAddOns(store(ModBlocks.DEPOT.get(), HatchKind.ITEM, 0)));
        });
    }

    /** The hatches of a fork where its picture shows them: beside the controller, and the smallest's third one in a prong. */
    private static List<MultiblockRigs.PlantDoor> inFront(MultiblockRigs.Fork fork) {
        if (fork.stop() == ChemicalPlantBlockEntity.MIN_STOP) {
            return fork.doors();
        }
        return List.of(new MultiblockRigs.PlantDoor(fork.controller().west(), Direction.NORTH, HatchKind.ITEM, HatchDirection.INPUT),
                new MultiblockRigs.PlantDoor(fork.controller().east(), Direction.NORTH, HatchKind.ITEM, HatchDirection.OUTPUT),
                new MultiblockRigs.PlantDoor(fork.controller().east(2), Direction.NORTH, HatchKind.ENERGY, HatchDirection.INPUT));
    }

    /** A 3×4×3 of refractory bricks, an item hatch in each side wall and a redstone hatch behind. */
    private static Structure crude() {
        Structure box = new Structure(3, 4, 3);
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 4; y++) {
                for (int z = 0; z < 3; z++) {
                    if (x == 0 || y == 0 || z == 0 || x == 2 || y == 3 || z == 2) {
                        box.put(x, y, z, formed(ModBlocks.REFRACTORY_BRICKS.get()));
                    }
                }
            }
        }
        box.put(1, 0, 0, controller(ModBlocks.CRUDE_BLAST_FURNACE.get()));
        box.put(0, 1, 1, formed(ModBlocks.ITEM_INPUT_HATCH.get()));
        box.put(2, 1, 1, formed(ModBlocks.ITEM_OUTPUT_HATCH.get()));
        box.put(1, 1, 2, formed(ModBlocks.REDSTONE_HATCH.get()));
        return box;
    }

    /**
     * The Electric Blast Furnace at a stop: casing below and above, brick and coil courses
     * between (brick first), the controller in the front of the bottom course, an item hatch in
     * each side wall and an energy hatch behind. Copper coils at the first two stops and
     * constantan at the third, so the page shows both grades.
     */
    private static Structure electric(int stop) {
        int across = ElectricBlastFurnaceBlockEntity.side(stop);
        int tall = ElectricBlastFurnaceBlockEntity.tall(stop);
        Block coil = stop == ElectricBlastFurnaceBlockEntity.MAX_STOP
                ? ModBlocks.CONSTANTAN_HEATING_COIL.get() : ModBlocks.COPPER_HEATING_COIL.get();
        Structure box = new Structure(across, tall, across);
        for (int x = 0; x < across; x++) {
            for (int y = 0; y < tall; y++) {
                for (int z = 0; z < across; z++) {
                    boolean cap = y == 0 || y == tall - 1;
                    if (!cap && x != 0 && z != 0 && x != across - 1 && z != across - 1) {
                        continue;
                    }
                    Block block = cap ? ModBlocks.MACHINE_CASING.get()
                            : y % 2 == 0 ? coil : ModBlocks.REFRACTORY_BRICKS.get();
                    box.put(x, y, z, formed(block));
                }
            }
        }
        int middle = across / 2;
        box.put(middle, 0, 0, controller(ModBlocks.ELECTRIC_BLAST_FURNACE.get()));
        box.put(0, 0, middle, formed(ModBlocks.ITEM_INPUT_HATCH.get()));
        box.put(across - 1, 0, middle, formed(ModBlocks.ITEM_OUTPUT_HATCH.get()));
        box.put(middle, 0, across - 1, formed(ModBlocks.ENERGY_INPUT_HATCH.get()));
        return box;
    }

    /**
     * The Refinery at a stop: casing in the two bottom and two top courses, tray and casing
     * courses in turn between ({@link RefineryBlockEntity#trayCourse}), and the hatches where the
     * test rigs put them ({@link #plantHatches}).
     */
    private static Structure refinery(int stop) {
        int across = RefineryBlockEntity.side(stop);
        int tall = RefineryBlockEntity.tall(stop);
        Structure box = new Structure(across, tall, across);
        for (int x = 0; x < across; x++) {
            for (int y = 0; y < tall; y++) {
                for (int z = 0; z < across; z++) {
                    if (x != 0 && z != 0 && x != across - 1 && z != across - 1 && y != 0 && y != tall - 1) {
                        continue;
                    }
                    boolean wall = x == 0 || z == 0 || x == across - 1 || z == across - 1;
                    Block block = wall && RefineryBlockEntity.trayCourse(y, tall)
                            ? ModBlocks.DISTILLATION_TRAY.get() : ModBlocks.MACHINE_CASING.get();
                    box.put(x, y, z, formed(block));
                }
            }
        }
        plantHatches(box, across, tall, 1);
        box.put(across / 2, 0, 0, controller(ModBlocks.REFINERY.get()));
        box.put(across / 2, tall - 1, across - 1, formed(ModBlocks.FLUID_OUTPUT_HATCH.get()));
        return box;
    }

    /** The Chemical Reactor at a stop: casing on the twelve edges, Reactor Glass in the six faces. */
    private static Structure reactor(int stop) {
        int across = ChemicalReactorBlockEntity.side(stop);
        Structure box = new Structure(across, across, across);
        BlockPos min = BlockPos.ZERO;
        BlockPos max = new BlockPos(across - 1, across - 1, across - 1);
        for (int x = 0; x < across; x++) {
            for (int y = 0; y < across; y++) {
                for (int z = 0; z < across; z++) {
                    if (x != 0 && y != 0 && z != 0 && x != across - 1 && y != across - 1 && z != across - 1) {
                        continue;
                    }
                    Block block = ChemicalReactorBlockEntity.onEdge(min, max, new BlockPos(x, y, z))
                            ? ModBlocks.MACHINE_CASING.get() : ModBlocks.REACTOR_GLASS.get();
                    box.put(x, y, z, formed(block));
                }
            }
        }
        plantHatches(box, across, across, across - 1);
        box.put(across / 2, 0, 0, controller(ModBlocks.CHEMICAL_REACTOR.get()));
        return box;
    }

    /**
     * A plant's doors where {@code gametest/MultiblockRigs.PlantHatches} puts them: items in and
     * out in the middle of the west and east walls' bottom course, fluids in and out above them
     * in the course {@code fluidY}, power in the back wall's bottom course.
     */
    private static void plantHatches(Structure box, int across, int tall, int fluidY) {
        int middle = across / 2;
        box.put(0, 0, middle, formed(ModBlocks.ITEM_INPUT_HATCH.get()));
        box.put(across - 1, 0, middle, formed(ModBlocks.ITEM_OUTPUT_HATCH.get()));
        box.put(0, fluidY, middle, formed(ModBlocks.FLUID_INPUT_HATCH.get()));
        box.put(across - 1, fluidY, middle, formed(ModBlocks.FLUID_OUTPUT_HATCH.get()));
        box.put(middle, 0, across - 1, formed(ModBlocks.ENERGY_INPUT_HATCH.get()));
    }

    /**
     * A Growth Chamber, a Drilling Rig, a Particle Collider or a Resonance Crusher at a stop, block for block what its
     * hologram lays ({@link MultiblockPlan#stateAt}), a hatch of every kind it takes where the
     * test rigs put them.
     */
    private static Structure shaped(MultiblockPlan plan, List<MultiblockRigs.PlantDoor> doors) {
        var box = plan.box();
        Structure structure = new Structure(box.sizeX(), box.sizeY(), box.sizeZ());
        Map<BlockPos, BlockState> hatches = new HashMap<>();
        for (MultiblockRigs.PlantDoor door : doors) {
            hatches.put(door.at(), formed(ModBlocks.hatch(door.kind(), door.direction(), MachineTier.NONE).get()));
        }
        for (int x = 0; x < box.sizeX(); x++) {
            for (int y = 0; y < box.sizeY(); y++) {
                for (int z = 0; z < box.sizeZ(); z++) {
                    BlockPos at = new BlockPos(x, y, z);
                    BlockState state = hatches.getOrDefault(at, plan.stateAt(box, box.min().offset(at)));
                    if (state != null) {
                        structure.put(x, y, z, state);
                    }
                }
            }
        }
        return structure;
    }

    /** The same with one add-on of each kind, all in the crown, where the picture looks. */
    private static Structure withAddOns(Structure store) {
        int far = STORE - 1;
        store.put(1, far, 1, formed(ModBlocks.STORE_ADD_ONS.get(StoreAddOn.COMPRESSION).get()));
        store.put(far - 1, far, 1, formed(ModBlocks.STORE_ADD_ONS.get(StoreAddOn.VOID).get()));
        store.put(1, far, far - 1, formed(ModBlocks.STORE_ADD_ONS.get(StoreAddOn.CRAFTING).get()));
        return store;
    }

    /**
     * A store five along each edge as its hologram lays it, an input hatch in the middle of the
     * crown, an output hatch in the floor's edge and a redstone hatch across from it. The vault
     * has a rack of each crystal along the glass and the Depot a course of Crates.
     */
    private static Structure store(Block controller, HatchKind kind, int ring) {
        MultiblockPlan plan = MultiblockPlan.of(controller).sizes().stream()
                .filter(size -> size.size(Extent.WIDTH) == STORE).findFirst().orElseThrow();
        plan.changeRing(ring);
        var box = plan.box();
        int far = STORE - 1;
        int middle = STORE / 2;
        Structure structure = new Structure(STORE, STORE, STORE);
        Map<BlockPos, BlockState> hatches = Map.of(
                new BlockPos(middle, far, middle), formed(ModBlocks.hatch(kind, HatchDirection.INPUT, MachineTier.NONE).get()),
                new BlockPos(far, 0, middle), formed(ModBlocks.hatch(kind, HatchDirection.OUTPUT, MachineTier.NONE).get()),
                new BlockPos(0, 0, middle), formed(ModBlocks.REDSTONE_HATCH.get()));
        for (int x = 0; x < STORE; x++) {
            for (int y = 0; y < STORE; y++) {
                for (int z = 0; z < STORE; z++) {
                    BlockPos at = new BlockPos(x, y, z);
                    BlockState state = hatches.getOrDefault(at, plan.stateAt(box, box.min().offset(at)));
                    if (state != null && !state.isAir()) {
                        structure.put(x, y, z, state);
                    }
                }
            }
        }
        for (int x = 1; x < far; x++) {
            for (int z = 1; z < far; z++) {
                if (kind == HatchKind.ENERGY) {
                    structure.put(x, 1, z, formed(ModBlocks.FLUX_RACK.get()), rackOf((x + z) % ModItems.fluxCrystals().size()));
                } else if (kind == HatchKind.ITEM) {
                    structure.put(x, 1, z, formed(ModBlocks.CRATE.get()).setValue(CrateBlock.FILL, (x + z) % 4));
                }
            }
        }
        return structure;
    }

    /** A Containment Cell as its item lays it. */
    private static Structure cell() {
        Structure structure = new Structure(CellShape.SIZE, CellShape.SIZE, CellShape.SIZE);
        BlockPos middle = new BlockPos(CellShape.HALF, CellShape.HALF, CellShape.HALF);
        for (BlockPos at : BlockPos.betweenClosed(0, 0, 0, CellShape.SIZE - 1, CellShape.SIZE - 1, CellShape.SIZE - 1)) {
            BlockState state = CellShape.block(middle, Direction.NORTH, at);
            if (!state.isAir()) {
                structure.put(at.getX(), at.getY(), at.getZ(), state.hasProperty(MultiblockCasingBlock.FORMED) ? state.setValue(MultiblockCasingBlock.FORMED, true) : state);
            }
        }
        return structure;
    }

    /** What a Flux Rack full of the crystal of a rung saves, so its cells show it. */
    private static CompoundTag rackOf(int rung) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", BuiltInRegistries.BLOCK.getKey(ModBlocks.FLUX_RACK.get()).toString());
        for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
            CompoundTag crystal = new CompoundTag();
            crystal.putString("id", ModItems.fluxCrystals().get(rung).getId().toString());
            crystal.putInt("count", 1);
            tag.put(FluxRackBlockEntity.cellKey(cell), crystal);
        }
        return tag;
    }

    /** A 5×5 plate under the 3×3 cap, the tap in the cap's front, a fluid hatch left of it and an energy hatch right. */
    private static Structure tap() {
        Structure plate = new Structure(5, 2, 5);
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                plate.put(x, 0, z, formed(ModBlocks.GEOTHERMAL_CASING.get()).setValue(CoilPiece.COIL, CoilPiece.at(x - 2, z - 2, 2, 2)));
            }
        }
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                plate.put(x, 1, z, formed(ModBlocks.MACHINE_CASING.get()));
            }
        }
        plate.put(2, 1, 1, controller(ModBlocks.GEOTHERMAL_TAP.get()));
        plate.put(1, 1, 2, formed(ModBlocks.FLUID_OUTPUT_HATCH.get()));
        plate.put(3, 1, 2, formed(ModBlocks.ENERGY_OUTPUT_HATCH.get()));
        return plate;
    }

    /**
     * The smallest array, laid out by {@link TeslaShape} itself rather than by hand: a hexagon of
     * decking seven across, one rod standing in the middle of it, the controller in the near flat
     * wall and an energy hatch and a fluid hatch beside it.
     */
    private static Structure array() {
        TeslaShape.Layout layout = TeslaShape.layout(TeslaShape.MIN_SIZE);
        int side = layout.wide() / 2;
        int deep = layout.apothem();
        Structure field = new Structure(layout.wide(), layout.height(), 2 * deep + 1);
        // In order: the shape keeps its cells in a set that hands them out differently in every
        // JVM, and the palette is written in the order its blocks are first put.
        List<Long> cells = new ArrayList<>();
        layout.floorCells().forEach(cells::add);
        cells.sort(null);
        for (long cell : cells) {
            int x = TeslaShape.keyX(cell);
            int z = TeslaShape.keyZ(cell);
            for (int y = 0; y < layout.height(); y++) {
                BlockState state = switch (layout.partAt(x, y, z)) {
                    case DECK -> formed(ModBlocks.POLYMER_DECKING.get());
                    case COIL -> formed(ModBlocks.TESLA_COIL.get());
                    case CORE -> Blocks.COPPER_BLOCK.defaultBlockState();
                    case CAGE -> formed(ModBlocks.CAPACITANCE_CAGE.get());
                    case NONE -> null;
                };
                if (state != null) {
                    field.put(side + x, y, deep + z, state);
                }
            }
        }
        // The controller stands in the flat wall nearest the reader, facing out of it.
        field.put(side, 0, 0, controller(ModBlocks.TESLA_ARRAY.get()));
        field.put(side - 1, 0, 0, formed(ModBlocks.ENERGY_OUTPUT_HATCH.get()));
        field.put(side + 1, 0, 0, formed(ModBlocks.FLUID_INPUT_HATCH.get()));
        return field;
    }

    private static BlockState formed(Block shell) {
        return shell.defaultBlockState().setValue(MultiblockCasingBlock.FORMED, true);
    }

    /** The controller in the front wall, facing north out of it, formed. */
    private static BlockState controller(Block block) {
        return block.defaultBlockState()
                .setValue(MultiblockControllerBlock.FACING, Direction.NORTH)
                .setValue(MultiblockControllerBlock.FORMED, true);
    }

    private void write(CachedOutput output, String name, Structure structure) {
        Path target = structures.file(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, name), "snbt");
        try {
            NbtToSnbt.writeSnbt(output, target, NbtUtils.structureToSnbt(structure.tag()));
        } catch (IOException e) {
            throw new UncheckedIOException("failed writing guide structure " + name, e);
        }
    }

    /** A structure template built block by block; what is not put stays air. */
    private static final class Structure {
        private final int sizeX;
        private final int sizeY;
        private final int sizeZ;
        private final List<BlockState> palette = new ArrayList<>();
        private final ListTag blocks = new ListTag();

        Structure(int sizeX, int sizeY, int sizeZ) {
            this.sizeX = sizeX;
            this.sizeY = sizeY;
            this.sizeZ = sizeZ;
        }

        void put(int x, int y, int z, BlockState state) {
            put(x, y, z, state, null);
        }

        /** With what its block entity saves, for a block whose look is in there. */
        void put(int x, int y, int z, BlockState state, @Nullable CompoundTag saved) {
            int index = palette.indexOf(state);
            if (index < 0) {
                index = palette.size();
                palette.add(state);
            }
            CompoundTag block = new CompoundTag();
            ListTag pos = new ListTag();
            pos.add(IntTag.valueOf(x));
            pos.add(IntTag.valueOf(y));
            pos.add(IntTag.valueOf(z));
            block.put("pos", pos);
            block.putInt("state", index);
            if (saved != null) {
                block.put("nbt", saved);
            }
            blocks.add(block);
        }

        CompoundTag tag() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("DataVersion", SharedConstants.getCurrentVersion().getDataVersion().getVersion());
            ListTag size = new ListTag();
            size.add(IntTag.valueOf(sizeX));
            size.add(IntTag.valueOf(sizeY));
            size.add(IntTag.valueOf(sizeZ));
            tag.put("size", size);
            ListTag states = new ListTag();
            for (BlockState state : palette) {
                states.add(NbtUtils.writeBlockState(state));
            }
            tag.put("palette", states);
            tag.put("blocks", blocks);
            tag.put("entities", new ListTag());
            return tag;
        }
    }

    @Override
    public String getName() {
        return "Actual Generators guide structures";
    }
}
