package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.AddOnBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.stats.CountedBlock;
import dev.symo.actualgenerators.stats.Counting;
import dev.symo.actualgenerators.stats.Ledger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What the three stores share: the Stratum Tank, the Flux Vault and the Depot.
 *
 * <p>A cube of three, five, seven or nine. The floor and the crown are casing, and that is where
 * the hatches go; the four walls between them are Flux Glass or the same casing, mixed as the
 * player likes. The controller stands where every controller does, in
 * the middle of the front of the lowest course, which is the floor's front edge. At half their height the
 * walls may be one closed band of Storage Rings ({@link StorageRing}), which makes it hold many times as much;
 * with a gap in the band, or none of it, the store stands all the same.
 *
 * <p>A store makes nothing and pays for nothing, so it takes no upgrade and never works. Its
 * doors are its hatches and the front of the controller itself, both ways: the one controller
 * that has a door of its own (every other one's faces move nothing).
 */
public abstract class StoreBlockEntity extends MultiblockControllerBlockEntity implements MenuProvider, CountedBlock {
    public static final int SMALLEST = 3;
    /** As long as any config lets a side be. */
    public static final int LONGEST = 15;
    static final int LONGEST_INSIDE = (LONGEST - 2) * (LONGEST - 2) * (LONGEST - 2);
    /** The blocks inside one of nine, whose size factor is the config's whole one. */
    protected static final int WHOLE_SHARE = 7 * 7 * 7;
    private static final String KEY_RING = "Ring";
    private static final String KEY_ADD_ONS = "AddOnsAtWork";
    /** The most of a kind a Void Add-on can be told to leave. */
    public static final long MOST_KEPT = 1_000_000_000_000_000L;
    private static final int STEP = 2;
    /** A factor below this is none: it is where a window writes 1.02. */
    private static final double LEAST_FACTOR = 1.015;

    private final IntSupplier longest;
    @NotSaved("statistics are never saved")
    private final Counting<Ledger> counting = Counting.ofBlock();
    /** The weakest grade of a closed band, null for a band with a gap or none; of an open box the one it had last. */
    private @Nullable StorageRing ring;
    @NotSaved("counted at every look at the box, and a load looks at it")
    private int rings;
    @NotSaved("counted at every look at the box, and a load looks at it")
    private int weakest;
    /** Of each kind of add-on the one that counts, and where it is. Saved: until the whole box is there nobody looks for them. */
    private final Map<StoreAddOn, BlockPos> addOns = new EnumMap<>(StoreAddOn.class);
    /** How many more of a kind are in the walls and do nothing. */
    @NotSaved("counted at every look at the box, and a load looks at it")
    private final int[] spare = new int[StoreAddOn.values().length];
    /** The Void Add-on that counts. Null until the box was looked at: then nothing is destroyed. */
    @NotSaved("found at every look at the box, and a load looks at it")
    private @Nullable StoreAddOnBlockEntity voids;
    /** Where the stores are that have an add-on of a plate this one shares with them, and whose chunk was away. */
    @NotSaved("found at every look at the box, and a load looks at it")
    private final List<BlockPos> waitsFor = new ArrayList<>();
    @NotSaved("true only while somebody puts something in by hand")
    private boolean byHand;

    protected StoreBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier capacity, IntSupplier longest) {
        super(type, pos, state, capacity);
        this.longest = longest;
    }

    // ------------------------------------------------------------------ the shape

    @Override
    public final Extent[] sliders() {
        return new Extent[]{Extent.WIDTH};
    }

    @Override
    public final int sizeStep(Extent extent) {
        return STEP;
    }

    @Override
    public final int minSize(Extent extent) {
        return SMALLEST;
    }

    /** Odd, whatever the config says: the controller stands in the middle of its wall. */
    @Override
    protected final int longestSize(Extent extent) {
        int most = longest.getAsInt();
        return most % STEP == 0 ? most - 1 : most;
    }

    @Override
    public Component sizeName(int width, int height, int depth) {
        return super.sizeName(width, width, width);
    }

    @Override
    public Component previewLabel(int width, int height, int depth) {
        return super.previewLabel(width, width, width);
    }

    /** A cube, whatever height and depth it is asked with: its one slider is the width. */
    @Override
    public final BlockPos[] bounds(int width, int height, int depth) {
        return super.bounds(width, width, width);
    }

    /** Every size there is stands in one place: tried the largest first. */
    @Override
    protected final Stream<BlockPos[]> locate(ServerLevel level) {
        return IntStream.iterate(maxSize(Extent.WIDTH), size -> size >= SMALLEST, size -> size - STEP)
                .mapToObj(size -> bounds(size, size, size));
    }

    @Override
    public final Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        if (pos.getY() == min.getY() || pos.getY() == max.getY()) {
            return Requirement.SHELL;
        }
        return Structure.onSurface(min, max, pos) ? Requirement.SPECIAL : Requirement.INTERIOR;
    }

    /** The walls: what the hologram shows and what Build takes first. */
    @Override
    public final @Nullable Block specialCasing() {
        return ModBlocks.FLUX_GLASS.get();
    }

    @Override
    public final boolean specialAccepts(BlockPos min, BlockPos max, BlockPos pos, BlockState state) {
        return state.is(ModBlocks.FLUX_GLASS.get()) || isCasing(state) || pos.getY() == bandHeight(min, max) && StorageRing.of(state) != null;
    }

    /** What its floor, its crown and its walls are laid with once there is no Flux Glass, the one Build takes first in front. */
    protected List<Block> casings() {
        return List.of(shellCasing());
    }

    @Override
    public final boolean isCasing(BlockState state) {
        return casings().contains(state.getBlock());
    }

    /** Flux Glass first, and the casing once the glass has run out. */
    @Override
    public final List<Block> layable(BlockPos min, BlockPos max, BlockPos pos) {
        return switch (requirementAt(min, max, pos)) {
            case SPECIAL -> Stream.concat(Stream.of(ModBlocks.FLUX_GLASS.get()), casings().stream()).toList();
            case SHELL -> casings();
            case INTERIOR, FREE -> super.layable(min, max, pos);
        };
    }

    /** Air, or what this store keeps inside. */
    @Override
    public final boolean interiorAccepts(BlockPos pos, BlockState state) {
        return state.isAir() || interiorPart(state);
    }

    // ------------------------------------------------------------------ the ring round the walls

    /** The one course the band goes round: the middle one, which in the smallest store is the only one. */
    private static int bandHeight(BlockPos min, BlockPos max) {
        return min.getY() + (max.getX() - min.getX()) / 2;
    }

    /** Whether a ring may stand here in a store from {@code min} to {@code max}. */
    public static boolean isInBand(BlockPos min, BlockPos max, BlockPos pos) {
        return pos.getY() == bandHeight(min, max) && Structure.onSurface(min, max, pos);
    }

    /** Blocks in a whole band of a store so wide. */
    public static int bandLength(int width) {
        return 4 * (width - 1);
    }

    @Override
    public final Band band(BlockPos min, BlockPos max) {
        Set<BlockPos> places = new LinkedHashSet<>();
        int height = bandHeight(min, max);
        for (BlockPos pos : BlockPos.betweenClosed(min.atY(height), max.atY(height))) {
            if (isInBand(min, max, pos)) {
                places.add(pos.immutable());
            }
        }
        return new Band(places, ModBlocks.storageRingsBestFirst(), isFormed() && ring != null ? ModBlocks.STORAGE_RINGS.get(ring).get() : null);
    }

    /** Counts the band of what stands: at most 32 blocks, or 56 where a config allows a side of 15. Whether it is another one than before. */
    private boolean readTheBand(ServerLevel level, Structure box) {
        int[] grades = new int[StorageRing.values().length];
        Set<BlockPos> places = band(box.min(), box.max()).places();
        int all = 0;
        StorageRing worst = null;
        for (BlockPos pos : places) {
            StorageRing one = StorageRing.of(level.getBlockState(pos));
            if (one != null) {
                all++;
                grades[one.ordinal()]++;
                worst = worst == null || one.ordinal() < worst.ordinal() ? one : worst;
            }
        }
        rings = all;
        weakest = worst == null ? 0 : grades[worst.ordinal()];
        StorageRing now = all == places.size() ? worst : null;
        if (now == ring) {
            return false;
        }
        ring = now;
        return true;
    }

    /** The grade the store holds by, or null. */
    public final @Nullable StorageRing ring() {
        return ring;
    }

    /** How many blocks of its band are rings of any grade. */
    public final int rings() {
        return rings;
    }

    /** How many of them are of the weakest grade there is among them. */
    public final int weakestRings() {
        return weakest;
    }

    /** How many times as much it holds for its ring. */
    protected final double ringFactor() {
        return StorageRing.factorOf(ring);
    }

    // ------------------------------------------------------------------ add-ons

    /** Whether an add-on of this kind works in it. */
    public final boolean has(StoreAddOn kind) {
        return isFormed() && addOns.containsKey(kind);
    }

    /** Where the one that counts is, or null for none. */
    public final @Nullable BlockPos placeOf(StoreAddOn kind) {
        return isFormed() ? addOns.get(kind) : null;
    }

    /** How many more of this kind are in its floor and its crown, and do nothing. */
    public final int spare(StoreAddOn kind) {
        return spare[kind.ordinal()];
    }

    /** The Void Add-on that counts, or null: there is none, or it is not there to be asked. */
    public final @Nullable StoreAddOnBlockEntity voidAddOn() {
        return voids != null && !voids.isRemoved() && worldPosition.equals(voids.lastStore()) && has(StoreAddOn.VOID) ? voids : null;
    }

    /** What is destroyed of what comes in now; null while a hand puts it in, which loses nothing. */
    protected final @Nullable Surplus surplus() {
        StoreAddOnBlockEntity by = byHand ? null : voidAddOn();
        return by == null ? null : new Surplus(by, by.keep(this));
    }

    /** Whatever goes in meanwhile is put in by hand: what has no room stays in that hand, whatever add-on there is. */
    @Override
    public final void byHand(Runnable moves) {
        boolean before = byHand;
        byHand = true;
        try {
            moves.run();
        } finally {
            byHand = before;
        }
    }

    /** How many of each kind a Void Add-on leaves until somebody sets a number. */
    public abstract long startsToKeep();

    /**
     * Finds out which of the add-ons in its floor and crown count: of each kind one, the one from before where it is still
     * there, and none that works for another store in the same plate. Whether any of it is another than before.
     */
    private boolean readTheAddOns(ServerLevel level, Structure box) {
        Map<StoreAddOn, StoreAddOnBlockEntity> now = new EnumMap<>(StoreAddOn.class);
        Arrays.fill(spare, 0);
        waitsFor.clear();
        for (BlockPos pos : box.addOns()) {
            StoreAddOnBlockEntity one = LiveChunks.entityAt(level, pos, StoreAddOnBlockEntity.class);
            if (one == null) {
                continue;
            }
            StoreBlockEntity other = one.store();
            if (other != null && other != this || isAwayWith(one.lastStore(), pos)) {
                spare[one.kind().ordinal()]++;
                if (other == null) {
                    waitsFor.add(one.lastStore());
                }
                continue;
            }
            StoreAddOnBlockEntity counted = now.get(one.kind());
            if (counted == null || pos.equals(addOns.get(one.kind()))) {
                now.put(one.kind(), one);
            }
            if (counted != null) {
                spare[one.kind().ordinal()]++;
            }
        }
        voids = now.get(StoreAddOn.VOID);
        Map<StoreAddOn, BlockPos> before = new EnumMap<>(addOns);
        addOns.clear();
        now.forEach((kind, one) -> {
            one.worksFor(worldPosition);
            addOns.put(kind, one.getBlockPos());
        });
        return !addOns.equals(before);
    }

    @Override
    protected final boolean leftAHatchTo(ChunkPos chunk) {
        return super.leftAHatchTo(chunk) || waitsFor.stream().anyMatch(at -> chunk.equals(new ChunkPos(at)));
    }

    // ------------------------------------------------------------------ bigger is denser

    /**
     * How often what each part inside holds on its own it holds because they stand together: a store of nine the
     * config's whole factor, a smaller one its share of it as a power, so each step up is a larger one.
     *
     * @param share what part of a full store of nine is inside; one larger than that gets no more
     */
    public static double sizeFactor(double share) {
        return Math.pow(ServerConfig.valueOr(ServerConfig.STORE_LARGEST_SIZE_FACTOR, 20.0), Math.min(1, share));
    }

    /** The same for so many blocks inside. What would read as {@code 1.01} in a window is nothing yet. */
    public static double together(int inside) {
        double factor = sizeFactor(inside / (double) WHOLE_SHARE);
        return factor < LEAST_FACTOR ? 1 : factor;
    }

    /** What something that holds this much on its own holds with that factor, in whole ones, and never more than {@code most}. */
    public static long dense(double alone, double factor, long most) {
        double whole = alone * factor;
        return whole >= most ? most : Math.round(whole);
    }

    /** What a store would hold of one thing: the thing, how much in short, and the same as a whole sentence. */
    public record Room(ItemStack of, Component shortly, Component wholly) {
    }

    /** What one with so many blocks inside holds full with that ring: one entry for each thing it can be filled with. */
    public abstract List<Room> roomFor(int inside, @Nullable StorageRing ring);

    // ------------------------------------------------------------------ doors

    /** The one kind of thing it keeps. */
    protected abstract HatchKind keeps();

    @Override
    public final boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return kind == keeps() || kind == HatchKind.REDSTONE;
    }

    /** Whether it has a use for an add-on of this kind. */
    public boolean acceptsAddOn(StoreAddOn kind) {
        return false;
    }

    @Override
    public final boolean acceptsAddOn(AddOnBlock addOn) {
        return addOn instanceof StoreAddOnBlock ofAStore && acceptsAddOn(ofAStore.kind());
    }

    /** Whether something outside reaches the store through this side of the controller: its front, while it stands. */
    protected final boolean isDoor(@Nullable Direction side) {
        return isFormed() && (side == null || side == facing(getBlockState()));
    }

    /** The front is a door only while the store stands: whoever found it shut, or holds it open, asks again. */
    @Override
    protected void onStructureChanged() {
        super.onStructureChanged();
        if (level == null) {
            return;
        }
        level.invalidateCapabilities(worldPosition);
        Structure box = structure();
        if (box != null) {
            // They were let go of as hatches with slots of their own; from here on they are the store's doors.
            box.hatches().forEach(level::invalidateCapabilities);
        }
    }

    /** The band and the add-ons count from here on, and what still lies in a hatch goes in with the rest. */
    @Override
    protected void onStructureValidated(ServerLevel level) {
        super.onStructureValidated(level);
        Structure box = structure();
        if (box != null && readTheAddOns(level, box) | readTheBand(level, box)) {
            applyUpgrades();
            setChanged();
            syncToClients();
        }
        for (BlockPos pos : box == null ? List.<BlockPos>of() : box.hatches()) {
            HatchBlockEntity hatch = LiveChunks.entityAt(level, pos, HatchBlockEntity.class);
            if (hatch != null) {
                hatch.handOver();
            }
        }
    }

    // ------------------------------------------------------------------ statistics

    /** What went through its doors and its window, and nothing else: a Crate that is broken did not move. */
    @Override
    public final Counting<Ledger> counting() {
        return counting;
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        counting.unloaded(this);
    }

    // ------------------------------------------------------------------ no work

    @Override
    public final boolean worksThingsOff() {
        return false;
    }

    @Override
    public final boolean acceptsUpgrade(UpgradeType type) {
        return false;
    }

    @Override
    protected final int baseEnergyPerTick() {
        return 0;
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        return stop(isFormed() ? Halt.NONE : Halt.NOT_FORMED);
    }

    /** Nothing of its own to do: it only holds what passes. */
    @Override
    public final boolean hasWork() {
        return false;
    }

    /** With its box whole; without one there is no block of it to shine ({@link #shines}). */
    @Override
    public final boolean isAlwaysLit() {
        return true;
    }

    @Override
    protected final boolean stopsOnAFullBuffer() {
        return false;
    }

    /** The ring first: the size of a buffer comes from it. */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        ring = StorageRing.named(tag.getString(KEY_RING));
        addOns.clear();
        CompoundTag atWork = tag.getCompound(KEY_ADD_ONS);
        for (StoreAddOn kind : StoreAddOn.values()) {
            if (atWork.contains(kind.getSerializedName(), Tag.TAG_LONG)) {
                addOns.put(kind, BlockPos.of(atWork.getLong(kind.getSerializedName())));
            }
        }
        super.loadAdditional(tag, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (ring != null) {
            tag.putString(KEY_RING, ring.getSerializedName());
        }
        if (!addOns.isEmpty()) {
            CompoundTag atWork = new CompoundTag();
            addOns.forEach((kind, at) -> atWork.putLong(kind.getSerializedName(), at.asLong()));
            tag.put(KEY_ADD_ONS, atWork);
        }
    }

    /** Every spot inside the walls of what stands; none while nothing does. */
    protected final Iterable<BlockPos> inside() {
        return inside(structure());
    }

    /** The same of any box. */
    protected static Iterable<BlockPos> inside(@Nullable Structure box) {
        return box == null ? List.of() : BlockPos.betweenClosed(box.min().offset(1, 1, 1), box.max().offset(-1, -1, -1));
    }
}
