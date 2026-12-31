package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Pads, chests, machines and tanks at random: laid, set, filtered, broken, unloaded and laid again while the networks
 * run. Two things hold whatever happens. Nothing is made and nothing is lost, tick by tick. And a network that has come
 * to rest rests because there is nothing to do: with every pad loaded anew, which wakes them all, nothing moves that did
 * not move before. The second is the one a test that knows its own case cannot see: networks sleep, and what should have
 * woken them and did not looks the same as having nothing to do.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class RandomPadTests {
    private static final String FIELD = "field";
    /** Ticks a network is played with, ticks it gets to come to rest, and ticks it is watched for resting. */
    private static final int PLAY = 400;
    private static final int REST = 200;
    private static final int WATCH = 50;
    private static final int ROUND = PLAY + REST + WATCH + REST;
    /** A rig is so many blocks wide and long: clusters of two by two with a lane for pads between them. */
    private static final int WIDE = 5;
    private static final int RIGS = 3;
    /** How often the nine networks are played in a usual run. */
    private static final int ROUNDS = 3 * RandomClickTests.ROUNDS;

    private static final List<Item> THINGS = List.of(Items.FLINT, Items.ENDER_PEARL, Items.DIAMOND_SWORD, Items.BOOK, Items.EMERALD);
    private static final List<Fluid> FLUIDS = List.of(Fluids.WATER, Fluids.LAVA);
    private static final List<Supplier<BlockState>> HOLDERS = List.of(
            Blocks.BARREL::defaultBlockState, Blocks.CHEST::defaultBlockState, Blocks.CHEST::defaultBlockState,
            Blocks.TRAPPED_CHEST::defaultBlockState, Blocks.SHULKER_BOX::defaultBlockState, Blocks.DROPPER::defaultBlockState,
            Blocks.HOPPER::defaultBlockState, Blocks.CHISELED_BOOKSHELF::defaultBlockState, Blocks.DECORATED_POT::defaultBlockState,
            Blocks.FURNACE::defaultBlockState, Blocks.BREWING_STAND::defaultBlockState, Blocks.CAULDRON::defaultBlockState,
            () -> ModBlocks.ITEM_INPUT_HATCH.get().defaultBlockState(), () -> ModBlocks.ITEM_OUTPUT_HATCH.get().defaultBlockState(),
            () -> ModBlocks.FLUID_INPUT_HATCH.get().defaultBlockState(), () -> ModBlocks.FLUID_OUTPUT_HATCH.get().defaultBlockState(),
            () -> ModBlocks.SURGE_BANK.get().defaultBlockState(), () -> ModBlocks.RESONANCE_CRUSHER.get().defaultBlockState());
    private static final List<TransferKind> KINDS = List.of(TransferKind.ITEM, TransferKind.ITEM, TransferKind.ITEM, TransferKind.FLUID,
            TransferKind.ENERGY, TransferKind.REDSTONE);
    private static final int CHANNELS = 2;

    private RandomPadTests() {
    }

    /** Whatever a config says: a longer one a player could not set again once they had changed it. Asked on every config the random tests run on. */
    @GameTest(template = "empty", batch = "random_pads")
    public static void noPadStartsWithAWaitItsWindowCannotSet(GameTestHelper helper) {
        for (MachineTier tier : MachineTier.values()) {
            for (TransferKind kind : TransferKind.values()) {
                int wait = tier.linkDelayTicks(kind);
                helper.assertTrue(wait >= 1 && wait <= PadChannel.MAX_DELAY_TICKS, tier + " starts with " + wait + " ticks for " + kind);
                int floor = tier.linkDelayFloor(kind);
                helper.assertTrue(floor >= 1 && floor <= wait, tier + " goes down to " + floor + " ticks for " + kind + ", and starts with " + wait);
            }
        }
        helper.succeed();
    }

    @GameTest(template = FIELD, batch = "random_pads", timeoutTicks = 100_000_000)
    public static void aNetworkPlayedAtRandomKeepsEverythingAndNeverOversleeps(GameTestHelper helper) {
        play(helper, false);
    }

    /**
     * The same among blocks of other mods that say one thing and do another ({@link Liar}). What moves is still all there, on the
     * floor at the worst. Whether such a network rests cannot be asked: it may be told something else the next time.
     */
    @GameTest(template = FIELD, batch = "random_pads", timeoutTicks = 100_000_000)
    public static void aNetworkAmongBlocksThatBreakTheirWordKeepsEverything(GameTestHelper helper) {
        play(helper, true);
    }

    private static void play(GameTestHelper helper, boolean liars) {
        List<Rig> rigs = new ArrayList<>();
        for (int x = 0; x < RIGS; x++) {
            for (int z = 0; z < RIGS; z++) {
                rigs.add(new Rig(helper, new BlockPos(1 + x * (WIDE + 2), 2, 1 + z * (WIDE + 2)), x * RIGS + z + (liars ? RIGS * RIGS : 0), liars));
            }
        }
        List<String> wrong = new ArrayList<>();
        int[] tick = {0};
        int[] played = {0};
        int[] rested = {0};
        int[] moved = {0};
        // A sequence and not onEachTick, which lays down one entry for every tick of the timeout and walks them all.
        helper.startSequence().thenExecuteFor(ROUND * ROUNDS, () -> {
            int now = tick[0] % ROUND;
            Reload.once(helper.getLevel(), tick[0], ROUND * ROUNDS);
            int round = tick[0]++ / ROUND;
            if (now == PLAY / 2) {
                Reload.recipes(helper.getLevel());
            }
            for (Rig rig : rigs) {
                if (now == 0) {
                    rig.wrong = null;
                    played[0]++;
                } else if (rig.wrong != null) {
                    continue;
                }
                rig.tick(now, round);
                if (rig.wrong != null) {
                    wrong.add(rig.wrong);
                } else if (now == ROUND - 1) {
                    rested[0] += rig.rested ? 1 : 0;
                    moved[0] += rig.moved;
                }
            }
        }).thenExecute(() -> {
            rigs.forEach(Rig::clear);
            ActualGenerators.LOGGER.info("[random] pads: {} networks played, {} came to rest, {} ticks with something moving, {} went wrong",
                    played[0] + (liars ? " among liars" : ""), rested[0], moved[0], wrong.size());
            wrong.forEach(line -> ActualGenerators.LOGGER.info("[random] {}", line));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " networks went wrong, each in the log as [random]; the first: "
                    + (wrong.isEmpty() ? "" : wrong.getFirst().substring(0, Math.min(500, wrong.getFirst().length()))));
            helper.assertTrue(ConfigAtItsEdge.inUse() || moved[0] > 4 * played[0], "the networks move things: " + moved[0] + " in " + played[0]);
            helper.assertTrue(liars || ConfigAtItsEdge.inUse() || rested[0] * 2 > played[0], "most networks come to rest: " + rested[0] + " of " + played[0]);
        }).thenSucceed();
    }

    /** One network's world. */
    private static final class Rig {
        private final GameTestHelper helper;
        private final ServerLevel level;
        private final BlockPos corner;
        private final int number;
        private final ServerPlayer player;
        private final List<BlockPos> holders = new ArrayList<>();
        private final List<BlockPos> lanes = new ArrayList<>();
        private final Deque<String> last = new ArrayDeque<>();
        private RandomSource random = RandomSource.create();
        private UUID network;
        private long seed;
        /** What there should be, by what was put in and taken out by hand. */
        private Tally expected = new Tally();
        /** What is in nobody's hands: broken out of a block and not put back yet. */
        private List<ItemStack> hand = new ArrayList<>();
        private long energy;
        private String before = "";
        private String resting = "";
        /** What each place held a tick ago, for the message of a network that went wrong. */
        private final Map<BlockPos, String> held = new HashMap<>();
        /** The blocks of other mods that break their word, in a rig that has any. */
        private final Map<BlockPos, Liar> liars = new HashMap<>();
        private final boolean mayLie;
        private int moved;
        private boolean rested;
        private String wrong;

        Rig(GameTestHelper helper, BlockPos corner, int number, boolean mayLie) {
            this.mayLie = mayLie;
            this.helper = helper;
            this.level = helper.getLevel();
            this.corner = corner;
            this.number = number;
            this.player = LogicPadTests.testPlayer(helper, "ag-random-" + number);
            for (int x = 0; x < WIDE; x++) {
                for (int z = 0; z < WIDE; z++) {
                    (x % 3 == 2 || z % 3 == 2 ? lanes : holders).add(helper.absolutePos(corner).offset(x, 0, z));
                }
            }
        }

        private void tick(int now, int round) {
            if (now == 0) {
                begin(round);
                return;
            }
            sweep();
            if (now < PLAY) {
                String there = contents();
                if (!there.equals(before)) {
                    moved++;
                }
                check("tick " + now);
                if (wrong != null) {
                    return;
                }
                for (int action = random.nextInt(3); action > 0; action--) {
                    note(now, act());
                    sweep();
                    check("tick " + now + ", at once");
                    checkMemory("tick " + now + ", at once");
                    if (wrong != null) {
                        return;
                    }
                }
                before = contents();
                holders.forEach(at -> held.put(at, at(at).toString()));
                return;
            }
            check("tick " + now + ", left alone");
            if (now == PLAY + REST) {
                resting = contents();
                rested = !mayLie && !waitsLongerThanItIsWatched();
            } else if (now < PLAY + REST + WATCH) {
                // Two pads that both take and give send a thing round for ever: that is no rest, and nothing to look at here.
                rested &= now < PLAY + REST || contents().equals(resting);
            } else if (now == PLAY + REST + WATCH) {
                if (rested) {
                    for (BlockPos at : lanes) {
                        if (level.getBlockEntity(at) instanceof LogicPadBlockEntity) {
                            reload(at);
                        }
                    }
                }
            } else if (now == ROUND - 1 && rested && !contents().equals(resting)) {
                fail("tick " + now, "a network at rest had work left: with its pads loaded anew it went from " + resting + " to " + contents()
                        + "; " + describe());
            }
        }

        /** A config may have a pad wait a minute between two sends. One loaded anew sends at once, and that is no work overslept. */
        private static boolean waitsLongerThanItIsWatched() {
            return Arrays.stream(MachineTier.values()).anyMatch(tier -> Arrays.stream(TransferKind.values())
                    .anyMatch(kind -> tier.linkDelayTicks(kind) > REST));
        }

        private void begin(int round) {
            clear();
            seed = 7_919L * number + round;
            random = RandomSource.create(seed);
            last.clear();
            hand = new ArrayList<>();
            expected = new Tally();
            moved = 0;
            rested = false;
            player.setPos(Vec3.atCenterOf(lanes.getFirst().above(3)));
            BlockPos injectorAt = lanes.getLast().above(2);
            level.setBlock(injectorAt, ModBlocks.ENERGY_INJECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
            for (BlockPos at : holders) {
                hold(at);
            }
            network = null;
            for (BlockPos at : lanes) {
                pads(at);
            }
            if (network == null) {
                return;
            }
            var injector = (dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity) level.getBlockEntity(injectorAt);
            injector.energyStorage().setEnergy(injector.energyStorage().capacity());
            LogicPadTests.manager(helper).joinInjector(injector, network);
            for (int put = 0; put < 12; put++) {
                put();
            }
            for (int set = 0; set < 30; set++) {
                set();
            }
            energy = energy();
            before = contents();
        }

        private void clear() {
            for (BlockPos at : BlockPos.betweenClosed(helper.absolutePos(corner).offset(-1, -1, -1), helper.absolutePos(corner).offset(WIDE, 3, WIDE))) {
                if (!level.getBlockState(at).isAir()) {
                    level.setBlock(at.immutable(), at.getY() < helper.absolutePos(corner).getY() ? level.getBlockState(at) : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            floor().forEach(ItemEntity::discard);
        }

        private String act() {
            int chance = random.nextInt(100);
            if (chance < 35) {
                return set();
            }
            if (chance < 55) {
                return put();
            }
            if (chance < 70) {
                return take();
            }
            if (chance < 75) {
                BlockPos at = pick(holders);
                breakIt(at);
                hold(at);
                return "lays " + level.getBlockState(at).getBlock() + " at " + short_(at);
            }
            if (chance < 78) {
                BlockPos at = pick(lanes);
                breakIt(at);
                pads(at);
                return "lays pads at " + short_(at);
            }
            if (chance < 88) {
                BlockPos at = random.nextBoolean() ? pick(lanes) : pick(holders);
                if (level.getBlockEntity(at) == null) {
                    return "nothing to load at " + short_(at);
                }
                reload(at);
                return "loads " + short_(at) + " anew";
            }
            BlockPos at = pick(lanes).above();
            boolean there = level.getBlockState(at).is(Blocks.REDSTONE_BLOCK);
            level.setBlock(at, there ? Blocks.AIR.defaultBlockState() : Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            return (there ? "no signal at " : "a signal at ") + short_(at);
        }

        /** One press in a pad's window, a number typed into it, or a filter put into it. */
        private String set() {
            PadFace face = somePad();
            if (face == null) {
                return "no pad to set";
            }
            int channel = random.nextInt(CHANNELS);
            TransferKind kind = KINDS.get(random.nextInt(KINDS.size()));
            LogicPadMenu menu = open(face, channel, kind);
            String where = short_(face.hostPos()) + " " + face.direction() + " " + channel + " " + kind + ": ";
            int chance = random.nextInt(100);
            if (chance < 45) {
                int button = List.of(LogicPadMenu.BUTTON_INSERT, LogicPadMenu.BUTTON_EXTRACT).get(random.nextInt(2));
                menu.clickMenuButton(player, button);
                return where + (button == LogicPadMenu.BUTTON_INSERT ? "In" : "Out");
            }
            if (chance < 52) {
                int button = LogicPadMenu.BUTTON_REDSTONE_BASE + random.nextInt(4);
                menu.clickMenuButton(player, button);
                return where + "redstone " + (button - LogicPadMenu.BUTTON_REDSTONE_BASE);
            }
            if (chance < 57) {
                PadAction way = random.nextBoolean() ? PadAction.OUT : PadAction.PUSH;
                menu.clickMenuButton(player, LogicPadMenu.spreadPress(way, false));
                return where + "spread of " + way;
            }
            if (chance < 60) {
                int source = random.nextInt(3);
                menu.clickMenuButton(player, LogicPadMenu.BUTTON_SOURCE_BASE + source);
                return where + "source " + source;
            }
            if (chance < 61) {
                menu.clickMenuButton(player, LogicPadMenu.BUTTON_PAUSE);
                return where + "pause";
            }
            if (chance < 84) {
                int field = random.nextInt(LogicPadMenu.FIELD_COUNT);
                int most = field == LogicPadMenu.FIELD_DELAY ? 40 : field == LogicPadMenu.FIELD_PRIORITY ? 3 : kind == TransferKind.ITEM ? 80 : 3_000;
                int value = random.nextInt(4) == 0 ? 0 : random.nextInt(most + 1);
                menu.setNumber(field, value);
                return where + "field " + field + " = " + value;
            }
            if (kind != TransferKind.ITEM && kind != TransferKind.FLUID) {
                return where + "no filter";
            }
            ItemStack filter = ItemStack.EMPTY;
            if (random.nextInt(4) != 0) {
                filter = ModItems.FILTER.toStack();
                FilterContents contents = FilterContents.EMPTY;
                for (int entries = 1 + random.nextInt(2); entries > 0; entries--) {
                    FilterContents.Entry entry = kind == TransferKind.ITEM
                            ? FilterContents.Entry.ofItem(new ItemStack(THINGS.get(random.nextInt(THINGS.size()))))
                            : FilterContents.Entry.ofFluid(new FluidStack(FLUIDS.get(random.nextInt(FLUIDS.size())), 1));
                    contents = contents.add(entry.withBlacklist(random.nextInt(3) == 0)
                            .withDirections(random.nextInt(4) != 0, random.nextInt(4) != 0, true));
                }
                FilterItem.setContents(filter, contents);
            }
            face.filterHandler().setStackInSlot(PadFace.filterSlot(channel, kind), filter);
            return where + "filter " + FilterItem.contents(filter);
        }

        private LogicPadMenu open(PadFace face, int channel, TransferKind kind) {
            LogicPadMenu menu = (LogicPadMenu) new LogicPadMenu.Opener(face.host(), face.direction()).createMenu(1, player.getInventory(), player);
            menu.clickMenuButton(player, LogicPadMenu.BUTTON_CHANNEL_BASE + channel);
            menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
            return menu;
        }

        /** Something new, or what was broken out, into any holder by the way a pipe has. */
        private String put() {
            BlockPos at = pick(holders);
            Direction side = Direction.getRandom(random);
            int chance = random.nextInt(10);
            if (chance < 2) {
                IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, at, side);
                FluidStack fluid = new FluidStack(FLUIDS.get(random.nextInt(FLUIDS.size())), 1_000 * (1 + random.nextInt(4)));
                int filled = tank == null ? 0 : tank.fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE);
                expected.add(fluid.copyWithAmount(filled));
                return "puts " + filled + " of " + fluid + " into " + short_(at);
            }
            if (chance < 3) {
                IEnergyStorage bank = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side);
                int put = bank == null ? 0 : bank.receiveEnergy(100_000, false);
                energy += put;
                return "puts " + put + " FE into " + short_(at);
            }
            ItemStack stack;
            boolean own = !hand.isEmpty() && random.nextBoolean();
            if (own) {
                stack = hand.removeLast();
            } else {
                stack = new ItemStack(THINGS.get(random.nextInt(THINGS.size())));
                stack.setCount(1 + random.nextInt(stack.getMaxStackSize()));
                expected.add(stack);
            }
            String what = "puts " + stack + " into " + short_(at);
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
            ItemStack left = handler == null ? stack : net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(handler, stack, false);
            if (!left.isEmpty()) {
                hand.add(left);
            }
            return what;
        }

        private String take() {
            BlockPos at = pick(holders);
            Direction side = Direction.getRandom(random);
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
            if (handler == null || handler.getSlots() == 0) {
                return "nothing to take at " + short_(at);
            }
            ItemStack taken = ItemStack.EMPTY;
            for (int slot = 0; slot < handler.getSlots() && taken.isEmpty(); slot++) {
                taken = handler.extractItem(slot, 1 + random.nextInt(64), false);
            }
            if (!taken.isEmpty()) {
                hand.add(taken);
            }
            return "takes " + taken + " out of " + short_(at);
        }

        /** Breaks a block as a player does; what falls out goes into the hand. */
        private void breakIt(BlockPos at) {
            if (level.getBlockEntity(at) instanceof MachineBlockEntity machine) {
                energy -= machine.energyStorage().stored();
            }
            for (int tank = 0; tank < tanks(at).size(); tank++) {
                expected.take(tanks(at).get(tank));
            }
            level.destroyBlock(at, true);
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            Liar gone = liars.remove(at);
            if (gone != null) {
                gone.items().forEach(expected::take);
                energy -= gone.stored();
            }
            sweep();
        }

        private void hold(BlockPos at) {
            liars.remove(at);
            if (mayLie && random.nextBoolean()) {
                Liar liar = new Liar(random);
                for (int things = random.nextInt(5); things > 0; things--) {
                    liar.begin(new ItemStack(THINGS.get(random.nextInt(THINGS.size())), 1 + random.nextInt(64)));
                }
                liar.items().forEach(expected::add);
                liars.put(at, ForeignInventories.install(helper, at.subtract(helper.absolutePos(BlockPos.ZERO)), liar));
                return;
            }
            BlockState state = HOLDERS.get(random.nextInt(HOLDERS.size())).get();
            // A fluid that one of the liars took less of goes back to where it came from, and the first two take none back. The game's
            // own droppers and hoppers put things into the block beside them and never look at what it left.
            while (mayLie && (state.is(Blocks.CAULDRON) || state.is(ModBlocks.FLUID_OUTPUT_HATCH.get())
                    || state.is(Blocks.DROPPER) || state.is(Blocks.HOPPER))) {
                state = HOLDERS.get(random.nextInt(HOLDERS.size())).get();
            }
            level.setBlock(at, state, Block.UPDATE_ALL);
            if (!(state.getBlock() instanceof ChestBlock)) {
                return;
            }
            // The other half of a chest beside it, where one of its kind stands alone.
            for (Direction to : Direction.Plane.HORIZONTAL) {
                BlockPos beside = at.relative(to);
                if (level.getBlockState(beside).is(state.getBlock()) && level.getBlockState(beside).getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
                    BlockState half = state.setValue(ChestBlock.FACING, to.getClockWise());
                    level.setBlock(at, half.setValue(ChestBlock.TYPE, ChestType.RIGHT), Block.UPDATE_ALL);
                    level.setBlock(beside, half.setValue(ChestBlock.TYPE, ChestType.LEFT), Block.UPDATE_ALL);
                    if (ChestBlock.getConnectedDirection(level.getBlockState(at)) != to) {
                        level.setBlock(at, half.setValue(ChestBlock.TYPE, ChestType.LEFT), Block.UPDATE_ALL);
                        level.setBlock(beside, half.setValue(ChestBlock.TYPE, ChestType.RIGHT), Block.UPDATE_ALL);
                    }
                    return;
                }
            }
        }

        /** Pads at one place, one for some of the holders around it, all on the one network. */
        private void pads(BlockPos at) {
            for (Direction to : Direction.values()) {
                if (!holders.contains(at.relative(to)) || random.nextInt(3) == 0) {
                    continue;
                }
                BlockState there = level.getBlockState(at);
                BlockState state = there.is(ModBlocks.LOGIC_PAD.get()) ? there : ModBlocks.LOGIC_PAD.get().defaultBlockState();
                level.setBlock(at, state.setValue(LogicPadBlock.FACE_PROPERTIES.get(to), true), Block.UPDATE_ALL);
                PadFace face = ((LogicPadBlockEntity) level.getBlockEntity(at)).addFace(to);
                network = LogicPadTests.manager(helper).join(face, network);
                for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID, TransferKind.ENERGY)) {
                    open(face, random.nextInt(CHANNELS), kind).clickMenuButton(player,
                            random.nextBoolean() ? LogicPadMenu.BUTTON_INSERT : LogicPadMenu.BUTTON_EXTRACT);
                }
            }
        }

        private PadFace somePad() {
            List<PadFace> all = new ArrayList<>();
            for (BlockPos at : lanes) {
                if (level.getBlockEntity(at) instanceof LogicPadBlockEntity pad) {
                    all.addAll(pad.faces());
                }
            }
            return all.isEmpty() ? null : all.get(random.nextInt(all.size()));
        }

        /** As a chunk that went and came back leaves it, with what the game and we tell whoever keeps an inventory of it. */
        private void reload(BlockPos at) {
            var registries = level.registryAccess();
            var saved = level.getBlockEntity(at).saveWithFullMetadata(registries);
            level.removeBlockEntity(at);
            level.setBlockEntity(BlockEntity.loadStatic(at, level.getBlockState(at), saved, registries));
            level.invalidateCapabilities(new ChunkPos(at));
            Direction.Plane.HORIZONTAL.forEach(side -> level.invalidateCapabilities(at.relative(side)));
        }

        private List<ItemEntity> floor() {
            return level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(corner)).expandTowards(WIDE - 1, 3, WIDE - 1).inflate(1));
        }

        /** What lies on the floor goes into the hand; the blocks themselves and what pads were fitted with are not counted. */
        private void sweep() {
            for (ItemEntity dropped : floor()) {
                ItemStack stack = dropped.getItem();
                if (THINGS.contains(stack.getItem())) {
                    hand.add(stack.copy());
                }
                // A shulker box, or a block of ours that keeps what is in it.
                stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemsCopy().forEach(hand::add);
                dropped.discard();
            }
        }

        private List<FluidStack> tanks(BlockPos at) {
            List<FluidStack> all = new ArrayList<>();
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
            for (int tank = 0; handler != null && tank < handler.getTanks(); tank++) {
                all.add(handler.getFluidInTank(tank).copy());
            }
            return all;
        }

        private Tally count() {
            Tally all = new Tally();
            hand.forEach(all::add);
            for (BlockPos at : holders) {
                all.addAll(at(at));
            }
            return all;
        }

        private Tally at(BlockPos at) {
            Tally all = new Tally();
            if (liars.containsKey(at)) {
                liars.get(at).items().forEach(all::add);
            }
            BlockEntity entity = level.getBlockEntity(at);
            if (entity instanceof Container container) {
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    all.add(container.getItem(slot));
                }
            } else if (entity instanceof MachineBlockEntity) {
                IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
                for (int slot = 0; handler != null && slot < handler.getSlots(); slot++) {
                    all.add(handler.getStackInSlot(slot));
                }
            }
            tanks(at).forEach(all::add);
            return all;
        }

        private long energy() {
            long all = 0;
            for (BlockPos at : holders) {
                if (level.getBlockEntity(at) instanceof MachineBlockEntity machine) {
                    all += machine.energyStorage().stored();
                }
            }
            for (Liar liar : liars.values()) {
                all += liar.stored();
            }
            return all;
        }

        /** What is where, but for energy: a bank leaks. */
        private String contents() {
            StringBuilder all = new StringBuilder();
            for (BlockPos at : holders) {
                all.append(short_(at)).append(' ').append(at(at)).append(' ');
            }
            return all.toString();
        }

        private void check(String when) {
            Tally now = count();
            if (!now.equals(expected)) {
                fail(when, now.since(expected));
                return;
            }
            long there = energy();
            if (there > energy) {
                fail(when, "FE out of nothing: " + energy + " -> " + there);
            }
            energy = there;
            String sum = network == null ? null : PadKindTests.wrongSum(level, network);
            if (sum != null) {
                fail(when, sum);
            }
            String schedule = LinkNetworkManager.get(level.getServer()).wrongSchedule();
            if (schedule != null) {
                fail(when, schedule);
            }
        }

        /** What the pads have worked out of themselves, after something about them was changed. */
        private void checkMemory(String when) {
            for (BlockPos at : lanes) {
                if (level.getBlockEntity(at) instanceof LogicPadBlockEntity pads) {
                    for (PadFace face : pads.faces()) {
                        String memory = PadLifecycleTests.wrongMemory(face, level.registryAccess());
                        if (memory != null) {
                            fail(when, memory);
                        }
                    }
                }
            }
        }

        private void note(int now, String what) {
            last.addLast(now + " " + what);
            if (last.size() > 8) {
                last.removeFirst();
            }
        }

        private void fail(String when, String what) {
            wrong = "pads, seed " + seed + ", " + when + ": " + what + "; the last: " + String.join(" | ", last);
            for (BlockPos at : holders) {
                String was = held.getOrDefault(at, "");
                String is = at(at).toString();
                if (!was.equals(is)) {
                    wrong += "; " + short_(at) + " " + level.getBlockState(at) + " " + was + " -> " + is;
                }
            }
            wrong += "; all of it: " + contents() + describe();
        }

        private String describe() {
            StringBuilder all = new StringBuilder();
            for (BlockPos at : holders) {
                all.append(short_(at)).append('=').append(liars.containsKey(at) ? liars.get(at)
                        : level.getBlockState(at).getBlock().getDescriptionId()).append(' ');
            }
            for (BlockPos at : lanes) {
                if (!(level.getBlockEntity(at) instanceof LogicPadBlockEntity pad)) {
                    continue;
                }
                for (PadFace face : pad.faces()) {
                    all.append(short_(at)).append(' ').append(face.direction()).append(face.paused() ? " paused" : "")
                            .append(face.isPowered() ? " powered" : "").append(" [");
                    for (int channel = 0; channel < CHANNELS; channel++) {
                        for (TransferKind kind : TransferKind.listed()) {
                            all.append(settings(face, channel, kind));
                        }
                    }
                    all.append("] ");
                }
            }
            return all.toString();
        }

        /** What a pad does with one kind on one channel, in short; nothing for one that does nothing. */
        private static String settings(PadFace face, int channel, TransferKind kind) {
            PadChannel link = face.link(channel, kind);
            if (!link.insertEnabled() && !link.extractEnabled()) {
                return "";
            }
            StringBuilder all = new StringBuilder(channel + " " + kind);
            if (link.insertEnabled()) {
                all.append(" In ").append(link.redstoneMode(PadAction.IN));
            }
            if (link.extractEnabled()) {
                all.append(" Out ").append(link.redstoneMode(PadAction.OUT));
            }
            all.append(" keep ").append(link.keep(PadAction.IN)).append(" and ").append(link.keep(PadAction.OUT)).append(" amount ").append(link.amount()).append(" prio ").append(link.priority())
                    .append(" delay ").append(link.delayTicks()).append(' ').append(link.distribution(PadAction.OUT));
            int slot = PadFace.filterSlot(channel, kind);
            for (FilterContents.Entry entry : slot < 0 ? List.<FilterContents.Entry>of() : FilterItem.contents(face.filterHandler().getStackInSlot(slot)).entries()) {
                all.append(entry.blacklist() ? " deny " : " allow ").append(kind == TransferKind.ITEM ? entry.item() : entry.fluid())
                        .append(entry.receive() ? "" : " not in").append(entry.send() ? "" : " not out");
            }
            return all.append("; ").toString();
        }

        private BlockPos pick(List<BlockPos> from) {
            return from.get(random.nextInt(from.size()));
        }

        private String short_(BlockPos at) {
            BlockPos from = helper.absolutePos(corner);
            return (at.getX() - from.getX()) + "," + (at.getY() - from.getY()) + "," + (at.getZ() - from.getZ());
        }
    }
}
