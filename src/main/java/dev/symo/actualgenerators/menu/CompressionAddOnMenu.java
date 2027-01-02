package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.CarriedClock;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The window of a Compression Add-on: there is nothing to set, so it says what the add-on does and for how many kinds. */
public class CompressionAddOnMenu extends AddOnMenu {
    public static final int WIDTH = MachineLayout.WIDTH;
    /** The glass under the lines, so tall that the store's tabs stand beside the window and not below it. */
    public static final MachineLayout.Box GLASS = new MachineLayout.Box("content", MachineLayout.CONTENT.x(), MachineLayout.CONTENT.y(),
            MachineLayout.CONTENT.width(), 78);
    public static final int HEIGHT = GLASS.y() + GLASS.height() + 5;
    private static final int LINE_WIDTH = 158;
    private static final int LINE_PITCH = 11;
    private static final MachineLayout.Box DOES = new MachineLayout.Box("what it does", MachineLayout.TEXT_X, GLASS.y() + 6, LINE_WIDTH, MachineLayout.LINE_HEIGHT);
    private static final MachineLayout.Box WITHOUT = new MachineLayout.Box("without it", MachineLayout.TEXT_X, GLASS.y() + 34, LINE_WIDTH, MachineLayout.LINE_HEIGHT);
    private static final MachineLayout.Box KINDS = new MachineLayout.Box("kinds", MachineLayout.TEXT_X, GLASS.y() + 62, LINE_WIDTH, MachineLayout.LINE_HEIGHT);

    private final Player viewer;
    private final DataSlot kinds;
    private final SentWhenChanged counted = new SentWhenChanged();

    /** Server side. */
    public CompressionAddOnMenu(int containerId, Inventory playerInventory, StoreAddOnBlockEntity addOn) {
        this(containerId, playerInventory, addOn, new AddOnData(addOn, ADD_ON_DATA_SIZE));
    }

    /** Client side: values arrive through the container data sync. */
    public CompressionAddOnMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, buffer, StoreAddOnBlockEntity.class), new SimpleContainerData(ADD_ON_DATA_SIZE));
    }

    private CompressionAddOnMenu(int containerId, Inventory playerInventory, StoreAddOnBlockEntity addOn, ContainerData data) {
        super(ModMenus.COMPRESSION_ADD_ON.get(), containerId, addOn, data);
        viewer = playerInventory.player;
        kinds = addDataSlot(DataSlot.standalone());
    }

    /** How many kinds in the Depot have more than one form. */
    public int kinds() {
        return kinds.get();
    }

    @Override
    public void broadcastChanges() {
        if (viewer instanceof ServerPlayer player && addOn.store() instanceof DepotBlockEntity depot && counted.isDue(CarriedClock.now(player), depot.changes())) {
            kinds.set((int) Math.min(Short.MAX_VALUE, depot.stock().holdings().stream()
                    .filter(holding -> holding.count() > 0 && holding.family().forms().size() > 1).count()));
        }
        super.broadcastChanges();
    }

    @Override
    public int width() {
        return WIDTH;
    }

    @Override
    public int height() {
        return HEIGHT;
    }

    @Override
    public List<Line> lines() {
        return List.of(PadWindowText.line(DOES, Tone.TEXT, Component.translatable("gui.actualgenerators.compression_add_on.does")),
                PadWindowText.line(DOES.down(LINE_PITCH), Tone.TEXT, Component.translatable("gui.actualgenerators.compression_add_on.does.more")),
                PadWindowText.line(WITHOUT, Tone.MUTED, Component.translatable("gui.actualgenerators.compression_add_on.without")),
                PadWindowText.line(WITHOUT.down(LINE_PITCH), Tone.MUTED, Component.translatable("gui.actualgenerators.compression_add_on.without.more")),
                PadWindowText.line(KINDS, Tone.TEXT, Component.translatable(
                        "gui.actualgenerators.compression_add_on.kinds", Numbers.grouped(kinds()))));
    }

    @Override
    protected List<MachineLayout.Box> boxes() {
        return List.of();
    }

    /** It has no slots. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
