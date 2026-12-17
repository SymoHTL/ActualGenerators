package dev.symo.actualgenerators.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The window of a multiblock controller: no side configuration, because the controller's own
 * faces move nothing and the hatches in the shell do; the structure as the client's copy of the
 * block entity knows it; and, while none stands, the preview row along the bottom. The preview's
 * three sizes are the controller's and travel as container data; a stepper click is a menu
 * button carrying the extent and the step, and the server clamps and keeps it.
 *
 * <p>No slots and no tank either: the hatches hold those and have windows of their own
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
    /** Where a controller's own data starts: after the three sizes (a constant, so it can label a switch case). */
    public static final int MULTIBLOCK_DATA_SIZE = BASE_DATA_SIZE + 10;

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
    /**
     * The resize popover, over the window's middle while it is up: the question, the plan (or
     * what is in the way, in red), Rebuild and Cancel, and the preview row's eye and steppers on
     * their usual spots under them. Not part of {@link #extraChrome()}: it is a popover and owns
     * the window while it is up.
     */
    public static final MachineLayout.Box REBUILD_PANEL = new MachineLayout.Box("rebuild panel", 4, 36, 168, 62);
    public static final MachineLayout.Box REBUILD_LINE = new MachineLayout.Box("rebuild line", 8, 40, 160, 10);
    public static final MachineLayout.Box REBUILD_PLAN = new MachineLayout.Box("rebuild plan", 8, 50, 160, 10);
    public static final MachineLayout.Box REBUILD_BUTTON = new MachineLayout.Box("rebuild", 8, 61, 78, 13);
    public static final MachineLayout.Box CANCEL_BUTTON = new MachineLayout.Box("cancel", 90, 61, 78, 13);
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

    /** No side panel: the controller's own faces move nothing, the hatches in the shell do, each from its own window. */
    @Override
    public boolean hasSideConfig() {
        return false;
    }

    /** The preview and its three sizes. A window that shows something else there once the structure stands overrides. */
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
        return List.of(
                Component.translatable("gui.actualgenerators.multiblock.unformed")
                        .withStyle(ChatFormatting.DARK_RED),
                sizes,
                Component.translatable("gui.actualgenerators.multiblock.shell_hint"));
    }

    /** A size that cannot change is written once rather than as a range of itself. */
    private static String range(int min, int max) {
        return min == max ? String.valueOf(min) : min + "-" + max;
    }

    /**
     * No arrow before the structure stands: nothing can be in progress, and those twenty-four
     * pixels are the middle readout line's while it is not there.
     */
    @Override
    public boolean hasProgressArrow() {
        return formed() && showsProgress();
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

    @Override
    public List<MachineLayout.Box> extraChrome() {
        // The tab hangs off the edge in both states: Build while nothing stands, Resize while
        // something does. The eye and the steppers are there only while nothing stands: once a
        // structure does, the row's place is the machine's own (the ramp, a bar, its lines) and
        // a size is changed through the Resize tab's popover.
        return formed() ? List.of(MachineLayout.BUILD_TAB) : List.of(MachineLayout.MULTIBLOCK_ROW, MachineLayout.BUILD_TAB);
    }

    /**
     * Whether the window has the eye and the steppers in its bottom row: exactly when this menu
     * lists the row, so the screen draws no box the layout check was not shown. The Electric
     * Blast Furnace and the plants drew the row while formed, under their ramp bar, and no test
     * saw it because the menu had not listed it (Symo, 2026-12-17: "Electric blast furnance
     * overclock overlaps with the size button").
     */
    public final boolean showsPreviewRow() {
        return extraChrome().contains(MachineLayout.MULTIBLOCK_ROW);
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

    /** For a controller's {@code MachineData.extra}: the preview sizes, or -1 when the index is not one of them. */
    protected static int previewData(MultiblockControllerBlockEntity machine, int index) {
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
