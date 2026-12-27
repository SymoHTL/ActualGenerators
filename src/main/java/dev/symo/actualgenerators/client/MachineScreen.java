package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.RedstoneMode;
import org.jetbrains.annotations.Nullable;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.MachineTuning;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.WindowText;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * The screen every machine shares: energy, the overclock ramp, upgrade slots, the redstone mode
 * button, and the per-face configuration panel.
 *
 * <p>Configuration edits go back to the server as menu button presses, so the server revalidates
 * every change rather than trusting the client.
 *
 * <p>Used as it is by a machine whose window is its menu's boxes and lines and nothing more.
 */
public class MachineScreen<M extends MachineMenu<?>> extends AbstractContainerScreen<M> {
    protected static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "textures/gui/machine.png");

    // Positions come from MachineLayout so a server-side test can check them for clashes; only
    // the sprite coordinates, which are art rather than layout, live here.
    private static final int ENERGY_X = MachineLayout.ENERGY_FILL.x();
    private static final int ENERGY_Y = MachineLayout.ENERGY_FILL.y();
    private static final int ENERGY_WIDTH = MachineLayout.ENERGY_FILL.width();
    private static final int ENERGY_HEIGHT = MachineLayout.ENERGY_FILL.height();
    /** The window sheet's ground colour, for painting over a baked-in piece a window does not use. */
    private static final int GUI_BACKGROUND = 0xFFC6C6C6;
    /** The rows of the sheet's window above everything baked into it, and those with the player's slots. */
    private static final int WINDOW_TOP = 12;
    private static final int WINDOW_BOTTOM = 86;

    private static final int OVERCLOCK_X = MachineLayout.OVERCLOCK_FILL.x();
    private static final int OVERCLOCK_Y = MachineLayout.OVERCLOCK_FILL.y();
    private static final int OVERCLOCK_WIDTH = MachineLayout.OVERCLOCK_FILL.width();
    private static final int OVERCLOCK_HEIGHT = MachineLayout.OVERCLOCK_FILL.height();
    private static final int OVERCLOCK_SPRITE_U = 176;
    private static final int OVERCLOCK_SPRITE_V = 180;
    private static final int OVERCLOCK_FRAME_U = 176;
    private static final int OVERCLOCK_FRAME_V = 198;

    private static final int REDSTONE_BUTTON_X = MachineLayout.REDSTONE_BUTTON.x();
    private static final int REDSTONE_BUTTON_Y = MachineLayout.REDSTONE_BUTTON.y();
    private static final int CONFIG_BUTTON_X = MachineLayout.CONFIG_BUTTON.x();
    private static final int CONFIG_BUTTON_Y = MachineLayout.CONFIG_BUTTON.y();
    private static final int BUTTON_SIZE = MachineLayout.REDSTONE_BUTTON.width();

    // Slots, arrows and gauges are drawn rather than baked into the window: what a machine
    // shows varies per machine, and one window that stays the same is easier to keep right.
    protected static final int SLOT_SPRITE_U = 176;
    protected static final int SLOT_SPRITE_V = 154;
    protected static final int SLOT_SPRITE_SIZE = 18;
    /** Four 16x16 hints in {@link dev.symo.actualgenerators.machine.UpgradeType} order. */
    private static final int GHOST_SPRITE_U = 176;
    private static final int GHOST_SPRITE_V = 136;
    private static final int GHOST_SIZE = 16;
    /** The tier slot's hint, on the sheet after the four upgrade hints. */
    private static final int TIER_GHOST_U = 240;

    protected static final int READOUT_COLOUR = 0x404040;

    /** The frame round a gauge or a tank, one pixel larger than the fill all round. */
    protected static final int GAUGE_FRAME_U = 208;
    protected static final int GAUGE_FRAME_V = 16;
    protected static final int GAUGE_FRAME_WIDTH = 18;
    protected static final int GAUGE_FRAME_HEIGHT = 55;

    // The plain-text lines down the left of a window with no item slots to fill it.
    protected static final int TEXT_X = MachineLayout.TEXT_X;
    protected static final int FIRST_LINE_Y = MachineLayout.LINE_Y[0];
    protected static final int SECOND_LINE_Y = MachineLayout.LINE_Y[1];
    protected static final int THIRD_LINE_Y = MachineLayout.LINE_Y[2];

    /** Lines shortened this frame, and what they say in full: the tooltip is where the rest went. */
    private final List<ShortenedLine> shortened = new ArrayList<>();

    private record ShortenedLine(MachineLayout.Box box, Component full) {
    }

    protected static final int ARROW_X = MachineLayout.PROGRESS_ARROW.x();
    protected static final int ARROW_Y = MachineLayout.PROGRESS_ARROW.y();
    protected static final int ARROW_WIDTH = MachineLayout.PROGRESS_ARROW.width();
    protected static final int ARROW_HEIGHT = MachineLayout.PROGRESS_ARROW.height();

    // Side configuration panel, drawn beside the window where the menu's sidePanel() says.
    private static final int PANEL_WIDTH = MachineLayout.SIDE_PANEL.width();
    // Tabs, three rows of faces, then the two auto-transfer toggles: 20 down to the cross,
    // 3 * FACE_SIZE for it, 2 to breathe, 16 for the toggles, 2 to spare.
    private static final int PANEL_HEIGHT = MachineLayout.SIDE_PANEL.height();
    /**
     * Where the overlay is drawn: above the items in the slots (vanilla raises them to 150 and
     * their counts to 200) and above every shadowed string (a shadow puts its text 0.03 above
     * the fill it sits on, which is how the ramp's percentage showed through the resize popover),
     * below the tooltips at 400.
     */
    private static final float OVERLAY_Z = 300.0F;
    private static final int FACE_SIZE = WindowText.FACE;

    /** How often the blocks round the machine are looked at again while the side panel is out, in ticks. */
    private static final int NEIGHBOUR_TICKS = 10;

    private boolean sideConfigOpen;
    /** What stands at each face, by {@link RelativeSide#ordinal()}; read a few times a second, never a frame. */
    private final ItemStack[] neighbours = new ItemStack[RelativeSide.values().length];
    private int neighbourTicks;
    private TransferKind selectedKind = TransferKind.ITEM;
    /**
     * Whether the upgrade panel was out in the last machine window: a player who works with it
     * open gets it open in the next one, until the game is closed. Shut at first.
     */
    private static boolean upgradesRemembered;
    /** The upgrade tab's picture: up, twice. */
    private static final String[] UPGRADE_GLYPH = {
            "...#...",
            "..###..",
            ".#####.",
            "...#...",
            "..###..",
            ".#####.",
            "......."};

    /** The kind whose faces the panel shows: the first the machine moves, until a tab is picked. */
    private TransferKind selectedKind() {
        if (!menu.supportsKind(selectedKind)) {
            List<TransferKind> kinds = menu.sideKinds();
            selectedKind = kinds.isEmpty() ? TransferKind.ENERGY : kinds.get(0);
        }
        return selectedKind;
    }

    public MachineScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        sideConfigOpen = menu.sidePanelOpenAtStart();
        java.util.Arrays.fill(neighbours, ItemStack.EMPTY);
        menu.setUpgradesOpen(upgradesRemembered);
        this.imageWidth = MachineLayout.WIDTH;
        this.imageHeight = menu.windowHeight();
    }

    /**
     * The sheet this screen draws from. Sprites sit at the same coordinates on every sheet, so a
     * machine only needs its own when the window itself differs — a generator with no item slots
     * should not show empty ones.
     */
    protected ResourceLocation texture() {
        return TEXTURE;
    }

    /**
     * The layers, fixed: the background and chrome ({@link #renderBg}), the slots and labels
     * (vanilla), the side panel, the overlay ({@link #renderOverlay}, raised to {@link #OVERLAY_Z}
     * so nothing drawn before it can poke through), and the tooltips last. Final so that no
     * window can draw after the overlay: the fix for a thing showing through a popover is this
     * order, never a special case in the window that had it.
     */
    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (sideConfigOpen) {
            renderSideConfigPanel(graphics, mouseX, mouseY);
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, OVERLAY_Z);
        renderOverlay(graphics, mouseX, mouseY);
        graphics.pose().popPose();
        // Ours first: an upgrade slot's tooltip replaces the plain item one rather than
        // stacking a second box on top of it.
        if (!renderCustomTooltips(graphics, mouseX, mouseY)) {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    /**
     * Drawn over everything in the window, slots and their items included, before the tooltips:
     * a popover's place. Already raised above them; draw at the window's own coordinates.
     */
    protected void renderOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        renderWindow(graphics);
        if (!menu.hasEnergyBar()) {
            // The meter's frame is baked into the sheet; a machine with no energy paints over it.
            graphics.fill(leftPos + ENERGY_X - 1, topPos + ENERGY_Y - 1,
                    leftPos + ENERGY_X + ENERGY_WIDTH + 1, topPos + ENERGY_Y + ENERGY_HEIGHT + 1, GUI_BACKGROUND);
        }
        if (menu.hasUpgradeTab()) {
            renderUpgradeTab(graphics, mouseX, mouseY);
        }
        if (menu.hasStatistics()) {
            Chrome.bayTab(graphics, leftPos, topPos, MachineLayout.STATISTICS_TAB, StatisticsScreen.TAB_GLYPH, 0, overStatistics(mouseX, mouseY));
        }
        if (isUpgradePanelOpen()) {
            // Before the slot frames: its slots are drawn like every other.
            renderUpgradePanel(graphics);
        }

        renderSlotFrames(graphics);
        renderEnergyBar(graphics);
        if (menu.hasTank()) {
            renderTank(graphics);
        }
        if (menu.hasRamp()) {
            renderOverclockBar(graphics);
        }
        if (menu.hasProgressArrow()) {
            renderProgressArrow(graphics, menu.progress());
        }
        renderReadoutLines(graphics);
        if (isUpgradePanelOpen()) {
            renderUpgradeRows(graphics);
        }
        renderMachineExtras(graphics);

        // Each button in its colour, wearing the picture the menu names for it as it is set.
        if (menu.hasRedstoneButton()) {
            Chrome.iconButton(graphics, leftPos, topPos, MachineLayout.REDSTONE_BUTTON, redstoneColour(),
                    menu.icon(MachineLayout.REDSTONE_BUTTON), mouseX, mouseY);
        }
        if (menu.hasSideConfig()) {
            Chrome.iconButton(graphics, leftPos, topPos, MachineLayout.CONFIG_BUTTON,
                    sideConfigOpen ? 0xFF6FA8DC : 0xFF8B8B8B, menu.icon(MachineLayout.CONFIG_BUTTON), mouseX, mouseY);
        }
        if (menu.hasModeButton()) {
            Chrome.iconButton(graphics, leftPos, topPos, menu.modeButton(), modeColour(),
                    menu.icon(menu.modeButton()), mouseX, mouseY);
        }
    }

    /** The sheet's window; a taller one is its top, one plain row of its middle drawn out, and its bottom. */
    private void renderWindow(GuiGraphics graphics) {
        if (imageHeight == MachineLayout.HEIGHT) {
            graphics.blit(texture(), leftPos, topPos, 0, 0, imageWidth, imageHeight);
            return;
        }
        int middle = imageHeight - WINDOW_TOP - WINDOW_BOTTOM;
        graphics.blit(texture(), leftPos, topPos, 0, 0, imageWidth, WINDOW_TOP);
        graphics.blit(texture(), leftPos, topPos + WINDOW_TOP, imageWidth, middle, 0, WINDOW_TOP, imageWidth, 1, 256, 256);
        graphics.blit(texture(), leftPos, topPos + WINDOW_TOP + middle, 0, MachineLayout.HEIGHT - WINDOW_BOTTOM,
                imageWidth, WINDOW_BOTTOM);
    }

    /** The colour of the mode button, for a machine that has one. */
    protected int modeColour() {
        return 0xFF8B8B8B;
    }

    /** What the mode button says it would do, for a machine that has one. */
    protected Component modeTooltip() {
        return Component.empty();
    }

    /** The mode button's whole tooltip, for a machine whose ways need more than a line. */
    protected List<Component> modeTooltipLines() {
        return List.of(modeTooltip());
    }

    /** Machine-specific overlays, such as a progress arrow. */
    protected void renderMachineExtras(GuiGraphics graphics) {
    }

    /**
     * The tall gauge of a machine that has one ({@link MachineMenu#hasGauge()}), filled from the bottom; any reading
     * over none shows at least one row.
     */
    protected void renderGauge(GuiGraphics graphics, double fraction, int spriteU, int spriteV) {
        MachineLayout.Box gauge = MachineLayout.GAUGE_FILL;
        graphics.blit(texture(), leftPos + gauge.x() - 1, topPos + gauge.y() - 1,
                GAUGE_FRAME_U, GAUGE_FRAME_V, GAUGE_FRAME_WIDTH, GAUGE_FRAME_HEIGHT);
        if (fraction <= 0.0) {
            return;
        }
        int filled = Math.max(1, (int) (gauge.height() * Math.clamp(fraction, 0.0, 1.0)));
        graphics.blit(texture(),
                leftPos + gauge.x(), topPos + gauge.y() + (gauge.height() - filled),
                spriteU, spriteV + (gauge.height() - filled),
                gauge.width(), filled);
    }

    /** What hovering the gauge explains; asked only of a machine that has one. */
    protected List<FormattedCharSequence> gaugeTooltip() {
        return List.of();
    }

    /** The tank beside the gauge: the fluid's own sprite, filled from the bottom, in the gauge's frame. */
    protected void renderTank(GuiGraphics graphics) {
        MachineLayout.Box tank = MachineLayout.TANK_FILL;
        graphics.blit(texture(), leftPos + tank.x() - 1, topPos + tank.y() - 1,
                GAUGE_FRAME_U, GAUGE_FRAME_V, GAUGE_FRAME_WIDTH, GAUGE_FRAME_HEIGHT);
        FluidStack fluid = menu.tankFluid();
        int capacity = menu.tankCapacity();
        if (fluid.isEmpty() || capacity <= 0) {
            return;
        }
        int filled = Math.max(1, (int) (tank.height() * Math.clamp(fluid.getAmount() / (double) capacity, 0.0, 1.0)));
        Chrome.drawFluidColumn(graphics, fluid, leftPos + tank.x(), topPos + tank.y() + tank.height() - filled,
                tank.width(), filled);
    }

    /** What the tank holds, and that a container on the cursor fills from it. */
    protected List<FormattedCharSequence> tankTooltip() {
        FluidStack fluid = menu.tankFluid();
        Component line = fluid.isEmpty()
                ? Component.translatable("gui.actualgenerators.tank.empty", formatNumber(menu.tankCapacity()))
                : Component.translatable("gui.actualgenerators.tank", fluid.getHoverName(),
                        formatNumber(fluid.getAmount()), formatNumber(menu.tankCapacity()));
        return List.of(line.getVisualOrderText(),
                Component.translatable("gui.actualgenerators.tank.hint").withStyle(ChatFormatting.GRAY).getVisualOrderText());
    }

    /**
     * Machine-specific hover text.
     *
     * @return true if something was drawn, in which case the vanilla item tooltip is skipped
     */
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (menu.hasGauge() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.GAUGE_FILL)) {
            graphics.renderTooltip(font, gaugeTooltip(), mouseX, mouseY);
            return true;
        }
        MachineMenu.UpgradeSlot upgrade = hoveredUpgradeSlot(mouseX, mouseY);
        if (upgrade != null) {
            graphics.renderTooltip(font, upgradeTooltip(upgrade.upgradeType()), mouseX, mouseY);
        } else if (menu.hasUpgradeTab() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.UPGRADE_TAB)) {
            graphics.renderTooltip(font, List.of(
                    Component.translatable("gui.actualgenerators.upgrades.title").getVisualOrderText(),
                    Component.translatable("gui.actualgenerators.upgrades.hint")
                            .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText()), mouseX, mouseY);
        } else if (overStatistics(mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, StatisticsScreen.tabTooltip(), mouseX, mouseY);
        } else if (hoveredTierSlot(mouseX, mouseY)) {
            graphics.renderTooltip(font, tierTooltip(), mouseX, mouseY);
        } else if (menu.hasEnergyBar()
                && isOver(mouseX, mouseY, leftPos + ENERGY_X, topPos + ENERGY_Y, ENERGY_WIDTH, ENERGY_HEIGHT)) {
            graphics.renderTooltip(font, energyTooltip(), mouseX, mouseY);
        } else if (menu.hasTank() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.TANK_FILL)) {
            graphics.renderTooltip(font, tankTooltip(), mouseX, mouseY);
        } else if (menu.hasRamp()
                && isOver(mouseX, mouseY, leftPos + OVERCLOCK_X, topPos + OVERCLOCK_Y, OVERCLOCK_WIDTH, OVERCLOCK_HEIGHT)) {
            graphics.renderTooltip(font, rampTooltip(), mouseX, mouseY);
        } else if (menu.hasRedstoneButton()
                && isOver(mouseX, mouseY, leftPos + REDSTONE_BUTTON_X, topPos + REDSTONE_BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE)) {
            graphics.renderComponentTooltip(font, Chrome.cycleTooltip(
                            Component.translatable("gui.actualgenerators.redstone", Chrome.redstoneName(menu.redstoneMode())),
                            List.of(RedstoneMode.values()), menu.redstoneMode(), Chrome::redstoneName),
                    mouseX, mouseY);
        } else if (menu.hasSideConfig()
                && isOver(mouseX, mouseY, leftPos + CONFIG_BUTTON_X, topPos + CONFIG_BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE)) {
            graphics.renderTooltip(font, List.of(
                    Component.translatable("gui.actualgenerators.side_config").getVisualOrderText()), mouseX, mouseY);
        } else if (menu.hasModeButton() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.modeButton())) {
            graphics.renderComponentTooltip(font, modeTooltipLines(), mouseX, mouseY);
        } else if (menu.hasProgressArrow()
                && isOver(mouseX, mouseY, leftPos + ARROW_X, topPos + ARROW_Y, ARROW_WIDTH, ARROW_HEIGHT)) {
            graphics.renderTooltip(font, progressTooltip(), mouseX, mouseY);
        } else {
            // A line cut short says the rest here.
            for (ShortenedLine line : shortened) {
                if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, line.box())) {
                    graphics.renderTooltip(font, List.of(line.full().getVisualOrderText()), mouseX, mouseY);
                    return true;
                }
            }
            return false;
        }
        return true;
    }

    /**
     * What the arrow is actually at. A bar that only fills is a guess; a number is not, and the
     * difference matters when a player is working out whether a machine is stuck or merely slow.
     */
    protected List<FormattedCharSequence> progressTooltip() {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.actualgenerators.progress", Numbers.grouped(percent(menu.progress())))
                .getVisualOrderText());
        if (menu.progress() <= 0) {
            lines.add(Component.translatable("gui.actualgenerators.progress.idle")
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        if (menu.arrowOpensRecipes() && ModList.get().isLoaded("jei")) {
            lines.add(Component.translatable("gui.actualgenerators.progress.recipes")
                    .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        }
        return lines;
    }

    /** Stored, capacity, and what the machine is doing to that number right now. */
    private List<FormattedCharSequence> energyTooltip() {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.actualgenerators.energy",
                formatNumber(menu.energyStored()), formatNumber(menu.energyCapacity())).getVisualOrderText());

        int rate = menu.energyRate();
        if (rate > 0) {
            lines.add(Component.translatable("gui.actualgenerators.rate.generating", formatNumber(rate))
                    .withStyle(ChatFormatting.GREEN).getVisualOrderText());
        } else if (rate < 0) {
            lines.add(Component.translatable("gui.actualgenerators.rate.consuming", formatNumber(-rate))
                    .withStyle(ChatFormatting.RED).getVisualOrderText());
        } else {
            lines.add(Component.translatable("gui.actualgenerators.rate.idle")
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        return lines;
    }

    /**
     * The ramp, read out. A machine that burns fuel is overclocking past its rating; one the world
     * pays is warming up towards it, so the same bar has to say two different things.
     */
    private List<FormattedCharSequence> rampTooltip() {
        boolean warmup = menu.usesWarmupRamp();
        String key = warmup ? "warmup" : "overclock";
        double progress = menu.overclockProgress();

        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.actualgenerators." + key, Numbers.grouped(percent(progress))).getVisualOrderText());
        if (warmup) {
            lines.add(Component.translatable("gui.actualgenerators.warmup.output",
                            Numbers.grouped(percent(menu.tuning().warmupMultiplier(progress))))
                    .withStyle(ChatFormatting.GREEN).getVisualOrderText());
        }
        lines.add(Component.translatable("gui.actualgenerators." + key + ".hint")
                .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        return lines;
    }

    /**
     * What this upgrade is doing for the machine and what one more would add — numbers only, green
     * for what it buys and red for what it costs.
     *
     * <p>The point is that nobody should have to guess or go and read a wiki: the slot itself says
     * what is installed, what it is worth in the machine's own numbers, and what the next one buys.
     */
    private List<FormattedCharSequence> upgradeTooltip(UpgradeType type) {
        int installed = menu.installedUpgrades(type);
        int max = menu.maxUpgrades(type);

        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(ModItems.upgradeItem(type).toStack().getHoverName().getVisualOrderText());
        lines.add(Component.translatable("gui.actualgenerators.upgrade.installed", Numbers.grouped(installed), Numbers.grouped(max))
                .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        for (Component effect : upgradeEffects(type, installed, max)) {
            lines.add(effect.getVisualOrderText());
        }
        return lines;
    }

    private List<Component> upgradeEffects(UpgradeType type, int installed, int max) {
        MachineTuning tuning = menu.tuning();
        int next = Math.min(installed + 1, max);
        boolean maxed = next == installed;

        return switch (type) {
            case ENERGY -> List.of(
                    gain("buffer", tuning.capacity(menu.baseCapacity(), installed),
                            tuning.capacity(menu.baseCapacity(), next), maxed),
                    gain("transfer", tuning.transferRate(menu.baseTransferRate(), installed),
                            tuning.transferRate(menu.baseTransferRate(), next), maxed));
            case SPEED -> {
                int overclock = menu.installedUpgrades(UpgradeType.OVERCLOCK);
                yield List.of(
                        gain("speed", tuning.speedMultiplier(installed), tuning.speedMultiplier(next), maxed),
                        priceOfSpeed(tuning,
                                tuning.totalSpeedMultiplier(installed, overclock, 1.0),
                                tuning.totalSpeedMultiplier(next, overclock, 1.0), maxed));
            }
            case OVERCLOCK -> {
                int speed = menu.installedUpgrades(UpgradeType.SPEED);
                double now = tuning.totalSpeedMultiplier(speed, installed, 1.0);
                double then = tuning.totalSpeedMultiplier(speed, next, 1.0);
                yield List.of(gain("overclock", now, then, maxed), priceOfSpeed(tuning, now, then, maxed));
            }
            case STACK -> {
                int now = tuning.maxBatch(installed);
                int then = tuning.maxBatch(next);
                Component batch = gain("batch", now, then, maxed);
                // A generator paid per item earns linearly with the batch and pays nothing extra
                // for it; only a consumer's power bill grows.
                yield menu.isGenerator()
                        ? List.of(batch)
                        : List.of(batch, cost("power", now, then, maxed));
            }
        };
    }

    /**
     * The price of running hot. A consumer pays it in power drawn, a generator in yield per item;
     * either way it is the number that gets worse, so it is the red one.
     */
    private Component priceOfSpeed(MachineTuning tuning, double now, double then, boolean maxed) {
        return menu.isGenerator()
                ? percentCost("yield", tuning.generatorEfficiency(now), tuning.generatorEfficiency(then), maxed)
                : cost("power", tuning.energyCostMultiplier(now), tuning.energyCostMultiplier(then), maxed);
    }

    private static Component gain(String key, long now, long next, boolean maxed) {
        return line(key, formatNumber(now), formatNumber(next), maxed, ChatFormatting.GREEN);
    }

    private static Component gain(String key, double now, double next, boolean maxed) {
        return line(key, formatMultiplier(now), formatMultiplier(next) + "x", maxed, ChatFormatting.GREEN);
    }

    private static Component cost(String key, double now, double next, boolean maxed) {
        return line(key, formatMultiplier(now), formatMultiplier(next) + "x", maxed, ChatFormatting.RED);
    }

    /** A cost expressed as a percentage that falls as the upgrade goes in. */
    private static Component percentCost(String key, double now, double next, boolean maxed) {
        return line(key, Numbers.grouped(percent(now)), Numbers.grouped(percent(next)) + "%", maxed, ChatFormatting.RED);
    }

    /**
     * One effect line: what the machine is at now, and what it would be with one more upgrade.
     *
     * <p>The second figure is the value after the next upgrade rather than the difference. A
     * signed delta reads as something already happening — a red "(-18%)" beside "100%" looks like
     * a penalty being applied right now — where "100% → 82%" can only mean one thing.
     */
    private static Component line(String key, String value, String next, boolean maxed, ChatFormatting colour) {
        Component change = maxed
                ? Component.translatable("gui.actualgenerators.upgrade.maxed").withStyle(ChatFormatting.DARK_GRAY)
                : Component.translatable("gui.actualgenerators.upgrade.next", next);
        return Component.translatable("gui.actualgenerators.upgrade." + key, value, change).withStyle(colour);
    }

    private static int percent(double fraction) {
        return (int) Math.round(fraction * 100);
    }

    /** Grouped digits, because six-figure FE numbers are unreadable without them. */
    protected static String formatNumber(long value) {
        return Numbers.grouped(value);
    }

    protected static String formatMultiplier(double value) {
        return Numbers.decimal(value, 2);
    }

    /** Whether the upgrade panel is out beside the window, for JEI to keep its bookmarks off it. */
    public boolean isUpgradePanelOpen() {
        return menu.hasUpgradeTab() && menu.upgradesOpen();
    }

    /** The upgrade tab, first in the bay: lit while the panel is out. */
    private void renderUpgradeTab(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box tab = MachineLayout.UPGRADE_TAB;
        boolean lit = menu.upgradesOpen();
        Chrome.box(graphics, leftPos, topPos, tab, Chrome.BUTTON_EDGE, lit ? Chrome.ACCENT : Chrome.DARK,
                mouseX, mouseY);
        Chrome.glyph(graphics, UPGRADE_GLYPH, leftPos + tab.x() + (tab.width() - 7) / 2,
                topPos + tab.y() + (tab.height() - 7) / 2, lit ? Chrome.INK_DARK : Chrome.INK_LIGHT);
    }

    /** The upgrade panel's body, where the menu says: the side panel's look, a rule over every row. */
    private void renderUpgradePanel(GuiGraphics graphics) {
        MachineLayout.Box panel = menu.upgradePanel();
        int x = leftPos + panel.x();
        int y = topPos + panel.y();
        graphics.fill(x - 1, y - 1, x + panel.width() + 1, y + panel.height() + 1, 0xFF373737);
        graphics.fill(x, y, x + panel.width(), y + panel.height(), 0xFFC6C6C6);
        for (MachineMenu.UpgradeRow row : menu.upgradeRows()) {
            int top = topPos + row.slot().y - 7;
            graphics.fill(x + 3, top, x + panel.width() - 3, top + 1, 0xFFA8A8A8);
        }
    }

    /** The panel's heading and every row's lines, each in the box the menu gave it. */
    private void renderUpgradeRows(GuiGraphics graphics) {
        drawInBox(graphics, MachineLayout.upgradeTitle(), Component.translatable("gui.actualgenerators.upgrades.title"));
        for (MachineMenu.UpgradeRow row : menu.upgradeRows()) {
            for (MachineMenu.TextLine line : row.lines()) {
                drawInBox(graphics, line.box(), line.text());
            }
        }
    }

    /**
     * Draws the frame for each upgrade slot the machine shows, and behind an empty one a faded
     * hint of the upgrade that belongs there — so a machine with one slot reads as "energy goes
     * here" rather than "one mystery slot".
     */
    private void renderSlotFrames(GuiGraphics graphics) {
        for (Slot slot : menu.slots) {
            if (!(slot instanceof SlotItemHandler) || !slot.isActive()) {
                continue;
            }
            graphics.blit(texture(), leftPos + slot.x - 1, topPos + slot.y - 1,
                    SLOT_SPRITE_U, SLOT_SPRITE_V, SLOT_SPRITE_SIZE, SLOT_SPRITE_SIZE);
            if (slot instanceof MachineMenu.UpgradeSlot upgradeSlot && !slot.hasItem()) {
                graphics.blit(texture(), leftPos + slot.x, topPos + slot.y,
                        GHOST_SPRITE_U + upgradeSlot.upgradeType().ordinal() * GHOST_SIZE, GHOST_SPRITE_V,
                        GHOST_SIZE, GHOST_SIZE);
            }
            if (slot instanceof MachineMenu.TierSlot && !slot.hasItem()) {
                graphics.blit(texture(), leftPos + slot.x, topPos + slot.y,
                        TIER_GHOST_U, GHOST_SPRITE_V, GHOST_SIZE, GHOST_SIZE);
            }
        }
    }

    /**
     * The standard left-to-right progress arrow, empty groove and all. Machines that show one
     * put it in the same place, so a player learns it once.
     */
    protected void renderProgressArrow(GuiGraphics graphics, double fraction) {
        Chrome.progress(graphics, leftPos, topPos, MachineLayout.PROGRESS_ARROW, fraction);
    }

    /**
     * The machine's own lines, each one drawn inside the box the menu gave it.
     *
     * <p>A line that does not fit is drawn three quarters the size; one that still does not is
     * cut short with an ellipsis and says the rest in a tooltip. English is checked by the layout
     * test at full size, so this is what a translation half again as long lands in rather than
     * running onto the tank.
     */
    protected void renderReadoutLines(GuiGraphics graphics) {
        shortened.clear();
        for (MachineMenu.TextLine line : menu.textLines()) {
            drawInBox(graphics, line.box(), line.text());
        }
    }

    private void drawInBox(GuiGraphics graphics, MachineLayout.Box box, Component line) {
        if (Chrome.drawSqueezed(graphics, font, leftPos, topPos, box, line, READOUT_COLOUR)) {
            shortened.add(new ShortenedLine(box, line));
        }
    }

    /**
     * The window's name and "Inventory", as lines in their boxes: the game's own labels are
     * strings at an x no test measures, and a hatch's name is as wide as the window.
     */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.drawLine(graphics, font, 0, 0, WindowText.title(title));
        Chrome.drawLine(graphics, font, 0, 0, WindowText.inventory(playerInventoryTitle, imageHeight));
    }

    /** A machine slot can hold more than a stack; a count that would run out of the slot is written short. */
    @Override
    protected void renderSlot(GuiGraphics graphics, Slot slot) {
        ItemStack stack = slot.getItem();
        if (!(slot instanceof SlotItemHandler) || stack.getCount() < 1000) {
            super.renderSlot(graphics, slot);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 100.0F);
        graphics.renderItem(stack, slot.x, slot.y, slot.x + slot.y * imageWidth);
        graphics.renderItemDecorations(font, stack, slot.x, slot.y, Chrome.compactCount(stack.getCount()));
        graphics.pose().popPose();
    }

    private boolean hoveredTierSlot(int mouseX, int mouseY) {
        for (Slot slot : menu.slots) {
            if (slot instanceof MachineMenu.TierSlot && slot.isActive()
                    && isOver(mouseX, mouseY, leftPos + slot.x, topPos + slot.y, GHOST_SIZE, GHOST_SIZE)) {
                return true;
            }
        }
        return false;
    }

    /** The tier and its two numbers, both green: a tier only ever buys, there is no price line. */
    private List<FormattedCharSequence> tierTooltip() {
        MachineTier tier = menu.tier();
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.actualgenerators.tier.slot", tier.displayName()).getVisualOrderText());
        for (Component effect : menu.tierEffects(tier)) {
            lines.add(effect.copy().withStyle(ChatFormatting.GREEN).getVisualOrderText());
        }
        lines.add(Component.translatable("gui.actualgenerators.tier.hint")
                .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        return lines;
    }

    /** The upgrade slot under the cursor, if any — empty or not. */
    private MachineMenu.@org.jetbrains.annotations.Nullable UpgradeSlot hoveredUpgradeSlot(int mouseX, int mouseY) {
        for (Slot slot : menu.slots) {
            if (slot instanceof MachineMenu.UpgradeSlot upgradeSlot && slot.isActive()
                    && isOver(mouseX, mouseY, leftPos + slot.x, topPos + slot.y, GHOST_SIZE, GHOST_SIZE)) {
                return upgradeSlot;
            }
        }
        return null;
    }

    private void renderEnergyBar(GuiGraphics graphics) {
        if (menu.hasEnergyBar()) {
            Chrome.charge(graphics, leftPos, topPos, menu.energyStored(), menu.energyCapacity());
        }
    }

    /**
     * The overclock ramp, in the empty space beside the upgrade row, with the number written on
     * it. It is the one reading that changes while you watch, so it is worth the space.
     */
    private void renderOverclockBar(GuiGraphics graphics) {
        graphics.blit(texture(), leftPos + OVERCLOCK_X - 1, topPos + OVERCLOCK_Y - 1,
                OVERCLOCK_FRAME_U, OVERCLOCK_FRAME_V, OVERCLOCK_WIDTH + 2, OVERCLOCK_HEIGHT + 2);

        double progress = menu.overclockProgress();
        int filled = (int) (OVERCLOCK_WIDTH * progress);
        if (filled > 0) {
            graphics.blit(texture(), leftPos + OVERCLOCK_X, topPos + OVERCLOCK_Y,
                    OVERCLOCK_SPRITE_U, OVERCLOCK_SPRITE_V, filled, OVERCLOCK_HEIGHT);
        }

        Chrome.drawLine(graphics, font, leftPos, topPos, menu.rampLine());
    }

    private int redstoneColour() {
        return switch (menu.redstoneMode()) {
            case ALWAYS -> 0xFF8B8B8B;
            case WITH_SIGNAL -> 0xFFC03030;
            case WITHOUT_SIGNAL -> 0xFF50A050;
        };
    }

    // ------------------------------------------------------------------ side configuration

    private int panelLeft() {
        return leftPos + menu.sidePanel().x();
    }

    private int panelTop() {
        return topPos + menu.sidePanel().y();
    }

    /** Whether the side panel is out beside the window, for JEI to keep its list off it. */
    public boolean isSidePanelOpen() {
        return sideConfigOpen && menu.hasSideConfig();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!isSidePanelOpen()) {
            // Looked at the moment the panel comes out, not half a second later.
            neighbourTicks = 0;
        } else if (neighbourTicks-- <= 0) {
            neighbourTicks = NEIGHBOUR_TICKS;
            for (RelativeSide side : RelativeSide.all()) {
                neighbours[side.ordinal()] = menu.neighbour(side);
            }
        }
    }

    private static void drawNeighbour(GuiGraphics graphics, ItemStack stack, int x, int y) {
        float scale = WindowText.FACE_PICTURE / 16.0F;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.renderItem(stack, 0, 0);
        graphics.pose().popPose();
    }

    private void renderSideConfigPanel(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = panelLeft();
        int y = panelTop();

        graphics.fill(x - 1, y - 1, x + PANEL_WIDTH + 1, y + PANEL_HEIGHT + 1, 0xFF373737);
        graphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xFFC6C6C6);

        // Resource kind tabs: only the kinds this machine moves. Where a tab, a face and a toggle
        // stand is WindowText's, for the drawing here, the click below and the test.
        MachineLayout.Box panel = menu.sidePanel();
        List<TransferKind> kinds = menu.sideKinds();
        for (int tab = 0; tab < kinds.size(); tab++) {
            TransferKind kind = kinds.get(tab);
            MachineLayout.Box box = WindowText.kindTab(panel, tab);
            boolean active = kind == selectedKind();
            graphics.fill(leftPos + box.x(), topPos + box.y(), leftPos + box.x() + box.width(),
                    topPos + box.y() + box.height(), active ? 0xFF6FA8DC : 0xFF8B8B8B);
            Chrome.drawLine(graphics, font, leftPos, topPos, WindowText.kindLetter(panel, tab, kind, active));
        }

        // The faces, laid out as a cross so they map onto the machine in front of you.
        for (RelativeSide side : RelativeSide.all()) {
            MachineLayout.Box cell = WindowText.face(panel, side);
            int faceX = leftPos + cell.x();
            int faceY = topPos + cell.y();
            IoMode mode = menu.sideMode(selectedKind(), side);
            boolean blocked = menu.sideBlocked(side);

            graphics.fill(faceX, faceY, faceX + FACE_SIZE - 1, faceY + FACE_SIZE - 1, 0xFF373737);
            if (blocked) {
                graphics.fill(faceX + 1, faceY + 1, faceX + FACE_SIZE - 2, faceY + FACE_SIZE - 2, BLOCKED_COLOUR);
            } else {
                fillMode(graphics, faceX + 1, faceY + 1, faceX + FACE_SIZE - 2, faceY + FACE_SIZE - 2, mode);
            }
            ItemStack neighbour = blocked ? ItemStack.EMPTY : neighbours[side.ordinal()];
            if (neighbour.isEmpty()) {
                Chrome.drawLine(graphics, font, leftPos, topPos, WindowText.faceLetter(panel, side, blocked));
            } else {
                MachineLayout.Box picture = WindowText.facePicture(panel, side);
                drawNeighbour(graphics, neighbour, leftPos + picture.x(), topPos + picture.y());
            }

            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, cell)) {
                if (!blocked) {
                    graphics.fill(faceX + 1, faceY + 1, faceX + FACE_SIZE - 2, faceY + FACE_SIZE - 2, 0x40FFFFFF);
                }
                Component sideName = Component.translatable(
                        "gui.actualgenerators.side." + side.name().toLowerCase(java.util.Locale.ROOT));
                List<Component> lines = blocked
                        ? List.of(sideName, Component.translatable("gui.actualgenerators.side.blocked").withStyle(ChatFormatting.DARK_GRAY))
                        : Chrome.cycleTooltip(sideName, menu.sideChoices(), mode, MachineScreen::modeName);
                if (!neighbour.isEmpty()) {
                    lines.add(1, neighbour.getHoverName().copy().withStyle(ChatFormatting.GRAY));
                }
                graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            }
        }

        renderAutoToggles(graphics, panel, mouseX, mouseY);
    }

    /**
     * The two toggles under the cross: whether the machine pulls this kind in and pushes it out of
     * its own accord. Separate from the faces above them, which say what is allowed through — a
     * face left open with auto-output off is one a pipe may extract from and the machine will not
     * shove anything into.
     */
    private void renderAutoToggles(GuiGraphics graphics, MachineLayout.Box panel, int mouseX, int mouseY) {
        for (boolean push : new boolean[]{false, true}) {
            if (!menu.showsAutoToggle(push)) {
                continue;
            }
            MachineLayout.Box button = WindowText.auto(panel, push);
            int buttonX = leftPos + button.x();
            int buttonY = topPos + button.y();
            int right = buttonX + button.width();
            int bottom = buttonY + button.height();
            boolean on = menu.autoEnabled(selectedKind(), push);

            graphics.fill(buttonX, buttonY, right, bottom, 0xFF373737);
            graphics.fill(buttonX + 1, buttonY + 1, right - 1, bottom - 1, on ? 0xFF5EAC8D : 0xFF8B8B8B);
            Chrome.drawLine(graphics, font, leftPos, topPos, WindowText.autoWord(panel, push, on));

            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, button)) {
                graphics.fill(buttonX + 1, buttonY + 1, right - 1, bottom - 1, 0x40FFFFFF);
                graphics.renderTooltip(font, autoTooltip(push, on), mouseX, mouseY);
            }
        }
    }

    private List<FormattedCharSequence> autoTooltip(boolean push, boolean on) {
        Component state = Component.translatable("gui.actualgenerators.auto." + (on ? "on" : "off"));
        return List.of(
                Component.translatable("gui.actualgenerators.auto." + (push ? "out" : "in"), state)
                        .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY).getVisualOrderText(),
                Component.translatable("gui.actualgenerators.auto.hint")
                        .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
    }

    private static final int INPUT_COLOUR = 0xFF3E9BD8;
    private static final int OUTPUT_COLOUR = 0xFFD8813E;
    private static final int BLOCKED_COLOUR = 0xFF4A4A4A;

    private static Component modeName(IoMode mode) {
        return Component.translatable("gui.actualgenerators.mode." + mode.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static int modeColour(IoMode mode) {
        return switch (mode) {
            case DISABLED -> 0xFF8B8B8B;
            case INPUT -> INPUT_COLOUR;
            case OUTPUT -> OUTPUT_COLOUR;
            case BOTH -> INPUT_COLOUR;
        };
    }

    /**
     * A face in its mode's colour; "both" is the two colours split along the diagonal, input in
     * the upper right and output in the lower left, the same split the markers on a hatch wear.
     */
    private static void fillMode(GuiGraphics graphics, int x0, int y0, int x1, int y1, IoMode mode) {
        if (mode != IoMode.BOTH) {
            graphics.fill(x0, y0, x1, y1, modeColour(mode));
            return;
        }
        int width = x1 - x0;
        int height = y1 - y0;
        for (int row = 0; row < height; row++) {
            int split = x0 + width * row / Math.max(height - 1, 1);
            if (split > x0) {
                graphics.fill(x0, y0 + row, split, y0 + row + 1, OUTPUT_COLOUR);
            }
            if (split < x1) {
                graphics.fill(split, y0 + row, x1, y0 + row + 1, INPUT_COLOUR);
            }
        }
    }

    // ------------------------------------------------------------------ input

    /**
     * A click beside the window is a throw in vanilla, whatever is drawn there: not on the
     * upgrade tab, the statistics tab, the upgrade panel or the side panel, where a stack on the
     * cursor would land on the floor for a click that missed a slot by a pixel.
     */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        if (menu.hasUpgradeTab() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.UPGRADE_TAB)) {
            return false;
        }
        if (overStatistics(mouseX, mouseY)) {
            return false;
        }
        if (isUpgradePanelOpen() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.upgradePanel().grow(1))) {
            return false;
        }
        if (isSidePanelOpen() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.sidePanel().grow(1))) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }

    private boolean overStatistics(double mouseX, double mouseY) {
        return menu.hasStatistics() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.STATISTICS_TAB);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (overStatistics(mouseX, mouseY)) {
            pressButton(MachineMenu.BUTTON_STATISTICS);
            return true;
        }
        if (menu.hasUpgradeTab() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.UPGRADE_TAB)) {
            // The panel is this screen's own: nothing is sent, and the next window opens the same way.
            upgradesRemembered = !menu.upgradesOpen();
            menu.setUpgradesOpen(upgradesRemembered);
            playClick();
            return true;
        }
        if (menu.hasRedstoneButton()
                && isOver(mouseX, mouseY, leftPos + REDSTONE_BUTTON_X, topPos + REDSTONE_BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE)) {
            // A button that cycles: a left click one on, a right click one back.
            pressButton(button == 1 ? MachineMenu.BUTTON_CYCLE_REDSTONE_BACK : MachineMenu.BUTTON_CYCLE_REDSTONE);
            return true;
        }
        if (menu.hasTank() && (!menu.getCarried().isEmpty() || menu.emptyHandOnTheTank())
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.TANK_FILL)) {
            // A container on the cursor, on the tank: the server fills or empties it.
            pressButton(MachineMenu.BUTTON_TANK);
            return true;
        }
        if (menu.hasModeButton() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.modeButton())) {
            // A left click one on, a right click one back.
            pressButton(menu.modePress(button == 1));
            return true;
        }
        if (menu.hasSideConfig()
                && isOver(mouseX, mouseY, leftPos + CONFIG_BUTTON_X, topPos + CONFIG_BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE)) {
            sideConfigOpen = !sideConfigOpen;
            playClick();
            return true;
        }
        if (sideConfigOpen && handleSideConfigClick(mouseX, mouseY, button == 1)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean handleSideConfigClick(double mouseX, double mouseY, boolean back) {
        MachineLayout.Box panel = menu.sidePanel();
        List<TransferKind> kinds = menu.sideKinds();
        for (int tab = 0; tab < kinds.size(); tab++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, WindowText.kindTab(panel, tab))) {
                selectedKind = kinds.get(tab);
                playClick();
                return true;
            }
        }

        for (RelativeSide side : RelativeSide.all()) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, WindowText.face(panel, side))) {
                if (!menu.sideBlocked(side)) {
                    pressButton(MachineMenu.sideButton(selectedKind(), side, back));
                }
                return true;
            }
        }

        for (boolean push : new boolean[]{false, true}) {
            if (menu.showsAutoToggle(push) && Chrome.isOver(mouseX, mouseY, leftPos, topPos, WindowText.auto(panel, push))) {
                pressButton(MachineMenu.BUTTON_AUTO_START + selectedKind().ordinal() * 2 + (push ? 1 : 0));
                return true;
            }
        }
        return false;
    }

    void pressButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            playClick();
        }
    }

    protected void playClick() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    protected static boolean isOver(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
