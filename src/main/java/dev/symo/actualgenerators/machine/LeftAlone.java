package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.config.ServerConfig;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongConsumer;

/**
 * What a machine does not ask about again for a good while: a block or a mob its placer was refused,
 * a log that is no tree's, a mob that nothing hurts just now. Never saved: after a load everything is asked once more.
 */
public final class LeftAlone {
    private final Long2LongOpenHashMap until = new Long2LongOpenHashMap();

    public void add(long now, long what) {
        addFor(ServerConfig.valueOr(ServerConfig.AREA_REFUSED_TICKS, 1200), now, what);
    }

    public void addFor(int ticks, long now, long what) {
        until.put(what, now + ticks);
    }

    public boolean has(long now, long what) {
        return !until.isEmpty() && until.get(what) > now;
    }

    /** Lets go of what is old enough to be asked about again. */
    public void forgetOld(long now) {
        until.values().removeIf((long over) -> over <= now);
    }

    public void forEach(LongConsumer each) {
        until.keySet().forEach(each);
    }

    public int size() {
        return until.size();
    }

    public boolean isEmpty() {
        return until.isEmpty();
    }

    public void clear() {
        until.clear();
    }
}
