package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkReach;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Subject;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A buffer with a network attached: how much it holds, how many pads it is paying for, the
 * network line that picks or leaves a network, same as on a pad, and the network's reach with
 * the two slots that make it (range upgrades, the Unbound Link Card) in the bottom row.
 */
public class EnergyInjectorMenu extends MachineMenu<EnergyInjectorBlockEntity> implements SecondPress.Asks {
    public static final int DATA_LINKED = BASE_DATA_SIZE;
    public static final int DATA_PADS = BASE_DATA_SIZE + 1;
    /** The reach of the network the injector is on, or of its own slots while it is on none. */
    public static final int DATA_REACH_UPGRADES = BASE_DATA_SIZE + 2;
    public static final int DATA_REACH_UNBOUND = BASE_DATA_SIZE + 3;
    /** What the network's passes took out of this buffer in the last second, a long in four slices. */
    public static final int DATA_PAID = BASE_DATA_SIZE + 4;
    /**
     * What came into this buffer and what went out of it in the last whole second, each a long in four slices, and a number
     * that is another one with every second. That one is last: when it arrives the other two are there.
     */
    public static final int DATA_FLOW_IN = BASE_DATA_SIZE + 8;
    public static final int DATA_FLOW_OUT = BASE_DATA_SIZE + 12;
    public static final int DATA_FLOW_SECOND = BASE_DATA_SIZE + 16;
    public static final int DATA_SIZE = BASE_DATA_SIZE + 17;
    /** How far back the open window remembers them, in seconds. */
    public static final int FLOW_SECONDS = 120;

    /** The range upgrades and the card, first in the bottom row: the energy upgrade is in the upgrade panel. */
    public static final int RANGE_SLOT_X = UPGRADE_SLOT_X;
    public static final int CARD_SLOT_X = UPGRADE_SLOT_X + 18;

    /** Well clear of the machine menu's own button ids. */
    public static final int BUTTON_NETWORK_PICK = 300;
    public static final int BUTTON_NETWORK_LEAVE = 301;

    /** The network line, in the readout area where a machine with slots would have none. */
    public static final MachineLayout.Box NETWORK_BUTTON = new MachineLayout.Box("network button", 12, 38, 116, 12);
    /** The reach, under the readout's third line and over the slot row. */
    public static final MachineLayout.Box REACH_LINE = new MachineLayout.Box("reach line", MachineLayout.TEXT_X, 65,
            MachineLayout.ENERGY_FILL.x() - 1 - MachineLayout.TEXT_X, MachineLayout.LINE_HEIGHT);

    // The client's side: the seconds since the window was opened, in a ring.
    private final long[] flowIn = new long[FLOW_SECONDS];
    private final long[] flowOut = new long[FLOW_SECONDS];
    private int flowSeconds;

