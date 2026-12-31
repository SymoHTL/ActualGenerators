package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.SurgeBankMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Tests for the battery.
 *
 * <p>The two things that could quietly go wrong here are both about arithmetic rather than
 * behaviour: banks sharing a charge must never create or destroy any of it, and the leak must
 * only bite a bank that is genuinely idle. Both are checked against exact totals.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SurgeBankTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos BANK = new BlockPos(2, 1, 2);
    private static final BlockPos NEIGHBOUR = new BlockPos(3, 1, 2);

    /** Matches the config defaults. */
    private static final int LEAK_IDLE_TICKS = 100;
    private static final String SELDOM = "surge_bank_seldom";

    private SurgeBankTests() {
    }

    /**
     * The FE/t a bank's window shows is what went into it less what came out of it on that tick,
     * and nought on a tick nothing passed, as other mods show it. Until 2026-12-19 it was the
     * change over the bank's idle interval, a second, so a bank nothing reached any more went on
     * showing a rate. Its leak has a line of its own and is no part of the figure.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void theFigureABankShowsIsWhatPassedOnThatTick(GameTestHelper helper) {
        helper.setBlock(BANK, ModBlocks.SURGE_BANK.get());
        SurgeBankBlockEntity bank = bank(helper);
        bank.energyStorage().setEnergy(bank.energyStorage().capacity() / 2);
        int in = 1_234;
        int out = 300;
        int[] step = {0};
        long[] before = new long[1];
        int[] leaking = new int[1];
        List<String> wrong = new ArrayList<>();
        helper.startSequence()
                .thenIdle(3)
                .thenExecuteFor(40, () -> {
                    // A step runs after the tick's block entities: nothing has passed on this tick yet.
                    shows(wrong, bank, 0, "on a tick nothing has passed on");
                    switch (step[0]++ % 4) {
                        case 0 -> {
                            bank.energyStorage().receiveEnergy(in, false);
                            shows(wrong, bank, in, "after it took " + in + " FE on that tick");
                        }
                        case 1 -> {
                            bank.energyStorage().extractEnergy(out, false);
                            shows(wrong, bank, -out, "after it gave " + out + " FE on that tick");
                        }
                        case 2 -> {
                            bank.energyStorage().receiveEnergy(in, false);
                            bank.energyStorage().extractEnergy(out, false);
                            shows(wrong, bank, in - out, "after it took " + in + " FE and gave " + out + " on that tick");
                        }
                        default -> {
                        }
                    }
                })
                .thenExecute(() -> {
                    helper.assertTrue(wrong.isEmpty(), "the FE/t a Surge Bank shows is not what passed on that tick "
                            + "(SurgeBankBlockEntity.displayedEnergyRate): " + wrong);
                    before[0] = bank.energyStorage().stored();
                })
                .thenExecuteFor(LEAK_IDLE_TICKS + 80, () -> leaking[0] += bank.displayedEnergyRate() != 0 ? 1 : 0)
                .thenExecute(() -> {
                    long leaked = before[0] - bank.energyStorage().stored();
                    helper.assertTrue(leaked > 0, "the rig: a bank left alone for " + (LEAK_IDLE_TICKS + 80)
                            + " ticks leaked nothing, so the reading of its figure while it leaks read nothing");
                    helper.assertTrue(leaking[0] == 0, String.format(Locale.ROOT,
                            "a bank nothing reached leaked %,d FE and showed a figure other than nought on %d ticks: "
                                    + "the leak has its own line in the window, the FE/t figure is what passes",
                            leaked, leaking[0]));
                })
                .thenSucceed();
    }

    /**
     * What a store held when it was loaded, or brought along on its own item, did not pass on the tick it came: the first
     * FE after a load showed as the whole charge of a bank on that tick.
     */
    @GameTest(template = PLATFORM)
    public static void aChargeThatWasThereIsNoFePassing(GameTestHelper helper) {
        helper.setBlock(BANK, ModBlocks.SURGE_BANK.get());
        SurgeBankBlockEntity bank = bank(helper);
        bank.energyStorage().setEnergy(bank.energyStorage().capacity() / 2);
        BlockPos beside = BANK.above();
        helper.setBlock(beside, ModBlocks.FLUX_VAULT.get());
        if (!(helper.getBlockEntity(beside) instanceof FluxVaultBlockEntity vault)) {
            throw new GameTestAssertException("the rig: no Flux Vault at " + beside);
        }
        ItemStack item = ModBlocks.FLUX_VAULT.toStack();
        item.set(ModDataComponents.ENERGY.get(), 5_000_000L);
        List<String> wrong = new ArrayList<>();
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> Saves.reload(helper, BANK))
                .thenIdle(2)
                .thenExecute(() -> {
                    // After the tick's block entities, so what passes now is what is shown now.
                    SurgeBankBlockEntity loaded = bank(helper);
                    helper.assertTrue(loaded != bank && loaded.energyStorage().stored() > 100, "the rig: the bank was loaded with its charge");
                    shows(wrong, loaded, 0, "just loaded");
                    loaded.energyStorage().receiveEnergy(100, false);
                    shows(wrong, loaded, 100, "loaded with half its charge and given 100 FE");
                    vault.applyComponentsFromItemStack(item);
                    helper.assertTrue(vault.energyStorage().stored() == 5_000_000L, "the rig: the vault has the charge of its item, not "
                            + vault.energyStorage().stored());
                    if (vault.displayedEnergyRate() != 0) {
                        wrong.add("a Flux Vault laid with 5,000,000 FE in its item shows " + vault.displayedEnergyRate() + " FE/t");
                    }
                    helper.assertTrue(wrong.isEmpty(), "a charge that was there counts as FE passing: " + wrong);
                })
                .thenSucceed();
    }

    private static void shows(List<String> wrong, SurgeBankBlockEntity bank, int expected, String when) {
        int shown = bank.displayedEnergyRate();
        if (shown != expected && wrong.size() < 6) {
            wrong.add(String.format(Locale.ROOT, "%s it shows %,d FE/t and not %,d", when, shown, expected));
        }
    }

    @GameTest(template = PLATFORM)
    public static void handsPowerBackInOneEnormousGulp(GameTestHelper helper) {
        helper.setBlock(BANK, ModBlocks.SURGE_BANK.get());
        SurgeBankBlockEntity bank = bank(helper);
        bank.energyStorage().setEnergy(bank.energyStorage().getMaxEnergyStored());

        helper.assertTrue(bank.energyStorage().getMaxEnergyStored() >= 1_000_000,
                "a bank is meant to be big, got " + bank.energyStorage().getMaxEnergyStored());

        Direction front = helper.getBlockState(BANK).getValue(MachineBlock.FACING);
        IEnergyStorage out = face(helper, front);
        helper.assertTrue(out != null && out.canExtract(), "the front face should hand power out");
        helper.assertTrue(out.extractEnergy(Integer.MAX_VALUE, true) >= 10_000,
                "and in a gulp, not a machine-sized trickle");

        IEnergyStorage in = face(helper, front.getOpposite());
        helper.assertTrue(in != null && in.canReceive(), "the other faces should take power in");
        helper.assertTrue(!in.canExtract(), "an input face must not double as an output");

        helper.assertTrue(helper.getLevel().getCapability(
                        Capabilities.ItemHandler.BLOCK, helper.absolutePos(BANK), front) == null,
                "a battery has no inventory to expose");

        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void takesEnergyUpgradesAndNothingElse(GameTestHelper helper) {
        helper.setBlock(BANK, ModBlocks.SURGE_BANK.get());
        SurgeBankBlockEntity bank = bank(helper);

        IItemHandler upgrades = bank.upgradeInventory();
        helper.assertTrue(upgrades.isItemValid(UpgradeType.ENERGY.ordinal(),
                        new ItemStack(ModItems.ENERGY_UPGRADE.get())),
                "energy upgrades raise both its buffer and its throughput");

        // It converts nothing, so there is no speed to buy and no batch to enlarge.
        for (UpgradeType refused : new UpgradeType[]{UpgradeType.SPEED, UpgradeType.OVERCLOCK, UpgradeType.STACK}) {
            ItemStack upgrade = ModItems.upgradeItem(refused).toStack();
            helper.assertTrue(!upgrades.isItemValid(refused.ordinal(), upgrade),
                    refused + " should be refused by a block that only holds power");
            helper.assertValueEqual(bank.maxUpgrades(refused), 0, refused + " should count for nothing");
        }

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SurgeBankMenu menu = new SurgeBankMenu(1, player.getInventory(), bank);
        helper.assertValueEqual(menu.upgradeSlotCount(), 1, "so the screen shows one slot");
        helper.assertTrue(!menu.hasRamp(), "and no ramp bar that could never move");

        helper.succeed();
    }

    /**
     * Two banks side by side end up holding the same amount, and the total is exactly what went
     * in. Sharing that rounds in its own favour would be a duplication bug in a battery.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void banksThatTouchPoolWhatTheyHold(GameTestHelper helper) {
        int charge = 1_000_000;
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(BANK, ModBlocks.SURGE_BANK.get());
                    helper.setBlock(NEIGHBOUR, ModBlocks.SURGE_BANK.get());
                    bank(helper).energyStorage().setEnergy(charge);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    int mine = bank(helper).energyStorage().getEnergyStored();
                    int theirs = neighbour(helper).energyStorage().getEnergyStored();

                    helper.assertValueEqual(mine + theirs, charge,
                            "sharing must move a charge, never mint or lose one");
                    helper.assertTrue(Math.abs(mine - theirs) <= 1,
                            "and the two should have evened out, got " + mine + " and " + theirs);
                })
                .thenSucceed();
    }

    /**
     * Upgrades taken out leave a bank with more than it holds now, and that stays in it: what a full one
     * beside it had no room for came back to a bank that had none either, and was gone.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aBankOverItsCapacityLosesNothingToAFullOne(GameTestHelper helper) {
        int slot = UpgradeType.ENERGY.ordinal();
        long[] all = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(BANK, ModBlocks.SURGE_BANK.get());
                    helper.setBlock(NEIGHBOUR, ModBlocks.SURGE_BANK.get());
                    MachineEnergyStorage over = bank(helper).energyStorage();
                    MachineEnergyStorage full = neighbour(helper).energyStorage();
                    long plain = over.capacity();
                    bank(helper).upgradeInventory().insertItem(slot, new ItemStack(ModItems.ENERGY_UPGRADE.get(), 16), false);
                    over.setEnergy(over.capacity());
                    full.setEnergy(full.capacity());
                    all[0] = over.stored() + full.stored();
                    bank(helper).upgradeInventory().extractItem(slot, 64, false);
                    helper.assertTrue(over.capacity() == plain && over.stored() > 2 * plain && full.isFull(),
                            "the rig: " + over.stored() + " FE in a bank for " + over.capacity() + ", beside a full one");
                })
                .thenIdle(60)
                .thenExecute(() -> helper.assertValueEqual(bank(helper).energyStorage().stored() + neighbour(helper).energyStorage().stored(),
                        all[0], "the FE in a bank that holds more than its capacity and a full one beside it"))
                .thenSucceed();
    }

    /** Shutting a bank's faces takes it out of the pool, which is how a wall gets split up. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aBankWithItsFacesShutKeepsItsChargeToItself(GameTestHelper helper) {
        apart(helper, BANK);
    }

    /** The empty one shut and the full one open: the same, for a shut face lets nothing in either. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aBankWithItsFacesShutIsNotFilledFromBeside(GameTestHelper helper) {
        apart(helper, NEIGHBOUR);
    }

    private static void apart(GameTestHelper helper, BlockPos shut) {
        int charge = 1_000_000;
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(BANK, ModBlocks.SURGE_BANK.get());
                    helper.setBlock(NEIGHBOUR, ModBlocks.SURGE_BANK.get());
                    SurgeBankBlockEntity bank = bank(helper);
                    for (RelativeSide side : RelativeSide.all()) {
                        (shut.equals(BANK) ? bank : neighbour(helper)).sideConfig().set(TransferKind.ENERGY, side, IoMode.DISABLED);
                    }
                    bank.energyStorage().setEnergy(charge);
                })
                .thenIdle(LEAK_IDLE_TICKS - 20)
                .thenExecute(() -> {
                    helper.assertValueEqual(bank(helper).energyStorage().getEnergyStored(), charge,
                            "a bank with nothing open should have shared nothing");
                    helper.assertValueEqual(neighbour(helper).energyStorage().getEnergyStored(), 0,
                            "and its neighbour should have received nothing");
                })
                .thenSucceed();
    }

    /**
     * The leak, which is the whole trade the block asks for: a bank being used loses nothing, a
     * bank left alone bleeds.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 500)
    public static void aQuietBankBleedsAndABusyOneDoesNot(GameTestHelper helper) {
        int charge = 1_000_000;
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(BANK, ModBlocks.SURGE_BANK.get());
                    bank(helper).energyStorage().setEnergy(charge);
                })
                .thenIdle(LEAK_IDLE_TICKS - 40)
                .thenExecute(() -> {
                    helper.assertValueEqual(bank(helper).energyStorage().getEnergyStored(), charge,
                            "a bank that has only just gone quiet has not started bleeding yet");
                    helper.assertTrue(!bank(helper).isLeaking(), "and does not claim to be");
                })
                .thenIdle(160)
                .thenExecute(() -> {
                    SurgeBankBlockEntity bank = bank(helper);
                    helper.assertTrue(bank.energyStorage().getEnergyStored() < charge,
                            "a bank left alone should have bled some off");
                    helper.assertTrue(bank.isLeaking(), "and should say so on the screen");
                    helper.assertTrue(bank.leakPerSecond() > 0, "with a figure to go with it");

                    // Touching it puts the clock back to the start.
                    bank.energyStorage().setEnergy(charge / 2);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    SurgeBankBlockEntity bank = bank(helper);
                    helper.assertTrue(!bank.isLeaking(), "a bank that was just used is not leaking");
                    helper.assertValueEqual(bank.energyStorage().getEnergyStored(), charge / 2,
                            "and has lost nothing since it was");
                })
                .thenSucceed();
    }

    /** A bank says what it loses a tick, and it loses it: a second's worth went every 21 ticks, or as seldom as the config had it look. */
    @GameTest(template = PLATFORM, timeoutTicks = 500)
    public static void aBankLosesASecondsWorthEverySecond(GameTestHelper helper) {
        leaksEverySecond(helper);
    }

    @GameTest(template = PLATFORM, timeoutTicks = 500, batch = SELDOM)
    public static void aBankLosesTheSameWhereMachinesSeldomLook(GameTestHelper helper) {
        ServerConfig.IDLE_RECHECK_TICKS.set(200);
        ServerConfig.invalidate();
        leaksEverySecond(helper);
    }

    @AfterBatch(batch = SELDOM)
    public static void machinesLookAsOftenAgain(ServerLevel level) {
        ServerConfig.IDLE_RECHECK_TICKS.set(ServerConfig.IDLE_RECHECK_TICKS.getDefault());
        ServerConfig.invalidate();
    }

    private static void leaksEverySecond(GameTestHelper helper) {
        helper.setBlock(BANK, ModBlocks.SURGE_BANK.get());
        bank(helper).energyStorage().setEnergy(1_000_000);
        List<Long> lostAt = new ArrayList<>();
        long[] before = {1_000_000};
        helper.onEachTick(() -> {
            long now = bank(helper).energyStorage().stored();
            if (now < before[0]) {
                lostAt.add(helper.getTick());
                before[0] = now;
            }
        });
        helper.startSequence()
                .thenIdle(LEAK_IDLE_TICKS + 200)
                .thenExecute(() -> {
                    helper.assertTrue(lostAt.size() >= 8, "a bank left alone for ten seconds lost something " + lostAt.size() + " times");
                    for (int at = 1; at < lostAt.size(); at++) {
                        helper.assertValueEqual(lostAt.get(at) - lostAt.get(at - 1), 20L, "ticks between two times it lost a second's worth");
                    }
                })
                .thenSucceed();
    }

    private static IEnergyStorage face(GameTestHelper helper, Direction side) {
        return helper.getLevel().getCapability(
                Capabilities.EnergyStorage.BLOCK, helper.absolutePos(BANK), side);
    }

    private static SurgeBankBlockEntity bank(GameTestHelper helper) {
        return bankAt(helper, BANK);
    }

    private static SurgeBankBlockEntity neighbour(GameTestHelper helper) {
        return bankAt(helper, NEIGHBOUR);
    }

    private static SurgeBankBlockEntity bankAt(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof SurgeBankBlockEntity bank) {
            return bank;
        }
        throw new GameTestAssertException("no surge bank at " + pos);
    }

    /**
     * Banks that touch are one pool: a pad that takes out of one and a pad that puts into the next sent the pool to itself, and as
     * the nearest place with room it was served before a machine farther off, which got nothing.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aPoolSendsNothingToItself(GameTestHelper helper) {
        List<BlockPos> blocks = List.of(LogicPadTests.SOURCE, LogicPadTests.NEAR, LogicPadTests.FAR);
        List<BlockPos> pads = List.of(LogicPadTests.SOURCE_PAD, LogicPadTests.NEAR_PAD, LogicPadTests.FAR_PAD);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(LogicPadTests.SOURCE, ModBlocks.SURGE_BANK.get());
                    helper.setBlock(LogicPadTests.NEAR, ModBlocks.SURGE_BANK.get());
                    helper.setBlock(LogicPadTests.FAR, ModBlocks.RESONANCE_CRUSHER.get());
                    blocks.forEach(at -> LogicPadTests.openEnergy(LogicPadTests.machine(helper, at)));
                    bankAt(helper, LogicPadTests.SOURCE).energyStorage().setEnergy(1_000_000);
                    pads.forEach(at -> LogicPadTests.pad(helper, at, Direction.NORTH));
                    LogicPadTests.linkAll(helper, pads.toArray(BlockPos[]::new));
                    for (BlockPos at : pads) {
                        PadChannel channel = LogicPadTests.face(helper, at).link(4, TransferKind.ENERGY);
                        channel.setRole(at != LogicPadTests.SOURCE_PAD, at == LogicPadTests.SOURCE_PAD);
                        channel.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    }
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(bankAt(helper, LogicPadTests.NEAR).energyStorage().stored() > 100_000, "the rig: the two banks are a pool");
                    helper.assertTrue(LogicPadTests.machine(helper, LogicPadTests.FAR).energyStorage().stored() > 0,
                            "a pool with a pad on two of its banks sends its FE to itself, and the machine farther off gets none");
                })
                .thenSucceed();
    }

    /** Two side by side share what one of them lost, and that share started both their clocks again: they hardly leaked. */
    @GameTest(template = PLATFORM, timeoutTicks = 800)
    public static void banksSideBySideLeakLikeOneAlone(GameTestHelper helper) {
        BlockPos alone = new BlockPos(0, 1, 0);
        int charge = 1_000_000;
        helper.startSequence()
                .thenExecute(() -> {
                    for (BlockPos at : List.of(BANK, NEIGHBOUR, alone)) {
                        helper.setBlock(at, ModBlocks.SURGE_BANK.get());
                        bankAt(helper, at).energyStorage().setEnergy(charge);
                    }
                })
                .thenIdle(600)
                .thenExecute(() -> {
                    long one = charge - bankAt(helper, alone).energyStorage().stored();
                    long two = 2L * charge - bank(helper).energyStorage().stored() - neighbour(helper).energyStorage().stored();
                    helper.assertTrue(one > 0, "the rig: a bank alone leaks");
                    helper.assertTrue(two >= one * 3 / 2, "in the same time two side by side lost " + two + " FE and one alone " + one);
                })
                .thenSucceed();
    }

    /** What goes into one of them is use of all of them, the far end of the row included. */
    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void aRowOfBanksInUseLosesNothing(GameTestHelper helper) {
        int banks = 5;
        long[] all = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    for (int x = 0; x < banks; x++) {
                        helper.setBlock(new BlockPos(x, 1, 2), ModBlocks.SURGE_BANK.get());
                        bankAt(helper, new BlockPos(x, 1, 2)).energyStorage().setEnergy(1_000_000);
                    }
                    all[0] = banks * 1_000_000L;
                })
                .thenExecuteFor(800, () -> all[0] += bankAt(helper, new BlockPos(0, 1, 2)).energyStorage().generate(1))
                .thenExecute(() -> {
                    long now = 0;
                    for (int x = 0; x < banks; x++) {
                        now += bankAt(helper, new BlockPos(x, 1, 2)).energyStorage().stored();
                    }
                    helper.assertValueEqual(now, all[0], "the FE in a row of banks that one FE a tick goes into");
                })
                .thenSucceed();
    }

    /**
     * However two of them stand to each other, beside or on top: a bank whose front (its output) looks at the other pushed
     * back at once what that one had just shared with it. The two traded the same FE for good, never went quiet and so never
     * leaked. With little in them the bank that pushed stood empty between two passes, and a machine on its other output got
     * nothing.
     */
    @GameTest(template = "field", timeoutTicks = 800)
    public static void twoBanksArePooledHoweverTheyFace(GameTestHelper helper) {
        int charge = 1_000_000;
        BlockPos alone = new BlockPos(1, 10, 1);
        List<BlockPos> firsts = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(alone, ModBlocks.SURGE_BANK.get());
                    bankAt(helper, alone).energyStorage().setEnergy(charge);
                    for (Direction one : Direction.Plane.HORIZONTAL) {
                        for (Direction other : Direction.Plane.HORIZONTAL) {
                            for (Direction beside : List.of(Direction.EAST, Direction.UP)) {
                                BlockPos at = new BlockPos(1 + 4 * one.get2DDataValue(), beside == Direction.UP ? 6 : 2, 1 + 4 * other.get2DDataValue());
                                firsts.add(at);
                                helper.setBlock(at, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, one));
                                helper.setBlock(at.relative(beside), ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, other));
                                bankAt(helper, at).energyStorage().setEnergy(charge);
                                bankAt(helper, at.relative(beside)).energyStorage().setEnergy(charge);
                            }
                        }
                    }
                })
                .thenIdle(600)
                .thenExecute(() -> {
                    long lost = charge - bankAt(helper, alone).energyStorage().stored();
                    helper.assertTrue(lost > 0, "the rig: a bank alone leaks");
                    List<String> wrong = new ArrayList<>();
                    for (BlockPos at : firsts) {
                        Direction beside = at.getY() == 6 ? Direction.UP : Direction.EAST;
                        SurgeBankBlockEntity one = bankAt(helper, at);
                        SurgeBankBlockEntity other = bankAt(helper, at.relative(beside));
                        long here = one.energyStorage().stored();
                        long there = other.energyStorage().stored();
                        if (2L * charge - here - there < lost * 3 / 2 || Math.abs(here - there) > charge / 100) {
                            wrong.add(one.getBlockState().getValue(MachineBlock.FACING) + " and " + beside + " of it "
                                    + other.getBlockState().getValue(MachineBlock.FACING) + ": " + here + " and " + there);
                        }
                    }
                    helper.assertTrue(wrong.isEmpty(), "one alone lost " + lost + " of " + charge + "; " + wrong.size() + " pairs of "
                            + firsts.size() + " are no pool: " + wrong.subList(0, Math.min(8, wrong.size())));
                })
                .thenSucceed();
    }

    /**
     * A bank that a signal holds leaks all the same: a lever must not turn it into a store that loses nothing. Three
     * banks with the same charge, one for each redstone mode, and none of them has a signal.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 500)
    public static void aBankHeldByRedstoneLeaksLikeAnyOther(GameTestHelper helper) {
        int charge = 1_000_000;
        List<BlockPos> banks = List.of(new BlockPos(0, 1, 0), new BlockPos(2, 1, 0), new BlockPos(4, 1, 0));
        helper.startSequence()
                .thenExecute(() -> {
                    for (RedstoneMode mode : RedstoneMode.values()) {
                        BlockPos at = banks.get(mode.ordinal());
                        helper.setBlock(at, ModBlocks.SURGE_BANK.get());
                        bankAt(helper, at).setRedstoneMode(mode);
                        bankAt(helper, at).energyStorage().setEnergy(charge);
                    }
                })
                .thenIdle(LEAK_IDLE_TICKS + 100)
                .thenExecute(() -> {
                    long left = bankAt(helper, banks.getFirst()).energyStorage().stored();
                    helper.assertTrue(left < charge, "the rig: a bank left alone bleeds");
                    for (RedstoneMode mode : RedstoneMode.values()) {
                        SurgeBankBlockEntity bank = bankAt(helper, banks.get(mode.ordinal()));
                        helper.assertValueEqual(bank.energyStorage().stored(), left, "FE left in a bank set to " + mode);
                        helper.assertTrue(bank.isLeaking(), "and it says so, set to " + mode);
                        helper.assertValueEqual(bank.halt(), Halt.NONE, "what a bank set to " + mode + " says it waits for");
                    }
                })
                .thenSucceed();
    }

    /**
     * Redstone holds a machine's work and never what passes through its faces, and what two banks hand one another passes. However
     * they stand to each other and whichever of them is held, or both, a full one fills up the empty one beside it.
     */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void aBankHeldByRedstoneSharesLikeAnyOther(GameTestHelper helper) {
        int charge = 1_000_000;
        List<BlockPos> fulls = new ArrayList<>();
        List<Direction> besides = new ArrayList<>();
        List<String> names = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    for (int held = 1; held <= 3; held++) {
                        for (Direction beside : List.of(Direction.EAST, Direction.UP)) {
                            int height = 2 + 3 * (besides.size() / 16);
                            for (Direction one : Direction.Plane.HORIZONTAL) {
                                for (Direction other : Direction.Plane.HORIZONTAL) {
                                    BlockPos at = new BlockPos(1 + 4 * one.get2DDataValue(), height, 1 + 4 * other.get2DDataValue());
                                    helper.setBlock(at, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, one));
                                    helper.setBlock(at.relative(beside), ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, other));
                                    bankAt(helper, at).setRedstoneMode((held & 1) != 0 ? RedstoneMode.WITH_SIGNAL : RedstoneMode.ALWAYS);
                                    bankAt(helper, at.relative(beside)).setRedstoneMode((held & 2) != 0 ? RedstoneMode.WITH_SIGNAL : RedstoneMode.ALWAYS);
                                    bankAt(helper, at).energyStorage().setEnergy(charge);
                                    fulls.add(at);
                                    besides.add(beside);
                                    names.add((held == 1 ? "the full one" : held == 2 ? "the empty one" : "both") + " held, " + one + " and " + beside
                                            + " of it " + other);
                                }
                            }
                        }
                    }
                })
                .thenIdle(300)
                .thenExecute(() -> {
                    List<String> wrong = new ArrayList<>();
                    for (int pair = 0; pair < fulls.size(); pair++) {
                        long here = bankAt(helper, fulls.get(pair)).energyStorage().stored();
                        long there = bankAt(helper, fulls.get(pair).relative(besides.get(pair))).energyStorage().stored();
                        if (Math.abs(here - there) > charge / 100 || here + there > charge || here + there < charge * 9L / 10) {
                            wrong.add(names.get(pair) + ": " + here + " and " + there);
                        }
                    }
                    helper.assertTrue(wrong.isEmpty(), wrong.size() + " pairs of " + fulls.size() + " do not share: "
                            + wrong.subList(0, Math.min(6, wrong.size())));
                })
                .thenSucceed();
    }
}
