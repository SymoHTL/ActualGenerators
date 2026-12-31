package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectSortedMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Machines nothing ticks for now, since their tick would do nothing until something happens to them
 * ({@link MachineBlockEntity#mayRest}). Before a block entity has done anything the game has asked for its chunk, its state
 * and its profiler's name: a thousand idle Energy Injectors cost 270 us a tick that way ({@code knowledge/pipe-benchmark.md}).
 * One at rest is off its chunk's own list of what ticks, by the game's own means, and costs nothing.
 *
 * <p>Whatever could give it something to do calls {@link MachineBlockEntity#wake} and puts it back. A chunk that loads ticks
 * all it brings once, and so does a block another mod moves: a rest is never saved and never carried along.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class AtRest {
    /** Each with the chunk it was taken off the list of. */
    private static final Map<MachineBlockEntity, LevelChunk> RESTING = new Reference2ObjectOpenHashMap<>();
    /** Those that went to rest with their lights on, by the game time the lights were to go out at, each written down once. */
    private static final Long2ObjectSortedMap<List<MachineBlockEntity>> LIT = new Long2ObjectRBTreeMap<>();
    /** The load of the config they rest by. */
    private static int configSeen;

    private AtRest() {
    }

    /** @return whether nothing ticks it from now on: not so for one that does not stand in the world itself */
    static boolean begin(MachineBlockEntity machine) {
        LevelChunk chunk = LiveChunks.chunkOf(machine);
        if (chunk == null) {
            return false;
        }
        chunk.removeBlockEntityTicker(machine.getBlockPos());
        RESTING.put(machine, chunk);
        return true;
    }

    /**
     * Ticked again from the next tick on. Its chunk may be in memory only by then, and {@link LiveChunks} would call it not there:
     * the game ticks nothing in it, but whoever comes back soon finds the same chunk, and nothing loads that would tick it again.
     */
    static void end(MachineBlockEntity machine) {
        LevelChunk chunk = RESTING.remove(machine);
        if (chunk != null && !machine.isRemoved() && chunk.getBlockEntity(machine.getBlockPos(), LevelChunk.EntityCreationType.CHECK) == machine) {
            chunk.updateBlockEntityTicker(machine);
        }
    }

    /** It is out of the world: set down again, the game ticks it as any other, and it comes back from its rest. */
    static void forget(MachineBlockEntity machine) {
        RESTING.remove(machine);
    }

    /** Has one at rest ticked again when its lights are to go out, however often that is put off until then. */
    static void untilDark(MachineBlockEntity machine) {
        if (!machine.waitsForDark) {
            machine.waitsForDark = true;
            LIT.computeIfAbsent(machine.darkAt(), none -> new ArrayList<>()).add(machine);
        }
    }

    /** Looks at each that shines at rest once in as many ticks as its lights stay on, not once a tick. */
    private static void putOutLights(long next) {
        while (!LIT.isEmpty() && LIT.firstLongKey() <= next) {
            for (MachineBlockEntity machine : LIT.remove(LIT.firstLongKey())) {
                machine.waitsForDark = false;
                if (!machine.isAtRest()) {
                    continue;
                }
                if (machine.darkAt() > next) {
                    untilDark(machine);
                } else {
                    end(machine);
                }
            }
        }
    }

    /** A config that was read again can give any of them a bigger buffer: a compare a tick, whatever rests. */
    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        putOutLights(event.getServer().overworld().getGameTime() + 1);
        int now = ServerConfig.generation();
        if (configSeen != now) {
            configSeen = now;
            List.copyOf(RESTING.keySet()).forEach(MachineBlockEntity::wake);
        }
    }

    /** A dimension that a mod takes away while the server runs takes its blocks with it, one by one or not. */
    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            RESTING.keySet().removeIf(machine -> machine.getLevel() == level);
            LIT.values().forEach(lit -> lit.removeIf(machine -> machine.getLevel() == level));
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        RESTING.clear();
        LIT.clear();
    }
}
