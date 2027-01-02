package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.WorldThing;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LazySlots;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.WorldFilter;
import dev.symo.actualgenerators.menu.BlockShifterMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The Block Shifter: takes blocks out of its area, sets blocks into it, or puts one kind in the
 * place of another.
 *
 * <p><b>It learns a kind of block once.</b> The first block of a kind it breaks or places counts as
 * several in its batch, and takes that much longer where it is alone; every one after that counts as one. What it knows
 * stays on its item and a Config Card carries it on.
 *
 * <p>A Silk Touch or Fortune book in its slot is what it breaks with, and wears out over
 * {@code blocksOfABook} blocks; what is left of it stays written on the book. On the last tier it is not used up. Books come in
 * from outside as the blocks do. Blocks that hold
 * something of their own (a chest, a machine) and blocks nothing breaks it leaves alone.
 *
 * <p>A tool in the slot beside it is what it breaks with instead ({@link ToolAtWork}), for every block the tool is the right one for, and
 * the book's enchantments count as if they were on it. It wears as in a hand, and the machine stops before it breaks. All others the
 * machine breaks by itself, and its pace is its own with any tool.
 *
 * <p>The experience a block gives a player who mines it goes into a tank of its own, as an Arc Pylon's does; what that has no room for falls
 * where the block was.
 *
 * <p><b>Fluids</b>, a switch that is off at first: the sources in its area go into a second tank, each at the Pump's price and the
 * Pump's way ({@link FluidSource}). Where it places or swaps, its block stands where the source was. While the switch is on it lays no block over a
 * source: one that its Filter turns down or its tank has no room for is left alone, and the blocks go on. Off, a source is to it what it is to a hand:
 * a place for a block.
 */
public class BlockShifterBlockEntity extends SearchingMachineBlockEntity {
    public static final int BREAK = 0;
    public static final int PLACE = 1;
    public static final int SWAP = 2;
    private static final List<String> MODES = List.of("break", "place", "swap");

    public static final int INPUTS = 3;

    private static final List<TagKey<Item>> TOOL_TAGS = List.of(ItemTags.PICKAXES, ItemTags.SHOVELS, ItemTags.AXES, ItemTags.HOES,
            Tags.Items.MINING_TOOL_TOOLS, Tags.Items.TOOLS_SHEAR);
    private static final List<ItemAbility> DIGS = List.of(ItemAbilities.PICKAXE_DIG, ItemAbilities.SHOVEL_DIG, ItemAbilities.AXE_DIG,
            ItemAbilities.HOE_DIG, ItemAbilities.SHEARS_DIG);

    private static final String KEY_INPUTS = "Inputs";
    private static final String KEY_BOOK = "Book";
    private static final String KEY_TOOL = "Tool";
    private static final String KEY_WAITING = "Waiting";
    private static final String KEY_KNOWN = "Known";
    private static final String KEY_LEARNING = "Learning";
    private static final String KEY_HEAVIEST = "Heaviest";
    private static final String KEY_FLUIDS = "Fluids";
    private static final String KEY_EXPERIENCE = "Experience";
    /**
     * The FE a tool that runs on FE has to hold before the machine works with it, where it holds that much at all: how much a block costs it
     * nobody can ask it, and one with too little does a part of what it does, or nothing.
     */
    private static final int LEAST_CHARGE = 10_000;

