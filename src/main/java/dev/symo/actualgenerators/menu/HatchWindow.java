package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The window of a hatch, a redstone hatch's and an add-on's included: the first tab beside it is the controller it works
 * for, and opens that one's window. The tab is there while a structure stands behind it.
 */
public interface HatchWindow {
    /** Past every button a machine's window has of its own. */
    int BUTTON_CONTROLLER = 700;
    MachineLayout.Box CONTROLLER_TAB = new MachineLayout.Box("controller tab", MachineLayout.UPGRADE_TAB.x(), MachineLayout.UPGRADE_TAB.y(),
            MachineLayout.UPGRADE_TAB.width(), MachineLayout.UPGRADE_TAB.height());

    /** The controller's block as the server sees it; air while nothing stands. */
    Block controllerBlock();

    /** Where the tab stands: beside the window, however wide that is. */
    default MachineLayout.Box controllerTab() {
        return CONTROLLER_TAB;
    }

    default boolean formed() {
        return controllerBlock() != Blocks.AIR;
    }

    /** The controller's name; empty while nothing stands. */
    default Component controllerName() {
        return formed() ? controllerBlock().getName() : Component.empty();
    }

    /** What {@link #controllerBlock} is sent as. */
    static int idOf(HatchBlockEntity hatch) {
        MultiblockControllerBlockEntity controller = hatch.controller();
        return BuiltInRegistries.BLOCK.getId(controller == null ? Blocks.AIR : controller.getBlockState().getBlock());
    }

    static void openController(Player player, HatchBlockEntity hatch) {
        MultiblockControllerBlockEntity controller = hatch.controller();
        if (controller != null && player instanceof ServerPlayer server) {
            // The box may stand across the border of a claim: the hatch is the player's to open, the controller perhaps not.
            if (!ConfigCardItem.mayTouch(server, controller.getBlockPos(), Direction.UP)) {
                WindowAnswer.tell(server, WindowAnswer.CLAIMED);
                return;
            }
            Windows.openFrom(server, Windows.of(hatch), Windows.of(controller));
        }
    }
}
