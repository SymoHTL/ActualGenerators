package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity.SeedMode;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/**
 * Three lines for the array: how much coil sees the sky, how high it stands and what that is
 * worth, and what the array is making. The gauge beside them is the three of those together, the
 * tank is the water the seeding spends, and the bottom row holds the seeding button, its mode and
 * what the weather is worth right now — or, before the array stands, the preview row.
 */
public class TeslaArrayScreen extends MultiblockScreen<TeslaArrayMenu> {
    public TeslaArrayScreen(TeslaArrayMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics, int mouseX, int mouseY) {
        renderGauge(graphics, menu.efficiencyPermille() / 1000.0, WindowColours.FIELD_LOW, WindowColours.FIELD_HIGH);
    }

    @Override
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
        // A button only while a press seeds, since a button is shown only when it can be pressed;
        // the rest of the time the bolt alone, a mark whose tooltip says what the array waits for.
        Icons.Icon bolt = menu.icon(TeslaArrayMenu.SEED_BUTTON);
        if (menu.canSeed()) {
            Chrome.iconButton(graphics, leftPos, topPos, TeslaArrayMenu.SEED_BUTTON, menu.accent(), bolt, mouseX, mouseY);
        } else if (bolt != null) {
            MachineLayout.Box at = bolt.in(TeslaArrayMenu.SEED_BUTTON);
            Chrome.glyph(graphics, bolt, leftPos + at.x(), topPos + at.y(), WindowColours.INK_UNLIT);
        }

        SeedMode mode = menu.seedMode();
        Chrome.iconButton(graphics, leftPos, topPos, TeslaArrayMenu.SEED_MODE_BUTTON, modeColour(mode),
                menu.icon(TeslaArrayMenu.SEED_MODE_BUTTON), mouseX, mouseY);

        Chrome.drawLine(graphics, font, leftPos, topPos, TeslaArrayMenu.weatherLine(menu.weatherPermille()));
    }

    private static int modeColour(SeedMode mode) {
        return switch (mode) {
            case OFF -> Chrome.DARK;
            case WHEN_READY -> Chrome.ON;
            case WITH_SIGNAL -> Chrome.REDSTONE_RED;
        };
    }

    private static int percentOf(int permille) {
        return (permille + 5) / 10;
    }

    @Override
    protected List<Component> gaugeTooltip() {
        return List.of(
                Component.translatable("gui.actualgenerators.tesla.field", Numbers.grouped(percentOf(menu.efficiencyPermille()))),
                Component.translatable("gui.actualgenerators.tesla.field.hint").withStyle(ChatFormatting.GRAY));
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, TeslaArrayMenu.SEED_BUTTON)) {
            Chrome.tooltip(graphics, font, menu.canSeed()
                            ? List.of(seedState(), Component.translatable("gui.actualgenerators.tesla.seed.hint").withStyle(ChatFormatting.GRAY))
                            : List.of(seedState()),
                    mouseX, mouseY);
            return true;
        } else if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, TeslaArrayMenu.SEED_MODE_BUTTON)) {
            Chrome.tooltip(graphics, font, Chrome.cycleTooltip(
                            Component.translatable("gui.actualgenerators.tesla.seed.mode", seedModeName(menu.seedMode())),
                            List.of(SeedMode.values()), menu.seedMode(), TeslaArrayScreen::seedModeName),
                    mouseX, mouseY);
            return true;
        } else if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, TeslaArrayMenu.WEATHER_LABEL)) {
            Chrome.tooltip(graphics, font, List.of(
                    Component.translatable("gui.actualgenerators.tesla.weather",
                            TeslaArrayMenu.weatherFactor(menu.weatherPermille())),
                    Component.translatable("gui.actualgenerators.tesla.weather.hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
        return false;
    }

    /** What the seeding button would do, or the reason it would not. */
    private Component seedState() {
        int storm = menu.stormLeft();
        if (storm > 0) {
            return Component.translatable("gui.actualgenerators.tesla.seed.storm", formatTicks(storm));
        }
        if (menu.size() < menu.seedSize()) {
            return Component.translatable("gui.actualgenerators.tesla.seed.small", Numbers.grouped(menu.seedSize()));
        }
        int cooldown = menu.seedCooldown();
        if (cooldown > 0) {
            return Component.translatable("gui.actualgenerators.tesla.seed.cooldown", formatTicks(cooldown));
        }
        if (menu.water() < menu.seedWater()) {
            return Component.translatable("gui.actualgenerators.tesla.seed.water",
                    formatNumber(menu.water()), formatNumber(menu.seedWater()));
        }
        if (!menu.canSeed()) {
            return Component.translatable("gui.actualgenerators.tesla.seed.energy", formatNumber(menu.seedEnergy()));
        }
        return Component.translatable("gui.actualgenerators.tesla.seed.ready");
    }

    /** Ticks as minutes and seconds, the way a cooldown is read. */
    private static String formatTicks(int ticks) {
        int seconds = ticks / 20;
        return String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private static Component seedModeName(SeedMode mode) {
        return Component.translatable("gui.actualgenerators.tesla.seed.mode." + mode.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    protected boolean clickFormed(double mouseX, double mouseY, int button) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, TeslaArrayMenu.SEED_BUTTON)) {
            if (menu.canSeed()) {
                pressButton(TeslaArrayMenu.BUTTON_SEED);
            }
            return true;
        } else if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, TeslaArrayMenu.SEED_MODE_BUTTON)) {
            pressButton(button == 1 ? TeslaArrayMenu.BUTTON_SEED_MODE_BACK : TeslaArrayMenu.BUTTON_SEED_MODE);
            return true;
        }
        return false;
    }
}