    private final MachineItemHandler inputs = new MachineItemHandler(INPUTS, this::inputSlotLimit, this::contentsChanged) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return mayPlace(stack);
        }
    };
    private final ItemStackHandler book = new LazySlots(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isToolBook(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            pickaxe = null;
            joined = null;
            contentsChanged();
        }
    };
    /** Shut to pipes and pads. */
    private final ItemStackHandler tool = new LazySlots(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isTool(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            dearest = 0;
            contentsChanged();
        }
    };
    /** What a tool gave and the slots had no room for: how much that is, nobody knows before. Nothing more is broken until it is gone. */
    private final List<ItemStack> waiting = new ArrayList<>(0);
    /** What comes in from outside: the three slots, and the book's while it breaks. */
    private final IItemHandler feed = new CombinedInvWrapper(inputs, book) {
        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            // The window shows no book slot while it places: one that went in there would be lost to the player.
            return slot == INPUTS && mode() == PLACE ? stack : super.insertItem(slot, stack, simulate);
        }
    };
    /** The experience of what it broke, and nothing else; a fluid out of the world goes into {@link #tank}. */
    private final MachineTank experience = new MachineTank(this::tankSize, this::contentsChanged);
    private final TwoTanks bothTanks;
    /** Whether it takes the sources of its area out as well. */
    private boolean fluids;
    /** The kinds of block it has broken or placed once. In the order it met them, so a card is stable. */
    private final Set<ResourceLocation> known = new LinkedHashSet<>();
    /** Whether a block of the operation under way is the first of its kind. */
    private boolean learning;
    /** How many blocks the dearest place of the operation under way counts as. */
    private int heaviest = 1;
    @NotSaved("counted while an operation is picked, and kept as its batch")
    private int load;
    @NotSaved("the kinds of the operation that is being picked")
    private final Set<Block> met = new HashSet<>();
    @NotSaved("counted while an operation is picked: how many of its places are sources")
    private int sources;
    @NotSaved("goes with sources: one operation takes one fluid")
    private Fluid taking = Fluids.EMPTY;
    @NotSaved("whether the edges of a drained pool are still to be told; a load tells them nothing new")
    private final DryEdges edges = new DryEdges();
    /** Whether the last look left a source alone because its tank is full of that fluid. */
    @NotSaved("for the reason a pass gives when it is through")
    private boolean tankIsFull;
    /** The same because another fluid is in the tank. */
    @NotSaved("for the reason a pass gives when it is through")
    private boolean sawAnotherFluid;
    @NotSaved("empty between two ticks, as what else a tick gives")
    private int points;
    @NotSaved("where those points came out of the world last")
    private BlockPos pointsFrom = BlockPos.ZERO;

    @NotSaved("made again from the book in its slot")
    private @Nullable ItemStack pickaxe;
    /** The enchantments of the tool as it is, and those of the book joined to them. */
    @NotSaved("made again from the book and the tool in their slots")
    private @Nullable Joined joined;
    /** The most FE a block has cost the tool so far. */
    @NotSaved("learned again from the tool")
    private int dearest;
    @NotSaved("the first pass after a load looks for whatever is in its slots")
    private @Nullable Item lookedFor;
    @NotSaved("only for the one sound and puff of an operation")
    private @Nullable BlockPos lastAt;
    @NotSaved("only for the one sound and puff of an operation")
    private @Nullable BlockState lastBlock;

    public BlockShifterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BLOCK_SHIFTER.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.SHIFTER_CAPACITY, 100_000),
                () -> ServerConfig.valueOr(ServerConfig.SHIFTER_TRANSFER, 1_000),
                defaultSides(), GATHERED, true);
        experience.setValidator(Experience::isIt);
        tank.setValidator(fluid -> !Experience.isIt(fluid));
        bothTanks = new TwoTanks(tank, experience);
    }

    /** Blocks to place in from the top, what it broke out of the bottom, power in from every face and what is in its tanks out of every one. */
    private static SideConfig defaultSides() {
        SideConfig config = SideConfig.powerAndItems(IoMode.INPUT);
        config.setAll(TransferKind.FLUID, IoMode.OUTPUT);
        return config;
    }

    // ------------------------------------------------------------------ balance

    @Override
    protected int baseEnergyPerTick() {
        return EnergyTier.perTick(ServerConfig.SHIFTER_ENERGY_TIER, 1);
    }

    /** Longer only for a place that counts as more than the machine takes at once: it is alone then. */
    @Override
    public int baseTicks() {
        int ticks = ownTicks();
        return heaviest > 1 ? Math.max(ticks, Math.ceilDiv(ticks * heaviest, Math.max(1, batch()))) : ticks;
    }

    private static int ownTicks() {
        return ServerConfig.valueOr(ServerConfig.SHIFTER_BASE_TICKS, 9);
    }

    private static int firstCountsAs() {
        return ServerConfig.valueOr(ServerConfig.SHIFTER_LEARN_MULTIPLIER, 4);
    }

    /** As many blocks as come to what the Pump pays for a source, and take as long: a fluid costs the same out of either. */
    public static int sourceCountsAs() {
        long pumps = (long) ServerConfig.valueOr(ServerConfig.PUMP_BASE_TICKS, 18) * EnergyTier.perTick(ServerConfig.PUMP_ENERGY_TIER, 1);
        long blocks = (long) ownTicks() * EnergyTier.perTick(ServerConfig.SHIFTER_ENERGY_TIER, 1);
        return (int) Math.clamp(Math.ceilDiv(pumps, Math.max(1, blocks)), 1, 1024);
    }

    @Override
    protected int tankSize() {
        return (int) Math.min(Integer.MAX_VALUE, (long) ServerConfig.valueOr(ServerConfig.SHIFTER_TANK, 16_000) * maxBatch());
    }

    // ------------------------------------------------------------------ the area and the mode

    /** The one block in front of it. */
    @Override
    protected WorkArea firstArea(Direction front) {
        return WorkArea.blockAt(front);
    }

    @Override
    public List<String> modes() {
        return MODES;
    }

    @Override
    protected String standInName() {
        return "[Block Shifter]";
    }

    @Override
    protected boolean sortsItsDrops() {
        return true;
    }

    /** Whether it takes the sources of its area as well as the blocks. */
    public boolean takesFluids() {
        return fluids;
    }

    public void setTakesFluids(boolean on) {
        if (fluids != on) {
            fluids = on;
            startOver();
            wake();
            setChanged();
        }
    }

    /** What it lays may hang on a wall or stand on a floor that is outside its area. */
    @Override
    protected int hearsAround() {
        return mode() == BREAK ? 0 : 1;
    }

    /** Set from the ground up and taken down from the top, so nothing it is about to take falls on it. */
    @Override
    protected boolean topDown() {
        return mode() != PLACE;
    }

    // ------------------------------------------------------------------ what it works on

    /** Whether a block is one it breaks: no fluid, none that holds something and none that cannot be broken. */
    public static boolean mayBreak(BlockState state) {
        return !state.isAir() && !state.hasBlockEntity() && !(state.getBlock() instanceof LiquidBlock)
                && !(state.getBlock() instanceof BubbleColumnBlock)
                && state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= 0
                && !state.is(ModTags.Blocks.BLOCK_SHIFTER_REFUSED);
    }

    public static boolean mayPlace(ItemStack stack) {
        return LaidByAMachine.mayLay(stack) && stack.getItem() instanceof BlockItem item
                && !item.getBlock().defaultBlockState().is(ModTags.Blocks.BLOCK_SHIFTER_REFUSED);
    }

    /** A book with one of the two enchantments that change what a block drops. */
    public static boolean isToolBook(ItemStack stack) {
        ItemEnchantments stored = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        return stack.is(Items.ENCHANTED_BOOK) && stored.keySet().stream()
                .anyMatch(enchantment -> enchantment.is(Enchantments.SILK_TOUCH) || enchantment.is(Enchantments.FORTUNE));
    }

    /** Anything that digs, mows or shears, drained or not. */
    public static boolean isTool(ItemStack stack) {
        return stack.has(DataComponents.TOOL) || TOOL_TAGS.stream().anyMatch(stack::is) || DIGS.stream().anyMatch(stack::canPerformAction);
    }

    /** Whether the next block would be the last one of a tool. */
    public static boolean isWorn(ItemStack stack) {
        Tool kind = stack.get(DataComponents.TOOL);
        return stack.isDamageableItem()
                && stack.getMaxDamage() - stack.getDamageValue() <= Math.max(1, kind == null ? 1 : kind.damagePerBlock());
    }

    @Override
    protected boolean wanted(BlockState state) {
        return isASource(state) || (mode() == PLACE ? state.canBeReplaced() : mayBreak(state));
    }

    /** What it takes. What it sets is asked about as it picks the slot ({@link #nextSlot}). */
    @Override
    protected boolean lets(BlockState state) {
        return takesTheSource(state) || (mode() == BREAK || !isASource(state)) && (mode() == PLACE || takesTheBlock(state));
    }

    /** Whether the block is its to break, by what it is and by its Filter. */
    private boolean takesTheBlock(BlockState state) {
        return mayBreak(state) && filterLets(state, PadAction.IN);
    }

    /** Whether a block is or holds a source that it takes note of: none while its switch is off. */
    private boolean isASource(BlockState state) {
        return fluids && FluidSource.canBeTaken(state) && !state.is(ModTags.Blocks.BLOCK_SHIFTER_REFUSED);
    }

    /**
     * Whether the source is what it takes at a place, and not the block. A block it breaks goes first and leaves its water behind, which is a
     * place of its own then; one it does not break, or swaps, is dried. A plant goes with its source, so it is asked about as well.
     */
    private boolean takesTheSource(BlockState state) {
        return isASource(state) && FluidSource.isLet(worldFilter(), state, true) && (!FluidSource.isAPlant(state) || takesTheBlock(state))
                && (mode() != BREAK || !takesTheBlock(state));
    }

    /** Where the tank has room for a source, and its block for what comes after it. */
    private @Nullable BlockPos sourceAt(ServerLevel level, BlockPos pos, BlockState state) {
        FluidStack bucket = FluidSource.bucketOf(state.getFluidState());
        if (tankFor(bucket).roomFor(bucket) < FluidType.BUCKET_VOLUME) {
            boolean another = !tank.isEmpty() && !FluidStack.isSameFluidSameComponents(tank.getFluid(), bucket);
            sawAnotherFluid |= another;
            tankIsFull |= !another;
            isStoodIn(pos);
            return null;
        }
        return mode() == BREAK || !FluidSource.leavesAHole(state) || mayStandAt(level, pos, state, nextSlot()) ? pos : null;
    }

    @Override
    protected @Nullable BlockPos target(ServerLevel level, BlockPos pos, BlockState state) {
        if (takesTheSource(state)) {
            return sourceAt(level, pos, state);
        }
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER && mode() != PLACE) {
            // A door or a tall flower gives its item out of its lower half; taken from above it
            // would fall on the floor instead of into the slots.
            BlockState lower = level.getBlockState(pos.below());
            return box().isInside(pos.below()) && lower.is(state.getBlock()) && mayBreak(lower) && mode() == BREAK ? pos.below() : null;
        }
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && mode() == SWAP) {
            // The other half would go with it, and nobody asked for that one.
            return null;
        }
        if (state.getBlock() instanceof PistonHeadBlock && mode() != PLACE) {
            // Part of its piston, which falls on the floor when the head is taken off it.
            BlockPos piston = pos.relative(state.getValue(PistonHeadBlock.FACING).getOpposite());
            return mode() == BREAK && box().isInside(piston) && LiveChunks.isThere(level, piston)
                    && level.getBlockState(piston).getBlock() instanceof PistonBaseBlock && mayBreak(level.getBlockState(piston)) ? piston : null;
        }
        if (mode() == BREAK) {
            return pos;
        }
        int slot = nextSlot();
        if (slot < 0 || mode() == SWAP && state.is(blockIn(slot))) {
            return null;
        }
        return mayStandAt(level, pos, state, slot) ? pos : null;
    }

    /** Whether the block of that slot could stand there now; where it could not, when it is asked again. */
    private boolean mayStandAt(ServerLevel level, BlockPos pos, BlockState state, int slot) {
        if (slot < 0) {
            return false;
        }
        BlockState laid = LaidByAMachine.stateWhoeverIsThere(level, standIn(level), pos, facing(getBlockState()),
                inputs.getStackInSlot(slot), mode() == PLACE && !takesTheSource(state));
        if (laid == null) {
            cannotStandYet(pos);
            return false;
        }
        if (!AsPlayer.hasRoom(level, pos, laid)) {
            isStoodIn(pos);
            return false;
        }
        BlockPos second = LaidByAMachine.secondPart(pos, laid);
        if (second != null && isASource(level.getBlockState(second))) {
            // The other half would be laid over it, and the fluid be gone.
            cannotStandYet(pos);
            return false;
        }
        return true;
    }

    /** The slot the next block to place comes out of, or -1. One that its Filter does not let out stays in its slot. */
    private int nextSlot() {
        for (int slot = 0; slot < inputs.getSlots(); slot++) {
            ItemStack stack = inputs.getStackInSlot(slot);
            if (LaidByAMachine.mayLay(stack) && maySet(stack)) {
                return slot;
            }
        }
        return -1;
    }

    private boolean maySet(ItemStack stack) {
        WorldFilter filter = worldFilter();
        Boolean known = filter.about(stack.getItem(), PadAction.OUT);
        return known != null ? known : filter.ask(stack.getItem(), PadAction.OUT,
                WorldThing.ofBlock(((BlockItem) stack.getItem()).getBlock(), new ItemStack(stack.getItem())));
    }

    /** Whether blocks lie in its slots that its Filter keeps there. */
    private boolean holdsBlocks() {
        for (int slot = 0; slot < inputs.getSlots(); slot++) {
            if (LaidByAMachine.mayLay(inputs.getStackInSlot(slot))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Another block is next: a spot the last one could not stand in, or did stand in, may be one for it. And a tank with room again: the sources it
     * passed over are wanted now.
     */
    @Override
    protected void contentsChanged() {
        if (sawAnotherFluid && tank.isEmpty() || tankIsFull && tank.room() >= FluidType.BUCKET_VOLUME) {
            lookAgain();
        }
        int slot = nextSlot();
        if (slot >= 0 && !inputs.getStackInSlot(slot).is(lookedFor)) {
            lookedFor = inputs.getStackInSlot(slot).getItem();
            lookAgain();
        }
        super.contentsChanged();
    }

    private Block blockIn(int slot) {
        return ((BlockItem) inputs.getStackInSlot(slot).getItem()).getBlock();
    }

    private @Nullable BlockState toPlace(ServerLevel level, FakePlayer placer, BlockPos pos, ItemStack stack) {
        return LaidByAMachine.state(level, placer, pos, facing(getBlockState()), stack, mode() == PLACE);
    }

    @Override
    protected Halt whyNotStart() {
        if (!laysDownWhatWaits()) {
            return Halt.NO_ROOM;
        }
        if (mode() != BREAK && nextSlot() < 0) {
            return holdsBlocks() ? Halt.FILTER_LEAVES_NOTHING : Halt.NO_INPUT;
        }
        if (mode() == PLACE) {
            return Halt.NONE;
        }
        // What a Filter throws away needs no room, so with one it finds out at the block.
        return !throwsDropsAway() && !Movers.hasRoom(outputs) ? Halt.NO_ROOM : whyNotWithTheTool(tool.getStackInSlot(0));
    }

    private Halt whyNotWithTheTool(ItemStack held) {
        return held.isEmpty() ? Halt.NONE : isWorn(held) ? Halt.TOOL_WORN : isCharged(held) ? Halt.NONE : Halt.NO_POWER;
    }

    @Override
    protected Halt nothingToDo() {
        if (leftASource()) {
            return Halt.NO_ROOM;
        }
        return hasTurnedDown() ? Halt.FILTER_LEAVES_NOTHING : mode() == PLACE ? Halt.NO_FREE_SPOT : Halt.NOTHING_TO_BREAK;
    }

    private boolean leftASource() {
        return tankIsFull || sawAnotherFluid;
    }

    /** Whether it is its tank that is full, where it says that something is: then nothing but fluid is left in its area. */
    public boolean standsForItsTank() {
        return halt() == Halt.NO_ROOM && leftASource() && waiting.isEmpty() && (mode() == PLACE || throwsDropsAway() || Movers.hasRoom(outputs));
    }

    @Override
    protected void passBegins(ServerLevel level) {
        tankIsFull = false;
        sawAnotherFluid = false;
        edges.passBegins();
    }

    @Override
    protected boolean lookFurther(ServerLevel level, int budget) {
        return edges.tell(level, box(), budget);
    }

    /** A batch is set out of one slot, so it is of one kind. */
    @Override
    protected int mostAtOnce() {
        if (mode() == BREAK) {
            return maxBatch();
        }
        int slot = nextSlot();
        return slot < 0 ? 0 : Math.min(maxBatch(), inputs.getStackInSlot(slot).getCount());
    }

    /**
     * The first block of a kind counts as several. Until 2026-12-30 it was worked on alone and slowly, and a fitted
     * machine that had just been set down stood still nine tenths of its first seconds. A source counts as what the Pump pays for it, with the
     * block that comes into its place; an operation takes one fluid, and no more of it than its tank has room for.
     */
    @Override
    protected boolean joins(ServerLevel level, BlockPos pos, BlockState state, boolean first) {
        if (first) {
            load = 0;
            learning = false;
            heaviest = 1;
            met.clear();
            sources = 0;
        }
        boolean source = takesTheSource(state);
        if (source && sources > 0) {
            FluidStack all = FluidSource.bucketOf(state.getFluidState()).copyWithAmount((sources + 1) * FluidType.BUCKET_VOLUME);
            if (all.getFluid() != taking || tankFor(all).roomFor(all) < all.getAmount()) {
                return false;
            }
        }
        boolean breaks = mode() != PLACE && !source;
        boolean sets = mode() != BREAK && (!source || FluidSource.leavesAHole(state));
        boolean news = breaks && isNews(state.getBlock()) || sets && isNews(blockIn(nextSlot()));
        int counts = Math.max(news ? firstCountsAs() : 1, source ? sourceCountsAs() : 1);
        if (!first && load + counts > maxBatch()) {
            return false;
        }
        load += counts;
        learning |= news;
        heaviest = Math.max(heaviest, counts);
        if (source) {
            sources++;
            taking = state.getFluidState().getType();
        }
        if (breaks) {
            met.add(state.getBlock());
        }
        if (sets) {
            met.add(blockIn(nextSlot()));
        }
        return true;
    }

    private boolean isNews(Block block) {
        return !met.contains(block) && !knows(block);
    }

    @Override
    protected int sizeOf(int positions) {
        return Math.min(load, maxBatch());
    }

    // ------------------------------------------------------------------ the work

    @Override
    protected Outcome work(ServerLevel level, BlockPos pos, BlockState state) {
        if (!wanted(state) || target(level, pos, state) == null) {
            return Outcome.GONE;
        }
        FakePlayer placer = standIn(level);
        if (takesTheSource(state)) {
            return takeTheSource(level, placer, pos, state);
        }
        if (mode() == PLACE) {
            return place(level, placer, pos, false);
        }
        if (!tool.getStackInSlot(0).isEmpty()) {
            Outcome withIt = workWithTheTool(level, placer, pos, state);
            if (withIt != null) {
                return withIt;
            }
        }
        List<ItemStack> drops = keptOf(Block.getDrops(state, level, pos, null, placer, pickaxe()));
        List<ItemStack> gives = new ArrayList<>(drops);
        if (mode() == SWAP) {
            gives.addAll(LaidByAMachine.leavesBehind(inputs.getStackInSlot(nextSlot())));
        }
        if (!hasRoomFor(gives)) {
            return Outcome.NO_ROOM;
        }
        Outcome whyNot = whyNotTake(level, placer, pos, state);
        if (whyNot != null) {
            return whyNot;
        }
        collect(drops);
        if (level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            earned(pos, EnchantmentHelper.processBlockExperience(level, pickaxe(), state.getExpDrop(level, pos, null, placer, pickaxe())));
        }
        took(pos, state);
        if (mode() == SWAP) {
            place(level, placer, pos, true);
        } else {
            level.setBlock(pos, state.getFluidState().createLegacyBlock(), Block.UPDATE_ALL);
        }
        return Outcome.DONE;
    }

    /**
     * A source into the tank, and where the machine places or swaps its block into the place of it. The block is laid with the place empty already: a
     * slab would stand there with the water in it that is in the tank. Where it may not stand after all the place stays empty, as behind the Pump.
     */
    private Outcome takeTheSource(ServerLevel level, FakePlayer placer, BlockPos pos, BlockState state) {
        FluidStack bucket = FluidSource.bucketOf(state.getFluidState());
        if (!madeFluid.isEmpty() && (!FluidStack.isSameFluidSameComponents(madeFluid, bucket)
                || tankFor(bucket).roomFor(bucket) - madeFluid.getAmount() < FluidType.BUCKET_VOLUME)) {
            // What the tick took so far goes on first, past the faces or into the tank; then it is asked again.
            return Outcome.NO_ROOM;
        }
        boolean sets = mode() != BREAK && FluidSource.leavesAHole(state);
        List<ItemStack> drops = FluidSource.isAPlant(state) ? keptOf(Block.getDrops(state, level, pos, null, placer, pickaxe())) : List.of();
        List<ItemStack> gives = new ArrayList<>(drops);
        if (sets) {
            gives.addAll(LaidByAMachine.leavesBehind(inputs.getStackInSlot(nextSlot())));
        }
        if (!hasRoomFor(gives)) {
            return Outcome.NO_ROOM;
        }
        Outcome whyNot = whyNotTake(level, placer, pos, state);
        if (whyNot != null) {
            return whyNot;
        }
        if (FluidSource.take(level, placer, pos, state) == FluidSource.Taken.NOTHING) {
            return Outcome.GONE;
        }
        collect(bucket);
        collect(drops);
        edges.sourceWent();
        // Once nothing is left of the pool, one more look and the edges are told: not half a minute later.
        lookAgain();
        if (sets) {
            place(level, placer, pos, true);
        }
        return Outcome.DONE;
    }

    /** So many points of experience came out of a block there. */
    private void earned(BlockPos pos, int more) {
        if (more > 0) {
            points += more;
            pointsFrom = pos;
        }
    }

    /** With the experience of the tick, which falls where its last block was as far as neither a neighbour nor the tank takes it. */
    @Override
    protected void handOver() {
        super.handOver();
        if (points > 0 && level instanceof ServerLevel server) {
            int all = points;
            points = 0;
            ExperienceOrb.award(server, Vec3.atCenterOf(pointsFrom), all - Experience.store(experience, all, this::handOn));
        }
    }

    private void took(BlockPos pos, BlockState state) {
        wearTheBook();
        learn(state.getBlock());
        lastAt = pos;
        lastBlock = state;
    }

    // ------------------------------------------------------------------ the tool

    /** The same with the tool in its slot; null where that is not the right one for the block, which the machine breaks by itself then. */
    private @Nullable Outcome workWithTheTool(ServerLevel level, FakePlayer placer, BlockPos pos, BlockState state) {
        ItemStack held = tool.getStackInSlot(0);
        if (!laysDownWhatWaits() || mode() == SWAP && !hasRoomFor(LaidByAMachine.leavesBehind(inputs.getStackInSlot(nextSlot())))) {
            return Outcome.NO_ROOM;
        }
        if (whyNotWithTheTool(held) != Halt.NONE) {
            return Outcome.LATER;
        }
        int charge = chargeOf(held);
        ToolAtWork work;
        joinTheBook(held);
        try {
            work = ToolAtWork.on(this, level, placer, pos, state, held, mode() == SWAP);
        } finally {
            partTheBook(held);
        }
        if (work == null) {
            return null;
        }
        if (work.tool() != held) {
            partTheBook(work.tool());
            tool.setStackInSlot(0, work.tool());
        }
        dearest = Math.max(dearest, charge - chargeOf(held));
        List<ItemStack> drops = keptOf(work.drops());
        if (waiting.isEmpty() && hasRoomFor(drops)) {
            collect(drops);
        } else {
            drops.forEach(this::waits);
        }
        earned(pos, work.points());
        work.others().forEach(other -> wearTheBook());
        tookAlong(work.others());
        if (!work.took()) {
            return Outcome.REFUSED;
        }
        took(pos, state);
        if (mode() == SWAP) {
            place(level, placer, pos, true);
        }
        return Outcome.DONE;
    }

    /**
     * Whether its tool may take this block along with the one it was set on, which is the {@code more}th: one it would take itself, of a kind
     * it knows, as part of the operation under way. So a tool that takes nine at a time makes the machine no faster. Nothing goes along
     * while it swaps, for every block has one to follow it.
     */
    boolean takesAlong(ServerLevel level, BlockPos pos, BlockState state, ItemStack held, int more) {
        if (mode() != BREAK || more >= stillToCome() || !waiting.isEmpty() || isWorn(held) || !hasWorkLeft(level)
                || !box().isInside(pos) || !LiveChunks.isThereAround(level, pos) || !takesTheBlock(state) || !knows(state.getBlock())
                || !pos.equals(target(level, pos, state))) {
            return false;
        }
        worked();
        return true;
    }

    /** What its tool gave and its slots have no room for yet. */
    public List<ItemStack> waiting() {
        return Collections.unmodifiableList(waiting);
    }

    private void waits(ItemStack drop) {
        for (ItemStack there : waiting) {
            if (ItemStack.isSameItemSameComponents(there, drop)) {
                there.grow(drop.getCount());
                return;
            }
        }
        if (!drop.isEmpty()) {
            waiting.add(drop.copy());
        }
    }

    /** What its tool gave too much goes into the slots as they get room; false while some of it is left. */
    private boolean laysDownWhatWaits() {
        // In the middle of an operation the slots are still to get what that has made so far.
        if (!waiting.isEmpty() && made.isEmpty()) {
            waiting.replaceAll(stack -> ItemHandlerHelper.insertItemStacked(outputs, stack, false));
            waiting.removeIf(ItemStack::isEmpty);
        }
        return waiting.isEmpty();
    }

    /**
     * Fills a tool that runs on FE out of the machine's own buffer, through the tool's own door: what it needs for the next block whatever the
     * machine holds, and more only of what is over half of the buffer, which is for the machine's own work.
     *
     * @return false while the tool has too little and the buffer no more for it
     */
    private boolean isCharged(ItemStack held) {
        IEnergyStorage door = held.getCapability(Capabilities.EnergyStorage.ITEM);
        if (door == null || !door.canReceive()) {
            return true;
        }
        int least = Math.min(door.getMaxEnergyStored(), Math.max(LEAST_CHARGE, dearest));
        long needs = Math.min(least - door.getEnergyStored(), energy.stored());
        boolean takesSome = charge(door, needs) > 0 || needs <= 0;
        charge(door, energy.stored() - energy.capacity() / 2);
        int lacks = least - door.getEnergyStored();
        if (lacks <= 0 || !takesSome) {
            // One that takes nothing is as full as it will ever be.
            return true;
        }
        energy.wakeOnceItHolds(Math.min(lacks, energy.capacity()));
        return false;
    }

    /** So much FE out of the buffer into a tool, in as many goes as its door wants. */
    private long charge(IEnergyStorage door, long most) {
        long given = 0;
        while (given < most) {
            int gave = Movers.give(door, Movers.offerable(most - given));
            if (gave <= 0) {
                break;
            }
            spend(gave);
            given += gave;
        }
        return given;
    }

    private static int chargeOf(ItemStack held) {
        IEnergyStorage door = held.getCapability(Capabilities.EnergyStorage.ITEM);
        return door == null ? 0 : door.getEnergyStored();
    }

    /** The enchantments of a tool, and the same with the book's: of each the better level. */
    private record Joined(ItemEnchantments own, ItemEnchantments both) {
    }

    private void joinTheBook(ItemStack held) {
        ItemStack fitted = book.getStackInSlot(0);
        if (fitted.isEmpty()) {
            return;
        }
        ItemEnchantments own = held.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (joined == null || !joined.own.equals(own)) {
            ItemEnchantments.Mutable both = new ItemEnchantments.Mutable(own);
            fitted.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet()
                    .forEach(each -> both.upgrade(each.getKey(), each.getIntValue()));
            joined = new Joined(own, both.toImmutable());
        }
        held.set(DataComponents.ENCHANTMENTS, joined.both);
    }

    /** Takes the book's off it again. What the tool has learned by itself meanwhile it keeps. */
    private void partTheBook(ItemStack held) {
        if (joined == null || book.getStackInSlot(0).isEmpty() || held.isEmpty()) {
            return;
        }
        ItemEnchantments own = joined.own;
        ItemEnchantments both = joined.both;
        ItemEnchantments is = held.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (is == both) {
            held.set(DataComponents.ENCHANTMENTS, own);
            return;
        }
        ItemEnchantments.Mutable left = new ItemEnchantments.Mutable(is);
        for (var each : both.entrySet()) {
            if (is.getLevel(each.getKey()) == each.getIntValue()) {
                left.set(each.getKey(), own.getLevel(each.getKey()));
            }
        }
        held.set(DataComponents.ENCHANTMENTS, left.toImmutable());
    }

    // ------------------------------------------------------------------ setting

    /** Sets the next block out of its slots, into a free spot or, {@code swapping}, into the place of what it took there and paid for. */
    private Outcome place(ServerLevel level, FakePlayer placer, BlockPos pos, boolean swapping) {
        int slot = nextSlot();
        ItemStack stack = inputs.getStackInSlot(slot).copyWithCount(1);
        Block block = blockIn(slot);
        BlockState wanted = toPlace(level, placer, pos, stack);
        if (wanted == null) {
            if (swapping) {
                // Paid for already: it goes, whatever does not come after it.
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            return Outcome.GONE;
        }
        List<ItemStack> leaves = LaidByAMachine.leavesBehind(stack);
        if (!swapping) {
            if (!hasRoomFor(leaves)) {
                return Outcome.NO_ROOM;
            }
            worked();
        }
        Runnable rest = () -> LaidByAMachine.rest(level, placer, pos, stack);
        // Where a source was the place is empty already, and no neighbour may hear of it.
        boolean another = swapping && !level.getBlockState(pos).isAir();
        if (!(another ? AsPlayer.swap(level, placer, pos, wanted, rest) : AsPlayer.place(level, placer, pos, wanted, rest))) {
            return Outcome.REFUSED;
        }
        inputs.extractItem(slot, 1, false);
        collect(leaves);
        learn(block);
        if (mode() == PLACE) {
            lastAt = pos;
            lastBlock = wanted;
        }
        return Outcome.DONE;
    }

    @Override
    protected void startOver() {
        super.startOver();
        learning = false;
        heaviest = 1;
        tankIsFull = false;
        sawAnotherFluid = false;
        edges.forget();
        lastAt = null;
        lastBlock = null;
    }

    /** One sound and, for what was broken, one puff an operation, however many blocks it was. */
    @Override
    protected void operationOver(ServerLevel level) {
        learning = false;
        heaviest = 1;
        if (lastAt == null || lastBlock == null) {
            return;
        }
        if (mode() == PLACE) {
            var sound = lastBlock.getSoundType(level, lastAt, null);
            level.playSound(null, lastAt, sound.getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS,
                    (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        } else {
            level.levelEvent(null, LevelEvent.PARTICLES_DESTROY_BLOCK, lastAt, Block.getId(lastBlock));
        }
        lastAt = null;
        lastBlock = null;
    }

    // ------------------------------------------------------------------ the book

    /** What it breaks with where no tool of a player's does. */
    private ItemStack pickaxe() {
        if (pickaxe == null) {
            pickaxe = new ItemStack(Items.NETHERITE_PICKAXE);
            ItemStack fitted = book.getStackInSlot(0);
            if (!fitted.isEmpty()) {
                pickaxe.set(DataComponents.ENCHANTMENTS,
                        fitted.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY));
            }
        }
        return pickaxe;
    }

    /** How many blocks a book is still good for: written on it once it has been used. */
    public static int blocksLeft(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.BLOCKS_LEFT.get(),
                ServerConfig.valueOr(ServerConfig.SHIFTER_BLOCKS_OF_A_BOOK, 14_336));
    }

    /** True at the last tier, where the Block Shifter does not consume its enchanted book. */
    private boolean keepsItsBook() {
        return tier() == MachineTier.ULTIMATE;
    }

    private void wearTheBook() {
        ItemStack fitted = book.getStackInSlot(0);
        if (fitted.isEmpty() || keepsItsBook()) {
            return;
        }
        int left = blocksLeft(fitted) - 1;
        if (left <= 0) {
            book.setStackInSlot(0, ItemStack.EMPTY);
        } else {
            // Past the handler on purpose: the enchantments are the same, so what was made of them stands.
            fitted.set(ModDataComponents.BLOCKS_LEFT.get(), left);
        }
    }

    // ------------------------------------------------------------------ what it knows

    public boolean knows(Block block) {
        return known.contains(BuiltInRegistries.BLOCK.getKey(block));
    }

    public int kindsKnown() {
        return known.size();
    }

    /** Whether the operation under way has the first block of a kind in it. */
    public boolean isLearning() {
        return learning;
    }

    /** How many blocks the operation under way moves; nought where a place in it counts as more than one. */
    public int blocksAtOnce() {
        return heaviest > 1 ? 0 : batch();
    }

    private void learn(Block block) {
        if (known.add(BuiltInRegistries.BLOCK.getKey(block))) {
            setChanged();
        }
    }

    @Override
    public List<String> learned() {
        return known.stream().map(kind -> CARD_KIND + kind).toList();
    }

    @Override
    protected void onCard(CardContents card) {
        super.onCard(card);
        card.stays("book", book);
        card.stays("tool", tool);
        card.stays("blocks", inputs);
        card.setting(CardPart.WORK, "fluids", () -> Boolean.toString(fluids), value -> setTakesFluids(Boolean.parseBoolean(value)));
    }

    /** Kinds are added to what it knows: a card never makes a machine forget. */
    @Override
    public void applyLearned(List<String> lines) {
        super.applyLearned(lines);
        for (String line : lines) {
            ResourceLocation kind = line.startsWith(CARD_KIND)
                    ? ResourceLocation.tryParse(line.substring(CARD_KIND.length())) : null;
            if (kind != null) {
                known.add(kind);
            }
        }
        setChanged();
    }

    // ------------------------------------------------------------------ inventory access

    public IItemHandler inputHandler() {
        return inputs;
    }

    public IItemHandler bookHandler() {
        return book;
    }

    /** The slot for a tool. A Config Card that carries what is in the slots finds it here, as it finds the Filter in {@link #filterSlot}. */
    public IItemHandler toolHandler() {
        return tool;
    }

    @Override
    protected @Nullable IItemHandler autoInputHandler() {
        return feed;
    }

    /** The tank for the experience of what it breaks; the one for fluids is {@link #tank()}. */
    public MachineTank experienceTank() {
        return experience;
    }

    /** That tank as experience for whoever clicked it; false when there is not a point in it. */
    public boolean drink(Player player) {
        return Experience.drink(experience, player);
    }

    @Override
    protected IFluidHandler fluidTank() {
        return bothTanks;
    }

    @Override
    protected List<MachineTank> tanks() {
        return List.of(tank, experience);
    }

    @Override
    protected MachineTank tankFor(FluidStack fluid) {
        return Experience.isIt(fluid) ? experience : tank;
    }

    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        takeAll(inputs, to);
        takeAll(book, to);
        takeAll(tool, to);
        waiting.forEach(stack -> take(stack, to));
        waiting.clear();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new BlockShifterMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ on its item

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!known.isEmpty()) {
            components.set(ModDataComponents.CALIBRATIONS.get(), known.stream().sorted().toList());
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        known.addAll(input.getOrDefault(ModDataComponents.CALIBRATIONS.get(), List.of()));
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(KEY_KNOWN);
        tag.remove(KEY_EXPERIENCE);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(KEY_INPUTS, inputs.serializeNBT(registries));
        tag.put(KEY_BOOK, book.serializeNBT(registries));
        tag.put(KEY_TOOL, tool.serializeNBT(registries));
        tag.put(KEY_WAITING, OversizedStacks.writeAll(waiting, registries));
        ListTag kinds = new ListTag();
        known.forEach(kind -> kinds.add(StringTag.valueOf(kind.toString())));
        tag.put(KEY_KNOWN, kinds);
        tag.putBoolean(KEY_LEARNING, learning);
        tag.putInt(KEY_HEAVIEST, heaviest);
        tag.putBoolean(KEY_FLUIDS, fluids);
        tag.put(KEY_EXPERIENCE, experience.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        OversizedStacks.load(tag, KEY_INPUTS, inputs, registries);
        OversizedStacks.load(tag, KEY_BOOK, book, registries);
        OversizedStacks.load(tag, KEY_TOOL, tool, registries);
        waiting.clear();
        OversizedStacks.readAll(tag.getList(KEY_WAITING, Tag.TAG_COMPOUND), registries, waiting::add);
        pickaxe = null;
        joined = null;
        known.clear();
        for (Tag kind : tag.getList(KEY_KNOWN, Tag.TAG_STRING)) {
            ResourceLocation parsed = ResourceLocation.tryParse(kind.getAsString());
            if (parsed != null) {
                known.add(parsed);
            }
        }
        learning = tag.getBoolean(KEY_LEARNING);
        heaviest = Math.max(1, tag.contains(KEY_HEAVIEST) ? SavedCount.of(tag, KEY_HEAVIEST) : learning ? firstCountsAs() : 1);
        fluids = tag.getBoolean(KEY_FLUIDS);
        experience.readFromNBT(registries, tag.getCompound(KEY_EXPERIENCE));
        if (!tag.contains(KEY_FLUIDS) && tag.contains(KEY_KNOWN)) {
            // Saved before it had tanks: its faces were shut to fluids, and there was no panel to open them in.
            sideConfig.setAll(TransferKind.FLUID, IoMode.OUTPUT);
        }
    }
}
