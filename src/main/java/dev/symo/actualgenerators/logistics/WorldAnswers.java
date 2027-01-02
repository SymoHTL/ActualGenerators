package dev.symo.actualgenerators.logistics;

import net.minecraft.locale.Language;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * What one Filter says about each kind of thing in the world. A kind (a block, a fluid, a mob, a tree) is asked about once and the
 * answer kept, so a machine that reads a thousand positions a tick asks a map, whatever the length of the list. What changes an answer
 * makes a new one of these: another Filter, and the tags or the language read again ({@link #isStale}).
 */
public final class WorldAnswers {
    /** What a blank Filter says, and no Filter: the same for every machine, and true whatever a tag says. */
    public static final WorldAnswers TO_ALL = new WorldAnswers(FilterContents.EMPTY);

    private final FilterContents contents;
    private final int builtAt = FilterLookup.tagsRead();
    private final Language builtIn = Language.getInstance();
    private final Map<PadAction, Map<Object, Boolean>> known = new EnumMap<>(PadAction.class);

    public WorldAnswers(FilterContents contents) {
        this.contents = contents;
    }

    /** Whether it says nothing about anything. */
    public boolean isBlank() {
        return contents.isBlank();
    }

    /** Whether a tag or a name may have changed since. */
    public boolean isStale() {
        return !isBlank() && (builtAt != FilterLookup.tagsRead() || builtIn != Language.getInstance());
    }

    /** What it said about this kind, or null where nobody has asked yet. */
    public @Nullable Boolean about(Object kind, PadAction action) {
        Map<Object, Boolean> said = known.get(action);
        return said == null ? null : said.get(kind);
    }

    /** Asks about a kind for the first time. */
    public boolean ask(Object kind, PadAction action, WorldThing thing) {
        boolean answer = contents.allows(thing, action);
        known.computeIfAbsent(action, none -> new HashMap<>()).put(kind, answer);
        return answer;
    }

    /**
     * The same about a fluid, for a machine that is there for blocks and takes fluids as well: an entry for a block says nothing of fluids, so without
     * one that names a fluid every one of them may go in. Asks each entry about each fluid there is, once for each kind of fluid met.
     */
    public boolean askBesideBlocks(Fluid fluid, PadAction action) {
        boolean answer = contents.allows(WorldThing.ofFluid(fluid), action, WorldThing.aboutAFluid());
        known.computeIfAbsent(action, none -> new HashMap<>()).put(fluid, answer);
        return answer;
    }

    /** How many answers it keeps. */
    public int size() {
        return known.values().stream().mapToInt(Map::size).sum();
    }
}
