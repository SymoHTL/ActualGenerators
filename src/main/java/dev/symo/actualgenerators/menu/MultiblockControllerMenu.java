package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.recipe.Shortfall;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The window of a multiblock controller: no side configuration, because the controller's own
 * faces move nothing and the hatches in the shell do; the structure as the client's copy of the
 * block entity knows it; and, while none stands, the preview row along the bottom. The preview's
 * three sizes are the controller's and travel as container data; a stepper click is a menu
 * button carrying the extent and the step, and the server clamps and keeps it.
 *
 * <p>No slots for goods and no tank either: the hatches hold those and have windows of their own
 * ({@link HatchMenu}), and a hatch's window names the controller and opens this one on a click.
 */
public abstract class MultiblockControllerMenu<T extends MultiblockControllerBlockEntity> extends MachineMenu<T> {
    /** The preview's width, height and depth, at {@code DATA_PREVIEW + extent.ordinal()}. */
    public static final int DATA_PREVIEW = BASE_DATA_SIZE;
    /** Blocks a running build still has to lay, and spots it could not use. */
    public static final int DATA_BUILD_LEFT = BASE_DATA_SIZE + 3;
    public static final int DATA_BUILD_BLOCKED = BASE_DATA_SIZE + 4;
    /** Spots something else's protection refused: a claim, spawn, or the world border. */
    public static final int DATA_BUILD_REFUSED = BASE_DATA_SIZE + 5;
    /** Whether the sliders are set to something other than what stands: the Resize tab has work. */
    public static final int DATA_REBUILD = BASE_DATA_SIZE + 6;
    /** What the last plan the window asked for found: blocks down, blocks up, spots in the way. */
    public static final int DATA_PLAN_DOWN = BASE_DATA_SIZE + 7;
    public static final int DATA_PLAN_UP = BASE_DATA_SIZE + 8;
    public static final int DATA_PLAN_BLOCKED = BASE_DATA_SIZE + 9;
    /** Ticks what runs still takes at the speed it has, in two halves; nought where nobody can say. */
    public static final int DATA_TICKS_LEFT = BASE_DATA_SIZE + 10;
    /** Where the data of one kind of multiblock starts, after all of these (a constant, so it can label a switch case). */
    public static final int MULTIBLOCK_DATA_SIZE = BASE_DATA_SIZE + 16;
    /** What the machine lacks of a recipe and what that makes, each a number of {@link Shortfall} in two slices. */
    public static final int DATA_MISSING = BASE_DATA_SIZE + 12;
    public static final int DATA_MISSING_FOR = BASE_DATA_SIZE + 14;

    /** A stepper click is {@code BUTTON_PREVIEW_START + extent.ordinal() * PREVIEW_SPAN + step + PREVIEW_HALF}. */
    public static final int BUTTON_PREVIEW_START = 300;
    /** Build what the preview shows, out of the player's own inventory. */
    public static final int BUTTON_BUILD = 500;
    /**
     * Take a standing structure down to the size the sliders show and lay it again; pressed
     * again while it runs, stop. The client asks before sending it (the resize popover).
     */
    public static final int BUTTON_REBUILD = 501;
    /**
     * Work out what a rebuild to the sliders' size would do, for the popover to show: sent when
     * it opens and after every step while it is up.
     */
    public static final int BUTTON_REBUILD_PLAN = 502;
    public static final MachineLayout.Box REBUILD_LINE = new MachineLayout.Box("rebuild line", 10, 27, 156, 10);
    public static final MachineLayout.Box REBUILD_PLAN = new MachineLayout.Box("rebuild plan", 10, 39, 156, 10);
    public static final MachineLayout.Box REBUILD_BUTTON = new MachineLayout.Box("rebuild", 10, 55, 77, 15);
    public static final MachineLayout.Box CANCEL_BUTTON = new MachineLayout.Box("cancel", 89, 55, 77, 15);
    /**
     * Where a particular controller's own buttons start.
     *
     * <p>Everything below this belongs to the chassis and to every controller; a window that
     * numbers its own buttons from anywhere else lands on one of them, and whichever handler runs
     * first wins in silence. The Tesla Array's Seed button was 600 and so was Build, so Build
     * seeded a storm the array could not seed and answered nothing
     * ({@code everyMenuButtonHasItsOwnId}).
     */
    public static final int SUBCLASS_BUTTON_START = 600;
    private static final int PREVIEW_SPAN = 64;
    private static final int PREVIEW_HALF = PREVIEW_SPAN / 2;

