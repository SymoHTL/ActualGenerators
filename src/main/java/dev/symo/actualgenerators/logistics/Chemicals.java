package dev.symo.actualgenerators.logistics;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * The chemicals of the mods in the game, asked of whoever knows them: a class under {@code compat/}
 * says so once at start ({@link #ask}), and the pads, the filter and the windows ask here and never
 * name another mod's class. With nobody registered there are no chemicals and no tab for them.
 */
public final class Chemicals {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

    private Chemicals() {
    }

    /** One mod's chemicals. Every question about a chemical it does not know is answered null, false or empty. */
    public interface Source {
        /**
         * The store behind one face of a block, looked up afresh on every call of the supplier and
         * cheaply (a capability cache): what a pad keeps while it stands.
         */
        Supplier<@Nullable ChemicalStore> behind(ServerLevel level, BlockPos pos, Direction side);

        /** The store of a block to READ, on either side of the wire; through no face for a null side. */
        @Nullable ChemicalStore at(Level level, BlockPos pos, @Nullable Direction side);

        /** Every chemical of the game this mod answers for. */
        List<ResourceLocation> all();

        /** Whether this mod has a chemical of that id. */
        boolean knows(ResourceLocation chemical);

        Component name(ResourceLocation chemical);

        /** Its picture: a sprite of the block atlas and what to tint it, 0xRRGGBB. */
        Picture picture(ResourceLocation chemical);

        /** The tags it is in. */
        List<ResourceLocation> tags(ResourceLocation chemical);

        /** Whether it is in a tag; asked for every filter on every send, so never through {@link #tags}. */
        boolean isIn(ResourceLocation chemical, ResourceLocation tag);

        /** Everything in a tag. */
        List<ResourceLocation> members(ResourceLocation tag);

        /** The chemical an item holds, or null. */
        @Nullable ResourceLocation inside(ItemStack stack);

        /** The chemical a recipe viewer's ingredient is, or null for any other ingredient. */
        @Nullable ResourceLocation ofIngredient(Object ingredient);
    }

    public record Picture(ResourceLocation sprite, int tint) {
    }

    /** Asks this mod too, from now on. */
    public static void ask(Source source) {
        SOURCES.add(source);
    }

    /**
     * Tries a mod out before there is a world, once: a version that lacks what our class for it asks
     * for is left out whole, with a line in the log, and is not found out in the middle of a tick.
     *
     * @param everything runs every call the class makes into that mod
     * @return whether it is still asked
     */
    public static boolean works(Source source, Runnable everything) {
        try {
            everything.run();
            return true;
        } catch (LinkageError moved) {
            SOURCES.remove(source);
            LOGGER.warn("The chemicals of a mod in this game can not be asked for ({}): the pads move none, and the mod may be too old",
                    source.getClass().getName(), moved);
            return false;
        }
    }

    /** Whether any mod in the game has chemicals: without one the pads have no tab for them. */
    public static boolean present() {
        return !SOURCES.isEmpty();
    }

    /** The store behind one face of a block, for a pad to keep; the first mod that has one there answers. */
    public static Supplier<@Nullable ChemicalStore> behind(ServerLevel level, BlockPos pos, Direction side) {
        List<Supplier<@Nullable ChemicalStore>> asked = SOURCES.stream()
                .<Supplier<@Nullable ChemicalStore>>map(source -> source.behind(level, pos, side)).toList();
        if (asked.size() == 1) {
            return asked.getFirst();
        }
        return () -> {
            for (Supplier<@Nullable ChemicalStore> each : asked) {
                ChemicalStore store = each.get();
                if (store != null) {
                    return store;
                }
            }
            return null;
        };
    }

    /** The store of a block to read: the whole of it where it has one for no side, else the one behind {@code side}. */
    public static @Nullable ChemicalStore at(Level level, BlockPos pos, Direction side) {
        for (Source source : SOURCES) {
            ChemicalStore whole = source.at(level, pos, null);
            ChemicalStore store = whole != null ? whole : source.at(level, pos, side);
            if (store != null) {
                return store;
            }
        }
        return null;
    }

    /** The store a block shows when it is asked for no side, or null for one that shows none then. */
    static @Nullable ChemicalStore whole(Level level, BlockPos pos) {
        return SOURCES.stream().map(source -> source.at(level, pos, null)).filter(Objects::nonNull).findFirst().orElse(null);
    }

    private static @Nullable Source sourceOf(ResourceLocation chemical) {
        for (Source source : SOURCES) {
            if (source.knows(chemical)) {
                return source;
            }
        }
        return null;
    }

    /** Every chemical there is. */
    public static List<ResourceLocation> all() {
        return SOURCES.stream().flatMap(source -> source.all().stream()).distinct().toList();
    }

    public static boolean knows(ResourceLocation chemical) {
        return sourceOf(chemical) != null;
    }

    /** What a chemical is called; its id for one no mod in the game has. */
    public static Component name(ResourceLocation chemical) {
        Source source = sourceOf(chemical);
        return source == null ? Component.literal(chemical.toString()) : source.name(chemical);
    }

    /** A chemical's picture, or null for one no mod in the game has. */
    public static @Nullable Picture picture(ResourceLocation chemical) {
        Source source = sourceOf(chemical);
        return source == null ? null : source.picture(chemical);
    }

    public static List<ResourceLocation> tags(ResourceLocation chemical) {
        Source source = sourceOf(chemical);
        return source == null ? List.of() : source.tags(chemical);
    }

    public static boolean isIn(ResourceLocation chemical, ResourceLocation tag) {
        Source source = sourceOf(chemical);
        return source != null && source.isIn(chemical, tag);
    }

    public static List<ResourceLocation> members(ResourceLocation tag) {
        for (Source source : SOURCES) {
            List<ResourceLocation> found = source.members(tag);
            if (!found.isEmpty()) {
                return found;
            }
        }
        return List.of();
    }

    /** The chemical an item holds, or null for one that holds none. */
    public static @Nullable ResourceLocation inside(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (Source source : SOURCES) {
            ResourceLocation found = source.inside(stack);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** The chemical a recipe viewer's ingredient is, or null for any other ingredient. */
    public static @Nullable ResourceLocation ofIngredient(Object ingredient) {
        for (Source source : SOURCES) {
            ResourceLocation found = source.ofIngredient(ingredient);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
