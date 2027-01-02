package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static dev.symo.actualgenerators.gametest.GearRigs.NICKEL;
import static dev.symo.actualgenerators.gametest.GearRigs.crystal;
import static dev.symo.actualgenerators.gametest.GearRigs.enchantment;
import static dev.symo.actualgenerators.gametest.GearRigs.fitted;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.GearRigs.lying;
import static dev.symo.actualgenerators.gametest.GearRigs.module;
import static dev.symo.actualgenerators.gametest.GearRigs.sweep;

/**
 * The tool in the Block Shifter: it does there what it does in a hand, wears as it does there, and nothing it brings is lost.
 *
 * <p>The tools of other mods are vanilla pickaxes with a name here, and the events of this class are those mods.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class ShifterToolTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos MACHINE = new BlockPos(4, 2, 4);
    /** Two over the machine: nothing there touches it, or the floor. */
    private static final BlockPos SPOT = MACHINE.above(2);
    private static final WorkArea SPOT_ALONE = new WorkArea(1, 1, 1, 0, 2, 0);
    private static final WorkArea ROW_OF_FIVE = new WorkArea(5, 1, 1, 0, 2, 0);
    /** Long enough for a block of a kind it knows, and the look before it. */
    private static final int ONE_BLOCK = 20;

    /** Takes the block there and then and calls the game's own breaking off, as a tool of another mod does. */
    static final String TAKES_IT_ITSELF = "takes it itself";
    /** Takes the eight blocks around it in the same layer as well. */
    static final String TAKES_NINE = "takes nine";
    /** Three stacks of nuggets more with every block. */
    private static final String PAYS_MORE = "pays more";
    /** What a block drops goes into the pockets of whoever holds it. */
    private static final String INTO_THE_POCKETS = "into the pockets";

    private ShifterToolTests() {
    }

    // ------------------------------------------------------------------ the other mods

    private static boolean inItsOwn;

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        ItemStack held = event.getPlayer().getMainHandItem();
        if (inItsOwn || !(event.getLevel() instanceof ServerLevel level) || !(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        inItsOwn = true;
        try {
            if (isA(held, TAKES_IT_ITSELF)) {
                BlockPos pos = event.getPos();
                BlockState state = event.getState();
                event.setCanceled(true);
                if (!CommonHooks.fireBlockBreak(level, GameType.SURVIVAL, player, pos, state).isCanceled()) {
                    held.mineBlock(level, state, pos, player);
                    level.removeBlock(pos, false);
                    Block.dropResources(state, level, pos, null, player, held);
                    Block.popResource(level, pos, new ItemStack(Items.GOLD_NUGGET));
                }
            } else if (isA(held, TAKES_NINE)) {
                for (BlockPos pos : BlockPos.betweenClosed(event.getPos().offset(-1, 0, -1), event.getPos().offset(1, 0, 1))) {
                    if (!pos.equals(event.getPos()) && !level.getBlockState(pos).isAir()) {
                        player.gameMode.destroyBlock(pos.immutable());
                    }
                }
            }
        } finally {
            inItsOwn = false;
        }
    }

    @SubscribeEvent
    public static void onDrops(BlockDropsEvent event) {
        if (isA(event.getTool(), PAYS_MORE)) {
            for (int stack = 0; stack < 3; stack++) {
                event.getDrops().add(new ItemEntity(event.getLevel(), event.getPos().getX(), event.getPos().getY(), event.getPos().getZ(),
                        new ItemStack(Items.GOLD_NUGGET, 64)));
            }
        } else if (isA(event.getTool(), INTO_THE_POCKETS) && event.getBreaker() instanceof ServerPlayer player) {
            event.getDrops().removeIf(drop -> player.getInventory().add(drop.getItem()));
        }
    }

    private static boolean isA(ItemStack tool, String name) {
        Component called = tool.get(DataComponents.CUSTOM_NAME);
        return called != null && called.getString().equals(name);
    }

    static ItemStack tool(Item kind, String name) {
        ItemStack tool = new ItemStack(kind);
        tool.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return tool;
    }

    // ------------------------------------------------------------------ the rig

    private static BlockShifterBlockEntity shifter(GameTestHelper helper) {
        return EnergyBalanceTests.at(helper, MACHINE, BlockShifterBlockEntity.class);
    }

    /** One with this tool, that knows every kind of block it is about to meet. */
    private static BlockShifterBlockEntity stand(GameTestHelper helper, String mode, WorkArea area, ItemStack tool, Block... known) {
        BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
        set(shifter, mode, area, tool, known);
        // What the machine of the case before had in it lies there.
        sweep(helper);
        return shifter;
    }

    private static void set(BlockShifterBlockEntity shifter, String mode, WorkArea area, ItemStack tool, Block... known) {
        List<String> lines = new ArrayList<>(List.of("mode=" + mode));
        for (Block kind : known) {
            lines.add("kind=" + BuiltInRegistries.BLOCK.getKey(kind));
        }
        shifter.applyLearned(lines);
        shifter.setArea(area);
        put(shifter.toolHandler(), tool);
    }

    private static void put(IItemHandler slot, ItemStack stack) {
        ((IItemHandlerModifiable) slot).setStackInSlot(0, stack);
    }

    private static ItemStack inIt(BlockShifterBlockEntity shifter) {
        return shifter.toolHandler().getStackInSlot(0);
    }

    private static List<BlockPos> row() {
        return BlockPos.betweenClosedStream(SPOT.west(2), SPOT.east(2)).map(BlockPos::immutable).toList();
    }

    private static List<BlockPos> sheet(BlockPos middle, int reach) {
        return BlockPos.betweenClosedStream(middle.offset(-reach, 0, -reach), middle.offset(reach, 0, reach)).map(BlockPos::immutable).toList();
    }

    private static int standing(GameTestHelper helper, List<BlockPos> places, Block kind) {
        return (int) places.stream().filter(pos -> helper.getBlockState(pos).is(kind)).count();
    }

    private static ItemStack enchanted(GameTestHelper helper, Item kind, ResourceKey<Enchantment> with, int level) {
        ItemStack tool = new ItemStack(kind);
        tool.enchant(enchantment(helper, with), level);
        return tool;
    }

    private static Map<Item, Integer> held(IItemHandler slots) {
        Map<Item, Integer> held = new TreeMap<>(java.util.Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            ItemStack stack = slots.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                held.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return held;
    }

    private static String inTheSlots(GameTestHelper helper) {
        return held(shifter(helper).outputHandler()).toString().replace("minecraft:", "");
    }

    // ------------------------------------------------------------------ as in a hand

    private record Case(String name, ItemStack tool, WorkArea area, Consumer<BlockPos> laid, Supplier<Block> kind) {
    }

    /**
     * Whatever a block gives a player with this tool it gives the machine, and the tool is as worn afterwards: a tall flower that drops
     * before it goes, a door of two halves, ice that leaves water, leaves for shears. Nothing lies on the ground, and no experience.
     * Mutations: {@code breakingWithATool} does not ask for the last word of a block, it does not have the tool mine the block,
     * {@code onJoin} lets go what is thrown down.
     */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void aToolDoesInItWhatItDoesInAHand(GameTestHelper helper) {
        WorkArea two = new WorkArea(1, 2, 1, 0, 2, 0);
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        List<Case> cases = List.of(
                one(helper, "a pickaxe on stone", new ItemStack(Items.IRON_PICKAXE), Blocks.STONE.defaultBlockState()),
                one(helper, "a pickaxe on dirt", new ItemStack(Items.IRON_PICKAXE), Blocks.DIRT.defaultBlockState()),
                one(helper, "a Silk Touch pickaxe on ice", enchanted(helper, Items.DIAMOND_PICKAXE, Enchantments.SILK_TOUCH, 1), Blocks.ICE.defaultBlockState()),
                one(helper, "a pickaxe on ice", new ItemStack(Items.IRON_PICKAXE), Blocks.ICE.defaultBlockState()),
                one(helper, "a pickaxe on diamond ore", new ItemStack(Items.IRON_PICKAXE), Blocks.DIAMOND_ORE.defaultBlockState()),
                one(helper, "an axe on a log", new ItemStack(Items.STONE_AXE), Blocks.OAK_LOG.defaultBlockState()),
                one(helper, "a shovel on snow", new ItemStack(Items.IRON_SHOVEL), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 5)),
                one(helper, "shears on leaves", new ItemStack(Items.SHEARS), leaves),
                one(helper, "a sword on a cobweb", new ItemStack(Items.IRON_SWORD), Blocks.COBWEB.defaultBlockState()),
                one(helper, "a hoe on hay", new ItemStack(Items.IRON_HOE), Blocks.HAY_BLOCK.defaultBlockState()),
                new Case("a pickaxe on a door", new ItemStack(Items.IRON_PICKAXE), two, pos -> {
                    helper.setBlock(pos.below(), Blocks.DIRT);
                    helper.getLevel().setBlock(helper.absolutePos(pos), Blocks.OAK_DOOR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    helper.getLevel().setBlock(helper.absolutePos(pos.above()), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }, () -> Blocks.OAK_DOOR),
                new Case("shears on tall grass", new ItemStack(Items.SHEARS), two, pos -> {
                    helper.setBlock(pos.below(), Blocks.DIRT);
                    DoublePlantBlock.placeAt(helper.getLevel(), Blocks.TALL_GRASS.defaultBlockState(), helper.absolutePos(pos), Block.UPDATE_CLIENTS);
                }, () -> Blocks.TALL_GRASS),
                new Case("a pickaxe on a sunflower", new ItemStack(Items.IRON_PICKAXE), two, pos -> {
                    helper.setBlock(pos.below(), Blocks.DIRT);
                    DoublePlantBlock.placeAt(helper.getLevel(), Blocks.SUNFLOWER.defaultBlockState(), helper.absolutePos(pos), Block.UPDATE_CLIENTS);
                }, () -> Blocks.SUNFLOWER));
        List<String> wrong = new ArrayList<>();
        var steps = helper.startSequence();
        for (Case each : cases) {
            Map<Item, Integer> byHand = new TreeMap<>(java.util.Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
            int[] worn = new int[1];
            steps.thenExecute(() -> {
                helper.setBlock(MACHINE, Blocks.AIR);
                sheet(SPOT, 1).forEach(pos -> List.of(pos.above(), pos, pos.below()).forEach(at -> helper.setBlock(at, Blocks.AIR)));
                sweep(helper);
                each.laid.accept(SPOT);
                ServerPlayer player = GearTests.holding(helper, each.tool.copy());
                GearRigs.stand(helper, player, new net.minecraft.world.phys.Vec3(4.5, 4, 1.5), SPOT);
                GearRigs.breakBlock(helper, player, SPOT);
                GearRigs.drops(helper).forEach(drop -> byHand.merge(drop.getItem().getItem(), drop.getItem().getCount(), Integer::sum));
                worn[0] = player.getMainHandItem().getDamageValue();
                helper.assertTrue(!byHand.isEmpty() || each.name.equals("a pickaxe on ice"), "the rig: " + each.name + " gives a player something");
                sweep(helper);
                Plot.all(helper, ExperienceOrb.class).forEach(ExperienceOrb::discard);
                helper.setBlock(SPOT, Blocks.AIR);
                each.laid.accept(SPOT);
                stand(helper, "break", each.area, each.tool.copy(), each.kind.get());
            }).thenIdle(ONE_BLOCK).thenExecute(() -> {
                BlockShifterBlockEntity shifter = shifter(helper);
                if (!held(shifter.outputHandler()).equals(byHand)) {
                    wrong.add(each.name + " gives " + held(shifter.outputHandler()) + " and a player " + byHand);
                }
                if (inIt(shifter).getDamageValue() != worn[0]) {
                    wrong.add(each.name + " wears by " + inIt(shifter).getDamageValue() + " and in a hand by " + worn[0]);
                }
                if (lying(helper, null) != 0 || !Plot.all(helper, ExperienceOrb.class).isEmpty()) {
                    wrong.add(each.name + " leaves " + lying(helper, null) + " items and " + Plot.all(helper, ExperienceOrb.class).size() + " orbs on the ground");
                }
                if (helper.getBlockState(SPOT).is(each.kind.get())) {
                    wrong.add(each.name + " leaves it standing");
                }
            });
        }
        steps.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong))).thenSucceed();
    }

    // ------------------------------------------------------------------ one tool for three

    private static final ResourceLocation PAXEL = ResourceLocation.fromNamespaceAndPath("gametest", "paxel");

    /** A pickaxe, an axe and a shovel in one, which no mod has to be there for: on a server for these tests alone. */
    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        if (GameTestHooks.isGametestServer()) {
            event.register(Registries.ITEM, PAXEL, () -> new Item(new Item.Properties().durability(500).component(DataComponents.TOOL,
                    new Tool(Stream.of(BlockTags.MINEABLE_WITH_PICKAXE, BlockTags.MINEABLE_WITH_AXE, BlockTags.MINEABLE_WITH_SHOVEL)
                            .map(kind -> Tool.Rule.minesAndDrops(kind, 8)).toList(), 1, 1))) {
                @Override
                public int getEnchantmentValue(ItemStack stack) {
                    return 10;
                }
            });
        }
    }

    /** So many pushes of FE and no more: one that takes little at a time and holds the most a number can would be filled for ever. */
    private static final int PUSHES = 1_000;

    /** Every item that is the right tool for what a pickaxe, an axe and a shovel dig each, with FE in it where it runs on any. */
    private static List<ItemStack> toolsForAllThree() {
        List<ItemStack> found = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            try {
                ItemStack tool = new ItemStack(item);
                IEnergyStorage door = tool.getCapability(Capabilities.EnergyStorage.ITEM);
                for (int push = 0; door != null && push < PUSHES && door.receiveEnergy(Integer.MAX_VALUE, false) > 0; push++) {
                    // Until it is full.
                }
                if (Stream.of(Blocks.STONE, Blocks.OAK_LOG, Blocks.DIRT).allMatch(block -> tool.getDestroySpeed(block.defaultBlockState()) > 1)
                        && tool.isCorrectToolForDrops(Blocks.STONE.defaultBlockState())) {
                    found.add(tool);
                }
            } catch (RuntimeException | LinkageError notHere) {
                ActualGenerators.LOGGER.info("[shifter] {} is not asked: {}", BuiltInRegistries.ITEM.getKey(item), notHere.toString());
            }
        }
        return found;
    }

    private record Dig(String name, ItemStack tool, List<Block> row) {
    }

    /**
     * One tool that digs stone, wood and earth does all of it in the machine, as it does in a hand: the same drops and the same wear, with no
     * enchantment, with Silk Touch and with Fortune on it. Found by asking every item there is, so those of other mods are walked where there are some. Mutations: the
     * machine asks for a pickaxe; the enchantments are left off the tool while it is in the hand; a use goes into each block twice.
     */
    @GameTest(template = ARENA, timeoutTicks = 20_000)
    public static void oneToolForAllThreeDigsAllThree(GameTestHelper helper) {
        List<Block> three = List.of(Blocks.STONE, Blocks.OAK_LOG, Blocks.DIRT);
        List<Block> forSilk = List.of(Blocks.STONE, Blocks.GRASS_BLOCK, Blocks.COAL_ORE);
        List<Block> ores = List.of(Blocks.COAL_ORE, Blocks.COAL_ORE, Blocks.COAL_ORE, Blocks.COAL_ORE, Blocks.COAL_ORE);
        List<String> wrong = new ArrayList<>();
        List<ItemStack> tools = toolsForAllThree();
        helper.assertTrue(tools.stream().anyMatch(tool -> BuiltInRegistries.ITEM.getKey(tool.getItem()).equals(PAXEL)), "the rig: nobody finds its own tool");
        ActualGenerators.LOGGER.info("[shifter] {} tools dig stone, wood and earth: {}", tools.size(), tools);
        var steps = helper.startSequence();
        for (ItemStack tool : tools) {
            ItemStack silk = tool.copy();
            silk.enchant(enchantment(helper, Enchantments.SILK_TOUCH), 1);
            ItemStack fortune = tool.copy();
            fortune.enchant(enchantment(helper, Enchantments.FORTUNE), 30);
            for (Dig dig : List.of(new Dig(tool + " as it is", tool, three), new Dig(tool + " with Silk Touch", silk, forSilk), new Dig(tool + " with Fortune", fortune, ores))) {
                Map<Item, Integer> byHand = new TreeMap<>(java.util.Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
                int[] worn = new int[1];
                steps.thenExecute(() -> {
                    helper.setBlock(MACHINE, Blocks.AIR);
                    row().forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    sweep(helper);
                    ServerPlayer player = GearTests.holding(helper, dig.tool.copy());
                    for (int at = 0; at < dig.row.size(); at++) {
                        helper.setBlock(row().get(at), dig.row.get(at));
                        GearRigs.stand(helper, player, new net.minecraft.world.phys.Vec3(row().get(at).getX() + 0.5, 4, 1.5), row().get(at));
                        GearRigs.breakBlock(helper, player, row().get(at));
                    }
                    GearRigs.drops(helper).forEach(drop -> byHand.merge(drop.getItem().getItem(), drop.getItem().getCount(), Integer::sum));
                    worn[0] = player.getMainHandItem().getDamageValue();
                    sweep(helper);
                    Plot.all(helper, ExperienceOrb.class).forEach(ExperienceOrb::discard);
                    for (int at = 0; at < dig.row.size(); at++) {
                        helper.setBlock(row().get(at), dig.row.get(at));
                    }
                    stand(helper, "break", ROW_OF_FIVE, dig.tool.copy(), dig.row.toArray(Block[]::new));
                }).thenIdle(dig.row.size() * ONE_BLOCK).thenExecute(() -> {
                    Map<Item, Integer> gave = held(shifter(helper).outputHandler());
                    if (dig.row == ores) {
                        if (gave.getOrDefault(Items.COAL, 0) <= ores.size() || gave.size() != 1) {
                            wrong.add(dig.name + " gives " + gave + " out of five ores");
                        }
                    } else if (!gave.equals(byHand)) {
                        wrong.add(dig.name + " gives " + gave + ", and in a hand " + byHand);
                    }
                    if (inIt(shifter(helper)).getDamageValue() != worn[0]) {
                        wrong.add(dig.name + " wears by " + inIt(shifter(helper)).getDamageValue() + " and in a hand by " + worn[0]);
                    }
                    if (BuiltInRegistries.ITEM.getKey(dig.tool.getItem()).equals(PAXEL)) {
                        String should = dig.row == three ? "{cobblestone=1, dirt=1, oak_log=1}" : dig.row == forSilk ? "{coal_ore=1, grass_block=1, stone=1}" : null;
                        helper.assertTrue(should == null || inTheSlots(helper).equals(should), dig.name + " gives " + inTheSlots(helper));
                        helper.assertValueEqual(inIt(shifter(helper)).getDamageValue(), dig.row.size(), "uses of " + dig.name);
                    }
                    if (row().stream().anyMatch(pos -> !helper.getBlockState(pos).isAir())) {
                        wrong.add(dig.name + " leaves a block standing, and the machine says " + shifter(helper).halt());
                    }
                });
            }
        }
        steps.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong))).thenSucceed();
    }

    private static Case one(GameTestHelper helper, String name, ItemStack tool, BlockState state) {
        return new Case(name, tool, SPOT_ALONE, pos -> helper.setBlock(pos, state), state::getBlock);
    }

    /** One use a block, and none for a block the tool is not the right one for, which the machine takes by itself. Mutation: the right tool is not asked for. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aToolThatIsNotTheRightOneIsSpared(GameTestHelper helper) {
        List<Block> kinds = List.of(Blocks.STONE, Blocks.OBSIDIAN, Blocks.OAK_LOG, Blocks.IRON_ORE, Blocks.STONE);
        helper.startSequence().thenExecute(() -> {
            for (int at = 0; at < 5; at++) {
                helper.setBlock(row().get(at), kinds.get(at));
            }
            stand(helper, "break", ROW_OF_FIVE, new ItemStack(Items.WOODEN_PICKAXE), kinds.toArray(Block[]::new));
        }).thenIdle(80).thenExecute(() -> {
            helper.assertValueEqual(inTheSlots(helper), "{cobblestone=2, oak_log=1, obsidian=1, raw_iron=1}", "what five blocks give");
            helper.assertValueEqual(inIt(shifter(helper)).getDamageValue(), 3, "uses of a wooden pickaxe for two stones and a log, beside obsidian and iron ore");
        }).thenSucceed();
    }

    /**
     * With two uses left one block goes, and then the machine stands still, says why, and the tool is in its slot. Another tool and it
     * goes on. Mutations: {@code isWorn} is false; {@code whyNotStart} does not ask for the tool.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void itStopsBeforeTheToolBreaks(GameTestHelper helper) {
        for (Item kind : List.of(Items.IRON_PICKAXE, Items.IRON_SWORD)) {
            helper.assertFalse(BlockShifterBlockEntity.isWorn(new ItemStack(kind)), "a new " + kind + " is worn out");
        }
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        tool.setDamageValue(tool.getMaxDamage() - 3);
        helper.startSequence().thenExecute(() -> {
            row().forEach(pos -> helper.setBlock(pos, Blocks.STONE));
            stand(helper, "break", ROW_OF_FIVE, tool, Blocks.STONE);
            ShowroomStations.upgrade(helper, MACHINE, UpgradeType.STACK, 4);
        }).thenIdle(60).thenExecute(() -> {
            helper.assertValueEqual(standing(helper, row(), Blocks.STONE), 3, "stones left by a pickaxe with three uses in it");
            helper.assertTrue(inIt(shifter(helper)).is(Items.IRON_PICKAXE), "the pickaxe is gone");
            helper.assertValueEqual(inIt(shifter(helper)).getMaxDamage() - inIt(shifter(helper)).getDamageValue(), 1, "uses left in it");
            helper.assertValueEqual(shifter(helper).halt(), Halt.TOOL_WORN, "what the machine says");
            put(shifter(helper).toolHandler(), new ItemStack(Items.IRON_PICKAXE));
        }).thenIdle(60).thenExecute(() -> {
            helper.assertValueEqual(standing(helper, row(), Blocks.STONE), 0, "stones left with a new pickaxe");
            helper.assertValueEqual(inIt(shifter(helper)).getDamageValue(), 3, "uses of the new one");
            helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler()), 5, "cobblestone");
        }).thenSucceed();
    }

    /** A hundred stones cost a tool with Unbreaking III about 25 uses, and neither none nor all. Mutation: the tool is worn by hand, one a block. */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void unbreakingCounts(GameTestHelper helper) {
        List<BlockPos> stones = BlockPos.betweenClosedStream(SPOT.offset(0, 0, 0), SPOT.offset(9, 0, 9)).map(BlockPos::immutable).toList();
        helper.startSequence().thenExecute(() -> {
            stones.forEach(pos -> helper.setBlock(pos, Blocks.STONE));
            BlockShifterBlockEntity shifter = stand(helper, "break", SPOT_ALONE, enchanted(helper, Items.IRON_PICKAXE, Enchantments.UNBREAKING, 3), Blocks.STONE);
            EnergyBalanceTests.fit(shifter, true);
            shifter.setArea(new WorkArea(10, 1, 10, 4, 2, 4));
            WorldMachineRigs.power(shifter);
        }).thenIdle(60).thenExecute(() -> {
            helper.assertValueEqual(standing(helper, stones, Blocks.STONE), 0, "stones left of a hundred");
            int worn = inIt(shifter(helper)).getDamageValue();
            helper.assertTrue(worn > 4 && worn < 60, "a hundred stones cost a pickaxe with Unbreaking III " + worn + " uses");
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ beside the book

    /**
     * The book and the tool in one machine: of each enchantment the better level, Silk Touch before Fortune as on any tool. The tool keeps
     * its own ones alone, and the book wears by the block as ever. Mutations: {@code joinTheBook} does nothing, {@code partTheBook} does nothing.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void theBookWorksOnTheToolBesideIt(GameTestHelper helper) {
        ItemStack plain = new ItemStack(Items.IRON_PICKAXE);
        ItemStack silk = enchanted(helper, Items.IRON_PICKAXE, Enchantments.SILK_TOUCH, 1);
        ItemStack bothAlready = enchanted(helper, Items.IRON_PICKAXE, Enchantments.FORTUNE, 1);
        record Pair(String name, ItemStack tool, ItemStack book, Item gives) {
        }
        List<Pair> pairs = List.of(new Pair("a plain pickaxe and Silk Touch", plain, EnergyBalanceTests.book(helper, Enchantments.SILK_TOUCH, 1), Items.COAL_ORE),
                new Pair("a Silk Touch pickaxe and Fortune", silk, EnergyBalanceTests.book(helper, Enchantments.FORTUNE, 3), Items.COAL_ORE),
                new Pair("a Fortune pickaxe and Silk Touch", bothAlready, EnergyBalanceTests.book(helper, Enchantments.SILK_TOUCH, 1), Items.COAL_ORE),
                new Pair("a Fortune I pickaxe and Fortune III", bothAlready, EnergyBalanceTests.book(helper, Enchantments.FORTUNE, 3), Items.COAL));
        var steps = helper.startSequence();
        for (Pair pair : pairs) {
            steps.thenExecute(() -> {
                sheet(SPOT, 2).forEach(pos -> helper.setBlock(pos, Blocks.COAL_ORE));
                BlockShifterBlockEntity shifter = stand(helper, "break", WorldMachineRigs.sheet(2), pair.tool.copy(), Blocks.COAL_ORE);
                EnergyBalanceTests.fit(shifter, true);
                // The last tier would spare the book.
                shifter.tierSlot().setStackInSlot(0, ModItems.NETHERITE_TIER_UPGRADE.toStack());
                WorldMachineRigs.power(shifter);
                put(shifter.bookHandler(), pair.book.copy());
            }).thenIdle(40).thenExecute(() -> {
                BlockShifterBlockEntity shifter = shifter(helper);
                int got = WorldMachineRigs.count(shifter.outputHandler(), pair.gives);
                helper.assertTrue(pair.gives == Items.COAL ? got >= 40 : got == 25, pair.name + " got " + held(shifter.outputHandler()) + " out of 25 coal ores");
                helper.assertValueEqual(inIt(shifter).getOrDefault(DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY),
                        pair.tool.getOrDefault(DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY),
                        "the enchantments of the tool after " + pair.name);
                helper.assertValueEqual(BlockShifterBlockEntity.blocksLeft(shifter.bookHandler().getStackInSlot(0)), 14_336 - 25, "blocks left in the book after " + pair.name);
                helper.assertValueEqual(inIt(shifter).getDamageValue(), 25, "uses of the tool of " + pair.name);
            });
        }
        steps.thenSucceed();
    }

    // ------------------------------------------------------------------ the tools of other mods

    /**
     * One that breaks the block itself and calls the game's breaking off: the block counts as taken, what it threw down is in the slots,
     * and no claim is blamed. Mutations: a question called off is a refusal, as it is to {@code breaking}; {@code onJoin} lets go what is thrown down.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aToolThatBreaksByItselfHasNotBeenRefused(GameTestHelper helper) {
        var steps = helper.startSequence();
        for (String mode : List.of("break", "swap")) {
            steps.thenExecute(() -> {
                row().forEach(pos -> helper.setBlock(pos, Blocks.STONE));
                BlockShifterBlockEntity shifter = stand(helper, mode, ROW_OF_FIVE, tool(Items.IRON_PICKAXE, TAKES_IT_ITSELF), Blocks.STONE, Blocks.BRICKS);
                shifter.inputHandler().insertItem(0, new ItemStack(Blocks.BRICKS, 5), false);
            }).thenIdle(90).thenExecute(() -> {
                helper.assertValueEqual(standing(helper, row(), mode.equals("break") ? Blocks.AIR : Blocks.BRICKS), 5, "places worked, on " + mode);
                helper.assertValueEqual(inTheSlots(helper), "{cobblestone=5, gold_nugget=5}", "what is in the slots, on " + mode);
                helper.assertValueEqual(lying(helper, null), 0, "items on the ground, on " + mode);
                helper.assertValueEqual(inIt(shifter(helper)).getDamageValue(), 5, "uses, on " + mode);
                helper.assertTrue(shifter(helper).halt() != Halt.CLAIMED, "a tool that broke the block itself counts as a claim's no, on " + mode);
            });
        }
        steps.thenSucceed();
    }

    /** What a tool puts into the pockets of its holder is not lost with the stand-in. Mutation: {@code takeFrom} is not called. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatGoesIntoThePocketsOfTheStandInIsInTheSlots(GameTestHelper helper) {
        helper.startSequence().thenExecute(() -> {
            row().forEach(pos -> helper.setBlock(pos, Blocks.STONE));
            stand(helper, "break", ROW_OF_FIVE, tool(Items.IRON_PICKAXE, INTO_THE_POCKETS), Blocks.STONE);
        }).thenIdle(90).thenExecute(() -> {
            helper.assertValueEqual(inTheSlots(helper), "{cobblestone=5}", "what is in the slots");
            helper.assertValueEqual(inIt(shifter(helper)).getDamageValue(), 5, "uses of the tool");
        }).thenSucceed();
    }

    /**
     * One that takes nine at a time, over the edge of the area and over what the machine leaves alone: nothing outside goes, no chest, nothing
     * its Filter keeps, nothing a claim keeps, and the rest all comes into the slots. Every block is one use. Mutation: {@code onBreak} of
     * {@code ToolAtWork} calls nothing off; it does not ask the area; it does not ask the Filter.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aToolThatTakesNineTakesNothingTheMachineWouldNot(GameTestHelper helper) {
        BlockPos kept = SPOT.offset(1, 0, 1);
        BlockPos chest = SPOT.offset(-1, 0, 0);
        BlockPos claimed = SPOT.offset(0, 0, -1);
        List<BlockPos> inside = sheet(SPOT, 2);
        List<BlockPos> outside = new ArrayList<>(sheet(SPOT, 3));
        outside.removeAll(inside);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "Claimed");
        Runnable[] over = new Runnable[1];
        helper.startSequence().thenExecute(() -> {
            sheet(SPOT, 3).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
            helper.setBlock(kept, Blocks.DIRT);
            helper.setBlock(chest, Blocks.CHEST);
            ((ChestBlockEntity) helper.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND));
            BlockShifterBlockEntity shifter = stand(helper, "break", WorldMachineRigs.sheet(2), tool(Items.IRON_PICKAXE, TAKES_NINE), Blocks.STONE, Blocks.DIRT);
            shifter.setPlacer(player.getUUID());
            ShowroomStations.upgrade(helper, MACHINE, UpgradeType.STACK, 4);
            ItemStack filter = ModItems.FILTER.toStack();
            FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)).withBlacklist(true)));
            put(shifter.filterSlot(), filter);
            over[0] = WorldMachineRigs.onBreak(helper, player, claimed, event -> event.setCanceled(true));
        }).thenIdle(160).thenExecute(() -> {
            over[0].run();
            helper.assertValueEqual(standing(helper, outside, Blocks.STONE), outside.size(), "stones left around the area");
            helper.assertBlockPresent(Blocks.DIRT, kept);
            helper.assertBlockPresent(Blocks.CHEST, chest);
            helper.assertBlockPresent(Blocks.STONE, claimed);
            helper.assertValueEqual(standing(helper, inside, Blocks.AIR), 22, "blocks taken in the area");
            helper.assertValueEqual(inTheSlots(helper), "{cobblestone=22}", "what is in the slots");
            helper.assertValueEqual(inIt(shifter(helper)).getDamageValue(), 22, "uses of the tool");
            helper.assertValueEqual(lying(helper, null), 0, "items on the ground");
        }).thenSucceed();
    }

    /**
     * A tool makes the machine no faster and no slower, whatever it takes at a time: as many blocks a batch, in the same ticks. Mutations:
     * {@code takesAlong} does not ask how much of the operation is left; {@code tookAlong} is not told.
     */
    @GameTest(template = FIELD, timeoutTicks = 800)
    public static void theMachineKeepsItsPaceWithAnyTool(GameTestHelper helper) {
        List<String> paces = new ArrayList<>();
        List<String> names = List.of("no tool", "a pickaxe", TAKES_IT_ITSELF, TAKES_NINE);
        var steps = helper.startSequence();
        for (String name : names) {
            List<Integer> pace = new ArrayList<>();
            int[] left = {25};
            int[] idle = new int[1];
            steps.thenExecute(() -> {
                sheet(SPOT, 2).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
                stand(helper, "break", WorldMachineRigs.sheet(2), name.equals("no tool") ? ItemStack.EMPTY : tool(Items.IRON_PICKAXE, name), Blocks.STONE);
                ShowroomStations.upgrade(helper, MACHINE, UpgradeType.STACK, 4);
                left[0] = 25;
            }).thenExecuteFor(80, () -> {
                int now = standing(helper, sheet(SPOT, 2), Blocks.STONE);
                if (now < left[0]) {
                    pace.add(idle[0]);
                    pace.add(left[0] - now);
                    idle[0] = 0;
                }
                idle[0]++;
                left[0] = now;
            }).thenExecute(() -> paces.add(name + " " + pace.subList(1, pace.size())));
        }
        steps.thenExecute(() -> {
            String usual = paces.getFirst().substring(names.getFirst().length());
            helper.assertTrue(usual.startsWith(" [9, "), "the rig: nine at a time, not" + usual);
            for (int at = 1; at < names.size(); at++) {
                helper.assertValueEqual(paces.get(at).substring(names.get(at).length()), usual, "blocks and the ticks between them with " + names.get(at));
            }
        }).thenSucceed();
    }

    /** With its stand-in the claim of whoever placed it is asked for every block, and what it refuses stands and costs no use. Mutation: {@code breakingWithATool} does not ask. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aClaimIsAskedForEveryBlockOfATool(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "Claimed");
        BlockPos claimed = row().get(2);
        var steps = helper.startSequence();
        for (String name : List.of("a pickaxe", TAKES_IT_ITSELF, TAKES_NINE)) {
            Runnable[] over = new Runnable[1];
            int[] asked = new int[1];
            steps.thenExecute(() -> {
                row().forEach(pos -> helper.setBlock(pos, Blocks.STONE));
                stand(helper, "break", ROW_OF_FIVE, tool(Items.IRON_PICKAXE, name), Blocks.STONE).setPlacer(player.getUUID());
                over[0] = WorldMachineRigs.onBreak(helper, player, claimed, event -> {
                    asked[0]++;
                    event.setCanceled(true);
                });
            }).thenIdle(90).thenExecute(() -> {
                over[0].run();
                helper.assertValueEqual(standing(helper, row(), Blocks.STONE), 1, "stones left in the claim by " + name);
                helper.assertBlockPresent(Blocks.STONE, claimed);
                helper.assertTrue(asked[0] > 0, "the claim was not asked about " + name);
                helper.assertValueEqual(inIt(shifter(helper)).getDamageValue(), 4, "uses of " + name);
                helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.COBBLESTONE), 4, "cobblestone by " + name);
                helper.assertValueEqual(shifter(helper).halt(), Halt.CLAIMED, "what the machine says with " + name);
            });
        }
        steps.thenSucceed();
    }

    // ------------------------------------------------------------------ nothing is lost

    /**
     * What a tool gives more than the slots have room for waits in the machine, through a save as well, and no other block is taken until it
     * has found room. A machine broken meanwhile drops it. Mutations: {@code waits} keeps nothing; {@code KEY_WAITING} is not read;
     * {@code takeContents} leaves it out; {@code laysDownWhatWaits} is always true.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void whatHasNoRoomWaitsInTheMachine(GameTestHelper helper) {
        helper.startSequence().thenExecute(() -> {
            row().forEach(pos -> helper.setBlock(pos, Blocks.STONE));
            WorldMachineRigs.fullButForDirt(stand(helper, "break", ROW_OF_FIVE, tool(Items.IRON_PICKAXE, PAYS_MORE), Blocks.STONE).outputHandler());
        }).thenIdle(40).thenExecute(() -> {
            BlockShifterBlockEntity shifter = shifter(helper);
            helper.assertValueEqual(standing(helper, row(), Blocks.STONE), 4, "stones left once there is no room");
            helper.assertValueEqual(WorldMachineRigs.count(shifter.outputHandler(), Items.GOLD_NUGGET), 0, "nuggets in full slots");
            helper.assertValueEqual(lying(helper, null), 0, "items on the ground");
            helper.assertValueEqual(shifter.halt(), Halt.NO_ROOM, "what the machine says");
            Saves.reload(helper, MACHINE);
            // Room for a part of it alone.
            shifter(helper).outputHandler().extractItem(0, Integer.MAX_VALUE, false);
        }).thenIdle(40).thenExecute(() -> {
            BlockShifterBlockEntity shifter = shifter(helper);
            helper.assertValueEqual(standing(helper, row(), Blocks.STONE), 4, "stones left while a part of it waits");
            int there = WorldMachineRigs.count(shifter.outputHandler(), Items.GOLD_NUGGET) + WorldMachineRigs.count(shifter.outputHandler(), Items.COBBLESTONE);
            helper.assertTrue(there > 0, "nothing of what waited came into the slot that is free after a load");
            shifter.outputHandler().extractItem(1, Integer.MAX_VALUE, false);
            shifter.outputHandler().extractItem(2, Integer.MAX_VALUE, false);
            shifter.outputHandler().extractItem(3, Integer.MAX_VALUE, false);
            // No power: it lays down what waits and goes no further.
            shifter.energyStorage().setEnergy(0);
        }).thenIdle(20).thenExecute(() -> {
            BlockShifterBlockEntity shifter = shifter(helper);
            helper.assertValueEqual(WorldMachineRigs.count(shifter.outputHandler(), Items.GOLD_NUGGET), 192, "nuggets in the slots");
            helper.assertValueEqual(WorldMachineRigs.count(shifter.outputHandler(), Items.COBBLESTONE), 1, "cobblestone in the slots");
            EnergyBalanceTests.empty(shifter.outputHandler());
            WorldMachineRigs.fullButForDirt(shifter.outputHandler());
            WorldMachineRigs.power(shifter);
        }).thenIdle(40).thenExecute(() -> {
            helper.assertValueEqual(standing(helper, row(), Blocks.STONE), 3, "stones left once it is full again");
            helper.getLevel().destroyBlock(helper.absolutePos(MACHINE), true);
            helper.assertValueEqual(List.of(lying(helper, Items.GOLD_NUGGET), lying(helper, Items.COBBLESTONE), lying(helper, Items.IRON_PICKAXE)), List.of(192, 1, 1),
                    "nuggets, cobblestone and pickaxes on the ground where the machine was broken");
            sweep(helper);
        }).thenSucceed();
    }

    /** In Swap the new block stands right after the old one went, and what hangs on it never hears of it. Mutation: {@code stays} is false. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatHangsOnASwappedBlockStaysOnIt(GameTestHelper helper) {
        BlockPos torch = SPOT.north();
        helper.startSequence().thenExecute(() -> {
            helper.setBlock(SPOT, Blocks.STONE);
            helper.setBlock(torch, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.NORTH));
            stand(helper, "swap", SPOT_ALONE, new ItemStack(Items.IRON_PICKAXE), Blocks.STONE, Blocks.BRICKS).inputHandler().insertItem(0, new ItemStack(Blocks.BRICKS), false);
        }).thenIdle(ONE_BLOCK).thenExecute(() -> {
            helper.assertBlockPresent(Blocks.BRICKS, SPOT);
            helper.assertBlockPresent(Blocks.WALL_TORCH, torch);
            helper.assertValueEqual(inTheSlots(helper), "{cobblestone=1}", "what is in the slots");
            helper.assertValueEqual(inIt(shifter(helper)).getDamageValue(), 1, "uses of the tool");
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ our own gear, and FE

    /**
     * The Tuning Drill with its Induction module smelts in it, one block or a face at a time, and the Arc Cutter fells of a tree what stands in the
     * area. All of it is in the slots, and the machine fills the tool up. Mutation: {@code isCharged} gives nothing.
     */
    @GameTest(template = FIELD, timeoutTicks = 800)
    public static void ourOwnToolsWorkInItWithTheirModules(GameTestHelper helper) {
        var steps = helper.startSequence();
        for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
            steps.thenExecute(() -> {
                sheet(SPOT, 3).forEach(pos -> helper.setBlock(pos, Blocks.IRON_ORE));
                ItemStack drill = fitted(GearTests.drill(mode, crystal(NICKEL, 20_000)), module(GearModule.INDUCTION));
                BlockShifterBlockEntity shifter = stand(helper, "break", WorldMachineRigs.sheet(2), drill, Blocks.IRON_ORE);
                ShowroomStations.upgrade(helper, MACHINE, UpgradeType.STACK, 4);
            }).thenExecuteFor(100, () -> WorldMachineRigs.power(shifter(helper))).thenExecute(() -> {
                helper.assertValueEqual(inTheSlots(helper), "{iron_ingot=25}", "what a drill on " + mode + " gives");
                helper.assertValueEqual(standing(helper, sheet(SPOT, 3), Blocks.IRON_ORE), 24, "ores left around the area by a drill on " + mode);
                helper.assertValueEqual(lying(helper, null), 0, "items on the ground");
                helper.assertTrue(GearPower.energy(inIt(shifter(helper))) > 20_000, "the drill is down to " + GearPower.energy(inIt(shifter(helper))) + " of 20000 FE beside a full machine");
            });
        }
        steps.thenExecute(() -> {
            sheet(SPOT, 3).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
            BlockPos foot = MACHINE.offset(3, 0, 0);
            helper.setBlock(foot.below(), Blocks.DIRT);
            HarvesterTests.smallTree(helper, foot, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
            stand(helper, "break", new WorkArea(1, 2, 1, 3, 0, 0), fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL)), Blocks.OAK_LOG, Blocks.OAK_LEAVES);
            ShowroomStations.upgrade(helper, MACHINE, UpgradeType.STACK, 4);
        }).thenIdle(60).thenExecute(() -> {
            helper.assertValueEqual(inTheSlots(helper), "{oak_log=2}", "what an Arc Cutter gives of a tree whose two lowest logs are in the area");
            helper.assertValueEqual(lying(helper, Items.OAK_LOG), 0, "logs on the ground");
        }).thenSucceed();
    }

    /**
     * A drained tool is charged before it works, with all the machine has, and the FE are neither lost nor doubled. The machine says "No power"
     * until the tool has enough. Mutations: {@code isCharged} is true for any tool; what it gives is not spent.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aDrainedToolIsChargedFirst(GameTestHelper helper) {
        helper.startSequence().thenExecute(() -> {
            helper.setBlock(SPOT, Blocks.IRON_ORE);
            ItemStack drill = fitted(GearTests.drill(TuningDrillItem.Mode.SINGLE, crystal(NICKEL, 0)), module(GearModule.INDUCTION));
            stand(helper, "break", SPOT_ALONE, drill, Blocks.IRON_ORE).energyStorage().setEnergy(4_000);
        }).thenIdle(40).thenExecute(() -> {
            MachineBlockEntity shifter = shifter(helper);
            helper.assertBlockPresent(Blocks.IRON_ORE, SPOT);
            helper.assertValueEqual(GearPower.energy(inIt(shifter(helper))) + shifter.energyStorage().stored(), 4_000L, "FE in the drill and the machine together");
            helper.assertTrue(GearPower.energy(inIt(shifter(helper))) > 0, "nothing has gone into the drill");
            helper.assertValueEqual(shifter.halt(), Halt.NO_POWER, "what the machine says");
            for (int given = 0; given < 20; given++) {
                shifter.energyStorage().receiveEnergy(1_000, false);
            }
        }).thenIdle(60).thenExecute(() -> {
            helper.assertValueEqual(inTheSlots(helper), "{iron_ingot=1}", "what the charged drill gives");
            helper.assertBlockPresent(Blocks.AIR, SPOT);
        }).thenSucceed();
    }

    /** A drill with no crystal is no tool for anything: the machine works as without one. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aDrillWithoutACrystalIsInNobodysWay(GameTestHelper helper) {
        helper.startSequence().thenExecute(() -> {
            helper.setBlock(SPOT, Blocks.IRON_ORE);
            stand(helper, "break", SPOT_ALONE, ModItems.TUNING_DRILL.toStack(), Blocks.IRON_ORE);
        }).thenIdle(ONE_BLOCK).thenExecute(() ->
                helper.assertValueEqual(inTheSlots(helper), "{raw_iron=1}", "what is in the slots")).thenSucceed();
    }
}
