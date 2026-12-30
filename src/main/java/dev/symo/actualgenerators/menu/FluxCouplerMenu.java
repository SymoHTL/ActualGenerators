package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.UpgradeItem;
import dev.symo.actualgenerators.item.gear.GearModuleItem;
import dev.symo.actualgenerators.item.gear.Uplink;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The flux coupler's window: crystals in, the one being drawn from, empties out, the energy
 * upgrade that decides how fast it hands charge over, and the Uplink Module that charges the crystal
 * in hand, which says how it is where a tool's does.
 *
 * <p>The coupler is an item rather than a block, so there is no block entity to hold any of this.
 * The slots live in a component on the stack itself and the menu addresses that stack by its
 * inventory index — which is also why the slot holding it is locked while the window is open: a
 * coupler that could be picked up and dropped while its own inventory is on screen would leave the
 * menu pointing at whatever landed in the slot next.
 *
 * <p>Between the component and the screen sits an {@link ItemContents}. It is read again on every
 * tick, every click and the close: the coupler's pass runs in the player's own tick, AFTER this
 * menu's tick, so a click that arrives between the two found the view one pass old and wrote it
 * back over the pass, and the FE the pass had handed to the gear was made twice.
 */
public class FluxCouplerMenu extends HeldItemMenu implements Turns {
    /** Flips the coupler on or off. Same id as the machine menus use, for one habit rather than two. */
    public static final int BUTTON_TOGGLE_ACTIVE = MachineMenu.BUTTON_TOGGLE_MODE;

    // Slot spacing is 42 rather than the usual 36: an arrow is 24 wide and a slot frame is 18,
    // so anything tighter draws the arrow across the next slot. It used to.
    public static final int INPUT_SLOT_X = 8;
    public static final int INPUT_SLOT_Y = MachineLayout.IN_OUT_SLOT_Y;
    public static final int WORKING_SLOT_X = 62;
    public static final int WORKING_SLOT_Y = MachineLayout.IN_OUT_SLOT_Y;
    public static final int OUTPUT_SLOT_X = 116;
    public static final int OUTPUT_SLOT_Y = MachineLayout.IN_OUT_SLOT_Y;
    public static final int UPGRADE_SLOT_X = MachineMenu.UPGRADE_SLOT_X;
    public static final int UPGRADE_SLOT_Y = MachineMenu.UPGRADE_SLOT_Y;

    public static final int UPLINK_SLOT_X = UPGRADE_SLOT_X + 18;
    public static final int UPLINK_SLOT_Y = UPGRADE_SLOT_Y;

    private final UplinkStatus uplink = new UplinkStatus(this::addDataSlot, playerInventory.player);

    /** Crystals move left to right, so an arrow sits in each gap. */
    public static final MachineLayout.Box DRAIN_ARROW =
            new MachineLayout.Box("drain arrow", INPUT_SLOT_X + 20, INPUT_SLOT_Y + 1, 30, 14);
    public static final MachineLayout.Box RETIRE_ARROW =
            new MachineLayout.Box("retire arrow", WORKING_SLOT_X + 20, WORKING_SLOT_Y + 1, 30, 14);
    /** Where the FE/t line is written. */
    public static final MachineLayout.Box RATE_READOUT = MachineLayout.belowSlots(0);
    /** The on/off switch, in the same corner a machine keeps its redstone button. */
    public static final MachineLayout.Box TOGGLE_BUTTON = MachineLayout.REDSTONE_BUTTON;

    /** The picture a square button of this window wears, as {@link MachineMenu#icon} says it for a machine's. */
    @Nullable
    public static Icons.Icon icon(MachineLayout.Box button) {
        return button.equals(TOGGLE_BUTTON) ? Icons.POWER : null;
    }

    /**
     * Everything this window draws that is not a slot, for the layout guardrail.
     *
     * <p>The coupler is not a machine, but its window is still UI, and UI that overlaps is a bug
     * whoever is looking at it has to notice. So it publishes its boxes the same way.
     */
    public static List<MachineLayout.Box> chrome() {
        return List.of(WindowText.TITLE, WindowText.INVENTORY, MachineLayout.ENERGY_FILL.grow(1), TOGGLE_BUTTON, DRAIN_ARROW,
                RETIRE_ARROW, RATE_READOUT, MachineLayout.STATUS);
    }

    private static final int PLAYER_INVENTORY_X = 8;
    private static final int PLAYER_INVENTORY_Y = 112;
    private static final int HOTBAR_Y = 170;

