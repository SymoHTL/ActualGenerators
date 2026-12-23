package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

/**
 * The Flux Vault's window: the charge as a figure and a bar, what passes and how long that takes
 * to fill or to empty it, how many crystals of each kind are inside, and what their number makes
 * of them.
 */
public class FluxVaultMenu extends StoreMenu<FluxVaultBlockEntity> {
    private static final int DATA_FLOW = MULTIBLOCK_DATA_SIZE;
    private static final int DATA_CRYSTALS = MULTIBLOCK_DATA_SIZE + 4;
    private static final int KINDS = 5;
    public static final int DATA_SIZE = DATA_CRYSTALS + KINDS;

    private static final int WIDE = 160;
    private static final MachineLayout.Box CHARGE = new MachineLayout.Box("vault charge", 8, 19, WIDE, 9);
    public static final MachineLayout.Box BAR_FILL = new MachineLayout.Box("vault bar", 9, 31, WIDE - 2, 10);
    private static final MachineLayout.Box FLOW = new MachineLayout.Box("vault flow", 8, 45, 70, 9);
    private static final MachineLayout.Box TIME = new MachineLayout.Box("vault time", 80, 45, 88, 9);
    private static final MachineLayout.Box TOGETHER = new MachineLayout.Box("vault together", 8, 86, WIDE, 9);

    private static final int TICKS_PER_SECOND = 20;

    /** Server side: reads live values straight off the vault. */
    public FluxVaultMenu(int containerId, Inventory playerInventory, FluxVaultBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public FluxVaultMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, readMachine(playerInventory, extraData.readBlockPos()),
                new SimpleContainerData(DATA_SIZE));
    }

    private FluxVaultMenu(int containerId, Inventory playerInventory, FluxVaultBlockEntity machine, ContainerData data) {
        super(ModMenus.FLUX_VAULT.get(), containerId, playerInventory, machine, data);
    }

    private static FluxVaultBlockEntity readMachine(Inventory playerInventory, BlockPos pos) {
        if (playerInventory.player.level().getBlockEntity(pos) instanceof FluxVaultBlockEntity vault) {
            return vault;
        }
        throw new IllegalStateException("no flux vault at " + pos);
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

    // ------------------------------------------------------------------ the window

    /** Where a kind's crystal is drawn; its count stands under it. */
    public static MachineLayout.Box crystalBox(int kind) {
        return new MachineLayout.Box("crystal " + kind, 16 + kind * 32, 57, 16, 16);
    }

    private static MachineLayout.Box countBox(int kind) {
        return new MachineLayout.Box("crystal count " + kind, 8 + kind * 32, 75, 32, 9);
    }

    @Override
    public List<MachineLayout.Box> storeChrome() {
        List<MachineLayout.Box> chrome = new ArrayList<>();
        chrome.add(BAR_FILL.grow(1));
        for (int kind = 0; kind < KINDS; kind++) {
            chrome.add(crystalBox(kind));
        }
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
        int all = crystalCount();
        lines.add(PadWindowText.line(TOGETHER, all > 0 ? Tone.TEXT : Tone.MUTED, all > 0
                ? Component.translatable(Counted.key("gui.actualgenerators.flux_vault.together", all), Numbers.grouped(all),
                        Numbers.multiplier(Math.round(FluxVaultBlockEntity.together(all) * 100) / 100.0))
                : Component.translatable("gui.actualgenerators.flux_vault.no_crystals")));
        return lines;
    }

    /** How long what passes takes to fill the vault, or to empty it; nothing while nothing passes. */
    private @org.jetbrains.annotations.Nullable Component time() {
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
    private static class MachineData extends MachineMenu.MachineData<FluxVaultBlockEntity> {
        MachineData(FluxVaultBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int extra(int index) {
            int preview = previewData(machine, index);
            if (preview >= 0) {
                return preview;
            }
            if (index >= DATA_FLOW && index < DATA_FLOW + 4) {
                return pieceOf(machine.flow(), DATA_FLOW, index);
            }
            return index >= DATA_CRYSTALS && index < DATA_CRYSTALS + KINDS ? machine.crystals(index - DATA_CRYSTALS) : 0;
        }
    }
}
