package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.gametest.EnergyBalanceTests.Rig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The four machines that work an area, each with an area that never runs out: the world a tick
 * took from is put back on the next one, so nothing but the machine's own rate limits it. A rig
 * that is {@code emptied} has its slots or its tank emptied as well; one that is not gives what it
 * took away by its own pass, and that is what is read of it.
 */
final class WorldMachineRigs {
    /** As many of anything as the largest batch takes, and more. */
    private static final int HERD = 12;
    /** The most health the game lets an entity have. */
    private static final double TOUGH = 1024;

    private WorldMachineRigs() {
    }

    /** A sheet of stone two blocks over it, taken down and there again a tick later; stone is no news to it. */
    static Rig blockShifter(GameTestHelper helper, BlockPos at) {
        Supplier<BlockShifterBlockEntity> shifter = () -> EnergyBalanceTests.at(helper, at, BlockShifterBlockEntity.class);
        return new Rig(shifter, () -> {
        }, () -> {
            put(helper, at, ModBlocks.BLOCK_SHIFTER.get());
            shifter.get().applyLearned(List.of("mode=break", "kind=minecraft:stone"));
            shifter.get().setArea(sheet(2));
        }, () -> {
            lay(helper, at.above(2), Blocks.STONE.defaultBlockState());
            EnergyBalanceTests.empty(shifter.get().outputHandler());
        });
    }

    /** The same sheet of stone, changed for whatever is in its slots. */
    static Rig swappingShifter(GameTestHelper helper, BlockPos at, Block with) {
        Supplier<BlockShifterBlockEntity> shifter = () -> EnergyBalanceTests.at(helper, at, BlockShifterBlockEntity.class);
        return new Rig(shifter, () -> {
        }, () -> {
            put(helper, at, ModBlocks.BLOCK_SHIFTER.get());
            shifter.get().applyLearned(List.of("mode=swap", "kind=minecraft:stone",
                    "kind=" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(with)));
            shifter.get().setArea(sheet(2));
        }, () -> lay(helper, at.above(2), Blocks.STONE.defaultBlockState()));
    }

    /** Farmland all round it, and wheat that is ripe again a tick after it was cut. */
    static Rig harvester(GameTestHelper helper, BlockPos at, boolean emptied) {
        Supplier<HarvesterBlockEntity> harvester = () -> EnergyBalanceTests.at(helper, at, HarvesterBlockEntity.class);
        BlockState ripe = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        List<BlockPos> field = around(at);
        return new Rig(harvester, () -> field.forEach(pos -> helper.setBlock(pos, Blocks.FARMLAND)),
                () -> put(helper, at, ModBlocks.HARVESTER.get()), () -> {
            for (BlockPos pos : field) {
                if (!helper.getBlockState(pos.above()).equals(ripe)) {
                    helper.setBlock(pos.above(), ripe);
                }
            }
            if (emptied) {
                EnergyBalanceTests.empty(harvester.get().outputHandler());
            }
        });
    }

    /** Three sources in a row beside it, the smallest pool that comes back. */
    static Rig pump(GameTestHelper helper, BlockPos at, boolean emptied) {
        Supplier<PumpBlockEntity> pump = () -> EnergyBalanceTests.at(helper, at, PumpBlockEntity.class);
        return new Rig(pump, () -> pool(helper, at, List.of(at.north().west(), at.north(), at.north().east()), Blocks.WATER),
                () -> {
                    put(helper, at, ModBlocks.PUMP.get());
                    pump.get().setArea(sheet(0));
                }, () -> {
                    if (emptied) {
                        pump.get().tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
                    }
                });
    }

