package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Factory's stone fields, in the {@link ShowroomOre Ore Works} for the crushers and in the
 * {@link ShowroomPower Power House} for the furnace: two rows of cells between water and lava with
 * a Block Shifter in front. A cell it empties is stone again as soon as the lava has run into it.
 * The water falls into a hole before it, so it never comes to the lava itself. Glass round it; the
 * lava lights the place.
 */
final class ShowroomFields {
    private static final int ROWS = 9;
    /** Water, a hole, stone, lava, and the same back again. */
    private static final int COLUMNS = 7;
    /** Stack upgrades: as many cells at once as the lava fills again in time. */
    private static final int SHIFTER_STACKS = 4;

    private final ShowroomFactory.Hall hall;
    /** The north-west block of each, inside its glass. */
    private final List<BlockPos> corners;
    private final Set<BlockPos> taken = new HashSet<>();
    private final Set<BlockPos> filled = new HashSet<>();

    ShowroomFields(ShowroomFactory.Hall hall, BlockPos... corners) {
        this.hall = hall;
        this.corners = List.of(corners);
    }

    void lay(GameTestHelper helper) {
        corners.forEach(corner -> field(helper, corner));
    }

    private void field(GameTestHelper helper, BlockPos corner) {
        for (int x = -1; x <= COLUMNS; x++) {
            for (int z = -1; z <= ROWS; z++) {
                boolean border = x < 0 || x == COLUMNS || z < 0 || z == ROWS;
                BlockPos at = corner.offset(x, 0, z);
                helper.setBlock(at, border ? Blocks.GLASS : Blocks.AIR);
                if (!border) {
                    helper.setBlock(at.below(2), Blocks.STONE);
                    helper.setBlock(at.below(), x == 1 || x == COLUMNS - 2 ? Blocks.AIR : Blocks.STONE);
                }
            }
        }
        cells(corner).forEach(cell -> helper.setBlock(cell, Blocks.COBBLESTONE));
        for (int z = 0; z < ROWS; z++) {
            helper.setBlock(corner.offset(COLUMNS / 2, 0, z), Blocks.LAVA);
            helper.setBlock(corner.offset(0, 0, z), Blocks.WATER);
            helper.setBlock(corner.offset(COLUMNS - 1, 0, z), Blocks.WATER);
        }
        BlockPos at = corner.offset(COLUMNS / 2, 0, -1);
        helper.setBlock(at, ModBlocks.BLOCK_SHIFTER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.SOUTH));
        BlockShifterBlockEntity shifter = EnergyBalanceTests.at(helper, at, BlockShifterBlockEntity.class);
        shifter.tierSlot().setStackInSlot(0, new ItemStack(ModItems.IRON_TIER_UPGRADE.get()));
        ShowroomStations.upgrade(helper, at, UpgradeType.STACK, SHIFTER_STACKS);
        shifter.setArea(new WorkArea(3, 1, ROWS, 0, 0, ROWS / 2 + 1));
        ShowroomStations.openTop(helper, at, IoMode.OUTPUT);
        ShowroomStations.send(hall.powered("Stone field", at, Direction.UP), ShowroomFactory.STONE, TransferKind.ITEM);
    }

    private static List<BlockPos> cells(BlockPos corner) {
        List<BlockPos> cells = new ArrayList<>();
        for (int z = 0; z < ROWS; z++) {
            cells.add(corner.offset(2, 0, z));
            cells.add(corner.offset(COLUMNS - 3, 0, z));
        }
        return cells;
    }

    void look(GameTestHelper helper, long now) {
        String again = "cobblestone again in every cell of the " + hall.place() + " hall's stone fields after a Block Shifter took it";
        if (!hall.watch.waitsFor(again)) {
            return;
        }
        List<BlockPos> cells = corners.stream().map(ShowroomFields::cells).flatMap(List::stream).toList();
        for (BlockPos cell : cells) {
            if (!helper.getBlockState(cell).is(Blocks.COBBLESTONE)) {
                taken.add(cell);
            } else if (taken.contains(cell)) {
                filled.add(cell);
            }
        }
        hall.watch.see(again, filled.size() == cells.size(), now, filled.size() + " of " + cells.size());
    }

    void takenDown() {
        taken.clear();
        filled.clear();
    }
}
