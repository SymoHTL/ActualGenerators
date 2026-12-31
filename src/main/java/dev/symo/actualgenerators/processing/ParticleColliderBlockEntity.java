package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.CoilPiece;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.ParticleColliderMenu;
import dev.symo.actualgenerators.network.BeamPayload;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Particle Collider: a ring of Beam Tube under
 * arches of magnets, round to a small box with a strip of Detector where the beams meet
 * ({@code actualgenerators:colliding}). One, four or nine collisions at a time.
 *
 * <p>How fast the beam gets is the ring's size, 2, 7 or 14 TeV, and a recipe asks for a beam. A
 * faster ring than it asks for finishes it sooner by as much and draws as much more a tick, as a
 * hotter coil does in the Electric Blast Furnace, so a collision costs the same on any ring.
 *
 * <p><b>The magnets</b>: the beam they can hold climbs while they are driven, a minute from nothing to
 * the ring's top at full power. A tick it is not paid for it falls five times as fast, and below
 * what the lot asks for nothing collides until it is back; the lot waits in the machine and loses
 * nothing. With nothing to collide it falls for free, and nobody counts along: it is worked out
 * from the tick the magnets were last driven. This alone decides how long a lot takes.
 *
 * <p><b>The particle</b>, whose speed and the speed it is let in at are shown instead of a progress: a lot
 * of {@link #RIDE_TICKS} and more starts with a particle at
 * rest. It gains its speed over the first half of the lot's own time, never past what the magnets hold,
 * and the moment it has the speed its recipe asks for it is let in ({@link #inserted}); the rest of the
 * time is its way into the collision. It costs a lot no tick and no FE. After the last collision it
 * slows down as the magnets do. {@link #particle} is the window's gauge, Jade's and the pitch of the hum.
 */
public class ParticleColliderBlockEntity extends ShapedPlantBlockEntity {
    private static final String KEY_BEAM = "Beam";
    private static final String KEY_DRIVEN_AT = "DrivenAt";
    private static final String KEY_LOT_BEAM = "LotBeam";
    private static final String KEY_SPEED = "Speed";
    private static final String KEY_INSERTED = "Inserted";
    private static final int[] TOPS = {2, 7, 14};
    /** What a particle at rest sounds at, and what one at the speed of light would: the whole range the game plays. */
    public static final float SLOWEST_PITCH = 0.5F;
    public static final float FASTEST_PITCH = 2.0F;
    /**
     * The shortest lot whose particle starts from rest, in ticks: its insertion and its collision are then as far apart as
     * two strikes of one machine have to be. Shorter lots follow one another at full speed. No balance number, since the
     * ride takes no time of its own.
     */
    public static final int RIDE_TICKS = 2 * WorkSound.STRIKE_TICKS;
    /** Blocks from its box its light is told of. */
    private static final int SEEN_FROM = 96;

    /** Ticks of driving that are in the beam, up to the whole climb, as of {@link #drivenAt}. */
    private int beam;
    private long drivenAt;
    /** The beam the running lot asks for, in TeV. */
    private int lotBeam;
    /** The particle's speed as a share of light's, as of {@link #drivenAt}; what it has now is {@link #speedAt}. */
    private double speed;
    /** Whether the running lot's particle has had the speed its recipe asks for. */
    private boolean inserted;
    @NotSaved("said anew with the next beat")
    private @Nullable BeamNews shown;

    public ParticleColliderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PARTICLE_COLLIDER.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.COLLIDER_CAPACITY, 100_000_000L));
    }

    @Override
    public ChemicalRecipe.Kind recipeKind() {
        return ChemicalRecipe.Kind.COLLIDING;
    }

    @Override
    public int energyPerOperationTick() {
        return EnergyTier.perTick(ServerConfig.COLLIDER_ENERGY_TIER, 5);
    }

    @Override
    public PlantShape shape(int stop) {
        return PlantShape.ring(stop);
    }

    @Override
    public Block shellCasing() {
        return ModBlocks.EXTREME_TEMPERATURE_CASING.get();
    }

    @Override
    public Block ownBlock() {
        return ModBlocks.BEAM_MAGNET.get();
    }

    @Override
    protected Block blockOf(Part part) {
        return switch (part) {
            case TUBE -> ModBlocks.BEAM_TUBE.get();
            case DETECTOR -> ModBlocks.DETECTOR.get();
            default -> ownBlock();
        };
    }

    /** Items both ways: what collides and what comes of it. */
    @Override
    public boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return super.acceptsHatch(kind, direction) && kind != HatchKind.FLUID;
    }

    /** A block of the tube shows the beam on its way through: straight, or round to the next block of the ring. */
    @Override
    protected BlockState shellState(Structure box, BlockPos pos, BlockState state, boolean formed) {
        if (!state.hasProperty(CoilPiece.COIL)) {
            return state;
        }
        return state.setValue(CoilPiece.COIL, formed ? pieceAt(box, pos) : CoilPiece.NONE);
    }

    private CoilPiece pieceAt(Structure box, BlockPos pos) {
        boolean north = beamGoesTo(box, pos.north());
        boolean south = beamGoesTo(box, pos.south());
        boolean west = beamGoesTo(box, pos.west());
        boolean east = beamGoesTo(box, pos.east());
        if (north && south) {
            return CoilPiece.RING_Z;
        }
        if (west && east) {
            return CoilPiece.RING_X;
        }
        // Named for where the bend lies from the middle of the turn, as the corners of the tap's plate are.
        return north ? west ? CoilPiece.CORNER_SE : CoilPiece.CORNER_SW : west ? CoilPiece.CORNER_NE : CoilPiece.CORNER_NW;
    }

    private boolean beamGoesTo(Structure box, BlockPos pos) {
        Part part = partAt(box.min(), box.max(), pos);
        return part == Part.TUBE || part == Part.INSIDE;
    }

    // ------------------------------------------------------------------ the beam

    /** The fastest beam a ring of this stop gives, in TeV. */
    public static int topAt(int stop) {
        return Math.max(1, ServerConfig.tierValue(ServerConfig.COLLIDER_BEAM_TOPS, stop - 1, TOPS));
    }

    public static List<Integer> shippedTops() {
        return java.util.Arrays.stream(TOPS).boxed().toList();
    }

    private static int climb() {
        return ServerConfig.valueOr(ServerConfig.COLLIDER_CLIMB_TICKS, 1200);
    }

    /** How many times as fast the beam slows down as it climbs. */
    private static int fallFactor() {
        return ServerConfig.valueOr(ServerConfig.COLLIDER_FALL_FACTOR, 5);
    }

    /** Ticks of driving in the beam at a game time, what it lost since it was last driven taken off. */
    private int beamAt(long now) {
        long idle = Math.max(0, now - drivenAt - 1);
        return (int) Math.max(0, Math.min(beam, climb()) - idle * fallFactor());
    }

    /** The fastest beam this ring gives, in TeV. */
    public int top() {
        return topAt(stop());
    }

    // ------------------------------------------------------------------ the particle

    /** The speed a beam of this many ticks of driving holds. */
    private double held(int beamTicks) {
        return BeamSpeed.ofLight((double) beamTicks * topAt(stop()) / climb());
    }

    /** What is left of its speed at a game time once nothing is on its way into a collision: it runs out with the beam. */
    private double coastedTo(long now) {
        double lost = Math.max(0, now - drivenAt - 1) * (double) fallFactor() / climb();
        return Math.min(speed * Math.max(0, 1 - lost), held(beamAt(now)));
    }

    /** The particle's speed at a game time, if nothing drives it until then. */
    private double speedAt(long now) {
        return atWork() ? Math.min(speed, held(beamAt(now))) : coastedTo(now);
    }

    /** What the particle gains in a paid tick: from rest to the speed the lot asks for in half the lot's own time. */
    private double gain() {
        return 2.0 * BeamSpeed.ofLight(lotBeam) * tickOf(lotTicks) / WHOLE_OPERATION;
    }

    /** The particle's speed that many paid ticks after the last one. */
    private double speedAfter(int ticks) {
        double most = Math.min(BeamSpeed.ofLight(lotBeam), held(Math.min(climb(), beam + ticks)));
        return inserted ? most : Math.min(most, speed + ticks * gain());
    }

    /** How fast the particle is, and how fast it has to be to be let in. */
    public BeamSpeed particle() {
        double now = level == null ? 0 : speedAt(level.getGameTime());
        return new BeamSpeed(BeamSpeed.thousandths(now), atWork() ? BeamSpeed.thousandths(BeamSpeed.ofLight(lotBeam)) : 0,
                atWork() && inserted);
    }

    /**
     * Higher and faster the faster the particle is. The clip has a swell for every pass of it, so the pitch is its pace too. A
     * beat says the speed of the beat after it, since the client takes about that long to glide there: what is heard is what
     * the gauge shows.
     */
    @Override
    public WorkSound workSound() {
        double soon = level == null ? 0 : speedIn(WorkSound.BEAT_TICKS);
        return WorkSound.of(ModSounds.COLLIDER_BEAM, 0.5F).pitched((float) Mth.lerp(soon, SLOWEST_PITCH, FASTEST_PITCH));
    }

    /** The particle's speed so many ticks from now: driven on if it was driven in this tick, and else coasting. */
    private double speedIn(int ticks) {
        long now = level == null ? 0 : level.getGameTime();
        return drivenAt != now ? speedAt(now + ticks) : atWork() ? speedAfter(ticks) : speed;
    }

    // ------------------------------------------------------------------ what is seen of it

    /**
     * Said with every beat of the hum and with each of the two strikes, to everybody who may see the ring. The light goes on by itself
     * from one beat to the next, so it is told where the speed is going and how soon it is there.
     */
    private void show(ServerLevel level, BeamNews.What what) {
        Structure stands = structure();
        if (stands == null) {
            return;
        }
        double now = speedIn(0);
        double soon = speedIn(WorkSound.BEAT_TICKS);
        int in = WorkSound.BEAT_TICKS;
        while (in > 1 && speedIn(in - 1) == soon) {
            in--;
        }
        shown = new BeamNews((float) now, (float) soon, in, atWork() && inserted, ticksLeft(), what);
        Vec3 middle = soundPlace().at();
        PacketDistributor.sendToPlayersNear(level, null, middle.x, middle.y, middle.z, SEEN_FROM + soundPlace().near(),
                new BeamPayload(worldPosition, shown));
    }

    /** What those who see it were told last, or null. Read by the gametests, which have nobody who sees. */
    public @Nullable BeamNews shown() {
        return shown;
    }

    @Override
    protected void heard(ServerLevel level) {
        show(level, BeamNews.What.NOTHING);
    }

    /** It is heard slowing down: with nothing to collide, without power, or held by a signal. One that never slows down is not. */
    @Override
    protected boolean runsOn() {
        return isFormed() && level != null && fallFactor() > 0 && speedAt(level.getGameTime()) > 0;
    }

    @Override
    protected void delivered(ServerLevel level) {
        if (strike(ModSounds.COLLIDER_STRIKE, 1.0F, 1.0F)) {
            show(level, BeamNews.What.COLLISION);
        }
    }

    private boolean fastEnough(int beamTicks) {
        return (long) beamTicks * topAt(stop()) >= (long) lotBeam * climb();
    }

    /**
     * A ring rebuilt smaller round a batch it can no longer make draws nothing for it: the batch
     * waits for the ring it was started in, or comes back when the controller is broken.
     */
    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (isFormed() && atWork() && !reaches(lotBeam)) {
            return stop(about(Halt.RING_TOO_SMALL, lotBeam));
        }
        return super.tickWork(level, pos, state);
    }

    @Override
    protected boolean driven(ServerLevel level) {
        long now = level.getGameTime();
        beam = beamAt(now);
        speed = speedAfter(1);
        beam = Math.min(climb(), beam + 1);
        drivenAt = now;
        if (!inserted && speed >= BeamSpeed.ofLight(lotBeam)) {
            inserted = true;
            if (strike(ModSounds.COLLIDER_INSERT, 0.6F, 1.0F)) {
                show(level, BeamNews.What.INSERTION);
            }
        }
        return fastEnough(beam);
    }

    @Override
    public boolean reaches(int beam) {
        return beam <= topAt(stop());
    }

    /** What its hatches pull is what this ring reaches: they filled up with a larger one's recipe, and the ring stood. */
    @Override
    protected int intakeKey() {
        return topAt(stop());
    }

    @Override
    public int[] rateFor(int beam) {
        return beam <= 0 ? super.rateFor(beam) : new int[]{topAt(stop()), beam};
    }

    @Override
    protected void started(ChemicalRecipe recipe) {
        // Asked before the lot is in hand: what the last lot's particle has left.
        double left = level == null ? 0 : coastedTo(level.getGameTime());
        lotBeam = recipe.beam();
        boolean ride = duration() >= RIDE_TICKS;
        speed = ride ? 0 : left;
        // Handed on at full speed, lot after lot: nothing happens that could be heard.
        inserted = !ride && left >= BeamSpeed.ofLight(lotBeam);
        if (ride) {
            soundAnew();
        }
    }

    @Override
    protected List<RecipeHolder<ChemicalRecipe>> matching(ServerLevel level, MultiblockRecipeInput input) {
        return super.matching(level, input).stream().filter(holder -> reaches(holder.value().beam())).toList();
    }

    @Override
    protected Halt whyNothingToRun(ServerLevel level, MultiblockRecipeInput input) {
        int least = super.matching(level, input).stream().mapToInt(holder -> holder.value().beam()).min().orElse(0);
        return least > 0 ? about(Halt.RING_TOO_SMALL, least) : super.whyNothingToRun(level, input);
    }

    /** As long as the particle is slower than its recipe lets it in at: on its way up, or because the power was short. */
    @Override
    public Note note() {
        BeamSpeed particle = particle();
        return particle.insertion() > 0 && reaches(lotBeam) && particle.now() < particle.insertion() ? Note.BEAM_TOO_SLOW : Note.NONE;
    }

    @Override
    public int noteFirst() {
        return particle().insertion();
    }

    // ------------------------------------------------------------------ persistence and window

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(KEY_BEAM, beam);
        tag.putLong(KEY_DRIVEN_AT, drivenAt);
        tag.putInt(KEY_LOT_BEAM, lotBeam);
        tag.putDouble(KEY_SPEED, speed);
        tag.putBoolean(KEY_INSERTED, inserted);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        beam = SavedCount.of(tag, KEY_BEAM);
        drivenAt = tag.getLong(KEY_DRIVEN_AT);
        lotBeam = SavedCount.of(tag, KEY_LOT_BEAM);
        double saved = tag.getDouble(KEY_SPEED);
        speed = saved > 0 ? Math.min(saved, 1) : 0;
        // A ring saved before 2026-12-28 knew no particle. A batch under way in it was on its way into the collision, and a
        // particle let in has what the magnets hold on the next tick they drive it.
        inserted = tag.contains(KEY_INSERTED) ? tag.getBoolean(KEY_INSERTED) : progress > 0;
        drivenByNow();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        drivenByNow();
    }

    /**
     * Nothing drove the beam later than now, or before there was a world: the clock may have been set back since, or be another
     * world's, and it would hold for nothing till then, or for good where the ticks since are more than a long counts. Asked where it comes into the world, and where data is read into one that stands there.
     */
    private void drivenByNow() {
        if (level != null) {
            drivenAt = Math.max(0, Math.min(drivenAt, level.getGameTime()));
        }
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ParticleColliderMenu(containerId, playerInventory, this);
    }
}
