package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.LotMachineBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.recipe.RawBill;
import dev.symo.actualgenerators.recipe.RecipePage;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModRecipes;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * A pack writes its own recipes for our machines, and a script that writes a nought too many must not end the server. What the
 * format lets through a machine runs, a client is sent and the recipe viewer lays out; what it refuses is one recipe less, told
 * in the log at the start.
 *
 * <p>The walk: of every kind of recipe of ours the ones that together have every field of the kind, each value damaged on its
 * own as in {@link DamagedSaveTests}. What is still read goes over the wire, onto its page and into the calculator, and is then
 * done to every recipe of that kind the format lets it be done to, while the bench's own machines, built and fed, start a lot of
 * it, end it and start the next.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class OddRecipeTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long SLICE_NANOS = 40_000_000L;
    private static final long SLOW_NANOS = 1_000_000_000L;
    private static final int FAR_Z = 170_000;
    private static final int TICKS = 12;

    private OddRecipeTests() {
    }

    /** One damage, and every recipe of its kind in the form it is written in. */
    private record Odd(RecipeSerializer<?> kind, RecipeHolder<?> on, DamagedSaveTests.Damage damage) {
    }

    private record Bench(BenchStations.Station station, List<BlockPos> machines) {
    }

    @GameTest(template = "empty", batch = "oddRecipes", timeoutTicks = 12_000)
    public static void aRecipeWithNonsenseInItStopsNoMachine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        RecipeManager real = level.getRecipeManager();
        Map<RecipeSerializer<?>, Map<RecipeHolder<?>, CompoundTag>> written = new LinkedHashMap<>();
        Deque<Odd> odd = new ArrayDeque<>();
        for (var entry : ModRecipes.RECIPE_SERIALIZERS.getEntries()) {
            Map<RecipeHolder<?>, CompoundTag> kind = new LinkedHashMap<>();
            for (RecipeHolder<?> holder : real.getRecipes()) {
                if (holder.value().getSerializer() == entry.get()) {
                    kind.put(holder, (CompoundTag) Recipe.CODEC.encodeStart(ops, holder.value()).getOrThrow());
                }
            }
            helper.assertTrue(!kind.isEmpty(), "no recipe of the kind " + entry.getId() + " to damage");
            written.put(entry.get(), kind);
            for (RecipeHolder<?> holder : everyField(kind)) {
                Deque<DamagedSaveTests.Damage> damages = new ArrayDeque<>();
                CompoundTag inside = new CompoundTag();
                inside.put("recipe", kind.get(holder));
                DamagedSaveTests.walk(inside, entry.getId().getPath(), save -> save, damages);
                damages.forEach(damage -> odd.add(new Odd(entry.get(), holder, damage)));
            }
        }
        List<BenchStations.Station> stations = BenchStations.all().stream().filter(one -> one.unavailable() == null && runsRecipes(one.name())).toList();
        Map<BenchStations.Station, List<ChunkPos>> places = new LinkedHashMap<>();
        for (BenchStations.Station station : stations) {
            places.put(station, BenchStations.chunksOver(new BlockPos(places.size() * BenchStations.FAR_STEP, 0, FAR_Z), station.claim(), BenchStations.MARGIN));
        }
        places.values().forEach(chunks -> chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true)));
        List<Bench> benches = new ArrayList<>();
        Map<String, String> wrong = new LinkedHashMap<>();
        int all = odd.size();
        int[] refused = new int[1];
        int[] started = new int[1];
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
                .thenExecuteFor(100, () -> stations.forEach(BenchStations.Station::upkeep))
                .thenExecute(() -> {
                    Set<String> idle = new TreeSet<>();
                    places.forEach((station, chunks) -> benches.add(new Bench(station, machines(level, chunks))));
                    benches.forEach(bench -> {
                        if (bench.machines().isEmpty() || play(level, bench) == 0) {
                            idle.add(bench.station().name());
                        }
                    });
                    helper.assertTrue(benches.size() == 8 && idle.isEmpty(), "the rig: of " + benches.size() + " stations none runs in " + idle);
                })
                .thenWaitUntil(() -> {
                    long until = System.nanoTime() + SLICE_NANOS;
                    while (!odd.isEmpty() && System.nanoTime() < until) {
                        Odd one = odd.poll();
                        Recipe<?> read = read(one, written.get(one.kind()).get(one.on()), ops);
                        if (read == null) {
                            refused[0]++;
                            continue;
                        }
                        String fault = live(level, real, one, read, written.get(one.kind()), ops, benches, started);
                        if (fault != null && wrong.putIfAbsent(fault, one.damage().what()) == null) {
                            LOGGER.error("[recipes] {}: {}", one.damage().what(), fault);
                        }
                    }
                    if (!odd.isEmpty()) {
                        throw new GameTestAssertException(odd.size() + " odd recipes to go");
                    }
                })
                .thenExecute(() -> {
                    Set<String> idle = new TreeSet<>();
                    benches.forEach(bench -> {
                        if (play(level, bench) == 0) {
                            idle.add(bench.station().name());
                        }
                    });
                    stations.forEach(BenchStations.Station::remove);
                    places.values().forEach(chunks -> chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false)));
                    LOGGER.info("[recipes] {} odd recipes, {} the format refuses, {} lots started, {} kinds of fault", all, refused[0], started[0], wrong.size());
                    if (!wrong.isEmpty()) {
                        String told = wrong.entrySet().stream().map(it -> it.getValue() + ": " + it.getKey()).collect(Collectors.joining("; "));
                        throw new GameTestAssertException(wrong.size() + " faults: " + told.substring(0, Math.min(800, told.length())));
                    }
                    helper.assertTrue(idle.isEmpty(), "with the right recipes back these start nothing any more: " + idle);
                    helper.assertTrue(started[0] > 1_000, "the machines started only " + started[0] + " lots of odd recipes");
                })
                .thenSucceed();
    }

    private static boolean runsRecipes(String station) {
        return station.equals("machine_hall") || station.endsWith("blast_furnace")
                || List.of(ChemicalRecipe.Kind.values()).stream().anyMatch(kind -> BuiltInRegistries.BLOCK.getKey(ModBlocks.plant(kind)).getPath().equals(station));
    }

    /** A time so long that a step of the sum leaves an int comes out long, and not as one tick. */
    @GameTest(template = "empty")
    public static void aRecipeThatTakesForEverIsNeverQuick(GameTestHelper helper) {
        for (int forEver : new int[] {800_000_000, Integer.MAX_VALUE}) {
            int first = ResonanceCrusherBlockEntity.calibrationTicks(forEver);
            helper.assertTrue(first >= forEver, "a Resonance Crusher takes " + first + " of " + forEver + " for a recipe it does not know");
            for (int high = 1; high <= 24; high++) {
                int ticks = CrudeBlastFurnaceBlockEntity.ticksAtHeight(forEver, high);
                helper.assertTrue(ticks > forEver / 25, "a Crude Blast Furnace " + high + " high takes " + ticks + " of " + forEver);
            }
            for (int heat : new int[] {1, 1_000, 10_000}) {
                int ticks = ElectricBlastFurnaceBlockEntity.ticksAtHeat(forEver, heat, 1_000);
                helper.assertTrue(ticks > forEver / 1_001, "an Electric Blast Furnace takes " + ticks + " for a recipe of " + heat);
            }
            for (int[] rate : new int[][] {{1, 1}, {1, 1_000}, {1_000, 1}}) {
                int ticks = ChemicalPlantBlockEntity.ticksAt(forEver, rate[0], rate[1]);
                helper.assertTrue(ticks > forEver / 1_001, "a plant takes " + ticks + " at " + rate[0] + " to " + rate[1]);
            }
        }
        helper.succeed();
    }

    /** The longest recipe of the kind, and of the others each that has a field none before it has. */
    private static List<RecipeHolder<?>> everyField(Map<RecipeHolder<?>, CompoundTag> kind) {
        List<RecipeHolder<?>> longest = new ArrayList<>(kind.keySet());
        longest.sort(Comparator.comparingInt((RecipeHolder<?> holder) -> -kind.get(holder).toString().length()).thenComparing(holder -> holder.id().toString()));
        Set<String> seen = new TreeSet<>();
        return longest.stream().filter(holder -> {
            Set<String> fields = new TreeSet<>();
            DamagedSaveTests.keys(kind.get(holder), fields);
            return seen.addAll(fields);
        }).toList();
    }

    private static Recipe<?> read(Odd odd, CompoundTag whole, RegistryOps<Tag> ops) {
        CompoundTag inside = new CompoundTag();
        inside.put("recipe", whole.copy());
        try {
            odd.damage().done().accept(inside);
        } catch (RuntimeException without) {
            // A field this recipe of the kind does not have.
            return null;
        }
        Recipe<?> read = inside.contains("recipe") ? Recipe.CODEC.parse(ops, inside.get("recipe")).result().orElse(null) : null;
        return read != null && read.getSerializer() == odd.kind() ? read : null;
    }

    private static String live(ServerLevel level, RecipeManager real, Odd odd, Recipe<?> read, Map<RecipeHolder<?>, CompoundTag> kind,
                               RegistryOps<Tag> ops, List<Bench> benches, int[] started) {
        long began = System.nanoTime();
        String when = "sent";
        try {
            RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
            Recipe.STREAM_CODEC.encode(wire, read);
            Recipe.STREAM_CODEC.decode(wire);
            wire.release();
            when = "read by the calculator";
            List<RecipeHolder<?>> recipes = new ArrayList<>();
            for (RecipeHolder<?> holder : real.getRecipes()) {
                Recipe<?> instead = kind.containsKey(holder) ? read(odd, kind.get(holder), ops) : null;
                recipes.add(instead == null ? holder : new RecipeHolder<>(holder.id(), instead));
            }
            RecipeManager with = new RecipeManager(level.registryAccess());
            with.replaceRecipes(recipes);
            RawBill raw = new RawBill(with, level.registryAccess());
            for (MultiblockPlan plan : plansFor(read)) {
                Calculator calculator = new Calculator(plan, with, raw);
                calculator.materials();
                for (int choice = 0; choice < Math.min(2, calculator.choices().size()); choice++) {
                    calculator.page();
                    calculator.reach(calculator.rate() * 3);
                    calculator.page();
                    calculator.reach(1.0E12);
                    calculator.page();
                    calculator.press(Calculator.Act.CHOICE, 0, 1);
                }
            }
            when = "laid out as a page";
            page(read);
            if (!(read instanceof ChemicalRecipe || read instanceof BlastSmeltingRecipe || read instanceof CrushingRecipe)) {
                return null;
            }
            when = "run";
            swap(level.getServer(), with);
            for (Bench bench : benches) {
                when = "run in the " + bench.station().name();
                started[0] += play(level, bench);
            }
        } catch (Throwable thrown) {
            return when + ": " + DamagedSaveTests.told(thrown);
        } finally {
            swap(level.getServer(), real);
        }
        return System.nanoTime() - began > SLOW_NANOS ? "it held the server up for more than a second, " + when : null;
    }

    /** The boxes whose calculator shows a recipe of this kind; one that nothing smelts or refines is only looked at for what a box costs. */
    private static List<MultiblockPlan> plansFor(Recipe<?> recipe) {
        if (recipe instanceof ChemicalRecipe chemical) {
            return List.of(MultiblockPlan.of(ModBlocks.plant(chemical.kind())));
        }
        return recipe instanceof BlastSmeltingRecipe
                ? List.of(MultiblockPlan.of(ModBlocks.CRUDE_BLAST_FURNACE.get()), MultiblockPlan.of(ModBlocks.ELECTRIC_BLAST_FURNACE.get()))
                : List.of(MultiblockPlan.of(ModBlocks.GEOTHERMAL_TAP.get()));
    }

    private static void page(Recipe<?> recipe) {
        if (recipe instanceof ChemicalRecipe chemical) {
            for (MultiblockPlan size : MultiblockPlan.of(ModBlocks.plant(chemical.kind())).sizes()) {
                RecipePage.of(chemical, size);
            }
        } else if (recipe instanceof BlastSmeltingRecipe blast) {
            for (MultiblockPlan size : MultiblockPlan.of(ModBlocks.ELECTRIC_BLAST_FURNACE.get()).sizes()) {
                RecipePage.of(blast, MultiblockPlan.of(ModBlocks.CRUDE_BLAST_FURNACE.get()), size);
                RecipePage.of(blast, null, size);
            }
        } else if (recipe instanceof CrushingRecipe crushing) {
            RecipePage.of(crushing);
        }
    }

    private static List<BlockPos> machines(ServerLevel level, Collection<ChunkPos> chunks) {
        List<BlockPos> machines = new ArrayList<>();
        for (ChunkPos chunk : chunks) {
            for (BlockEntity entity : level.getChunk(chunk.x, chunk.z).getBlockEntities().values()) {
                if (entity instanceof LotMachineBlockEntity || entity instanceof CrudeBlastFurnaceBlockEntity || entity instanceof ResonanceCrusherBlockEntity) {
                    machines.add(entity.getBlockPos());
                }
            }
        }
        return machines;
    }

    /** Ends what the machines have in hand and has them start anew, three times over: how many lots they started. */
    private static int play(ServerLevel level, Bench bench) {
        int started = 0;
        try {
            for (int tick = 0; tick < TICKS; tick++) {
                bench.station().upkeep();
                for (BlockPos at : bench.machines()) {
                    BlockEntity machine = level.getBlockEntity(at);
                    if (tick % 4 == 0) {
                        allButDone(machine);
                    }
                    int before = progress(machine).getInt(machine);
                    DamagedSaveTests.tick(level, at, machine.getBlockState(), machine);
                    int after = progress(machine).getInt(machine);
                    // The crusher at its fastest starts and ends a batch in one tick; the station empties it before the next.
                    if (after > 0 && (before == 0 || after < before)
                            || machine instanceof ResonanceCrusherBlockEntity crusher && !crusher.outputHandler().getStackInSlot(0).isEmpty()) {
                        started++;
                    }
                }
            }
        } catch (ReflectiveOperationException changed) {
            throw new GameTestAssertException("the rig: " + changed);
        }
        return started;
    }

    private static void allButDone(BlockEntity machine) throws ReflectiveOperationException {
        Field progress = progress(machine);
        if (progress.getInt(machine) > 0) {
            progress.setInt(machine, machine instanceof CrudeBlastFurnaceBlockEntity furnace ? Math.max(1, furnace.duration() - 1) : MachineBlockEntity.WHOLE_OPERATION - 1);
        }
    }

    private static Field progress(BlockEntity machine) throws ReflectiveOperationException {
        Class<?> type = machine instanceof LotMachineBlockEntity ? LotMachineBlockEntity.class : machine.getClass();
        Field progress = type.getDeclaredField("progress");
        progress.setAccessible(true);
        return progress;
    }

    /** What {@code /reload} does with the recipes: another manager in the place of the one before. */
    private static void swap(MinecraftServer server, RecipeManager recipes) {
        try {
            Method held = MinecraftServer.class.getMethod("getServerResources");
            Object resources = held.invoke(server);
            Method managers = resources.getClass().getDeclaredMethod("managers");
            managers.setAccessible(true);
            Field field = ReloadableServerResources.class.getDeclaredField("recipes");
            field.setAccessible(true);
            field.set(managers.invoke(resources), recipes);
        } catch (ReflectiveOperationException changed) {
            throw new GameTestAssertException("the rig: " + changed);
        }
        if (server.getRecipeManager() != recipes) {
            throw new GameTestAssertException("the rig: the recipes were not exchanged");
        }
    }
}
