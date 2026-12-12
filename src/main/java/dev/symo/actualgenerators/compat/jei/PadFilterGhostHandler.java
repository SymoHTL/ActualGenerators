package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.client.LinkPortScreen;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LinkPortMenu;
import dev.symo.actualgenerators.network.SetFilterPayload;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Dragging an ingredient out of JEI onto the pad window's filter slot puts it on the Filter in
 * the slot, without opening the filter (Symo's C6, {@code design/pad-window.md}). Only a slot that
 * holds a Filter is a target. On the fluids tab an item holding a fluid lands as that fluid, the
 * way a right click writes it in the filter's own window.
 */
public class PadFilterGhostHandler implements IGhostIngredientHandler<LinkPortScreen> {

    @Override
    public <I> List<Target<I>> getTargetsTyped(LinkPortScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        LinkPortMenu menu = screen.getMenu();
        Slot slot = menu.openFilterSlot();
        if (slot == null || !(slot.getItem().getItem() instanceof FilterItem)) {
            return List.of();
        }
        FilterContents.Entry entry = entryFor(ingredient.getIngredient(), menu.activeKind());
        if (entry.isEmpty()) {
            return List.of();
        }
        Rect2i area = new Rect2i(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16);
        return List.of(new Target<>() {
            @Override
            public Rect2i getArea() {
                return area;
            }

            @Override
            public void accept(I dropped) {
                PacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, -1, entry));
            }
        });
    }

    private static FilterContents.Entry entryFor(Object value, TransferKind tab) {
        if (tab == TransferKind.FLUID && value instanceof ItemStack stack) {
            FluidStack inside = FilterContents.fluidIn(stack);
            if (!inside.isEmpty()) {
                return FilterContents.Entry.ofFluid(inside);
            }
        }
        return FilterGhostHandler.asEntry(value);
    }

    @Override
    public void onComplete() {
    }
}
