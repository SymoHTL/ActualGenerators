package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.function.Predicate;

/**
 * Structures built the way the preview shows them and the guide describes them, so a player who
 * builds what the hologram shows builds what these build.
 *
 * <p>A box: the controller in the bottom row of the front wall (north, facing north out of it),
 * the wall centred on it. A tap: a plate of Geothermal Casing with the 3×3 cap centred on top,
 * the controller in the middle of the cap's north side, facing north.
 */
final class MultiblockRigs {

    private MultiblockRigs() {
    }

    /** The controller's place in a box whose near corner is {@code corner}. */
    static BlockPos controllerPos(BlockPos corner, int width) {
        return new BlockPos(corner.getX() + width / 2, corner.getY(), corner.getZ());
    }

    /**
     * A hollow box of casing from {@code corner}, the controller in its front wall, every shell
     * position the predicate allows filled and the inside cleared to air.
     */
    static void buildBox(GameTestHelper helper,
                         BlockPos corner,
                         Block controllerBlock,
                         int width,
                         int height,
                         int depth,
                         Predicate<BlockPos> place) {
        buildBox(helper, corner, controllerBlock, ModBlocks.MACHINE_CASING.get(), width, height, depth, place);
    }

    /** The same box of another shell block: the blast furnace's is refractory brick. */
    static void buildBox(GameTestHelper helper,
                         BlockPos corner,
                         Block controllerBlock,
                         Block shellBlock,
                         int width,
                         int height,
                         int depth,
                         Predicate<BlockPos> place) {
        BlockPos controller = controllerPos(corner, width);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                for (int z = 0; z < depth; z++) {
                    boolean shell = x == 0 || y == 0 || z == 0 || x == width - 1 || y == height - 1 || z == depth - 1;
                    BlockPos pos = corner.offset(x, y, z);
                    if (!shell) {
                        helper.setBlock(pos, Blocks.AIR);
                    } else if (!place.test(pos)) {
                        continue;
                    } else if (pos.equals(controller)) {
                        helper.setBlock(pos, controllerBlock.defaultBlockState()
                                .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    } else {
                        helper.setBlock(pos, shellBlock);
                    }
                }
            }
        }
    }

    /** The middle of the cap: one up from the plate's centre. */
    static BlockPos capCentre(BlockPos corner, int width, int depth) {
        return corner.offset(width / 2, 1, depth / 2);
    }

    /** The tap's place: the middle of the cap's north side. */
    static BlockPos tapPos(BlockPos corner, int width, int depth) {
        return capCentre(corner, width, depth).north();
    }

    /**
     * The Tesla Array's place: the middle of the hexagon's near flat wall, with the controller
     * looking north out of it, so a rig stands the way a player's array does.
     */
    static BlockPos arrayPos(BlockPos centre, int size) {
        return centre.north(TeslaShape.layout(size).apothem());
    }

    /**
     * A Tesla Array of the given size, its floor centred on {@code centre}: a hexagon of Polymer
     * Decking, the rods standing on it, and the controller in the near wall facing north. Every
     * position the predicate allows is filled, so a test can leave one out and watch it not form.
     */
    static void buildArray(GameTestHelper helper, BlockPos centre, int size, Predicate<BlockPos> place) {
        TeslaShape.Layout layout = TeslaShape.layout(size);
        BlockPos controller = arrayPos(centre, size);
        for (long cell : layout.floorCells()) {
            int x = TeslaShape.keyX(cell);
            int z = TeslaShape.keyZ(cell);
            for (int y = 0; y < layout.height(); y++) {
                BlockPos pos = centre.offset(TeslaShape.rotate(x, z, Direction.NORTH)).above(y);
                if (!place.test(pos)) {
                    continue;
                }
                Block block = switch (layout.partAt(x, y, z)) {
                    case DECK -> pos.equals(controller) ? ModBlocks.TESLA_ARRAY.get() : ModBlocks.POLYMER_DECKING.get();
                    case COIL -> ModBlocks.TESLA_COIL.get();
                    case CORE -> Blocks.COPPER_BLOCK;
                    case CAGE -> ModBlocks.CAPACITANCE_CAGE.get();
                    case NONE -> Blocks.AIR;
                };
                if (block == ModBlocks.TESLA_ARRAY.get()) {
                    helper.setBlock(pos, block.defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                } else {
                    helper.setBlock(pos, block);
                }
            }
        }
    }

    /**
     * A plate of Geothermal Casing from {@code corner}, {@code width} by {@code depth} and both
     * odd, with the 3×3 cap of Machine Casing centred on top and the tap in the cap's north
     * side; every position the predicate allows is filled.
     */
    static void buildTap(GameTestHelper helper, BlockPos corner, int width, int depth, Predicate<BlockPos> place) {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                BlockPos pos = corner.offset(x, 0, z);
                if (place.test(pos)) {
                    helper.setBlock(pos, ModBlocks.GEOTHERMAL_CASING.get());
                }
            }
        }
        BlockPos centre = capCentre(corner, width, depth);
        BlockPos tap = tapPos(corner, width, depth);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = centre.offset(dx, 0, dz);
                if (!place.test(pos)) {
                    continue;
                }
                if (pos.equals(tap)) {
                    helper.setBlock(pos, ModBlocks.GEOTHERMAL_TAP.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                } else {
                    helper.setBlock(pos, ModBlocks.MACHINE_CASING.get());
                }
            }
        }
    }
}
