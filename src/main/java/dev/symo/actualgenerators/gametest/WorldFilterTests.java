package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.PhotovoreBlockEntity;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.WorldThing;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.menu.BlockShifterMenu;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The slot for a Filter in the machines that work on the world: what a Filter says to each of them, and where it lies. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class WorldFilterTests {
    private static final String ARENA = "arena";
    private static final BlockPos MACHINE = new BlockPos(4, 2, 4);
    private static final Set<String> WITH_A_FILTER = Set.of("arc_pylon", "block_shifter", "harvester", "impact_dynamo", "photovore", "pump");
    /** Those that have drops to sort. A Pump drains, a Photovore and an Impact Dynamo use up what they take. */
    static final Set<String> WITH_TWO = Set.of("arc_pylon", "block_shifter", "harvester");

    private WorldFilterTests() {
    }

    // ------------------------------------------------------------------ the six, and two things each would take

    /**
     * @param lay    sets it all down, the machine last, with power where it needs some
     * @param left   whether each of the two is still there as it was
     * @param what   what a player puts on the list for each
     * @param ticks  in which it takes both
     * @param tells  whether it waits while it is being set: what an Impact Dynamo catches it does not use up
     */
    private record Place(String name, Runnable lay, Supplier<List<? extends MachineBlockEntity>> machines, List<BooleanSupplier> left,
                         List<ItemStack> what, int ticks, boolean tells) {
        private void filter(ItemStack filter) {
            machines.get().forEach(machine -> put(machine, filter.copy()));
        }
    }

    private static void put(MachineBlockEntity machine, ItemStack filter) {
        ((IItemHandlerModifiable) machine.filterSlot()).setStackInSlot(0, filter);
    }

    static ItemStack filter(FilterContents.Entry... entries) {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterContents contents = FilterContents.EMPTY;
        for (FilterContents.Entry entry : entries) {
            contents = contents.add(entry);
        }
        FilterItem.setContents(filter, contents);
        return filter;
    }

    private static FilterContents.Entry entry(Item item) {
        return FilterContents.Entry.ofItem(new ItemStack(item));
    }

    /** A Filter that lets nothing of all this through. */
    private static ItemStack forNothing() {
        return filter(entry(Items.BEDROCK));
    }

    private static List<Place> places(GameTestHelper helper) {
        BlockPos west = MACHINE.west(2);
        BlockPos east = MACHINE.east(2);
        List<Place> places = new ArrayList<>();

        BlockPos over = MACHINE.above(2);
        places.add(new Place("Block Shifter", () -> {
            helper.setBlock(over.west(), Blocks.STONE);
            helper.setBlock(over.east(), Blocks.DIRT);
            BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
            shifter.applyLearned(List.of("mode=break", "kind=minecraft:stone", "kind=minecraft:dirt"));
            shifter.setArea(new WorkArea(3, 1, 1, 0, 2, 0));
        }, at(helper, MACHINE), List.of(is(helper, over.west(), Blocks.STONE), is(helper, over.east(), Blocks.DIRT)),
                List.of(new ItemStack(Items.STONE), new ItemStack(Items.DIRT)), 40, true));

        places.add(new Place("Pump", () -> {
            WorldMachineRigs.pool(helper, MACHINE, List.of(west), Blocks.WATER);
            WorldMachineRigs.pool(helper, MACHINE, List.of(east), Blocks.LAVA);
            AreaMachineBlockEntity pump = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.PUMP.get(), AreaMachineBlockEntity.class);
            WorldMachineRigs.setMode(pump, "drain");
            pump.setArea(WorldMachineRigs.sheet(0));
        }, at(helper, MACHINE), List.of(is(helper, west, Blocks.WATER), is(helper, east, Blocks.LAVA)),
                List.of(new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.LAVA_BUCKET)), 60, true));

        BlockState wheat = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        BlockState carrots = Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        places.add(new Place("Harvester", () -> {
            helper.setBlock(west, Blocks.FARMLAND);
            helper.setBlock(west.above(), wheat);
            helper.setBlock(east, Blocks.FARMLAND);
            helper.setBlock(east.above(), carrots);
            WorldMachineRigs.stand(helper, MACHINE, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class);
        }, at(helper, MACHINE), List.of(() -> helper.getBlockState(west.above()).equals(wheat), () -> helper.getBlockState(east.above()).equals(carrots)),
                List.of(new ItemStack(Items.WHEAT), new ItemStack(Items.CARROT)), 60, true));

        List<Mob> mobs = new ArrayList<>();
        places.add(new Place("Arc Pylon", () -> {
            mobs.forEach(Mob::discard);
            mobs.clear();
            mobs.add(WorldMachineRigs.creeper(helper, west, true));
            mobs.add(WorldMachineRigs.still(helper, EntityType.COW, east, true));
            WorldMachineRigs.raisePylon(helper, MACHINE);
            AreaMachineBlockEntity pylon = EnergyBalanceTests.at(helper, MACHINE, AreaMachineBlockEntity.class);
            WorldMachineRigs.power(pylon);
            WorldMachineRigs.setMode(pylon, "all");
        }, at(helper, MACHINE), List.of(() -> isWhole(mobs.get(0)), () -> isWhole(mobs.get(1))),
                List.of(new ItemStack(Items.CREEPER_SPAWN_EGG), new ItemStack(Items.COW_SPAWN_EGG)), 80, true));

        places.add(new Place("Photovore", () -> {
            helper.setBlock(west.west(), Blocks.STONE);
            helper.setBlock(west, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.EAST));
            helper.setBlock(east, Blocks.GLOWSTONE);
            WorldMachineRigs.put(helper, MACHINE, ModBlocks.PHOTOVORE.get());
            EnergyBalanceTests.fit(EnergyBalanceTests.at(helper, MACHINE, MachineBlockEntity.class), true);
        }, at(helper, MACHINE), List.of(is(helper, west, Blocks.WALL_TORCH), is(helper, east, Blocks.GLOWSTONE)),
                List.of(new ItemStack(Items.TORCH), new ItemStack(Items.GLOWSTONE)), 120, true));

        places.add(new Place("Impact Dynamo", () -> {
            List.of(west, east).forEach(at -> WorldMachineRigs.put(helper, at, ModBlocks.IMPACT_DYNAMO.get()));
            helper.setBlock(west.above(6), Blocks.SAND);
            helper.setBlock(east.above(6), Blocks.GRAVEL);
        }, () -> List.of(EnergyBalanceTests.at(helper, west, MachineBlockEntity.class), EnergyBalanceTests.at(helper, east, MachineBlockEntity.class)),
                List.of(is(helper, west.above(), Blocks.SAND), is(helper, east.above(), Blocks.GRAVEL)),
                List.of(new ItemStack(Items.SAND), new ItemStack(Items.GRAVEL)), 50, false));
        return places;
    }

    private static Supplier<List<? extends MachineBlockEntity>> at(GameTestHelper helper, BlockPos pos) {
        return () -> List.of(EnergyBalanceTests.at(helper, pos, MachineBlockEntity.class));
    }

    private static BooleanSupplier is(GameTestHelper helper, BlockPos pos, Block block) {
        return () -> helper.getBlockState(pos).is(block);
    }

    private static boolean isWhole(LivingEntity mob) {
        return mob.isAlive() && mob.getHealth() >= mob.getMaxHealth();
    }

    static void clear(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(MACHINE.offset(-4, 0, -4), MACHINE.offset(5, 7, 5))) {
            if (!helper.getBlockState(pos).isAir()) {
                helper.getLevel().setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        Plot.all(helper, Mob.class).forEach(Mob::discard);
        GearRigs.sweep(helper);
    }

    // ------------------------------------------------------------------ what it takes

    /**
     * With one of two things on the list each of the six takes that one alone, with it on the list as a Block entry the other alone, and with
     * a blank Filter both. Mutation for each machine: its own question to the Filter is left out.
     */
    @GameTest(template = ARENA, timeoutTicks = 6000)
    public static void eachOfTheSixTakesWhatItsFilterLetsIt(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        var steps = helper.startSequence();
        for (Place place : places(helper)) {
            for (int named = 0; named < 2; named++) {
                int which = named;
                for (boolean block : List.of(false, true)) {
                    int goes = block ? 1 - which : which;
                    steps.thenExecute(() -> {
                        clear(helper);
                        place.lay.run();
                        place.filter(filter(FilterContents.Entry.ofItem(place.what.get(which)).withBlacklist(block)));
                    }).thenIdle(place.ticks).thenExecute(() -> {
                        String with = place.name + " with " + place.what.get(which).getItem() + (block ? " as a Block entry" : " on its list");
                        if (place.left.get(goes).getAsBoolean()) {
                            wrong.add(with + " leaves " + place.what.get(goes).getItem());
                        }
                        if (!place.left.get(1 - goes).getAsBoolean()) {
                            wrong.add(with + " takes " + place.what.get(1 - goes).getItem());
                        }
                    });
                }
            }
            steps.thenExecute(() -> {
                clear(helper);
                place.lay.run();
                place.filter(ModItems.FILTER.toStack());
            }).thenIdle(place.ticks * 2).thenExecute(() -> {
                // A tank holds one fluid, so a Pump takes one of the two.
                int left = (int) place.left.stream().filter(BooleanSupplier::getAsBoolean).count();
                if (left > (place.name.equals("Pump") ? 1 : 0)) {
                    wrong.add(place.name + " with a blank Filter leaves " + left + " of two");
                }
            });
        }
        steps.thenExecute(() -> {
            clear(helper);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        }).thenSucceed();
    }

    /**
     * What the Filter turns down costs no FE and is asked of no claim, and the machine says that it is the Filter. That reason is a calm
     * one: the machine is as its player set it. Mutations: each {@code whyNot} and {@code nothingToDo} says what it said before; a machine
     * asks the claim before its Filter.
     */
    @GameTest(template = ARENA, timeoutTicks = 3000)
    public static void whatAFilterTurnsDownCostsNothingAndIsAskedOfNobody(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        ServerPlayer placer = LogicPadTests.testPlayer(helper, "filter-placer");
        int[] asked = new int[1];
        Consumer<BlockEvent.BreakEvent> blocks = event -> asked[0] += event.getPlayer().getUUID().equals(placer.getUUID()) ? 1 : 0;
        Consumer<AttackEntityEvent> blows = event -> asked[0] += event.getEntity().getUUID().equals(placer.getUUID()) ? 1 : 0;
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, blocks);
        NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, blows);
        helper.assertTrue(Halt.FILTER_LEAVES_NOTHING.isCalm(), "a Filter that leaves nothing is said as a fault");
        var steps = helper.startSequence();
        for (Place place : places(helper)) {
            for (boolean lets : List.of(true, false)) {
                long[] had = new long[1];
                steps.thenExecute(() -> {
                    clear(helper);
                    place.lay.run();
                    place.filter(lets ? ModItems.FILTER.toStack() : forNothing());
                    place.machines.get().forEach(machine -> ownedBy(machine, placer));
                    had[0] = energy(place);
                    asked[0] = 0;
                }).thenIdle(place.ticks * 2).thenExecute(() -> {
                    if (lets) {
                        if (asked[0] == 0 && place.tells || energy(place) == had[0]) {
                            wrong.add("the rig: a " + place.name + " with a blank Filter asked " + asked[0] + " times and has the FE it had");
                        }
                        return;
                    }
                    if (energy(place) != had[0]) {
                        wrong.add(place.name + " has " + energy(place) + " FE, and had " + had[0]);
                    }
                    if (asked[0] > 0) {
                        wrong.add(place.name + " asked a claim " + asked[0] + " times");
                    }
                    place.machines.get().forEach(machine -> {
                        if (machine.halt() != Halt.FILTER_LEAVES_NOTHING) {
                            wrong.add(place.name + " says " + machine.halt());
                        }
                    });
                    if (place.left.stream().anyMatch(left -> !left.getAsBoolean())) {
                        wrong.add(place.name + " took something");
                    }
                });
            }
        }
        steps.thenExecute(() -> {
            NeoForge.EVENT_BUS.unregister(blocks);
            NeoForge.EVENT_BUS.unregister(blows);
            clear(helper);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        }).thenSucceed();
    }

    /** How many answers its machines keep together. */
    private static int kindsAsked(Place place) {
        return place.machines.get().stream().mapToInt(machine -> machine.worldFilter().kindsAsked()).sum();
    }

    private static long energy(Place place) {
        return place.machines.get().stream().mapToLong(machine -> machine.energyStorage().stored()).sum();
    }

    private static void ownedBy(MachineBlockEntity machine, ServerPlayer placer) {
        if (machine instanceof AreaMachineBlockEntity area) {
            area.setPlacer(placer.getUUID());
        } else if (machine instanceof PhotovoreBlockEntity photovore) {
            photovore.setPlacer(placer.getUUID());
        }
    }

    /**
     * A kind is asked about once, however much of it there is, and what was answered is forgotten as the Filter says something else: what
     * it lets through then is taken, without anything else changing around the machine. Mutations: the answer is kept under the position;
     * {@code onContentsChanged} keeps the answers; {@code filterChanged} does not start over.
     */
    @GameTest(template = ARENA, timeoutTicks = 3000)
    public static void aKindIsAskedAboutOnceAndAgainForAnotherFilter(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] kinds = {0};
        var steps = helper.startSequence();
        for (Place place : places(helper)) {
            steps.thenExecute(() -> {
                clear(helper);
                place.lay.run();
                place.filter(forNothing());
            }).thenIdle(place.ticks).thenExecute(() -> {
                kinds[0] = kindsAsked(place);
                // One more of the first kind, where that is a block that stands by itself. That one reads what else stands around it, too.
                boolean blocks = place.name.equals("Block Shifter");
                if (blocks) {
                    helper.setBlock(MACHINE.above(2), Blocks.STONE);
                }
                if (kinds[0] < 1 || kinds[0] > 2 && !blocks) {
                    wrong.add(place.name + " keeps " + kinds[0] + " answers about two kinds");
                }
            }).thenIdle(MachineBlockEntity.SETTLE_TICKS + 20).thenExecute(() -> {
                if (kindsAsked(place) != kinds[0]) {
                    wrong.add(place.name + " has " + kindsAsked(place) + " answers after one more of a kind, and had " + kinds[0]);
                }
                if (!place.tells) {
                    // What has landed on a dynamo lies there.
                    clear(helper);
                    place.lay.run();
                }
                place.filter(filter(FilterContents.Entry.ofItem(place.what.getFirst())));
            }).thenIdle(place.ticks + MachineBlockEntity.SETTLE_TICKS).thenExecute(() -> {
                if (place.left.getFirst().getAsBoolean()) {
                    wrong.add(place.name + " with another Filter in it leaves " + place.what.getFirst().getItem() + ", and says " + place.machines.get().getFirst().halt());
                }
                if (!place.left.getLast().getAsBoolean()) {
                    wrong.add(place.name + " with another Filter in it takes " + place.what.getLast().getItem());
                }
            });
        }
        steps.thenExecute(() -> {
            clear(helper);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        }).thenSucceed();
    }

    /**
     * A Filter taken out to be looked at, and back in its slot within the second: what it kept stands. An Impact Dynamo waits for
     * nothing, for what it catches lies in its slots. Mutation: {@code filterChanged} is not a turn by hand.
     */
    @GameTest(template = ARENA, timeoutTicks = 3000)
    public static void aFilterTakenOutForAMomentLetsNothingThrough(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        var steps = helper.startSequence();
        for (Place place : places(helper)) {
            if (!place.tells) {
                continue;
            }
            steps.thenExecute(() -> {
                clear(helper);
                place.lay.run();
                place.filter(forNothing());
            }).thenIdle(place.ticks)
                    .thenExecute(() -> place.filter(ItemStack.EMPTY)).thenIdle(MachineBlockEntity.SETTLE_TICKS - 2)
                    .thenExecute(() -> place.filter(forNothing())).thenIdle(place.ticks).thenExecute(() -> {
                        for (int which = 0; which < 2; which++) {
                            if (!place.left.get(which).getAsBoolean()) {
                                wrong.add(place.name + " took " + place.what.get(which).getItem());
                            }
                        }
                    });
        }
        steps.thenExecute(() -> {
            clear(helper);
            helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ what an entry means

    /**
     * To a Harvester an entry is the plant, its seed or anything it gives, and the log, the leaves or the sapling of a tree; to an Arc Pylon a
     * spawn egg, a tag of mobs or the name of one; to a Block Shifter the block and not what it drops. Mutations: {@code plantOf} rolls
     * nothing; {@code letsTree} leaves the sapling out; {@code ofMob} has no tags; a name is held against the items alone.
     */
    @GameTest(template = ARENA, timeoutTicks = 6000)
    public static void anEntryMeansWhatAPlayerWouldTakeItFor(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        var steps = helper.startSequence();
        Map<String, BooleanSupplier> garden = new LinkedHashMap<>();
        BlockPos wheat = MACHINE.offset(-2, 1, -2);
        BlockPos wart = MACHINE.offset(-2, 1, 2);
        BlockPos bush = MACHINE.offset(0, 1, 2);
        BlockPos melon = MACHINE.offset(0, 1, -2);
        BlockPos oak = MACHINE.offset(2, 0, 0);
        garden.put("wheat", () -> helper.getBlockState(wheat).getValue(CropBlock.AGE) == CropBlock.MAX_AGE);
        garden.put("wart", () -> helper.getBlockState(wart).getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE);
        garden.put("bush", () -> helper.getBlockState(bush).getValue(SweetBerryBushBlock.AGE) == SweetBerryBushBlock.MAX_AGE);
        garden.put("melon", is(helper, melon, Blocks.MELON));
        garden.put("oak", is(helper, oak, Blocks.OAK_LOG));
        Runnable plant = () -> {
            plant(helper, wheat, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE));
            plant(helper, wart, Blocks.SOUL_SAND, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, NetherWartBlock.MAX_AGE));
            plant(helper, bush, Blocks.GRASS_BLOCK, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, SweetBerryBushBlock.MAX_AGE));
            helper.setBlock(melon, Blocks.MELON);
            plant(helper, melon.west(), Blocks.FARMLAND, Blocks.ATTACHED_MELON_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.EAST));
            HarvesterTests.smallTree(helper, oak, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
            HarvesterBlockEntity harvester = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class);
            EnergyBalanceTests.fit(harvester, true);
            WorldMachineRigs.power(harvester);
        };
        rounds(helper, steps, "Harvester", plant, garden, 60, wrong, Map.ofEntries(
                Map.entry(entry(Items.WHEAT), List.of("wheat")), Map.entry(entry(Items.WHEAT_SEEDS), List.of("wheat")),
                Map.entry(entry(Items.NETHER_WART), List.of("wart")), Map.entry(entry(Items.SWEET_BERRIES), List.of("bush")),
                Map.entry(entry(Items.MELON_SLICE), List.of("melon")), Map.entry(entry(Items.MELON), List.of("melon")),
                Map.entry(entry(Items.MELON_SEEDS), List.of("melon")), Map.entry(entry(Items.OAK_LOG), List.of("oak")),
                Map.entry(entry(Items.OAK_SAPLING), List.of("oak")), Map.entry(entry(Items.OAK_LEAVES), List.of("oak")),
                Map.entry(tag("saplings"), List.of("oak")), Map.entry(tag("logs"), List.of("oak")),
                Map.entry(name("*seeds*"), List.of("melon", "wheat")), Map.entry(FilterContents.Entry.ofMod("minecraft"), List.copyOf(garden.keySet())),
                Map.entry(FilterContents.Entry.ofMod(ActualGenerators.MODID), List.of())));

        Map<String, BooleanSupplier> herd = new LinkedHashMap<>();
        Map<String, Mob> mobs = new LinkedHashMap<>();
        Map<EntityType<? extends Mob>, BlockPos> kinds = Map.of(EntityType.CREEPER, MACHINE.west(2), EntityType.COW, MACHINE.east(2),
                EntityType.CHICKEN, MACHINE.north(2), EntityType.ILLUSIONER, MACHINE.south(2));
        kinds.keySet().forEach(kind -> herd.put(EntityType.getKey(kind).getPath(), () -> isWhole(mobs.get(EntityType.getKey(kind).getPath()))));
        Runnable gather = () -> {
            kinds.forEach((kind, where) -> mobs.put(EntityType.getKey(kind).getPath(), WorldMachineRigs.still(helper, kind, where, true)));
            WorldMachineRigs.raisePylon(helper, MACHINE);
            AreaMachineBlockEntity pylon = EnergyBalanceTests.at(helper, MACHINE, AreaMachineBlockEntity.class);
            WorldMachineRigs.power(pylon);
            WorldMachineRigs.setMode(pylon, "all");
        };
        rounds(helper, steps, "Arc Pylon", gather, herd, 80, wrong, Map.of(
                entry(Items.CREEPER_SPAWN_EGG), List.of("creeper"), WorldThing.entryOf(EntityType.COW), List.of("cow"),
                WorldThing.entryOf(EntityType.ILLUSIONER), List.of("illusioner"), tag("illager"), List.of("illusioner"),
                tag("fall_damage_immune"), List.of("chicken"), name("*cow*"), List.of("cow"),
                FilterContents.Entry.ofMod("minecraft"), List.copyOf(herd.keySet()), entry(Items.LEATHER), List.of()));

        Map<String, BooleanSupplier> wall = new LinkedHashMap<>();
        BlockPos over = MACHINE.above(2);
        wall.put("stone", is(helper, over.west(), Blocks.STONE));
        wall.put("log", is(helper, over, Blocks.OAK_LOG));
        wall.put("pot", is(helper, over.east(), Blocks.POTTED_CACTUS));
        rounds(helper, steps, "Block Shifter", () -> {
            helper.setBlock(over.west(), Blocks.STONE);
            helper.setBlock(over, Blocks.OAK_LOG);
            helper.setBlock(over.east().below(), Blocks.BEDROCK);
            helper.setBlock(over.east(), Blocks.POTTED_CACTUS);
            BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
            shifter.applyLearned(List.of("mode=break", "kind=minecraft:stone", "kind=minecraft:oak_log", "kind=minecraft:potted_cactus"));
            shifter.setArea(new WorkArea(3, 1, 1, 0, 2, 0));
        }, wall, 60, wrong, Map.of(entry(Items.STONE), List.of("stone"), entry(Items.COBBLESTONE), List.of(), tag("logs"), List.of("log"),
                tag("mineable/pickaxe"), List.of("stone"), name("*log*"), List.of("log"), entry(Items.CACTUS), List.of("pot"),
                FilterContents.Entry.ofItem(ModItems.FILTER.toStack()), List.of()));
        steps.thenExecute(() -> {
            clear(helper);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        }).thenSucceed();
    }

    private static void rounds(GameTestHelper helper, net.minecraft.gametest.framework.GameTestSequence steps, String name, Runnable lay,
                               Map<String, BooleanSupplier> left, int ticks, List<String> wrong, Map<FilterContents.Entry, List<String>> means) {
        means.forEach((entry, takes) -> steps.thenExecute(() -> {
            clear(helper);
            lay.run();
            left.forEach((what, there) -> helper.assertTrue(there.getAsBoolean(), "the rig: no " + what + " for the " + name));
            put(EnergyBalanceTests.at(helper, MACHINE, MachineBlockEntity.class), filter(entry));
        }).thenIdle(ticks).thenExecute(() -> {
            Set<String> took = new TreeSet<>();
            left.forEach((what, there) -> {
                if (!there.getAsBoolean()) {
                    took.add(what);
                }
            });
            if (!took.equals(new TreeSet<>(takes))) {
                wrong.add(name + " with " + called(entry) + " takes " + took + ", not " + takes);
            }
        }));
    }

    private static String called(FilterContents.Entry entry) {
        return switch (entry.kind()) {
            case TAG -> "the tag " + entry.tag().orElseThrow();
            case MOD -> "the mod " + entry.mod().orElseThrow();
            case NAME -> "a name";
            default -> entry.item().getItem().toString();
        };
    }

    private static FilterContents.Entry tag(String path) {
        return FilterContents.Entry.ofTag(ResourceLocation.withDefaultNamespace(path));
    }

    private static FilterContents.Entry name(String pattern) {
        return FilterContents.Entry.ofName(NamePattern.of(pattern));
    }

    private static void plant(GameTestHelper helper, BlockPos at, Block soil, BlockState plant) {
        helper.setBlock(at.below(), soil);
        helper.setBlock(at, plant);
    }

    /**
     * What a Block Shifter sets goes by the Out of an entry, and what it takes by the In: so it swaps stone for bricks with one Filter that
     * names both. A Filter that leaves nothing of what is in its slots says so, where there are blocks in them. Mutations: {@code maySet}
     * asks for In; {@code nextSlot} does not ask; {@code whyNotStart} says "No input".
     */
    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void whatABlockShifterSetsGoesByOut(GameTestHelper helper) {
        BlockPos over = MACHINE.above(2);
        List<BlockPos> row = List.of(over.west(), over, over.east());
        FilterContents.Entry stoneIn = entry(Items.STONE).withDirections(true, false, false);
        FilterContents.Entry bricksOut = entry(Items.BRICKS).withDirections(false, true, false);
        helper.startSequence().thenExecute(() -> {
            shifter(helper, "place", new ItemStack(Items.DIRT, 3), new ItemStack(Items.BRICKS, 2));
            put(shifter(helper), filter(stoneIn, bricksOut));
        }).thenIdle(80).thenExecute(() -> {
            helper.assertValueEqual(row.stream().filter(pos -> helper.getBlockState(pos).is(Blocks.BRICKS)).count(), 2L, "bricks set");
            helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).inputHandler(), Items.DIRT), 3, "dirt in the slots");
            WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.FILTER_LEAVES_NOTHING, "with dirt alone in its slots and bricks on the list");
            EnergyBalanceTests.empty(shifter(helper).inputHandler());
        }).thenIdle(40).thenExecute(() -> {
            WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NO_INPUT, "with nothing in its slots");
            helper.setBlock(over.west(), Blocks.STONE);
            helper.setBlock(over, Blocks.DIRT);
            helper.setBlock(over.east(), Blocks.STONE);
            shifter(helper, "swap", new ItemStack(Items.DIRT, 3), new ItemStack(Items.BRICKS, 3));
            put(shifter(helper), filter(stoneIn, bricksOut));
        }).thenIdle(80).thenExecute(() -> {
            helper.assertValueEqual(row.stream().map(pos -> helper.getBlockState(pos).getBlock()).toList(), List.of(Blocks.BRICKS, Blocks.DIRT, Blocks.BRICKS), "the row after a swap");
            helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).inputHandler(), Items.DIRT), 3, "dirt in the slots after a swap");
            clear(helper);
        }).thenSucceed();
    }

    private static BlockShifterBlockEntity shifter(GameTestHelper helper) {
        return EnergyBalanceTests.at(helper, MACHINE, BlockShifterBlockEntity.class);
    }

    private static void shifter(GameTestHelper helper, String mode, ItemStack... cargo) {
        BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
        shifter.applyLearned(List.of("mode=" + mode, "kind=minecraft:stone", "kind=minecraft:bricks", "kind=minecraft:dirt"));
        shifter.setArea(new WorkArea(3, 1, 1, 0, 2, 0));
        for (int slot = 0; slot < cargo.length; slot++) {
            shifter.inputHandler().insertItem(slot, cargo[slot], false);
        }
    }

    // ------------------------------------------------------------------ the slots themselves

    /** What lies in a slot of a player's own in a machine: its Filter, and the tool of a Block Shifter. */
    private static Map<IItemHandler, ItemStack> own(MachineBlockEntity machine) {
        Map<IItemHandler, ItemStack> own = new LinkedHashMap<>();
        if (machine.filterSlot() != null && !(machine instanceof HatchBlockEntity)) {
            own.put(machine.filterSlot(), filter(entry(Items.EMERALD)));
        }
        if (machine.keptFilter() != null) {
            own.put(machine.keptFilter(), filter(entry(Items.DIAMOND)));
        }
        if (machine instanceof BlockShifterBlockEntity shifter) {
            ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
            tool.setDamageValue(7);
            own.put(shifter.toolHandler(), tool);
        }
        return own;
    }

    /**
     * The Filter and the tool come back from a save, are shut to every pipe, and are there again when the machine is broken or taken down
     * with the Wrench. Which machines have a slot for a Filter, and which a second one for what they keep, is written here. Mutations:
     * {@code KEY_FILTER}, {@code KEY_KEPT} and {@code KEY_TOOL} are not written; {@code takeContents} leaves each out; the tool's slot is in
     * {@code feed}.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void theFilterAndTheToolStayWithTheMachineAndComeBack(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        Set<String> seen = new TreeSet<>();
        Set<String> two = new TreeSet<>();
        for (var block : ModBlocks.BLOCKS.getEntries()) {
            String name = block.getId().getPath();
            for (boolean wrench : List.of(false, true)) {
                if (!block.get().defaultBlockState().hasBlockEntity()) {
                    continue;
                }
                clear(helper);
                helper.setBlock(MACHINE, block.get());
                if (!(helper.getBlockEntity(MACHINE) instanceof MachineBlockEntity machine) || own(machine).isEmpty()) {
                    continue;
                }
                seen.add(name);
                if (machine.keptFilter() != null) {
                    two.add(name);
                }
                own(machine).forEach((slot, stack) -> ((IItemHandlerModifiable) slot).setStackInSlot(0, stack));
                MachineBlockEntity loaded = (MachineBlockEntity) Saves.reload(helper, MACHINE);
                List<ItemStack> all = new ArrayList<>();
                own(loaded).forEach((slot, stack) -> {
                    all.add(stack);
                    helper.assertTrue(ItemStack.matches(slot.getStackInSlot(0), stack), name + " came back from a save with " + slot.getStackInSlot(0) + ", not " + stack);
                    helper.assertTrue(!slot.isItemValid(0, new ItemStack(Items.STICK)), "a stick goes into the slot for " + stack + " of " + name);
                });
                for (Direction side : sides()) {
                    IItemHandler pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(MACHINE), side);
                    for (int slot = 0; pipe != null && slot < pipe.getSlots(); slot++) {
                        ItemStack got = pipe.extractItem(slot, 64, true);
                        helper.assertTrue(all.stream().noneMatch(one -> ItemStack.isSameItem(got, one)), "a pipe takes " + got + " out of " + name);
                    }
                }
                own(loaded).forEach((slot, stack) -> ((IItemHandlerModifiable) slot).setStackInSlot(0, ItemStack.EMPTY));
                for (Direction side : sides()) {
                    IItemHandler pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(MACHINE), side);
                    for (ItemStack one : all) {
                        helper.assertTrue(pipe == null || ItemHandlerHelper.insertItem(pipe, one.copy(), true).getCount() == 1, "a pipe puts " + one + " into " + name + " from " + side);
                    }
                }
                own(loaded).forEach((slot, stack) -> ((IItemHandlerModifiable) slot).setStackInSlot(0, stack));
                player.getInventory().clearContent();
                if (wrench) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
                    LogicPadTests.rightClick(helper, player, MACHINE, true);
                } else {
                    helper.getLevel().destroyBlock(helper.absolutePos(MACHINE), true);
                }
                helper.assertTrue(helper.getBlockState(MACHINE).isAir(), "the rig: " + name + " still stands");
                List<ItemStack> there = new ArrayList<>(player.getInventory().items);
                GearRigs.drops(helper).forEach(drop -> there.add(drop.getItem()));
                for (ItemStack one : all) {
                    int found = there.stream().filter(stack -> ItemStack.isSameItemSameComponents(stack, one)).mapToInt(ItemStack::getCount).sum();
                    helper.assertValueEqual(found, 1, one + " of a " + name + (wrench ? " taken down with the Wrench" : " that was broken"));
                }
            }
        }
        clear(helper);
        helper.assertValueEqual(seen, new TreeSet<>(WITH_A_FILTER), "the machines with a slot for a Filter");
        helper.assertValueEqual(two, new TreeSet<>(WITH_TWO), "the machines with a second one, for their drops");
        helper.succeed();
    }

    private static List<@Nullable Direction> sides() {
        List<@Nullable Direction> sides = new ArrayList<>(List.of(Direction.values()));
        sides.add(null);
        return sides;
    }

    /**
     * In every window with slots for Filters, machine and hatch: a shift-click puts one Filter into the first empty one and leaves the others,
     * a press opens each where it lies, what is written is on that one alone, the way back leads to the block's window, a second player is told
     * that it is in use, and a shift-click takes it out again. The Block Shifter's tool goes into its own slot. Mutations: {@code quickMoveStack}
     * knows no Filter's slot, or the first alone; {@code openFilter} does not ask whether it is open; {@code writeFilter} writes onto the first
     * whichever was open.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void everyWindowWithAFilterOpensItWhereItLies(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "filter-first");
        ServerPlayer other = LogicPadTests.testPlayer(helper, "filter-second");
        List.of(player, other).forEach(one -> one.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(MachineFrameworkTests.WINDOW_SPOT.above(2)))));
        List<String> windows = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        // A few in a tick: the server opens no more for one player.
        helper.startSequence().thenExecuteFor(20, () -> {
            int already = seen.size();
            opensItWhereItLies(helper, player, other, windows, seen, already + Costly.A_TICK / 3);
        }).thenExecute(() -> helper.assertTrue(seen.containsAll(WITH_A_FILTER) && seen.size() > WITH_A_FILTER.size() && seen.size() < 20 * (Costly.A_TICK / 3),
                "the walk saw " + seen)).thenSucceed();
    }

    private static void opensItWhereItLies(GameTestHelper helper, ServerPlayer player, ServerPlayer other, List<String> windows, Set<String> seen, int most) {
        FilterContents.Entry iron = entry(Items.IRON_INGOT);
        MachineFrameworkTests.everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> {
            if (!(entity instanceof MachineBlockEntity machine) || machine.filterSlot() == null || !(player.containerMenu instanceof MachineMenu<?> window)
                    || window.filterSlot() == null || seen.size() >= most || !seen.add(name)) {
                return 0;
            }
            player.getInventory().clearContent();
            List<IItemHandler> lie = new ArrayList<>(List.of(machine.filterSlot()));
            if (machine.keptFilter() != null) {
                lie.add(machine.keptFilter());
            }
            helper.assertValueEqual(window.filterSlots().size(), lie.size(), "slots for a Filter in the window of " + name);
            for (MachineMenu.FilterSlot slot : window.filterSlots()) {
                helper.assertFalse(window.opensFilter(slot) || window.clickMenuButton(player, slot.button()), "the empty slot of " + name + " opens something");
            }
            player.getInventory().setItem(9, ModItems.FILTER.toStack(4));
            for (int clicks = 1; clicks <= lie.size(); clicks++) {
                shiftClick(window, player, 9);
                List<Integer> expected = new ArrayList<>();
                for (int slot = 0; slot < lie.size(); slot++) {
                    expected.add(slot < clicks ? 1 : 0);
                }
                expected.add(4 - clicks);
                List<Integer> there = new ArrayList<>(lie.stream().map(each -> each.getStackInSlot(0).getCount()).toList());
                there.add(player.getInventory().countItem(ModItems.FILTER.get()));
                helper.assertValueEqual(there, expected, "Filters in the slots of " + name + " and with the player after " + clicks + " shift-clicks");
            }
            MachineMenu<?> again = window;
            for (int which = 0; which < lie.size(); which++) {
                MachineMenu.FilterSlot slot = again.filterSlots().get(which);
                again.setCarried(new ItemStack(Items.STICK));
                helper.assertFalse(again.opensFilter(slot), "with a stick in the hand the slot of " + name + " is a slot");
                again.setCarried(ItemStack.EMPTY);
                helper.assertTrue(again.clickMenuButton(player, slot.button()) && player.containerMenu instanceof FilterMenu, "a press opens the Filter in " + name
                        + ", not " + player.containerMenu.getClass().getSimpleName());
                FilterMenu filter = (FilterMenu) player.containerMenu;
                helper.assertTrue(filter.isInABlock() && filter.stillValid(player) && filter.setEntry(0, iron), "an entry is written on the Filter in " + name);
                for (int each = 0; each < lie.size(); each++) {
                    helper.assertValueEqual(FilterItem.contents(lie.get(each).getStackInSlot(0)).entries(), each <= which ? List.of(iron) : List.of(),
                            "the list in slot " + each + " of " + name + " with that in " + which + " written");
                }

                LogicPadTests.rightClick(helper, other, MachineFrameworkTests.WINDOW_SPOT, false);
                helper.assertTrue(other.containerMenu instanceof MachineMenu<?>, "the rig: " + name + " opens for the second");
                MachineMenu<?> theirs = (MachineMenu<?>) other.containerMenu;
                PadPressTests.whileOnline(helper, player, () -> theirs.clickMenuButton(other, slot.button()));
                helper.assertTrue(other.containerMenu == theirs, "the Filter in " + name + " opens for two");
                theirs.broadcastChanges();
                helper.assertValueEqual(theirs.statusLine() == null ? "" : theirs.statusLine().text().getString(), Component.translatable("gui.actualgenerators.filter_slot.busy").getString(),
                        "what the second is told at " + name);
                other.closeContainer();

                Windows.back(player);
                helper.assertTrue(player.containerMenu instanceof MachineMenu<?> back && back.machine() == machine, "the way back from the Filter in " + name + " leads to "
                        + player.containerMenu.getClass().getSimpleName());
                again = (MachineMenu<?>) player.containerMenu;
            }
            for (int which = 0; which < lie.size(); which++) {
                again.clicked(again.slots.indexOf(again.filterSlots().get(which)), 0, ClickType.QUICK_MOVE, player);
                helper.assertValueEqual(List.of(lie.get(which).getStackInSlot(0).getCount(), player.getInventory().countItem(ModItems.FILTER.get())),
                        List.of(0, 4 - lie.size() + which + 1), "Filters in slot " + which + " of " + name + " and with the player after a shift-click on it");
            }
            if (again instanceof BlockShifterMenu && machine instanceof BlockShifterBlockEntity shifter) {
                player.getInventory().clearContent();
                player.getInventory().setItem(9, new ItemStack(Items.IRON_PICKAXE));
                shiftClick(again, player, 9);
                helper.assertTrue(shifter.toolHandler().getStackInSlot(0).is(Items.IRON_PICKAXE) && player.getInventory().isEmpty(), "a shift-click puts a pickaxe into its slot");
                for (Slot slot : again.slots) {
                    if (slot.hasItem() && slot.getItem().is(Items.IRON_PICKAXE) && slot.container != player.getInventory()) {
                        again.clicked(slot.index, 0, ClickType.QUICK_MOVE, player);
                        break;
                    }
                }
                helper.assertTrue(shifter.toolHandler().getStackInSlot(0).isEmpty() && player.getInventory().countItem(Items.IRON_PICKAXE) == 1, "and out again");
            }
            player.closeContainer();
            player.getInventory().clearContent();
            return 1;
        });
    }

    private static void shiftClick(MachineMenu<?> window, ServerPlayer player, int inventorySlot) {
        for (Slot slot : window.slots) {
            if (slot.container == player.getInventory() && slot.getContainerSlot() == inventorySlot) {
                window.clicked(slot.index, 0, ClickType.QUICK_MOVE, player);
                return;
            }
        }
        throw new net.minecraft.gametest.framework.GameTestAssertException("the rig: the window has no slot " + inventorySlot + " of the player's");
    }

    // ------------------------------------------------------------------ a Filter learns by pointing

    /**
     * Sneak and use a Filter on a block that holds nothing, and the block is on its list: by its item, by the plant for a pot of one, by its
     * id where it has no item. Used again it is not there twice. On a chest it is as it was: what lies in it, and for an empty one the
     * word that there is nothing. A Filter used without sneaking opens. Mutations: a block goes by its name alone; {@code useOn} passes.
     */
    @GameTest(template = ARENA)
    public static void aFilterUsedOnAPlainBlockListsIt(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
        Map<BlockState, Item> plain = new LinkedHashMap<>();
        plain.put(Blocks.STONE.defaultBlockState(), Items.STONE);
        plain.put(Blocks.WHEAT.defaultBlockState(), Items.WHEAT_SEEDS);
        plain.put(Blocks.POTTED_CACTUS.defaultBlockState(), Items.CACTUS);
        plain.put(Blocks.WALL_TORCH.defaultBlockState(), Items.TORCH);
        plain.put(Blocks.CRAFTING_TABLE.defaultBlockState(), Items.CRAFTING_TABLE);
        List<Item> listed = new ArrayList<>();
        plain.forEach((state, item) -> {
            listed.add(item);
            for (int times = 0; times < 2; times++) {
                helper.getLevel().setBlock(helper.absolutePos(MACHINE), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                LogicPadTests.rightClick(helper, player, MACHINE, true);
                helper.assertTrue(player.containerMenu == player.inventoryMenu, "a click on " + state + " opened a window");
                helper.assertValueEqual(list(player).entries().stream().map(entry -> entry.item().getItem()).toList(), listed, "the list after " + state);
            }
        });
        helper.assertTrue(list(player).entries().stream().allMatch(entry -> entry.receive() && entry.send() && !entry.blacklist()), "each as an entry of an item is");
        // Nothing stands for it.
        helper.setBlock(MACHINE, Blocks.NETHER_PORTAL);
        LogicPadTests.rightClick(helper, player, MACHINE, true);
        FilterContents.Entry last = list(player).entries().getLast();
        helper.assertTrue(last.kind() == FilterContents.Kind.NAME && list(player).size() == listed.size() + 1, "a block without an item is on the list by its name, not " + last);
        helper.setBlock(MACHINE, Blocks.BARREL);
        FilterContents before = list(player);
        LogicPadTests.rightClick(helper, player, MACHINE, true);
        helper.assertValueEqual(list(player), before, "the list after an empty barrel");
        helper.assertValueEqual(LogicPadTests.heard(player).getLast(), "item.actualgenerators.filter.took_nothing", "what is said at an empty barrel");
        clear(helper);
        helper.succeed();
    }

    private static FilterContents list(ServerPlayer player) {
        return FilterItem.contents(player.getMainHandItem());
    }

    /**
     * On a mob it lists the mob: its spawn egg, or its id where it has none, and the mob does nothing it does for an empty hand. An armor stand
     * is no mob. Of a stack one stays in the hand and grows with every click. Mutations: {@code onMob} does not call the click off; it asks for
     * no sneaking; the one that was written goes into the inventory.
     */
    @GameTest(template = ARENA)
    public static void aFilterUsedOnAMobListsIt(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(MACHINE)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack(2));
        Mob cow = WorldMachineRigs.still(helper, EntityType.COW, MACHINE.west(), false);
        Mob illusioner = WorldMachineRigs.still(helper, EntityType.ILLUSIONER, MACHINE.east(), false);
        // A tame one shows what it carries to whoever clicks it while sneaking.
        Donkey donkey = WorldMachineRigs.still(helper, EntityType.DONKEY, MACHINE.north(), false);
        donkey.setTamed(true);
        player.setShiftKeyDown(false);
        player.interactOn(cow, InteractionHand.MAIN_HAND);
        helper.assertTrue(list(player).isBlank(), "without sneaking a Filter is on nobody");
        player.setShiftKeyDown(true);
        for (int times = 0; times < 2; times++) {
            List.of(cow, illusioner, donkey).forEach(mob -> player.interactOn(mob, InteractionHand.MAIN_HAND));
        }
        player.interactOn(helper.spawn(EntityType.ARMOR_STAND, MACHINE.south()), InteractionHand.MAIN_HAND);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "a donkey opens its bags for a Filter");
        List<FilterContents.Entry> entries = list(player).entries();
        helper.assertValueEqual(entries.stream().map(entry -> entry.kind() + " " + entry.item().getItem()).toList(),
                List.of("EXACT minecraft:cow_spawn_egg", "NAME minecraft:air", "EXACT minecraft:donkey_spawn_egg"), "the list after a cow, an illusioner, a donkey and an armor stand");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.FILTER.get()), 2, "Filters with the player");
        clear(helper);
        helper.getEntities(EntityType.ARMOR_STAND).forEach(net.minecraft.world.entity.Entity::discard);
        helper.succeed();
    }
}
