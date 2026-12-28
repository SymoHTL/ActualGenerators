package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Writes what this version saves into a file, for later versions to read ({@link SavesOfBeforeTests}):
 * {@code ./gradlew runGameTestServer -Precordsaves=<name>}. While the tests play, it looks twice a second at every
 * block entity, network and heat pocket of ours, and at the items that lie or are carried about, and keeps one whenever it has
 * something in it nothing kept so far has: a key, a type of value, a word out of an enum, a switch that is on.
 *
 * <p>Only what this version itself reads back as it wrote it is kept, and nothing that names another mod. The tests
 * that damage a save on purpose are left out. Without the switch nothing here does anything.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class SaveRecorder {
    static final String SAMPLES = "Samples";
    static final String KIND = "Kind";
    static final String STATE = "State";
    static final String SAVED = "Saved";
    static final String BLOCK = "block";
    static final String ITEM = "item";
    static final String NETWORK = "network";
    static final String POCKET = "pocket";
    /** The list of networks in what the manager saves; a sample has one of them in it. */
    static final String NETWORKS = "Networks";
    /** The same of the heat pockets. */
    private static final String POCKETS = "Pockets";

    private static final String FILE = System.getProperty("actualgenerators.recordSaves", "");
    private static final int EVERY_TICKS = 10;
    private static final int FILES_EVERY_TICKS = 200;
    private static final int LARGEST = 40_000;
    private static final Set<String> NAMED_BY_DATA = Set.of("Labels", "LabelTiers", "LabelsDeleted", "Planted");
    private static final Pattern NAMESPACE = Pattern.compile("([a-z0-9_.-]+):[a-z_][a-z0-9_/.]*");
    private static final Pattern CONSTANT = Pattern.compile("[A-Z][A-Z_]+");

    private static final Set<LevelChunk> CHUNKS = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Player> PLAYERS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<String> SEEN = new HashSet<>();
    private static final Map<String, Integer> KEPT = new TreeMap<>();
    private static final ListTag LIST = new ListTag();

    private SaveRecorder() {
    }

    @SubscribeEvent
    public static void onData(AddReloadListenerEvent event) {
        if (!FILE.isEmpty()) {
            Set<String> damaging = new HashSet<>();
            for (Class<?> tests : List.of(DamagedSaveTests.class, DamagedItemTests.class, DamagedNetworkTests.class, DamagedPocketTests.class)) {
                Arrays.stream(tests.getDeclaredMethods()).filter(method -> method.isAnnotationPresent(GameTest.class))
                        .map(Method::getName).map(name -> name.toLowerCase(Locale.ROOT)).forEach(damaging::add);
            }
            GameTestRegistry.getAllTestFunctions().removeIf(test -> damaging.stream().anyMatch(test.testName()::endsWith));
        }
    }

    @SubscribeEvent
    public static void onLoad(ChunkEvent.Load event) {
        if (!FILE.isEmpty() && event.getLevel() instanceof ServerLevel && event.getChunk() instanceof LevelChunk chunk) {
            CHUNKS.add(chunk);
        }
    }

    @SubscribeEvent
    public static void onUnload(ChunkEvent.Unload event) {
        if (!FILE.isEmpty() && event.getChunk() instanceof LevelChunk chunk) {
            CHUNKS.remove(chunk);
        }
    }

    @SubscribeEvent
    public static void onEntity(EntityEvent.EntityConstructing event) {
        if (!FILE.isEmpty() && event.getEntity() instanceof Player player) {
            PLAYERS.add(player);
        }
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        if (FILE.isEmpty() || now % EVERY_TICKS != 0) {
            return;
        }
        HolderLookup.Provider registries = event.getServer().registryAccess();
        for (LevelChunk chunk : List.copyOf(CHUNKS)) {
            for (BlockEntity entity : List.copyOf(chunk.getBlockEntities().values())) {
                if (!entity.isRemoved() && isOurs(BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()).getNamespace())) {
                    block(entity, registries);
                }
            }
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof ItemEntity item) {
                    item(item.getItem(), registries);
                }
            }
        }
        for (Player player : List.copyOf(PLAYERS)) {
            if (player.getInventory() != null) {
                for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                    item(player.getInventory().getItem(slot), registries);
                }
            }
        }
        if (now % FILES_EVERY_TICKS == 0) {
            oneByOne(NETWORK, NETWORKS, LinkNetworkManager.get(event.getServer()), registries);
            for (ServerLevel level : event.getServer().getAllLevels()) {
                oneByOne(POCKET, POCKETS, HeatPockets.get(level), registries);
            }
        }
    }

    /** What lies in a file of its own beside the chunks: a sample for each entry of its list. */
    private static void oneByOne(String kind, String list, SavedData file, HolderLookup.Provider registries) {
        for (Tag entry : file.save(new CompoundTag(), registries).getList(list, Tag.TAG_COMPOUND)) {
            CompoundTag one = new CompoundTag();
            ListTag only = new ListTag();
            only.add(entry.copy());
            one.put(list, only);
            keep(kind, kind, new CompoundTag(), one, () -> readFile(kind, one, registries));
        }
    }

    /** One of those files with one entry, read and saved again. */
    static CompoundTag readFile(String kind, CompoundTag saved, HolderLookup.Provider registries) {
        SavedData file = kind.equals(POCKET) ? HeatPockets.load(saved.copy(), registries) : LinkNetworkManager.load(saved.copy(), registries);
        return file.save(new CompoundTag(), registries);
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        if (FILE.isEmpty()) {
            return;
        }
        CompoundTag whole = new CompoundTag();
        whole.put(SAMPLES, LIST);
        try {
            File folder = new File(FILE).getParentFile();
            if (folder.isDirectory() || folder.mkdirs()) {
                NbtIo.writeCompressed(whole, Path.of(FILE));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ActualGenerators.LOGGER.info("[saves] {} kept: {}", LIST.size(), KEPT);
    }

    private static void block(BlockEntity entity, HolderLookup.Provider registries) {
        CompoundTag saved = entity.saveWithFullMetadata(registries);
        keep(BLOCK, saved.getString("id"), NbtUtils.writeBlockState(entity.getBlockState()), saved, () -> {
            BlockEntity again = BlockEntity.loadStatic(new BlockPos(0, 0, 0), entity.getBlockState(), saved.copy(), registries);
            return again == null ? null : again.saveWithFullMetadata(registries);
        });
    }

    private static void item(ItemStack stack, HolderLookup.Provider registries) {
        if (!stack.isEmpty() && !stack.getComponentsPatch().isEmpty() && isOurs(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())
                && stack.save(registries) instanceof CompoundTag saved) {
            keep(ITEM, saved.getString("id"), new CompoundTag(), saved, () -> readItem(saved, registries));
        }
    }

    /** A stack out of a player's pocket, read and saved again as the game does it; none of our own slots is asked. */
    static CompoundTag readItem(CompoundTag saved, HolderLookup.Provider registries) {
        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), saved.copy()).result()
                .map(stack -> (CompoundTag) stack.save(registries)).orElseGet(CompoundTag::new);
    }

    private static boolean isOurs(String namespace) {
        return ActualGenerators.MODID.equals(namespace);
    }

    private static void keep(String kind, String of, CompoundTag state, CompoundTag saved, Supplier<Tag> again) {
        Set<String> says = new HashSet<>();
        walk(kind + " " + of, saved, says);
        if (SEEN.containsAll(says) || saved.sizeInBytes() > LARGEST) {
            return;
        }
        Matcher names = NAMESPACE.matcher(saved.toString());
        while (names.find()) {
            if (!Set.of("minecraft", "c", "neoforge", ActualGenerators.MODID).contains(names.group(1))) {
                return;
            }
        }
        Tag read = again.get();
        if (read instanceof CompoundTag now) {
            CompoundTag before = saved.copy();
            for (String place : List.of("x", "y", "z")) {
                before.remove(place);
                now.remove(place);
            }
            if (before.equals(now)) {
                SEEN.addAll(says);
                KEPT.merge(of, 1, Integer::sum);
                CompoundTag sample = new CompoundTag();
                sample.putString(KIND, kind);
                sample.put(STATE, state);
                sample.put(SAVED, saved);
                LIST.add(sample);
            }
        }
    }

    /** What a save says, a line each: every key with the type of its value, a constant by its name, a switch by whether it is on. */
    private static void walk(String at, Tag tag, Set<String> says) {
        if (tag instanceof CompoundTag all) {
            String key = at.substring(at.lastIndexOf('/') + 1);
            all.getAllKeys().forEach(name -> walk(at + "/" + (NAMED_BY_DATA.contains(key) ? "*" : name), all.get(name), says));
        } else if (tag instanceof ListTag list) {
            says.add(at + (list.isEmpty() ? " empty" : " list"));
            list.forEach(one -> walk(at + "/", one, says));
        } else if (tag instanceof StringTag text) {
            says.add(at + "=" + (CONSTANT.matcher(text.getAsString()).matches() ? text.getAsString() : text.getAsString().isEmpty() ? "" : "*"));
        } else {
            says.add(at + ":" + tag.getId() + (tag instanceof NumericTag number ? number.getId() == Tag.TAG_BYTE
                    ? "=" + number.getAsByte() : number.getAsDouble() == 0 ? "=0" : "" : ""));
        }
    }
}
