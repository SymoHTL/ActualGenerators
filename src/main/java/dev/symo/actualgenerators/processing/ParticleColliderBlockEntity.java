package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.hole.BlackHoles;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.AddOnBlock;
import dev.symo.actualgenerators.machine.multiblock.CoilPiece;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.ParticleColliderMenu;
import dev.symo.actualgenerators.network.BeamPayload;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.recipe.BreakUp;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.stream.LongStream;

/**
 * The Particle Collider: a ring of Beam Tube under
 * arches of magnets, round to a small box with a strip of Detector where the beams meet
 * ({@code actualgenerators:colliding}). One, four or nine collisions at a time.
 *
 * <p><b>The speed</b> is set by hand on a slider, in TeV, and a recipe asks for one: only what asks for
 * the speed that is set collides, and a lot under way ends at the speed it began with. The ring's size
 * ends the slider, at 2 or at 7 TeV; the largest ring has all of it ({@link #sliderTop}), up to what makes a black hole.
 * The faster, the more FE a tick ({@link #energyPerOperationTick(long)}). Up to 14 TeV a larger ring than a recipe asks for
 * finishes it sooner by as much and draws as much more a tick, as a hotter coil does in the Electric
 * Blast Furnace, so a collision costs the same on any ring. At the speed a recipe of the kind
 * {@link BreakUp} names, whatever asks for less breaks up into something else.
 * A Collision Timer in the wall ({@link #timers}) sets the slider to what lies in the input hatches.
 *
 * <p><b>The magnets</b>: the beam they can hold climbs while they are driven, a minute from nothing to
 * the ring's top at full power, and for a lot that is faster than that to its speed in the same minute. A tick it is not paid for it falls five times as fast, and below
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
    /** The particle's speed in TeV: its share of the speed of light, under {@link #KEY_SPEED}, is one long before this ends. */
    private static final String KEY_TEV = "Tev";
    private static final String KEY_SET_TO = "CollidesAt";
    private static final String KEY_OPENS = "OpensAHole";
    private static final String KEY_PLACER = "Placer";
    /** Only to the client, never into a save. */
    private static final String KEY_REFUSED = "Refused";
    private static final String CARD_SET_TO = "collides_at";
    private static final int[] TOPS = {2, 7, 14};
    /** The slider's stops whatever the recipes ask for: by hand as far as a real collider goes, and then ten times as fast every step. */
    private static final long[] STOPS = {1, 2, 3, 4, 5, 7, 9, 11, 14};
    private static final long FIRST_TEN = 100;
    /** How often what the slider leads to is looked up again while a window shows it. */
    private static final int LOOK_AHEAD_EVERY = 10;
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
    private long lotBeam;
    /** The particle's speed in TeV, as of {@link #drivenAt}; what it has now is {@link #speedAt}. */
    private double speed;
    /** Whether the running lot's particle has had the speed its recipe asks for. */
    private boolean inserted;
    /** Whether the running lot ends in a black hole. */
    private boolean opens;
    /** What the slider was set to last, in TeV; where it stands is {@link #collidesAt}. */
    private long setTo = STOPS[0];
    /** Who placed the controller: a black hole opens in their name. */
    private @Nullable UUID placer;
    @NotSaved("asked again by the next look for work")
    private @Nullable Component refused;
    @NotSaved("worked out of the recipes and the config")
    private @Nullable Slider slider;
    @NotSaved("looked up again for a window that is open")
    private Foretold foretold = Foretold.NONE;
    @NotSaved("looked up again for a window that is open")
    private long foretoldAt = Long.MIN_VALUE;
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
        return Arrays.stream(TOPS).boxed().toList();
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

    // ------------------------------------------------------------------ the slider

    /** The far right of the slider on a ring of this stop, in TeV: the ring's top beam, and on the largest as fast as it goes at all. */
    public static long sliderTop(int stop) {
        return stop < MAX_STOP ? topAt(stop)
                : Math.max(topAt(stop), ServerConfig.valueOr(ServerConfig.COLLIDER_FULL_SPEED, 12_200_000_000_000_000L));
    }

    /** The stops of the slider of one ring, for the recipes that were loaded then. */
    private record Slider(RecipeManager recipes, long top, long[] stops) {
    }

    /** What the slider can be set to in this ring, in TeV: the fixed stops and every speed a recipe asks for, up to its far right. */
    public long[] stops() {
        long top = sliderTop(stop());
        if (level == null) {
            return new long[]{STOPS[0]};
        }
        if (slider == null || slider.recipes() != level.getRecipeManager() || slider.top() != top) {
            slider = new Slider(level.getRecipeManager(), top, stops(level.getRecipeManager(), top));
        }
        return slider.stops();
    }

    /** {@link #stops()} of a slider that ends there. */
    public static long[] stops(RecipeManager recipes, long top) {
        LongStream tens = LongStream.iterate(FIRST_TEN, ten -> ten > 0 && ten <= top, ten -> ten > Long.MAX_VALUE / 10 ? -1 : ten * 10);
        LongStream asked = recipes.getAllRecipesFor(ChemicalRecipe.Kind.COLLIDING.type()).stream().mapToLong(holder -> holder.value().beam());
        return LongStream.concat(LongStream.concat(Arrays.stream(STOPS), LongStream.of(top)), LongStream.concat(tens, asked))
                .filter(tev -> tev > 0 && tev <= top).sorted().distinct().toArray();
    }

    /** Which of {@link #stops()} the slider stands at: the one it was set to, or the last one below it where this ring ends sooner. */
    public int step() {
        long[] stops = stops();
        int at = Arrays.binarySearch(stops, setTo);
        return Math.max(0, at >= 0 ? at : -at - 2);
    }

    /** A knob that is dragged past the speed of a recipe starts nothing on its way; a lot that runs goes on. */
    @Override
    protected boolean waitsWhileItIsSet() {
        return lot == 0;
    }

    /** How many TeV the particles of the next lot have when they collide. */
    public long collidesAt() {
        return stops()[step()];
    }

    /** Sets the slider by hand; not while a Collision Timer does it. */
    public void setStep(int step) {
        long[] stops = stops();
        if (timers() == 0) {
            setSpeed(stops[Math.clamp(step, 0, stops.length - 1)]);
        }
    }

    private void setSpeed(long tev) {
        if (tev > 0 && tev != setTo) {
            setTo = tev;
            foretoldAt = Long.MIN_VALUE;
            wake();
            setChanged();
        }
    }

    /** What the ring draws with a full lot at the speed that is set, with the upgrades in now; a black hole's lot is one collision. */
    public long energyAtTheSlider() {
        ChemicalRecipe.Outcome outcome = foretold() == Foretold.BLACK_HOLE ? ChemicalRecipe.Outcome.BLACK_HOLE : ChemicalRecipe.Outcome.ITEMS;
        return tuning().energyPerTick(energyFor(collidesAt()), totalSpeedMultiplier(), mostOf(outcome, collidesAt()));
    }

    /** What waits at the far right of the slider, said before anything is used up for it. */
    public enum Foretold {
        NONE,
        /** What lies in the hatches, or is in the ring already, makes a black hole. */
        BLACK_HOLE,
        /** At this speed everything that asks for less breaks up. */
        BREAKS_UP
    }

    /** What the speed that is set leads to. Asked by an open window only, and looked up twice a second. */
    public Foretold foretold() {
        if (!(level instanceof ServerLevel server)) {
            return foretold;
        }
        long now = server.getGameTime();
        if (opens) {
            return Foretold.BLACK_HOLE;
        }
        if (foretoldAt > now || now - foretoldAt >= LOOK_AHEAD_EVERY || foretoldAt < 0) {
            foretoldAt = now;
            foretold = lookAhead(server);
        }
        return foretold;
    }

    private Foretold lookAhead(ServerLevel level) {
        boolean byItself = timers() > 0;
        long at = collidesAt();
        boolean fast = byItself || level.getRecipeManager().getAllRecipesFor(recipeKind().type()).stream()
                .anyMatch(holder -> holder.value().outcome() != ChemicalRecipe.Outcome.ITEMS && holder.value().beam() == at);
        if (!fast || !isFormed()) {
            return Foretold.NONE;
        }
        if (super.matching(level, offered()).stream().anyMatch(holder -> holder.value().outcome() == ChemicalRecipe.Outcome.BLACK_HOLE
                && reaches(holder.value().beam()) && (byItself || holder.value().beam() == at))) {
            return Foretold.BLACK_HOLE;
        }
        return !byItself && BreakUp.at(level.getRecipeManager(), at) != null ? Foretold.BREAKS_UP : Foretold.NONE;
    }

    /** What everything that breaks up at the speed that is set comes to, or nothing. */
    public ItemStack brokenUpInto() {
        RecipeHolder<ChemicalRecipe> breakUp = level == null || foretold() != Foretold.BREAKS_UP ? null
                : BreakUp.at(level.getRecipeManager(), collidesAt());
        return breakUp == null || breakUp.value().results().isEmpty() ? ItemStack.EMPTY : breakUp.value().results().getFirst();
    }

    // ------------------------------------------------------------------ the Collision Timer

    @Override
    public boolean acceptsAddOn(AddOnBlock addOn) {
        return addOn == ModBlocks.COLLISION_TIMER.get();
    }

    /** Collision Timers in the wall: the first sets the slider, the others do nothing. */
    public int timers() {
        Structure stands = structure();
        return stands == null ? 0 : stands.addOns().size();
    }

    // ------------------------------------------------------------------ what a collision costs

    /**
     * The tier's FE a tick at the small ring's top beam, and as many times that as the particles are faster, up to the large ring's
     * top beam. From there to the far right of the slider every ten times as fast costs the same number of times as much.
     */
    @Override
    public int energyPerOperationTick(long beam) {
        int first = topAt(MIN_STOP);
        int last = topAt(MAX_STOP);
        double even = energyPerOperationTick() * (double) Math.min(beam <= 0 ? first : beam, last) / first;
        if (beam > last) {
            double far = Math.max(even, ServerConfig.valueOr(ServerConfig.COLLIDER_FULL_SPEED_ENERGY, 20_000_000));
            double way = Math.log((double) beam / last) / Math.log((double) sliderTop(MAX_STOP) / last);
            even *= Math.pow(far / even, Math.min(1, way));
        }
        return (int) Math.clamp(Math.round(even), 1, Integer.MAX_VALUE);
    }

    @Override
    protected long beamInWork() {
        return lot > 0 ? lotBeam : 0;
    }

    /**
     * For a lot faster than the ring's top the magnets draw on their way up what the speed they hold by then costs, and the lot's own
     * price once it collides: at twenty million FE a tick the climb alone would cost sixty times what a collision that breaks up does.
     */
    @Override
    protected int baseEnergyPerTick() {
        int top = topAt(stop());
        if (level == null || !atWork() || lotBeam <= top || fastEnough(beamAt(level.getGameTime()) + 1)) {
            return super.baseEnergyPerTick();
        }
        return energyPerOperationTick(Math.max(top, (long) held(beamAt(level.getGameTime()))));
    }

    // ------------------------------------------------------------------ the particle

    /**
     * How many TeV a beam of this many ticks of driving holds: as many as its share of the climb is of the ring's top. For a lot that is
     * faster the first half of the climb goes to the ring's top, and the other half from there on by as many times every tick.
     */
    private double held(int beamTicks) {
        double top = topAt(stop());
        if (lotBeam <= top) {
            return beamTicks * top / climb();
        }
        double climbed = (double) beamTicks / climb();
        return climbed >= 1 ? lotBeam : climbed <= 0.5 ? 2 * climbed * top : top * Math.pow(lotBeam / top, 2 * climbed - 1);
    }

    /** How many TeV the particle has after this share of its way from rest to what the lot asks for, even steps to the eye all the way. */
    private double onItsWay(double share) {
        double top = topAt(stop());
        if (share >= 1 - 1E-9) {
            return lotBeam;
        }
        if (lotBeam <= top) {
            return BeamSpeed.tevAt(share * BeamSpeed.ofLight(lotBeam));
        }
        return share <= 0.5 ? BeamSpeed.tevAt(2 * share * BeamSpeed.ofLight(top)) : top * Math.pow(lotBeam / top, 2 * share - 1);
    }

    /** The other way round: the share of that way a particle this fast has behind it. */
    private double shareOfItsWay(double tev) {
        double top = topAt(stop());
        if (tev >= lotBeam) {
            return 1;
        }
        if (lotBeam <= top) {
            return BeamSpeed.ofLight(tev) / BeamSpeed.ofLight(lotBeam);
        }
        return tev <= top ? BeamSpeed.ofLight(tev) / BeamSpeed.ofLight(top) / 2 : 0.5 + Math.log(tev / top) / Math.log(lotBeam / top) / 2;
    }

    /** What is left of its speed at a game time once nothing is on its way into a collision: it runs out with the beam. */
    private double coastedTo(long now) {
        double lost = Math.max(0, now - drivenAt - 1) * (double) fallFactor() / climb();
        double left = lost <= 0 ? speed : BeamSpeed.tevAt(BeamSpeed.ofLight(speed) * Math.max(0, 1 - lost));
        return Math.min(left, held(beamAt(now)));
    }

    /** The particle's speed at a game time, in TeV, if nothing drives it until then. */
    private double speedAt(long now) {
        return atWork() ? Math.min(speed, held(beamAt(now))) : coastedTo(now);
    }

    /** The share of its way the particle makes in a paid tick: from rest to the speed the lot asks for in half the lot's own time. */
    private double gain() {
        return 2.0 * tickOf(lotTicks) / WHOLE_OPERATION;
    }

    /** The particle's speed that many paid ticks after the last one. */
    private double speedAfter(int ticks) {
        double most = Math.min(lotBeam, held(Math.min(climb(), beam + ticks)));
        return inserted ? most : Math.min(most, onItsWay(shareOfItsWay(speed) + ticks * gain()));
    }

    /** How fast the particle is, and how fast it has to be to be let in. */
    public BeamSpeed particle() {
        double now = level == null ? 0 : speedAt(level.getGameTime());
        return new BeamSpeed(BeamSpeed.reading(now), atWork() ? BeamSpeed.reading(lotBeam) : 0, atWork() && inserted);
    }

    /**
     * Higher and faster the faster the particle is. The clip has a swell for every pass of it, so the pitch is its pace too. A
     * beat says the speed of the beat after it, since the client takes about that long to glide there: what is heard is what
     * the gauge shows.
     */
    @Override
    public WorkSound workSound() {
        double soon = level == null ? 0 : BeamSpeed.ofLight(speedIn(WorkSound.BEAT_TICKS));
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
        shown = new BeamNews((float) BeamSpeed.ofLight(now), (float) BeamSpeed.ofLight(soon), in, atWork() && inserted, ticksLeft(), what);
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
        Structure stands = structure();
        if (opens && stands != null) {
            // The lot is over and what went in is used up before the hole is there: it may take the ring with it.
            opens = false;
            opensAHole(level, meeting(), BoundingBox.fromCorners(stands.min(), stands.max()));
        }
    }

    /** Hands over where the particles met. A method of its own, as is {@link #whyNoHole}, so that a gametest sees it without a hole in its world. */
    protected void opensAHole(ServerLevel level, Vec3 middle, BoundingBox ring) {
        BlackHoles.born(level, middle, ring, placer);
    }

    /** Why no black hole may open here, or null where one may. */
    protected @Nullable Component whyNoHole(ServerLevel level, Vec3 middle) {
        return BlackHoles.mayOpen(level, middle, placer);
    }

    /** A black hole is all that comes of its lot, so that one has nothing to bring out and is no lot for nothing. */
    @Override
    protected boolean isForNothing() {
        return !opens && super.isForNothing();
    }

    /** Where the particles meet: the middle of the small box the controller stands in the front of. */
    private Vec3 meeting() {
        return worldPosition.relative(getBlockState().getValue(MachineBlock.FACING).getOpposite()).above().getCenter();
    }

    @Override
    protected @Nullable Halt whyNot(ServerLevel level, ChemicalRecipe recipe) {
        Component why = recipe.outcome() == ChemicalRecipe.Outcome.BLACK_HOLE ? whyNoHole(level, meeting()) : null;
        if (!Objects.equals(why, refused)) {
            refused = why;
            syncToClients();
        }
        return why == null ? null : Halt.NO_BLACK_HOLE;
    }

    /** Why no black hole may open here, while that is what the ring stands still for. */
    public @Nullable Component refused() {
        return refused;
    }

    public void setPlacer(UUID placer) {
        this.placer = placer;
        setChanged();
    }

    private boolean fastEnough(int beamTicks) {
        return lotBeam > topAt(stop()) ? beamTicks >= climb() : (long) beamTicks * topAt(stop()) >= lotBeam * climb();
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
        if (!inserted && speed >= lotBeam) {
            inserted = true;
            if (strike(ModSounds.COLLIDER_INSERT, 0.6F, 1.0F)) {
                show(level, BeamNews.What.INSERTION);
            }
        }
        return fastEnough(beam);
    }

    @Override
    public boolean reaches(long beam) {
        return beam <= sliderTop(stop());
    }

    /** What its hatches pull is what this ring reaches: they filled up with a larger one's recipe, and the ring stood. */
    @Override
    protected int intakeKey() {
        return Long.hashCode(sliderTop(stop()));
    }

    @Override
    public int[] rateFor(long beam) {
        return beam <= 0 || beam > topAt(stop()) ? super.rateFor(beam) : new int[]{topAt(stop()), (int) beam};
    }

    @Override
    protected void started(ChemicalRecipe recipe) {
        // Asked before the lot is in hand: what the last lot's particle has left.
        double left = level == null ? 0 : coastedTo(level.getGameTime());
        lotBeam = recipe.beam();
        opens = recipe.outcome() == ChemicalRecipe.Outcome.BLACK_HOLE;
        boolean ride = duration() >= RIDE_TICKS;
        speed = ride ? 0 : left;
        // Handed on at full speed, lot after lot: nothing happens that could be heard.
        inserted = !ride && left >= lotBeam;
        if (ride) {
            soundAnew();
        }
        if (timers() > 0) {
            setSpeed(lotBeam);
        }
    }

    /**
     * Only what asks for the speed that is set, and what asks for none. At a speed at which the slower break up they are there as well,
     * with what comes of them in the place of their own results. With a Collision Timer all this ring reaches is there, at its own speed.
     */
    @Override
    protected List<RecipeHolder<ChemicalRecipe>> matching(ServerLevel level, MultiblockRecipeInput input) {
        List<RecipeHolder<ChemicalRecipe>> reached = super.matching(level, input).stream().filter(holder -> reaches(holder.value().beam())).toList();
        if (timers() > 0) {
            return reached;
        }
        long set = collidesAt();
        List<RecipeHolder<ChemicalRecipe>> now = new ArrayList<>();
        reached.stream().filter(holder -> holder.value().beam() == set || holder.value().beam() <= 0).forEach(now::add);
        RecipeHolder<ChemicalRecipe> breakUp = BreakUp.at(level.getRecipeManager(), set);
        if (breakUp != null) {
            reached.stream().map(pair -> BreakUp.of(breakUp, pair)).filter(Objects::nonNull).forEach(now::add);
        }
        return now;
    }

    /** The speed the slider has to go to for what lies in the hatches: the next one up, else the next one down, else no ring of this size has it. */
    @Override
    protected Halt whyNothingToRun(ServerLevel level, MultiblockRecipeInput input) {
        long[] asked = super.matching(level, input).stream().mapToLong(holder -> holder.value().beam()).filter(beam -> beam > 0).sorted().toArray();
        if (asked.length == 0) {
            return super.whyNothingToRun(level, input);
        }
        long set = collidesAt();
        OptionalLong up = Arrays.stream(asked).filter(beam -> beam > set && reaches(beam)).findFirst();
        if (up.isPresent()) {
            return about(Halt.TOO_SLOW, up.getAsLong());
        }
        OptionalLong down = Arrays.stream(asked).filter(beam -> beam < set).max();
        return down.isPresent() ? about(Halt.TOO_FAST, down.getAsLong()) : about(Halt.RING_TOO_SMALL, asked[0]);
    }

    /**
     * As long as the particle is slower than its recipe lets it in at, that speed: on its way up, or because the power was short. After
     * that what is made, where that is no item.
     */
    @Override
    public Note note() {
        BeamSpeed particle = particle();
        return particle.insertion() > 0 && reaches(lotBeam) && particle.now() < particle.insertion() ? Note.BEAM_TOO_SLOW
                : opens ? Note.BLACK_HOLE : Note.NONE;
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
        tag.putLong(KEY_LOT_BEAM, lotBeam);
        tag.putDouble(KEY_SPEED, BeamSpeed.ofLight(speed));
        tag.putDouble(KEY_TEV, speed);
        tag.putBoolean(KEY_INSERTED, inserted);
        tag.putBoolean(KEY_OPENS, opens);
        tag.putLong(KEY_SET_TO, setTo);
        if (placer != null) {
            tag.putUUID(KEY_PLACER, placer);
        }
    }

    /** With why no black hole may open here: a window is opened by the block's client copy, and its status says so. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (refused != null) {
            tag.putString(KEY_REFUSED, Component.Serializer.toJson(refused, registries));
        }
        return tag;
    }

    // ------------------------------------------------------------------ the card

    @Override
    protected void onCard(CardContents card) {
        super.onCard(card);
        card.setting(CardPart.WORK, CARD_SET_TO, () -> Long.toString(setTo), tev -> {
            try {
                setSpeed(Long.parseLong(tev));
            } catch (NumberFormatException noSpeed) {
                // A card somebody wrote by hand: the slider stays where it is.
                return;
            }
        });
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        beam = SavedCount.of(tag, KEY_BEAM);
        drivenAt = tag.getLong(KEY_DRIVEN_AT);
        lotBeam = SavedCount.ofLong(tag, KEY_LOT_BEAM);
        // A ring saved before it knew more than the share of the speed of light has that alone.
        double tev = tag.getDouble(KEY_TEV);
        speed = tev > 0 ? Math.min(tev, Long.MAX_VALUE) : BeamSpeed.tevAt(tag.getDouble(KEY_SPEED));
        opens = tag.getBoolean(KEY_OPENS);
        setTo = Math.max(STOPS[0], tag.getLong(KEY_SET_TO));
        placer = tag.hasUUID(KEY_PLACER) ? tag.getUUID(KEY_PLACER) : null;
        refused = tag.contains(KEY_REFUSED) ? read(tag.getString(KEY_REFUSED), registries) : null;
        // A ring saved before 2026-12-28 knew no particle. A batch under way in it was on its way into the collision, and a
        // particle let in has what the magnets hold on the next tick they drive it.
        inserted = tag.contains(KEY_INSERTED) ? tag.getBoolean(KEY_INSERTED) : progress > 0;
        drivenByNow();
    }

    /** What was sent as a reason; none for anything that is no text. */
    private static @Nullable Component read(String json, HolderLookup.Provider registries) {
        try {
            return Component.Serializer.fromJson(json, registries);
        } catch (RuntimeException broken) {
            return null;
        }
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
