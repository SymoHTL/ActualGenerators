package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.PhotovoreBlockEntity;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A save with something wrong in it costs that value and nothing else. A block entity whose load throws is gone with all it held
 * (the chunk goes on without it), and one that throws in a tick ends the server at every start until somebody cuts it out of the
 * world by hand. Such a save comes from a newer version of the mod (a mode this one has not heard of), from a config whose
 * figures were lowered, from another mod's tool that writes blocks, and from a crash while the disk was written.
 *
 * <p>The walk: every station of the bench, built and running, so each machine has something in hand; of every kind of block of
 * ours that stands there the one with the most in its save. Each value of that save is damaged on its own (a number to the ends
 * of its type, to -1, 0 and 1; a text to nothing and to nonsense; a list emptied, cut and made eight times as long; any of them
 * left out), then two of them at once, picked by the block's name and the round ({@code -Prounds=50} for more). The block is
 * loaded from it as a chunk does, ticked, opened by a click, read by a comparator, taken down and saved again, and holds less
 * than nothing of no kind.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class DamagedSaveTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    static final String OURS = "dev.symo.actualgenerators.";
    /** What a damaged block is ticked: past the pass every tenth tick that moves things. */
    private static final int TICKS = 12;
    private static final long SLICE_NANOS = 40_000_000L;
    private static final long SLOW_NANOS = 1_000_000_000L;
    /** A save with one number wrong stands for one slot too full: more on the ground is a server that stands still. */
    private static final int MOST_STACKS_LYING = 2_000;
    /** Nobody beside it hears that the block went, or a door would lose its other half. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int FAR_Z = 160_000;
    /** Written on what a pylon hit and not into its own save. */
    private static final Set<String> ON_A_MOB = Set.of("ArcPylonBlockEntity.actualgenerators:dies_for", "ArcPylonBlockEntity.actualgenerators:fell_for");
    /** How many pairs of damages a block is loaded with in a round. */
    private static final int PAIRS = 300;
    /** Figures of a window that may be below nothing: a colour, and what comes in less what goes out (a machine's, a vault's). */
    private static final Set<String> SIGNED = Set.of("accent", "energyRate", "flow");
    /** Longer than any text of ours may be on the wire. */
    private static final String LONG = "long ".repeat(8_000);
    /** Written by the game about every block entity, and read by it alone. */
    private static final Set<String> WHERE_IT_STANDS = Set.of("id", "x", "y", "z");

    private DamagedSaveTests() {
    }

    /** One value of a save made wrong. */
    record Damage(String what, Consumer<CompoundTag> done) {
    }

    /** A block that stands, its save, and what is still to be done to it. */
    private record Patient(ServerLevel level, BlockPos at, CompoundTag saved, Deque<Damage> left, Runnable mend) {
    }

    @GameTest(template = "empty", batch = "damagedSaves", timeoutTicks = 12_000)
    public static void aDamagedSaveNeitherStopsTheServerNorLosesTheBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BenchStations.Station> stations = BenchStations.all().stream().filter(one -> one.unavailable() == null).toList();
        Map<BenchStations.Station, List<ChunkPos>> places = new LinkedHashMap<>();
        for (BenchStations.Station station : stations) {
            places.put(station, BenchStations.chunksOver(new BlockPos(places.size() * BenchStations.FAR_STEP, 0, FAR_Z), station.claim(), BenchStations.MARGIN));
        }
        places.values().forEach(chunks -> chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true)));
        Deque<Patient> patients = new ArrayDeque<>();
        Map<String, String> wrong = new LinkedHashMap<>();
        int[] done = new int[1];
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenWaitUntil(() -> places.values().forEach(chunks -> {
                    if (BenchStations.notTicking(level, chunks) != null) {
                        throw new GameTestAssertException("the rig: a chunk at the far place is not ticking");
                    }
                }))
                .thenExecute(() -> {
                    int slot = 0;
                    for (BenchStations.Station station : stations) {
                        station.build(level, BenchStations.groundOrigin(level, slot++ * BenchStations.FAR_STEP, FAR_Z));
                        station.enter(station.phases().getFirst());
                    }
                })
                .thenExecuteFor(200, () -> stations.forEach(BenchStations.Station::upkeep))
                .thenExecute(() -> patients.addAll(fullest(level, places.values().stream().flatMap(List::stream).toList())))
                .thenExecute(() -> {
                    Set<String> missing = new TreeSet<>();
                    ModBlockEntities.BLOCK_ENTITIES.getEntries().forEach(type -> missing.add(type.getId().getPath()));
                    patients.forEach(one -> missing.remove(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(level.getBlockEntity(one.at()).getType()).getPath()));
                    LOGGER.info("[damaged] {} blocks, {} damages; no station has {}", patients.size(),
                            patients.stream().mapToInt(one -> one.left().size()).sum(), missing);
                    Set<String> unseen = unseen(level, patients);
                    unseen.removeAll(ON_A_MOB);
                    if (!missing.isEmpty() || !unseen.isEmpty()) {
                        throw new GameTestAssertException("nothing here is damaged of " + missing + unseen + ": a station, or addWhatNoStationHas");
                    }
                })
                .thenWaitUntil(() -> {
                    long until = System.nanoTime() + SLICE_NANOS;
                    while (!patients.isEmpty() && System.nanoTime() < until) {
                        Patient patient = patients.peek();
                        Damage damage = patient.left().poll();
                        if (damage == null) {
                            patients.poll();
                            continue;
                        }
                        done[0]++;
                        String fault = bear(patient, damage, player);
                        if (fault != null && wrong.putIfAbsent(fault, damage.what()) == null) {
                            LOGGER.error("[damaged] {}: {}", damage.what(), fault);
                        }
                    }
                    if (!patients.isEmpty()) {
                        throw new GameTestAssertException(patients.size() + " blocks to go after " + done[0] + " damages");
                    }
                })
                .thenExecute(() -> {
                    stations.forEach(BenchStations.Station::remove);
                    places.values().forEach(chunks -> chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false)));
                    LOGGER.info("[damaged] {} damages done, {} kinds of fault", done[0], wrong.size());
                    if (!wrong.isEmpty()) {
                        String all = wrong.entrySet().stream().map(one -> one.getValue() + ": " + one.getKey()).collect(Collectors.joining("; "));
                        throw new GameTestAssertException(wrong.size() + " faults: " + all.substring(0, Math.min(800, all.length())));
                    }
                })
                .thenSucceed();
    }

    /** Of each block of ours in those chunks the one with the longest save, everything that can be wrong with it still to do. */
    private static List<Patient> fullest(ServerLevel level, Collection<ChunkPos> chunks) {
        Map<Block, BlockPos> where = new LinkedHashMap<>();
        Map<Block, CompoundTag> saves = new LinkedHashMap<>();
        for (ChunkPos chunk : chunks) {
            for (BlockEntity entity : level.getChunk(chunk.x, chunk.z).getBlockEntities().values()) {
                if (!entity.getClass().getName().startsWith(OURS)) {
                    continue;
                }
                Block block = entity.getBlockState().getBlock();
                CompoundTag saved = entity.saveWithFullMetadata(level.registryAccess());
                if (!saves.containsKey(block) || saves.get(block).toString().length() < saved.toString().length()) {
                    saves.put(block, saved);
                    where.put(block, entity.getBlockPos());
                }
            }
        }
        List<Patient> patients = new ArrayList<>();
        saves.forEach((block, saved) -> {
            addWhatNoStationHas(level, where.get(block), saved);
            Deque<Damage> left = new ArrayDeque<>();
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            walk(saved, name, save -> save, left);
            List<Damage> single = List.copyOf(left);
            RandomSource random = RandomSource.create(name.hashCode());
            for (int pair = 0; pair < PAIRS * RandomClickTests.ROUNDS; pair++) {
                left.add(both(single.get(random.nextInt(single.size())), single.get(random.nextInt(single.size()))));
            }
            patients.add(new Patient(level, where.get(block), saved, left, HoleRigs.mending(level, where.get(block))));
        });
        return patients;
    }

    /** What a block saves only at moments no station is caught in: while a tree falls, after half a structure was taken down. */
    private static void addWhatNoStationHas(ServerLevel level, BlockPos at, CompoundTag saved) {
        BlockEntity entity = level.getBlockEntity(at);
        long[] places = {at.above().asLong(), at.above(2).asLong()};
        if (entity instanceof MachineBlockEntity) {
            saved.putBoolean("Lit", true); // Told to a client and never saved; a save that says it changes nothing.
        }
        if (entity instanceof AreaMachineBlockEntity || entity instanceof EnergyInjectorBlockEntity || entity instanceof PhotovoreBlockEntity) {
            saved.putUUID("Placer", new UUID(1, 2));
        }
        if (entity instanceof MachineBlockEntity machine && machine.filterSlot() != null) {
            saved.put("Filter", slotWith(WorldFilterTests.filter(FilterContents.Entry.ofItem(new ItemStack(Items.STONE))), level));
        }
        if (entity instanceof BlockShifterBlockEntity) {
            saved.put("Tool", slotWith(new ItemStack(Items.IRON_PICKAXE), level));
            saved.put("Waiting", OversizedStacks.writeAll(List.of(new ItemStack(Items.COBBLESTONE, 100), new ItemStack(Items.DIRT)), level.registryAccess()));
        }
        if (entity instanceof HarvesterBlockEntity) {
            saved.putString("Sapling", "minecraft:oak_sapling");
            saved.putLong("Foot", places[0]);
            saved.putLongArray("Felling", places);
            saved.putLongArray("Sow", places);
            CompoundTag planted = new CompoundTag();
            planted.putLongArray("minecraft:oak_sapling", places);
            saved.put("Planted", planted);
        } else if (entity instanceof CrateBlockEntity) {
            saved.put("Item", OversizedStacks.write(new ItemStack(Items.IRON_NUGGET), level.registryAccess()));
            saved.putLong("Count", 900);
            saved.put("Main", OversizedStacks.write(new ItemStack(Items.IRON_INGOT), level.registryAccess()));
            saved.putLong("Unit", 9);
        } else if (entity instanceof MultiblockControllerBlockEntity) {
            saved.putLongArray("HalfDown", places);
            saved.putLongArray("LastFloor", places);
            if (entity instanceof StoreBlockEntity) {
                saved.putString("Ring", "steel");
            }
            if (entity instanceof DepotBlockEntity) {
                CompoundTag shown = new CompoundTag();
                shown.putString("minecraft:iron_ingot", "all");
                shown.putString("minecraft:gold_ingot", "minecraft:gold_block");
                saved.put("ShownAs", shown);
            }
            if (entity instanceof FluxVaultBlockEntity) {
                saved.putLong("Sealed", 1_000);
                saved.putString("SealedFrom", "tungsten");
                saved.putString("StoodWith", "steel");
                saved.putLongArray("Opened", new long[]{at.offset(-1, 0, -1).asLong(), at.offset(1, 2, 1).asLong()});
            } else if (entity instanceof ParticleColliderBlockEntity) {
                saved.putUUID("Placer", new UUID(1, 2));
                saved.putString("Refused", "{\"text\":\"no\"}"); // Told to a client and never saved.
            }
        }
    }

    private static CompoundTag slotWith(ItemStack stack, ServerLevel level) {
        ItemStackHandler slot = new ItemStackHandler(1);
        slot.setStackInSlot(0, stack);
        return slot.serializeNBT(level.registryAccess());
    }

    /** The names our block entities save under that no patient's save has: what the walk damages nothing of. */
    private static Set<String> unseen(ServerLevel level, Collection<Patient> patients) {
        Set<String> seen = new TreeSet<>();
        Set<String> all = new TreeSet<>();
        for (Patient patient : patients) {
            Set<String> keys = new TreeSet<>();
            keys(patient.saved(), keys);
            for (Class<?> type = level.getBlockEntity(patient.at()).getClass(); type.getName().startsWith(OURS); type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (field.getName().startsWith("KEY_") && field.getType() == String.class && Modifier.isStatic(field.getModifiers())) {
                        try {
                            field.setAccessible(true);
                            String key = (String) field.get(null);
                            all.add(type.getSimpleName() + "." + key);
                            // The cells of a Flux Rack have a number behind the name.
                            if (keys.stream().anyMatch(one -> one.matches(Pattern.quote(key) + "\\d*"))) {
                                seen.add(type.getSimpleName() + "." + key);
                            }
                        } catch (IllegalAccessException closed) {
                            throw new GameTestAssertException("the rig: " + closed);
                        }
                    }
                }
            }
        }
        all.removeAll(seen);
        return all;
    }

    static void keys(Tag tag, Set<String> into) {
        if (tag instanceof CompoundTag compound) {
            into.addAll(compound.getAllKeys());
            compound.getAllKeys().forEach(key -> keys(compound.get(key), into));
        } else if (tag instanceof ListTag list) {
            list.forEach(one -> keys(one, into));
        }
    }

    /** The second is left undone where the first took away what it damages. */
    private static Damage both(Damage first, Damage second) {
        return new Damage(first.what() + " and " + second.what(), save -> {
            first.done().accept(save);
            try {
                second.done().accept(save);
            } catch (RuntimeException gone) {
                LOGGER.trace("nothing left to damage", gone);
            }
        });
    }

    /** How a tag inside a save is found again in a copy of that save. */
    @FunctionalInterface
    interface Path {
        Tag in(CompoundTag save);
    }

    static void walk(Tag tag, String name, Path path, Deque<Damage> into) {
        if (tag instanceof CompoundTag compound) {
            for (String key : new TreeSet<>(compound.getAllKeys())) {
                if (name.indexOf('.') < 0 && WHERE_IT_STANDS.contains(key)) {
                    continue;
                }
                into.add(new Damage(name + "." + key + " left out", save -> ((CompoundTag) path.in(save)).remove(key)));
                each(compound.get(key), name + "." + key, save -> ((CompoundTag) path.in(save)).get(key),
                        (save, other) -> ((CompoundTag) path.in(save)).put(key, other), into);
            }
        } else if (tag instanceof ListTag list && !list.isEmpty()) {
            into.add(new Damage(name + " emptied", save -> ((ListTag) path.in(save)).clear()));
            into.add(new Damage(name + " cut", save -> ((ListTag) path.in(save)).removeLast()));
            into.add(new Damage(name + " eight times", save -> {
                ListTag there = (ListTag) path.in(save);
                ListTag once = there.copy();
                for (int more = 0; more < 7; more++) {
                    once.forEach(one -> there.add(one.copy()));
                }
            }));
            for (int place : list.size() == 1 ? new int[] {0} : new int[] {0, list.size() - 1}) {
                each(list.get(place), name + "[" + place + "]", save -> ((ListTag) path.in(save)).get(place),
                        (save, other) -> ((ListTag) path.in(save)).set(place, other), into);
            }
        }
    }

    private static void each(Tag tag, String name, Path path, BiConsumer<CompoundTag, Tag> put, Deque<Damage> into) {
        for (Tag other : others(tag)) {
            // A list holds one kind of tag, and refuses another.
            if (!other.equals(tag) && !(name.endsWith("]") && other.getId() != tag.getId())) {
                String told = other.toString();
                into.add(new Damage(name + "=" + (told.length() > 40 ? told.substring(0, 40) + "..." : told), save -> put.accept(save, other)));
            }
        }
        walk(tag, name, path, into);
    }

    private static List<Tag> others(Tag tag) {
        return switch (tag) {
            case ByteTag ignored -> List.of(ByteTag.valueOf(Byte.MIN_VALUE), ByteTag.valueOf((byte) -1), ByteTag.valueOf((byte) 0),
                    ByteTag.valueOf((byte) 1), ByteTag.valueOf(Byte.MAX_VALUE));
            case ShortTag ignored -> List.of(ShortTag.valueOf(Short.MIN_VALUE), ShortTag.valueOf((short) -1), ShortTag.valueOf((short) 0),
                    ShortTag.valueOf(Short.MAX_VALUE));
            case IntTag ignored -> List.of(IntTag.valueOf(Integer.MIN_VALUE), IntTag.valueOf(-1), IntTag.valueOf(0), IntTag.valueOf(1),
                    IntTag.valueOf(1_000), IntTag.valueOf(Integer.MAX_VALUE));
            case LongTag ignored -> List.of(LongTag.valueOf(Long.MIN_VALUE), LongTag.valueOf(-1), LongTag.valueOf(0), LongTag.valueOf(1),
                    LongTag.valueOf(Long.MAX_VALUE));
            case FloatTag ignored -> List.of(FloatTag.valueOf(Float.NaN), FloatTag.valueOf(-1), FloatTag.valueOf(Float.POSITIVE_INFINITY));
            case DoubleTag ignored -> List.of(DoubleTag.valueOf(Double.NaN), DoubleTag.valueOf(-1), DoubleTag.valueOf(Double.MAX_VALUE),
                    DoubleTag.valueOf(Double.POSITIVE_INFINITY));
            case StringTag ignored -> List.of(StringTag.valueOf(""), StringTag.valueOf("nobody:knows_this"), StringTag.valueOf("Not An Id!"),
                    StringTag.valueOf(LONG), StringTag.valueOf("minecraft:dirt"), StringTag.valueOf("minecraft:lava"));
            case IntArrayTag there -> List.of(new IntArrayTag(new int[0]), filled(new int[there.size()], -1), filled(new int[there.size() * 8], 1_000));
            case LongArrayTag there -> List.of(new LongArrayTag(new long[0]), new LongArrayTag(new long[there.size() * 8]),
                    new LongArrayTag(new long[] {BlockPos.asLong(-30_000_000, -64, -30_000_000), BlockPos.asLong(29_999_999, 319, 29_999_999)}));
            case CompoundTag ignored -> List.of(new CompoundTag(), StringTag.valueOf("a text"));
            case ListTag ignored -> List.of(new CompoundTag());
            default -> List.of();
        };
    }

    private static IntArrayTag filled(int[] numbers, int with) {
        Arrays.fill(numbers, with);
        return new IntArrayTag(numbers);
    }

    private static List<ItemEntity> around(ServerLevel level, BlockPos at) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3));
    }

    /** Loads the block from its damaged save and has it live a little: what went wrong, or null. The block is whole again afterwards. */
    private static String bear(Patient patient, Damage damage, ServerPlayer player) {
        ServerLevel level = patient.level();
        BlockPos at = patient.at();
        BlockState state = level.getBlockState(at);
        CompoundTag saved = patient.saved().copy();
        long began = System.nanoTime();
        String when = "before it was loaded";
        try {
            damage.done().accept(saved);
            when = "loading";
            BlockEntity whole = level.getBlockEntity(at);
            if (whole != null) {
                level.removeBlockEntity(at);
            }
            BlockEntity entity = BlockEntity.loadStatic(at, state, saved, level.registryAccess());
            if (entity == null) {
                return "the block does not load at all: " + whyNot(whole, saved, level);
            }
            set(level, entity);
            when = "ticking";
            liveOn(level, at, entity);
            when = "opened";
            player.setPos(at.above().getCenter());
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(at.getCenter(), Direction.UP, at, false));
            player.containerMenu.broadcastFullState();
            String window = windowOfLess(player.containerMenu);
            player.closeContainer();
            if (window != null) {
                return window;
            }
            when = "asked by its neighbours";
            String less = lessThanNothing(level, at);
            if (less != null) {
                return less;
            }
            when = "read by a comparator";
            state.getAnalogOutputSignal(level, at);
            when = "taken down";
            Block.getDrops(state, level, at, entity);
            when = "saved";
            entity.saveWithFullMetadata(level.registryAccess());
            entity.getUpdateTag(level.registryAccess());
            when = "broken";
            level.setBlock(at, Blocks.AIR.defaultBlockState(), QUIETLY);
            int lies = around(level, at).size();
            if (lies > MOST_STACKS_LYING) {
                return "a broken block leaves more than " + MOST_STACKS_LYING + " stacks on the ground";
            }
        } catch (Throwable thrown) {
            return when + ": " + told(thrown);
        } finally {
            player.getInventory().clearContent();
            around(level, at).forEach(ItemEntity::discard);
            level.removeBlockEntity(at);
            level.setBlock(at, state, QUIETLY);
            level.removeBlockEntity(at);
            BlockEntity whole = BlockEntity.loadStatic(at, state, patient.saved(), level.registryAccess());
            if (whole != null) {
                set(level, whole);
            }
            patient.mend().run();
        }
        long took = System.nanoTime() - began;
        return took > SLOW_NANOS ? "it held the server up for more than a second, " + when : null;
    }

    /**
     * Which figure of the open window is below nothing or no number, or null. A screen cuts pictures and bars by those figures,
     * and one that is below nothing throws on the client: whoever opens the block is out of the game (a furnace's fire, 2026-12-28).
     */
    private static String windowOfLess(AbstractContainerMenu menu) throws ReflectiveOperationException {
        for (Class<?> type = menu.getClass(); type.getName().startsWith(OURS); type = type.getSuperclass()) {
            for (Method figure : type.getDeclaredMethods()) {
                if (!SIGNED.contains(figure.getName()) && figure.getParameterCount() == 0 && Modifier.isPublic(figure.getModifiers()) && !Modifier.isStatic(figure.getModifiers())
                        && Set.of(int.class, long.class, float.class, double.class).contains(figure.getReturnType())) {
                    double says = ((Number) figure.invoke(menu)).doubleValue();
                    if (!(says >= 0) || Double.isInfinite(says)) {
                        return "its window's " + type.getSimpleName() + "." + figure.getName() + " is " + (says < 0 ? "below nothing" : "no number");
                    }
                }
            }
        }
        return null;
    }

    /** Which side of the block holds less than nothing of what, or null. */
    private static String lessThanNothing(ServerLevel level, BlockPos at) {
        List<Direction> sides = new ArrayList<>(List.of(Direction.values()));
        sides.add(null);
        for (Direction side : sides) {
            var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side);
            if (energy != null && (energy.getEnergyStored() < 0 || energy.getMaxEnergyStored() < 0)) {
                return "holds less than no FE";
            }
            var tanks = level.getCapability(Capabilities.FluidHandler.BLOCK, at, side);
            for (int tank = 0; tanks != null && tank < tanks.getTanks(); tank++) {
                if (tanks.getFluidInTank(tank).getAmount() < 0 || tanks.getTankCapacity(tank) < 0) {
                    return "holds less than no fluid";
                }
            }
            var slots = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
            for (int slot = 0; slots != null && slot < slots.getSlots(); slot++) {
                if (slots.getStackInSlot(slot).getCount() < 0 || slots.getSlotLimit(slot) < 0) {
                    return "holds less than no items";
                }
            }
        }
        return null;
    }

    /** The load's own exception, which the game keeps for itself. */
    private static String whyNot(BlockEntity whole, CompoundTag saved, ServerLevel level) {
        if (whole == null) {
            return "nothing stood there";
        }
        try {
            BlockEntity again = whole.getType().create(whole.getBlockPos(), whole.getBlockState());
            again.loadWithComponents(saved, level.registryAccess());
            return "and does when asked again";
        } catch (Throwable thrown) {
            return told(thrown);
        }
    }

    static String told(Throwable thrown) {
        StringBuilder told = new StringBuilder(thrown.getClass().getSimpleName());
        int frames = 0;
        for (StackTraceElement line : thrown.getStackTrace()) {
            if (line.getClassName().startsWith(OURS) && !line.getClassName().contains("DamagedSaveTests") && frames++ < 3) {
                told.append(" < ").append(line.getFileName()).append(':').append(line.getLineNumber());
            }
        }
        if (frames == 0 && thrown.getStackTrace().length > 0) {
            told.append(" at ").append(thrown.getStackTrace()[0]);
        }
        return told.toString();
    }

    static void liveOn(ServerLevel level, BlockPos at, BlockEntity entity) {
        for (int tick = 0; tick < TICKS; tick++) {
            tick(level, at, entity.getBlockState(), entity);
        }
    }

    @SuppressWarnings("unchecked")
    static <T extends BlockEntity> void tick(ServerLevel level, BlockPos at, BlockState state, BlockEntity entity) {
        BlockEntityTicker<T> ticker = state.getTicker(level, (BlockEntityType<T>) entity.getType());
        if (ticker != null) {
            ticker.tick(level, at, state, (T) entity);
        }
    }

    /** Puts it into the world with its {@code onLoad}, which the game would call only at the next tick, for all that stood there meanwhile. */
    private static void set(ServerLevel level, BlockEntity entity) {
        level.setBlockEntity(entity);
        try {
            for (String name : List.of("freshBlockEntities", "pendingFreshBlockEntities")) {
                Field fresh = Level.class.getDeclaredField(name);
                fresh.setAccessible(true);
                ((Collection<?>) fresh.get(level)).remove(entity);
            }
        } catch (ReflectiveOperationException changed) {
            throw new GameTestAssertException("the rig: " + changed);
        }
        entity.onLoad();
    }
}
