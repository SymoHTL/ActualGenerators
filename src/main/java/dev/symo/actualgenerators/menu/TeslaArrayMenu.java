package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity.SeedMode;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Tesla Array's window: nothing goes in it, so the middle is the array's own readout — how
 * much coil stands and how much of it sees the sky, how high it reaches and what the weather over
 * it is worth. The water the cloud seeding spends waits in the fluid input hatches.
 *
 * <p>Two buttons sit in the bottom row once the array stands: the seeding itself, and whether it
 * also fires on its own or on a redstone signal. Before it stands, the preview row every
 * controller has stands there instead.
 */
public class TeslaArrayMenu extends MultiblockControllerMenu<TeslaArrayBlockEntity> {
    public static final int DATA_COILS = MULTIBLOCK_DATA_SIZE;
    public static final int DATA_COILS_SKY = MULTIBLOCK_DATA_SIZE + 1;
    /** In two halves, like the two times below: a config may ask for more than one slot can say, and the cooldown is more by itself. */
    public static final int DATA_WEATHER_PERMILLE_LO = MULTIBLOCK_DATA_SIZE + 2;
    public static final int DATA_WEATHER_PERMILLE_HI = MULTIBLOCK_DATA_SIZE + 3;
    public static final int DATA_WATER_LO = MULTIBLOCK_DATA_SIZE + 4;
    public static final int DATA_WATER_HI = MULTIBLOCK_DATA_SIZE + 5;
    /** Ticks left on the seeding cooldown. */
    public static final int DATA_SEED_COOLDOWN_LO = MULTIBLOCK_DATA_SIZE + 6;
    public static final int DATA_SEED_COOLDOWN_HI = MULTIBLOCK_DATA_SIZE + 7;
    /** Bit 0: everything a seeding needs is there. Bits 1 and up: the mode. */
    public static final int DATA_SEED_FLAGS = MULTIBLOCK_DATA_SIZE + 8;
    /** In the flags behind "can seed" and the two bits of the mode. */
    private static final int NATURAL_STORM = 8;
    /** Sky and weather together: what the gauge shows and a reporting hatch reports. */
    public static final int DATA_EFFICIENCY_PERMILLE = MULTIBLOCK_DATA_SIZE + 9;
    /** Ticks left on this field's own storm; zero when there is none. */
    public static final int DATA_STORM_LEFT_LO = MULTIBLOCK_DATA_SIZE + 10;
    public static final int DATA_STORM_LEFT_HI = MULTIBLOCK_DATA_SIZE + 11;
    public static final int DATA_SIZE = MULTIBLOCK_DATA_SIZE + 12;

    /** Seeds a storm now. */
    public static final int BUTTON_SEED = SUBCLASS_BUTTON_START;
    /** Walks the seeding mode on, and back on a right click. */
    public static final int BUTTON_SEED_MODE = SUBCLASS_BUTTON_START + 1;
    public static final int BUTTON_SEED_MODE_BACK = SUBCLASS_BUTTON_START + 2;

    /** The two buttons, where the preview row stands before the field does. */
    public static final MachineLayout.Box SEED_BUTTON = new MachineLayout.Box("seed button", 7, 77, 17, 17);
    public static final MachineLayout.Box SEED_MODE_BUTTON = new MachineLayout.Box("seed mode button", 25, 77, 17, 17);
    /** What the weather over the field is worth, between the buttons and the ramp bar. */
    public static final MachineLayout.Box WEATHER_LABEL = new MachineLayout.Box("weather label", 43, 77, 34, 17);

