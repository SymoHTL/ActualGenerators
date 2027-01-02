package dev.symo.actualgenerators.hole;

import com.google.common.math.LongMath;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SidedEnergyWrapper;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Requirement;
import dev.symo.actualgenerators.menu.ContainmentCellMenu;
import dev.symo.actualgenerators.network.HoleEventPayload;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.stream.Stream;

/**
 * Holds a black hole. It came as one item ({@link ContainmentCellItem}, {@link Catching}) and goes as one: nobody builds it, and nothing of it
 * drops. It takes power for every tick it holds the hole. Out of power, with a block of it gone or with a hole that grew too large for too
 * long, it lets go, and what was in it is a loose hole again that eats the cell first.
 *
 * <p>It comes charged and holds no more than that; nothing ever gets any of it out again.
 *
 * <p>It works for as long as its chunk does, whoever is near. Cost a tick while it holds one: one look for what is in the 27 blocks inside,
 * its three redstone hatches and itself, each told its signal only when that is another one, and its four item hatches looked through. A client that has the chunk is told the size twice in a
 * second while it changes, and nobody where nobody has it.
 */
public class ContainmentCellBlockEntity extends MultiblockControllerBlockEntity implements MenuProvider, Hole {
    private static final String KEY_HOLE = "Hole";
    private static final String KEY_HOLE_OWNER = "HoleOwner";
    private static final String KEY_STRAIN = "Strain";
    private static final String KEY_EMITTED = "Emitted";

    /** How near to its middle something in the cell has to get to be eaten, in blocks. */
    private static final double TOUCHES = 1.2;
    private static final int TOLD_EVERY = 10;
    /** A change of the size that a client is told of, in per cent. */
    private static final double TOLD_OF = 0.05;
    private static final int CRACKS_EVERY = 20;
    /** How long its power is watched before it says whether it is running out, in ticks. */
    private static final int POWER_WATCHED = 40;

    /** What its energy hatches hand out: a way in and none out. */
    private final IEnergyStorage hatchEnergy = SidedEnergyWrapper.unthrottled(energy, IoMode.INPUT);

    private @Nullable HoleMass mass;
    /** In whose name the hole eats once it is loose again: whoever put the cell round it. */
    private @Nullable UUID holeOwner;
    /** Ticks it has been cracking for, less what has healed since. */
    private int strain;
    /** The signal the blocks around its front were told last. */
    private int emitted;

    @NotSaved("set by the look that finds the box gone, and done with in the same tick")
    private boolean comesDown;
    @NotSaved("a command that moves it empties it in the tick it takes it away")
    private long carriedOff = Long.MIN_VALUE;
    @NotSaved("told again after a load")
    private double told;
    @NotSaved("watched again after a load")
    private long powerBefore;
    @NotSaved("watched again after a load")
    private boolean runningOut;
    /** The ball as it is seen, which glides to what its size makes it. */
    @NotSaved("a picture on the client")
    private double radius;
    @NotSaved("a picture on the client")
    private double radiusBefore;

