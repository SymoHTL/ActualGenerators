package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity.SeedMode;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/**
 * Three lines for the array: how much coil sees the sky, how high it stands and what that is
 * worth, and what the array is making. The gauge beside them is the three of those together, the
 * tank is the water the seeding spends, and the bottom row holds the seeding button, its mode and
 * what the weather is worth right now — or, before the array stands, the preview row.
 */
public class TeslaArrayScreen extends MultiblockScreen<TeslaArrayMenu> {
    private static final int FIELD_SPRITE_U = 192;
    private static final int FIELD_SPRITE_V = 80;

    public TeslaArrayScreen(TeslaArrayMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics) {
        renderGauge(graphics, menu.efficiencyPermille() / 1000.0, FIELD_SPRITE_U, FIELD_SPRITE_V);
    }

    @Override
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
        // A button only while a press seeds (Symo, 2026-12-17: "we should only show buttons when
        // they can be pressed"); the rest of the time the bolt alone, a mark whose tooltip says
        // what the array waits for.
        if (menu.canSeed()) {
            Chrome.box(graphics, leftPos, topPos, TeslaArrayMenu.SEED_BUTTON, Chrome.BUTTON_EDGE, Chrome.ACCENT, mouseX, mouseY);
        }
        Chrome.icon(graphics, leftPos, topPos, TeslaArrayMenu.SEED_BUTTON, menu.icon(TeslaArrayMenu.SEED_BUTTON),
                menu.canSeed() ? Chrome.INK_DARK : 0xFF707070);

        SeedMode mode = menu.seedMode();
        Chrome.box(graphics, leftPos, topPos, TeslaArrayMenu.SEED_MODE_BUTTON, Chrome.BUTTON_EDGE,
                modeColour(mode), mouseX, mouseY);
        Chrome.icon(graphics, leftPos, topPos, TeslaArrayMenu.SEED_MODE_BUTTON,
                menu.icon(TeslaArrayMenu.SEED_MODE_BUTTON), mode == SeedMode.OFF ? Chrome.INK_LIGHT : Chrome.INK_DARK);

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
    protected List<FormattedCharSequence> gaugeTooltip() {
        return Chrome.lines(
                Component.translatable("gui.actualgenerators.tesla.field", Numbers.grouped(percentOf(menu.efficiencyPermille()))),
                Component.translatable("gui.actualgenerators.tesla.field.hint").withStyle(ChatFormatting.GRAY));
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, TeslaArrayMenu.SEED_BUTTON)) {
            graphics.renderTooltip(font, menu.canSeed()
                            ? Chrome.lines(seedState(), Component.translatable("gui.actualgenerators.tesla.seed.hint").withStyle(ChatFormatting.GRAY))
                            : Chrome.lines(seedState()),
                    mouseX, mouseY);
            return true;
        } else if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, TeslaArrayMenu.SEED_MODE_BUTTON)) {
            graphics.renderComponentTooltip(font, Chrome.cycleTooltip(
                            Component.translatable("gui.actualgenerators.tesla.seed.mode", seedModeName(menu.seedMode())),
                            List.of(SeedMode.values()), menu.seedMode(), TeslaArrayScreen::seedModeName),
                    mouseX, mouseY);
            return true;
        } else if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, TeslaArrayMenu.WEATHER_LABEL)) {
            graphics.renderTooltip(font, Chrome.lines(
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
