package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.item.PictureRows;
import dev.symo.actualgenerators.item.gear.ArcCutterItem;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModuleItem;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.SuitLook;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.item.gear.Uplink;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.menu.Glide;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.menu.WindowText;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The window of a tool or a piece of the Arc Suit: everything in it stands where {@link GearMenu} says. */
public class GearScreen extends WindowScreen<GearMenu> {
    /** The slider whose knob is held, and the step it is held at; none and -1 while nobody holds one. */
    private GearMenu.@Nullable Slider holds;
    private int held = -1;
    private final Glide charge = Glide.ofLevel();

    public GearScreen(GearMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = MachineLayout.WIDTH;
        this.imageHeight = menu.height();
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWindow(graphics, mouseX, mouseY, partialTick);
        List<Component> tooltip = tooltipAt(mouseX, mouseY);
        if (tooltip.isEmpty()) {
            renderTooltip(graphics, mouseX, mouseY);
        } else {
            Chrome.tooltip(graphics, font, tooltip, picturesAt(mouseX, mouseY), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ItemStack stack = menu.gear();
        List<GearMenu.Tab> tabs = menu.tabs();
        Paint.together(graphics, () -> renderChrome(graphics, stack, tabs, mouseX, mouseY));
        renderFirstPlace(graphics, stack, mouseX, mouseY);
        for (int index = 0; index < tabs.size(); index++) {
            Chrome.earItem(graphics, leftPos, topPos, GearMenu.tab(index), tabs.get(index).stack());
        }
        for (int index = 0; index < menu.ownSlots() && stack.getItem() instanceof Gear gear; index++) {
            Slot slot = menu.slots.get(index);
            ItemStack takes = takes(gear, slot);
            if (!slot.hasItem() && !takes.isEmpty()) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, takes);
            }
        }
    }

