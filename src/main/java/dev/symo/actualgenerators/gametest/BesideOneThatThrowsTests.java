package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A click that moves an item between a hand and a block of ours, beside a block of another mod that throws as it hears that ours
 * changed. The game catches what a click throws, writes it down and goes on, so the same click can be made again and again: what
 * was put in must have left the hand by then, and what came out must be in it.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BesideOneThatThrowsTests {
    private static final BlockPos SPOT = new BlockPos(4, 2, 4);
    /** The block whose neighbour throws right now, and how often it did. */
    private static @Nullable BlockPos loud;
    private static int threw;

    private BesideOneThatThrowsTests() {
    }

    /** Where a comparator's block of another mod would hear of it: after the change, within the call that tells of it. */
    private static void tell(BlockEntity changed) {
        if (changed.getBlockPos().equals(loud)) {
            threw++;
            throw new GameTestAssertException("a neighbour that throws, as the test wants it");
        }
    }

    private static final class Crusher extends ResonanceCrusherBlockEntity {
        private Crusher(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            tell(this);
        }
    }

    private static final class Injector extends EnergyInjectorBlockEntity {
        private Injector(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            tell(this);
        }
    }

    private static final class Pad extends LogicPadBlockEntity {
        private Pad(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            tell(this);
        }
    }

    private static final class Crate extends CrateBlockEntity {
        private Crate(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            tell(this);
        }
    }

    static final class Rack extends FluxRackBlockEntity {
        Rack(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            tell(this);
        }
    }

    /** Runs a click while the neighbour of this block throws; true where it did. */
    static boolean whileItsNeighbourThrows(GameTestHelper helper, BlockPos pos, Runnable click) {
        threw = 0;
        loud = pos;
        try {
            Thrown.by(helper, click);
        } finally {
            loud = null;
        }
        return threw > 0;
    }

    @GameTest(template = "arena")
    public static void aClickNeitherMakesNorLosesAnItem(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Function<MachineBlockEntity, List<ItemStack>> fitted = machine -> {
            List<ItemStack> inside = new ArrayList<>(List.of(machine.tierSlot().getStackInSlot(0)));
            for (int slot = 0; slot < machine.upgradeInventory().getSlots(); slot++) {
                inside.add(machine.upgradeInventory().getStackInSlot(slot));
            }
            return inside;
        };
        click(helper, wrong, "speed upgrades into a machine", lay(helper, ModBlocks.RESONANCE_CRUSHER.get(), Crusher::new),
                new ItemStack(ModItems.SPEED_UPGRADE.get(), 3), true, crusher -> { }, fitted::apply);
        click(helper, wrong, "a tier into a machine that has one", lay(helper, ModBlocks.RESONANCE_CRUSHER.get(), Crusher::new),
                new ItemStack(ModItems.GOLD_TIER_UPGRADE.get(), 3), true,
                crusher -> crusher.tierSlot().setStackInSlot(0, ModItems.IRON_TIER_UPGRADE.toStack()), fitted::apply);
        Function<Injector, List<ItemStack>> reach = injector -> List.of(injector.linkUpgrades().getStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE),
                injector.linkUpgrades().getStackInSlot(EnergyInjectorBlockEntity.SLOT_CARD));
        for (Item upgrade : List.of(ModItems.LINK_RANGE_UPGRADE.get(), ModItems.UNBOUND_LINK_CARD.get())) {
            click(helper, wrong, upgrade + " into an Energy Injector", lay(helper, ModBlocks.ENERGY_INJECTOR.get(), Injector::new),
                    new ItemStack(upgrade, 2), true, injector -> { }, reach);
        }
        click(helper, wrong, "a tier into a pad that has one", layAPad(helper), new ItemStack(ModItems.GOLD_TIER_UPGRADE.get(), 3), true,
                pad -> pad.faceFor(Direction.UP).upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack()),
                pad -> List.of(pad.faceFor(Direction.UP).upgradeHandler().getStackInSlot(PadFace.SLOT_TIER)));
        // Of a stick there is one form and nothing it is a part of: the Crate counts them one by one.
        Function<Crate, List<ItemStack>> sticks = crate -> List.of(new ItemStack(Items.STICK, (int) crate.count()));
        click(helper, wrong, "sticks into a Crate", lay(helper, ModBlocks.CRATE.get(), Crate::new), new ItemStack(Items.STICK, 40), false,
                crate -> crate.insert(new ItemStack(Items.STICK), 5, false), sticks);
        click(helper, wrong, "a stack out of a Crate", lay(helper, ModBlocks.CRATE.get(), Crate::new), ItemStack.EMPTY, false,
                crate -> crate.insert(new ItemStack(Items.STICK), 80, false), sticks);
        Function<Rack, List<ItemStack>> cells = rack -> {
            List<ItemStack> inside = new ArrayList<>();
            for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                inside.add(rack.crystal(cell));
            }
            return inside;
        };
        Consumer<Rack> full = rack -> {
            for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                rack.put(cell, crystal(0));
            }
        };
        click(helper, wrong, "a crystal into a rack", lay(helper, ModBlocks.FLUX_RACK.get(), Rack::new), crystal(1).copyWithCount(2), false, rack -> { }, cells);
        click(helper, wrong, "a crystal into a full rack", lay(helper, ModBlocks.FLUX_RACK.get(), Rack::new), crystal(1).copyWithCount(2), false, full, cells);
        click(helper, wrong, "a crystal out of a rack", lay(helper, ModBlocks.FLUX_RACK.get(), Rack::new), ItemStack.EMPTY, false, full, cells);
        // Four of them and no more: the game writes a failed test's message on a page of a book, and one past 1,024 letters ends the server.
        helper.assertTrue(wrong.isEmpty(), "with a neighbour that throws, " + wrong.size() + ": " + String.join("; ", wrong.subList(0, Math.min(4, wrong.size()))));
        helper.succeed();
    }

    private static ItemStack crystal(int kind) {
        return new ItemStack(ModItems.fluxCrystals().get(kind).get());
    }

    private static <T extends BlockEntity> T lay(GameTestHelper helper, Block block, BiFunction<BlockPos, BlockState, T> made) {
        helper.setBlock(SPOT, Blocks.AIR);
        helper.setBlock(SPOT, block);
        return swap(helper, SPOT, made);
    }

    /** Puts one of ours that tells the neighbour in the place of the one that stands there, with all it had. */
    static <T extends BlockEntity> T swap(GameTestHelper helper, BlockPos at, BiFunction<BlockPos, BlockState, T> made) {
        BlockPos pos = helper.absolutePos(at);
        BlockEntity plain = helper.getLevel().getBlockEntity(pos);
        T loudOne = made.apply(pos, helper.getLevel().getBlockState(pos));
        loudOne.loadWithComponents(plain.saveWithoutMetadata(helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        helper.getLevel().setBlockEntity(loudOne);
        return loudOne;
    }

    private static Pad layAPad(GameTestHelper helper) {
        helper.setBlock(SPOT, Blocks.AIR);
        helper.setBlock(SPOT.below(), Blocks.BARREL);
        LogicPadTests.placePad(helper, LogicPadTests.testPlayer(helper), SPOT.below(), Direction.UP);
        return swap(helper, SPOT, Pad::new);
    }

    /** One click of a player with this in hand; what they, the block and the floor have after it is what they had before. */
    private static <T extends BlockEntity> void click(GameTestHelper helper, List<String> wrong, String what, T block, ItemStack hand, boolean crouching,
            Consumer<T> first, Function<T, List<ItemStack>> inside) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, hand);
        first.accept(block);
        Map<String, Integer> before = all(helper, player, inside.apply(block));
        String wasInside = all(helper, null, inside.apply(block)).toString();
        boolean heard = whileItsNeighbourThrows(helper, block.getBlockPos(), () -> LogicPadTests.rightClick(helper, player, SPOT, crouching));
        Map<String, Integer> after = all(helper, player, inside.apply(block));
        if (!heard || wasInside.equals(all(helper, null, inside.apply(block)).toString())) {
            wrong.add("the rig: " + what + ": the neighbour " + (heard ? "threw" : "heard nothing") + ", in the block is " + wasInside + " as before");
        } else if (!before.equals(after)) {
            wrong.add(what + ": " + before + " before and " + after + " after");
        }
        Plot.all(helper, ItemEntity.class).forEach(ItemEntity::discard);
    }

    private static Map<String, Integer> all(GameTestHelper helper, @Nullable ServerPlayer player, List<ItemStack> inside) {
        List<ItemStack> stacks = new ArrayList<>(inside);
        if (player != null) {
            stacks.addAll(player.getInventory().items);
            Plot.all(helper, ItemEntity.class).forEach(lying -> stacks.add(lying.getItem()));
        }
        Map<String, Integer> all = new TreeMap<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                all.merge(stack.getItem().toString(), stack.getCount(), Integer::sum);
            }
        }
        return all;
    }
}
