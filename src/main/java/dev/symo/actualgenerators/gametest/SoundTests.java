package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.machine.HeardMachines;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.SoundPlace;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.processing.ChemicalReactorBlockEntity;
import dev.symo.actualgenerators.processing.DrillingRigBlockEntity;
import dev.symo.actualgenerators.processing.GrowthChamberBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.RefineryBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModSounds;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * What the mod is heard to do, up to the packet: which sound the server says, where, how often and
 * at what pitch, and which of the machines at work a player's game plays ({@link HeardMachines}).
 * The playing itself, {@code client/MachineSounds}, is client code no gametest loads.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SoundTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final String RING = "ring";
    private static final BlockPos MACHINE = new BlockPos(1, 1, 1);
    private static final BlockPos OTHER = new BlockPos(3, 1, 3);
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final String ASSETS = "/assets/" + ActualGenerators.MODID + "/";

    private SoundTests() {
    }

    // ------------------------------------------------------------------ the files

    /**
     * Every sound registered has its entry in {@code sounds.json}, one clip that is there and in
     * one channel (the game places no other in the world), and a subtitle in every shipped
     * language, and fades out over the distance it is sent; and there is no entry and no clip that nothing plays.
     */
    @GameTest(template = PLATFORM)
    public static void everySoundHasItsClipAndItsSubtitle(GameTestHelper helper) {
        JsonObject index = JsonParser.parseString(new String(bytes(ASSETS + "sounds.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        List<String> wrong = new ArrayList<>();
        Set<String> entries = new HashSet<>(index.keySet());
        Set<String> clips = clips();
        for (var holder : ModSounds.SOUND_EVENTS.getEntries()) {
            ResourceLocation id = holder.getId();
            if (!entries.remove(id.getPath())) {
                wrong.add(id + " has no entry in sounds.json");
                continue;
            }
            JsonObject entry = index.getAsJsonObject(id.getPath());
            JsonArray sounds = entry.getAsJsonArray("sounds");
            String clip = ModSounds.file(id);
            String named = sounds.get(0).isJsonObject()
                    ? sounds.get(0).getAsJsonObject().get("name").getAsString() : sounds.get(0).getAsString();
            if (sounds.size() != 1 || !named.equals(ActualGenerators.MODID + ":" + clip)) {
                wrong.add(id + " names " + sounds + " and not the clip " + clip);
            } else if (!clips.remove(clip)) {
                wrong.add(id + " has no clip " + clip + ".ogg");
            } else if (channels(bytes(ASSETS + "sounds/" + clip + ".ogg")) != 1) {
                wrong.add(id + " is not in one channel");
            }
            // What the server sends to so many blocks is faded out by the client over as many, or it ends at a wall.
            int faded = sounds.get(0).isJsonObject() && sounds.get(0).getAsJsonObject().has("attenuation_distance")
                    ? sounds.get(0).getAsJsonObject().get("attenuation_distance").getAsInt() : 16;
            if (faded != ModSounds.reach(holder.get())) {
                wrong.add(id + " is sent over " + ModSounds.reach(holder.get()) + " blocks and fades out over " + faded);
            }
            String subtitle = entry.has("subtitle") ? entry.get("subtitle").getAsString() : "";
            for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                if (language.getValue().getOrDefault(subtitle, "").isBlank()) {
                    wrong.add(id + " has no subtitle in " + language.getKey());
                }
            }
        }
        entries.forEach(entry -> wrong.add("sounds.json has " + entry + ", which is no sound of the mod"));
        clips.forEach(clip -> wrong.add("nothing plays " + clip + ".ogg"));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " sounds are not whole: " + String.join("; ", wrong));
        helper.succeed();
    }

    private static byte[] bytes(String resource) {
        try (InputStream in = SoundTests.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new GameTestAssertException("the mod has no " + resource);
            }
            return in.readAllBytes();
        } catch (IOException failed) {
            throw new GameTestAssertException("cannot read " + resource + ": " + failed);
        }
    }

    private static Set<String> clips() {
        Path folder = ModList.get().getModFileById(ActualGenerators.MODID).getFile()
                .findResource("assets/" + ActualGenerators.MODID + "/sounds");
        try (Stream<Path> files = Files.list(folder)) {
            Set<String> clips = new HashSet<>();
            files.map(file -> file.getFileName().toString()).forEach(name -> clips.add(name.replaceFirst("\\.ogg$", "")));
            return clips;
        } catch (IOException failed) {
            throw new GameTestAssertException("cannot list the clips: " + failed);
        }
    }

    /** The channel count of an ogg file: the byte after the version in its first vorbis packet. */
    private static int channels(byte[] ogg) {
        byte[] head = {1, 'v', 'o', 'r', 'b', 'i', 's'};
        for (int at = 0; at < Math.min(ogg.length - 12, 256); at++) {
            int same = 0;
            while (same < head.length && ogg[at + same] == head[same]) {
                same++;
            }
            if (same == head.length) {
                return ogg[at + head.length + 4];
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ which machine says what

    /**
     * Every machine of the registry sounds like something while it works but the three kinds that
     * only hold what passes; a multiblock never sounds like a one-block machine nor like another
     * multiblock (the Refinery and the Chemical Reactor share theirs), and
     * what is said stays inside what the game plays.
     */
    @GameTest(template = PLATFORM)
    public static void everyMachineSoundsLikeSomethingWhileItWorks(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Set<ResourceLocation> said = new HashSet<>();
        Map<ResourceLocation, String> voices = new HashMap<>();
        int machines = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            helper.setBlock(MACHINE, entry.get());
            if (!(helper.getLevel().getBlockEntity(helper.absolutePos(MACHINE)) instanceof MachineBlockEntity machine)) {
                continue;
            }
            machines++;
            WorkSound sound = machine.workSound();
            boolean silent = machine instanceof HatchBlockEntity || machine instanceof SurgeBankBlockEntity
                    || machine instanceof EnergyInjectorBlockEntity || machine instanceof StoreBlockEntity;
            if (silent != (sound == null)) {
                wrong.add(entry.getId().getPath() + (silent ? " only holds what passes and says it works" : " works in silence"));
            }
            if (sound == null) {
                continue;
            }
            ResourceLocation id = sound.sound().get().getLocation();
            said.add(id);
            if (!ModSounds.goesRound(id)) {
                wrong.add(entry.getId().getPath() + " works to " + id + ", which does not go round");
            }
            if (machine instanceof MultiblockControllerBlockEntity && id.equals(ModSounds.MACHINE_HUM.getId())) {
                wrong.add(entry.getId().getPath() + " is a multiblock and hums like a one-block machine");
            }
            if (machine instanceof MultiblockControllerBlockEntity) {
                String kind = machine instanceof RefineryBlockEntity || machine instanceof ChemicalReactorBlockEntity
                        ? "the plants" : entry.getId().getPath();
                String other = voices.putIfAbsent(id, kind);
                if (other != null && !other.equals(kind)) {
                    wrong.add(entry.getId().getPath() + " sounds like " + other);
                }
            }
            if (sound.volume() <= 0 || sound.volume() > 1 || sound.pitch() < 0.5F || sound.pitch() > 2.0F) {
                wrong.add(entry.getId().getPath() + " asks for a volume or a pitch the game does not play: " + sound);
            }
        }
        helper.setBlock(MACHINE, Blocks.AIR);
        for (var holder : ModSounds.SOUND_EVENTS.getEntries()) {
            if (ModSounds.goesRound(holder.getId()) && !said.contains(holder.getId())) {
                wrong.add("no machine works to " + holder.getId());
            }
        }
        helper.assertTrue(machines > 20, "the walk found the machines: " + machines);
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** What pitch says: the crusher its frequency, the collider its beam, the array its size, each from one end to the other. */
    @GameTest(template = ARENA)
    public static void aPitchSaysTheFrequencyTheBeamAndTheSize(GameTestHelper helper) {
        near(helper, ResonanceCrusherBlockEntity.pitchedAt(100).pitch(), ResonanceCrusherBlockEntity.LOWEST_PITCH, "the lowest frequency");
        near(helper, ResonanceCrusherBlockEntity.pitchedAt(1_000).pitch(), ResonanceCrusherBlockEntity.HIGHEST_PITCH, "the highest");
        near(helper, ResonanceCrusherBlockEntity.pitchedAt(0).pitch(), 1.0F, "nothing to crush");

        helper.setBlock(MACHINE, ModBlocks.PARTICLE_COLLIDER.get());
        ParticleColliderBlockEntity ring = EnergyBalanceTests.at(helper, MACHINE, ParticleColliderBlockEntity.class);
        near(helper, ring.workSound().pitch(), ParticleColliderBlockEntity.SLOWEST_PITCH, "a ring without a beam");

        helper.setBlock(MACHINE, ModBlocks.TESLA_ARRAY.get());
        TeslaArrayBlockEntity array = EnergyBalanceTests.at(helper, MACHINE, TeslaArrayBlockEntity.class);
        helper.assertValueEqual(array.size(), 1, "an array set to its smallest");
        near(helper, array.workSound().pitch(), TeslaArrayBlockEntity.SMALLEST_PITCH, "the smallest array");
        for (int step = 1; step < 5; step++) {
            float before = array.workSound().pitch();
            array.setPreviewSize(MultiblockControllerBlockEntity.Extent.WIDTH, step + 1);
            helper.assertTrue(array.workSound().pitch() < before, "a larger array is lower: " + array.workSound().pitch() + " after " + before);
        }
        near(helper, array.workSound().pitch(), TeslaArrayBlockEntity.LARGEST_PITCH, "the largest array");
        helper.setBlock(MACHINE, Blocks.AIR);
        helper.succeed();
    }

    private static void near(GameTestHelper helper, float pitch, float wanted, String what) {
        helper.assertTrue(Math.abs(pitch - wanted) < 0.001F, what + " sounds at " + pitch + " and not at " + wanted);
    }

    // ------------------------------------------------------------------ the beat

    /**
     * A machine at work is said every two seconds and no more often, whatever it does in between;
     * one that stands still is not said at all, and one that stops is not said again.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aMachineAtWorkIsHeardEveryTwoSecondsAndAnIdleOneNever(GameTestHelper helper) {
        MultiblockRigs.Fork fork = new MultiblockRigs.Fork(new BlockPos(1, 1, 2), ResonanceCrusherBlockEntity.MIN_STOP);
        MultiblockRigs.Fork idle = new MultiblockRigs.Fork(new BlockPos(6, 1, 2), ResonanceCrusherBlockEntity.MIN_STOP);
        ResourceLocation hum = ModSounds.CRUSHER_WORK.getId();
        Ear ear = new Ear(helper);
        helper.startSequence()
                .thenExecute(() -> {
                    fork.build(helper, MachineTier.NONE);
                    idle.build(helper, MachineTier.NONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(fork.crusher(helper).isFormed() && idle.crusher(helper).isFormed(), "the rig: two forks stand"))
                .thenExecute(() -> {
                    fork.give(helper, new ItemStack(Items.IRON_ORE, 64));
                    idle.power(helper);
                })
                .thenExecuteFor(3 * WorkSound.BEAT_TICKS, () -> fork.power(helper))
                .thenExecute(() -> {
                    List<Heard> beats = ear.of(fork.controller(), hum);
                    helper.assertValueEqual(beats.size(), 3, "beats in " + 3 * WorkSound.BEAT_TICKS + " ticks of work");
                    for (int beat = 1; beat < beats.size(); beat++) {
                        helper.assertValueEqual(beats.get(beat).at() - beats.get(beat - 1).at(), (long) WorkSound.BEAT_TICKS,
                                "ticks from one beat to the next");
                    }
                    WorkSound sound = fork.crusher(helper).workSound();
                    helper.assertTrue(beats.getLast().pitch() == sound.pitch() && sound.pitch() != 1.0F,
                            "at the pitch of the iron ore's frequency, " + sound.pitch() + ": " + beats.getLast().pitch());
                    helper.assertValueEqual(ear.count(idle.controller(), hum), 0, "sounds of the crusher with nothing to crush");
                    fork.crusher(helper).energyStorage().setEnergy(0);
                    ear.heard.clear();
                })
                .thenIdle(2 * WorkSound.BEAT_TICKS)
                .thenExecute(() -> {
                    ear.close();
                    helper.assertValueEqual(ear.count(fork.controller(), hum), 0, "sounds of the crusher once its power is gone");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the strikes

    /**
     * A multiblock is heard once when it forms: not again while it stands, not when its chunk
     * comes back, and again when a wall taken out is laid back.
     */
    @GameTest(template = ARENA)
    public static void aMultiblockIsHeardWhenItFormsAndNotWhenItIsLoaded(GameTestHelper helper) {
        Ear ear = new Ear(helper);
        BlockPos controller = CrudeBlastFurnaceTests.CONTROLLER;
        BlockPos wall = CORNER.offset(0, 2, 1);
        helper.startSequence()
                .thenExecute(() -> CrudeBlastFurnaceTests.build(helper, 4))
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).isFormed(), "the furnace stands");
                    helper.assertValueEqual(ear.count(controller, ModSounds.MULTIBLOCK_FORMS.getId()), 1, "times it was heard to form");
                    Saves.reload(helper, controller);
                })
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).isFormed(), "it stands after a load");
                    helper.assertValueEqual(ear.count(controller, ModSounds.MULTIBLOCK_FORMS.getId()), 1, "times it was heard to form, loaded again");
                    helper.setBlock(wall, Blocks.AIR);
                })
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(!CrudeBlastFurnaceTests.furnace(helper).isFormed(), "a brick is out of it");
                    helper.setBlock(wall, ModBlocks.REFRACTORY_BRICKS.get());
                })
                .thenExecuteAfter(10, () -> {
                    ear.close();
                    helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).isFormed(), "and back in");
                    helper.assertValueEqual(ear.count(controller, ModSounds.MULTIBLOCK_FORMS.getId()), 2, "times it was heard to form, laid back");
                })
                .thenSucceed();
    }

    /**
     * A multiblock plays its sounds from its middle. Every kind of multiblock at every size it comes in: its work, a
     * strike and its forming are heard from the middle of the box it stands in, by somebody at its controller as loud
     * as in that middle, and as far out from there as the sound itself carries.
     */
    @GameTest(template = PLATFORM)
    public static void everyMultiblockIsHeardFromItsMiddle(GameTestHelper helper) {
        BlockPos controller = helper.absolutePos(MACHINE);
        Set<String> wrong = new TreeSet<>();
        Set<Block> kinds = new HashSet<>();
        int heard = 0;
        double furthest = 0;
        for (MultiblockPlan plan : MultiblockPlan.standing()) {
            for (MultiblockPlan size : plan.sizes()) {
                Structure box = size.box();
                BlockPos front = BlockPos.betweenClosedStream(box.min(), box.max()).filter(pos -> size.blockAt(box, pos) == size.block())
                        .findFirst().map(BlockPos::immutable).orElseThrow(() -> new GameTestAssertException("no controller in " + box.describe()));
                BlockPos by = controller.subtract(front);
                Structure stands = new Structure(box.min().offset(by), box.max().offset(by), List.of(), List.of());
                helper.setBlock(MACHINE, size.stateAt(box, front));
                MultiblockControllerBlockEntity machine = EnergyBalanceTests.at(helper, MACHINE, MultiblockControllerBlockEntity.class);
                CompoundTag save = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
                save.put("Structure", stands.save());
                machine.loadWithComponents(save, helper.getLevel().registryAccess());
                String what = BuiltInRegistries.BLOCK.getKey(size.block()).getPath() + " " + box.describe();
                helper.assertTrue(machine.isFormed(), "the rig: it stands, " + what);
                kinds.add(size.block());

                Vec3 middle = new Vec3((stands.min().getX() + stands.max().getX() + 1) / 2.0, (stands.min().getY() + stands.max().getY() + 1) / 2.0,
                        (stands.min().getZ() + stands.max().getZ() + 1) / 2.0);
                Ear ear = new Ear(helper);
                makeHeard(machine);
                ear.close();
                helper.assertValueEqual(ear.heard.size(), machine.workSound() == null ? 1 : 2, "sounds of " + what);
                for (Heard sound : ear.heard) {
                    heard++;
                    double away = middle.distanceTo(controller.getCenter());
                    furthest = Math.max(furthest, away);
                    int reach = ModSounds.reach(BuiltInRegistries.SOUND_EVENT.get(sound.sound()));
                    if (!sound.from().equals(middle)) {
                        wrong.add(what + ": " + sound.sound().getPath() + " comes from " + sound.from() + " and not from its middle " + middle);
                    }
                    if (sound.sentOver() < away + reach - 0.01) {
                        wrong.add(what + ": " + sound.sound().getPath() + " is sent over " + sound.sentOver() + " blocks and its controller is " + away + " from the middle");
                    }
                    // What a client makes of it, from the sound alone.
                    SoundPlace place = SoundPlace.heard(sound.from(), SoundEvent.createFixedRangeEvent(sound.sound(), (float) sound.sentOver()));
                    Vec3 out = middle.add(away + reach / 2.0, 0, 0);
                    if (place.share(controller.getCenter(), reach) < 0.999F || Math.abs(place.share(out, reach) - 0.5F) > 0.001F) {
                        wrong.add(what + ": " + sound.sound().getPath() + " is " + place.share(controller.getCenter(), reach) + " loud at its controller and "
                                + place.share(out, reach) + " half its reach out from there");
                    }
                }
                helper.setBlock(MACHINE, Blocks.AIR);
            }
        }
        long registered = ModBlocks.BLOCKS.getEntries().stream().filter(entry -> entry.get() instanceof MultiblockControllerBlock).count();
        helper.assertValueEqual((long) kinds.size(), registered, "kinds of multiblock looked at");
        helper.assertTrue(heard > 40 && furthest > 14, "sounds heard: " + heard + ", the furthest controller " + furthest + " from its middle");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " sounds do not come from the middle: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** One beat of its work and one strike, as its tick says them. */
    private static void makeHeard(MachineBlockEntity machine) {
        try {
            Method beat = MachineBlockEntity.class.getDeclaredMethod("beat", ServerLevel.class, boolean.class);
            beat.setAccessible(true);
            beat.invoke(machine, machine.getLevel(), true);
            Method strike = MachineBlockEntity.class.getDeclaredMethod("strike", Supplier.class, float.class, float.class);
            strike.setAccessible(true);
            strike.invoke(machine, ModSounds.MULTIBLOCK_FORMS, 0.7F, 1.0F);
        } catch (ReflectiveOperationException renamed) {
            throw new GameTestAssertException("a machine's beat and strike: " + renamed);
        }
    }

    /** Puts the rig that many blocks above where it stands: no save says so, since less than no depth is damage. */
    private static void above(DrillingRigBlockEntity rig, int blocks) {
        try {
            Field depth = DrillingRigBlockEntity.class.getDeclaredField("depth");
            depth.setAccessible(true);
            depth.setInt(rig, -blocks);
        } catch (ReflectiveOperationException renamed) {
            throw new GameTestAssertException("the rig's depth: " + renamed);
        }
    }

    /** A fitted rig drills a block faster than a strike lasts and is heard to strike once a second, not for every block. */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aFastRigIsHeardToStrikeOnceASecond(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, ChemicalRecipe.Kind.DRILLING, 1);
        Ear ear = new Ear(helper);
        int[] depth = new int[1];
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, ChemicalRecipe.Kind.DRILLING, 1, false))
                .thenExecuteAfter(2, () -> {
                    NewMachineTests.fill(helper, MultiblockRigs.PlantHatches.of(CORNER, ChemicalRecipe.Kind.DRILLING, 1).fluidIn(),
                            new FluidStack(ModFluids.DRILLING_MUD.source().get(), 1_000));
                    // A test's floor is five blocks above the bottom of the world: a rig that far up has a way to go.
                    above(NewMachineTests.rig(helper, controller), 500);
                    EnergyBalanceTests.fit(NewMachineTests.rig(helper, controller), true);
                    NewMachineTests.power(helper, controller);
                    NewMachineTests.rig(helper, controller).wake();
                    ear.heard.clear();
                })
                .thenExecuteFor(6 * WorkSound.STRIKE_TICKS + 5, () -> {
                    NewMachineTests.power(helper, controller);
                    depth[0] = NewMachineTests.rig(helper, controller).depth();
                })
                .thenExecute(() -> {
                    ear.close();
                    List<Heard> clanks = ear.of(controller, ModSounds.RIG_CLANK.getId());
                    helper.assertTrue(clanks.size() >= 3 && clanks.size() <= 7, "strikes in six seconds: " + clanks.size());
                    helper.assertTrue(500 + depth[0] > 2 * clanks.size(), "more blocks than strikes: " + (500 + depth[0]) + " against " + clanks.size());
                    for (int strike = 1; strike < clanks.size(); strike++) {
                        long apart = clanks.get(strike).at() - clanks.get(strike - 1).at();
                        helper.assertTrue(apart >= WorkSound.STRIKE_TICKS, "ticks from one strike to the next: " + apart);
                    }
                })
                .thenSucceed();
    }

    /** A chamber is heard to crack when it is shaken, and a shake that costs it nothing is not heard. */
    @GameTest(template = FIELD, timeoutTicks = 600)
    public static void aShakenChamberIsHeardToCrack(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, ChemicalRecipe.Kind.GROWING, 1);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, ChemicalRecipe.Kind.GROWING, 1);
        Vec3 blast = helper.absoluteVec(new Vec3(10.5, 2.5, 3.5));
        Ear ear = new Ear(helper);
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, ChemicalRecipe.Kind.GROWING, 1, true))
                .thenExecuteAfter(2, () -> {
                    helper.getLevel().explode(null, blast.x, blast.y, blast.z, 0.5F, Level.ExplosionInteraction.NONE);
                    helper.assertValueEqual(ear.count(controller, ModSounds.CHAMBER_CRACK.getId()), 0, "cracks of a chamber with nothing in it");
                    NewMachineTests.put(helper, hatches.itemIn(), Items.QUARTZ, 2);
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("lead_dust"), 2);
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("tungsten_dust"), 2);
                    NewMachineTests.fill(helper, hatches.fluidIn(), new FluidStack(ModFluids.THERMAL_BRINE.source().get(), 100));
                })
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, controller);
                    helper.assertTrue(EnergyBalanceTests.at(helper, controller, GrowthChamberBlockEntity.class).progressFraction() > 0.01, "it grows");
                })
                .thenExecute(() -> {
                    NewMachineTests.load(helper, controller, tag -> tag.putLong("QuietUntil", 0));
                    helper.getLevel().explode(null, blast.x, blast.y, blast.z, 0.5F, Level.ExplosionInteraction.NONE);
                    helper.getLevel().explode(null, blast.x, blast.y, blast.z, 0.5F, Level.ExplosionInteraction.NONE);
                    ear.close();
                    helper.assertValueEqual(ear.count(controller, ModSounds.CHAMBER_CRACK.getId()), 1, "cracks of two explosions at once");
                })
                .thenSucceed();
    }

    /**
     * Two batches in a ring whose magnets are warm, and nothing after them: letting a particle in and a collision
     * have a sound each, and the hum follows the speed in the machine. Each batch is heard to let its particle in
     * once, on the tick the gauge has the speed, and to collide once, when it is through, half its time later. The
     * hum drops when a new particle starts and rises with it, and once nothing is left it falls to its lowest and
     * stops: a handful of beats, not one a tick. One Speed Upgrade is in it, so that a batch is no whole number of
     * beats and a new particle would else be heard up to two seconds late.
     */
    @GameTest(template = FIELD, timeoutTicks = 1600)
    public static void aRingIsHeardToSpeedUpToLetInToCollideAndToSlowDown(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        ResourceLocation letIn = ModSounds.COLLIDER_INSERT.getId();
        ResourceLocation collision = ModSounds.COLLIDER_STRIKE.getId();
        ResourceLocation hum = ModSounds.COLLIDER_BEAM.getId();
        int coast = ServerConfig.COLLIDER_CLIMB_TICKS.get() / ServerConfig.COLLIDER_FALL_FACTOR.get();
        List<Long> reached = new ArrayList<>();
        boolean[] collided = {false};
        int[] longest = {0};
        Ear ear = new Ear(helper);
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, ChemicalRecipe.Kind.COLLIDING, 1, true))
                .thenExecuteAfter(2, () -> {
                    NewMachineTests.ring(helper, controller).upgradeInventory().setStackInSlot(UpgradeType.SPEED.ordinal(),
                            new ItemStack(ModItems.SPEED_UPGRADE.get()));
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("lead_ingot"), 2);
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("nickel_ingot"), 2);
                })
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, controller);
                    longest[0] = Math.max(longest[0], NewMachineTests.ring(helper, controller).duration());
                    boolean now = NewMachineTests.ring(helper, controller).particle().collides();
                    if (now && !collided[0]) {
                        reached.add(helper.getLevel().getGameTime());
                    }
                    collided[0] = now;
                    helper.assertValueEqual(ear.count(controller, collision), 2, "collisions heard of two batches");
                })
                .thenExecuteAfter(coast + 3 * WorkSound.BEAT_TICKS, () -> {
                    ear.close();
                    List<Heard> strikes = besideTheHum(ear, controller);
                    helper.assertValueEqual(strikes.stream().map(Heard::sound).toList(), List.of(letIn, collision, letIn, collision),
                            "what is heard beside the hum");
                    helper.assertValueEqual(reached.size(), 2, "particles let in by the gauge");
                    for (int batch = 0; batch < 2; batch++) {
                        Heard in = strikes.get(2 * batch);
                        Heard out = strikes.get(2 * batch + 1);
                        helper.assertTrue(Math.abs(in.at() - reached.get(batch)) <= 1, "it is heard at " + in.at()
                                + " and the gauge has the speed at " + reached.get(batch));
                        helper.assertTrue(out.at() - in.at() >= 5 * WorkSound.STRIKE_TICKS, "the collision comes "
                                + (out.at() - in.at()) + " ticks after the insertion");
                        helper.assertValueEqual(in.volume(), 0.6F, "volume of a particle let in");
                        helper.assertValueEqual(out.volume(), 1F, "volume of a collision");
                    }
                    long between = strikes.get(2).at() - strikes.get(1).at();
                    long after = strikes.get(3).at() - strikes.get(2).at();
                    helper.assertTrue(Math.abs(between - after) <= after / 10, "half a batch speeds up and half collides: " + between
                            + " ticks and " + after);
                    List<Heard> hums = ear.of(controller, hum);
                    helper.assertTrue(hums.stream().allMatch(one -> one.volume() <= 0.5F), "the hum leaves room for both");
                    List<Heard> ride = during(hums, strikes.get(1).at(), strikes.get(2).at());
                    List<Heard> before = during(hums, strikes.get(0).at(), strikes.get(1).at());
                    helper.assertTrue(ride.size() >= 3 && !before.isEmpty(), "beats of the second ride: " + ride);
                    helper.assertTrue(longest[0] % WorkSound.BEAT_TICKS != 0, "the rig: a batch of " + longest[0] + " ticks");
                    long late = ride.getFirst().at() - strikes.get(1).at();
                    helper.assertTrue(late <= 1, "a new particle is heard at once, and not " + late + " ticks after the last collision");
                    helper.assertTrue(ride.getFirst().pitch() < before.getLast().pitch() - 0.5F, "and it starts low: "
                            + ride.getFirst() + " after " + before.getLast());
                    ordered(helper, ride, true);
                    List<Heard> end = during(hums, strikes.get(3).at(), Long.MAX_VALUE);
                    helper.assertTrue(end.size() >= 4 && end.size() <= coast / WorkSound.BEAT_TICKS + 1, "beats while it slows down over "
                            + coast + " ticks: " + end);
                    ordered(helper, end, false);
                    near(helper, end.getLast().pitch(), ParticleColliderBlockEntity.SLOWEST_PITCH, "the last of it");
                })
                .thenSucceed();
    }

    /** What a ring is heard to do beside its hum, once it stands. */
    private static List<Heard> besideTheHum(Ear ear, BlockPos ring) {
        return ear.at(ring).stream().filter(one -> !one.sound().equals(ModSounds.COLLIDER_BEAM.getId())
                && !one.sound().equals(ModSounds.MULTIBLOCK_FORMS.getId())).toList();
    }

    private static List<Heard> during(List<Heard> heard, long after, long until) {
        return heard.stream().filter(one -> one.at() > after && one.at() <= until).toList();
    }

    /** Each higher than the one before it, or each lower; the last may stand where the one before it does. */
    private static void ordered(GameTestHelper helper, List<Heard> beats, boolean rising) {
        for (int beat = 1; beat < beats.size(); beat++) {
            float step = beats.get(beat).pitch() - beats.get(beat - 1).pitch();
            helper.assertTrue((rising ? step > 0 : step < 0) || beat == beats.size() - 1 && step == 0,
                    (rising ? "each higher" : "each lower") + " than the last: " + beats);
        }
    }

    /**
     * Batches too short for a ride of their own: the first particle is heard to be let in, and to collide as soon as its batch is
     * through, though that is less than a second later; the ones after it come at full speed and only their collisions are heard,
     * none less than a second after the last.
     */
    @GameTest(template = RING, timeoutTicks = 1200)
    public static void aRingOfShortBatchesKeepsItsSpeedAndItsStrikesASecondApart(GameTestHelper helper) {
        int stop = 2;
        BlockPos controller = MultiblockRigs.plantController(CORNER, ChemicalRecipe.Kind.COLLIDING, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, ChemicalRecipe.Kind.COLLIDING, stop);
        int[] longest = {0};
        List<String> slower = new ArrayList<>();
        Ear ear = new Ear(helper);
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, ChemicalRecipe.Kind.COLLIDING, stop, true))
                .thenExecuteAfter(2, () -> {
                    ParticleColliderBlockEntity ring = NewMachineTests.ring(helper, controller);
                    ring.upgradeInventory().setStackInSlot(UpgradeType.SPEED.ordinal(),
                            new ItemStack(ModItems.SPEED_UPGRADE.get(), ring.maxUpgrades(UpgradeType.SPEED)));
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("lead_ingot"), 128);
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("nickel_ingot"), 128);
                })
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, controller);
                    ParticleColliderBlockEntity ring = NewMachineTests.ring(helper, controller);
                    longest[0] = Math.max(longest[0], ring.duration());
                    if (ear.count(controller, ModSounds.COLLIDER_STRIKE.getId()) > 0 && ring.particle().now() < 660) {
                        slower.add(ring.particle().toString());
                    }
                    helper.assertTrue(ear.count(controller, ModSounds.COLLIDER_STRIKE.getId()) >= 6, "it collides");
                })
                .thenExecute(() -> {
                    ear.close();
                    helper.assertTrue(longest[0] > 0 && longest[0] < ParticleColliderBlockEntity.RIDE_TICKS, "the rig: a batch of "
                            + longest[0] + " ticks");
                    helper.assertTrue(slower.isEmpty(), "at full speed from batch to batch, and not " + slower);
                    helper.assertValueEqual(ear.count(controller, ModSounds.COLLIDER_INSERT.getId()), 1, "insertions heard");
                    List<Heard> strikes = besideTheHum(ear, controller);
                    long first = strikes.get(1).at() - strikes.get(0).at();
                    helper.assertTrue(first < WorkSound.STRIKE_TICKS, "the first collision is heard " + first
                            + " ticks after the insertion, which is what was left of its batch of " + longest[0]);
                    for (int strike = 2; strike < strikes.size(); strike++) {
                        helper.assertTrue(strikes.get(strike).at() - strikes.get(strike - 1).at() >= WorkSound.STRIKE_TICKS,
                                "a second between two: " + strikes);
                    }
                })
                .thenSucceed();
    }

    /** With a beam that never slows down (config {@code fallFactor} 0) a ring that rests is silent, and not heard for good. */
    @GameTest(template = FIELD, timeoutTicks = 100, batch = "beam_that_never_falls")
    public static void aRingAtRestIsHeardOnlyWhileItSlowsDown(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, ChemicalRecipe.Kind.COLLIDING, 1, true))
                .thenExecuteAfter(2, () -> {
                    ParticleColliderBlockEntity ring = NewMachineTests.ring(helper, controller);
                    long now = helper.getLevel().getGameTime();
                    NewMachineTests.load(helper, controller, tag -> {
                        tag.putInt("Beam", 600);
                        tag.putDouble("Speed", 0.5);
                        tag.putLong("DrivenAt", now - 1);
                    });
                    helper.assertTrue(ring.isFormed() && ring.particle().now() > 0, "the rig: a particle is on its way in a ring at rest, " + ring.particle());
                    int falls = ServerConfig.COLLIDER_FALL_FACTOR.get();
                    List<Integer> beats = new ArrayList<>();
                    try {
                        for (int factor : new int[] {0, falls}) {
                            ServerConfig.COLLIDER_FALL_FACTOR.set(factor);
                            Ear ear = new Ear(helper);
                            ring.serverTick(helper.getLevel(), ring.getBlockPos(), ring.getBlockState());
                            ear.close();
                            beats.add(ear.count(controller, ModSounds.COLLIDER_BEAM.getId()));
                        }
                    } finally {
                        ServerConfig.COLLIDER_FALL_FACTOR.set(falls);
                    }
                    helper.assertValueEqual(beats, List.of(0, 1), "beats of a ring at rest whose beam never slows down, and of one whose beam does");
                })
                .thenSucceed();
    }

    /** A ring hums higher as its beam climbs, and is heard to strike when its batch is through. */
    @GameTest(template = FIELD, timeoutTicks = 600)
    public static void aRingClimbsInPitchAndStrikesWhenItsBatchIsThrough(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        Ear ear = new Ear(helper);
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, ChemicalRecipe.Kind.COLLIDING, 1, false))
                .thenExecuteAfter(2, () -> {
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("lead_ingot"), 1);
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("nickel_ingot"), 1);
                })
                .thenExecuteFor(3 * WorkSound.BEAT_TICKS, () -> NewMachineTests.power(helper, controller))
                .thenExecute(() -> {
                    List<Heard> beats = ear.of(controller, ModSounds.COLLIDER_BEAM.getId());
                    helper.assertTrue(beats.size() >= 3, "beats on the way up: " + beats.size());
                    for (int beat = 1; beat < beats.size(); beat++) {
                        helper.assertTrue(beats.get(beat).pitch() > beats.get(beat - 1).pitch(), "each higher than the last: " + beats);
                    }
                    helper.assertValueEqual(ear.count(controller, ModSounds.COLLIDER_STRIKE.getId()), 0, "strikes with nothing made yet");
                    NewMachineTests.load(helper, controller, tag -> {
                        tag.putInt("Beam", 1_000_000);
                        tag.putInt("Progress", MachineBlockEntity.WHOLE_OPERATION - 1);
                    });
                    EnergyBalanceTests.underWay(helper, NewMachineTests.ring(helper, controller));
                })
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, controller);
                    helper.assertValueEqual(NewMachineTests.ring(helper, controller).lot(), 0, "batches in the ring");
                })
                .thenExecute(() -> {
                    ear.close();
                    helper.assertValueEqual(ear.count(controller, ModSounds.COLLIDER_STRIKE.getId()), 1, "strikes of one batch");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the tool

    /**
     * The Linking Tool is heard to join and to let go, at the pad and at the injector, from every
     * window that does it; a press that changes nothing is not heard.
     */
    @GameTest(template = PLATFORM)
    public static void theLinkingToolIsHeardToJoinAndToLetGo(GameTestHelper helper) {
        BlockPos pad = LogicPadTests.SOURCE_PAD;
        BlockPos second = LogicPadTests.NEAR_PAD;
        BlockPos injector = new BlockPos(4, 1, 4);
        LogicPadTests.barrel(helper, LogicPadTests.SOURCE);
        LogicPadTests.barrel(helper, LogicPadTests.NEAR);
        helper.setBlock(injector, ModBlocks.ENERGY_INJECTOR.get());
        ServerPlayer player = LogicPadTests.testPlayer(helper, "sound_tool_user");
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());
        String name = "Heard to join";
        Ear ear = new Ear(helper);

        LogicPadTests.rightClick(helper, player, pad, false);
        LogicPadTests.picker(helper, player).create(player, name);
        ear.expect(pad, ModSounds.TOOL_LINK.getId(), "a pad on a network of its own");

        LogicPadTests.rightClick(helper, player, second, false);
        LogicPadTests.pick(helper, player, name);
        ear.expect(second, ModSounds.TOOL_LINK.getId(), "a pad on a network picked");

        LogicPadTests.rightClick(helper, player, injector, false);
        LogicPadTests.pick(helper, player, name);
        ear.expect(injector, ModSounds.TOOL_LINK.getId(), "an injector on a network picked");

        // Windows are answered so many a tick, so the hand goes on in the ones after.
        helper.startSequence()
                .thenExecuteAfter(1, () -> joinsAgainAndLetsGo(helper, player, ear, second, name))
                .thenExecuteAfter(1, () -> letsGoInTheirOwnWindows(helper, player, ear, pad, injector))
                .thenSucceed();
    }

    private static void joinsAgainAndLetsGo(GameTestHelper helper, ServerPlayer player, Ear ear, BlockPos second, String name) {
        LogicPadTests.rightClick(helper, player, second, false);
        LogicPadTests.padWindow(helper, player).clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_PICK);
        LogicPadTests.pick(helper, player, name);
        ear.expect(second, null, "a pad put on the network it is on");

        LogicPadTests.rightClick(helper, player, second, false);
        LogicPadTests.padWindow(helper, player).clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_PICK);
        LogicPadTests.picker(helper, player).clickMenuButton(player, NetworkPickerMenu.BUTTON_LEAVE);
        ear.expect(second, ModSounds.TOOL_UNLINK.getId(), "a pad let go in the picker");
    }

    private static void letsGoInTheirOwnWindows(GameTestHelper helper, ServerPlayer player, Ear ear, BlockPos pad, BlockPos injector) {
        LogicPadTests.rightClick(helper, player, pad, false);
        LogicPadTests.padWindow(helper, player).clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_LEAVE);
        ear.expect(pad, ModSounds.TOOL_UNLINK.getId(), "a pad let go in its own window");
        LogicPadTests.padWindow(helper, player).clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_LEAVE);
        ear.expect(pad, null, "a pad on no network let go again");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        LogicPadTests.rightClick(helper, player, injector, false);
        if (!(player.containerMenu instanceof EnergyInjectorMenu window)) {
            throw new GameTestAssertException("the click did not open the injector's window, but "
                    + player.containerMenu.getClass().getSimpleName());
        }
        window.clickMenuButton(player, EnergyInjectorMenu.BUTTON_NETWORK_LEAVE);
        ear.expect(injector, ModSounds.TOOL_UNLINK.getId(), "an injector let go in its own window");
        ear.close();
    }

    // ------------------------------------------------------------------ which of them are played

    /**
     * Of each sound the two nearest machines are played, none past earshot, none that has gone
     * quiet, none that is no longer there; a machine is news when it was silent or changes its sound.
     */
    @GameTest(template = PLATFORM)
    public static void aWallOfMachinesIsTwoMachinesLoud(GameTestHelper helper) {
        HeardMachines heard = new HeardMachines();
        ResourceLocation crusher = ModSounds.CRUSHER_WORK.getId();
        ResourceLocation hum = ModSounds.MACHINE_HUM.getId();
        Vec3 ear = new Vec3(0.5, 0.5, 0.5);
        for (int x = 40; x >= 1; x--) {
            helper.assertTrue(heard.beat(block(x, 0, 0), crusher, 0.5F, 1.0F, 100), "a machine not heard before is news");
        }
        heard.beat(block(0, 9, 0), hum, 0.25F, 1.0F, 100);
        heard.beat(block(0, 0, 19), hum, 0.25F, 1.0F, 100);
        helper.assertValueEqual(places(heard.loud(ear, 100, pos -> true)),
                List.of(new BlockPos(1, 0, 0), new BlockPos(2, 0, 0), new BlockPos(0, 9, 0)), "the machines played among forty crushers and two that hum");

        helper.assertTrue(!heard.beat(block(2, 0, 0), crusher, 0.5F, 1.2F, 140), "the next beat of a machine heard is no news");
        helper.assertTrue(heard.beat(block(3, 0, 0), hum, 0.5F, 1.0F, 140), "another sound from the same place is");
        long quiet = 100 + HeardMachines.QUIET_AFTER;
        helper.assertValueEqual(places(heard.loud(ear, quiet, pos -> true)).getFirst(), new BlockPos(1, 0, 0),
                "a machine is played until its next beat is " + HeardMachines.QUIET_AFTER + " ticks out");
        helper.assertValueEqual(places(heard.loud(ear, quiet + 1, pos -> true)), List.of(new BlockPos(2, 0, 0), new BlockPos(3, 0, 0)),
                "the machines played once the rest have gone quiet");
        helper.assertValueEqual(places(heard.loud(ear, quiet + 1, place -> place.at().x != 2.5)), List.of(new BlockPos(3, 0, 0)),
                "the machines played with one of them taken down");
        helper.assertTrue(heard.loud(ear, 0, pos -> true).isEmpty() && heard.isEmpty(), "a clock set back forgets them all");
        // A structure whose middle is out of earshot is heard beside its wall, before a block that is out of earshot itself.
        SoundPlace ring = new SoundPlace(new Vec3(0.5, 0.5, 30.5), 15);
        heard.beat(ring, crusher, 0.5F, 1.0F, 100);
        heard.beat(block(0, 0, 20), crusher, 0.5F, 1.0F, 100);
        helper.assertValueEqual(heard.loud(ear, 100, place -> true).stream().map(HeardMachines.Heard::place).toList(), List.of(ring),
                "what is played fifteen blocks from the wall of a large machine");
        helper.assertTrue(HeardMachines.QUIET_AFTER > WorkSound.BEAT_TICKS && HeardMachines.QUIET_AFTER < 2 * WorkSound.BEAT_TICKS,
                "a machine is quiet after one beat missed, not two");
        helper.succeed();
    }

    private static List<BlockPos> places(List<HeardMachines.Heard> loud) {
        return loud.stream().map(machine -> BlockPos.containing(machine.place().at())).toList();
    }

    private static SoundPlace block(int x, int y, int z) {
        return SoundPlace.ofBlock(new BlockPos(x, y, z));
    }

    // ------------------------------------------------------------------ the rig

    private record Heard(Vec3 from, double sentOver, ResourceLocation sound, float volume, float pitch, long at) {
    }

    /** Hears every sound the server sends out of this test's level, and answers for one block, or the machine in it, at a time. */
    static final class Ear {
        private final GameTestHelper helper;
        private final List<Heard> heard = new ArrayList<>();
        private final Consumer<PlayLevelSoundEvent.AtPosition> listener = this::hear;

        Ear(GameTestHelper helper) {
            this.helper = helper;
            NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        }

        private void hear(PlayLevelSoundEvent.AtPosition event) {
            if (event.getLevel() == helper.getLevel() && event.getSound() != null
                    && event.getSound().value().getLocation().getNamespace().equals(ActualGenerators.MODID)) {
                heard.add(new Heard(event.getPosition(), event.getSound().value().getRange(event.getNewVolume()), event.getSound().value().getLocation(),
                        event.getNewVolume(), event.getNewPitch(), helper.getLevel().getGameTime()));
            }
        }

        List<Heard> at(BlockPos relative) {
            BlockPos pos = helper.absolutePos(relative);
            Vec3 from = helper.getLevel().getBlockEntity(pos) instanceof MachineBlockEntity machine ? machine.soundPlace().at() : pos.getCenter();
            return heard.stream().filter(sound -> sound.from().equals(from)).toList();
        }

        List<Heard> of(BlockPos relative, ResourceLocation sound) {
            return at(relative).stream().filter(one -> one.sound().equals(sound)).toList();
        }

        int count(BlockPos relative, ResourceLocation sound) {
            return of(relative, sound).size();
        }

        /** What was heard at one block since the last time it was asked: this one sound, or nothing. */
        void expect(BlockPos relative, ResourceLocation sound, String what) {
            helper.assertValueEqual(at(relative).stream().map(Heard::sound).toList(), sound == null ? List.of() : List.of(sound),
                    what + ": what is heard");
            heard.clear();
        }

        void close() {
            NeoForge.EVENT_BUS.unregister(listener);
        }
    }
}
