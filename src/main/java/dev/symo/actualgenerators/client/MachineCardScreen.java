package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.logistics.PadSurvey;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.CostText;
import dev.symo.actualgenerators.menu.MachineCardMenu;
import dev.symo.actualgenerators.menu.MachineCardWindowText;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadAreaWindowText;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The window a Config Card opens on a machine: what it takes along, for how many machines, what their upgrades cost and what
 * comes back. Everything it shows is the menu's; a plain screen, since nothing here is a slot. The machines it is about are
 * outlined in the world while it is open ({@link AreaPreviewRenderer}).
 */
public class MachineCardScreen extends SlotlessScreen<MachineCardMenu> {
    private final ItemStack picture;
    /** What stands in the window, written again only when the server changed it. */
    private final List<PadWindowText.Line> words = new ArrayList<>();
    private MachineCardMenu.@Nullable State worded;

    public MachineCardScreen(MachineCardMenu menu, Inventory playerInventory, Component title) {
        super(menu, title, MachineCardMenu.WIDTH, MachineCardMenu.HEIGHT);
        picture = new ItemStack(menu.head().target());
    }

    /** The machines a press on Set Up is for now. */
    List<BlockPos> chosen() {
        List<BlockPos> machines = menu.head().machines();
        return menu.state().all() ? machines : machines.subList(0, Math.min(1, machines.size()));
    }

