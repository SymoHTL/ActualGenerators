package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;

/** The slot for a second Filter, which says what of its drops a machine keeps: what that turns down is destroyed, and nothing else ever is. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class KeptFilterTests {
    private static final String ARENA = "arena";
    private static final BlockPos MACHINE = new BlockPos(4, 2, 4);
    private static final BlockPos WEST = MACHINE.west(2);
    private static final BlockPos EAST = MACHINE.east(2);
    private static final BlockPos OVER = MACHINE.above(2);
    /** Ticks a machine waits once one of its Filters is another. */
    private static final int SETTLING = 20;
    /** Rows a tooltip of a slot has at most, and how wide one is. */
    private static final int ROWS = 4;
    private static final int ROW = 200;

    private KeptFilterTests() {
    }

    // ------------------------------------------------------------------ the three, and two things that drop something else each

    /**
     * @param lay    sets it all down, the machine last, with power
     * @param one    what the first of the two drops, and the second
     * @param left   whether that drop is still out in the world: in what drops it, or on the ground
     * @param done   whether what it works on is as it should be afterwards, where that is more than gone
     */
    private record Place(String name, Runnable lay, Item one, Item other, BooleanSupplier oneLeft, BooleanSupplier otherLeft, BooleanSupplier done,
                         int ticks) {
    }

    private static List<Place> places(GameTestHelper helper) {
        List<Place> places = new ArrayList<>();
        places.add(new Place("block_shifter", () -> {
            helper.setBlock(OVER.west(), Blocks.STONE);
            helper.setBlock(OVER.east(), Blocks.DIRT);
            BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
            shifter.applyLearned(List.of("mode=break", "kind=minecraft:stone", "kind=minecraft:dirt"));
            shifter.setArea(new WorkArea(3, 1, 1, 0, 2, 0));
        }, Items.COBBLESTONE, Items.DIRT, () -> helper.getBlockState(OVER.west()).is(Blocks.STONE), () -> helper.getBlockState(OVER.east()).is(Blocks.DIRT),
                () -> true, 40));

        BlockState wheat = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        BlockState carrots = Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        places.add(new Place("harvester", () -> {
            helper.setBlock(WEST, Blocks.FARMLAND);
            helper.setBlock(WEST.above(), wheat);
            helper.setBlock(EAST, Blocks.FARMLAND);
            helper.setBlock(EAST.above(), carrots);
            WorldMachineRigs.stand(helper, MACHINE, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class);
        }, Items.WHEAT, Items.CARROT, () -> helper.getBlockState(WEST.above()).equals(wheat), () -> helper.getBlockState(EAST.above()).equals(carrots),
                // Sown again out of the harvest, whether its seed would have been kept or not.
                () -> helper.getBlockState(WEST.above()).is(Blocks.WHEAT) && helper.getBlockState(EAST.above()).is(Blocks.CARROTS), 60));

        places.add(new Place("arc_pylon", () -> {
            // Right beside it: what falls at the edge of its area may roll out of it, and is nothing to it there.
            carrier(helper, MACHINE.west(), new ItemStack(Items.DIAMOND));
            carrier(helper, MACHINE.east(), new ItemStack(Items.EMERALD));
            pylon(helper);
        }, Items.DIAMOND, Items.EMERALD, () -> lies(helper, Items.DIAMOND), () -> lies(helper, Items.EMERALD), () -> Plot.all(helper, Mob.class).isEmpty(), 80));
        return places;
    }

    /** A creeper one arc is the end of, which lets go of what it carries. */
    private static void carrier(GameTestHelper helper, BlockPos at, ItemStack carried) {
        Mob creeper = WorldMachineRigs.creeper(helper, at, false);
        creeper.setHealth(1);
        creeper.setItemSlot(EquipmentSlot.MAINHAND, carried);
        creeper.setDropChance(EquipmentSlot.MAINHAND, 2);
    }

    private static ArcPylonBlockEntity pylon(GameTestHelper helper) {
        WorldMachineRigs.raisePylon(helper, MACHINE);
        ArcPylonBlockEntity pylon = EnergyBalanceTests.at(helper, MACHINE, ArcPylonBlockEntity.class);
        WorldMachineRigs.power(pylon);
        return pylon;
    }

    private static boolean lies(GameTestHelper helper, Item item) {
        return GearRigs.drops(helper).stream().anyMatch(drop -> drop.getItem().is(item));
    }

    private static AreaMachineBlockEntity machine(GameTestHelper helper) {
        return EnergyBalanceTests.at(helper, MACHINE, AreaMachineBlockEntity.class);
    }

    private static void keep(AreaMachineBlockEntity machine, ItemStack filter) {
        machine.keptFilter().setStackInSlot(0, filter);
    }

    private static FilterContents.Entry entry(Item item) {
        return FilterContents.Entry.ofItem(new ItemStack(item));
    }

    /** A Filter that lets nothing of all this through. */
    private static ItemStack forNothing() {
        return WorldFilterTests.filter(entry(Items.BEDROCK));
    }

    /** What is in its slots and its tank, what it cost, and what lies on the ground. */
    private record Result(int one, int other, long spent, int experience, List<String> lying) {
        private static Result of(GameTestHelper helper, Place place, long had) {
            AreaMachineBlockEntity machine = machine(helper);
            return new Result(WorldMachineRigs.count(machine.outputHandler(), place.one), WorldMachineRigs.count(machine.outputHandler(), place.other),
                    had - machine.energyStorage().stored(), machine instanceof ArcPylonBlockEntity pylon ? pylon.tank().getFluidAmount() : 0,
                    GearRigs.drops(helper).stream().map(drop -> drop.getItem().toString()).toList());
        }
    }

    private record Way(String name, Function<Place, ItemStack> filter, boolean otherStays) {
    }

    private static final List<Way> WAYS = List.of(
            new Way("no Filter", place -> ItemStack.EMPTY, true),
            new Way("a blank Filter", place -> ModItems.FILTER.toStack(), true),
            new Way("the first on its list", place -> WorldFilterTests.filter(entry(place.one)), false),
            new Way("the second as a Block entry", place -> WorldFilterTests.filter(entry(place.other).withBlacklist(true)), false));

    /**
     * Without a Filter and with a blank one everything is kept. With one that lets one of two drops through the other is nowhere afterwards: not
     * in a slot and not on the ground. It costs the FE it cost without, the experience of a mob is all there, and a field is sown again though
     * the seeds are turned down. Mutations: each machine puts in what {@code keptOf} or {@code keeps} turns down; {@code keptOf} turns down
     * everything a blank Filter says nothing about; the Arc Pylon stores no experience of a mob whose drops are turned down; the Harvester
     * sorts before it looks for its seed.
     */
    @GameTest(template = ARENA, timeoutTicks = 3_000)
    public static void whatItTurnsDownIsGoneAndTheRestIsKept(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Set<String> walked = new TreeSet<>();
        var steps = helper.startSequence();
        for (Place place : places(helper)) {
            Result[] without = new Result[1];
            for (Way way : WAYS) {
                long[] had = new long[1];
                steps.thenExecute(() -> {
                    WorldFilterTests.clear(helper);
                    place.lay.run();
                    keep(machine(helper), way.filter.apply(place));
                    had[0] = machine(helper).energyStorage().stored();
                }).thenIdle(SETTLING + place.ticks).thenExecute(() -> {
                    walked.add(place.name);
                    Result result = Result.of(helper, place, had[0]);
                    String with = place.name + " with " + way.name;
                    if (place.oneLeft.getAsBoolean() || place.otherLeft.getAsBoolean() || !place.done.getAsBoolean()) {
                        wrong.add(with + " is not done: " + machine(helper).halt());
                        return;
                    }
                    if (without[0] == null) {
                        without[0] = result;
                        if (result.spent <= 0 || result.experience <= 0 && place.name.equals("arc_pylon")) {
                            wrong.add("the rig: " + with + " worked for " + result.spent + " FE and has " + result.experience + " mB of experience");
                        }
                    }
                    if (result.one != 1 || way.otherStays != result.other > 0 || !result.lying.isEmpty()) {
                        wrong.add(with + " has " + result.one + " " + place.one + " and " + result.other + " " + place.other + ", and there lie " + result.lying);
                    }
                    if (result.spent != without[0].spent || result.experience != without[0].experience) {
                        wrong.add(with + " spent " + result.spent + " FE for " + result.experience + " mB of experience, and without one " + without[0].spent
                                + " FE for " + without[0].experience);
                    }
                });
            }
        }
        steps.thenExecute(() -> {
            WorldFilterTests.clear(helper);
            helper.assertValueEqual(walked, new TreeSet<>(WorldFilterTests.WITH_TWO), "the machines with a Filter for their drops");
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        }).thenSucceed();
    }

    /**
     * With full slots a drop that is turned down never stops a machine, and one that is kept is not lost: the machine waits for room with it, as
     * it does without a Filter, and it stays where it is. Mutations: {@code Movers.hasRoom} is asked whatever the Filter says, in each of the two machines that ask it; the Arc Pylon throws
     * away what finds no room.
     */
    @GameTest(template = ARENA, timeoutTicks = 3_000)
    public static void whatIsTurnedDownNeedsNoRoom(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        var steps = helper.startSequence();
        for (Place place : places(helper)) {
            for (boolean keepsOne : List.of(false, true)) {
                int[] full = new int[1];
                steps.thenExecute(() -> {
                    WorldFilterTests.clear(helper);
                    place.lay.run();
                    EnergyBalanceTests.fill(machine(helper).outputHandler(), Items.CLAY_BALL);
                    full[0] = WorldMachineRigs.count(machine(helper).outputHandler(), Items.CLAY_BALL);
                    keep(machine(helper), keepsOne ? WorldFilterTests.filter(entry(place.one)) : forNothing());
                }).thenIdle(SETTLING + place.ticks).thenExecute(() -> {
                    String with = place.name + " with full slots and a Filter for " + (keepsOne ? place.one : "nothing that drops");
                    IItemHandler outputs = machine(helper).outputHandler();
                    if (WorldMachineRigs.count(outputs, Items.CLAY_BALL) != full[0] || WorldMachineRigs.count(outputs) != full[0]) {
                        wrong.add(with + " has something else in its slots");
                    }
                    if (!keepsOne && place.otherLeft.getAsBoolean()) {
                        wrong.add(with + " leaves " + place.other + ": " + machine(helper).halt());
                    }
                    if (place.oneLeft.getAsBoolean() != keepsOne) {
                        wrong.add(with + (keepsOne ? " lost " : " leaves ") + place.one);
                    }
                    if (machine(helper).halt() == Halt.NO_ROOM != keepsOne) {
                        wrong.add(with + " says " + machine(helper).halt());
                    }
                });
            }
        }
        steps.thenExecute(() -> {
            WorldFilterTests.clear(helper);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        }).thenSucceed();
    }

    /**
     * A name and what is in it count as on any other Filter: with a name on the list one diamond of two is kept, and with a box and what is in
     * it as a Block entry the full one goes, its contents with it, and the empty one is kept. Mutation: {@code keeps} asks about a fresh stack
     * of the same item.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void aDropWithANameOrContentsFollowsIt(GameTestHelper helper) {
        ItemStack named = new ItemStack(Items.DIAMOND);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Trophy"));
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.NETHER_STAR))));
        helper.startSequence()
                .thenExecute(() -> {
                    WorldFilterTests.clear(helper);
                    carrier(helper, WEST, named.copy());
                    carrier(helper, EAST, new ItemStack(Items.DIAMOND));
                    keep(pylon(helper), WorldFilterTests.filter(FilterContents.Entry.ofName(NamePattern.of("Trophy"))));
                })
                .thenIdle(SETTLING + 80)
                .thenExecute(() -> {
                    assertHolds(helper, List.of(named), stack -> true, "with a name on its list");
                    WorldFilterTests.clear(helper);
                    carrier(helper, WEST, box.copy());
                    carrier(helper, EAST, new ItemStack(Items.SHULKER_BOX));
                    keep(pylon(helper), WorldFilterTests.filter(FilterContents.Entry.ofItem(box).withMatchComponents(true).withBlacklist(true),
                            entry(Items.GUNPOWDER).withBlacklist(true)));
                })
                .thenIdle(SETTLING + 80)
                .thenExecute(() -> {
                    // A list of Block entries lets everything else in, what another mod has a creeper drop too.
                    assertHolds(helper, List.of(new ItemStack(Items.SHULKER_BOX)), stack -> stack.is(Items.SHULKER_BOX),
                            "with a full box as a Block entry");
                    WorldFilterTests.clear(helper);
                })
                .thenSucceed();
    }

    private static void assertHolds(GameTestHelper helper, List<ItemStack> expected, Predicate<ItemStack> counted, String when) {
        List<String> there = new ArrayList<>();
        IItemHandler outputs = machine(helper).outputHandler();
        for (int slot = 0; slot < outputs.getSlots(); slot++) {
            ItemStack stack = outputs.getStackInSlot(slot);
            if (!stack.isEmpty() && counted.test(stack)) {
                there.add(stack + " " + stack.getComponentsPatch());
            }
        }
        helper.assertValueEqual(there, expected.stream().map(stack -> stack + " " + stack.getComponentsPatch()).toList(), "the slots " + when);
        helper.assertTrue(Plot.all(helper, Mob.class).isEmpty() && GearRigs.drops(helper).isEmpty(), when + ": something is left of the mobs");
    }

    /**
     * A Filter that lay there for a moment alone, or is being written, destroys nothing. Mutation: {@code keptFilterChanged} does not make the
     * machine wait.
     */
    @GameTest(template = ARENA, timeoutTicks = 1_500)
    public static void aFilterThatIsBeingSetDestroysNothing(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        var steps = helper.startSequence();
        for (Place place : places(helper)) {
            steps.thenExecute(() -> {
                WorldFilterTests.clear(helper);
                place.lay.run();
            }).thenIdle(2).thenExecute(() -> keep(machine(helper), forNothing()));
            steps.thenIdle(SETTLING - 5).thenExecute(() -> keep(machine(helper), ModItems.FILTER.toStack()));
            steps.thenIdle(SETTLING + place.ticks).thenExecute(() -> {
                Result result = Result.of(helper, place, 0);
                if (result.one != 1 || result.other == 0) {
                    wrong.add(place.name + " has " + result.one + " " + place.one + " and " + result.other + " " + place.other);
                }
            });
        }
        steps.thenExecute(() -> {
            WorldFilterTests.clear(helper);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ what its window says

    /**
     * Each of the two slots wears its own sign and says in four rows at most, in both languages, what a Filter there does; the first says how
     * a mob, a plant or a block gets onto it. Said on the empty slot and on the Filter in it, which is not told to be put in. Mutations: both
     * slots wear one sign; the second says what the first does; a slot with a Filter says what an empty one does.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void bothSlotsSayWhatTheyAreFor(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        List<String> wrong = new ArrayList<>();
        for (Place place : places(helper)) {
            WorldFilterTests.clear(helper);
            place.lay.run();
            LogicPadTests.rightClick(helper, player, MACHINE, false);
            if (!(player.containerMenu instanceof MachineMenu<?> menu) || menu.filterSlots().size() != 2) {
                wrong.add("the rig: " + place.name + " opens " + player.containerMenu.getClass().getSimpleName());
                continue;
            }
            List<MachineMenu.FilterSlot> slots = menu.filterSlots();
            if (slots.get(0).sign() == null || slots.get(1).sign() == null || slots.get(0).sign().equals(slots.get(1).sign())) {
                wrong.add(place.name + ": both slots wear " + slots.get(0).sign());
            }
            for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                List<String> first = said(menu, 0, language.getValue());
                List<String> second = said(menu, 1, language.getValue());
                if (first.stream().anyMatch(second::contains)) {
                    wrong.add(place.name + " in " + language.getKey() + ": both slots say " + first);
                }
                List<List<String>> all = new ArrayList<>(List.of(first, second));
                for (int slot = 0; slot < 2; slot++) {
                    slots.get(slot).set(new ItemStack(ModItems.FILTER.get()));
                    List<String> filled = said(menu, slot, language.getValue());
                    slots.get(slot).set(ItemStack.EMPTY);
                    all.add(filled);
                    List<String> empty = all.get(slot);
                    if (filled.getFirst().equals(empty.getFirst()) || !filled.subList(1, filled.size()).equals(empty.subList(1, empty.size()))) {
                        wrong.add(place.name + " in " + language.getKey() + ": with a Filter in it a slot says " + filled + " and without " + empty);
                    }
                }
                for (List<String> lines : all) {
                    int rows = lines.stream().mapToInt(KeptFilterTests::rows).sum();
                    if (lines.size() < 2 || rows > ROWS || lines.stream().anyMatch(line -> line.isBlank() || line.startsWith("gui."))) {
                        wrong.add(place.name + " in " + language.getKey() + ": " + rows + " rows of " + lines);
                    }
                }
            }
            player.closeContainer();
        }
        WorldFilterTests.clear(helper);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        helper.succeed();
    }

    private static List<String> said(MachineMenu<?> menu, int slot, Map<String, String> language) {
        return menu.filterSlotHint(menu.filterSlots().get(slot)).stream().map(line -> TextWidth.asWritten(line, language)).toList();
    }

    /** Rows a line takes in a tooltip, broken between words. */
    private static int rows(String line) {
        int rows = 1;
        String row = "";
        for (String word : line.split(" ")) {
            String longer = row.isEmpty() ? word : row + " " + word;
            if (TextWidth.width(longer) > ROW && !row.isEmpty()) {
                rows++;
                row = word;
            } else {
                row = longer;
            }
        }
        return rows;
    }
}
