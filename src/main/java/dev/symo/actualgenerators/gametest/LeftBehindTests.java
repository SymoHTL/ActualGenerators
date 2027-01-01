package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.WeakHashMap;

/**
 * What is gone is held on to by nothing of ours: a block entity in a list that outlives it keeps its chunk in memory, and a
 * server that runs for a week has unloaded hundreds of thousands of them.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class LeftBehindTests {
    private static final BlockPos ONE = new BlockPos(1, 2, 2);
    private static final BlockPos BESIDE = ONE.north();
    private static final String OURS = ActualGenerators.class.getPackageName();
    /** What no running server has, and what needs a mod that may not be here. */
    private static final List<String> NOT_LOOKED_AT = List.of(".client", ".datagen", ".gametest", ".bench", ".compat", ".mixin");
    /** Past a transfer pass, in which a machine looks at what stands beside it. */
    private static final int A_PASS = 12;
    /** An Energy Injector with nothing to draw from is not ticked any more by then ({@code machine/AtRest}). */
    private static final int A_REST = 60;
    /** The lights of what stood there are out, and what is kept for a few ticks has been let go. */
    private static final int A_WHILE = 120;

    private LeftBehindTests() {
    }

    /** One thing that was reached, by which field or as what of a list, and from where. */
    private record Step(Object at, String by, @Nullable Step from) {
        private String way() {
            return from == null ? by : from.way() + " > " + by;
        }
    }

    /** Every block of ours that keeps something, laid down, ticked, its window opened and closed, and broken again. */
    @GameTest(template = "platform", timeoutTicks = 4000)
    public static void nothingHoldsOnToABlockThatIsGone(GameTestHelper helper) {
        Map<Object, String> gone = new IdentityHashMap<>();
        int[] opened = new int[1];
        var steps = helper.startSequence();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            String name = entry.getId().getPath();
            steps.thenExecute(() -> {
                helper.setBlock(ONE, state);
                if (helper.getBlockEntity(ONE) instanceof LogicPadBlockEntity) {
                    helper.setBlock(BESIDE, Blocks.BARREL);
                    LogicPadTests.pad(helper, ONE, Direction.NORTH);
                    LogicPadTests.linkAll(helper, ONE);
                    gone.put(LogicPadTests.injector(helper), "the pad's energy_injector");
                }
                gone.put(helper.getBlockEntity(ONE), name);
            });
            steps.thenIdle(entry.get() == ModBlocks.ENERGY_INJECTOR.get() ? A_REST : A_PASS);
            steps.thenExecute(() -> {
                if (helper.getBlockEntity(ONE) instanceof EnergyInjectorBlockEntity injector) {
                    helper.assertTrue(injector.isAtRest(), "the rig: the Energy Injector does not rest");
                }
                ServerPlayer player = LogicPadTests.testPlayer(helper, "left-behind");
                gone.put(player, "the player at " + name);
                LogicPadTests.rightClick(helper, player, ONE, false);
                opened[0] += player.containerMenu == player.inventoryMenu ? 0 : 1;
                player.closeContainer();
                for (BlockPos at : List.of(ONE, BESIDE, LogicPadTests.INJECTOR)) {
                    helper.setBlock(at, Blocks.AIR);
                }
            });
        }
        steps.thenIdle(A_WHILE);
        steps.thenExecute(() -> {
            helper.assertTrue(gone.size() > 80 && opened[0] > 30, "the rig: " + gone.size() + " blocks and players, " + opened[0] + " windows");
            gone.forEach((one, name) -> helper.assertTrue(!(one instanceof BlockEntity block) || block.isRemoved(), "the rig: " + name + " still stands"));
            Map<String, String> held = new TreeMap<>();
            int looked = look(helper, gone, held);
            helper.assertTrue(looked > 1_000, "the rig: only " + looked + " things looked at");
            helper.assertTrue(held.isEmpty(), held.size() + " that are gone are still held: " + held.entrySet().stream().limit(4).toList());
        });
        steps.thenSucceed();
    }

    /** Goes from every static field of ours, and from the networks, to all that hangs on it. @return how many things that are */
    private static int look(GameTestHelper helper, Map<Object, String> gone, Map<String, String> held) {
        Deque<Step> open = new ArrayDeque<>();
        open.add(new Step(LogicPadTests.manager(helper), "the networks", null));
        for (var scanned : ModList.get().getModFileById(ActualGenerators.MODID).getFile().getScanResult().getClasses()) {
            String name = scanned.clazz().getClassName();
            if (NOT_LOOKED_AT.stream().anyMatch(part -> name.startsWith(OURS + part + "."))) {
                continue;
            }
            try {
                fields(Class.forName(name, false, LeftBehindTests.class.getClassLoader()), null, null, open);
            } catch (ClassNotFoundException e) {
                throw new GameTestAssertException("the rig: no class " + name);
            }
        }
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        while (!open.isEmpty()) {
            Step step = open.pop();
            Object at = step.at;
            if (!seen.add(at)) {
                continue;
            }
            String name = gone.get(at);
            if (name != null) {
                held.put(name, step.way());
                continue;
            }
            if (at instanceof Map<?, ?> map) {
                // A weak one lets go of a key by itself, and not of what it has for it.
                if (!(at instanceof WeakHashMap<?, ?>)) {
                    map.keySet().forEach(key -> reach(key, "a key", step, open));
                }
                map.values().forEach(value -> reach(value, "a value", step, open));
            } else if (at instanceof Collection<?> all) {
                // The only ones of ours that are made of a map are weak.
                if (!at.getClass().getName().equals("java.util.Collections$SetFromMap")) {
                    all.forEach(each -> reach(each, "one of them", step, open));
                }
            } else if (at instanceof Optional<?> maybe) {
                maybe.ifPresent(value -> reach(value, "what it has", step, open));
            } else if (at instanceof Object[] row) {
                for (Object each : row) {
                    reach(each, "one in the row", step, open);
                }
            } else {
                for (Class<?> each = at.getClass(); each != null && each.getName().startsWith(OURS); each = each.getSuperclass()) {
                    fields(each, at, step, open);
                }
            }
        }
        return seen.size();
    }

    private static void reach(@Nullable Object at, String by, @Nullable Step from, Deque<Step> open) {
        if (at != null) {
            open.push(new Step(at, by, from));
        }
    }

    /** The fields of one thing, or the static ones of a class. */
    private static void fields(Class<?> type, @Nullable Object of, @Nullable Step from, Deque<Step> open) {
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) != (of == null) || field.getType().isPrimitive()) {
                continue;
            }
            try {
                field.setAccessible(true);
                reach(field.get(of), type.getSimpleName() + "." + field.getName(), from, open);
            } catch (IllegalAccessException | InaccessibleObjectException e) {
                throw new GameTestAssertException("the rig: cannot look into " + type.getName() + "." + field.getName() + ": " + e);
            }
        }
    }
}
