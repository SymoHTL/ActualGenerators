package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.ClientBlocks;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.Nameable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * The block that carries the pads — up to six of them, one per face, each independent.
 *
 * <p>Nothing here ticks. The network a pad belongs to runs the transfers; a block whose pads are
 * on no network costs exactly nothing.
 *
 * <p>On the client every loaded pad registers itself, so the overlay a held linking tool draws
 * can walk the pads in view without scanning chunks for them.
 */
public class LogicPadBlockEntity extends BlockEntity implements Clearable, Nameable {
    private static final String KEY_FACES = "Faces";
    /** The looks of a block with no pad on it, and of every block on a server: nothing is drawn there. Never written to. */
    private static final long[] NO_LOOKS = new long[Direction.values().length];

    /** Client side only: every pad block currently loaded, kept by load and unload rather than by search. */
    private static final ClientBlocks<LogicPadBlockEntity> CLIENT_PADS = new ClientBlocks<>();

    private final Map<Direction, PadFace> faces = new EnumMap<>(Direction.class);
    /**
     * Every face's look as one number, by the face's index: what a client's chunk mesh reads.
     * Swapped whole when the pad's data is loaded, so a mesh built on another thread never reads
     * a load half done.
     */
    @NotSaved("what a client draws, taken from the faces whenever the pad's data is loaded")
    private volatile long[] shown = NO_LOOKS;
    @NotSaved("says that its pads came out of a save, until the tick after")
    private boolean loaded;
    @NotSaved("a count of this run's changes, compared by every window that is open on a pad here")
    private int syncs;
    /** While the block reads what powers it, its own output is left out; see {@link #readPower}. */
    // Static on purpose: a sending pad beside the lamp another pad lights (or beside that pad's
    // block) read the receiver's output as its own signal and held the channel high forever after
    // one button press. While any pad block reads, no pad anywhere speaks. Pads never see pads.
    private static boolean muted;

