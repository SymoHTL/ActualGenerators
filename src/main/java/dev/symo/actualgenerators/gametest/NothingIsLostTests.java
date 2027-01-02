package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.hole.ContainmentCellItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.Remainders;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.KeepsContents;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * No item is ever lost: the ways an item, or what is in or on it, was gone without anybody having used it. Two things may do that: a black
 * hole, and only to what it eats ({@link BlackHoleTests#aHoleLeavesWhatItsOwnerMayNotBreak}), and a machine with a Filter in the slot for its
 * drops, and only to what that turns down ({@link KeptFilterTests#whatItTurnsDownIsGoneAndTheRestIsKept}).
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class NothingIsLostTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final BlockPos AT = new BlockPos(2, 1, 2);
    private static final Component NAME = Component.literal("Kept");

    private NothingIsLostTests() {
    }

    /** Each block that takes its contents along, as the item of one that holds something. */
    private static Map<Item, ItemStack> full(GameTestHelper helper) {
        Map<Item, ItemStack> full = new LinkedHashMap<>();
        StoreRigs.crate(helper, AT, new ItemStack(Items.DIAMOND), 64);
        full.put(ModItems.CRATE.get(), item(helper));
        StoreRigs.rack(helper, AT, 0);
        full.put(ModItems.FLUX_RACK.get(), item(helper));
        ItemStack tank = new ItemStack(ModBlocks.STRATUM_TANK.get());
        tank.set(ModDataComponents.FLUID_LAYERS.get(), List.of(new FluidLayer(new FluidStack(Fluids.LAVA, 1), 5_000)));
        full.put(tank.getItem(), tank);
        helper.setBlock(AT, Blocks.AIR);
        for (Map.Entry<Item, ItemStack> each : full.entrySet()) {
            helper.assertTrue(each.getValue().is(each.getKey()) && KeepsContents.holds(each.getValue()), "the rig: a full " + each.getKey());
        }
        return full;
    }

    private static ItemStack item(GameTestHelper helper) {
        return MultiblockControllerBlockEntity.asItem(helper.getBlockState(AT), helper.getBlockEntity(AT));
    }

    /** A full Crate was crafted into a Depot, and the items in it were gone. */
    @GameTest(template = PLATFORM)
    public static void noRecipeOfOursEatsAFullStore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Map<Item, ItemStack> full = full(helper);
        List<String> wrong = new ArrayList<>();
        int looked = 0;
        for (RecipeHolder<CraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!holder.id().getNamespace().equals(ActualGenerators.MODID)) {
                continue;
            }
            CraftingInput empties = CraftingTests.gridFor(holder.value(), stack -> stack);
            if (empties == null || empties.items().stream().noneMatch(stack -> full.containsKey(stack.getItem()))) {
                continue;
            }
            looked++;
            helper.assertTrue(holder.value().matches(empties, level), "the rig: " + holder.id() + " takes empty ones");
            CraftingInput grid = CraftingTests.gridFor(holder.value(), stack -> full.getOrDefault(stack.getItem(), stack).copyWithCount(1));
            if (holder.value().matches(grid, level) && !KeepsContents.holds(holder.value().assemble(grid, level.registryAccess()))) {
                wrong.add(holder.id().getPath());
            }
        }
        helper.assertTrue(looked > 0, "the rig: no recipe of ours takes a store's block");
        helper.assertTrue(wrong.isEmpty(), "what was in a full one is gone with the recipes " + wrong);
        helper.succeed();
    }

    /** On the ground a full one outlasts what burns an empty one. */
    @GameTest(template = PLATFORM)
    public static void aFullStoreOnTheGroundOutlastsLava(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        for (ItemStack full : full(helper).values()) {
            for (DamageSource source : List.of(level.damageSources().lava(), level.damageSources().inFire(), level.damageSources().explosion(null, null))) {
                for (boolean holds : new boolean[]{true, false}) {
                    Vec3 at = helper.absoluteVec(new Vec3(2.5, 2, 2.5));
                    ItemEntity lying = new ItemEntity(level, at.x, at.y, at.z, holds ? full.copy() : new ItemStack(full.getItem()));
                    lying.hurt(source, 100);
                    if (lying.isRemoved() == holds) {
                        wrong.add((holds ? "a full " : "an empty ") + full.getItem() + (holds ? " is destroyed by " : " outlasts ") + source.getMsgId());
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /**
     * With the rule that blocks drop nothing a full one still comes out whole, whoever takes it down and with whatever: in creative, with a bare hand,
     * with a pickaxe. And the odd nuggets of a Crate whose recipes went with a pack stay in it, or lie in front of it once a Depot with a
     * Compression Add-on counts it as one thing.
     */
    @GameTest(template = PLATFORM, batch = "blocks_drop_nothing")
    public static void aFullStoreIsKeptWhereBlocksDropNothing(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, AT.north().west(), 3).with(StoreAddOn.COMPRESSION);
        helper.startSequence()
                .thenExecute(() -> noneOfThemIsLostWhereBlocksDropNothing(helper))
                .thenExecute(() -> {
                    StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
                    rig.lay(HatchKind.ITEM);
                })
                .thenExecuteAfter(30, () -> {
                    helper.assertTrue(rig.depot().stock().compresses(), "the rig: the Depot has its add-on");
                    GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
                    boolean was = rule.get();
                    try {
                        rule.set(false, helper.getLevel().getServer());
                        CrateBlockEntity crate = oddSticks(helper, rig.inside(0, 0, 0));
                        helper.assertValueEqual(StoreRigs.inSmallest(helper, crate), 45L, "planks in a Crate that is one of a Depot and had 183 sticks' worth of them");
                        helper.assertValueEqual(sticks(helper, rig.inside(0, 0, 0)), 3, "of the odd sticks lie there, with the rule that blocks drop nothing");
                    } finally {
                        rule.set(was, helper.getLevel().getServer());
                    }
                })
                .thenSucceed();
    }

    /** Sticks and planks, four to one: as iron would be without its recipes. */
    private static CrateBlockEntity oddSticks(GameTestHelper helper, BlockPos at) {
        CrateBlockEntity crate = EnergyBalanceTests.at(helper, at, CrateBlockEntity.class);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag saved = crate.saveWithFullMetadata(registries);
        saved.put("Item", new ItemStack(Items.STICK).save(registries));
        saved.put("Main", new ItemStack(Items.OAK_PLANKS).save(registries));
        saved.putLong("Unit", 4);
        saved.putLong("Count", 183);
        crate.loadWithComponents(saved, registries);
        crate.family();
        return crate;
    }

    private static int sticks(GameTestHelper helper, BlockPos at) {
        return lying(helper.getLevel(), helper.absolutePos(at)).stream().filter(stack -> stack.is(Items.STICK)).mapToInt(ItemStack::getCount).sum();
    }

    private static void noneOfThemIsLostWhereBlocksDropNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        GameRules.BooleanValue rule = level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean was = rule.get();
        List<String> wrong = new ArrayList<>();
        Map<Item, ItemStack> full = full(helper);
        try {
            rule.set(false, level.getServer());
            for (Map.Entry<Item, ItemStack> each : full.entrySet()) {
                for (String how : List.of("in creative", "with a bare hand", "with a pickaxe")) {
                    helper.setBlock(AT, ((BlockItem) each.getKey()).getBlock());
                    helper.getBlockEntity(AT).applyComponentsFromItemStack(each.getValue());
                    player.setGameMode(how.equals("in creative") ? GameType.CREATIVE : GameType.SURVIVAL);
                    player.setItemInHand(InteractionHand.MAIN_HAND, how.equals("with a pickaxe") ? new ItemStack(Items.DIAMOND_PICKAXE) : ItemStack.EMPTY);
                    player.gameMode.destroyBlock(at);
                    helper.assertBlockPresent(Blocks.AIR, AT);
                    List<ItemStack> got = lying(level, at);
                    if (got.size() != 1 || !KeepsContents.holds(got.getFirst())) {
                        wrong.add(each.getKey() + " " + how + " left " + got);
                    }
                }
            }
            StoreRigs.crate(helper, AT, new ItemStack(Items.IRON_INGOT), 20);
            CrateBlockEntity crate = oddSticks(helper, AT);
            int fell = sticks(helper, AT);
            if (crate.odd() != 3 || fell != 0) {
                wrong.add(crate.odd() + " of the 3 odd ones of a Crate whose recipes are gone are in it and " + fell + " lie there");
            }
        } finally {
            rule.set(was, level.getServer());
        }
        helper.setBlock(AT, Blocks.AIR);
        lying(level, at);
        helper.assertTrue(wrong.isEmpty(), "with the rule that blocks drop nothing: " + String.join("; ", wrong));
    }

    /** What lies where a block was, taken away. */
    private static List<ItemStack> lying(ServerLevel level, BlockPos at) {
        List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1.5));
        List<ItemStack> items = dropped.stream().map(item -> item.getItem().copy()).toList();
        dropped.forEach(ItemEntity::discard);
        return items;
    }

    /**
     * A claim says no after a block is set and all it was set with is in it. The game takes it back out and leaves the item in the hand: whatever
     * the block lets go of on its way out is there twice then. So with what a copy made in creative brings along.
     */
    @GameTest(template = PLATFORM)
    public static void aPlacingAClaimRefusesLosesAndMakesNothing(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "refused");
        List<ItemStack> all = new ArrayList<>(full(helper).values());
        all.addAll(copies(helper));
        List<FluidStack> water = List.of(new FluidStack(Fluids.WATER, 1_000));
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            ItemStack stack = new ItemStack(entry.get(), Math.min(3, new ItemStack(entry.get()).getMaxStackSize()));
            // A Containment Cell is laid nowhere: it closes round a black hole, and ContainmentCellTests.aCellThatCannotCloseIsGivenBack has the claim.
            if (!stack.isEmpty() && !(stack.getItem() instanceof ContainmentCellItem)) {
                all.add(stack);
                ItemStack carrying = stack.copyWithCount(1);
                carrying.set(ModDataComponents.FLUIDS.get(), water.stream().map(SimpleFluidContent::copyOf).toList());
                all.add(carrying);
            }
        }
        int[] refused = {0};
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getEntity() == player) {
                refused[0]++;
                event.setCanceled(true);
            }
        };
        List<String> wrong = new ArrayList<>();
        NeoForge.EVENT_BUS.addListener(claim);
        try {
            for (ItemStack stack : all) {
                helper.setBlock(AT, Blocks.BARREL);
                ItemStack before = stack.copy();
                refused[0] = 0;
                LogicPadTests.placePad(helper, player, AT, Direction.UP, stack);
                List<ItemEntity> lie = Plot.all(helper, ItemEntity.class);
                if (refused[0] == 0 || !helper.getBlockState(AT.above()).isAir() || !lie.isEmpty() || !ItemStack.matches(before, player.getMainHandItem())) {
                    wrong.add(before + " " + before.getComponentsPatch().size() + ": refused " + refused[0] + " times, there stands " + helper.getBlockState(AT.above()).getBlock()
                            + ", on the ground " + lie + ", in the hand " + player.getMainHandItem() + " " + player.getMainHandItem().getComponentsPatch().size());
                }
                lie.forEach(Entity::discard);
                helper.setBlock(AT.above(), Blocks.AIR);
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.assertTrue(all.size() > 100, "the rig: only " + all.size() + " items to lay");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + all.size() + ": " + wrong.subList(0, Math.min(3, wrong.size())));
        helper.succeed();
    }

    /** Every block that takes upgrades, as the item that Ctrl and the middle button give a player in creative of one with some in it. */
    private static List<ItemStack> copies(GameTestHelper helper) {
        List<ItemStack> copies = new ArrayList<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (!(block instanceof EntityBlock) || !(block.asItem() instanceof BlockItem)) {
                continue;
            }
            if (block == ModBlocks.LOGIC_PAD.get()) {
                LogicPadTests.pad(helper, AT, Direction.DOWN);
            } else {
                helper.setBlock(AT, block);
            }
            List<ItemStackHandler> slots = switch (helper.getLevel().getBlockEntity(helper.absolutePos(AT))) {
                case MachineBlockEntity machine -> List.of(machine.tierSlot(), machine.upgradeInventory());
                case LogicPadBlockEntity pads -> List.of(pads.faces().getFirst().upgradeHandler(), pads.faces().getFirst().filterHandler());
                case null, default -> List.of();
            };
            int filled = 0;
            for (ItemStackHandler handler : slots) {
                for (var item : ModItems.ITEMS.getEntries()) {
                    for (int slot = 0; slot < handler.getSlots(); slot++) {
                        ItemStack one = new ItemStack(item.get());
                        if (handler.getStackInSlot(slot).isEmpty() && handler.isItemValid(slot, one)) {
                            handler.setStackInSlot(slot, one);
                            filled++;
                            break;
                        }
                    }
                }
            }
            if (filled > 0) {
                ItemStack copy = new ItemStack(block);
                helper.getLevel().getBlockEntity(helper.absolutePos(AT)).saveToItem(copy, helper.getLevel().registryAccess());
                copies.add(copy);
            }
            if (helper.getLevel().getBlockEntity(helper.absolutePos(AT)) instanceof Clearable holder) {
                holder.clearContent();
            }
            helper.setBlock(AT, Blocks.AIR);
        }
        helper.assertTrue(copies.size() > 20 && copies.stream().anyMatch(copy -> copy.is(ModItems.LOGIC_PAD.get())), "the rig: blocks with upgrades in them: " + copies);
        return copies;
    }

    /**
     * The other way round: what a Config Card in the other hand takes out of the player's bag for a pad is in no item, and lies on the floor
     * when a claim says no to the pad. A pad that stood in the block before keeps its own.
     */
    @GameTest(template = PLATFORM)
    public static void whatACardPaidForAPadAClaimRefusesIsNotLost(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "refused_card");
        LogicPadTests.pad(helper, AT, Direction.DOWN);
        PadFace pad = LogicPadTests.face(helper, AT, Direction.DOWN);
        // A blank one is asked of nobody.
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT))));
        pad.filterHandler().setStackInSlot(PadFace.filterSlot(1, TransferKind.ITEM), filter.copy());
        ItemStack copy = ModItems.LOGIC_PAD.toStack();
        helper.getBlockEntity(AT).saveToItem(copy, helper.getLevel().registryAccess());
        // The card wants a second one, which the copy has not got.
        pad.filterHandler().setStackInSlot(PadFace.filterSlot(2, TransferKind.ITEM), filter.copy());
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        card.set(ModDataComponents.PAD_CONFIG.get(), PadSnapshot.of(pad));
        ((Clearable) helper.getBlockEntity(AT)).clearContent();
        int[] refused = {0};
        int[] left = {0};
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getEntity() == player) {
                refused[0]++;
                left[0] = player.getInventory().countItem(ModItems.FILTER.get());
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(claim);
        try {
            for (boolean beside : new boolean[] {false, true}) {
                for (ItemStack laid : List.of(ModItems.LOGIC_PAD.toStack(), copy)) {
                    String which = (laid == copy ? "a copy" : "a fresh pad") + (beside ? " beside another pad" : "");
                    helper.setBlock(AT, Blocks.BARREL);
                    helper.setBlock(AT.above(), Blocks.AIR);
                    if (beside) {
                        helper.setBlock(AT.above().north(), Blocks.STONE);
                        LogicPadTests.pad(helper, AT.above(), Direction.NORTH);
                        LogicPadTests.face(helper, AT.above(), Direction.NORTH).filterHandler().setStackInSlot(PadFace.filterSlot(1, TransferKind.ITEM), filter.copy());
                    }
                    Plot.all(helper, ItemEntity.class).forEach(Entity::discard);
                    player.getInventory().clearContent();
                    player.setItemInHand(InteractionHand.OFF_HAND, card);
                    player.getInventory().setItem(9, ModItems.FILTER.toStack(2));
                    refused[0] = 0;
                    LogicPadTests.placePad(helper, player, AT, Direction.UP, laid.copy());
                    List<ItemEntity> lie = Plot.all(helper, ItemEntity.class);
                    int filters = player.getInventory().countItem(ModItems.FILTER.get())
                            + lie.stream().filter(item -> item.getItem().is(ModItems.FILTER.get())).mapToInt(item -> item.getItem().getCount()).sum();
                    helper.assertValueEqual(refused[0], 1, "the rig: placings the claim refused");
                    helper.assertValueEqual(left[0], laid == copy ? 2 : 0, "Filters in the bag once " + which + " is laid, which takes what the card wants only for a fresh pad");
                    helper.assertValueEqual(filters, 2, "Filters the player has, or finds on the floor, after a claim refused " + which);
                    if (beside) {
                        LogicPadBlockEntity stands = LogicPadTests.padBlock(helper, AT.above());
                        helper.assertTrue(stands.face(Direction.DOWN) == null, "the rig: the claim took " + which + " back out");
                        helper.assertTrue(ItemStack.isSameItemSameComponents(stands.face(Direction.NORTH).filter(1, TransferKind.ITEM), filter),
                                "the Filter of the pad that stood there, after a claim refused " + which);
                    }
                }
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.succeed();
    }

    /**
     * The game says that it takes a refused block back out with a flag on the world, and a neighbor that throws meanwhile leaves that on: every
     * machine broken from then on lost what it held. Mutation: {@code MachineBlockEntity.dropContents} asking the flag alone.
     */
    @GameTest(template = PLATFORM)
    public static void aRefusalThatThrewCostsNoOtherMachineWhatItHolds(GameTestHelper helper) {
        helper.setBlock(AT, ModBlocks.HARVESTER.get());
        MachineBlockEntity machine = helper.getBlockEntity(AT);
        machine.tierSlot().setStackInSlot(0, ModItems.IRON_TIER_UPGRADE.toStack());
        helper.startSequence().thenExecuteAfter(2, () -> {
            helper.assertTrue(machine.tierSlot().getStackInSlot(0).is(ModItems.IRON_TIER_UPGRADE.get()), "the rig: the Harvester holds an upgrade");
            boolean before = helper.getLevel().restoringBlockSnapshots;
            helper.getLevel().restoringBlockSnapshots = true;
            try {
                helper.setBlock(AT, Blocks.AIR);
            } finally {
                helper.getLevel().restoringBlockSnapshots = before;
            }
            helper.assertTrue(Plot.all(helper, ItemEntity.class).stream().anyMatch(item -> item.getItem().is(ModItems.IRON_TIER_UPGRADE.get())),
                    "a machine that stood there dropped nothing, because a placing was refused before");
        }).thenSucceed();
    }

    /** An anvil's name stays on a block that is set and broken, as it does on the game's chests and furnaces. */
    @GameTest(template = PLATFORM)
    public static void aBlockKeepsTheNameItWasGiven(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        Set<String> wrong = new TreeSet<>();
        int looked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID) || !(block instanceof EntityBlock)
                    || !(block.asItem() instanceof BlockItem) || block == ModBlocks.LOGIC_PAD.get()
                    // Comes down in one piece and never as a drop of its block: ContainmentCellTests.anEmptyCellIsOneItem gives it a name.
                    || block == ModBlocks.CONTAINMENT_CELL.get()) {
                continue;
            }
            looked++;
            ItemStack named = new ItemStack(block);
            named.set(DataComponents.CUSTOM_NAME, NAME);
            level.setBlock(at, block.defaultBlockState(), 2);
            BlockEntity entity = level.getBlockEntity(at);
            entity.applyComponentsFromItemStack(named);
            List<ItemStack> drops = Block.getDrops(block.defaultBlockState(), level, at, entity);
            if (drops.stream().noneMatch(stack -> stack.is(block.asItem()) && NAME.equals(stack.get(DataComponents.CUSTOM_NAME)))) {
                wrong.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
            }
        }
        helper.setBlock(AT, Blocks.AIR);
        helper.assertTrue(looked > 40, "the rig: blocks looked at: " + looked);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " blocks forget the name an anvil gave them: " + wrong);
        helper.succeed();
    }

    /** The Tuning Drill mines as a pickaxe, and gets from an Amethyst Cluster what a pickaxe gets. */
    @GameTest(template = PLATFORM)
    public static void aDrillGetsAWholeAmethystCluster(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Integer> shards = new ArrayList<>();
        for (Item tool : List.of(Items.DIAMOND_PICKAXE, ModItems.TUNING_DRILL.get())) {
            shards.add(Block.getDrops(Blocks.AMETHYST_CLUSTER.defaultBlockState(), level, helper.absolutePos(AT), null, null, new ItemStack(tool))
                    .stream().mapToInt(ItemStack::getCount).sum());
        }
        helper.assertValueEqual(shards, List.of(4, 4), "Amethyst Shards with a pickaxe and with the Tuning Drill");
        helper.succeed();
    }

    /** Water washed a lying Drill Pipe away: a fluid goes into every block that does not say it stands in the way. */
    @GameTest(template = EMPTY)
    public static void noFluidWashesABlockOfOursAway(GameTestHelper helper) {
        Set<String> wrong = new TreeSet<>();
        int looked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID)
                    || block instanceof LiquidBlock || block instanceof LiquidBlockContainer) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                looked++;
                if (!state.blocksMotion()) {
                    wrong.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
                }
            }
        }
        helper.assertTrue(looked > 100 && wrong.isEmpty(), "washed away by a fluid, of " + looked + " states: " + wrong);
        helper.succeed();
    }

    /** A bucketful leaves its bucket, a potion its bottle, a stone nothing. */
    @GameTest(template = EMPTY)
    public static void whatIsUsedUpLeavesItsContainer(GameTestHelper helper) {
        helper.assertTrue(ItemStack.matches(Remainders.of(new ItemStack(Items.LAVA_BUCKET)), new ItemStack(Items.BUCKET)), "of a Lava Bucket a Bucket");
        helper.assertTrue(ItemStack.matches(Remainders.of(new ItemStack(Items.HONEY_BOTTLE, 3)), new ItemStack(Items.GLASS_BOTTLE, 3)),
                "of three Honey Bottles three Glass Bottles");
        helper.assertTrue(Remainders.of(new ItemStack(Items.STONE, 64)).isEmpty() && Remainders.of(ItemStack.EMPTY).isEmpty(), "of a stone nothing");
        List<ItemStack> room = Remainders.with(List.of(new ItemStack(Items.SUGAR)), List.of(new SizedIngredient(Ingredient.of(Items.HONEY_BOTTLE), 3)));
        helper.assertValueEqual(room.stream().map(ItemStack::toString).toList(), List.of("1 minecraft:sugar", "3 minecraft:glass_bottle"),
                "what a lot has to find room for that makes sugar of three Honey Bottles");
        helper.succeed();
    }
}
