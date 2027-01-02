package dev.symo.actualgenerators.generator;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LeftAlone;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.menu.PhotovoreMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModTags;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * A block that grazes on light.
 *
 * <p>It reaches out for placed light sources, eats the nearest one, and turns it into FE by how
 * brightly it burned. Nothing is piped in: the fuel is whatever you lit the room with, which is
 * the whole joke — plant one carelessly and it will quietly clear your torches, and then the room
 * fills with something else.
 *
 * <p>What counts as food is the {@code photovore_food} block tag, not "anything that emits
 * light". A whitelist keeps it from eating beacons, portals, lava or fire — fire in particular
 * would regrow off netherrack forever and turn this into a free generator.
 *
 * <p>Finding food is the one thing here that cannot be event driven: nothing notifies a block
 * that a torch went up six blocks away. So the search is a poll, and it is fenced in on three
 * sides — it only runs when the machine has eaten everything it knew about, only when there is
 * room in the buffer for more power, and never more often than {@code scanIntervalTicks}. What it
 * finds is cached and worked through one meal at a time, so a scan is rare rather than routine.
 *
 * <p>A meal is a block broken in the world, so it asks first, as the player who placed the
 * machine would ({@link #mayEat}): a torch in a claim its placer may not break stays lit, and so
 * does one under spawn protection.
 */
public class PhotovoreBlockEntity extends MachineBlockEntity implements MenuProvider {
    private static final String KEY_PROGRESS = "Progress";
    private static final String KEY_PLACER = "Placer";
    private static final String KEY_OWED = "Owed";
    /** The name the placer's stand-in carries when the claim mods look at who is breaking. */
    private static final String STAND_IN_NAME = "[Photovore]";

    /** Bounds both the memory this holds and the work of sorting a scan's results. */
    private static final int MAX_REMEMBERED = 32;

    @NotSaved("the larder: an empty one is found again by the first scan")
    private final List<BlockPos> food = new ArrayList<>();
    private int progress;
    /** What the last meal is worth and the buffer had no room for; a rich one can be worth more than the whole buffer. */
    private long owed;
    @NotSaved("a load scans at once")
    private long nextScanTick;
    @NotSaved("a claim is asked again after a load")
    private final LeftAlone refused = new LeftAlone();
    /** Whether the last sweep found anything, which is what decides if the next one may be immediate. */
    @NotSaved("says only whether the next scan may come at once, and a load scans at once")
    private boolean foundLast;
    /** Whether the last scan found a light that its Filter keeps. */
    @NotSaved("for the reason a scan gives when it finds none")
    private boolean turnedDown;
    /** Who placed it; its meals are asked for in that player's name. Null for one no player placed. */
    @Nullable
    private UUID placer;

    public PhotovoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHOTOVORE.get(),
                pos,
                state,
                () -> ServerConfig.valueOr(ServerConfig.PHOTOVORE_CAPACITY, 50_000),
                () -> ServerConfig.valueOr(ServerConfig.PHOTOVORE_TRANSFER, 500),
                defaultSides());
    }

    /** Power out of every face; it moves no items. */
    private static SideConfig defaultSides() {
        return SideConfig.power(IoMode.OUTPUT);
    }

    // ------------------------------------------------------------------ work

    @Override
    protected int baseEnergyPerTick() {
        // Meals pay in a lump when they finish, so there is no meaningful per-tick rate.
        return 0;
    }

    /**
     * What one block is worth before the ramp and the speed penalty: its light level, times the FE
     * a light level pays, times what the pack says that block is worth.
     *
     * <p>Light alone cannot price food. A torch and a block of glowstone are one light level apart
     * and nothing like one crafting recipe apart, so the value ladder is two more block tags a
     * datapack owns: {@code photovore_food/rich} for the light a player farms and
     * {@code photovore_food/precious} for the light they hunt.
     */
    public static long worthOf(BlockState state) {
        return (long) state.getLightEmission() * energyPerLightLevel() * richnessPermille(state) / 1000;
    }

    /** What a block is worth over a plain light source, in thousandths. */
    public static int richnessPermille(BlockState state) {
        if (state.is(ModTags.Blocks.PHOTOVORE_FOOD_PRECIOUS)) {
            return ServerConfig.valueOr(ServerConfig.PHOTOVORE_PRECIOUS_PERMILLE, 12_000);
        }
        if (state.is(ModTags.Blocks.PHOTOVORE_FOOD_RICH)) {
            return ServerConfig.valueOr(ServerConfig.PHOTOVORE_RICH_PERMILLE, 4_000);
        }
        return 1_000;
    }

    public static int energyPerLightLevel() {
        return ServerConfig.valueOr(ServerConfig.PHOTOVORE_FE_PER_LIGHT_LEVEL, 300);
    }

    public int radius() {
        return ServerConfig.valueOr(ServerConfig.PHOTOVORE_RADIUS, 5);
    }

    public int baseGrazeTicks() {
        return ServerConfig.valueOr(ServerConfig.PHOTOVORE_GRAZE_TICKS, 200);
    }

    private int scanIntervalTicks() {
        return ServerConfig.valueOr(ServerConfig.PHOTOVORE_SCAN_INTERVAL_TICKS, 200);
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (owed > 0 && !energy.isFull()) {
            owed -= make(owed);
            changedWithin();
            if (owed > 0) {
                // What it ate goes on paying as fast as somebody draws it, and that is work.
                return true;
            }
        }
        if (energy.isFull()) {
            return stop(Halt.BUFFER_FULL);
        }

        findFoodIfDue(level, pos);
        if (food.isEmpty()) {
            progress = 0;
            return stop(whyNoLight());
        }

        // A share of the graze at the speed it runs now (MachineBlockEntity.WHOLE_OPERATION).
        progress += tickOf(baseGrazeTicks());
        if (progress < WHOLE_OPERATION) {
            changedWithin();
            return true;
        }

        int refusedBefore = refused.size();
        int earned = eat(level);
        if (earned <= 0) {
            // Refused every one it remembered: it goes on to the ones behind them, with the graze it has
            // done. Taken by somebody else: an empty larder like any other, and a look at the interval.
            foundLast = refused.size() > refusedBefore;
            progress = foundLast ? WHOLE_OPERATION : 0;
            return stop(whyNoLight());
        }
        progress = 0;
        owed = earned - make(earned);
        setChanged();
        return true;
    }

    private Halt whyNoLight() {
        return !refused.isEmpty() ? Halt.CLAIMED : turnedDown ? Halt.FILTER_LEAVES_NOTHING : Halt.NO_LIGHT;
    }

    // ------------------------------------------------------------------ its Filter

    @Override
    protected boolean takesAFilter() {
        return true;
    }

    /** What it had in mind was picked by the old one. */
    @Override
    protected void filterChanged() {
        food.clear();
        foundLast = false;
        nextScanTick = 0;
        turnedDown = false;
        super.filterChanged();
    }

    /** With its Filter out of the slot for a moment it would eat what that kept. */
    @Override
    protected boolean waitsWhileItIsSet() {
        return true;
    }

    /**
     * Eats up to a batch of remembered light sources and returns what they were worth.
     *
     * <p>Positions are re-checked here rather than every tick: a torch someone else took is
     * simply skipped, and the cost of noticing is paid once per meal instead of continuously.
     */
    private int eat(ServerLevel level) {
        int batch = maxBatch();
        long worth = 0;
        int eaten = 0;

        while (eaten < batch && !food.isEmpty()) {
            BlockPos target = food.remove(0);
            BlockState state = level.getBlockState(target);
            if (!isFood(state) || !filterLets(state, PadAction.IN) || !LiveChunks.isThereAround(level, target) || !mayEat(level, target, state)) {
                continue;
            }
            if (!level.destroyBlock(target, false)) {
                // Something keeps it where it is: a light that still stands was not eaten, and would be paid for again and again.
                refused.add(level.getGameTime(), target.asLong());
                continue;
            }
            worth += worthOf(state);
            eaten++;
        }

        if (worth <= 0) {
            return 0;
        }
        double scaled = worth * tuning().generatorEfficiency(totalSpeedMultiplier());
        return (int) Math.min(Integer.MAX_VALUE, Math.ceil(scaled));
    }

    /**
     * Whether its placer may break the block, asked through a stand-in carrying the placer's id
     * (one no player placed asks as NeoForge's own stand-in). A light another mod took down while
     * it was asked is no meal: that mod has paid for it already.
     */
    private boolean mayEat(ServerLevel level, BlockPos target, BlockState state) {
        FakePlayer standIn = placer == null ? FakePlayerFactory.getMinecraft(level)
                : FakePlayerFactory.get(level, new GameProfile(placer, STAND_IN_NAME));
        AsPlayer.Break answer = AsPlayer.breaking(level, standIn, GameType.SURVIVAL, target, state);
        if (answer == AsPlayer.Break.REFUSED) {
            refused.add(level.getGameTime(), target.asLong());
        }
        return answer == AsPlayer.Break.MINE;
    }

    /** Called when a player places it; its meals are asked for in their name from then on. */
    public void setPlacer(@Nullable UUID placer) {
        this.placer = placer;
        setChanged();
    }

    /** What one meal would earn right now, for the screen. */
    public int nextMealEnergy() {
        if (level == null || food.isEmpty()) {
            return 0;
        }
        int batch = maxBatch();
        long worth = 0;
        for (int i = 0; i < Math.min(batch, food.size()); i++) {
            BlockState state = level.getBlockState(food.get(i));
            if (isFood(state)) {
                worth += worthOf(state);
            }
        }
        double scaled = worth * tuning().generatorEfficiency(totalSpeedMultiplier());
        return (int) Math.min(Integer.MAX_VALUE, Math.ceil(scaled));
    }

    // ------------------------------------------------------------------ finding light

    /** Light sources it currently knows about. */
    public int foodInRange() {
        return food.size();
    }

    public int progress() {
        return progress;
    }

    /** How far the graze towards the next meal is, from 0 to 1, for the window's gauge. */
    public double grazeDone() {
        return shareDone(progress);
    }

    /**
     * Looks for light when there is none remembered.
     *
     * <p>The interval is what stops a machine in a dark room sweeping its cube every tick, and it
     * only applies after a sweep that found nothing. A larder that ran out because the machine ATE
     * it is looked at again at once: a fitted Photovore clears nine blocks every couple of seconds,
     * and making it wait out the poll each time left it idle half its life.
     */
    private void findFoodIfDue(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        if (!food.isEmpty() || (!foundLast && now < nextScanTick)) {
            return;
        }
        nextScanTick = now + scanIntervalTicks();
        scan(level, pos);
        foundLast = !food.isEmpty();
    }

    /** Sweeps the cube around the machine and remembers the nearest light, closest first. */
    private void scan(ServerLevel level, BlockPos origin) {
        refused.forgetOld(level.getGameTime());
        turnedDown = false;
        int radius = radius();
        List<BlockPos> found = new ArrayList<>();

        for (BlockPos candidate : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius),
                origin.offset(radius, radius, radius))) {
            if (candidate.equals(origin)) {
                continue;
            }
            BlockState state = level.getBlockState(candidate);
            if (!isFood(state) || refused.has(level.getGameTime(), candidate.asLong())) {
                continue;
            }
            if (filterLets(state, PadAction.IN)) {
                found.add(candidate.immutable());
            } else {
                turnedDown = true;
            }
        }

        found.sort(Comparator.comparingDouble(candidate -> candidate.distSqr(origin)));
        food.clear();
        food.addAll(found.subList(0, Math.min(found.size(), MAX_REMEMBERED)));
    }

    /**
     * A block is food if the pack says so, it is actually lit, and the config pays something for it: a light is not eaten for
     * nothing. Lava or another fluid that glows is none, whatever the pack says: what breaks it leaves it where it is.
     */
    public static boolean isFood(BlockState state) {
        return state.is(ModTags.Blocks.PHOTOVORE_FOOD) && worthOf(state) > 0 && !(state.getBlock() instanceof LiquidBlock);
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new PhotovoreMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(KEY_PROGRESS, progress);
        tag.putLong(KEY_OWED, owed);
        if (placer != null) {
            tag.putUUID(KEY_PLACER, placer);
        }
        // The remembered positions are a cache, not state -- they are rebuilt on the first tick.
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        progress = SavedCount.of(tag, KEY_PROGRESS);
        owed = SavedCount.ofLong(tag, KEY_OWED);
        placer = tag.hasUUID(KEY_PLACER) ? tag.getUUID(KEY_PLACER) : null;
    }
}
