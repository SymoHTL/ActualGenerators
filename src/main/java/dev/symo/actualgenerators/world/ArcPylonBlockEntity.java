package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.WorldThing;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LeftAlone;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.WorldFilter;
import dev.symo.actualgenerators.menu.ArcPylonMenu;
import dev.symo.actualgenerators.network.ArcPayload;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import com.mojang.authlib.GameProfile;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Throws arcs at the mobs in its area. An arc strikes the nearest one and jumps on from mob to
 * mob, weaker with every jump. Nobody it strikes knows whom to blame, so none comes for it or for
 * its placer. What dies drops all that a player's kill does, and the kill is no player's: no
 * advancement and no statistic of its placer moves. The drops go into its slots and the experience
 * into its tank, as a liquid that a click drinks. What lies in its area otherwise is not its own
 * and stays there; only what one of its dead dropped while its slots were full
 * is taken up once they have room. A mob that takes its time to die, as many a large one of another
 * mod does, leaves its things to the pylon that struck it dead all the same. One that nothing hurts,
 * behind a shield or between two phases, is let be for a few seconds and does not keep the arcs busy.
 *
 * <p>Hostile mobs only until its button says otherwise: all mobs but young, owned and named ones;
 * everything, which is every mob and every player; or players only. A player it strikes may be the
 * one who placed it ("Nobody, me too"), but none in creative, and none at all while the server has
 * PvP off. What a player leaves lies on the ground, the experience too, as after any other death.
 *
 * <p>Cost: one entity query of its area a second while there is nothing to strike, one or two an
 * arc while there is; no block is ever looked at.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public class ArcPylonBlockEntity extends AreaMachineBlockEntity {
    public static final int HOSTILE = 0;
    public static final int ALL = 1;
    public static final int EVERYTHING = 2;
    public static final int PLAYERS = 3;
    /** Saved by name: a new one goes last. */
    private static final List<String> MODES = List.of("hostile", "all", "everything", "players");
    private static final String NAME = "[Arc Pylon]";
    /** Whose kills they are: a player who is nobody's account, for what only a player's kill drops. */
    private static final GameProfile NOBODY = new GameProfile(
            UUID.nameUUIDFromBytes("actualgenerators:arc_pylon".getBytes(StandardCharsets.UTF_8)), NAME);

    private static final String KEY_ARCS = "Arcs";
    private static final String KEY_PROGRESS = "Progress";
    /** On an item one of its dead dropped and it had no room for: the position of the pylon it is for. */
    private static final String KEY_FELL_FOR = "actualgenerators:fell_for";
    /** On a mob it struck dead that has not dropped anything yet: the position of the pylon it dies for. */
    private static final String KEY_DIES_FOR = "actualgenerators:dies_for";
    /** What other mods write on an item that lies there and is not to be picked up; read, never written. */
    private static final String NOT_TO_BE_TAKEN = "PreventRemoteMovement";

    /** How long a player's hit makes a death that player's, the game's own number. */
    private static final int PLAYERS_KILL_TICKS = 100;
    /** The same for one that is dead and still falling over: longer than any mob takes for it. */
    private static final int DYING_TICKS = 1_200;
    /** An arc with less harm left than this ends: a mob's health may be too large a number to be any less by it. */
    private static final float LEAST_HARM = 0.01F;
    /** So long it lets a mob be that took no harm from an arc. */
    private static final int UNHARMED_TICKS = 100;
    /** What a mob throws off as it is struck comes out of it no farther than this. */
    private static final double THROWN_OFF = 1.0;
    /** Arcs drawn at most, and the ticks between two flashes: a fitted pylon strikes several times faster than anyone sees. */
    private static final int ARCS_SHOWN = 8;
    /** So many of those a pylon strikes in a tick are heard. */
    public static final int CRIES_A_TICK = 4;
    private static final int TICKS_BETWEEN_FLASHES = 4;
    private static final int FALLEN_WAIT = 12;
    /** The middle of the ball, above the bottom of the foot. */
    private static final double BALL_HEIGHT = 1.625;

    /** The pylon whose arcs are in the air: what dies meanwhile dies of them. Server thread only. */
    private static @Nullable ArcPylonBlockEntity striking;
    /** The mob an arc goes through at this moment. */
    private static @Nullable Mob struck;
    /** The same, be it a mob or a player. */
    private static @Nullable LivingEntity hit;
    @NotSaved("how many cried out in the tick criedIn")
    private int cries;
    @NotSaved("goes with cries")
    private long criedIn;

    /** The arcs being charged, and what a tick of it costs; nought between two operations. */
    private int arcs;
    private int progress;

    @NotSaved("after a load the arc that was under way starts from the ball again")
    private @Nullable ArcUnderWay underWay;
    /** Arcs of this charge that are over: each begins with the next mob of those that stand there now. */
    @NotSaved("after a load they begin with the nearest mob again")
    private int over;
    @NotSaved("what does not fit lies in the area and is found there again")
    private boolean stuffed;
    @NotSaved("a second after a load it looks once for what it left lying")
    private boolean leftSome = true;
    @NotSaved("a second at most; nought until the first tick after a load")
    private long nextLook;
    @NotSaved("a claim is asked again after a load")
    private final LeftAlone refused = new LeftAlone();
    @NotSaved("a few seconds at most")
    private final LeftAlone unharmed = new LeftAlone();
    @NotSaved("a few ticks at most")
    private long nextFlash;
    /** Whether the last look found somebody its mode strikes and its Filter does not. */
    @NotSaved("for the reason a look gives when it finds nobody")
    private boolean turnedDown;

    public ArcPylonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARC_PYLON.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.PYLON_CAPACITY, 400_000),
                () -> ServerConfig.valueOr(ServerConfig.PYLON_TRANSFER, 5_000),
                SideConfig.of(IoMode.OUTPUT, IoMode.OUTPUT, IoMode.INPUT), GATHERED, true);
        tank.setValidator(stack -> stack.is(ModFluids.LIQUID_EXPERIENCE.source().get()));
    }

    // ------------------------------------------------------------------ balance

    @Override
    protected int baseEnergyPerTick() {
        return EnergyTier.perTick(ServerConfig.PYLON_ENERGY_TIER, 2);
    }

    /** Ticks an arc takes at base speed. */
    public int baseTicks() {
        return ServerConfig.valueOr(ServerConfig.PYLON_BASE_TICKS, 18);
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
        underWay = null;
        over = 0;
        refused.clear();
        unharmed.clear();
    }

    @Override
    protected String standInName() {
        return NAME;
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
        if (stuffed && !strikesPlayers()) {
            return stop(Halt.NO_ROOM);
        }
        FakePlayer placer = standIn(level);
        placer.setPos(ball().subtract(0, placer.getEyeHeight(), 0));
        // Lightning out of nowhere: with the stand-in named as whoever threw it, all it did not kill came for the ball.
        DamageSource arc = new ArcDamage(level.damageSources().lightningBolt().typeHolder(), null, null);
        List<LivingEntity> mobs = null;
        if (arcs == 0) {
            mobs = prey(level, arc);
            if (mobs.isEmpty()) {
                return stop(whyNobody(level));
            }
            arcs = Math.min(maxBatch(), mobs.size());
            progress = 0;
            over = 0;
            setChanged();
        }
        boolean paid = false;
        if (progress < WHOLE_OPERATION) {
            if (!pay(currentEnergyPerTick(arcs))) {
                return false;
            }
            paid = true;
            progress += tickOf(baseTicks());
            changedWithin();
            if (progress < WHOLE_OPERATION) {
                return true;
            }
        }
        if (mobs == null) {
            mobs = prey(level, arc);
        }
        if (mobs.isEmpty()) {
            if (underWay != null) {
                // An arc that has struck somebody waits for nobody.
                arcIsOver();
                return true;
            }
            // Charged, and nobody left to strike: it holds the charge for the next one.
            return paid || stop(whyNobody(level));
        }
        strike(level, mobs, placer, arc);
        return true;
    }

    /** On "Everything" it goes on at the players with full slots, and says all the same that they are full. */
    @Override
    public Halt halt() {
        Halt why = super.halt();
        return why == Halt.NONE && stuffed && mode() != PLAYERS ? Halt.NO_ROOM : why;
    }

    private boolean strikesPlayers() {
        return mode() == PLAYERS || mode() == EVERYTHING;
    }

    private Halt whyNobody(ServerLevel level) {
        if (stuffed && mode() == EVERYTHING) {
            return Halt.NO_ROOM;
        }
        if (mode() == PLAYERS && !level.getServer().isPvpAllowed()) {
            return Halt.PVP_OFF;
        }
        return !refused.isEmpty() ? Halt.CLAIMED : turnedDown ? Halt.FILTER_LEAVES_NOTHING : Halt.NO_TARGET;
    }

    private Vec3 ball() {
        return Vec3.atBottomCenterOf(worldPosition).add(0, BALL_HEIGHT, 0);
    }

    /** Whom it may strike now, the nearest first. */
    private List<LivingEntity> prey(ServerLevel level, DamageSource arc) {
        refused.forgetOld(level.getGameTime());
        unharmed.forgetOld(level.getGameTime());
        // With full slots it spares the mobs and no player: what a player leaves is not for its slots.
        Class<? extends LivingEntity> kind = mode() == PLAYERS || stuffed ? Player.class
                : mode() == EVERYTHING ? LivingEntity.class : Mob.class;
        boolean pvp = level.getServer().isPvpAllowed();
        turnedDown = false;
        List<LivingEntity> mobs = level.getEntitiesOfClass(LivingEntity.class, AABB.of(box()),
                mob -> kind.isInstance(mob) && isPrey(mob, pvp) && lets(mob.getType()) && !mob.isInvulnerableTo(arc)
                        && !refused.has(level.getGameTime(), mob.getId()) && !unharmed.has(level.getGameTime(), mob.getId()));
        Vec3 ball = ball();
        mobs.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(ball)));
        return mobs;
    }

    /** After its mode: what that spares a Filter does not bring back. A player is one kind like any other. */
    private boolean lets(EntityType<?> kind) {
        WorldFilter filter = worldFilter();
        Boolean known = filter.about(kind, PadAction.IN);
        boolean may = known != null ? known : filter.ask(kind, PadAction.IN, WorldThing.ofMob(kind));
        turnedDown |= !may;
        return may;
    }

    /** An armour stand is alive to the game, and neither a mob nor a player. */
    public boolean isPrey(LivingEntity one, boolean pvp) {
        if (one instanceof Player) {
            // For three seconds after they come into the world nothing hurts them. That is no claim's refusal.
            return pvp && one.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(one)
                    && !(one instanceof ServerPlayer player && player.spawnInvulnerableTime > 0);
        }
        return one instanceof Mob mob && (mode() == EVERYTHING ? mob.isAlive()
                : isNobodys(mob) && (mob instanceof Enemy || mode() == ALL && !mob.isBaby()));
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

    /** An arc between two of its jumps: whom it met, where it is, and the harm it still does. */
    private static final class ArcUnderWay {
        private final IntOpenHashSet met = new IntOpenHashSet();
        private Vec3 at;
        private float damage = ServerConfig.valueOr(ServerConfig.PYLON_DAMAGE, 10);
        private int struck;

        private ArcUnderWay(Vec3 ball) {
            at = ball;
        }
    }

    private void arcIsOver() {
        underWay = null;
        over++;
        arcs--;
        if (arcs == 0) {
            progress = 0;
        }
        setChanged();
    }

    /** As many arcs, and jumps of the last of them, as the tick has room for. The others wait for the next one. */
    private void strike(ServerLevel level, List<LivingEntity> mobs, FakePlayer placer, DamageSource arc) {
        List<List<Vector3f>> shown = new ArrayList<>();
        List<LivingEntity> left = new ArrayList<>(mobs);
        striking = this;
        try {
            while (arcs > 0 && !left.isEmpty() && hasWorkLeft(level)) {
                List<Vector3f> path = throwOne(level, left, placer, arc);
                if (path.size() > 1 && shown.size() < ARCS_SHOWN) {
                    shown.add(path);
                }
            }
        } finally {
            striking = null;
        }
        if (!shown.isEmpty() && level.getGameTime() >= nextFlash) {
            nextFlash = level.getGameTime() + TICKS_BETWEEN_FLASHES;
            PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(worldPosition), new ArcPayload(shown));
        }
        if (left.isEmpty()) {
            arcs = 0;
            progress = 0;
            underWay = null;
            setChanged();
        }
    }

    /**
     * One arc, from the ball to the next mob after the one the last arc began with and on to the nearest one it has
     * not struck yet; where it went, for the picture. The claim is asked for each of them, as its
     * placer hitting it. Where the tick's work is used up it stays where it is, and the next tick
     * takes it from there: its whole way is paid for.
     */
    private List<Vector3f> throwOne(ServerLevel level, List<LivingEntity> mobs, FakePlayer placer, DamageSource arc) {
        List<LivingEntity> open = new ArrayList<>(mobs);
        LivingEntity next;
        if (underWay == null) {
            underWay = new ArcUnderWay(ball());
            next = open.get(over % open.size());
        } else {
            open.removeIf(mob -> underWay.met.contains(mob.getId()));
            next = nearest(open, underWay.at);
        }
        ArcUnderWay one = underWay;
        List<Vector3f> path = new ArrayList<>();
        path.add(one.at.toVector3f());
        float kept = ServerConfig.valueOr(ServerConfig.PYLON_KEPT_PER_JUMP, 800) / 1000.0F;
        // Where a config lets nothing of it through a jump, or next to nothing, it ends there: the next mob is not one that cannot be harmed.
        while (next != null && one.damage >= LEAST_HARM && one.struck < ServerConfig.valueOr(ServerConfig.PYLON_MOBS_PER_ARC, 8)) {
            if (!hasWorkLeft(level)) {
                return path;
            }
            open.remove(next);
            one.met.add(next.getId());
            worked();
            one.at = next.getBoundingBox().getCenter();
            boolean may = CommonHooks.onPlayerAttackTarget(placer, next);
            if (may && strikes(level, next, arc, one.damage)) {
                path.add(one.at.toVector3f());
                one.damage *= kept;
                one.struck++;
            } else {
                if (may && next instanceof Mob) {
                    unharmed.addFor(UNHARMED_TICKS, level.getGameTime(), next.getId());
                } else {
                    refused.add(level.getGameTime(), next.getId());
                }
                mobs.remove(next);
            }
            if (!next.isAlive()) {
                mobs.remove(next);
            }
            next = nearest(open, one.at);
        }
        arcIsOver();
        return path;
    }

    private boolean strikes(ServerLevel level, LivingEntity next, DamageSource arc, float damage) {
        hit = next;
        try {
            return hits(level, next, arc, damage);
        } finally {
            hit = null;
        }
    }

    /**
     * A player's kill for what it drops, and nobody's: the stand-in has its placer's id, and with
     * it the advancements of the placer who is online.
     *
     * @return false where a player may not be hit by one here, and where a mob took no harm
     */
    private boolean hits(ServerLevel level, LivingEntity next, DamageSource arc, float damage) {
        FakePlayer nobody = FakePlayerFactory.get(level, NOBODY);
        // Two arcs in one tick both count.
        next.invulnerableTime = 0;
        if (next instanceof Player) {
            // A claim without PvP looks at the damage of one player by another, and at where both of them stand.
            nobody.setPos(ball());
            LivingEntity before = next.getLastHurtByMob();
            boolean hit = next.hurt(new ArcOfNobody(arc, nobody), damage);
            // Their wolves have nobody to go for here.
            next.setLastHurtByMob(before);
            return hit;
        }
        next.lastHurtByPlayer = nobody;
        next.lastHurtByPlayerTime = PLAYERS_KILL_TICKS;
        float before = next.getHealth() + next.getAbsorptionAmount();
        struck = (Mob) next;
        try {
            next.hurt(arc, damage);
        } finally {
            struck = null;
        }
        if (!next.isAlive()) {
            next.lastHurtByPlayer = nobody;
            next.lastHurtByPlayerTime = DYING_TICKS;
            next.getPersistentData().putLong(KEY_DIES_FOR, worldPosition.asLong());
            return true;
        }
        // Not what it answers: some take harm and say no, and one that resists all of it says yes. One that got up again has more.
        return next.getHealth() + next.getAbsorptionAmount() != before;
    }

    /** An arc as a player's, thrown from nowhere: no shield is turned to it. */
    private static final class ArcOfNobody extends ArcDamage {
        private ArcOfNobody(DamageSource arc, FakePlayer nobody) {
            super(arc.typeHolder(), null, nobody);
        }

        /** As the game words it for one struck by lightning in a fight: with a name, which its text for a player's lightning lacks. */
        @Override
        public Component getLocalizedDeathMessage(LivingEntity dead) {
            return Component.translatable("death.attack." + getMsgId() + ".player", dead.getDisplayName(),
                    ModBlocks.ARC_PYLON.get().getName());
        }
    }

    private static @Nullable LivingEntity nearest(List<LivingEntity> open, Vec3 at) {
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity mob : open) {
            double far = mob.isAlive() ? mob.distanceToSqr(at) : Double.MAX_VALUE;
            if (far < best) {
                best = far;
                nearest = mob;
            }
        }
        return nearest;
    }

    // ------------------------------------------------------------------ what the dead leave

    /**
     * The pylon whose arc this one dies of, now or a while ago, and whose is what it leaves: a player's things
     * stay with the player. A mob somebody else struck after that is no pylon's any more.
     */
    private static @Nullable ArcPylonBlockEntity catcherOf(LivingEntity dead) {
        if (dead instanceof Player || !(dead.level() instanceof ServerLevel level)) {
            return null;
        }
        if (striking != null) {
            return striking.level == level ? striking : null;
        }
        CompoundTag written = dead.getPersistentData();
        return written.contains(KEY_DIES_FOR) && dead.lastHurtByPlayer != null && NOBODY.getId().equals(dead.lastHurtByPlayer.getUUID())
                ? LiveChunks.entityAt(level, BlockPos.of(written.getLong(KEY_DIES_FOR)), ArcPylonBlockEntity.class) : null;
    }

    /** Last of all: whatever another mod adds to the drops or takes off them has happened. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        ArcPylonBlockEntity pylon = catcherOf(event.getEntity());
        if (pylon != null) {
            event.getDrops().removeIf(pylon::take);
        }
    }

    /** What a mob throws off by itself as it is struck, and is among no drops: many a mob of another mod does. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onThrownOff(EntityJoinLevelEvent event) {
        // The client of a game of one's own joins its items on a thread of its own.
        if (!event.getLevel().isClientSide() && striking != null && struck != null && event.getEntity() instanceof ItemEntity item && event.getLevel() == striking.level
                && struck.getBoundingBox().inflate(THROWN_OFF).contains(item.position())
                && !item.getPersistentData().contains(KEY_FELL_FOR) && !item.getPersistentData().getBoolean(NOT_TO_BE_TAKEN)
                && striking.take(item)) {
            event.setCanceled(true);
        }
    }

    /**
     * A pylon among many mobs strikes dozens of them in a tick, and every one cries out. A client plays some 250 sounds at a time: past that
     * nothing else is heard any more, and it writes two lines of its log for each. What is heard meanwhile from anywhere else is no cry.
     */
    @SubscribeEvent
    public static void onCry(PlayLevelSoundEvent.AtPosition event) {
        // A client has such events of its own, on a thread of its own.
        if (event.getLevel().isClientSide() || striking == null || hit == null || hit.level() != event.getLevel()
                || !hit.position().equals(event.getPosition())) {
            return;
        }
        if (striking.isOneTooMany(event.getLevel().getGameTime())) {
            event.setCanceled(true);
        }
    }

    private boolean isOneTooMany(long now) {
        if (now != criedIn) {
            criedIn = now;
            cries = 0;
        }
        return ++cries > CRIES_A_TICK;
    }

    /** Past the faces, then into the slots; what neither takes comes back. */
    private ItemStack bringIn(ItemStack stack) {
        return ItemHandlerHelper.insertItemStacked(outputs, handOn(stack), false);
    }

    /** Whether all of it went past the faces or into the slots; what did not lies on the ground for this pylon. */
    private boolean take(ItemEntity drop) {
        ItemStack left = bringIn(drop.getItem().copy());
        if (left.isEmpty()) {
            return true;
        }
        drop.setItem(left);
        drop.getPersistentData().putLong(KEY_FELL_FOR, worldPosition.asLong());
        stuffed = true;
        leftSome = true;
        if (level instanceof ServerLevel server) {
            // What fell cannot be picked up for half a second; until then it is no sign of room.
            lookLater(server, FALLEN_WAIT);
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExperience(LivingExperienceDropEvent event) {
        ArcPylonBlockEntity pylon = catcherOf(event.getEntity());
        if (pylon != null) {
            event.setDroppedExperience(event.getDroppedExperience() - pylon.store(event.getDroppedExperience()));
        }
    }

    /**
     * Points of experience past the faces and then into the tank, as many as go; how many went. The tank has to have room for one:
     * a neighbour that takes part of a point leaves the rest of it to the tank, and no point is halved.
     */
    private int store(int points) {
        int unit = experienceUnit();
        if (points <= 0 || tank.room() < unit) {
            return 0;
        }
        int offered = Math.min(points, Integer.MAX_VALUE / unit) * unit;
        FluidStack left = handOn(new FluidStack(ModFluids.LIQUID_EXPERIENCE.source().get(), offered));
        int gone = offered - left.getAmount();
        int kept = Math.min(left.getAmount(), tank.room());
        kept -= (gone + kept) % unit;
        if (kept > 0) {
            tank.fill(left.copyWithAmount(kept), IFluidHandler.FluidAction.EXECUTE);
        }
        return (gone + kept) / unit;
    }

    /**
     * What its own dead dropped while its slots were full, once a second at most and only while
     * some of it may lie there. True when something still has no room.
     */
    private boolean takeUpItsOwn(ServerLevel level) {
        lookLater(level, ServerConfig.valueOr(ServerConfig.AREA_COLLECT_TICKS, 20));
        boolean left = false;
        for (ItemEntity lying : level.getEntitiesOfClass(ItemEntity.class, AABB.of(box()), this::isItsOwn)) {
            ItemStack rest = bringIn(lying.getItem().copy());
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

    /** How far the pause between two arcs is, from 0 to 1. No arrow, as with the Photovore's graze: there is no work to be part of the way through. */
    public double pauseDone() {
        return shareDone(progress);
    }

    /** Both its blocks. */
    @Override
    public long[] shines() {
        return new long[]{worldPosition.asLong(), worldPosition.above().asLong()};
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
        arcs = SavedCount.of(tag, KEY_ARCS);
        progress = SavedCount.of(tag, KEY_PROGRESS);
    }
}
