package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ClientConfig;
import dev.symo.actualgenerators.machine.HeardMachines;
import dev.symo.actualgenerators.machine.MachineBlock;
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
import net.minecraft.world.phys.Vec3;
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
 * HeardMachines}'s; this plays them.
 *
 * <p>Cost: twice a second, the machines within earshot that work, sorted once. Nothing per frame
 * and no walk over the world.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class MachineSounds {
    private static final int LOOK_TICKS = 10;

    private static final HeardMachines HEARD = new HeardMachines();
    private static final Map<BlockPos, Loop> PLAYING = new HashMap<>();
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
            if (HEARD.beat(BlockPos.containing(event.getPosition()), sound, event.getNewVolume(), event.getNewPitch(),
                    level.getGameTime())) {
                untilLook = 0;
            }
        } else if (ClientConfig.machineVolume() <= 0) {
            event.setCanceled(true);
        } else {
            event.setNewVolume(event.getNewVolume() * ClientConfig.machineVolume());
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
                level.getGameTime(), pos -> level.getBlockState(pos).getBlock() instanceof MachineBlock);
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
            Loop loop = PLAYING.get(machine.pos());
            if (loop == null) {
                loop = new Loop(BuiltInRegistries.SOUND_EVENT.get(machine.sound()), machine);
                PLAYING.put(machine.pos(), loop);
                loop.follow(machine, share);
                sounds.play(loop);
            } else if (loop.getLocation().equals(machine.sound())) {
                loop.follow(machine, share);
            }
        }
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

    /** One machine's loop: it glides to what the machine last said, and to silence when told to fade. */
    private static final class Loop extends AbstractTickableSoundInstance {
        /** From silent to full and back in a second. */
        private static final float VOLUME_A_TICK = 0.05F;
        /** The share of the way to the new pitch a tick covers: a beam that climbs is heard climbing, not stepping. */
        private static final float PITCH_A_TICK = 0.05F;

        private float wantedVolume;
        private float wantedPitch;

        private Loop(SoundEvent sound, HeardMachines.Heard machine) {
            super(sound, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0;
            pitch = machine.pitch();
            Vec3 middle = machine.pos().getCenter();
            x = middle.x;
            y = middle.y;
            z = middle.z;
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
        public void tick() {
            volume += Math.clamp(wantedVolume - volume, -VOLUME_A_TICK, VOLUME_A_TICK);
            pitch += (wantedPitch - pitch) * PITCH_A_TICK;
            if (wantedVolume <= 0 && volume <= 0) {
                stop();
            }
        }
    }
}