    public ContainmentCellBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONTAINMENT_CELL.get(), pos, state, ContainmentCellBlockEntity::charge);
    }

    private static long perTick() {
        return ServerConfig.valueOr(ServerConfig.CELL_ENERGY_PER_TICK, 2_000_000L);
    }

    /** What it comes with, and the most it holds. */
    private static long charge() {
        return LongMath.saturatedMultiply(perTick(), ServerConfig.valueOr(ServerConfig.CELL_TICKS_HELD, 12_000));
    }

    // ------------------------------------------------------------------ the shape

    @Override
    public int minSize(Extent extent) {
        return CellShape.SIZE;
    }

    @Override
    protected int longestSize(Extent extent) {
        return CellShape.SIZE;
    }

    @Override
    public Extent[] sliders() {
        return new Extent[0];
    }

    @Override
    public boolean isBuiltOfBlocks() {
        return false;
    }

    @Override
    protected Stream<BlockPos[]> locate(ServerLevel level) {
        return Stream.<BlockPos[]>of(bounds(CellShape.SIZE, CellShape.SIZE, CellShape.SIZE));
    }

    @Override
    public BlockPos[] bounds(int width, int height, int depth) {
        BlockPos min = CellShape.min(middlePos());
        return new BlockPos[] {min, min.offset(CellShape.SIZE - 1, CellShape.SIZE - 1, CellShape.SIZE - 1)};
    }

    @Override
    public Block shellCasing() {
        return ModBlocks.CONTAINMENT_BASE.get();
    }

    @Override
    public Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        return switch (CellShape.at(min, pos)) {
            case EDGE -> Requirement.SHELL;
            case FLOOR, PROJECTOR, FIELD -> Requirement.SPECIAL;
            case INSIDE -> Requirement.INTERIOR;
        };
    }

    /** Each hatch is where it came: another one in its place would be one somebody has taken apart. */
    @Override
    protected boolean isWallAt(BlockPos min, BlockPos max, BlockPos pos, BlockState state) {
        return state.is(CellShape.block(middlePos(), facing(getBlockState()), pos).getBlock());
    }

    @Override
    public @Nullable Block wantedAt(BlockPos min, BlockPos max, BlockPos pos) {
        return CellShape.at(min, pos) == CellShape.Part.EDGE ? CellShape.block(middlePos(), facing(getBlockState()), pos).getBlock()
                : super.wantedAt(min, max, pos);
    }

    @Override
    public @Nullable Block specialCasing(BlockPos min, BlockPos max, BlockPos pos) {
        return switch (CellShape.at(min, pos)) {
            case FLOOR -> ModBlocks.CONTAINMENT_BASE.get();
            case PROJECTOR -> ModBlocks.CONTAINMENT_PROJECTOR.get();
            case FIELD -> ModBlocks.CONTAINMENT_FIELD.get();
            case EDGE, INSIDE -> null;
        };
    }

    @Override
    public boolean specialAccepts(BlockPos min, BlockPos max, BlockPos pos, BlockState state) {
        Block wanted = specialCasing(min, max, pos);
        return wanted != null && state.is(wanted);
    }

    /** What gets inside is the hole's. */
    @Override
    public boolean interiorAccepts(BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void startBuild(ServerPlayer player) {
    }

    @Override
    public void startRebuild(ServerPlayer player) {
    }

    @Override
    public void planRebuild(ServerPlayer player) {
    }

    // ------------------------------------------------------------------ what goes in

    @Override
    public @Nullable IEnergyStorage hatchEnergy() {
        return hatchEnergy;
    }

    @Override
    public boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return switch (kind) {
            case ENERGY, ITEM -> direction == HatchDirection.INPUT;
            case REDSTONE -> true;
            case FLUID -> false;
        };
    }

    /** Whoever asks for no side in particular is let in as far as a hatch lets them: what it holds is for the hole and nobody gets it back. */
    @Override
    public @Nullable IEnergyStorage energyForSide(@Nullable Direction side) {
        return side == null ? hatchEnergy : super.energyForSide(side);
    }

    /** It comes with all it can hold. */
    @Override
    protected boolean takesLentEnergy() {
        return false;
    }

    /** It eats what is brought to it, one after the other. */
    @Override
    public boolean worksThingsOff() {
        return false;
    }

    @Override
    protected HatchIntake buildIntake(ServerLevel level) {
        return HatchIntake.anyOf(stack -> !HoleFare.isSpared(stack));
    }

    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        return false;
    }

    /** What would be held is the cell, and the hole would be loose. */
    @Override
    public boolean heedsRedstone() {
        return false;
    }

    // ------------------------------------------------------------------ the hole in it

    public boolean holdsOne() {
        return mass != null;
    }

    private BlockPos middlePos() {
        return CellShape.middle(worldPosition, facing(getBlockState()));
    }

    @Override
    public Vec3 middle() {
        return middlePos().getCenter();
    }

    /** For whoever found it on the list of the holes that are there. */
    @Override
    public HoleMass mass() {
        return mass != null ? mass : HoleMass.NONE;
    }

    @Override
    public boolean isLoose() {
        return false;
    }

    @Override
    public double radius(float partialTick) {
        return Mth.lerp(partialTick, radiusBefore, radius);
    }

    /**
     * Where the hole pulls: all that is over the base, out to the outer faces of the field. What is thrown in can come to rest in the
     * field itself, which is a block deep.
     */
    private AABB pulledFrom() {
        double half = CellShape.SIZE / 2.0;
        Vec3 middle = middle();
        return new AABB(middle.x - half, middle.y - half + 1, middle.z - half, middle.x + half, middle.y + half, middle.z + half).deflate(0.01);
    }

    /** On a client, once a tick: the ball glides, and what both sides move is pulled there too. */
    @Override
    public void clientTick() {
        radiusBefore = radius;
        radius += (mass().radius() - radius) * 0.08;
        if (level != null) {
            pull(level);
        }
    }

    private void pull(Level level) {
        double faster = ServerConfig.valueOr(ServerConfig.HOLE_PULL, 0.15);
        HoleGrip.pull(level, null, middle(), pulledFrom(), far -> faster);
    }

    /** It is closed round this hole, and charged. The item it came out of has a name where somebody gave it one, and will have it again. */
    public void takeIn(HoleMass mass, UUID by, ItemStack cell) {
        this.mass = mass;
        holeOwner = by;
        setComponents(DataComponentMap.builder().set(DataComponents.CUSTOM_NAME, cell.get(DataComponents.CUSTOM_NAME)).build());
        strain = 0;
        energy.setEnergy(energy.capacity());
        told();
        wake();
    }

    @Override
    public void sizeChanged() {
        told();
    }

    private void told() {
        told = mass().size();
        if (level != null) {
            if (mass != null) {
                BlackHoles.isThere(level, this);
            } else {
                BlackHoles.isGone(level, this);
            }
        }
        setChanged();
        syncToClients();
    }

    /** How large the hole is, in tenths of a per cent; nought for none. */
    public int holeTenths() {
        return mass == null ? 0 : (int) Math.round(mass.size() * 10);
    }

    /** Nought for no hole, else one and up to fifteen: what a comparator says of a chest that is so full. */
    public int signal() {
        return level(Math.round(mass().size() * 1000), Math.round(HoleMass.LARGEST * 1000));
    }

    @Override
    public int report(HatchSignal mode) {
        return mode == HatchSignal.SIZE ? signal() : super.report(mode);
    }

    @Override
    public void refreshSignals() {
        super.refreshSignals();
        int now = signal();
        if (emitted != now && level instanceof ServerLevel server) {
            emitted = now;
            setChanged();
            LiveChunks.tellAroundNowOrLater(server, worldPosition, getBlockState().getBlock());
        }
    }

    /** The signal its front gives off on every side, as the redstone hatch in each other side does. */
    public int emitted() {
        return emitted;
    }

    /** For how many ticks what is in it lasts with no power coming; the most an int holds where it takes none. */
    @Override
    public int ticksLeft() {
        long cost = perTick();
        return mass == null ? 0 : cost <= 0 ? Integer.MAX_VALUE : (int) Math.min(Integer.MAX_VALUE, energy.stored() / cost);
    }

    /** How far the field is from breaking, in thousandths. */
    public int strainPermille() {
        return 1000 * strain / ServerConfig.valueOr(ServerConfig.CELL_BREAK_TICKS, 200);
    }

    /** While it still holds the hole it says what will end that. */
    @Override
    public Halt halt() {
        if (mass != null && isFormed()) {
            if (strain > 0) {
                return Halt.TOO_LARGE;
            }
            return runningOut ? Halt.NO_POWER : Halt.NONE;
        }
        return super.halt();
    }

    // ------------------------------------------------------------------ work

    @Override
    protected int baseEnergyPerTick() {
        return mass == null ? 0 : (int) Math.min(Integer.MAX_VALUE, perTick());
    }

    @Override
    public WorkSound workSound() {
        return new WorkSound(ModSounds.HOLE_HUM, 0.5F, humPitch(mass().size()));
    }

    /** The larger it is, the deeper it hums. */
    static float humPitch(double size) {
        return (float) (1 - 0.25 * (size - 40) / 60);
    }

    @Override
    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        super.serverTick(level, pos, state);
        if (comesDown) {
            comeDown(level);
        } else if (mass != null && structure() == null && !owesALook()) {
            // Out of a damaged save, or a world whose chunks are of different moments: there is a hole and no cell round it.
            breakOut(level);
        }
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (mass == null) {
            runningOut = false;
            return stop(Halt.NO_HOLE);
        }
        if (!isFormed()) {
            return stop(Halt.NOT_FORMED);
        }
        long now = level.getGameTime();
        if (!pay(perTick())) {
            breakOut(level);
            return false;
        }
        watchThePower(now);
        mass.fade(1);
        pull(level);
        mass.feed(HoleGrip.eatWhatTouches(level, null, middle(), TOUCHES) + takeFromHatches());
        if (mass.isTooSmall()) {
            BlackHoles.ended(level, middle(), HoleEventPayload.Kind.FADED);
            mass = null;
            strain = 0;
            told();
            return stop(Halt.NO_HOLE);
        }
        if (isCracking(level, now)) {
            breakOut(level);
            return false;
        }
        if (now % TOLD_EVERY == 0 && Math.abs(mass.size() - told) >= TOLD_OF) {
            told();
        }
        return true;
    }

    private void watchThePower(long now) {
        if (now % POWER_WATCHED != 0) {
            return;
        }
        long stored = energy.stored();
        // A cable that brings all it needs in gulps leaves it a few ticks' worth short at the wrong moment.
        runningOut = powerBefore > 0 && stored < powerBefore - 4 * perTick();
        powerBefore = stored;
    }

    private int takeFromHatches() {
        if (mass == null || mass.size() >= ServerConfig.valueOr(ServerConfig.CELL_FED_UP_TO, 80.0)) {
            return 0;
        }
        int slot = inputItems().find(stack -> !HoleFare.isSpared(stack));
        return slot < 0 ? 0 : inputItems().extractItem(slot, ServerConfig.valueOr(ServerConfig.CELL_FED_PER_TICK, 1), false).getCount();
    }

    /** One tick of a hole that is too large, or of one that is not any more. Whether the field is broken. */
    private boolean isCracking(ServerLevel level, long now) {
        if (mass == null || mass.size() <= ServerConfig.valueOr(ServerConfig.CELL_BREAKS_ABOVE, 90.0)) {
            strain = Math.max(0, strain - 2);
            return false;
        }
        if (now % CRACKS_EVERY == 0) {
            level.playSound(null, middlePos(), ModSounds.CELL_CRACKS.get(), SoundSource.BLOCKS, 1.0F, 0.9F + 0.2F * level.random.nextFloat());
        }
        return ++strain >= ServerConfig.valueOr(ServerConfig.CELL_BREAK_TICKS, 200);
    }

    // ------------------------------------------------------------------ how it ends

    /** The hole is loose again, where it was, and begins with what held it. */
    private void breakOut(ServerLevel level) {
        HoleMass loose = mass;
        if (loose == null) {
            return;
        }
        mass = null;
        strain = 0;
        told();
        BlackHoleEntity hole = new BlackHoleEntity(level, middlePos(), loose, holeOwner);
        hole.breaksOut();
        level.addFreshEntity(hole);
    }

    /** A block inside is the hole's; the look that follows its end finds nothing more. */
    @Override
    protected void onStructureValidated(ServerLevel level) {
        if (mass == null || structure() == null) {
            return;
        }
        int eaten = 0;
        BlockPos middle = middlePos();
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, -1, -1), middle.offset(1, 1, 1))) {
            BlockState there = level.getBlockState(pos);
            if (!there.isAir() && !HoleFare.isSpared(level, pos, there)) {
                HoleGrip.eat(level, pos.immutable(), BlackHoleEntity.QUIETLY);
                eaten++;
            }
        }
        mass.feed(eaten);
    }

    /** Not while one structure follows the other: a look at a cell that is whole finds another one, which is as whole as the last. */
    @Override
    protected void onStructureChanged() {
        if (structure() == null && level instanceof ServerLevel server) {
            comeApart(server);
        }
    }

    @Override
    public void onRemovedFromWorld(Level level, BlockPos pos) {
        boolean stood = structure() != null;
        super.onRemovedFromWorld(level, pos);
        if (level instanceof ServerLevel server) {
            if (stood) {
                comeApart(server);
            }
            if (comesDown) {
                comeDown(server);
            }
        }
    }

    /** A block of it is gone. */
    private void comeApart(ServerLevel level) {
        if (mass != null) {
            breakOut(level);
        } else if (carriedOff != level.getGameTime()) {
            comesDown = true;
        }
    }

    /** An empty cell that lost a block, or that a Wrench took: all of it goes, and it is the one item again. Not while a loose hole eats it. */
    private void comeDown(ServerLevel level) {
        comesDown = false;
        Hole loose = BlackHoles.nearest(level, middle(), 1);
        if (loose != null && loose.isLoose()) {
            return;
        }
        CellShape.takeDown(level, middlePos());
        ItemStack cell = ModItems.CONTAINMENT_CELL.toStack();
        cell.set(DataComponents.CUSTOM_NAME, components().get(DataComponents.CUSTOM_NAME));
        spill(level, worldPosition, cell);
    }

    /** A command that moves the cell has the hole in the copy by now: it is in this one no more, and this one is no item either. */
    @Override
    protected void forgetFluidInHand() {
        super.forgetFluidInHand();
        if (level != null) {
            carriedOff = level.getGameTime();
        }
        mass = null;
        told();
    }

    // ------------------------------------------------------------------ in the world

    @Override
    public void onLoad() {
        super.onLoad();
        radius = mass().radius();
        radiusBefore = radius;
        if (mass != null && level != null) {
            BlackHoles.isThere(level, this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        BlackHoles.isGone(level, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (mass != null) {
            tag.put(KEY_HOLE, mass.save(level != null ? level.random : RandomSource.create()));
        }
        tag.putInt(KEY_STRAIN, strain);
        tag.putInt(KEY_EMITTED, emitted);
        if (holeOwner != null) {
            tag.putUUID(KEY_HOLE_OWNER, holeOwner);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        mass = tag.contains(KEY_HOLE, Tag.TAG_COMPOUND) ? HoleMass.load(tag.getCompound(KEY_HOLE)) : null;
        holeOwner = tag.hasUUID(KEY_HOLE_OWNER) ? tag.getUUID(KEY_HOLE_OWNER) : null;
        strain = Math.clamp(tag.getInt(KEY_STRAIN), 0, ServerConfig.valueOr(ServerConfig.CELL_BREAK_TICKS, 200));
        emitted = Math.clamp(tag.getInt(KEY_EMITTED), 0, 15);
        if (level != null && level.isClientSide) {
            if (mass != null) {
                BlackHoles.isThere(level, this);
            } else {
                BlackHoles.isGone(level, this);
            }
        }
    }

    /** A client is told how large the hole is and nothing else of it: where a pebble splits is nobody's to read. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.remove(KEY_HOLE_OWNER);
        if (mass != null) {
            tag.put(KEY_HOLE, mass.told());
        }
        return tag;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ContainmentCellMenu(containerId, playerInventory, this);
    }
}
