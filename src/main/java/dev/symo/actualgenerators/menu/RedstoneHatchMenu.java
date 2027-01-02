package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

/**
 * A redstone hatch's window: one row per thing its controller has to say, the chosen one lit, and the level it is
 * giving off. Nothing to hold, so no inventory under it. It is as tall as it has rows.
 */
public class RedstoneHatchMenu extends AbstractContainerMenu implements HatchWindow {
    public static final int DATA_MODE = 0;
    public static final int DATA_LEVEL = 1;
    public static final int DATA_CONTROLLER_LO = 2;
    public static final int DATA_CONTROLLER_HI = 3;
    public static final int DATA_SIZE = 4;

    public static final int WIDTH = MachineLayout.WIDTH;
    public static final int ROW_HEIGHT = 17;
    private static final int ROW_Y = MachineLayout.CONTENT.y() + 3;
    public static final MachineLayout.Box TITLE = WindowText.TITLE;

    /** The glass under so many rows. */
    public static MachineLayout.Box glass(int rows) {
        return new MachineLayout.Box("content", MachineLayout.CONTENT.x(), MachineLayout.CONTENT.y(),
                MachineLayout.CONTENT.width(), rows * ROW_HEIGHT + 5);
    }

    public static int height(int rows) {
        return glass(rows).y() + glass(rows).height() + 5;
    }

    /** What the hatch may do in this controller's walls, air for none; the one it is set to stays on the list whatever it is. */
    public static List<HatchSignal> modes(Block controller, HatchSignal chosen) {
        List<HatchSignal> modes = new ArrayList<>();
        for (HatchSignal mode : HatchSignal.values()) {
            if (mode == chosen || (controller instanceof MultiblockControllerBlock has ? has.says(mode) : mode != HatchSignal.SIZE)) {
                modes.add(mode);
            }
        }
        return modes;
    }

    /** A row from the top: a button the width of the window. The button's id is the mode's ordinal. */
    public static MachineLayout.Box row(int row) {
        return new MachineLayout.Box("row " + row, 8, ROW_Y + row * ROW_HEIGHT, 160, ROW_HEIGHT - 1);
    }

    /** Room at the right of a row for the level it gives off; the mode's name has the rest less a gap. */
    private static final int LEVEL_WIDTH = 70;
    private static final int NAME_GAP = 6;

    public static PadWindowText.Line titleLine(Component title) {
        return PadWindowText.line(TITLE, PadWindowText.Tone.TEXT, title);
    }

    /** A mode's name, at the left of its row. */
    public static PadWindowText.Line modeName(MachineLayout.Box row, HatchSignal mode) {
        return PadWindowText.line(PadWindowText.part(row, "name", 5, 4, row.width() - 10 - LEVEL_WIDTH - NAME_GAP, 8),
                PadWindowText.Tone.LIGHT, Component.translatable(mode.key()));
    }

    /** What the chosen mode gives off, at the right of its row. */
    public static PadWindowText.Line levelLine(MachineLayout.Box row, int level) {
        return PadWindowText.aligned(PadWindowText.part(row, "level", row.width() - 5 - LEVEL_WIDTH, 4, LEVEL_WIDTH, 8),
                PadWindowText.Align.RIGHT, 0, PadWindowText.Tone.LIGHT,
                Component.translatable("gui.actualgenerators.hatch.level", Numbers.grouped(level)));
    }

    /** Everything the window draws with so many rows, for the layout test. */
    public static List<MachineLayout.Box> chrome(int rows) {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(MachineLayout.HEADER_PICTURE, TITLE, CONTROLLER_TAB));
        for (int row = 0; row < rows; row++) {
            boxes.add(row(row));
        }
        return boxes;
    }

    private final HatchBlockEntity hatch;
    private final ContainerData data;

    /** Server side: reads the hatch itself. */
    public RedstoneHatchMenu(int containerId, Inventory playerInventory, HatchBlockEntity hatch) {
        this(containerId, hatch, new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case DATA_MODE -> hatch.mode().ordinal();
                    case DATA_LEVEL -> hatch.emitted();
                    case DATA_CONTROLLER_LO -> (short) HatchWindow.idOf(hatch);
                    case DATA_CONTROLLER_HI -> HatchWindow.idOf(hatch) >> 16;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return DATA_SIZE;
            }
        });
    }

    /** Client side: the hatch is found again from the position in the opening packet. */
    public RedstoneHatchMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, WindowBlock.read(playerInventory, buffer, HatchBlockEntity.class), new SimpleContainerData(DATA_SIZE));
    }

    private RedstoneHatchMenu(int containerId, HatchBlockEntity hatch, ContainerData data) {
        super(ModMenus.REDSTONE_HATCH.get(), containerId);
        this.hatch = hatch;
        this.data = data;
        addDataSlots(data);
    }

    public HatchSignal mode() {
        return HatchSignal.byOrdinal(data.get(DATA_MODE));
    }

    public List<HatchSignal> modes() {
        return modes(controllerBlock(), mode());
    }

    /** What the hatch is giving off, nought to fifteen. */
    public int level() {
        return data.get(DATA_LEVEL);
    }

    @Override
    public Block controllerBlock() {
        return BuiltInRegistries.BLOCK.byId(data.get(DATA_CONTROLLER_HI) << 16 | data.get(DATA_CONTROLLER_LO) & 0xFFFF);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_CONTROLLER) {
            HatchWindow.openController(player, hatch);
            return true;
        }
        if (id < 0 || id >= HatchSignal.values().length || !modes().contains(HatchSignal.byOrdinal(id))) {
            return false;
        }
        hatch.setMode(HatchSignal.byOrdinal(id));
        MultiblockControllerBlockEntity controller = hatch.controller();
        if (controller != null) {
            controller.refreshSignals();
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return !hatch.isRemoved() && player.level() == hatch.getLevel() && player.canInteractWithBlock(hatch.getBlockPos(), 4.0);
    }
}
