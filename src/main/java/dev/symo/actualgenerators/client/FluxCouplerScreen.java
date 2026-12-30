package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.Uplink;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.FluxCouplerMenu;
import dev.symo.actualgenerators.menu.Glide;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.UplinkStatus;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.menu.WindowText;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The coupler's window. It borrows the machine sheet and the machine layout on purpose: it is not
 * a machine, but it should not feel like a different mod either.
 *
 * <p>The bar on the right is the charge in the crystals it is holding rather than a buffer of its
 * own — the coupler has none, which is the whole point of it.
 */
public class FluxCouplerScreen extends WindowScreen<FluxCouplerMenu> {

    private static final int ENERGY_X = MachineLayout.ENERGY_FILL.x();
    private static final int ENERGY_Y = MachineLayout.ENERGY_FILL.y();
    private static final int ENERGY_WIDTH = MachineLayout.ENERGY_FILL.width();
    private static final int ENERGY_HEIGHT = MachineLayout.ENERGY_FILL.height();

    private static final int TOGGLE_X = MachineLayout.REDSTONE_BUTTON.x();
    private static final int TOGGLE_Y = MachineLayout.REDSTONE_BUTTON.y();
    private static final int BUTTON_SIZE = MachineLayout.REDSTONE_BUTTON.width();

    private static final int GHOST_SIZE = 16;

    private static final int ARROW_WIDTH = FluxCouplerMenu.DRAIN_ARROW.width();
    private static final int ARROW_HEIGHT = FluxCouplerMenu.DRAIN_ARROW.height();

    private final ItemStack picture;
    private final Glide charge = Glide.ofLevel();
    private final Glide drained = Glide.ofWork();

