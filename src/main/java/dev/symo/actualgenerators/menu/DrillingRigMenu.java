package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.Note;
import dev.symo.actualgenerators.processing.ChunkOres;
import dev.symo.actualgenerators.processing.DrillingRigBlockEntity;
import dev.symo.actualgenerators.processing.DrillingRigBlockEntity.MapState;
import dev.symo.actualgenerators.registry.ModMenus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * The Drilling Rig's window: a plant's with three slots for Ore Maps down its right side, and, where the others say what the
 * batch makes, the ores under its chunk, each as a small picture with the share it has with the maps that are in. The one of
 * the batch under way has a line under it.
 */
public class DrillingRigMenu extends ChemicalPlantMenu {
    /** How many ores the row has room for; more, out of a server's config, are counted under it. */
    public static final int ORES_SHOWN = 4;
    private static final int VALUES_AN_ORE = 3;
    private static final int WHOLE = 1_000;
    /** For each ore its item's number plus one, in two halves, and its share in thousandths. */
    private static final int DATA_ORES = ChemicalPlantMenu.DATA_SIZE;
    private static final int DATA_MORE = DATA_ORES + ORES_SHOWN * VALUES_AN_ORE;
    /** What each map does, one a slot ({@link MapState}). */
    private static final int DATA_MAPS = DATA_MORE + 1;
    private static final int RIG_DATA_SIZE = DATA_MAPS + DrillingRigBlockEntity.MAPS;

    /** The slots stand in the column beside the energy bar, and the ores between that column and the window's left edge. */
    private static final int MAP_COLUMN = 7;
    private static final int ORES_Y = 46;
    private static final int ORES_WIDE = 122;
    private static final int ORE_GAP = 2;
    /** An item at half its size. */
    public static final int ORE_PICTURE = 8;

    /** An ore as the window shows it. */
    public record Shown(Item ore, int permille, boolean now) {
        /** With others beside it, it is neither nought nor all of it, whatever the rounding says. */
        private Object percent() {
            return permille == WHOLE ? Numbers.grouped(100) : new Numbers.Part(permille / 10.0);
        }

        public Component share() {
            return Component.translatable("gui.actualgenerators.rig.share", percent());
        }
    }

