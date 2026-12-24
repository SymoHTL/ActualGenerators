package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.menu.ArcPylonMenu;
import dev.symo.actualgenerators.network.ArcPayload;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModFluids;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * Throws arcs at the mobs in its area. An arc strikes the nearest one and jumps on from mob to
 * mob, weaker with every jump. Nobody it strikes knows whom to blame, so none comes for it or for
 * its placer. What dies drops as if the placer had killed it; the
 * drops go into its slots and the experience into its tank, as a liquid that a click drinks. What
 * lies in its area otherwise is not its own and stays there (Symo, 2026-12-23: "why tf does the
 * harvester collect dropped items?"); only what one of its dead dropped while its slots were full
 * is taken up once they have room.
 *
 * <p>Hostile mobs only until its button says all of them, and even then never a player, an animal
 * somebody owns, a mob with a name tag or a young animal.
 *
 * <p>Cost: one entity query of its area a second while there is nothing to strike, one or two an
 * arc while there is; no block is ever looked at.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public class ArcPylonBlockEntity extends AreaMachineBlockEntity {
    public static final int HOSTILE = 0;
    public static final int ALL = 1;
    private static final List<String> MODES = List.of("hostile", "all");

    private static final String KEY_ARCS = "Arcs";
    private static final String KEY_PROGRESS = "Progress";
    /** On an item one of its dead dropped and it had no room for: the position of the pylon it is for. */
    private static final String KEY_FELL_FOR = "actualgenerators:fell_for";
    /** What other mods write on an item that lies there and is not to be picked up; read, never written. */
    private static final String NOT_TO_BE_TAKEN = "PreventRemoteMovement";

    /** How long a player's hit makes a death that player's, the game's own number. */
    private static final int PLAYERS_KILL_TICKS = 100;
    /** Arcs drawn at most, and the ticks between two flashes: a fitted pylon strikes several times faster than anyone sees. */
    private static final int ARCS_SHOWN = 8;
    private static final int TICKS_BETWEEN_FLASHES = 4;
    private static final int FALLEN_WAIT = 12;
    /** The middle of the ball, above the bottom of the foot. */
    private static final double BALL_HEIGHT = 1.625;

    /** The pylon whose arcs are in the air: what dies meanwhile dies of them. Server thread only. */
    private static @Nullable ArcPylonBlockEntity striking;

    /** The arcs being charged, and what a tick of it costs; nought between two operations. */
    private int arcs;
    private int progress;

    @NotSaved("what does not fit lies in the area and is found there again")
    private boolean stuffed;
    @NotSaved("a second after a load it looks once for what it left lying")
    private boolean leftSome = true;
    @NotSaved("a second at most; nought until the first tick after a load")
    private long nextLook;
    @NotSaved("a claim is asked again after a load")
    private final Int2LongOpenHashMap refusedUntil = new Int2LongOpenHashMap();
    @NotSaved("a few ticks at most")
    private long nextFlash;

    public ArcPylonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARC_PYLON.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.PYLON_CAPACITY, 400_000),
                () -> ServerConfig.valueOr(ServerConfig.PYLON_TRANSFER, 5_000),
                SideConfig.of(IoMode.OUTPUT, IoMode.OUTPUT, IoMode.INPUT), 9, true);
        tank.setValidator(stack -> stack.is(ModFluids.LIQUID_EXPERIENCE.source().get()));
    }

    // ------------------------------------------------------------------ balance

    @Override
    protected int baseEnergyPerTick() {
        return EnergyTier.perTick(ServerConfig.PYLON_ENERGY_TIER, 2);
    }

    /** Ticks an arc takes at base speed. */
    public int baseTicks() {
        return ServerConfig.valueOr(ServerConfig.PYLON_TICKS, 20);
    }

    /** Millibuckets a point of experience is. */
    public static int experienceUnit() {
        return ServerConfig.valueOr(ServerConfig.PYLON_EXPERIENCE_MB, 20);
    }

    @Override
    protected int tankSize() {
        return (int) Math.min(Integer.MAX_VALUE, (long) ServerConfig.valueOr(ServerConfig.PYLON_TANK, 16_000) * maxBatch());
    }

    // ------------------------------------------------------------------ the area and the mode

    @Override
    protected WorkArea firstArea(Direction front) {
        return new WorkArea(5, 5, 5, 0, 0, 0);
    }

    @Override
    public List<String> modes() {
        return MODES;
    }

    @Override
    protected void startOver() {
        arcs = 0;
        progress = 0;
        refusedUntil.clear();
    }

    @Override
    protected String standInName() {
        return "[Arc Pylon]";
    }

    // ------------------------------------------------------------------ a tick

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (nextLook == 0) {
            // The entities of a chunk load after its blocks.
            lookLater(level, ServerConfig.valueOr(ServerConfig.AREA_COLLECT_TICKS, 20));
        } else if (leftSome && level.getGameTime() >= nextLook) {
            leftSome = takeUpItsOwn(level);
            stuffed = leftSome;
        }
        if (stuffed) {
            return stop(Halt.NO_ROOM);
        }
        FakePlayer placer = standIn(level);
        placer.setPos(ball().subtract(0, placer.getEyeHeight(), 0));
        // Lightning out of nowhere: with the stand-in named as whoever threw it, all it did not kill came for the ball.
        DamageSource arc = level.damageSources().lightningBolt();
        List<Mob> mobs = null;
        if (arcs == 0) {
            mobs = mobs(level, arc);
            if (mobs.isEmpty()) {
                return stop(whyNobody());
            }
            arcs = Math.min(maxBatch(), mobs.size());
            progress = 0;
            setChanged();
        }
        boolean paid = false;
        if (progress < WHOLE_OPERATION) {
            if (!pay(currentEnergyPerTick(arcs))) {
                return false;
            }
            paid = true;
            progress += tickOf(baseTicks());
            setChanged();
            if (progress < WHOLE_OPERATION) {
                return true;
            }
        }
        if (mobs == null) {
            mobs = mobs(level, arc);
        }
        if (mobs.isEmpty()) {
            // Charged, and nobody left to strike: it holds the charge for the next one.
            return paid || stop(whyNobody());
        }
        strike(level, mobs, placer, arc);
        arcs = 0;
        progress = 0;
        setChanged();
        return true;
    }

    private Halt whyNobody() {
        return refusedUntil.isEmpty() ? Halt.NO_TARGET : Halt.CLAIMED;
    }

    private Vec3 ball() {
        return Vec3.atBottomCenterOf(worldPosition).add(0, BALL_HEIGHT, 0);
    }

    /** Whom it may strike now, the nearest first. */
    private List<Mob> mobs(ServerLevel level, DamageSource arc) {
        long now = level.getGameTime();
        refusedUntil.int2LongEntrySet().removeIf(refused -> refused.getLongValue() <= now);
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, AABB.of(box()),
                mob -> isPrey(mob) && !mob.isInvulnerableTo(arc) && !refusedUntil.containsKey(mob.getId()));
        Vec3 ball = ball();
        mobs.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(ball)));
        return mobs;
    }

    private boolean isPrey(Mob mob) {
        return isNobodys(mob) && (mob instanceof Enemy || mode() == ALL && !mob.isBaby());
    }

    /** It lives, and has neither a name nor an owner. */
    private static boolean isNobodys(Mob mob) {
        return mob.isAlive() && !mob.hasCustomName() && !(mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null);
    }

    /** What an arc strikes unasked, here and out of an Arc Caster. */
    public static boolean isMonster(Mob mob) {
        return isNobodys(mob) && mob instanceof Enemy;
    }

    // ------------------------------------------------------------------ the arcs

    private void strike(ServerLevel level, List<Mob> mobs, FakePlayer placer, DamageSource arc) {
        List<List<Vector3f>> shown = new ArrayList<>();
        List<Mob> left = new ArrayList<>(mobs);
        striking = this;
        try {
            for (int thrown = 0; thrown < arcs && !left.isEmpty(); thrown++) {
                List<Vector3f> path = throwOne(level, left, thrown, placer, arc);
                if (path.size() > 1 && shown.size() < ARCS_SHOWN) {
                    shown.add(path);
                }
            }
        } finally {
            striking = null;
        }
        if (stuffed) {
            // What fell cannot be picked up for half a second; until then it is no sign of room.
            lookLater(level, FALLEN_WAIT);
        }
        if (!shown.isEmpty() && level.getGameTime() >= nextFlash) {
            nextFlash = level.getGameTime() + TICKS_BETWEEN_FLASHES;
            PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(worldPosition), new ArcPayload(shown));
        }
    }

    /**
     * One arc, from the ball to a mob no earlier arc began with and on to the nearest one it has
     * not struck yet; where it went, for the picture. The claim is asked for every mob, as its
     * placer hitting it.
     */
    private List<Vector3f> throwOne(ServerLevel level, List<Mob> mobs, int first, FakePlayer placer, DamageSource arc) {
        List<Vector3f> path = new ArrayList<>();
        path.add(ball().toVector3f());
        List<Mob> open = new ArrayList<>(mobs);
        Mob next = open.get(first % open.size());
        float damage = ServerConfig.valueOr(ServerConfig.PYLON_DAMAGE, 10);
        float kept = ServerConfig.valueOr(ServerConfig.PYLON_KEPT_PER_JUMP, 800) / 1000.0F;
        for (int struck = 0; next != null && struck < ServerConfig.valueOr(ServerConfig.PYLON_MOBS_PER_ARC, 8); ) {
            open.remove(next);
            Vec3 at = next.getBoundingBox().getCenter();
            if (CommonHooks.onPlayerAttackTarget(placer, next)) {
                // Two arcs in one tick both count.
                next.invulnerableTime = 0;
                // Its placer's kill for what it drops, as a hit by a player leaves it.
                next.lastHurtByPlayer = placer;
                next.lastHurtByPlayerTime = PLAYERS_KILL_TICKS;
                next.hurt(arc, damage);
                path.add(at.toVector3f());
                damage *= kept;
                struck++;
            } else {
                refusedUntil.put(next.getId(),
                        level.getGameTime() + ServerConfig.valueOr(ServerConfig.AREA_REFUSED_TICKS, 1200));
                mobs.remove(next);
            }
            if (!next.isAlive()) {
                mobs.remove(next);
            }
            next = nearest(open, at);
        }
        return path;
    }

    private static @Nullable Mob nearest(List<Mob> open, Vec3 at) {
        Mob nearest = null;
        double best = Double.MAX_VALUE;
        for (Mob mob : open) {
            double far = mob.isAlive() ? mob.distanceToSqr(at) : Double.MAX_VALUE;
            if (far < best) {
                best = far;
                nearest = mob;
            }
        }
        return nearest;
    }

    // ------------------------------------------------------------------ what the dead leave

    /** Last of all: whatever another mod adds to the drops or takes off them has happened. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        if (striking != null && event.getEntity().level() == striking.level) {
            striking.take(event.getDrops().iterator());
        }
    }

    private void take(Iterator<ItemEntity> drops) {
        while (drops.hasNext()) {
            ItemEntity drop = drops.next();
            ItemStack left = ItemHandlerHelper.insertItemStacked(outputs, drop.getItem().copy(), false);
            if (left.isEmpty()) {
                drops.remove();
            } else {
                drop.setItem(left);
                drop.getPersistentData().putLong(KEY_FELL_FOR, worldPosition.asLong());
                stuffed = true;
                leftSome = true;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExperience(LivingExperienceDropEvent event) {
        if (striking != null && event.getEntity().level() == striking.level) {
            event.setDroppedExperience(event.getDroppedExperience() - striking.store(event.getDroppedExperience()));
        }
    }

    /** Points of experience into the tank, as many as it has room for; how many went. */
    private int store(int points) {
        int unit = experienceUnit();
        int fits = Math.min(Math.max(0, points), (tank.getCapacity() - tank.getFluidAmount()) / unit);
        if (fits > 0) {
            tank.fill(new FluidStack(ModFluids.LIQUID_EXPERIENCE.source().get(), fits * unit), IFluidHandler.FluidAction.EXECUTE);
        }
        return fits;
    }

    /**
     * What its own dead dropped while its slots were full, once a second at most and only while
     * some of it may lie there. True when something still has no room.
     */
    private boolean takeUpItsOwn(ServerLevel level) {
        lookLater(level, ServerConfig.valueOr(ServerConfig.AREA_COLLECT_TICKS, 20));
        boolean left = false;
        for (ItemEntity lying : level.getEntitiesOfClass(ItemEntity.class, AABB.of(box()), this::isItsOwn)) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(outputs, lying.getItem().copy(), false);
            if (rest.isEmpty()) {
                lying.discard();
            } else {
                left = true;
                lying.setItem(rest);
            }
        }
        return left;
    }

    private void lookLater(ServerLevel level, int ticks) {
        nextLook = level.getGameTime() + ticks;
    }

    private boolean isItsOwn(ItemEntity lying) {
        CompoundTag written = lying.getPersistentData();
        return lying.isAlive() && !lying.hasPickUpDelay() && lying.getTarget() == null
                && written.contains(KEY_FELL_FOR) && written.getLong(KEY_FELL_FOR) == worldPosition.asLong()
                && !written.getBoolean(NOT_TO_BE_TAKEN);
    }

    /** The whole tank as experience for whoever clicked it; false when there is not a point in it. */
    public boolean drink(Player player) {
        int points = tank.getFluidAmount() / experienceUnit();
        if (points <= 0) {
            return false;
        }
        tank.drain(points * experienceUnit(), IFluidHandler.FluidAction.EXECUTE);
        player.giveExperiencePoints(points);
        return true;
    }

    // ------------------------------------------------------------------ for its window and the tests

    /** The arcs being charged; nought between two operations. */
    public int arcs() {
        return arcs;
    }

    @Override
    public double progressFraction() {
        return shareDone(progress);
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ArcPylonMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(KEY_ARCS, arcs);
        tag.putInt(KEY_PROGRESS, progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        arcs = tag.getInt(KEY_ARCS);
        progress = tag.getInt(KEY_PROGRESS);
    }
}
