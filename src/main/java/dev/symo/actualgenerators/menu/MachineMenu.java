package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.KeptFilter;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.MachineTuning;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeInventory;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.ChatFormatting;
import dev.symo.actualgenerators.stats.CountedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The menu every machine shares: upgrade slots, the player's inventory, and the synced values a
 * machine screen needs to draw itself.
 *
 * <p>Configuration changes travel back as menu button presses rather than custom packets — the
 * vanilla path already validates that the player has the menu open and is in range.
 *
 * <p>One thing to know before adding a value here: vanilla syncs container data as a
 * <em>signed 16-bit</em> number. Anything that can exceed 32,767 — an FE reading, most obviously —
 * has to travel in pieces: two slots for an int, reassembled with {@link #wide}, and four for the
 * FE amounts, which are longs, reassembled with {@link #huge}. Anything that is really a fraction
 * is sent as permille rather than as two tick counts.
 */
public abstract class MachineMenu<T extends MachineBlockEntity> extends AbstractContainerMenu implements Turns, WindowAnswer.Holder, FilterHost {
    // --- synced value indices, shared by every machine ---
    /** FE currently stored: a long, so four slots, least significant first. */
    public static final int DATA_ENERGY = 0;
    /** Buffer size, same shape. */
    public static final int DATA_CAPACITY = 4;
    /** FE/t being generated (positive) or spent (negative). An int, so two slots. */
    public static final int DATA_RATE_LO = 8;
    public static final int DATA_RATE_HI = 9;
    /** How far up the overclock ramp the machine is, in thousandths. */
    public static final int DATA_OVERCLOCK_PERMILLE = 10;
    public static final int DATA_REDSTONE_MODE = 11;
    /** 18 values: one per {@link TransferKind} per {@link RelativeSide}. */
    public static final int DATA_SIDES_START = 12;
    public static final int DATA_SIDES_COUNT = 18;
    /** The auto push/pull flags, as the bitmask {@link SideConfig#autoMask()} keeps them in. */
    public static final int DATA_AUTO = DATA_SIDES_START + DATA_SIDES_COUNT;
    /** Why the machine is not working, a {@link Halt} by ordinal. */
    public static final int DATA_HALT = DATA_AUTO + 1;
    /** Whether it is at work, which neither the FE nor the reason says: work that was paid for ticks ago moves none. */
    public static final int DATA_AT_WORK = DATA_HALT + 1;
    public static final int BASE_DATA_SIZE = DATA_AT_WORK + 1;
    /** The status line is bad news, in the red the furnace's cold line has. */
    static final int HALT_COLOUR = WindowColours.rgb(WindowColours.WRONG);
    static final int WAITS_COLOUR = WindowColours.rgb(WindowColours.WAITS);
    static final int WORKS_COLOUR = WindowColours.rgb(WindowColours.GOOD);

    /** The scale fractions are sent on, since a fraction cannot ride a 16-bit integer. */
    public static final int PERMILLE = 1000;

    // --- button ids ---
    public static final int BUTTON_CYCLE_REDSTONE = 0;
    /** Flips a two-way machine round. Ignored by machines that only run one way. */
    public static final int BUTTON_TOGGLE_MODE = 1;
    /** Moves fluid between the tank and whatever container the cursor carries. */
    public static final int BUTTON_TANK = 2;
    /** The redstone mode one back: a right click on the button {@link #BUTTON_CYCLE_REDSTONE} is a left click on. */
    public static final int BUTTON_CYCLE_REDSTONE_BACK = 3;
    /** Opens what went through the block over time, where it is one that counts ({@link #hasStatistics}). */
    public static final int BUTTON_STATISTICS = 4;
    /** Opens the Filter in its slot, which stays there ({@link #opensFilter}). */
    public static final int BUTTON_FILTER = 5;
    /** The same for the Filter that says which drops it keeps. */
    public static final int BUTTON_KEPT_FILTER = 6;
    /** Face buttons are {@code BUTTON_SIDES_START + kind * 6 + side}: the face's mode one on. See {@link #sideButton}. */
    public static final int BUTTON_SIDES_START = 100;
    /** The same faces, the mode one back: a right click. */
    public static final int BUTTON_SIDES_BACK_START = 150;
    /** Auto push/pull toggles are {@code BUTTON_AUTO_START + kind * 2 + (push ? 1 : 0)}. */
    public static final int BUTTON_AUTO_START = 200;

    /**
     * The first slot of the window's bottom row. The upgrades stood here until 2026-12-17 and
     * are in the upgrade panel now ({@link #upgradeRows()}); the Energy Injector's reach slots
     * and the Flux Coupler's own upgrade still start from it.
     */
    public static final int UPGRADE_SLOT_X = 8;
    public static final int UPGRADE_SLOT_Y = 78;
    /** What an upgrade buys, what it costs, and a line that says nothing is fitted. */
    public static final int BUYS_COLOUR = WindowColours.rgb(WindowColours.TEXT_GOOD);
    public static final int COSTS_COLOUR = WindowColours.rgb(WindowColours.TEXT_BAD);
    public static final int MUTED_COLOUR = WindowColours.rgb(WindowColours.TEXT_MUTED);
    private static final int PLAYER_INVENTORY_X = MachineLayout.column(0) + 1;
    /** The player's slots stand this far above the window's lower edge, however tall it is. */
    private static final int PLAYER_INVENTORY_UP = 82;
    private static final int HOTBAR_UP = 24;

    protected final T machine;
    protected final ContainerData data;
    private final Player player;
    private final ContainerLevelAccess access;
    private final WindowAnswer.Shown answers = new WindowAnswer.Shown();
    private final DataSlot answer;
    private int upgradeSlotCount;
    private int tierSlotCount;
    /** The slots for the block's Filters, in the window of one that has any: what it works on, and after it what of its drops it keeps. */
    private final List<FilterSlot> filterSlots = new ArrayList<>(2);
    /**
     * Whether the upgrade panel is out. A screen's own business: the server never hears of it
     * and keeps it true, so a layout test sees the panel and a slot's rules are the same with
     * the panel shut (a shift-click still fits an upgrade).
     */
    private boolean upgradesOpen = true;

    protected MachineMenu(MenuType<?> type,
                          int containerId,
                          Inventory playerInventory,
                          T machine,
                          ContainerData data) {
        super(type, containerId);
        this.machine = machine;
        this.data = data;
        this.player = playerInventory.player;
        this.access = ContainerLevelAccess.create(machine.getLevel(), machine.getBlockPos());

        addMachineSlots();
        addFilterSlots();
        addUpgradeSlots();
        addTierSlot();
        PlayerSlots.add(this::addSlot, playerInventory, PLAYER_INVENTORY_X, windowHeight() - PLAYER_INVENTORY_UP,
                windowHeight() - HOTBAR_UP, PlayerSlots.NONE_LOCKED);
        addDataSlots(data);
        answer = addDataSlot(answers.slot(player));
    }

    /** Machine-specific slots. Added first so their indices are stable and low. */
    protected abstract void addMachineSlots();

    /** The block a player must still be standing near for the menu to stay open. */
    protected abstract Block machineBlock();

    // ------------------------------------------------------------------ the Filter

    /** A slot for one of the block's Filters, after the machine's own slots and before the upgrades. */
    public static final class FilterSlot extends MachineSlot {
        private final boolean kept;
        private final @Nullable Icons.Icon sign;

        FilterSlot(IItemHandler handler, MachineLayout.Box frame, boolean kept, @Nullable Icons.Icon sign) {
            super(handler, 0, frame.x() + 1, frame.y() + 1);
            this.kept = kept;
            this.sign = sign;
        }

        /** Whether it is the one for the Filter that says which drops are kept. */
        public boolean isForDrops() {
            return kept;
        }

        /** The button that opens the Filter in it. */
        public int button() {
            return kept ? BUTTON_KEPT_FILTER : BUTTON_FILTER;
        }

        /** What tells one slot from the other, on the empty one and on the Filter in it alike; null where there is but one. */
        public @Nullable Icons.Icon sign() {
            return sign;
        }

        /** The corner of the slot the sign stands in. */
        public MachineLayout.Box signBox() {
            return new MachineLayout.Box(kept ? "kept filter sign" : "filter sign", x, y, 9, 9);
        }

        /** The pencil on the Filter that lies here: a click on it opens the Filter, as a right click on the slot does. */
        public MachineLayout.Box pencil() {
            return new MachineLayout.Box(kept ? "kept filter pencil" : "filter pencil", x + 7, y + 7, 9, 9);
        }
    }

    private void addFilterSlots() {
        KeptFilter drops = machine.keptFilter();
        if (machine.filterSlot() instanceof IItemHandler filters) {
            filterSlots.add(new FilterSlot(filters, filterSlotBox(), false, drops == null ? null : Icons.SMALL_TARGET));
        }
        if (drops != null) {
            filterSlots.add(new FilterSlot(drops, keptFilterSlotBox(), true, Icons.SMALL_ITEM));
        }
        filterSlots.forEach(this::addSlot);
    }

    /** Where the Filter's slot stands: first in the bottom row, where nothing else of a machine does. */
    protected MachineLayout.Box filterSlotBox() {
        return new MachineLayout.Box("filter slot", MachineLayout.column(0), MachineLayout.row(3), MachineLayout.PITCH, MachineLayout.PITCH);
    }

    /** The one for the drops: right beside it. */
    private MachineLayout.Box keptFilterSlotBox() {
        MachineLayout.Box first = filterSlotBox();
        return new MachineLayout.Box("kept filter slot", first.x() + MachineLayout.PITCH, first.y(), first.width(), first.height());
    }

    /** Every slot for a Filter, in the order a shift-click fills them. */
    public List<FilterSlot> filterSlots() {
        return filterSlots;
    }

    /** The slot for the block's Filter; null in the window of a block that has none. */
    public @Nullable FilterSlot filterSlot() {
        return slotFor(BUTTON_FILTER);
    }

    /** The slot for the Filter that says which drops it keeps; null in the window of a block that has none. */
    public @Nullable FilterSlot keptFilterSlot() {
        return slotFor(BUTTON_KEPT_FILTER);
    }

    private @Nullable FilterSlot slotFor(int button) {
        return filterSlots.stream().filter(slot -> slot.button() == button).findFirst().orElse(null);
    }

    /**
     * What the slot is for, said on the empty one and on the Filter in it: what a Filter there says to this machine, and where it has two
     * slots also how a thing gets onto it. Every line but the first is one row of a tooltip, and the first is two. Nobody is told to put
     * one where one lies.
     */
    public List<Component> filterSlotHint(FilterSlot slot) {
        String key = "gui.actualgenerators.filter_slot." + (slot.isForDrops() ? "kept" : BuiltInRegistries.BLOCK.getKey(machineBlock()).getPath());
        List<Component> lines = new ArrayList<>(List.of(Component.translatable(slot.hasItem() ? key + ".filled" : key)));
        if (machine.keptFilter() != null) {
            lines.add(Component.translatable(key + ".how").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(key + ".also").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    /** Whether a right click on that slot with nothing in the hand opens a Filter: one lies in it. */
    public boolean opensFilter(FilterSlot slot) {
        return slot.getItem().getItem() instanceof FilterItem && getCarried().isEmpty();
    }

    /** The window of the Filter in the slot, while it stays there; leads back to this one. */
    private boolean openFilter(Player player, @Nullable FilterSlot slot) {
        if (!(player instanceof ServerPlayer serverPlayer) || slot == null || !opensFilter(slot)) {
            return false;
        }
        if (FilterMenu.isOpen(serverPlayer.server, slot.getItemHandler(), slot.getSlotIndex())) {
            WindowAnswer.tell(player, WindowAnswer.SLOT_BUSY);
            return true;
        }
        Windows.openFrom(serverPlayer, Windows.of(machine), viewer -> FilterMenu.open(viewer, this, slot));
        return true;
    }

    @Override
    public void writeFilter(IItemHandler filters, int slot, ItemStack written) {
        filterSlots.stream().filter(each -> each.getItemHandler() == filters).forEach(each -> each.set(written));
    }

    /** Whether the thing in that slot of the player's goes where a Filter of the block goes: it is one, and a slot for one is empty. */
    protected final boolean goesToTheFilterSlot(int index) {
        return slots.get(index).getItem().getItem() instanceof FilterItem && filterSlots.stream().anyMatch(slot -> !slot.hasItem());
    }

    @Override
    public WindowAnswer.Shown answers() {
        return answers;
    }

    /**
     * One slot per upgrade type the machine can use, each a row of the upgrade panel under the
     * tier's. A machine that takes only energy upgrades shows one row rather than three slots
     * it would refuse.
     */
    private void addUpgradeSlots() {
        int first = machine.acceptsTier() ? 1 : 0;
        int shown = 0;
        for (UpgradeType type : UpgradeType.all()) {
            if (!machine.acceptsUpgrade(type)) {
                continue;
            }
            addSlot(new UpgradeSlot(machine.upgradeInventory(), type, first + shown,
                    this::upgradeSlotsShown, this::upgradesOpen));
            shown++;
        }
        upgradeSlotCount = shown;
    }

    /**
     * Whether the machine takes its upgrades right now. Always on a chassis; a controller that
     * takes upgrades takes them only while its structure stands, and a slot that is not shown
     * is neither drawn nor clicked nor filled by a shift-click.
     */
    protected boolean upgradeSlotsShown() {
        return true;
    }

    /** Whether the upgrade panel is out; see the field. */
    public boolean upgradesOpen() {
        return upgradesOpen;
    }

    /** The screen's: it opens and shuts the panel, and nothing is sent. */
    public void setUpgradesOpen(boolean open) {
        upgradesOpen = open;
    }

    /**
     * Whether the window has the upgrade tab: it has a tier or an upgrade slot, and the machine
     * takes upgrades right now.
     */
    public boolean hasUpgradeTab() {
        return upgradeSlotCount + tierSlotCount > 0 && upgradeSlotsShown();
    }

    /**
     * Where this window's side panel stands: under the upgrade tab in a window that can have
     * one (decided by its slots, so the panel never moves while the window is open), at the
     * top of the bay in the rest.
     */
    public MachineLayout.Box sidePanel() {
        return hasStatistics() ? MachineLayout.SIDE_PANEL_UNDER_TWO_TABS
                : upgradeSlotCount + tierSlotCount > 0 ? MachineLayout.SIDE_PANEL_UNDER_TAB : MachineLayout.SIDE_PANEL;
    }

    /** The upgrade panel as this window draws it: a row for the tier and one for every upgrade it takes. */
    public MachineLayout.Box upgradePanel() {
        return MachineLayout.upgradePanel(upgradeSlotCount + tierSlotCount);
    }

    /** How far this window reaches past its left edge: the upgrade panel while it is out. */
    public int besideLeft() {
        return hasUpgradeTab() && upgradesOpen ? -upgradePanel().x() : 0;
    }

    /** And past its right one: the side panel with its border while that is out, or the tabs. */
    public int besideRight(boolean sidesOut) {
        return sidesOut ? sidePanel().x() + sidePanel().width() + 1 - MachineLayout.WIDTH : MachineLayout.BAY_WIDTH;
    }

    /**
     * True when this machine is paid in FE rather than paying it, which flips what a worse number
     * looks like: a consumer's price for running hot is power drawn, a generator's is yield lost.
     */
    public boolean isGenerator() {
        return false;
    }

    /** One row of the upgrade panel: its slot, and the lines beside it, each in its box. */
    public record UpgradeRow(Slot slot, List<TextLine> lines) {
    }

    /**
     * The rows of the upgrade panel as they read right now: the tier's first, then one for every
     * upgrade the machine takes. A row says what is fitted and what that buys (green) and costs
     * (red), each figure the row's own: the price of speed and the price of overclock multiply.
     *
     * <p>They are built here for the reason every line is: a test cannot measure what a screen
     * makes up. They are not among {@link #textLines()}, whose check writes every number as
     * wide as a number gets; these are counts and factors with a ceiling, and
     * {@code MachineFrameworkTests.everyRowOfTheUpgradePanelFits} sweeps every count of them.
     */
    public List<UpgradeRow> upgradeRows() {
        List<UpgradeRow> rows = new ArrayList<>();
        for (Slot slot : slots) {
            if (slot instanceof TierSlot) {
                rows.add(0, new UpgradeRow(slot, boxed(0, tierLines(tier()))));
            } else if (slot instanceof UpgradeSlot upgrade) {
                UpgradeType type = upgrade.upgradeType();
                rows.add(new UpgradeRow(slot, boxed(upgrade.row(),
                        upgradeLines(type, installedUpgrades(type), maxUpgrades(type)))));
            }
        }
        return rows;
    }

    private static List<TextLine> boxed(int row, List<Component> lines) {
        List<TextLine> boxed = new ArrayList<>(lines.size());
        for (int line = 0; line < lines.size() && line < MachineLayout.UPGRADE_ROW_LINES; line++) {
            boxed.add(new TextLine(MachineLayout.upgradeLine(row, line), lines.get(line)));
        }
        return boxed;
    }

    /** The tier row's lines: the tier and what it buys this machine; none for one that takes no tier. */
    public List<Component> tierLines(MachineTier tier) {
        return List.of();
    }

    /** What the tier slot's tooltip says a tier buys this machine. */
    public List<Component> tierEffects(MachineTier tier) {
        return List.of();
    }

    /** An upgrade row's lines with {@code installed} of its type fitted. */
    public List<Component> upgradeLines(UpgradeType type, int installed, int max) {
        List<Component> lines = new ArrayList<>(MachineLayout.UPGRADE_ROW_LINES);
        lines.add(Component.translatable("gui.actualgenerators.upgrades.row",
                Component.translatable("gui.actualgenerators.upgrades.type." + type.name().toLowerCase(java.util.Locale.ROOT)), Numbers.grouped(installed), Numbers.grouped(max)));
        if (installed <= 0) {
            lines.add(nothingFitted());
            return lines;
        }
        MachineTuning tuning = tuning();
        switch (type) {
            case ENERGY -> {
                if (baseCapacity() > 0) {
                    lines.add(buys("buffer", tuning.capacity(baseCapacity(), installed) / (double) baseCapacity()));
                }
                if (baseTransferRate() > 0) {
                    int rate = tuning.transferRate(baseTransferRate(), installed);
                    lines.add(rate == Integer.MAX_VALUE
                            ? Component.translatable("gui.actualgenerators.upgrades.buys.uncapped")
                                    .withStyle(style -> style.withColor(BUYS_COLOUR))
                            : buys("transfer", rate / (double) baseTransferRate()));
                }
            }
            case SPEED -> {
                lines.add(buys("speed", tuning.speedMultiplier(installed)));
                lines.add(priceOfSpeed(tuning, tuning.speedMultiplier(installed)));
            }
            case OVERCLOCK -> {
                lines.add(buys("peak", tuning.peakOverclockMultiplier(installed)));
                lines.add(priceOfSpeed(tuning, tuning.peakOverclockMultiplier(installed)));
            }
            case STACK -> {
                int batch = tuning.maxBatch(installed);
                lines.add(buys("batch", batch));
                // A generator paid per item earns with the batch and pays nothing for it; only a
                // consumer's power bill grows.
                if (!isGenerator()) {
                    lines.add(costs("power", Numbers.multiplier(batch)));
                }
            }
        }
        return lines;
    }

    /** The price of running hot: a consumer pays it in power drawn, a generator in yield an item. */
    private Component priceOfSpeed(MachineTuning tuning, double speed) {
        return isGenerator()
                ? costs("yield", Numbers.grouped(Math.round(tuning.generatorEfficiency(speed) * 100)))
                : costs("power", Numbers.multiplier(tuning.energyCostMultiplier(speed)));
    }

    protected static Component nothingFitted() {
        return Component.translatable("gui.actualgenerators.upgrades.none").withStyle(style -> style.withColor(MUTED_COLOUR));
    }

    protected static Component buys(String what, double factor) {
        return Component.translatable("gui.actualgenerators.upgrades.buys." + what, Numbers.multiplier(factor))
                .withStyle(style -> style.withColor(BUYS_COLOUR));
    }

    private static Component costs(String what, String figure) {
        return Component.translatable("gui.actualgenerators.upgrades.costs." + what, figure)
                .withStyle(style -> style.withColor(COSTS_COLOUR));
    }

    /** How many upgrade slots this menu actually shows. */
    public int upgradeSlotCount() {
        return upgradeSlotCount;
    }

    /**
     * The tier slot, on machines that take a tier: the first row of the upgrade panel.
     * Generators do not, so theirs never appears.
     */
    private void addTierSlot() {
        if (machine.acceptsTier()) {
            addSlot(new TierSlot(machine.tierSlot(), this::upgradesOpen));
            tierSlotCount = 1;
        }
    }

    /**
     * A slot over a machine's own inventory, which holds far more than one stack.
     *
     * <p>An input slot is sized to hold several operations' worth, so it can be sitting on
     * hundreds of items. Vanilla's {@code ItemStack} codec refuses a count over 99, so a pile
     * that big must never reach a player's cursor, from where it would be dropped as one
     * unsaveable item entity or put in a chest that then cannot be written. One click takes one
     * stack and the rest stays in the slot, which is how every other mod's oversized slot
     * behaves. Shift-clicking is unaffected: it fills the player's slots a stack at a time
     * anyway.
     */
    public static class MachineSlot extends BlockSlot {
        public MachineSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }
    }

    /** What the machine made: taken out of, never put into. */
    protected static class ResultSlot extends MachineSlot {
        ResultSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    /** A slot past a stack gives a stack at a time, by a key and by a swap too. */
    @Override
    public void clicked(int slotId, int button, net.minecraft.world.inventory.ClickType clickType, Player player) {
        if (!BlockSlot.clickedPastAStack(this, slotId, button, clickType, player)) {
            super.clicked(slotId, button, clickType, player);
        }
    }

    /** The one slot that holds the block's own tier; the screen hints and explains it. */
    public static class TierSlot extends BlockSlot {
        private final java.util.function.BooleanSupplier open;

        TierSlot(IItemHandler handler, java.util.function.BooleanSupplier open) {
            super(handler, 0, MachineLayout.upgradeSlotX(), MachineLayout.upgradeSlotY(0));
            this.open = open;
        }

        /** Drawn and clicked only while the panel is out; a shift-click fits a tier either way. */
        @Override
        public boolean isActive() {
            return open.getAsBoolean();
        }
    }

    public MachineTier tier() {
        return machine.tier();
    }

    /** An upgrade slot that knows what belongs in it, so the screen can label and hint it. */
    public static class UpgradeSlot extends BlockSlot {
        private final UpgradeType type;

        private final int row;
        private final java.util.function.BooleanSupplier shown;
        private final java.util.function.BooleanSupplier open;

        UpgradeSlot(UpgradeInventory inventory, UpgradeType type, int row,
                    java.util.function.BooleanSupplier shown, java.util.function.BooleanSupplier open) {
            super(inventory, type.ordinal(), MachineLayout.upgradeSlotX(), MachineLayout.upgradeSlotY(row));
            this.type = type;
            this.row = row;
            this.shown = shown;
            this.open = open;
        }

        /** Which row of the upgrade panel it is. */
        public int row() {
            return row;
        }

        /**
         * Drawn and clicked while the machine takes upgrades and the panel is out. What it
         * takes ({@link #mayPlace}) does not ask about the panel, so a shift-click fits an
         * upgrade with the panel shut, the same on the client that guesses and the server
         * that decides.
         */
        @Override
        public boolean isActive() {
            return shown.getAsBoolean() && open.getAsBoolean();
        }

        @Override
        public boolean mayPlace(net.minecraft.world.item.ItemStack stack) {
            return shown.getAsBoolean() && super.mayPlace(stack);
        }

        public UpgradeType upgradeType() {
            return type;
        }
    }

    /**
     * How tall the window is. A constant, asked while the menu is still being made: a window that
     * shows more than fits in {@link MachineLayout#HEIGHT} says so here, and its slots, its
     * "Inventory" and its status line move down with it.
     */
    public int windowHeight() {
        return MachineLayout.HEIGHT;
    }

    // ------------------------------------------------------------------ synced values

    /** As much of a number as the sixteen bits of a data slot can say. */
    static int inASlot(int value) {
        return Math.clamp(value, Short.MIN_VALUE, Short.MAX_VALUE);
    }

    /** Reassembles an int that was too wide for one 16-bit data slot. */
    protected int wide(int lowIndex) {
        return (data.get(lowIndex + 1) << 16) | (data.get(lowIndex) & 0xFFFF);
    }

    /** A number that is sent in thousandths, as the share it is: 1 is all of it. */
    protected final double share(int index) {
        return data.get(index) / (double) PERMILLE;
    }

    /** A tank's contents as they are sent, never the client's stale copy of the block. */
    protected final FluidStack fluid(int fluidLow, int amountLow) {
        int amount = wide(amountLow);
        Fluid fluid = BuiltInRegistries.FLUID.byId(wide(fluidLow));
        return amount <= 0 || fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    /** Reassembles a long from four slots, least significant first. */
    protected long huge(int firstIndex) {
        long value = 0;
        for (int piece = 3; piece >= 0; piece--) {
            value = (value << 16) | (data.get(firstIndex + piece) & 0xFFFFL);
        }
        return value;
    }

    public long energyStored() {
        return huge(DATA_ENERGY);
    }

    public long energyCapacity() {
        return huge(DATA_CAPACITY);
    }

    /** FE/t the machine is producing (positive) or spending (negative) right now. */
    public int energyRate() {
        return wide(DATA_RATE_LO);
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byOrdinal(data.get(DATA_REDSTONE_MODE));
    }

    /** Why the machine is not working, as its last tick said it; {@link Halt#NONE} while it works. */
    public Halt halt() {
        return Halt.byOrdinal(data.get(DATA_HALT));
    }

    /** What the player can do about this reason, in one or two sentences: the status line's tooltip. */
    public MutableComponent haltHelp(Halt why) {
        String word = haltWord(why);
        return Component.translatable(why.helpKey() + (word.isEmpty() ? "" : "." + word));
    }

    /**
     * The word a reason's sentence goes by where the same reason wants another remedy in this window: empty for the
     * sentence every machine shares. Gate {@code everyReasonSaysWhatToDo}.
     */
    protected String haltWord(Halt why) {
        return switch (why) {
            case REDSTONE -> redstoneMode() == RedstoneMode.WITHOUT_SIGNAL ? "without_signal" : "with_signal";
            case NO_ENERGY_HATCH -> isGenerator() ? "generator" : "";
            default -> "";
        };
    }

    /** The number in that reason's line, in a window whose machine has such a reason. */
    protected long haltNumber() {
        return 0;
    }

    /**
     * True when this machine's window draws the overclock ramp bar: the machine's own answer.
     *
     * <p>False for a machine that converts nothing, where the bar could never move — a battery is
     * not slow, it is just full — and for a multiblock that does not stand.
     */
    public final boolean hasRamp() {
        return machine.hasRamp();
    }

    /**
     * True when this machine's window draws the energy bar on the right.
     *
     * <p>False for the one machine with no energy in it at all, the Crude Blast Furnace: the
     * meter is baked into the window sheet, so the screen covers it, and the tooltip goes with it.
     */
    public boolean hasEnergyBar() {
        return true;
    }

    /**
     * True when this machine's window draws the tall gauge on the right.
     *
     * <p>It lives on the menu rather than the screen so that the layout test, which cannot load a
     * client class, knows whether {@link MachineLayout#gauge()} is occupied.
     */
    public boolean hasGauge() {
        return false;
    }

    /**
     * True when this machine's window draws the mode button, for a machine that runs two ways.
     *
     * <p>Here for the same reason as {@link #hasGauge()}: the layout test has to know whether
     * {@link #modeButton()} is occupied, and it cannot ask a screen.
     */
    public boolean hasModeButton() {
        return false;
    }

    /**
     * True when this machine's window draws the redstone button: a signal holds work, and what has none of its own
     * ({@link MachineBlockEntity#heedsRedstone}) draws no button and refuses the click. A hatch has no redstone mode, only
     * the auto-input and auto-output settings that the machines have too.
     */
    public final boolean hasRedstoneButton() {
        return machine.heedsRedstone();
    }

    /** Where a window has what every machine's has; one that is taller may stand them lower. */
    public MachineLayout.Box redstoneButton() {
        return MachineLayout.REDSTONE_BUTTON;
    }

    public MachineLayout.Box configButton() {
        return MachineLayout.CONFIG_BUTTON;
    }

    /** The coloured part of the energy bar. */
    public MachineLayout.Box energyFill() {
        return MachineLayout.ENERGY_FILL;
    }

    /** The coloured part of the tank, in a window that has one. */
    public MachineLayout.Box tankFill() {
        return MachineLayout.TANK_FILL;
    }

    /** The coloured part of the ramp bar, in a window that has one. */
    public MachineLayout.Box rampFill() {
        return MachineLayout.OVERCLOCK_FILL;
    }

    /** What of all this the window draws, each at its full extent. */
    public List<MachineLayout.Box> sharedChrome() {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(WindowText.TITLE, WindowText.inventoryBox(windowHeight())));
        if (hasEnergyBar()) {
            boxes.add(energyFill().grow(1));
        }
        if (hasRedstoneButton()) {
            boxes.add(redstoneButton());
        }
        if (hasSideConfig()) {
            boxes.add(configButton());
        }
        return boxes;
    }

    /**
     * True when this machine's window draws the progress arrow.
     *
     * <p>Same reason as {@link #hasGauge()}: the layout test has to know whether
     * {@link #progressBox()} is occupied, and it cannot ask a screen.
     */
    public boolean hasProgressArrow() {
        return false;
    }

    /**
     * True when the recipe viewer has pages for this machine: a click on the arrow opens them, and
     * the arrow's tooltip says so where a viewer is installed.
     */
    public boolean arrowOpensRecipes() {
        return false;
    }

    /**
     * True when this machine's window has the side configuration button and panel.
     *
     * <p>False for a multiblock controller: its own faces move nothing, the hatches in its shell
     * do, and a panel of six faces that cannot be opened would be a lie.
     */
    public final boolean hasSideConfig() {
        return machine.hasSides();
    }

    /**
     * The picture a square button of this window wears as the window stands, or null for a box
     * that is no button of it. The screen draws this one and no other, and
     * {@code MachineFrameworkTests.everySquareButtonWearsAPictureOfWhatItIsSetTo} asks for it: a
     * bare square in its color says nothing about what a press does.
     */
    @Nullable
    public Icons.Icon icon(MachineLayout.Box button) {
        if (button.equals(redstoneButton())) {
            return hasRedstoneButton() ? Icons.redstone(redstoneMode()) : null;
        }
        if (button.equals(configButton())) {
            return hasSideConfig() ? Icons.SIDES : null;
        }
        if (button.equals(modeButton())) {
            return hasModeButton() ? modeIcon() : null;
        }
        return null;
    }

    /** Where the mode button stands, in a window that has one: beside the side button, off the ramp. */
    public MachineLayout.Box modeButton() {
        return MachineLayout.MODE_BUTTON;
    }

    /** How many ways the mode button goes through. */
    public int modeChoices() {
        return 2;
    }

    /** The id a click on the mode button presses: with two ways, on and back are the same press. */
    public int modePress(boolean back) {
        return BUTTON_TOGGLE_MODE;
    }

    /** Whether a click on this tank with nothing on the cursor does something right now: one with experience in it gives that. */
    public boolean emptyHandOn(Tank tank) {
        return false;
    }

    /** What this tank is for, where the window has more than one; null where that needs no word. */
    public @Nullable Component tankWord(Tank tank) {
        return null;
    }

    /** The mode button's picture as the machine is set, for a machine that has the button. */
    @Nullable
    protected Icons.Icon modeIcon() {
        return null;
    }

    /**
     * Whether the machine handles this kind at all, so the side panel offers faces only for what
     * it can move: a bank with six item faces to configure would be six lies.
     */
    public boolean supportsKind(TransferKind kind) {
        return switch (kind) {
            case ITEM -> machine.itemsForSide(null) != null;
            case FLUID -> machine.fluidsForSide(null) != null;
            case ENERGY -> true;
            case REDSTONE, CHEMICAL -> false;
        };
    }

    /** The kinds the side panel has tabs for, in tab order. */
    public List<TransferKind> sideKinds() {
        List<TransferKind> kinds = new ArrayList<>(3);
        for (TransferKind kind : TransferKind.material()) {
            if (supportsKind(kind)) {
                kinds.add(kind);
            }
        }
        return kinds;
    }

    /** Whether the side panel starts open: a window opened to set up one face has nothing else to show first. */
    public boolean sidePanelOpenAtStart() {
        return false;
    }

    /** A face nothing can be set on: it looks into a structure. Machines have none. */
    public boolean sideBlocked(RelativeSide side) {
        return false;
    }

    /**
     * What stands at this face, as the item a player would pick it up by: the picture in the face's
     * cell, so a face is known by the chest or the pipe it works on and not by a letter alone. Empty
     * for air, a fluid, whatever has no item, a place that is not loaded and a face that looks into a
     * structure. Read from the world, which the client has beside a machine it stands at: nothing is
     * sent for it.
     */
    public ItemStack neighbour(RelativeSide side) {
        Level level = machine.getLevel();
        Direction towards = side.toDirection(machine.facing());
        BlockPos at = machine.getBlockPos().relative(towards);
        if (level == null || sideBlocked(side) || !LiveChunks.isThere(level, at)) {
            return ItemStack.EMPTY;
        }
        BlockState state = level.getBlockState(at);
        if (state.isAir()) {
            return ItemStack.EMPTY;
        }
        Direction touching = towards.getOpposite();
        Vec3 where = Vec3.atCenterOf(at).relative(touching, 0.5);
        return state.getCloneItemStack(new BlockHitResult(where, touching, at, false), level, at, player);
    }

    /** Whether the window draws a fluid tank beside the gauge. */
    public boolean hasTank() {
        return false;
    }

    /** The tank's capacity in millibuckets, on a window that has one. */
    public long tankCapacity() {
        return 0;
    }

    /** What the tank holds, for drawing; a window that has one says what and how much. */
    public FluidStack tankFluid() {
        return FluidStack.EMPTY;
    }

    /** How much of it there is: behind the hatch of a Stratum Tank more than a stack counts. */
    public long tankAmount() {
        return tankFluid().getAmount();
    }

    /**
     * A tank as the window draws it.
     *
     * @param fill   the coloured part of it
     * @param button the id a click on it presses
     */
    public record Tank(MachineLayout.Box fill, FluidStack fluid, long amount, long capacity, int button) {
    }

    /** Every tank of this window, from the left: the one it has, if it has one. The screen and the layout tests ask here and nowhere else. */
    public List<Tank> tanks() {
        return hasTank() ? List.of(new Tank(tankFill(), tankFluid(), tankAmount(), tankCapacity(), BUTTON_TANK)) : List.of();
    }

    /**
     * The lines down the left of the window: "Name: value", the name at the left and the value at the right end.
     *
     * <p>They live here rather than in the screen because a line is a fact about the machine, and
     * because a test cannot measure a string a client class builds: {@code MachineFrameworkTests}
     * asks every machine for these and checks each one fits {@link #readoutBox}. A window with
     * item slots down the middle has none.
     */
    public List<Component> readoutLines() {
        return List.of();
    }

    /**
     * How many readout lines this window has room for: four down the left of a window whose
     * middle is empty, three over a progress bar, two under the slots of one whose middle is not.
     */
    public int readoutLineCount() {
        return lineTops().length;
    }

    /** The top of each line: one under the other, or each in the middle of a row of slots ({@link MachineLayout#BESIDE_SLOTS_Y}). */
    protected int[] lineTops() {
        return MachineLayout.LINE_Y;
    }

    /** A line of text and the box it has to stay inside. */
    public record TextLine(MachineLayout.Box box, Component text, boolean right) {
        public TextLine(MachineLayout.Box box, Component text) {
            this(box, text, false);
        }
    }

    /**
     * Every piece of text this window draws, with the box each one has to fit.
     *
     * <p>The readout lines by default; a window that writes anything else of its own adds it here
     * rather than drawing it free, because free text is text no test can see. That is how three
     * windows came to run their readout onto the tank.
     */
    public List<TextLine> textLines() {
        List<Component> lines = readoutLines();
        List<TextLine> boxed = new ArrayList<>(lines.size());
        for (int index = 0; index < lines.size() && index < readoutLineCount(); index++) {
            boxed.add(new TextLine(readoutBox(index), lines.get(index)));
        }
        TextLine status = statusLine();
        if (status != null) {
            boxed.add(status);
        }
        return boxed;
    }

    /** The one line that says why the machine stands, amber when it only waits, or that it works; null when there is nothing to say. */
    public @Nullable TextLine statusLine() {
        WindowAnswer answered = WindowAnswer.byOrdinal(answer.get());
        if (answered != WindowAnswer.NONE) {
            return new TextLine(MachineLayout.status(windowHeight()), answered.words().withStyle(style -> style.withColor(HALT_COLOUR)), true);
        }
        Halt halt = halt();
        if (halt == Halt.NONE && !isWorking()) {
            return null;
        }
        int colour = halt == Halt.NONE ? WORKS_COLOUR : halt.isCalm() ? WAITS_COLOUR : HALT_COLOUR;
        MutableComponent words = halt == Halt.NONE ? Component.translatable("gui.actualgenerators.working") : halt.line(haltNumber());
        return new TextLine(MachineLayout.status(windowHeight()), words.withStyle(style -> style.withColor(colour)), true);
    }

    /**
     * The energy bar's word for what the machine does to the FE. Idle is one that stands: a tree that takes it longer than it paid
     * for is work, and so it says.
     */
    public Component rateLine() {
        int rate = energyRate();
        if (rate == 0) {
            return Component.translatable(atWork() || halt() == Halt.LOOKING ? "gui.actualgenerators.working" : "gui.actualgenerators.rate.idle").withStyle(ChatFormatting.GRAY);
        }
        return rate > 0 ? Component.translatable("gui.actualgenerators.rate.generating", Numbers.grouped(rate)).withStyle(ChatFormatting.GREEN)
                : Component.translatable("gui.actualgenerators.rate.consuming", Numbers.grouped(-(long) rate)).withStyle(ChatFormatting.RED);
    }

    /** Whether something goes on: FE moves, or what the machine does is on its way. Its lamp breathes and its bars run. */
    public boolean isWorking() {
        return halt() == Halt.NONE && (energyRate() != 0 || atWork() || hasProgressArrow() && progress() > 0);
    }

    private boolean atWork() {
        return data.get(DATA_AT_WORK) != 0;
    }

    /** What the status line says when it is pointed at: the reason, and what to do about it. Empty while it works. */
    public List<Component> statusTooltip() {
        Halt halt = halt();
        return halt == Halt.NONE ? List.of()
                : List.of(halt.line(haltNumber()), haltHelp(halt).withStyle(ChatFormatting.GRAY));
    }

    /**
     * Where a readout line may draw: from the text margin to whatever stands to its right.
     *
     * <p>The tank, then the gauge, then the energy bar, whichever comes first; and the second
     * line stops at the progress arrow, which sits in that row. The screen shrinks a line that
     * does not fit and shortens one that still does not, so a long translation degrades rather
     * than spilling.
     */
    public MachineLayout.Box readoutBox(int line) {
        int right = (tanks().isEmpty() ? hasGauge() ? MachineLayout.GAUGE_FILL : energyFill() : tanks().getFirst().fill()).x() - 4;
        MachineLayout.Box bar = progressBox();
        int top = lineTops()[line];
        if (hasProgressArrow() && bar.y() < top + MachineLayout.LINE_HEIGHT && top < bar.y() + bar.height()) {
            right = Math.min(right, bar.x() - 2);
        }
        // And at the first slot standing in this line's row: a window with slots down the middle
        // should be writing somewhere else entirely (MachineLayout.belowSlots), and this makes
        // the test say so rather than letting the text run through the slot.
        for (Slot slot : slots) {
            if (slot.x < 0 || !slot.isActive()) {
                // In the upgrade panel, beside the window: nothing a line in the window can reach. Or
                // not there: the slots of a hatch that is the door of a store.
                continue;
            }
            if (slot.y - 1 < top + MachineLayout.LINE_HEIGHT && top < slot.y + 17) {
                right = Math.min(right, slot.x - 2);
            }
        }
        return MachineLayout.readoutLine(line, top, right);
    }

    /** Where this window draws how far it is with what it does, if it does ({@link #hasProgressArrow}). */
    public MachineLayout.Box progressBox() {
        return MachineLayout.PROGRESS_ARROW;
    }

    /** The block itself, as the picture before its window's name. */
    public ItemStack picture() {
        return new ItemStack(machineBlock());
    }

    /** The colour this machine's window is lit in. */
    public int accent() {
        return Accents.of(machineBlock());
    }

    /**
     * Boxes this window draws beyond the shared chrome, so the layout test can see them. A
     * screen with coordinates the test cannot see is a screen that will overlap sooner or later.
     */
    public List<MachineLayout.Box> extraChrome() {
        return List.of();
    }

    /** Whether the statistics tab hangs off the window: its block counts what goes through it. */
    public boolean hasStatistics() {
        return machine instanceof CountedBlock;
    }

    /** Where it hangs: under the upgrade tab. */
    public MachineLayout.Box statisticsTab() {
        return MachineLayout.STATISTICS_TAB;
    }

    /** What the statistics tab opens: the block's own. */
    protected void openStatistics(ServerPlayer player) {
        StatisticsMenu.openBlock(player, machine);
    }

    /** How far through the current operation, 0 to 1. Zero for machines with no operation. */
    public double progress() {
        return 0;
    }

    /** True when the ramp is a warm-up towards the rating rather than an overclock past it. */
    public boolean usesWarmupRamp() {
        return machine.usesWarmupRamp();
    }

    /** How far up the overclock ramp the machine is, 0 to 1. */
    public double overclockProgress() {
        return Math.clamp(share(DATA_OVERCLOCK_PERMILLE), 0.0, 1.0);
    }

    /** The figure written on the ramp bar. */
    public PadWindowText.Line rampLine() {
        return WindowText.barPercent(rampFill(), (int) Math.round(overclockProgress() * 100));
    }

    public IoMode sideMode(TransferKind kind, RelativeSide side) {
        return IoMode.byOrdinal(data.get(DATA_SIDES_START + kind.ordinal() * 6 + side.ordinal()));
    }

    /** The mark on a side for what comes in through it, or with {@code out} for what goes out; null for a way it has not. */
    public @Nullable Icons.Icon sideMark(TransferKind kind, RelativeSide side, boolean out) {
        return showsAutoToggle(out) ? Icons.way(sideMode(kind, side), out) : null;
    }

    /** Whether the machine moves this kind itself, as opposed to merely allowing it through a face. */
    public boolean autoEnabled(TransferKind kind, boolean push) {
        return (data.get(DATA_AUTO) & (1 << (kind.ordinal() * 2 + (push ? 1 : 0)))) != 0;
    }

    /** Whether the panel shows this toggle under the cross: a machine both, a hatch only the one its direction can use. */
    public boolean showsAutoToggle(boolean push) {
        return true;
    }

    // ------------------------------------------------------------------ upgrade readouts

    /**
     * The numbers behind the upgrade slots, so a player can see what one more would buy before
     * spending it. Read straight off the machine rather than synced: the tuning comes from the
     * server config, which clients already have a copy of, and the upgrade counts arrive with the
     * slot contents.
     */
    public MachineTuning tuning() {
        return machine.tuning();
    }

    public int installedUpgrades(UpgradeType type) {
        return machine.upgradeInventory().count(type);
    }

    /** How many upgrades of a type this machine counts, for the empty-slot hint. */
    public int maxUpgrades(UpgradeType type) {
        return machine.maxUpgrades(type);
    }

    public long baseCapacity() {
        return machine.baseCapacity();
    }

    public int baseTransferRate() {
        return machine.baseTransferRate();
    }

    public T machine() {
        return machine;
    }

    // ------------------------------------------------------------------ buttons

    /** The id a click on a face's button presses: its mode one on, or, for a right click, one back. */
    public static int sideButton(TransferKind kind, RelativeSide side, boolean back) {
        return (back ? BUTTON_SIDES_BACK_START : BUTTON_SIDES_START) + kind.ordinal() * 6 + side.ordinal();
    }

    /** The redstone button and the mode button; what the side panel adds while it is up is {@link #sideTurns}. */
    @Override
    public List<Turn> turns() {
        List<Turn> turns = new ArrayList<>();
        if (hasRedstoneButton()) {
            turns.add(Turn.cycle(redstoneButton(), BUTTON_CYCLE_REDSTONE, BUTTON_CYCLE_REDSTONE_BACK));
        }
        if (hasModeButton()) {
            turns.add(Turn.cycle(modeButton(), modePress(false), modePress(true)));
        }
        return turns;
    }

    /** The side panel's, on the tab of a kind: the faces that can be set, and the two automatic switches. */
    public List<Turn> sideTurns(TransferKind kind) {
        List<Turn> turns = new ArrayList<>();
        for (RelativeSide side : RelativeSide.all()) {
            if (!sideBlocked(side)) {
                turns.add(Turn.cycle(WindowText.face(sidePanel(), side), sideButton(kind, side, false), sideButton(kind, side, true)));
            }
        }
        for (boolean push : new boolean[]{false, true}) {
            if (showsAutoToggle(push)) {
                turns.add(Turn.eitherWay(WindowText.auto(sidePanel(), push), autoButton(kind, push), autoEnabled(kind, push)));
            }
        }
        return turns;
    }

    /** The id of one of the two automatic switches. */
    public static int autoButton(TransferKind kind, boolean push) {
        return BUTTON_AUTO_START + kind.ordinal() * 2 + (push ? 1 : 0);
    }

    /** Whether an id is a face button pressed with the right mouse button. */
    protected static boolean sideBack(int id) {
        return id >= BUTTON_SIDES_BACK_START && id < BUTTON_AUTO_START;
    }

    /** {@code kind * 6 + side} of a face button's id, pressed either way; out of range for any other id. */
    protected static int sideIndex(int id) {
        return id - (sideBack(id) ? BUTTON_SIDES_BACK_START : BUTTON_SIDES_START);
    }

    /** What a face's button goes through, in order: every mode, on a machine. */
    public List<IoMode> sideChoices() {
        return IoMode.IN_ORDER;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_CYCLE_REDSTONE || id == BUTTON_CYCLE_REDSTONE_BACK) {
            if (!hasRedstoneButton()) {
                return false;
            }
            RedstoneMode now = machine.redstoneMode();
            machine.setRedstoneMode(id == BUTTON_CYCLE_REDSTONE_BACK ? now.previous() : now.next());
            return true;
        }
        if (id == BUTTON_TANK) {
            IFluidHandler tank = machine.fluidsForSide(null);
            return hasTank() && tank != null && moveFluidThroughCursor(player, tank, tank);
        }
        if (id == BUTTON_STATISTICS) {
            if (!hasStatistics() || !(player instanceof ServerPlayer serverPlayer)) {
                return false;
            }
            Windows.openFrom(serverPlayer, Windows.of(machine), this::openStatistics);
            return true;
        }
        if (id == BUTTON_FILTER || id == BUTTON_KEPT_FILTER) {
            return openFilter(player, slotFor(id));
        }
        if (!hasSideConfig() && id >= BUTTON_SIDES_START) {
            return false;
        }
        int sideButton = sideIndex(id);
        if (sideButton >= 0 && sideButton < TransferKind.material().length * 6) {
            TransferKind kind = TransferKind.byOrdinal(sideButton / 6);
            if (!supportsKind(kind)) {
                return false;
            }
            RelativeSide side = RelativeSide.byOrdinal(sideButton % 6);
            machine.sideConfig().cycle(kind, side, sideBack(id));
            machine.invalidateCapabilitiesOnSideChange();
            return true;
        }
        int autoButton = id - BUTTON_AUTO_START;
        if (autoButton >= 0 && autoButton < TransferKind.material().length * 2) {
            TransferKind kind = TransferKind.byOrdinal(autoButton / 2);
            if (!supportsKind(kind)) {
                return false;
            }
            // No capability invalidation: the faces still expose exactly what they did. Only the
            // machine's own initiative changed, so waking it is enough.
            machine.sideConfig().toggleAuto(kind, autoButton % 2 == 1);
            machine.wake();
            machine.requestAutoIo();
            machine.setChanged();
            return true;
        }
        return false;
    }

    /**
     * A container on the cursor, clicked on the tank: fills it from the tank, or empties it into
     * the tank, whichever the tank's own faces allow. A stack of containers fills one and puts
     * it in the player's inventory, or drops it, like a bucket on the block does. The cursor is
     * replaced by the server's answer; nothing is guessed on the client.
     */
    protected final boolean moveFluidThroughCursor(Player player, IFluidHandler from, IFluidHandler into) {
        ItemStack carried = getCarried();
        if (carried.isEmpty() || carried.getCapability(Capabilities.FluidHandler.ITEM) == null) {
            return false;
        }
        IItemHandler inventory = new PlayerMainInvWrapper(player.getInventory());
        FluidActionResult result = FluidUtil.tryFillContainerAndStow(carried, from, inventory, Integer.MAX_VALUE, player, true);
        if (!result.isSuccess()) {
            result = FluidUtil.tryEmptyContainerAndStow(carried, into, inventory, Integer.MAX_VALUE, player, true);
        }
        if (!result.isSuccess()) {
            return false;
        }
        setCarried(result.getResult());
        return true;
    }

    // ------------------------------------------------------------------ vanilla plumbing

    @Override
    public boolean stillValid(Player player) {
        if (machine.isRemoved() || player.level() != machine.getLevel()) {
            // Another of the same block in its place is not this one: its slots are not these. And the game measures how
            // far off the player is by the numbers alone, whichever dimension they are in.
            return false;
        }
        if (machine instanceof MultiblockControllerBlockEntity controller) {
            // Opened from a hatch at the far end of the box, the controller can be its whole length away.
            return access.evaluate((level, pos) -> level.getBlockState(pos).is(machineBlock())
                    && player.canInteractWithBlock(pos, 4.0 + controller.reach()), true);
        }
        return stillValid(access, player, machineBlock());
    }

    /**
     * A double click gathers no upgrade that is fitted: the game asks every slot, those in the closed panel as well, and
     * whether it is closed only the client knows. Nor the Filter that is at work. The click itself, asked with nothing in
     * the hand, may begin on one.
     */
    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return (stack.isEmpty() || !(slot instanceof UpgradeSlot) && !(slot instanceof TierSlot) && !(slot instanceof FilterSlot)) && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int machineSlots = machineSlotCount() + filterSlots.size() + upgradeSlotCount + tierSlotCount;

        if (index >= machineSlots && goesToTheFilterSlot(index)) {
            // One of them into the first slot that is empty, and the click is over: the next would go in among the cargo.
            int empty = machineSlotCount();
            while (slots.get(empty).hasItem()) {
                empty++;
            }
            moveItemStackTo(stack, empty, empty + 1, false);
            slot.setChanged();
            return ItemStack.EMPTY;
        }
        if (index < machineSlots) {
            // Machine or upgrade slot -> player inventory.
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Player inventory -> the first machine slot that will take it. An upgrade or a tier
            // the machine has a slot for goes into that slot and nowhere else: a
            // machine whose input takes anything would take a shift-clicked upgrade in there and use it up.
            int own = machineSlotCount();
            boolean hasItsOwnSlot = false;
            for (int panel = own; panel < machineSlots; panel++) {
                hasItsOwnSlot |= !(slots.get(panel) instanceof FilterSlot) && slots.get(panel).mayPlace(stack);
            }
            if (!moveItemStackTo(stack, hasItsOwnSlot ? own : 0, machineSlots, false)) {
                return ItemStack.EMPTY;
            }
        }

        return BlockSlot.movedByAShiftClick(slot, stack, original);
    }

    /** How many slots {@link #addMachineSlots()} added. */
    protected abstract int machineSlotCount();

    /**
     * The server-side view of a machine, mirrored to the client each tick.
     *
     * <p>Everything every machine reports lives here; a subclass only supplies the handful of
     * values that are its own, through {@link #extra}.
     */
    public abstract static class MachineData<M extends MachineBlockEntity> implements ContainerData {
        protected final M machine;
        private final int size;

        protected MachineData(M machine, int size) {
            this.machine = machine;
            this.size = size;
        }

        /**
         * What goes to the client: sixteen bits of it. A number that has a slot to itself and is more than those can say
         * says the most they can; a number that can be more in earnest goes in halves ({@link #low}, {@link #high}).
         */
        @Override
        public final int get(int index) {
            return inASlot(number(index));
        }

        private int number(int index) {
            if (index >= DATA_ENERGY && index < DATA_ENERGY + 4) {
                return piece(machine.energyStorage().stored(), index - DATA_ENERGY);
            }
            if (index >= DATA_CAPACITY && index < DATA_CAPACITY + 4) {
                return piece(machine.energyStorage().capacity(), index - DATA_CAPACITY);
            }
            return switch (index) {
                case DATA_RATE_LO -> low(machine.displayedEnergyRate());
                case DATA_RATE_HI -> high(machine.displayedEnergyRate());
                case DATA_OVERCLOCK_PERMILLE ->
                        (int) Math.round(machine.overclockState().progress(machine.tuning()) * PERMILLE);
                case DATA_REDSTONE_MODE -> machine.redstoneMode().ordinal();
                case DATA_AUTO -> machine.sideConfig().autoMask();
                case DATA_HALT -> machine.halt().ordinal();
                case DATA_AT_WORK -> machine.seemsAtWork() ? 1 : 0;
                default -> index >= DATA_SIDES_START && index < DATA_SIDES_START + DATA_SIDES_COUNT
                        ? sideMode(index)
                        : extra(index);
            };
        }

        /** Values specific to one machine, at indices from {@code BASE_DATA_SIZE} up. */
        protected abstract int extra(int index);

        private int sideMode(int index) {
            int offset = index - DATA_SIDES_START;
            TransferKind kind = TransferKind.byOrdinal(offset / 6);
            RelativeSide side = RelativeSide.byOrdinal(offset % 6);
            return machine.sideConfig().get(kind, side).ordinal();
        }

        protected static int low(int value) {
            return (short) value;
        }

        protected static int high(int value) {
            return value >> 16;
        }

        /** One 16-bit slice of a long, counted from the least significant end. */
        protected static int piece(long value, int index) {
            return (short) (value >>> (16 * index));
        }

        /** The four slices a long travels in, for a machine's own extra long readouts. */
        protected static int pieceOf(long value, int firstIndex, int index) {
            return piece(value, index - firstIndex);
        }

        /** Turns a fraction into something a 16-bit slot can carry. */
        protected static int permille(double fraction) {
            return (int) Math.round(Math.clamp(fraction, 0.0, 1.0) * PERMILLE);
        }

        @Override
        public void set(int index, int value) {
            // Server side is authoritative; the client's copy is the SimpleContainerData.
        }

        @Override
        public final int getCount() {
            return size;
        }
    }
}
