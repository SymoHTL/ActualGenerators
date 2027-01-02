package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.BoxLeft;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.VoidAddOnMenu;
import dev.symo.actualgenerators.menu.WhatFits;
import dev.symo.actualgenerators.network.SetKeepPayload;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.OptionalLong;

/** When a Void Add-on destroys what comes in: two rows, one lit, the number of the second typed in its place. */
public class VoidAddOnScreen extends AddOnScreen<VoidAddOnMenu> {
    private @Nullable TextBox editor;
    private String openedWith = "";
    private boolean refused;

    public VoidAddOnScreen(VoidAddOnMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /** What is typed survives another size of the screen. */
    @Override
    protected void init() {
        String typed = editor == null ? null : editor.getValue();
        editor = null;
        super.init();
        if (typed != null) {
            openEditor();
            editor.setValue(typed);
        }
    }

    @Override
    protected void renderGrounds(GuiGraphics graphics, int mouseX, int mouseY) {
        boolean overNumber = over(mouseX, mouseY, VoidAddOnMenu.NUMBER);
        Chrome.choice(graphics, leftPos, topPos, VoidAddOnMenu.WHEN_FULL, !menu.isAbove(), mouseX, mouseY);
        Chrome.choice(graphics, leftPos, topPos, VoidAddOnMenu.ABOVE, menu.isAbove(), overNumber ? -1 : mouseX, overNumber ? -1 : mouseY);
        Chrome.value(graphics, leftPos, topPos, VoidAddOnMenu.NUMBER, overNumber && editor == null);
        Chrome.slotFrame(graphics, leftPos + VoidAddOnMenu.FILTER_SLOT.x() + 1, topPos + VoidAddOnMenu.FILTER_SLOT.y() + 1);
    }

    @Override
    protected boolean isShown(PadWindowText.Line line) {
        return editor == null || !line.box().equals(menu.numberLine().box());
    }

    @Override
    protected void renderPictures(GuiGraphics graphics, int mouseX, int mouseY) {
        for (Slot slot : menu.slots) {
            if (slot instanceof MachineMenu.FilterSlot && !slot.hasItem()) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, ModItems.FILTER.toStack());
            }
        }
    }

    @Override
    protected boolean renderOwnTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (refused && editor != null) {
            Chrome.sayWhatFits(graphics, font, editor, WhatFits.NUMBER);
            return true;
        }
        String says = null;
        if (hoveredSlot instanceof MachineMenu.FilterSlot && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            Chrome.tooltip(graphics, font, List.of(Component.translatable("gui.actualgenerators.hatch.filter.slot"),
                    Component.translatable("gui.actualgenerators.void_add_on.filter.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return true;
        } else if (over(mouseX, mouseY, VoidAddOnMenu.NUMBER)) {
            says = "number";
        } else if (over(mouseX, mouseY, VoidAddOnMenu.WHEN_FULL)) {
            says = "full";
        } else if (over(mouseX, mouseY, VoidAddOnMenu.ABOVE)) {
            says = "above";
        }
        if (says == null || editor != null) {
            return false;
        }
        Chrome.tooltip(graphics, font, List.of(Component.translatable("gui.actualgenerators.void_add_on." + says + ".tip"),
                Component.translatable("gui.actualgenerators.void_add_on." + says + ".hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        return true;
    }

    // ------------------------------------------------------------------ the number

    private void openEditor() {
        closeEditor();
        MachineLayout.Box ground = VoidAddOnMenu.NUMBER;
        editor = new TextBox(font, leftPos + ground.x() + 3, topPos + ground.y() + 2, ground.width() - 6, 9,
                Component.translatable("gui.actualgenerators.void_add_on.above"), null);
        editor.setMaxLength(32);
        editor.setValue(Numbers.unmarked(menu.keep()));
        // Everything selected, so typing replaces the old number; the colour comes back on a change.
        editor.setCursorPosition(editor.getValue().length());
        editor.setHighlightPos(0);
        editor.setResponder(text -> {
            editor.setTextColor(Chrome.TYPED);
            refused = false;
        });
        openedWith = editor.getValue();
        addRenderableWidget(editor);
        setFocused(editor);
    }

    private void closeEditor() {
        if (editor != null) {
            removeWidget(editor);
            editor = null;
        }
        refused = false;
    }

    private void leaveEditor(BoxLeft how) {
        if (editor == null) {
            return;
        }
        OptionalLong value = menu.typed(editor.getValue());
        if ((how == BoxLeft.ENTER || !editor.getValue().equals(openedWith)) && how.takes(value.isPresent())) {
            PacketDistributor.sendToServer(new SetKeepPayload(menu.containerId, value.getAsLong()));
        }
        if (how.shuts(value.isPresent())) {
            closeEditor();
        } else {
            editor.setTextColor(Chrome.TYPED_BAD);
            refused = true;
        }
    }

    @Override
    protected boolean closeInner() {
        if (editor == null) {
            return false;
        }
        leaveEditor(BoxLeft.ESCAPE);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (editor != null && key != GLFW.GLFW_KEY_ESCAPE) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                leaveEditor(BoxLeft.ENTER);
            } else {
                // Every other key is the editor's, the inventory key included.
                editor.keyPressed(key, scanCode, modifiers);
            }
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        return editor != null ? editor.charTyped(character, modifiers) : super.charTyped(character, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean overNumber = over(mouseX, mouseY, VoidAddOnMenu.NUMBER);
        if (editor != null) {
            if (overNumber) {
                return editor.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
            }
            leaveEditor(BoxLeft.CLICK);
        } else if (overNumber && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            openEditor();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (over(mouseX, mouseY, VoidAddOnMenu.WHEN_FULL)) {
                press(VoidAddOnMenu.BUTTON_WHEN_FULL);
                return true;
            }
            if (over(mouseX, mouseY, VoidAddOnMenu.ABOVE)) {
                press(VoidAddOnMenu.BUTTON_ABOVE);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
