package dev.symo.actualgenerators.machine;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The machines a player's game has been told are working, and which of them it plays: of each
 * sound the {@link #AT_ONCE} nearest, so a wall of forty crushers is two crushers loud. Names no
 * class of the client, so a gametest can ask it; {@code client/MachineSounds} plays what it says.
 */
public final class HeardMachines {
    public static final int AT_ONCE = 2;
    /** A beat and a bit: a machine that has not been said again by then has stopped. */
    public static final int QUIET_AFTER = WorkSound.BEAT_TICKS + 15;
    /** The game itself fades a sound out over sixteen blocks; counted from where one begins to fade ({@link SoundPlace#near}). */
    public static final double EARSHOT = 18.0;

    public record Heard(SoundPlace place, ResourceLocation sound, float volume, float pitch, long at) {
    }

    private final Map<SoundPlace, Heard> heard = new HashMap<>();

    /** A machine said it works. Whether that is news: it was silent, or sounded otherwise. */
    public boolean beat(SoundPlace place, ResourceLocation sound, float volume, float pitch, long now) {
        Heard before = heard.put(place, new Heard(place, sound, volume, pitch, now));
        return before == null || !before.sound.equals(sound);
    }

    /**
     * What is to be heard at {@code ear}. Forgets every machine that has gone quiet and every
     * one that {@code stands} says is no longer there.
     */
    public List<Heard> loud(Vec3 ear, long now, Predicate<SoundPlace> stands) {
        heard.values().removeIf(machine -> Math.abs(now - machine.at) > QUIET_AFTER || !stands.test(machine.place));
        List<Heard> near = new ArrayList<>(heard.values());
        near.removeIf(machine -> machine.place.past(ear) > EARSHOT);
        // Beside two large ones both are at their loudest: then the one whose middle is nearer, and always the same one.
        near.sort(Comparator.comparingDouble((Heard machine) -> machine.place.past(ear))
                .thenComparingDouble(machine -> machine.place.at().distanceToSqr(ear))
                .thenComparing(machine -> machine.place.at(), Comparator.comparingDouble(Vec3::x)
                        .thenComparingDouble(Vec3::y).thenComparingDouble(Vec3::z)));
        Map<ResourceLocation, Integer> chosen = new HashMap<>();
        near.removeIf(machine -> chosen.merge(machine.sound, 1, Integer::sum) > AT_ONCE);
        return near;
    }

    public boolean isEmpty() {
        return heard.isEmpty();
    }

    public void clear() {
        heard.clear();
    }
}
