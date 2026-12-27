package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.menu.WindowText;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The window of a tool or a piece of the Arc Suit: everything in it stands where {@link GearMenu} says. */
public class GearScreen extends AbstractContainerScreen<GearMenu> {

    public GearScreen(GearMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = MachineLayout.WIDTH;
        this.imageHeight = MachineLayout.HEIGHT;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        List<Component> tooltip = tooltipAt(mouseX, mouseY);
        if (tooltip.isEmpty()) {
            renderTooltip(graphics, mouseX, mouseY);
        } else {
            Chrome.tooltip(graphics, font, tooltip, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ItemStack stack = menu.gear();
        Paint.together(graphics, () -> renderChrome(graphics, stack, mouseX, mouseY));
        graphics.renderFakeItem(stack, leftPos + MachineLayout.HEADER_PICTURE.x(), topPos + MachineLayout.HEADER_PICTURE.y());
        for (int index = 0; index < menu.ownSlots() && stack.getItem() instanceof Gear gear; index++) {
            Slot slot = menu.slots.get(index);
            if (!slot.hasItem()) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, takes(gear, slot));
            }
        }
    }

    private void renderChrome(GuiGraphics graphics, ItemStack stack, int mouseX, int mouseY) {
        Chrome.window(graphics, leftPos, topPos, imageWidth, imageHeight, MachineLayout.HEADER_HEIGHT, Accents.GEAR);
        Chrome.glass(graphics, leftPos, topPos, MachineLayout.CONTENT, Accents.GEAR);
        Chrome.glass(graphics, leftPos, topPos, MachineLayout.playerGlass(imageHeight), WindowColours.EDGE);
        for (Slot slot : menu.slots) {
            Chrome.slotFrame(graphics, leftPos + slot.x, topPos + slot.y);
        }
        if (!(stack.getItem() instanceof Gear gear)) {
            return;
        }
        if (gear.takesCrystal()) {
            Chrome.charge(graphics, leftPos, topPos, GearPower.energy(stack), GearPower.capacity(stack), false);
        }
        if (stack.getItem() instanceof TuningDrillItem) {
            for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
                Chrome.iconButton(graphics, leftPos, topPos, GearMenu.modeButton(mode), TuningDrillItem.mode(stack) == mode ? WindowColours.ON : WindowColours.OFF,
                        GearMenu.icon(mode), mouseX, mouseY);
            }
        }
        for (int place = 0; place < gear.modules().size(); place++) {
            if (GearMenu.hasModule(stack, place)) {
                Chrome.iconButton(graphics, leftPos, topPos, GearMenu.moduleButton(gear, place), ArcSuitItem.isSwitchedOn(stack, place) ? WindowColours.ON : WindowColours.OFF,
                        GearMenu.icon(gear.modules().get(place)), mouseX, mouseY);
            }
        }
        for (PadWindowText.Line line : GearMenu.lines(stack)) {
            Chrome.drawLine(graphics, font, leftPos, topPos, line);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.drawTitle(graphics, font, 0, 0, WindowText.title(title));
        Chrome.drawLine(graphics, font, 0, 0, WindowText.inventory(playerInventoryTitle));
    }

    /** What an empty slot of the tool waits for. */
    private static ItemStack takes(Gear gear, Slot slot) {
        return slot.getContainerSlot() == GearPower.SLOT_CRYSTAL ? ModItems.fluxCrystals().getFirst().toStack()
                : ModItems.gearModule(gear.modules().get(slot.getContainerSlot() - 1)).toStack();
    }

    private List<Component> tooltipAt(int mouseX, int mouseY) {
        ItemStack stack = menu.gear();
        if (!(stack.getItem() instanceof Gear gear) || !menu.getCarried().isEmpty()) {
            return List.of();
        }
        if (gear.takesCrystal() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.ENERGY_FILL)) {
            return List.of(GearPower.saysCharge(stack),
                    gear.costs().copy().withStyle(ChatFormatting.GRAY));
        }
        if (stack.getItem() instanceof TuningDrillItem) {
            for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
                if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, GearMenu.modeButton(mode))) {
                    return two(mode.label(), "gui.actualgenerators.gear.mode." + mode.id() + ".tip");
                }
            }
        }
        for (int place = 0; place < gear.modules().size(); place++) {
            if (GearMenu.hasModule(stack, place)
                    && Chrome.isOver(mouseX, mouseY, leftPos, topPos, GearMenu.moduleButton(gear, place))) {
                boolean on = ArcSuitItem.isSwitchedOn(stack, place);
                return two(Component.translatable("gui.actualgenerators.gear.module." + (on ? "on" : "off"),
                        GearPower.in(stack, 1 + place).getHoverName()).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED),
                        "gui.actualgenerators.coupler.toggle");
            }
        }
        if (hoveredSlot != null && !hoveredSlot.hasItem() && menu.slots.indexOf(hoveredSlot) < menu.ownSlots()) {
            boolean crystal = hoveredSlot.getContainerSlot() == GearPower.SLOT_CRYSTAL;
            return two(crystal ? Component.translatable("gui.actualgenerators.gear.crystal") : takes(gear, hoveredSlot).getHoverName(),
                    "gui.actualgenerators.gear." + (crystal ? "crystal.tip" : "module.slot"));
        }
        return List.of();
    }

    private static List<Component> two(Component fact, String hint) {
        return List.of(fact, Component.translatable(hint)
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        ItemStack stack = menu.gear();
        if (button == 0 && minecraft != null && stack.getItem() instanceof Gear gear) {
            if (stack.getItem() instanceof TuningDrillItem) {
                for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
                    if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, GearMenu.modeButton(mode))) {
                        Chrome.press(minecraft, menu.containerId, GearMenu.BUTTON_MODE + mode.ordinal());
                        return true;
                    }
                }
            }
            for (int place = 0; place < gear.modules().size(); place++) {
                if (GearMenu.hasModule(stack, place) && Chrome.isOver(mouseX, mouseY, leftPos, topPos, GearMenu.moduleButton(gear, place))) {
                    Chrome.press(minecraft, menu.containerId, GearMenu.BUTTON_MODULE + place);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
