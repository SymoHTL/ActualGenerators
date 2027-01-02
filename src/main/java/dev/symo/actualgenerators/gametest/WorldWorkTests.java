package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import dev.symo.actualgenerators.world.WorldWork;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * How much of the world a machine changes in one tick, counted in the world itself: what stood there after the tick before and
 * does not any more. Every machine that works an area is walked in every way it has of changing something, as fast as the best
 * upgrades make it, once with the server to itself and once among so many that each may do a single thing a tick. A machine that
 * asks for no share is red. In batches of their own: every machine on the server asks for the same share.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class WorldWorkTests {
    private static final String FIELD = "field";
    private static final BlockPos AT = new BlockPos(11, 3, 11);
    /** More than the most all of them may do together, so that a share is less than one. */
    private static final int OTHERS = 600;
    private static final int TICKS = 40;
    private static final String WHAT_IS_LEFT = "what a batch left over";

    private WorldWorkTests() {
    }

    /**
     * @param build  the world and the machine, both fresh
     * @param left   what there is to do, counted in the world
     * @param upkeep puts back what a tick took, for work that never ends
     */
    private record Way(String name, Runnable build, Supplier<? extends MachineBlockEntity> machine, IntSupplier left, Runnable upkeep) {
    }

    private static Way of(String name, EnergyBalanceTests.Rig rig, IntSupplier left) {
        return new Way(name, () -> {
            rig.surround().run();
            rig.place().run();
        }, rig.machine(), left, rig.upkeep());
    }

    private static List<Way> ways(GameTestHelper helper) {
        List<Way> ways = new ArrayList<>();
        Supplier<BlockShifterBlockEntity> shifter = () -> EnergyBalanceTests.at(helper, AT, BlockShifterBlockEntity.class);
        IntSupplier stones = () -> count(helper, state -> state.is(Blocks.STONE));
        ways.add(of("a Block Shifter that breaks", WorldMachineRigs.blockShifter(helper, AT), stones));
        Map<String, Supplier<ItemStack>> tools = new LinkedHashMap<>();
        tools.put("a pickaxe", () -> new ItemStack(Items.DIAMOND_PICKAXE));
        tools.put("a tool that takes it itself", () -> ShifterToolTests.tool(Items.DIAMOND_PICKAXE, ShifterToolTests.TAKES_IT_ITSELF));
        tools.put("a tool that takes nine", () -> ShifterToolTests.tool(Items.DIAMOND_PICKAXE, ShifterToolTests.TAKES_NINE));
        tools.put("a Tuning Drill", () -> GearRigs.fitted(GearTests.drill(TuningDrillItem.Mode.SINGLE, GearRigs.full(GearRigs.NICKEL)),
                GearRigs.module(GearModule.INDUCTION)));
        tools.put("a Tuning Drill on Face", () -> GearTests.drill(TuningDrillItem.Mode.FACE, GearRigs.full(GearRigs.NICKEL)));
        tools.forEach((name, tool) -> {
            EnergyBalanceTests.Rig breaking = WorldMachineRigs.blockShifter(helper, AT);
            ways.add(new Way("a Block Shifter with " + name, breaking.place(), breaking.machine(), stones, () -> {
                breaking.upkeep().run();
                ((IItemHandlerModifiable) shifter.get().toolHandler()).setStackInSlot(0, tool.get());
            }));
        });
        EnergyBalanceTests.Rig swapping = WorldMachineRigs.swappingShifter(helper, AT, Blocks.BRICKS);
        ways.add(new Way("a Block Shifter that swaps", swapping.place(), swapping.machine(), stones, () -> {
            swapping.upkeep().run();
            EnergyBalanceTests.empty(shifter.get().outputHandler());
            EnergyBalanceTests.fill(shifter.get().inputHandler(), Items.BRICKS);
        }));
        Runnable refill = () -> {
            sheet().forEach(pos -> helper.setBlock(pos, Blocks.AIR));
            EnergyBalanceTests.fill(shifter.get().inputHandler(), Items.BRICKS);
        };
        ways.add(new Way("a Block Shifter that places", () -> {
            WorldMachineRigs.put(helper, AT, ModBlocks.BLOCK_SHIFTER.get());
            WorldMachineRigs.setMode(shifter.get(), "place");
            shifter.get().setArea(WorldMachineRigs.sheet(2));
        }, shifter, () -> count(helper, BlockState::isAir), refill));

        Supplier<HarvesterBlockEntity> harvester = () -> EnergyBalanceTests.at(helper, AT, HarvesterBlockEntity.class);
        Runnable emptied = () -> EnergyBalanceTests.empty(harvester.get().outputHandler());
        ways.add(of("a Harvester on wheat", WorldMachineRigs.harvester(helper, AT, true),
                () -> count(helper, state -> state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state))));
        ways.add(new Way("a Harvester on bamboo", () -> {
            bamboo(helper, AT);
            WorldMachineRigs.put(helper, AT, ModBlocks.HARVESTER.get());
        }, harvester, () -> count(helper, state -> state.is(Blocks.BAMBOO)), emptied));
        ways.add(new Way("a Harvester on a tree", () -> {
            HarvesterTests.smallTree(helper, AT.offset(2, 0, 2), Blocks.OAK_LOG, Blocks.OAK_LEAVES);
            WorldMachineRigs.put(helper, AT, ModBlocks.HARVESTER.get());
        }, harvester, () -> count(helper, state -> state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)), emptied));
        ways.add(new Way("a Harvester that sows", () -> {
            squareTree(helper);
            WorldMachineRigs.put(helper, AT, ModBlocks.HARVESTER.get());
        }, harvester, () -> -count(helper, state -> state.is(BlockTags.SAPLINGS)), emptied));

        Supplier<PumpBlockEntity> pump = () -> EnergyBalanceTests.at(helper, AT, PumpBlockEntity.class);
        ways.add(new Way("a Pump that drains", () -> {
            WorldMachineRigs.pool(helper, AT, WorldMachineRigs.around(AT), Blocks.LAVA);
            WorldMachineRigs.put(helper, AT, ModBlocks.PUMP.get());
            WorldMachineRigs.setMode(pump.get(), "drain");
            pump.get().setArea(WorldMachineRigs.sheet(0));
        }, pump, () -> count(helper, state -> state.is(Blocks.LAVA) && state.getFluidState().isSource()),
                () -> pump.get().tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE)));
        ways.add(of("an Arc Pylon", WorldMachineRigs.arcPylon(helper, AT), () -> (int) helper.getEntities(EntityType.CREEPER)
                .stream().filter(mob -> mob.getHealth() >= mob.getMaxHealth()).count()));
        return ways;
    }

    private static List<BlockPos> sheet() {
        List<BlockPos> sheet = new ArrayList<>();
        BlockPos.betweenClosed(AT.offset(-2, 2, -2), AT.offset(2, 2, 2)).forEach(pos -> sheet.add(pos.immutable()));
        return sheet;
    }

    /** In the sheet a Block Shifter works, which for the others is as good a place to look as any, and in all the rest the rigs use. */
    private static int count(GameTestHelper helper, Predicate<BlockState> of) {
        boolean sheetOnly = helper.getBlockState(AT).is(ModBlocks.BLOCK_SHIFTER.get());
        int found = 0;
        for (BlockPos pos : sheetOnly ? sheet() : BlockPos.betweenClosed(AT.offset(-3, -1, -3), AT.offset(3, TALL + 1, 3))) {
            found += of.test(helper.getBlockState(pos)) ? 1 : 0;
        }
        return found;
    }

    /** Four trunks in a square, which four saplings make, and as few blocks as it takes to be a tree. */
    private static final List<BlockPos> SQUARE = List.of(AT.offset(2, 0, 2), AT.offset(3, 0, 2), AT.offset(2, 0, 3), AT.offset(3, 0, 3));

    private static void squareTree(GameTestHelper helper) {
        for (BlockPos foot : SQUARE) {
            helper.setBlock(foot.below(), Blocks.DIRT);
            helper.setBlock(foot, Blocks.DARK_OAK_LOG);
            helper.setBlock(foot.above(), Blocks.DARK_OAK_LOG);
            helper.setBlock(foot.above(2), Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
        }
    }

    private static final int TALL = 17;

    /** Nine columns beside the machine, as many as it cuts in one go. */
    private static void bamboo(GameTestHelper helper, BlockPos machine) {
        for (BlockPos foot : WorldMachineRigs.around(machine).subList(0, 9)) {
            helper.setBlock(foot.below(), Blocks.DIRT);
            for (int up = 0; up < TALL; up++) {
                helper.setBlock(foot.above(up), Blocks.BAMBOO);
            }
        }
    }

    private static void clear(GameTestHelper helper) {
        BlockPos.betweenClosed(AT.offset(-4, -2, -4), AT.offset(4, TALL + 1, 4)).forEach(pos -> helper.setBlock(pos.immutable(), Blocks.AIR));
        helper.getLevel().getEntitiesOfClass(Entity.class, AABB.encapsulatingFullBlocks(helper.absolutePos(AT.offset(-8, -4, -8)),
                helper.absolutePos(AT.offset(8, TALL + 4, 8))), one -> !(one instanceof Player)).forEach(Entity::discard);
    }

    /** What a tick did, and what the level needed for it. */
    private static final class Seen {
        int before;
        int most;
        int sum;
        long worked;
        int workedTicks;
        long rested;
        int restedTicks;
    }

    @GameTest(template = FIELD, timeoutTicks = 4_000, batch = "world_work")
    public static void noMachineTakesMoreThanItsShareOfATick(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        boolean[] crowded = new boolean[1];
        long[] began = new long[1];
        long[] took = new long[1];
        Consumer<ServerTickEvent.Pre> others = tick -> {
            for (int other = 0; crowded[0] && other < OTHERS; other++) {
                WorldWork.share(helper.getLevel().getServer().getTickCount());
            }
        };
        Consumer<LevelTickEvent.Pre> starts = tick -> began[0] = tick.getLevel() == helper.getLevel() ? System.nanoTime() : began[0];
        Consumer<LevelTickEvent.Post> ends = tick -> took[0] = tick.getLevel() == helper.getLevel() ? System.nanoTime() - began[0] : took[0];
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, others);
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Pre.class, starts);
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, ends);
        var sequence = helper.startSequence();
        for (Way way : ways(helper)) {
            // The code of the first rounds is cold: the last one with the server to itself is the one that is timed.
            for (int round = 0; round < 5; round++) {
                boolean among = round == 4;
                boolean timed = round == 3;
                Seen seen = new Seen();
                sequence.thenExecute(() -> {
                    clear(helper);
                    crowded[0] = among;
                    // A share goes by who asked in the tick before, and a machine works from its first tick on.
                }).thenIdle(2).thenExecute(() -> {
                    way.build().run();
                    EnergyBalanceTests.fit(way.machine().get(), true);
                    way.upkeep().run();
                    EnergyBalanceTests.prime(way.machine().get());
                    seen.before = way.left().getAsInt();
                }).thenExecuteFor(TICKS, () -> {
                    int did = seen.before - way.left().getAsInt();
                    seen.most = Math.max(seen.most, did);
                    seen.sum += did;
                    if (did > 0) {
                        seen.worked += took[0];
                        seen.workedTicks++;
                    } else {
                        seen.rested += took[0];
                        seen.restedTicks++;
                    }
                    way.upkeep().run();
                    EnergyBalanceTests.prime(way.machine().get());
                    seen.before = way.left().getAsInt();
                }).thenExecute(() -> {
                    if (among && seen.most > 1) {
                        wrong.add(way.name() + " did " + seen.most + " in a tick that had 1 for it");
                    } else if (among && seen.sum == 0) {
                        wrong.add(way.name() + " did nothing at all among many");
                    } else if (!among && seen.most <= 1) {
                        wrong.add("the rig: with the server to itself " + way.name() + " did only " + seen.most + " in a tick");
                    }
                    if (timed && seen.workedTicks > 0 && seen.restedTicks > 0) {
                        double each = (seen.worked - (double) seen.rested / seen.restedTicks * seen.workedTicks) / 1_000 / seen.sum;
                        ActualGenerators.LOGGER.info("[perf] {}: up to {} blocks or mobs in a tick, {} us for each", way.name(), seen.most, String.format(Locale.ROOT, "%.0f", each));
                    }
                });
            }
        }
        sequence.thenExecute(() -> {
            crowded[0] = false;
            NeoForge.EVENT_BUS.unregister(others);
            NeoForge.EVENT_BUS.unregister(starts);
            NeoForge.EVENT_BUS.unregister(ends);
            clear(helper);
            String all = String.join("; ", wrong);
            // A longer message does not fit into the book the framework writes it in.
            helper.assertTrue(wrong.isEmpty(), all.substring(0, Math.min(all.length(), 800)));
        }).thenSucceed();
    }

    /**
     * A tree of four trunks comes down where every tick has one block for the machine: its saplings go in one by one after it, though
     * the machine is saved and loaded between two of them and its area is another one by then.
     */
    @GameTest(template = FIELD, timeoutTicks = 400, batch = "world_work_saplings")
    public static void saplingsThatWaitForATickAreAllSet(GameTestHelper helper) {
        Consumer<ServerTickEvent.Pre> others = tick -> {
            for (int other = 0; other < OTHERS; other++) {
                WorldWork.share(helper.getLevel().getServer().getTickCount());
            }
        };
        IntSupplier set = () -> (int) SQUARE.stream().filter(foot -> helper.getBlockState(foot).is(Blocks.DARK_OAK_SAPLING)).count();
        List<Integer> each = new ArrayList<>(List.of(0));
        helper.startSequence()
                .thenExecute(() -> NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, others))
                // What a tick shares out goes by how many asked in the one before.
                .thenIdle(2)
                .thenExecute(() -> {
                    squareTree(helper);
                    WorldMachineRigs.put(helper, AT, ModBlocks.HARVESTER.get());
                    EnergyBalanceTests.fit(EnergyBalanceTests.at(helper, AT, HarvesterBlockEntity.class), true);
                })
                .thenExecuteFor(80, () -> {
                    int now = set.getAsInt();
                    int before = each.getLast();
                    each.add(now);
                    EnergyBalanceTests.prime(EnergyBalanceTests.at(helper, AT, HarvesterBlockEntity.class));
                    if (before == 0 && now == 1) {
                        Saves.reload(helper, AT);
                    } else if (before == 1 && now == 2) {
                        EnergyBalanceTests.at(helper, AT, HarvesterBlockEntity.class).setArea(WorldMachineRigs.sheet(4));
                    }
                })
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(others);
                    helper.assertValueEqual(each.stream().distinct().toList(), List.of(0, 1, 2, 3, 4), "saplings that stood, tick after tick");
                    clear(helper);
                })
                .thenSucceed();
    }

    /**
     * What a pylon charged for is struck whole: where every tick has one mob for it, an arc cut short goes on at the mobs it has not
     * struck, with the harm it had left. Until 2026-12-27 its other jumps were gone, and the FE for them with it.
     */
    @GameTest(template = FIELD, timeoutTicks = 1_000, batch = "world_work_arcs")
    public static void anArcCutShortGoesOnInTheNextTick(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = WorldMachineRigs.arcPylon(helper, AT);
        Supplier<ArcPylonBlockEntity> pylon = () -> EnergyBalanceTests.at(helper, AT, ArcPylonBlockEntity.class);
        boolean[] crowded = new boolean[1];
        Consumer<ServerTickEvent.Pre> others = tick -> {
            for (int other = 0; crowded[0] && other < OTHERS; other++) {
                WorldWork.share(helper.getLevel().getServer().getTickCount());
            }
        };
        // How often each of the herd was struck in one charge, and how much harm came to all of them.
        Map<Integer, Integer> strikes = new HashMap<>();
        double[] harm = new double[1];
        List<Map<Integer, Integer>> struck = new ArrayList<>();
        List<Long> harmed = new ArrayList<>();
        Consumer<LivingIncomingDamageEvent> count = event -> {
            if (event.getEntity().level() == helper.getLevel() && event.getEntity() instanceof Creeper
                    && event.getEntity().distanceToSqr(helper.absoluteVec(AT.getCenter())) < 100) {
                strikes.merge(event.getEntity().getId(), 1, Integer::sum);
                harm[0] += event.getOriginalAmount();
            }
        };
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, others);
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, count);
        var sequence = helper.startSequence();
        for (boolean among : new boolean[]{false, true}) {
            int[] most = new int[1];
            boolean[] struckAll = new boolean[1];
            sequence.thenExecute(() -> {
                clear(helper);
                rig.place().run();
                EnergyBalanceTests.fit(pylon.get(), true);
                crowded[0] = among;
                strikes.clear();
                harm[0] = 0;
            }).thenExecuteFor(200, () -> {
                if (struckAll[0]) {
                    return;
                }
                most[0] = Math.max(most[0], pylon.get().arcs());
                if (most[0] > 0 && pylon.get().arcs() == 0) {
                    // One charge and no other.
                    struckAll[0] = true;
                    struck.add(Map.copyOf(strikes));
                    harmed.add(Math.round(harm[0]));
                    helper.setBlock(AT, Blocks.AIR);
                    return;
                }
                rig.upkeep().run();
                EnergyBalanceTests.prime(pylon.get());
            }).thenExecute(() -> {
                helper.assertTrue(struckAll[0], "the rig: " + (among ? "among many" : "alone") + " no charge of " + most[0] + " arcs came to its end");
                helper.assertTrue(most[0] > 1, "the rig: only " + most[0] + " arcs in a charge");
            });
        }
        sequence.thenExecute(() -> {
            crowded[0] = false;
            NeoForge.EVENT_BUS.unregister(others);
            NeoForge.EVENT_BUS.unregister(count);
            clear(helper);
            List<Integer> alone = struck.getFirst().values().stream().sorted().toList();
            List<Integer> shared = struck.getLast().values().stream().sorted().toList();
            helper.assertTrue(alone.stream().mapToInt(Integer::intValue).sum() > alone.size(), "the rig: alone a charge struck " + alone);
            helper.assertValueEqual(shared, alone, "how often each mob was struck in one charge, with one strike a tick");
            helper.assertValueEqual(harmed.getLast(), harmed.getFirst(), "the harm of one charge, with one strike a tick");
        }).thenSucceed();
    }

    /**
     * Six Harvesters with 144 blocks of bamboo each to cut in one go: more than one may do in a tick and more than all of them
     * may. Nobody is over either, and by the second tick each has had its part.
     */
    @GameTest(template = FIELD, timeoutTicks = 400, batch = "world_work_together")
    public static void manyMachinesShareATick(GameTestHelper helper) {
        int one = ServerConfig.valueOr(ServerConfig.AREA_MAX_WORK_PER_TICK, 128);
        int all = ServerConfig.valueOr(ServerConfig.AREA_MAX_WORK_OF_ALL, 512);
        List<BlockPos> machines = new ArrayList<>();
        for (int x = 3; x <= 19; x += 8) {
            machines.add(new BlockPos(x, 2, 4));
            machines.add(new BlockPos(x, 2, 14));
        }
        int due = 9 * (TALL - 1);
        helper.assertTrue(due > one && due * machines.size() > all, "the rig: there is more to do than one and than all of them may, " + due);
        int[] stood = new int[machines.size()];
        int[] firstAt = new int[machines.size()];
        int[] tick = new int[1];
        int[] busiest = new int[1];
        long[] began = new long[1];
        double[] took = new double[1];
        // The code of a first round is cold, which a server sees once.
        List<String> slowest = new ArrayList<>();
        Consumer<LevelTickEvent.Pre> starts = event -> began[0] = event.getLevel() == helper.getLevel() ? System.nanoTime() : began[0];
        Consumer<LevelTickEvent.Post> ends = event -> took[0] = event.getLevel() == helper.getLevel()
                ? Math.max(took[0], (System.nanoTime() - began[0]) / 1.0E6) : took[0];
        var sequence = helper.startSequence();
        for (int round = 0; round < 4; round++) {
            sequence.thenExecute(() -> {
                for (int index = 0; index < machines.size(); index++) {
                    helper.setBlock(machines.get(index), Blocks.AIR);
                    bamboo(helper, machines.get(index));
                    stood[index] = columns(helper, machines.get(index));
                    helper.assertValueEqual(stood[index], 9 * TALL, "the rig: blocks of bamboo");
                }
            }).thenIdle(5).thenExecute(() -> {
                for (BlockPos at : machines) {
                    EnergyBalanceTests.fit(WorldMachineRigs.stand(helper, at, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class), true);
                }
                Arrays.fill(firstAt, -1);
                tick[0] = 0;
                busiest[0] = 0;
                took[0] = 0;
                NeoForge.EVENT_BUS.addListener(LevelTickEvent.Pre.class, starts);
                NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, ends);
            }).thenExecuteFor(60, () -> {
                int together = 0;
                for (int index = 0; index < machines.size(); index++) {
                    HarvesterBlockEntity machine = EnergyBalanceTests.at(helper, machines.get(index), HarvesterBlockEntity.class);
                    EnergyBalanceTests.empty(machine.outputHandler());
                    EnergyBalanceTests.prime(machine);
                    int stand = columns(helper, machines.get(index));
                    int did = stood[index] - stand;
                    stood[index] = stand;
                    together += did;
                    firstAt[index] = did > 0 && firstAt[index] < 0 ? tick[0] : firstAt[index];
                    helper.assertTrue(did <= one, "one Harvester cut " + did + " blocks in a tick, and may " + one);
                }
                helper.assertTrue(together <= all, "all of them cut " + together + " blocks in a tick, and may " + all);
                busiest[0] = Math.max(busiest[0], together);
                tick[0]++;
            }).thenExecute(() -> {
                NeoForge.EVENT_BUS.unregister(starts);
                NeoForge.EVENT_BUS.unregister(ends);
                slowest.add(String.format(Locale.ROOT, "%.1f", took[0]));
                helper.assertValueEqual(Arrays.stream(stood).sum(), 9 * machines.size(), "bamboo that stands, the lowest block of each");
                helper.assertTrue(busiest[0] > all / 2, "the rig: they were busy together, at most " + busiest[0] + " blocks in a tick");
                int first = Arrays.stream(firstAt).min().orElseThrow();
                int last = Arrays.stream(firstAt).max().orElseThrow();
                helper.assertTrue(last - first <= 1, "the first of them began in tick " + first + " and the last in " + last);
            });
        }
        sequence.thenExecute(() -> ActualGenerators.LOGGER.info(
                "[perf] six Harvesters in bamboo, {} blocks in the busiest tick: {} ms in the slowest", busiest[0], slowest)).thenSucceed();
    }

    /** Where there is too little for all, all get as much, and nobody nothing: the ones that tick last would wait for ever. */
    @GameTest(template = "empty")
    public static void nobodyIsServedFirst(GameTestHelper helper) {
        for (int machines : new int[] {1, 3, 5, 100, 512, 5_000}) {
            int left = 512;
            for (int machine = 1; machine <= machines; machine++) {
                int share = WorldWork.shareOf(128, 512, machines, left);
                helper.assertValueEqual(share, Math.max(1, Math.min(128, 512 / machines)), "the share of number " + machine + " of " + machines);
                left -= share;
            }
        }
        helper.succeed();
    }

    /** Two batches of wheat where a tick has room for fifty places: what the first one left over takes no tick of its own. */
    @GameTest(template = FIELD, timeoutTicks = 200, batch = WHAT_IS_LEFT)
    public static void whatABatchLeftOverTakesNoTickOfItsOwn(GameTestHelper helper) {
        List<BlockPos> field = BlockPos.betweenClosedStream(AT.offset(-6, 0, -6), AT.offset(6, 0, 6)).map(BlockPos::immutable)
                .filter(pos -> !pos.equals(AT)).toList();
        BlockState ripe = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        List<Integer> cut = new ArrayList<>();
        int[] stood = {field.size()};
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.AREA_MAX_WORK_PER_TICK.set(50);
                    ServerConfig.invalidate();
                    field.forEach(pos -> {
                        helper.setBlock(pos.below(), Blocks.FARMLAND);
                        helper.setBlock(pos, ripe);
                    });
                    HarvesterBlockEntity machine = WorldMachineRigs.stand(helper, AT, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class);
                    EnergyBalanceTests.fit(machine, true);
                    EnergyBalanceTests.prime(machine);
                    machine.setArea(new WorkArea(13, 1, 13, 0, 0, 0));
                    helper.assertValueEqual(machine.maxBatch(), 126, "the rig: places in a batch");
                })
                .thenExecuteFor(20, () -> {
                    int stands = (int) field.stream().filter(pos -> helper.getBlockState(pos).equals(ripe)).count();
                    if (stands < stood[0]) {
                        cut.add(stood[0] - stands);
                    }
                    stood[0] = stands;
                    EnergyBalanceTests.prime(EnergyBalanceTests.at(helper, AT, HarvesterBlockEntity.class));
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(cut, List.of(50, 50, 50, 18), "crops cut, tick after tick");
                    clear(helper);
                })
                .thenSucceed();
    }

    @AfterBatch(batch = WHAT_IS_LEFT)
    public static void aTickHasRoomForAsMuchAsBefore(ServerLevel level) {
        ServerConfig.AREA_MAX_WORK_PER_TICK.set(ServerConfig.AREA_MAX_WORK_PER_TICK.getDefault());
        ServerConfig.invalidate();
    }

    private static int columns(GameTestHelper helper, BlockPos machine) {
        int stand = 0;
        for (BlockPos foot : WorldMachineRigs.around(machine).subList(0, 9)) {
            for (int up = 0; up < TALL; up++) {
                stand += helper.getBlockState(foot.above(up)).is(Blocks.BAMBOO) ? 1 : 0;
            }
        }
        return stand;
    }
}
