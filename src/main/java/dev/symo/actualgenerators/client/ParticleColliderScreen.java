package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.menu.Glide;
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
    private final Glide speed = Glide.ofLevel();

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
            int at = x + width * particle.insertion() / BeamSpeed.LIGHT;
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
}
