package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.item.ThermalProbeItem;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The heat under every chunk of a world is one file, as the networks are ({@link DamagedNetworkTests}): a load that throws there
 * fills every spent pocket again.
 *
 * <p>The walk: two pockets, each value of their save damaged on its own as in {@link DamagedSaveTests}. The other pocket is as
 * it was, and from the damaged one a Geothermal Tap draws and a Thermal Probe reads no less than nothing and no more than it
 * holds when full.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class DamagedPocketTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String POCKETS = "Pockets";
    private static final ChunkPos ONE = new ChunkPos(100_020, 100_000);
    private static final ChunkPos OTHER = new ChunkPos(100_021, 100_000);

    private DamagedPocketTests() {
    }

    @GameTest(template = "empty", batch = "damagedPockets")
    public static void aDamagedPocketTakesNoOtherWithIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeatPockets two = new HeatPockets();
        two.set(ONE, 400_000, 1_000_000, level.getGameTime());
        two.set(OTHER, 300_000, 2_000_000, level.getGameTime());
        CompoundTag saved = two.save(new CompoundTag(), level.registryAccess());
        Deque<DamagedSaveTests.Damage> damages = new ArrayDeque<>();
        DamagedSaveTests.walk(saved, "pockets", save -> save, damages);
        helper.assertTrue(damages.size() > 30, "the rig: only " + damages.size() + " damages");
        List<String> wrong = new ArrayList<>();
        for (DamagedSaveTests.Damage damage : damages) {
            CompoundTag damaged = saved.copy();
            damage.done().accept(damaged);
            String fault = live(level, saved.getList(POCKETS, Tag.TAG_COMPOUND), damaged, damage.what());
            if (fault != null) {
                LOGGER.error("[pockets] {}: {}", damage.what(), fault);
                wrong.add(damage.what() + ": " + fault);
            }
        }
        LOGGER.info("[pockets] {} damages, {} faults", damages.size(), wrong.size());
        if (!wrong.isEmpty()) {
            String told = String.join("; ", wrong);
            throw new GameTestAssertException(wrong.size() + " faults: " + told.substring(0, Math.min(800, told.length())));
        }
        helper.succeed();
    }

    private static String live(ServerLevel level, ListTag whole, CompoundTag damaged, String what) {
        String when = "loading, which fills every pocket of the world";
        try {
            HeatPockets pockets = HeatPockets.load(damaged, level.registryAccess());
            when = "saved";
            ListTag read = pockets.save(new CompoundTag(), level.registryAccess()).getList(POCKETS, Tag.TAG_COMPOUND);
            for (int place = 0; place < 2; place++) {
                if (what.startsWith("pockets." + POCKETS + "[" + (1 - place) + "]") && !read.contains(whole.getCompound(place))) {
                    return "the other pocket is not as it was";
                }
            }
            when = "drawn on";
            long now = level.getGameTime();
            for (ChunkPos chunk : List.of(ONE, OTHER)) {
                for (long later : new long[]{now, now + 1, now + 1_000_000}) {
                    long capacity = pockets.capacity(level, chunk);
                    long remaining = pockets.remaining(level, chunk, later);
                    if (remaining < 0 || remaining > Math.max(0, capacity)) {
                        return remaining + " FE in a pocket of " + capacity;
                    }
                    long drawn = GeothermalTapBlockEntity.drawFor(pockets, level, List.of(chunk), 1_000, 1_000, later);
                    if (drawn != Math.min(1_000, remaining) || pockets.remaining(level, chunk, later) != remaining - drawn) {
                        return drawn + " FE drawn out of " + remaining;
                    }
                }
                int share = ThermalProbeItem.share(pockets.remaining(level, chunk, now), pockets.capacity(level, chunk));
                if (share < 0 || share > 100) {
                    return "the probe says " + share + " %";
                }
            }
        } catch (Throwable thrown) {
            return when + ": " + DamagedSaveTests.told(thrown);
        }
        return null;
    }
}
