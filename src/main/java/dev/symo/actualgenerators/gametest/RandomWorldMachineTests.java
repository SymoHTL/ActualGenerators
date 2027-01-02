package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Block Shifters and Pumps that work the same few blocks, while somebody builds, digs, pipes, turns their modes, puts Filters and
 * tools into them and takes them out, takes them up and lays them again, and while a claim refuses now and then or another mod is
 * faster. Every block is somewhere: in the
 * world, in a machine, in a bag, on the floor or falling, and every bucket of lava is a source, in a tank or in a bucket. Where the Block
 * Shifters take fluids not one source is lost; where they do not, a block they lay over one is the end of it.
 * And a machine that has come to rest has nothing left to do: loaded anew it finds nothing either.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class RandomWorldMachineTests {
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(6, 2, 6);
    private static final int WIDE = 9;
    private static final int TALL = 6;
    private static final int PLAY = 400;
    /** Longer than an area is left alone before it is looked through again. */
    private static final int REST = 960;
    private static final int LOOK = 60;
    private static final int ROUND = PLAY + REST + LOOK;

    /** What stands anywhere, falls, needs a floor or a wall, stands two high or lies two in one place, and drops itself. */
    private static final List<Block> BUILT = List.of(Blocks.COBBLESTONE, Blocks.OAK_PLANKS, Blocks.DIRT, Blocks.SAND, Blocks.TORCH,
            Blocks.LADDER, Blocks.OAK_DOOR, Blocks.STONE_SLAB, Blocks.CANDLE, Blocks.WHITE_CARPET, Blocks.OAK_FENCE, Blocks.SUNFLOWER,
            Blocks.RAIL, Blocks.SCAFFOLDING);
    /** What lava neither burns nor washes away. */
    private static final List<Block> FIREPROOF = List.of(Blocks.COBBLESTONE, Blocks.WHITE_TERRACOTTA, Blocks.IRON_BLOCK, Blocks.STONE_SLAB,
            Blocks.IRON_DOOR);

    /** What works the place. */
    private enum World {
        SHIFTERS, PUMPS, BOTH
    }

    private RandomWorldMachineTests() {
    }

    @GameTest(template = FIELD, batch = "random_world_machines", timeoutTicks = 100_000_000)
    public static void whatMachinesMoveInTheWorldIsAllThere(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] tick = {0};
        long[] did = new long[4];
        Rig[] rig = {null};
        int rounds = World.values().length * RandomClickTests.ROUNDS;
        helper.startSequence().thenExecuteFor(ROUND * rounds, () -> {
            int now = tick[0] % ROUND;
            Reload.once(helper.getLevel(), tick[0], ROUND * rounds);
            int round = tick[0]++ / ROUND;
            if (now == PLAY / 2) {
                Reload.recipes(helper.getLevel());
            }
            if (now == 0) {
                rig[0] = new Rig(helper, World.values()[round % World.values().length], round);
            } else if (rig[0].wrong == null) {
                rig[0].tick(now);
                if (rig[0].wrong != null) {
                    wrong.add(rig[0].wrong);
                }
            }
            if (now == ROUND - 1) {
                did[0] += rig[0].allowed;
                did[1] += rig[0].refused;
                did[2] += rig[0].lookedAnew ? 1 : 0;
                did[3] += rig[0].wornOff();
                rig[0].over();
            }
        }).thenExecute(() -> {
            ActualGenerators.LOGGER.info("[random] world machines: {} places worked, {} blocks taken or set by a machine, {} refused it, {} looked at "
                    + "anew, {} uses of a tool, {} went wrong", rounds, did[0], did[1], did[2], did[3], wrong.size());
            wrong.forEach(line -> ActualGenerators.LOGGER.info("[random] {}", line));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " places went wrong, each in the log as [random]; the first: "
                    + (wrong.isEmpty() ? "" : wrong.getFirst().substring(0, Math.min(500, wrong.getFirst().length()))));
            helper.assertTrue(ConfigAtItsEdge.inUse() || did[0] > 20L * rounds,
                    "the machines worked: " + did[0] + " blocks in " + rounds + " rounds");
            helper.assertTrue(ConfigAtItsEdge.inUse() || did[1] > 0, "a claim refused a machine some of it");
            helper.assertTrue(ConfigAtItsEdge.inUse() || did[3] > 2L * rounds, "the tools worked: " + did[3] + " uses in " + rounds + " rounds");
        }).thenSucceed();
    }

    /** One walled place, its machines and the player who has them. */
    private static final class Rig {
        private final ServerLevel level;
        private final ServerPlayer player;
        private final World world;
        private final long seed;
        private final RandomSource random;
        /** What another mod's time wand does, by a random of its own. */
        private final RandomSource hurry;
        private final BlockPos corner;
        private final BlockPos far;
        private final List<Block> blocks;
        private final List<ItemStack> bag = new ArrayList<>();
        private final Deque<String> last = new ArrayDeque<>();
        /** What a block falls into, for each state met. */
        private final Map<BlockState, List<ItemStack>> drops = new HashMap<>();
        private final Consumer<BlockEvent.BreakEvent> onBreak = this::breaking;
        private final Consumer<BlockEvent.EntityPlaceEvent> onPlace = this::placing;
        /** One question in so many is refused, or answered by taking the block; nought for never. */
        private final int refusing;
        private final int faster;
        /** Whether the Block Shifters of this place have their Fluids switch on. */
        private final boolean fluids;
        private Tally expected;
        /** What a machine asked for and got, and what a claim refused it; what the rig's own hand does counts for neither. */
        private long allowed;
        private long refused;
        private boolean lookedAnew;
        private String looks = "";
        private int since;
        /** What its tools had been used for at first. */
        private int worn;
        private String wrong;

        Rig(GameTestHelper helper, World world, int round) {
            this.level = helper.getLevel();
            this.world = world;
            this.seed = world.name().hashCode() * 31L + round;
            this.random = RandomSource.create(seed);
            this.hurry = RandomSource.create(seed + 1);
            BlockPos one = helper.absolutePos(CORNER);
            BlockPos other = helper.absolutePos(CORNER.offset(WIDE - 1, TALL - 1, WIDE - 1));
            this.corner = BlockPos.min(one, other);
            this.far = BlockPos.max(one, other);
            this.blocks = world == World.SHIFTERS ? BUILT : FIREPROOF;
            // Seeds that lie side by side begin alike.
            // Each kind of place begins at another turn, so the first round already has a claim and a faster mod in it.
            int turn = round / World.values().length + world.ordinal();
            this.refusing = turn % 3 == 1 ? 4 : 0;
            this.faster = turn % 3 == 2 ? 6 : 0;
            this.fluids = round / World.values().length % 2 == 0;
            this.player = LogicPadTests.testPlayer(helper, "ag-random-digger");
            player.setPos(Vec3.atCenterOf(corner.above(TALL)));
            player.getInventory().clearContent();
            for (BlockPos at : BlockPos.betweenClosed(corner.offset(-1, -1, -1), far.offset(1, 0, 1))) {
                boolean inside = isInside(at);
                level.setBlock(at.immutable(), (inside ? Blocks.AIR : Blocks.BARRIER).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            floor().forEach(ItemEntity::discard);
            blocks.forEach(block -> give(new ItemStack(block, block.asItem().getDefaultMaxStackSize())));
            if (world != World.PUMPS) {
                give(ModBlocks.BLOCK_SHIFTER.toStack(world == World.BOTH ? 2 : 3));
            }
            if (world != World.SHIFTERS) {
                give(ModBlocks.PUMP.toStack(2));
                for (int bucket = 0; bucket < 60; bucket++) {
                    give(new ItemStack(Items.LAVA_BUCKET));
                }
            }
            give(ModItems.IRON_TIER_UPGRADE.toStack());
            give(ModItems.NETHERITE_TIER_UPGRADE.toStack(3));
            give(ModItems.ULTIMATE_TIER_UPGRADE.toStack());
            // One that lets the first two kinds through, one that takes the first and sets the second, one that turns them away.
            FilterContents.Entry first = FilterContents.Entry.ofItem(new ItemStack(blocks.get(0)));
            FilterContents.Entry second = FilterContents.Entry.ofItem(new ItemStack(blocks.get(1)));
            give(WorldFilterTests.filter(first, second));
            give(WorldFilterTests.filter(first.withDirections(true, false, false), second.withDirections(false, true, false)));
            give(WorldFilterTests.filter(FilterContents.Entry.ofItem(new ItemStack(Items.BEDROCK))));
            if (world != World.PUMPS) {
                give(new ItemStack(Items.IRON_PICKAXE, 2));
                ItemStack nearlyWorn = new ItemStack(Items.IRON_PICKAXE);
                nearlyWorn.setDamageValue(nearlyWorn.getMaxDamage() - 4);
                give(nearlyWorn);
                worn = nearlyWorn.getDamageValue();
            }
            NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, onBreak);
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, onPlace);
            expected = count();
            // Something to work on, and the machines among it.
            for (int laid = 0; laid < 60; laid++) {
                lay(blocks.get(random.nextInt(blocks.size())).asItem());
                if (world != World.SHIFTERS) {
                    pour();
                }
            }
            for (int machine = 0; machine < 3; machine++) {
                layAMachine();
            }
            check("at first");
        }

        void over() {
            NeoForge.EVENT_BUS.unregister(onBreak);
            NeoForge.EVENT_BUS.unregister(onPlace);
            for (BlockPos at : BlockPos.betweenClosed(corner.offset(-1, -1, -1), far.offset(1, 0, 1))) {
                level.setBlock(at.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            floor().forEach(ItemEntity::discard);
        }

        // -------------------------------------------------------------- what somebody else says to it

        private void breaking(BlockEvent.BreakEvent event) {
            if (!isInside(event.getPos())) {
                return;
            }
            if (refuses(event.getPlayer())) {
                event.setCanceled(true);
            } else if (faster > 0 && random.nextInt(faster) == 0) {
                // As a mod that fells a whole vein does with the first of it, or with what holds it.
                BlockPos taken = random.nextBoolean() ? event.getPos() : event.getPos().relative(Direction.getRandom(random));
                if (isInside(taken) && !(level.getBlockEntity(taken) instanceof MachineBlockEntity)) {
                    loseLava(() -> level.destroyBlock(taken, true));
                }
            }
        }

        private void placing(BlockEvent.EntityPlaceEvent event) {
            if (!isInside(event.getPos())) {
                return;
            }
            if (refuses(event.getEntity())) {
                event.setCanceled(true);
            }
        }

        /** Whether the claim says no this time. A machine asks as its placer's stand-in, the rig's hand as a player. */
        private boolean refuses(@Nullable Entity asking) {
            boolean refuses = refusing > 0 && random.nextInt(refusing) == 0;
            if (asking instanceof FakePlayer) {
                allowed += refuses ? 0 : 1;
                refused += refuses ? 1 : 0;
            }
            return refuses;
        }

        // -------------------------------------------------------------- a tick

        private void tick(int now) {
            sweep();
            check("tick " + now);
            if (wrong != null) {
                return;
            }
            if (now < PLAY) {
                if (random.nextInt(20) == 0) {
                    machines().forEach(WorldMachineRigs::power);
                }
                if (random.nextInt(3) == 0) {
                    last.addLast(now + " " + act());
                    if (last.size() > 10) {
                        last.removeFirst();
                    }
                    sweep();
                    check("tick " + now + ", at once");
                }
                int times = Hurried.timesNow(hurry);
                List<AreaMachineBlockEntity> there = machines();
                for (AreaMachineBlockEntity machine : now % WindowSays.EVERY == 0 && wrong == null ? there : List.<AreaMachineBlockEntity>of()) {
                    if (WindowSays.wrong(level, machine.getBlockPos()) instanceof String says) {
                        fail("tick " + now, "the window of the " + named(machine.getBlockState()) + ": " + says);
                    }
                }
                if (times > 0 && !there.isEmpty()) {
                    BlockPos at = there.get(hurry.nextInt(there.size())).getBlockPos();
                    Hurried.tick(level, at, times, () -> {
                        sweep();
                        check("tick " + now + ", the " + named(level.getBlockState(at)) + " hurried " + times + " times");
                    });
                }
                return;
            }
            machines().forEach(WorldMachineRigs::power);
            String looksNow = looks();
            if (now < PLAY + REST) {
                if (!looksNow.equals(looks)) {
                    looks = looksNow;
                    since = now;
                }
                return;
            }
            if (now == PLAY + REST) {
                // One a claim refused is left alone for longer than this waits.
                // On a config at its edge one block may take a machine longer than this waits: that one is at work.
                lookedAnew = refusing == 0 && now - since > 620
                        && (!ConfigAtItsEdge.inUse() || machines().stream().noneMatch(machine -> machine.halt() == Halt.NONE));
                if (lookedAnew) {
                    machines().forEach(machine -> reload(machine.getBlockPos()));
                }
            } else if (lookedAnew && !looksNow.equals(looks)) {
                fail("tick " + now, "at rest for " + (PLAY + REST - since) + " ticks, and loaded anew it goes on: "
                        + difference(looks, looksNow));
            }
        }

        private String act() {
            int chance = random.nextInt(100);
            if (chance < 22) {
                StringBuilder said = new StringBuilder();
                for (int click = random.nextInt(4); click >= 0; click--) {
                    said.append(lay(blocks.get(random.nextInt(blocks.size())).asItem())).append(click > 0 ? ", " : "");
                }
                return said.toString();
            }
            if (chance < 26) {
                BlockPos at = somewhere();
                BlockState there = level.getBlockState(at);
                if (there.isAir() || !there.getFluidState().isEmpty() && there.getBlock().asItem() == Items.AIR) {
                    return "nothing to break at " + short_(at);
                }
                level.destroyBlock(at, true);
                return "breaks " + named(there) + " at " + short_(at);
            }
            if (chance < 34 && world != World.SHIFTERS) {
                return random.nextInt(3) == 0 ? scoop() : pour();
            }
            List<AreaMachineBlockEntity> machines = machines();
            if (machines.size() < 2 || chance < 39) {
                return layAMachine();
            }
            AreaMachineBlockEntity machine = machines.get(random.nextInt(machines.size()));
            BlockPos at = machine.getBlockPos();
            String which = named(machine.getBlockState()) + " at " + short_(at);
            if (chance < 56) {
                return pipeIn(at) + which;
            }
            if (chance < 66) {
                return pipeOut(at) + which;
            }
            if (chance < 72) {
                setMode(machine);
                return "sets " + machine.modes().get(machine.mode()) + " on the " + which;
            }
            if (chance < 79) {
                return "sets the area " + aim(machine) + " of the " + which;
            }
            if (chance < 84) {
                return fit(machine) + which;
            }
            if (chance < 88) {
                machine.energyStorage().setEnergy(random.nextInt(3) == 0 ? 0 : machine.energyStorage().capacity());
                return "sets the FE of the " + which;
            }
            if (chance < 92) {
                ItemStack old = machine.tierSlot().extractItem(0, 1, false);
                List<ItemStack> tiers = bag.stream().filter(stack -> !stack.isEmpty() && machine.tierSlot().isItemValid(0, stack)).toList();
                if (!tiers.isEmpty()) {
                    machine.tierSlot().setStackInSlot(0, tiers.get(random.nextInt(tiers.size())).split(1));
                }
                give(old);
                return "changes the tier of the " + which;
            }
            if (chance < 94) {
                return RandomPowerTests.hold(random, machine) + " on the " + which;
            }
            if (chance < 97) {
                level.destroyBlock(at, true);
                return "takes up the " + which;
            }
            reload(at);
            return "loads anew the " + which;
        }

        // -------------------------------------------------------------- what somebody does

        private String layAMachine() {
            Block kind = switch (world) {
                case SHIFTERS -> ModBlocks.BLOCK_SHIFTER.get();
                case PUMPS -> ModBlocks.PUMP.get();
                case BOTH -> random.nextBoolean() ? ModBlocks.BLOCK_SHIFTER.get() : ModBlocks.PUMP.get();
            };
            List<BlockPos> had = machines().stream().map(BlockEntity::getBlockPos).toList();
            String laid = lay(kind.asItem());
            for (AreaMachineBlockEntity machine : machines()) {
                if (!had.contains(machine.getBlockPos())) {
                    WorldMachineRigs.power(machine);
                    if (machine instanceof BlockShifterBlockEntity shifter) {
                        shifter.setTakesFluids(fluids);
                        ((IItemHandlerModifiable) shifter.toolHandler()).setStackInSlot(0, take(Items.IRON_PICKAXE, 1));
                    }
                    if (random.nextInt(3) != 0) {
                        // One that has been at work for a while: it knows what it meets.
                        machine.applyLearned(blocks.stream().map(block -> "kind=" + BuiltInRegistries.BLOCK.getKey(block)).toList());
                        machine.tierSlot().setStackInSlot(0, take(ModItems.NETHERITE_TIER_UPGRADE.get(), 1));
                    }
                    setMode(machine);
                    return laid + ", " + machine.modes().get(machine.mode()) + " " + aim(machine) + ", " + pipeIn(machine.getBlockPos()) + "it";
                }
            }
            return laid;
        }

        /** Another Filter or tool into its slot, or none; what was in there goes back into the bag. */
        private String fit(AreaMachineBlockEntity machine) {
            IItemHandlerModifiable slot = (IItemHandlerModifiable) (machine instanceof BlockShifterBlockEntity shifter && random.nextBoolean()
                    ? shifter.toolHandler() : machine.filterSlot());
            List<ItemStack> fitting = bag.stream().filter(stack -> !stack.isEmpty() && slot.isItemValid(0, stack)).toList();
            ItemStack next = fitting.isEmpty() || random.nextInt(3) == 0 ? ItemStack.EMPTY : fitting.get(random.nextInt(fitting.size())).split(1);
            ItemStack old = slot.extractItem(0, 1, false);
            slot.setStackInSlot(0, next);
            give(old);
            return "puts " + next + " for " + old + " into the ";
        }

        /** How many uses its tools have lost, wherever they lie. */
        private int wornOff() {
            int now = bag.stream().filter(stack -> stack.is(Items.IRON_PICKAXE)).mapToInt(stack -> stack.getCount() * stack.getDamageValue()).sum();
            for (AreaMachineBlockEntity machine : machines()) {
                now += machine instanceof BlockShifterBlockEntity shifter ? shifter.toolHandler().getStackInSlot(0).getDamageValue() : 0;
            }
            return now - worn;
        }

        /** Lava is no endless pool, so a Pump that is to pump it only waits: that one now and then. */
        private void setMode(AreaMachineBlockEntity machine) {
            machine.setMode(machine instanceof PumpBlockEntity && random.nextInt(5) != 0 ? machine.modes().indexOf("drain")
                    : random.nextInt(machine.modes().size()));
        }

        /** An area inside the walls: what any tier reaches. */
        private String aim(AreaMachineBlockEntity machine) {
            BlockPos at = machine.getBlockPos();
            for (int tries = 0; tries < 200; tries++) {
                WorkArea area = new WorkArea(3 + random.nextInt(6), 2 + random.nextInt(4), 3 + random.nextInt(6),
                        random.nextInt(11) - 5, random.nextInt(11) - 5, random.nextInt(11) - 5);
                var box = area.around(at);
                if (isInside(new BlockPos(box.minX(), box.minY(), box.minZ())) && isInside(new BlockPos(box.maxX(), box.maxY(), box.maxZ()))) {
                    machine.setArea(area);
                    return short_(new BlockPos(box.minX(), box.minY(), box.minZ())) + " to "
                            + short_(new BlockPos(box.maxX(), box.maxY(), box.maxZ()));
                }
            }
            machine.setArea(new WorkArea(1, 1, 1, 0, 0, 0));
            return "itself";
        }

        /** A click with it in hand on the side of something, or on the floor. */
        private String lay(Item item) {
            ItemStack hand = take(item, item.getDefaultMaxStackSize() == 1 ? 1 : 1 + random.nextInt(2));
            if (hand.isEmpty()) {
                return "has no " + item;
            }
            BlockPos against = somewhere();
            for (int down = 0; down < TALL && level.getBlockState(against).isAir(); down++) {
                against = against.below();
            }
            Direction face = random.nextInt(3) == 0 ? Direction.getRandom(random) : Direction.UP;
            // A door is one higher than the place it is laid at.
            if (!isInside(against.relative(face).above())) {
                give(hand);
                return "cannot reach " + short_(against);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, hand);
            player.setShiftKeyDown(true);
            BlockPos clicked = against;
            BlockHitResult hit = new BlockHitResult(clicked.getCenter().relative(face, 0.5), face, clicked, false);
            loseLava(() -> player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit));
            ItemStack left = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            give(left);
            return "lays " + item + " on the " + face + " of " + short_(clicked);
        }

        private String pour() {
            BlockPos at = somewhere();
            if (!level.getBlockState(at).isAir()) {
                return "no room for lava at " + short_(at);
            }
            if (take(Items.LAVA_BUCKET, 1).isEmpty()) {
                return "has no lava";
            }
            give(new ItemStack(Items.BUCKET));
            level.setBlock(at, Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
            return "pours lava at " + short_(at);
        }

        private String scoop() {
            for (int tries = 0; tries < 30; tries++) {
                BlockPos at = somewhere();
                if (level.getFluidState(at).isSource() && !take(Items.BUCKET, 1).isEmpty()) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    give(new ItemStack(Items.LAVA_BUCKET));
                    return "scoops lava at " + short_(at);
                }
            }
            return "finds no lava";
        }

        private String pipeIn(BlockPos at) {
            Item item = blocks.get(random.nextInt(blocks.size())).asItem();
            ItemStack put = take(item, 1 + random.nextInt(20));
            ItemStack left = put.copy();
            for (Direction side : Direction.values()) {
                IItemHandler slots = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
                left = slots == null ? left : ItemHandlerHelper.insertItem(slots, left, false);
            }
            give(left);
            return "pipes " + (put.getCount() - left.getCount()) + " " + item + " into the ";
        }

        private String pipeOut(BlockPos at) {
            Direction side = Direction.getRandom(random);
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, at, side);
            if (tank != null && random.nextBoolean()) {
                FluidStack out = tank.drain(FluidType.BUCKET_VOLUME * (1 + random.nextInt(4)), IFluidHandler.FluidAction.EXECUTE);
                expected.take(out);
                return "pipes " + out + " out of the ";
            }
            StringBuilder said = new StringBuilder("pipes");
            for (Direction from : Direction.values()) {
                IItemHandler slots = level.getCapability(Capabilities.ItemHandler.BLOCK, at, from);
                for (int slot = 0; slots != null && slot < slots.getSlots(); slot++) {
                    ItemStack out = slots.extractItem(slot, 1 + random.nextInt(64), false);
                    said.append(out.isEmpty() ? "" : " " + out);
                    give(out.copy());
                }
            }
            return said + " out of the ";
        }

        /** As a chunk that went and came back leaves it. */
        private void reload(BlockPos at) {
            var registries = level.registryAccess();
            var saved = level.getBlockEntity(at).saveWithFullMetadata(registries);
            level.removeBlockEntity(at);
            level.setBlockEntity(BlockEntity.loadStatic(at, level.getBlockState(at), saved, registries));
        }

        /** A block laid over a source, or broken with one in it, has made an end of it: that is the game's own way. */
        private void loseLava(Runnable what) {
            int before = sources();
            what.run();
            expected.take(new FluidStack(Fluids.LAVA, Math.max(0, before - sources()) * FluidType.BUCKET_VOLUME));
        }

        private int sources() {
            int sources = 0;
            if (world != World.SHIFTERS) {
                for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                    sources += level.getFluidState(at).isSource() ? 1 : 0;
                }
            }
            return sources;
        }

        // -------------------------------------------------------------- what there is

        private boolean isInside(BlockPos at) {
            return at.getX() >= corner.getX() && at.getY() >= corner.getY() && at.getZ() >= corner.getZ()
                    && at.getX() <= far.getX() && at.getY() <= far.getY() && at.getZ() <= far.getZ();
        }

        private BlockPos somewhere() {
            return corner.offset(random.nextInt(WIDE), random.nextInt(TALL), random.nextInt(WIDE));
        }

        private List<AreaMachineBlockEntity> machines() {
            List<AreaMachineBlockEntity> machines = new ArrayList<>();
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                if (level.getBlockState(at).hasBlockEntity() && level.getBlockEntity(at) instanceof AreaMachineBlockEntity machine) {
                    machines.add(machine);
                }
            }
            return machines;
        }

        private void give(ItemStack stack) {
            if (stack.isEmpty()) {
                return;
            }
            for (ItemStack held : bag) {
                if (ItemStack.isSameItemSameComponents(held, stack)) {
                    held.grow(stack.getCount());
                    return;
                }
            }
            bag.add(stack.copy());
        }

        private ItemStack take(Item item, int most) {
            for (ItemStack stack : bag) {
                if (stack.is(item) && !stack.isEmpty()) {
                    return stack.split(most);
                }
            }
            return ItemStack.EMPTY;
        }

        private List<ItemEntity> floor() {
            return level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(corner, far).inflate(4));
        }

        private void sweep() {
            for (ItemEntity dropped : floor()) {
                give(dropped.getItem());
                dropped.discard();
            }
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                give(player.getInventory().removeItemNoUpdate(slot));
            }
            bag.removeIf(ItemStack::isEmpty);
        }

        private Tally count() {
            Tally all = new Tally();
            bag.forEach(stack -> all.add(stack));
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                BlockState there = level.getBlockState(at);
                if (there.isAir()) {
                    continue;
                }
                if (there.getFluidState().isSource()) {
                    all.add(new FluidStack(there.getFluidState().getType(), FluidType.BUCKET_VOLUME));
                }
                if (level.getBlockEntity(at) instanceof MachineBlockEntity machine) {
                    all.add(MultiblockControllerBlockEntity.asItem(there, machine));
                    slotsOf(machine).forEach(slots -> {
                        for (int slot = 0; slot < slots.getSlots(); slot++) {
                            all.add(slots.getStackInSlot(slot));
                        }
                    });
                    if (machine instanceof BlockShifterBlockEntity shifter) {
                        shifter.waiting().forEach(stack -> all.add(stack));
                    }
                } else {
                    dropsOf(there).forEach(stack -> all.add(stack));
                }
            }
            level.getEntitiesOfClass(FallingBlockEntity.class, AABB.encapsulatingFullBlocks(corner, far).inflate(4))
                    .forEach(falling -> dropsOf(falling.getBlockState()).forEach(stack -> all.add(stack)));
            return all;
        }

        private List<ItemStack> dropsOf(BlockState state) {
            return drops.computeIfAbsent(state, there -> Block.getDrops(there, level, corner, null, null, new ItemStack(Items.NETHERITE_PICKAXE)));
        }

        private static List<IItemHandler> slotsOf(MachineBlockEntity machine) {
            List<IItemHandler> slots = new ArrayList<>(List.of(machine.tierSlot(), machine.upgradeInventory()));
            if (machine instanceof AreaMachineBlockEntity area) {
                slots.add(area.outputHandler());
                slots.add(area.filterSlot());
            }
            if (machine instanceof BlockShifterBlockEntity shifter) {
                slots.add(shifter.inputHandler());
                slots.add(shifter.toolHandler());
            } else if (machine instanceof PumpBlockEntity pump) {
                slots.add(pump.fillHandler());
            }
            return slots;
        }

        private void check(String when) {
            if (wrong != null) {
                return;
            }
            Tally now = count();
            if (world == World.BOTH && !fluids) {
                // A shifter lays a block over a source as a hand does, and that is the end of the source.
                expected.fallTo(now, Fluids.LAVA);
            }
            if (!now.equals(expected)) {
                fail(when, now.since(expected));
            }
        }

        /** Every block, and what the machines hold. */
        private String looks() {
            StringBuilder all = new StringBuilder();
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                BlockState there = level.getBlockState(at);
                if (there.isAir() || !there.getFluidState().isEmpty() && !there.getFluidState().isSource()) {
                    continue;
                }
                all.append(short_(at)).append(' ').append(level.getBlockEntity(at) instanceof MachineBlockEntity ? named(there) : there);
                if (level.getBlockEntity(at) instanceof MachineBlockEntity machine) {
                    slotsOf(machine).forEach(slots -> all.append(' ').append(WorldMachineRigs.count(slots)));
                }
                all.append('\n');
            }
            return all.toString();
        }

        private static String difference(String before, String after) {
            List<String> was = List.of(before.split("\n"));
            List<String> is = List.of(after.split("\n"));
            List<String> lines = new ArrayList<>();
            was.stream().filter(line -> !is.contains(line)).limit(4).forEach(line -> lines.add("- " + line));
            is.stream().filter(line -> !was.contains(line)).limit(4).forEach(line -> lines.add("+ " + line));
            return String.join(", ", lines);
        }

        private void fail(String when, String what) {
            StringBuilder standing = new StringBuilder();
            machines().forEach(machine -> standing.append(named(machine.getBlockState())).append(' ').append(short_(machine.getBlockPos()))
                    .append(' ').append(machine.modes().get(machine.mode())).append(' ').append(machine.halt()).append("; "));
            wrong = world + ", seed " + seed + ", " + when + ": " + what + "; the machines: " + standing + "the last: "
                    + String.join(" | ", last);
        }

        private static String named(BlockState state) {
            return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        }

        private String short_(BlockPos at) {
            return (at.getX() - corner.getX()) + "," + (at.getY() - corner.getY()) + "," + (at.getZ() - corner.getZ());
        }
    }
}
