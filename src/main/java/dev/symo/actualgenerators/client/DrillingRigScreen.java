package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.DrillingRigMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.processing.DrillingRigBlockEntity.MapState;
import dev.symo.actualgenerators.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A plant's window with the slots for Ore Maps and the row of ores under its chunk. */
public class DrillingRigScreen extends MultiblockScreen<DrillingRigMenu> {
    public DrillingRigScreen(DrillingRigMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /** A line under the ore that is coming up, and a red one round a map whose ore is not there. */
    @Override
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
        List<DrillingRigMenu.Shown> ores = menu.oresBelow();
        for (int index = 0; index < ores.size(); index++) {
            if (ores.get(index).now()) {
                MachineLayout.Box box = DrillingRigMenu.oreBox(index, ores.size());
                Paint.fill(graphics, leftPos + box.x(), topPos + box.y() + box.height() + 1, box.width(), 1, menu.accent());
            }
        }
        for (Slot slot : menu.slots) {
            if (menu.isMapSlot(slot) && menu.mapState(slot) == MapState.NOT_BELOW) {
                Paint.ring(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18, WindowColours.WRONG);
            }
        }
    }

    /** The ores' pictures come after the ground, as every picture does. */
    @Override
    protected void renderSlotHints(GuiGraphics graphics) {
        super.renderSlotHints(graphics);
        for (Slot slot : menu.slots) {
            if (menu.isMapSlot(slot) && slot.isActive() && !slot.hasItem()) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, ModItems.ORE_MAP.toStack());
            }
        }
        List<DrillingRigMenu.Shown> ores = menu.oresBelow();
        for (int index = 0; index < ores.size(); index++) {
            MachineLayout.Box box = DrillingRigMenu.oreBox(index, ores.size());
            Chrome.small(graphics, new ItemStack(ores.get(index).ore()), leftPos + box.x(), topPos + box.y());
        }
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!menu.oresBelow().isEmpty() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, DrillingRigMenu.oresRow())) {
            Chrome.tooltip(graphics, font, menu.oreLines(), mouseX, mouseY);
            return true;
        }
        if (menu.getCarried().isEmpty() && menu.isMapSlot(hoveredSlot) && !hoveredSlot.hasItem()) {
            Chrome.tooltip(graphics, font, List.of(menu.mapLine(hoveredSlot)), mouseX, mouseY);
            return true;
        }
        return false;
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        Component line = menu.isMapSlot(hoveredSlot) && hoveredSlot.hasItem() ? menu.mapLine(hoveredSlot) : null;
        if (line != null) {
            lines.add(line);
        }
        return lines;
    }
}