    /** Those that touch them and are not the player's to set, while all are chosen. */
    List<BlockPos> leftOut() {
        return menu.state().all() ? menu.head().others() : List.of();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected MachineLayout.Box firstPlace() {
        return MachineLayout.WIDE_HEADER_PICTURE;
    }

    /** The grounds in one draw, then the pictures, then the words. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        word();
        Paint.together(graphics, () -> {
            Chrome.window(graphics, left, top, MachineCardMenu.WIDTH, MachineCardMenu.HEIGHT, MachineLayout.WIDE_HEADER_HEIGHT, Accents.PADS);
            ground(graphics, mouseX, mouseY);
        });
        drawPictures(graphics);
        Paint.together(graphics, () -> words.forEach(line -> Chrome.drawLine(graphics, font, left, top, line)));
    }

    private void word() {
        MachineCardMenu.Head head = menu.head();
        MachineCardMenu.State state = menu.state();
        if (state == worded) {
            return;
        }
        worded = state;
        words.clear();
        words.add(MachineCardWindowText.title(head.target()));
        words.add(MachineCardWindowText.takes());
        head.from().ifPresent(from -> words.add(MachineCardWindowText.from(from)));
        words.add(MachineCardWindowText.thisOne());
        if (head.touches()) {
            words.add(MachineCardWindowText.touching(head.machines().size()));
        }
        for (int index = 0; index < costs(); index++) {
            words.addAll(CostText.of(MachineCardMenu.cost(index), state.found().costs().get(index), state.found().endless()));
        }
        if (costs() == 0) {
            words.add(MachineCardWindowText.noCosts());
        }
        List<PadAreaWindowText.Fact> facts = MachineCardWindowText.facts(head, state);
        for (int index = 0; index < facts.size(); index++) {
            words.add(MachineCardWindowText.fact(index, facts.get(index)));
        }
        if (backs() > 0) {
            words.add(MachineCardWindowText.comesBack());
        }
        for (int index = 0; index < backs(); index++) {
            words.add(MachineCardWindowText.back(index, state.found().back().get(index)));
        }
        if (menu.canSetUp()) {
            words.add(MachineCardWindowText.setUp(state.found().machines()));
        }
        words.add(MachineCardWindowText.cancel());
    }

    private int costs() {
        return Math.min(MachineCardMenu.COSTS, menu.state().found().costs().size());
    }

    private int backs() {
        return Math.min(MachineCardMenu.BACKS, menu.state().found().back().size());
    }

    private void ground(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineCardMenu.State state = menu.state();
        if (WayBack.leads(menu)) {
            WayBack.draw(graphics, left, top, firstPlace(), mouseX, mouseY);
        }
        List<CardPart> parts = menu.head().parts();
        for (int index = 0; index < parts.size(); index++) {
            MachineLayout.Box box = MachineCardMenu.part(index);
            WindowColours.Look look = MachineCardMenu.partLook(state.lit(parts.get(index)));
            Chrome.box(graphics, left, top, box, look, mouseX, mouseY);
            Chrome.icon(graphics, left, top, box, MachineCardMenu.icon(parts.get(index)), look.fill());
        }
        Chrome.box(graphics, left, top, MachineCardMenu.THIS_BUTTON, WindowColours.Look.picked(!state.all()), mouseX, mouseY);
        if (menu.head().touches()) {
            Chrome.box(graphics, left, top, MachineCardMenu.TOUCHING_BUTTON, WindowColours.Look.picked(state.all()), mouseX, mouseY);
        }
        Chrome.glass(graphics, left, top, MachineCardMenu.COSTS_GLASS, WindowColours.EDGE);
        Chrome.glass(graphics, left, top, MachineCardMenu.FACTS_GLASS, WindowColours.EDGE);
        if (menu.canSetUp()) {
            Chrome.box(graphics, left, top, MachineCardMenu.SET_UP_BUTTON, WindowColours.Look.plain(WindowColours.ON), mouseX, mouseY);
        }
        Chrome.box(graphics, left, top, MachineCardMenu.CANCEL_BUTTON, WindowColours.Look.plain(WindowColours.KEY), mouseX, mouseY);
    }

    private void drawPictures(GuiGraphics graphics) {
        if (!WayBack.leads(menu)) {
            graphics.renderItem(picture, left + firstPlace().x(), top + firstPlace().y());
        }
        for (int index = 0; index < costs(); index++) {
            MachineLayout.Box place = CostText.picture(MachineCardMenu.cost(index));
            graphics.renderItem(menu.state().found().costs().get(index).item(), left + place.x(), top + place.y());
        }
        for (int index = 0; index < backs(); index++) {
            MachineLayout.Box place = MachineCardMenu.back(index);
            graphics.renderItem(menu.state().found().back().get(index).item(), left + place.x(), top + place.y());
        }
    }

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY) {
        MachineCardMenu.Head head = menu.head();
        MachineCardMenu.State state = menu.state();
        for (int index = 0; index < head.parts().size(); index++) {
            if (over(mouseX, mouseY, MachineCardMenu.part(index))) {
                CardPart part = head.parts().get(index);
                return Chrome.cycleTooltip(MachineCardWindowText.partName(part), List.of(true, false), state.lit(part), MachineCardWindowText::partSays);
            }
        }
        if (head.from().isPresent() && over(mouseX, mouseY, MachineCardMenu.FROM)) {
            return List.of(MachineCardWindowText.fromTip(head.from().get(), head.target()));
        }
        for (int index = 0; index < costs(); index++) {
            if (over(mouseX, mouseY, MachineCardMenu.cost(index))) {
                PadSurvey.Cost cost = state.found().costs().get(index);
                return List.of(cost.item().getHoverName(), CostText.tip(cost, state.found().endless()).copy().withStyle(ChatFormatting.GRAY));
            }
        }
        boolean back = over(mouseX, mouseY, MachineCardMenu.BACK);
        for (int index = 0; index < backs(); index++) {
            back |= over(mouseX, mouseY, MachineCardMenu.back(index));
        }
        if (!back || backs() == 0) {
            return List.of();
        }
        List<Component> lines = new ArrayList<>(List.of(MachineCardWindowText.backFrom()));
        state.found().back().forEach(each -> lines.add(MachineCardWindowText.backTip(each).copy().withStyle(ChatFormatting.GRAY)));
        return lines;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && over(mouseX, mouseY, MachineCardMenu.CANCEL_BUTTON)) {
            onClose();
            return true;
        }
        int pressed = button == 0 ? pressed(mouseX, mouseY) : -1;
        if (pressed >= 0 && minecraft != null) {
            Chrome.press(minecraft, menu.containerId, pressed);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** The menu's button under the mouse, or -1; what is turned is the menu's to say. */
    private int pressed(double mouseX, double mouseY) {
        if (menu.canSetUp() && over(mouseX, mouseY, MachineCardMenu.SET_UP_BUTTON)) {
            return MachineCardMenu.BUTTON_SET_UP;
        }
        if (over(mouseX, mouseY, MachineCardMenu.THIS_BUTTON)) {
            return MachineCardMenu.BUTTON_THIS_ONE;
        }
        return menu.head().touches() && over(mouseX, mouseY, MachineCardMenu.TOUCHING_BUTTON) ? MachineCardMenu.BUTTON_TOUCHING : -1;
    }
}
