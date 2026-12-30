package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.SpawnerSiphonBlockEntity;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.SpawnerSiphonMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests for the generator that repurposes a mob spawner.
 *
 * <p>Two promises carry this machine. The first is that its rate comes from the spawner rather
 * than from numbers written down in our code — that is what lets a spawner another mod has
 * upgraded pay more without any integration. The second is that the arrangement is reversible:
 * take the siphon off and the spawner has to work again.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SpawnerSiphonTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos SIPHON = new BlockPos(2, 1, 2);
    private static final BlockPos SPAWNER = new BlockPos(3, 1, 2);

    /** Matches the config default. */
    private static final int FE_PER_SPAWN = 50_000;

    /** Vanilla's own defaults, which are what a freshly placed spawner reports. */
    private static final int VANILLA_SPAWN_COUNT = 4;
    private static final int VANILLA_MIN_DELAY = 200;
    private static final int VANILLA_AVERAGE_DELAY = 500;

    private SpawnerSiphonTests() {
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void readsItsRateOffTheSpawner(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPAWNER, Blocks.SPAWNER);
                    helper.setBlock(SIPHON, ModBlocks.SPAWNER_SIPHON.get());
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    SpawnerSiphonBlockEntity siphon = siphon(helper);
                    helper.assertTrue(siphon.hasSpawner(), "it should have found the spawner beside it");
                    helper.assertValueEqual(siphon.spawnCount(), VANILLA_SPAWN_COUNT,
                            "the mob count comes from the spawner");
                    helper.assertValueEqual(siphon.averageDelay(), VANILLA_AVERAGE_DELAY,
                            "and so does the delay between attempts");
                    helper.assertValueEqual(siphon.ratedEnergyPerTick(),
                            FE_PER_SPAWN * VANILLA_SPAWN_COUNT / VANILLA_AVERAGE_DELAY,
                            "a vanilla spawner should be rated at 400 FE/t");
                    helper.assertTrue(siphon.energyStorage().getEnergyStored() > 0,
                            "and it should already be filling its buffer");
                })
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void holdsTheSpawnerShutWhileItRuns(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPAWNER, Blocks.SPAWNER);
                    helper.setBlock(SIPHON, ModBlocks.SPAWNER_SIPHON.get());
                })
                .thenIdle(10)
                .thenExecute(() -> helper.assertValueEqual(spawnerDelay(helper), siphon(helper).suppressedDelay(),
                        "the countdown should have been pushed out of reach"))
                // Long enough that an unsuppressed spawner would have fired several times over.
                .thenIdle(120)
                .thenExecute(() -> helper.assertTrue(spawnerDelay(helper) > VANILLA_MIN_DELAY / 4,
                        "each reading has to push the countdown back out again"))
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void givesTheSpawnerBackWhenItIsBroken(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPAWNER, Blocks.SPAWNER);
                    helper.setBlock(SIPHON, ModBlocks.SPAWNER_SIPHON.get());
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(spawnerDelay(helper) > VANILLA_MIN_DELAY / 2,
                            "it should be suppressed before we break it");
                    helper.setBlock(SIPHON, Blocks.AIR);
                })
                .thenExecute(() -> helper.assertValueEqual(spawnerDelay(helper), VANILLA_MIN_DELAY,
                        "breaking the siphon must hand the spawner back, not leave it dead"))
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aBetterSpawnerPaysBetter(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPAWNER, Blocks.SPAWNER);
                    helper.setBlock(SIPHON, ModBlocks.SPAWNER_SIPHON.get());
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertValueEqual(siphon(helper).ratedEnergyPerTick(),
                            FE_PER_SPAWN * VANILLA_SPAWN_COUNT / VANILLA_AVERAGE_DELAY,
                            "vanilla is the baseline");
                    // Exactly what an upgrade from another mod does: raise the spawner's own numbers.
                    SpawnerBlockEntity spawner = spawner(helper);
                    BaseSpawner base = spawner.getSpawner();
                    CompoundTag tag = base.save(new CompoundTag());
                    tag.putShort("SpawnCount", (short) (VANILLA_SPAWN_COUNT * 2));
                    base.load(null, spawner.getBlockPos(), tag);
                })
                .thenIdle(50)
                .thenExecute(() -> helper.assertValueEqual(siphon(helper).ratedEnergyPerTick(),
                        FE_PER_SPAWN * VANILLA_SPAWN_COUNT * 2 / VANILLA_AVERAGE_DELAY,
                        "twice the mobs must be worth twice the power, with no code that knows why"))
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void generatesNothingWithoutASpawner(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(SIPHON, ModBlocks.SPAWNER_SIPHON.get()))
                .thenIdle(60)
                .thenExecute(() -> {
                    SpawnerSiphonBlockEntity siphon = siphon(helper);
                    helper.assertTrue(!siphon.hasSpawner(), "there is nothing to tap");
                    helper.assertValueEqual(siphon.generatedEnergyPerTick(), 0, "so it earns nothing");
                    helper.assertValueEqual(siphon.energyStorage().getEnergyStored(), 0, "and stores nothing");
                })
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void menuReportsTheSpawnerToTheScreen(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPAWNER, Blocks.SPAWNER);
                    helper.setBlock(SIPHON, ModBlocks.SPAWNER_SIPHON.get());
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    SpawnerSiphonBlockEntity siphon = siphon(helper);
                    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    SpawnerSiphonMenu menu = new SpawnerSiphonMenu(1, player.getInventory(), siphon);

                    helper.assertTrue(menu.hasSpawner(), "the screen should see the spawner");
                    // Measured (machine/EnergyMeter): what the last tick brought.
                    helper.assertValueEqual(menu.energyPerTick(), siphon.displayedEnergyRate(),
                            "and what the siphon made on the last tick");
                    helper.assertTrue(menu.energyPerTick() > 0 && menu.energyPerTick() <= siphon.ratedEnergyPerTick(),
                            "a siphon ten ticks on a spawner shows " + menu.energyPerTick() + " FE/t against a rating of "
                                    + siphon.ratedEnergyPerTick());
                    helper.assertValueEqual(menu.spawnCount(), VANILLA_SPAWN_COUNT, "and the mob count");
                    helper.assertValueEqual(menu.averageDelay(), VANILLA_AVERAGE_DELAY, "and the delay");

                    // It taps a spawner rather than burning anything, so there is no speed to buy.
                    helper.assertValueEqual(menu.upgradeSlotCount(), 1, "one upgrade slot, not four");
                    helper.assertValueEqual(siphon.maxUpgrades(UpgradeType.SPEED), 0,
                            "speed upgrades would conjure spawns that never happened");
                })
                .thenSucceed();
    }

    /**
     * Six siphons round one spawner share it: together they make what one makes alone, never six
     * times that. Each used to read the whole spawner, and one spawner in a cage of siphons was
     * worth six.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void sixSiphonsOnOneSpawnerShareOneSpawnersWorth(GameTestHelper helper) {
        List<BlockPos> around = new ArrayList<>();
        for (Direction side : Direction.values()) {
            around.add(SPAWNER.relative(side));
        }
        int alone = FE_PER_SPAWN * VANILLA_SPAWN_COUNT / VANILLA_AVERAGE_DELAY;
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPAWNER, Blocks.SPAWNER);
                    for (BlockPos at : around) {
                        helper.setBlock(at, ModBlocks.SPAWNER_SIPHON.get());
                    }
                })
                .thenIdle(150)
                .thenExecute(() -> {
                    int total = 0;
                    for (BlockPos at : around) {
                        SpawnerSiphonBlockEntity siphon = (SpawnerSiphonBlockEntity) helper.getBlockEntity(at);
                        helper.assertTrue(siphon.hasSpawner() && siphon.ratedEnergyPerTick() > 0,
                                "every siphon works the spawner, " + at.toShortString() + " too");
                        total += siphon.ratedEnergyPerTick();
                    }
                    helper.assertTrue(total <= alone, "six siphons make " + total + " FE/t; one alone makes " + alone);
                    helper.assertTrue(total >= alone - around.size(), "and between them all of it, not " + total);
                })
                .thenSucceed();
    }

    /**
     * With a full buffer a siphon looks at its spawner only as often as an idle machine looks for work, and a pack
     * may make that ten seconds: the spawner had counted down by then and spawned. Its countdown is run here by
     * hand, since the game runs it only with a player near.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 700, batch = "a siphon that looks seldom")
    public static void aFullSiphonHoldsItsSpawnerHoweverSeldomItLooks(GameTestHelper helper) {
        int shipped = ServerConfig.idleRecheckTicks();
        int[] ran = {0};
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.IDLE_RECHECK_TICKS.set(200);
                    ServerConfig.invalidate();
                    helper.setBlock(SPAWNER, Blocks.SPAWNER);
                    helper.setBlock(SIPHON, ModBlocks.SPAWNER_SIPHON.get());
                    siphon(helper).energyStorage().setEnergy(siphon(helper).energyStorage().capacity());
                })
                .thenIdle(10)
                .thenExecuteFor(500, () -> {
                    if (ran[0] >= 0 && countDown(helper) <= 0) {
                        ran[0] = -1 - ran[0];
                    } else if (ran[0] >= 0) {
                        ran[0]++;
                    }
                })
                .thenExecute(() -> {
                    ServerConfig.IDLE_RECHECK_TICKS.set(shipped);
                    ServerConfig.invalidate();
                    helper.assertTrue(siphon(helper).hasSpawner(), "the rig: a siphon at its spawner");
                    helper.assertTrue(ran[0] > 0, "a full siphon let its spawner spawn after " + (-1 - ran[0]) + " ticks");
                })
                .thenSucceed();
    }

    /** One tick of the spawner's own countdown; what is left of it. */
    private static int countDown(GameTestHelper helper) {
        SpawnerBlockEntity spawner = spawner(helper);
        CompoundTag tag = spawner.getSpawner().save(new CompoundTag());
        short left = (short) (tag.getShort("Delay") - 1);
        tag.putShort("Delay", left);
        spawner.getSpawner().load(null, spawner.getBlockPos(), tag);
        return left;
    }

    private static int spawnerDelay(GameTestHelper helper) {
        return spawner(helper).getSpawner().save(new CompoundTag()).getShort("Delay");
    }

    private static SpawnerBlockEntity spawner(GameTestHelper helper) {
        if (helper.getBlockEntity(SPAWNER) instanceof SpawnerBlockEntity spawner) {
            return spawner;
        }
        throw new GameTestAssertException("no spawner at " + SPAWNER);
    }

    private static SpawnerSiphonBlockEntity siphon(GameTestHelper helper) {
        if (helper.getBlockEntity(SIPHON) instanceof SpawnerSiphonBlockEntity siphon) {
            return siphon;
        }
        throw new GameTestAssertException("no spawner siphon at " + SIPHON);
    }
}