    /** More mobs round it than it strikes at once, healed every tick, so that none of them ever falls. */
    static Rig arcPylon(GameTestHelper helper, BlockPos at) {
        Supplier<ArcPylonBlockEntity> pylon = () -> EnergyBalanceTests.at(helper, at, ArcPylonBlockEntity.class);
        List<Mob> herd = new ArrayList<>();
        return new Rig(pylon, () -> {
        }, () -> {
            raisePylon(helper, at);
            herd.forEach(Mob::discard);
            herd.clear();
            for (int index = 0; index < HERD; index++) {
                herd.add(creeper(helper, around(at).get(index).above(), true));
            }
        }, () -> herd.forEach(mob -> mob.setHealth(mob.getMaxHealth())));
    }

    /** As many creepers as it strikes at once, and another in the place of each that fell. */
    static Rig arcPylonThatKills(GameTestHelper helper, BlockPos at) {
        Supplier<ArcPylonBlockEntity> pylon = () -> EnergyBalanceTests.at(helper, at, ArcPylonBlockEntity.class);
        Mob[] herd = new Mob[HERD];
        return new Rig(pylon, () -> {
        }, () -> raisePylon(helper, at), () -> {
            for (int index = 0; index < herd.length; index++) {
                if (herd[index] == null || !herd[index].isAlive()) {
                    herd[index] = creeper(helper, around(at).get(index).above(), false);
                }
            }
        });
    }

    // ------------------------------------------------------------------ what they stand in

    /** A creeper burns in no sun, calls nobody and goes nowhere without its wits. */
    static Mob creeper(GameTestHelper helper, BlockPos at, boolean tough) {
        return still(helper, EntityType.CREEPER, at, tough);
    }

