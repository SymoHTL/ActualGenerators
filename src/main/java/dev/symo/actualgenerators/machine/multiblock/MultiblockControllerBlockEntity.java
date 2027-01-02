package dev.symo.actualgenerators.machine.multiblock;

import com.google.common.math.LongMath;
import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.AreaWatch;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.ClientBlocks;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.SoundPlace;
import dev.symo.actualgenerators.machine.WorkLights;
import dev.symo.actualgenerators.menu.InventoryNews;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.recipe.Shortfall;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModSounds;
import dev.symo.actualgenerators.storage.KeepsContents;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;

/**
 * A machine that is the controller of a structure of casings: a hollow box, unless the machine
 * says it is another shape ({@link #requirementAt}, {@link #locate}, {@link #bounds}).
 *
 * <p>The box is what a player builds: a cuboid shell of {@link MultiblockCasingBlock casing} and
 * {@link HatchBlock hatches} with this block set into the front wall facing out, and nothing but
 * air inside — or whatever else the machine says it accepts. Each of the three
 * extents has its own smallest and largest size ({@link #minSize}, {@link #maxSize}), and the
 * interior volume is the machine's grade: a bigger box does more per operation, which is what
 * tiers do for the single-block machines.
 *
 * <p>The structure is never polled. It is checked when the controller loads, when a casing,
 * hatch or controller is placed or broken within its reach, when something changes in a
 * standing box or at the place that kept one from standing ({@link AreaWatch}), and when a chunk
 * its box reaches into loads; each of those sets a flag that the next tick spends on one walk
 * over the box, and a shell that nobody touches costs nothing at all. A look that found a chunk
 * of the box not there is made up for: every {@link #TICKS_PER_LOOK_OWED} ticks until it is.
 *
 * <p>The controller's own faces move nothing: items, energy and redstone go through the hatches,
 * and the shell blocks wear the {@code formed} state while the box stands.
 */
public abstract class MultiblockControllerBlockEntity extends MachineBlockEntity implements AreaWatch.Watcher {
    private static final String KEY_STRUCTURE = "Structure";
    private static final String KEY_PREVIEW = "Preview";
    private static final String KEY_HALF_DOWN = "HalfDown";

    /** The three sizes of a box, as the player sees them from the front. */
    public enum Extent {
        WIDTH, HEIGHT, DEPTH
    }

    /**
     * Every loaded controller, per level, so a casing that changes can ask the handful of
     * controllers that could care rather than the other way round. Server thread only.
     */
    private static final Map<ServerLevel, Map<BlockPos, MultiblockControllerBlockEntity>> LOADED = new HashMap<>();
    /** The client's controllers, registered on load like the pads are. */
    private static final ClientBlocks<MultiblockControllerBlockEntity> CLIENT = new ClientBlocks<>();

    /** How much further than the structure's own reach a player may stand and still be building. */
    private static final int BUILD_REACH = 16;

    /**
     * A build in progress: whose it is, what is left to lay, and the box it is laying.
     *
     * <p>The player themself rather than their id: a player who logs out or dies is no longer
     * alive, which is the check, and a gametest's player is never in the server's list to be
     * looked up in.
     */
    private record Build(ServerPlayer player, @Nullable Structure old, List<BlockPos> down, List<BlockPos> left,
                         List<BlockPos> inside, Round round, BlockPos min, BlockPos max, InventoryNews news, List<ItemEntity> onTheGround) {
        private Build(ServerPlayer player, @Nullable Structure old, List<BlockPos> down, Plan up,
                      BlockPos min, BlockPos max, List<ItemEntity> onTheGround) {
            this(player, old, down, up.wanted(), up.inside(), up.round(), min, max, new InventoryNews(player), onTheGround);
        }

        private boolean isDone() {
            return left.isEmpty() && inside.isEmpty();
        }

        /** What this build, or one before it, threw down for want of room in the bag and still lies there, or null. */
        private @Nullable ItemEntity lying(Predicate<ItemStack> which) {
            onTheGround.removeIf(item -> !item.isAlive());
            return onTheGround.stream().filter(item -> which.test(item.getItem())).findFirst().orElse(null);
        }

        /** One of them out of the bag, else off the ground. */
        private void take(Predicate<ItemStack> which) {
            ItemEntity lies = news.take(which, 1).isEmpty() ? lying(which) : null;
            if (lies != null) {
                ItemStack rest = lies.getItem().copyWithCount(lies.getItem().getCount() - 1);
                if (rest.isEmpty()) {
                    lies.discard();
                } else {
                    lies.setItem(rest);
                }
                news.pickedUp(1);
            }
        }
    }

    /**
     * No build runs any more, and its player hears once what it all came to in their inventory. However it ended, the
     * controller looks at what stands now: a resize that only adds lays every block outside of what it watches, and
     * a box that stood while it was being filled has not counted what is inside.
     */
    private void endBuild() {
        if (building != null) {
            building.news().tell();
            building = null;
            revalidate = true;
        }
    }

    /**
     * What a build of a box has to lay, how many spots something foreign stands in, the free
     * spots inside that {@link #interiorPart} blocks the player carries may go into, and what goes round its band.
     */
    private record Plan(List<BlockPos> wanted, int inTheWay, List<BlockPos> inside, Round round) {
    }

    /** A rebuild: what comes down, what goes up, and the box it makes. */
    private record Rebuild(Structure old, List<BlockPos> down, Plan up, BlockPos min, BlockPos max) {
    }

    @NotSaved("said again by the tick that says the reason, which is not saved either")
    private Shortfall shortfall = Shortfall.NOTHING_FITS;
    /** What the last plan the window asked for found: blocks down, blocks up, spots in the way. */
    @NotSaved("the popover's last plan: worked out again when the window asks")
    private int planDown;
    @NotSaved("the popover's last plan: worked out again when the window asks")
    private int planUp;
    @NotSaved("the popover's last plan: worked out again when the window asks")
    private int planBlocked;

    /**
     * A press that walks the box (Build, Rebuild, the rebuild plan) spends one of
     * {@link #WALKS_AT_ONCE}, and they come back one every {@link #TICKS_PER_WALK}. A press with
     * none left waits, the last one of each player kept (a plan never displaces a build), and is
     * answered on the tick one comes back, whoever pressed first before the others: a client
     * sending the button every tick costs a walk every quarter second, never one a packet. At the
     * biggest Tesla Array a walk is tens of thousands of positions (review, 2026-12-12).
     */
    public static final int WALKS_AT_ONCE = 8;
    /** How far from the controller what a build threw down is looked for, in blocks: it lands a step away from it. */
    private static final int LIES_WITHIN = 4;
    public static final int TICKS_PER_WALK = 5;
    @NotSaved("the press budget: a load starts it full")
    private int walksLeft = WALKS_AT_ONCE;
    @NotSaved("the press budget: a load starts it full")
    private long walksCountedAt;
    /** One press a player, in the order they came. */
    @NotSaved("presses of players who are here now, answered within seconds")
    private final Map<UUID, Waiting> waiting = new LinkedHashMap<>();

    private enum Walk { BUILD, REBUILD, PLAN }

    private record Waiting(Walk walk, ServerPlayer player) {
    }

    private @Nullable Structure structure;
    /** The hatches with a face served every tick ({@link dev.symo.actualgenerators.machine.PerTickDoors}); not saved. */
    @NotSaved("found again by the next auto-I/O pass")
    private final List<BlockPos> everyTickHatches = new ArrayList<>();
    @NotSaved("set by onLoad: a load always looks at the structure again")
    private boolean revalidate;
    /** The last look ran into a chunk that was not there, and one that only stayed in memory comes back without a word. */
    @NotSaved("found out again by the look every load starts")
    private boolean lookOwed;
    private static final int TICKS_PER_LOOK_OWED = 20;
    /** A place that kept a box from standing: the next block there may be the one it waits for. */
    private record Lack(BlockPos min, BlockPos max, BlockPos pos) {
    }

    /** One for every box the last look tried. */
    @NotSaved("found again by the look every load starts")
    private final List<Lack> lacking = new ArrayList<>();
    @NotSaved("told what to watch by the look every load starts")
    private final AreaWatch.Watch watch = new AreaWatch.Watch(this);
    /** Never saved: a build that is interrupted is pressed again, and the walk is cheap enough once. */
    private @Nullable Build building;
    /**
     * The box a resize began taking down and has not yet built over: its corners only. While it
     * is here the next press of the tab takes the rest of its walls down before it lays, whoever
     * presses and however the resize stopped (the player left, died, walked off, the claim said
     * no, the server stopped). Without it the old walls left standing were counted "in the way"
     * for good. Gone once a structure stands, or once none of its walls is left.
     */
    private @Nullable Structure halfDown;
    @NotSaved("the last build's count for its answer; a build is not saved either")
    private int blockedByBuild;
    /** Spots something else's protection refused, and the chunks it refused them in. */
    @NotSaved("the last build's count for its answer; a build is not saved either")
    private int refusedByBuild;
    private final LongSet refusedChunks = new LongOpenHashSet();
    /**
     * The size the preview shows, per extent; zero for "the smallest". The controller's, saved
     * with it and synced through its menu, so it sticks through the window closing, the preview
     * being switched off and the structure coming and going.
     */
    private final int[] preview = new int[Extent.values().length];
    /** FE the graded energy hatches in the shell lend the buffer. Added up on every validation, never saved. */
    @NotSaved("added up again by the validation every load starts")
    private long hatchEnergyBonus;
    /**
     * The item and fluid hatches of a standing structure by what they do, and the views over
     * them the machine works through: every item comes out of an input hatch's own slots and
     * every product goes into an output hatch's, and the same for tanks. Rebuilt on every
     * validation, empty while nothing stands. The views are made once, so a reference kept to
     * one stays right through a rebuild.
     */
    private final List<HatchBlockEntity> itemInputHatches = new ArrayList<>();
    private final List<HatchBlockEntity> itemOutputHatches = new ArrayList<>();
    private final List<HatchBlockEntity> fluidInputHatches = new ArrayList<>();
    private final List<HatchBlockEntity> fluidOutputHatches = new ArrayList<>();
    /** The hatches in its walls that work for the machine on the other side of a shared wall. */
    @NotSaved("found again by the validation every load starts")
    private final List<HatchBlockEntity> takenHatches = new ArrayList<>();
    /** How many energy hatches stand in the wall: a machine with none says so instead of "no energy". */
    @NotSaved("counted again by the validation every load starts")
    private int energyHatches;
    private final HatchItemView inputItems = new HatchItemView(itemInputHatches);
    private final HatchItemView outputItems = new HatchItemView(itemOutputHatches);
    private final HatchFluidView inputTanks = new HatchFluidView(fluidInputHatches);
    private final HatchFluidView outputTanks = new HatchFluidView(fluidOutputHatches);

    /**
     * The buffer has no transfer rate: its only doors are hatches and they are never throttled
     * ({@link #hatchEnergyRate}). Three settings once claimed to cap a hatch here and capped
     * nothing a player could reach; they were taken out on 2026-12-09.
     */
    protected MultiblockControllerBlockEntity(BlockEntityType<?> type,
                                              BlockPos pos,
                                              BlockState state,
                                              LongSupplier baseCapacity) {
        super(type, pos, state, baseCapacity, () -> Integer.MAX_VALUE,
                SideConfig.of(IoMode.DISABLED, IoMode.DISABLED, IoMode.DISABLED));
    }

    // ------------------------------------------------------------------ subclass contract

    /**
     * The longest a box may be along one extent, outer casing to outer casing: what the machine
     * allows, never under its shortest. A server config whose maximum is set under its minimum
     * would otherwise make a machine nobody can build (a Crude Blast Furnace, and with it steel).
     */
    public final int maxSize(Extent extent) {
        return Math.max(minSize(extent), longestSize(extent));
    }

    /** The longest the machine allows along one extent; {@link #maxSize} holds it to {@link #minSize}. */
    protected abstract int longestSize(Extent extent);

    /** The shortest, never under three: a wall, something inside, a wall. */
    public int minSize(Extent extent) {
        return 3;
    }

    /**
     * The extents a player may set in the preview. Three for a box; the Tesla Array has one
     * slider and one only, because its whole shape follows from a single number.
     */
    public Extent[] sliders() {
        return Extent.values();
    }

    /** How a size steps in the preview: one by default; a shape that has to stay centred steps by two. */
    public int sizeStep(Extent extent) {
        return 1;
    }

    /** The size the preview shows for this extent: what was last set or last stood, else the smallest. */
    public int previewSize(Extent extent) {
        int set = preview[extent.ordinal()];
        return set == 0 ? sliderMin(extent) : Math.clamp(set, sliderMin(extent), sliderMax(extent));
    }

    public void setPreviewSize(Extent extent, int size) {
        preview[extent.ordinal()] = Math.clamp(size, sliderMin(extent), sliderMax(extent));
        setChanged();
    }