    /** Server side: reads live values straight off the machine. */
    public TeslaArrayMenu(int containerId, Inventory playerInventory, TeslaArrayBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public TeslaArrayMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, TeslaArrayBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private TeslaArrayMenu(int containerId,
                           Inventory playerInventory,
                           TeslaArrayBlockEntity machine,
                           ContainerData data) {
        super(ModMenus.TESLA_ARRAY.get(), containerId, playerInventory, machine, data);
    }

    @Override
    public boolean hasGauge() {
        return true;
    }

    @Override
    public List<MachineLayout.Box> extraChrome() {
        return machine.isFormed() ? List.of(SEED_BUTTON, SEED_MODE_BUTTON, WEATHER_LABEL, MachineLayout.BUILD_TAB) : super.extraChrome();
    }

    /** The bolt and the seed mode's mark; whether the two buttons are there is {@link #extraChrome()}'s. */
    @Override
    @Nullable
    public Icons.Icon icon(MachineLayout.Box button) {
        if (button.equals(SEED_BUTTON)) {
            return Icons.BOLT;
        }
        if (button.equals(SEED_MODE_BUTTON)) {
            return Icons.seed(seedMode());
        }
        return super.icon(button);
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.TESLA_ARRAY.get();
    }

    public int coils() {
        return data.get(DATA_COILS);
    }

    public int coilsWithSky() {
        return data.get(DATA_COILS_SKY);
    }


    public int weatherPermille() {
        return wide(DATA_WEATHER_PERMILLE_LO);
    }

    /** What the weather is worth, as the figure after the multiplication sign: whole, or to one decimal. */
    public static String weatherFactor(int permille) {
        return permille % 1000 == 0 ? Numbers.grouped(permille / 1000)
                : Numbers.decimal(permille / 1000.0, 1);
    }

    /** The weather's worth on its label: blue while the weather pays more than a clear sky. */
    public static PadWindowText.Line weatherLine(int permille) {
        return PadWindowText.line(PadWindowText.part(WEATHER_LABEL, "text", 2, 6, WEATHER_LABEL.width() - 2, 8),
                permille > 1000 ? PadWindowText.Tone.ACCENT : PadWindowText.Tone.TEXT,
                Component.literal("\u00d7" + weatherFactor(permille)));
    }

    /** Millibuckets of water in the fluid input hatches. */
    public int waterHeld() {
        return wide(DATA_WATER_LO);
    }

    /** Ticks left on the storm over this field; zero when there is none. */
    public int stormTicksLeft() {
        return wide(DATA_STORM_LEFT_LO);
    }

    /** Ticks left before the array may seed again. */
    public int seedCooldownLeft() {
        return wide(DATA_SEED_COOLDOWN_LO);
    }

    public boolean canSeed() {
        return (data.get(DATA_SEED_FLAGS) & 1) != 0;
    }

    /** Whether the world's own weather storms over the field: then a seeding would buy nothing. */
    public boolean hasNaturalStorm() {
        return (data.get(DATA_SEED_FLAGS) & NATURAL_STORM) != 0;
    }

    public SeedMode seedMode() {
        int ordinal = data.get(DATA_SEED_FLAGS) >> 1 & 3;
        SeedMode[] modes = SeedMode.values();
        return modes[Math.clamp(ordinal, 0, modes.length - 1)];
    }

    /** The size of the array that stands, or the slider's while none does. */
    public int size() {
        return machine.size();
    }

    /** What one seeding spends, for the button's tooltip. */
    public int seedWater() {
        return TeslaArrayBlockEntity.seedWater();
    }

    public long seedEnergy() {
        return TeslaArrayBlockEntity.seedEnergy();
    }

    public int seedSize() {
        return TeslaArrayBlockEntity.seedSize();
    }

    /** How well the field is placed: sky, height and weather together. */
    public int efficiencyPermille() {
        return data.get(DATA_EFFICIENCY_PERMILLE);
    }

    @Override
    public List<Turn> turns() {
        List<Turn> turns = new ArrayList<>(super.turns());
        if (formed()) {
            turns.add(Turn.cycle(SEED_MODE_BUTTON, BUTTON_SEED_MODE, BUTTON_SEED_MODE_BACK));
        }
        return turns;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_SEED) {
            if (player.level() instanceof ServerLevel level) {
                machine.seed(level);
            }
            return true;
        }
        if (id == BUTTON_SEED_MODE || id == BUTTON_SEED_MODE_BACK) {
            machine.setSeedMode(id == BUTTON_SEED_MODE ? machine.seedMode().next() : machine.seedMode().previous());
            machine.turnedByHand();
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MultiblockData<TeslaArrayBlockEntity> {
        MachineData(TeslaArrayBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int own(int index) {
            return switch (index) {
                case DATA_COILS -> machine.coils();
                case DATA_COILS_SKY -> machine.coilsWithSky();
                case DATA_WEATHER_PERMILLE_LO -> low((int) Math.round(machine.weatherFactor() * PERMILLE));
                case DATA_WEATHER_PERMILLE_HI -> high((int) Math.round(machine.weatherFactor() * PERMILLE));
                case DATA_WATER_LO -> low(machine.waterHeld());
                case DATA_WATER_HI -> high(machine.waterHeld());
                case DATA_SEED_COOLDOWN_LO -> low((int) Math.min(Integer.MAX_VALUE, machine.seedCooldownLeft()));
                case DATA_SEED_COOLDOWN_HI -> high((int) Math.min(Integer.MAX_VALUE, machine.seedCooldownLeft()));
                case DATA_SEED_FLAGS -> (machine.canSeed() ? 1 : 0) | (machine.seedMode().ordinal() << 1) | (machine.hasNaturalStorm() ? NATURAL_STORM : 0);
                case DATA_EFFICIENCY_PERMILLE -> machine.efficiencyPermille();
                case DATA_STORM_LEFT_LO -> low((int) Math.min(Integer.MAX_VALUE, machine.stormTicksLeft()));
                case DATA_STORM_LEFT_HI -> high((int) Math.min(Integer.MAX_VALUE, machine.stormTicksLeft()));
                default -> 0;
            };
        }
    }

    @Override
    public List<Component> readoutLines() {
        MultiblockControllerBlockEntity.Structure structure = structure();
        if (structure == null) {
            return unformedLines();
        }
        int roofed = coils() - coilsWithSky();
        return List.of(
                sizeLine(structure),
                roofed > 0
                        ? Component.translatable("gui.actualgenerators.tesla.coils.roofed", TextWidth.number(roofed), TextWidth.number(coils()))
                                .withStyle(style -> style.withColor(WindowColours.rgb(WindowColours.WRONG)))
                        : Component.translatable("gui.actualgenerators.tesla.coils", TextWidth.number(coils())),
                outputLine());
    }

    /** Paid in FE: what running hot costs it is yield, not power. */
    @Override
    public boolean isGenerator() {
        return true;
    }
}