    protected MultiblockControllerMenu(MenuType<?> type,
                                       int containerId,
                                       Inventory playerInventory,
                                       T machine,
                                       ContainerData data) {
        super(type, containerId, playerInventory, machine, data);
    }

    /**
     * None: the hatches in the shell hold what goes in and what comes out. What is no material but a choice, set by
     * hand like an upgrade, may have slots here: a Drilling Rig's Ore Maps ({@link DrillingRigMenu}).
     */
    @Override
    protected void addMachineSlots() {
    }

    @Override
    protected int machineSlotCount() {
        return 0;
    }

    /** No side panel: the controller's own faces move nothing, the hatches in the shell do, each from its own window. */
    @Override
    protected String haltWord(Halt why) {
        return switch (why) {
            case NO_INPUT, NO_ROOM -> "hatch";
            default -> super.haltWord(why);
        };
    }

    /** A machine that lacks an ingredient names it, and what it would make with it. */
    @Override
    public MutableComponent haltHelp(Halt why) {
        Component named = why == Halt.INGREDIENT_MISSING ? Shortfall.line(wide(DATA_MISSING), wide(DATA_MISSING_FOR)) : null;
        return named == null ? super.haltHelp(why) : named.copy();
    }

    /**
     * What a controller's window says while nothing stands: not formed, the sizes it takes, and
     * how to see the shape. Here rather than in the row that draws it, so the width test can
     * measure them like every other line.
     */
    public List<Component> unformedLines() {
        Extent[] sliders = sliders();
        Component sizes = sliders.length == 1
                ? Component.translatable("gui.actualgenerators.multiblock.size_hint.single",
                        range(sliderMin(sliders[0]), sliderMax(sliders[0])))
                : Component.translatable("gui.actualgenerators.multiblock.size_hint",
                        range(minSize(Extent.WIDTH), maxSize(Extent.WIDTH))
                                + "\u00b7" + range(minSize(Extent.HEIGHT), maxSize(Extent.HEIGHT))
                                + "\u00b7" + range(minSize(Extent.DEPTH), maxSize(Extent.DEPTH)));
        // "Not formed" is the status line's (Halt.NOT_FORMED); these two say how to form it.
        return List.of(
                sizes,
                Component.translatable("gui.actualgenerators.multiblock.shell_hint"));
    }

    /** A size that cannot change is written once rather than as a range of itself. */
    private static String range(int min, int max) {
        return min == max ? Numbers.grouped(min) : Numbers.grouped(min) + "-" + Numbers.grouped(max);
    }

    /** No bar before the structure stands: nothing can be in progress. */
    @Override
    public boolean hasProgressArrow() {
        return formed() && showsProgress();
    }

    @Override
    public boolean arrowOpensRecipes() {
        return true;
    }

    @Override
    public MachineLayout.Box progressBox() {
        return MachineLayout.PROGRESS_UNDER_THE_LINES;
    }

    /** Beside the bar: how long the running operation still takes, or what else {@link #besideTheBar} says. */
    protected MachineLayout.Box timeBox() {
        MachineLayout.Box bar = progressBox();
        MachineLayout.Box line = readoutBox(0);
        int left = bar.x() + bar.width() + 4;
        return new MachineLayout.Box("time left", left, bar.y() + 2, line.x() + line.width() - left, MachineLayout.LINE_HEIGHT);
    }

    @Override
    public List<TextLine> textLines() {
        List<TextLine> lines = super.textLines();
        Component beside = hasProgressArrow() ? besideTheBar() : null;
        if (beside != null) {
            lines.add(new TextLine(timeBox(), beside, true));
        }
        return lines;
    }

    /** The figure beside the bar, or null for none. */
    protected @Nullable Component besideTheBar() {
        int ticks = ticksLeft();
        return ticks > 0 ? timeLeft(ticks) : null;
    }

    public final int ticksLeft() {
        return wide(DATA_TICKS_LEFT);
    }

    private static final int TICKS_A_SECOND = 20;
    private static final int SECONDS_A_MINUTE = 60;

