package dev.symo.actualgenerators.machine;

import com.google.common.math.LongMath;
import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.hole.ContainmentCellBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.ContainmentCellMenu;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.Shortfall;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.LayeredTank;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What a look at a machine tells of it without its window: the server writes down what the machine
 * is up to ({@link #tell}), the client makes lines of it ({@link #lines}).
 *
 * <p>A line is there only for what the machine can have: a battery has no speed to ramp and a store
 * works nothing off, so neither says so. Here and not beside the mod that draws the lines, so that
 * a test without that mod walks every block of ours for a line it can not have.
 */
public final class MachineSummary {
    private static final String KEY_PROGRESS = "Progress";
    /** The particle in a collider, in thousandths of the speed of light. */
    private static final String KEY_SPEED = "Speed";
    /** How far its batch is, in hundredths: what the bar behind its speed shows, as the window's gauge does. */
    private static final String KEY_WAY = "Way";
    private static final String KEY_RAMP = "Ramp";
    /** What the ramp is currently worth: a speed multiplier, or a share of the rating. */
    private static final String KEY_RAMP_VALUE = "RampValue";
    private static final String KEY_WARMUP = "Warmup";
    private static final String KEY_FREQUENCY = "Frequency";
    private static final String KEY_TUNED = "Tuned";
    private static final String KEY_FORMED = "Formed";
    private static final String KEY_HALT = "Halt";
    private static final String KEY_HALT_NUMBER = "HaltNumber";
    /** What a machine lacks of a recipe and what that makes, as {@link Shortfall} counts them. */
    private static final String KEY_MISSING = "Missing";
    private static final String KEY_MISSING_FOR = "MissingFor";
    /** Why no black hole may open where a collider would make one, as JSON. */
    private static final String KEY_REFUSED = "Refused";
    private static final String KEY_NOTE = "Note";
    private static final String KEY_STRUCTURE = "Structure";
    /** How many hatches in its walls work for the machine on the other side. */
    private static final String KEY_TAKEN = "Taken";
    private static final String KEY_BATCH = "Batch";
    /** The Electric Blast Furnace's heat: its worst coil, the number that decides what it can make. */
    private static final String KEY_COIL_HEAT = "CoilHeat";
    /** What a chemical plant works on, by registry id, and whether that id is a fluid's. */
    private static final String KEY_MAKING = "Making";
    private static final String KEY_MAKING_FLUID = "MakingFluid";
    /** A store's band: the grade that counts, its rings, those of the weakest grade, and the places there are. */
    private static final String KEY_RING = "Ring";
    /** FE a vault has no room for without its ring. */
    private static final String KEY_SEALED = "Sealed";
    /** The black hole in a Containment Cell in tenths of a per cent, and the signal for that. */
    private static final String KEY_HOLE = "HoleSize";
    private static final String KEY_HOLE_SIGNAL = "HoleSignal";

    /** What the bar behind a line shows; whoever draws it picks the colour by this. */
    public enum Bar {
        NONE, PROGRESS, RAMP, SPEED
    }

    /** One line, and how full the bar behind it is in hundredths. */
    public record Line(Component text, Bar bar, int percent) {
        private Line(Component text) {
            this(text, Bar.NONE, 0);
        }
    }

    private MachineSummary() {
    }

    /** Writes down what a machine is up to. A hatch does nothing itself: there is nothing to say of one. */
    public static void tell(CompoundTag data, MachineBlockEntity machine) {
        if (machine instanceof HatchBlockEntity) {
            return;
        }
        boolean ready = !(machine instanceof MultiblockControllerBlockEntity controller) || controller.isFormed();
        double fraction = machine.progressFraction();
        if (machine instanceof ParticleColliderBlockEntity ring) {
            // In the place of its progress, as in its window.
            if (ready) {
                BeamSpeed particle = ring.particle();
                data.putInt(KEY_SPEED, particle.now());
                data.putInt(KEY_WAY, percent(particle.share()));
            }
        } else if (ready && fraction >= 0) {
            data.putInt(KEY_PROGRESS, percent(fraction));
        }
        if (machine.halt() != Halt.NONE) {
            data.putInt(KEY_HALT, machine.halt().ordinal());
            data.putLong(KEY_HALT_NUMBER, machine.haltNumber());
            if (machine instanceof MultiblockControllerBlockEntity controller && controller.shortfall().missing() != 0) {
                data.putInt(KEY_MISSING, controller.shortfall().missing());
                data.putInt(KEY_MISSING_FOR, controller.shortfall().product());
            }
            if (machine instanceof ParticleColliderBlockEntity ring && ring.refused() != null) {
                data.putString(KEY_REFUSED, Component.Serializer.toJson(ring.refused(), RegistryAccess.EMPTY));
            }
        }

        if (machine.hasRamp()) {
            boolean warmup = machine.usesWarmupRamp();
            double ramp = machine.overclockState().progress(machine.tuning());
            data.putInt(KEY_RAMP, percent(ramp));
            data.putBoolean(KEY_WARMUP, warmup);
            // A warming generator is worth a share of its rating; everything else is worth a speed
            // multiplier. Both travel in hundredths so the lines do no arithmetic of their own.
            data.putInt(KEY_RAMP_VALUE, warmup
                    ? percent(machine.tuning().warmupMultiplier(ramp))
                    : percent(machine.totalSpeedMultiplier()));
        }

        if (machine instanceof ResonanceCrusherBlockEntity crusher) {
            int frequency = crusher.frequency();
            if (frequency > 0) {
                data.putInt(KEY_FREQUENCY, frequency);
                data.putBoolean(KEY_TUNED, crusher.isTuned());
            }
        }
        if (machine instanceof MultiblockControllerBlockEntity controller) {
            tellOfTheBox(data, controller);
        }
    }

    private static void tellOfTheBox(CompoundTag data, MultiblockControllerBlockEntity controller) {
        if (controller instanceof ContainmentCellBlockEntity cell) {
            // It is always the same box, and nobody builds it: what is in it is all there is to say.
            if (cell.holdsOne()) {
                data.putInt(KEY_HOLE, cell.holeTenths());
                data.putInt(KEY_HOLE_SIGNAL, cell.signal());
            }
            return;
        }
        // Whether the box stands is the first thing a player at a controller wants to know,
        // and the blockstate alone does not say how big it came out.
        data.putBoolean(KEY_FORMED, controller.isFormed());
        if (controller.structure() == null) {
            return;
        }
        data.putString(KEY_STRUCTURE, controller.structure().describe());
        if (controller.takenHatches() > 0) {
            data.putInt(KEY_TAKEN, controller.takenHatches());
        }
        if (controller.worksThingsOff()) {
            data.putInt(KEY_BATCH, controller.maxBatch());
        }
        if (controller instanceof ElectricBlastFurnaceBlockEntity furnace) {
            data.putInt(KEY_COIL_HEAT, furnace.heat());
        }
        if (controller instanceof ChemicalPlantBlockEntity plant) {
            if (plant.note() != ChemicalPlantBlockEntity.Note.NONE) {
                data.putIntArray(KEY_NOTE, new int[]{plant.note().ordinal(), plant.noteFirst(), plant.noteSecond()});
            } else if (plant.making() != null) {
                data.putString(KEY_MAKING, plant.making().toString());
                data.putBoolean(KEY_MAKING_FLUID, plant.makingFluid());
            }
        }
        if (controller instanceof StoreBlockEntity store && store.rings() > 0) {
            data.putIntArray(KEY_RING, new int[]{StorageRing.numberOf(store.ring()), store.rings(), store.weakestRings(),
                    StoreBlockEntity.bandLength(store.standingSize(MultiblockControllerBlockEntity.Extent.WIDTH))});
        }
        if (controller instanceof FluxVaultBlockEntity vault && vault.sealed() > 0) {
            data.putLong(KEY_SEALED, vault.sealed());
        }
    }

    /** The lines of what {@link #tell} wrote, from the top. */
    public static List<Line> lines(CompoundTag data) {
        List<Line> lines = new ArrayList<>();
        if (data.contains(KEY_PROGRESS)) {
            int progress = data.getInt(KEY_PROGRESS);
            lines.add(new Line(Component.translatable("jade.actualgenerators.progress", Numbers.grouped(progress)), Bar.PROGRESS, progress));
        }
        if (data.contains(KEY_SPEED)) {
            lines.add(new Line(BeamSpeed.speedLine(data.getInt(KEY_SPEED)), Bar.SPEED, data.getInt(KEY_WAY)));
        }
        if (data.contains(KEY_RAMP)) {
            // A generator warming up towards its rating is not overclocking past it.
            int ramp = data.getInt(KEY_RAMP);
            int value = data.getInt(KEY_RAMP_VALUE);
            lines.add(new Line(data.getBoolean(KEY_WARMUP)
                    ? Component.translatable("jade.actualgenerators.warmup", Numbers.grouped(ramp), Numbers.grouped(value))
                    : Component.translatable("jade.actualgenerators.overclock", Numbers.grouped(ramp), Numbers.decimal(value / 100.0, 2)), Bar.RAMP, ramp));
        }
        // The window's status line. "Not formed" is the structure's own line below.
        Halt halt = Halt.byOrdinal(data.getInt(KEY_HALT));
        if (halt != Halt.NONE && halt != Halt.NOT_FORMED) {
            lines.add(new Line(halt.line(data.getLong(KEY_HALT_NUMBER)).withStyle(ChatFormatting.RED)));
            Component missing = Shortfall.line(data.getInt(KEY_MISSING), data.getInt(KEY_MISSING_FOR));
            if (missing != null) {
                lines.add(new Line(missing));
            }
            Component why = data.contains(KEY_REFUSED) ? Component.Serializer.fromJson(data.getString(KEY_REFUSED), RegistryAccess.EMPTY) : null;
            if (why != null) {
                lines.add(new Line(why));
            }
        }
        if (data.contains(KEY_HOLE)) {
            lines.add(new Line(ContainmentCellMenu.sizeLine(data.getInt(KEY_HOLE))));
            lines.add(new Line(ContainmentCellMenu.signalLine(data.getInt(KEY_HOLE_SIGNAL))));
            lines.add(new Line(ContainmentCellMenu.feedingLine()));
        }
        if (data.contains(KEY_FORMED)) {
            lines.add(box(data));
        }
        if (data.contains(KEY_TAKEN)) {
            lines.add(new Line(Component.translatable(Counted.key("jade.actualgenerators.taken", data.getInt(KEY_TAKEN)),
                    Numbers.grouped(data.getInt(KEY_TAKEN))).withStyle(ChatFormatting.GOLD)));
        }
        int[] band = data.getIntArray(KEY_RING);
        if (band.length == 4) {
            StorageRing ring = StorageRing.numbered(band[0]);
            lines.add(new Line(Component.translatable("jade.actualgenerators.rings", StorageRing.inWords(ring, band[1], band[2], band[3]))
                    .withStyle(ring == null || band[2] < band[1] ? ChatFormatting.GOLD : ChatFormatting.WHITE)));
        }
        if (data.contains(KEY_SEALED)) {
            lines.add(new Line(Component.translatable("gui.actualgenerators.flux_vault.sealed", Numbers.scaled(data.getLong(KEY_SEALED)))
                    .withStyle(ChatFormatting.GOLD)));
        }
        if (data.contains(KEY_COIL_HEAT)) {
            lines.add(new Line(Component.translatable("jade.actualgenerators.coil_heat", Numbers.grouped(data.getInt(KEY_COIL_HEAT)))));
        }
        int[] note = data.getIntArray(KEY_NOTE);
        if (note.length == 3) {
            lines.add(new Line(ChemicalPlantBlockEntity.Note.byOrdinal(note[0]).line(note[1], note[2])));
        }
        Component making = making(data);
        if (making != null) {
            lines.add(new Line(making));
        }
        if (data.contains(KEY_FREQUENCY)) {
            // Whether the crusher knows this material yet is the difference between a run that
            // takes the usual time and one that takes several times as long.
            lines.add(new Line(Component.translatable(
                    data.getBoolean(KEY_TUNED) ? "jade.actualgenerators.tuned" : "jade.actualgenerators.calibrating",
                    Numbers.grouped(data.getInt(KEY_FREQUENCY)))));
        }
        return lines;
    }

    private static Line box(CompoundTag data) {
        if (!data.getBoolean(KEY_FORMED)) {
            return new Line(Component.translatable("jade.actualgenerators.unformed").withStyle(ChatFormatting.RED));
        }
        return data.contains(KEY_BATCH)
                ? new Line(Component.translatable(Counted.key("jade.actualgenerators.structure", data.getInt(KEY_BATCH)),
                        data.getString(KEY_STRUCTURE), Numbers.grouped(data.getInt(KEY_BATCH))))
                : new Line(Component.translatable("jade.actualgenerators.structure.plain", data.getString(KEY_STRUCTURE)));
    }

    /** The window's own line: a refinery refines one thing at a time, and which is not on the block. */
    private static @Nullable Component making(CompoundTag data) {
        ResourceLocation id = data.contains(KEY_MAKING) ? ResourceLocation.tryParse(data.getString(KEY_MAKING)) : null;
        if (id == null) {
            return null;
        }
        Component name = data.getBoolean(KEY_MAKING_FLUID)
                ? BuiltInRegistries.FLUID.get(id).getFluidType().getDescription()
                : BuiltInRegistries.ITEM.get(id).getDescription();
        return Component.translatable("gui.actualgenerators.chemical.making", name);
    }

    /** The buffer behind what is looked at: a machine's own, or through an energy hatch its controller's. */
    public static @Nullable MachineEnergyStorage bufferOf(@Nullable Object looked) {
        if (looked instanceof HatchBlockEntity hatch) {
            if (hatch.kind() != HatchKind.ENERGY) {
                return null;
            }
            MultiblockControllerBlockEntity controller = hatch.controller();
            return controller == null ? null : controller.energyStorage();
        }
        return looked instanceof MachineBlockEntity machine ? machine.energyStorage() : null;
    }

    /** A fluid of a Stratum Tank, and how much of it there would be with all the room used up; a long's end where that is beyond counting. */
    public record Fill(FluidLayer layer, long most) {
    }

    /**
     * What a look shows of the Stratum Tank behind it: at its controller every fluid, at a fluid hatch those the hatch
     * shows, and of an empty one the room. Nothing for any other block, whose tanks count in ints and say so themselves.
     */
    public static List<Fill> fillsOf(@Nullable Object looked) {
        HatchBlockEntity hatch = looked instanceof HatchBlockEntity at && at.isBareDoor() ? at : null;
        IFluidHandler door = hatch != null ? hatch.fluidsForSide(null)
                : looked instanceof StratumTankBlockEntity store ? store.fluidsForSide(null) : null;
        if (door == null || !((hatch != null ? hatch.storeFluids() : door) instanceof LayeredTank tank)) {
            return List.of();
        }
        List<Fill> fills = new ArrayList<>();
        boolean beyond = StratumTankBlockEntity.isBeyondCounting(tank.capacity());
        for (int index = 0; index < door.getTanks(); index++) {
            FluidStack kind = door.getFluidInTank(index);
            if (!kind.isEmpty()) {
                long amount = tank.amountOf(kind);
                fills.add(new Fill(new FluidLayer(kind.copyWithAmount(1), amount), beyond ? Long.MAX_VALUE : LongMath.saturatedAdd(amount, tank.room())));
            }
        }
        return fills.isEmpty() ? List.of(new Fill(FluidLayer.EMPTY, tank.room())) : fills;
    }

    /** A kind of a Depot, as many as its slot says, and how many there really are. */
    public record Stock(ItemStack kind, long count) {
    }

    /** A look at a store shows so many kinds of it: as many as the mod that draws them shows of any inventory. */
    private static final int MOST_KINDS_SHOWN = 54;

    /**
     * What a look shows of the Depot behind it, what there is most of first: at its controller every kind, at an item hatch those the
     * hatch shows. Null for any other block, whose slots count in ints and say so themselves.
     */
    public static @Nullable List<Stock> stocksOf(@Nullable Object looked) {
        HatchBlockEntity hatch = looked instanceof HatchBlockEntity at && at.isBareDoor() ? at : null;
        IItemHandler door = hatch != null ? hatch.itemsForSide(null)
                : looked instanceof DepotBlockEntity store ? store.itemsForSide(null) : null;
        if (!(door instanceof StoreDoor.Items store)) {
            return null;
        }
        List<Stock> stocks = new ArrayList<>();
        store.eachKind((kind, count) -> stocks.add(new Stock(kind.copy(), count)));
        stocks.sort(Comparator.comparingLong(Stock::count).reversed());
        return stocks.size() > MOST_KINDS_SHOWN ? stocks.subList(0, MOST_KINDS_SHOWN) : stocks;
    }

    private static int percent(double fraction) {
        return (int) Math.round(fraction * 100);
    }
}
