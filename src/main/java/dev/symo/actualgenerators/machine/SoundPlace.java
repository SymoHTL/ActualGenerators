package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where a machine is heard from. One block is heard from its middle, a multiblock from the middle of the whole
 * structure, and a ring's middle is as far from one side of it as from the other.
 *
 * <p>The middle of a large structure is further from its walls than the game carries a sound, so the sound of one is as
 * loud all the way out to its controller as in its middle and fades from there: at the controller it is what a machine of
 * one block is beside you. The game knows no such sound. The server sends it that much further ({@link #sent}), which is
 * also how the client learns {@code near} ({@link #heard}), and the client reckons the fading ({@link #share}).
 *
 * @param at   the middle
 * @param near how many blocks out from there it does not fade yet
 */
public record SoundPlace(Vec3 at, double near) {
    public static SoundPlace ofBlock(BlockPos pos) {
        return new SoundPlace(pos.getCenter(), 0);
    }

    /** Of everything between two corners, both of them in it, with the controller where the player stands. */
    public static SoundPlace ofBox(BlockPos min, BlockPos max, BlockPos controller) {
        Vec3 middle = min.getCenter().add(max.getCenter()).scale(0.5);
        return new SoundPlace(middle, middle.distanceTo(controller.getCenter()));
    }

    /** The sound as it goes over the wire: the same clip, heard further by {@link #near}. */
    public SoundEvent sent(SoundEvent sound) {
        return near <= 0 ? sound : SoundEvent.createFixedRangeEvent(sound.getLocation(), (float) (ModSounds.reach(sound) + near));
    }

    /** What {@link #sent} has to say on the other side. */
    public static SoundPlace heard(Vec3 at, SoundEvent sent) {
        @Nullable SoundEvent registered = BuiltInRegistries.SOUND_EVENT.get(sent.getLocation());
        return new SoundPlace(at, registered == null || registered == sent ? 0
                : Math.max(0, sent.getRange(1.0F) - ModSounds.reach(registered)));
    }

    /** How many blocks an ear is past the point where the sound begins to fade. */
    public double past(Vec3 ear) {
        return Math.max(0, at.distanceTo(ear) - near);
    }

    /** How loud it is there, 0 to 1, for a sound that carries so many blocks. */
    public float share(Vec3 ear, double reach) {
        return (float) Math.clamp(1 - past(ear) / reach, 0.0, 1.0);
    }
}
