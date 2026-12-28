package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.menu.DepotMenu.Take;
import dev.symo.actualgenerators.menu.FluxVaultMenu;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** The charge as a bar, the five crystals the racks are filled with as cells to put in and take out at, and the key that puts in all. */
public class FluxVaultScreen extends StoreScreen<FluxVaultMenu> {
    private static final int CHARGE_LIGHT = 0xFFE8483C;
    private static final int CHARGE_DARK = 0xFF8E1F18;

    private final List<ItemStack> crystals = ModItems.fluxCrystals().stream().map(crystal -> new ItemStack(crystal.get())).toList();

    public FluxVaultScreen(FluxVaultMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderStore(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box bar = FluxVaultMenu.BAR_FILL;
        Chrome.well(graphics, leftPos, topPos, bar);
        double full = menu.energyCapacity() <= 0 ? 0 : Math.clamp(menu.energyStored() / (double) menu.energyCapacity(), 0.0, 1.0);
        int filled = menu.energyStored() <= 0 ? 0 : Math.max(1, (int) (bar.width() * full));
        int x = leftPos + bar.x();
        int y = topPos + bar.y();
        graphics.fillGradient(x, y, x + filled, y + bar.height(), CHARGE_LIGHT, CHARGE_DARK);
        for (int kind = 0; kind < crystals.size(); kind++) {
            Rect2i cell = inFrame(FluxVaultMenu.crystalBox(kind));
            Chrome.slotFrame(graphics, cell.getX(), cell.getY());
            if (menu.crystals(kind) == 0) {
                // None of this kind: there, and faded, so the five always read as the five there are.
                Chrome.slotHint(graphics, cell.getX(), cell.getY(), crystals.get(kind));
            } else {
                graphics.renderItem(crystals.get(kind), cell.getX(), cell.getY());
            }
            if (kindAt(mouseX, mouseY) == kind) {
                lightUp(graphics, cell.getX(), cell.getY());
            }
        }
        // A key only while a press puts something in; the rest of the time its picture alone, whose tooltip says why.
        MachineLayout.Box key = FluxVaultMenu.PUT_ALL;
        Icons.Icon picture = menu.icon(key);
        if (menu.canPutAll()) {
            Chrome.iconButton(graphics, leftPos, topPos, key, menu.accent(), picture, mouseX, mouseY);
        } else if (picture != null) {
            MachineLayout.Box at = picture.in(key);
            Chrome.glyph(graphics, picture, leftPos + at.x(), topPos + at.y(), WindowColours.INK_UNLIT);
        }
    }

    /** The kind whose cell is under the mouse, or -1. */
    private int kindAt(double mouseX, double mouseY) {
        for (int kind = 0; menu.formed() && kind < crystals.size(); kind++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, FluxVaultMenu.crystalBox(kind))) {
                return kind;
            }
        }
        return -1;
    }

    @Override
    public @Nullable ItemStack itemAt(double mouseX, double mouseY) {
        int kind = kindAt(mouseX, mouseY);
        return kind < 0 ? null : crystals.get(kind);
    }

    @Override
    public Rect2i areaAt(double mouseX, double mouseY) {
        return inFrame(FluxVaultMenu.crystalBox(Math.max(0, kindAt(mouseX, mouseY))));
    }

    @Override
    protected boolean clickFormed(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            return false;
        }
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, FluxVaultMenu.PUT_ALL)) {
            if (menu.canPutAll()) {
                pressButton(FluxVaultMenu.BUTTON_PUT_ALL);
            }
            return true;
        }
        int kind = kindAt(mouseX, mouseY);
        if (kind < 0) {
            return false;
        }
        boolean right = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        if (!menu.getCarried().isEmpty()) {
            if (menu.refused() == null) {
                pressButton(right ? FluxVaultMenu.BUTTON_PUT_ONE : FluxVaultMenu.BUTTON_PUT);
            }
        } else if (menu.crystals(kind) > 0) {
            pressButton(FluxVaultMenu.takeButton(kind, hasShiftDown() ? Take.INTO_INVENTORY : right ? Take.HALF : Take.STACK));
        }
        return true;
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, FluxVaultMenu.BAR_FILL)) {
            Chrome.tooltip(graphics, font, List.of(Component.translatable("gui.actualgenerators.energy",
                    formatNumber(menu.energyStored()), formatNumber(menu.energyCapacity()))), mouseX, mouseY);
            return true;
        }
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, FluxVaultMenu.PUT_ALL)) {
            List<Component> lines = menu.putAllTooltip();
            Chrome.tooltip(graphics, font, List.of(lines.getFirst(), lines.getLast().copy().withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return true;
        }
        int kind = kindAt(mouseX, mouseY);
        if (kind < 0) {
            return false;
        }
        Component refused = menu.refused();
        if (refused != null) {
            Chrome.tooltip(graphics, font, List.of(refused.copy().withStyle(ChatFormatting.RED)), mouseX, mouseY);
        } else if (menu.getCarried().isEmpty()) {
            FluxCrystalItem crystal = ModItems.fluxCrystals().get(kind).get();
            List<Component> lines = new ArrayList<>(List.of(crystals.get(kind).getHoverName(),
                    Component.translatable("gui.actualgenerators.flux_vault.crystal",
                            formatNumber(Math.round(FluxVaultBlockEntity.crystalWorth(crystal) * FluxVaultBlockEntity.together(menu.crystalCount()))))
                            .withStyle(ChatFormatting.GRAY)));
            if (menu.crystals(kind) > 0) {
                lines.add(Component.translatable("gui.actualgenerators.flux_vault.take.hint").withStyle(ChatFormatting.DARK_GRAY));
            }
            Chrome.tooltip(graphics, font, lines, mouseX, mouseY);
        }
        return true;
    }
}
