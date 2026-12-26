package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.menu.FluxVaultMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** The charge as a bar, and the five crystals the racks are filled with. */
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
            MachineLayout.Box box = FluxVaultMenu.crystalBox(kind);
            graphics.renderItem(crystals.get(kind), leftPos + box.x(), topPos + box.y());
            if (menu.crystals(kind) == 0) {
                // None of this kind: there, and faded, so the five always read as the five there are.
                graphics.pose().pushPose();
                graphics.pose().translate(0, 0, 200);
                graphics.fill(leftPos + box.x(), topPos + box.y(), leftPos + box.x() + 16, topPos + box.y() + 16, 0xA0C6C6C6);
                graphics.pose().popPose();
            }
        }
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, FluxVaultMenu.BAR_FILL)) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable("gui.actualgenerators.energy",
                    formatNumber(menu.energyStored()), formatNumber(menu.energyCapacity()))), mouseX, mouseY);
            return true;
        }
        for (int kind = 0; kind < crystals.size(); kind++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, FluxVaultMenu.crystalBox(kind))) {
                FluxCrystalItem crystal = ModItems.fluxCrystals().get(kind).get();
                int[] one = new int[crystals.size()];
                one[kind] = 1;
                graphics.renderComponentTooltip(font, List.of(crystals.get(kind).getHoverName(),
                        Component.translatable("gui.actualgenerators.flux_vault.crystal",
                                formatNumber(Math.round(FluxVaultBlockEntity.crystalWorth(crystal) * FluxVaultBlockEntity.together(menu.crystalCount()))))
                                .withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
                return true;
            }
        }
        return false;
    }
}
