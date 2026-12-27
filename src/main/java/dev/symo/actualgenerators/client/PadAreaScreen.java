package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.logistics.PadSurvey;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadAreaWindowText;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The window a Config Card opens on its box: the kinds of block in it on the left, the sides beside them, what
 * the pads take and what is to say about them under that. Everything it shows is the menu's; a plain screen,
 * since nothing here is a slot.
 */
public class PadAreaScreen extends SlotlessScreen<PadAreaMenu> {
    private int scroll;

    public PadAreaScreen(PadAreaMenu menu, Inventory playerInventory, Component title) {
        super(menu, title, PadAreaMenu.WIDTH, PadAreaMenu.HEIGHT);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        PadAreaMenu.Head head = menu.head();
        PadAreaMenu.State state = menu.state();
        Chrome.panel(graphics, left, top, PadAreaMenu.WIDTH, PadAreaMenu.HEIGHT);
        Chrome.drawLine(graphics, font, left, top, PadAreaWindowText.title(head));
        if (PadAreaWindowText.named(head)) {
            int x = left + PadAreaMenu.NETWORK.x();
            int y = top + PadAreaMenu.NETWORK.y();
            Chrome.swatch(graphics, x, y, 8, 8, Chrome.networkColour(head.colour()));
        }
        Chrome.drawLine(graphics, font, left, top, PadAreaWindowText.network(head));

        drawKinds(graphics, head, state, mouseX, mouseY);
        for (RelativeSide side : RelativeSide.all()) {
            MachineLayout.Box cell = PadAreaMenu.side(side);
            MachineLayout.Box face = new MachineLayout.Box(cell.name(), cell.x(), cell.y(), cell.width() - 1, cell.height() - 1);
            Chrome.box(graphics, left, top, face, PadAreaMenu.sideLook(state.lit(side.toDirection(head.front()))), mouseX, mouseY);
            Chrome.drawLine(graphics, font, left, top, PadAreaWindowText.sideLetter(side));
        }

        List<PadSurvey.Cost> costs = state.found().costs();
        for (int index = 0; index < PadAreaMenu.COSTS && index < costs.size(); index++) {
            MachineLayout.Box cell = PadAreaMenu.cost(index);
            graphics.renderItem(costs.get(index).item(), left + cell.x() + (cell.width() - 16) / 2, top + cell.y() + 1);
            Chrome.drawLine(graphics, font, left, top, PadAreaWindowText.cost(index, costs.get(index), state.found().endless()));
        }
        List<PadAreaWindowText.Fact> facts = PadAreaWindowText.facts(head, state);
        for (int index = 0; index < facts.size(); index++) {
            Chrome.drawLine(graphics, font, left, top, PadAreaWindowText.fact(index, facts.get(index)));
        }

        if (state.running()) {
            Chrome.box(graphics, left, top, PadAreaMenu.PLACE_BUTTON, Chrome.BUTTON_EDGE, Chrome.WARN, mouseX, mouseY);
            Chrome.drawLine(graphics, font, left, top, PadAreaWindowText.stop());
        }
        if (menu.canPlace()) {
            Chrome.box(graphics, left, top, PadAreaMenu.PLACE_BUTTON, Chrome.BUTTON_EDGE, Chrome.ON, mouseX, mouseY);
            Chrome.drawLine(graphics, font, left, top, PadAreaWindowText.place());
        }
        if (menu.canTakeOff()) {
            Chrome.box(graphics, left, top, PadAreaMenu.TAKE_OFF_BUTTON, Chrome.BUTTON_EDGE, Chrome.DARK, mouseX, mouseY);
            Chrome.drawLine(graphics, font, left, top, PadAreaWindowText.takeOff());
        }
        if (menu.showsAlso()) {
            WindowColours.Look look = WindowColours.Look.switched(state.also());
            Chrome.box(graphics, left, top, PadAreaMenu.ALSO_BUTTON, look, mouseX, mouseY);
            Chrome.icon(graphics, left, top, PadAreaMenu.ALSO_BUTTON, PadAreaMenu.alsoIcon(state.also()), Chrome.inkFor(look.fill()));
        }
    }

