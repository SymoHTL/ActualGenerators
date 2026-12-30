package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.client.FilterScreen;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

/**
 * Dragging an ingredient out of JEI straight into a filter.
 *
 * <p>Typing a name into JEI and dragging it over is how everyone who plays with JEI expects to
 * fill a filter. Dropped where an item entry is added it becomes a new one, dropped on a row's picture it
 * replaces that entry's picture and keeps its switches, and the slot of the open entry takes it too. An item
 * lands as an item entry, a fluid as a fluid entry, a chemical as a chemical's.
 */
public class FilterGhostHandler implements IGhostIngredientHandler<FilterScreen> {
    /** In place of an entry's index: it becomes a new one. */
    private static final int ADDED = Integer.MIN_VALUE;

    @Override
    public <I> List<Target<I>> getTargetsTyped(FilterScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        FilterContents.Entry entry = asEntry(ingredient.getIngredient());
        List<Target<I>> targets = new ArrayList<>();
        if (entry.isEmpty()) {
            return targets;
        }
        FilterMenu menu = screen.getMenu();
        boolean open = screen.page() != FilterScreen.Page.LIST;
        if (open) {
            targets.add(new FilterTarget<>(screen, FilterMenu.ENTRY_SLOT, screen::editingIndex, entry));
        }
        if (!menu.isFull()) {
            targets.add(new FilterTarget<>(screen, open ? FilterMenu.ADD_BUTTON : FilterMenu.ADD_ITEM_BUTTON, () -> ADDED, entry));
        }
        for (int row = 0; screen.showsList() && row < FilterMenu.ROWS; row++) {
            int down = row;
            if (menu.entry(screen.firstRow() + row).isEmpty()) {
                break;
            }
            // The viewer asks for the places once, as the drag starts, and the wheel moves the list under it.
            targets.add(new FilterTarget<>(screen, FilterMenu.rowIcon(row), () -> screen.firstRow() + down, entry));
        }
        return targets;
    }

    static FilterContents.Entry asEntry(Object value) {
        if (value instanceof ItemStack stack) {
            return FilterContents.Entry.ofItem(stack);
        }
        if (value instanceof FluidStack fluid) {
            return FilterContents.Entry.ofFluid(fluid);
        }
        return FilterContents.Entry.ofChemical(Chemicals.ofIngredient(value));
    }

    @Override
    public void onComplete() {
    }

    /** One place in the window waiting to be dropped on: Add, a row, or the open entry's slot. */
    private record FilterTarget<I>(FilterScreen screen, MachineLayout.Box box, IntSupplier index,
                                   FilterContents.Entry entry) implements Target<I> {
        @Override
        public Rect2i getArea() {
            return new Rect2i(screen.getGuiLeft() + box.x(), screen.getGuiTop() + box.y(), box.width(), box.height());
        }

        @Override
        public void accept(I ingredient) {
            // Nothing is on the cursor for a drag out of JEI, so the screen sends it over itself,
            // keeping the switches of the entry it lands on.
            int at = index.getAsInt();
            if (at == ADDED) {
                screen.addPicture(entry);
            } else {
                screen.acceptPicture(at, entry);
            }
        }
    }
}
