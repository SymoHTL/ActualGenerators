package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.logistics.PadSurvey;
import org.jetbrains.annotations.Nullable;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadAreaWindowText;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.registry.ModItems;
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
 * The window a Config Card opens on its box: the kinds of block in it with what there is to say about them under
 * that, and at the right the sides and what the pads take. Everything it shows is the menu's; a plain screen,
 * since nothing here is a slot.
 */
public class PadAreaScreen extends SlotlessScreen<PadAreaMenu> {
    private static final ItemStack CARD = new ItemStack(ModItems.CONFIG_CARD.get());

    private int scroll;
    /** What stands in the window, written again only when the server or the wheel changed it. */
    private final List<PadWindowText.Line> words = new ArrayList<>();
    private PadAreaMenu.@Nullable State worded;
    private int wordedScroll;

    public PadAreaScreen(PadAreaMenu menu, Inventory playerInventory, Component title) {
        super(menu, title, PadAreaMenu.WIDTH, PadAreaMenu.HEIGHT);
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
            Chrome.window(graphics, left, top, PadAreaMenu.WIDTH, PadAreaMenu.HEIGHT, MachineLayout.WIDE_HEADER_HEIGHT, Accents.PADS);
            ground(graphics, mouseX, mouseY);
        });
        drawPictures(graphics);
        Paint.together(graphics, () -> words.forEach(line -> Chrome.drawLine(graphics, font, left, top, line)));
    }

    private void word() {
        PadAreaMenu.Head head = menu.head();
        PadAreaMenu.State state = menu.state();
        if (state == worded && scroll == wordedScroll) {
            return;
        }
        worded = state;
        wordedScroll = scroll;
        words.clear();
        words.add(PadAreaWindowText.title(head));
        words.add(PadAreaWindowText.network(head));
        if (!head.label().isEmpty()) {
            words.add(PadAreaWindowText.label(head.label()));
        }
        for (int row = 0; row < rows(); row++) {
            words.add(PadAreaWindowText.kind(row, head.kinds().get(scroll + row)));
            words.add(PadAreaWindowText.count(row, head.kinds().get(scroll + row)));
        }
        for (RelativeSide side : RelativeSide.all()) {
            words.add(PadAreaWindowText.sideLetter(side));
        }
        for (int index = 0; index < costs(); index++) {
            words.add(PadAreaWindowText.cost(index, state.found().costs().get(index), state.found().endless()));
        }
        List<PadAreaWindowText.Fact> facts = PadAreaWindowText.facts(head, state);
        for (int index = 0; index < facts.size(); index++) {
            words.add(PadAreaWindowText.fact(index, facts.get(index)));
        }
        if (state.running()) {
            words.add(PadAreaWindowText.stop());
        }
        if (menu.canPlace()) {
            words.add(PadAreaWindowText.place());
        }
        if (menu.canTakeOff()) {
            words.add(PadAreaWindowText.takeOff());
        }
    }

    /** How many kinds are in sight, and how many things to pay. */
    private int rows() {
        return Math.min(PadAreaMenu.ROWS, menu.head().kinds().size() - scroll);
    }

    private int costs() {
        return Math.min(PadAreaMenu.COSTS, menu.state().found().costs().size());
    }

    private void ground(GuiGraphics graphics, int mouseX, int mouseY) {
        PadAreaMenu.Head head = menu.head();
        PadAreaMenu.State state = menu.state();
        if (WayBack.leads(menu)) {
            WayBack.draw(graphics, left, top, firstPlace(), mouseX, mouseY);
        }
        if (PadAreaWindowText.named(head)) {
            Chrome.swatch(graphics, left + PadAreaMenu.NETWORK.x(), top + PadAreaMenu.NETWORK.y(), 8, 8, Chrome.networkColour(head.colour()));
        }
        Chrome.glass(graphics, left, top, PadAreaMenu.KINDS_GLASS, Accents.PADS);
        Chrome.glass(graphics, left, top, PadAreaMenu.FACTS_GLASS, WindowColours.EDGE);
        Chrome.glass(graphics, left, top, PadAreaMenu.SIDES_GLASS, WindowColours.EDGE);
        Chrome.glass(graphics, left, top, PadAreaMenu.COSTS_GLASS, WindowColours.EDGE);
        // While a run goes on there is only Stop, so nothing else lights up under the mouse.
        int choiceX = state.running() ? -1 : mouseX;
        for (int row = 0; row < rows(); row++) {
            Chrome.box(graphics, left, top, PadAreaMenu.row(row), WindowColours.Look.picked(scroll + row == state.kind()), choiceX, mouseY);
        }
        mouse.scrollbar(graphics, left, top, PadAreaMenu.SCROLLBAR, scroll, head.kinds().size(), PadAreaMenu.ROWS, to -> scroll = to);
        for (RelativeSide side : RelativeSide.all()) {
            Chrome.box(graphics, left, top, PadAreaMenu.side(side), PadAreaMenu.sideLook(state.lit(side.toDirection(head.front()))), choiceX, mouseY);
        }
        if (state.running()) {
            key(graphics, PadAreaMenu.PLACE_BUTTON, WindowColours.WARN, mouseX, mouseY);
        }
        if (menu.canPlace()) {
            key(graphics, PadAreaMenu.PLACE_BUTTON, WindowColours.ON, mouseX, mouseY);
        }
        if (menu.canTakeOff()) {
            key(graphics, PadAreaMenu.TAKE_OFF_BUTTON, WindowColours.KEY, mouseX, mouseY);
        }
        if (menu.showsAlso()) {
            WindowColours.Look look = WindowColours.Look.switched(state.also());
            Chrome.box(graphics, left, top, PadAreaMenu.ALSO_BUTTON, look, mouseX, mouseY);
            Chrome.icon(graphics, left, top, PadAreaMenu.ALSO_BUTTON, PadAreaMenu.alsoIcon(state.also()), look.fill());
        }
    }

    private void key(GuiGraphics graphics, MachineLayout.Box box, int fill, int mouseX, int mouseY) {
        Chrome.box(graphics, left, top, box, WindowColours.Look.plain(fill), mouseX, mouseY);
    }

    private void drawPictures(GuiGraphics graphics) {
        if (!WayBack.leads(menu)) {
            graphics.renderItem(CARD, left + firstPlace().x(), top + firstPlace().y());
        }
        for (int row = 0; row < rows(); row++) {
            MachineLayout.Box picture = PadAreaMenu.rowPicture(row);
            graphics.renderItem(new ItemStack(menu.head().kinds().get(scroll + row).block()), left + picture.x(), top + picture.y());
        }
        for (int index = 0; index < costs(); index++) {
            MachineLayout.Box picture = PadAreaMenu.costPicture(index);
            graphics.renderItem(menu.state().found().costs().get(index).item(), left + picture.x(), top + picture.y());
        }
    }

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY) {
        PadAreaMenu.Head head = menu.head();
        PadAreaMenu.State state = menu.state();
        if (over(mouseX, mouseY, PadAreaMenu.NETWORK) && PadAreaWindowText.named(head)) {
            return List.of(Component.literal(head.network()));
        }
        if (over(mouseX, mouseY, PadAreaMenu.LABEL) && !head.label().isEmpty()) {
            return List.of(PadAreaWindowText.labelTip(head.label()));
        }
        for (int row = 0; row < rows(); row++) {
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
        for (int index = 0; index < costs(); index++) {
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
        for (int row = 0; row < rows(); row++) {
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
