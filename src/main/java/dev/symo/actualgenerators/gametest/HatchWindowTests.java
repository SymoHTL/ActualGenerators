package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.datagen.ModGameTestStructureProvider;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.HatchWindow;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.WindowBlock;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The window of a hatch, in everything it can be let into. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class HatchWindowTests {
    private static final String EMPTY = ModGameTestStructureProvider.EMPTY;
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    private HatchWindowTests() {
    }

    /**
     * A Depot's input hatch once showed a puzzling text, "Straight...".
     * Every hatch of every grade, in the wall of every multiblock that takes
     * it, as a door of a store and with things of its own left in it, with no Filter, one name and a
     * list, at every figure its lines can come to: every line stands in its box at full size, uncut,
     * in every language we ship. The windows walked before this were of hatches that stood alone.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void everyLineOfAHatchFitsWhateverItIsLetInto(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        Map<Block, MultiblockControllerBlockEntity> controllers = new LinkedHashMap<>();
        for (MultiblockPlan plan : MultiblockPlan.standing()) {
            controllers.put(plan.block(), (MultiblockControllerBlockEntity) ((EntityBlock) plan.block())
                    .newBlockEntity(BlockPos.ZERO, plan.block().defaultBlockState()));
        }
        List<ItemStack> filters = List.of(ItemStack.EMPTY, StoreRigs.only(new ItemStack(Items.DIRT)), StoreRigs.only(new FluidStack(Fluids.WATER, 1)),
                StoreRigs.filter(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)), FilterContents.Entry.ofItem(new ItemStack(Items.STICK)),
                        FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1)), FilterContents.Entry.ofFluid(new FluidStack(Fluids.LAVA, 1))));
        Map<String, String> failures = new LinkedHashMap<>();
        Map<String, HatchMenu> windows = new LinkedHashMap<>();
        int measured = 0;
        int doors = 0;
        for (var entry : ModBlocks.allHatches()) {
            HatchBlock hatch = entry.get();
            helper.setBlock(SPOT, hatch);
            HatchBlockEntity entity = EnergyBalanceTests.at(helper, SPOT, HatchBlockEntity.class);
            String says = WindowSays.wrong(helper.getLevel(), entity.getBlockPos());
            helper.assertTrue(says == null, "the window of a " + entry.getId().getPath() + ": " + says);
            for (Map.Entry<Block, MultiblockControllerBlockEntity> into : controllers.entrySet()) {
                if (!into.getValue().acceptsHatch(hatch.kind(), hatch.direction())) {
                    continue;
                }
                boolean store = into.getValue() instanceof StoreBlockEntity && hatch.kind() != HatchKind.ENERGY;
                for (boolean door : store ? new boolean[]{true, false} : new boolean[]{false}) {
                    HatchMenu window = new HatchMenu(1, player.getInventory(), opened(helper, entity));
                    window.setData(HatchMenu.DATA_DOOR, door ? 1 : 0);
                    StoreTests.wide(window, HatchMenu.DATA_CONTROLLER_LO, 2, BuiltInRegistries.BLOCK.getId(into.getKey()));
                    String what = entry.getId().getPath() + (door ? ", a door of the " : " in the ") + BuiltInRegistries.BLOCK.getKey(into.getKey()).getPath();
                    doors += door ? 1 : 0;
                    for (ItemStack filter : window.filterSlot() != null ? filters : List.of(ItemStack.EMPTY)) {
                        if (window.filterSlot() != null) {
                            window.filterSlot().set(filter.copy());
                        }
                        for (Runnable figures : figures(window, entity)) {
                            figures.run();
                            measured += measure(what, window, failures);
                        }
                    }
                    windows.put(what, window);
                }
            }
        }
        helper.assertTrue(doors >= 4 && measured > 5_000, "doors and lines measured, too few to mean anything: " + doors + " and " + measured);
        if (!failures.isEmpty()) {
            helper.fail(PadWindowTests.LineCheck.report("the hatches' windows", failures));
        }
        windows.forEach((what, window) -> MachineFrameworkTests.assertWindow(helper, what, window));
        helper.succeed();
    }

    /**
     * A box that stands across the border of a claim: the hatch is outside of it and the controller within, where a click is
     * forbidden. The tab beside the hatch, a Redstone Port's too, opens no window that a click on the block would not, says
     * why and leaves the hatch's own open. Mutation: {@code openController} asks nobody.
     */
    @GameTest(template = ModGameTestStructureProvider.FIELD)
    public static void theTabToAControllerInAClaimOpensNothing(GameTestHelper helper) {
        StoreRigs.Store store = StoreRigs.vault(helper, new BlockPos(2, 1, 2), 5);
        helper.setBlock(store.crown(), ModBlocks.REDSTONE_HATCH.get());
        helper.setBlock(store.floor(), ModBlocks.hatch(HatchKind.ENERGY, dev.symo.actualgenerators.machine.multiblock.HatchDirection.OUTPUT,
                dev.symo.actualgenerators.machine.MachineTier.NONE).get());
        store.lay();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos claimed = helper.absolutePos(store.controllerPos());
        java.util.function.Consumer<PlayerInteractEvent.RightClickBlock> claim = event -> {
            if (event.getEntity() == player && event.getPos().equals(claimed)) {
                event.setCanceled(true);
            }
        };
        helper.startSequence().thenExecuteAfter(5, () -> {
            store.vault();
            List<String> wrong = new ArrayList<>();
            for (BlockPos hatch : List.of(store.floor(), store.crown())) {
                String which = BuiltInRegistries.BLOCK.getKey(helper.getBlockState(hatch).getBlock()).getPath();
                player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(hatch.equals(store.crown()) ? hatch.above() : hatch.east())));
                for (boolean isClaimed : new boolean[]{true, false}) {
                    LogicPadTests.rightClick(helper, player, hatch, false);
                    net.minecraft.world.inventory.AbstractContainerMenu own = player.containerMenu;
                    helper.assertTrue(own instanceof HatchWindow window && window.formed(), "the rig: a click opens the window of the " + which + " of a store that stands");
                    int heard = LogicPadTests.heard(player).size();
                    if (isClaimed) {
                        NeoForge.EVENT_BUS.addListener(claim);
                    }
                    try {
                        own.clickMenuButton(player, HatchWindow.BUTTON_CONTROLLER);
                    } finally {
                        if (isClaimed) {
                            NeoForge.EVENT_BUS.unregister(claim);
                        }
                    }
                    // In the window where that has a line for it, else over the hotbar.
                    own.broadcastChanges();
                    boolean told = own instanceof dev.symo.actualgenerators.menu.MachineMenu<?> window
                            ? window.statusLine() != null && window.statusLine().text().getString().equals(net.minecraft.network.chat.Component.translatable("gui.actualgenerators.halt.claimed").getString())
                            : LogicPadTests.heard(player).size() > heard && LogicPadTests.heard(player).getLast().equals("gui.actualgenerators.halt.claimed");
                    if (isClaimed ? player.containerMenu != own || !told : !(player.containerMenu instanceof dev.symo.actualgenerators.menu.FluxVaultMenu) || told) {
                        wrong.add("the " + which + "'s, with the controller " + (isClaimed ? "in a claim" : "in none") + ", " + (told ? "says so and" : "says nothing and")
                                + " leaves a " + player.containerMenu.getClass().getSimpleName() + " open");
                    }
                    player.closeContainer();
                }
            }
            helper.assertTrue(wrong.isEmpty(), "the tab to the controller: " + wrong);
        }).thenSucceed();
    }

    /** What fills the figures of a hatch's window, one after the other: its tank's or its store's fluid, the FE that passes and what it lends. */
    private static List<Runnable> figures(HatchMenu window, HatchBlockEntity hatch) {
        List<Runnable> all = new ArrayList<>();
        switch (hatch.kind()) {
            case FLUID -> {
                long most = window.isDoor() ? Long.MAX_VALUE : hatch.tank().getCapacity();
                for (long amount : StoreTests.figures(most)) {
                    all.add(() -> {
                        StoreTests.wide(window, HatchMenu.DATA_TANK_AMOUNT, 4, amount);
                        StoreTests.wide(window, HatchMenu.DATA_TANK_CAPACITY, 4, most);
                        StoreTests.wide(window, HatchMenu.DATA_TANK_FLUID_LO, 2, BuiltInRegistries.FLUID.getId(Fluids.WATER));
                    });
                }
            }
            case ENERGY -> {
                for (long amount : StoreTests.figures(Integer.MAX_VALUE)) {
                    all.add(() -> {
                        StoreTests.wide(window, MachineMenu.DATA_RATE_LO, 2, amount);
                        StoreTests.wide(window, HatchMenu.DATA_LENT, 4, hatch.energyBonus());
                    });
                }
            }
            default -> all.add(() -> {
            });
        }
        return all;
    }

    private static int measure(String what, HatchMenu window, Map<String, String> failures) {
        int measured = 0;
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            for (MachineMenu.TextLine line : window.textLines()) {
                measured++;
                String text = TextWidth.asWritten(line.text(), language.getValue());
                int width = TextWidth.width(text);
                if (width > line.box().width()) {
                    failures.putIfAbsent(language.getKey() + what + line.box().name(), language.getKey() + ", " + what + ": \"" + text + "\" is "
                            + width + " pixels and its " + line.box().name() + " has " + line.box().width());
                }
            }
        }
        return measured;
    }

    /** What the server sends a client that opens this hatch's window. */
    private static RegistryFriendlyByteBuf opened(GameTestHelper helper, HatchBlockEntity hatch) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        WindowBlock.write(buffer, hatch);
        return buffer;
    }
}
