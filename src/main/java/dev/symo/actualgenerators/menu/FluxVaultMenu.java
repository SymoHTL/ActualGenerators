package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import org.jetbrains.annotations.Nullable;

/**
 * The Flux Vault's window: the charge as a figure and a bar, what passes and how long that takes
 * to fill or to empty it, how many crystals of each kind are inside, and what their number makes
 * of them.
 *
 * <p>The five cells are used like the Depot's: a click takes a stack of that crystal into the hand,
 * a right click half of one, with shift the stack goes into the inventory; whatever crystals are in
 * the hand go in, one with the right button, on whichever cell. Shift on a crystal in the inventory
 * puts it in as well, and the key beside the cells puts in all the player carries. Each rack is
 * asked for as a click on it would be ({@link ConfigCardItem#mayTouch}): one behind a claim stays
 * as it is.
 */
public class FluxVaultMenu extends StoreMenu<FluxVaultBlockEntity> implements WindowAnswer.Holder {
    private static final int DATA_FLOW = MULTIBLOCK_DATA_SIZE;
    private static final int DATA_CRYSTALS = MULTIBLOCK_DATA_SIZE + 4;
    private static final int KINDS = 5;
    private static final int DATA_FREE = DATA_CRYSTALS + KINDS;
    public static final int DATA_SIZE = DATA_FREE + 1;

    /** Every crystal on the cursor goes in. */
    public static final int BUTTON_PUT = SUBCLASS_BUTTON_START;
    /** One of the crystals on the cursor goes in. */
    public static final int BUTTON_PUT_ONE = SUBCLASS_BUTTON_START + 1;
    /** Every crystal the player carries goes in, those on the cursor first. */
    public static final int BUTTON_PUT_ALL = SUBCLASS_BUTTON_START + 2;
    /** The first of the cells' numbers: see {@link #takeButton}. */
    private static final int BUTTON_TAKE = SUBCLASS_BUTTON_START + 3;

    public static final int HEIGHT = MachineLayout.HEIGHT + 10;
    private static final int WIDE = 158;
    private static final MachineLayout.Box CHARGE = new MachineLayout.Box("vault charge", MachineLayout.TEXT_X, 24, WIDE, 9);
    public static final MachineLayout.Box BAR_FILL = new MachineLayout.Box("vault bar", MachineLayout.TEXT_X + 1, 36, WIDE - 2, 11);
    private static final MachineLayout.Box FLOW = new MachineLayout.Box("vault flow", MachineLayout.TEXT_X, 52, 69, 9);
    private static final MachineLayout.Box TIME = new MachineLayout.Box("vault time", MachineLayout.TEXT_X + 70, 52, WIDE - 70, 9);
    private static final MachineLayout.Box TOGETHER = new MachineLayout.Box("vault together", MachineLayout.TEXT_X, 94, WIDE, 9);

    /** The width of a cell with its count under it: a number of four digits and its point. */
    private static final int PITCH = 28;
    /** Beside the cells: puts in all the player carries. */
    public static final MachineLayout.Box PUT_ALL = new MachineLayout.Box("put all crystals", 150, 63, 18, 18);

    private static final int TICKS_PER_SECOND = 20;

    private final Inventory carrier;
    private final WindowAnswer.Shown answers = new WindowAnswer.Shown();
    private final DataSlot answer;