    /** Server side: reads live values straight off the machine. */
    public DrillingRigMenu(int containerId, Inventory playerInventory, DrillingRigBlockEntity machine) {
        this(containerId, playerInventory, machine, new RigData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public DrillingRigMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, DrillingRigBlockEntity.class),
                new SimpleContainerData(RIG_DATA_SIZE));
    }

    private DrillingRigMenu(int containerId, Inventory playerInventory, DrillingRigBlockEntity machine, ContainerData data) {
        super(ModMenus.DRILLING_RIG.get(), containerId, playerInventory, machine, data);
    }

    // ------------------------------------------------------------------ the maps

    @Override
    protected void addMachineSlots() {
        DrillingRigBlockEntity rig = (DrillingRigBlockEntity) machine;
        for (int index = 0; index < DrillingRigBlockEntity.MAPS; index++) {
            addSlot(new AreaMachineMenu.WorkSlot(rig.maps(), index, MachineLayout.column(MAP_COLUMN) + 1, MachineLayout.row(index) + 1,
                    this::formed));
        }
    }

    @Override
    protected int machineSlotCount() {
        return DrillingRigBlockEntity.MAPS;
    }

    public boolean isMapSlot(@Nullable Slot slot) {
        return slot != null && slot.index < machineSlotCount() && slot == slots.get(slot.index);
    }

    /** What the map in this slot does. */
    public MapState mapState(Slot slot) {
        return MapState.byOrdinal(data.get(DATA_MAPS + slot.index));
    }

    /** What a slot says when it is pointed at, under the map's own words or in place of them; null for nothing. */
    public @Nullable Component mapLine(Slot slot) {
        MapState state = mapState(slot);
        if (!slot.hasItem() && state != MapState.OFF) {
            return Component.translatable("gui.actualgenerators.rig.map");
        }
        return switch (state) {
            case NONE -> null;
            case OFF -> Component.translatable("gui.actualgenerators.rig.map.off").withStyle(ChatFormatting.GOLD);
            case FOUND -> Component.translatable("gui.actualgenerators.rig.map.found").withStyle(ChatFormatting.GREEN);
            case NOT_BELOW -> Component.translatable("gui.actualgenerators.rig.map.not_below").withStyle(ChatFormatting.RED);
        };
    }

    /** What is told of a map in this slot: its own words, and what it does here where they do not say that already. */
    public List<Component> mapTip(Slot slot, List<Component> itself) {
        List<Component> lines = new ArrayList<>(itself);
        Component line = slot.hasItem() ? mapLine(slot) : null;
        if (line != null && !lines.contains(line)) {
            lines.add(line);
        }
        return lines;
    }

    // ------------------------------------------------------------------ the ores

    /** The ores under a rig that stands, the most plentiful of the chunk first. */
    public List<Shown> oresBelow() {
        List<Shown> shown = new ArrayList<>(ORES_SHOWN);
        int making = wide(DATA_MAKING) - 1;
        for (int index = 0; formed() && index < ORES_SHOWN; index++) {
            int at = DATA_ORES + index * VALUES_AN_ORE;
            int number = wide(at) - 1;
            Item ore = number < 0 ? Items.AIR : BuiltInRegistries.ITEM.byId(number);
            if (ore != Items.AIR) {
                shown.add(new Shown(ore, data.get(at + 2), number == making && data.get(DATA_MAKING_FLUID) == 0));
            }
        }
        return shown;
    }

    private static int oreWide(int count) {
        return (ORES_WIDE - (count - 1) * ORE_GAP) / count;
    }

    /** Where the picture of an ore stands, out of {@code count} of them side by side. */
    public static MachineLayout.Box oreBox(int index, int count) {
        return new MachineLayout.Box("ore " + (index + 1), MachineLayout.TEXT_X + index * (oreWide(count) + ORE_GAP), ORES_Y,
                ORE_PICTURE, ORE_PICTURE);
    }

    private static MachineLayout.Box shareBox(int index, int count) {
        MachineLayout.Box picture = oreBox(index, count);
        return new MachineLayout.Box("share " + (index + 1), picture.x() + ORE_PICTURE + 2, ORES_Y + 1,
                oreWide(count) - ORE_PICTURE - 2, MachineLayout.LINE_HEIGHT);
    }

    /** The whole row, which says the ores by name when it is pointed at. */
    public static MachineLayout.Box oresRow() {
        return new MachineLayout.Box("ores", MachineLayout.TEXT_X, ORES_Y, ORES_WIDE, MachineLayout.LINE_HEIGHT + 2);
    }

    @Override
    public List<TextLine> textLines() {
        List<TextLine> lines = super.textLines();
        List<Shown> ores = oresBelow();
        for (int index = 0; index < ores.size(); index++) {
            lines.add(new TextLine(shareBox(index, ores.size()), ores.get(index).share()));
        }
        return lines;
    }

    @Override
    public List<MachineLayout.Box> extraChrome() {
        List<MachineLayout.Box> chrome = new ArrayList<>(super.extraChrome());
        int count = oresBelow().size();
        for (int index = 0; index < count; index++) {
            chrome.add(oreBox(index, count));
        }
        return chrome;
    }

    /** What the row says when it is pointed at: every ore by name, and which of them the batch under way brings up. */
    public List<Component> oreLines() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.actualgenerators.rig.ores"));
        for (Shown shown : oresBelow()) {
            Component line = Component.translatable("item.actualgenerators.thermal_probe.ore", new ItemStack(shown.ore()).getHoverName(),
                    shown.percent());
            lines.add((shown.now() ? Component.translatable("gui.actualgenerators.rig.now", line) : line.copy())
                    .withStyle(shown.now() ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        }
        int more = data.get(DATA_MORE);
        if (more > 0) {
            lines.add(Component.translatable("gui.actualgenerators.rig.more", Numbers.grouped(more)).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    /** The size, and how many ores a batch is or what the rig has to say in its place; what a batch makes is in the row under them. */
    @Override
    public List<Component> readoutLines() {
        Structure structure = structure();
        if (structure == null) {
            return unformedLines();
        }
        Note note = note();
        return List.of(sizeLine(structure), note == Note.NONE ? batchLine(batch()) : noteLine());
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static final class RigData extends PlantData<DrillingRigBlockEntity> {
        private RigData(DrillingRigBlockEntity machine) {
            super(machine, RIG_DATA_SIZE);
        }

        @Override
        protected int own(int index) {
            if (index >= DATA_MAPS) {
                return machine.mapState(index - DATA_MAPS).ordinal();
            }
            if (index == DATA_MORE) {
                return Math.max(0, machine.oresBelow().size() - ORES_SHOWN);
            }
            if (index < DATA_ORES) {
                return super.own(index);
            }
            List<ChunkOres.Ore> ores = machine.oresBelow();
            int ore = (index - DATA_ORES) / VALUES_AN_ORE;
            if (ore >= ores.size()) {
                return 0;
            }
            int number = BuiltInRegistries.ITEM.getId(ores.get(ore).recipe().value().results().getFirst().getItem()) + 1;
            return switch ((index - DATA_ORES) % VALUES_AN_ORE) {
                case 0 -> low(number);
                case 1 -> high(number);
                default -> ChunkOres.permille(ores, ore);
            };
        }
    }
}
