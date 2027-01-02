package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.menu.Glide;
import dev.symo.actualgenerators.menu.JustSet;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.ParticleColliderMenu;
import dev.symo.actualgenerators.menu.WindowColours;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** A plant's window with the particle's speed on a gauge, in the box the others have their progress in. */
public class ParticleColliderScreen extends MultiblockScreen<ParticleColliderMenu> {
    private static final String SPEED = "speed";

    private final Glide speed = Glide.ofLevel();
    private final JustSet<String> justSet = new JustSet<>();
    /** The step the knob is held at, or -1. */
    private int held = -1;

    public ParticleColliderScreen(ParticleColliderMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /**
     * In the ring's colour while the particle speeds up or slows down, green from its insertion to the collision. The mark
     * is where it is let in, a line through the whole box in the colour of a name.
     */
    @Override
    protected void renderProgress(GuiGraphics graphics, MachineLayout.Box box) {
        BeamSpeed particle = menu.particle();
        int x = leftPos + box.x() + 1;
        int y = topPos + box.y() + 1;
        int width = box.width() - 2;
        int height = box.height() - 2;
        Paint.bar(graphics, x, y + 2, width, height - 4, speed.at(particle.share(), Util.getMillis()), particle.collides() ? WindowColours.GOOD : menu.accent());
        if (particle.insertion() > 0) {
            int at = x + (int) (width * BeamSpeed.shareOf(particle.insertion()));
            Paint.fill(graphics, at - 1, y - 1, 3, height + 2, WindowColours.OUTLINE);
            Paint.fill(graphics, at, y - 1, 1, height + 2, WindowColours.TEXT_NAME);
        }
    }

    @Override
    protected List<Component> progressTooltip() {
        List<Component> lines = new ArrayList<>(menu.gaugeLines());
        addRecipesHint(lines);
        return lines;
    }

    // ---- the slider

    /** Where the knob stands: under the pointer that holds it, else where it was put just now, else where the ring says. */
    private int step() {
        return held >= 0 ? held : menu.canSet() ? justSet.stepOf(SPEED, menu.step(), Util.getMillis()) : menu.step();
    }

    private void set(int step) {
        int to = Math.clamp(step, 0, menu.lastStep());
        if (minecraft != null && to != step()) {
            justSet.set(SPEED, to, Util.getMillis());
            Chrome.press(minecraft, menu.containerId, ParticleColliderMenu.speedButton(to));
        }
    }

    private void hold(double mouseX) {
        int step = MachineLayout.sliderStep(ParticleColliderMenu.SPEED_SLIDER, mouseX - leftPos, menu.lastStep());
        set(step);
        held = step;
    }

    private boolean overSlider(double mouseX, double mouseY) {
        return Chrome.isOver(mouseX, mouseY, leftPos, topPos, ParticleColliderMenu.SPEED_SLIDER);
    }

    @Override
    protected void renderChrome(GuiGraphics graphics, int mouseX, int mouseY) {
        menu.holds(step());
        super.renderChrome(graphics, mouseX, mouseY);
    }

    /** Lit as far as it is turned up; what a Collision Timer sets has no knob, for no hand moves it. */
    @Override
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
        double share = step() / (double) menu.lastStep();
        if (menu.canSet()) {
            Chrome.slider(graphics, leftPos, topPos, ParticleColliderMenu.SPEED_SLIDER, share, menu.accent(),
                    held >= 0 || !isCovered() && overSlider(mouseX, mouseY));
        } else {
            Chrome.fixedSlider(graphics, leftPos, topPos, ParticleColliderMenu.SPEED_SLIDER, share, menu.accent());
        }
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (held >= 0 || !Chrome.isOver(mouseX, mouseY, leftPos, topPos, ParticleColliderMenu.SPEED_PLACE)) {
            return held >= 0;
        }
        Chrome.tooltip(graphics, font, menu.sliderLines(), mouseX, mouseY);
        return true;
    }

    @Override
    protected boolean clickFormed(double mouseX, double mouseY, int button) {
        if (button == 0 && menu.canSet() && overSlider(mouseX, mouseY)) {
            hold(mouseX);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (held >= 0 && menu.canSet()) {
            hold(mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (held >= 0 && button == 0) {
            held = -1;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    protected boolean scrolled(double mouseX, double mouseY, double by) {
        if (by != 0 && held < 0 && menu.canSet() && !isCovered() && overSlider(mouseX, mouseY)) {
            set(step() + (by > 0 ? 1 : -1));
            return true;
        }
        return super.scrolled(mouseX, mouseY, by);
    }
}
