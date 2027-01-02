package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * The three stores as a test lays them: the cube Build lays, its near corner at a place, the
 * controller in the floor's front edge (north), one hatch in the middle of the crown and one in
 * the floor's east edge.
 */
final class StoreRigs {
    private StoreRigs() {
    }

    /** One store of a size; what stands inside goes in before the walls close round it. */
    record Store(GameTestHelper helper, BlockPos corner, Block controller, int size, @Nullable StorageRing ring) {
        /** The same with a closed band of a ring round its walls. */
        Store with(@Nullable StorageRing ring) {
            return new Store(helper, corner, controller, size, ring);
        }

        /** The places of the band, counted without asking the store: every spot of the walls' middle course. */
        List<BlockPos> band() {
            return BlockPos.betweenClosedStream(corner.above(size / 2), corner.offset(size - 1, size / 2, size - 1))
                    .filter(pos -> pos.getX() == corner.getX() || pos.getX() == corner.getX() + size - 1
                            || pos.getZ() == corner.getZ() || pos.getZ() == corner.getZ() + size - 1)
                    .map(BlockPos::immutable).toList();
        }

        BlockPos controllerPos() {
            return corner.offset(size / 2, 0, 0);
        }

        /** The hatch in the crown; what it opens to is above it. */
        BlockPos crown() {
            return corner.offset(size / 2, size - 1, size / 2);
        }

        /** The hatch in the floor's edge; what it opens to is east of it. */
        BlockPos floor() {
            return corner.offset(size - 1, 0, size / 2);
        }

        /** A spot inside, counted from the lowest one of the near corner. */
        BlockPos inside(int x, int y, int z) {
            return corner.offset(1 + x, 1 + y, 1 + z);
        }

        /** Every spot inside, the lowest course first. */
        Iterable<BlockPos> inside() {
            return BlockPos.betweenClosed(inside(0, 0, 0), inside(size - 3, size - 3, size - 3));
        }

        /** The hatches of a kind, IN in the crown and OUT in the floor, and the cube round them. */
        Store lay(HatchKind kind) {
            helper.setBlock(crown(), ModBlocks.hatch(kind, HatchDirection.INPUT, MachineTier.NONE).get());
            helper.setBlock(floor(), ModBlocks.hatch(kind, HatchDirection.OUTPUT, MachineTier.NONE).get());
            return lay();
        }

        /** The cube alone, round whatever stands inside and in its hatches' places already. */
        Store lay() {
            MultiblockPlan plan = MultiblockPlan.of(controller);
            while (plan.size(Extent.WIDTH) != size) {
                int step = plan.size(Extent.WIDTH) < size ? 1 : -1;
                helper.assertTrue(plan.canStep(Extent.WIDTH, step), "the rig: a store " + size + " wide is a size there is");
                plan.step(Extent.WIDTH, step);
            }
            var box = plan.box();
            BlockPos last = controllerPos();
            if (ring != null) {
                band().forEach(pos -> helper.setBlock(pos, ModBlocks.STORAGE_RINGS.get(ring).get()));
            }
            for (BlockPos at : BlockPos.betweenClosed(box.min(), box.max())) {
                BlockPos pos = corner.offset(at.subtract(box.min()));
                Block wanted = plan.blockAt(box, at);
                if (wanted != null && !pos.equals(last) && !ours(pos)) {
                    helper.setBlock(pos, wanted);
                }
            }
            helper.setBlock(last, controller.defaultBlockState()
                    .setValue(MultiblockControllerBlock.FACING, net.minecraft.core.Direction.NORTH));
            return this;
        }

        /** Laid by the test already: a hatch, a rack, a Crate. The template's own floor is not. */
        private boolean ours(BlockPos pos) {
            return BuiltInRegistries.BLOCK.getKey(helper.getBlockState(pos).getBlock()).getNamespace().equals(ActualGenerators.MODID);
        }

        <T extends StoreBlockEntity> T at(Class<T> type) {
            T store = EnergyBalanceTests.at(helper, controllerPos(), type);
            helper.assertTrue(store.isFormed(), "the rig: the " + size + " wide " + controller.getName().getString() + " stands");
            return store;
        }

        StratumTankBlockEntity tank() {
            return at(StratumTankBlockEntity.class);
        }

        FluxVaultBlockEntity vault() {
            return at(FluxVaultBlockEntity.class);
        }

        DepotBlockEntity depot() {
            return at(DepotBlockEntity.class);
        }

        HatchBlockEntity hatch(BlockPos pos) {
            return EnergyBalanceTests.at(helper, pos, HatchBlockEntity.class);
        }
    }

    static Store tank(GameTestHelper helper, BlockPos corner, int size) {
        return new Store(helper, corner, ModBlocks.STRATUM_TANK.get(), size, null);
    }

    static Store vault(GameTestHelper helper, BlockPos corner, int size) {
        return new Store(helper, corner, ModBlocks.FLUX_VAULT.get(), size, null);
    }

    static Store depot(GameTestHelper helper, BlockPos corner, int size) {
        return new Store(helper, corner, ModBlocks.DEPOT.get(), size, null);
    }

    /** A Crate with some of an item in it, put in as a hand or a pipe does. */
    static CrateBlockEntity crate(GameTestHelper helper, BlockPos pos, ItemStack kind, int count) {
        helper.setBlock(pos, ModBlocks.CRATE.get());
        CrateBlockEntity crate = EnergyBalanceTests.at(helper, pos, CrateBlockEntity.class);
        if (count > 0) {
            helper.assertValueEqual(crate.insert(kind, count, false), count, "the rig: what goes into the Crate at " + pos);
        }
        return crate;
    }

    /** A rack with its four cells full of the crystal of a rung, holding nothing. */
    static FluxRackBlockEntity rack(GameTestHelper helper, BlockPos pos, int rung) {
        helper.setBlock(pos, ModBlocks.FLUX_RACK.get());
        FluxRackBlockEntity rack = EnergyBalanceTests.at(helper, pos, FluxRackBlockEntity.class);
        for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
            rack.put(cell, new ItemStack(ModItems.fluxCrystals().get(rung).get()));
        }
        return rack;
    }

    /** A Filter that lets through what its entries name and nothing else. */
    static ItemStack filter(FilterContents.Entry... entries) {
        FilterContents contents = FilterContents.EMPTY;
        for (FilterContents.Entry entry : entries) {
            contents = contents.add(entry);
        }
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, contents);
        return filter;
    }

    static ItemStack only(ItemStack item) {
        return filter(FilterContents.Entry.ofItem(item));
    }

    static ItemStack only(Item... items) {
        return filter(Arrays.stream(items).map(item -> FilterContents.Entry.ofItem(new ItemStack(item))).toArray(FilterContents.Entry[]::new));
    }

    static ItemStack only(FluidStack fluid) {
        return filter(FilterContents.Entry.ofFluid(fluid));
    }
}