    public LogicPadBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LOGIC_PAD.get(), pos, state);
    }

    /** The pad blocks that stand in the client's level, at the places asked for. */
    public static List<LogicPadBlockEntity> clientPads(Level level, Predicate<BlockPos> where) {
        return CLIENT_PADS.in(level, where);
    }

    // ------------------------------------------------------------------ faces

    public @Nullable PadFace face(Direction direction) {
        return faces.get(direction);
    }

    public List<PadFace> faces() {
        return new ArrayList<>(faces.values());
    }

    public boolean hasFace(Direction direction) {
        return faces.containsKey(direction);
    }

    public int faceCount() {
        return faces.size();
    }

    /** Adds a pad. It does nothing on any channel until a player says otherwise. */
    public PadFace addFace(Direction direction) {
        PadFace face = faces.get(direction);
        if (face == null) {
            face = new PadFace(this, direction);
            faces.put(direction, face);
            face.lookAtHost();
        }
        setChanged();
        syncToClients();
        if (level != null) {
            invalidateCapabilities();
        }
        return face;
    }

    /**
     * A pad for every plate the state shows and this block has none for: the state is what a
     * player sees, and a plate without a pad was a plate a builder's gadget or a command had set.
     * Never takes a pad off (a plate that goes is {@link LogicPadBlock#onRemove}'s). Says which
     * pads it made, each marked with the tick it arrived in.
     */
    public List<PadFace> matchState(BlockState state) {
        if (!(state.getBlock() instanceof LogicPadBlock)) {
            return List.of();
        }
        List<PadFace> made = new ArrayList<>(0);
        for (Direction direction : Direction.values()) {
            if (LogicPadBlock.hasFace(state, direction) && !faces.containsKey(direction)) {
                PadFace face = addFace(direction);
                if (level != null) {
                    face.arrived(level.getGameTime());
                }
                made.add(face);
            }
        }
        return made;
    }

    /**
     * The pads this tick laid that nobody has put their name to yet. A hand asks before {@link LogicPadBlock#onPlace} and they are
     * made here, a builder's stick after it. A pad that stood here before is none of them.
     */
    List<PadFace> laidJustNow(BlockState state, long now) {
        matchState(state);
        List<PadFace> laid = new ArrayList<>(1);
        for (PadFace face : faces.values()) {
            if (face.placer() == null && face.arrivedAt(now)) {
                laid.add(face);
            }
        }
        return laid;
    }

    /**
     * What a pad copied in creative brings along ({@link LogicPadItem}), for the pads laid with it and no other here: what the
     * pad on the same side was set to and held, or the first one that was copied. Whose it is and whether its network takes them
     * comes right after, with {@link LogicPadBlock#setPlacedBy}.
     *
     * @param byNobody laid by something that names no player: no network can be asked about nobody
     */
    boolean takeACopy(CompoundTag copied, BlockState state, boolean byNobody) {
        ListTag pads = copied.getList(KEY_FACES, Tag.TAG_COMPOUND);
        if (pads.isEmpty() || !(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        List<PadFace> laid = laidJustNow(state, serverLevel.getGameTime());
        for (PadFace face : laid) {
            CompoundTag from = pads.getCompound(0);
            for (Tag pad : pads) {
                if (PadFace.directionOf((CompoundTag) pad) == face.direction()) {
                    from = (CompoundTag) pad;
                }
            }
            face.layACopy(from, serverLevel, byNobody);
        }
        invalidateCapabilities();
        setChanged();
        syncToClients();
        return !laid.isEmpty();
    }

    /**
     * Takes a pad off: it leaves its network, so the record does not go stale, and what it held
     * (its filters, its upgrades) is put on the floor, because the pad they were in is gone and
     * nothing else will ever hand them back. Says whether there was a pad, so whoever drops the
     * pad itself drops it once.
     */
    public boolean removeFace(Direction direction) {
        PadFace face = faces.remove(direction);
        if (face == null) {
            return false;
        }
        if (level instanceof ServerLevel serverLevel) {
            LinkNetworkManager.get(serverLevel.getServer()).leave(face);
            dropContents(serverLevel, worldPosition, face);
        }
        setChanged();
        syncToClients();
        if (level != null) {
            invalidateCapabilities();
        }
        return true;
    }

    /**
     * Refined Storage's Autocrafter is called after the block it stands at and asks that one for its name: it hears what
     * the pad on it leads to, as AE2 does ({@link PatternTargets}). Everybody else hears the block's own name.
     */
    @Override
    public Component getName() {
        Component name = null;
        for (PadFace face : level instanceof ServerLevel ? faces.values() : List.<PadFace>of()) {
            if (WholePush.handsOverWhole(level, face.targetPos())) {
                Component here = face.patternTargets(EnumSet.of(face.direction().getOpposite()), PatternTargets.Eye.PLAIN).name();
                if (name != null && !name.equals(here)) {
                    // Two of them at two pads of this block, and no telling which one asks.
                    return getBlockState().getBlock().getName();
                }
                name = here;
            }
        }
        return name == null ? getBlockState().getBlock().getName() : name;
    }

    /** The pad a block on {@code side} pushes into: the one on that face, or nothing. */
    public @Nullable PadFace door(@Nullable Direction side) {
        return side == null ? null : faces.get(side);
    }

    /** What a block pushing into one of this block's faces talks to: the pad on that face, or nothing. */
    public @Nullable PadPassthrough passthrough(@Nullable Direction side) {
        PadFace face = door(side);
        return face == null ? null : face.passthrough();
    }

    /** The same for items and fluids, which a block that hands a whole pattern over by another way is not to push in once more. */
    public @Nullable PadPassthrough passthroughForThings(@Nullable Direction side) {
        PadFace face = door(side);
        return face == null || WholePush.handsOverWhole(level, face.targetPos()) ? null : face.passthrough();
    }

    /** The pad a player is looking at, or any pad if the hit does not name one. */
    public @Nullable PadFace faceFor(Direction hitSide) {
        PadFace face = faces.get(hitSide.getOpposite());
        if (face != null) {
            return face;
        }
        face = faces.get(hitSide);
        return face != null ? face : faces.values().stream().findFirst().orElse(null);
    }

    public GlobalPos globalPos() {
        return GlobalPos.of(level == null ? Level.OVERWORLD : level.dimension(), getBlockPos());
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void onLoad() {
        super.onLoad();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            CLIENT_PADS.add(this);
        } else if (level instanceof ServerLevel serverLevel && !isRemoved()) {
            shown = NO_LOOKS;
            // A plate that came with no pad (a structure, a state set while the chunk was away).
            matchState(getBlockState());
            // The network may have been renamed or recentred while this chunk was away.
            LinkNetworkManager manager = LinkNetworkManager.get(serverLevel.getServer());
            for (PadFace face : faces.values()) {
                face.settleACopy(manager, serverLevel.getGameTime());
                if (loaded) {
                    face.startApart(serverLevel.getGameTime(), LinkNetworkManager.idle());
                }
                manager.refresh(face);
            }
            loaded = false;
            // And a lever may have moved: the block's tick reads the redstone again. A tick, not
            // here: it runs only where the neighbours are loaded, and outside a network's pass.
            serverLevel.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        // The client's list is the client's thread's: a world of one's own runs both in one process.
        if (level instanceof ServerLevel serverLevel) {
            LinkNetworkManager manager = LinkNetworkManager.get(serverLevel.getServer());
            faces.values().forEach(manager::unloaded);
        } else {
            CLIENT_PADS.remove(this);
        }
    }

    // ------------------------------------------------------------------ redstone

    /** Whether redstone reaches any pad on this block. */
    public boolean isPowered() {
        for (PadFace face : faces.values()) {
            if (face.isPowered()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Reads what powers the pads here: redstone into THIS block, the one the pads are in, and
     * nowhere else, not the block a pad faces. From 2026-12-16 to 2026-12-18 a signal into the
     * block a pad is on counted too; a machine held by a lever then held its pads with it. Asked
     * when a pad goes on, when a neighbour of this block changes and on a block tick
     * {@link #onLoad} asks for: without that tick a pad whose channel runs with a signal stood
     * still after every relog beside a lever that was on.
     */
    public void hearRedstone(Level level) {
        boolean here = readPower(level);
        for (PadFace face : faces.values()) {
            face.setPowered(here);
        }
    }

    /**
     * Has the chunk saved and tells nobody: no comparator reads a pad, and the game's word to them looks two blocks
     * on, past the edge of what is loaded.
     */
    @Override
    public void setChanged() {
        if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    /** The blocks around that have not heard of a pad's redstone yet hear of it now. */
    void tellOfSignals() {
        faces.values().forEach(PadFace::tellOfSignal);
    }

    /** Anything that could give a sleeping network something to do says so, for every pad. */
    public void wakeNetworks() {
        faces.values().forEach(PadFace::wakeNetwork);
    }

    /** The block behind a pad changed what it holds: only a pad reading that is worth waking for. */
    public void wakeIfSensing(BlockPos neighbour) {
        for (PadFace face : faces.values()) {
            if (reads(face, neighbour)) {
                face.wakeNetwork();
            }
        }
    }

    /** Whether a pad here reads what the block at a place holds, and has to be told of a change there. */
    public boolean isReading(BlockPos neighbour) {
        for (PadFace face : faces.values()) {
            if (reads(face, neighbour)) {
                return true;
            }
        }
        return false;
    }

    private static boolean reads(PadFace face, BlockPos neighbour) {
        return face.sensesContents() && face.targetPos().equals(neighbour);
    }

    /** The level the pad on a face puts into the block in front of it, strongly; nothing while muted. */
    public int signalToward(Direction face) {
        PadFace pad = muted ? null : faces.get(face);
        return pad == null ? 0 : pad.signalOut();
    }

    /** The highest level any pad here puts out: what the block gives off weakly on every side, a lever's way. */
    public int signalAround() {
        if (muted) {
            return 0;
        }
        int most = 0;
        for (PadFace pad : faces.values()) {
            most = Math.max(most, pad.signalOut());
        }
        return most;
    }

    /**
     * Whether a neighbour powers this block, not counting what this block powers itself. A
     * receiving pad strongly powers the block it is on, and that block would report the signal
     * straight back, so a pad lighting a lamp would read "powered" and hold up its other links.
     */
    public boolean readPower(Level level) {
        return powerHere(level) != 0;
    }

    /**
     * How strongly redstone powers this block from any side, 0 to 15, as {@link #readPower} says whether it does.
     * A network reads its senders every pass, and vanilla's own look goes into the chunk beside this one whether it is there or
     * not: a pad at the edge of the loaded world would load it again and again. There, only what is loaded is read.
     */
    int powerHere(Level level) {
        return whileMuted(() -> level instanceof ServerLevel server
                && LiveChunks.isThereBetween(server, worldPosition.offset(-2, 0, -2), worldPosition.offset(2, 0, 2))
                ? level.getBestNeighborSignal(worldPosition) : loadedPower(level));
    }

    /** {@link Level#getBestNeighborSignal}, past every block that is not loaded. */
    private int loadedPower(Level level) {
        int most = 0;
        for (Direction side : Direction.values()) {
            BlockPos beside = worldPosition.relative(side);
            if (!LiveChunks.isThere(level, beside)) {
                continue;
            }
            BlockState state = level.getBlockState(beside);
            most = Math.max(most, state.getSignal(level, beside, side));
            if (!state.shouldCheckWeakPower(level, beside, side)) {
                continue;
            }
            for (Direction further : Direction.values()) {
                BlockPos behind = beside.relative(further);
                if (LiveChunks.isThere(level, behind)) {
                    most = Math.max(most, level.getDirectSignal(behind, further));
                }
            }
        }
        return most;
    }

    int whileMuted(IntSupplier reading) {
        boolean was = muted;
        muted = true;
        try {
            return reading.getAsInt();
        } finally {
            muted = was;
        }
    }

    /**
     * The block behind a pad sent a block update, so what it hands out is asked for again on the
     * next pass instead of read out of the cache. A block that hands out another inventory when
     * its state changes and never calls {@code invalidateCapabilities} (Dank Storage's dock, a
     * dank put in or taken out) is otherwise read as it was when the pad first looked, for good.
     * Only the face whose block it was; a new cache is made when that face is next used.
     */
    void blockBehindChanged(BlockPos neighbour) {
        for (PadFace face : faces.values()) {
            if (face.targetPos().equals(neighbour)) {
                face.invalidateTargets();
            }
        }
    }

    // ------------------------------------------------------------------ contents

    public void dropContents(Level level, BlockPos pos) {
        for (PadFace face : faces.values()) {
            dropContents(level, pos, face);
        }
    }

    /** What a Config Card paid for in the same placing lies on the floor: that came out of the player's bag, and nothing puts it back. */
    private static void dropContents(Level level, BlockPos pos, PadFace face) {
        if (!level.restoringBlockSnapshots || !face.isFilledByItsItem(level.getGameTime())) {
            drop(level, pos, face.upgradeHandler());
            drop(level, pos, face.filterHandler());
        }
    }

    /** As a machine's: see {@code MachineBlockEntity.clearContent}. */
    @Override
    public void clearContent() {
        for (PadFace face : faces.values()) {
            for (ItemStackHandler handler : List.of(face.upgradeHandler(), face.filterHandler())) {
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    if (!handler.getStackInSlot(slot).isEmpty()) {
                        handler.setStackInSlot(slot, ItemStack.EMPTY);
                    }
                }
            }
        }
    }

    private static void drop(Level level, BlockPos pos, ItemStackHandler handler) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
    }

    /** Every pad leaves its network — called when the block goes. */
    public void leaveAllNetworks() {
        if (level instanceof ServerLevel serverLevel) {
            LinkNetworkManager manager = LinkNetworkManager.get(serverLevel.getServer());
            faces.values().forEach(manager::leave);
        }
    }

    // ------------------------------------------------------------------ persistence

    public void syncToClients() {
        if (level != null && !level.isClientSide) {
            syncs++;
            faces.values().forEach(PadFace::toldNow);
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    /**
     * What one part of one pad here is tinted: the {@code tintIndex} is {@link PadLook#tintIndex}'s.
     * Asked while a chunk is meshed, so off the main thread; it reads one map and one field.
     */
    public int tint(int tintIndex) {
        Direction direction = PadLook.faceOf(tintIndex);
        if (direction == null) {
            return -1;
        }
        return 0xFF000000 | PadLook.unpacked(shown[direction.get3DDataValue()]).tint(PadLook.partOf(tintIndex));
    }

    /** A pad on this side that looks like this, for a picture of pads that stand in no world: the guide's scenes. */
    public void showInAPicture(Direction side, PadLook look) {
        faces.computeIfAbsent(side, direction -> new PadFace(this, direction)).looksLike(look);
        shown = looks();
    }

    /** Every face's look as one number; a face with no pad looks like a pad that does nothing. */
    private long[] looks() {
        long[] looks = new long[Direction.values().length];
        for (PadFace face : faces.values()) {
            looks[face.direction().get3DDataValue()] = face.look().packed();
        }
        return looks;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveFaces(tag, registries, false);
    }

    private void saveFaces(CompoundTag tag, HolderLookup.Provider registries, boolean forClients) {
        ListTag list = new ListTag();
        for (PadFace face : faces.values()) {
            list.add(forClients ? face.saveForWorld() : face.save(registries));
        }
        tag.put(KEY_FACES, list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ServerLevel standsIn = LiveChunks.standsIn(this);
        List<PadFace> before = standsIn == null ? List.of() : new ArrayList<>(faces.values());
        faces.clear();
        ListTag saved = tag.getList(KEY_FACES, Tag.TAG_COMPOUND);
        UnaryOperator<Direction> turn = standsIn == null ? UnaryOperator.identity() : turnOf(saved, getBlockState());
        for (Tag entry : saved) {
            CompoundTag faceTag = (CompoundTag) entry;
            Direction direction = turn.apply(PadFace.directionOf(faceTag));
            PadFace face = new PadFace(this, direction);
            face.load(faceTag, registries);
            faces.put(direction, face);
        }
        loaded = standsIn == null;
        if (standsIn != null) {
            loadedWhereItStands(standsIn, before);
        }
        if (standsIn == null) {
            // A client draws a pad's look into its chunk's mesh, and data alone meshes nothing again.
            long[] looks = looks();
            if (!Arrays.equals(shown, looks)) {
                shown = looks;
                if (level != null && level.isClientSide) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }

    /**
     * Which way a building was turned when it was laid again: a structure turns the block and hands
     * over the data as it was saved, with each pad on the side it was on. It is told by the plates the
     * block shows, so pads that look the same after the turn, one opposite the other or all round,
     * cannot tell a half turn from none: they stay on the side they were saved on.
     */
    private static UnaryOperator<Direction> turnOf(ListTag saved, BlockState state) {
        Set<Direction> were = EnumSet.noneOf(Direction.class);
        saved.forEach(entry -> were.add(PadFace.directionOf((CompoundTag) entry)));
        Set<Direction> are = EnumSet.noneOf(Direction.class);
        for (Direction direction : Direction.values()) {
            if (LogicPadBlock.hasFace(state, direction)) {
                are.add(direction);
            }
        }
        for (Mirror mirror : Mirror.values()) {
            for (Rotation rotation : Rotation.values()) {
                UnaryOperator<Direction> turn = side -> rotation.rotate(mirror.mirror(side));
                if (were.size() == are.size() && were.stream().map(turn).allMatch(are::contains)) {
                    return turn;
                }
            }
        }
        return UnaryOperator.identity();
    }

    /**
     * What {@link #onLoad} does for a chunk's pads, for pads whose data was put into a block that
     * already stood: the pads that were here are off their networks unless the ones in their
     * place are on the same, the new ones are on theirs (a pad moved with what it held stays on
     * its network), and block and data are made to agree. A pad the data brings for a plate the
     * block does not show comes off as a pad does, onto the floor with what it held. What the
     * pads here held before is not dropped: the data that took their place is whatever put it
     * there's to answer for, and a merge that changed nothing would drop it twice.
     */
    private void loadedWhereItStands(ServerLevel serverLevel, List<PadFace> before) {
        LinkNetworkManager manager = LinkNetworkManager.get(serverLevel.getServer());
        for (PadFace old : before) {
            manager.replaced(old, faces.get(old.direction()));
        }
        BlockState state = getBlockState();
        for (Direction direction : Direction.values()) {
            PadFace face = faces.get(direction);
            if (face == null) {
                continue;
            }
            if (!LogicPadBlock.hasFace(state, direction)) {
                if (removeFace(direction)) {
                    Block.popResource(serverLevel, worldPosition, new ItemStack(state.getBlock()));
                }
                continue;
            }
            face.lookAtHost();
            face.settleACopy(manager, serverLevel.getGameTime());
            manager.refresh(face);
        }
        matchState(state);
        invalidateCapabilities();
        setChanged();
        syncToClients();
        serverLevel.scheduleTick(worldPosition, state.getBlock(), 1);
    }

    /** A setting changed that nobody sees in the world: only the windows that are open here are told. */
    void tellWindows() {
        syncs++;
    }

    /** How often something about the pads here changed: a window is told of its pad again when it moved. */
    public int syncs() {
        return syncs;
    }

    /** What a window is told of its pad, and of no other here: everything it is set to, which the world is not told. */
    public CompoundTag tagOf(Direction direction, HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        ListTag one = new ListTag();
        PadFace face = faces.get(direction);
        if (face != null) {
            one.add(face.saveForWindow(registries));
        }
        tag.put(KEY_FACES, one);
        return tag;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveFaces(tag, registries, true);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
