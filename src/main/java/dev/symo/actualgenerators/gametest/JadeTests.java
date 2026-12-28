package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.compat.jade.MachineStatusProvider;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import snownee.jade.api.BlockAccessor;

import java.lang.reflect.Proxy;

/**
 * What the server hands Jade about a machine under the crosshair. Registered by hand and only where Jade is loaded, so a run
 * without it ({@code -Pbare}) has these tests less and does not call them passed. The drawing is Jade's and client code.
 */
@PrefixGameTestTemplate(false)
public final class JadeTests {
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);

    private JadeTests() {
    }

    /** Names no class of Jade's, so that it loads without it. */
    @EventBusSubscriber(modid = ActualGenerators.MODID)
    static final class Registered {
        private Registered() {
        }

        @SubscribeEvent
        static void register(RegisterGameTestsEvent event) {
            if (ModList.get().isLoaded("jade")) {
                event.register(JadeTests.class);
            }
        }
    }

    /** What the provider writes for the machine at a place: it asks the accessor for the block entity and for nothing else. */
    private static CompoundTag told(GameTestHelper helper, BlockPos pos) {
        BlockAccessor accessor = (BlockAccessor) Proxy.newProxyInstance(BlockAccessor.class.getClassLoader(), new Class<?>[]{BlockAccessor.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("getBlockEntity")) {
                        return helper.getLevel().getBlockEntity(helper.absolutePos(pos));
                    }
                    throw new GameTestAssertException("the provider asks Jade for " + method.getName() + ", which this accessor does not have");
                });
        CompoundTag data = new CompoundTag();
        MachineStatusProvider.INSTANCE.appendServerData(data, accessor);
        return data;
    }

    /** A collider has its particle's speed where every other machine has its progress, at rest as well as on its way. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "field", timeoutTicks = 400)
    public static void jadeSaysAParticlesSpeedAndNoProgress(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, ChemicalRecipe.Kind.COLLIDING, 1, true))
                .thenExecuteAfter(3, () -> {
                    CompoundTag data = told(helper, controller);
                    helper.assertTrue(data.contains("Speed") && data.getInt("Speed") == 0, "a ring at rest: " + data);
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("lead_ingot"), 1);
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("nickel_ingot"), 1);
                })
                .thenExecuteFor(100, () -> NewMachineTests.power(helper, controller))
                .thenExecute(() -> {
                    ParticleColliderBlockEntity ring = NewMachineTests.ring(helper, controller);
                    CompoundTag data = told(helper, controller);
                    int now = ring.particle().now();
                    helper.assertTrue(now > 100 && now < 667 && ring.progressFraction() > 0, "the rig: under way at " + now);
                    helper.assertValueEqual(data.getInt("Speed"), now, "the speed Jade is told");
                    helper.assertTrue(!data.contains("Progress"), "no progress beside it: " + data);
                    helper.assertTrue(data.getIntArray("Note").length == 3 && data.getIntArray("Note")[1] == 667, "the speed of the insertion: " + data);
                })
                .thenSucceed();
    }
}
