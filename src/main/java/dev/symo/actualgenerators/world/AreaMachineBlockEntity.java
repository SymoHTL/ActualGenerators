package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.registry.ModDataComponents;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

/**
 * A machine that works in the world around it, inside a box its owner sets: the Block Shifter,
 * the Harvester, the Pump and the Arc Pylon.
 *
 * <p><b>The tier buys reach and a larger batch</b> ({@link #AT_ONCE}), the upgrades speed and batch. Within its
 * reach the range is set for each axis (x, y, z). A box larger than the tier allows is kept as it was set and
 * worked as far as the tier goes, so the tier put back gives the old box back.
 *
 * <p><b>It acts as whoever placed it</b>: every block it takes or sets is asked about as that
 * player, through a stand-in with their id, so a claim that keeps them out keeps the machine out.
 */
public abstract class AreaMachineBlockEntity extends MachineBlockEntity implements MenuProvider {
    private static final String KEY_AREA = "Area";
    private static final String KEY_MODE = "Mode";
    private static final String KEY_PLACER = "Placer";
    private static final String KEY_OUTPUTS = "Outputs";
    private static final String KEY_TANK = "Tank";

    /** The longest edge of an area by tier, before the config has loaded; design note, section 5. */
    private static final int[] EDGE = {5, 9, 13, 17, 25, 33};
    /**
     * How much one operation takes by tier, before the config has loaded. Until 2027-01-01 a tier bought reach alone,
     * and the largest area had the pace of the smallest: too slow for its size even with every upgrade in, and the
     * tier no more than a range upgrade. More at once and not faster: an operation a tick is as fast as a machine
     * gets.
     */
    private static final int[] AT_ONCE = {1, 2, 4, 6, 10, 14};

    /** What it took, one grid of slots whose size follows the batch; none in a Pump. */
    protected final MachineItemHandler outputs;
    /** Null in a machine that moves no fluid. */
    protected final @Nullable MachineTank tank;
    /** What this tick's work gave so far, a stack a kind and as many as there are. */
    @NotSaved("empty between two ticks: handOver lays it out at the end of the one that made it")
    protected final List<ItemStack> made = new ArrayList<>();
    @NotSaved("empty between two ticks, as the items are")
    protected FluidStack madeFluid = FluidStack.EMPTY;

    /** The area its owner set, however large; null while nobody has set one. */
    private @Nullable WorkArea set;
    private int mode;
    /** Who placed the machine; null for one set by a command or a structure, which works as the server. */
    private @Nullable UUID placer;

    @NotSaved("worked out from the area, the tier and the front whenever one of them changes")
    private @Nullable BoundingBox box;
    @NotSaved("this tick's share of work")
    private int workLeft;
    @NotSaved("this tick's share of work")
    private int workLeftAt = -1;

