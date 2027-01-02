package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.BlastFurnaceMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.processing.BlastFurnace;
import dev.symo.actualgenerators.processing.BlastMode;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.recipe.SmeltingIndex;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * A blast furnace set to smelting, in both furnaces and at every size: it does what a plain furnace does by the batch, for the
 * fuel or the FE its config says; nothing is made twice, lost, or made for nothing; a batch that runs ends as what it began as;
 * what it cannot smelt stays where it lies and the window says so; and the recipes it knows are those of the last reload.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PlainSmeltingTests {
    private static final String ARENA = "arena";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** Ticks after a change until the furnace has looked again. */
    private static final int WAIT = 4;

    private PlainSmeltingTests() {
    }

    /** A furnace of one size, and what is wound round it where it runs on FE; no coil is the crude one. */
    private record Box(int size, Block coil) {
        static final Box CRUDE = new Box(3, null);
        static final Box ELECTRIC = new Box(ElectricBlastFurnaceBlockEntity.MIN_STOP, ModBlocks.COPPER_HEATING_COIL.get());

        /** Both heights of the crude one, every size of the electric one, and its smallest on the hotter coil. */
        static List<Box> all() {
            List<Box> all = new ArrayList<>(List.of(CRUDE, new Box(4, null), new Box(ElectricBlastFurnaceBlockEntity.MIN_STOP, ModBlocks.CONSTANTAN_HEATING_COIL.get())));
            for (int stop = ElectricBlastFurnaceBlockEntity.MIN_STOP; stop <= ElectricBlastFurnaceBlockEntity.MAX_STOP; stop++) {
                all.add(new Box(stop, ModBlocks.COPPER_HEATING_COIL.get()));
            }
            return all;
        }

        boolean electric() {
            return coil != null;
        }

        int heat() {
            return ModBlocks.CONSTANTAN_HEATING_COIL.get() == coil ? ModBlocks.CONSTANTAN_HEATING_COIL.get().heat() : ModBlocks.COPPER_HEATING_COIL.get().heat();
        }

        BlockPos inlet() {
            return electric() ? MultiblockRigs.furnaceInlet(CORNER, size) : CORNER.offset(0, 1, 1);
        }

        BlockPos outlet() {
            return electric() ? MultiblockRigs.furnaceOutlet(CORNER, size) : CORNER.offset(2, 1, 1);
        }

        BlockPos controller() {
            return MultiblockRigs.controllerPos(CORNER, electric() ? ElectricBlastFurnaceBlockEntity.side(size) : 3);
        }

        int atOnce() {
            return electric() ? ElectricBlastFurnaceBlockEntity.interiorAt(size) : size - 2;
        }

        /** Ticks of a batch: what the config says at the first heat, or in the shortest box. */
        int ticks() {
            return electric() ? ElectricBlastFurnaceBlockEntity.smeltingTicksAt(heat())
                    : CrudeBlastFurnaceBlockEntity.ticksAtHeight(CrudeBlastFurnaceBlockEntity.smeltingTicks(), size);
        }

        void build(GameTestHelper helper) {
            BlockPos.betweenClosed(CORNER, CORNER.offset(7, 8, 7)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
            if (electric()) {
                MultiblockRigs.buildElectricFurnace(helper, CORNER, size, coil, pos -> true);
            } else {
                MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(), ModBlocks.REFRACTORY_BRICKS.get(), 3, size, 3, pos -> true);
            }
            helper.setBlock(inlet(), ModBlocks.ITEM_INPUT_HATCH.get());
            helper.setBlock(outlet(), ModBlocks.ITEM_OUTPUT_HATCH.get());
        }

        MultiblockControllerBlockEntity at(GameTestHelper helper) {
            return EnergyBalanceTests.at(helper, controller(), MultiblockControllerBlockEntity.class);
        }

        void set(GameTestHelper helper, BlastMode mode) {
            ((BlastFurnace) at(helper)).setMode(mode);
        }

        /** Ticks the batch under way takes; nought where none runs. */
        int duration(GameTestHelper helper) {
            return at(helper) instanceof ElectricBlastFurnaceBlockEntity electric ? electric.lot() > 0 ? electric.duration() : 0
                    : ((CrudeBlastFurnaceBlockEntity) at(helper)).duration();
        }

        void fill(GameTestHelper helper) {
            MachineBlockEntity furnace = at(helper);
            furnace.energyStorage().setEnergy(furnace.energyStorage().capacity());
        }

        IItemHandler in(GameTestHelper helper) {
            return EnergyBalanceTests.at(helper, inlet(), HatchBlockEntity.class).items();
        }

        IItemHandler out(GameTestHelper helper) {
            return EnergyBalanceTests.at(helper, outlet(), HatchBlockEntity.class).items();
        }

        void put(GameTestHelper helper, Item item, int count) {
            put(helper, new ItemStack(item, count));
        }

        void put(GameTestHelper helper, ItemStack stack) {
            int most = stack.getMaxStackSize();
            for (int left = stack.getCount(); left > 0; left -= most) {
                helper.assertTrue(ItemHandlerHelper.insertItem(in(helper), stack.copyWithCount(Math.min(left, most)), false).isEmpty(), "the rig: " + stack + " goes into the input hatch");
            }
        }

        @Override
        public String toString() {
            return electric() ? "the electric furnace of size " + size + " at heat " + heat() : "the crude furnace " + size + " tall";
        }
    }

    /** Runs the steps on both furnaces, one after the other on one spot. */
    private static GameTestSequence onBoth(GameTestHelper helper, BiConsumer<GameTestSequence, Box> steps) {
        GameTestSequence sequence = helper.startSequence();
        for (Box box : List.of(Box.CRUDE, Box.ELECTRIC)) {
            stands(helper, sequence, box);
            steps.accept(sequence, box);
        }
        return sequence;
    }

    private static void stands(GameTestHelper helper, GameTestSequence sequence, Box box) {
        sequence.thenExecute(() -> box.build(helper))
                .thenWaitUntil(() -> helper.assertTrue(box.at(helper).isFormed(), "the rig: " + box + " does not stand"))
                .thenExecuteAfter(2, () -> {
                    if (box.electric()) {
                        box.fill(helper);
                    }
                });
    }

    /** Three batches of cobblestone at every size: as much stone as there was cobblestone, in the config's ticks and for the config's price. */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void everySizeSmeltsByTheBatchForWhatAnItemCosts(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        for (Box box : Box.all()) {
            // What fits beside the coal into a plain hatch of four slots.
            int items = Math.min(3 * box.atOnce(), 192);
            int batches = Math.ceilDiv(items, box.atOnce());
            int[] coal = new int[1];
            long[] spent = new long[1];
            stands(helper, sequence, box);
            sequence.thenExecute(() -> {
                        box.set(helper, BlastMode.SMELTING);
                        if (!box.electric()) {
                            coal[0] = Math.ceilDiv(items * CrudeBlastFurnaceBlockEntity.fuelTicksPerItem(), new ItemStack(Items.COAL).getBurnTime(null));
                            box.put(helper, Items.COAL, coal[0]);
                        }
                        box.put(helper, Items.COBBLESTONE, items);
                    })
                    .thenExecuteFor(WAIT, () -> spent[0] += refilled(helper, box))
                    .thenExecute(() -> {
                        helper.assertValueEqual(items - WorldMachineRigs.count(box.in(helper), Items.COBBLESTONE), Math.min(items, box.atOnce()),
                                box + ": cobblestone the first batch took");
                        helper.assertValueEqual(box.duration(helper), box.ticks(), box + ": ticks of a batch");
                    })
                    .thenExecuteFor(batches * (box.ticks() + 1), () -> spent[0] += refilled(helper, box))
                    .thenExecute(() -> {
                        helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.STONE), items, box + ": stone out of " + items + " cobblestone");
                        helper.assertValueEqual(WorldMachineRigs.count(box.in(helper), Items.COBBLESTONE), 0, box + ": cobblestone left");
                        if (box.at(helper) instanceof CrudeBlastFurnaceBlockEntity crude) {
                            helper.assertValueEqual((coal[0] - WorldMachineRigs.count(box.in(helper), Items.COAL)) * new ItemStack(Items.COAL).getBurnTime(null) - crude.fuelPool(),
                                    items * CrudeBlastFurnaceBlockEntity.fuelTicksPerItem(), box + ": burn ticks " + items + " items took");
                        } else {
                            helper.assertValueEqual(spent[0], (long) items * box.ticks() * ElectricBlastFurnaceBlockEntity.energyPerItemTickAt(box.heat()), box + ": FE " + items + " items took");
                        }
                        ActualGenerators.LOGGER.info("[smelting] {}: {} items a batch of {} ticks, {} an item", box, box.atOnce(), box.ticks(),
                                box.electric() ? spent[0] / items + " FE" : CrudeBlastFurnaceBlockEntity.fuelTicksPerItem() + " burn ticks");
                    });
        }
        sequence.thenSucceed();
    }

    /** What the furnace spent since it was last full; it is full again. */
    private static long refilled(GameTestHelper helper, Box box) {
        if (!box.electric()) {
            return 0;
        }
        MachineBlockEntity furnace = box.at(helper);
        long spent = furnace.energyStorage().capacity() - furnace.energyStorage().stored();
        box.fill(helper);
        return spent;
    }

    /** Turned while it makes steel, a furnace makes the steel and smelts after it; turned back while it smelts, it ends that and smelts no more. */
    @GameTest(template = ARENA, timeoutTicks = 1600)
    public static void aBatchUnderWayEndsAsWhatItBeganAs(GameTestHelper helper) {
        onBoth(helper, (sequence, box) -> sequence.thenExecute(() -> {
                    if (!box.electric()) {
                        box.put(helper, Items.COAL, 1);
                    }
                    box.put(helper, ModItems.IRON_DUST.get(), 3);
                    box.put(helper, ModItems.CALCITE_BLEND.get(), 1);
                })
                .thenExecuteAfter(WAIT, () -> {
                    helper.assertTrue(box.duration(helper) > 0 && WorldMachineRigs.count(box.in(helper), ModItems.IRON_DUST.get()) == 1, "the rig: " + box + " makes steel, one dust is left");
                    box.set(helper, BlastMode.SMELTING);
                })
                .thenExecuteAfter(WAIT, () -> helper.assertValueEqual(WorldMachineRigs.count(box.in(helper), ModItems.IRON_DUST.get()), 1, box + ": dust in the hatch while the steel is made"))
                .thenWaitUntil(() -> helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.IRON_INGOT), 1, box + ": iron out of the dust that was left"))
                .thenExecute(() -> {
                    helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), ModItems.STEEL_INGOT.get()), 1, box + ": steel of the batch that ran as it was turned");
                    box.put(helper, Items.COBBLESTONE, 5);
                })
                .thenExecuteAfter(WAIT, () -> {
                    helper.assertTrue(box.duration(helper) > 0, "the rig: " + box + " smelts cobblestone, and says " + box.at(helper).halt());
                    box.set(helper, BlastMode.ALLOYS);
                    box.put(helper, ModItems.IRON_DUST.get(), 1);
                })
                .thenExecuteAfter(3 * box.ticks() + WAIT, () -> {
                    int first = Math.min(5, box.atOnce());
                    helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.STONE), first, box + ": stone of the batch that ran as it was turned back");
                    helper.assertValueEqual(WorldMachineRigs.count(box.in(helper), Items.COBBLESTONE), 5 - first, box + ": cobblestone left where it lay");
                    helper.assertValueEqual(WorldMachineRigs.count(box.in(helper), ModItems.IRON_DUST.get()), 1, box + ": dust a furnace set to alloys leaves alone");
                })).thenSucceed();
    }

    /** The blend beside the dust is no reason for steel now: the dust becomes iron, the blend stays where it lies and the window says why nothing goes on. */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void whatAFurnaceDoesNotSmeltWaitsAndTheWindowSaysSo(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        onBoth(helper, (sequence, box) -> sequence.thenExecute(() -> {
                    if (!box.electric()) {
                        box.put(helper, Items.COAL, 1);
                    }
                    box.set(helper, BlastMode.SMELTING);
                    box.put(helper, ModItems.IRON_DUST.get(), 4);
                    box.put(helper, ModItems.CALCITE_BLEND.get(), 2);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.IRON_INGOT), 4, box + ": iron out of four dust"))
                .thenExecuteAfter(WAIT, () -> {
                    helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), ModItems.STEEL_INGOT.get()), 0, box + ": steel out of a furnace set to smelting");
                    helper.assertValueEqual(WorldMachineRigs.count(box.in(helper), ModItems.CALCITE_BLEND.get()), 2, box + ": blend left where it lay");
                    helper.assertValueEqual(box.at(helper).halt(), Halt.NO_RECIPE, box + ": what it waits for");
                    helper.assertValueEqual(helpKey(helper, box, player), "gui.actualgenerators.halt.no_recipe.help.smelting", box + ": what its window explains");
                    box.set(helper, BlastMode.ALLOYS);
                    box.in(helper).extractItem(firstOf(box.in(helper), ModItems.CALCITE_BLEND.get()), 2, false);
                    box.put(helper, Items.COBBLESTONE, 1);
                })
                .thenExecuteAfter(WAIT, () -> {
                    helper.assertValueEqual(box.at(helper).halt(), Halt.NO_RECIPE, box + ": what it waits for with cobblestone, set to alloys");
                    helper.assertValueEqual(helpKey(helper, box, player), "gui.actualgenerators.halt.no_recipe.help.alloys", box + ": what its window explains, set to alloys");
                })).thenSucceed();
    }

    private static int firstOf(IItemHandler slots, Item item) {
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            if (slots.getStackInSlot(slot).is(item)) {
                return slot;
            }
        }
        throw new GameTestAssertException("the rig: no " + item + " in the hatch");
    }

    private static String helpKey(GameTestHelper helper, Box box, ServerPlayer player) {
        Component help = window(helper, box, player).haltHelp(box.at(helper).halt());
        return help.getContents() instanceof TranslatableContents told ? told.getKey() : help.getString();
    }

    private static MachineMenu<?> window(GameTestHelper helper, Box box, ServerPlayer player) {
        AbstractContainerMenu window = ((net.minecraft.world.MenuProvider) box.at(helper)).createMenu(1, player.getInventory(), player);
        if (window instanceof MachineMenu<?> ours) {
            return ours;
        }
        throw new GameTestAssertException(box + " opens no window of ours");
    }

    /** The mode is in the save and on the card; a furnace out of an older save, which says nothing of it, makes alloys as it did. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void theModeIsSavedAndGoesOntoACard(GameTestHelper helper) {
        onBoth(helper, (sequence, box) -> sequence.thenExecute(() -> {
            helper.assertValueEqual(((BlastFurnace) box.at(helper)).mode(), BlastMode.ALLOYS, box + ": what a new one is set to");
            List<String> alloys = box.at(helper).learned();
            box.set(helper, BlastMode.SMELTING);
            List<String> smelting = box.at(helper).learned();
            Saves.survivesASave(helper, box.toString(), box.at(helper));
            Saves.reload(helper, box.controller());
            helper.assertValueEqual(((BlastFurnace) box.at(helper)).mode(), BlastMode.SMELTING, box + ": its mode after a load");
            box.at(helper).applyLearned(alloys);
            helper.assertValueEqual(((BlastFurnace) box.at(helper)).mode(), BlastMode.ALLOYS, box + ": its mode off the card of one that makes alloys");
            box.at(helper).applyLearned(List.of("kind=minecraft:stone", "mode=break"));
            helper.assertValueEqual(((BlastFurnace) box.at(helper)).mode(), BlastMode.ALLOYS, box + ": its mode after the card of another machine");
            box.at(helper).applyLearned(smelting);
            helper.assertValueEqual(((BlastFurnace) box.at(helper)).mode(), BlastMode.SMELTING, box + ": its mode off the card of one that smelts");
            Saves.reload(helper, box.controller(), saved -> {
                helper.assertTrue(saved.contains("BlastMode"), "the rig: the mode is in the save");
                saved.remove("BlastMode");
            });
            helper.assertValueEqual(((BlastFurnace) box.at(helper)).mode(), BlastMode.ALLOYS, box + ": its mode out of a save from before it had one");
        })).thenSucceed();
    }

    /** The window's button turns it to and fro, and while it is being turned nothing is started: a mode a click passed through melts nothing. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void theButtonTurnsItAndNothingStartsWhileItIsTurned(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        onBoth(helper, (sequence, box) -> sequence.thenExecute(() -> {
                    if (!box.electric()) {
                        box.put(helper, Items.COAL, 1);
                    }
                    box.put(helper, ModItems.IRON_DUST.get(), 1);
                })
                .thenExecuteAfter(WAIT, () -> {
                    MachineMenu<?> window = window(helper, box, player);
                    for (BlastMode turned : List.of(BlastMode.SMELTING, BlastMode.ALLOYS, BlastMode.SMELTING)) {
                        helper.assertTrue(window.clickMenuButton(player, MachineMenu.BUTTON_TOGGLE_MODE), box + ": its window does not answer the mode button");
                        helper.assertValueEqual(((BlastFurnace) box.at(helper)).mode(), turned, box + ": its mode after a click");
                        helper.assertValueEqual(((BlastFurnaceMenu<?>) window(helper, box, player)).mode(), turned, box + ": the mode its window shows");
                    }
                })
                .thenExecuteFor(MachineBlockEntity.SETTLE_TICKS - 2, () -> helper.assertValueEqual(WorldMachineRigs.count(box.in(helper), ModItems.IRON_DUST.get()), 1,
                        box + ": dust in the hatch while the mode is being set"))
                .thenWaitUntil(() -> helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.IRON_INGOT), 1, box + ": iron once the mode has stood for a while"))
        ).thenSucceed();
    }

    /** Two kinds in two slots and more of each than a batch takes: the second kind does not wait for the end of the first. */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void everySlotGetsItsTurn(GameTestHelper helper) {
        onBoth(helper, (sequence, box) -> sequence.thenExecute(() -> {
                    if (!box.electric()) {
                        box.put(helper, Items.COAL, 4);
                    }
                    box.put(helper, Items.COBBLESTONE, 16);
                    box.put(helper, Items.SAND, 16);
                    box.set(helper, BlastMode.SMELTING);
                })
                .thenExecuteAfter(2 * (box.ticks() + 1) + WAIT, () -> {
                    helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.STONE), box.atOnce(), box + ": stone after two batches");
                    helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.GLASS), box.atOnce(), box + ": glass after two batches");
                })).thenSucceed();
    }

    /** Broken in the middle of a batch, a furnace gives back what it took and none of what it was making. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aFurnaceBrokenWhileItSmeltsGivesItsChargeBack(GameTestHelper helper) {
        onBoth(helper, (sequence, box) -> sequence.thenExecute(() -> {
                    if (!box.electric()) {
                        box.put(helper, Items.COAL, 1);
                    }
                    box.set(helper, BlastMode.SMELTING);
                    box.put(helper, Items.SAND, box.atOnce());
                })
                .thenExecuteAfter(WAIT, () -> {
                    helper.assertTrue(box.duration(helper) > 0 && WorldMachineRigs.count(box.in(helper), Items.SAND) == 0, "the rig: " + box + " has the sand, and says " + box.at(helper).halt());
                    helper.destroyBlock(box.controller());
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(lying(helper, Items.SAND), box.atOnce(), box + ": sand on the floor");
                    helper.assertValueEqual(lying(helper, Items.GLASS) + WorldMachineRigs.count(box.out(helper), Items.GLASS), 0, box + ": glass nobody waited for");
                    Plot.all(helper, ItemEntity.class).forEach(ItemEntity::discard);
                })).thenSucceed();
    }

    private static int lying(GameTestHelper helper, Item item) {
        return Plot.all(helper, ItemEntity.class).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /**
     * A reload that brings recipes: the furnace knows them at its next batch, and has forgotten them once they are gone again. Among
     * them one for a bucketful, whose bucket comes back, and one for a stack that has a name, which its plain like has not. The bucketful
     * is lava: water is smelted by some mods already, and the first recipe is the one that counts.
     */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "smelts_what_a_pack_says")
    public static void whatAReloadBringsIsSmelted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeManager real = level.getRecipeManager();
        ItemStack named = new ItemStack(Items.STICK);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("a"));
        RecipeManager with = new RecipeManager(level.registryAccess());
        List<RecipeHolder<?>> recipes = new ArrayList<>(real.getRecipes());
        Map.of("dirt", smelts(Ingredient.of(Items.DIRT), Items.DIAMOND), "bucketful", smelts(Ingredient.of(Items.LAVA_BUCKET), Items.ICE),
                "named", smelts(DataComponentIngredient.of(false, named), Items.EMERALD)).forEach((name, recipe) ->
                recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "a_packs_" + name), recipe)));
        with.replaceRecipes(recipes);
        Box box = Box.ELECTRIC;
        GameTestSequence sequence = helper.startSequence();
        stands(helper, sequence, box);
        sequence.thenExecute(() -> {
                    box.set(helper, BlastMode.SMELTING);
                    box.put(helper, Items.DIRT, 1);
                    box.put(helper, Items.STICK, 1);
                    box.put(helper, named);
                })
                .thenExecuteAfter(WAIT, () -> {
                    helper.assertValueEqual(box.at(helper).halt(), Halt.NO_RECIPE, "what it says before the pack has its recipes");
                    Reload.swap(level.getServer(), with);
                    box.put(helper, Items.LAVA_BUCKET, 1);
                })
                .thenExecuteAfter(4 * (box.ticks() + 1) + WAIT, () -> {
                    Reload.swap(level.getServer(), real);
                    helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.DIAMOND), 1, "what the pack makes of dirt");
                    helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.ICE), 1, "ice out of the bucketful");
                    helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.BUCKET), 1, "the bucket it was in");
                    helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.EMERALD), 1, "what the pack makes of the stick that has a name");
                    ItemStack left = box.in(helper).getStackInSlot(firstOf(box.in(helper), Items.STICK));
                    helper.assertTrue(left.getCount() == 1 && !left.has(DataComponents.CUSTOM_NAME), "the plain stick stays, and there is " + left);
                    box.put(helper, Items.DIRT, 1);
                })
                .thenExecuteAfter(2 * (box.ticks() + 1) + WAIT, () -> {
                    helper.assertValueEqual(WorldMachineRigs.count(box.in(helper), Items.DIRT), 1, "dirt once the pack's recipes are gone");
                    helper.assertValueEqual(WorldMachineRigs.count(box.out(helper), Items.DIAMOND), 1, "diamonds once the pack's recipes are gone");
                })
                .thenSucceed();
    }

    private static SmeltingRecipe smelts(Ingredient takes, Item makes) {
        return new SmeltingRecipe("", CookingBookCategory.MISC, takes, new ItemStack(makes), 0, 200);
    }

    /** For every item there is, the table answers what the game's own furnace makes of it. The times are a reading, not a limit. */
    @GameTest(template = ARENA)
    public static void theTableKnowsWhatTheGameSmelts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeManager recipes = level.getRecipeManager();
        List<String> wrong = new ArrayList<>();
        SmeltingIndex table = SmeltingIndex.of(recipes);
        int smelted = 0;
        List<ItemStack> all = net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(stack -> !stack.isEmpty()).toList();
        for (ItemStack stack : all) {
            SingleRecipeInput one = new SingleRecipeInput(stack);
            ItemStack games = recipes.getRecipeFor(RecipeType.SMELTING, one, level).map(found -> found.value().assemble(one, level.registryAccess())).orElse(ItemStack.EMPTY);
            SmeltingIndex.Smelt ours = table.find(stack, level);
            ItemStack makes = ours == null ? ItemStack.EMPTY : ours.makes();
            if (!ItemStack.matches(games, makes)) {
                wrong.add(stack + " to " + makes + " and not " + games);
            }
            smelted += ours != null ? 1 : 0;
        }
        long began = System.nanoTime();
        for (ItemStack stack : all) {
            table.find(stack, level);
        }
        long ours = System.nanoTime() - began;
        began = System.nanoTime();
        for (ItemStack stack : all) {
            recipes.getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level);
        }
        ActualGenerators.LOGGER.info("[perf] what a furnace makes of an item: {} ns out of the table, {} ns asked of the {} recipes of the game, over {} items",
                ours / all.size(), (System.nanoTime() - began) / all.size(), recipes.getAllRecipesFor(RecipeType.SMELTING).size(), all.size());
        helper.assertTrue(smelted > 100, "the rig: items a furnace smelts, and there are " + smelted);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " items are smelted to something else than in the game's own furnace: " + wrong);
        helper.succeed();
    }
}