    /**
     * The size it is to be built in, as its steppers say it. Only for another controller of the same kind: seven is a wall of one
     * and the largest of another.
     */
    @Override
    protected void onCard(CardContents card) {
        super.onCard(card);
        Extent[] sliders = sliders();
        card.setting(CardPart.WORK, "size." + BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock()).getPath(),
                () -> Arrays.stream(sliders).map(extent -> String.valueOf(preview[extent.ordinal()])).collect(Collectors.joining(",")),
                sizes -> applySizes(sliders, sizes.split(",")));
    }

    private void applySizes(Extent[] sliders, String[] sizes) {
        for (int index = 0; index < Math.min(sliders.length, sizes.length); index++) {
            try {
                int size = Integer.parseInt(sizes[index]);
                setPreviewSize(sliders[index], size);
                if (size == 0) {
                    // Never chosen there, and so the smallest, whatever that is by then.
                    preview[sliders[index].ordinal()] = 0;
                }
            } catch (NumberFormatException notASize) {
                return;
            }
        }
    }

    /**
     * What the preview's steppers count in.
     *
     * <p>For a box that is blocks, and these are its sizes. The Tesla Array's slider counts its
     * five stops instead, because its shape follows from one number and none of its edges is a
     * number a player should be setting; {@link #minSize} and {@link #maxSize} stay in blocks
     * there, because {@link #reach} is measured in them.
     */
    public int sliderMin(Extent extent) {
        return minSize(extent);
    }

    public int sliderMax(Extent extent) {
        return maxSize(extent);
    }

    /** What stands is what the preview shows next: after it comes apart, the steppers read the size it had. */
    protected void rememberSize(Structure found) {
        for (Extent extent : Extent.values()) {
            preview[extent.ordinal()] = sizeOf(found, extent);
        }
    }

    /** How many blocks a box is along an extent, seen from this controller's front. */
    private int sizeOf(Structure box, Extent extent) {
        boolean acrossX = facing(getBlockState()).getAxis() == Direction.Axis.X;
        return switch (extent) {
            case WIDTH -> acrossX ? box.sizeZ() : box.sizeX();
            case HEIGHT -> box.sizeY();
            case DEPTH -> acrossX ? box.sizeX() : box.sizeZ();
        };
    }

    /** The longest edge of any extent: how far a change can be from the controller and still matter. */
    public final int reach() {
        return Math.max(maxSize(Extent.WIDTH), Math.max(maxSize(Extent.HEIGHT), maxSize(Extent.DEPTH)));
    }

    /**
     * Whether a block strictly inside the shell is allowed there. Air, unless the machine says
     * otherwise.
     */
    public boolean interiorAccepts(BlockPos pos, BlockState state) {
        return state.isAir();
    }

    /** What an energy hatch in the shell exposes, or null for a machine with no energy to offer. */
    public abstract @Nullable IEnergyStorage hatchEnergy();

    /**
     * The items a hatch in the shell opens onto, for a store; null for a machine, whose hatches
     * hold what they pass on themselves.
     */
    public @Nullable StoreItems doorItems() {
        return null;
    }

    /** The same for fluids. */
    public @Nullable StoreDoor.Fluids doorFluids() {
        return null;
    }

    /** Every slot of every item input hatch in the shell, as one inventory; empty while nothing stands. */
    public HatchItemView inputItems() {
        return inputItems;
    }

    /** Every slot of every item output hatch, where the products go. */
    public HatchItemView outputItems() {
        return outputItems;
    }

    /** The tanks of every fluid input hatch. */
    public HatchFluidView inputTanks() {
        return inputTanks;
    }

    /** The tanks of every fluid output hatch, where a by-product goes. */
    public HatchFluidView outputTanks() {
        return outputTanks;
    }

    /**
     * Whether a hatch of this kind, going this way, belongs in the shell at all. A machine with
     * nothing to offer refuses it here, and the finder and the hologram treat one as a foreign
     * block: a hatch that attached and did nothing would look like a hatch that was broken.
     * Every controller says which item and fluid doors it works through; by default only an
     * energy output hatch, where there is energy to offer, and a redstone hatch.
     */
    public boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return switch (kind) {
            case ENERGY -> hatchEnergy() != null && direction == HatchDirection.OUTPUT;
            case REDSTONE -> true;
            case ITEM, FLUID -> false;
        };
    }

    /** Whether it works items off, so many at a time; a store keeps what is brought to it. */
    public boolean worksThingsOff() {
        return acceptsHatch(HatchKind.ITEM, HatchDirection.INPUT);
    }

    /** Nothing ramps up before it stands. */
    @Override
    public boolean hasRamp() {
        return isFormed() && super.hasRamp();
    }

    private @Nullable HatchIntake intake;
    private @Nullable RecipeManager intakeRecipes;
    @NotSaved("a cache: the intake is built again for the recipes the level has")
    private int intakeBuiltFor;

    /**
     * Whether a player builds it of its blocks. One that comes as a single item has no Build and no Resize tab and no hologram, no plan
     * in the recipe viewer's calculator, and every hatch it will ever have ({@link ComesWhole}).
     */
    public boolean isBuiltOfBlocks() {
        return true;
    }

    /** Whether the energy hatches in its walls make its buffer larger by what their grade lends. */
    protected boolean takesLentEnergy() {
        return true;
    }

    /**
     * What an item input hatch of this controller pulls of its own accord ({@link HatchIntake}):
     * worked out once, and again only when the recipes are reloaded or {@link #intakeKey()}
     * changes. Pipes, pads and hands put anything in whatever this says.
     */
    public final HatchIntake hatchIntake(ServerLevel level) {
        RecipeManager recipes = level.getRecipeManager();
        int key = intakeKey();
        if (intake == null || intakeRecipes != recipes || intakeBuiltFor != key) {
            intake = buildIntake(level);
            intakeRecipes = recipes;
            intakeBuiltFor = key;
        }
        return intake;
    }

    /**
     * What this controller's item input hatches take: by default anything, which is right only
     * for a controller that takes no item input hatch (gate: {@code HatchIntakeTests.
     * everyControllerWithAnItemInputHatchHasAnIntakeTest}).
     */
    protected HatchIntake buildIntake(ServerLevel level) {
        return HatchIntake.ANYTHING;
    }

    /** What {@link #buildIntake} depends on besides the recipes: a furnace's heat. */
    protected int intakeKey() {
        return 0;
    }

    /** What a position inside a structure's bounding box has to hold. */
    public enum Requirement {
        /** Machine Casing, a hatch, or the controller itself. */
        SHELL,
        /** The machine's own casing, {@link #specialCasing()}. */
        SPECIAL,
        /** Whatever {@link #interiorAccepts} allows. */
        INTERIOR,
        /** Not part of the structure; anything may stand here. */
        FREE
    }

    /**
     * What must stand at {@code pos} in a structure spanning {@code min} to {@code max}: a hollow
     * box of casing round an interior, unless the machine is another shape.
     */
    public Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        return Structure.onSurface(min, max, pos) ? Requirement.SHELL : Requirement.INTERIOR;
    }

    /** The block a {@link Requirement#SPECIAL} position wants; null for a shape that has none. */
    public @Nullable Block specialCasing() {
        return null;
    }

    /**
     * The block a {@link Requirement#SHELL} position is made of, when it is not a hatch or the
     * controller. Machine Casing for every box; the Tesla Array's floor is its own plating.
     */
    public Block shellCasing() {
        return ModBlocks.MACHINE_CASING.get();
    }

    /** Whether a block is casing of this box: {@link #shellCasing()}, and what else does as well. */
    public boolean isCasing(BlockState state) {
        return state.is(shellCasing());
    }

    /**
     * Whether what stands at a {@link Requirement#SPECIAL} position will do.
     *
     * <p>By default the one block {@link #specialCasing(BlockPos, BlockPos, BlockPos)} names, which
     * is also what the hologram shows. A shape whose position takes a whole family of blocks —
     * copper at any stage of its weathering, in the array's rods — widens this instead of pretending
     * the family is one block.
     */
    public boolean specialAccepts(BlockPos min, BlockPos max, BlockPos pos, BlockState state) {
        Block special = specialCasing(min, max, pos);
        return special != null && state.is(special);
    }

    /**
     * The same, for a shape whose special blocks are not all the same one: the Tesla Array's
     * towers are coil all the way up and a cage at the top.
     */
    public @Nullable Block specialCasing(BlockPos min, BlockPos max, BlockPos pos) {
        return specialCasing();
    }

    /**
     * The two corners, {@code [min, max]}, of a structure of the given size standing on this
     * controller, the way the preview draws it and the guide describes it: for a box, the
     * controller in the bottom row of the front wall with the wall centred on it (one more to
     * the right when the width is even), the depth running away behind.
     */
    public BlockPos[] bounds(int width, int height, int depth) {
        Direction facing = facing(getBlockState());
        Direction right = facing.getClockWise();
        BlockPos corner = worldPosition.relative(right.getOpposite(), width / 2);
        BlockPos far = corner.relative(right, width - 1).above(height - 1).relative(facing.getOpposite(), depth - 1);
        return corners(corner, far);
    }

    /** The label the preview hangs over a structure of this size. */
    public Component previewLabel(int width, int height, int depth) {
        return Component.translatable("gui.actualgenerators.multiblock.preview.label",
                Numbers.sides(width, height, depth), Numbers.sent((width - 2) * (height - 2) * (depth - 2)));
    }

    /** {@code [min, max]} of the box with these two opposite corners. */
    protected static BlockPos[] corners(BlockPos a, BlockPos b) {
        return new BlockPos[]{
                new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ())),
                new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()))};
    }

    /** Called after the structure formed, changed shape or came apart. */
    protected void onStructureChanged() {
    }

    /**
     * Called while the structure is known for the last time: the next one has another shape, or there is
     * none, or the controller itself is gone. Not when a chunk unloads. What the machine lent to the
     * blocks inside, or has from them, is settled here.
     */
    protected void onStructureLeaving(ServerLevel level) {
    }

    /**
     * Called after every walk over the box, whether or not its shape changed: what is inside a
     * standing box may have, and this is where a machine reads it.
     */
    protected void onStructureValidated(ServerLevel level) {
    }

    /** How well the machine is doing what it does, in thousandths; what an efficiency hatch reports. */
    public int efficiencyPermille() {
        return 1000;
    }

    /** Every hatch set to pull or push does so, through its faces that are not part of the structure. */
    @Override
    protected void autoIoBeyondFaces(ServerLevel level, int ticks) {
        everyTickHatches.clear();
        if (structure == null) {
            return;
        }
        for (BlockPos pos : structure.hatches()) {
            HatchBlockEntity hatch = ownHatch(level, pos);
            if (hatch != null) {
                hatch.autoTransfer(level, this, ticks);
                if (hatch.servedEveryTick()) {
                    everyTickHatches.add(pos);
                }
            }
        }
    }

    @Override
    protected boolean doorsBeyondFacesEveryTick() {
        return !everyTickHatches.isEmpty();
    }

    /** The hatches whose other side takes or gives a tick's worth a tick get that tick. */
    @Override
    protected void autoIoBeyondFacesEveryTick(ServerLevel level) {
        if (structure == null) {
            everyTickHatches.clear();
            return;
        }
        Iterator<BlockPos> hatches = everyTickHatches.iterator();
        while (hatches.hasNext()) {
            HatchBlockEntity hatch = ownHatch(level, hatches.next());
            if (hatch != null) {
                hatch.everyTick(level, this);
                if (hatch.servedEveryTick()) {
                    continue;
                }
            }
            hatches.remove();
        }
    }

    /**
     * FE/t one hatch may move a tick, in or out: as much as is asked for.
     *
     * <p>Hatches are not throttled. The box is the grade — it already decides what the machine
     * makes, what it holds and how many hatches fit in its walls — and a rate on top of that is a
     * limit the player cannot see and cannot upgrade away.
     */
    public int hatchEnergyRate(boolean push) {
        return Integer.MAX_VALUE;
    }

    /**
     * A Config Card of a machine opened them until 2026-12-29, where no window shows it and none shuts them again: a cable then
     * filled and emptied the buffer without a hatch. A controller of such a world is shut again as it loads.
     */
    @Override
    public boolean hasSides() {
        return false;
    }

    /** A controller's faces move nothing: its door is a hatch. */
    @Override
    public int ownEnergyRate(boolean push) {
        return hatchEnergyRate(push);
    }

    /**
     * A standing structure with a hatch in its walls may be moving power through one. Which kind
     * each hatch is and whether its auto flag is on is the hatch's to say, and asking them all is
     * the pass itself; so a structure whose buffer is tight gets its pass, and a hatch that is
     * switched off returns from it at its first line.
     */
    @Override
    protected boolean movesEnergyItself(boolean push) {
        return structure != null && !structure.hatches().isEmpty();
    }

    // ------------------------------------------------------------------ what stands

    public boolean isFormed() {
        return structure != null;
    }

    public @Nullable Structure structure() {
        return structure;
    }

    /** From the middle of all that stands, not from the one block with the window. */
    @Override
    public SoundPlace soundPlace() {
        return structure == null ? super.soundPlace() : SoundPlace.ofBox(structure.min(), structure.max(), worldPosition);
    }

    /** Blocks inside the shell; zero while nothing is formed. */
    public int interiorVolume() {
        return structure == null ? 0 : structure.interior();
    }

    /**
     * The controller's own neighbours, or any control hatch in the shell. Hatches are never read:
     * a reporting hatch beside the controller would otherwise switch on the thing it reports on.
     */
    @Override
    public boolean readPower() {
        Level level = this.level;
        if (level == null) {
            return false;
        }
        if (signalAround(level, worldPosition) > 0) {
            return true;
        }
        if (structure != null) {
            for (BlockPos pos : structure.redstoneHatches()) {
                HatchBlockEntity hatch = ownHatch(level, pos);
                if (hatch != null && hatch.mode() == HatchSignal.CONTROL
                        && signalAround(level, pos) > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The strongest signal reaching a block from any neighbour that is not a hatch. One whose chunk is not
     * there gives none, and one at the edge of that only what it gives off itself: asking what
     * passes through it would load the chunk behind it.
     */
    static int signalAround(Level level, BlockPos pos) {
        int best = 0;
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.relative(direction);
            if (!LiveChunks.isThere(level, neighbour)) {
                continue;
            }
            BlockState there = level.getBlockState(neighbour);
            if (there.getBlock() instanceof HatchBlock) {
                continue;
            }
            best = Math.max(best, level instanceof ServerLevel server && !LiveChunks.isThereAround(server, neighbour)
                    ? there.getSignal(level, neighbour, direction) : level.getSignal(neighbour, direction));
        }
        return best;
    }

    /** What a reporting hatch in the given mode gives off right now, nought to fifteen. */
    public int report(HatchSignal mode) {
        return switch (mode) {
            case CONTROL -> 0;
            case FORMED -> isFormed() ? 15 : 0;
            case WORKING -> isFormed() && isWorking() ? 15 : 0;
            case ENERGY -> level(energy.stored(), energy.capacity());
            case ITEMS -> {
                // What it works off; a rig, which works nothing off, by what it has brought up.
                HatchItemView slots = worksThingsOff() ? inputItems : outputItems;
                yield level(slots.count(), slots.capacity());
            }
            case EFFICIENCY -> isFormed() ? level(efficiencyPermille(), 1000) : 0;
            case SIZE -> 0;
        };
    }

    /** A comparator's scale: nothing is nought, anything at all is at least one, full is fifteen. */
    protected static int level(long part, long whole) {
        if (whole <= 0 || part <= 0) {
            return 0;
        }
        return Mth.lerpDiscrete((float) Math.min(1.0, part / (double) whole), 0, 15);
    }

    /** Hands every reporting hatch its level; a hatch whose level did not change tells nobody. */
    public void refreshSignals() {
        Level level = this.level;
        if (structure == null || level == null || level.isClientSide) {
            return;
        }
        for (BlockPos pos : structure.redstoneHatches()) {
            HatchBlockEntity hatch = ownHatch(level, pos);
            if (hatch != null) {
                hatch.emit(report(hatch.mode()));
            }
        }
    }

    // ------------------------------------------------------------------ when to look

    /** A resize took blocks of the old box down and nothing stands yet: what was inside may be in the player's bag, to be laid again. */
    protected final boolean isBetweenSizes() {
        return halfDown != null;
    }

    /**
     * A build still puts in what the player carries. The last block of the walls waits for that, so the box stands
     * meanwhile only where somebody else closes it.
     */
    protected final boolean isBeingFilled() {
        return building != null && !building.inside().isEmpty();
    }

    /** Something in reach changed: look again on the next tick, and no sooner than that. */
    public void requestRevalidation() {
        revalidate = true;
        wake();
    }

    /** Whether a look is still to come: the one before met a chunk that is not there, or there has been none. */
    protected final boolean owesALook() {
        return revalidate || lookOwed;
    }

    /** Whether it looks on its next tick; for a test that a change was heard, whatever else is laid nearby. */
    public boolean looksNext() {
        return revalidate;
    }

    /**
     * A block of the standing box is another one now, or the place that kept one from standing holds
     * what belongs there. Shell blocks say so themselves ({@link #shellChanged}); a hatch that
     * gives off another signal is one of them, and costs no look.
     */
    @Override
    public final void noticed(BlockPos pos, @Nullable BlockState state) {
        if (revalidate || state == null || isShell(state)) {
            return;
        }
        if (structure != null && structure.contains(pos) && !pos.equals(worldPosition)
                && requirementAt(structure.min(), structure.max(), pos) != Requirement.FREE) {
            requestRevalidation();
            return;
        }
        for (Lack lack : lacking) {
            if (lack.pos().equals(pos) && takes(lack.min(), lack.max(), pos, requirementAt(lack.min(), lack.max(), pos), state)) {
                requestRevalidation();
                return;
            }
        }
    }

    /** The box that stands and the places that kept another from standing, or nothing. */
    private void watchWhatMatters(ServerLevel level) {
        List<BlockPos> places = new ArrayList<>();
        if (structure != null) {
            places.add(structure.min());
            places.add(structure.max());
        }
        lacking.forEach(lack -> places.add(lack.pos()));
        watch.over(level, BoundingBox.encapsulatingPositions(places).orElse(null));
    }

    /**
     * The box is measured from the controller's front, so a controller of a box that stands, is
     * being built or was left half taken down keeps the front it has; any other is turned, and
     * looks for its box the new way round.
     */
    @Override
    public @Nullable String whyNoTurn() {
        if (building != null) {
            return "message.actualgenerators.wrench.building";
        }
        if (halfDown != null && somethingIsLeftOf(halfDown)) {
            return "message.actualgenerators.wrench.half_down";
        }
        return structure != null ? "message.actualgenerators.wrench.standing" : null;
    }

    /** Whether a block of a box is still where it was; one whose chunk is not there counts as still there. */
    private boolean somethingIsLeftOf(Structure box) {
        if (level == null || level instanceof ServerLevel server && !LiveChunks.isThereBetween(server, box.min(), box.max())) {
            return true;
        }
        List<MultiblockControllerBlockEntity> beside = standingIn(level, box);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (long packed : shapeOf(box.min(), box.max()).positions()) {
            if (aloneIn(box, beside, pos.set(packed), level.getBlockState(pos))) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void turned() {
        super.turned();
        // Turned, so nothing is left of it ({@link #whyNoTurn}), and the next box stands somewhere else.
        halfDown = null;
        requestRevalidation();
    }

    @Override
    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (revalidate || lookOwed && level.getGameTime() % TICKS_PER_LOOK_OWED == 0) {
            revalidate = false;
            validate(level);
            watchWhatMatters(level);
            state = getBlockState();
        }
        if (building != null) {
            buildTick(level);
        }
        if (!waiting.isEmpty()) {
            answerTheWaitingPress(level);
        }
        super.serverTick(level, pos, state);
        refreshSignals();
    }

    // ------------------------------------------------------------------ building it

    /**
     * Lay the structure the preview shows, out of one player's inventory.
     *
     * <p>Eight thousand blocks is what the biggest Tesla Array asks for, and nobody is placing
     * those by hand. The positions come from {@link #requirementAt}, the same function the finder
     * walks, so this can only ever build something that would form; the blocks come from the
     * player and nothing else is spent. What is standing in the way is skipped and counted rather
     * than broken — a controller put down in the wrong place must not eat somebody's base.
     *
     * <p>The list is worked out once, here, rather than by walking the box every tick: at the
     * biggest size that walk is fifty thousand positions and this runs twenty times a second.
     * It is not saved either; a build that is interrupted is simply pressed again, and a press
     * after a resize that stopped part-way goes on with it: the rest of the old walls come down
     * first ({@link #halfDown}), for whoever presses.
     */
    public void startBuild(ServerPlayer player) {
        if (!(level instanceof ServerLevel server) || stoppedByThisPress(player)) {
            return;
        }
        if (isFormed()) {
            // A standing structure is never built over; the Resize tab asks first.
            tell(player, rebuildWanted() ? "message.actualgenerators.build.standing" : "message.actualgenerators.build.nothing");
            return;
        }
        if (refusedOutsideTheWorld(server, player) || refusedPastTheLoaded(server, player) || !mayWalk(server, Walk.BUILD, player)) {
            return;
        }
        BlockPos[] corners = previewBounds();
        // What a resize that stopped part-way left standing of the old box comes down first.
        Rebuild rest = rebuildPlan(server, player);
        Plan plan = rest != null ? rest.up()
                : plan(server, player, corners[0], corners[1], Set.of(), roundFor(player, corners[0], corners[1], Map.of(), Set.of()));
        List<BlockPos> down = rest != null ? rest.down() : new ArrayList<>();
        building = plan.wanted().isEmpty() && down.isEmpty() ? null
                : new Build(player, rest == null ? null : rest.old(), down, plan, corners[0], corners[1], thrownDownFor(server, player));
        countAnew(plan);
        // A press always answers, or a player who pressed it is left guessing.
        if (building != null && !down.isEmpty()) {
            tellTheResize(player, down, plan);
        } else if (building != null) {
            tell(player, Counted.key("message.actualgenerators.build.started", plan.wanted().size()),
                    Numbers.sent(plan.wanted().size()));
        } else if (plan.inTheWay() > 0) {
            tellWhatIsInTheWay(player, plan);
        } else {
            tell(player, "message.actualgenerators.build.nothing");
            // Every block is there and nothing stands: one was laid without a word to anybody.
            requestRevalidation();
        }
        setChanged();
    }

    /** The line over the hotbar: how a press, or a build on its way, answers. */
    private static void tell(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }

    private static void tellTheResize(ServerPlayer player, List<BlockPos> down, Plan up) {
        tell(player, "message.actualgenerators.build.rebuild", Numbers.sent(down.size()), Numbers.sent(up.wanted().size()));
    }

    private static void tellWhatIsInTheWay(ServerPlayer player, Plan plan) {
        tell(player, Counted.key("message.actualgenerators.build.inTheWay", plan.inTheWay()), Numbers.sent(plan.inTheWay()));
    }

    /** Pressed again while it works: that stops it. A running build has no other way out. */
    private boolean stoppedByThisPress(ServerPlayer player) {
        if (building == null) {
            return false;
        }
        endBuild();
        tell(player, "message.actualgenerators.build.stopped");
        setChanged();
        return true;
    }

    /** What the build that starts now will answer with, from nothing. */
    private void countAnew(Plan plan) {
        blockedByBuild = plan.inTheWay();
        refusedByBuild = 0;
        refusedChunks.clear();
    }

    /**
     * Says so and does nothing where the box would reach past the world's top or bottom: no block
     * is ever laid there, so the box could not stand, and a resize would have taken down one that does.
     */
    private boolean refusedOutsideTheWorld(ServerLevel server, ServerPlayer player) {
        BlockPos[] corners = previewBounds();
        if (!server.isOutsideBuildHeight(corners[0]) && !server.isOutsideBuildHeight(corners[1])) {
            return false;
        }
        tell(player, "message.actualgenerators.build.outside");
        return true;
    }

    /** Nothing is read or laid past the edge of what is loaded: each such chunk made the server load it on the spot. */
    private static boolean isAllThere(ServerLevel server, BlockPos min, BlockPos max, @Nullable Structure old) {
        return LiveChunks.isThereBetween(server, min, max) && (old == null || LiveChunks.isThereBetween(server, old.min(), old.max()));
    }

    private boolean refusedPastTheLoaded(ServerLevel server, ServerPlayer player) {
        BlockPos[] corners = previewBounds();
        if (isAllThere(server, corners[0], corners[1], oldBox())) {
            return false;
        }
        tell(player, "message.actualgenerators.build.notLoaded");
        return true;
    }

    /**
     * Everything a box from {@code min} to {@code max} still needs laid, lowest course last so
     * the list is worked from its end, and how many spots something foreign stands in: a block
     * where a wall goes, or inside, where the box will not form round it. Positions in
     * {@code clearing} are the standing structure's own blocks a rebuild takes down first, and
     * are planned as if they were already air.
     */
    private Plan plan(ServerLevel server, ServerPlayer player, BlockPos min, BlockPos max, Set<BlockPos> clearing, Round round) {
        List<BlockPos> wanted = new ArrayList<>();
        List<BlockPos> inside = new ArrayList<>();
        List<MultiblockControllerBlockEntity> around = standingIn(server, new Structure(min, max, List.of(), List.of()));
        boolean fills = !interiorBlocks().isEmpty();
        int inTheWay = 0;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (pos.equals(worldPosition)) {
                continue;
            }
            BlockState there = server.getBlockState(pos);
            boolean cleared = clearing.contains(pos);
            if (wantedAt(min, max, pos) == null) {
                if (requirementAt(min, max, pos) != Requirement.INTERIOR) {
                    continue;
                }
                if (!cleared && !takes(min, max, pos, Requirement.INTERIOR, there)) {
                    inTheWay++;
                } else if (fills && (cleared || there.isAir())) {
                    inside.add(pos.immutable());
                }
                continue;
            }
            if (!cleared && isRight(round, min, max, pos, there, around)) {
                continue;
            }
            if (!cleared && (!there.canBeReplaced() || !server.mayInteract(player, pos)
                    || server.isOutsideBuildHeight(pos))) {
                inTheWay++;
                continue;
            }
            wanted.add(pos.immutable());
        }
        // Laid from the ground up, the way anybody builds: the list is worked from its end, so the
        // lowest course has to be last.
        wanted.sort(java.util.Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed());
        inside.sort(java.util.Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed());
        return new Plan(wanted, inTheWay, inside, round);
    }

    /**
     * Takes a standing structure down to the size the sliders show and lays it again: every
     * block of the OLD structure that the new shape does not want where it is comes back to the
     * player, from the top down, and then the new shape goes up from the ground out of the
     * player's inventory like any build. Nothing that is not the structure's own is ever
     * broken: a foreign block in the new footprint, wall or inside, is counted and left, and
     * the box will not form until the player has cleared it. The window asks before this runs.
     */
    public void startRebuild(ServerPlayer player) {
        if (!(level instanceof ServerLevel server) || stoppedByThisPress(player)) {
            return;
        }
        if (structure == null) {
            // Nothing stands: a build, which goes on with a resize that stopped part-way.
            startBuild(player);
            return;
        }
        if (refusedOutsideTheWorld(server, player) || refusedPastTheLoaded(server, player) || !mayWalk(server, Walk.REBUILD, player)) {
            return;
        }
        Rebuild plan = rebuildPlan(server, player);
        if (plan == null) {
            startBuild(player);
            return;
        }
        remember(plan);
        countAnew(plan.up());
        if (plan.up().inTheWay() > 0) {
            // Nothing comes down while something foreign stands where the new box goes: a
            // structure taken apart round a block it cannot form round is a structure lost.
            tellWhatIsInTheWay(player, plan.up());
            setChanged();
            return;
        }
        if (plan.down().isEmpty() && plan.up().wanted().isEmpty()) {
            tell(player, "message.actualgenerators.build.nothing");
            setChanged();
            return;
        }
        building = new Build(player, plan.old(), plan.down(), plan.up(), plan.min(), plan.max(), thrownDownFor(server, player));
        tellTheResize(player, plan.down(), plan.up());
        setChanged();
    }

    /**
     * Works out what a rebuild to the sliders' size would do, for the window to show before the
     * player says yes: blocks down, blocks up and, in red, what is in the way -- and a rebuild
     * does not start while anything is. One walk per ask, never per tick.
     */
    public void planRebuild(ServerPlayer player) {
        if (level instanceof ServerLevel server && mayWalk(server, Walk.PLAN, player)) {
            BlockPos[] corners = previewBounds();
            remember(isAllThere(server, corners[0], corners[1], oldBox()) ? rebuildPlan(server, player) : null);
            setChanged();
        }
    }

    /** Spends a walk if one is left; otherwise keeps the press to answer once one comes back. */
    private boolean mayWalk(ServerLevel server, Walk walk, ServerPlayer player) {
        countWalksBack(server.getGameTime());
        if (walksLeft > 0) {
            walksLeft--;
            return true;
        }
        Waiting before = waiting.get(player.getUUID());
        if (before == null || walk != Walk.PLAN || before.walk() == Walk.PLAN) {
            waiting.put(player.getUUID(), new Waiting(walk, player));
        }
        return false;
    }

    private void countWalksBack(long now) {
        if (walksLeft >= WALKS_AT_ONCE) {
            walksCountedAt = now;
            return;
        }
        long back = (now - walksCountedAt) / TICKS_PER_WALK;
        if (back > 0) {
            walksLeft = (int) Math.min(WALKS_AT_ONCE, walksLeft + back);
            walksCountedAt += back * TICKS_PER_WALK;
        }
    }

    private void answerTheWaitingPress(ServerLevel server) {
        countWalksBack(server.getGameTime());
        if (walksLeft <= 0) {
            return;
        }
        Iterator<Waiting> presses = waiting.values().iterator();
        Waiting press = presses.next();
        presses.remove();
        ServerPlayer player = press.player();
        if (player.hasDisconnected() || !player.isAlive()) {
            return;
        }
        boolean away = lost(player, server) != null;
        // A build that came first may have started since: a press that asked for one would stop it now.
        if (away || building != null && press.walk() != Walk.PLAN) {
            if (press.walk() != Walk.PLAN) {
                tell(player, away ? "message.actualgenerators.build.outOfReach" : "message.actualgenerators.build.already");
            }
            return;
        }
        switch (press.walk()) {
            case BUILD -> startBuild(player);
            case REBUILD -> startRebuild(player);
            case PLAN -> planRebuild(player);
        }
    }

    private void remember(@Nullable Rebuild plan) {
        planDown = plan == null ? 0 : plan.down().size();
        planUp = plan == null ? 0 : plan.up().wanted().size();
        planBlocked = plan == null ? 0 : plan.up().inTheWay();
    }

    /**
     * A rebuild to the sliders' size, or null while nothing stands and no resize was left
     * part-way: what stands, or what is left of the box a resize began taking down.
     */
    private @Nullable Rebuild rebuildPlan(ServerLevel server, ServerPlayer player) {
        Structure old = oldBox();
        if (old == null) {
            return null;
        }
        BlockPos[] corners = previewBounds();
        BlockPos min = corners[0];
        BlockPos max = corners[1];
        List<BlockPos> down = new ArrayList<>();
        Round round = eachComingDown(server, player, old, min, max, (pos, there) -> down.add(pos));
        if (structure == null && down.isEmpty()) {
            // Nothing of the old box is left that the new one does not keep: an ordinary build.
            halfDown = null;
            return null;
        }
        // Worked from its end too: the top course comes down first.
        down.sort(java.util.Comparator.comparingInt(BlockPos::getY));
        Plan up = plan(server, player, min, max, new HashSet<>(down), round);
        return new Rebuild(old, down, up, min, max);
    }

    /** What stands, or what is left of the box a resize began taking down; null for neither. */
    private @Nullable Structure oldBox() {
        return structure != null ? structure : halfDown;
    }

    /** The controllers of the boxes that stand where {@code box} is or reach into it: asked once a walk, not once a block. */
    public List<MultiblockControllerBlockEntity> standingIn(Level level, Structure box) {
        List<MultiblockControllerBlockEntity> beside = new ArrayList<>();
        for (MultiblockControllerBlockEntity controller : controllersIn(level)) {
            if (controller != this && controller.structure != null && controller.structure.touches(box)) {
                beside.add(controller);
            }
        }
        return beside;
    }

    /** Whether a block is one {@code box} is built of ({@link #partOf}) and none of the boxes {@code beside} it is: a wall two of them share stays. */
    public boolean aloneIn(Structure box, List<MultiblockControllerBlockEntity> beside, BlockPos pos, BlockState state) {
        if (!partOf(box, pos, state)) {
            return false;
        }
        for (MultiblockControllerBlockEntity other : beside) {
            if (other.structure != null && other.structure.contains(pos) && other.partOf(other.structure, pos, state)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Every block the old box alone is built of that a box from {@code min} to {@code max} does not keep where it is, and
     * last what stands where that one's band goes; what will go round it.
     */
    private Round eachComingDown(Level level, @Nullable Player player, Structure old, BlockPos min, BlockPos max, BiConsumer<BlockPos, BlockState> to) {
        List<MultiblockControllerBlockEntity> beside = standingIn(level, old);
        Set<BlockPos> clearing = new HashSet<>();
        Map<Block, Integer> back = new HashMap<>();
        for (long packed : shapeOf(old.min(), old.max()).positions()) {
            BlockPos pos = BlockPos.of(packed);
            BlockState there = level.getBlockState(pos);
            if (aloneIn(old, beside, pos, there) && !keepsInRebuild(min, max, pos, there)) {
                clearing.add(pos);
                back.merge(there.getBlock(), 1, Integer::sum);
                to.accept(pos, there);
            }
        }
        Round round = roundFor(player, min, max, back, clearing);
        for (BlockPos pos : round.block() == null ? Set.<BlockPos>of() : round.places()) {
            BlockState there = level.getBlockState(pos);
            if (!clearing.contains(pos) && !staysInRebuild(round, min, max, pos, there) && aloneIn(old, beside, pos, there)) {
                to.accept(pos, there);
            }
        }
        return round;
    }

    /** {@link #keepsInRebuild}, and round the band only what goes there. */
    public final boolean staysInRebuild(Round round, BlockPos min, BlockPos max, BlockPos pos, BlockState there) {
        Block band = round.at(pos);
        return band == null ? keepsInRebuild(min, max, pos, there) : there.is(band);
    }

    // ------------------------------------------------------------------ a band all round

    /**
     * Places of a box that take one and the same block all round, or what the rest of the wall is made of: a store's ring.
     *
     * @param places   where it goes
     * @param blocks   what may go there, the best in front
     * @param standing what the band of the box that stands counts as, or null for none
     */
    public record Band(Set<BlockPos> places, List<Block> blocks, @Nullable Block standing) {
    }

    /** {@link Band} of a box, or null for a machine that has none. */
    public @Nullable Band band(BlockPos min, BlockPos max) {
        return null;
    }

    /**
     * What Build lays round the band of a box: the best block of which there are enough for all of it, or nothing of its own.
     *
     * @param block   what goes to each of the {@code places}, or null where the band is laid as the rest of the wall is ({@link #layable})
     * @param tooFew  a block there are too few of, where that leaves the box without a band or with a weaker one than stands now
     * @param missing how many more of it that takes
     * @param loses   whether the band that stands now is the better one
     */
    public record Round(Set<BlockPos> places, @Nullable Block block, @Nullable Block tooFew, int missing, boolean blocked, boolean loses) {
        public static final Round NONE = new Round(Set.of(), null, null, 0, false, false);

        /** What goes to a place because it is on the band, or null. */
        public @Nullable Block at(BlockPos pos) {
            return block != null && places.contains(pos) ? block : null;
        }
    }

    /** {@link Round} for a size, as a player's bag and the world stand: asked with {@link #needs}. */
    public Round round(@Nullable Player player, int width, int height, int depth) {
        BlockPos[] corners = bounds(width, height, depth);
        Structure old = oldBox();
        return level == null || band(corners[0], corners[1]) == null ? Round.NONE
                : old == null ? roundFor(player, corners[0], corners[1], Map.of(), Set.of())
                : eachComingDown(level, player, old, corners[0], corners[1], (pos, there) -> {
                });
    }

    /**
     * Looks at no more than the band and the bag. What the player carries, what comes {@code back} out of the old walls and
     * what stands on the band already all count; something of somebody else's in one place of it rules every block out but its own.
     */
    private Round roundFor(@Nullable Player player, BlockPos min, BlockPos max, Map<Block, Integer> back, Set<BlockPos> clearing) {
        Band band = band(min, max);
        if (band == null || player == null || level == null) {
            return Round.NONE;
        }
        Structure old = oldBox();
        List<MultiblockControllerBlockEntity> beside = old == null ? List.of() : standingIn(level, old);
        List<Block> blocks = band.blocks();
        int[] have = new int[blocks.size()];
        int[] fixed = new int[blocks.size()];
        int inTheWay = 0;
        for (BlockPos pos : band.places()) {
            BlockState there = level.getBlockState(pos);
            if (clearing.contains(pos)) {
                continue;
            }
            boolean itsOwn = old != null && aloneIn(old, beside, pos, there);
            int which = blocks.indexOf(there.getBlock());
            if (which >= 0) {
                have[which]++;
                fixed[which] += itsOwn ? 0 : 1;
            }
            if (!itsOwn && !there.canBeReplaced()) {
                inTheWay++;
            }
        }
        int places = band.places().size();
        int chosen = -1;
        int most = blocks.size() - 1;
        for (int which = 0; which < blocks.size(); which++) {
            Block block = blocks.get(which);
            have[which] += back.getOrDefault(block, 0) + player.getInventory().countItem(block.asItem());
            if (player.hasInfiniteMaterials() && have[which] > 0) {
                have[which] = places;
            }
            if (chosen < 0 && have[which] >= places && fixed[which] == inTheWay) {
                chosen = which;
            }
            most = have[which] > have[most] ? which : most;
        }
        int wished = band.standing() == null ? -1 : blocks.indexOf(band.standing());
        boolean loses = wished >= 0 && (chosen < 0 || chosen > wished);
        int lacks = loses ? wished : chosen < 0 ? most : -1;
        int missing = lacks < 0 ? 0 : Math.max(0, places - have[lacks]);
        return new Round(band.places(), chosen < 0 ? null : blocks.get(chosen), missing == 0 ? null : blocks.get(lacks), missing,
                chosen < 0 && missing == 0, loses);
    }

    /**
     * One kind of block the size on the sliders still takes.
     *
     * @param lay     how many are still to be laid
     * @param back    how many of them the resize hands back first, out of the walls it takes down
     * @param instead what Build lays there once the player has no more of {@code block}, or null
     *                where nothing else will do ({@link #layable})
     */
    public record Need(Block block, int lay, int back, @Nullable Block instead) {
        /** How many a player has to bring. */
        public int bring() {
            return Math.max(0, lay - back);
        }
    }

    /**
     * What the size on the sliders still takes, block by block, as the world stands: nothing
     * for a wall that is right already, and what a resize would take down first counted as
     * coming back. A spot with something
     * foreign in it is counted too, since the wall goes there once it is dug out. Reads the
     * same positions Build does, on either side. The sizes are handed in because a client's copy
     * of the controller does not follow the sliders, only its window does; the window asks at
     * most once a second, and only while it shows the list.
     *
     * @param player who builds it: what they carry decides on the band ({@link Round}); null for nobody
     */
    public List<Need> needs(@Nullable Player player, int width, int height, int depth) {
        if (level == null) {
            return List.of();
        }
        BlockPos[] corners = bounds(width, height, depth);
        Structure old = oldBox();
        Set<BlockPos> clearing = new HashSet<>();
        Map<Block, Integer> back = new HashMap<>();
        Round round = old == null ? roundFor(player, corners[0], corners[1], Map.of(), Set.of())
                : eachComingDown(level, player, old, corners[0], corners[1], (pos, there) -> {
                    clearing.add(pos);
                    back.merge(there.getBlock(), 1, Integer::sum);
                });
        Map<Block, Integer> lay = new java.util.LinkedHashMap<>();
        Map<Block, Block> instead = new HashMap<>();
        List<MultiblockControllerBlockEntity> around = standingIn(level, new Structure(corners[0], corners[1], List.of(), List.of()));
        for (BlockPos pos : BlockPos.betweenClosed(corners[0], corners[1])) {
            Block band = round.at(pos);
            Block wanted = band != null ? band : pos.equals(worldPosition) ? null : wantedAt(corners[0], corners[1], pos);
            BlockState there = level.getBlockState(pos);
            if (wanted != null && (clearing.contains(pos) || !isRight(round, corners[0], corners[1], pos, there, around))) {
                if (lay.merge(wanted, 1, Integer::sum) == 1 && band == null) {
                    List<Block> takes = layable(corners[0], corners[1], pos);
                    if (takes.size() > 1) {
                        instead.put(wanted, takes.get(1));
                    }
                }
            }
        }
        List<Need> needs = new ArrayList<>();
        lay.forEach((block, count) -> needs.add(new Need(block, count, back.getOrDefault(block, 0), instead.get(block))));
        return needs;
    }

    /**
     * Whether a block is one the standing structure {@code box} is built of at {@code pos}: its
     * shell, a hatch, what its special spots take (the array's copper core), or a part of it
     * that goes inside (a vault's racks). Never a controller, and never anything that merely
     * stands inside.
     */
    public boolean partOf(Structure box, BlockPos pos, BlockState state) {
        if (pos.equals(worldPosition) || state.getBlock() instanceof MultiblockControllerBlock) {
            return false;
        }
        return switch (requirementAt(box.min(), box.max(), pos)) {
            case SHELL -> isShell(state);
            case SPECIAL -> specialAccepts(box.min(), box.max(), pos, state);
            case INTERIOR -> interiorPart(state);
            case FREE -> false;
        };
    }

    /**
     * The blocks that belong inside this machine's box and make it more (a vault's racks, a
     * Depot's Crates), or none. Build lays those the player carries, with what is in them, and
     * asks for none; a Resize hands back the ones the new box has no room for.
     */
    protected List<Block> interiorBlocks() {
        return List.of();
    }

    /**
     * What Build lays inside a box of this size beside its walls.
     *
     * @param blocks the blocks that may go there
     * @param room   how many spots there are for one, those a resize clears first included
     * @param back   how many of them a resize hands back first
     */
    public record Filling(List<Block> blocks, int room, int back) {
    }

    /** {@link Filling} for a size, or null for a machine with nothing to put inside. Asked with {@link #needs}. */
    public @Nullable Filling filling(int width, int height, int depth) {
        if (level == null || interiorBlocks().isEmpty()) {
            return null;
        }
        BlockPos[] corners = bounds(width, height, depth);
        Structure old = oldBox();
        Set<BlockPos> clearing = new HashSet<>();
        List<BlockPos> back = new ArrayList<>();
        if (old != null) {
            eachComingDown(level, null, old, corners[0], corners[1], (pos, there) -> {
                clearing.add(pos);
                if (interiorPart(there)) {
                    back.add(pos);
                }
            });
        }
        int room = 0;
        for (BlockPos pos : BlockPos.betweenClosed(corners[0], corners[1])) {
            if (wantedAt(corners[0], corners[1], pos) == null && requirementAt(corners[0], corners[1], pos) == Requirement.INTERIOR
                    && (clearing.contains(pos) || level.getBlockState(pos).isAir())) {
                room++;
            }
        }
        return new Filling(interiorBlocks(), room, back.size());
    }

    /** Whether a block is one of {@link #interiorBlocks}. */
    public final boolean interiorPart(BlockState state) {
        for (Block part : interiorBlocks()) {
            if (state.is(part)) {
                return true;
            }
        }
        return false;
    }

    /** Whether a block stays where it is in a box from {@code min} to {@code max}: wanted there, and right. */
    public boolean keepsInRebuild(BlockPos min, BlockPos max, BlockPos pos, BlockState state) {
        if (!within(min, max, 0, pos)) {
            return false;
        }
        return wantedAt(min, max, pos) != null ? alreadyRight(min, max, pos, state)
                : requirementAt(min, max, pos) == Requirement.INTERIOR && interiorPart(state);
    }

    /** Blocks the last plan asked for would take down. */
    public int planDown() {
        return planDown;
    }

    /** Blocks the last plan asked for would lay. */
    public int planUp() {
        return planUp;
    }

    /** Spots the last plan asked for found something foreign in; a rebuild does not start while there are any. */
    public int planBlocked() {
        return planBlocked;
    }

    /** Whether a position is in a box, or no more than so many blocks beside it. */
    private static boolean within(BlockPos min, BlockPos max, int beside, BlockPos pos) {
        return pos.getX() >= min.getX() - beside && pos.getX() <= max.getX() + beside
                && pos.getY() >= min.getY() - beside && pos.getY() <= max.getY() + beside
                && pos.getZ() >= min.getZ() - beside && pos.getZ() <= max.getZ() + beside;
    }

    /** The size the standing structure has, per extent, in the sliders' units; zero while nothing stands. */
    public int standingSize(Extent extent) {
        return structure == null ? 0 : sizeOf(structure, extent);
    }

    /** Whether the sliders are set to something other than what stands: what the Resize tab offers to do. */
    public boolean rebuildWanted() {
        if (structure == null) {
            return false;
        }
        for (Extent extent : sliders()) {
            if (previewSize(extent) != standingSize(extent)) {
                return true;
            }
        }
        return false;
    }

    /** A size as the resize popover names it: {@code 5×7×5}; the array says its size instead. */
    public Component sizeName(int width, int height, int depth) {
        return Component.literal(Numbers.sides(width, height, depth));
    }

    /**
     * The box Build lays and Resize plans: the size the preview shows, standing on this
     * controller. The bill of a size ({@code BillTests}) is read off the same box.
     */
    public final BlockPos[] previewBounds() {
        return bounds(previewSize(Extent.WIDTH), previewSize(Extent.HEIGHT), previewSize(Extent.DEPTH));
    }

    /**
     * What the shape wants at a position, or null where it wants nothing in particular: the
     * block Build lays there, and what a bill of the box counts.
     */
    public @Nullable Block wantedAt(BlockPos min, BlockPos max, BlockPos pos) {
        return switch (requirementAt(min, max, pos)) {
            case SHELL -> shellCasing();
            case SPECIAL -> specialCasing(min, max, pos);
            case INTERIOR, FREE -> null;
        };
    }

    /**
     * What Build may lay at a position {@link #wantedAt} wants a block at, the one it takes
     * first in front: it goes on with the next once the player has no more of the first.
     */
    public List<Block> layable(BlockPos min, BlockPos max, BlockPos pos) {
        Block wanted = wantedAt(min, max, pos);
        return wanted == null ? List.of() : List.of(wanted);
    }

    /**
     * Whether a block is what a box from {@code min} to {@code max} takes where it is, so that nothing is laid there and nothing
     * is in the way: for Build, for the list of what is missing and for the hologram alike.
     *
     * @param round  what goes round its band
     * @param around the boxes that stand there ({@link #standingIn})
     */
    public final boolean isRight(Round round, BlockPos min, BlockPos max, BlockPos pos, BlockState there, List<MultiblockControllerBlockEntity> around) {
        Block band = round.at(pos);
        return (band == null ? alreadyRight(min, max, pos, there) : there.is(band)) && !isAnothers(pos, around);
    }

    /** Whether a place is another box's alone, whatever block is there. Two boxes may share a wall, so none is. */
    protected boolean isAnothers(BlockPos pos, List<MultiblockControllerBlockEntity> around) {
        return false;
    }

    private boolean alreadyRight(BlockPos min, BlockPos max, BlockPos pos, BlockState there) {
        return switch (requirementAt(min, max, pos)) {
            // As the box is looked at: a controller in its wall keeps it from standing.
            case SHELL -> isWallAt(min, max, pos, there);
            case SPECIAL -> specialAccepts(min, max, pos, there);
            case INTERIOR, FREE -> true;
        };
    }

    /** Why nothing is built for this player any more: dead, in another dimension or too far away; null while it can be. */
    private @Nullable String lost(ServerPlayer player, ServerLevel level) {
        // A dead player is not removed for a second yet, and a resize would go on handing the old
        // walls to an inventory that has just been dropped.
        return !player.isAlive() ? "message.actualgenerators.build.stopped"
                : player.level() != level || !player.blockPosition().closerThan(worldPosition, reach() + BUILD_REACH)
                ? "message.actualgenerators.build.tooFar" : null;
    }

    private void buildTick(ServerLevel level) {
        Build build = building;
        ServerPlayer player = build.player();
        String lost = lost(player, level);
        if (lost != null) {
            endBuild();
            if (!player.hasDisconnected()) {
                // A stop says why, or the player comes back to half a box and no word.
                tell(player, lost);
            }
            setChanged();
            return;
        }
        if (!isAllThere(level, build.min(), build.max(), build.old())) {
            // Its player is near enough: the rest of it is on its way back.
            return;
        }
        int budget = ServerConfig.valueOr(ServerConfig.MULTIBLOCK_BUILD_PER_TICK, 16);
        // A rebuild's take-down first, the top course first, and nothing is laid until it is done.
        BlockState broken = null;
        List<MultiblockControllerBlockEntity> beside = build.down().isEmpty() || build.old() == null ? List.of() : standingIn(level, build.old());
        while (budget > 0 && !build.down().isEmpty()) {
            BlockPos pos = build.down().remove(build.down().size() - 1);
            BlockState there = level.getBlockState(pos);
            // Checked again as it comes down: only what the old structure was built of, as it stands now.
            if (build.old() == null || !aloneIn(build.old(), beside, pos, there)) {
                continue;
            }
            if (!takeDownFor(level, build, pos, there)) {
                continue;
            }
            // From the first block down the old box is remembered until a structure stands again.
            halfDown = build.old();
            broken = there;
            budget--;
        }
        if (broken != null) {
            level.playSound(null, worldPosition, broken.getSoundType().getBreakSound(),
                    SoundSource.BLOCKS, 0.6F, 0.9F + level.random.nextFloat() * 0.2F);
        }
        if (!build.down().isEmpty()) {
            setChanged();
            return;
        }
        BlockState placed = null;
        while (budget > 0 && building != null && !build.isDone()) {
            // The last block of the walls waits until everything is inside, so that a box never stands half filled.
            BlockState laid = build.left().size() > 1 || build.inside().isEmpty() ? layWall(level, build) : layInside(level, build);
            if (laid != null) {
                placed = laid;
                budget--;
            }
        }
        if (placed != null) {
            level.playSound(null, worldPosition, placed.getSoundType().getPlaceSound(),
                    SoundSource.BLOCKS, 0.6F, 0.9F + level.random.nextFloat() * 0.2F);
        }
        if (build.isDone()) {
            endBuild();
        }
        setChanged();
    }

    /** Lays the next block of the walls, or passes over a spot that needs none; ends the build where the player has none left. */
    private @Nullable BlockState layWall(ServerLevel level, Build build) {
        ServerPlayer player = build.player();
        BlockPos pos = build.left().get(build.left().size() - 1);
        Block band = build.round().at(pos);
        BlockState there = level.getBlockState(pos);
        if (band != null ? there.is(band)
                : wantedAt(build.min(), build.max(), pos) == null || alreadyRight(build.min(), build.max(), pos, there)) {
            build.left().remove(build.left().size() - 1);
            return null;
        }
        if (!there.canBeReplaced()) {
            build.left().remove(build.left().size() - 1);
            blockedByBuild++;
            return null;
        }
        List<Block> takes = band != null ? List.of(band) : layable(build.min(), build.max(), pos);
        Block wanted = takes.stream().filter(block -> player.isCreative() || player.getInventory().contains(stack -> stack.is(block.asItem()))
                || build.lying(stack -> stack.is(block.asItem())) != null).findFirst().orElse(null);
        if (wanted == null) {
            tell(player, "message.actualgenerators.build.missing", eitherOf(takes));
            endBuild();
            return null;
        }
        build.left().remove(build.left().size() - 1);
        if (!AsPlayer.hasRoom(level, pos, wanted.defaultBlockState())) {
            // Whoever stands there is in the way as a block is: walled in, it would choke.
            blockedByBuild++;
            return null;
        }
        if (!placeFor(level, player, pos, new ItemStack(wanted), wanted)) {
            return null;
        }
        if (!player.isCreative()) {
            build.take(stack -> stack.is(wanted.asItem()));
        }
        return wanted.defaultBlockState();
    }

    /** Lays the next thing that belongs inside, as many as the player has: a box with fewer inside is a whole box. */
    private @Nullable BlockState layInside(ServerLevel level, Build build) {
        ServerPlayer player = build.player();
        ItemStack part = carriedPart(build);
        if (part.isEmpty()) {
            build.inside().clear();
            return null;
        }
        BlockPos pos = build.inside().remove(build.inside().size() - 1);
        Block block = Block.byItem(part.getItem());
        if (!level.getBlockState(pos).isAir()) {
            return null;
        }
        if (!AsPlayer.hasRoom(level, pos, block.defaultBlockState())) {
            blockedByBuild++;
            return null;
        }
        if (!placeFor(level, player, pos, part, block)) {
            return null;
        }
        // There is one of a full one, in creative too: laid and kept, what is in it would be there twice.
        if (KeepsContents.holds(part) || !player.hasInfiniteMaterials()) {
            build.take(stack -> stack == part);
        }
        return block.defaultBlockState();
    }

    /**
     * Lay one block for a player, the way that player placing it by hand would be laid.
     *
     * <p>Nothing here is our decision to make: a chunk somebody else claimed is theirs, and this
     * is how a claim mod is told about a block going down. {@link Player#mayUseItemAt} covers
     * adventure mode, and {@link AsPlayer} spawn protection, the world border and the event FTB
     * Chunks and every other protection mod
     * cancels — they check the placing entity, which is why a build carries the real player and
     * never a fake one (a fake player is a thing the claim's owner has to allow separately, and
     * most never do). A refusal puts the block back and is counted; the whole chunk is then left
     * alone, so a structure clipping a neighbour's claim does not try a thousand times.
     */
    private boolean placeFor(ServerLevel level, ServerPlayer player, BlockPos pos, ItemStack stack, Block wanted) {
        if (refusedChunks.contains(ChunkPos.asLong(pos)) || !player.mayUseItemAt(pos, Direction.UP, stack)
                || !AsPlayer.place(level, player, pos, wanted.defaultBlockState())) {
            refused(player, pos);
            return false;
        }
        BlockEntity laid = level.getBlockEntity(pos);
        if (laid != null) {
            // What the item carries goes into the block, as when a hand puts it down.
            laid.applyComponentsFromItemStack(stack);
            laid.setChanged();
        }
        return true;
    }

    /**
     * What this player threw down round the controller, by hand or because a build before had no room in the bag: one that
     * goes on with a stopped one lays that too, after a restart as well. Looked for once a press.
     */
    private List<ItemEntity> thrownDownFor(ServerLevel level, ServerPlayer player) {
        return new ArrayList<>(level.getEntitiesOfClass(ItemEntity.class, new AABB(worldPosition).inflate(LIES_WITHIN), item -> item.getOwner() == player));
    }

    /** The first stack of {@link #interiorBlocks} the player carries, else one this build had no room in the bag for; or empty. */
    private ItemStack carriedPart(Build build) {
        Predicate<ItemStack> belongs = stack -> interiorBlocks().stream().anyMatch(part -> stack.is(part.asItem()));
        Inventory bag = build.player().getInventory();
        for (int slot = 0; slot < bag.getContainerSize(); slot++) {
            if (belongs.test(bag.getItem(slot))) {
                return bag.getItem(slot);
            }
        }
        ItemEntity lies = build.lying(belongs);
        return lies == null ? ItemStack.EMPTY : lies.getItem();
    }

    /** The name of a block, or "this or that" where Build takes either. */
    public static Component eitherOf(List<Block> blocks) {
        return blocks.size() < 2 ? blocks.getFirst().getName()
                : Component.translatable("gui.actualgenerators.multiblock.either", blocks.get(0).getName(), blocks.get(1).getName());
    }

    /** Counts a spot the protection refused, says so the first time, and leaves the whole chunk alone from here on. */
    private void refused(ServerPlayer player, BlockPos pos) {
        refusedChunks.add(ChunkPos.asLong(pos));
        refusedByBuild++;
        if (refusedByBuild == 1) {
            tell(player, "message.actualgenerators.build.refused");
        }
    }

    /**
     * Takes one of the structure's own blocks down for a player, the way that player breaking it
     * by hand would be ({@link AsPlayer#breaking}, the real player again), then hands over the block
     * and what lay in it: a hatch's items fell where the hatch had been once, into the new box or its
     * Corium. It is no drop of a block: a world without those gets it all the same. One that
     * another mod took down while it was asked is down, and that mod has handed it over.
     */
    private boolean takeDownFor(ServerLevel level, Build build, BlockPos pos, BlockState there) {
        ServerPlayer player = build.player();
        AsPlayer.Break asked = refusedChunks.contains(ChunkPos.asLong(pos)) ? AsPlayer.Break.REFUSED
                : AsPlayer.breaking(level, player, pos, there);
        if (asked == AsPlayer.Break.REFUSED) {
            refused(player, pos);
            return false;
        }
        if (asked == AsPlayer.Break.GONE) {
            return true;
        }
        ItemStack back = asItem(there, level.getBlockEntity(pos));
        List<ItemStack> held = new ArrayList<>();
        try {
            held.addAll(takeOut(level, pos));
        } finally {
            // Also where a neighbour of another mod threw as it heard of it: the block is gone all the same.
            if (!player.isCreative() || KeepsContents.holds(back)) {
                handOver(level, build, back);
            }
            held.forEach(stack -> handOver(level, build, stack));
        }
        return true;
    }

    /**
     * Into the player's bag, and what has no room there onto the ground, where the build finds it again: in front of the
     * controller, since a wall of the new box may stand anywhere else round it; at the player's feet where that is built up.
     */
    private void handOver(ServerLevel level, Build build, ItemStack stack) {
        build.news().put(stack);
        if (stack.isEmpty()) {
            return;
        }
        build.news().fell(stack.getCount());
        BlockPos front = worldPosition.relative(getBlockState().getValue(MultiblockControllerBlock.FACING));
        Vec3 at = level.getBlockState(front).getCollisionShape(level, front).isEmpty() ? Vec3.atBottomCenterOf(front).add(0, 0.25, 0) : build.player().position();
        ItemEntity lies = new ItemEntity(level, at.x, at.y, at.z, stack);
        lies.setDefaultPickUpDelay();
        lies.setThrower(build.player());
        level.addFreshEntity(lies);
        build.onTheGround().add(lies);
    }

    /**
     * The item a player gets back for a block of a structure that a Resize took down or a held
     * hatch swapped out: the block, with what its block entity carries on its item (a fluid
     * hatch's tank), the same as its loot table gives a pickaxe. Read before the block goes.
     */
    public static ItemStack asItem(BlockState state, @Nullable BlockEntity entity) {
        if (entity instanceof HatchBlockEntity hatch && hatch.isBuiltIn()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(state.getBlock());
        if (entity != null && !stack.isEmpty()) {
            stack.applyComponents(entity.collectComponents());
        }
        return stack;
    }

    /** How many spots something else's protection refused: a claim, spawn, or the world border. */
    public int buildRefused() {
        return refusedByBuild;
    }

    /** Ticks what runs still takes at the speed it has now; nought when nothing does or nobody can say. Asked while a window is open. */
    public int ticksLeft() {
        return 0;
    }

    /** How many blocks a build still has to take down and lay; zero when none is running. What it finds inside is not counted. */
    public int buildLeft() {
        return building == null ? 0 : building.down().size() + building.left().size();
    }

    /** How many spots the last build could not use because something was standing there. */
    public int buildBlocked() {
        return blockedByBuild;
    }

    public boolean isBuilding() {
        return building != null;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            LOADED.computeIfAbsent(server, ignored -> new HashMap<>()).put(worldPosition, this);
            revalidate = true;
        } else if (level != null) {
            CLIENT.add(this);
        }
    }

    /** Every block the box is built of, and what stands inside it is not; nothing for a controller without a box. */
    @Override
    public final long[] shines() {
        Structure box = structure;
        if (box == null) {
            return WorkLights.NONE;
        }
        Shape shape = shapeOf(box.min(), box.max());
        return LongStream.concat(LongStream.of(worldPosition.asLong()), IntStream.range(0, shape.size())
                .filter(at -> shape.needs()[at] != Requirement.INTERIOR.ordinal() && shape.needs()[at] != Requirement.FREE.ordinal())
                .mapToLong(at -> shape.positions()[at])).toArray();
    }

    /** Every controller loaded in a level, for a machine that has to know its own kind near it (rigs over one chunk). */
    protected static Collection<MultiblockControllerBlockEntity> loadedControllers(ServerLevel level) {
        Map<BlockPos, MultiblockControllerBlockEntity> controllers = LOADED.get(level);
        return controllers == null ? List.of() : Collections.unmodifiableCollection(controllers.values());
    }

    /** Every controller that stands in the client's level, for what is drawn and heard of them; never scan chunks for them. */
    public static List<MultiblockControllerBlockEntity> clientControllers(Level level) {
        return CLIENT.in(level);
    }

    /** The same of one kind, for what is drawn in every frame. */
    public static <C extends MultiblockControllerBlockEntity> List<C> clientControllers(Level level, Class<C> kind) {
        return CLIENT.in(level, kind);
    }

    private static Collection<MultiblockControllerBlockEntity> controllersIn(Level level) {
        return level instanceof ServerLevel server ? loadedControllers(server) : clientControllers(level);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        endBuild();
        watch.stop();
        if (level instanceof ServerLevel server) {
            Map<BlockPos, MultiblockControllerBlockEntity> controllers = LOADED.get(server);
            if (controllers != null) {
                controllers.remove(worldPosition, this);
            }
        } else {
            CLIENT.remove(this);
        }
    }

    @Override
    public void onRemovedFromWorld(Level level, BlockPos pos) {
        super.onRemovedFromWorld(level, pos);
        if (structure != null) {
            if (level instanceof ServerLevel server) {
                onStructureLeaving(server);
            }
            detach(level, structure, null);
            structure = null;
        }
    }

    /** A casing, hatch or controller was placed or broken: wake whichever controllers it could be part of. */
    public static void shellChanged(Level level, BlockPos pos) {
        lookAgain(level, controller -> controller.watches(pos));
    }

    /** Every loaded controller of a level that something matters to looks on its next tick. */
    private static void lookAgain(Level level, Predicate<MultiblockControllerBlockEntity> matters) {
        if (level instanceof ServerLevel server) {
            for (MultiblockControllerBlockEntity controller : loadedControllers(server)) {
                if (matters.test(controller)) {
                    controller.requestRevalidation();
                }
            }
        }
    }

    /**
     * The controller whose standing structure has this spot and does not take this hatch, or this
     * add-on, in it, or null: the spot is no hatch's, or the machine has no use for one of this kind
     * that goes this way. Put there it would bring the structure down.
     */
    public static @Nullable MultiblockControllerBlockEntity whoTakesNoHatchAt(ServerLevel level, BlockPos pos, Block hatch) {
        return standingAt(level, pos, (controller, need) -> need == Requirement.SPECIAL
                || need == Requirement.INTERIOR && controller.interiorPart(level.getBlockState(pos))
                || need == Requirement.SHELL && !controller.letsIn(hatch));
    }

    /** The same for a block that may go round a band and nowhere else: the controller that stands there and does not take it. */
    public static @Nullable MultiblockControllerBlockEntity whoTakesNoBandAt(ServerLevel level, BlockPos pos, Block block) {
        for (MultiblockControllerBlockEntity controller : loadedControllers(level)) {
            Structure box = controller.structure;
            if (box != null && box.contains(pos) && controller.partOf(box, pos, level.getBlockState(pos))) {
                Band band = controller.band(box.min(), box.max());
                if (band == null || !band.places().contains(pos) || !band.blocks().contains(block)) {
                    return controller;
                }
            }
        }
        return null;
    }

    /** The standing controller this spot belongs to, or null. */
    public static @Nullable MultiblockControllerBlockEntity standingAround(Level level, BlockPos pos) {
        return level instanceof ServerLevel server ? standingAt(server, pos, (controller, need) -> need != Requirement.FREE) : null;
    }

    /** The first controller whose standing box has this spot and wants something of it there that passes the test, or null. */
    private static @Nullable MultiblockControllerBlockEntity standingAt(ServerLevel level, BlockPos pos,
                                                                        BiPredicate<MultiblockControllerBlockEntity, Requirement> test) {
        for (MultiblockControllerBlockEntity controller : loadedControllers(level)) {
            Structure box = controller.structure;
            if (box != null && box.contains(pos) && test.test(controller, controller.requirementAt(box.min(), box.max(), pos))) {
                return controller;
            }
        }
        return null;
    }

    /** A chunk came back: any controller whose box reaches into it may have missed a change there. */
    public static void chunkLoaded(ServerLevel level, ChunkPos chunk) {
        lookAgain(level, controller -> controller.touches(chunk) || controller.leftAHatchTo(chunk));
    }

    public static void levelUnloaded(LevelAccessor level) {
        if (level instanceof ServerLevel server) {
            LOADED.remove(server);
        }
    }

    /**
     * Formed: anything in the box or right beside it, since a plate can be widened round what
     * stands. Unformed: anything a box of the largest size could reach.
     */
    private boolean watches(BlockPos pos) {
        return structure != null ? within(structure.min(), structure.max(), 1, pos)
                : within(worldPosition, worldPosition, reach(), pos);
    }

    /** The same of a chunk. Right beside a standing box lies what powers its control hatches. */
    private boolean touches(ChunkPos chunk) {
        BlockPos min = structure != null ? structure.min() : worldPosition;
        BlockPos max = structure != null ? structure.max() : worldPosition;
        int beside = structure != null ? 1 : reach();
        return chunk.getMinBlockX() <= max.getX() + beside && chunk.getMaxBlockX() >= min.getX() - beside
                && chunk.getMinBlockZ() <= max.getZ() + beside && chunk.getMaxBlockZ() >= min.getZ() - beside;
    }

    // ------------------------------------------------------------------ the walk

    private void validate(ServerLevel level) {
        lookOwed = false;
        lacking.clear();
        if (structure != null && !isThere(level, structure.min(), structure.max())) {
            // Nothing in a chunk that is not there changes; the look is made up for once it is.
            return;
        }
        Structure found = find(level);
        if (structure != null && allowed(structure) && (found == null || !found.contains(structure.min()) || !found.contains(structure.max()))) {
            // What stands goes on standing while it is whole, whatever is being laid beside it. Only a larger box round it takes its place.
            Structure whole = standsBetween(level, structure.min(), structure.max());
            found = whole != null ? whole : found;
        }
        if (found != null) {
            lookOwed = false;
            halfDown = null;
            BlockPos min = found.min();
            BlockPos max = found.max();
            shapes.removeIf(known -> !known.covers(min, max));
        }
        if (Objects.equals(found, structure)) {
            if (found != null) {
                attach(level, found);
            }
            // The look may be for what came back with a chunk: the signal at a hatch, or a controller that another
            // mod carried here in the look it had.
            setPowered(readPower());
            showFormed(level, found != null);
            onStructureValidated(level);
            return;
        }
        if (structure != null) {
            onStructureLeaving(level);
            detach(level, structure, found);
        }
        structure = found;
        if (found != null) {
            attach(level, found);
            rememberSize(found);
        }
        // The buffer and the hatch rate follow the interior, the way they follow the batch.
        applyUpgrades();
        setPowered(readPower());
        if (showFormed(level, found != null) && found != null) {
            // Only here: a controller loaded with its chunk stands already and forms nothing.
            sound(level, ModSounds.MULTIBLOCK_FORMS, 0.7F, 1.0F);
        }
        wake();
        setChanged();
        syncToClients();
        onStructureChanged();
        onStructureValidated(level);
    }

    /** Sets the controller's own look; whether it had the other one. */
    private boolean showFormed(ServerLevel level, boolean formed) {
        BlockState state = getBlockState();
        if (!state.hasProperty(MultiblockControllerBlock.FORMED) || state.getValue(MultiblockControllerBlock.FORMED) == formed) {
            return false;
        }
        level.setBlock(worldPosition, state.setValue(MultiblockControllerBlock.FORMED, formed), Block.UPDATE_ALL);
        return true;
    }

    /** Whether a box can be walked: every chunk of it is there. Where one is not, the look is owed. */
    protected final boolean isThere(ServerLevel level, BlockPos min, BlockPos max) {
        boolean there = LiveChunks.isThereBetween(level, min, max);
        lookOwed |= !there;
        return there;
    }

    /**
     * The structure this controller is part of, or null when there is none: {@link #locate} says
     * where one could stand from the shell round the controller, and a walk over each checks
     * every position against {@link #requirementAt} until one stands. A box that looks like the
     * larger one and is not whole does not hide the smaller one inside it.
     */
    private @Nullable Structure find(ServerLevel level) {
        return locate(level).map(box -> standsBetween(level, box[0], box[1])).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** Whether a box is a size this controller still takes: the config may have got smaller since it was built. */
    protected final boolean allowed(Structure box) {
        for (Extent extent : Extent.values()) {
            int size = sizeOf(box, extent);
            if (size < minSize(extent) || size > maxSize(extent)) {
                return false;
            }
        }
        return true;
    }

    /** The structure between two corners, or null where a position is not what the shape wants there. */
    private @Nullable Structure standsBetween(ServerLevel level, BlockPos min, BlockPos max) {
        if (!isThere(level, min, max)) {
            return null;
        }
        List<BlockPos> hatches = new ArrayList<>();
        List<BlockPos> redstone = new ArrayList<>();
        List<BlockPos> addOns = new ArrayList<>();
        Shape shape = shapeOf(min, max);
        Requirement[] needs = Requirement.values();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < shape.size(); i++) {
            pos.set(shape.positions()[i]);
            BlockState state = level.getBlockState(pos);
            Requirement need = needs[shape.needs()[i]];
            if (!takes(min, max, pos, need, state)) {
                lacking.add(new Lack(min, max, pos.immutable()));
                return null;
            }
            if (need == Requirement.SHELL && state.getBlock() instanceof HatchBlock hatch) {
                hatches.add(pos.immutable());
                if (hatch.kind() == HatchKind.REDSTONE) {
                    redstone.add(pos.immutable());
                }
            } else if (need == Requirement.SHELL && state.getBlock() instanceof AddOnBlock) {
                addOns.add(pos.immutable());
            }
        }
        return new Structure(min, max, List.copyOf(hatches), List.copyOf(redstone), List.copyOf(addOns));
    }

    /** Whether a box stands with this block at a place that needs that: a second controller in the wall is none. */
    private boolean takes(BlockPos min, BlockPos max, BlockPos pos, Requirement need, BlockState state) {
        return switch (need) {
            case FREE -> true;
            case INTERIOR -> interiorAccepts(pos, state);
            case SPECIAL -> specialAccepts(min, max, pos, state);
            case SHELL -> isWallAt(min, max, pos, state);
        };
    }

    /**
     * The positions a box of one size cares about and what it wants at each, the controller's
     * own spot left out: packed positions and the requirement's ordinal, worked out once per box
     * and kept while that box is one the looks come to ({@link #SHAPES_KEPT}), and alone once it stands.
     *
     * <p>The finder and the shell marker walk this rather than the bounding box. The biggest
     * array is eight thousand blocks in a box of fifty-seven thousand positions, and a standing
     * array is looked at again for every hatch a player swaps into it: walking the box for that
     * was seven times the work, all of it on the server thread.
     */
    private record Shape(BlockPos min, BlockPos max, long[] positions, byte[] needs) {
        int size() {
            return positions.length;
        }

        boolean covers(BlockPos min, BlockPos max) {
            return this.min.equals(min) && this.max.equals(max);
        }
    }

    /** As many boxes as one look can try: the Tesla Array's five sizes, whose floors lie in one another. */
    private static final int SHAPES_KEPT = 5;
    @NotSaved("a cache: worked out again by the first look at a box")
    private final List<Shape> shapes = new ArrayList<>();

    private Shape shapeOf(BlockPos min, BlockPos max) {
        for (Shape known : shapes) {
            if (known.covers(min, max)) {
                return known;
            }
        }
        long[] positions = new long[1024];
        byte[] needs = new byte[1024];
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (pos.equals(worldPosition)) {
                continue;
            }
            Requirement need = requirementAt(min, max, pos);
            if (need == Requirement.FREE) {
                continue;
            }
            if (count == positions.length) {
                positions = java.util.Arrays.copyOf(positions, count * 2);
                needs = java.util.Arrays.copyOf(needs, count * 2);
            }
            positions[count] = pos.asLong();
            needs[count] = (byte) need.ordinal();
            count++;
        }
        Shape built = new Shape(min.immutable(), max.immutable(),
                java.util.Arrays.copyOf(positions, count), java.util.Arrays.copyOf(needs, count));
        if (shapes.size() >= SHAPES_KEPT) {
            shapes.removeFirst();
        }
        shapes.add(built);
        return built;
    }

    /** How many positions the shape of the box from {@code min} to {@code max} has; for the tests' cost line. */
    public int shapeSize(BlockPos min, BlockPos max) {
        return shapeOf(min, max).size();
    }

    /**
     * Where the structure round this controller could stand, each {@code [min, max]}, the largest
     * first; none when the shell does not add up to one. Asked one box at a time, so a controller
     * whose first box stands looks for no other. The controller sits somewhere in a box's front
     * wall, so the row and the column through it span that wall, and a corner of the wall then
     * gives the depth; another shape walks its own way.
     *
     * <p>That row goes on where the same casing does: along the front of a second box beside this
     * one, or into a floor of it. So the boxes round a hollow behind the wall are looked at after it
     * ({@link #roundAHollow}). Until 2026-12-30 two furnaces with their fronts in one line and their
     * walls touching never both stood.
     */
    protected Stream<BlockPos[]> locate(ServerLevel level) {
        int maxWidth = maxSize(Extent.WIDTH);
        int maxHeight = maxSize(Extent.HEIGHT);
        int maxDepth = maxSize(Extent.DEPTH);
        Direction facing = facing(getBlockState());
        Direction back = facing.getOpposite();
        Direction right = facing.getClockWise();

        int left = run(level, worldPosition, right.getOpposite(), this::isShell, maxWidth);
        int rightward = run(level, worldPosition, right, this::isShell, maxWidth);
        int down = run(level, worldPosition, Direction.DOWN, this::isShell, maxHeight);
        int up = run(level, worldPosition, Direction.UP, this::isShell, maxHeight);
        BlockPos corner = worldPosition.relative(right.getOpposite(), left).below(down);
        int width = left + rightward + 1;
        int height = down + up + 1;
        int depth = run(level, corner, back, this::isShell, maxDepth) + 1;
        Stream<BlockPos[]> hollows = IntStream.range(0, 9)
                .mapToObj(spot -> roundAHollow(level, worldPosition.relative(back).relative(right, spot % 3 - 1).above(spot / 3 - 1), facing))
                .filter(Objects::nonNull);
        if (!isASize(width, height, depth)) {
            return hollows;
        }
        BlockPos far = corner.relative(right, width - 1).above(height - 1).relative(back, depth - 1);
        return Stream.concat(Stream.<BlockPos[]>of(corners(corner, far)), hollows);
    }

    private boolean isASize(int width, int height, int depth) {
        return width >= minSize(Extent.WIDTH) && width <= maxSize(Extent.WIDTH)
                && height >= minSize(Extent.HEIGHT) && height <= maxSize(Extent.HEIGHT)
                && depth >= minSize(Extent.DEPTH) && depth <= maxSize(Extent.DEPTH);
    }

    /**
     * The box whose inside {@code inside} is in, its front wall the one the controller is in; null where that is wall itself or
     * the walls round it are no size of this machine's. The inside of a box reaches to within a block of every spot of
     * its front wall, so the nine spots behind the controller find each box it can be in the front of.
     */
    private BlockPos @Nullable [] roundAHollow(ServerLevel level, BlockPos inside, Direction facing) {
        Predicate<BlockState> hollow = state -> !isShell(state);
        if (!isThere(level, inside, inside) || !hollow.test(level.getBlockState(inside))) {
            return null;
        }
        Direction right = facing.getClockWise();
        int left = run(level, inside, right.getOpposite(), hollow, maxSize(Extent.WIDTH)) + 1;
        int rightward = run(level, inside, right, hollow, maxSize(Extent.WIDTH)) + 1;
        int down = run(level, inside, Direction.DOWN, hollow, maxSize(Extent.HEIGHT)) + 1;
        int up = run(level, inside, Direction.UP, hollow, maxSize(Extent.HEIGHT)) + 1;
        int behind = run(level, inside, facing.getOpposite(), hollow, maxSize(Extent.DEPTH)) + 1;
        if (!isASize(left + rightward + 1, down + up + 1, behind + 2)) {
            return null;
        }
        return corners(inside.relative(right.getOpposite(), left).below(down).relative(facing),
                inside.relative(right, rightward).above(up).relative(facing.getOpposite(), behind));
    }

    /**
     * How many blocks of a kind run on from {@code from} in {@code direction}, up to {@code max}: as far
     * as there are chunks, and the look is owed where one is missing.
     */
    protected final int run(ServerLevel level, BlockPos from, Direction direction, Predicate<BlockState> kind, int max) {
        for (int step = 1; step <= max; step++) {
            BlockPos pos = from.relative(direction, step);
            if (!isThere(level, pos, pos) || !kind.test(level.getBlockState(pos))) {
                return step - 1;
            }
        }
        return max;
    }

    /**
     * The state a shell block wears while the structure stands, or loose again: {@code FORMED}
     * already set, and whatever else a controller's shell shows (the tap's coil).
     */
    protected BlockState shellState(Structure box, BlockPos pos, BlockState state, boolean formed) {
        return state;
    }

    /** Casing, a hatch or a controller: what a wall is made of. */
    public boolean isShell(BlockState state) {
        return isWall(state) || state.getBlock() instanceof MultiblockControllerBlock;
    }

    /** Casing, or a hatch or an add-on this machine takes: what a wall is whole with. */
    protected final boolean isWall(BlockState state) {
        return isCasing(state) || takesInItsWall(state.getBlock());
    }

    /** Whether the wall is whole with this block at this place of it. */
    protected boolean isWallAt(BlockPos min, BlockPos max, BlockPos pos, BlockState state) {
        return isWall(state);
    }

    /** Whether a player may put this hatch or add-on into its wall. */
    public final boolean letsIn(Block held) {
        return isBuiltOfBlocks() && takesInItsWall(held);
    }

    /** Whether this is a hatch or an add-on, and one that may stand in this machine's wall where a casing would. */
    public final boolean takesInItsWall(Block block) {
        return block instanceof HatchBlock hatch && acceptsHatch(hatch.kind(), hatch.direction())
                || block instanceof AddOnBlock addOn && acceptsAddOn(addOn);
    }

    /** Whether this machine has a use for an add-on. */
    public boolean acceptsAddOn(AddOnBlock addOn) {
        return false;
    }

    private void attach(Level level, Structure found) {
        clearHatches();
        for (BlockPos pos : found.hatches()) {
            if (!(level.getBlockEntity(pos) instanceof HatchBlockEntity hatch)) {
                continue;
            }
            if (worksForAnother(hatch)) {
                takenHatches.add(hatch);
            } else {
                hatch.attach(worldPosition);
                sortHatch(hatch);
            }
        }
        markShell(level, found, true);
        // A hatch swapped for a better one is the same structure at the same positions: the
        // walk finds nothing changed, so what the hatches lend is added up here, every time.
        if (sumHatchBonuses(level, found)) {
            applyUpgrades();
        }
    }

    /**
     * Whether a hatch in a wall two boxes share works for the other one: it goes on doing so while that one stands. While the
     * chunk with the other controller is not there it does too: whichever box loaded first took it from the other.
     */
    private boolean worksForAnother(HatchBlockEntity hatch) {
        if (waitsForItsController(hatch)) {
            return true;
        }
        MultiblockControllerBlockEntity other = hatch.controller();
        return other != null && other != this && other.structure != null && other.structure.hatches().contains(hatch.getBlockPos());
    }

    private boolean waitsForItsController(HatchBlockEntity hatch) {
        return isAwayWith(hatch.lastController(), hatch.getBlockPos());
    }

    /** Whether the controller a part of the wall names is another one whose chunk is not there now. */
    protected final boolean isAwayWith(@Nullable BlockPos at, BlockPos part) {
        // Farther off than any box is long, it is a place out of a copied block, and nobody's.
        return at != null && !at.equals(worldPosition) && level != null && !LiveChunks.isThere(level, at)
                && at.distManhattan(part) <= 3 * LONGEST_SAVED;
    }

    /** Whether a hatch it had to leave to another box names a controller in this chunk. */
    protected boolean leftAHatchTo(ChunkPos chunk) {
        for (HatchBlockEntity hatch : takenHatches) {
            BlockPos at = hatch.lastController();
            if (at != null && chunk.equals(new ChunkPos(at))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The hatch at a place of the box, if it works for this box and not for the one behind the same wall.
     * One whose chunk is not there is passed over.
     */
    private @Nullable HatchBlockEntity ownHatch(Level level, BlockPos pos) {
        HatchBlockEntity hatch = LiveChunks.entityAt(level, pos, HatchBlockEntity.class);
        return hatch != null && hatch.worksFor(worldPosition) ? hatch : null;
    }

    /** @param next what stands now: a hatch that is in it too is not let go of, or a reporting one would flash its signal off and on */
    private void detach(Level level, Structure old, @Nullable Structure next) {
        for (BlockPos pos : old.hatches()) {
            if (next != null && next.hatches().contains(pos)) {
                continue;
            }
            HatchBlockEntity hatch = LiveChunks.entityAt(level, pos, HatchBlockEntity.class);
            if (hatch != null) {
                hatch.detach(worldPosition);
            }
        }
        markShell(level, old, false);
        clearHatches();
        sumHatchBonuses(level, null);
        // A box in the same wall takes the hatches and the blocks of it that this one has just let go of.
        lookAgain(level, controller -> controller != this && controller.structure != null && controller.structure.touches(old));
    }

    /** Puts an item or fluid hatch on the list its kind and direction belong to; the views read those lists. */
    private void sortHatch(HatchBlockEntity hatch) {
        boolean in = hatch.direction() == HatchDirection.INPUT;
        List<HatchBlockEntity> group = switch (hatch.kind()) {
            case ITEM -> in ? itemInputHatches : itemOutputHatches;
            case FLUID -> in ? fluidInputHatches : fluidOutputHatches;
            case ENERGY -> {
                energyHatches++;
                yield null;
            }
            case REDSTONE -> null;
        };
        if (group != null) {
            group.add(hatch);
        }
    }

    private void clearHatches() {
        itemInputHatches.clear();
        itemOutputHatches.clear();
        fluidInputHatches.clear();
        fluidOutputHatches.clear();
        energyHatches = 0;
        takenHatches.clear();
    }

    /**
     * How many hatches in its walls work for the machine on the other side: in a wall two boxes share, a hatch
     * is the first one's, and the player has to be shown that the other multiblock does not work because of it.
     */
    public int takenHatches() {
        return takenHatches.size();
    }

    /**
     * A box that stands still while a hatch it has no other of works for its neighbour says so, when that
     * hatch could be why it stands.
     */
    @Override
    public Halt halt() {
        Halt why = super.halt();
        return takenHatches.stream().anyMatch(hatch -> !hasHatch(hatch.kind(), hatch.direction()) && couldEndWith(why, hatch.kind(), hatch.direction()))
                ? Halt.HATCH_TAKEN : why;
    }

    /**
     * Whether a box could stand still for this reason because it has no hatch of this kind. It never works without a
     * hatch for its power, whatever else is wrong. An input hatch could hold what it waits for. An output hatch is
     * missed only by what has just been made, and that reason names the hatch.
     */
    public static boolean couldEndWith(Halt why, HatchKind kind, HatchDirection direction) {
        boolean in = direction == HatchDirection.INPUT;
        return switch (why) {
            case NONE, REDSTONE, NOT_FORMED, HATCH_TAKEN -> false;
            case NO_INPUT, NO_RECIPE, TOO_LITTLE, INGREDIENT_MISSING, NO_FUEL, NO_MUD, NO_ITEM_INPUT_HATCH, NO_FLUID_INPUT_HATCH ->
                    kind == HatchKind.ENERGY || in && kind != HatchKind.REDSTONE;
            case NO_ITEM_OUTPUT_HATCH -> kind == HatchKind.ENERGY || !in && kind == HatchKind.ITEM;
            case NO_FLUID_OUTPUT_HATCH -> kind == HatchKind.ENERGY || !in && kind == HatchKind.FLUID;
            default -> kind == HatchKind.ENERGY;
        };
    }

    /** Whether an item or fluid hatch going this way stands in the wall now. */
    protected final boolean hasHatch(HatchKind kind, HatchDirection direction) {
        boolean in = direction == HatchDirection.INPUT;
        return switch (kind) {
            case ITEM -> !(in ? itemInputHatches : itemOutputHatches).isEmpty();
            case FLUID -> !(in ? fluidInputHatches : fluidOutputHatches).isEmpty();
            case ENERGY -> energyHatches > 0;
            case REDSTONE -> structure != null && !structure.redstoneHatches().isEmpty();
        };
    }

    /** What a generator whose buffer is full waits for: an energy hatch, when it has none to give through. */
    protected final Halt whyFull() {
        return energyHatches > 0 ? Halt.BUFFER_FULL : Halt.NO_ENERGY_HATCH;
    }

    /** What a machine that could not pay waits for: an energy hatch, when it has none to be paid through. */
    protected final Halt whyUnpaid() {
        return energyHatches > 0 ? Halt.NO_POWER : Halt.NO_ENERGY_HATCH;
    }

    /**
     * Why no recipe covers what the input hatches hold: no hatch to hold it, nothing in them, too little of a recipe's
     * ingredients, one of them not there at all, or nothing a recipe takes. Asked only by a tick on its way to sleep.
     */
    protected final Halt whyNothingMatches(MultiblockRecipeInput input, Supplier<Shortfall> nearest) {
        if (itemInputHatches.isEmpty() && fluidInputHatches.isEmpty()) {
            if (acceptsHatch(HatchKind.ITEM, HatchDirection.INPUT)) {
                return Halt.NO_ITEM_INPUT_HATCH;
            }
            if (acceptsHatch(HatchKind.FLUID, HatchDirection.INPUT)) {
                return Halt.NO_FLUID_INPUT_HATCH;
            }
        }
        // Every result of a machine with no fluid door is an item: without that door nothing runs.
        if (acceptsHatch(HatchKind.ITEM, HatchDirection.OUTPUT) && !acceptsHatch(HatchKind.FLUID, HatchDirection.OUTPUT)
                && itemOutputHatches.isEmpty()) {
            return Halt.NO_ITEM_OUTPUT_HATCH;
        }
        if (input.holdsNothing()) {
            return Halt.NO_INPUT;
        }
        shortfall = nearest.get();
        if (shortfall.missing() == 0) {
            return shortfall.someOfEach() ? Halt.TOO_LITTLE : Halt.NO_RECIPE;
        }
        // Where no hatch could take what is missing, the hatch is what to bring first.
        if (shortfall.isFluid() && fluidInputHatches.isEmpty()) {
            return Halt.NO_FLUID_INPUT_HATCH;
        }
        return !shortfall.isFluid() && itemInputHatches.isEmpty() ? Halt.NO_ITEM_INPUT_HATCH : Halt.INGREDIENT_MISSING;
    }

    /** What it lacks and for what, while it stands still for {@link Halt#INGREDIENT_MISSING}. */
    public Shortfall shortfall() {
        return halt() == Halt.INGREDIENT_MISSING ? shortfall : Shortfall.NOTHING_FITS;
    }

    /**
     * Why what is made, or would be, goes nowhere: a door one of its results has not got, a Filter
     * in every one of its doors that keeps it in, or no room behind them.
     */
    protected final Halt whyNoRoom(List<ItemStack> items, List<FluidStack> fluids) {
        if (!items.isEmpty() && itemOutputHatches.isEmpty()) {
            return Halt.NO_ITEM_OUTPUT_HATCH;
        }
        if (!fluids.isEmpty() && fluidOutputHatches.isEmpty()) {
            return Halt.NO_FLUID_OUTPUT_HATCH;
        }
        return items.stream().allMatch(outputItems::lets) && fluids.stream().allMatch(outputTanks::lets)
                ? Halt.NO_ROOM : Halt.FILTERED;
    }

    /** A structure's ways out are its hatches': what each output hatch that brings things out itself has past its open faces. */
    @Override
    protected void waysOut(ItemStack made, WayOut<IItemHandler> way) {
        if (level instanceof ServerLevel server) {
            for (int at = 0; at < itemOutputHatches.size(); at++) {
                HatchBlockEntity hatch = itemOutputHatches.get(at);
                if (hatch.isThere() && !hatch.waysOut(server, this, made, way)) {
                    return;
                }
            }
        }
    }

    @Override
    protected void waysOut(FluidStack made, WayOut<IFluidHandler> way) {
        if (level instanceof ServerLevel server) {
            for (int at = 0; at < fluidOutputHatches.size(); at++) {
                HatchBlockEntity hatch = fluidOutputHatches.get(at);
                if (hatch.isThere() && !hatch.waysOut(server, this, made, way)) {
                    return;
                }
            }
        }
    }

    /** One product out of the structure: into what stands past its output hatches, then into their slots; what is left comes back. */
    protected final ItemStack bringOut(ItemStack made) {
        ItemStack left = handOn(made);
        return left.isEmpty() ? ItemStack.EMPTY : outputItems.lay(left);
    }

    protected final FluidStack bringOut(FluidStack made) {
        FluidStack left = handOn(made);
        return left.copyWithAmount(left.getAmount() - outputTanks.fill(left, IFluidHandler.FluidAction.EXECUTE));
    }

    /**
     * How many operations, {@code upTo} at most, have a place for everything they make. That is the room in the output hatches,
     * whatever stands past them: a lot is as large as the hatches' grade says, and what a neighbour takes back of its word still has
     * a slot to lie in. Only when they have none for a single operation are the neighbours asked, and what one of them takes needs no
     * slot. A lot begun on their word that they break keeps what it owes, as any finished lot does.
     */
    protected final int roomFor(List<ItemStack> results, int upTo) {
        int here = outputItems.roomFor(results, upTo);
        if (here > 0 || upTo <= 0) {
            return here;
        }
        List<ItemStack> kept = new ArrayList<>();
        int room = upTo;
        for (ItemStack result : results) {
            int each = Math.max(1, result.getCount());
            int most = (int) Math.min(upTo, outputItems.capacity() / each);
            int taken = most <= 0 ? 0 : wouldTake(result.copyWithCount(each * most)) / each;
            if (taken <= 0) {
                kept.add(result);
            } else {
                room = Math.min(room, taken);
            }
        }
        return kept.size() == results.size() ? 0 : outputItems.roomFor(kept, room);
    }

    /** Adds up what the energy hatches of a structure lend the buffer; true when the sum changed. */
    private boolean sumHatchBonuses(Level level, @Nullable Structure box) {
        long energyLent = 0;
        if (box != null && takesLentEnergy()) {
            for (BlockPos pos : box.hatches()) {
                HatchBlockEntity hatch = ownHatch(level, pos);
                energyLent = LongMath.saturatedAdd(energyLent, hatch == null ? 0 : hatch.energyBonus());
            }
        }
        boolean changed = energyLent != hatchEnergyBonus;
        hatchEnergyBonus = energyLent;
        return changed;
    }

    /** The buffer the box earns, plus what the energy hatches in its shell lend. */
    @Override
    protected void applyUpgrades() {
        super.applyUpgrades();
        if (hatchEnergyBonus > 0) {
            long capacity = energy.capacity() + Math.min(hatchEnergyBonus, Long.MAX_VALUE - energy.capacity());
            energy.setLimits(capacity, energy.getMaxReceive(), energy.getMaxExtract());
        }
    }

    /** FE the energy hatches in the shell lend the buffer. */
    public long hatchEnergyBonus() {
        return hatchEnergyBonus;
    }

    /**
     * Sets or clears {@code formed} on every shell block. Clients only, and no neighbour updates:
     * a look is not a change, and a wall of casings telling each other about it would set every
     * controller in reach walking its box again.
     */
    private void markShell(Level level, Structure box, boolean formed) {
        Shape shape = shapeOf(box.min(), box.max());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < shape.size(); i++) {
            byte need = shape.needs()[i];
            boolean inside = need == Requirement.INTERIOR.ordinal();
            if (inside && interiorBlocks().isEmpty()) {
                continue;
            }
            cursor.set(shape.positions()[i]);
            if (!LiveChunks.isThere(level, cursor)) {
                continue;
            }
            BlockState state = level.getBlockState(cursor);
            if (!state.hasProperty(MultiblockCasingBlock.FORMED) || inside && !interiorPart(state)) {
                continue;
            }
            BlockPos pos = cursor.immutable();
            BlockState marked = shellState(box, pos, state.setValue(MultiblockCasingBlock.FORMED, formed), formed);
            if (marked != state) {
                level.setBlock(pos, marked, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (structure != null) {
            tag.put(KEY_STRUCTURE, structure.save());
        }
        // A copy: the tag keeps the array it is handed, and the chunk is written on another thread later.
        tag.putIntArray(KEY_PREVIEW, preview.clone());
        if (halfDown != null) {
            tag.putLongArray(KEY_HALF_DOWN, corners(halfDown));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        // Before the chassis loads: it sizes the buffer from the interior, and then fills it.
        structure = tag.contains(KEY_STRUCTURE, Tag.TAG_COMPOUND) ? stillHere(Structure.load(tag.getCompound(KEY_STRUCTURE))) : null;
        int[] savedPreview = tag.getIntArray(KEY_PREVIEW);
        if (savedPreview.length == preview.length) {
            System.arraycopy(savedPreview, 0, preview, 0, preview.length);
        }
        halfDown = between(tag.getLongArray(KEY_HALF_DOWN));
        super.loadAdditional(tag, registries);
    }

    private static long[] corners(Structure box) {
        return new long[] {box.min().asLong(), box.max().asLong()};
    }

    private @Nullable Structure between(long[] corners) {
        return corners.length == 2 ? stillHere(new Structure(BlockPos.of(corners[0]), BlockPos.of(corners[1]), List.of(), List.of())) : null;
    }

    /** Twice what any config allows a box to be long: a longer one was never built, and to walk it would hold the world up. */
    private static final int LONGEST_SAVED = 64;

    /** A saved box this controller is in; null for one that it was carried away from with all it had, and for one no save of ours holds. */
    protected final @Nullable Structure stillHere(Structure saved) {
        return saved.contains(worldPosition) && Math.max(saved.sizeX(), Math.max(saved.sizeY(), saved.sizeZ())) <= LONGEST_SAVED ? saved : null;
    }

    /**
     * A formed box: its two corners, and where the hatches are.
     *
     * @param min    the corner with the smallest coordinates, a casing
     * @param max    the corner with the largest, also a casing
     * @param addOns where the add-ons are ({@link AddOnBlock})
     */
    public record Structure(BlockPos min, BlockPos max, List<BlockPos> hatches, List<BlockPos> redstoneHatches, List<BlockPos> addOns) {
        private static final String KEY_MIN = "Min";
        private static final String KEY_MAX = "Max";
        private static final String KEY_HATCHES = "Hatches";
        private static final String KEY_REDSTONE = "Redstone";
        private static final String KEY_ADD_ONS = "AddOns";

        /** A box without an add-on in its walls. */
        public Structure(BlockPos min, BlockPos max, List<BlockPos> hatches, List<BlockPos> redstoneHatches) {
            this(min, max, hatches, redstoneHatches, List.of());
        }

        public int sizeX() {
            return max.getX() - min.getX() + 1;
        }

        public int sizeY() {
            return max.getY() - min.getY() + 1;
        }

        public int sizeZ() {
            return max.getZ() - min.getZ() + 1;
        }

        /** Blocks inside the shell. */
        public int interior() {
            return (sizeX() - 2) * (sizeY() - 2) * (sizeZ() - 2);
        }

        /** Inside the box, shell included. */
        public boolean contains(BlockPos pos) {
            return within(min, max, 0, pos);
        }

        /** Whether the other is the same box, whatever hatches are in its walls. */
        public boolean spansTheSameAs(Structure other) {
            return min.equals(other.min) && max.equals(other.max);
        }

        /** Whether the two have a block in common. */
        public boolean touches(Structure other) {
            return min.getX() <= other.max.getX() && max.getX() >= other.min.getX()
                    && min.getY() <= other.max.getY() && max.getY() >= other.min.getY()
                    && min.getZ() <= other.max.getZ() && max.getZ() >= other.min.getZ();
        }

        /** Whether a position inside the box is part of its shell rather than its interior. */
        public static boolean onSurface(BlockPos min, BlockPos max, BlockPos pos) {
            return pos.getX() == min.getX() || pos.getX() == max.getX()
                    || pos.getY() == min.getY() || pos.getY() == max.getY()
                    || pos.getZ() == min.getZ() || pos.getZ() == max.getZ();
        }

        /** The outer size as a player would say it: {@code 5×7×5}. */
        public String describe() {
            return Numbers.sides(sizeX(), sizeY(), sizeZ());
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong(KEY_MIN, min.asLong());
            tag.putLong(KEY_MAX, max.asLong());
            tag.putLongArray(KEY_HATCHES, hatches.stream().mapToLong(BlockPos::asLong).toArray());
            tag.putLongArray(KEY_REDSTONE, redstoneHatches.stream().mapToLong(BlockPos::asLong).toArray());
            if (!addOns.isEmpty()) {
                tag.putLongArray(KEY_ADD_ONS, addOns.stream().mapToLong(BlockPos::asLong).toArray());
            }
            return tag;
        }

        public static Structure load(CompoundTag tag) {
            return new Structure(BlockPos.of(tag.getLong(KEY_MIN)), BlockPos.of(tag.getLong(KEY_MAX)),
                    positions(tag.getLongArray(KEY_HATCHES)), positions(tag.getLongArray(KEY_REDSTONE)),
                    positions(tag.getLongArray(KEY_ADD_ONS)));
        }

        private static List<BlockPos> positions(long[] packed) {
            return Arrays.stream(packed).mapToObj(BlockPos::of).toList();
        }
    }
}
