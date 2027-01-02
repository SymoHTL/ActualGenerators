package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.CarriedClock;
import dev.symo.actualgenerators.menu.DepotMenu.Refusal;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.network.CraftingGridPayload;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.CraftingGrid;
import dev.symo.actualgenerators.storage.CraftingGrid.Look;
import dev.symo.actualgenerators.storage.CraftingGrid.State;
import dev.symo.actualgenerators.storage.CraftingGrids;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The window of a Crafting Add-on: the Depot's list at the left as its own window has it ({@link DepotList}), and at the right
 * a {@link CraftingGrid} of marks, what comes of it, what else could, and two keys for where things come from and go.
 *
 * <p>The grid is worked out on the server, once a tick at most and only after something it asks changed: a mark, the player's
 * inventory, the recipes, and every half second the Depot. The client is told when the outcome is another.
 */
public class CraftingAddOnMenu extends AddOnMenu implements DepotList.Window, Turns {
    public static final int WIDTH = 284;
    public static final int HEIGHT = DepotMenu.HEIGHT;

    public static final int BUTTON_PUT = DepotMenu.BUTTON_PUT;
    public static final int BUTTON_PUT_ONE = DepotMenu.BUTTON_PUT_ONE;
    /** Marks a cell with what is on the cursor; one id a cell. */
    public static final int BUTTON_MARK = BUTTON_PUT + 10;
    /** Clears a cell; one id a cell. */
    public static final int BUTTON_CLEAR_CELL = BUTTON_PUT + 20;
    public static final int BUTTON_CLEAR = BUTTON_PUT + 30;
    public static final int BUTTON_SOURCE = BUTTON_PUT + 31;
    public static final int BUTTON_TARGET = BUTTON_PUT + 32;
    public static final int BUTTON_CRAFT = BUTTON_PUT + 33;
    public static final int BUTTON_CRAFT_A_STACK = BUTTON_PUT + 34;
    /** Picks one of the results; one id a place. */
    public static final int BUTTON_RESULT = BUTTON_PUT + 40;

    private static final int PITCH = 18;
    /** The glass under the grid and everything that belongs to it. */
    public static final MachineLayout.Box GLASS = new MachineLayout.Box("crafting", 175, MachineLayout.CONTENT.y(), 104, 214);
    private static final int GRID_X = GLASS.x() + (GLASS.width() - CraftingGrid.SIDE * PITCH) / 2;
    private static final int GRID_Y = 27;
    /** The way from the grid to what comes of it. */
    public static final MachineLayout.Box WAY = new MachineLayout.Box("way down", GRID_X + PITCH + 2, GRID_Y + CraftingGrid.SIDE * PITCH + 4, 13, 9);
    public static final MachineLayout.Box RESULT = new MachineLayout.Box("result", GRID_X + PITCH, 98, PITCH, PITCH);
    private static final int RESULTS_A_ROW = 5;
    private static final int RESULTS_X = GLASS.x() + (GLASS.width() - RESULTS_A_ROW * PITCH) / 2;
    private static final int RESULTS_Y = 124;
    private static final int KEY_WIDTH = 94;
    private static final int KEY_HEIGHT = 16;
    private static final int KEYS_X = GLASS.x() + (GLASS.width() - KEY_WIDTH) / 2;
    public static final MachineLayout.Box SOURCE = new MachineLayout.Box("source", KEYS_X, 176, KEY_WIDTH, KEY_HEIGHT);
    public static final MachineLayout.Box TARGET = new MachineLayout.Box("target", KEYS_X, 194, KEY_WIDTH, KEY_HEIGHT);
    public static final MachineLayout.Box CLEAR = new MachineLayout.Box("clear", KEYS_X, 212, KEY_WIDTH, KEY_HEIGHT);
    public static final MachineLayout.Box STATUS = new MachineLayout.Box("crafting line", MachineLayout.TEXT_X, 129, 158, MachineLayout.LINE_HEIGHT);

    private static final String KEY = "gui.actualgenerators.crafting_add_on.";

    private final Player viewer;
    private final DepotList list = new DepotList();
    private final DataSlot refused;
    /** What the client was told, and on the client what it heard. */
    private Look look = Look.NOTHING;

    // The server's.
    private final SentWhenChanged sent = new SentWhenChanged();
    private final SentWhenChanged looked = new SentWhenChanged();
    private final OnceATick tick = new OnceATick();
    private boolean listens;
    private boolean isNew = true;
    private boolean carriesOthers;
    private int marks;
    private @Nullable RecipeManager recipes;

    /** Server side. */
    public CraftingAddOnMenu(int containerId, Inventory playerInventory, StoreAddOnBlockEntity addOn) {
        this(containerId, playerInventory, addOn, new AddOnData(addOn, ADD_ON_DATA_SIZE));
    }

