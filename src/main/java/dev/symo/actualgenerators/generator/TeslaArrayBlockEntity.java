package dev.symo.actualgenerators.generator;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.SidedEnergyWrapper;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModSounds;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Wardenclyffe: a coil the size of a building, harvesting the charge gradient between the ground
 * and the ionosphere.
 *
 * <p>What a player builds is a hexagon of {@link ModBlocks#POLYMER_DECKING Polymer Decking} with
 * this controller in its near wall, and standing on it the rods {@link TeslaShape} lays out: one
 * in the middle that grows with the size slider, and from size two six more round it, every one
 * of them {@link ModBlocks#TESLA_COIL Tesla Coil} wound round a copper core and ringed with
 * {@link ModBlocks#CAPACITANCE_CAGE Capacitance Cage} at the top. Nothing may stand over a rod, or
 * that whole rod is worth nothing. The gradient is always there, so the array works at night and
 * in any weather; it is stronger in rain, and twenty
 * times over in a thunderstorm.
 *
 * <p>Three things therefore set the rating, and every one of them is something the player built
 * or chose: how much coil there is, whether it sees the sky, and what the sky is doing. There are no
 * upgrades and no tier — the size is the grade, the way the box is for the furnace and the plate
 * is for the tap, and the buffer and the hatch rate follow the coil count. Only the winding is
 * paid for, not the core, so a wider rod earns its circumference rather than its area.
 *
 * <p>It can also make its own weather. Cloud seeding costs a tankful of water and a lump of FE
 * out of the buffer, and then leaves the array on a long cooldown, so a storm is a thing a player
 * spends on rather than a switch they leave on. The seeding button fires it by hand; the mode
 * beside it can fire it whenever it is ready, or on a redstone signal.
 *
 * <p>That storm stands over THIS FIELD and nowhere else: the array keeps its own cell, a couple
 * of chunks wider than the field, and the world's weather is never touched. Nobody else's base
 * gets rained on by somebody's power plant, which is the only reason a twenty-minute storm every
 * forty minutes is a reasonable thing to build at all. What anyone sees of it is drawn by
 * {@link dev.symo.actualgenerators.client.TeslaStormRenderer} inside that radius, off one long
 * on this block entity — no weather packet, no entity, nothing sent.
 */
public class TeslaArrayBlockEntity extends MultiblockControllerBlockEntity implements MenuProvider {
    private static final String KEY_NEXT_SEED = "NextSeed";
    private static final String KEY_SEED_MODE = "SeedMode";
    private static final String KEY_STORM = "StormUntil";
    private static final String KEY_LAST_SIGNAL = "LastSignal";
    /** The larger the array, the deeper it sounds. */
    public static final float SMALLEST_PITCH = 1.25F;
    public static final float LARGEST_PITCH = 0.79F;

    /** How the seeding fires without a click, if at all. */
    public enum SeedMode {
        /** Only the button. */
        OFF,
        /** As soon as the water, the FE and the cooldown allow. */
        WHEN_READY,
        /** On a rising redstone signal at the controller or a control hatch. */
        WITH_SIGNAL;

        public SeedMode next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public SeedMode previous() {
            return values()[(ordinal() + values().length - 1) % values().length];
        }
    }

    /** Energy hatches hand this out: the buffer, one way. */
    private final IEnergyStorage hatchEnergy = SidedEnergyWrapper.unthrottled(energy, IoMode.OUTPUT);

    /** Coil blocks in rods whose cages can see the sky, as of the last look. */
    @NotSaved("looked at again on the first tick after a load (nextSkyAt)")
    private int coilsWithSky;
    /** Game time the next seeding is allowed. */
    private long nextSeedAt;
    private SeedMode seedMode = SeedMode.OFF;
    /**
     * The signal on the last tick, for the edge that seeds with a signal. Saved: a lever held on
     * through a reload read as a new edge and seeded again (2026-12-13).
     */
    private boolean lastSignal;
    /** Game time the sky over the cages is next looked at. */
    @NotSaved("a load looks at the sky at once")
    private long nextSkyAt;
    /** Game time this field's own seeded storm blows out. Rides the update tag: the client draws it. */
    private long stormUntil;

    public TeslaArrayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TESLA_ARRAY.get(),
                pos,
                state,
                () -> ServerConfig.valueOr(ServerConfig.TESLA_CAPACITY, 400_000L));
    }

    // ------------------------------------------------------------------ the shape

    /** One slider, and one only: the size. Every edge of the shape follows from it. */
    @Override
    public Extent[] sliders() {
        return new Extent[]{Extent.WIDTH};
    }

    @Override
    public int sliderMin(Extent extent) {
        return TeslaShape.MIN_SIZE;
    }

    @Override
    public int sliderMax(Extent extent) {
        return TeslaShape.MAX_SIZE;
    }

    @Override
    public int sizeStep(Extent extent) {
        return 1;
    }

    /** In blocks, these two: {@link #reach()} is measured in them and the slider is not. */
    @Override
    public int minSize(Extent extent) {
        TeslaShape.Layout smallest = TeslaShape.layout(TeslaShape.MIN_SIZE);
        return extent == Extent.HEIGHT ? smallest.height() : smallest.across();
    }

    @Override
    protected int longestSize(Extent extent) {
        TeslaShape.Layout biggest = TeslaShape.layout(TeslaShape.MAX_SIZE);
        return extent == Extent.HEIGHT ? biggest.height() : biggest.across();
    }

    /** The size that stands, or the one the slider is set to while nothing does. */
    public int size() {
        Structure box = structure();
        if (box == null) {
            return previewSize(Extent.WIDTH);
        }
        int found = TeslaShape.sizeAcross(Math.max(box.sizeX(), box.sizeZ()));
        return found == 0 ? previewSize(Extent.WIDTH) : found;
    }

    private TeslaShape.Layout layout() {
        return TeslaShape.layout(size());
    }

    /** The one slider reads the size that stands, not a width in blocks. */
    @Override
    public int standingSize(Extent extent) {
        return extent == Extent.WIDTH ? size() : previewSize(extent);
    }

    @Override
    public Component sizeName(int width, int height, int depth) {
        return Component.translatable("gui.actualgenerators.tesla.size", Numbers.sent(width));
    }

    /** A formed structure sets the slider to its own size, not to its width in blocks. */
    @Override
    protected void rememberSize(Structure found) {
        int size = TeslaShape.sizeAcross(Math.max(found.sizeX(), found.sizeZ()));
        if (size > 0) {
            setPreviewSize(Extent.WIDTH, size);
        }
    }

    /** The floor is the array's own plating, wall to wall; hatches and the controller stand in it. */
    @Override
    public Block shellCasing() {
        return ModBlocks.POLYMER_DECKING.get();
    }

    @Override
    public @Nullable Block specialCasing() {
        return ModBlocks.TESLA_COIL.get();
    }

    /** Coil round the outside of a rod, copper up the middle, cages round the top. */
    @Override
    public @Nullable Block specialCasing(BlockPos min, BlockPos max, BlockPos pos) {
        return switch (partAt(min, max, pos)) {
            case COIL -> ModBlocks.TESLA_COIL.get();
            case CORE -> Blocks.COPPER_BLOCK;
            case CAGE -> ModBlocks.CAPACITANCE_CAGE.get();
            default -> null;
        };
    }

    /** A rod's core takes copper at any stage of its weathering, waxed or not, so age cannot unform it. */
    @Override
    public boolean specialAccepts(BlockPos min, BlockPos max, BlockPos pos, BlockState state) {
        if (partAt(min, max, pos) == TeslaShape.Part.CORE) {
            return state.is(ModTags.Blocks.TESLA_CORE);
        }
        return super.specialAccepts(min, max, pos, state);
    }

    /** The floor is shell, every block of a rod is special, and everything else is nobody's business. */
    @Override
    public Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        return switch (partAt(min, max, pos)) {
            case NONE -> Requirement.FREE;
            case DECK -> Requirement.SHELL;
            default -> Requirement.SPECIAL;
        };
    }

    /**
     * What the shape wants at a world position inside the bounding box.
     *
     * <p>The size comes from the box itself — every stop of the slider is a different width — and
     * the middle of the floor from its corners, so this needs nothing but the two corners it is
     * handed, which is what the preview and the finder both have.
     */
    private TeslaShape.Part partAt(BlockPos min, BlockPos max, BlockPos pos) {
        int size = TeslaShape.sizeAcross(max.getX() - min.getX() + 1);
        if (size == 0) {
            return TeslaShape.Part.NONE;
        }
        Direction facing = facing(getBlockState());
        int dx = pos.getX() - (min.getX() + max.getX()) / 2;
        int dz = pos.getZ() - (min.getZ() + max.getZ()) / 2;
        return TeslaShape.layout(size).partAt(TeslaShape.localX(dx, dz, facing), pos.getY() - min.getY(),
                TeslaShape.localZ(dx, dz, facing));
    }

    /** Where a structure of this size stands on this controller: the hexagon reaching away behind it. */
    @Override
    public BlockPos[] bounds(int width, int height, int depth) {
        TeslaShape.Layout layout = TeslaShape.layout(width);
        BlockPos centre = floorCentre(layout);
        Direction facing = facing(getBlockState());
        int radius = layout.radius();
        return corners(centre.offset(TeslaShape.rotate(-radius, -radius, facing)),
                centre.offset(TeslaShape.rotate(radius, radius, facing)).above(layout.height() - 1));
    }

    /** The middle of the floor: straight back from the controller, which stands on a flat wall. */
    private BlockPos floorCentre(TeslaShape.Layout layout) {
        return worldPosition.relative(facing(getBlockState()).getOpposite(), layout.apothem());
    }

    /**
     * Which sizes could stand here, biggest first.
     *
     * <p>Biggest first because the hexagons are nested: the floor of a small array is part of the
     * floor of a big one. And every size whose floor is there, for the same reason: a size 1 on a
     * deck laid for a size 2 is a size 1. Only the floor is looked at; {@code find} checks everything.
     */
    @Override
    protected Stream<BlockPos[]> locate(ServerLevel level) {
        return IntStream.iterate(TeslaShape.MAX_SIZE, size -> size >= TeslaShape.MIN_SIZE, size -> size - 1)
                .filter(size -> floorStands(level, size)).mapToObj(size -> bounds(size, 0, 0));
    }

    private boolean floorStands(ServerLevel level, int size) {
        BlockPos[] box = bounds(size, 0, 0);
        if (!isThere(level, box[0], box[1])) {
            return false;
        }
        TeslaShape.Layout layout = TeslaShape.layout(size);
        Direction facing = facing(getBlockState());
        BlockPos centre = floorCentre(layout);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (long cell : layout.floorCells()) {
            cursor.set(centre).move(TeslaShape.rotate(TeslaShape.keyX(cell), TeslaShape.keyZ(cell), facing));
            if (cursor.equals(worldPosition)) {
                continue;
            }
            BlockState state = level.getBlockState(cursor);
            if (!state.is(ModBlocks.POLYMER_DECKING.get()) && !(state.getBlock() instanceof HatchBlock)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public Component previewLabel(int width, int height, int depth) {
        TeslaShape.Layout layout = TeslaShape.layout(width);
        return Component.translatable("gui.actualgenerators.tesla.preview.label",
                Numbers.sent(width), Numbers.sent(layout.wide()), Numbers.sent(layout.height()));
    }

    /** Coil blocks in the structure that stands: what the array is paid for. */
    public int coils() {
        return structure() == null ? 0 : layout().coils();
    }

    /** Of those, the ones in a rod whose cages can see the sky, as of the last look. */
    public int coilsWithSky() {
        return coilsWithSky;
    }

    /** Rods in the structure that stands: the middle one, and the six round it from size two. */
    public int rods() {
        return structure() == null ? 0 : layout().rods().size();
    }

    /**
     * The middle of the top of one rod, in world space: where a bolt lands.
     *
     * <p>Client side, off the structure that rides the update tag. One rod rather than a list of
     * them, because a bolt is up six ticks in forty-five and this is asked once a frame while it is.
     */
    public Vec3 rodTop(int index) {
        Structure box = structure();
        TeslaShape.Layout layout = layout();
        List<TeslaShape.Rod> rods = layout.rods();
        if (box == null || rods.isEmpty()) {
            return Vec3.atCenterOf(worldPosition);
        }
        TeslaShape.Rod rod = rods.get(Math.floorMod(index, rods.size()));
        BlockPos at = floorCentre(layout).offset(TeslaShape.rotate(rod.x(), rod.z(), facing(getBlockState())));
        return new Vec3(at.getX() + 0.5, box.min().getY() + rod.top() + 1, at.getZ() + 0.5);
    }

    // ------------------------------------------------------------------ doors

    @Override
    public @Nullable IEnergyStorage hatchEnergy() {
        return hatchEnergy;
    }

    /** FE out, water in. */
    @Override
    public boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return switch (kind) {
            case ENERGY -> direction == HatchDirection.OUTPUT;
            case FLUID -> direction == HatchDirection.INPUT;
            case REDSTONE -> true;
            case ITEM -> false;
        };
    }

    /** Every coil block is a share of the rating, and the buffer and hatch rate follow them. */
    @Override
    public int maxBatch() {
        return Math.max(1, coils());
    }

    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        // The field is the upgrade.
        return false;
    }

    // ------------------------------------------------------------------ work

    @Override
    public boolean usesWarmupRamp() {
        return true;
    }

    @Override
    protected int baseEnergyPerTick() {
        return ratedEnergyPerTick();
    }

    /**
     * FE/t the field is worth at full warmth: the configured rate for every tower that can see
     * the sky, scaled by the weather over them.
     *
     * <p>Height buys nothing. It used to be most of the rating, which meant an array was only worth
     * building on a mountain or on a pillar of scaffolding, and neither is a design. What is left
     * is what the player actually built and what the sky is doing.
     */
    public int ratedEnergyPerTick() {
        if (!isFormed() || coilsWithSky <= 0) {
            return 0;
        }
        int perCoil = ServerConfig.valueOr(ServerConfig.TESLA_FE_PER_COIL, 1_000);
        double value = perCoil * (double) coilsWithSky * weatherFactor();
        return (int) Math.min(Integer.MAX_VALUE, Math.round(value));
    }

    /** FE/t it is actually making: the rating, scaled by however warm it has got. */
    public int generatedEnergyPerTick() {
        return warmed(ratedEnergyPerTick());
    }

    /**
     * What the sky over the field is worth: clear as it comes, more in rain, most in a storm.
     *
     * <p>This field's own seeded cell counts as a thunderstorm, and so does a natural one over
     * the whole world — a player who happens to get the weather for free is welcome to it.
     *
     * <p>The world's own flags, not {@link net.minecraft.world.level.Level#isThundering()}, which
     * is the interpolated level a client draws and climbs over about a hundred ticks. A player who
     * has just spent sixty-four buckets and ten million FE on a seeding should be paid for it on
     * the tick the storm lands, and everything else here reads the flags too.
     *
     * <p>The world's weather counts only under a sky that has weather: the Nether's and the End's
     * level data is the overworld's, so a storm over the overworld paid an array in the Nether
     * twenty times its rating.
     */
    public double weatherFactor() {
        if (level == null) {
            return 1.0;
        }
        return weatherFactor(hasLocalStorm(), level.dimensionType().hasSkyLight(),
                level.getLevelData().isThundering(), level.getLevelData().isRaining());
    }

    /**
     * Whether a thunderstorm of the world's own is over the field. The game turns its two flags on and off each by its own clock:
     * thunder without rain is a clear sky, and the game itself calls only the two together a storm.
     */
    public boolean hasNaturalStorm() {
        return level != null && level.dimensionType().hasSkyLight() && level.getLevelData().isThundering() && level.getLevelData().isRaining();
    }

    /** {@link #weatherFactor()} from what it reads, for the test that walks every dimension. */
    public static double weatherFactor(boolean ownStorm, boolean skyHasWeather, boolean thundering, boolean raining) {
        if (ownStorm || skyHasWeather && thundering && raining) {
            return ServerConfig.valueOr(ServerConfig.TESLA_STORM_PERMILLE, 20_000) / 1000.0;
        }
        if (skyHasWeather && raining) {
            return ServerConfig.valueOr(ServerConfig.TESLA_RAIN_PERMILLE, 2_000) / 1000.0;
        }
        return 1.0;
    }

    /** How well the field is placed, for a reporting hatch: how much of it sees the sky, and the weather. */
    @Override
    public int efficiencyPermille() {
        int coils = coils();
        if (coils <= 0) {
            return 0;
        }
        double share = coilsWithSky / (double) coils;
        return (int) Math.round(1000 * share * Math.min(1.0, weatherFactor()));
    }

    @Override
    protected void onStructureValidated(ServerLevel level) {
        readSky(level);
    }

    /**
     * Counts the coil in every rod whose top can see the sky.
     *
     * <p>One look per rod — seven at the most — rather than one per cage, and what is over it is
     * read from the heightmap, so this is a handful of lookups however tall the world is and
     * snow or grass on a cage is not a roof. A roofed rod is worth nothing at all.
     */
    private void readSky(ServerLevel level) {
        if (structure() == null) {
            coilsWithSky = 0;
            return;
        }
        TeslaShape.Layout layout = layout();
        Direction facing = facing(getBlockState());
        BlockPos centre = floorCentre(layout);
        int clear = 0;
        for (TeslaShape.Rod rod : layout.rods()) {
            BlockPos top = centre.offset(TeslaShape.rotate(rod.x(), rod.z(), facing)).above(rod.top());
            if (skyClear(level, top)) {
                clear += rod.coils();
            }
        }
        coilsWithSky = clear;
    }

    /** Whether nothing but air and weather stands over this rod's top. */
    private static boolean skyClear(ServerLevel level, BlockPos top) {
        int ceiling = level.getHeight(Heightmap.Types.MOTION_BLOCKING, top.getX(), top.getZ());
        for (int y = top.getY() + 1; y < ceiling; y++) {
            BlockState state = level.getBlockState(new BlockPos(top.getX(), y, top.getZ()));
            if (!state.isAir() && !state.canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public WorkSound workSound() {
        return WorkSound.of(ModSounds.TESLA_WORK, 0.8F)
                .at((size() - 1) / (double) (TeslaShape.MAX_SIZE - 1), SMALLEST_PITCH, LARGEST_PITCH);
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isFormed()) {
            return stop(Halt.NOT_FORMED);
        }
        // On game time, not on ticks of work: an idle array backs off, and the sky still moves.
        if (level.getGameTime() >= nextSkyAt) {
            nextSkyAt = level.getGameTime() + Math.max(1, ServerConfig.valueOr(ServerConfig.TESLA_SKY_INTERVAL, 40));
            readSky(level);
        }
        if (energy.isFull()) {
            return stop(whyFull());
        }
        int want = generatedEnergyPerTick();
        if (want <= 0) {
            return stop(Halt.NO_SKY);
        }
        return make(want) > 0 || stop(whyFull());
    }

    /** The seeding runs whatever the machine's redstone mode says about generating. */
    @Override
    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        super.serverTick(level, pos, state);
        if (isBeingSet()) {
            // On its way from off to a signal the button passes "when ready", and a seeding is a full tank.
            return;
        }
        boolean signal = isPowered();
        if (seedMode == SeedMode.WHEN_READY || (seedMode == SeedMode.WITH_SIGNAL && signal && !lastSignal)) {
            seed(level);
        }
        if (lastSignal != signal) {
            lastSignal = signal;
            setChanged();
        }
    }

    // ------------------------------------------------------------------ cloud seeding

    public SeedMode seedMode() {
        return seedMode;
    }

    @Override
    protected void onCard(CardContents card) {
        super.onCard(card);
        card.setting(CardPart.WORK, "seeding", () -> seedMode.name(), name -> {
            for (SeedMode mode : SeedMode.values()) {
                if (mode.name().equals(name)) {
                    setSeedMode(mode);
                }
            }
        });
    }

    public void setSeedMode(SeedMode mode) {
        seedMode = mode;
        wake();
        setChanged();
    }

    /** Millibuckets of water one seeding spends. */
    public static int seedWater() {
        return ServerConfig.valueOr(ServerConfig.TESLA_SEED_WATER, 64_000);
    }

    /** FE one seeding spends out of the buffer. */
    public static long seedEnergy() {
        return ServerConfig.valueOr(ServerConfig.TESLA_SEED_ENERGY, 1_000_000L);
    }

    /** The smallest array that may seed a storm at all. */
    public static int seedSize() {
        return ServerConfig.valueOr(ServerConfig.TESLA_SEED_SIZE, 3);
    }

    /** Ticks until the next seeding is allowed; zero when it is. */
    public long seedCooldownLeft() {
        return level == null ? 0 : Math.max(0, nextSeedAt - level.getGameTime());
    }

    /** Whether everything a seeding needs is there right now. */
    public boolean canSeed() {
        Level level = this.level;
        return level != null
                && isFormed()
                && size() >= seedSize()
                && !hasNaturalStorm()
                && !hasLocalStorm()
                && seedCooldownLeft() <= 0
                && waterHeld() >= seedWater()
                && energy.hasEnergy(seedEnergy());
    }

    /**
     * Spends the water and the FE and puts a storm over this field, then holds the array off until
     * the cooldown runs out.
     *
     * <p>Over THIS FIELD: the world's weather is left alone. A storm the size of a world every
     * twenty minutes is not something a player wants out of a neighbour's power plant, and the
     * array is paid for the sky over its own cages anyway.
     */
    public boolean seed(ServerLevel level) {
        if (!canSeed()) {
            return false;
        }
        inputTanks().drain(new FluidStack(Fluids.WATER, seedWater()), IFluidHandler.FluidAction.EXECUTE);
        // A purchase, not a rate: not counted into the FE/t the window shows (MachineBlockEntity.spend).
        energy.consume(seedEnergy());
        nextSeedAt = level.getGameTime() + ServerConfig.valueOr(ServerConfig.TESLA_SEED_COOLDOWN, 48_000);
        stormUntil = level.getGameTime() + ServerConfig.valueOr(ServerConfig.TESLA_STORM_TICKS, 24_000);
        wake();
        syncToClients();
        return true;
    }

    /** Whether this field's own storm is up. */
    public boolean hasLocalStorm() {
        return stormTicksLeft() > 0;
    }

    /** Whether a storm that an array made stands over this place. Asks the arrays that are loaded, not the chunks. */
    public static boolean stormAt(ServerLevel level, Vec3 at) {
        for (MultiblockControllerBlockEntity controller : loadedControllers(level)) {
            if (controller instanceof TeslaArrayBlockEntity array && array.hasLocalStorm()) {
                Structure field = array.structure();
                double radius = array.stormRadius();
                if (field != null && AABB.encapsulatingFullBlocks(field.min(), field.max()).getCenter()
                        .distanceToSqr(at.x, (field.min().getY() + field.max().getY() + 1) / 2.0, at.z) <= radius * radius) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Ticks left on this field's own storm; zero when there is none. */
    public long stormTicksLeft() {
        return level == null ? 0 : Math.max(0, stormUntil - level.getGameTime());
    }

    /**
     * How far the seeded cell reaches from the middle of the field, in blocks: the field itself
     * plus the configured margin. The client draws exactly this circle, so what a player sees is
     * what the array is paid for.
     */
    public double stormRadius() {
        Structure field = structure();
        if (field == null) {
            return 0;
        }
        double half = Math.max(field.max().getX() - field.min().getX(),
                field.max().getZ() - field.min().getZ()) / 2.0 + 1;
        return half + 16.0 * ServerConfig.valueOr(ServerConfig.TESLA_STORM_RADIUS_CHUNKS, 2);
    }

    /** Millibuckets of water in the fluid input hatches, which is where a seeding draws from. */
    public int waterHeld() {
        return inputTanks().amountOf(Fluids.WATER);
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new TeslaArrayMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    /**
     * The seeding cooldown rides on the controller's item (its loot table copies this off the
     * block entity): broken and placed back, the array seeds no sooner. Before, a rebuild after
     * every storm kept the array in one. Gate
     * {@code TeslaArrayTests.aControllerBrokenAndPlacedBackSeedsNoSooner}.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (seedCooldownLeft() > 0) {
            components.set(ModDataComponents.NEXT_SEED.get(), nextSeedAt);
        }
    }

    /**
     * Placed from an item that carries a cooldown, the array waits it out; never longer than one
     * whole cooldown from now, since a game time from another world (a younger one) means nothing
     * here.
     */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Long carried = input.get(ModDataComponents.NEXT_SEED.get());
        if (carried != null) {
            nextSeedAt = carried;
            holdTimesToNow();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        holdTimesToNow();
    }

    /** No time it was saved with is farther away than its whole wait, on either side: the clock may have been set back since, or be another world's. */
    private void holdTimesToNow() {
        if (level != null) {
            nextSeedAt = Math.clamp(nextSeedAt, 0, level.getGameTime() + ServerConfig.valueOr(ServerConfig.TESLA_SEED_COOLDOWN, 48_000));
            stormUntil = Math.clamp(stormUntil, 0, level.getGameTime() + ServerConfig.valueOr(ServerConfig.TESLA_STORM_TICKS, 24_000));
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(KEY_NEXT_SEED);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong(KEY_NEXT_SEED, nextSeedAt);
        tag.putLong(KEY_STORM, stormUntil);
        tag.putString(KEY_SEED_MODE, seedMode.name());
        tag.putBoolean(KEY_LAST_SIGNAL, lastSignal);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        nextSeedAt = tag.getLong(KEY_NEXT_SEED);
        stormUntil = tag.getLong(KEY_STORM);
        holdTimesToNow();
        lastSignal = tag.getBoolean(KEY_LAST_SIGNAL);
        if (tag.contains(KEY_SEED_MODE)) {
            try {
                seedMode = SeedMode.valueOf(tag.getString(KEY_SEED_MODE));
            } catch (IllegalArgumentException ignored) {
                seedMode = SeedMode.OFF;
            }
        }
    }
}