    /** Server side: reads live values straight off the vault. */
    public FluxVaultMenu(int containerId, Inventory playerInventory, FluxVaultBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public FluxVaultMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, FluxVaultBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private FluxVaultMenu(int containerId, Inventory playerInventory, FluxVaultBlockEntity machine, ContainerData data) {
        super(ModMenus.FLUX_VAULT.get(), containerId, playerInventory, machine, data);
        carrier = playerInventory;
        answer = addDataSlot(answers.slot(playerInventory.player));
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.FLUX_VAULT.get();
    }

    /** What went in less what left, in the last whole tick. */
    public long flow() {
        return huge(DATA_FLOW);
    }

    /** How many crystals of one kind are inside, in the order of {@link ModItems#fluxCrystals}. */
    public int crystals(int kind) {
        return data.get(DATA_CRYSTALS + kind);
    }

    public int crystalCount() {
        int all = 0;
        for (int kind = 0; kind < KINDS; kind++) {
            all += crystals(kind);
        }
        return all;
    }

    /** How many crystals more the racks inside take. */
    public int freeCells() {
        return data.get(DATA_FREE);
    }

    @Override
    public int windowHeight() {
        return HEIGHT;
    }

    // ------------------------------------------------------------------ crystals in and out

    /** The button a click on a kind's cell presses. */
    public static int takeButton(int kind, DepotMenu.Take how) {
        return BUTTON_TAKE + kind * DepotMenu.Take.values().length + how.ordinal();
    }

    /** Why a click on a cell would leave on the cursor what is there, or null; the window says it before the click. */
    public @Nullable Component refused() {
        if (!formed() || getCarried().isEmpty()) {
            return null;
        }
        return FluxCrystalItem.rung(getCarried()) == 0 ? Component.translatable("gui.actualgenerators.flux_vault.only_crystals")
                : freeCells() == 0 ? freeLine() : null;
    }

    /** What a click on a kind's cell does, or how many of the crystals stay whatever is clicked: the charge needs them. */
    public List<Component> takeLines(int kind) {
        int there = crystals(kind);
        if (there == 0) {
            return List.of();
        }
        int[] inside = new int[KINDS];
        for (int each = 0; each < KINDS; each++) {
            inside[each] = crystals(each);
        }
        int stay = there - FluxVaultBlockEntity.spare(inside, energyStored(), kind, there);
        Component hint = Component.translatable("gui.actualgenerators.flux_vault.take.hint").withStyle(ChatFormatting.GRAY);
        if (stay == 0) {
            return List.of(hint);
        }
        Component needed = Component.translatable("gui.actualgenerators.flux_vault.charge_needs", Numbers.grouped(stay), Numbers.grouped(there))
                .withStyle(ChatFormatting.GOLD);
        return stay == there ? List.of(needed) : List.of(needed, hint);
    }

    /** A smaller vault has fewer racks and loses the charge they have no room for: said before the press. */
    @Override
    public List<Component> rebuildHints() {
        List<Component> hints = new ArrayList<>(super.rebuildHints());
        if (energyStored() > 0 && previewSize(Extent.WIDTH) < machine.standingSize(Extent.WIDTH)) {
            hints.add(Component.translatable("gui.actualgenerators.flux_vault.rebuild_smaller").withStyle(ChatFormatting.GOLD));
        }
        return hints;
    }

    /** Whether the key would put anything in. */
    public boolean canPutAll() {
        return formed() && freeCells() > 0 && allCarried().stream().anyMatch(stack -> FluxCrystalItem.rung(stack) > 0);
    }

    /** What the player carries: the cursor first, then the bag. */
    private List<ItemStack> allCarried() {
        List<ItemStack> stacks = new ArrayList<>(carrier.items.size() + 1);
        stacks.add(getCarried());
        stacks.addAll(carrier.items);
        return stacks;
    }

    private Component freeLine() {
        int free = freeCells();
        return free == 0 && crystalCount() == 0 ? Component.translatable("gui.actualgenerators.flux_vault.no_racks") : free == 0 ? Component.translatable("gui.actualgenerators.flux_vault.full")
                : Component.translatable("gui.actualgenerators.flux_vault.free", Numbers.grouped(free));
    }

    /** What the key does, and how much there is room for, or why it does nothing. */
    public List<Component> putAllTooltip() {
        return List.of(Component.translatable("gui.actualgenerators.flux_vault.put_all"),
                freeCells() == 0 || canPutAll() ? freeLine() : Component.translatable("gui.actualgenerators.flux_vault.none_carried"));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < BUTTON_PUT || id >= takeButton(KINDS, DepotMenu.Take.STACK)) {
            return super.clickMenuButton(player, id);
        }
        if (!(player instanceof ServerPlayer server) || !formed() || !Costly.allows(server)) {
            return false;
        }
        if (id >= BUTTON_TAKE) {
            int ways = DepotMenu.Take.values().length;
            return take(server, (id - BUTTON_TAKE) / ways, DepotMenu.Take.values()[(id - BUTTON_TAKE) % ways]);
        }
        return put(server, id == BUTTON_PUT_ALL ? allCarried() : List.of(getCarried()), id == BUTTON_PUT_ONE ? 1 : Integer.MAX_VALUE);
    }

