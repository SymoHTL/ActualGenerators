package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.gear.GearCost;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * {@code /tick freeze}: the world and its time stand still, and the players in it go on. What a player carries and wears works by
 * its own clock ({@code item/CarriedClock}), and a pad stands still with the machines around it.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class FrozenWorldTests {
    /** Longer than two passes of anything, and shorter than four of a second. */
    private static final int FROZEN = 65;
    /** Aside from the pads' plates and the injector of {@link LogicPadTests#linkAll}. */
    private static final BlockPos UPLINKS = new BlockPos(4, 1, 0);

    private FrozenWorldTests() {
    }

    /** No test runs on while the world is frozen, so the players are ticked and the world is thawed by a listener. */
    @GameTest(template = "platform", batch = "frozen_world", timeoutTicks = 400)
    public static void inAFrozenWorldWhatIsCarriedGoesOnAndPadsStandStill(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Container source = LogicPadTests.barrel(helper, LogicPadTests.SOURCE);
        LogicPadTests.barrel(helper, LogicPadTests.NEAR);
        LogicPadTests.linkAll(helper, LogicPadTests.SOURCE_PAD, LogicPadTests.NEAR_PAD);
        LogicPadTests.items(helper, LogicPadTests.SOURCE_PAD).setRole(false, true);
        LogicPadTests.items(helper, LogicPadTests.SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        LogicPadTests.items(helper, LogicPadTests.NEAR_PAD).setRole(true, false);

        ServerPlayer flyer = ArcSuitTests.wearing(helper, GearRigs.full(GearRigs.DARMSTADTIUM), GearModule.FLIGHT);
        ItemStack coupler = ModItems.FLUX_COUPLER.toStack();
        FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_INPUT, GearRigs.full(GearRigs.LEAD));
        ItemStack empty = GearRigs.fitted(ModItems.TUNING_DRILL.toStack(), GearRigs.crystal(GearRigs.DARMSTADTIUM, 0));
        ServerPlayer carrier = LogicPadTests.testPlayer(helper);
        carrier.getInventory().setItem(9, coupler);
        carrier.getInventory().setItem(10, empty);
        EnergyInjectorBlockEntity injector = LogicPadTests.injectorAt(helper, UPLINKS);
        ServerPlayer digger = LogicPadTests.testPlayer(helper);
        digger.setPos(helper.absoluteVec(new Vec3(4.5, 2, 0.5)));
        ItemStack uplinked = GearRigs.fitted(ModItems.TUNING_DRILL.toStack(), GearRigs.crystal(GearRigs.LEAD, 0), GearRigs.module(GearModule.UPLINK));
        digger.setItemInHand(InteractionHand.MAIN_HAND, uplinked);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.create("Frozen " + UUID.randomUUID().toString().substring(0, 8), helper.getLevel().dimension(), digger);
        manager.joinInjector(injector, network);

        int[] ticks = new int[1];
        long[] charge = new long[1];
        long[] passes = new long[3];
        boolean[] moved = new boolean[1];
        long[] time = new long[1];
        Consumer<ServerTickEvent.Post> frozen = tick -> {
            if (ticks[0] >= FROZEN) {
                return;
            }
            boolean over = true;
            try {
                if (ticks[0] == 0) {
                    time[0] = helper.getLevel().getGameTime();
                    flyer.getAbilities().flying = true;
                    charge[0] = GearPower.energy(ArcSuitTests.chest(flyer));
                    source.setItem(0, new ItemStack(Items.COBBLESTONE, LogicPadTests.LOT));
                    // As a hand lays it: a pad that hears of a block beside it wakes its network.
                    helper.setBlock(LogicPadTests.SOURCE_PAD.above(), Blocks.STONE);
                }
                List.of(flyer, carrier, digger).forEach(ServerPlayer::doTick);
                over = ++ticks[0] >= FROZEN;
                if (over) {
                    // Never by nothing: what is thrown in a listener ends the whole run and not this test.
                    long aSecond = Math.max(1, GearPower.cost(ArcSuitTests.chest(flyer), GearCost.FLIGHT) * 20);
                    passes[0] = (charge[0] - GearPower.energy(ArcSuitTests.chest(flyer))) / aSecond;
                    passes[1] = GearPower.energy(empty) / Math.max(1, (long) FluxCouplerItem.ratePerTick(coupler) * FluxCouplerItem.intervalTicks());
                    passes[2] = GearPower.energy(uplinked) / ((long) ModItems.LEAD_FLUX_CRYSTAL.get().transferRate() * FluxCouplerItem.intervalTicks());
                    moved[0] = LogicPadTests.count(helper, LogicPadTests.NEAR, Items.COBBLESTONE) > 0;
                    time[0] = helper.getLevel().getGameTime() - time[0];
                }
            } finally {
                if (over) {
                    server.tickRateManager().setFrozen(false);
                }
            }
        };
        helper.startSequence()
                // The pad has looked at its block a few times and lies quiet, and the Delay since is over: a wake would make it send.
                .thenIdle(85)
                .thenWaitUntil(() -> NetworkScheduleTests.assertOnlyAWakeMakesItLook(helper, LogicPadTests.face(helper, LogicPadTests.SOURCE_PAD).networkId()))
                .thenExecute(() -> {
                    server.tickRateManager().setFrozen(true);
                    NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, frozen);
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(frozen);
                    helper.assertValueEqual(ticks[0], FROZEN, "the rig: ticks the world was frozen for");
                    helper.assertTrue(time[0] <= 1, "the rig: the world's time stood still, but went on by " + time[0]);
                    int least = FROZEN / FluxCouplerItem.intervalTicks();
                    List<String> wrong = new ArrayList<>();
                    if (passes[0] != 3 && passes[0] != 4) {
                        wrong.add("seconds of flight paid for: " + passes[0]);
                    }
                    if (passes[1] != least && passes[1] != least + 1) {
                        wrong.add("passes of a Flux Coupler: " + passes[1]);
                    }
                    if (passes[2] != least && passes[2] != least + 1) {
                        wrong.add("passes of an Uplink: " + passes[2]);
                    }
                    if (moved[0]) {
                        wrong.add("a pad moved something");
                    }
                    helper.assertTrue(wrong.isEmpty(), "in " + FROZEN + " ticks of a frozen world: " + wrong);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(LogicPadTests.count(helper, LogicPadTests.NEAR, Items.COBBLESTONE), LogicPadTests.LOT,
                        "what the pads move once the world goes on"))
                .thenSucceed();
    }
}
