package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.menu.Turn;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

/** Everything in the Depot's Crates as one list of slots ({@link DepotListView}). */
public class DepotScreen extends StoreScreen<DepotMenu> {
    private final DepotListView list = new DepotListView(this, menu, mouse, this::pressButton, true);

    public DepotScreen(DepotMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(list.searchBox(font));
        list.show(menu.formed());
    }

    /** The box is there only with the list: before the Depot stands its place is the readout's. */
    @Override
    protected void containerTick() {
        super.containerTick();
        list.show(menu.formed());
    }

    @Override
    protected void renderStore(GuiGraphics graphics, int mouseX, int mouseY) {
        list.draw(graphics, font, mouseX, mouseY);
    }

    /** With the list's cells while they are turned to what pipes see. */
    @Override
    protected List<Turn> turns() {
        List<Turn> cells = isCovered() ? List.of() : list.turns();
        return cells.isEmpty() ? super.turns() : Stream.concat(cells.stream(), super.turns().stream()).toList();
    }

    @Override
    public @Nullable ItemStack itemAt(double mouseX, double mouseY) {
        return list.itemAt(mouseX, mouseY);
    }

    @Override
    public Rect2i areaAt(double mouseX, double mouseY) {
        return list.areaAt(mouseX, mouseY);
    }

    @Override
    protected boolean renderStoreTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        return list.tooltip(graphics, font, mouseX, mouseY);
    }

    @Override
    protected boolean clickStore(double mouseX, double mouseY, int button) {
        return list.click(mouseX, mouseY, button);
    }

    @Override
    protected boolean scrolled(double mouseX, double mouseY, double by) {
        return list.scroll(mouseX, mouseY, by) || super.scrolled(mouseX, mouseY, by);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return list.key(keyCode, scanCode, modifiers) || super.keyPressed(keyCode, scanCode, modifiers);
    }
}