    protected AreaMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier capacity,
                                     IntSupplier transferRate, SideConfig sides, int outputSlots, boolean hasTank) {
        super(type, pos, state, capacity, transferRate, sides);
        outputs = new MachineItemHandler(outputSlots, this::outputSlotLimit, this::contentsChanged);
        tank = hasTank ? new MachineTank(this::tankSize, this::contentsChanged) : null;
    }

    /** What a machine that gathers many kinds keeps them in: more slots than a grid of 3 by 3, which is too few. */
    protected static final int GATHERED = 16;

    // ------------------------------------------------------------------ what each machine says

    /** The area it works while nobody has set one, for a front that looks that way. */
    protected abstract WorkArea firstArea(Direction front);

    /** The names of what its button goes through, the first one what a new machine does; one name is no button. */
    public abstract List<String> modes();

    /** Millibuckets its tank holds as it is fitted now, for a machine that has one. */
    protected int tankSize() {
        return 1;
    }

    /** The area, the mode or the Filter is another one: everything it had found or begun was for the old one. */
    protected abstract void startOver();

    @Override
    protected boolean takesAFilter() {
        return true;
    }

    @Override
    protected void filterChanged() {
        startOver();
        super.filterChanged();
    }

    // ------------------------------------------------------------------ how much of it in one tick

    /** Asked before every place it changes and every mob it strikes: false, and the rest of it waits for the next tick. */
    protected final boolean hasWorkLeft(ServerLevel level) {
        int now = level.getServer().getTickCount();
        if (workLeftAt != now) {
            workLeftAt = now;
            workLeft = WorldWork.share(now);
        }
        return workLeft > 0;
    }

    /**
     * One place or one mob, whatever became of it: to be refused costs a claim's answer too. A block swapped for another, a crop cut
     * and sown again, a source drained and its hole filled are one place each.
     */
    protected final void worked() {
        workLeft--;
        WorldWork.done();
    }

    // ------------------------------------------------------------------ the tier and the area

    @Override
    public boolean acceptsTier() {
        return true;
    }

    /** What the upgrades make of it, times what the tier does. */
    @Override
    public int maxBatch() {
        return super.maxBatch() * atOnce(tier());
    }

    /** How many times the batch of its upgrades a machine with this tier takes. */
    public static int atOnce(MachineTier tier) {
        return Math.clamp(ServerConfig.tierValue(ServerConfig.AREA_AT_ONCE_PER_TIER, tier.ordinal(), AT_ONCE), 1, 1024);
    }

    /** The longest edge the area may have, and how far from the machine its middle may be. */
    public int edge() {
        return edge(tier());
    }

    public static int edge(MachineTier tier) {
        return Math.clamp(ServerConfig.tierValue(ServerConfig.AREA_EDGE_PER_TIER, tier.ordinal(), EDGE), 1, 64);
    }

    /** The area it works now. */
    public WorkArea area() {
        return (set == null ? firstArea(facing(getBlockState())) : set).within(edge());
    }

    /** One of the area's six numbers set to what a player asked for, as far as the tier goes. */
    public void setAreaNumber(int index, int value) {
        int edge = edge();
        int allowed = index < 3 ? Math.clamp(value, 1, edge) : Math.clamp(value, -edge, edge);
        if (index < 0 || index >= WorkArea.NUMBERS || area().number(index) == allowed) {
            return;
        }
        setArea((set == null ? area() : set).with(index, allowed));
    }

    public void setArea(@Nullable WorkArea area) {
        set = area;
        box = null;
        startOver();
        wake();
        // The outline in the world is drawn from it, and whoever watches need not have the window open.
        syncToClients();
    }

    /** The blocks it works on, in the world. */
    public BoundingBox box() {
        if (box == null) {
            box = area().around(worldPosition);
        }
        return box;
    }

    /** A tier in or out makes the box another one; whoever watches it finds out by comparing. */
    @Override
    protected void applyUpgrades() {
        super.applyUpgrades();
        box = null;
    }

    /** An area nobody has set stands in front of the machine, wherever that is now. */
    @Override
    public void turned() {
        super.turned();
        box = null;
    }

    // ------------------------------------------------------------------ the mode

    /** A Block Shifter on its way from swapping to placing would break what stands there, a pylon strike whoever is beside it. */
    @Override
    protected boolean waitsWhileItIsSet() {
        return true;
    }

    public int mode() {
        return mode;
    }

    public void setMode(int wanted) {
        int next = Math.floorMod(wanted, modes().size());
        if (next != mode) {
            mode = next;
            startOver();
            wake();
            setChanged();
        }
    }

    // ------------------------------------------------------------------ who it works for

    public void setPlacer(@Nullable UUID placer) {
        this.placer = placer;
        setChanged();
    }

    public @Nullable UUID placer() {
        return placer;
    }

    /** The name the claim mods and the logs see, so nobody takes the machine for the player. */
    protected abstract String standInName();

    /** The placer's stand-in: their id, so whatever may be done here is decided for them. */
    protected FakePlayer standIn(ServerLevel level) {
        return placer == null ? FakePlayerFactory.getMinecraft(level)
                : FakePlayerFactory.get(level, new GameProfile(placer, standInName()));
    }

    // ------------------------------------------------------------------ what it holds

    public IItemHandler outputHandler() {
        return outputs;
    }

    public @Nullable MachineTank tank() {
        return tank;
    }

    /** Every tank it has: most of these machines have one or none. */
    protected List<MachineTank> tanks() {
        return tank == null ? List.of() : List.of(tank);
    }

    /** The tank this fluid goes into, in a machine that has one. */
    protected MachineTank tankFor(FluidStack fluid) {
        return tank;
    }

    @Override
    protected @Nullable IItemHandler autoOutputHandler() {
        return outputs.getSlots() == 0 ? null : outputs;
    }

    @Override
    protected @Nullable IFluidHandler fluidTank() {
        return tank;
    }

    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        takeAll(outputs, to);
    }

    // ------------------------------------------------------------------ what a tick gave

    /**
     * Whether the slots have room for this beside what the tick gave already. The slots and not what stands past the faces: what a
     * neighbour promised and did not keep would lie on the ground, and nothing this machine takes is thrown there.
     */
    protected final boolean hasRoomFor(List<ItemStack> drops) {
        if (made.isEmpty()) {
            return outputs.takesAll(drops);
        }
        List<ItemStack> all = new ArrayList<>(made);
        all.addAll(drops);
        return outputs.takesAll(all);
    }

    /** What {@link #hasRoomFor} said has room, one stack a kind: a tick of sixty blocks is a few kinds, and each goes out in one. */
    protected final void collect(List<ItemStack> drops) {
        for (ItemStack drop : drops) {
            ItemStack same = drop.isEmpty() ? drop : null;
            for (int at = 0; at < made.size() && same == null; at++) {
                same = ItemStack.isSameItemSameComponents(made.get(at), drop) ? made.get(at) : null;
            }
            if (same == null) {
                made.add(drop.copy());
            } else if (!drop.isEmpty()) {
                same.grow(drop.getCount());
            }
        }
    }

    /** The same for a fluid, of which a tick gives one. */
    protected final void collect(FluidStack fluid) {
        if (madeFluid.isEmpty()) {
            madeFluid = fluid.copy();
        } else {
            madeFluid.grow(fluid.getAmount());
        }
    }

    /** Whether the machine has a use for this itself before the tick is over with it, so that it lies in a slot and goes with the next pass. */
    protected boolean needsStill(ItemStack stack) {
        return false;
    }

    /** The end of a tick's work: what it gave goes out past the faces, and what nobody takes there into the slots or the tank. */
    protected void handOver() {
        if (!made.isEmpty()) {
            List<ItemStack> gave = List.copyOf(made);
            made.clear();
            for (ItemStack stack : gave) {
                // Whoever took the last one may have taken this machine down with it: its slots are nobody's then.
                ItemStack left = needsStill(stack) && !isRemoved() ? stack : handOn(stack);
                spill(level, worldPosition, ItemHandlerHelper.insertItemStacked(outputs, left, false));
            }
        }
        if (!madeFluid.isEmpty() && tank != null) {
            FluidStack gave = madeFluid;
            madeFluid = FluidStack.EMPTY;
            tankFor(gave).fill(handOn(gave), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    // ------------------------------------------------------------------ the card

    /** An area nobody set travels as such, so the next machine works in front of itself as well. */
    @Override
    protected void onCard(CardContents card) {
        super.onCard(card);
        card.setting(CardPart.WORK, "area", () -> set == null ? "" : Arrays.stream(set.numbers()).mapToObj(String::valueOf)
                .collect(Collectors.joining(",")), this::applyArea);
        card.setting(CardPart.WORK, "mode", () -> modes().size() > 1 ? modes().get(mode) : null, this::applyMode);
    }

    /** The area and the mode as an older card says them. */
    @Override
    public void applyLearned(List<String> lines) {
        for (String line : lines) {
            if (line.startsWith(CARD_AREA)) {
                applyArea(line.substring(CARD_AREA.length()));
            } else if (line.startsWith(CARD_MODE)) {
                applyMode(line.substring(CARD_MODE.length()));
            }
        }
    }

    /** By its name: the next machine may have others, and one it does not have changes nothing. */
    private void applyMode(String name) {
        if (modes().contains(name)) {
            setMode(modes().indexOf(name));
        }
    }

    private void applyArea(String numbers) {
        if (numbers.isEmpty()) {
            setArea(null);
            return;
        }
        String[] parts = numbers.split(",");
        int[] read = new int[WorkArea.NUMBERS];
        try {
            for (int index = 0; index < read.length; index++) {
                read[index] = Integer.parseInt(parts[index]);
            }
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException notAnArea) {
            return;
        }
        setArea(WorkArea.of(read));
    }

    // ------------------------------------------------------------------ on its item

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        MachineTank.putOnItem(components, tanks());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        if (tank != null) {
            for (SimpleFluidContent held : input.getOrDefault(ModDataComponents.FLUIDS.get(), List.<SimpleFluidContent>of())) {
                tankFor(held.copy()).takeOffItem(List.of(held));
            }
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(KEY_TANK);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (set != null) {
            tag.putIntArray(KEY_AREA, set.numbers());
        }
        tag.putString(KEY_MODE, modes().get(mode));
        if (placer != null) {
            tag.putUUID(KEY_PLACER, placer);
        }
        if (outputs.getSlots() > 0) {
            tag.put(KEY_OUTPUTS, outputs.serializeNBT(registries));
        }
        if (tank != null) {
            tag.put(KEY_TANK, tank.writeToNBT(registries, new CompoundTag()));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        set = tag.contains(KEY_AREA, Tag.TAG_INT_ARRAY) ? WorkArea.of(tag.getIntArray(KEY_AREA)) : null;
        mode = Math.max(0, modes().indexOf(tag.getString(KEY_MODE)));
        placer = tag.hasUUID(KEY_PLACER) ? tag.getUUID(KEY_PLACER) : null;
        if (outputs.getSlots() > 0) {
            OversizedStacks.load(tag, KEY_OUTPUTS, outputs, registries);
        }
        if (tank != null) {
            tank.readFromNBT(registries, tag.getCompound(KEY_TANK));
        }
        box = null;
    }
}
