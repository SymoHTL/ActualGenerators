package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.Numbers;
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
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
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
 * The faster, the more FE a tick ({@link #energyPerOperationTick(long)}). Every ring speeds its particle up alike, so a recipe takes as
 * long and a collision costs the same on any of them: a larger one has faster recipes and more collisions at a time. At the speed a recipe of the kind
 * {@link BreakUp} names, whatever asks for less breaks up into something else.
 * A Collision Timer in the wall ({@link #timers}) sets the slider to what lies in the input hatches.
 *
 * <p><b>The particle</b>, whose speed is a lot's progress ({@link BeamCourse}): it starts at rest, climbs over the whole lot and has
 * the speed its recipe asks for in the last tick. The other one is let in then, and they collide. The magnets hold more the faster it is, so
 * there is nothing to wait for beforehand: a lot takes its own ticks and costs its price in each of them, in a cold ring as well. In a lot
 * shorter than {@link #RIDE_TICKS} it keeps its speed from the one before. {@link #particle} is the window's gauge, Jade's and the pitch of the hum.
 *
 * <p>In a tick that is not paid for it slows down ({@link #coasts}), and so it does after the last collision, for free and with nobody
 * who counts along: it is worked out from the tick it was last driven. The lot loses nothing by that; once it is driven again the
 * particle climbs back to where its lot is.
 */
public class ParticleColliderBlockEntity extends ShapedPlantBlockEntity {
    /** What the magnets held while they had a climb of their own, in ticks of it: goes by the particle now, and is read where nothing else says its speed. */
    private static final String KEY_BEAM = "Beam";
    private static final String KEY_DRIVEN_AT = "DrivenAt";
    private static final String KEY_LOT_BEAM = "LotBeam";
    private static final String KEY_SPEED = "Speed";
    /** Whether the other particle is let in: for a version that has a batch go on from there, this one asks for the progress alone. */
    private static final String KEY_INSERTED = "Inserted";
    /** How loud a collision and the particle let in for it are. */
    public static final float STRIKE = 0.8F;
    public static final float LET_IN = 0.4F;
    /** The particle's speed in TeV. This is what is read: its share of the speed of light, under {@link #KEY_SPEED}, had another scale once. */
    private static final String KEY_TEV = "Tev";
    /** Two speeds this near are the same one, worked out on two ways. */
    private static final double AS_FAST = 1.0E-6;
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
    /** What a particle at rest sounds at, and what the fastest one does: the whole range the game plays, two octaves. */
    public static final float SLOWEST_PITCH = 0.5F;
    public static final float FASTEST_PITCH = 2.0F;
    /**
     * The shortest lot whose particle starts from rest, in ticks. In shorter ones it stays as fast as it is from lot to lot, or the light and the hum would
     * go up and down more than once in two seconds. None of our own recipes is that short, whatever upgrades are in; a pack's may be. No
     * balance number, since the climb takes no time of its own.
     */
    public static final int RIDE_TICKS = 2 * WorkSound.STRIKE_TICKS;
    /** Blocks from its box its light is told of. */
    private static final int SEEN_FROM = 96;

    /** The last tick the particle was driven. */
    private long drivenAt;
    /** The beam the running lot asks for, in TeV. */
    private long lotBeam;
    /** The particle's share of the speed of light, as of {@link #drivenAt}; what it has now is {@link #speedAt}. */
    private double speed;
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

    // ------------------------------------------------------------------ the ring

    /** The fastest beam a ring of this stop gives, in TeV. */
    public static int topAt(int stop) {
        return Math.max(1, ServerConfig.tierValue(ServerConfig.COLLIDER_BEAM_TOPS, stop - 1, TOPS));
    }

    public static List<Integer> shippedTops() {
        return Arrays.stream(TOPS).boxed().toList();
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

    /**
     * The stops of the slider of one ring, for the recipes that were loaded then: known by what the manager holds and not by the manager,
     * which a client keeps when it is sent other recipes.
     */
    private record Slider(Object recipes, long top, long[] stops) {
    }

    /** What the slider can be set to in this ring, in TeV: the fixed stops and every speed a recipe asks for, up to its far right. */
    public long[] stops() {
        long top = sliderTop(stop());
        if (level == null) {
            return new long[]{STOPS[0]};
        }
        RecipeManager recipes = level.getRecipeManager();
        if (slider == null || slider.recipes() != recipes.getRecipes() || slider.top() != top) {
            slider = new Slider(recipes.getRecipes(), top, stops(recipes, top));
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
     * The tier's FE a tick up to the small ring's top beam, and as many times that as the beam has more TeV, up to the large ring's
     * top beam. From there to the far right of the slider every ten times as many TeV cost the same number of times as much.
     */
    @Override
    public int energyPerOperationTick(long beam) {
        int first = topAt(MIN_STOP);
        int last = topAt(MAX_STOP);
        double even = energyPerOperationTick() * (double) Math.max(first, Math.min(beam, last)) / first;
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

    // ------------------------------------------------------------------ the particle

    private static int climb() {
        return ServerConfig.valueOr(ServerConfig.COLLIDER_CLIMB_TICKS, 1200);
    }

    /**
     * What a particle that is not driven loses in a tick, as a share of the speed it had: it is at rest after {@code climbTicks} over
     * {@code fallFactor} ticks. Nought and it never slows down.
     */
    private static double coasts() {
        return ServerConfig.valueOr(ServerConfig.COLLIDER_FALL_FACTOR, 5) / (double) climb();
    }

    /** The particle's share of the speed of light at a game time if nothing drives it until then. */
    private double speedAt(long now) {
        return speed * Math.max(0, 1 - Math.max(0, now - drivenAt - 1) * coasts());
    }

    /** The share of the speed of light the running lot asks for. */
    private double asked() {
        return BeamSpeed.ofLight(lotBeam);
    }

    /**
     * How fast the particle is, how fast it has to be for the other one to be let in, and how far its lot is on the way there. What is read of it
     * is as much as is asked for in the moment it has that speed and no sooner. A lot too short for a climb of its own counts as far as the
     * particle is fast.
     */
    public BeamSpeed particle() {
        double now = level == null ? 0 : speedAt(level.getGameTime());
        int read = BeamSpeed.reading(now);
        if (!atWork() || lotBeam <= 0) {
            return new BeamSpeed(read, 0, progressFraction());
        }
        int wanted = BeamSpeed.reading(asked());
        return new BeamSpeed(now < asked() ? Math.min(read, wanted - 1) : wanted, wanted, rides() ? progressFraction() : now / asked());
    }

    /** Whether the particle of a lot as long as the running one starts from rest. */
    private boolean rides() {
        return duration() >= RIDE_TICKS;
    }

    /**
     * Higher and faster the faster the particle is. A beat says the speed of the beat after it, since the client takes about that long
     * to glide there: what is heard is what the gauge shows.
     */
    @Override
    public WorkSound workSound() {
        return WorkSound.of(ModSounds.COLLIDER_BEAM, 0.5F).pitched(pitchAt(speedsFromNow()[WorkSound.BEAT_TICKS]));
    }

    /**
     * What the hum sounds at with a particle that has this share of the speed of light, which is all it goes by: the root of it, since an ear tells a tone
     * from another by how many times as high it is. So a tenth of the speed of light is heard climbing as well.
     */
    public static float pitchAt(double speed) {
        return (float) Mth.lerp(Math.sqrt(Math.clamp(speed / BeamSpeed.FASTEST, 0.0, 1.0)), SLOWEST_PITCH, FASTEST_PITCH);
    }

    /** The particle's speed now and in each tick until the next beat: driven on if it was driven in this tick, and else coasting. */
    private double[] speedsFromNow() {
        double[] speeds = new double[WorkSound.BEAT_TICKS + 1];
        long now = level == null ? 0 : level.getGameTime();
        double driven = speed;
        double done = progressFraction();
        for (int in = 0; in < speeds.length; in++) {
            speeds[in] = drivenAt == now ? driven : speedAt(now + in);
            if (drivenAt == now && lot > 0 && done < 1) {
                double then = done + tickOf(lotTicks) / (double) WHOLE_OPERATION;
                driven = BeamCourse.next(driven, asked(), done, then);
                done = then;
            }
        }
        return speeds;
    }

    // ------------------------------------------------------------------ what is seen of it

    /**
     * Said with every beat of the hum and with a collision that is heard, to everybody who may see the ring. The light goes on by itself
     * from one beat to the next, so it is told where the speed is going and how soon it is there.
     */
    private void show(ServerLevel level, BeamNews.What what) {
        Structure stands = structure();
        if (stands == null) {
            return;
        }
        double[] speeds = speedsFromNow();
        double soon = speeds[WorkSound.BEAT_TICKS];
        int in = WorkSound.BEAT_TICKS;
        while (in > 1 && speeds[in - 1] == soon) {
            in--;
        }
        shown = new BeamNews((float) speeds[0], (float) soon, in, what);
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
        return isFormed() && level != null && coasts() > 0 && speedAt(level.getGameTime()) > 0;
    }

    /** The other particle is let in and they collide, all in one moment: the two sounds of it together are as loud as the louder one is by itself. */
    @Override
    protected void delivered(ServerLevel level) {
        if (strike(ModSounds.COLLIDER_STRIKE, STRIKE, 1.0F)) {
            strike(ModSounds.COLLIDER_INSERT, LET_IN, 1.0F);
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
        if (recipe.outcome() != ChemicalRecipe.Outcome.BLACK_HOLE) {
            return refuse(null);
        }
        // First what costs nothing to ask: a ring that waits for another one's batch asks for thousands of ticks.
        Component why = anotherMakesOne(level);
        return refuse(why == null ? whyNoHole(level, meeting()) : why);
    }

    /**
     * Asked again at the end of its lot, which may be long after its start: another one may have opened meanwhile. The lot then waits with
     * the two it took, until one may open here.
     */
    @Override
    protected @Nullable Halt whyNotYet(ServerLevel level) {
        return opens ? refuse(whyNoHole(level, meeting())) : null;
    }

    private @Nullable Halt refuse(@Nullable Component why) {
        if (!Objects.equals(why, refused)) {
            refused = why;
            syncToClients();
        }
        return why == null ? null : Halt.NO_BLACK_HOLE;
    }

    /** That a ring nearby is at work on a black hole of its own, or null where none is: beside that one this may not open. */
    private @Nullable Component anotherMakesOne(ServerLevel level) {
        double apart = ServerConfig.valueOr(ServerConfig.HOLE_APART, 32);
        for (MultiblockControllerBlockEntity other : loadedControllers(level)) {
            if (other != this && other instanceof ParticleColliderBlockEntity ring && ring.opens && ring.lot > 0 && ring.isFormed()
                    && BlackHoles.isWithin(ring.meeting(), meeting(), apart)) {
                return Component.translatable("message.actualgenerators.black_hole.being_made", Numbers.place(ring.getBlockPos()));
            }
        }
        return null;
    }

    /**
     * What a black hole took stays what it took until it is used up, since the hole is all that comes of it. After that the batch owes what its
     * ingredients leave, an empty bucket, and is done like any other.
     */
    @Override
    protected boolean workIsDone() {
        return super.workIsDone() && !(opens && holdsCharge());
    }

    /** Why no black hole may open here, while that is what the ring stands still for. */
    public @Nullable Component refused() {
        return refused;
    }

    public void setPlacer(UUID placer) {
        this.placer = placer;
        wake();
        setChanged();
    }

    /**
     * Somebody sets what it does, or opens the window of one a Collision Timer sets: a ring from before one knew who placed it is theirs
     * from now on. One that is somebody's stays theirs.
     */
    public void handledBy(Player player) {
        if (placer == null && !player.isSpectator()) {
            setPlacer(player.getUUID());
        }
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
    protected void workOn(ServerLevel level) {
        long now = level.getGameTime();
        double left = speedAt(now);
        double before = progressFraction();
        super.workOn(level);
        speed = BeamCourse.next(left, asked(), before, progressFraction());
        drivenAt = now;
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
    protected void started(ChemicalRecipe recipe) {
        long now = level == null ? 0 : level.getGameTime();
        double left = speedAt(now);
        lotBeam = recipe.beam();
        opens = recipe.outcome() == ChemicalRecipe.Outcome.BLACK_HOLE;
        speed = rides() ? 0 : Math.min(left, asked());
        drivenAt = Math.max(0, now - 1);
        if (rides()) {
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
        tag.putInt(KEY_BEAM, (int) Math.round(speed * climb()));
        tag.putLong(KEY_DRIVEN_AT, drivenAt);
        tag.putLong(KEY_LOT_BEAM, lotBeam);
        tag.putDouble(KEY_SPEED, speed);
        tag.putDouble(KEY_TEV, BeamSpeed.tevAt(speed));
        tag.putBoolean(KEY_INSERTED, progress >= WHOLE_OPERATION);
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
        drivenAt = tag.getLong(KEY_DRIVEN_AT);
        lotBeam = SavedCount.ofLong(tag, KEY_LOT_BEAM);
        speed = savedSpeed(tag);
        opens = tag.getBoolean(KEY_OPENS);
        setTo = Math.max(STOPS[0], tag.getLong(KEY_SET_TO));
        placer = tag.hasUUID(KEY_PLACER) ? tag.getUUID(KEY_PLACER) : null;
        refused = tag.contains(KEY_REFUSED) ? read(tag.getString(KEY_REFUSED), registries) : null;
        if (lot > 0 && rides()) {
            // A save from when a batch went on after the insertion has a particle that is faster than its batch is far: it is on its way up as any other.
            double most = asked() * BeamCourse.climb(progressFraction());
            speed = speed > most + AS_FAST ? most : speed;
        }
        drivenByNow();
    }

    /** The share of the speed of light a particle was saved with, from whichever of the three the ring wrote. */
    private static double savedSpeed(CompoundTag tag) {
        double tev = SavedCount.of(tag, KEY_BEAM) / (double) climb() * topAt(MIN_STOP);
        if (tag.contains(KEY_TEV)) {
            tev = tag.getDouble(KEY_TEV);
        } else if (tag.contains(KEY_SPEED)) {
            // As the scale was while this was the only one: n TeV were n/(n+1) of the speed of light.
            double share = tag.getDouble(KEY_SPEED);
            tev = share < 1 ? share / (1 - share) : Long.MAX_VALUE;
        }
        double share = tev > 0 ? BeamSpeed.ofLight(tev) : 0;
        // Where both say the same it is the very number: turned into TeV and back it would be off in its last places with every load.
        double written = tag.getDouble(KEY_SPEED);
        return tag.contains(KEY_TEV) && Math.abs(written - share) < AS_FAST ? written : share;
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
        if (timers() > 0) {
            handledBy(player);
        }
        return new ParticleColliderMenu(containerId, playerInventory, this);
    }
}
