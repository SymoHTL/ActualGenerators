package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.PadArea;
import dev.symo.actualgenerators.item.gear.Tuning;
import dev.symo.actualgenerators.logistics.CardLink;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.storage.CrateContents;
import dev.symo.actualgenerators.storage.FluidLayer;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;


public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ActualGenerators.MODID);

    /** The machine configuration a config card is currently holding. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MachineConfigSnapshot>> MACHINE_CONFIG =
            DATA_COMPONENTS.registerComponentType("machine_config", builder -> builder
                    .persistent(MachineConfigSnapshot.CODEC)
                    .networkSynchronized(MachineConfigSnapshot.STREAM_CODEC));

    /**
     * FE held by an item.
     *
     * <p>A long, because a late-game crystal outgrows an int the same way a late-game buffer does.
     * The FE item capability a crystal exposes is still the standard one; it simply clamps its
     * view, exactly as the machine buffers do. Two crystals holding the same amount carry
     * identical components, which is what lets them stack.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> ENERGY =
            DATA_COMPONENTS.registerComponentType("energy", builder -> builder
                    .persistent(Codec.LONG)
                    .networkSynchronized(ByteBufCodecs.VAR_LONG));

    /** The slots an item carries of its own -- the flux coupler's crystals and its upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> SLOTS =
            DATA_COMPONENTS.registerComponentType("slots", builder -> builder
                    .persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC));

    /** Whether a toggleable item is currently doing its job. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> ACTIVE =
            DATA_COMPONENTS.registerComponentType("active", builder -> builder
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL));

    /** A whole pad on a config card: links, kinds, filters, upgrades, label and network. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PadSnapshot>> PAD_CONFIG =
            DATA_COMPONENTS.registerComponentType("pad_config",
                    builder -> builder.persistent(PadSnapshot.CODEC).networkSynchronized(PadSnapshot.STREAM_CODEC));

    /** The two lists a Filter item holds. A blank filter carries none, so blank ones stack. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FilterContents>> FILTER =
            DATA_COMPONENTS.registerComponentType("filter", builder -> builder
                    .persistent(FilterContents.CODEC)
                    .networkSynchronized(FilterContents.STREAM_CODEC));

    /**
     * The network a Linking Tool last put a block on, which its picker offers first. The tool
     * stacks to one, so this never splits a stack.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.UUID>> LAST_NETWORK =
            DATA_COMPONENTS.registerComponentType("last_network", builder -> builder
                    .persistent(UUIDUtil.CODEC)
                    .networkSynchronized(UUIDUtil.STREAM_CODEC));

    /**
     * The fluid a block of ours held when it came off, on its item: a fluid hatch's tank, or the
     * lot a Refinery or Reactor had taken that no hatch had room for. Placing the item puts it
     * back. A fluid has no floor to fall on, so the block carries it (the hatch's tank was lost
     * to every pickaxe until 2026-12-12). {@code SimpleFluidContent}, not {@code FluidStack}: a
     * component is compared when stacks merge, and only the first has an {@code equals}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<SimpleFluidContent>>> FLUIDS =
            DATA_COMPONENTS.registerComponentType("fluids", builder -> builder
                    .persistent(SimpleFluidContent.CODEC.listOf())
                    .networkSynchronized(SimpleFluidContent.STREAM_CODEC.apply(ByteBufCodecs.list())));

    /**
     * The fluids of a Stratum Tank on its item, each counted in a long: {@link #FLUIDS} counts in an int, and a
     * large tank holds more. An item from before (2026-12-29) carries those instead, and is read as it was
     * ({@link FluidLayer#onItem}).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<FluidLayer>>> FLUID_LAYERS =
            DATA_COMPONENTS.registerComponentType("fluid_layers", builder -> builder
                    .persistent(FluidLayer.CODEC.listOf())
                    .networkSynchronized(FluidLayer.STREAM_CODEC.apply(ByteBufCodecs.list())));

    /**
     * The game time a Tesla Array may seed again, on its controller's item while the cooldown
     * runs: broken and placed back, the array seeds no sooner (a rebuild after every storm had
     * kept it in one). Gate {@code TeslaArrayTests.aControllerBrokenAndPlacedBackSeedsNoSooner}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> NEXT_SEED =
            DATA_COMPONENTS.registerComponentType("next_seed", builder -> builder
                    .persistent(Codec.LONG)
                    .networkSynchronized(ByteBufCodecs.VAR_LONG));

    /**
     * The recipes a Resonance Crusher has calibrated, on its item: a crusher broken and placed
     * back knows them still. Sorted, so two crushers that know the same are one stack. Until
     * 2026-12-23 every calibration was gone with the block, while the README said it was kept.
     * Gate {@code ResonanceCrusherTests.aCrusherTakenUpStillKnowsItsMaterials}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<ResourceLocation>>> CALIBRATIONS =
            DATA_COMPONENTS.registerComponentType("calibrations", builder -> builder
                    .persistent(ResourceLocation.CODEC.listOf())
                    .networkSynchronized(ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list())));

    /**
     * What is left in a Silk Touch or Fortune book out of a Block Shifter, in blocks. A book nobody
     * has used carries none and is a whole one.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BLOCKS_LEFT =
            DATA_COMPONENTS.registerComponentType("blocks_left", builder -> builder
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** What a Crate holds, on its item. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CrateContents>> CRATE =
            DATA_COMPONENTS.registerComponentType("crate", builder -> builder
                    .persistent(CrateContents.CODEC)
                    .networkSynchronized(CrateContents.STREAM_CODEC));

    /**
     * What a player set on a tool or a piece of the Arc Suit: how a Tuning Drill digs
     * ({@code TuningDrillItem.Mode} by its place, in the lowest eight bits), and one bit for each
     * module that is switched off, a tool's from the ninth on; the seventeenth is set while the Servo
     * does not step up. Nothing set is nought, so a fresh one carries none.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> GEAR_SETTING =
            DATA_COMPONENTS.registerComponentType("gear_setting", builder -> builder
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Whether an Arc Cutter takes the whole tree or the one log ({@code ArcCutterItem.Cut}); the whole tree with nothing set. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> FELLS_TREES =
            DATA_COMPONENTS.registerComponentType("fells_trees", builder -> builder
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL));

    /** How much of its speed the Servo in a pair of Arc Leggings uses for a walk, in per cent; all of it with nothing set. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SERVO_LEVEL =
            DATA_COMPONENTS.registerComponentType("servo_level", builder -> builder
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The same for a sprint; as much as for a walk with nothing set. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SERVO_SPRINT =
            DATA_COMPONENTS.registerComponentType("servo_sprint", builder -> builder
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** How high the Spring in a pair of Arc Boots jumps, in tenths of a block one can jump on to; two blocks with nothing set. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SPRING_HEIGHT =
            DATA_COMPONENTS.registerComponentType("spring_height", builder -> builder
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** What a piece of the Arc Suit looks like ({@code SuitLook}), by its place; the first look with nothing set. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SUIT_LOOK =
            DATA_COMPONENTS.registerComponentType("suit_look", builder -> builder
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The blocks a Tuning Drill is tuned to, the best first. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Tuning>> TUNING =
            DATA_COMPONENTS.registerComponentType("tuning", builder -> builder
                    .persistent(Tuning.CODEC)
                    .networkSynchronized(Tuning.STREAM_CODEC));

    /** The corners a Config Card that holds a pad was used on. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PadArea>> PAD_AREA =
            DATA_COMPONENTS.registerComponentType("pad_area", builder -> builder
                    .persistent(PadArea.CODEC)
                    .networkSynchronized(PadArea.STREAM_CODEC));

    /** The storage system of another mod a Config Card is linked to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CardLink>> CARD_LINK =
            DATA_COMPONENTS.registerComponentType("card_link", builder -> builder
                    .persistent(CardLink.CODEC)
                    .networkSynchronized(CardLink.STREAM_CODEC));

    /** The ore an Ore Map is for, by its item's id: all there is to a map, so a pack or a script writes one with a word. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> ORE =
            DATA_COMPONENTS.registerComponentType("ore", builder -> builder
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    private ModDataComponents() {
    }

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
