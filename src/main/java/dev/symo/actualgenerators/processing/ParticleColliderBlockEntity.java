package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.multiblock.CoilPiece;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.ChemicalPlantMenu;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * The Particle Collider ({@code design/new-machines.md} section 4): a ring of Beam Tube under
 * arches of magnets, round to a box of Detector where the beams meet
 * ({@code actualgenerators:colliding}). One, four or nine collisions at a time.
 *
 * <p>How fast the beam gets is the ring's size, 2, 7 or 14 TeV, and a recipe asks for a beam. A
 * faster ring than it asks for finishes it sooner by as much and draws as much more a tick, as a
 * hotter coil does in the Electric Blast Furnace, so a collision costs the same on any ring.
 *
 * <p>The beam climbs while it is driven, a minute from nothing to the ring's top at full power.
 * A tick it is not paid for it slows down five times as fast, and below the speed the lot asks
 * for nothing collides until it is back; the lot waits in the machine and loses nothing. With
 * nothing to collide it coasts down for free, and nobody counts along: its speed is worked out
 * from the tick it was last driven.
 */
public class ParticleColliderBlockEntity extends ShapedPlantBlockEntity {
    private static final String KEY_BEAM = "Beam";
    private static final String KEY_DRIVEN_AT = "DrivenAt";
    private static final String KEY_LOT_BEAM = "LotBeam";
    private static final int[] TOPS = {2, 7, 14};
    /** What a beam that has just started sounds at, and one at the ring's top: two octaves. */
    public static final float SLOWEST_PITCH = 0.5F;
    public static final float FASTEST_PITCH = 2.0F;

    /** Ticks of driving that are in the beam, up to the whole climb, as of {@link #drivenAt}. */
    private int beam;
    private long drivenAt;
    /** The beam the running lot asks for, in TeV. */
    private int lotBeam;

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
    protected int controllerHeight() {
        return 1;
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

    /** Ticks of driving in the beam at a game time, what it lost since it was last driven taken off. */
    private int beamAt(long now) {
        long idle = Math.max(0, now - drivenAt - 1);
        return (int) Math.max(0, Math.min(beam, climb()) - idle * ServerConfig.valueOr(ServerConfig.COLLIDER_FALL_FACTOR, 5));
    }

    /** How fast the beam is now, in whole TeV. */
    public int beam() {
        return level == null ? 0 : (int) ((long) beamAt(level.getGameTime()) * topAt(stop()) / climb());
    }

    @Override
    public WorkSound workSound() {
        double share = level == null ? 0 : beamAt(level.getGameTime()) / (double) climb();
        return WorkSound.of(ModSounds.COLLIDER_BEAM, 0.8F).at(share, SLOWEST_PITCH, FASTEST_PITCH);
    }

    @Override
    protected void delivered(ServerLevel level) {
        strike(ModSounds.COLLIDER_STRIKE, 0.9F, 1.0F);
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
        beam = Math.min(climb(), beamAt(now) + 1);
        drivenAt = now;
        return fastEnough(beam);
    }

    @Override
    public boolean reaches(int beam) {
        return beam <= topAt(stop());
    }

    @Override
    public int[] rateFor(int beam) {
        return beam <= 0 ? super.rateFor(beam) : new int[]{topAt(stop()), beam};
    }

    @Override
    protected void started(ChemicalRecipe recipe) {
        lotBeam = recipe.beam();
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

    @Override
    public Note note() {
        return atWork() && reaches(lotBeam) && level != null && !fastEnough(beamAt(level.getGameTime())) ? Note.BEAM_TOO_SLOW : Note.NONE;
    }

    @Override
    public int noteFirst() {
        return beam();
    }

    @Override
    public int noteSecond() {
        return lotBeam;
    }

    // ------------------------------------------------------------------ persistence and window

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(KEY_BEAM, beam);
        tag.putLong(KEY_DRIVEN_AT, drivenAt);
        tag.putInt(KEY_LOT_BEAM, lotBeam);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        beam = tag.getInt(KEY_BEAM);
        drivenAt = tag.getLong(KEY_DRIVEN_AT);
        lotBeam = tag.getInt(KEY_LOT_BEAM);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.actualgenerators.particle_collider");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ChemicalPlantMenu(ModMenus.PARTICLE_COLLIDER.get(), containerId, playerInventory, this);
    }
}
