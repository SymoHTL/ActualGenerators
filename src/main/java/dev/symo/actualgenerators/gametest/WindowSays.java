package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.menu.MachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Whether a machine's window says what the machine says: every number and every yes or no that both have under one name.
 * A window reads what it is sent, sixteen bits at a time ({@link MachineMenu.MachineData#get}), so one that got lost, went into
 * another's place or was cut short on its way is another one than the machine's.
 */
final class WindowSays {
    /** What a window calls otherwise than its machine. */
    private static final Map<String, String> CALLED = Map.of("energyRate", "displayedEnergyRate");
    /** What the two call alike and mean differently: how far a batch is, in a share and in ticks, and whether FE moves or a batch got on. */
    private static final Set<String> ANOTHER_THING = Set.of("progress", "isWorking", "hashCode");

    /** Every so many ticks of random play: a window takes its time to be made. */
    static final int EVERY = 25;

    /** What was compared, and how often the machine's was anything but nought. */
    private static final Map<String, Integer> SEEN = new TreeMap<>();

    private WindowSays() {
    }

    /** What every window in these chunks says wrong. */
    static List<String> wrong(ServerLevel level, Collection<ChunkPos> chunks) {
        List<String> wrong = new ArrayList<>();
        for (ChunkPos chunk : chunks) {
            for (BlockPos at : List.copyOf(level.getChunk(chunk.x, chunk.z).getBlockEntities().keySet())) {
                String says = wrong(level, at);
                if (says != null) {
                    wrong.add(at.toShortString() + ": " + says);
                }
            }
        }
        return wrong;
    }

    /** How many of the numbers compared so far were something at least once. */
    static long somethings() {
        return SEEN.values().stream().filter(times -> times > 0).count();
    }

    /** What the window of the block there says wrong, or null. */
    static @Nullable String wrong(ServerLevel level, BlockPos at) {
        BlockEntity machine = level.getBlockEntity(at);
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        return machine instanceof MenuProvider provider
                && provider.createMenu(1, player.getInventory(), player) instanceof MachineMenu<?> window ? wrong(window, machine) : null;
    }

    static @Nullable String wrong(MachineMenu<?> window, BlockEntity machine) {
        for (Method says : window.getClass().getMethods()) {
            if (!isAFigure(says) || ANOTHER_THING.contains(says.getName())) {
                continue;
            }
            Method is;
            try {
                is = machine.getClass().getMethod(CALLED.getOrDefault(says.getName(), says.getName()));
            } catch (NoSuchMethodException none) {
                continue;
            }
            if (!isAFigure(is)) {
                continue;
            }
            double said = figure(says, window);
            double real = figure(is, machine);
            String name = window.getClass().getSimpleName() + "." + says.getName();
            SEEN.merge(name, real != 0 ? 1 : 0, Integer::sum);
            if (Math.abs(said - real) > 1.0e-6) {
                return name + " says " + said + " and the machine's is " + real;
            }
        }
        return null;
    }

    private static boolean isAFigure(Method method) {
        Class<?> type = method.getReturnType();
        return method.getParameterCount() == 0 && !Modifier.isStatic(method.getModifiers()) && !method.isBridge()
                && (type == int.class || type == long.class || type == double.class || type == float.class || type == boolean.class);
    }

    private static double figure(Method method, Object of) {
        try {
            Object said = method.invoke(of);
            return said instanceof Boolean yes ? yes ? 1 : 0 : ((Number) said).doubleValue();
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new GameTestAssertException(method + " of " + of.getClass().getSimpleName() + " cannot be asked: " + e);
        }
    }
}