    private boolean put(ServerPlayer player, List<ItemStack> from, int most) {
        int put = putInto(player, from, most);
        if (getCarried().isEmpty()) {
            setCarried(ItemStack.EMPTY);
        }
        player.getInventory().setChanged();
        return put > 0;
    }

    /** Says so when a claim left no rack to put any in. */
    private int putInto(ServerPlayer player, List<ItemStack> from, int most) {
        boolean[] claimed = {false};
        int put = machine.putCrystals(from, most, touching(player, claimed));
        if (put == 0 && claimed[0]) {
            WindowAnswer.tell(player, WindowAnswer.CLAIMED);
        }
        return put;
    }

    private boolean take(ServerPlayer player, int kind, DepotMenu.Take how) {
        boolean intoInventory = how == DepotMenu.Take.INTO_INVENTORY;
        if (!intoInventory && !getCarried().isEmpty()) {
            return false;
        }
        boolean[] claimed = {false};
        ItemStack alike = machine.mostAlike(kind, rack -> true);
        int spare = alike.isEmpty() ? 0 : machine.spare(kind, alike.getMaxStackSize());
        if (!alike.isEmpty() && spare == 0) {
            WindowAnswer.tell(player, WindowAnswer.CHARGE_NEEDS_THEM);
            return false;
        }
        ItemStack taken = take(player, alike, how, spare, claimed);
        if (taken.isEmpty() && claimed[0]) {
            // The most that are alike lie behind a claim. Only now is every rack with one of the kind asked.
            taken = take(player, machine.mostAlike(kind, touching(player, claimed)), how, spare, claimed);
        }
        if (taken.isEmpty()) {
            if (claimed[0]) {
                WindowAnswer.tell(player, WindowAnswer.CLAIMED);
            }
            return false;
        }
        if (!intoInventory) {
            setCarried(taken);
            return true;
        }
        ItemStack left = ItemHandlerHelper.insertItemStacked(new PlayerMainInvWrapper(player.getInventory()), taken, false);
        if (!left.isEmpty()) {
            player.drop(left, false);
        }
        return true;
    }

    /** Takes as many of these out of the racks as the click asks for, the charge can spare and the player has room for. */
    private ItemStack take(ServerPlayer player, ItemStack alike, DepotMenu.Take how, int spare, boolean[] claimed) {
        int stack = Math.min(alike.getCount(), alike.getMaxStackSize());
        int wanted = Math.min(spare, how == DepotMenu.Take.HALF ? (stack + 1) / 2 : stack);
        if (how == DepotMenu.Take.INTO_INVENTORY) {
            wanted -= ItemHandlerHelper.insertItemStacked(new PlayerMainInvWrapper(player.getInventory()), alike.copyWithCount(wanted), true).getCount();
        }
        return alike.copyWithCount(wanted <= 0 ? 0 : machine.takeCrystals(alike, wanted, touching(player, claimed)));
    }

    /** Whether this player may click on a rack; remembers that a claim refused one. */
    private static Predicate<BlockPos> touching(ServerPlayer player, boolean[] claimed) {
        return rack -> {
            boolean may = ConfigCardItem.mayTouch(player, rack, Direction.UP);
            claimed[0] |= !may;
            return may;
        };
    }

    /** Shift on a crystal of the inventory: into the racks, as many of the stack as there are free cells. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (player instanceof ServerPlayer server && formed() && FluxCrystalItem.rung(slot.getItem()) > 0 && Costly.allows(server)) {
            ItemStack stack = slot.getItem();
            put(server, List.of(stack), Integer.MAX_VALUE);
            slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        }
        // Never "again": what did not go in now has no other place to go.
        return ItemStack.EMPTY;
    }

    @Override
    public WindowAnswer.Shown answers() {
        return answers;
    }

    // ------------------------------------------------------------------ the window

    /** The cell of a kind; its count stands under it. */
    public static MachineLayout.Box crystalBox(int kind) {
        return MachineLayout.slotFrame("crystal " + kind, 14 + kind * PITCH, 64);
    }

    private static MachineLayout.Box countBox(int kind) {
        return new MachineLayout.Box("crystal count " + kind, 8 + kind * PITCH, 83, PITCH, 9);
    }

    @Override
    public @Nullable Icons.Icon icon(MachineLayout.Box button) {
        return button.equals(PUT_ALL) ? Icons.IMPORT : super.icon(button);
    }