    /** A mob that stands where it was put. */
    static <M extends Mob> M still(GameTestHelper helper, EntityType<M> type, BlockPos at, boolean tough) {
        M mob = helper.spawn(type, at);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setSilent(true);
        mob.setPersistenceRequired();
        if (tough) {
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TOUGH);
            mob.setHealth(mob.getMaxHealth());
        }
        return mob;
    }

    /** Sources with something solid under them and on every side that is open, the machine's own block aside. */
    static void pool(GameTestHelper helper, BlockPos machine, List<BlockPos> sources, Block fluid) {
        for (BlockPos source : sources) {
            for (Direction side : Direction.values()) {
                BlockPos beside = source.relative(side);
                if (side != Direction.UP && !beside.equals(machine) && !sources.contains(beside)) {
                    helper.setBlock(beside, Blocks.STONE);
                }
            }
        }
        sources.forEach(source -> helper.setBlock(source, fluid));
    }

    /** The 24 blocks round a block on its own layer. */
    static List<BlockPos> around(BlockPos at) {
        List<BlockPos> around = new ArrayList<>();
        BlockPos.betweenClosed(at.offset(-2, 0, -2), at.offset(2, 0, 2)).forEach(pos -> {
            if (!pos.equals(at)) {
                around.add(pos.immutable());
            }
        });
        return around;
    }

    /** Five by five by one, that many blocks over the machine. */
    static WorkArea sheet(int above) {
        return new WorkArea(5, 1, 5, 0, above, 0);
    }

    /** What of a sheet round a middle is another block now, set back. */
    private static void lay(GameTestHelper helper, BlockPos middle, BlockState block) {
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-2, 0, -2), middle.offset(2, 0, 2))) {
            if (!helper.getBlockState(pos).equals(block)) {
                helper.setBlock(pos, block);
            }
        }
    }

    /** The machine, fresh: the same block over itself is no change and would keep what it had begun. */
    static void put(GameTestHelper helper, BlockPos at, Block machine) {
        helper.setBlock(at, Blocks.AIR);
        helper.setBlock(at, machine);
    }

    static void raisePylon(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at.above(), Blocks.AIR);
        put(helper, at, ModBlocks.ARC_PYLON.get());
    }

    /**
     * Slots full of dirt but for a single one more: there is room in them, and none for what a
     * machine is about to take.
     */
    static void fullButForDirt(IItemHandler slots) {
        EnergyBalanceTests.fill(slots, net.minecraft.world.item.Items.DIRT);
        slots.extractItem(slots.getSlots() - 1, 1, false);
    }

    /** Power for as long as a test runs, and none of it the machine's worry. */
    static void power(MachineBlockEntity machine) {
        machine.energyStorage().setEnergy(machine.energyStorage().capacity());
    }

    static void setMode(AreaMachineBlockEntity machine, String mode) {
        machine.setMode(machine.modes().indexOf(mode));
    }

    // ------------------------------------------------------------------ for the tests of each

    /** A fresh machine there with power, which belongs to nobody and works as the server does. */
    static <M extends AreaMachineBlockEntity> M stand(GameTestHelper helper, BlockPos at, Block block, Class<M> type) {
        put(helper, at, block);
        M machine = EnergyBalanceTests.at(helper, at, type);
        power(machine);
        return machine;
    }

    /** The machine a player's own click sets on this floor, with power: what it does it does for them. */
    static <M extends AreaMachineBlockEntity> M placedBy(GameTestHelper helper, ServerPlayer player, Block block,
                                                         BlockPos floor, Class<M> type) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block));
        LogicPadTests.rightClick(helper, player, floor, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        M machine = EnergyBalanceTests.at(helper, floor.above(), type);
        helper.assertTrue(player.getUUID().equals(machine.placer()), "the rig: a machine knows who placed it");
        power(machine);
        return machine;
    }

    /** What happens when this player, or a machine of theirs, is about to break this block; run what comes back to end it. */
    static Runnable onBreak(GameTestHelper helper, ServerPlayer whose, BlockPos at, Consumer<BlockEvent.BreakEvent> then) {
        BlockPos pos = helper.absolutePos(at);
        Consumer<BlockEvent.BreakEvent> listener = event -> {
            if (event.getPos().equals(pos) && event.getPlayer().getUUID().equals(whose.getUUID())) {
                then.accept(event);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, listener);
        return () -> NeoForge.EVENT_BUS.unregister(listener);
    }

    /** The same for a block they are about to set. */
    static Runnable onPlace(GameTestHelper helper, ServerPlayer whose, BlockPos at, Consumer<BlockEvent.EntityPlaceEvent> then) {
        BlockPos pos = helper.absolutePos(at);
        Consumer<BlockEvent.EntityPlaceEvent> listener = event -> {
            if (event.getPos().equals(pos) && event.getEntity() != null
                    && event.getEntity().getUUID().equals(whose.getUUID())) {
                then.accept(event);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, listener);
        return () -> NeoForge.EVENT_BUS.unregister(listener);
    }

    /** How many of an item are in these slots. */
    static int count(IItemHandler slots, ItemLike item) {
        int count = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            count += slots.getStackInSlot(slot).is(item.asItem()) ? slots.getStackInSlot(slot).getCount() : 0;
        }
        return count;
    }

    /** Everything in these slots, whatever it is. */
    static int count(IItemHandler slots) {
        int count = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            count += slots.getStackInSlot(slot).getCount();
        }
        return count;
    }

    /** An item that lies there and could be picked up this very tick. */
    static ItemEntity lying(GameTestHelper helper, ItemLike item, BlockPos at) {
        ItemEntity lying = helper.spawnItem(item.asItem(), at);
        lying.setDeltaMovement(Vec3.ZERO);
        lying.setNoPickUpDelay();
        return lying;
    }

    /** Nothing may lie on the ground within this many blocks. */
    static void assertNothingLies(GameTestHelper helper, BlockPos round, double within, String what) {
        List<String> lying = helper.getEntities(EntityType.ITEM, round, within).stream()
                .map(entity -> entity.getItem().toString()).toList();
        helper.assertTrue(lying.isEmpty(), what + ": on the ground lie " + lying);
    }

    static void assertHalt(GameTestHelper helper, MachineBlockEntity machine, Halt halt, String when) {
        helper.assertValueEqual(machine.halt(), halt, "what it says " + when);
    }
}