    private void drawKinds(GuiGraphics graphics, PadAreaMenu.Head head, PadAreaMenu.State state, int mouseX, int mouseY) {
        List<PadAreaMenu.Kind> kinds = head.kinds();
        for (int row = 0; row < PadAreaMenu.ROWS && scroll + row < kinds.size(); row++) {
            PadAreaMenu.Kind kind = kinds.get(scroll + row);
            MachineLayout.Box box = PadAreaMenu.row(row);
            boolean chosen = scroll + row == state.kind();
            Chrome.box(graphics, left, top, box, chosen ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE, chosen ? Chrome.OFF : Chrome.DARK,
                    mouseX, mouseY);
            graphics.renderItem(new ItemStack(kind.block()), left + box.x() + 1, top + box.y());
            Chrome.drawLine(graphics, font, left, top, PadAreaWindowText.kind(row, kind));
            Chrome.drawLine(graphics, font, left, top, PadAreaWindowText.count(row, kind));
        }
        Chrome.scrollbar(graphics, left, top, PadAreaMenu.SCROLLBAR, scroll, kinds.size(), PadAreaMenu.ROWS);
    }

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY) {
        PadAreaMenu.Head head = menu.head();
        PadAreaMenu.State state = menu.state();
        if (over(mouseX, mouseY, PadAreaMenu.NETWORK) && !head.label().isEmpty()) {
            return List.of(PadAreaWindowText.labelTip(head.label()));
        }
        for (int row = 0; row < PadAreaMenu.ROWS && scroll + row < head.kinds().size(); row++) {
            if (over(mouseX, mouseY, PadAreaMenu.row(row))) {
                return List.of(head.kinds().get(scroll + row).block().getName());
            }
        }
        for (RelativeSide side : RelativeSide.all()) {
            if (over(mouseX, mouseY, PadAreaMenu.side(side))) {
                Direction facing = side.toDirection(head.front());
                return List.of(Component.translatable("gui.actualgenerators.side." + side.name().toLowerCase(Locale.ROOT))
                                .append(" · ").append(Component.translatable("gui.actualgenerators.facing." + facing.getName())),
                        PadAreaWindowText.sideTip(state.lit(facing)).copy().withStyle(ChatFormatting.GRAY));
            }
        }
        List<PadSurvey.Cost> costs = state.found().costs();
        for (int index = 0; index < PadAreaMenu.COSTS && index < costs.size(); index++) {
            if (over(mouseX, mouseY, PadAreaMenu.cost(index))) {
                PadSurvey.Cost cost = costs.get(index);
                List<Component> lines = new ArrayList<>();
                lines.add(cost.item().getHoverName());
                lines.add(PadAreaWindowText.costTip(cost, state.found().endless()).copy().withStyle(ChatFormatting.GRAY));
                return lines;
            }
        }
        if (menu.canPlace() && over(mouseX, mouseY, PadAreaMenu.PLACE_BUTTON)) {
            return List.of(PadAreaWindowText.placeTip(state.found()));
        }
        if (menu.canTakeOff() && over(mouseX, mouseY, PadAreaMenu.TAKE_OFF_BUTTON)) {
            return List.of(PadAreaWindowText.takeOffTip(state.found()));
        }
        if (menu.showsAlso() && over(mouseX, mouseY, PadAreaMenu.ALSO_BUTTON)) {
            return Chrome.cycleTooltip(PadAreaWindowText.alsoTitle(), List.of(false, true), state.also(), PadAreaWindowText::alsoName);
        }
        return List.of();
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int pressed = button == 0 ? pressed(mouseX, mouseY) : -1;
        if (pressed >= 0 && minecraft != null) {
            Chrome.press(minecraft, menu.containerId, pressed);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** The menu's button under the mouse, or -1. While a run goes on there is only Stop. */
    private int pressed(double mouseX, double mouseY) {
        PadAreaMenu.State state = menu.state();
        if (state.running()) {
            return over(mouseX, mouseY, PadAreaMenu.PLACE_BUTTON) ? PadAreaMenu.BUTTON_STOP : -1;
        }
        if (menu.canPlace() && over(mouseX, mouseY, PadAreaMenu.PLACE_BUTTON)) {
            return PadAreaMenu.BUTTON_PLACE;
        }
        if (menu.canTakeOff() && over(mouseX, mouseY, PadAreaMenu.TAKE_OFF_BUTTON)) {
            return PadAreaMenu.BUTTON_TAKE_OFF;
        }
        if (menu.showsAlso() && over(mouseX, mouseY, PadAreaMenu.ALSO_BUTTON)) {
            return PadAreaMenu.BUTTON_ALSO;
        }
        for (RelativeSide side : RelativeSide.all()) {
            if (over(mouseX, mouseY, PadAreaMenu.side(side))) {
                return PadAreaMenu.BUTTON_SIDE_BASE + side.toDirection(menu.head().front()).get3DDataValue();
            }
        }
        for (int row = 0; row < PadAreaMenu.ROWS && scroll + row < menu.head().kinds().size(); row++) {
            if (over(mouseX, mouseY, PadAreaMenu.row(row))) {
                return PadAreaMenu.BUTTON_KIND_BASE + scroll + row;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int most = Math.max(0, menu.head().kinds().size() - PadAreaMenu.ROWS);
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, most);
        return true;
    }
}