    /** Client side: the list and the grid arrive in payloads. */
    public CraftingAddOnMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, buffer, StoreAddOnBlockEntity.class), new SimpleContainerData(ADD_ON_DATA_SIZE));
    }

    private CraftingAddOnMenu(int containerId, Inventory playerInventory, StoreAddOnBlockEntity addOn, ContainerData data) {
        super(ModMenus.CRAFTING_ADD_ON.get(), containerId, addOn, data);
        viewer = playerInventory.player;
        addPlayerSlots(playerInventory);
        refused = addDataSlot(DataSlot.standalone());
    }

    private @Nullable DepotBlockEntity depot() {
        return addOn.store() instanceof DepotBlockEntity depot ? depot : null;
    }

    @Override
    public DepotList list() {
        return list;
    }

    @Override
    public Refusal refused() {
        return Refusal.values()[Math.clamp(refused.get(), 0, Refusal.values().length - 1)];
    }

    /** What the grid is and makes, as the client was told. */
    public Look look() {
        return look;
    }

    public void setLook(Look told) {
        look = told;
    }

    // ------------------------------------------------------------------ the server's side

    /** Hears of every slot of the player's that changed, as the game tells its own windows: nothing else looks at them. */
    private final class Slots implements ContainerListener {
        @Override
        public void slotChanged(AbstractContainerMenu menu, int slot, ItemStack stack) {
            carriesOthers = true;
        }

        @Override
        public void dataChanged(AbstractContainerMenu menu, int index, int value) {
        }
    }

    @Override
    public void broadcastChanges() {
        DepotBlockEntity depot = depot();
        if (!(viewer instanceof ServerPlayer player) || depot == null) {
            super.broadcastChanges();
            return;
        }
        if (!listens) {
            listens = true;
            addSlotListener(new Slots());
        }
        refused.set(DepotList.refusal(getCarried(), depot).ordinal());
        super.broadcastChanges();
        if (!tick.now(player)) {
            return;
        }
        long now = CarriedClock.now(player);
        if (sent.isDue(now, depot.changes())) {
            list.send(player, containerId, depot.stock());
        }
        CraftingGrid grid = CraftingGrids.of(player, depot);
        RecipeManager all = player.server.getRecipeManager();
        boolean stockChanged = looked.isDue(now, depot.changes());
        if (stockChanged || carriesOthers || isNew || marks != grid.changes() || recipes != all) {
            carriesOthers = false;
            marks = grid.changes();
            recipes = all;
            Look next = grid.look(player, depot);
            if (isNew || !next.isSame(look)) {
                isNew = false;
                look = next;
                PacketDistributor.sendToPlayer(player, new CraftingGridPayload(containerId, next));
            }
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        DepotBlockEntity depot = depot();
        if (depot == null || !(player instanceof ServerPlayer server)) {
            return false;
        }
        if (id == BUTTON_PUT || id == BUTTON_PUT_ONE) {
            return shown(DepotList.put(this, depot, id == BUTTON_PUT ? Integer.MAX_VALUE : 1));
        }
        if (id >= DepotMenu.BUTTON_TAKE) {
            return shown(list.take(this, depot.stock(), player, id));
        }
        CraftingGrid grid = CraftingGrids.of(player, depot);
        if (id >= BUTTON_MARK && id < BUTTON_MARK + CraftingGrid.CELLS) {
            grid.mark(id - BUTTON_MARK, getCarried());
            return true;
        }
        if (id >= BUTTON_CLEAR_CELL && id < BUTTON_CLEAR_CELL + CraftingGrid.CELLS) {
            grid.clear(id - BUTTON_CLEAR_CELL);
            return true;
        }
        if (id >= BUTTON_RESULT && id < BUTTON_RESULT + CraftingGrid.MOST_RESULTS) {
            if (Costly.allows(server)) {
                grid.pick(id - BUTTON_RESULT, server, depot.stock());
            }
            return true;
        }
        switch (id) {
            case BUTTON_CLEAR -> grid.clear();
            case BUTTON_SOURCE -> grid.turnSource();
            case BUTTON_TARGET -> grid.turnTarget();
            case BUTTON_CRAFT, BUTTON_CRAFT_A_STACK -> {
                if (Costly.allows(server)) {
                    shown(grid.craft(server, depot, id == BUTTON_CRAFT_A_STACK) > 0);
                }
            }
            default -> {
                return super.clickMenuButton(player, id);
            }
        }
        return true;
    }

    /** The player who has it open picked a recipe in a recipe viewer: the grid is marked with what it takes. */
    public void markRecipe(ResourceLocation recipe) {
        DepotBlockEntity depot = depot();
        if (depot != null && viewer instanceof ServerPlayer server && Costly.allows(server)) {
            Optional<RecipeHolder<?>> named = server.server.getRecipeManager().byKey(recipe);
            named.ifPresent(CraftingGrids.of(server, depot)::mark);
        }
    }

    private boolean shown(boolean moved) {
        if (moved) {
            sent.soon();
            looked.soon();
        }
        return moved;
    }

    /** Shift on an item of the inventory: into the Crates, as in the Depot's own window. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        DepotBlockEntity depot = depot();
        if (depot != null) {
            shown(DepotList.put(slots.get(index), depot));
        }
        // Never "again": what did not go in now has no other place to go.
        return ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ the window

    @Override
    public int width() {
        return WIDTH;
    }

    @Override
    public int height() {
        return HEIGHT;
    }

    /** A cell of the grid, the first at the upper left. */
    public static MachineLayout.Box cell(int cell) {
        return new MachineLayout.Box("grid cell " + cell, GRID_X + cell % CraftingGrid.SIDE * PITCH, GRID_Y + cell / CraftingGrid.SIDE * PITCH, PITCH, PITCH);
    }

    /** What the recipes that fit make, one place each. */
    public static MachineLayout.Box resultBox(int place) {
        return new MachineLayout.Box("other result " + place, RESULTS_X + place % RESULTS_A_ROW * PITCH, RESULTS_Y + place / RESULTS_A_ROW * PITCH, PITCH, PITCH);
    }

    /** How many of them there are to pick from: none where one recipe alone takes what is marked. */
    public int toPickFrom() {
        return look.results().size() > 1 ? Math.min(look.results().size(), CraftingGrid.MOST_RESULTS) : 0;
    }

    public boolean isMarked(int cell) {
        return !look.shown().get(cell).isEmpty();
    }

    /** Whether the cell takes other items than the one it shows as well. */
    public boolean takesOthers(int cell) {
        return (look.anyOf() & 1 << cell) != 0;
    }

    /** Whether anything is marked that could be cleared. */
    public boolean canClear() {
        return look.state() != State.EMPTY;
    }

    @Override
    protected List<MachineLayout.Box> boxes() {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(DepotMenu.SEARCH, DepotMenu.SCROLL, WAY, RESULT, SOURCE, TARGET));
        for (int index = 0; index < DepotMenu.COLUMNS * DepotMenu.ROWS; index++) {
            boxes.add(DepotMenu.cellBox(index));
        }
        for (int cell = 0; cell < CraftingGrid.CELLS; cell++) {
            boxes.add(cell(cell));
        }
        for (int place = 0; place < toPickFrom(); place++) {
            boxes.add(resultBox(place));
        }
        if (canClear()) {
            boxes.add(CLEAR);
        }
        return boxes;
    }

    @Override
    public List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        lines.add(statusLine());
        lines.add(PadWindowText.onButton(SOURCE, Tone.LIGHT, source(look.depotFirst())));
        lines.add(PadWindowText.onButton(TARGET, Tone.LIGHT, target(look.intoInventory())));
        if (canClear()) {
            lines.add(PadWindowText.onButton(CLEAR, Tone.LIGHT, Component.translatable(KEY + "clear")));
        }
        return lines;
    }

    public static Component source(boolean depotFirst) {
        return Component.translatable(KEY + "source." + (depotFirst ? "depot" : "inventory"));
    }

    public static Component target(boolean intoInventory) {
        return Component.translatable(KEY + "target." + (intoInventory ? "inventory" : "depot"));
    }

    private static String word(State state) {
        return KEY + "state." + state.name().toLowerCase(Locale.ROOT);
    }

    /** Whether the grid makes something, and how often, or why not. */
    public Line statusLine() {
        State state = look.state();
        if (state == State.READY) {
            return PadWindowText.line(STATUS, Tone.ACCENT, times(Numbers.grouped(look.enough())), times(Numbers.scaled(look.enough())));
        }
        return PadWindowText.line(STATUS, state == State.EMPTY ? Tone.MUTED : Tone.WARN, Component.translatable(word(state)));
    }

    /** With a mark that takes other items too there may be more: what one of them has none of, the next does. */
    private Component times(String number) {
        return Component.translatable(Counted.key(KEY + (look.anyOf() == 0 ? "times" : "times.at_least"), look.enough()), number);
    }

    /** What to do about it. */
    public Component statusHint() {
        return Component.translatable(word(look.state()) + ".hint");
    }

    @Override
    public List<Turn> turns() {
        return List.of(Turn.cycle(SOURCE, BUTTON_SOURCE, BUTTON_SOURCE), Turn.cycle(TARGET, BUTTON_TARGET, BUTTON_TARGET));
    }
}