    /** Server side: reads live values straight off the injector. */
    public EnergyInjectorMenu(int containerId, Inventory playerInventory, EnergyInjectorBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public EnergyInjectorMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, EnergyInjectorBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private EnergyInjectorMenu(int containerId,
                               Inventory playerInventory,
                               EnergyInjectorBlockEntity machine,
                               ContainerData data) {
        super(ModMenus.ENERGY_INJECTOR.get(), containerId, playerInventory, machine, data);
    }

    @Override
    protected void addMachineSlots() {
        // Nothing to convert; the two slots are what the network's reach is made of.
        addSlot(new LinkUpgradeSlot(machine.linkUpgrades(), EnergyInjectorBlockEntity.SLOT_RANGE,
                RANGE_SLOT_X, UPGRADE_SLOT_Y, new ItemStack(ModItems.LINK_RANGE_UPGRADE.get())));
        addSlot(new LinkUpgradeSlot(machine.linkUpgrades(), EnergyInjectorBlockEntity.SLOT_CARD,
                CARD_SLOT_X, UPGRADE_SLOT_Y, new ItemStack(ModItems.UNBOUND_LINK_CARD.get())));
    }

    @Override
    protected int machineSlotCount() {
        return 2;
    }

    /** A reach slot, with the item that belongs there for the screen to hint while it is empty. */
    public static class LinkUpgradeSlot extends BlockSlot {
        private final ItemStack hint;

        public LinkUpgradeSlot(IItemHandler handler, int index, int x, int y, ItemStack hint) {
            super(handler, index, x, y);
            this.hint = hint;
        }

        public ItemStack hint() {
            return hint;
        }
    }

    @Override
    public boolean hasRamp() {
        // It converts nothing, so there is no speed to ramp and no bar that could ever move.
        return false;
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.ENERGY_INJECTOR.get();
    }

    public boolean isLinked() {
        return data.get(DATA_LINKED) != 0;
    }

    /** Pads on the network this injector is paying for. */
    public int servedPads() {
        return data.get(DATA_PADS);
    }

    /** What the network's passes took out of this injector over the last second, in all. */
    public long paidOverTheLastSecond() {
        return huge(DATA_PAID);
    }

    /**
     * A second's spending as FE a tick, the way the window writes it: one decimal under a
     * hundred, whole and grouped from there. One FE in the second is 0.05 a tick and rounds
     * up to 0.1, so a network that costs something never reads as free.
     */
    public static String perTick(long overTheLastSecond) {
        if (overTheLastSecond <= 0) {
            return "0";
        }
        long tenths = Math.round(overTheLastSecond * 10.0 / EnergyInjectorBlockEntity.USAGE_TICKS);
        return tenths >= 1000
                ? TextWidth.number(Math.round(overTheLastSecond / (double) EnergyInjectorBlockEntity.USAGE_TICKS))
                : Numbers.tenths(tenths);
    }

    /** How far the network reaches: the best of its injectors, this one's own while it is on none. */
    public LinkReach reach() {
        return new LinkReach(data.get(DATA_REACH_UPGRADES), data.get(DATA_REACH_UNBOUND) != 0);
    }

    // ------------------------------------------------------------------ the last two minutes

    /** While the window is open the injector counts what comes and goes. */
    @Override
    public void broadcastChanges() {
        if (data instanceof MachineData live) {
            live.look();
        }
        super.broadcastChanges();
    }

    /** Client side: another second is over. */
    @Override
    public void setData(int index, int value) {
        boolean another = index == DATA_FLOW_SECOND && value != data.get(DATA_FLOW_SECOND);
        super.setData(index, value);
        if (another) {
            flowIn[flowSeconds % FLOW_SECONDS] = huge(DATA_FLOW_IN);
            flowOut[flowSeconds % FLOW_SECONDS] = huge(DATA_FLOW_OUT);
            flowSeconds++;
        }
    }

    /** How many seconds {@link #flowIn} and {@link #flowOut} know of: none before the window was opened. */
    public int flowSeconds() {
        return Math.min(flowSeconds, FLOW_SECONDS);
    }

    /** What came into the buffer in one second: the last one for nought, the one before it for one. */
    public long flowIn(int ago) {
        return flow(flowIn, ago);
    }

    /** What went out of it. */
    public long flowOut(int ago) {
        return flow(flowOut, ago);
    }

    private long flow(long[] ring, int ago) {
        return ago < 0 || ago >= flowSeconds() ? 0 : ring[Math.floorMod(flowSeconds - 1 - ago, FLOW_SECONDS)];
    }

    // ------------------------------------------------------------------ statistics

    /** Its network's, the injector among them; its own while it is on none. */
    @Override
    protected void openStatistics(ServerPlayer player) {
        if (machine.isLinked()) {
            LinkedPlace place = new LinkedPlace(machine.getBlockPos(), null);
            StatisticsMenu.openNetwork(player, machine.networkId(), place, back -> NetworkPickerMenu.reopen(back, place));
        } else {
            super.openStatistics(player);
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!machine.mayBeSetBy(player)) {
            return false;
        }
        if (id == BUTTON_NETWORK_PICK) {
            if (player instanceof ServerPlayer serverPlayer && machine.getLevel() instanceof ServerLevel level) {
                NetworkPickerMenu.open(serverPlayer, level, machine.getBlockPos(), null, true);
            }
            return true;
        }
        if (id == BUTTON_NETWORK_LEAVE) {
            if (machine.getLevel() instanceof ServerLevel level) {
                new LinkedPlace(machine.getBlockPos(), null).leave(level);
            }
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && machine.mayBeSetBy(player);
    }

    /** Live view of the injector, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MachineMenu.MachineData<EnergyInjectorBlockEntity> {
        private @Nullable Ledger ledger;

        MachineData(EnergyInjectorBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        void look() {
            ledger = machine.getLevel() instanceof ServerLevel level ? machine.watch(level) : null;
        }

        private long lastSecond(Subject<?> way) {
            Book<?> book = ledger == null ? null : ledger.written(way);
            return book == null ? 0 : book.total().last(1, ledger.now());
        }

        @Override
        protected int extra(int index) {
            return switch (index) {
                case DATA_LINKED -> machine.isLinked() ? 1 : 0;
                case DATA_PADS -> machine.servedPads();
                case DATA_REACH_UPGRADES -> reach().upgrades();
                case DATA_REACH_UNBOUND -> reach().unbound() ? 1 : 0;
                case DATA_PAID, DATA_PAID + 1, DATA_PAID + 2, DATA_PAID + 3 ->
                        pieceOf(machine.paidOverTheLastSecond(), DATA_PAID, index);
                case DATA_FLOW_IN, DATA_FLOW_IN + 1, DATA_FLOW_IN + 2, DATA_FLOW_IN + 3 ->
                        pieceOf(lastSecond(Subject.ENERGY_IN), DATA_FLOW_IN, index);
                case DATA_FLOW_OUT, DATA_FLOW_OUT + 1, DATA_FLOW_OUT + 2, DATA_FLOW_OUT + 3 ->
                        pieceOf(lastSecond(Subject.ENERGY_OUT), DATA_FLOW_OUT, index);
                case DATA_FLOW_SECOND -> ledger == null ? 0 : (int) (ledger.now() & Short.MAX_VALUE);
                default -> 0;
            };
        }

        private LinkReach reach() {
            return machine.isLinked() && machine.getLevel() instanceof ServerLevel level
                    ? LinkNetworkManager.get(level.getServer()).reach(machine.networkId())
                    : machine.fitting();
        }
    }

    @Override
    public List<Component> readoutLines() {
        return List.of(
                Component.translatable("gui.actualgenerators.stored", TextWidth.number(energyStored())),
                Component.translatable("gui.actualgenerators.injector.usage", perTick(paidOverTheLastSecond())),
                isLinked()
                        ? Component.translatable(Counted.key("gui.actualgenerators.injector.serving", servedPads()),
                                TextWidth.number(servedPads()))
                        : Component.empty());
    }

    /** Two lines over the network button (what it holds, what it pays a tick) and one under it. */
    private static final int[] LINE_Y = {18, 28, 63};

    @Override
    public MachineLayout.Box readoutBox(int line) {
        return new MachineLayout.Box("readout line " + (line + 1), MachineLayout.TEXT_X, LINE_Y[line],
                MachineLayout.ENERGY_FILL.x() - 1 - MachineLayout.TEXT_X, MachineLayout.LINE_HEIGHT);
    }

    @Override
    public List<MachineLayout.Box> extraChrome() {
        return List.of(NETWORK_BUTTON, REACH_LINE, statisticsTab());
    }

    /** A right click on the network button: the injector off its network. */
    @Override
    public boolean asksTwice(int button) {
        return button == BUTTON_NETWORK_LEAVE && isLinked();
    }

    @Override
    public List<Component> askedAgain(int button) {
        return List.of(Component.translatable("gui.actualgenerators.link.network.leave.armed"),
                Component.translatable("gui.actualgenerators.injector.network.leave.armed.hint"));
    }

    /** What the network button says while a second press takes the injector off. */
    public static PadWindowText.Line leaveLine() {
        return PadWindowText.leaving(PadWindowText.part(NETWORK_BUTTON, "text", 3, 2, NETWORK_BUTTON.width() - 6, 8));
    }

    /** What the network button says: the network's name, cut where the button ends, or that there is none. */
    public PadWindowText.Line networkLine() {
        return networkLine(isLinked(), machine.networkName(), machine.networkColour());
    }

    /** The same look as the pad's window has. */
    public WindowColours.Look networkLook() {
        return PadWindowText.networkLook(isLinked(), true, machine.networkColour());
    }

    public static PadWindowText.Line networkLine(boolean linked, String name, int colour) {
        MachineLayout.Box text = PadWindowText.part(NETWORK_BUTTON, "text", 3, 2, NETWORK_BUTTON.width() - 6, 8);
        if (!linked) {
            return PadWindowText.line(text, PadWindowText.Tone.BAD, Component.translatable("gui.actualgenerators.link.unlinked"));
        }
        return PadWindowText.named(text, PadWindowText.Tone.LIGHT, name, shown -> shown);
    }

    @Override
    public List<TextLine> textLines() {
        List<TextLine> lines = new ArrayList<>(super.textLines());
        lines.add(new TextLine(REACH_LINE, reach().describe()));
        return lines;
    }
}