    public FluxCouplerMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readVarInt());
    }

    public FluxCouplerMenu(int containerId, Inventory playerInventory, int couplerSlot) {
        super(ModMenus.FLUX_COUPLER.get(), containerId, playerInventory, couplerSlot, FluxCouplerItem.SLOT_COUNT,
                stack -> stack.getItem() instanceof FluxCouplerItem);

        addSlot(new CrystalSlot(contents, FluxCouplerItem.SLOT_INPUT, INPUT_SLOT_X, INPUT_SLOT_Y));
        addSlot(new WorkingSlot(contents, FluxCouplerItem.SLOT_WORKING, WORKING_SLOT_X, WORKING_SLOT_Y));
        addSlot(new ResultSlot(contents, FluxCouplerItem.SLOT_OUTPUT, OUTPUT_SLOT_X, OUTPUT_SLOT_Y));
        addSlot(new UpgradeSlot(contents, FluxCouplerItem.SLOT_UPGRADE, UPGRADE_SLOT_X, UPGRADE_SLOT_Y));
        addSlot(new UplinkSlot(contents, FluxCouplerItem.SLOT_UPLINK, UPLINK_SLOT_X, UPLINK_SLOT_Y));

        addPlayerSlots(PLAYER_INVENTORY_X, PLAYER_INVENTORY_Y, HOTBAR_Y);
        uplink.looks(coupler());
    }

    @Override
    public void broadcastChanges() {
        uplink.looks(coupler());
        super.broadcastChanges();
    }

    /** A pass of the coupler's Uplink came to this. */
    public void uplinkDid(Uplink.State state) {
        uplink.did(state);
    }

    public Uplink.State uplink() {
        return isActive() && FluxCouplerItem.hasUplink(coupler()) ? uplink.last() : Uplink.State.NOTHING;
    }

    /** Whether its Uplink charges, or why it does not; null without one at work. */
    public @Nullable MachineMenu.TextLine statusLine() {
        return UplinkStatus.line(uplink());
    }

    /** The coupler this menu is editing, read back from the inventory each time it is needed. */
    public ItemStack coupler() {
        return host();
    }

    public boolean isActive() {
        return FluxCouplerItem.isActive(coupler());
    }

    /** FE/t it is currently handing out, upgrades included. */
    public int ratePerTick() {
        return FluxCouplerItem.ratePerTick(coupler());
    }

    /** What the coupler hands over a tick, drawn as every machine's readout is: the name left, the number right. */
    public static Component rate(int rate) {
        return Component.translatable("gui.actualgenerators.output", Numbers.grouped(rate));
    }

    /** The same with the short form it may fall back to, for the test that measures it. */
    public static PadWindowText.Line rateLine(int rate) {
        return PadWindowText.line(RATE_READOUT, PadWindowText.Tone.TEXT, rate(rate),
                Component.translatable("gui.actualgenerators.output", PadWindowText.compact(rate)));
    }

    /** Everything the window writes, for the test that measures it. */
    public static List<MachineLayout.Box> textBoxes() {
        return List.of(WindowText.TITLE, WindowText.INVENTORY, RATE_READOUT, MachineLayout.STATUS);
    }

    public long chargeHeld() {
        return FluxCouplerItem.chargeHeld(coupler());
    }

    public long chargeCapacity() {
        return FluxCouplerItem.chargeCapacity(coupler());
    }

    /** How much of the crystal in hand has been used, 0 to 1 — what the first arrow shows. */
    public double progress() {
        ItemStack working = contents.getItem(FluxCouplerItem.SLOT_WORKING);
        if (!(working.getItem() instanceof FluxCrystalItem)) {
            return 0;
        }
        long capacity = FluxCrystalItem.capacity(working);
        return capacity <= 0 ? 0 : Math.clamp(1.0 - FluxCrystalItem.energyOf(working) / (double) capacity, 0.0, 1.0);
    }

    /** FE still in the crystal it has in hand. */
    public long chargeInHand() {
        return FluxCrystalItem.energyOf(contents.getItem(FluxCouplerItem.SLOT_WORKING));
    }

    public int installedUpgrades() {
        return FluxCouplerItem.upgradeCount(coupler());
    }

    public static int maxUpgrades() {
        return ServerConfig.tuning().maxUpgrades(UpgradeType.ENERGY);
    }

    @Override
    public List<Turn> turns() {
        return List.of(Turn.eitherWay(TOGGLE_BUTTON, BUTTON_TOGGLE_ACTIVE, isActive()));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_TOGGLE_ACTIVE) {
            return false;
        }
        ItemStack coupler = coupler();
        if (coupler.isEmpty()) {
            return false;
        }
        FluxCouplerItem.setActive(coupler, !FluxCouplerItem.isActive(coupler));
        return true;
    }

    /** Crystals only. */
    private static class CrystalSlot extends Slot {
        CrystalSlot(SimpleContainer container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof FluxCrystalItem;
        }
    }

    /**
     * The crystal the coupler currently has in hand. It is a readout, not a slot to trade through:
     * taking a part-drained crystal out mid-pass, or dropping a fresh one in, is the coupler's job
     * to arrange, and it does it from the input slot. One with an Uplink keeps its crystal for good,
     * so there it can be taken, and so can one with nothing in it.
     */
    private static class WorkingSlot extends Slot {
        WorkingSlot(SimpleContainer container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return FluxCrystalItem.energyOf(getItem()) <= 0 || !container.getItem(FluxCouplerItem.SLOT_UPLINK).isEmpty();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** One Uplink Module. */
    private static class UplinkSlot extends Slot {
        UplinkSlot(SimpleContainer container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof GearModuleItem item && FluxCouplerItem.takes(item.module());
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** Spent crystals may be taken out but never put back. */
    private static class ResultSlot extends Slot {
        ResultSlot(SimpleContainer container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        /** Full with what is in it: a shift-click adds to a stack without asking {@link #mayPlace}. */
        @Override
        public int getMaxStackSize(ItemStack stack) {
            return getItem().getCount();
        }
    }

    /** Energy upgrades, as many as the tuning counts — the same ceiling a machine slot has. */
    private static class UpgradeSlot extends Slot {
        UpgradeSlot(SimpleContainer container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof UpgradeItem upgrade && FluxCouplerItem.takes(upgrade.type());
        }

        @Override
        public int getMaxStackSize() {
            return Math.max(1, maxUpgrades());
        }
    }
}
