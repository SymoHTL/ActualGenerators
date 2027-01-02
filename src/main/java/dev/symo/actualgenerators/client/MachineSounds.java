package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ClientConfig;
import dev.symo.actualgenerators.hole.BlackHoles;
import dev.symo.actualgenerators.hole.Hole;
import dev.symo.actualgenerators.machine.HeardMachines;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.SoundPlace;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.BeamHum;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns what the server says of a machine at work, a sound every two seconds, into one loop that
 * goes on while it is said and fades when it is not. Which machines are heard is {@link
 * HeardMachines}'s; this plays them. A multiblock is heard from the middle of what stands and is
 * as loud there as at its walls ({@link SoundPlace}), which the game's own fading cannot do: those
 * are faded out here, tick by tick. The hum of a Particle Collider whose light is seen goes with that light
 * ({@link BeamHum}).
 *
 * <p>Cost: twice a second, the machines within earshot that work, sorted once, and for each
 * multiblock among them a look over the controllers the client has loaded. Nothing per frame and no
 * walk over the world.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class MachineSounds {
    private static final int LOOK_TICKS = 10;

    private static final HeardMachines HEARD = new HeardMachines();
    private static final Map<SoundPlace, Loop> PLAYING = new HashMap<>();
    private static @Nullable ClientLevel heardIn;
    private static int untilLook;

    private MachineSounds() {
    }

    @SubscribeEvent
    public static void onSound(PlayLevelSoundEvent.AtPosition event) {
        if (!(event.getLevel() instanceof ClientLevel level) || event.getSound() == null) {
            return;
        }
        ResourceLocation sound = event.getSound().value().getLocation();
        if (!sound.getNamespace().equals(ActualGenerators.MODID) || ModSounds.answersAPress(sound)) {
            return;
        }
        if (ModSounds.goesRound(sound)) {
            event.setCanceled(true);
            hearIn(level);
            if (HEARD.beat(SoundPlace.heard(event.getPosition(), event.getSound().value()), sound, event.getNewVolume(), event.getNewPitch(),
                    level.getGameTime())) {
                untilLook = 0;
            }
        } else if (ClientConfig.machineVolume() <= 0) {
            event.setCanceled(true);
        } else {
            float volume = event.getNewVolume() * ClientConfig.machineVolume();
            SoundPlace place = SoundPlace.heard(event.getPosition(), event.getSound().value());
            if (place.near() > 0) {
                event.setCanceled(true);
                Minecraft.getInstance().getSoundManager().play(new Placed(sound, place, volume, event.getNewPitch()));
            } else {
                event.setNewVolume(volume);
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        hearIn(level);
        if (level == null || --untilLook > 0 || HEARD.isEmpty() && PLAYING.isEmpty()) {
            return;
        }
        untilLook = LOOK_TICKS;
        look(minecraft, level);
    }

    private static void look(Minecraft minecraft, ClientLevel level) {
        SoundManager sounds = minecraft.getSoundManager();
        // A loop the game itself ended (its slider at nought, a resource reload) is started again below.
        PLAYING.values().removeIf(loop -> loop.isStopped() || !sounds.isActive(loop));

        List<HeardMachines.Heard> loud = HEARD.loud(minecraft.gameRenderer.getMainCamera().getPosition(),
                level.getGameTime(), place -> stands(level, place));
        float share = ClientConfig.machineVolume();
        boolean audible = share > 0
                && level.tickRateManager().runsNormally()
                && minecraft.options.getSoundSourceVolume(SoundSource.MASTER) > 0
                && minecraft.options.getSoundSourceVolume(SoundSource.BLOCKS) > 0;

        PLAYING.values().forEach(Loop::fade);
        if (!audible) {
            return;
        }
        for (HeardMachines.Heard machine : loud) {
            Loop loop = PLAYING.get(machine.place());
            if (loop == null) {
                loop = new Loop(machine);
                PLAYING.put(machine.place(), loop);
                loop.follow(machine, share);
                sounds.play(loop);
            } else if (loop.getLocation().equals(machine.sound())) {
                loop.follow(machine, share);
            }
        }
    }

    /** Whether what is heard there is still there: a machine's block, a loose black hole, or a multiblock that stands and has its middle there. */
    private static boolean stands(ClientLevel level, SoundPlace place) {
        if (place.near() <= 0) {
            for (Hole hole : BlackHoles.in(level)) {
                if (hole.isLoose() && hole.middle().distanceToSqr(place.at()) < 1) {
                    return true;
                }
            }
            return level.getBlockState(BlockPos.containing(place.at())).getBlock() instanceof MachineBlock;
        }
        for (MultiblockControllerBlockEntity controller : MultiblockControllerBlockEntity.clientControllers(level)) {
            // The game sends a place in floats: millions of blocks out it is a fraction of a block off.
            if (controller.isFormed() && controller.soundPlace().at().distanceToSqr(place.at()) < 1) {
                return true;
            }
        }
        return false;
    }

    /** Another world, or none: nothing heard in the last one is heard here. */
    private static void hearIn(@Nullable ClientLevel level) {
        if (level == heardIn) {
            return;
        }
        heardIn = level;
        HEARD.clear();
        PLAYING.values().forEach(Minecraft.getInstance().getSoundManager()::stop);
        PLAYING.clear();
        untilLook = 0;
    }

    /** A sound of ours at its {@link SoundPlace}. One of a structure is faded out here; the game only says which side it is on. */
    private static class Placed extends AbstractTickableSoundInstance {
        private final SoundPlace place;
        private final int reach;

        private Placed(ResourceLocation sound, SoundPlace place, float volume, float pitch) {
            this(BuiltInRegistries.SOUND_EVENT.get(sound), place, volume, pitch);
        }

        private Placed(SoundEvent sound, SoundPlace place, float volume, float pitch) {
            super(sound, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.place = place;
            this.volume = volume;
            this.pitch = pitch;
            reach = ModSounds.reach(sound);
            attenuation = place.near() > 0 ? Attenuation.NONE : Attenuation.LINEAR;
            x = place.at().x;
            y = place.at().y;
            z = place.at().z;
        }

        final SoundPlace place() {
            return place;
        }

        @Override
        public float getVolume() {
            float loud = super.getVolume();
            return place.near() > 0 ? loud * place.share(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(), reach) : loud;
        }

        @Override
        public void tick() {
        }
    }

    /** One machine's loop: it glides to what the machine last said, and to silence when told to fade. */
    private static final class Loop extends Placed {
        /** From silent to full and back in a second. */
        private static final float VOLUME_A_TICK = 0.05F;
        /** The share of the way to the new pitch a tick covers: a beam that climbs is heard climbing, not stepping. */
        private static final float PITCH_A_TICK = 0.05F;

        private float wantedVolume;
        private float wantedPitch;
        /** What is played of a ring's hum, which goes with its light; of every other machine null. */
        private final BeamHum.@Nullable Played ring;

        private Loop(HeardMachines.Heard machine) {
            super(machine.sound(), machine.place(), 0, machine.pitch());
            ring = machine.sound().equals(ModSounds.COLLIDER_BEAM.getId()) ? new BeamHum.Played(machine.pitch()) : null;
            looping = true;
            delay = 0;
        }

        private void follow(HeardMachines.Heard machine, float share) {
            wantedVolume = machine.volume() * share;
            wantedPitch = machine.pitch();
        }

        private void fade() {
            wantedVolume = 0;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public float getVolume() {
            return ring == null ? super.getVolume() : super.getVolume() * ring.swell();
        }

        @Override
        public void tick() {
            volume += Math.clamp(wantedVolume - volume, -VOLUME_A_TICK, VOLUME_A_TICK);
            if (ring == null) {
                pitch += (wantedPitch - pitch) * PITCH_A_TICK;
            } else {
                follow(ring);
            }
            if (wantedVolume <= 0 && volume <= 0) {
                stop();
            }
        }

        private void follow(BeamHum.Played ring) {
            ColliderLights.Heard seen = ColliderLights.heard(place(), Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
            if (seen == null) {
                ring.follow(wantedPitch);
            } else {
                ring.follow(seen.pitch(), seen.swell(), seen.off());
            }
            pitch = ring.pitch();
            x = place().at().x + ring.off().x;
            y = place().at().y + ring.off().y;
            z = place().at().z + ring.off().z;
        }
    }
}
