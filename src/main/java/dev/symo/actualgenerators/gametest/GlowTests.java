package dev.symo.actualgenerators.gametest;

import com.google.gson.JsonObject;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.WorkLights;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StorageRingBlock;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;

/**
 * What of a block shines while its machine works, and only then: the pictures,
 * {@code <texture>_glow} beside a texture; when the server says a machine's lights are on; and which
 * blocks a client draws shining. The drawing itself, {@code client/WorkGlow}, is client code no
 * gametest loads.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class GlowTests {
    private static final String PLATFORM = "platform";
    private static final String GLOW = "_glow";
    /** What a start or a stop of the largest box costs a client, as knowledge/working-lights.md says it. */
    private static final int MOST_PLACES = 8_191;
    private static final int MOST_SECTIONS = 64;
    private static final BlockPos MACHINE = new BlockPos(1, 1, 1);
    private static final BlockPos OTHER = new BlockPos(3, 1, 3);
    private static final int STORE = 5;
    /** What an update tag says of a machine whose lights are on. */
    private static final String LIGHTS_TOLD = "Lit";

    private GlowTests() {
    }

    // ------------------------------------------------------------------ the pictures

    /** What shines of a texture, or null for one nothing does of. */
    static @Nullable BufferedImage glowOf(String texture) {
        String path = "textures/" + ResourceLocation.parse(texture).getPath() + GLOW + ".png";
        return GlowTests.class.getResource("/assets/" + ActualGenerators.MODID + "/" + path) == null ? null : PadLookTests.image(path);
    }

    /** The names of our block textures, as a model says them but without the mod's. */
    private static List<String> textures() {
        Path folder = ModList.get().getModFileById(ActualGenerators.MODID).getFile()
                .findResource("assets/" + ActualGenerators.MODID + "/textures/block");
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".png"))
                    .map(name -> "block/" + name.substring(0, name.length() - 4)).sorted().toList();
        } catch (IOException failed) {
            throw new GameTestAssertException("cannot list the textures: " + failed);
        }
    }

    /** What the client draws by its own code, so that no model names it: the signs on a hatch's faces and flowing Corium. */
    private static final Set<String> DRAWN_BY_CODE = Set.of("block/hatch_marker_both", "block/hatch_marker_input", "block/hatch_marker_input_open",
            "block/hatch_marker_output", "block/hatch_marker_output_open", "block/corium_flow");

    /** A block texture no model names lies in the jar and in the atlas of every client, and nobody sees it. */
    @GameTest(template = PLATFORM)
    public static void everyTextureIsDrawnBySomething(GameTestHelper helper) {
        Path models = ModList.get().getModFileById(ActualGenerators.MODID).getFile().findResource("assets/" + ActualGenerators.MODID + "/models");
        Pattern texture = Pattern.compile('"' + ActualGenerators.MODID + ":(block/[a-z0-9_/]+)\"");
        Set<String> named = new HashSet<>(DRAWN_BY_CODE);
        int read = 0;
        try (Stream<Path> files = Files.walk(models)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                read++;
                texture.matcher(Files.readString(file)).results().forEach(found -> named.add(found.group(1)));
            }
        } catch (IOException failed) {
            throw new GameTestAssertException("cannot read the models: " + failed);
        }
        helper.assertTrue(read > 300, "models read: " + read);
        List<String> names = textures();
        List<String> unseen = names.stream().filter(name -> !name.endsWith(GLOW) && !named.contains(name)).toList();
        helper.assertTrue(unseen.isEmpty(), unseen.size() + " textures nothing draws: " + unseen.stream().limit(6).toList());
        List<String> gone = DRAWN_BY_CODE.stream().filter(name -> !names.contains(name)).sorted().toList();
        helper.assertTrue(gone.isEmpty(), "drawn by code, but there is no such texture: " + gone);
        helper.succeed();
    }

    /** Every glow has the texture it is laid over, of the same size, shines on pixels that texture draws and nowhere else, and shines somewhere. */
    @GameTest(template = PLATFORM)
    public static void everyGlowLiesOnWhatItsTextureDraws(GameTestHelper helper) {
        List<String> names = textures();
        Set<String> wrong = new TreeSet<>();
        int glows = 0;
        for (String name : names) {
            if (!name.endsWith(GLOW)) {
                continue;
            }
            glows++;
            String texture = name.substring(0, name.length() - GLOW.length());
            if (!names.contains(texture)) {
                wrong.add(name + " is the glow of no texture");
                continue;
            }
            BufferedImage drawn = PadLookTests.image("textures/" + texture + ".png");
            BufferedImage glow = glowOf(ActualGenerators.MODID + ":" + texture);
            if (drawn.getWidth() != glow.getWidth() || drawn.getHeight() != glow.getHeight()) {
                wrong.add(name + " is not as large as its texture");
                continue;
            }
            int shining = 0;
            for (int at = 0; at < glow.getWidth() * glow.getHeight(); at++) {
                int x = at % glow.getWidth();
                int y = at / glow.getWidth();
                int alpha = glow.getRGB(x, y) >>> 24;
                shining += alpha == 0 ? 0 : 1;
                if (alpha != 0 && alpha != 255) {
                    wrong.add(name + " is half there at " + x + ", " + y + ": it is drawn with holes and nothing between");
                } else if (alpha == 255 && drawn.getRGB(x, y) >>> 24 != 255) {
                    wrong.add(name + " shines at " + x + ", " + y + ", where its texture has nothing");
                }
            }
            if (shining == 0) {
                wrong.add(name + " has nothing in it");
            }
        }
        helper.assertTrue(glows > 150, "glows looked at: " + glows);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong.stream().limit(6).toList());
        helper.succeed();
    }

    /**
     * Every machine of ours, and every controller as it stands in its box, wears a texture that shines: one that works in the dark looks
     * broken. So does every Storage Ring, whose light says that its band is closed and of which grade it is.
     */
    @GameTest(template = PLATFORM)
    public static void everyMachineHasSomethingThatShines(GameTestHelper helper) {
        ConnectedTextureTests.Looks looks = new ConnectedTextureTests.Looks();
        Set<String> dark = new TreeSet<>();
        int machines = 0;
        int rings = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            boolean ring = block instanceof StorageRingBlock;
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID)
                    || !ring && !(block instanceof EntityBlock kind && kind.newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) instanceof MachineBlockEntity)) {
                continue;
            }
            machines += ring ? 0 : 1;
            rings += ring ? 1 : 0;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                boolean formed = !state.hasProperty(MultiblockCasingBlock.FORMED) || state.getValue(MultiblockCasingBlock.FORMED);
                JsonObject worn = looks.of(state).getAsJsonObject("textures");
                if (formed && worn.entrySet().stream().noneMatch(texture -> glowOf(texture.getValue().getAsString()) != null)) {
                    dark.add(looks.nameOf(state));
                }
            }
        }
        helper.assertTrue(machines > 25 && rings == StorageRing.values().length, "machines looked at: " + machines + ", Storage Rings: " + rings);
        helper.assertTrue(dark.isEmpty(), dark.size() + " blocks have nothing that shines: " + dark);
        helper.succeed();
    }

    // ------------------------------------------------------------------ when

    /**
     * A machine's lights go on with its first tick of work and out two seconds after its last, not sooner and not later: what waits
     * a moment for power does not blink. One that does nothing is dark. That every other machine at work has its lights on too is
     * a line of {@code EnergyBalanceTests}, in each of its rows.
     */
    @GameTest(template = "arena", timeoutTicks = 300)
    public static void aMachineShinesFromItsFirstTickOfWorkToTwoSecondsAfterItsLast(GameTestHelper helper) {
        MultiblockRigs.Fork fork = new MultiblockRigs.Fork(new BlockPos(1, 1, 2), ResonanceCrusherBlockEntity.MIN_STOP);
        MultiblockRigs.Fork idle = new MultiblockRigs.Fork(new BlockPos(6, 1, 2), ResonanceCrusherBlockEntity.MIN_STOP);
        long[] last = new long[1];
        List<String> wrong = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    fork.build(helper, MachineTier.NONE);
                    idle.build(helper, MachineTier.NONE);
                    idle.power(helper);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(fork.crusher(helper).isFormed() && idle.crusher(helper).isFormed(), "the rig: two forks stand");
                    helper.assertFalse(fork.crusher(helper).isLit(), "a crusher with nothing to do shines");
                    fork.give(helper, new ItemStack(Items.IRON_ORE, 64));
                })
                // Fed for a tick, starved for ten, over and over: it stops and starts, and its lights stay.
                .thenExecuteFor(3 * WorkSound.BEAT_TICKS, () -> {
                    ResonanceCrusherBlockEntity machine = fork.crusher(helper);
                    long now = helper.getLevel().getGameTime();
                    if (machine.isWorking()) {
                        last[0] = now;
                    }
                    if (last[0] != 0 && last[0] != now && !machine.isLit()) {
                        wrong.add("dark " + (now - last[0]) + " ticks after work");
                    }
                    machine.energyStorage().setEnergy(now % 11 == 0 ? machine.energyStorage().capacity() : 0);
                })
                .thenExecute(() -> {
                    helper.assertTrue(last[0] != 0, "the rig: it never worked");
                    helper.assertTrue(wrong.isEmpty(), "a crusher that waits for power now and then blinks: " + wrong);
                    helper.assertTrue(fork.crusher(helper).isLit(), "a crusher at work is dark");
                    fork.crusher(helper).energyStorage().setEnergy(0);
                    last[0] = helper.getLevel().getGameTime();
                })
                .thenExecuteFor(2 * WorkSound.BEAT_TICKS, () -> {
                    long since = helper.getLevel().getGameTime() - last[0];
                    boolean lit = fork.crusher(helper).isLit();
                    if (since < WorkSound.BEAT_TICKS - 12 && !lit || since > WorkSound.BEAT_TICKS + 1 && lit) {
                        wrong.add((lit ? "lit " : "dark ") + since + " ticks after it was stopped");
                    }
                })
                .thenExecute(() -> {
                    helper.assertTrue(wrong.isEmpty(), "its lights go out at the wrong time: " + wrong);
                    helper.assertFalse(idle.crusher(helper).isLit(), "a crusher with power and nothing to crush shines");
                })
                .thenSucceed();
    }

    /**
     * What only holds things is lit for as long as it stands, whether something goes in or out or not: a Surge Bank, and the three stores
     * once their box is whole. Nobody is told of it: the update tag of each says nothing of lights before, while and after something
     * went in. An Energy Injector hands FE on and is lit while it does.
     */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void whatHoldsThingsIsLitForAsLongAsItStands(GameTestHelper helper) {
        BlockPos bankAt = new BlockPos(2, 2, 12);
        BlockPos injectorAt = new BlockPos(6, 2, 12);
        helper.setBlock(bankAt, ModBlocks.SURGE_BANK.get());
        helper.setBlock(injectorAt, ModBlocks.ENERGY_INJECTOR.get());
        SurgeBankBlockEntity bank = EnergyBalanceTests.at(helper, bankAt, SurgeBankBlockEntity.class);
        EnergyInjectorBlockEntity injector = EnergyBalanceTests.at(helper, injectorAt, EnergyInjectorBlockEntity.class);
        StoreRigs.Store tank = StoreRigs.tank(helper, new BlockPos(1, 2, 2), STORE).lay(HatchKind.FLUID);
        StoreRigs.Store vault = StoreRigs.vault(helper, new BlockPos(8, 2, 2), STORE);
        StoreRigs.rack(helper, vault.inside(0, 0, 0), 0);
        vault.lay(HatchKind.ENERGY);
        StoreRigs.Store depot = StoreRigs.depot(helper, new BlockPos(15, 2, 2), STORE);
        StoreRigs.crate(helper, depot.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 10);
        depot.lay(HatchKind.ITEM);
        Map<String, Supplier<MachineBlockEntity>> stores = Map.of("Surge Bank", () -> bank,
                "Stratum Tank", tank::tank, "Flux Vault", vault::vault, "Depot", depot::depot);
        // What each took of a thousand, or of ten items.
        Map<String, Supplier<Long>> traffic = Map.of(
                "Surge Bank", () -> (long) bank.energyStorage().receiveEnergy(1_000, false),
                "Energy Injector", () -> (long) injector.energyStorage().receiveEnergy(1_000, false),
                "Stratum Tank", () -> (long) tank.tank().tank().fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE),
                "Flux Vault", () -> (long) vault.vault().energyStorage().receiveEnergy(1_000, false),
                "Depot", () -> (long) depot.depot().stock().insert(new ItemStack(Items.IRON_INGOT), 10, false));
        Set<String> wrong = new TreeSet<>();
        Map<String, MachineBlockEntity> boxes = new TreeMap<>();
        Consumer<String> look = when -> stores.forEach((name, store) -> {
            if (!store.get().isLit()) {
                wrong.add(name + " is dark " + when);
            }
            if (store.get().getUpdateTag(helper.getLevel().registryAccess()).contains(LIGHTS_TOLD)) {
                wrong.add(name + " tells of its lights " + when);
            }
        });
        helper.startSequence()
                .thenExecute(() -> {
                    bank.energyStorage().setEnergy(1_000_000);
                    injector.energyStorage().setEnergy(1_000_000);
                })
                // Longer than the lights of a machine stay on after the last of its work.
                .thenIdle(3 * WorkSound.BEAT_TICKS)
                .thenExecute(() -> {
                    look.accept("while nothing goes in or out");
                    if (injector.isLit()) {
                        wrong.add("Energy Injector shines for what it holds");
                    }
                    traffic.forEach((name, bring) -> helper.assertTrue(bring.get() > 0, "the rig: the " + name + " takes something"));
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    look.accept("while something goes in");
                    if (!injector.isLit()) {
                        wrong.add("Energy Injector is dark while something goes in");
                    }
                })
                .thenIdle(WorkSound.BEAT_TICKS + 5)
                .thenExecute(() -> {
                    look.accept("after the last of it");
                    if (injector.isLit()) {
                        wrong.add("Energy Injector shines on after the last of it");
                    }
                    helper.assertTrue(wrong.isEmpty(), "wrong: " + wrong);
                    for (String name : List.of("Stratum Tank", "Flux Vault", "Depot")) {
                        boxes.put(name, stores.get(name).get());
                    }
                    for (StoreRigs.Store store : List.of(tank, vault, depot)) {
                        helper.setBlock(store.corner(), Blocks.AIR);
                    }
                })
                .thenIdle(5)
                .thenExecute(() -> boxes.forEach((name, store) ->
                        helper.assertFalse(store.isLit(), name + " shines on with a corner of its box gone")))
                .thenSucceed();
    }

    /** A machine without work of its own is lit for as long as it stands, or it is one of these, which are lit while something passes: a new store is none of them. */
    @GameTest(template = PLATFORM)
    public static void onlyWhatHandsOnIsLitByWhatPasses(GameTestHelper helper) {
        Set<String> byTraffic = new TreeSet<>();
        int walked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID) && block instanceof EntityBlock kind
                    && kind.newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) instanceof MachineBlockEntity machine && !machine.hasWork()) {
                walked++;
                if (!machine.isAlwaysLit() && !(machine instanceof HatchBlockEntity)) {
                    byTraffic.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
                }
            }
        }
        helper.assertTrue(walked > 5, "machines without work looked at: " + walked);
        helper.assertValueEqual(byTraffic, Set.of("energy_injector"), "what has no work and goes dark when nothing passes");
        helper.succeed();
    }

    /** Somebody who comes later reads off the block that its lights are on; a save knows nothing of them, and a machine out of one starts dark. */
    @GameTest(template = PLATFORM)
    public static void aLightIsToldWithTheBlockAndNeverSaved(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.RESONANCE_CRUSHER.get());
        ResonanceCrusherBlockEntity machine = EnergyBalanceTests.at(helper, MACHINE, ResonanceCrusherBlockEntity.class);
        var registries = helper.getLevel().registryAccess();
        CompoundTag dark = machine.getUpdateTag(registries);
        machine.lightsTold(true);
        CompoundTag told = machine.getUpdateTag(registries);
        CompoundTag saved = machine.saveWithoutMetadata(registries);
        Set<String> more = new HashSet<>(told.getAllKeys());
        more.removeAll(dark.getAllKeys());
        helper.assertValueEqual(more.size(), 1, "what a client is told besides, of a machine whose lights are on: " + more);
        helper.assertFalse(saved.contains(more.iterator().next()), "a save says that its lights are on");
        // The server's own machine takes no word of a tag on it.
        machine.lightsTold(false);
        machine.loadWithComponents(told, registries);
        helper.assertFalse(machine.isLit(), "a machine out of a save starts with its lights on");
        // The player's own game keeps a copy of a block while it breaks it ahead of the server, and lays that when the server says no.
        ResonanceCrusherBlockEntity seen = new ResonanceCrusherBlockEntity(helper.absolutePos(MACHINE), machine.getBlockState());
        seen.lightsTold(true);
        CompoundTag copy = seen.saveWithoutMetadata(registries);
        helper.assertTrue(copy.contains(more.iterator().next()), "a machine at work is dark for a player whose break was refused");
        seen.removeComponentsFromTag(copy);
        helper.assertFalse(copy.contains(more.iterator().next()), "a picked block says that its lights are on");
        helper.succeed();
    }

    // ------------------------------------------------------------------ where

    /**
     * Every multiblock at every size: what shines is the controller and every block the box is built of, and nothing of what the
     * player fills its inside with, nor any place left empty.
     */
    @GameTest(template = PLATFORM)
    public static void everyMultiblockShinesOnItsBlocksAndOnNothingInIt(GameTestHelper helper) {
        BlockPos controller = helper.absolutePos(MACHINE);
        Set<String> wrong = new TreeSet<>();
        Set<Block> kinds = new HashSet<>();
        for (MultiblockPlan plan : MultiblockPlan.standing()) {
            for (MultiblockPlan size : MultiblockPlanTests.withTheirRings(plan.sizes(), StorageRing.STEEL)) {
                Structure box = size.box();
                BlockPos front = BlockPos.betweenClosedStream(box.min(), box.max()).filter(pos -> size.blockAt(box, pos) == size.block())
                        .findFirst().map(BlockPos::immutable).orElseThrow(() -> new GameTestAssertException("no controller in " + box.describe()));
                BlockPos by = controller.subtract(front);
                helper.setBlock(MACHINE, size.stateAt(box, front));
                MultiblockControllerBlockEntity machine = EnergyBalanceTests.at(helper, MACHINE, MultiblockControllerBlockEntity.class);
                CompoundTag save = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
                save.put("Structure", new Structure(box.min().offset(by), box.max().offset(by), List.of(), List.of()).save());
                machine.loadWithComponents(save, helper.getLevel().registryAccess());
                kinds.add(size.block());
                Set<Long> want = BlockPos.betweenClosedStream(box.min(), box.max())
                        .filter(pos -> size.blockAt(box, pos) != null && !size.fillsTheInside(size.stateAt(box, pos)))
                        .map(pos -> pos.offset(by).asLong()).collect(Collectors.toSet());
                Set<Long> got = LongStream.of(machine.shines()).boxed().collect(Collectors.toSet());
                int sections = (box.max().getX() - box.min().getX() + 30) / 16 * ((box.max().getY() - box.min().getY() + 30) / 16)
                        * ((box.max().getZ() - box.min().getZ() + 30) / 16);
                if (sections > MOST_SECTIONS || got.size() > MOST_PLACES) {
                    wrong.add(BuiltInRegistries.BLOCK.getKey(size.block()).getPath() + " " + box.describe() + ": a start or a stop turns " + got.size()
                            + " places in up to " + sections + " sections");
                }
                if (!want.equals(got)) {
                    Set<Long> missing = new HashSet<>(want);
                    missing.removeAll(got);
                    got.removeAll(want);
                    wrong.add(BuiltInRegistries.BLOCK.getKey(size.block()).getPath() + " " + box.describe() + ": " + missing.size() + " of " + want.size()
                            + " blocks stay dark, " + got.size() + " places shine that are none of them");
                }
            }
        }
        helper.assertTrue(kinds.size() > 10, "multiblocks looked at: " + kinds.size());
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong.stream().limit(8).toList());
        helper.succeed();
    }

    /**
     * A place shines while any machine it belongs to does: a wall two boxes share goes dark with the second of them. What is drawn
     * again is the sections a place in them turned in, each once, and nothing for a word that changes nothing.
     */
    @GameTest(template = PLATFORM, batch = "work_lights")
    public static void aSharedWallShinesWhileEitherOfItsMachinesDoes(GameTestHelper helper) {
        BlockPos one = helper.absolutePos(MACHINE);
        BlockPos two = one.relative(Direction.EAST, 2);
        BlockPos wall = one.east();
        BlockPos far = one.above(16);
        long[] ofOne = {one.asLong(), wall.asLong(), far.asLong()};
        long[] ofTwo = {two.asLong(), wall.asLong()};
        WorkLights.clear();
        try {
            Set<SectionPos> drawn = WorkLights.show(helper.getLevel(), one, ofOne);
            helper.assertValueEqual(drawn, Stream.of(one, wall, far).map(SectionPos::of).collect(Collectors.toSet()), "sections drawn again");
            helper.assertTrue(WorkLights.at(one) && WorkLights.at(wall) && WorkLights.at(far) && !WorkLights.at(two), "the first machine's places shine and no others");
            helper.assertTrue(WorkLights.show(helper.getLevel(), one, ofOne.clone()).isEmpty(), "told the same again, something is drawn again");
            WorkLights.show(helper.getLevel(), two, ofTwo);
            WorkLights.show(helper.getLevel(), one, WorkLights.NONE);
            helper.assertTrue(WorkLights.at(wall) && WorkLights.at(two), "the wall went dark with the first of its two machines");
            helper.assertFalse(WorkLights.at(one) || WorkLights.at(far), "a machine that stopped shines on");
            helper.assertTrue(WorkLights.show(helper.getLevel(), two, new long[]{wall.asLong(), two.asLong()}).isEmpty(),
                    "the same places in another order are drawn again");
            // A box that grew: what it had goes on shining and is not drawn again for it.
            helper.assertValueEqual(WorkLights.show(helper.getLevel(), two, new long[]{wall.asLong(), two.asLong(), far.asLong()}), Set.of(SectionPos.of(far)),
                    "sections drawn again for a box that grew");
            // A coil's last glowing block looks at the one beside it, which may lie in the next section.
            BlockPos last = new BlockPos(15, 70, 8);
            BlockPos first = last.east();
            WorkLights.show(helper.getLevel(), last, new long[]{last.asLong()});
            Set<SectionPos> both = Set.of(SectionPos.of(last), SectionPos.of(first));
            helper.assertValueEqual(WorkLights.show(helper.getLevel(), first, new long[]{first.asLong()}), both, "sections drawn again where a second run goes on");
            helper.assertValueEqual(WorkLights.show(helper.getLevel(), first, WorkLights.NONE), both, "sections drawn again where the second run stopped");
            WorkLights.show(helper.getLevel(), last, WorkLights.NONE);
            WorkLights.show(helper.getLevel(), two, WorkLights.NONE);
            helper.assertFalse(WorkLights.at(wall) || WorkLights.at(two) || WorkLights.at(far), "the last machine stopped and its wall shines on");
        } finally {
            WorkLights.clear();
        }
        helper.succeed();
    }
}