    /** In seconds up to two minutes, in minutes past that; a part of one counts whole, so a short operation reads the same all through. */
    protected static Component timeLeft(int ticks) {
        int seconds = Math.ceilDiv(ticks, TICKS_A_SECOND);
        boolean minutes = seconds > 2 * SECONDS_A_MINUTE;
        return Component.translatable(minutes ? "gui.actualgenerators.time_left.minutes" : "gui.actualgenerators.time_left.seconds",
                        new Numbers.Brief(minutes ? Math.ceilDiv(seconds, SECONDS_A_MINUTE) : seconds))
                .withStyle(style -> style.withColor(WindowColours.rgb(WindowColours.TEXT_MUTED)));
    }

    /** The first line of every multiblock that stands. */
    protected static Component sizeLine(MultiblockControllerBlockEntity.Structure structure) {
        return Component.translatable("gui.actualgenerators.multiblock.standing", structure.describe());
    }

    /** What a generator makes, nought while it makes nothing. */
    protected final Component outputLine() {
        return Component.translatable("gui.actualgenerators.output", TextWidth.number(Math.max(0, energyRate())));
    }

    protected static Component batchLine(int batch) {
        return Component.translatable("gui.actualgenerators.multiblock.batch", Numbers.grouped(batch));
    }

    /** Whether this controller has work to show at all; the arrow is drawn once it is formed. */
    protected boolean showsProgress() {
        return false;
    }

    /** Blocks a running build has left to lay, as the client sees it. */
    public int buildLeft() {
        return data.get(DATA_BUILD_LEFT);
    }

    /** Spots the last build could not use because something was standing in them. */
    public int buildBlocked() {
        return data.get(DATA_BUILD_BLOCKED);
    }

    /** Spots something else's protection refused: another player's claim, spawn, the border. */
    public int buildRefused() {
        return data.get(DATA_BUILD_REFUSED);
    }

    /** Whether the sliders are set to something other than what stands, as the server sees it. */
    public boolean rebuildWanted() {
        return data.get(DATA_REBUILD) != 0;
    }

    /** Blocks the rebuild last asked about would take down. */
    public int planDown() {
        return data.get(DATA_PLAN_DOWN);
    }

    /** Blocks it would lay. */
    public int planUp() {
        return data.get(DATA_PLAN_UP);
    }

    /** Spots something foreign stands in; the rebuild will not start while there are any. */
    public int planBlocked() {
        return data.get(DATA_PLAN_BLOCKED);
    }

    /** The size that stands, named the way the resize popover names it. */
    public Component standingLabel() {
        return machine.sizeName(machine.standingSize(Extent.WIDTH), machine.standingSize(Extent.HEIGHT),
                machine.standingSize(Extent.DEPTH));
    }

    /** The size the sliders show, named the same way. */
    public Component targetLabel() {
        return machine.sizeName(previewSize(Extent.WIDTH), previewSize(Extent.HEIGHT), previewSize(Extent.DEPTH));
    }