    private void renderChrome(GuiGraphics graphics, ItemStack stack, List<GearMenu.Tab> tabs, int mouseX, int mouseY) {
        for (int index = 0; index < tabs.size(); index++) {
            Chrome.bayEar(graphics, leftPos, topPos, GearMenu.tab(index), menu.isOpen(tabs.get(index)), Accents.GEAR, over(mouseX, mouseY, GearMenu.tab(index)));
        }
        Chrome.window(graphics, leftPos, topPos, imageWidth, imageHeight, MachineLayout.HEADER_HEIGHT, Accents.GEAR);
        if (menu.panel() != null && menu.gear().getItem() instanceof Gear tool) {
            Chrome.upgradePanel(graphics, leftPos, topPos, menu.panel(), GearMenu.places(tool));
        }
        Chrome.glass(graphics, leftPos, topPos, MachineLayout.content(imageHeight), Accents.GEAR);
        Chrome.glass(graphics, leftPos, topPos, MachineLayout.playerGlass(imageHeight), WindowColours.EDGE);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                Chrome.slotFrame(graphics, leftPos + slot.x, topPos + slot.y);
            }
        }
        for (Slot slot : menu.slots.subList(menu.ownSlots(), menu.slots.size())) {
            if (menu.goesInNow(slot.getItem())) {
                Chrome.slotMark(graphics, leftPos + slot.x, topPos + slot.y, Accents.GEAR);
            }
        }
        if (!(stack.getItem() instanceof Gear gear)) {
            return;
        }
        if (gear.takesCrystal()) {
            Chrome.charge(graphics, leftPos, topPos, MachineLayout.ENERGY_FILL, charge, GearPower.energy(stack), GearPower.capacity(stack), false);
        }
        if (stack.getItem() instanceof TuningDrillItem) {
            for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
                Chrome.iconButton(graphics, leftPos, topPos, GearMenu.modeButton(mode), TuningDrillItem.mode(stack) == mode ? WindowColours.ON : WindowColours.OFF,
                        GearMenu.icon(mode), mouseX, mouseY);
            }
        }
        if (stack.getItem() instanceof ArcCutterItem) {
            for (ArcCutterItem.Cut cut : ArcCutterItem.Cut.values()) {
                Chrome.iconButton(graphics, leftPos, topPos, GearMenu.cutButton(cut), ArcCutterItem.cut(stack) == cut ? WindowColours.ON : WindowColours.OFF,
                        GearMenu.icon(cut), mouseX, mouseY);
            }
        }
        for (int place = 0; place < GearMenu.places(gear); place++) {
            GearModule module = GearMenu.switchedAt(stack, place);
            if (module != null) {
                Chrome.iconButton(graphics, leftPos, topPos, GearMenu.moduleButton(gear, place), GearModules.isSwitchedOn(stack, module) ? WindowColours.ON : WindowColours.OFF,
                        GearMenu.icon(module), mouseX, mouseY);
            }
        }
        for (GearMenu.Slider slider : GearMenu.Slider.values()) {
            if (slider.isThere(stack)) {
                Chrome.slider(graphics, leftPos, topPos, slider.box(), stepOf(stack, slider) / (double) slider.steps(),
                        GearModules.isOn(stack, slider.module()) ? Accents.GEAR : WindowColours.OFF,
                        holds == slider || holds == null && over(mouseX, mouseY, slider.box()));
            }
        }
        if (GearMenu.hasServo(stack)) {
            Chrome.iconButton(graphics, leftPos, topPos, GearMenu.stepButton(), GearModules.stepsUp(stack) ? WindowColours.ON : WindowColours.OFF,
                    GearMenu.stepIcon(), mouseX, mouseY);
            Chrome.iconButton(graphics, leftPos, topPos, GearMenu.viewButton(), GearModules.widensTheView(stack) ? WindowColours.ON : WindowColours.OFF,
                    GearMenu.viewIcon(), mouseX, mouseY);
        }
        if (stack.getItem() instanceof ArcSuitItem) {
            Chrome.box(graphics, leftPos, topPos, GearMenu.LOOK_BUTTON, Chrome.BUTTON_EDGE, WindowColours.KEY, mouseX, mouseY);
        }
        for (PadWindowText.Line line : menu.lines()) {
            Chrome.drawLine(graphics, font, leftPos, topPos, line);
        }
        MachineMenu.TextLine status = menu.statusLine();
        if (status != null) {
            Chrome.pill(graphics, font, leftPos, topPos, status, menu.uplink() == Uplink.State.CHARGING);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.drawTitle(graphics, font, 0, 0, WindowText.title(title));
        Chrome.inventoryLabel(graphics, font, playerInventoryTitle, imageHeight, menu.statusLine());
    }

    private boolean over(double mouseX, double mouseY, MachineLayout.Box box) {
        return Chrome.isOver(mouseX, mouseY, leftPos, topPos, box);
    }

    /** What an empty slot waits for, where that is one thing: a slot of a tool's takes any of its modules. */
    private static ItemStack takes(Gear gear, Slot slot) {
        if (slot.getContainerSlot() == GearPower.SLOT_CRYSTAL) {
            return ModItems.fluxCrystals().getFirst().toStack();
        }
        return gear.host().isTool() ? ItemStack.EMPTY : ModItems.gearModule(gear.modules().get(slot.getContainerSlot() - 1)).toStack();
    }

    /** Whether the window has the panel with a tool's modules off its left edge. */
    public boolean hasPanel() {
        return menu.panel() != null;
    }

    @Override
    protected boolean isOverOwn(double mouseX, double mouseY) {
        for (int index = 0; index < menu.tabs().size(); index++) {
            if (over(mouseX, mouseY, GearMenu.tab(index))) {
                return true;
            }
        }
        MachineLayout.Box panel = menu.panel();
        return panel != null && over(mouseX, mouseY, panel.grow(1));
    }

    private List<Component> tooltipAt(int mouseX, int mouseY) {
        ItemStack stack = menu.gear();
        if (!(stack.getItem() instanceof Gear gear) || holds != null) {
            return List.of();
        }
        Slot own = hoveredSlot != null && menu.slots.indexOf(hoveredSlot) < menu.ownSlots() ? hoveredSlot : null;
        if (!menu.getCarried().isEmpty()) {
            // A module that does not go in there says why.
            Component why = own != null && own.getContainerSlot() != GearPower.SLOT_CRYSTAL && menu.getCarried().getItem() instanceof GearModuleItem carried
                    ? GearModules.whyNotInto(stack, carried.module(), own.getContainerSlot()) : null;
            return why == null ? List.of() : List.of(why);
        }
        if (gear.takesCrystal() && over(mouseX, mouseY, MachineLayout.ENERGY_FILL)) {
            return grey(menu.chargeTip());
        }
        List<GearMenu.Tab> tabs = menu.tabs();
        for (int index = 0; index < tabs.size(); index++) {
            if (over(mouseX, mouseY, GearMenu.tab(index))) {
                return List.of(tabs.get(index).stack().getHoverName());
            }
        }
        if (stack.getItem() instanceof TuningDrillItem) {
            for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
                if (over(mouseX, mouseY, GearMenu.modeButton(mode))) {
                    return two(mode.label(stack), "gui.actualgenerators.gear.mode." + mode.id() + ".tip");
                }
            }
        }
        if (stack.getItem() instanceof ArcCutterItem) {
            for (ArcCutterItem.Cut cut : ArcCutterItem.Cut.values()) {
                if (over(mouseX, mouseY, GearMenu.cutButton(cut))) {
                    return two(cut.label(), "gui.actualgenerators.gear.cut." + cut.id() + ".tip");
                }
            }
        }
        for (int place = 0; place < GearMenu.places(gear); place++) {
            GearModule module = GearMenu.switchedAt(stack, place);
            if (module != null && over(mouseX, mouseY, GearMenu.moduleButton(gear, place))) {
                boolean on = GearModules.isSwitchedOn(stack, module);
                return two(Component.translatable("gui.actualgenerators.gear.module." + (on ? "on" : "off"),
                        GearPower.in(stack, 1 + place).getHoverName()).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED),
                        "gui.actualgenerators.coupler.toggle");
            }
        }
        GearMenu.Slider slider = sliderAt(stack, mouseX, mouseY);
        if (slider != null) {
            return grey(slider.tip(stack));
        }
        if (GearMenu.hasServo(stack) && over(mouseX, mouseY, GearMenu.stepButton())) {
            return grey(GearMenu.stepTip(stack));
        }
        if (GearMenu.hasServo(stack) && over(mouseX, mouseY, GearMenu.viewButton())) {
            return grey(GearMenu.viewTip(stack));
        }
        if (stack.getItem() instanceof ArcSuitItem && over(mouseX, mouseY, GearMenu.LOOK_BUTTON)) {
            return Chrome.cycleTooltip(GearMenu.look(stack), List.of(SuitLook.values()), SuitLook.of(stack), SuitLook::label);
        }
        if (hasPanel() && over(mouseX, mouseY, MachineLayout.STATUS)) {
            return grey(GearMenu.statusTip(menu.uplink()));
        }
        for (PadWindowText.Line line : menu.lines()) {
            if (over(mouseX, mouseY, line.box())) {
                return grey(menu.tipOf(line.box()));
            }
        }
        if (own != null && gear.host().isTool() && own.getContainerSlot() != GearPower.SLOT_CRYSTAL) {
            return grey(GearMenu.slotTip(stack, own.getContainerSlot()));
        }
        if (own != null && !own.hasItem()) {
            boolean crystal = own.getContainerSlot() == GearPower.SLOT_CRYSTAL;
            return two(crystal ? Component.translatable("gui.actualgenerators.gear.crystal") : takes(gear, own).getHoverName(),
                    "gui.actualgenerators.gear." + (crystal ? "crystal.tip" : "module.slot"));
        }
        return List.of();
    }

    /** What goes into the free slot of the panel under the pointer, or the word beside it. */
    private @Nullable PictureRows picturesAt(int mouseX, int mouseY) {
        for (int index = 0; index < menu.ownSlots() && hasPanel() && menu.getCarried().isEmpty() && holds == null; index++) {
            int slot = menu.slots.get(index).getContainerSlot();
            if (slot != GearPower.SLOT_CRYSTAL && (menu.slots.get(index) == hoveredSlot || over(mouseX, mouseY, GearMenu.freeLine(slot - 1)))) {
                return GearMenu.slotPictures(menu.gear(), slot);
            }
        }
        return null;
    }

    private static List<Component> two(Component fact, String hint) {
        return grey(List.of(fact, Component.translatable(hint)));
    }

    /** The first line as it is, what follows in grey. */
    private static List<Component> grey(List<Component> lines) {
        List<Component> tip = new ArrayList<>(lines);
        for (int index = 1; index < tip.size(); index++) {
            tip.set(index, tip.get(index).copy().withStyle(ChatFormatting.GRAY));
        }
        return tip;
    }

    // ---- what the mouse does

    /** Where a knob stands: under the pointer that holds it, else where the piece says. */
    private int stepOf(ItemStack stack, GearMenu.Slider slider) {
        return holds == slider ? held : slider.step(stack);
    }

    private void set(GearMenu.Slider slider, int step) {
        int to = Math.clamp(step, 0, slider.steps());
        if (minecraft != null && to != stepOf(menu.gear(), slider)) {
            Chrome.press(minecraft, menu.containerId, slider.button(to));
        }
    }

    /** The knob goes where the pointer is, and is held. */
    private void hold(GearMenu.Slider slider, double mouseX) {
        int step = MachineLayout.sliderStep(slider.box(), mouseX - leftPos, slider.steps());
        set(slider, step);
        holds = slider;
        held = step;
    }

    /** The slider under the pointer, or null. */
    private GearMenu.@Nullable Slider sliderAt(ItemStack stack, double mouseX, double mouseY) {
        for (GearMenu.Slider slider : GearMenu.Slider.values()) {
            if (slider.isThere(stack) && over(mouseX, mouseY, slider.box())) {
                return slider;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        ItemStack stack = menu.gear();
        if ((button == 0 || button == 1) && minecraft != null && stack.getItem() instanceof ArcSuitItem && over(mouseX, mouseY, GearMenu.LOOK_BUTTON)) {
            Chrome.press(minecraft, menu.containerId, button == 1 ? GearMenu.BUTTON_LOOK_BACK : GearMenu.BUTTON_LOOK);
            return true;
        }
        if (button == 0 && minecraft != null && stack.getItem() instanceof Gear gear) {
            int pressed = buttonAt(stack, gear, mouseX, mouseY);
            if (pressed >= 0) {
                Chrome.press(minecraft, menu.containerId, pressed);
                return true;
            }
            GearMenu.Slider slider = sliderAt(stack, mouseX, mouseY);
            if (slider != null) {
                hold(slider, mouseX);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** The button of the menu's under the pointer, or -1. */
    private int buttonAt(ItemStack stack, Gear gear, double mouseX, double mouseY) {
        List<GearMenu.Tab> tabs = menu.tabs();
        for (int index = 0; index < tabs.size(); index++) {
            if (!menu.isOpen(tabs.get(index)) && over(mouseX, mouseY, GearMenu.tab(index))) {
                return tabs.get(index).button();
            }
        }
        if (stack.getItem() instanceof TuningDrillItem) {
            for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
                if (over(mouseX, mouseY, GearMenu.modeButton(mode))) {
                    return GearMenu.BUTTON_MODE + mode.ordinal();
                }
            }
        }
        if (stack.getItem() instanceof ArcCutterItem) {
            for (ArcCutterItem.Cut cut : ArcCutterItem.Cut.values()) {
                if (over(mouseX, mouseY, GearMenu.cutButton(cut))) {
                    return GearMenu.BUTTON_CUT + cut.ordinal();
                }
            }
        }
        for (int place = 0; place < GearMenu.places(gear); place++) {
            if (GearMenu.switchedAt(stack, place) != null && over(mouseX, mouseY, GearMenu.moduleButton(gear, place))) {
                return GearMenu.BUTTON_MODULE + place;
            }
        }
        if (GearMenu.hasServo(stack) && over(mouseX, mouseY, GearMenu.stepButton())) {
            return GearMenu.BUTTON_STEP;
        }
        if (GearMenu.hasServo(stack) && over(mouseX, mouseY, GearMenu.viewButton())) {
            return GearMenu.BUTTON_VIEW;
        }
        return -1;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (holds != null) {
            hold(holds, mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (holds != null && button == 0) {
            holds = null;
            held = -1;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        ItemStack stack = menu.gear();
        GearMenu.Slider slider = sliderAt(stack, mouseX, mouseY);
        if (scrollY != 0 && holds == null && slider != null) {
            set(slider, stepOf(stack, slider) + (scrollY > 0 ? 1 : -1));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** The key that opened the window closes it, as the inventory's does. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ModKeys.GEAR.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
