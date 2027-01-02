package dev.symo.actualgenerators.logistics;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * The storage systems of the mods in the game, asked of whoever knows them, as {@link Chemicals} are:
 * a class under {@code compat/} says so once at start, and the pads name no other mod.
 */
public final class SystemStores {
    /** How old the list of what a system holds may be, in ticks: both mods make theirs anew each time they are asked. */
    public static final int LISTED_FOR = 40;

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The ways in that broke. */
    private static final Set<Object> MOVED = Collections.newSetFromMap(new WeakHashMap<>());
    /** The kinds of system that were asked everything once, and the ways in whose mod was too old, by class. */
    private static final Set<Class<?>> PROVED = new HashSet<>();
    private static final Set<Class<?>> TOLD = new HashSet<>();
    /** The last list of every system, for all the pads on it. The server's thread alone. */
    private static final Map<Object, Listing> LISTINGS = new WeakHashMap<>();

    private SystemStores() {
    }

    /** One mod's systems. */
    @FunctionalInterface
    public interface Source {
        /**
         * The system behind one face of a block, or null while the block is no way into one: asked
         * for every send, so the supplier keeps what it found until the block changes. After a null it is
         * asked again only when the capabilities there have been invalidated.
         */
        Supplier<@Nullable SystemStore> behind(ServerLevel level, BlockPos pos, Direction side);
    }

    /**
     * What a system held when it was last listed.
     *
     * @param items     one of each
     * @param counts    how many of each, in the order of the items
     * @param fluids    one millibucket of each
     * @param chemicals the id of each
     */
    public record Listing(List<ItemStack> items, long[] counts, List<FluidStack> fluids, List<ResourceLocation> chemicals, long at) {
        public static final Listing NOTHING = new Listing(List.of(), new long[0], List.of(), List.of(), 0);
    }

    /** Asks this mod too, from now on. */
    public static void ask(Source source) {
        SOURCES.add(source);
    }

    /** Whether any mod in the game has such systems. */
    static boolean present() {
        return !SOURCES.isEmpty();
    }

    /** The system behind one face of a block, for a pad to keep; the first mod that has one there answers. */
    static Supplier<@Nullable SystemStore> behind(ServerLevel level, BlockPos pos, Direction side) {
        List<Supplier<@Nullable SystemStore>> asked = new ArrayList<>();
        for (Source source : SOURCES) {
            try {
                asked.add(source.behind(level, pos, side));
            } catch (LinkageError moved) {
                SOURCES.remove(source);
                LOGGER.warn("The storage systems of a mod in this game can not be asked for ({}): its Interfaces are plain blocks to the pads",
                        source.getClass().getName(), moved);
            }
        }
        return new Behind(level, pos.immutable(), asked);
    }

    /**
     * The first system any mod has at a place. That none has one, as behind nearly every pad, is kept until the
     * block there or its chunk says that it is another: without that, every mod was queried at every send.
     * Gate {@code SystemStoreTests.aPlainStoreIsAskedForASystemOnce}.
     */
    private static final class Behind implements Supplier<@Nullable SystemStore>, ICapabilityInvalidationListener {
        private final ServerLevel level;
        private final BlockPos pos;
        private final List<Supplier<@Nullable SystemStore>> ways;
        @NotSaved("laid on the block again when it is first asked")
        private boolean listening;
        @NotSaved("asked again")
        private boolean nobody;

        private Behind(ServerLevel level, BlockPos pos, List<Supplier<@Nullable SystemStore>> ways) {
            this.level = level;
            this.pos = pos;
            this.ways = ways;
        }

        @Override
        public @Nullable SystemStore get() {
            if (nobody) {
                return null;
            }
            for (Supplier<@Nullable SystemStore> each : ways) {
                SystemStore system = !MOVED.isEmpty() && MOVED.contains(each) ? null : asked(each);
                if (system != null) {
                    return system;
                }
            }
            if (LiveChunks.isThere(level, pos)) {
                if (!listening) {
                    level.registerCapabilityListener(pos, this);
                    listening = true;
                }
                nobody = true;
            }
            return null;
        }

        @Override
        public boolean onInvalidate() {
            nobody = false;
            return true;
        }
    }

    /** A mod that renamed what its class here asks for is not asked again, and its blocks are the plain stores they were. */
    private static @Nullable SystemStore asked(Supplier<@Nullable SystemStore> way) {
        try {
            SystemStore system = way.get();
            if (system != null) {
                prove(system);
            }
            return system;
        } catch (LinkageError moved) {
            MOVED.add(way);
            if (TOLD.add(way.getClass())) {
                LOGGER.warn("A storage system could not be asked for its storage ({}): its Interfaces are plain blocks to the pads",
                        way.getClass().getName(), moved);
            }
            return null;
        }
    }

    /** Asks a kind of system everything once, before anything is moved. */
    static void prove(SystemStore system) {
        system.identity();
        if (!PROVED.contains(system.getClass()) && system.on()) {
            everything(system);
            PROVED.add(system.getClass());
        }
    }

    /**
     * Every call into that mod a send of items or fluids ends up at, once a kind of system and changing nothing: better here than half way
     * through a send. A chemical goes the same way under another key; what an add-on for them lacks is still found out by the first one sent.
     */
    private static void everything(SystemStore system) {
        ItemStack item = new ItemStack(Items.COBBLESTONE);
        FluidStack fluid = new FluidStack(Fluids.WATER, 1);
        system.insert(item, 1, true);
        system.extract(item, 1, true);
        system.held(item);
        system.insert(fluid, 1, true);
        system.held(fluid);
        system.listed();
    }

    /** The list of a system, made anew when it is older than {@link #LISTED_FOR}: one for all the pads that ask. */
    public static Listing listing(Object system, long now, Supplier<Listing> fresh) {
        Listing last = LISTINGS.get(system);
        if (last == null || now < last.at || now - last.at >= LISTED_FOR) {
            last = fresh.get();
            LISTINGS.put(system, last);
        }
        return last;
    }
}
