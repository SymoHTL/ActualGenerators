package dev.symo.actualgenerators.world;

import com.mojang.authlib.GameProfile;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

/**
 * A machine that works in the world around it, inside a box its owner sets: the Block Shifter,
 * the Harvester, the Pump and the Arc Pylon ({@code design/world-storage-tools.md}).
 *
 * <p><b>The tier buys reach and nothing else</b>, the upgrades speed and batch (Symo, 2026-12-22:
 * "every arere is tied with an upgrade tier, they all have configurable ranges (x,y,z), speed is
 * also ties to upgrade/augments"). A box larger than the tier allows is kept as it was set and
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

    /** What other mods write on an item that lies there and is not to be picked up; read, never written. */
    private static final String NOT_TO_BE_TAKEN = "PreventRemoteMovement";

    /** How a card says the area and the mode; anything else on it belongs to another machine. */
    private static final String CARD_AREA = "area=";
    private static final String CARD_MODE = "mode=";

    /** The longest edge of an area by tier, before the config has loaded; design note, section 5. */
    private static final int[] EDGE = {5, 9, 13, 17, 25, 33};

    /** What it took, one grid of slots whose size follows the batch; none in a Pump. */
    protected final MachineItemHandler outputs;
    /** Null in a machine that moves no fluid. */
    protected final @Nullable MachineTank tank;

    /** The area its owner set, however large; null while nobody has set one. */
    private @Nullable WorkArea set;
    private int mode;
    /** Who placed the machine; null for one set by a command or a structure, which works as the server. */
    private @Nullable UUID placer;

    @NotSaved("worked out from the area, the tier and the front whenever one of them changes")
    private @Nullable BoundingBox box;
    @NotSaved("a second at most: when it next looks for what lies on the ground")
    private long nextCollect;

    protected AreaMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier capacity,
                                     IntSupplier transferRate, SideConfig sides, int outputSlots, boolean hasTank) {
        super(type, pos, state, capacity, transferRate, sides);
        outputs = new MachineItemHandler(outputSlots, this::outputSlotLimit, this::contentsChanged);
        tank = hasTank ? new MachineTank(this::tankSize, this::contentsChanged) : null;
    }

    // ------------------------------------------------------------------ what each machine says

    /** The area it works while nobody has set one, for a front that looks that way. */
    protected abstract WorkArea firstArea(Direction front);

    /** The names of what its button goes through, the first one what a new machine does; one name is no button. */
    public abstract List<String> modes();

    /** Millibuckets its tank holds as it is fitted now, for a machine that has one. */
    protected int tankSize() {
        return 1;
    }

    /** The area or the mode is another one: everything it had found or begun was for the old one. */
    protected abstract void startOver();

    // ------------------------------------------------------------------ the tier and the area

    @Override
    public boolean acceptsTier() {
        return true;
    }

    /** Speed and batch come from the upgrades alone. */
    @Override
    protected MachineTier workTier() {
        return MachineTier.NONE;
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
        setChanged();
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

    /** Something went in or out: it may have work or room now. */
    protected void contentsChanged() {
        wake();
        setChanged();
    }

    public IItemHandler outputHandler() {
        return outputs;
    }

    public @Nullable MachineTank tank() {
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

    /**
     * Takes up what lies in its area, once a second at most and for no FE. An item still too young
     * to be picked up, one another mod keeps from machines and one meant for a player stay. True
     * when something had no room.
     */
    protected boolean collect(ServerLevel level) {
        if (!isTimeToCollect(level)) {
            return false;
        }
        collectLater(level, ServerConfig.valueOr(ServerConfig.AREA_COLLECT_TICKS, 20));
        boolean leftSome = false;
        for (ItemEntity lying : level.getEntitiesOfClass(ItemEntity.class, AABB.of(box()), AreaMachineBlockEntity::isLoose)) {
            ItemStack there = lying.getItem();
            ItemStack left = ItemHandlerHelper.insertItemStacked(outputs, there.copy(), false);
            if (left.isEmpty()) {
                lying.discard();
            } else {
                leftSome = true;
                if (left.getCount() < there.getCount()) {
                    lying.setItem(left);
                }
            }
        }
        return leftSome;
    }

    protected final boolean isTimeToCollect(ServerLevel level) {
        return level.getGameTime() >= nextCollect;
    }

    protected final void collectLater(ServerLevel level, int ticks) {
        nextCollect = level.getGameTime() + ticks;
    }

    private static boolean isLoose(ItemEntity lying) {
        return lying.isAlive() && !lying.hasPickUpDelay() && lying.getTarget() == null
                && !lying.getPersistentData().getBoolean(NOT_TO_BE_TAKEN);
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        super.dropContents(level, pos);
        spillAll(level, pos, outputs);
    }

    protected static void spillAll(Level level, BlockPos pos, IItemHandler slots) {
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            spill(level, pos, slots.getStackInSlot(slot));
        }
    }

    // ------------------------------------------------------------------ the card

    /** An area nobody set travels as such, so the next machine works in front of itself as well. */
    @Override
    public List<String> learned() {
        List<String> lines = new ArrayList<>();
        lines.add(CARD_AREA + (set == null ? "" : Arrays.stream(set.numbers()).mapToObj(String::valueOf)
                .collect(Collectors.joining(","))));
        if (modes().size() > 1) {
            lines.add(CARD_MODE + modes().get(mode));
        }
        return lines;
    }

    @Override
    public void applyLearned(List<String> lines) {
        for (String line : lines) {
            if (line.startsWith(CARD_AREA)) {
                applyArea(line.substring(CARD_AREA.length()));
            } else if (line.startsWith(CARD_MODE) && modes().contains(line.substring(CARD_MODE.length()))) {
                setMode(modes().indexOf(line.substring(CARD_MODE.length())));
            }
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
        if (tank != null && !tank.isEmpty()) {
            components.set(ModDataComponents.FLUIDS.get(), List.of(SimpleFluidContent.copyOf(tank.getFluid())));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        List<SimpleFluidContent> held = input.getOrDefault(ModDataComponents.FLUIDS.get(), List.of());
        if (tank != null && !held.isEmpty()) {
            tank.setFluid(held.getFirst().copy());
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
        if (outputs.getSlots() > 0 && tag.contains(KEY_OUTPUTS)) {
            outputs.deserializeNBT(registries, tag.getCompound(KEY_OUTPUTS));
        }
        if (tank != null) {
            tank.readFromNBT(registries, tag.getCompound(KEY_TANK));
        }
        box = null;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }
}