    @Override
    public List<MachineLayout.Box> storeChrome() {
        List<MachineLayout.Box> chrome = new ArrayList<>();
        chrome.add(BAR_FILL.grow(1));
        for (int kind = 0; kind < KINDS; kind++) {
            chrome.add(crystalBox(kind));
        }
        chrome.add(PUT_ALL);
        return chrome;
    }

    @Override
    public List<Line> storeLines() {
        List<Line> lines = new ArrayList<>();
        lines.add(PadWindowText.line(CHARGE, Tone.TEXT, Component.translatable("gui.actualgenerators.flux_vault.charge",
                Numbers.scaled(energyStored()), Numbers.scaled(energyCapacity()))));
        long flow = flow();
        lines.add(PadWindowText.line(FLOW, flow > 0 ? Tone.GOOD : flow < 0 ? Tone.BAD : Tone.MUTED,
                Component.translatable("gui.actualgenerators.flux_vault.flow", (flow > 0 ? "+" : "") + Numbers.scaled(flow))));
        Component time = time();
        if (time != null) {
            lines.add(PadWindowText.aligned(TIME, Align.RIGHT, 0, Tone.MUTED, time));
        }
        for (int kind = 0; kind < KINDS; kind++) {
            int count = crystals(kind);
            lines.add(PadWindowText.aligned(countBox(kind), Align.CENTRE, 0, count > 0 ? Tone.TEXT : Tone.MUTED,
                    Component.literal(Numbers.grouped(count))));
        }
        WindowAnswer said = WindowAnswer.byOrdinal(answer.get());
        if (said != WindowAnswer.NONE) {
            lines.add(said.line(TOGETHER));
            return lines;
        }
        int all = crystalCount();
        lines.add(PadWindowText.line(TOGETHER, all > 0 ? Tone.TEXT : Tone.MUTED, all > 0
                ? Component.translatable(Counted.key("gui.actualgenerators.flux_vault.together", all), Numbers.grouped(all),
                        factor(FluxVaultBlockEntity.together(all)))
                : freeCells() == 0 ? freeLine() : Component.translatable("gui.actualgenerators.flux_vault.no_crystals")));
        return lines;
    }

    /** Whole up to a million, then with a letter: the largest vault a config allows has a factor of fourteen digits. */
    private static String factor(double together) {
        return together < 1_000_000 ? Numbers.multiplier(Math.round(together * 100) / 100.0) : Numbers.scaled(Math.round(together));
    }

    /** How long what passes takes to fill the vault, or to empty it; nothing while nothing passes. */
    private @Nullable Component time() {
        long flow = flow();
        long way = flow > 0 ? energyCapacity() - energyStored() : energyStored();
        if (flow == 0 || way <= 0) {
            return null;
        }
        return Component.translatable(flow > 0 ? "gui.actualgenerators.flux_vault.full_in" : "gui.actualgenerators.flux_vault.empty_in",
                span(way / Math.abs(flow) / TICKS_PER_SECOND));
    }

    /** Seconds as the largest unit there are at least two of. */
    static Component span(long seconds) {
        String[] units = {"s", "min", "h", "d"};
        long[] steps = {60, 60, 24};
        long value = Math.max(1, seconds);
        int unit = 0;
        while (unit < steps.length && value >= 2 * steps[unit]) {
            value /= steps[unit++];
        }
        return Component.translatable("gui.actualgenerators.time." + units[unit], Numbers.grouped(value));
    }

    @Override
    protected Component wouldHold(int size) {
        int racks = inside(size);
        return Component.translatable(Counted.key("gui.actualgenerators.flux_vault.would_hold", racks), Numbers.grouped(racks));
    }

    /** Live view of the vault, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MultiblockData<FluxVaultBlockEntity> {
        MachineData(FluxVaultBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int own(int index) {
            if (index >= DATA_FLOW && index < DATA_FLOW + 4) {
                return pieceOf(machine.flow(), DATA_FLOW, index);
            }
            if (index == DATA_FREE) {
                return machine.freeCells();
            }
            return index >= DATA_CRYSTALS && index < DATA_CRYSTALS + KINDS ? machine.crystals(index - DATA_CRYSTALS) : 0;
        }
    }
}
