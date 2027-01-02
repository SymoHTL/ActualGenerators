package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.SideConfig;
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
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.EmptyBlockGetter;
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
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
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
 * something of their own (a chest, a machine), blocks nothing breaks and fluids it leaves alone.
 */
public class BlockShifterBlockEntity extends SearchingMachineBlockEntity {
    public static final int BREAK = 0;
    public static final int PLACE = 1;
    public static final int SWAP = 2;
    private static final List<String> MODES = List.of("break", "place", "swap");

    public static final int INPUTS = 3;

    private static final String KEY_INPUTS = "Inputs";
    private static final String KEY_BOOK = "Book";
    private static final String KEY_KNOWN = "Known";
    private static final String KEY_LEARNING = "Learning";

    private final MachineItemHandler inputs = new MachineItemHandler(INPUTS, this::inputSlotLimit, this::contentsChanged) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return mayPlace(stack);
        }
    };
    private final ItemStackHandler book = new ItemStackHandler(1) {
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
            tool = null;
            contentsChanged();
        }
    };
    /** What comes in from outside: the three slots, and the book's while it breaks. */
    private final IItemHandler feed = new CombinedInvWrapper(inputs, book) {
        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            // The window shows no book slot while it places: one that went in there would be lost to the player.
            return slot == INPUTS && mode() == PLACE ? stack : super.insertItem(slot, stack, simulate);
        }
    };
    /** The kinds of block it has broken or placed once. In the order it met them, so a card is stable. */
    private final Set<ResourceLocation> known = new LinkedHashSet<>();
    /** Whether a block of the operation under way is the first of its kind. */
    private boolean learning;
    @NotSaved("counted while an operation is picked, and kept as its batch")
    private int load;
    @NotSaved("the kinds of the operation that is being picked")
    private final Set<Block> met = new HashSet<>();

    @NotSaved("made again from the book in its slot")
    private @Nullable ItemStack tool;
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
                defaultSides(), GATHERED, false);
    }

    /** Blocks to place in from the top, what it broke out of the bottom, power in from every face. */
    private static SideConfig defaultSides() {
        return SideConfig.powerAndItems(IoMode.INPUT);
    }

    // ------------------------------------------------------------------ balance

    @Override
    protected int baseEnergyPerTick() {
        return EnergyTier.perTick(ServerConfig.SHIFTER_ENERGY_TIER, 1);
    }

    /** Longer only for a first block that counts as more than the machine takes at once: it is alone then. */
    @Override
    public int baseTicks() {
        int ticks = ServerConfig.valueOr(ServerConfig.SHIFTER_BASE_TICKS, 9);
        return learning ? Math.max(ticks, Math.ceilDiv(ticks * firstCountsAs(), Math.max(1, batch()))) : ticks;
    }

    private static int firstCountsAs() {
        return ServerConfig.valueOr(ServerConfig.SHIFTER_LEARN_MULTIPLIER, 4);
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

    /** Whether a block is one it takes: no fluid, none that holds something and none that cannot be broken. */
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

    @Override
    protected boolean wanted(BlockState state) {
        return mode() == PLACE ? state.canBeReplaced() : mayBreak(state);
    }

    @Override
    protected @Nullable BlockPos target(ServerLevel level, BlockPos pos, BlockState state) {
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
        BlockState laid = LaidByAMachine.stateWhoeverIsThere(level, standIn(level), pos, facing(getBlockState()),
                inputs.getStackInSlot(slot), mode() == PLACE);
        if (laid == null) {
            cannotStandYet(pos);
            return null;
        }
        if (!AsPlayer.hasRoom(level, pos, laid)) {
            isStoodIn(pos);
            return null;
        }
        return pos;
    }

    /** The slot the next block to place comes out of, or -1. */
    private int nextSlot() {
        for (int slot = 0; slot < inputs.getSlots(); slot++) {
            if (LaidByAMachine.mayLay(inputs.getStackInSlot(slot))) {
                return slot;
            }
        }
        return -1;
    }

    /** Another block is next: a spot the last one could not stand in, or did stand in, may be one for it. */
    @Override
    protected void contentsChanged() {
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
        if (mode() != BREAK && nextSlot() < 0) {
            return Halt.NO_INPUT;
        }
        return mode() != PLACE && !Movers.hasRoom(outputs) ? Halt.NO_ROOM : Halt.NONE;
    }

    @Override
    protected Halt nothingToDo() {
        return mode() == PLACE ? Halt.NO_FREE_SPOT : Halt.NOTHING_TO_BREAK;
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
     * machine that had just been set down stood still nine tenths of its first seconds.
     */
    @Override
    protected boolean joins(ServerLevel level, BlockPos pos, BlockState state, boolean first) {
        if (first) {
            load = 0;
            learning = false;
            met.clear();
        }
        boolean news = mode() != PLACE && isNews(state.getBlock()) || mode() != BREAK && isNews(blockIn(nextSlot()));
        int counts = news ? firstCountsAs() : 1;
        if (!first && load + counts > maxBatch()) {
            return false;
        }
        load += counts;
        learning |= news;
        if (mode() != PLACE) {
            met.add(state.getBlock());
        }
        if (mode() != BREAK) {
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
        if (mode() == PLACE) {
            return place(level, placer, pos, false);
        }
        List<ItemStack> drops = Block.getDrops(state, level, pos, null, placer, tool());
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
        wearTheBook();
        learn(state.getBlock());
        lastAt = pos;
        lastBlock = state;
        if (mode() == SWAP) {
            place(level, placer, pos, true);
        } else {
            level.setBlock(pos, state.getFluidState().createLegacyBlock(), Block.UPDATE_ALL);
        }
        return Outcome.DONE;
    }

    /** Sets the next block out of its slots, into a free spot or into the place of one that is the machine's to take. */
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
        if (!(swapping ? AsPlayer.swap(level, placer, pos, wanted, rest) : AsPlayer.place(level, placer, pos, wanted, rest))) {
            return Outcome.REFUSED;
        }
        inputs.extractItem(slot, 1, false);
        collect(leaves);
        learn(block);
        if (!swapping) {
            lastAt = pos;
            lastBlock = wanted;
        }
        return Outcome.DONE;
    }

    @Override
    protected void startOver() {
        super.startOver();
        learning = false;
        lastAt = null;
        lastBlock = null;
    }

    /** One sound and, for what was broken, one puff an operation, however many blocks it was. */
    @Override
    protected void operationOver(ServerLevel level) {
        learning = false;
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

    private ItemStack tool() {
        if (tool == null) {
            tool = new ItemStack(Items.NETHERITE_PICKAXE);
            ItemStack fitted = book.getStackInSlot(0);
            if (!fitted.isEmpty()) {
                tool.set(DataComponents.ENCHANTMENTS,
                        fitted.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY));
            }
        }
        return tool;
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
            // Past the handler on purpose: the enchantments are the same, so the tool stands.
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
        card.stays("blocks", inputs);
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

    @Override
    protected @Nullable IItemHandler autoInputHandler() {
        return feed;
    }

    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        takeAll(inputs, to);
        takeAll(book, to);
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
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(KEY_INPUTS, inputs.serializeNBT(registries));
        tag.put(KEY_BOOK, book.serializeNBT(registries));
        ListTag kinds = new ListTag();
        known.forEach(kind -> kinds.add(StringTag.valueOf(kind.toString())));
        tag.put(KEY_KNOWN, kinds);
        tag.putBoolean(KEY_LEARNING, learning);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        OversizedStacks.load(tag, KEY_INPUTS, inputs, registries);
        OversizedStacks.load(tag, KEY_BOOK, book, registries);
        tool = null;
        known.clear();
        for (Tag kind : tag.getList(KEY_KNOWN, Tag.TAG_STRING)) {
            ResourceLocation parsed = ResourceLocation.tryParse(kind.getAsString());
            if (parsed != null) {
                known.add(parsed);
            }
        }
        learning = tag.getBoolean(KEY_LEARNING);
    }
}
