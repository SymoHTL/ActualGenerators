package dev.symo.actualgenerators.compat.jade;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.ChatFormatting;

/**
 * What a machine is up to, as the same two bars its own window draws.
 *
 * <p>Every machine has a ramp, so every machine gets that bar — a generator warming up towards its
 * rating reads exactly like a crusher overclocking past its speed ceiling, which is the point: one
 * mechanic, one readout, whether or not the thing in front of you makes power or spends it. The
 * work bar only appears on machines that have work to be part of the way through; a Particle
 * Collider has its particle's speed there, as its window has.
 *
 * <p>Everything here is fetched from the server on the tick Jade asks for it: a ramp is not part of
 * what a machine syncs to clients on its own, and a tooltip lagging seconds behind the bar in the
 * window would be worse than no tooltip at all.
 *
 * <p>Energy is deliberately absent here. Jade draws its own bar, fed with our numbers by
 * {@link MachineEnergyView} (registered in {@link ActualGeneratorsJadePlugin}), because a
 * structure's buffer can pass what the int Forge Energy capability can say.
 */
public class MachineStatusProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final MachineStatusProvider INSTANCE = new MachineStatusProvider();

    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "machine");

    private static final String KEY_PROGRESS = "Progress";
    /** The particle in a collider, in thousandths of the speed of light. */
    private static final String KEY_SPEED = "Speed";
    private static final String KEY_RAMP = "Ramp";
    /** What the ramp is currently worth: a speed multiplier, or a share of the rating. */
    private static final String KEY_RAMP_VALUE = "RampValue";
    private static final String KEY_WARMUP = "Warmup";
    private static final String KEY_FREQUENCY = "Frequency";
    private static final String KEY_TUNED = "Tuned";
    private static final String KEY_FORMED = "Formed";
    private static final String KEY_HALT = "Halt";
    private static final String KEY_HALT_NUMBER = "HaltNumber";
    private static final String KEY_NOTE = "Note";
    private static final String KEY_STRUCTURE = "Structure";
    /** How many hatches in its walls work for the machine on the other side. */
    private static final String KEY_TAKEN = "Taken";
    private static final String KEY_BATCH = "Batch";
    private static final String KEY_EFFICIENCY = "Efficiency";
    private static final String KEY_HEAT = "Heat";
    /** The Electric Blast Furnace's heat: its worst coil, the number that decides what it can make. */
    private static final String KEY_COIL_HEAT = "CoilHeat";
    /** What a chemical plant's running lot is for, by registry id, and whether that id is a fluid's. */
    private static final String KEY_MAKING = "Making";
    private static final String KEY_MAKING_FLUID = "MakingFluid";

    // Read off the GUI sheet rather than picked: the arrow's copper and the ramp bar's violet, with
    // the next shade down the same palette ramp as the gradient. A tooltip that recoloured what the
    // window draws would be a second thing to learn.
    private static final int PROGRESS_COLOUR = 0xFFB8693D;
    private static final int PROGRESS_COLOUR_DARK = 0xFF8A4729;
    private static final int SPEED_COLOUR = 0xFF5468C8;
    private static final int SPEED_COLOUR_DARK = 0xFF3A4A9A;
    private static final int RAMP_COLOUR = 0xFF8458AC;
    private static final int RAMP_COLOUR_DARK = 0xFF603884;

    /** White with the rest of the tooltip; Jade's automatic pick comes out black on these. */
    private static final int TEXT_COLOUR = 0xFFFFFFFF;

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        // A hatch is a machine too, with a provider of its own; nothing here is about it.
        if (!(accessor.getBlockEntity() instanceof MachineBlockEntity machine) || machine instanceof HatchBlockEntity) {
            return;
        }

        double fraction = machine.progressFraction();
        if (machine instanceof ParticleColliderBlockEntity ring) {
            if (ring.isFormed()) {
                data.putInt(KEY_SPEED, ring.particle().now());
            }
        } else if (fraction >= 0) {
            data.putInt(KEY_PROGRESS, percent(fraction));
        }
        if (machine.halt() != Halt.NONE) {
            data.putInt(KEY_HALT, machine.halt().ordinal());
            data.putInt(KEY_HALT_NUMBER, machine.haltNumber());
        }

        boolean warmup = machine.usesWarmupRamp();
        double ramp = machine.overclockState().progress(machine.tuning());
        data.putInt(KEY_RAMP, percent(ramp));
        data.putBoolean(KEY_WARMUP, warmup);
        // A warming generator is worth a share of its rating; everything else is worth a speed
        // multiplier. Both travel in hundredths so the tooltip does no arithmetic of its own.
        data.putInt(KEY_RAMP_VALUE, warmup
                ? percent(machine.tuning().warmupMultiplier(ramp))
                : percent(machine.totalSpeedMultiplier()));

        if (machine instanceof ResonanceCrusherBlockEntity crusher) {
            int frequency = crusher.frequency();
            if (frequency > 0) {
                data.putInt(KEY_FREQUENCY, frequency);
                data.putBoolean(KEY_TUNED, crusher.isTuned());
            }
        }

        if (machine instanceof MultiblockControllerBlockEntity controller) {
            // Whether the box stands is the first thing a player at a controller wants to know,
            // and the blockstate alone does not say how big it came out.
            data.putBoolean(KEY_FORMED, controller.isFormed());
            if (controller.structure() != null) {
                data.putString(KEY_STRUCTURE, controller.structure().describe());
                if (controller.takenHatches() > 0) {
                    data.putInt(KEY_TAKEN, controller.takenHatches());
                }
                if (controller.acceptsHatch(HatchKind.ITEM, HatchDirection.INPUT)) {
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
                if (controller instanceof AnnihilationFurnaceBlockEntity furnace) {
                    data.putInt(KEY_EFFICIENCY, (furnace.efficiencyPermille() + 5) / 10);
                    data.putInt(KEY_HEAT, (furnace.heatPermille() + 5) / 10);
                }
            }
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        IElementHelper elements = IElementHelper.get();

        if (data.contains(KEY_PROGRESS)) {
            int progress = data.getInt(KEY_PROGRESS);
            tooltip.add(bar(elements, progress, PROGRESS_COLOUR, PROGRESS_COLOUR_DARK,
                    Component.translatable("jade.actualgenerators.progress", Numbers.grouped(progress))));
        }

        if (data.contains(KEY_SPEED)) {
            BeamSpeed particle = new BeamSpeed(data.getInt(KEY_SPEED), 0, false);
            tooltip.add(bar(elements, percent(particle.share()), SPEED_COLOUR, SPEED_COLOUR_DARK, particle.speedLine()));
        }

        if (data.contains(KEY_RAMP)) {
            // One colour for both, because the window draws one bar for both. Only the label
            // differs: a generator warming up towards its rating is not overclocking past it.
            boolean warmup = data.getBoolean(KEY_WARMUP);
            int ramp = data.getInt(KEY_RAMP);
            int value = data.getInt(KEY_RAMP_VALUE);
            tooltip.add(bar(elements, ramp, RAMP_COLOUR, RAMP_COLOUR_DARK,
                    warmup
                            ? Component.translatable("jade.actualgenerators.warmup", Numbers.grouped(ramp), Numbers.grouped(value))
                            : Component.translatable("jade.actualgenerators.overclock", Numbers.grouped(ramp), multiplier(value))));
        }

        // The window's status line. "Not formed" is the structure's own line below.
        Halt halt = Halt.byOrdinal(data.getInt(KEY_HALT));
        if (halt != Halt.NONE && halt != Halt.NOT_FORMED) {
            tooltip.add(halt.line(data.getInt(KEY_HALT_NUMBER)).withStyle(ChatFormatting.RED));
        }

        if (data.contains(KEY_FORMED)) {
            if (!data.getBoolean(KEY_FORMED)) {
                tooltip.add(Component.translatable("jade.actualgenerators.unformed").withStyle(ChatFormatting.RED));
            } else if (data.contains(KEY_BATCH)) {
                tooltip.add(Component.translatable(Counted.key("jade.actualgenerators.structure", data.getInt(KEY_BATCH)),
                        data.getString(KEY_STRUCTURE), Numbers.grouped(data.getInt(KEY_BATCH))));
            } else {
                tooltip.add(Component.translatable("jade.actualgenerators.structure.plain", data.getString(KEY_STRUCTURE)));
            }
        }
        if (data.contains(KEY_TAKEN)) {
            tooltip.add(Component.translatable(Counted.key("jade.actualgenerators.taken", data.getInt(KEY_TAKEN)),
                    Numbers.grouped(data.getInt(KEY_TAKEN))).withStyle(ChatFormatting.GOLD));
        }
        if (data.contains(KEY_COIL_HEAT)) {
            tooltip.add(Component.translatable("jade.actualgenerators.coil_heat", Numbers.grouped(data.getInt(KEY_COIL_HEAT))));
        }
        int[] note = data.getIntArray(KEY_NOTE);
        if (note.length == 3) {
            tooltip.add(ChemicalPlantBlockEntity.Note.byOrdinal(note[0]).line(note[1], note[2]));
        }
        if (data.contains(KEY_MAKING)) {
            // The window's own line: a lot of 225 refines one thing, and which is not on the block.
            ResourceLocation id = ResourceLocation.tryParse(data.getString(KEY_MAKING));
            if (id != null) {
                Component name = data.getBoolean(KEY_MAKING_FLUID)
                        ? BuiltInRegistries.FLUID.get(id).getFluidType().getDescription()
                        : BuiltInRegistries.ITEM.get(id).getDescription();
                tooltip.add(Component.translatable("gui.actualgenerators.chemical.making", name));
            }
        }
        if (data.contains(KEY_EFFICIENCY)) {
            int efficiency = data.getInt(KEY_EFFICIENCY);
            tooltip.add(Component.translatable("jade.actualgenerators.efficiency", Numbers.grouped(efficiency), Numbers.grouped(data.getInt(KEY_HEAT)))
                    .withStyle(efficiency < 100 ? ChatFormatting.GOLD : ChatFormatting.GREEN));
        }

        if (data.contains(KEY_FREQUENCY)) {
            // Whether the crusher knows this material yet is the difference between a run that
            // takes the usual time and one that takes several times as long, so it goes on the
            // tooltip rather than being something you find out by waiting.
            tooltip.add(Component.translatable(
                    data.getBoolean(KEY_TUNED)
                            ? "jade.actualgenerators.tuned"
                            : "jade.actualgenerators.calibrating",
                    Numbers.grouped(data.getInt(KEY_FREQUENCY))));
        }
    }

    private static IElement bar(IElementHelper elements, int percent, int colour, int shade, Component text) {
        return elements.progress(percent / 100.0F, text,
                elements.progressStyle().color(colour, shade).textColor(TEXT_COLOUR),
                BoxStyle.getNestedBox(), true);
    }

    private static int percent(double fraction) {
        return (int) Math.round(fraction * 100);
    }

    /** Hundredths back to the {@code 1.35x} the machine's own window writes. */
    private static String multiplier(int hundredths) {
        return Numbers.decimal(hundredths / 100.0, 2);
    }
}
