package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.compat.RecipeViewer;
import dev.symo.actualgenerators.machine.RedstoneMode;
import org.jetbrains.annotations.Nullable;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.MachineTuning;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.Glide;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.Layers;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.OverviewWindowText;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.menu.WindowText;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.Experience;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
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
public class MachineScreen<M extends MachineMenu<?>> extends WindowScreen<M> {

    /** Lines shortened this frame, and what they say in full: the tooltip is where the rest went. */
    private final List<ShortenedLine> shortened = new ArrayList<>();

    private record ShortenedLine(MachineLayout.Box box, Component full) {
    }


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
    /** And the side panel (finding 24 of the review of 2026-12-27): a player who sets up one machine after the other. */
    private static boolean sidesRemembered;
    private final ItemStack picture;
    // The menu's numbers come once a tick; these draw what lies between two of them.
    private final Glide progress = Glide.ofWork();
    private final Glide reading = Glide.ofLevel();
    private final Glide warmth = Glide.ofLevel();
    private final Glide charge = Glide.ofLevel();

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
        sideConfigOpen = menu.sidePanelOpenAtStart() || sidesRemembered && menu.hasSideConfig();
        picture = menu.picture();
        java.util.Arrays.fill(neighbours, ItemStack.EMPTY);
        menu.setUpgradesOpen(upgradesRemembered);
        this.imageWidth = MachineLayout.WIDTH;
        this.imageHeight = menu.windowHeight();
    }

    @Override
    protected void init() {
        shutWhatHasNoRoom(true);
        super.init();
    }

    @Override
    protected int besideLeft() {
        return menu.besideLeft();
    }

    @Override
    protected int besideRight() {
        return menu.besideRight(sideConfigOpen);
    }

    /** On a screen too narrow for both panels one of them shuts: of a click the one that was out before. */
    private void shutWhatHasNoRoom(boolean sides) {
        if (MachineLayout.hasRoom(width, imageWidth, besideLeft(), besideRight())) {
            return;
        }
        if (sides) {
            sideConfigOpen = false;
        } else {
            menu.setUpgradesOpen(false);
        }
    }

    /**
     * The layers, fixed: the background and chrome ({@link #renderBg}), the slots and labels
     * (vanilla), the side panel, the overlay ({@link #renderOverlay}, raised to {@link Layers#OVERLAY}
     * so nothing drawn before it can poke through), and the tooltips last. Final so that no
     * window can draw after the overlay: the fix for a thing showing through a popover is this
     * order, never a special case in the window that had it.
     */
    @Override
    protected final void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWindow(graphics, mouseX, mouseY, partialTick);
        for (MachineMenu.FilterSlot slot : menu.filterSlots()) {
            if (slot.sign() != null) {
                Chrome.sign(graphics, leftPos, topPos, slot.signBox(), slot.sign());
            }
            if (menu.opensFilter(slot)) {
                Chrome.pencil(graphics, leftPos, topPos, slot.pencil(), hoveredSlot == slot ? mouseX : -1, mouseY);
            }
        }
        if (sideConfigOpen) {
            renderSideConfigPanel(graphics, mouseX, mouseY);
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, Layers.OVERLAY);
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
        Paint.together(graphics, () -> renderChrome(graphics, mouseX, mouseY));
        renderFirstPlace(graphics, picture, mouseX, mouseY);
        renderSlotHints(graphics);
    }

    /** A faded picture in an empty slot that takes one kind of thing. Pictures come after the ground: they are no part of its one draw. */
    protected void renderSlotHints(GuiGraphics graphics) {
        for (Slot slot : menu.slots) {
            if (slot.hasItem() || !slot.isActive()) {
                continue;
            }
            if (slot instanceof MachineMenu.UpgradeSlot upgradeSlot) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, ModItems.upgradeItem(upgradeSlot.upgradeType()).toStack());
            } else if (slot instanceof MachineMenu.TierSlot) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, ModItems.IRON_TIER_UPGRADE.toStack());
            } else if (slot instanceof MachineMenu.FilterSlot) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, ModItems.FILTER.toStack());
            }
        }
    }

    /** Everything under the items, in one draw ({@link Paint#together}). */
    protected void renderChrome(GuiGraphics graphics, int mouseX, int mouseY) {
        renderWindow(graphics);
        if (menu.hasUpgradeTab()) {
            Chrome.bayTab(graphics, leftPos, topPos, MachineLayout.UPGRADE_TAB, Icons.UPGRADE, menu.upgradesOpen(), menu.accent(),
                    Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.UPGRADE_TAB));
        }
        if (menu.hasStatistics()) {
            Chrome.bayTab(graphics, leftPos, topPos, menu.statisticsTab(), Icons.STATISTICS, false, menu.accent(), overStatistics(mouseX, mouseY));
        }
        if (isUpgradePanelOpen()) {
            renderUpgradePanel(graphics);
        }
        renderSlotFrames(graphics);
        renderEnergyBar(graphics);
        for (MachineMenu.Tank tank : menu.tanks()) {
            Chrome.tank(graphics, leftPos, topPos, tank.fill(), tank.fluid(), tank.amount(), tank.capacity());
        }
        if (menu.hasRamp()) {
            renderOverclockBar(graphics);
        }
        if (menu.hasProgressArrow()) {
            renderProgress(graphics, menu.progressBox());
        }
        renderReadoutLines(graphics);
        if (isUpgradePanelOpen()) {
            renderUpgradeRows(graphics);
        }
        renderMachineExtras(graphics, mouseX, mouseY);
        if (menu.hasRedstoneButton()) {
            Chrome.iconButton(graphics, leftPos, topPos, menu.redstoneButton(), Chrome.redstoneColour(menu.redstoneMode()),
                    menu.icon(menu.redstoneButton()), mouseX, mouseY);
        }
        if (menu.hasSideConfig()) {
            Chrome.iconButton(graphics, leftPos, topPos, menu.configButton(),
                    sideConfigOpen ? menu.accent() : WindowColours.KEY, menu.icon(menu.configButton()), mouseX, mouseY);
        }
        if (menu.hasModeButton()) {
            Chrome.iconButton(graphics, leftPos, topPos, menu.modeButton(), modeColour(),
                    menu.icon(menu.modeButton()), mouseX, mouseY);
        }
    }

    /** How far the work is, in the box the menu gives it. A machine that says it in another way draws that in the same box. */
    protected void renderProgress(GuiGraphics graphics, MachineLayout.Box box) {
        Chrome.progress(graphics, leftPos, topPos, box, progress.at(menu.progress(), Util.getMillis()), menu.isWorking());
    }

    /** The sheet's window; a taller one is its top, one plain row of its middle drawn out, and its bottom. */
    private void renderWindow(GuiGraphics graphics) {
        Chrome.window(graphics, leftPos, topPos, imageWidth, imageHeight, MachineLayout.HEADER_HEIGHT, menu.accent());
        Chrome.glass(graphics, leftPos, topPos, MachineLayout.content(imageHeight), menu.accent());
        Chrome.glass(graphics, leftPos, topPos, MachineLayout.playerGlass(imageHeight), WindowColours.EDGE);
        Chrome.playerSlots(graphics, leftPos, topPos, menu.slots);
    }

    /** The colour of the mode button, for a machine that has one. */
    protected int modeColour() {
        return WindowColours.KEY;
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
    protected void renderMachineExtras(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    /**
     * The tall gauge of a machine that has one ({@link MachineMenu#hasGauge()}), filled from the bottom; any reading
     * over none shows at least one row.
     */
    protected void renderGauge(GuiGraphics graphics, double fraction, int low, int high) {
        MachineLayout.Box gauge = MachineLayout.GAUGE_FILL;
        Paint.column(graphics, leftPos + gauge.x(), topPos + gauge.y(), gauge.width(), gauge.height(), reading.at(fraction, Util.getMillis()), low, high);
    }

    /** What hovering the gauge explains; asked only of a machine that has one. */
    protected List<Component> gaugeTooltip() {
        return List.of();
    }

    /** What the tank holds and what it is for, that a container on the cursor fills from it, and what an empty hand gets out of it. */
    private List<Component> tankTooltip(MachineMenu.Tank tank) {
        List<Component> lines = new ArrayList<>();
        lines.add(tank.fluid().isEmpty()
                ? Component.translatable("gui.actualgenerators.tank.empty", formatNumber(tank.capacity()))
                : Component.translatable("gui.actualgenerators.tank", tank.fluid().getHoverName(),
                        formatNumber(tank.amount()), formatNumber(tank.capacity())));
        Component word = menu.tankWord(tank);
        if (word != null) {
            lines.add(word.copy().withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("gui.actualgenerators.tank.hint").withStyle(ChatFormatting.GRAY));
        if (menu.emptyHandOn(tank)) {
            int points = Experience.pointsIn(tank.fluid());
            lines.add(Component.translatable(Counted.key("gui.actualgenerators.arc_pylon.drink", points), formatNumber(points)).withStyle(ChatFormatting.GREEN));
        }
        return lines;
    }

    private @Nullable MachineMenu.Tank tankUnder(double mouseX, double mouseY) {
        for (MachineMenu.Tank tank : menu.tanks()) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, tank.fill())) {
                return tank;
            }
        }
        return null;
    }

    /**
     * Machine-specific hover text.
     *
     * @return true if something was drawn, in which case the vanilla item tooltip is skipped
     */
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (menu.hasGauge() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.GAUGE_FILL)) {
            Chrome.tooltip(graphics, font, gaugeTooltip(), mouseX, mouseY);
            return true;
        }
        if (hoveredSlot instanceof MachineMenu.FilterSlot filter && !filter.hasItem() && menu.getCarried().isEmpty()) {
            Chrome.tooltip(graphics, font, menu.filterSlotHint(filter), mouseX, mouseY);
            return true;
        }
        MachineMenu.UpgradeSlot upgrade = hoveredUpgradeSlot(mouseX, mouseY);
        if (upgrade != null) {
            Chrome.tooltip(graphics, font, upgradeTooltip(upgrade.upgradeType()), mouseX, mouseY);
        } else if (menu.hasUpgradeTab() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.UPGRADE_TAB)) {
            Chrome.tooltip(graphics, font, List.of(
                    Component.translatable("gui.actualgenerators.upgrades.title"),
                    Component.translatable("gui.actualgenerators.upgrades.hint")
                            .withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        } else if (overStatistics(mouseX, mouseY)) {
            Chrome.tooltip(graphics, font, StatisticsScreen.tabTooltip(), mouseX, mouseY);
        } else if (hoveredTierSlot(mouseX, mouseY)) {
            Chrome.tooltip(graphics, font, tierTooltip(), mouseX, mouseY);
        } else if (menu.hasEnergyBar()
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.energyFill())) {
            Chrome.tooltip(graphics, font, energyTooltip(), mouseX, mouseY);
        } else if (tankUnder(mouseX, mouseY) instanceof MachineMenu.Tank tank) {
            Chrome.tooltip(graphics, font, tankTooltip(tank), mouseX, mouseY);
        } else if (menu.hasRamp()
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.rampFill())) {
            Chrome.tooltip(graphics, font, rampTooltip(), mouseX, mouseY);
        } else if (menu.hasRedstoneButton()
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.redstoneButton())) {
            Chrome.tooltip(graphics, font, Chrome.cycleTooltip(
                            Component.translatable("gui.actualgenerators.redstone", Chrome.redstoneName(menu.redstoneMode())),
                            List.of(RedstoneMode.values()), menu.redstoneMode(), Chrome::redstoneName),
                    mouseX, mouseY);
        } else if (menu.hasSideConfig()
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.configButton())) {
            Chrome.tooltip(graphics, font, List.of(
                    Component.translatable("gui.actualgenerators.side_config"),
                    Component.translatable("gui.actualgenerators.side_config.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        } else if (menu.hasModeButton() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.modeButton())) {
            Chrome.tooltip(graphics, font, modeTooltipLines(), mouseX, mouseY);
        } else if (menu.hasProgressArrow()
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.progressBox())) {
            Chrome.tooltip(graphics, font, progressTooltip(), mouseX, mouseY);
        } else if (!menu.statusTooltip().isEmpty()
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.status(menu.windowHeight()))) {
            Chrome.tooltip(graphics, font, menu.statusTooltip(), mouseX, mouseY);
        } else {
            // A line cut short says the rest here.
            for (ShortenedLine line : shortened) {
                if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, line.box())) {
                    Chrome.tooltip(graphics, font, List.of(line.full()), mouseX, mouseY);
                    return true;
                }
            }
            return false;
        }
        return true;
    }

    /**
     * Whether a popover has the whole window, and nothing under it may be pressed, named or picked up. A recipe viewer hears
     * a click before the window does: whoever hands it a place of the window asks this first.
     */
    public boolean isCovered() {
        return false;
    }

    /**
     * What the arrow is actually at. A bar that only fills is a guess; a number is not, and the
     * difference matters when a player is working out whether a machine is stuck or merely slow.
     */
    protected List<Component> progressTooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.actualgenerators.progress", Numbers.grouped(percent(menu.progress()))));
        if (menu.progress() <= 0) {
            lines.add(Component.translatable("gui.actualgenerators.progress.idle")
                    .withStyle(ChatFormatting.GRAY));
        }
        addRecipesHint(lines);
        return lines;
    }

    /** That a click on the bar opens the recipes, where one does. */
    protected final void addRecipesHint(List<Component> lines) {
        if (menu.arrowOpensRecipes() && RecipeViewer.isThere()) {
            lines.add(Component.translatable("gui.actualgenerators.progress.recipes")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    /** Stored, capacity, and what the machine is doing to that number right now. */
    private List<Component> energyTooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.actualgenerators.energy",
                formatNumber(menu.energyStored()), formatNumber(menu.energyCapacity())));
        lines.add(menu.rateLine());
        return lines;
    }

    /**
     * The ramp, read out. A machine that burns fuel is overclocking past its rating; one the world
     * pays is warming up towards it, so the same bar has to say two different things.
     */
    private List<Component> rampTooltip() {
        boolean warmup = menu.usesWarmupRamp();
        String key = warmup ? "warmup" : "overclock";
        double progress = menu.overclockProgress();

        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.actualgenerators." + key, Numbers.grouped(percent(progress))));
        if (warmup) {
            lines.add(Component.translatable("gui.actualgenerators.warmup.output",
                            Numbers.grouped(percent(menu.tuning().warmupMultiplier(progress))))
                    .withStyle(ChatFormatting.GREEN));
        }
        lines.add(Component.translatable("gui.actualgenerators." + key + ".hint")
                .withStyle(ChatFormatting.GRAY));
        return lines;
    }

    /**
     * What this upgrade is doing for the machine and what one more would add — numbers only, green
     * for what it buys and red for what it costs.
     *
     * <p>The point is that nobody should have to guess or go and read a wiki: the slot itself says
     * what is installed, what it is worth in the machine's own numbers, and what the next one buys.
     */
    private List<Component> upgradeTooltip(UpgradeType type) {
        int installed = menu.installedUpgrades(type);
        int max = menu.maxUpgrades(type);

        List<Component> lines = new ArrayList<>();
        lines.add(ModItems.upgradeItem(type).toStack().getHoverName());
        lines.add(Component.translatable("gui.actualgenerators.upgrade.installed", Numbers.grouped(installed), Numbers.grouped(max))
                .withStyle(ChatFormatting.GRAY));
        for (Component effect : upgradeEffects(type, installed, max)) {
            lines.add(effect);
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
                ? Component.translatable("gui.actualgenerators.upgrade.maxed").withStyle(ChatFormatting.GRAY)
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

    /** The upgrade panel's body, where the menu says: the side panel's look, a rule over every row. */
    private void renderUpgradePanel(GuiGraphics graphics) {
        Chrome.upgradePanel(graphics, leftPos, topPos, menu.upgradePanel(), menu.upgradeRows().size());
    }

    /** The panel's heading and every row's lines, each in the box the menu gave it. */
    private void renderUpgradeRows(GuiGraphics graphics) {
        drawInBox(graphics, new MachineMenu.TextLine(MachineLayout.upgradeTitle(), Component.translatable("gui.actualgenerators.upgrades.title")));
        for (MachineMenu.UpgradeRow row : menu.upgradeRows()) {
            for (MachineMenu.TextLine line : row.lines()) {
                drawInBox(graphics, line);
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
            if (slot instanceof SlotItemHandler && slot.isActive()) {
                Chrome.slotFrame(graphics, leftPos + slot.x, topPos + slot.y);
            }
        }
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
        MachineLayout.Box status = MachineLayout.status(menu.windowHeight());
        for (MachineMenu.TextLine line : menu.textLines()) {
            if (line.box().equals(status)) {
                Chrome.pill(graphics, font, leftPos, topPos, line, menu.isWorking());
                continue;
            }
            drawInBox(graphics, line);
        }
    }

    private void drawInBox(GuiGraphics graphics, MachineMenu.TextLine line) {
        if (line.right()
                ? Chrome.drawSqueezed(graphics, font, leftPos, topPos, line, Chrome.TEXT)
                : Chrome.drawReadout(graphics, font, leftPos, topPos, line.box(), line.text(), Chrome.TEXT)) {
            shortened.add(new ShortenedLine(line.box(), line.text()));
        }
    }

    /**
     * The window's name and "Inventory", as lines in their boxes: the game's own labels are
     * strings at an x no test measures, and a hatch's name is as wide as the window.
     */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.drawTitle(graphics, font, 0, 0, WindowText.title(title));
        Chrome.inventoryLabel(graphics, font, playerInventoryTitle, imageHeight, menu.statusLine());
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
        graphics.pose().translate(0.0F, 0.0F, Layers.SLOT);
        graphics.renderItem(stack, slot.x, slot.y, slot.x + slot.y * imageWidth);
        Chrome.drawCount(graphics, Numbers.compact(stack.getCount()), slot.x, slot.y);
        graphics.pose().popPose();
    }

    private boolean hoveredTierSlot(int mouseX, int mouseY) {
        for (Slot slot : menu.slots) {
            if (slot instanceof MachineMenu.TierSlot && slot.isActive()
                    && isOver(mouseX, mouseY, leftPos + slot.x, topPos + slot.y, 16, 16)) {
                return true;
            }
        }
        return false;
    }

    /** The tier and its two numbers, both green: a tier only ever buys, there is no price line. */
    private List<Component> tierTooltip() {
        MachineTier tier = menu.tier();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.actualgenerators.tier.slot", tier.displayName()));
        for (Component effect : menu.tierEffects(tier)) {
            lines.add(effect.copy().withStyle(ChatFormatting.GREEN));
        }
        lines.add(Component.translatable("gui.actualgenerators.tier.hint")
                .withStyle(ChatFormatting.GRAY));
        return lines;
    }

    /** The upgrade slot under the cursor, if any — empty or not. */
    private MachineMenu.@org.jetbrains.annotations.Nullable UpgradeSlot hoveredUpgradeSlot(int mouseX, int mouseY) {
        for (Slot slot : menu.slots) {
            if (slot instanceof MachineMenu.UpgradeSlot upgradeSlot && slot.isActive()
                    && isOver(mouseX, mouseY, leftPos + slot.x, topPos + slot.y, 16, 16)) {
                return upgradeSlot;
            }
        }
        return null;
    }

    private void renderEnergyBar(GuiGraphics graphics) {
        if (menu.hasEnergyBar()) {
            Chrome.charge(graphics, leftPos, topPos, menu.energyFill(), charge, menu.energyStored(), menu.energyCapacity(), menu.energyRate() != 0);
        }
    }

    /**
     * The overclock ramp, in the empty space beside the upgrade row, with the number written on
     * it. It is the one reading that changes while you watch, so it is worth the space.
     */
    private void renderOverclockBar(GuiGraphics graphics) {
        MachineLayout.Box bar = menu.rampFill();
        Paint.bar(graphics, leftPos + bar.x(), topPos + bar.y(), bar.width(), bar.height(),
                warmth.at(menu.overclockProgress(), Util.getMillis()), WindowColours.WAY_OUT);
        Chrome.drawLine(graphics, font, leftPos, topPos, menu.rampLine());
    }
    // ------------------------------------------------------------------ side configuration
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
    private void renderSideConfigPanel(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box panel = menu.sidePanel();
        List<TransferKind> kinds = menu.sideKinds();
        Paint.together(graphics, () -> {
            Chrome.panel(graphics, leftPos + panel.x(), topPos + panel.y(), panel.width(), panel.height());
            for (int tab = 0; tab < kinds.size(); tab++) {
                Chrome.iconButton(graphics, leftPos, topPos, WindowText.kindTab(panel, tab),
                        kinds.get(tab) == selectedKind() ? menu.accent() : WindowColours.KEY, Icons.kind(kinds.get(tab)), mouseX, mouseY);
            }
            for (RelativeSide side : RelativeSide.all()) {
                renderFace(graphics, panel, side, mouseX, mouseY);
            }
            for (boolean push : new boolean[]{false, true}) {
                if (menu.showsAutoToggle(push)) {
                    MachineLayout.Box button = WindowText.auto(panel, push);
                    boolean on = menu.autoEnabled(selectedKind(), push);
                    Chrome.box(graphics, leftPos, topPos, button, WindowColours.Look.switched(on), mouseX, mouseY);
                    Paint.lamp(graphics, leftPos + button.x() + 4, topPos + button.y() + 6, on ? WindowColours.GOOD : WindowColours.EDGE_HOVERED, false);
                    Chrome.drawLine(graphics, font, leftPos, topPos, WindowText.autoWord(panel, push, on));
                }
            }
        });
        for (RelativeSide side : RelativeSide.all()) {
            ItemStack neighbour = menu.sideBlocked(side) ? ItemStack.EMPTY : neighbours[side.ordinal()];
            if (!neighbour.isEmpty()) {
                MachineLayout.Box picture = WindowText.facePicture(panel, side);
                graphics.renderItem(neighbour, leftPos + picture.x(), topPos + picture.y());
            }
        }
        // Over the pictures of the neighbours, which stand well in front of the panel.
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, Layers.ON_ITEM);
        Paint.together(graphics, () -> {
            for (RelativeSide side : RelativeSide.all()) {
                if (!menu.sideBlocked(side)) {
                    renderWays(graphics, WindowText.face(panel, side), side);
                }
            }
        });
        graphics.pose().popPose();
        List<Component> tooltip = sidePanelTooltip(panel, kinds, mouseX, mouseY);
        if (!tooltip.isEmpty()) {
            Chrome.tooltip(graphics, font, tooltip, mouseX, mouseY);
        }
    }

    /** One side: a key lit in the colour of the way through it, and its letter while nothing stands there. */
    private void renderFace(GuiGraphics graphics, MachineLayout.Box panel, RelativeSide side, int mouseX, int mouseY) {
        MachineLayout.Box face = WindowText.face(panel, side);
        boolean blocked = menu.sideBlocked(side);
        if (blocked) {
            Paint.well(graphics, leftPos + face.x(), topPos + face.y(), face.width(), face.height());
        } else {
            IoMode mode = menu.sideMode(selectedKind(), side);
            Chrome.box(graphics, leftPos, topPos, face, WindowColours.Look.plain(switch (mode) {
                case DISABLED, NONE -> WindowColours.KEY;
                case INPUT, BOTH -> WindowColours.WAY_IN;
                case OUTPUT -> WindowColours.WAY_OUT;
            }), mouseX, mouseY);
        }
        if (blocked || neighbours[side.ordinal()].isEmpty()) {
            Chrome.drawLine(graphics, font, leftPos, topPos, WindowText.faceLetter(panel, side, blocked));
        }
    }

    /** The arrow in the corner of a side: into the block, out of it, or both; a way is never told by its colour alone. */
    private void renderWays(GuiGraphics graphics, MachineLayout.Box face, RelativeSide side) {
        int right = leftPos + face.x() + face.width() - 7;
        int bottom = topPos + face.y() + face.height() - 5;
        boolean worked = menu.sideMode(selectedKind(), side).isWorked();
        Icons.Icon in = menu.sideMark(selectedKind(), side, false);
        Icons.Icon out = menu.sideMark(selectedKind(), side, true);
        if (in != null) {
            way(graphics, in, right, bottom, worked ? WindowColours.WAY_IN : WindowColours.INK_UNLIT);
        }
        if (out != null) {
            way(graphics, out, in == null ? right : leftPos + face.x() + 2, bottom, worked ? WindowColours.WAY_OUT : WindowColours.INK_UNLIT);
        }
    }

    private static void way(GuiGraphics graphics, Icons.Icon arrow, int x, int y, int colour) {
        Paint.fill(graphics, x - 1, y - 1, arrow.width() + 2, arrow.height() + 2, WindowColours.WELL);
        Chrome.glyph(graphics, arrow, x, y, WindowColours.towards(colour, WindowColours.INK_WHITE, 0.4F));
    }

    private List<Component> sidePanelTooltip(MachineLayout.Box panel, List<TransferKind> kinds, int mouseX, int mouseY) {
        for (int tab = 0; tab < kinds.size(); tab++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, WindowText.kindTab(panel, tab))) {
                return List.of(OverviewWindowText.kindName(kinds.get(tab)));
            }
        }
        for (RelativeSide side : RelativeSide.all()) {
            if (!Chrome.isOver(mouseX, mouseY, leftPos, topPos, WindowText.face(panel, side))) {
                continue;
            }
            Component sideName = Component.translatable(
                    "gui.actualgenerators.side." + side.name().toLowerCase(java.util.Locale.ROOT));
            if (menu.sideBlocked(side)) {
                return List.of(sideName, Component.translatable("gui.actualgenerators.side.blocked").withStyle(ChatFormatting.GRAY));
            }
            IoMode mode = menu.sideMode(selectedKind(), side);
            List<Component> lines = Chrome.cycleTooltip(sideName, menu.sideChoices(), mode, MachineScreen::modeName);
            // What the one in use does, before the line on the clicks.
            lines.add(lines.size() - 1, Component.translatable(modeKey(mode) + ".tip").withStyle(ChatFormatting.GRAY));
            ItemStack neighbour = neighbours[side.ordinal()];
            if (!neighbour.isEmpty()) {
                lines.add(1, neighbour.getHoverName().copy().withStyle(ChatFormatting.GRAY));
            }
            return lines;
        }
        for (boolean push : new boolean[]{false, true}) {
            if (menu.showsAutoToggle(push) && Chrome.isOver(mouseX, mouseY, leftPos, topPos, WindowText.auto(panel, push))) {
                return autoTooltip(push, menu.autoEnabled(selectedKind(), push));
            }
        }
        return List.of();
    }

    private List<Component> autoTooltip(boolean push, boolean on) {
        Component state = Component.translatable("gui.actualgenerators.auto." + (on ? "on" : "off"));
        return List.of(
                Component.translatable("gui.actualgenerators.auto." + (push ? "out" : "in"), state)
                        .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                Component.translatable("gui.actualgenerators.auto.hint")
                        .withStyle(ChatFormatting.GRAY));
    }


    private static Component modeName(IoMode mode) {
        return Component.translatable(modeKey(mode));
    }

    private static String modeKey(IoMode mode) {
        return "gui.actualgenerators.mode." + mode.name().toLowerCase(java.util.Locale.ROOT);
    }

    // ------------------------------------------------------------------ input

    /**
     * The tabs and the open panels, where a stack on the cursor would land on the floor for a click that missed a slot by a pixel.
     * A tab of one kind of machine is among them by standing in its menu's {@link MachineMenu#extraChrome}.
     */
    @Override
    protected boolean isOverOwn(double mouseX, double mouseY) {
        return menu.hasUpgradeTab() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.UPGRADE_TAB)
                || overStatistics(mouseX, mouseY)
                || isUpgradePanelOpen() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.upgradePanel().grow(1))
                || isSidePanelOpen() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.sidePanel().grow(1))
                || menu.extraChrome().stream().anyMatch(box -> box.x() >= MachineLayout.WIDTH && Chrome.isOver(mouseX, mouseY, leftPos, topPos, box));
    }

    /** With what the slot is for and the click that opens it, on the Filter in a slot of the machine. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (hoveredSlot instanceof MachineMenu.FilterSlot slot && menu.opensFilter(slot)) {
            lines.addAll(menu.filterSlotHint(slot));
            lines.add(Component.translatable("gui.actualgenerators.link.filter.slot.open").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private boolean overStatistics(double mouseX, double mouseY) {
        return menu.hasStatistics() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.statisticsTab());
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
            if (sideConfigOpen) {
                shutWhatHasNoRoom(true);
                sidesRemembered = sideConfigOpen;
            }
            playClick();
            return true;
        }
        if (tankUnder(mouseX, mouseY) instanceof MachineMenu.Tank tank && (!menu.getCarried().isEmpty() || menu.emptyHandOn(tank))) {
            // A container on the cursor, on the tank: the server fills or empties it.
            pressButton(tank.button());
            return true;
        }
        if (menu.hasSideConfig()
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.configButton())) {
            sideConfigOpen = !sideConfigOpen;
            sidesRemembered = sideConfigOpen;
            shutWhatHasNoRoom(false);
            upgradesRemembered = menu.upgradesOpen();
            playClick();
            return true;
        }
        if (sideConfigOpen && clickKindTab(mouseX, mouseY)) {
            return true;
        }
        if (hoveredSlot instanceof MachineMenu.FilterSlot slot && menu.opensFilter(slot) && (button == 1 || button == 0 && !hasShiftDown()
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, slot.pencil()))) {
            pressButton(slot.button());
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** With the side panel's faces and switches while it is up. */
    @Override
    protected List<Turn> turns() {
        if (!sideConfigOpen || !menu.hasSideConfig()) {
            return menu.turns();
        }
        List<Turn> turns = new ArrayList<>(menu.turns());
        turns.addAll(menu.sideTurns(selectedKind()));
        return turns;
    }

    private boolean clickKindTab(double mouseX, double mouseY) {
        MachineLayout.Box panel = menu.sidePanel();
        List<TransferKind> kinds = menu.sideKinds();
        for (int tab = 0; tab < kinds.size(); tab++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, WindowText.kindTab(panel, tab))) {
                selectedKind = kinds.get(tab);
                playClick();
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
