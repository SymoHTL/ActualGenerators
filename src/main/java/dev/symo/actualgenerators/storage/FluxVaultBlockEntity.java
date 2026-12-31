package dev.symo.actualgenerators.storage;

import com.google.common.math.LongMath;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.EnergyMeter;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SidedEnergyWrapper;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.FluxVaultMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Subject;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenCustomHashMap;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * A room of Flux Racks as one battery. Every crystal in it is worth ten of itself, and the more of
 * them stand together the more each is worth: the whole doubles with every 200 crystals, which is
 * every 50 full racks, so it grows exponentially with the crystals in it.
 *
 * <p>The charge is the controller's while the vault stands, and never more than its crystals have
 * room for, since a charge beyond that would be free storage:
 * <ul>
 * <li>what a crystal held when the vault took it in goes over to the vault, and no hand and no window
 * takes a crystal out that the charge still needs ({@link #spare}, {@link #hasRoomWithout});</li>
 * <li>a rack that is taken down is filled first, each crystal with what it holds on its own
 * ({@link #fill}), and what the crystals left in the vault have no room for is lost;</li>
 * <li>a vault whose shell is opened fills its crystals the same way and keeps the rest in the
 * controller: closed again it has all of it back. It still knows its box, and a rack that leaves it takes
 * its share as it would from one that stands;</li>
 * <li>a controller that is taken down fills the crystals, and the rest is gone with it.</li>
 * </ul>
 * It loses nothing to time; the Surge Bank stays the battery that leaks.
 *
 * <p>Cost: a look at the inside, at most 343 positions, after a change to the box or to a rack,
 * beside the walk over the box that comes before it; nothing a tick.
 */
public class FluxVaultBlockEntity extends StoreBlockEntity {
    private static final String KEY_CRYSTALS = "Crystals";
    private static final String KEY_OPENED = "Opened";

    /** How many crystals of each kind are inside, in the order of {@link ModItems#fluxCrystals}; null while the super constructor runs. */
    private int[] crystals = new int[ModItems.fluxCrystals().size()];

    /** The box it stood in last, while it is open; null once it stands, and from the first block a resize takes down. */
    private @Nullable Structure opened;

    private final IEnergyStorage door = SidedEnergyWrapper.unthrottled(energy, IoMode.BOTH);

    /** What went in less what left, a count a tick: the figure its window shows. */
    @NotSaved("a reading of the last tick: counted again from the first FE after a load")
    private final EnergyMeter passed = new EnergyMeter();
    private long countedEnergy;
    @NotSaved("true only while charge goes between the vault and its own crystals, or is lost with them")
    private boolean takingOver;
    @NotSaved("counted with the crystals at every look at the box, and a load looks at it")
    private int racks;

    public FluxVaultBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUX_VAULT.get(), pos, state, () -> 1L,
                () -> ServerConfig.valueOr(ServerConfig.VAULT_MAX_SIZE, 9));
    }

    @Override
    public Block shellCasing() {
        return ModBlocks.PRESSURE_CASING.get();
    }

    @Override
    protected List<Block> interiorBlocks() {
        return List.of(ModBlocks.FLUX_RACK.get());
    }

    @Override
    protected HatchKind keeps() {
        return HatchKind.ENERGY;
    }

    // ------------------------------------------------------------------ the crystals

    /** How many crystals of one kind are inside. */
    public int crystals(int kind) {
        return crystals[kind];
    }

    public int crystalCount() {
        int all = 0;
        for (int count : crystals) {
            all += count;
        }
        return all;
    }

    /** Cells of the racks inside with no crystal in them. */
    public int freeCells() {
        return Math.max(0, racks * FluxRackBlockEntity.CELLS - crystalCount());
    }

    // The window puts crystals in and takes them out by the stack. What is in the racks at that moment
    // counts and not the last look at them, for two players may have the window open. Each of the three
    // is one pass over the inside, at most 343 positions, and a rack changes once however many of its
    // cells do. The charge goes the way it goes by hand: a crystal brings what it holds, and one taken
    // out leaves with what the vault had no room for, mostly nothing. How many may leave is asked first.

    /**
     * Puts crystals into the free cells, as many as there are, a rack after the other.
     *
     * @param from  the stacks to take them out of, in their order; what is no crystal is passed over
     * @param touch whether the one who asks may put a crystal into the rack there by hand
     * @return how many went in
     */
    public int putCrystals(List<ItemStack> from, int most, Predicate<BlockPos> touch) {
        Handful crystals = new Handful(from, most);
        for (BlockPos pos : inside()) {
            if (crystals.isEmpty()) {
                break;
            }
            FluxRackBlockEntity rack = rackAt(pos);
            if (rack != null && rack.hasRoom() && touch.test(pos.immutable())) {
                rack.fill(crystals);
            }
        }
        return crystals.given;
    }

    /** The crystals of some stacks, handed over one by one and no more than so many. */
    private static final class Handful implements Supplier<ItemStack> {
        private final Iterator<ItemStack> stacks;
        private final int most;
        private ItemStack stack = ItemStack.EMPTY;
        private int given;

        Handful(List<ItemStack> from, int most) {
            stacks = from.stream().filter(stack -> FluxCrystalItem.rung(stack) > 0).iterator();
            this.most = most;
        }

        boolean isEmpty() {
            while (stack.isEmpty() && stacks.hasNext()) {
                stack = stacks.next();
            }
            return stack.isEmpty() || given >= most;
        }

        @Override
        public ItemStack get() {
            if (isEmpty()) {
                return ItemStack.EMPTY;
            }
            given++;
            return stack.split(1);
        }
    }

    /** The crystals of one kind that are all the same, charge included: the most of them there are in the racks that may be touched. */
    public ItemStack mostAlike(int kind, Predicate<BlockPos> touch) {
        var alike = new Object2IntLinkedOpenCustomHashMap<ItemStack>(ItemStackLinkedSet.TYPE_AND_TAG);
        for (BlockPos pos : inside()) {
            FluxRackBlockEntity rack = rackAt(pos);
            Boolean may = null;
            for (int cell = 0; rack != null && cell < FluxRackBlockEntity.CELLS && may != Boolean.FALSE; cell++) {
                ItemStack crystal = rack.crystal(cell);
                if (FluxCrystalItem.rung(crystal) == kind + 1) {
                    may = may == null ? touch.test(pos.immutable()) : may;
                    if (may) {
                        alike.addTo(crystal, 1);
                    }
                }
            }
        }
        ItemStack most = ItemStack.EMPTY;
        int count = 0;
        for (var same : alike.object2IntEntrySet()) {
            if (same.getIntValue() > count) {
                most = same.getKey();
                count = same.getIntValue();
            }
        }
        return most.copyWithCount(count);
    }

    /**
     * Takes up to {@code most} crystals that are the same as {@code one} out of the racks and hands over how many
     * came; false where none did. Every claim is asked before the first comes out, and what came out is handed
     * over whatever a neighbour of the rack does as it hears of it: another mod that throws in between takes no
     * crystal with it. Gate {@code StoreCrystalTests.aModThatThrowsAtARackTakesNoCrystal}.
     */
    public boolean takeCrystals(ItemStack one, int most, Predicate<BlockPos> touch, IntConsumer to) {
        List<FluxRackBlockEntity> from = new ArrayList<>();
        int there = 0;
        for (BlockPos pos : inside()) {
            if (there >= most) {
                break;
            }
            FluxRackBlockEntity rack = rackAt(pos);
            if (rack != null && rack.count(one) > 0 && touch.test(pos.immutable())) {
                from.add(rack);
                there += rack.count(one);
            }
        }
        int taken = 0;
        try {
            for (FluxRackBlockEntity rack : from) {
                int now = rack.isRemoved() ? 0 : Math.min(rack.count(one), most - taken);
                taken += now;
                rack.take(one, now);
            }
        } finally {
            if (taken > 0) {
                to.accept(taken);
                crystalsMoved();
            }
        }
        return taken > 0;
    }

    /**
     * A player has moved crystals: the buffer has the size of those that are in it now and not of the last
     * look's, or FE that came in before the next one would be cut there. That one finds nothing fewer after this,
     * so what a rack that has gone since the last had room for is lost here. Racks whose chunk is not there have not gone:
     * then it is left to the look.
     */
    void crystalsMoved() {
        if (isFormed() && !isBeingFilled() && level instanceof ServerLevel server
                && isThere(server, structure().min(), structure().max()) && countAgain()) {
            takingOver = true;
            energy.consume(energy.stored() - energy.capacity());
            takingOver = false;
        }
    }

    /**
     * How many crystals of a kind may leave, up to {@code most}: so many that those left still have room for
     * the charge. What is in the racks at that moment counts, for the last look may be a click old.
     */
    public int spare(int kind, int most) {
        int[] inside = new int[crystals.length];
        countInto(inside);
        return spare(inside, energy.stored(), kind, most);
    }

    /** The same for any vault: its window says so before the click. */
    public static int spare(int[] crystals, long stored, int kind, int most) {
        int[] left = crystals.clone();
        int may = 0;
        int mayNot = Math.min(most, crystals[kind]) + 1;
        while (mayNot - may > 1) {
            int out = (may + mayNot) / 2;
            left[kind] = crystals[kind] - out;
            if (capacityOf(left) >= stored) {
                may = out;
            } else {
                mayNot = out;
            }
        }
        // Nothing at all: a vault may hold more than its crystals have room for from the start.
        return may;
    }

    /** Whether the charge has room once {@code out} has left a rack and {@code in}, or nothing, is in its place. */
    boolean hasRoomWithout(ItemStack out, ItemStack in) {
        int[] inside = new int[crystals.length];
        countInto(inside);
        // The crystals of an open vault hold a part of it themselves, and the one that leaves has its own along.
        long onCrystals = isFormed() ? 0 : chargeInside() - FluxCrystalItem.energyOf(out) + FluxCrystalItem.energyOf(in);
        if (FluxCrystalItem.rung(out) > 0) {
            inside[FluxCrystalItem.rung(out) - 1]--;
        }
        if (FluxCrystalItem.rung(in) > 0) {
            inside[FluxCrystalItem.rung(in) - 1]++;
        }
        return capacityOf(inside) - onCrystals >= energy.stored();
    }

    /** Counts the crystals in the racks inside, a kind at a time; says how many racks there are. */
    private int countInto(int[] found) {
        int standing = 0;
        for (BlockPos pos : itsRoom()) {
            FluxRackBlockEntity rack = rackAt(pos);
            if (rack == null) {
                continue;
            }
            standing++;
            for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                int content = FluxCrystalItem.rung(rack.crystal(cell));
                if (content > 0) {
                    found[content - 1]++;
                }
            }
        }
        return standing;
    }

    /** Every spot inside, of an open vault too: there but for those another vault stands round, whose racks are that one's. */
    private Iterable<BlockPos> itsRoom() {
        if (isFormed() || opened == null || !(level instanceof ServerLevel server)) {
            return inside(structure());
        }
        List<Structure> others = new ArrayList<>();
        for (MultiblockControllerBlockEntity controller : loadedControllers(server)) {
            if (controller instanceof FluxVaultBlockEntity vault && vault.isFormed() && meet(vault.structure(), opened)) {
                others.add(vault.structure());
            }
        }
        if (others.isEmpty()) {
            return inside(opened);
        }
        List<BlockPos> its = new ArrayList<>();
        for (BlockPos pos : inside(opened)) {
            if (others.stream().noneMatch(box -> box.contains(pos))) {
                its.add(pos.immutable());
            }
        }
        return its;
    }

    private static boolean meet(Structure one, Structure other) {
        return BoundingBox.fromCorners(one.min(), one.max()).intersects(BoundingBox.fromCorners(other.min(), other.max()));
    }

    /** It stands: the racks in it are no longer those of an open vault that remembers them. */
    @Override
    protected void onStructureChanged() {
        super.onStructureChanged();
        if (isFormed() && level instanceof ServerLevel server) {
            for (MultiblockControllerBlockEntity controller : loadedControllers(server)) {
                if (controller instanceof FluxVaultBlockEntity vault && vault.opened != null && meet(vault.opened, structure())) {
                    vault.requestRevalidation();
                }
            }
        }
    }

    /** FE on the crystals in the racks inside: next to nothing while it stands. */
    private long chargeInside() {
        long charge = 0;
        for (BlockPos pos : itsRoom()) {
            FluxRackBlockEntity rack = rackAt(pos);
            charge = LongMath.saturatedAdd(charge, rack == null ? 0 : rack.charge());
        }
        return charge;
    }

    /** The vault that stands round a rack, else the open one the rack is still in, or null. */
    static @Nullable FluxVaultBlockEntity around(@Nullable Level level, BlockPos rack) {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        if (standingAround(level, rack) instanceof FluxVaultBlockEntity vault) {
            return vault;
        }
        for (MultiblockControllerBlockEntity controller : loadedControllers(server)) {
            if (controller instanceof FluxVaultBlockEntity vault && vault.opened != null
                    && vault.opened.contains(rack) && !Structure.onSurface(vault.opened.min(), vault.opened.max(), rack)) {
                return vault;
            }
        }
        return null;
    }

    /**
     * Gives the crystals of one of its racks what they hold on their own, as far as the charge goes: the
     * rack is being taken down. Should it stay after all, the next look has the charge back.
     */
    void fill(FluxRackBlockEntity rack) {
        takingOver = true;
        rack.fillFrom(energy);
        takingOver = false;
        requestRevalidation();
    }

    /** The shell is open or the controller goes: the crystals leave with what they hold on their own. */
    @Override
    protected void onStructureLeaving(ServerLevel level) {
        super.onStructureLeaving(level);
        fillRacks();
        opened = structure();
    }

    /** An open vault goes: a crystal put into it since it was opened leaves full as well. */
    @Override
    public void onRemovedFromWorld(Level level, BlockPos pos) {
        if (!isFormed()) {
            fillRacks();
        }
        super.onRemovedFromWorld(level, pos);
    }

    private void fillRacks() {
        takingOver = true;
        for (BlockPos pos : itsRoom()) {
            FluxRackBlockEntity rack = energy.stored() > 0 ? rackAt(pos) : null;
            if (rack != null) {
                rack.fillFrom(energy);
            }
        }
        takingOver = false;
    }

    private @Nullable FluxRackBlockEntity rackAt(BlockPos pos) {
        return level instanceof ServerLevel server ? LiveChunks.entityAt(server, pos, FluxRackBlockEntity.class) : null;
    }

    /** How often what the crystals are worth on their own the vault holds, because they stand together. */
    public double together() {
        return together(crystalCount());
    }

    /** The same for a number of crystals: twice with every {@code crystalsPerDoubling} of them. */
    public static double together(int crystals) {
        return Math.pow(2, crystals / (double) ServerConfig.valueOr(ServerConfig.VAULT_CRYSTALS_PER_DOUBLING, 200));
    }

    /** FE one crystal is worth in a vault, before the others beside it are counted. */
    public static double crystalWorth(FluxCrystalItem crystal) {
        return (double) crystal.capacity() * ServerConfig.valueOr(ServerConfig.VAULT_CRYSTAL_FACTOR, 10);
    }

    /** FE a vault holds with this many crystals of each kind in it. */
    public static long capacityOf(int[] crystals) {
        double alone = 0;
        int all = 0;
        for (int kind = 0; kind < crystals.length; kind++) {
            FluxCrystalItem crystal = ModItems.fluxCrystals().get(kind).get();
            alone += (double) crystals[kind] * crystalWorth(crystal);
            all += crystals[kind];
        }
        double whole = alone * together(all);
        return whole >= Long.MAX_VALUE ? Long.MAX_VALUE : Math.max(1L, Math.round(whole));
    }

    /** The racks set the buffer and nothing limits what goes through it; an energy hatch lends a vault nothing. */
    @Override
    protected void applyUpgrades() {
        long capacity = crystals == null ? 1L : capacityOf(crystals);
        energy.setLimits(capacity, Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    /**
     * Counts the crystals again, takes over what they hold, and loses what they have no room for when there
     * are fewer than the last time it stood. Only then: a vault that was made to hold more by an older
     * version, or by a config that has changed since, keeps it until somebody takes crystals out. One that
     * does not stand remembers its crystals and its box, so that a rack taken out meanwhile is missed.
     */
    @Override
    protected void onStructureValidated(ServerLevel level) {
        super.onStructureValidated(level);
        if (!isFormed()) {
            racks = 0;
            if (isBetweenSizes()) {
                // The racks are in the player's bag and are laid again: they are counted when it stands.
                opened = null;
            }
            if (opened != null && isThere(level, opened.min(), opened.max()) && countAgain()) {
                takingOver = true;
                energy.consume(Math.max(0, energy.stored() - Math.max(0, energy.capacity() - chargeInside())));
                takingOver = false;
            }
            return;
        }
        opened = null;
        if (isBeingFilled()) {
            // The rest of its racks is on the way: counted now, the charge would be cut to the first few.
            return;
        }
        boolean fewer = countAgain();
        takingOver = true;
        for (BlockPos pos : inside()) {
            FluxRackBlockEntity rack = rackAt(pos);
            if (rack != null) {
                rack.emptyInto(energy);
            }
        }
        if (fewer) {
            energy.consume(energy.stored() - energy.capacity());
        }
        takingOver = false;
    }

    /** Counts what is inside again; whether that is room for less than the last time. */
    private boolean countAgain() {
        int[] found = new int[crystals.length];
        int standing = countInto(found);
        racks = isFormed() ? standing : 0;
        if (java.util.Arrays.equals(found, crystals)) {
            return false;
        }
        boolean fewer = capacityOf(found) < capacityOf(crystals);
        crystals = found;
        applyUpgrades();
        setChanged();
        return fewer;
    }

    // ------------------------------------------------------------------ doors

    @Override
    public @Nullable IEnergyStorage hatchEnergy() {
        return door;
    }

    @Override
    public @Nullable IEnergyStorage energyForSide(@Nullable Direction side) {
        return isDoor(side) ? door : null;
    }

    /** What went in on the last whole tick, less what left. */
    public long flow() {
        return level == null ? 0 : passed.at(level.getGameTime(), shownTick());
    }

    /** The same: a vault does no work, so the chassis' figure would be nought for good. */
    @Override
    public int displayedEnergyRate() {
        return (int) Math.clamp(flow(), Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    @Override
    protected void bufferChanged() {
        long stored = energy.stored();
        long moved = stored - countedEnergy;
        countedEnergy = stored;
        // A load sets the charge before the block has a level: that is no FE passing.
        if (level != null && !level.isClientSide && !takingOver) {
            passed.add(level.getGameTime(), moved);
            Ledger ledger = counting().open(this);
            if (ledger != null) {
                ledger.book(moved > 0 ? Subject.ENERGY_IN : Subject.ENERGY_OUT).add(Math.abs(moved));
                ledger.holds(stored);
            }
        }
    }

    @Override
    public TransferKind counts() {
        return TransferKind.ENERGY;
    }

    @Override
    public long held() {
        return energy.stored();
    }

    // ------------------------------------------------------------------ window, item, save

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new FluxVaultMenu(containerId, playerInventory, this);
    }

    /** A controller has no charge on its item any more; one that was taken down before 2026-12-28 still brings what it has. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        long held = input.getOrDefault(ModDataComponents.ENERGY.get(), 0L);
        if (held > 0) {
            // First: what the item brought is no FE passing.
            countedEnergy = held;
            energy.bring(held);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(KEY_ENERGY);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putIntArray(KEY_CRYSTALS, crystals);
        if (opened != null) {
            tag.putLongArray(KEY_OPENED, new long[] {opened.min().asLong(), opened.max().asLong()});
        }
    }

    /** The crystals first: they are what the buffer's size comes from. */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        int[] saved = tag.getIntArray(KEY_CRYSTALS);
        crystals = java.util.Arrays.copyOf(saved, ModItems.fluxCrystals().size());
        long[] box = tag.getLongArray(KEY_OPENED);
        opened = box.length == 2 ? stillHere(new Structure(BlockPos.of(box[0]), BlockPos.of(box[1]), List.of(), List.of())) : null;
        if (opened != null && !allowed(opened)) {
            // A damaged save: what is inside is walked at a click on a rack.
            opened = null;
        }
        super.loadAdditional(tag, registries);
        countedEnergy = energy.stored();
    }
}