    /**
     * The shopping list under the Build tab's name: a line a block the size still takes, how
     * many the player carries of how many it takes, green once that is enough and red until
     * then. What a resize takes down first is as good as carried. Nothing for a player who
     * lays out of nothing (creative).
     */
    public static List<Component> needLines(List<MultiblockControllerBlockEntity.Need> needs, Player player) {
        List<Component> lines = new java.util.ArrayList<>();
        if (player.hasInfiniteMaterials()) {
            return lines;
        }
        for (MultiblockControllerBlockEntity.Need need : needs) {
            int has = player.getInventory().countItem(need.block().asItem()) + Math.min(need.lay(), need.back());
            if (need.instead() != null) {
                has += spare(needs, need.instead(), player);
            }
            Component name = MultiblockControllerBlockEntity.eitherOf(need.instead() == null
                    ? List.of(need.block()) : List.of(need.block(), need.instead()));
            lines.add(Component.translatable("gui.actualgenerators.multiblock.needs", name,
                            Numbers.grouped(has), Numbers.grouped(need.lay()))
                    .withStyle(has >= need.lay() ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        return lines;
    }

    /** Before the press: how many rings a whole band is short of, or that something else stands where it goes, gold where the store that stands would lose the one it has. */
    public static List<Component> roundLines(MultiblockControllerBlockEntity.Round round, Player player) {
        if (round.blocked()) {
            return List.of(Component.translatable("gui.actualgenerators.multiblock.band.blocked").withStyle(round.loses() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        }
        return round.tooFew() == null || player.hasInfiniteMaterials() && !round.loses() ? List.of()
                : List.of(Component.translatable(round.loses() ? "gui.actualgenerators.multiblock.band.loses" : "gui.actualgenerators.multiblock.band.missing",
                                Numbers.grouped(round.missing()), round.tooFew().getName())
                        .withStyle(round.loses() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
    }

    /**
     * Under the shopping list: how many of the blocks that belong inside (a vault's racks, a
     * Depot's Crates) go in with what is in them. They are taken from the player as the walls are,
     * so it is said before the press; none is asked for.
     */
    public static List<Component> fillingLines(MultiblockControllerBlockEntity.@Nullable Filling filling, Player player) {
        List<Component> lines = new java.util.ArrayList<>();
        if (filling == null || player.hasInfiniteMaterials()) {
            return lines;
        }
        int room = filling.room();
        int back = filling.back();
        for (Block block : filling.blocks()) {
            int laid = Math.min(room, player.getInventory().countItem(block.asItem()) + back);
            if (laid > 0) {
                lines.add(Component.translatable(Counted.key("gui.actualgenerators.multiblock.filling", laid), block.getName(), Numbers.grouped(laid))
                        .withStyle(ChatFormatting.GRAY));
            }
            room -= laid;
            back = 0;
        }
        return lines;
    }

    /** How many of a block the player has, or gets back, beyond what the list wants of it for itself. */
    private static int spare(List<MultiblockControllerBlockEntity.Need> needs, Block block, Player player) {
        int spare = player.getInventory().countItem(block.asItem());
        for (MultiblockControllerBlockEntity.Need need : needs) {
            if (need.block() == block) {
                spare += need.back() - need.lay();
            }
        }
        return Math.max(0, spare);
    }

    /** What the Rebuild button says about itself: the blocks come back, and what a machine loses by it. */
    public List<Component> rebuildHints() {
        return List.of(Component.translatable("gui.actualgenerators.multiblock.rebuild.hint").withStyle(ChatFormatting.GRAY));
    }

    /** Whether the popover's Rebuild button does anything: a size to change to, and nothing in the way. */
    public boolean canRebuild() {
        return rebuildWanted() && planBlocked() == 0 && planDown() + planUp() > 0;
    }

    /**
     * The resize popover, over the window's middle while it is up: the question, the plan (or
     * what is in the way, in red), Rebuild and Cancel, and the preview row's eye and steppers on
     * their usual spots under them. Not part of {@link #extraChrome()}: it is a popover and owns
     * the window while it is up.
     */
    public MachineLayout.Box rebuildPanel() {
        return MachineLayout.content(windowHeight());
    }

    /**
     * The words of the resize popover, each in its box: the question, then what a rebuild would
     * do or what stops it, then the buttons a press does something on. The screen draws these
     * and no text of its own.
     */
    public List<PadWindowText.Line> popoverLines() {
        return popoverLines(standingLabel(), targetLabel(), planBlocked(), rebuildWanted(), planDown(), planUp());
    }

    /** {@link #popoverLines()} for any plan, so a test can ask for the ones no rig stands in. */
    public static List<PadWindowText.Line> popoverLines(Component standing, Component target, int blocked, boolean wanted,
                                                        int down, int up) {
        List<PadWindowText.Line> lines = new java.util.ArrayList<>();
        lines.add(PadWindowText.line(PadWindowText.part(REBUILD_LINE, "text", 0, 1, REBUILD_LINE.width(), 8),
                PadWindowText.Tone.TEXT,
                Component.translatable("gui.actualgenerators.multiblock.rebuild.ask", standing, target)));
        MachineLayout.Box plan = PadWindowText.part(REBUILD_PLAN, "text", 0, 1, REBUILD_PLAN.width(), 8);
        if (blocked > 0) {
            lines.add(PadWindowText.line(plan, PadWindowText.Tone.BAD,
                    Component.translatable("gui.actualgenerators.multiblock.rebuild.blocked", Numbers.grouped(blocked))));
        } else if (wanted) {
            lines.add(PadWindowText.line(plan, PadWindowText.Tone.TEXT,
                    Component.translatable("gui.actualgenerators.multiblock.rebuild.plan", Numbers.grouped(down), Numbers.grouped(up))));
        } else {
            lines.add(PadWindowText.line(plan, PadWindowText.Tone.TEXT,
                    Component.translatable("gui.actualgenerators.multiblock.rebuild.same")));
        }
        if (wanted && blocked == 0 && down + up > 0) {
            lines.add(PadWindowText.onButton(REBUILD_BUTTON, PadWindowText.Tone.LIGHT,
                    Component.translatable("gui.actualgenerators.multiblock.rebuild")));
        }
        lines.add(PadWindowText.onButton(CANCEL_BUTTON, PadWindowText.Tone.LIGHT,
                Component.translatable("gui.actualgenerators.multiblock.rebuild.cancel")));
        return lines;
    }

    /**
     * Where a stepper is drawn, hovered and clicked. Three sliders sit where their extent says.
     * One sits in the MIDDLE of the row instead, or two thirds of it would be an empty gap: the
     * Tesla Array's whole shape is one number, and that number is not a width.
     */
    public MachineLayout.Box stepperBox(Extent extent) {
        return MachineLayout.stepper(sliders().length == 1 ? Extent.HEIGHT : extent);
    }

    /** What a stepper is called: its extent's initial, or S for the one number that is the shape. */
    public String stepperName(Extent extent) {
        return "gui.actualgenerators.multiblock."
                + (sliders().length == 1 && extent == Extent.WIDTH ? "size" : extent.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** A stepper's letter and its number, between the box's edge and its arrows. */
    public List<PadWindowText.Line> stepperLines(Extent extent) {
        MachineLayout.Box words = MachineLayout.stepWords(stepperBox(extent));
        return List.of(
                PadWindowText.line(PadWindowText.part(words, "letter", 0, 0, 6, 8), PadWindowText.Tone.MUTED,
                        Component.translatable(stepperName(extent) + ".letter")),
                PadWindowText.aligned(PadWindowText.part(words, "number", 6, 0, words.width() - 6, 8), PadWindowText.Align.RIGHT, 0,
                        PadWindowText.Tone.PLAIN, Component.literal(Numbers.grouped(previewSize(extent)))));
    }

    @Override
    public List<MachineLayout.Box> extraChrome() {
        // The tab hangs off the edge in both states: Build while nothing stands, Resize while
        // something does. The eye and the steppers are there only while nothing stands: once a
        // structure does, the row's place is the machine's own (the ramp, a bar, its lines) and
        // a size is changed through the Resize tab's popover.
        if (!showsBuildTab()) {
            return List.of();
        }
        return formed() ? List.of(MachineLayout.BUILD_TAB) : List.of(MachineLayout.MULTIBLOCK_ROW, MachineLayout.BUILD_TAB);
    }

    /** Whether the window has anything of building and resizing: not where nobody lays the blocks. */
    public final boolean showsBuildTab() {
        return machine.isBuiltOfBlocks();
    }

    @Override
    @Nullable
    public Icons.Icon icon(MachineLayout.Box button) {
        // In the row while nothing stands, in the Resize tab's popover once something does.
        return button.equals(MachineLayout.PREVIEW_BUTTON) ? Icons.EYE : super.icon(button);
    }

    /**
     * Whether the window has the eye and the steppers in its bottom row: exactly when this menu
     * lists the row, so the screen draws no box the layout check was not shown. The Electric
     * Blast Furnace and the plants once drew the row while formed, under their ramp bar, so the
     * overclock overlapped the size button, and no test saw it because the menu had not listed it.
     */
    public final boolean showsPreviewRow() {
        return extraChrome().contains(MachineLayout.MULTIBLOCK_ROW);
    }

    /** What a step with Shift or the right button is of the small one. */
    public static final int BIG_STEP = 4;

    /** With the size while the row has it; the popover that sets another for what stands is the screen's. */
    @Override
    public List<Turn> turns() {
        List<Turn> turns = super.turns();
        if (showsPreviewRow()) {
            turns.addAll(sizeTurns());
        }
        return turns;
    }

    /** The numbers of the size, wherever they are drawn. */
    public final List<Turn> sizeTurns() {
        List<Turn> turns = new ArrayList<>();
        for (Extent extent : sliders()) {
            turns.add(Turn.number(stepperBox(extent), (size, up) -> canStep(extent, up)
                    ? previewButton(extent, (up ? 1 : -1) * (size > 0 ? BIG_STEP : 1) * sizeStep(extent)) : Turn.NOTHING));
        }
        return turns;
    }

    /** Whether a step that way changes the size: an arrow at its end is not drawn. */
    public boolean canStep(Extent extent, boolean up) {
        return up ? previewSize(extent) < sliderMax(extent) : previewSize(extent) > sliderMin(extent);
    }

    /** A controller that takes upgrades shows them in the preview's row, so only once its structure stands. */
    @Override
    protected boolean upgradeSlotsShown() {
        return formed();
    }

    public boolean formed() {
        return machine.isFormed();
    }

    /** The structure as the client's copy of the block entity knows it; null while nothing is formed. */
    public @Nullable MultiblockControllerBlockEntity.Structure structure() {
        return machine.structure();
    }

    /** The extents this machine's window offers a stepper for. */
    public Extent[] sliders() {
        return machine.sliders();
    }

    public int sliderMin(Extent extent) {
        return machine.sliderMin(extent);
    }

    public int sliderMax(Extent extent) {
        return machine.sliderMax(extent);
    }

    public int minSize(Extent extent) {
        return machine.minSize(extent);
    }

    public int maxSize(Extent extent) {
        return machine.maxSize(extent);
    }

    public int sizeStep(Extent extent) {
        return machine.sizeStep(extent);
    }

    /** The size the preview shows for this extent, as synced. */
    public int previewSize(Extent extent) {
        return data.get(DATA_PREVIEW + extent.ordinal());
    }

    /** The button that steps an extent's preview size by {@code step}, up or down. */
    public static int previewButton(Extent extent, int step) {
        return BUTTON_PREVIEW_START + extent.ordinal() * PREVIEW_SPAN
                + Math.clamp(step, -PREVIEW_HALF, PREVIEW_HALF - 1) + PREVIEW_HALF;
    }

    /**
     * Live view of a controller, read by the server and mirrored to the client each tick: what the
     * preview, the build and the resize show, and then the numbers of the one machine.
     */
    protected abstract static class MultiblockData<M extends MultiblockControllerBlockEntity> extends MachineMenu.MachineData<M> {
        protected MultiblockData(M machine, int size) {
            super(machine, size);
        }

        @Override
        protected final int extra(int index) {
            // By its place and never by its sign: the low half of a long time is a negative number.
            return index < MULTIBLOCK_DATA_SIZE ? previewData(machine, index) : own(index);
        }

        /** Values of this controller alone, at indices from {@code MULTIBLOCK_DATA_SIZE} up. */
        protected abstract int own(int index);
    }

    /** What the window of every controller shows. */
    private static int previewData(MultiblockControllerBlockEntity machine, int index) {
        if (index == DATA_BUILD_LEFT) {
            return machine.buildLeft();
        }
        if (index == DATA_BUILD_BLOCKED) {
            return machine.buildBlocked();
        }
        if (index == DATA_BUILD_REFUSED) {
            return machine.buildRefused();
        }
        if (index == DATA_REBUILD) {
            return machine.rebuildWanted() ? 1 : 0;
        }
        if (index == DATA_PLAN_DOWN) {
            return machine.planDown();
        }
        if (index == DATA_PLAN_UP) {
            return machine.planUp();
        }
        if (index == DATA_PLAN_BLOCKED) {
            return machine.planBlocked();
        }
        if (index == DATA_TICKS_LEFT) {
            return MachineData.low(machine.ticksLeft());
        }
        if (index == DATA_TICKS_LEFT + 1) {
            return MachineData.high(machine.ticksLeft());
        }
        if (index == DATA_MISSING || index == DATA_MISSING_FOR) {
            return MachineData.low(index == DATA_MISSING ? machine.shortfall().missing() : machine.shortfall().product());
        }
        if (index == DATA_MISSING + 1 || index == DATA_MISSING_FOR + 1) {
            return MachineData.high(index == DATA_MISSING + 1 ? machine.shortfall().missing() : machine.shortfall().product());
        }
        int extent = index - DATA_PREVIEW;
        return extent >= 0 && extent < Extent.values().length ? machine.previewSize(Extent.values()[extent]) : -1;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_BUILD) {
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                machine.startBuild(server);
            }
            return true;
        }
        if (id == BUTTON_REBUILD) {
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                machine.startRebuild(server);
            }
            return true;
        }
        if (id == BUTTON_REBUILD_PLAN) {
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                machine.planRebuild(server);
            }
            return true;
        }
        int button = id - BUTTON_PREVIEW_START;
        if (button >= 0 && button < Extent.values().length * PREVIEW_SPAN) {
            Extent extent = Extent.values()[button / PREVIEW_SPAN];
            machine.setPreviewSize(extent, machine.previewSize(extent) + button % PREVIEW_SPAN - PREVIEW_HALF);
            return true;
        }
        return super.clickMenuButton(player, id);
    }
}