    public FluxCouplerScreen(FluxCouplerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = MachineLayout.WIDTH;
        this.imageHeight = MachineLayout.HEIGHT;
        this.picture = ModItems.FLUX_COUPLER.toStack();
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWindow(graphics, mouseX, mouseY, partialTick);
        if (!renderCustomTooltips(graphics, mouseX, mouseY)) {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Paint.together(graphics, () -> {
            Chrome.window(graphics, leftPos, topPos, imageWidth, imageHeight, MachineLayout.HEADER_HEIGHT, Accents.COUPLER);
            Chrome.glass(graphics, leftPos, topPos, MachineLayout.CONTENT, Accents.COUPLER);
            Chrome.glass(graphics, leftPos, topPos, MachineLayout.playerGlass(imageHeight), WindowColours.EDGE);
            for (Slot slot : menu.slots) {
                if (slot.isActive()) {
                    Chrome.slotFrame(graphics, leftPos + slot.x, topPos + slot.y);
                }
            }
            Chrome.charge(graphics, leftPos, topPos, MachineLayout.ENERGY_FILL, charge, menu.chargeHeld(), menu.chargeCapacity(), menu.isActive() && menu.chargeHeld() > 0);
            renderArrows(graphics);
            Chrome.iconButton(graphics, leftPos, topPos, FluxCouplerMenu.TOGGLE_BUTTON, menu.isActive() ? WindowColours.ON : WindowColours.OFF,
                    FluxCouplerMenu.icon(FluxCouplerMenu.TOGGLE_BUTTON), mouseX, mouseY);
            Chrome.drawReadout(graphics, font, leftPos, topPos, FluxCouplerMenu.RATE_READOUT, FluxCouplerMenu.rate(menu.ratePerTick()), Chrome.TEXT);
            MachineMenu.TextLine status = menu.statusLine();
            if (status != null) {
                Chrome.pill(graphics, font, leftPos, topPos, status, menu.uplink() == Uplink.State.CHARGING);
            }
        });
        renderFirstPlace(graphics, picture, mouseX, mouseY);
        Slot upgrade = menu.slots.get(FluxCouplerItem.SLOT_UPGRADE);
        if (!upgrade.hasItem()) {
            Chrome.slotHint(graphics, leftPos + upgrade.x, topPos + upgrade.y, ModItems.upgradeItem(UpgradeType.ENERGY).toStack());
        }
        Slot uplink = menu.slots.get(FluxCouplerItem.SLOT_UPLINK);
        if (!uplink.hasItem()) {
            Chrome.slotHint(graphics, leftPos + uplink.x, topPos + uplink.y, ModItems.gearModule(GearModule.UPLINK).toStack());
        }
    }

    /** The window's name and "Inventory" as lines in their boxes, the way a machine window has them. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.drawTitle(graphics, font, 0, 0, WindowText.title(title));
        Chrome.inventoryLabel(graphics, font, playerInventoryTitle, imageHeight, menu.statusLine());
    }

    /**
     * Crystals travel left to right through the window. The bar is how far through the crystal in
     * hand the coupler is, so a player sees at a glance whether it is nearly out; the empty one
     * only moves on.
     */
    private void renderArrows(GuiGraphics graphics) {
        Chrome.progress(graphics, leftPos, topPos, FluxCouplerMenu.DRAIN_ARROW, drained.at(menu.progress(), Util.getMillis()), menu.isActive() && menu.progress() > 0);
        Chrome.way(graphics, leftPos, topPos, FluxCouplerMenu.RETIRE_ARROW);
    }
    private boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (isOver(mouseX, mouseY, leftPos + TOGGLE_X, topPos + TOGGLE_Y, BUTTON_SIZE, BUTTON_SIZE)) {
            Chrome.tooltip(graphics, font, List.of(
                    Component.translatable("item.actualgenerators.flux_coupler."
                                    + (menu.isActive() ? "on" : "off"))
                            .withStyle(menu.isActive() ? ChatFormatting.GREEN : ChatFormatting.RED),
                    Component.translatable("gui.actualgenerators.coupler.toggle")
                            .withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return true;
        }
        if (isOver(mouseX, mouseY, leftPos + ENERGY_X, topPos + ENERGY_Y, ENERGY_WIDTH, ENERGY_HEIGHT)) {
            Chrome.tooltip(graphics, font, chargeTooltip(), mouseX, mouseY);
            return true;
        }
        if (isOver(mouseX, mouseY, leftPos + FluxCouplerMenu.DRAIN_ARROW.x(),
                topPos + FluxCouplerMenu.DRAIN_ARROW.y(), ARROW_WIDTH, ARROW_HEIGHT)) {
            Chrome.tooltip(graphics, font, drainTooltip(), mouseX, mouseY);
            return true;
        }
        Slot upgrade = menu.slots.get(FluxCouplerItem.SLOT_UPGRADE);
        if (isOver(mouseX, mouseY, leftPos + upgrade.x, topPos + upgrade.y, GHOST_SIZE, GHOST_SIZE)) {
            Chrome.tooltip(graphics, font, upgradeTooltip(), mouseX, mouseY);
            return true;
        }
        Slot uplink = menu.slots.get(FluxCouplerItem.SLOT_UPLINK);
        if (!uplink.hasItem() && menu.getCarried().isEmpty() && isOver(mouseX, mouseY, leftPos + uplink.x, topPos + uplink.y, GHOST_SIZE, GHOST_SIZE)) {
            Chrome.tooltip(graphics, font, grey(List.of(ModItems.gearModule(GearModule.UPLINK).toStack().getHoverName(), GearModule.UPLINK.tellsOfTheCoupler())),
                    mouseX, mouseY);
            return true;
        }
        if (menu.statusLine() != null && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.STATUS)) {
            Chrome.tooltip(graphics, font, grey(UplinkStatus.tip(menu.uplink())), mouseX, mouseY);
            return true;
        }
        return false;
    }

    /** All but the first line in grey. */
    private static List<Component> grey(List<Component> lines) {
        List<Component> grey = new ArrayList<>(lines);
        grey.replaceAll(line -> line == lines.getFirst() ? line : line.copy().withStyle(ChatFormatting.GRAY));
        return grey;
    }

    private List<Component> drainTooltip() {
        if (menu.slots.get(FluxCouplerItem.SLOT_WORKING).getItem().isEmpty()) {
            return List.of(Component.translatable("gui.actualgenerators.progress.idle")
                    .withStyle(ChatFormatting.GRAY));
        }
        return List.of(
                Component.translatable("gui.actualgenerators.coupler.progress",
                        Numbers.grouped(Math.round(menu.progress() * 100))),
                Component.translatable("gui.actualgenerators.coupler.left",
                                Numbers.grouped(menu.chargeInHand()))
                        .withStyle(ChatFormatting.GRAY));
    }

    private List<Component> chargeTooltip() {
        return List.of(
                Component.translatable("gui.actualgenerators.energy",
                        Numbers.grouped(menu.chargeHeld()),
                        Numbers.grouped(menu.chargeCapacity())),
                Component.translatable("gui.actualgenerators.coupler.crystals")
                        .withStyle(ChatFormatting.GRAY));
    }

    private List<Component> upgradeTooltip() {
        return List.of(
                Component.translatable("gui.actualgenerators.upgrade.installed",
                                Numbers.grouped(menu.installedUpgrades()), Numbers.grouped(FluxCouplerMenu.maxUpgrades()))
                        .withStyle(ChatFormatting.GRAY),
                Component.translatable("gui.actualgenerators.upgrade.transfer",
                                Numbers.grouped(menu.ratePerTick()), "")
                        .withStyle(ChatFormatting.GREEN));
    }

    private static boolean isOver(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
